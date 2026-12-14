@file:Suppress("DEPRECATION")

package com.everest.box.core

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import com.everest.box.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

enum class CallPhase { DIALING, RINGING, ACTIVE }

sealed interface CallUiState {
    data object Idle : CallUiState
    data class InCall(
        val displayName: String,
        val phoneNumber: String,
        val phase: CallPhase,
        val startedAtMs: Long,
        val muted: Boolean = false,
        val speakerOn: Boolean = false,
    ) : CallUiState
}

/**
 * Manages outgoing & incoming cellular calls directly from Everest Box while keeping
 * Everest Box on screen with an iOS/CarPlay-style active call bar (End Call, Mute,
 * Speaker, and Call Volume control) and preventing the system Phone/InCall UI from taking over.
 */
object CallManager {
    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var listening = false
    private var telephonyCallback: Any? = null

    @Volatile private var suppressDialerUntil = 0L
    @Volatile private var lastDialInitiatedAt = 0L
    @Volatile private var isHostForeground = false
    @Volatile private var lastBringToFrontAt = 0L
    @Volatile private var hostActivityRef: WeakReference<Activity>? = null

    private val _state = MutableStateFlow<CallUiState>(CallUiState.Idle)
    val state: StateFlow<CallUiState> = _state.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        ensureListening(context.applicationContext)
    }

    fun attachHost(activity: Activity) {
        hostActivityRef = WeakReference(activity)
    }

    fun detachHost(activity: Activity) {
        if (hostActivityRef?.get() === activity) hostActivityRef = null
    }

    /** True while Everest Box should actively suppress the system Phone/InCall screen. */
    fun shouldSuppressSystemDialer(): Boolean =
        SystemClock.elapsedRealtime() < suppressDialerUntil

    /** Call when the user intentionally opens another app so we never pull them back. */
    fun clearDialerSuppression() {
        suppressDialerUntil = 0L
        main.removeCallbacksAndMessages(REBOUND_TOKEN)
        unlockHostOrientation()
    }

    private fun lockHostOrientation() {
        val host = hostActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed } ?: return
        runCatching {
            host.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        }
    }

    private fun unlockHostOrientation() {
        val host = hostActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed } ?: return
        runCatching {
            if (host.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED) {
                host.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    /** Called from MainActivity onResume/onPause to rebound immediately if InCallUI steals focus. */
    fun onHostVisibilityChanged(context: Context, foreground: Boolean) {
        isHostForeground = foreground
        if (!foreground && shouldSuppressSystemDialer()) {
            val appCtx = context.applicationContext
            scheduleRebound(appCtx, 60L, force = true)
            scheduleRebound(appCtx, 240L, force = false)
            scheduleRebound(appCtx, 580L, force = false)
        }
    }

    /** Pulls Everest Box straight back to front with zero transition animation. */
    fun bringEverestToFront(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBringToFrontAt < 100L) return
        lastBringToFrontAt = now

        val appCtx = context.applicationContext
        val host = hostActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

        // 1. Reorder our task directly to top of stack (powered by REORDER_TASKS permission!)
        runCatching {
            val am = appCtx.getSystemService(ActivityManager::class.java)
            if (host != null) {
                am?.moveTaskToFront(host.taskId, ActivityManager.MOVE_TASK_NO_USER_ACTION)
            }
            am?.appTasks?.firstOrNull()?.moveToFront()
        }

        // 2. Also fire REORDER_TO_FRONT intent from live host or application context with zero animation
        val intent = Intent(appCtx, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        }
        val started = runCatching {
            if (host != null) {
                host.startActivity(intent)
                host.overridePendingTransition(0, 0)
            } else {
                appCtx.startActivity(intent)
            }
        }.isSuccess
        if (!started) {
            runCatching {
                PendingIntent.getActivity(
                    appCtx,
                    88,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ).send()
            }
        }
    }

    private fun scheduleRebound(appCtx: Context, delayMs: Long, force: Boolean) {
        main.postAtTime(
            {
                if (!shouldSuppressSystemDialer()) return@postAtTime
                if (force || !isHostForeground) {
                    bringEverestToFront(appCtx)
                }
            },
            REBOUND_TOKEN,
            SystemClock.uptimeMillis() + delayMs,
        )
    }

    private fun startReboundGuard(appCtx: Context) {
        main.removeCallbacksAndMessages(REBOUND_TOKEN)
        val check = object : Runnable {
            override fun run() {
                if (!shouldSuppressSystemDialer()) {
                    unlockHostOrientation()
                    return
                }
                if (!isHostForeground) {
                    bringEverestToFront(appCtx)
                }
                main.postAtTime(this, REBOUND_TOKEN, SystemClock.uptimeMillis() + 140L)
            }
        }
        // Tight early bounces before Google Dialer's portrait InCallActivity can render its first frame
        scheduleRebound(appCtx, 35L, force = true)
        scheduleRebound(appCtx, 95L, force = true)
        scheduleRebound(appCtx, 180L, force = true)
        main.postAtTime(check, REBOUND_TOKEN, SystemClock.uptimeMillis() + 280L)
    }

    @SuppressLint("MissingPermission")
    fun ensureListening(context: Context) {
        if (listening || !Permissions.hasPhoneStatePermission(context)) return
        val tm = context.getSystemService(TelephonyManager::class.java) ?: return
        listening = true
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        handleTelephonyState(context, state)
                    }
                }
                tm.registerTelephonyCallback(context.mainExecutor, cb)
                telephonyCallback = cb
            } else {
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        handleTelephonyState(context, state)
                    }
                }
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                telephonyCallback = listener
            }
        }
    }

    private fun handleTelephonyState(context: Context, callState: Int) {
        val am = context.getSystemService(AudioManager::class.java)
        val muted = runCatching { am?.isMicrophoneMute == true }.getOrDefault(false)
        val speaker = runCatching { am?.isSpeakerphoneOn == true }.getOrDefault(false)

        when (callState) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                val cur = _state.value
                if (cur is CallUiState.InCall) {
                    _state.value = cur.copy(
                        phase = CallPhase.ACTIVE,
                        startedAtMs = if (cur.phase != CallPhase.ACTIVE) System.currentTimeMillis() else cur.startedAtMs,
                        muted = muted,
                        speakerOn = speaker,
                    )
                } else {
                    _state.value = CallUiState.InCall(
                        displayName = "Cuộc gọi đang diễn ra",
                        phoneNumber = "",
                        phase = CallPhase.ACTIVE,
                        startedAtMs = System.currentTimeMillis(),
                        muted = muted,
                        speakerOn = speaker,
                    )
                }
                // Route active call audio through the car's speaker/Bluetooth system when connected
                CarAudioRouter.ensureCarAudioRouting(context, forCall = true)
                // MIUI/Android often pops InCallUI right on OFFHOOK; pull Everest Box back immediately.
                val now = SystemClock.elapsedRealtime()
                if (now - lastDialInitiatedAt < 12_000L) {
                    suppressDialerUntil = maxOf(suppressDialerUntil, now + 2_500L)
                    if (!isHostForeground) {
                        bringEverestToFront(context)
                    }
                    startReboundGuard(context.applicationContext)
                }
            }

            TelephonyManager.CALL_STATE_RINGING -> {
                val cur = _state.value
                if (cur !is CallUiState.InCall) {
                    _state.value = CallUiState.InCall(
                        displayName = "Cuộc gọi đến",
                        phoneNumber = "",
                        phase = CallPhase.RINGING,
                        startedAtMs = System.currentTimeMillis(),
                        muted = muted,
                        speakerOn = speaker,
                    )
                }
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                clearDialerSuppression()
                _state.value = CallUiState.Idle
            }
        }
    }

    /**
     * Places a cellular call immediately and keeps Everest Box in front so the user only sees
     * the in-app Car Call Bar instead of switching away to the system Phone / InCall app.
     */
    @SuppressLint("MissingPermission")
    fun startCall(context: Context, phoneNumber: String, displayName: String? = null): Boolean {
        ensureListening(context.applicationContext)
        val clean = phoneNumber.filter { it.isDigit() || it == '+' }
        if (clean.isEmpty()) return false
        if (!Permissions.hasCallPhonePermission(context)) {
            return ContactsRepository.openInDialer(context, clean)
        }

        val am = context.getSystemService(AudioManager::class.java)
        val muted = runCatching { am?.isMicrophoneMute == true }.getOrDefault(false)
        val speaker = runCatching { am?.isSpeakerphoneOn == true }.getOrDefault(false)

        val now = SystemClock.elapsedRealtime()
        lastDialInitiatedAt = now
        suppressDialerUntil = now + 8_000L
        // Lock current screen orientation BEFORE placing call so Google Dialer never flips landscape -> portrait!
        lockHostOrientation()

        _state.value = CallUiState.InCall(
            displayName = displayName?.takeIf { it.isNotBlank() } ?: phoneNumber,
            phoneNumber = phoneNumber,
            phase = CallPhase.DIALING,
            startedAtMs = System.currentTimeMillis(),
            muted = muted,
            speakerOn = speaker,
        )

        val uri = Uri.parse("tel:$clean")
        val placed = runCatching {
            val telecom = context.getSystemService(TelecomManager::class.java)
            if (telecom != null) {
                val extras = Bundle().apply {
                    putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, speaker)
                }
                telecom.placeCall(uri, extras)
                true
            } else {
                context.startActivity(
                    Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            }
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
        }

        if (!placed) {
            clearDialerSuppression()
            _state.value = CallUiState.Idle
            return false
        }

        // Route call audio to car's Bluetooth / USB speakers if connected & guard against InCallUI popup.
        val appCtx = context.applicationContext
        CarAudioRouter.ensureCarAudioRouting(appCtx, forCall = true)
        startReboundGuard(appCtx)
        return true
    }

    @SuppressLint("MissingPermission")
    fun endCall(context: Context): Boolean {
        clearDialerSuppression()
        val ended = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            Permissions.hasAnswerCallsPermission(context)
        ) {
            runCatching {
                context.getSystemService(TelecomManager::class.java)?.endCall() == true
            }.getOrDefault(false)
        } else false
        _state.value = CallUiState.Idle
        return ended
    }

    @SuppressLint("MissingPermission")
    fun answerCall(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            Permissions.hasAnswerCallsPermission(context)
        ) {
            runCatching {
                context.getSystemService(TelecomManager::class.java)?.acceptRingingCall()
            }
        }
    }

    fun toggleMute(context: Context) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val next = !am.isMicrophoneMute
        runCatching { am.isMicrophoneMute = next }
        val cur = _state.value
        if (cur is CallUiState.InCall) {
            _state.value = cur.copy(muted = next)
        }
    }

    fun toggleSpeaker(context: Context) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val next = !am.isSpeakerphoneOn
        runCatching {
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = next
        }
        val cur = _state.value
        if (cur is CallUiState.InCall) {
            _state.value = cur.copy(speakerOn = next)
        }
    }

    fun getCallVolumeFraction(context: Context): Float {
        val am = context.getSystemService(AudioManager::class.java) ?: return 0.6f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
        return (am.getStreamVolume(AudioManager.STREAM_VOICE_CALL).toFloat() / max).coerceIn(0f, 1f)
    }

    fun setCallVolumeFraction(context: Context, frac: Float) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
        val target = (frac.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target, 0) }
    }

    private val REBOUND_TOKEN = Any()
}
