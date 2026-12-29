package com.example

import com.example.data.model.VietnameseDialect
import com.example.data.translator.TaiwanMandarinConverter
import com.example.data.translator.VietnameseDialectConverter
import org.junit.Assert.assertEquals
import org.junit.Test

class TaiwanMandarinConverterTest {

    @Test
    fun `simplified to traditional has zero character drift`() {
        assertEquals("歡迎，貴賓", TaiwanMandarinConverter.toTaiwanTraditional("欢迎，尊敬的客人"))
        assertEquals("你明天要上班嗎", TaiwanMandarinConverter.toTaiwanTraditional("你明天要上班吗"))
        assertEquals("請問這個多少錢", TaiwanMandarinConverter.toTaiwanTraditional("请问这个多少钱"))
    }

    @Test
    fun `traditional to simplified preserves meaning without corruption`() {
        assertEquals("你明天要上班吗", TaiwanMandarinConverter.toSimplified("你明天要上班吗"))
        assertEquals("请问这个多少钱", TaiwanMandarinConverter.toSimplified("請問這個多少錢"))
        assertEquals("我要搭地铁去机场", TaiwanMandarinConverter.toSimplified("我要搭捷運去機場"))
    }

    @Test
    fun `culinary and hospitality overrides work accurately`() {
        assertEquals("牛肉河粉", TaiwanMandarinConverter.lookupViToZhOverride("phở bò"))
        assertEquals("牛肉河粉", TaiwanMandarinConverter.lookupViToZhOverride("Phở bò!"))
        assertEquals("歡迎光臨，貴賓您好", TaiwanMandarinConverter.lookupViToZhOverride("xin chào quý khách"))
        assertEquals("chả giò", TaiwanMandarinConverter.lookupZhToViOverride("炸春捲", VietnameseDialect.SOUTHERN))
        assertEquals("nem rán", TaiwanMandarinConverter.lookupZhToViOverride("炸春捲", VietnameseDialect.NORTHERN))
        assertEquals("phở bò", TaiwanMandarinConverter.lookupZhToViOverride("牛肉河粉", VietnameseDialect.SOUTHERN))
        assertEquals("bánh mì", TaiwanMandarinConverter.lookupZhToViOverride("法國麵包", VietnameseDialect.SOUTHERN))
        assertEquals("bánh mì", TaiwanMandarinConverter.lookupZhToViOverride("法国面包", VietnameseDialect.SOUTHERN))
        assertEquals("Bạn khỏe không?", TaiwanMandarinConverter.lookupZhToViOverride("你好吗", VietnameseDialect.SOUTHERN))
        assertEquals(
            "Ngày mai bạn có đi làm không?",
            TaiwanMandarinConverter.lookupZhToViOverride("你明天要上班吗", VietnameseDialect.SOUTHERN),
        )
    }

    @Test
    fun `southern vietnamese dialect conversion handles word boundaries safely`() {
        assertEquals(
            "Tôi muốn một ly nước và một chén cơm.",
            VietnameseDialectConverter.localize("Tôi muốn một cốc nước và một bát cơm.", VietnameseDialect.SOUTHERN),
        )
        assertEquals(
            "Tắt máy lạnh rồi quẹo trái.",
            VietnameseDialectConverter.localize("Tắt điều hòa rồi rẽ trái.", VietnameseDialect.SOUTHERN),
        )
    }
}
