package com.everest.box.car

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.UiModeManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.everest.box.R
import com.everest.box.core.Prefs
import com.everest.box.ui.MainActivity

/**
 * Automatically launches Everest Box when the phone connects to a car via
 * USB accessory, Android Car Mode, or Car Audio Bluetooth.
 */
class CarConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (!Prefs.autoOpenOnCarConnect.value) return

        val shouldLaunch = when (action) {
            UsbManager.ACTION_USB_ACCESSORY_ATTACHED,
            UiModeManager.ACTION_ENTER_CAR_MODE -> true

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = IntentCompat.getParcelableExtra(
                    intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java,
                )
                isLikelyCarDevice(context, device)
            }

            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",
            "android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED" -> {
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                if (state != BluetoothProfile.STATE_CONNECTED) false
                else {
                    val device = IntentCompat.getParcelableExtra(
                        intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java,
                    )
                    isLikelyCarDevice(context, device)
                }
            }

            else -> false
        }

        if (shouldLaunch) {
            launchEverestBox(context)
        }
    }

    @SuppressLint("MissingPermission")
    private fun isLikelyCarDevice(context: Context, device: BluetoothDevice?): Boolean {
        if (device == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val majorMinor = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
        if (majorMinor == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO ||
            majorMinor == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE
        ) {
            return true
        }
        val name = runCatching { device.name.orEmpty().lowercase() }.getOrDefault("")
        return CAR_NAME_KEYWORDS.any { name.contains(it) }
    }

    companion object {
        private const val CHANNEL_AUTO = "car_auto_launch"
        private const val NOTIF_ID = 19
        @Volatile
        private var lastLaunchRealtime = 0L

        private val CAR_NAME_KEYWORDS = listOf(
            "ford", "everest", "sync", "car", "auto", "toyota", "honda", "mazda",
            "hyundai", "kia", "vinfast", "bmw", "mercedes", "audi", "lexus",
            "mitsubishi", "nissan", "suzuki", "subaru", "peugeot", "mg",
            "carplay", "android", "headunit", "dvd", "media", "bt-", "handsfree",
        )

        /** Launches MainActivity (directly when overlay permission is granted, plus notification fallback). */
        fun launchEverestBox(context: Context, requestStream: Boolean = false) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastLaunchRealtime < 3500L) return
            lastLaunchRealtime = now

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
                )
                if (requestStream) putExtra(MainActivity.EXTRA_AUTOSTART, true)
            }

            // On Android 10+, SYSTEM_ALERT_WINDOW allows immediate background activity launch.
            val started = runCatching { context.startActivity(launchIntent) }.isSuccess
            if (!started || !Settings.canDrawOverlays(context)) {
                postOpenNotification(context, launchIntent)
            }
        }

        private fun postOpenNotification(context: Context, launchIntent: Intent) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_AUTO,
                    "Tự mở khi kết nối ô tô",
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
            val pi = PendingIntent.getActivity(
                context, 99, launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_AUTO)
                .setSmallIcon(R.drawable.ic_stat_stream)
                .setContentTitle("Đã kết nối ô tô")
                .setContentText("Chạm để mở Everest Box")
                .setColor(ContextCompat.getColor(context, R.color.everest_blue))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .build()
            runCatching { nm.notify(NOTIF_ID, notif) }
        }
    }
}
