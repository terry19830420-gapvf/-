package com.example.data.translator

import android.util.Log
import com.example.data.model.InterpretLanguage
import com.example.data.model.TranslationResult
import com.example.data.model.TranslationSource
import com.example.data.model.VietnameseDialect
import com.example.data.network.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout

private const val TAG = "HybridTranslator"
private const val OFFLINE_FALLBACK_TIMEOUT_MS = 15_000L

/**
 * Automatically chooses the best translation engine without prompting the user:
 * - When a validated internet connection is available -> Firebase AI Logic (Gemini).
 * - If offline, timed out, or Firebase AI fails -> seamlessly falls back to
 *   curated offline overrides + ML Kit offline models.
 *
 * Every returned [TranslationResult] truthfully labels whether it came from
 * [TranslationSource.AI] ("AI 翻譯") or [TranslationSource.OFFLINE] ("離線翻譯").
 */
class HybridTranslatorManager(
    private val networkMonitor: NetworkMonitor,
    private val firebaseAiTranslator: FirebaseAiTranslator,
    private val offlineTranslatorManager: OfflineTranslatorManager,
) {
    private val _lastAiStatus = MutableStateFlow("尚未呼叫 AI 翻譯")
    val lastAiStatus: StateFlow<String> = _lastAiStatus.asStateFlow()

    suspend fun translate(
        rawText: String,
        sourceLanguage: InterpretLanguage,
        useTaiwanTerms: Boolean,
        vietnameseDialect: VietnameseDialect,
        requireWifiForOfflineDownload: Boolean,
    ): Result<TranslationResult> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return Result.success(TranslationResult("", TranslationSource.OFFLINE))
        }

        // 1. Online-first: silently use Firebase AI (Gemini) when internet is available
        if (networkMonitor.isInternetAvailable()) {
            val initIssue = com.example.data.ai.firebaseInitDiagnostic
            if (initIssue != null) {
                _lastAiStatus.value = "AI 改走離線：$initIssue"
            } else {
                try {
                    val aiText = firebaseAiTranslator.translate(
                        text = trimmed,
                        sourceLanguage = sourceLanguage,
                        useTaiwanTerms = useTaiwanTerms,
                        dialect = vietnameseDialect,
                    )
                    _lastAiStatus.value = "AI 翻譯運作正常"
                    return Result.success(TranslationResult(aiText, TranslationSource.AI))
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    _lastAiStatus.value = "AI 改走離線：連線逾時"
                    Log.w(TAG, "Firebase AI timed out; silently falling back to offline", e)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.message.orEmpty()
                    _lastAiStatus.value = when {
                        msg.contains("Default FirebaseApp is not initialized", ignoreCase = true) ->
                            "AI 改走離線：APK 未打包 google-services.json（請確認已同步至 GitHub）"
                        msg.contains("403") ||
                            msg.contains("app check", ignoreCase = true) ||
                            msg.contains("appcheck", ignoreCase = true) ||
                            msg.contains("permission_denied", ignoreCase = true) ||
                            msg.contains("forbidden", ignoreCase = true) ||
                            msg.contains("unauthenticated", ignoreCase = true) ->
                            if (com.example.BuildConfig.DEBUG) {
                                "AI 改走離線：App Check 開發驗證未登記 (403)"
                            } else {
                                "AI 改走離線：App Check 驗證未通過 (403) · ${msg.take(100)}"
                            }
                        msg.contains("429") || msg.contains("quota", ignoreCase = true) ->
                            "AI 改走離線：額度暫時已滿 (429)"
                        msg.contains("400") || msg.contains("404") ->
                            "AI 改走離線：模型或請求設定錯誤 (${msg.take(120)})"
                        msg.contains("timeout", ignoreCase = true) ->
                            "AI 改走離線：連線逾時"
                        else ->
                            "AI 改走離線：${msg.take(180).ifBlank { e.javaClass.simpleName }}"
                    }
                    Log.w(TAG, "Firebase AI translation failed; silently falling back to offline: ${_lastAiStatus.value}", e)
                }
            }
        } else {
            _lastAiStatus.value = "目前離線，自動使用離線翻譯"
        }

        // 2. Seamless offline fallback: exact phrase overrides + ML Kit offline engine (bounded timeout)
        return try {
            withTimeout(OFFLINE_FALLBACK_TIMEOUT_MS) {
                offlineTranslatorManager.translate(
                    rawText = trimmed,
                    sourceLanguage = sourceLanguage,
                    useTaiwanTerms = useTaiwanTerms,
                    vietnameseDialect = vietnameseDialect,
                    autoDownloadIfMissing = networkMonitor.isInternetAvailable(),
                    requireWifi = requireWifiForOfflineDownload,
                ).map { offlineText ->
                    TranslationResult(offlineText, TranslationSource.OFFLINE)
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Offline fallback timed out after ${OFFLINE_FALLBACK_TIMEOUT_MS}ms", e)
            Result.failure(Exception("翻譯逾時，請稍後重試或先確認離線模型已下載完成。"))
        }
    }
}
