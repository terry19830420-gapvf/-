package com.example

import com.example.data.model.VietnameseDialect
import com.example.data.translator.TaiwanMandarinConverter
import com.example.data.translator.VietnameseDialectConverter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Simulates a realistic ~5-minute two-person dialogue between a Taiwanese speaker
 * (台灣國語) and a Southern Vietnamese speaker (南越用語) to audit every
 * pre-processing, post-processing, override, and dialect localization step.
 *
 * NOTE: ML Kit's native neural model does not execute inside the JVM unit test
 * runner, so this suite audits our exact Kotlin pipeline inputs, overrides, and
 * dialect conversions for bugs, word-boundary collisions, and char drift.
 */
class DialogueRoleplayTest {

    private val zhTurns = listOf(
        "早安！不好意思，請問這裡有位子嗎？",
        "謝謝你，我想點一碗牛肉河粉和一個法國麵包。",
        "不要香菜，不要辣，半糖少冰的冰奶咖啡。",
        "這碗牛肉河粉多少錢？",
        "不好意思，可以幫我拿湯匙和衛生紙嗎？",
        "這家店的冷氣好涼，蠻舒服的！",
        "我明天要上班嗎？",
        "下週我要搭捷運去火車站，再叫計程車去機場。",
        "請問洗手間在哪裡？",
        "不好意思，可以結帳了嗎？可以刷卡嗎？",
        "我要外帶兩份炸春捲跟一杯甘蔗汁。",
        "沒關係，不要客氣。",
        "我最近有點發燒跟頭痛，附近有藥局嗎？",
        "謝謝你的幫忙，我聽不懂的話會請你說慢一點。",
        "晚安，下次見！",
    )

    private val viTurns = listOf(
        "Xin chào quý khách! Mời anh vô trong ngồi nhé.",
        "Hôm nay quán có phở bò, bún bò Huế, và bánh mì rất ngon.",
        "Anh muốn ăn tại quán hay mang đi?",
        "Cái này bao nhiêu tiền?",
        "Dạ, đây là muỗng, chén và bọc nilon của anh.",
        "Ngoài đường đang kẹt xe lắm, anh đi xe hơi hay xe máy?",
        "Đi thẳng rồi quẹo phải ở hẻm phía trước là thấy nhà vệ sinh.",
        "Chị ơi, em hơi nhức đầu và bị bệnh, em xin nghỉ phép một ngày.",
        "Em có dùng chả giò và cà phê sữa đá không?",
        "Mắc quá, bớt một chút được không?",
        "Cám ơn nhiều, ba má em rất thích trái thơm ở Đài Loan.",
        "Đậu phộng và khổ qua nấu với thịt heo ngon lắm.",
        "Tắt máy lạnh đi cho đỡ lạnh nhé.",
        "Đợi một xíu, em đi kiếm chìa khóa cho anh.",
        "Những gì khác? Chúc ngon miệng!",
    )

    // Simplified-only characters that must NEVER leak into Taiwan Traditional output
    private val forbiddenSimpLeak = setOf(
        '欢', '这', '们', '个', '说', '请', '买', '卖', '车', '电', '网', '钱', '问', '关', '没',
        '现', '过', '还', '进', '远', '点', '饭', '马', '红', '绿', '给', '经', '结', '药', '觉',
        '认', '让', '话', '该', '语', '谁', '谢', '贵', '费', '错', '长', '门', '间', '难', '鸡',
        '鱼', '汤', '为', '么', '吗', '书', '习', '产', '优', '会', '体', '儿', '兴', '写', '决',
        '净', '准', '几', '刚', '创', '办', '动', '区', '医', '华', '单', '卫', '厂', '厅', '压',
        '厨', '双', '发', '变', '号', '后', '听', '员', '团', '园', '国', '图', '圆', '场', '坏',
        '块', '声', '处', '备', '复', '够', '头', '学', '实', '宽', '宾', '对', '导', '将', '尽',
        '层', '岁', '带', '帮', '广', '庄', '庆', '应', '开', '张', '强', '归', '当', '录', '态',
        '总', '护', '报', '换', '数', '无', '时', '机', '来', '极', '标', '楼', '气', '涨', '满',
        '温', '热', '烧', '灯', '爱', '猪', '环', '画', '线', '练', '统', '维', '脑', '脚', '脏',
        '虾', '装', '见', '观', '规', '读', '调', '谈', '货', '质', '购', '资', '转', '轻', '运',
        '连', '迟', '选', '邮', '铁', '蛮',
    )

