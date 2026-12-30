package com.example.ui

import android.app.Application
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.PhrasebookEntity
import com.example.data.local.SettingsDataStore
import com.example.data.model.AppSettings
import com.example.data.model.DisplayScale
import com.example.data.model.InterpretLanguage
import com.example.data.model.OfflineModelStatus
import com.example.data.model.PackStatus
import com.example.data.model.SpeechState
import com.example.data.model.VietnameseDialect
import com.example.data.model.VoiceDiagnostics
import com.example.data.network.NetworkMonitor
import com.example.data.repository.InterpreterRepository
import com.example.data.speech.SpeechRecognizerController
import com.example.data.speech.TextToSpeechController
import com.example.data.translator.FirebaseAiTranslator
import com.example.data.translator.HybridTranslatorManager
import com.example.data.translator.OfflineTranslatorManager
import com.example.data.translator.SpokenPhraseHelper
import com.example.data.translator.TaiwanMandarinConverter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FullscreenPhraseData(
    val primaryText: String,
    val secondaryText: String,
    val language: InterpretLanguage,
)

class InterpreterViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    private val networkMonitor = NetworkMonitor(application)
    private val translatorManager = OfflineTranslatorManager()
    private val firebaseAiTranslator = FirebaseAiTranslator()
    private val hybridTranslator = HybridTranslatorManager(
        networkMonitor = networkMonitor,
        firebaseAiTranslator = firebaseAiTranslator,
        offlineTranslatorManager = translatorManager,
    )
    private val repository = InterpreterRepository(
        conversationDao = database.conversationDao(),
        phrasebookDao = database.phrasebookDao(),
        settingsDataStore = settingsStore,
        translatorManager = translatorManager,
    )

    private val ttsController = TextToSpeechController(application)
    private val speechController = SpeechRecognizerController(
        context = application,
        onFinalResult = { lang, text -> handleRecognizedSpeech(lang, text) },
        onOnlineFallbackNotice = { lang ->
            _toastEvent.tryEmit("尚未安裝 ${lang.displayName} 離線語音包，已先自動改用連線辨識")
        },
    )

    val messages: StateFlow<List<ConversationMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val phrases: StateFlow<List<PhrasebookEntity>> = repository.phrases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val modelStatus: StateFlow<OfflineModelStatus> = repository.modelStatus
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val lastAiStatus: StateFlow<String> = hybridTranslator.lastAiStatus
    val speechState: StateFlow<SpeechState> = speechController.speechState
    val zhSpeechPackStatus: StateFlow<PackStatus> = speechController.zhSpeechPackStatus
    val viSpeechPackStatus: StateFlow<PackStatus> = speechController.viSpeechPackStatus
    val speakingUtteranceId: StateFlow<String?> = ttsController.speakingUtteranceId
    val voiceDiagnostics: StateFlow<VoiceDiagnostics> = ttsController.diagnostics

    private val _isInstallingAll = MutableStateFlow(false)
    val isInstallingAll: StateFlow<Boolean> = _isInstallingAll.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    private val _isFaceToFaceMode = MutableStateFlow(false)
    val isFaceToFaceMode: StateFlow<Boolean> = _isFaceToFaceMode.asStateFlow()

    private val _fullscreenPhrase = MutableStateFlow<FullscreenPhraseData?>(null)
    val fullscreenPhrase: StateFlow<FullscreenPhraseData?> = _fullscreenPhrase.asStateFlow()

    private val _showModelDialog = MutableStateFlow(false)
    val showModelDialog: StateFlow<Boolean> = _showModelDialog.asStateFlow()

    private val _lastFaceToFaceZh = MutableStateFlow<ConversationMessageEntity?>(null)
    val lastFaceToFaceZh: StateFlow<ConversationMessageEntity?> = _lastFaceToFaceZh.asStateFlow()

    private val _lastFaceToFaceVi = MutableStateFlow<ConversationMessageEntity?>(null)
    val lastFaceToFaceVi: StateFlow<ConversationMessageEntity?> = _lastFaceToFaceVi.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeedPhrases()
            val shown = repository.hasShownFirstLaunchSetup.first()
            if (!shown) {
                _showModelDialog.value = true
                repository.markFirstLaunchSetupShown()
            }
            translatorManager.refreshModelStatus()
            speechController.checkSpeechPacks()
        }
    }

    fun refreshStatus() {
        ttsController.refreshDiagnostics()
        speechController.checkSpeechPacks()
        viewModelScope.launch {
            translatorManager.refreshModelStatus()
        }
    }

    fun startOrToggleListening(language: InterpretLanguage) {
        val current = speechState.value
        if (current is SpeechState.Listening && current.language == language) {
            speechController.stopListening()
            return
        }
        ttsController.stop()
        speechController.startListening(language)
    }

    private var activeTranslateJob: kotlinx.coroutines.Job? = null

    fun cancelListening() {
        activeTranslateJob?.cancel()
        activeTranslateJob = null
        speechController.cancel()
    }

    fun clearSpeechError() {
        speechController.clearError()
    }

    fun translateText(
        sourceLanguage: InterpretLanguage,
        rawText: String,
        autoSpeakOverride: Boolean? = null,
    ) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return
        handleRecognizedSpeech(
            sourceLanguage = sourceLanguage,
            text = cleaned,
            allowContinuousNext = false,
            autoSpeakOverride = autoSpeakOverride,
        )
    }

    private fun handleRecognizedSpeech(
        sourceLanguage: InterpretLanguage,
        text: String,
        allowContinuousNext: Boolean = true,
        autoSpeakOverride: Boolean? = null,
    ) {
        val currentSettings = settings.value
        val displaySourceText = if (sourceLanguage == InterpretLanguage.ZH_TW) {
            SpokenPhraseHelper.fixSpokenZhTypos(
                TaiwanMandarinConverter.toTaiwanTraditional(text, useTaiwanTerms = currentSettings.useTaiwanTerms)
            )
        } else {
            text
        }
        activeTranslateJob?.cancel()
        activeTranslateJob = viewModelScope.launch {
            try {
                speechController.setTranslating(sourceLanguage, displaySourceText)
                val result = hybridTranslator.translate(
                    rawText = displaySourceText,
                    sourceLanguage = sourceLanguage,
                    useTaiwanTerms = currentSettings.useTaiwanTerms,
                    vietnameseDialect = currentSettings.vietnameseDialect,
                    requireWifiForOfflineDownload = currentSettings.requireWifiForDownload,
                )

                result.onSuccess { translation ->
                    speechController.setIdle()
                    val entityId = repository.saveMessage(
                        sourceLanguage = sourceLanguage,
                        sourceText = displaySourceText,
                        translatedText = translation.text,
                        translationSource = translation.source,
                    )
                    val saved = ConversationMessageEntity(
                        id = entityId,
                        sourceLangCode = sourceLanguage.code,
                        targetLangCode = sourceLanguage.opposite().code,
                        sourceText = displaySourceText,
                        translatedText = translation.text,
                        translationSource = translation.source.key,
                    )
                    if (sourceLanguage == InterpretLanguage.ZH_TW) {
                        _lastFaceToFaceZh.value = saved
                    } else {
                        _lastFaceToFaceVi.value = saved
                    }

                    val shouldSpeak = autoSpeakOverride ?: currentSettings.autoSpeak
                    if (shouldSpeak && translation.text.isNotBlank()) {
                        val targetLang = sourceLanguage.opposite()
                        ttsController.speak(
                            text = translation.text,
                            language = targetLang,
                            speechRate = currentSettings.speechRate,
                            utteranceKey = "msg_$entityId",
                            preferredViVoiceName = currentSettings.preferredViVoiceName,
                            onDone = {
                                if (allowContinuousNext && currentSettings.continuousMode) {
                                    speechController.startListening(targetLang)
                                }
                            },
                        )
                    }
                }.onFailure { err ->
                    speechController.setIdle()
                    _toastEvent.tryEmit(err.localizedMessage ?: "目前無法完成翻譯，可先使用常用語或下載離線語言包")
                    if (modelStatus.value !is OfflineModelStatus.Ready) {
                        _showModelDialog.value = true
                    }
                }
            } finally {
                if (speechController.speechState.value is SpeechState.Translating) {
                    speechController.setIdle()
                }
            }
        }
    }

    fun speakMessage(
        text: String,
        language: InterpretLanguage,
        key: String,
        speechRateOverride: Float? = null,
    ) {
        if (speakingUtteranceId.value == key) {
            ttsController.stop()
            return
        }
        ttsController.speak(
            text = text,
            language = language,
            speechRate = speechRateOverride ?: settings.value.speechRate,
            utteranceKey = key,
            preferredViVoiceName = settings.value.preferredViVoiceName,
        )
    }

    fun stopSpeaking() {
        ttsController.stop()
    }

    fun toggleMessageStar(message: ConversationMessageEntity) {
        viewModelScope.launch {
            val nowStarred = repository.toggleMessageStar(message)
            _toastEvent.tryEmit(
                if (nowStarred) "已加入常用語收藏 · Đã lưu" else "已從收藏移除 · Đã bỏ lưu"
            )
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteMessage(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _lastFaceToFaceZh.value = null
            _lastFaceToFaceVi.value = null
            _toastEvent.tryEmit("已清除對話紀錄")
        }
    }

    fun togglePhraseStar(phrase: PhrasebookEntity) {
        viewModelScope.launch {
            repository.togglePhraseStar(phrase)
        }
    }

    fun addCustomPhrase(categoryKey: String, zhTw: String, vi: String, note: String) {
        if (zhTw.isBlank() || vi.isBlank()) return
        viewModelScope.launch {
            repository.addCustomPhrase(categoryKey, zhTw, vi, note)
            _toastEvent.tryEmit("已新增常用語")
        }
    }

    fun deletePhrase(id: Long) {
        viewModelScope.launch {
            repository.deletePhrase(id)
            _toastEvent.tryEmit("已刪除自訂常用語 · Đã xoá")
        }
    }

    fun downloadOfflineModels() {
        viewModelScope.launch {
            val res = translatorManager.downloadModels(requireWifi = settings.value.requireWifiForDownload)
            res.onSuccess {
                _toastEvent.tryEmit("離線備援翻譯包下載完成，無網路時也會自動接手！")
            }.onFailure { err ->
                _toastEvent.tryEmit(err.localizedMessage ?: "下載暫時失敗，稍後可再重試")
            }
        }
    }

    fun installSpeechPack(language: InterpretLanguage) {
        speechController.clearError()
        viewModelScope.launch {
            if (!speechController.supportsInAppModelDownload) {
                _toastEvent.tryEmit("此 Android 版本需從系統設定下載語音包")
                openVoiceSettings()
                return@launch
            }
            val ok = speechController.downloadSpeechPack(language)
            if (ok) {
                val status = if (language == InterpretLanguage.ZH_TW) {
                    zhSpeechPackStatus.value
                } else {
                    viSpeechPackStatus.value
                }
                if (status is PackStatus.Scheduled) {
                    _toastEvent.tryEmit("已送出 ${language.displayName} 離線語音包下載，系統會在背景自動安裝")
                } else {
                    _toastEvent.tryEmit("${language.displayName} 離線語音包安裝完成！")
                }
            } else {
                _toastEvent.tryEmit("無法直接觸發 ${language.displayName} 語音包下載，可點擊「語音輸入包」手動安裝")
            }
        }
    }

    fun installAllOfflinePacks() {
        if (_isInstallingAll.value) return
        speechController.clearError()
        viewModelScope.launch {
            _isInstallingAll.value = true
            try {
                // 1. ML Kit translation models (~60 MB)
                if (modelStatus.value !is OfflineModelStatus.Ready) {
                    translatorManager.downloadModels(requireWifi = settings.value.requireWifiForDownload)
                }
                // 2. Android 13+ in-app speech recognition packs
                if (speechController.supportsInAppModelDownload) {
                    if (zhSpeechPackStatus.value !is PackStatus.Installed) {
                        speechController.downloadSpeechPack(InterpretLanguage.ZH_TW)
                    }
                    if (viSpeechPackStatus.value !is PackStatus.Installed) {
                        speechController.downloadSpeechPack(InterpretLanguage.VI_VN)
                    }
                    _toastEvent.tryEmit("離線套件下載已啟動/完成！系統 TTS 朗讀包若有缺漏可再點「安裝朗讀語音」")
                } else {
                    _toastEvent.tryEmit("翻譯包已就緒；您的 Android 版本請再手動開啟系統語音包設定")
                    openVoiceSettings()
                }
            } finally {
                _isInstallingAll.value = false
            }
        }
    }

    fun openTtsInstaller() {
        val ctx = getApplication<Application>()
        val candidates = listOf(
            Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(ctx.packageManager) != null) {
                runCatching { ctx.startActivity(intent) }
                return
            }
        }
    }

    fun deleteOfflineModels() {
        viewModelScope.launch {
            translatorManager.deleteModels()
                .onSuccess { _toastEvent.tryEmit("已刪除離線翻譯模型") }
                .onFailure { _toastEvent.tryEmit(it.localizedMessage ?: "刪除失敗") }
        }
    }

    fun setAutoSpeak(enabled: Boolean) = viewModelScope.launch { repository.setAutoSpeak(enabled) }
    fun setContinuousMode(enabled: Boolean) = viewModelScope.launch { repository.setContinuousMode(enabled) }
    fun setUseTaiwanTerms(enabled: Boolean) = viewModelScope.launch { repository.setUseTaiwanTerms(enabled) }
    fun setRequireWifi(enabled: Boolean) = viewModelScope.launch { repository.setRequireWifi(enabled) }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { repository.setSpeechRate(rate) }
    fun setDisplayScale(scale: DisplayScale) = viewModelScope.launch { repository.setDisplayScale(scale) }

    fun setVietnameseDialect(dialect: VietnameseDialect) {
        viewModelScope.launch {
            repository.setVietnameseDialect(dialect)
            _toastEvent.tryEmit("已切換為${dialect.labelZh}（${dialect.regionHint}）")
        }
    }

    fun setPreferredViVoiceName(name: String) {
        viewModelScope.launch {
            repository.setPreferredViVoiceName(name)
        }
    }

    fun setFaceToFaceMode(open: Boolean) {
        _isFaceToFaceMode.value = open
        if (!open) {
            speechController.cancel()
        }
    }

    fun showFullscreenCard(primaryText: String, secondaryText: String, language: InterpretLanguage) {
        _fullscreenPhrase.value = FullscreenPhraseData(primaryText, secondaryText, language)
    }

    fun dismissFullscreenCard() {
        _fullscreenPhrase.value = null
    }

    fun setShowModelDialog(show: Boolean) {
        _showModelDialog.value = show
    }

    fun notifyMessage(message: String) {
        _toastEvent.tryEmit(message)
    }

    fun openVoiceSettings() {
        val ctx = getApplication<Application>()
        val candidates = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(ctx.packageManager) != null) {
                runCatching { ctx.startActivity(intent) }
                return
            }
        }
    }

    fun openTtsSettings() {
        val ctx = getApplication<Application>()
        val candidates = listOf(
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(ctx.packageManager) != null) {
                runCatching { ctx.startActivity(intent) }
                return
            }
        }
    }

    override fun onCleared() {
        networkMonitor.close()
        speechController.destroy()
        ttsController.shutdown()
        translatorManager.close()
        super.onCleared()
    }
}
