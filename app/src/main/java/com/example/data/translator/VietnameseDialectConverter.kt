package com.example.data.translator

import com.example.data.model.VietnameseDialect
import java.util.Locale

data class DialectGlossaryItem(
    val zhTw: String,
    val northern: String,
    val southern: String,
)

/**
 * 100% offline Northern (Miền Bắc / Hanoi) <-> Southern (Miền Nam / Ho Chi Minh City)
 * Vietnamese vocabulary converter using Unicode word-boundary matching.
 *
 * - zh-TW -> vi: ML Kit outputs standard/northern Vietnamese; if the user picks
 *   Southern, we localize everyday phrases into natural Southern Vietnamese.
 * - vi -> zh-TW: Before calling ML Kit `vi -> zh`, we normalize Southern terms
 *   to standard Vietnamese so ML Kit translates them accurately into Taiwan Mandarin.
 */
object VietnameseDialectConverter {

    val glossaryPreview: List<DialectGlossaryItem> = listOf(
        DialectGlossaryItem("冷氣", "điều hòa", "máy lạnh"),
        DialectGlossaryItem("湯匙", "thìa", "muỗng"),
        DialectGlossaryItem("碗", "bát", "chén"),
        DialectGlossaryItem("鳳梨", "dứa", "thơm"),
        DialectGlossaryItem("汽車", "ô tô", "xe hơi"),
        DialectGlossaryItem("左轉 / 右轉", "rẽ trái / rẽ phải", "quẹo trái / quẹo phải"),
        DialectGlossaryItem("塞車", "tắc đường", "kẹt xe"),
        DialectGlossaryItem("太貴了", "đắt quá", "mắc quá"),
        DialectGlossaryItem("豬肉", "thịt lợn", "thịt heo"),
        DialectGlossaryItem("香菜", "rau mùi", "ngò rí"),
        DialectGlossaryItem("安全帽", "mũ bảo hiểm", "nón bảo hiểm"),
        DialectGlossaryItem("巷子", "ngõ", "hẻm"),
    )

