package com.example.data.translator

import android.util.Log
import com.example.data.model.InterpretLanguage
import com.example.data.model.TranslationResult
import com.example.data.model.TranslationSource
import com.example.data.model.VietnameseDialect
import com.example.data.network.NetworkMonitor
import kotlinx.coroutines.CancellationException

private const val TAG = "HybridTranslator"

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
            try {
                val aiText = firebaseAiTranslator.translate(
                    text = trimmed,
                    sourceLanguage = sourceLanguage,
                    useTaiwanTerms = useTaiwanTerms,
                    dialect = vietnameseDialect,
                )
                return Result.success(TranslationResult(aiText, TranslationSource.AI))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Firebase AI translation failed; silently falling back to offline", e)
            }
        }

        // 2. Seamless offline fallback: exact phrase overrides + ML Kit offline engine
        return offlineTranslatorManager.translate(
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
}
