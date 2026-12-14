package com.everest.box.core

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.everest.box.input.TouchInjectorService
import com.everest.box.media.MediaBridgeService

data class PermissionSnapshot(
    val touch: Boolean,
    val overlay: Boolean,
    val notifications: Boolean,
    val microphone: Boolean,
    val location: Boolean,
    val contacts: Boolean,
    val callPhone: Boolean,
    val phoneState: Boolean,
    val answerCalls: Boolean,
    val mediaListener: Boolean,
    val bluetooth: Boolean,
) {
    val missingEssentialCount: Int
        get() = listOf(
            touch, overlay, location, contacts, callPhone, phoneState, answerCalls, mediaListener, microphone,
        ).count { !it }
}

object Permissions {

    fun snapshot(context: Context) = PermissionSnapshot(
        touch = isTouchServiceEnabled(context),
        overlay = Settings.canDrawOverlays(context),
        notifications = hasNotificationPermission(context),
        microphone = hasMicrophonePermission(context),
        location = hasLocationPermission(context),
        contacts = hasContactsPermission(context),
        callPhone = hasCallPhonePermission(context),
        phoneState = hasPhoneStatePermission(context),
        answerCalls = hasAnswerCallsPermission(context),
        mediaListener = isMediaListenerEnabled(context),
        bluetooth = hasBluetoothPermission(context),
    )

    fun isTouchServiceEnabled(context: Context): Boolean {
        if (TouchInjectorService.isConnected) return true
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val me = ComponentName(context, TouchInjectorService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun isMediaListenerEnabled(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasMicrophonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallPhonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasPhoneStatePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnswerCallsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasBluetoothPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    /** Deep-links straight to Everest Box's Accessibility entry whenever supported by Android/OEM Settings. */
    fun accessibilitySettings(context: Context? = null): Intent {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context != null) {
            val component = ComponentName(context, TouchInjectorService::class.java).flattenToString()
            val args = Bundle().apply { putString(":settings:fragment_args_key", component) }
            intent.putExtra(":settings:fragment_args_key", component)
            intent.putExtra(":settings:show_fragment_args", args)
        }
        return intent
    }

    /** Deep-links directly to Everest Box's exact Notification Access toggle on Android 11+ (API 30+). */
    fun notificationListenerSettings(context: Context? = null): Intent {
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val component = ComponentName(context, MediaBridgeService::class.java).flattenToString()
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (context.packageManager.resolveActivity(detail, 0) != null) {
                return detail
            }
        }
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Deep-links directly to Everest Box's exact "Display over other apps" switch. */
    fun overlaySettings(context: Context) = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Deep-links directly to Everest Box's Notification settings page. */
    fun appNotificationSettings(context: Context) = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Deep-links directly to Everest Box's App Info page (also used for Android 13+ Restricted Settings). */
    fun appDetails(context: Context) = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
