package com.example.data.translator

import com.example.data.model.VietnameseDialect
import java.util.Locale

/**
 * Extra spoken-input guards:
 * 1. Repairs unmistakable Taiwanese Mandarin speech-recognition homophones
 *    in drink/food contexts (e.g., "買洪家喝" -> "買紅茶喝").
 * 2. Adds common Vietnamese seafood/noodle/drink overrides so ML Kit never
 *    leaks broken pivot English (e.g., "miến xào hải sản" -> "Smeri Fried Seafood").
 * 3. Detects leaked non-Chinese output in `vi -> zh-TW` offline results.
 */
object SpokenPhraseHelper {

    private val viLocale = Locale.forLanguageTag("vi-VN")

    private val spokenZhTypoRules: List<Pair<Regex, String>> = listOf(
        // Tea / beverage homophones ONLY when clearly inside drink/buy context
        Regex("([買买喝點点要一杯碗來来])\\s*[洪紅红][家加佳]") to "$1紅茶",
        Regex("[洪紅红][家加佳](喝|一杯|去冰|微糖|半糖|少冰|正常|無糖|无糖|拿鐵|拿铁)") to "紅茶$1",
        Regex("([買买喝點点要一杯])\\s*紅[查察插]") to "$1紅茶",
        Regex("([買买喝點点要一杯])\\s*奶[家加佳]") to "$1奶茶",
        Regex("([買买喝點点要一杯])\\s*綠[家加佳查]") to "$1綠茶",
        Regex("([買买喝點点要一杯])\\s*烏龍[家加佳查]") to "$1烏龍茶",
        Regex("([買买喝點点要一杯])\\s*咖[非飛飞]") to "$1咖啡",
        Regex("([買买喝點点吃要一碗份])\\s*河[分粉份]") to "$1河粉",
    )

    private val extraViToZhOverrides: Map<String, String> = mapOf(
        "miến xào hải sản" to "海鮮炒冬粉",
        "miến xào thập cẩm" to "綜合炒冬粉",
        "miến xào bò" to "牛肉炒冬粉",
        "miến xào gà" to "雞肉炒冬粉",
        "miến xào cua" to "蟹肉炒冬粉",
        "miến xào" to "炒冬粉",
        "mì xào hải sản" to "海鮮炒麵",
        "mì xào bò" to "牛肉炒麵",
        "mì xào giòn" to "廣東炒麵",
        "mì xào" to "炒麵",
        "phở xào hải sản" to "海鮮炒河粉",
        "phở xào bò" to "牛肉炒河粉",
        "phở xào" to "炒河粉",
        "cơm chiên hải sản" to "海鮮炒飯",
        "cơm rang hải sản" to "海鮮炒飯",
        "cơm chiên dương châu" to "揚州炒飯",
        "cơm chiên" to "炒飯",
        "cơm rang" to "炒飯",
        "hủ tiếu xào" to "炒粿條",
        "hủ tiếu nam vang" to "金邊粿條",
        "bún đậu mắm tôm" to "炸豆腐蝦醬米線",
        "bò kho" to "越式燉牛肉",
        "canh chua cá" to "越南酸魚湯",
        "canh chua" to "越南酸湯",
        "bánh bèo" to "越式碗粿",
        "bánh bột lọc" to "水晶蝦餃",
        "chả cá" to "炸魚餅",
        "ốc xào" to "炒螺肉",
        "gỏi ngó sen" to "涼拌蓮藕",
        "gỏi xoài" to "涼拌青芒果",
        "trà đào" to "蜜桃茶",
        "trà chanh" to "檸檬茶",
        "trà sữa trân châu" to "珍珠奶茶",
        "trà sữa" to "奶茶",
        "hồng trà" to "紅茶",
        "trà đen" to "紅茶",
        "lục trà" to "綠茶",
        "trà xanh" to "綠茶",
        "sinh tố xoài" to "芒果冰沙",
        "sinh tố dâu" to "草莓冰沙",
        "nước ép cam" to "柳橙汁",
        "nước dừa" to "椰子汁",
    )

