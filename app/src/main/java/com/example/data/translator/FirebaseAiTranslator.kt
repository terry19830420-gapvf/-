package com.example.data.translator

import android.util.Log
import com.example.data.model.InterpretLanguage
import com.example.data.model.VietnameseDialect
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiTranslator"
private const val PRIMARY_TIMEOUT_MS = 8_000L
private const val FALLBACK_TIMEOUT_MS = 12_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Low-latency cloud translator powered by Firebase AI Logic (Gemini).
 * Uses `gemini-3.5-flash-lite` (MINIMAL thinking) as primary for fast
 * real-time spoken turns, with automatic failover to `gemini-4-hydrogen` (LOW).
 *
 * Translates directly between Taiwanese Mandarin (繁體中文 / 台灣國語) and
 * regional Vietnamese (Southern / Northern) without Simplified Chinese pivoting.
 */
class FirebaseAiTranslator {

    private val systemPrompt = content {
        text(
            """
            You are a real-time spoken interpreter between Taiwanese Mandarin (台灣正體中文) and Vietnamese (Tiếng Việt).
            Output ONLY the translated sentence. No notes, quotes, pinyin, markdown, or prefixes.
            Keep tone natural and polite. Input comes from speech recognition, so infer intended meaning from context for homophone typos (e.g., "我們去買洪家喝" means buying black tea "紅茶", never a surname).
            When outputting Chinese, ALWAYS use Traditional Chinese (台灣正體中文). Never output Simplified Chinese or English (except proper brands).
            Dishes: phở bò=牛肉河粉, bánh mì=越南法國麵包, bún bò Huế=順化牛肉米線, miến xào hải sản=海鮮炒冬粉, chả giò/nem rán=炸春捲, cà phê sữa đá=冰奶咖啡.
            [ZH->VI-S] Southern Vietnamese: máy lạnh, muỗng, chén/tô, xe hơi, kẹt xe, quẹo, thịt heo, ngò rí, mắc quá, chả giò, mang đi, ba má, dạ.
            [ZH->VI-N] Northern Vietnamese: điều hòa, thìa, bát, ô tô, tắc đường, rẽ, thịt lợn, rau mùi, đắt quá, nem rán, mang về, bố mẹ, vâng ạ.
            [VI->ZH-TW] Taiwanese Mandarin: 捷運, 計程車, 冷氣, 衛生紙, 外帶, 結帳, OK繃, 行動電源.
            [VI->ZH] Natural Traditional Chinese.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.2f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt,
        )

    private val primaryModel: GenerativeModel by lazy {
        // Ultra-fast model with minimal thinking overhead for real-time spoken turns.
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val fallbackModel: GenerativeModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; use LOW on fallback.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun translate(
        text: String,
        sourceLanguage: InterpretLanguage,
        useTaiwanTerms: Boolean,
        dialect: VietnameseDialect,
    ): String {
        val tag = when (sourceLanguage) {
            InterpretLanguage.ZH_TW -> when (dialect) {
                VietnameseDialect.SOUTHERN -> "[ZH->VI-S]"
                VietnameseDialect.NORTHERN -> "[ZH->VI-N]"
            }
            InterpretLanguage.VI_VN -> if (useTaiwanTerms) "[VI->ZH-TW]" else "[VI->ZH]"
        }
        val prompt = "$tag $text"

        val raw = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        val cleaned = raw.trim().trim('"', '「', '」')
        check(cleaned.isNotBlank()) { "AI returned empty translation." }
        return if (sourceLanguage == InterpretLanguage.VI_VN) {
            TaiwanMandarinConverter.toTaiwanTraditional(cleaned, useTaiwanTerms = useTaiwanTerms)
        } else {
            cleaned
        }
    }
}