    // Pair(Northern / standard, Southern) — converted bidirectionally with safe word boundaries
    private val northToSouthPairs: List<Pair<String, String>> = listOf(
        // Multi-syllable phrases first
        "mũ bảo hiểm" to "nón bảo hiểm",
        "tắt điều hòa" to "tắt máy lạnh",
        "bật điều hòa" to "mở máy lạnh",
        "điều hòa" to "máy lạnh",
        "bật điện" to "mở đèn",
        "tắt điện" to "tắt đèn",
        "bật quạt" to "mở quạt",
        "tắc đường" to "kẹt xe",
        "rẽ trái" to "quẹo trái",
        "rẽ phải" to "quẹo phải",
        "xe ô tô" to "xe hơi",
        "ô tô" to "xe hơi",
        "đỗ xe" to "đậu xe",
        "trông xe" to "giữ xe",
        "gọi xe" to "kêu xe",
        "gọi taxi" to "kêu taxi",
        "gọi món" to "kêu món",
        "gọi bác sĩ" to "kêu bác sĩ",
        "vào trong" to "vô trong",
        "đi vào" to "đi vô",
        "bước vào" to "bước vô",
        "mời vào" to "mời vô",
        "hiệu thuốc" to "tiệm thuốc",
        "hiệu cắt tóc" to "tiệm hớt tóc",
        "giặt là" to "giặt ủi",
        "bàn là" to "bàn ủi",
        "đôi tất" to "đôi vớ",
        "chiếc mũ" to "cái nón",
        "cái ô" to "cái dù",
        "mang ô" to "mang dù",
        "ví tiền" to "bóp tiền",
        "kính mắt" to "mắt kính",
        "bị ốm" to "bị bệnh",
        "người ốm" to "người bệnh",
        "tiêm thuốc" to "chích thuốc",
        "đi tiêm" to "đi chích ngừa",
        "đau đầu" to "nhức đầu",
        "đau răng" to "nhức răng",
        "hoa quả" to "trái cây",
        "quả dứa" to "trái thơm",
        "quả táo" to "trái táo",
        "quả cam" to "trái cam",
        "quả chuối" to "trái chuối",
        "quả xoài" to "trái xoài",
        "quả dừa" to "trái dừa",
        "quả chanh" to "trái chanh",
        "quả ớt" to "trái ớt",
        "quả bơ" to "trái bơ",
        "quả ổi" to "trái ổi",
        "củ lạc" to "đậu phộng",
        "hạt lạc" to "đậu phộng",
        "đậu phụ" to "đậu hũ",
        "đỗ đen" to "đậu đen",
        "đỗ xanh" to "đậu xanh",
        "bắp ngô" to "trái bắp",
        "ngô luộc" to "bắp luộc",
        "rau mùi" to "ngò rí",
        "hành hoa" to "hành lá",
        "mì chính" to "bột ngọt",
        "mỳ chính" to "bột ngọt",
        "nem rán" to "chả giò",
        "thịt rán" to "thịt chiên",
        "cá rán" to "cá chiên",
        "trứng rán" to "trứng chiên",
        "cơm rang" to "cơm chiên",
        "mì xào" to "mì xào",
        "thịt lợn" to "thịt heo",
        "mỡ lợn" to "mỡ heo",
        "dưa chuột" to "dưa leo",
        "mướp đắng" to "khổ qua",
        "bí ngô" to "bí đỏ",
        "bí xanh" to "bí đao",
        "súp lơ" to "bông cải",
        "khoai tây" to "khoai tây",
        "nước chè" to "nước trà",
        "chè xanh" to "trà xanh",
        "cốc nước" to "ly nước",
        "bát cơm" to "chén cơm",
        "bát phở" to "tô phở",
        "bát canh" to "tô canh",
        "mang về" to "mang đi",
        "túi nilon" to "bọc nilon",
        "cái chăn" to "cái mền",
        "đắp chăn" to "đắp mền",
        "chăn gối" to "mền gối",
        "mắc màn" to "giăng mùng",
        "chậu rửa" to "thau rửa",
        "bố mẹ" to "ba má",
        "bố tôi" to "ba tôi",
        "mẹ tôi" to "má tôi",
        "bố em" to "ba em",
        "mẹ em" to "má em",
        "đắt quá" to "mắc quá",
        "rất đắt" to "rất mắc",
        "đắt lắm" to "mắc lắm",
        "hơi béo" to "hơi mập",
        "đi tìm" to "đi kiếm",
        "tìm thấy" to "kiếm thấy",
        "thế à" to "vậy hả",
        "thế này" to "vậy nè",
        "như thế" to "như vậy",
        "sao thế" to "sao vậy",
        "làm sao thế" to "làm sao vậy",
        "vâng ạ" to "dạ",
        "vâng, cảm ơn" to "dạ, cảm ơn",
        // Safe standalone vocabulary words
        "thìa" to "muỗng",
        "dứa" to "thơm",
        "bát" to "chén",
        "cốc" to "ly",
        "đĩa" to "dĩa",
        "ngõ" to "hẻm",
        "nộm" to "gỏi",
        "ngô" to "bắp",
        "sắn" to "khoai mì",
    )

    // Extra Southern-only input phrases to normalize to standard Vietnamese for vi -> zh-TW
    private val extraSouthToNorthInput: List<Pair<String, String>> = listOf(
        "chế ơi" to "chị ơi",
        "trời ơi đất hỡi" to "trời ơi",
        "dzô" to "vào",
        "vô trong" to "vào trong",
        "đi vô" to "đi vào",
        "bước vô" to "bước vào",
        "mời vô" to "mời vào",
        "vô nhà" to "vào nhà",
        "vô đây" to "vào đây",
        "vô quán" to "vào quán",
        "cho vô" to "cho vào",
        "để vô" to "để vào",
        "bỏ vô" to "bỏ vào",
        "chạy vô" to "chạy vào",
        "ngồi vô" to "ngồi vào",
        "quẹo" to "rẽ",
        "hẻm" to "ngõ",
        "xe hơi" to "ô tô",
        "máy lạnh" to "điều hòa",
        "muỗng" to "thìa",
        "chén" to "bát",
        "ngò rí" to "rau mùi",
        "bột ngọt" to "mì chính",
        "thịt heo" to "thịt lợn",
        "dưa leo" to "dưa chuột",
        "khổ qua" to "mướp đắng",
        "bí đỏ" to "bí ngô",
        "bông cải" to "súp lơ",
        "đậu phộng" to "củ lạc",
        "đậu hũ" to "đậu phụ",
        "chả giò" to "nem rán",
        "cơm chiên" to "cơm rang",
        "kẹt xe" to "tắc đường",
        "nhức đầu" to "đau đầu",
        "nhức răng" to "đau răng",
        "bị bệnh" to "bị ốm",
        "ba má" to "bố mẹ",
        "má tôi" to "mẹ tôi",
        "ba tôi" to "bố tôi",
        "mắc quá" to "đắt quá",
        "mắc lắm" to "đắt lắm",
        "rất mắc" to "rất đắt",
        "nón bảo hiểm" to "mũ bảo hiểm",
        "bóp tiền" to "ví tiền",
        "mắt kính" to "kính mắt",
        "bàn ủi" to "bàn là",
        "giặt ủi" to "giặt là",
        "sao vậy" to "sao thế",
        "làm sao vậy" to "làm sao thế",
        "vậy hả" to "thế à",
        "vậy nè" to "thế này",
        "như vậy" to "như thế",
        "trái cây" to "hoa quả",
        "trái thơm" to "quả dứa",
        "dạ, cảm ơn" to "vâng, cảm ơn",
        "dạ" to "vâng",
        "đợi xíu" to "đợi một chút",
        "chờ xíu" to "chờ một chút",
        "một xíu" to "một chút",
        "chút xíu" to "một chút",
        "ổng" to "ông ấy",
        "bả vai" to "bả vai",
        "bả" to "bà ấy",
        "cám ơn" to "cảm ơn",
        "bao nhiêu tiền" to "bao nhiêu tiền",
        "nhiêu tiền" to "bao nhiêu tiền",
        "giùm" to "giúp",
        "bữa nay" to "hôm nay",
        "bữa qua" to "hôm qua",
        "hồi nãy" to "vừa nãy",
        "đặng" to "để",
        "bự" to "to",
        "mắc cỡ" to "xấu hổ",
    )