    private val extraViHints: List<Pair<Regex, String>> = listOf(
        wordRegex("miến xào hải sản") to "海鲜炒粉丝",
        wordRegex("mì xào hải sản") to "海鲜炒面",
        wordRegex("cơm chiên hải sản") to "海鲜炒饭",
        wordRegex("cơm rang hải sản") to "海鲜炒饭",
        wordRegex("phở xào hải sản") to "海鲜炒河粉",
        wordRegex("miến xào") to "炒粉丝",
        wordRegex("mì xào") to "炒面",
        wordRegex("phở xào") to "炒河粉",
        wordRegex("hải sản") to "海鲜",
        wordRegex("hồng trà") to "红茶",
        wordRegex("trà đen") to "红茶",
        wordRegex("trà sữa") to "奶茶",
    )

    private val extraZhToViOverrides: Map<String, Pair<String, String>> = mapOf(
        "我们去买红茶喝" to ("Chúng ta đi mua hồng trà uống nhé" to "Mình đi mua hồng trà uống nha"),
        "买红茶喝" to ("Mua hồng trà uống" to "Mua hồng trà uống"),
        "红茶" to ("hồng trà" to "hồng trà"),
        "绿茶" to ("lục trà" to "trà xanh"),
        "奶茶" to ("trà sữa" to "trà sữa"),
        "珍珠奶茶" to ("trà sữa trân châu" to "trà sữa trân châu"),
        "乌龙茶" to ("trà ô long" to "trà ô long"),
        "海鲜炒冬粉" to ("miến xào hải sản" to "miến xào hải sản"),
        "海鲜炒面" to ("mì xào hải sản" to "mì xào hải sản"),
        "海鲜炒饭" to ("cơm rang hải sản" to "cơm chiên hải sản"),
        "海鲜炒河粉" to ("phở xào hải sản" to "phở xào hải sản"),
    )

    private val viDiacriticRegex = Regex("[àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ]", RegexOption.IGNORE_CASE)
    private val asciiWordRegex = Regex("[A-Za-z]{2,}")

    private fun wordRegex(phrase: String): Regex = Regex(
        "(?<![\\p{L}\\p{M}])" + Regex.escape(phrase) + "(?![\\p{L}\\p{M}])",
        RegexOption.IGNORE_CASE,
    )

    private fun normalizeKey(text: String): String =
        text.trim()
            .lowercase(viLocale)
            .trimEnd('.', '!', '?', '。', '！', '？', ',', '，')
            .replace(Regex("\\s+"), " ")

    /**
     * Fixes unmistakable speech-recognition homophones in Taiwanese Mandarin
     * drink/food phrases without modifying unrelated proper nouns.
     */
    fun fixSpokenZhTypos(text: String): String {
        if (text.isBlank()) return text
        var result = text
        for ((regex, replacement) in spokenZhTypoRules) {
            result = regex.replace(result, replacement)
        }
        return result
    }

    fun lookupExtraViToZhOverride(viInput: String): String? =
        extraViToZhOverrides[normalizeKey(viInput)]

    fun lookupExtraZhToViOverride(zhSimplified: String, dialect: VietnameseDialect): String? {
        val pair = extraZhToViOverrides[normalizeKey(zhSimplified)] ?: return null
        return when (dialect) {
            VietnameseDialect.NORTHERN -> pair.first
            VietnameseDialect.SOUTHERN -> pair.second
        }
    }

    fun applyExtraViHints(viInput: String): String {
        var result = viInput
        for ((regex, hint) in extraViHints) {
            if (regex.containsMatchIn(result)) {
                result = regex.replace(result, hint)
            }
        }
        return result
    }

    fun containsHan(text: String): Boolean =
        text.any { ch -> Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.HAN }

    /**
     * Returns true when ML Kit's offline `vi -> zh` model leaked pivot English
     * (e.g., `"Smeri Fried Seafood"`) instead of producing Chinese characters.
     */
    fun looksLikeLeakedEnglish(originalVi: String, mlKitZhOutput: String): Boolean {
        val trimmed = mlKitZhOutput.trim()
        if (trimmed.isEmpty()) return false
        if (containsHan(trimmed)) return false
        val hasVietnamese = viDiacriticRegex.containsMatchIn(originalVi)
        val asciiWords = asciiWordRegex.findAll(trimmed).count()
        return hasVietnamese && asciiWords >= 1
    }
}
