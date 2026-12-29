package com.example.data.repository

import com.example.data.local.ConversationDao
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.PhrasebookDao
import com.example.data.local.PhrasebookEntity
import com.example.data.local.SeedPhrases
import com.example.data.local.SettingsDataStore
import com.example.data.model.AppSettings
import com.example.data.model.DisplayScale
import com.example.data.model.InterpretLanguage
import com.example.data.model.OfflineModelStatus
import com.example.data.translator.OfflineTranslatorManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class InterpreterRepository(
    private val conversationDao: ConversationDao,
    private val phrasebookDao: PhrasebookDao,
    private val settingsDataStore: SettingsDataStore,
    val translatorManager: OfflineTranslatorManager,
) {
    val messages: Flow<List<ConversationMessageEntity>> = conversationDao.observeAll()
    val phrases: Flow<List<PhrasebookEntity>> = phrasebookDao.observeAll()
    val settings: Flow<AppSettings> = settingsDataStore.settingsFlow
    val modelStatus: StateFlow<OfflineModelStatus> = translatorManager.modelStatus
    val hasShownFirstLaunchSetup: Flow<Boolean> = settingsDataStore.hasShownFirstLaunchSetup

    suspend fun ensureSeedPhrases() {
        if (phrasebookDao.count() == 0) {
            phrasebookDao.insertAll(SeedPhrases.defaultPhrases)
        }
    }

    suspend fun saveMessage(
        sourceLanguage: InterpretLanguage,
        sourceText: String,
        translatedText: String,
        translationSource: com.example.data.model.TranslationSource = com.example.data.model.TranslationSource.OFFLINE,
    ): Long {
        val entity = ConversationMessageEntity(
            sourceLangCode = sourceLanguage.code,
            targetLangCode = sourceLanguage.opposite().code,
            sourceText = sourceText,
            translatedText = translatedText,
            translationSource = translationSource.key,
        )
        return conversationDao.insert(entity)
    }

    suspend fun toggleMessageStar(message: ConversationMessageEntity): Boolean {
        val newState = !message.isStarred
        conversationDao.setStarred(message.id, newState)
        val zh = if (message.sourceLangCode == InterpretLanguage.ZH_TW.code) {
            message.sourceText
        } else {
            message.translatedText
        }
        val vi = if (message.sourceLangCode == InterpretLanguage.VI_VN.code) {
            message.sourceText
        } else {
            message.translatedText
        }
        val existing = phrasebookDao.findExact(zh, vi)
        if (newState) {
            if (existing != null) {
                phrasebookDao.setStarred(existing.id, true)
            } else {
                phrasebookDao.insert(
                    PhrasebookEntity(
                        categoryKey = "daily",
                        zhTwText = zh,
                        viText = vi,
                        note = "從口譯紀錄收藏",
                        isStarred = true,
                        isCustom = true,
                    )
                )
            }
        } else if (existing != null) {
            phrasebookDao.setStarred(existing.id, false)
        }
        return newState
    }

    suspend fun deleteMessage(id: Long) = conversationDao.deleteById(id)

    suspend fun clearHistory() = conversationDao.clearAll()

    suspend fun togglePhraseStar(phrase: PhrasebookEntity) {
        phrasebookDao.setStarred(phrase.id, !phrase.isStarred)
    }

    suspend fun addCustomPhrase(categoryKey: String, zhTw: String, vi: String, note: String) {
        phrasebookDao.insert(
            PhrasebookEntity(
                categoryKey = categoryKey,
                zhTwText = zhTw.trim(),
                viText = vi.trim(),
                note = note.trim(),
                isStarred = true,
                isCustom = true,
            )
        )
    }

    suspend fun deletePhrase(id: Long) = phrasebookDao.deleteById(id)

    suspend fun setAutoSpeak(enabled: Boolean) = settingsDataStore.setAutoSpeak(enabled)
    suspend fun setContinuousMode(enabled: Boolean) = settingsDataStore.setContinuousMode(enabled)
    suspend fun setUseTaiwanTerms(enabled: Boolean) = settingsDataStore.setUseTaiwanTerms(enabled)
    suspend fun setRequireWifi(enabled: Boolean) = settingsDataStore.setRequireWifi(enabled)
    suspend fun setSpeechRate(rate: Float) = settingsDataStore.setSpeechRate(rate)
    suspend fun setDisplayScale(scale: DisplayScale) = settingsDataStore.setDisplayScale(scale)
    suspend fun setVietnameseDialect(dialect: com.example.data.model.VietnameseDialect) =
        settingsDataStore.setVietnameseDialect(dialect)
    suspend fun setPreferredViVoiceName(name: String) =
        settingsDataStore.setPreferredViVoiceName(name)
    suspend fun markFirstLaunchSetupShown() =
        settingsDataStore.markFirstLaunchSetupShown()
}
