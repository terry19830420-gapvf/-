package com.example.data.translator

import com.example.data.model.InterpretLanguage
import com.example.data.model.OfflineModelStatus
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OfflineTranslatorManager {

    private val modelManager = RemoteModelManager.getInstance()
    private val zhModel = TranslateRemoteModel.Builder(TranslateLanguage.CHINESE).build()
    private val viModel = TranslateRemoteModel.Builder(TranslateLanguage.VIETNAMESE).build()

    private val zhToViTranslator: Translator by lazy {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.CHINESE)
            .setTargetLanguage(TranslateLanguage.VIETNAMESE)
            .build()
        Translation.getClient(options)
    }

    private val viToZhTranslator: Translator by lazy {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.VIETNAMESE)
            .setTargetLanguage(TranslateLanguage.CHINESE)
            .build()
        Translation.getClient(options)
    }

    private val _modelStatus = MutableStateFlow<OfflineModelStatus>(OfflineModelStatus.Checking)
    val modelStatus: StateFlow<OfflineModelStatus> = _modelStatus.asStateFlow()

    suspend fun refreshModelStatus() {
        _modelStatus.value = OfflineModelStatus.Checking
        runCatching {
            val models = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).awaitResult()
            val downloadedCodes = models.map { it.language }.toSet()
            val hasZh = downloadedCodes.contains(TranslateLanguage.CHINESE)
            val hasVi = downloadedCodes.contains(TranslateLanguage.VIETNAMESE)
            if (hasZh && hasVi) {
                OfflineModelStatus.Ready
            } else {
                OfflineModelStatus.NotDownloaded(hasChinese = hasZh, hasVietnamese = hasVi)
            }
        }.onSuccess { status ->
            _modelStatus.value = status
        }.onFailure { err ->
            _modelStatus.value = OfflineModelStatus.Error(
                err.localizedMessage ?: "無法檢查離線模型狀態"
            )
        }
    }

    suspend fun downloadModels(requireWifi: Boolean): Result<Unit> {
        _modelStatus.value = OfflineModelStatus.Downloading
        return runCatching {
            val conditions = DownloadConditions.Builder().apply {
                if (requireWifi) {
                    requireWifi()
                }
            }.build()

            zhToViTranslator.downloadModelIfNeeded(conditions).awaitResult()
            viToZhTranslator.downloadModelIfNeeded(conditions).awaitResult()
            _modelStatus.value = OfflineModelStatus.Ready
        }.onFailure { err ->
            _modelStatus.value = OfflineModelStatus.Error(
                err.localizedMessage ?: "離線翻譯模型暫時無法下載，稍後可再重試"
            )
        }
    }

    suspend fun deleteModels(): Result<Unit> {
        return runCatching {
            modelManager.deleteDownloadedModel(zhModel).awaitResult()
            modelManager.deleteDownloadedModel(viModel).awaitResult()
            _modelStatus.value = OfflineModelStatus.NotDownloaded(
                hasChinese = false,
                hasVietnamese = false,
            )
        }.onFailure { err ->
            _modelStatus.value = OfflineModelStatus.Error(
                err.localizedMessage ?: "刪除離線模型失敗"
            )
        }
    }

    suspend fun translate(
        rawText: String,
        sourceLanguage: InterpretLanguage,
        useTaiwanTerms: Boolean,
        vietnameseDialect: com.example.data.model.VietnameseDialect = com.example.data.model.VietnameseDialect.SOUTHERN,
        autoDownloadIfMissing: Boolean = true,
        requireWifi: Boolean = false,
    ): Result<String> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return Result.success("")

        return runCatching {
            // 1. Check exact culinary / hospitality overrides first (works 100% offline & instantly)
            val exactOverride = when (sourceLanguage) {
                InterpretLanguage.ZH_TW -> TaiwanMandarinConverter.lookupZhToViOverride(trimmed, vietnameseDialect)
                InterpretLanguage.VI_VN -> TaiwanMandarinConverter.lookupViToZhOverride(trimmed)
            }
            if (exactOverride != null) {
                return@runCatching exactOverride
            }

            val translator = when (sourceLanguage) {
                InterpretLanguage.ZH_TW -> zhToViTranslator
                InterpretLanguage.VI_VN -> viToZhTranslator
            }

            if (_modelStatus.value !is OfflineModelStatus.Ready) {
                if (!autoDownloadIfMissing) {
                    error("尚未下載離線翻譯模型，請先至「離線設定」下載。")
                }
                _modelStatus.value = OfflineModelStatus.Downloading
                val conditions = DownloadConditions.Builder().apply {
                    if (requireWifi) requireWifi()
                }.build()
                withTimeout(12_000L) {
                    translator.downloadModelIfNeeded(conditions).awaitResult()
                }
                refreshModelStatus()
            }

            val inputForMlKit = when (sourceLanguage) {
                InterpretLanguage.ZH_TW -> TaiwanMandarinConverter.toSimplified(
                    SpokenPhraseHelper.fixSpokenZhTypos(trimmed)
                )
                InterpretLanguage.VI_VN -> {
                    val normalized = VietnameseDialectConverter.toStandardNorthern(trimmed)
                    TaiwanMandarinConverter.applyViInputHints(normalized)
                }
            }

            val rawTranslated = withTimeout(8_000L) {
                translator.translate(inputForMlKit).awaitResult()
            }

            when (sourceLanguage) {
                InterpretLanguage.ZH_TW -> VietnameseDialectConverter.localize(
                    input = rawTranslated,
                    targetDialect = vietnameseDialect,
                )
                InterpretLanguage.VI_VN -> {
                    if (SpokenPhraseHelper.looksLikeLeakedEnglish(trimmed, rawTranslated)) {
                        "$trimmed（離線暫無法直譯此詞）"
                    } else {
                        TaiwanMandarinConverter.toTaiwanTraditional(
                            input = rawTranslated,
                            useTaiwanTerms = useTaiwanTerms,
                        )
                    }
                }
            }
        }
    }

    fun close() {
        runCatching { zhToViTranslator.close() }
        runCatching { viToZhTranslator.close() }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            if (continuation.isActive) continuation.resume(result)
        }
        addOnFailureListener { exception ->
            if (continuation.isActive) continuation.resumeWithException(exception)
        }
        addOnCanceledListener {
            continuation.cancel()
        }
    }
