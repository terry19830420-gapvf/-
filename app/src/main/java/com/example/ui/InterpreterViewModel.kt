package com.example.ui

import android.app.Application
import android.content.Intent
import android.provider.Settings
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
import com.example.data.model.SpeechState
import com.example.data.model.VietnameseDialect
import com.example.data.model.VoiceDiagnostics
import com.example.data.repository.InterpreterRepository
import com.example.data.speech.SpeechRecognizerController
import com.example.data.speech.TextToSpeechController
import com.example.data.translator.OfflineTranslatorManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val translatorManager = OfflineTranslatorManager()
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
    )

    val messages: StateFlow<List<ConversationMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val phrases: StateFlow<List<PhrasebookEntity>> = repository.phrases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val modelStatus: StateFlow<OfflineModelStatus> = repository.modelStatus
    val speechState: StateFlow<SpeechState> = speechController.speechState
    val speakingUtteranceId: StateFlow<String?> = ttsController.speakingUtteranceId
    val voiceDiagnostics: StateFlow<VoiceDiagnostics> = ttsController.diagnostics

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
            translatorManager.refreshModelStatus()
        }
    }

    fun refreshStatus() {
        ttsController.refreshDiagnostics()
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

    fun cancelListening() {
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
        viewModelScope.launch {
            speechController.setTranslating(sourceLanguage, text)
            val result = translatorManager.translate(
                rawText = text,
                sourceLanguage = sourceLanguage,
                useTaiwanTerms = currentSettings.useTaiwanTerms,
                vietnameseDialect = currentSettings.vietnameseDialect,
                autoDownloadIfMissing = true,
                requireWifi = currentSettings.requireWifiForDownload,
            )

            result.onSuccess { translated ->
                speechController.setIdle()
                val entityId = repository.saveMessage(
                    sourceLanguage = sourceLanguage,
                    sourceText = text,
                    translatedText = translated,
                )
                val saved = ConversationMessageEntity(
                    id = entityId,
                    sourceLangCode = sourceLanguage.code,
                    targetLangCode = sourceLanguage.opposite().code,
                    sourceText = text,
                    translatedText = translated,
                )
                if (sourceLanguage == InterpretLanguage.ZH_TW) {
                    _lastFaceToFaceZh.value = saved
                } else {
                    _lastFaceToFaceVi.value = saved
                }

                val shouldSpeak = autoSpeakOverride ?: currentSettings.autoSpeak
                if (shouldSpeak && translated.isNotBlank()) {
                    val targetLang = sourceLanguage.opposite()
                    ttsController.speak(
                        text = translated,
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
                _toastEvent.tryEmit(err.localizedMessage ?: "翻譯失敗，請確認已下載離線語言包")
                if (modelStatus.value !is OfflineModelStatus.Ready) {
                    _showModelDialog.value = true
                }
            }
        }
    }

    fun speakMessage(text: String, language: InterpretLanguage, key: String) {
        if (speakingUtteranceId.value == key) {
            ttsController.stop()
            return
        }
        ttsController.speak(
            text = text,
            language = language,
            speechRate = settings.value.speechRate,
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
            _toastEvent.tryEmit(if (nowStarred) "已加入常用語收藏" else "已從收藏移除")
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
            _toastEvent.tryEmit("已刪除自訂常用語")
        }
    }

    fun downloadOfflineModels() {
        viewModelScope.launch {
            val res = translatorManager.downloadModels(requireWifi = settings.value.requireWifiForDownload)
            res.onSuccess {
                _toastEvent.tryEmit("離線翻譯包下載完成，現在可無網路使用！")
            }.onFailure { err ->
                _toastEvent.tryEmit(err.localizedMessage ?: "下載失敗，請檢查網路")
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
        speechController.destroy()
        ttsController.shutdown()
        translatorManager.close()
        super.onCleared()
    }
}
