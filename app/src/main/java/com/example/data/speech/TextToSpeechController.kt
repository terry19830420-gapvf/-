package com.example.data.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.model.InterpretLanguage
import com.example.data.model.VoiceDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class TextToSpeechController(
    private val context: Context,
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pendingCallback: (() -> Unit)? = null

    private val _speakingUtteranceId = MutableStateFlow<String?>(null)
    val speakingUtteranceId: StateFlow<String?> = _speakingUtteranceId.asStateFlow()

    private val _diagnostics = MutableStateFlow(
        VoiceDiagnostics(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context),
        )
    )
    val diagnostics: StateFlow<VoiceDiagnostics> = _diagnostics.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        ready = (status == TextToSpeech.SUCCESS)
        if (ready) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _speakingUtteranceId.value = utteranceId
                }

                override fun onDone(utteranceId: String?) {
                    if (_speakingUtteranceId.value == utteranceId) {
                        _speakingUtteranceId.value = null
                    }
                    val cb = pendingCallback
                    pendingCallback = null
                    if (cb != null) mainHandler.post(cb)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (_speakingUtteranceId.value == utteranceId) {
                        _speakingUtteranceId.value = null
                    }
                    pendingCallback = null
                }
            })
        }
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        val engine = tts
        val zhAvailable = if (ready && engine != null) {
            engine.isLanguageAvailable(Locale.TAIWAN) >= TextToSpeech.LANG_AVAILABLE ||
                engine.isLanguageAvailable(Locale.TRADITIONAL_CHINESE) >= TextToSpeech.LANG_AVAILABLE
        } else {
            false
        }
        val viAvailable = if (ready && engine != null) {
            engine.isLanguageAvailable(Locale.forLanguageTag("vi-VN")) >= TextToSpeech.LANG_AVAILABLE
        } else {
            false
        }
        val zhOffline = if (ready && engine != null) {
            runCatching {
                engine.voices?.any {
                    it.locale.language == "zh" &&
                        (it.locale.country.equals("TW", ignoreCase = true) ||
                            it.locale.script.equals("Hant", ignoreCase = true)) &&
                        !it.isNetworkConnectionRequired
                } ?: false
            }.getOrDefault(false)
        } else {
            false
        }
        val viOffline = if (ready && engine != null) {
            runCatching {
                engine.voices?.any {
                    it.locale.language == "vi" && !it.isNetworkConnectionRequired
                } ?: false
            }.getOrDefault(false)
        } else {
            false
        }

        val viVoices = if (ready && engine != null) {
            runCatching {
                engine.voices
                    ?.filter { it.locale.language == "vi" }
                    ?.sortedWith(compareBy<android.speech.tts.Voice> { it.isNetworkConnectionRequired }.thenBy { it.name })
                    ?.mapIndexed { index, voice ->
                        val offlineTag = if (!voice.isNetworkConnectionRequired) "離線" else "連線"
                        val shortName = voice.name.substringAfterLast("-").take(14).ifBlank { "聲線 ${index + 1}" }
                        com.example.data.model.TtsVoiceOption(
                            name = voice.name,
                            displayLabel = "越南語聲線 ${index + 1}（$shortName · $offlineTag）",
                            isOffline = !voice.isNetworkConnectionRequired,
                        )
                    } ?: emptyList()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        _diagnostics.value = VoiceDiagnostics(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context),
            ttsInitialized = ready,
            zhTwTtsAvailable = zhAvailable,
            viVnTtsAvailable = viAvailable,
            zhTwTtsInstalledOffline = zhOffline,
            viVnTtsInstalledOffline = viOffline,
            availableViVoices = viVoices,
        )
    }

    fun speak(
        text: String,
        language: InterpretLanguage,
        speechRate: Float = 1.0f,
        utteranceKey: String = UUID.randomUUID().toString(),
        preferredViVoiceName: String = "",
        onDone: (() -> Unit)? = null,
    ) {
        val engine = tts ?: return
        if (!ready || text.isBlank()) {
            onDone?.invoke()
            return
        }

        val targetLocale = when (language) {
            InterpretLanguage.ZH_TW -> {
                if (engine.isLanguageAvailable(Locale.TAIWAN) >= TextToSpeech.LANG_AVAILABLE) {
                    Locale.TAIWAN
                } else {
                    Locale.TRADITIONAL_CHINESE
                }
            }
            InterpretLanguage.VI_VN -> Locale.forLanguageTag("vi-VN")
        }

        engine.language = targetLocale
        // Respect user-selected Vietnamese voice if installed, otherwise prefer offline voice
        runCatching {
            val voices = engine.voices
            val chosen = if (language == InterpretLanguage.VI_VN && preferredViVoiceName.isNotBlank()) {
                voices?.firstOrNull { it.name == preferredViVoiceName }
            } else {
                null
            }
            val bestOfflineVoice = chosen ?: voices?.firstOrNull { voice ->
                voice.locale.language == targetLocale.language &&
                    (targetLocale.language != "zh" ||
                        voice.locale.country.equals("TW", ignoreCase = true)) &&
                    !voice.isNetworkConnectionRequired
            }
            if (bestOfflineVoice != null) {
                engine.voice = bestOfflineVoice
            }
        }
        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.4f))
        pendingCallback = onDone
        _speakingUtteranceId.value = utteranceKey
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceKey)
    }

    fun stop() {
        pendingCallback = null
        _speakingUtteranceId.value = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        pendingCallback = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }
}
