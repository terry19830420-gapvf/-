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
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 15_000L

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
 * Cloud translator powered by Firebase AI Logic (Gemini) with automatic
 * failover from `gemini-4-hydrogen` (LOW) to `gemini-3.5-flash-lite` (MINIMAL).
 *
 * Translates directly between Taiwanese Mandarin (繁體中文 / 台灣國語) and
 * regional Vietnamese (Southern / Northern) without Simplified Chinese pivoting.
 */
class FirebaseAiTranslator {

    private val systemPrompt = content {
        text(
            """
            You are a professional real-time spoken interpreter between Taiwanese Mandarin (台灣國語 / 繁體中文) and Vietnamese (Tiếng Việt).
            Rules:
            - Output ONLY the translated sentence itself. Never add explanations, notes, pinyin, quotation marks, markdown, or prefixes.
            - Preserve the speaker's politeness, tone, and natural spoken phrasing.
            - The input comes from voice recognition, so infer the speaker's real meaning from context when there is a homophone typo (e.g., "我們去買洪家喝" clearly means "我們去買紅茶喝" / buying black tea to drink, NOT buying a family name!).
            - Never output Simplified Chinese when translating into Taiwanese Mandarin; always output Traditional Chinese (正體中文).
            - Never output English unless the phrase is a proper brand name.
            - Never translate Vietnamese or Taiwanese dishes literally (e.g., phở bò = 牛肉河粉, bánh mì = 越南法國麵包, bún bò Huế = 順化牛肉米線, miến xào hải sản = 海鮮炒冬粉, chả giò / nem rán = 炸春捲, cà phê sữa đá = 冰奶咖啡).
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
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; use LOW for fast quality.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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
        val prompt = when (sourceLanguage) {
            InterpretLanguage.ZH_TW -> {
                val dialectInstruction = when (dialect) {
                    VietnameseDialect.SOUTHERN ->
                        "Southern Vietnamese (Ho Chi Minh City / Miền Nam natural everyday vocabulary, e.g., máy lạnh, muỗng, chén/tô, xe hơi, kẹt xe, quẹo trái/phải, thịt heo, ngò rí, mắc quá, chả giò, mang đi, ba má, dạ)"
                    VietnameseDialect.NORTHERN ->
                        "Northern Vietnamese (Hanoi / Miền Bắc standard everyday vocabulary, e.g., điều hòa, thìa, bát, ô tô, tắc đường, rẽ trái/phải, thịt lợn, rau mùi, đắt quá, nem rán, mang về, bố mẹ, vâng ạ)"
                }
                "Translate the following Taiwanese Mandarin into $dialectInstruction:\n$text"
            }
            InterpretLanguage.VI_VN -> {
                val zhInstruction = if (useTaiwanTerms) {
                    "natural Traditional Chinese using Taiwanese Mandarin everyday vocabulary (台灣繁體中文與台灣習慣用語，例如：捷運、計程車、牛肉河粉、法國麵包、OK繃、行動電源、冷氣、衛生紙、外帶、結帳、蠻好的、貴賓)"
                } else {
                    "natural Traditional Chinese (繁體中文)"
                }
                "Translate the following Vietnamese into $zhInstruction:\n$text"
            }
        }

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
