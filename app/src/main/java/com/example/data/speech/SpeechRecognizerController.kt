package com.example.data.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.model.InterpretLanguage
import com.example.data.model.PackStatus
import com.example.data.model.SpeechState
import com.example.data.translator.TaiwanMandarinConverter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class SpeechRecognizerController(
    private val context: Context,
    private val onFinalResult: (InterpretLanguage, String) -> Unit,
    private val onOnlineFallbackNotice: (InterpretLanguage) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var downloadRecognizer: SpeechRecognizer? = null
    private var activeLanguage: InterpretLanguage? = null
    private var lastPartialText: String = ""
    private var retriedWithoutOfflineFlag: Boolean = false
    private var usingOnlineFallbackNow: Boolean = false

    private val _speechState = MutableStateFlow<SpeechState>(SpeechState.Idle)
    val speechState: StateFlow<SpeechState> = _speechState.asStateFlow()

    private val _zhSpeechPackStatus = MutableStateFlow<PackStatus>(PackStatus.Unknown)
    val zhSpeechPackStatus: StateFlow<PackStatus> = _zhSpeechPackStatus.asStateFlow()

    private val _viSpeechPackStatus = MutableStateFlow<PackStatus>(PackStatus.Unknown)
    val viSpeechPackStatus: StateFlow<PackStatus> = _viSpeechPackStatus.asStateFlow()

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    val supportsInAppModelDownload: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun statusFlowFor(language: InterpretLanguage): MutableStateFlow<PackStatus> =
        when (language) {
            InterpretLanguage.ZH_TW -> _zhSpeechPackStatus
            InterpretLanguage.VI_VN -> _viSpeechPackStatus
        }

    private fun buildIntent(language: InterpretLanguage, preferOffline: Boolean): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
    }

    /**
     * Checks whether the on-device speech recognition pack for [language]
     * is already installed on Android 13+ (API 33+).
     */
    fun checkSpeechPacks() {
        checkSpeechPack(InterpretLanguage.ZH_TW)
        checkSpeechPack(InterpretLanguage.VI_VN)
    }

    fun checkSpeechPack(language: InterpretLanguage) {
        val flow = statusFlowFor(language)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            flow.value = PackStatus.Unsupported
            return
        }
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            flow.value = PackStatus.Unsupported
            return
        }
        flow.value = PackStatus.Checking
        mainHandler.post {
            runCatching {
                val checker = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                checker.checkRecognitionSupport(
                    buildIntent(language, preferOffline = true),
                    ContextCompat.getMainExecutor(context),
                    object : RecognitionSupportCallback {
                        override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                            val installed = recognitionSupport.installedOnDeviceLanguages
                            val pending = recognitionSupport.pendingOnDeviceLanguages
                            val supported = recognitionSupport.supportedOnDeviceLanguages
                            val targetPrefix = when (language) {
                                InterpretLanguage.ZH_TW -> "zh"
                                InterpretLanguage.VI_VN -> "vi"
                            }
                            val matchesLang: (String) -> Boolean = { tag ->
                                tag.equals(language.bcp47Tag, ignoreCase = true) ||
                                    (language == InterpretLanguage.ZH_TW &&
                                        tag.contains("zh", ignoreCase = true) &&
                                        (tag.contains("TW", ignoreCase = true) ||
                                            tag.contains("Hant", ignoreCase = true))) ||
                                    (language == InterpretLanguage.VI_VN &&
                                        tag.startsWith(targetPrefix, ignoreCase = true))
                            }

                            flow.value = when {
                                installed.any(matchesLang) -> PackStatus.Installed
                                pending.any(matchesLang) -> PackStatus.Scheduled
                                supported.any(matchesLang) -> PackStatus.NotInstalled
                                else -> PackStatus.NotInstalled
                            }
                            runCatching { checker.destroy() }
                        }

                        override fun onError(error: Int) {
                            flow.value = PackStatus.Unknown
                            runCatching { checker.destroy() }
                        }
                    },
                )
            }.onFailure {
                flow.value = PackStatus.Unsupported
            }
        }
    }

    /**
     * Triggers the official Android in-app offline speech recognition pack download.
     * On API 34+, reports live progress via [ModelDownloadListener].
     * On API 33, triggers system download without live percentage.
     */
    suspend fun downloadSpeechPack(language: InterpretLanguage): Boolean {
        val flow = statusFlowFor(language)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            flow.value = PackStatus.Unsupported
            return false
        }
        val canOnDevice = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        if (!canOnDevice && !isAvailable) {
            flow.value = PackStatus.Unsupported
            return false
        }

        return suspendCancellableCoroutine { continuation ->
            mainHandler.post {
                runCatching {
                    runCatching { downloadRecognizer?.destroy() }
                    val client = if (canOnDevice) {
                        SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                    } else {
                        SpeechRecognizer.createSpeechRecognizer(context)
                    }
                    downloadRecognizer = client
                    val intent = buildIntent(language, preferOffline = true)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        flow.value = PackStatus.Downloading(percent = 0)
                        client.triggerModelDownload(
                            intent,
                            ContextCompat.getMainExecutor(context),
                            object : ModelDownloadListener {
                                override fun onProgress(completedPercent: Int) {
                                    flow.value = PackStatus.Downloading(percent = completedPercent.coerceIn(0, 100))
                                }

                                override fun onSuccess() {
                                    flow.value = PackStatus.Installed
                                    runCatching { client.destroy() }
                                    if (continuation.isActive) continuation.resume(true)
                                }

                                override fun onScheduled() {
                                    flow.value = PackStatus.Scheduled
                                    runCatching { client.destroy() }
                                    if (continuation.isActive) continuation.resume(true)
                                }

                                override fun onError(error: Int) {
                                    val msg = when (error) {
                                        SpeechRecognizer.ERROR_NETWORK,
                                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "網路不穩，無法下載 ${language.displayName} 語音包"
                                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "此語音引擎暫不支援直接下載 ${language.displayName}，請點「開啟系統下載頁」"
                                        else -> "下載 ${language.displayName} 失敗（代碼 $error），請改從系統設定下載"
                                    }
                                    flow.value = PackStatus.Failed(msg)
                                    runCatching { client.destroy() }
                                    if (continuation.isActive) continuation.resume(false)
                                }
                            },
                        )
                    } else {
                        // API 33: fire-and-forget download trigger
                        client.triggerModelDownload(intent)
                        flow.value = PackStatus.Scheduled
                        if (continuation.isActive) continuation.resume(true)
                    }
                }.onFailure { err ->
                    flow.value = PackStatus.Failed(
                        err.localizedMessage ?: "無法啟動系統語音包下載"
                    )
                    if (continuation.isActive) continuation.resume(false)
                }
            }
        }
    }

    fun startListening(language: InterpretLanguage) {
        retriedWithoutOfflineFlag = false
        val packInstalled = statusFlowFor(language).value is PackStatus.Installed
        startListeningInternal(language = language, preferOffline = packInstalled)
    }

    private fun startListeningInternal(language: InterpretLanguage, preferOffline: Boolean) {
        mainHandler.post {
            if (!isAvailable) {
                _speechState.value = SpeechState.Error(
                    message = "此裝置尚未啟用系統語音辨識，請改用打字或安裝 Google 語音服務。",
                    language = language,
                    canOpenVoiceSettings = true,
                    canDownloadSpeechPack = false,
                )
                return@post
            }

            destroyInternal()
            activeLanguage = language
            lastPartialText = ""
            usingOnlineFallbackNow = !preferOffline && statusFlowFor(language).value !is PackStatus.Installed

            val speechRecognizer = if (
                preferOffline &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            recognizer = speechRecognizer
            speechRecognizer.setRecognitionListener(createListener(language, preferOffline))

            val intent = buildIntent(language, preferOffline = preferOffline)
            _speechState.value = SpeechState.Listening(
                language = language,
                usingOnlineFallback = usingOnlineFallbackNow,
            )

            runCatching {
                speechRecognizer.startListening(intent)
            }.onFailure {
                if (preferOffline && !retriedWithoutOfflineFlag) {
                    retriedWithoutOfflineFlag = true
                    startListeningInternal(language, preferOffline = false)
                } else {
                    _speechState.value = SpeechState.Error(
                        message = "無法啟動麥克風辨識，請重試或使用打字輸入。",
                        language = language,
                    )
                }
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
            runCatching { downloadRecognizer?.destroy() }
            downloadRecognizer = null
        }
    }

    private fun destroyInternal() {
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun createListener(language: InterpretLanguage, usedPreferOffline: Boolean) =
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _speechState.value = SpeechState.Listening(
                    language = language,
                    partialText = lastPartialText,
                    usingOnlineFallback = usingOnlineFallbackNow,
                )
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

                // Auto-fallback to standard online/system recognition if offline pack is missing!
                val isMissingOfflinePack = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                    error == SpeechRecognizer.ERROR_NETWORK ||
                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT

                if (usedPreferOffline && isMissingOfflinePack && !retriedWithoutOfflineFlag) {
                    retriedWithoutOfflineFlag = true
                    statusFlowFor(language).value = PackStatus.NotInstalled
                    onOnlineFallbackNotice(language)
                    startListeningInternal(language, preferOffline = false)
                    return
                }

                val (msg, openSettings, canDownload) = when (error) {
                    SpeechRecognizer.ERROR_AUDIO ->
                        Triple("麥克風錄音錯誤，請確認其他 App 未佔用。· Lỗi micro.", false, false)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        Triple("請先授予麥克風權限。· Vui lòng cấp quyền micro.", false, false)
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        Triple("尚未安裝 ${language.displayName} 離線語音包，可點下方下載或打字。· Chưa có gói giọng ngoại tuyến.", true, true)
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        Triple(
                            "沒有聽清楚，請再說一次。· Chưa nghe rõ, vui lòng nói lại.",
                            false,
                            false,
                        )
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        Triple("辨識引擎忙碌中，請稍後再試。· Hệ thống bận, thử lại sau.", false, false)
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        Triple("未偵測到語音輸入。· Chưa nghe thấy giọng nói.", false, false)
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        Triple("尚未安裝 ${language.displayName} 離線語音包，點下方安裝。· Chưa có gói giọng ngoại tuyến.", true, true)
                    else ->
                        Triple("語音辨識暫時不可用（$error），可改用打字。· Tạm lỗi nhận diện ($error).", false, false)
                }

                _speechState.value = SpeechState.Error(
                    message = msg,
                    language = language,
                    canOpenVoiceSettings = openSettings,
                    canDownloadSpeechPack = canDownload && supportsInAppModelDownload,
                )
                destroyInternal()
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val rawBest = matches?.firstOrNull()?.trim().orEmpty().ifEmpty { lastPartialText.trim() }
                val best = if (language == InterpretLanguage.ZH_TW && rawBest.isNotEmpty()) {
                    TaiwanMandarinConverter.toTaiwanTraditional(rawBest, useTaiwanTerms = true)
                } else {
                    rawBest
                }
                lastPartialText = ""
                destroyInternal()
                if (best.isNotEmpty()) {
                    onFinalResult(language, best)
                } else {
                    _speechState.value = SpeechState.Idle
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val rawPartial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                val partial = if (language == InterpretLanguage.ZH_TW && rawPartial.isNotEmpty()) {
                    TaiwanMandarinConverter.toTaiwanTraditional(rawPartial, useTaiwanTerms = true)
                } else {
                    rawPartial
                }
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