    @Test
    fun `audit 30-turn five minute dialogue pipeline`() {
        println("=== PART 1: 台灣國語 -> 南越語 (15 turns) ===")
        zhTurns.forEachIndexed { idx, zh ->
            val override = TaiwanMandarinConverter.lookupZhToViOverride(zh, VietnameseDialect.SOUTHERN)
            val simplified = TaiwanMandarinConverter.toSimplified(zh)
            println("ZH[${idx + 1}] 原句: $zh")
            if (override != null) {
                println("      -> [精準直譯] $override")
            } else {
                println("      -> [送入 ML Kit 的簡體] $simplified")
            }
            // Must never turn normal words into corrupted characters like 裤/玻/返/钟
            assertFalse("Corrupted 裤 in: $simplified", simplified.contains("裤"))
            assertFalse("Corrupted 玻 in: $simplified", simplified.contains("玻"))
            assertFalse("Corrupted 返 in: $simplified", simplified.contains("返"))
        }

        println("\n=== PART 2: 南越語 -> 台灣國語 (15 turns) ===")
        viTurns.forEachIndexed { idx, vi ->
            val override = TaiwanMandarinConverter.lookupViToZhOverride(vi)
            val normalized = VietnameseDialectConverter.toStandardNorthern(vi)
            val hinted = TaiwanMandarinConverter.applyViInputHints(normalized)
            println("VI[${idx + 1}] 原句: $vi")
            if (override != null) {
                println("      -> [精準直譯] $override")
                assertTrue("Override should have no leaked simplified chars: $override", override.none { it in forbiddenSimpLeak })
            } else {
                println("      -> [標準化越語] $normalized")
                if (hinted != normalized) {
                    println("      -> [含菜名/禮貌提示] $hinted")
                }
            }
        }

        println("\n=== PART 3: 北越 -> 南越 模擬回譯轉換稽核 ===")
        val mockMlKitViOutputs = listOf(
            "Bạn muốn ăn bát phở bò với một thìa và giấy vệ sinh không?",
            "Đi thẳng rồi rẽ phải vào ngõ phía trước.",
            "Hôm nay tắc đường quá, tôi đi ô tô đến công ty.",
            "Bật điều hòa lên, tôi thấy nóng quá.",
            "Tôi muốn mua thịt lợn, dưa chuột, mướp đắng, củ lạc và rau mùi.",
            "Bạn đội mũ bảo hiểm vào rồi mang về nhé.",
            "Chị ấy nói đắt quá, tôi bị ốm và đau đầu.",
            "Bố mẹ tôi thích uống nước chè với cốc nước lạnh.",
            "Anh ấy gọi taxi và trả tiền túi nilon.",
            "Món nem rán này ngon lắm, cho tôi thêm một đĩa.",
            "Vâng ạ, không có gì, đừng ngại.",
            "Tôi đi tìm chìa khóa để tắt điện.",
            "Tôi mua đôi tất, cái ô và kính mắt.",
            "Hiệu thuốc ở gần chỗ trông xe.",
            "Cho tôi một bát cơm và một bát canh.",
        )
        mockMlKitViOutputs.forEachIndexed { idx, north ->
            val south = VietnameseDialectConverter.localize(north, VietnameseDialect.SOUTHERN)
            println("DIALECT[${idx + 1}] 北越: $north")
            println("            南越: $south")
            assertFalse("Unchanged placeholder bug", south.isBlank())
        }

        println("\n=== PART 4: 簡體 ML Kit 回傳 -> 台灣繁體稽核 ===")
        val mockMlKitZhOutputs = listOf(
            "欢迎，尊敬的客人！请进。",
            "请问这个多少钱？",
            "我要搭地铁去火车站，再打车去飞机场。",
            "方便面和快餐可以打包，不要塑料袋。",
            "空调坏了，房东联系电工来看。",
            "我的手机没有无线网，需要充电宝。",
            "这个视频的质量挺好的，软件也要更新。",
            "我去药店买感冒药和创可贴。",
            "请问洗手间在哪里？我要买单。",
            "我发烧了，对这个药物过敏，工资明天发。",
        )
        mockMlKitZhOutputs.forEachIndexed { idx, simp ->
            val tw = TaiwanMandarinConverter.toTaiwanTraditional(simp, useTaiwanTerms = true)
            println("S2TW[${idx + 1}] 簡體: $simp")
            println("         台繁: $tw")
            val leaked = tw.filter { it in forbiddenSimpLeak }
            assertTrue("Leaked simplified chars '$leaked' in '$tw' (from '$simp')", leaked.isEmpty())
        }

        println("\n=== PART 5: 稽核抓到的錯誤回歸測試 ===")
        assertFalse(
            "Must not double 'bao' in bao nhiêu tiền",
            VietnameseDialectConverter.toStandardNorthern("Cái này bao nhiêu tiền?")
                .contains("bao bao", ignoreCase = true),
        )
        assertTrue(
            "Must convert Bố mẹ tôi -> Ba má tôi (not Bố má tôi)",
            VietnameseDialectConverter.localize(
                "Bố mẹ tôi thích uống nước chè.",
                VietnameseDialect.SOUTHERN,
            ).startsWith("Ba má tôi"),
        )
        assertTrue(
            "Must convert Ba má tôi -> Bố mẹ tôi (not Ba mẹ tôi)",
            VietnameseDialectConverter.toStandardNorthern("Ba má tôi thích uống nước trà.")
                .startsWith("Bố mẹ tôi"),
        )
        assertTrue(
            "Must not corrupt 'vô tình' into 'vào tình'",
            VietnameseDialectConverter.toStandardNorthern("Anh ấy vô tình làm đổ nước.")
                .contains("vô tình"),
        )
        assertTrue(
            "Must not corrupt 'bả vai' into 'bà ấy vai'",
            VietnameseDialectConverter.toStandardNorthern("Tôi bị đau bả vai.")
                .contains("bả vai"),
        )
        assertTrue(
            "Must still apply culinary hint to chả giò after dialect normalization",
            TaiwanMandarinConverter.applyViInputHints(
                VietnameseDialectConverter.toStandardNorthern("Em có dùng chả giò và cà phê sữa đá không?")
            ).contains("炸春卷"),
        )
        assertTrue(
            "Must keep 晚安 as good night (not 晚上好)",
            TaiwanMandarinConverter.toSimplified("晚安，下次見！").startsWith("晚安"),
        )
        assertTrue(
            "Must convert 沒關係 -> 没关系 without leaking 係",
            TaiwanMandarinConverter.toSimplified("沒關係，不要客氣。") == "没关系，不要客气。",
        )
        assertTrue(
            "Must convert 蠻舒服 -> 蛮舒服 without leaking 蠻",
            TaiwanMandarinConverter.toSimplified("這家店的冷氣好涼，蠻舒服的！").contains("蛮舒服"),
        )
        assertTrue(
            "Must convert 关系 -> 關係 in Taiwan Traditional",
            TaiwanMandarinConverter.toTaiwanTraditional("没关系，欢迎光临！").startsWith("沒關係"),
        )
    }

