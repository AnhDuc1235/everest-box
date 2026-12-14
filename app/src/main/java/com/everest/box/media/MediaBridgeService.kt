package com.everest.box.media

import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Listens to active Android MediaSessions from ALL music/video apps
 * (SoundCloud, YouTube Music, YouTube, Spotify, Zing MP3, TikTok, FPT Play...)
 * and also extracts notification largeIcon artwork when MediaMetadata omits it.
 */
class MediaBridgeService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var trackedController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushUpdate(trackedController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushUpdate(trackedController)
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        val sm = getSystemService(MediaSessionManager::class.java) ?: return
        sessionManager = sm
        val component = ComponentName(this, MediaBridgeService::class.java)
        runCatching {
            sm.addOnActiveSessionsChangedListener(sessionsListener, component)
        }
        refreshSessions()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (extractToken(sbn.notification) != null) refreshSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null && extractToken(sbn.notification) != null) {
            refreshSessions()
        }
    }

    override fun onListenerDisconnected() {
        cleanup()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    fun refreshSessions() {
        val sm = sessionManager ?: getSystemService(MediaSessionManager::class.java) ?: return
        val component = ComponentName(this, MediaBridgeService::class.java)
        val controllers = ArrayList<MediaController>()
        runCatching { controllers += sm.getActiveSessions(component) }

        if (controllers.isEmpty()) {
            runCatching {
                activeNotifications?.forEach { sbn ->
                    val token = extractToken(sbn.notification) ?: return@forEach
                    controllers += MediaController(this, token)
                }
            }
        }
        bindBestController(controllers)
    }

    private fun extractToken(notification: Notification?): MediaSession.Token? {
        val extras = notification?.extras ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
        }
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val best = MediaHub.pickBestController(controllers)

        if (trackedController?.sessionToken != best?.sessionToken) {
            trackedController?.unregisterCallback(controllerCallback)
            trackedController = best
            best?.registerCallback(controllerCallback)
        }
        pushUpdate(best)
    }

    private fun pushUpdate(controller: MediaController?) {
        val notifIcon = controller?.packageName?.let { findNotificationLargeIcon(it) }
        MediaHub.update(this, controller, notifIcon)
    }

    /** Fallback artwork reader from the media app's active notification largeIcon. */
    internal fun findNotificationLargeIcon(pkg: String): Bitmap? = runCatching {
        val match = findMediaNotification(pkg) ?: return@runCatching null
        val icon = match.notification.getLargeIcon() ?: return@runCatching null
        val drawable = icon.loadDrawable(this) ?: return@runCatching null
        val w = drawable.intrinsicWidth.coerceIn(64, 256)
        val h = drawable.intrinsicHeight.coerceIn(64, 256)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        bmp
    }.getOrNull()

    /**
     * Triggers the exact PendingIntent button from the player's active media notification
     * (crucial fallback for Chrome web tabs whose MediaSession rotates tokens between tracks).
     */
    internal fun triggerNotificationAction(pkg: String, kind: String): Boolean = runCatching {
        val match = findMediaNotification(pkg) ?: return@runCatching false
        val actions = match.notification.actions ?: return@runCatching false
        val keywords = when (kind) {
            "play_pause" -> listOf("play", "pause", "phát", "tạm dừng", "dừng", "resume")
            "next" -> listOf("next", "tiếp", "skip", "sau")
            "prev" -> listOf("prev", "trước", "back", "lùi")
            else -> emptyList()
        }
        val target = actions.firstOrNull { act ->
            val t = act.title?.toString()?.lowercase().orEmpty()
            keywords.any { t.contains(it) }
        }
        if (target?.actionIntent != null) {
            target.actionIntent.send()
            true
        } else false
    }.getOrDefault(false)

    private fun findMediaNotification(pkg: String): StatusBarNotification? =
        activeNotifications?.firstOrNull {
            it.packageName == pkg && extractToken(it.notification) != null
        } ?: activeNotifications?.firstOrNull {
            it.packageName == pkg && it.notification.actions?.isNotEmpty() == true
        }

    private fun cleanup() {
        if (instance === this) instance = null
        trackedController?.unregisterCallback(controllerCallback)
        trackedController = null
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        sessionManager = null
    }

    companion object {
        @Volatile
        private var instance: MediaBridgeService? = null

        val isBound: Boolean get() = instance != null

        fun findLargeIcon(pkg: String): Bitmap? = instance?.findNotificationLargeIcon(pkg)

        fun triggerNotifAction(pkg: String, kind: String): Boolean =
            instance?.triggerNotificationAction(pkg, kind) == true

        fun requestRefresh(context: android.content.Context? = null) {
            val svc = instance
            if (svc != null) {
                svc.refreshSessions()
            } else if (context != null) {
                MediaHub.refreshDirect(context)
            }
        }
    }
}
