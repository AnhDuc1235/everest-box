package com.everest.box.mirror

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.everest.box.R
import com.everest.box.core.MirrorHub
import com.everest.box.core.MirrorStatus
import com.everest.box.core.Prefs
import com.everest.box.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Foreground service that owns the MediaProjection for as long as streaming is on. */
class ProjectionService : Service() {

    private var projection: MediaProjection? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var settingsJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var orientation: OrientationController

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        orientation = OrientationController(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                MirrorHub.setStatus(MirrorStatus.Starting)
                goForeground()
                val code = intent.getIntExtra(EXTRA_CODE, 0)
                val data = IntentCompat.getParcelableExtra(intent, EXTRA_DATA, Intent::class.java)
                if (data == null) shutdown() else begin(code, data)
            }
            ACTION_STOP -> shutdown()
            else -> if (projection == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun begin(code: Int, data: Intent) {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val mp = try {
            mpm.getMediaProjection(code, data)
        } catch (e: Exception) {
            Log.e(TAG, "getMediaProjection failed", e)
            null
        }
        if (mp == null) { shutdown(); return }
        projection?.stop()
        projection = mp
        // Android 14+: the callback must be registered before creating the VirtualDisplay.
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (projection != null) shutdown()
            }
        }, Handler(Looper.getMainLooper()))
        MirrorEngine.attachProjection(mp)
        MirrorHub.setStatus(MirrorStatus.Live(System.currentTimeMillis()))

        settingsJob?.cancel()
        settingsJob = scope.launch {
            launch { Prefs.keepScreenOn.flow.collect { setKeepScreenOn(it) } }
            launch { Prefs.forceLandscape.flow.collect { orientation.setLandscape(it) } }
        }
    }

    fun shutdown() {
        settingsJob?.cancel(); settingsJob = null
        MirrorEngine.detachProjection()
        projection?.let { p ->
            projection = null
            runCatching { p.stop() }
        }
        setKeepScreenOn(false)
        orientation.setLandscape(false)
        MirrorHub.setStatus(MirrorStatus.Idle)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (projection != null) shutdown()
        scope.cancel()
        if (instance === this) instance = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun setKeepScreenOn(on: Boolean) {
        if (on && wakeLock == null) {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "EverestBox:mirror",
            ).apply { setReferenceCounted(false); acquire() }
        } else if (!on) {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        }
    }

    private fun goForeground() {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ProjectionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_stream)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setColor(ContextCompat.getColor(this, R.color.everest_blue))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_stop), stop)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    companion object {
        private const val TAG = "ProjectionService"
        private const val CHANNEL = "stream"
        private const val NOTIFICATION_ID = 7
        private const val ACTION_START = "com.everest.box.action.START"
        private const val ACTION_STOP = "com.everest.box.action.STOP"
        private const val EXTRA_CODE = "code"
        private const val EXTRA_DATA = "data"

        @Volatile private var instance: ProjectionService? = null

        /** Call from a foreground context (activity) with the screen-capture consent result. */
        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ProjectionService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_CODE, resultCode)
                .putExtra(EXTRA_DATA, data)
            ContextCompat.startForegroundService(context, intent)
        }

        /** Safe from anywhere (phone UI or car screen). */
        fun stop() {
            Handler(Looper.getMainLooper()).post { instance?.shutdown() }
        }
    }
}
