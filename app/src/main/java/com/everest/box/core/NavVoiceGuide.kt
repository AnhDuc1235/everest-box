package com.everest.box.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Authentic Google Maps-style Vietnamese Turn-by-Turn Voice Guidance powered by Google TTS
 * (`com.google.android.tts`).
 *
 * Uses `USAGE_ASSISTANCE_NAVIGATION_GUIDANCE` with transient audio ducking so music gently
 * lowers while Google's Vietnamese voice reads each direction clearly over the car speakers,
 * then smoothly restores music volume immediately afterward.
 */
object NavVoiceGuide {
    private const val TAG = "NavVoiceGuide"
    private const val GOOGLE_TTS_PKG = "com.google.android.tts"
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile private var appCtx: Context? = null
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var initializing = false
    @Volatile private var pendingSpeech: String? = null
    @Volatile private var muted = false

    private var focusRequest: AudioFocusRequest? = null

    private val navAudioAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun isMuted(): Boolean = muted

    fun setMuted(value: Boolean) {
        muted = value
        if (value) stop()
    }

    /** Pre-warms Google TTS engine off the main thread so Start navigation has ZERO UI lag. */
    fun warmUp(context: Context) {
        val ctx = context.applicationContext
        appCtx = ctx
        if (ready || initializing) return
        bgScope.launch { initEngine(ctx, preferGoogle = true) }
    }

    private fun initEngine(context: Context, preferGoogle: Boolean) {
        initializing = true
        val hasGoogleTts = preferGoogle && runCatching {
            context.packageManager.getPackageInfo(GOOGLE_TTS_PKG, 0)
        }.isSuccess

        var created: TextToSpeech? = null
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS && created != null) {
                configureVoice(created!!)
                tts = created
                ready = true
                initializing = false
                val queued = pendingSpeech
                pendingSpeech = null
                if (!queued.isNullOrBlank() && !muted) {
                    speakNow(queued)
                }
            } else if (hasGoogleTts) {
                // Fallback to system default TTS if Google engine refused binding
                runCatching { created?.shutdown() }
                initEngine(context, preferGoogle = false)
            } else {
                initializing = false
                Log.w(TAG, "TTS init failed status=$status")
            }
        }

        created = runCatching {
            if (hasGoogleTts) TextToSpeech(context, listener, GOOGLE_TTS_PKG)
            else TextToSpeech(context, listener)
        }.getOrElse {
            initializing = false
            null
        }
    }

    private fun configureVoice(engine: TextToSpeech) {
        val viLocale = Locale("vi", "VN")
        runCatching { engine.setAudioAttributes(navAudioAttrs) }
        runCatching { engine.language = viLocale }
        runCatching { engine.setSpeechRate(1.02f) }
        runCatching { engine.setPitch(1.0f) }

        // Prefer Google's natural Vietnamese voice (offline high-quality or network voice)
        runCatching {
            val viVoices = engine.voices
                ?.filter { it.locale.language.equals("vi", ignoreCase = true) && !it.isNetworkConnectionRequired }
                .orEmpty()
                .ifEmpty {
                    engine.voices?.filter { it.locale.language.equals("vi", ignoreCase = true) }.orEmpty()
                }
            val best = viVoices.maxByOrNull { it.quality }
            if (best != null) engine.voice = best
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = abandonDuckFocus()
            @Deprecated("Deprecated in Android API")
            override fun onError(utteranceId: String?) = abandonDuckFocus()
            override fun onError(utteranceId: String?, errorCode: Int) = abandonDuckFocus()
        })
    }

    /** Speaks a Vietnamese navigation instruction immediately (ducks music gently while speaking). */
    fun speak(context: Context, text: String) {
        if (muted || text.isBlank()) return
        val ctx = context.applicationContext
        appCtx = ctx
        if (!ready) {
            pendingSpeech = text
            if (!initializing) initEngine(ctx, preferGoogle = true)
            return
        }
        speakNow(text)
    }

    private fun speakNow(text: String) {
        val engine = tts ?: return
        val vol = Prefs.navVoiceVolume.value.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        requestDuckFocus()
        // If phone media stream is currently muted while nav voice volume is high, gently raise stream so user hears Google!
        val am = appCtx?.getSystemService(AudioManager::class.java)
        if (am != null) {
            runCatching {
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                val minWanted = (vol * max * 0.65f).roundToInt().coerceAtLeast(1)
                if (cur == 0 && vol >= 0.2f) {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, minWanted, 0)
                }
            }
        }
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol)
        }
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "everest_nav_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        pendingSpeech = null
        runCatching { tts?.stop() }
        abandonDuckFocus()
    }

    private fun requestDuckFocus() {
        val am = appCtx?.getSystemService(AudioManager::class.java) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(navAudioAttrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
            }
        }
    }

    private fun abandonDuckFocus() {
        val am = appCtx?.getSystemService(AudioManager::class.java) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            }
        }
    }
}