    @Test
    fun `real device screenshot regression checks`() {
        // 1. Speech recognizer returning Simplified Chinese must be normalized to Taiwan Traditional
        assertTrue(
            TaiwanMandarinConverter.toTaiwanTraditional("我们去买", useTaiwanTerms = true) == "我們去買",
        )
        val rawSpoken = "我们去买洪家喝"
        val normalizedTraditional = TaiwanMandarinConverter.toTaiwanTraditional(rawSpoken, useTaiwanTerms = true)
        val repaired = com.example.data.translator.SpokenPhraseHelper.fixSpokenZhTypos(normalizedTraditional)
        assertTrue("Expected 我們去買紅茶喝 but got: $repaired", repaired == "我們去買紅茶喝")

        // Ensure family name 洪家 outside drink/buy context is NOT altered
        assertTrue(
            com.example.data.translator.SpokenPhraseHelper.fixSpokenZhTypos("我住在洪家附近") == "我住在洪家附近",
        )

        // Exact offline override for 我們去買紅茶喝
        assertTrue(
            TaiwanMandarinConverter.lookupZhToViOverride(repaired, VietnameseDialect.SOUTHERN) ==
                "Mình đi mua hồng trà uống nha",
        )

        // 3. Vietnamese seafood noodle dish override + English pivot leak detection
        assertTrue(
            TaiwanMandarinConverter.lookupViToZhOverride("miến xào hải sản") == "海鮮炒冬粉",
        )
        assertTrue(
            com.example.data.translator.SpokenPhraseHelper.looksLikeLeakedEnglish(
                originalVi = "miến xào hải sản",
                mlKitZhOutput = "Smeri Fried Seafood",
            ),
        )
        assertFalse(
            com.example.data.translator.SpokenPhraseHelper.looksLikeLeakedEnglish(
                originalVi = "miến xào hải sản",
                mlKitZhOutput = "海鮮炒冬粉",
            ),
        )
    }
}
