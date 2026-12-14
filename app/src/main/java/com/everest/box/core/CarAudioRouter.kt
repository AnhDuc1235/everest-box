@file:Suppress("DEPRECATION")

package com.everest.box.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.everest.box.media.MediaHub
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class CarAudioOutput(
    val isCarAudio: Boolean = false,
    val isBluetooth: Boolean = false,
    val isUsbOrWired: Boolean = false,
    val label: String = "Loa điện thoại",
)

/**
 * Synchronizes car steering-wheel / head-unit hardware volume & media keys with Everest Box
 * and routes audio cleanly to the car's speaker system (Android Auto USB / Car Bluetooth / AUX)
 * instead of trapping playback or calls on the phone's internal speaker.
 */
object CarAudioRouter {
    private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    private const val ACTION_STREAM_MUTE_CHANGED = "android.media.STREAM_MUTE_CHANGED_ACTION"

    @Volatile private var initialized = false
    @Volatile private var appCtx: Context? = null

    private val _musicVolume = MutableStateFlow(0.5f)
    val musicVolume: StateFlow<Float> = _musicVolume.asStateFlow()

    private val _callVolume = MutableStateFlow(0.6f)
    val callVolume: StateFlow<Float> = _callVolume.asStateFlow()

    private val _output = MutableStateFlow(CarAudioOutput())
    val output: StateFlow<CarAudioOutput> = _output.asStateFlow()

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            syncVolumes(context)
            refreshOutputRoute(context)
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            appCtx?.let { ctx ->
                refreshOutputRoute(ctx)
                ensureCarAudioRouting(ctx)
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            appCtx?.let { refreshOutputRoute(it) }
        }
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appCtx = ctx
        syncVolumes(ctx)
        refreshOutputRoute(ctx)
        if (initialized) return
        initialized = true

        val filter = IntentFilter().apply {
            addAction(ACTION_VOLUME_CHANGED)
            addAction(ACTION_STREAM_MUTE_CHANGED)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        }
        runCatching {
            ContextCompat.registerReceiver(ctx, volumeReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
        runCatching {
            ctx.getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(deviceCallback, null)
        }
        ensureCarAudioRouting(ctx)
    }

    fun syncVolumes(context: Context) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val maxMusic = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curMusic = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        _musicVolume.value = (curMusic.toFloat() / maxMusic.toFloat()).coerceIn(0f, 1f)

        val maxCall = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
        val curCall = am.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
        _callVolume.value = (curCall.toFloat() / maxCall.toFloat()).coerceIn(0f, 1f)
    }

    fun setMusicVolumeFraction(context: Context, frac: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val clamped = frac.coerceIn(0f, 1f)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (clamped * max).roundToInt().coerceIn(0, max)
        _musicVolume.value = clamped
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    }

    fun setCallVolumeFraction(context: Context, frac: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val clamped = frac.coerceIn(0f, 1f)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
        val target = (clamped * max).roundToInt().coerceIn(0, max)
        _callVolume.value = clamped
        runCatching { am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target, 0) }
    }

    /**
     * Handles hardware & car steering-wheel key events (Volume Up/Down/Mute & Media Transport)
     * so physical car controls interact directly and synchronously with Everest Box.
     */
    fun handleHardwareKey(context: Context, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val am = context.getSystemService(AudioManager::class.java) ?: return false
        val inCall = CallManager.state.value is CallUiState.InCall
        val stream = if (inCall) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC

        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                runCatching {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                }
                syncVolumes(context)
                true
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                runCatching {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                }
                syncVolumes(context)
                true
            }
            KeyEvent.KEYCODE_VOLUME_MUTE -> {
                runCatching {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                }
                syncVolumes(context)
                true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                MediaHub.playPause(context)
                true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                MediaHub.play(context)
                true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                MediaHub.pause(context)
                true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                MediaHub.skipNext(context)
                true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                MediaHub.skipPrevious(context)
                true
            }
            else -> false
        }
    }

    /** Detects whether audio is currently connected to a car head unit (Bluetooth / USB / Android Auto / AUX). */
    fun refreshOutputRoute(context: Context): CarAudioOutput {
        val am = context.getSystemService(AudioManager::class.java)
            ?: return CarAudioOutput().also { _output.value = it }
        val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()

        val usbDevice = devices.firstOrNull { d ->
            d.type == AudioDeviceInfo.TYPE_USB_ACCESSORY ||
                d.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                d.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val btDevice = devices.firstOrNull { d ->
            d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (d.type == AudioDeviceInfo.TYPE_BLE_HEADSET || d.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }
        val auxDevice = devices.firstOrNull { d ->
            d.type == AudioDeviceInfo.TYPE_AUX_LINE ||
                d.type == AudioDeviceInfo.TYPE_HDMI ||
                d.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                d.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }

        val aaActive = MirrorHub.carDisplay.value != null
        val out = when {
            aaActive && btDevice != null -> {
                val name = btDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Loa xe"
                CarAudioOutput(isCarAudio = true, isBluetooth = true, label = "Loa xe • $name")
            }
            aaActive -> {
                val name = usbDevice?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Android Auto / USB"
                CarAudioOutput(isCarAudio = true, isUsbOrWired = true, label = "Dàn âm thanh xe ($name)")
            }
            usbDevice != null -> {
                val name = usbDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB"
                CarAudioOutput(isCarAudio = true, isUsbOrWired = true, label = "Dàn âm thanh xe ($name)")
            }
            btDevice != null -> {
                val name = btDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth xe"
                CarAudioOutput(isCarAudio = true, isBluetooth = true, label = "Loa xe ($name)")
            }
            auxDevice != null -> {
                CarAudioOutput(isCarAudio = true, isUsbOrWired = true, label = "Âm thanh AUX / Dây")
            }
            else -> CarAudioOutput(isCarAudio = false, label = "Loa điện thoại")
        }
        _output.value = out
        return out
    }

    /**
     * Ensures media and call audio route to the car's speaker system (Bluetooth / USB / Android Auto)
     * whenever connected, instead of staying on the phone's internal speaker.
     */
    fun ensureCarAudioRouting(context: Context, forCall: Boolean = false) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val out = refreshOutputRoute(context)
        if (!out.isCarAudio) return

        runCatching {
            // Never force phone internal speakerphone when connected to car audio!
            if (am.isSpeakerphoneOn) am.isSpeakerphoneOn = false

            if (forCall) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val commDevices = am.availableCommunicationDevices
                    val preferred = commDevices.firstOrNull { d ->
                        d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            d.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            d.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                            d.type == AudioDeviceInfo.TYPE_USB_DEVICE
                    }
                    if (preferred != null) {
                        am.setCommunicationDevice(preferred)
                    }
                } else if (out.isBluetooth && am.isBluetoothScoAvailableOffCall) {
                    am.startBluetoothSco()
                    am.isBluetoothScoOn = true
                }
            }
        }
    }

    /** Opens Android's Bluetooth / Audio output settings so user can pick or pair the car head unit. */
    fun openCarAudioPicker(context: Context) {
        val intents = listOf(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                .putExtra("package_name", context.packageName),
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent(Settings.ACTION_SOUND_SETTINGS),
        )
        for (i in intents) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(i) }.isSuccess) return
        }
    }
}