    private val viLocale = Locale.forLanguageTag("vi-VN")

    private class SinglePassReplacer(pairs: List<Pair<String, String>>) {
        private val lookup: Map<String, String>
        private val regex: Regex

        init {
            val normalized = LinkedHashMap<String, Pair<String, String>>()
            for ((src, dst) in pairs) {
                val key = src.lowercase(viLocale)
                if (!normalized.containsKey(key)) {
                    normalized[key] = src to dst
                }
            }
            lookup = normalized.mapValues { it.value.second }
            val alternation = normalized.values
                .sortedByDescending { it.first.length }
                .joinToString("|") { Regex.escape(it.first) }
            regex = Regex(
                "(?<![\\p{L}\\p{M}])(?:$alternation)(?![\\p{L}\\p{M}])",
                RegexOption.IGNORE_CASE,
            )
        }

        fun replaceAll(input: String): String {
            return regex.replace(input) { match ->
                val replacement = lookup[match.value.lowercase(viLocale)] ?: match.value
                if (replacement.equals(match.value, ignoreCase = true)) {
                    match.value
                } else {
                    preserveCase(match.value, replacement)
                }
            }
        }
    }

    private val northToSouthReplacer: SinglePassReplacer by lazy {
        SinglePassReplacer(northToSouthPairs)
    }

    private val southToNorthReplacer: SinglePassReplacer by lazy {
        val merged = buildList {
            // Prefer extraSouthToNorthInput entries first for exact identity guards & priority overrides
            addAll(extraSouthToNorthInput)
            northToSouthPairs.forEach { (north, south) ->
                if (south != north) {
                    add(south to north)
                }
            }
        }
        SinglePassReplacer(merged)
    }

    private fun preserveCase(matched: String, replacement: String): String {
        if (matched.isEmpty() || replacement.isEmpty()) return replacement
        return when {
            matched == matched.uppercase(viLocale) && matched.length > 1 -> {
                replacement.uppercase(viLocale)
            }
            matched.first().isUpperCase() -> {
                replacement.replaceFirstChar { it.titlecase(viLocale) }
            }
            else -> replacement
        }
    }

    /**
     * Localizes Vietnamese output into the user's selected dialect
     * (`NORTHERN` or `SOUTHERN`).
     */
    fun localize(input: String, targetDialect: VietnameseDialect): String {
        if (input.isBlank()) return input
        return when (targetDialect) {
            VietnameseDialect.NORTHERN -> input
            VietnameseDialect.SOUTHERN -> northToSouthReplacer.replaceAll(input)
        }
    }

    /**
     * Normalizes Southern Vietnamese input terms to standard/Northern Vietnamese
     * before calling ML Kit `vi -> zh` for higher translation accuracy.
     */
    fun toStandardNorthern(input: String): String {
        if (input.isBlank()) return input
        return southToNorthReplacer.replaceAll(input)
    }
}
