package com.example.data.model

import java.util.Locale

enum class InterpretLanguage(
    val code: String,
    val bcp47Tag: String,
    val displayName: String,
    val nativeLabel: String,
    val shortLabel: String,
    val locale: Locale,
) {
    ZH_TW(
        code = "zh-TW",
        bcp47Tag = "zh-TW",
        displayName = "台灣國語",
        nativeLabel = "繁體中文（台灣）",
        shortLabel = "台國語",
        locale = Locale.TAIWAN,
    ),
    VI_VN(
        code = "vi-VN",
        bcp47Tag = "vi-VN",
        displayName = "越南語",
        nativeLabel = "Tiếng Việt",
        shortLabel = "越南語",
        locale = Locale.forLanguageTag("vi-VN"),
    );

    fun opposite(): InterpretLanguage = when (this) {
        ZH_TW -> VI_VN
        VI_VN -> ZH_TW
    }
}

sealed class OfflineModelStatus {
    data object Checking : OfflineModelStatus()
    data class NotDownloaded(
        val hasChinese: Boolean,
        val hasVietnamese: Boolean,
    ) : OfflineModelStatus()
    data object Downloading : OfflineModelStatus()
    data object Ready : OfflineModelStatus()
    data class Error(val message: String) : OfflineModelStatus()
}

sealed class PackStatus {
    data object Unknown : PackStatus()
    data object Checking : PackStatus()
    data object Installed : PackStatus()
    data class Downloading(val percent: Int? = null) : PackStatus()
    data object Scheduled : PackStatus()
    data object NotInstalled : PackStatus()
    data class Failed(val message: String) : PackStatus()
    data object Unsupported : PackStatus()
}

sealed class SpeechState {
    data object Idle : SpeechState()
    data class Listening(
        val language: InterpretLanguage,
        val partialText: String = "",
        val rmsLevel: Float = 0f,
        val usingOnlineFallback: Boolean = false,
    ) : SpeechState()
    data class Translating(
        val language: InterpretLanguage,
        val sourceText: String,
    ) : SpeechState()
    data class Error(
        val message: String,
        val language: InterpretLanguage? = null,
        val canOpenVoiceSettings: Boolean = false,
        val canDownloadSpeechPack: Boolean = false,
    ) : SpeechState()
}

enum class PhraseCategory(val key: String, val labelZh: String, val labelVi: String) {
    ALL("all", "全部", "Tất cả"),
    GREETING("greeting", "打招呼", "Chào hỏi"),
    TRANSIT("transit", "交通問路", "Giao thông"),
    DINING("dining", "餐飲購物", "Ăn uống"),
    WORK("work", "職場工作", "Công việc"),
    MEDICAL("medical", "醫療緊急", "Y tế"),
    DAILY("daily", "生活租屋", "Sinh hoạt"),
    STARRED("starred", "已收藏", "Đã lưu"),
}

enum class DisplayScale(val factor: Float, val label: String) {
    NORMAL(1.0f, "標準"),
    LARGE(1.18f, "大字"),
    EXTRA_LARGE(1.36f, "特大"),
}

enum class VietnameseDialect(
    val key: String,
    val labelZh: String,
    val shortLabel: String,
    val labelVi: String,
    val regionHint: String,
) {
    NORTHERN(
        key = "north",
        labelZh = "北越用語",
        shortLabel = "北越",
        labelVi = "Miền Bắc",
        regionHint = "河內標準用語",
    ),
    SOUTHERN(
        key = "south",
        labelZh = "南越用語",
        shortLabel = "南越",
        labelVi = "Miền Nam",
        regionHint = "胡志明市用語",
    );

    fun opposite(): VietnameseDialect = when (this) {
        NORTHERN -> SOUTHERN
        SOUTHERN -> NORTHERN
    }
}

data class TtsVoiceOption(
    val name: String,
    val displayLabel: String,
    val isOffline: Boolean,
)

data class VoiceDiagnostics(
    val speechRecognitionAvailable: Boolean = false,
    val ttsInitialized: Boolean = false,
    val zhTwTtsAvailable: Boolean = false,
    val viVnTtsAvailable: Boolean = false,
    val zhTwTtsInstalledOffline: Boolean = false,
    val viVnTtsInstalledOffline: Boolean = false,
    val availableViVoices: List<TtsVoiceOption> = emptyList(),
)

data class AppSettings(
    val autoSpeak: Boolean = true,
    val continuousMode: Boolean = false,
    val useTaiwanTerms: Boolean = true,
    val requireWifiForDownload: Boolean = false,
    val speechRate: Float = 1.0f,
    val displayScale: DisplayScale = DisplayScale.NORMAL,
    val vietnameseDialect: VietnameseDialect = VietnameseDialect.SOUTHERN,
    val preferredViVoiceName: String = "",
)

enum class TranslationSource(
    val key: String,
    val labelZh: String,
    val labelVi: String,
) {
    AI(key = "ai", labelZh = "AI 翻譯", labelVi = "Dịch AI"),
    OFFLINE(key = "offline", labelZh = "離線翻譯", labelVi = "Dịch ngoại tuyến");

    val bilingualLabel: String
        get() = "$labelZh · $labelVi"

    companion object {
        fun fromKey(key: String?): TranslationSource = when (key) {
            AI.key -> AI
            else -> OFFLINE
        }
    }
}

data class TranslationResult(
    val text: String,
    val source: TranslationSource,
)
