package com.everest.box.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.everest.box.core.AppCatalog
import com.everest.box.core.Permissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface VoiceUiState {
    data object Idle : VoiceUiState
    data class Listening(val partialText: String = "", val rmsDb: Float = 0f) : VoiceUiState
    data class Done(val spokenText: String, val feedback: String, val success: Boolean) : VoiceUiState
}

/**
 * Manages live Vietnamese speech recognition and immediately dispatches the recognized
 * command to [VoiceCommandParser] + [AppSearchExecutor]. Works from both the phone UI
 * and the Android Auto car screen.
 */
object VoiceController {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var resultCallback: ((String) -> Unit)? = null

    private val _state = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    fun startListening(context: Context, onFeedback: ((String) -> Unit)? = null) {
        val appCtx = context.applicationContext
        main.post {
            resultCallback = onFeedback
            if (!Permissions.hasMicrophonePermission(appCtx)) {
                val msg = "Hãy cấp quyền Micro để dùng giọng nói"
                _state.value = VoiceUiState.Done("", msg, success = false)
                onFeedback?.invoke(msg)
                return@post
            }
            if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
                val msg = "Thiết bị chưa bật dịch vụ nhận diện giọng nói (Google)"
                _state.value = VoiceUiState.Done("", msg, success = false)
                onFeedback?.invoke(msg)
                return@post
            }

            destroyInternal()
            val sr = SpeechRecognizer.createSpeechRecognizer(appCtx)
            recognizer = sr
            _state.value = VoiceUiState.Listening()

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onEndOfSpeech() = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val cur = _state.value
                    if (cur is VoiceUiState.Listening) {
                        _state.value = cur.copy(rmsDb = rmsdB.coerceIn(0f, 12f))
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        val cur = _state.value
                        val rms = (cur as? VoiceUiState.Listening)?.rmsDb ?: 0f
                        _state.value = VoiceUiState.Listening(partialText = text, rmsDb = rms)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val candidates = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    destroyInternal()
                    handleHypotheses(appCtx, candidates)
                }

                override fun onError(error: Int) {
                    destroyInternal()
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Chưa nghe rõ lệnh, hãy nói lại"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Cần kết nối mạng để nhận diện giọng nói"
                        SpeechRecognizer.ERROR_AUDIO -> "Không truy cập được micro"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Chưa cấp quyền Micro"
                        else -> "Không nhận diện được giọng nói (mã $error)"
                    }
                    _state.value = VoiceUiState.Done("", msg, success = false)
                    resultCallback?.invoke(msg)
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }
            runCatching { sr.startListening(intent) }.onFailure {
                destroyInternal()
                val msg = "Không khởi động được nhận diện giọng nói"
                _state.value = VoiceUiState.Done("", msg, success = false)
                resultCallback?.invoke(msg)
            }
        }
    }

    /** Executes a typed or spoken command string directly (also useful for quick voice presets/tests). */
    fun runCommandText(context: Context, text: String, onFeedback: ((String) -> Unit)? = null) {
        val appCtx = context.applicationContext
        main.post {
            resultCallback = onFeedback
            handleHypotheses(appCtx, listOf(text.trim()).filter { it.isNotEmpty() })
        }
    }

    fun stopListening() {
        main.post {
            recognizer?.stopListening()
        }
    }

    fun reset() {
        main.post {
            destroyInternal()
            _state.value = VoiceUiState.Idle
        }
    }

    private fun handleHypotheses(context: Context, hypotheses: List<String>) {
        if (hypotheses.isEmpty()) {
            val msg = "Chưa nghe thấy lệnh nào"
            _state.value = VoiceUiState.Done("", msg, success = false)
            resultCallback?.invoke(msg)
            return
        }
        val installed = AppCatalog.installedApps(context)
        val best = VoiceCommandParser.parseBest(hypotheses, installed)
        if (best == null) {
            val spoken = hypotheses.first()
            val msg = "Chưa hiểu lệnh \"$spoken\". Ví dụ: \"Mở bài Sơn Tùng trên YouTube\""
            _state.value = VoiceUiState.Done(spoken, msg, success = false)
            resultCallback?.invoke(msg)
            return
        }
        val (matchedSpoken, action) = best
        val res = AppSearchExecutor.execute(context, action)
        val (msg, ok) = when (res) {
            is VoiceExecutionResult.Success -> res.message to true
            is VoiceExecutionResult.Partial -> res.message to true
            is VoiceExecutionResult.Error -> res.message to false
        }
        _state.value = VoiceUiState.Done(matchedSpoken, msg, success = ok)
        resultCallback?.invoke(msg)
    }

    private fun destroyInternal() {
        recognizer?.let {
            runCatching { it.cancel() }
            runCatching { it.destroy() }
        }
        recognizer = null
    }
}
