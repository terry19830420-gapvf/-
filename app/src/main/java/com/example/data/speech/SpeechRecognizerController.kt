package com.example.data.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.model.InterpretLanguage
import com.example.data.model.SpeechState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpeechRecognizerController(
    private val context: Context,
    private val onFinalResult: (InterpretLanguage, String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var activeLanguage: InterpretLanguage? = null
    private var lastPartialText: String = ""

    private val _speechState = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(language: InterpretLanguage) {
        mainHandler.post {
            if (!isAvailable) {
                _speechState.value = SpeechState.Error(
                    message = "此裝置尚未啟用系統語音辨識，請改用鍵盤輸入或安裝 Google 語音服務。",
                    language = language,
                    canOpenVoiceSettings = true,
                )
                return@post
            }

            destroyInternal()
            activeLanguage = language
            lastPartialText = ""

            val speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = speechRecognizer
            speechRecognizer.setRecognitionListener(createListener(language))

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }

            _speechState.value = SpeechState.Listening(language = language)
            runCatching {
                speechRecognizer.startListening(intent)
            }.onFailure {
                _speechState.value = SpeechState.Error(
                    message = "無法啟動麥克風辨識，請重試或使用文字輸入。",
                    language = language,
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
        }
    }

    fun cancel() {
        mainHandler.post {
            runCatching { recognizer?.cancel() }
            destroyInternal()
            _speechState.value = SpeechState.Idle
        }
    }

    fun clearError() {
        if (_speechState.value is SpeechState.Error) {
            _speechState.value = SpeechState.Idle
        }
    }

    fun setTranslating(language: InterpretLanguage, sourceText: String) {
        _speechState.value = SpeechState.Translating(language, sourceText)
    }

    fun setIdle() {
        _speechState.value = SpeechState.Idle
    }

    fun destroy() {
        mainHandler.post {
            destroyInternal()
        }
    }

    private fun destroyInternal() {
        runCatching {
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun createListener(language: InterpretLanguage) = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _speechState.value = SpeechState.Listening(language = language, partialText = lastPartialText)
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val current = _speechState.value
            if (current is SpeechState.Listening) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _speechState.value = current.copy(rmsLevel = normalized)
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            if (error == SpeechRecognizer.ERROR_NO_MATCH && lastPartialText.isNotBlank()) {
                val recovered = lastPartialText
                lastPartialText = ""
                onFinalResult(language, recovered)
                return
            }

            val (msg, openSettings) = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "麥克風錄音發生錯誤，請確認其他 App 未佔用。" to false
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "請先授予麥克風權限。" to false
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "離線語音包尚未下載，請在「離線設定」下載 ${language.displayName} 語音包。" to true
                SpeechRecognizer.ERROR_NO_MATCH -> if (language == InterpretLanguage.ZH_TW) {
                    "沒有聽清楚，請再說一次。" to false
                } else {
                    "Chưa nghe rõ, vui lòng nói lại." to false
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "辨識引擎忙碌中，請稍後再試。" to false
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "未偵測到語音輸入。" to false
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "尚未安裝 ${language.displayName} 離線語音包，請前往語音設定下載。" to true
                else -> "語音辨識暫時不可用（錯誤碼 $error），可改用鍵盤輸入。" to false
            }

            _speechState.value = SpeechState.Error(
                message = msg,
                language = language,
                canOpenVoiceSettings = openSettings,
            )
            destroyInternal()
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty().ifEmpty { lastPartialText.trim() }
            lastPartialText = ""
            destroyInternal()
            if (best.isNotEmpty()) {
                onFinalResult(language, best)
            } else {
                _speechState.value = SpeechState.Idle
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                lastPartialText = partial
                val current = _speechState.value
                if (current is SpeechState.Listening) {
                    _speechState.value = current.copy(partialText = partial)
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
