package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** 占位封面的纯 Kotlin 规则：色值解析、首字、分类调色板回退。 */
class PlaceholderPaletteTest {

    @Test
    fun parsesHexColors() {
        assertEquals(0xFFFF7A2F.toInt(), ColorHex.parse("#FF7A2F"))
        assertEquals(0xFF17120F.toInt(), ColorHex.parse("17120F"))
        assertEquals(0x80112233.toInt(), ColorHex.parse("#80112233"))
        assertEquals(0xFFFFFFFF.toInt(), ColorHex.parse("#FFF"))
        assertEquals(0xFF000000.toInt(), ColorHex.parse("not-a-color"))
        assertEquals(0xFF00FF00.toInt(), ColorHex.parse(null, 0xFF00FF00.toInt()))
    }

    @Test
    fun glyphUsesFirstCharacterOfDishName() {
        assertEquals("西", PlaceholderGlyph.firstChar("西红柿炒鸡蛋"))
        assertEquals("B", PlaceholderGlyph.firstChar("B52轰炸机"))
        assertEquals("M", PlaceholderGlyph.firstChar("Mojito莫吉托"))
        assertEquals("酸", PlaceholderGlyph.firstChar("酸梅汤（半成品加工）"))
        assertEquals("菜", PlaceholderGlyph.firstChar(""))
        assertEquals("菜", PlaceholderGlyph.firstChar("   "))
    }

    @Test
    fun palettesResolveCategoryAndFallBack() {
        val file = PlaceholderFile(
            categories = listOf(
                PlaceholderCategory(
                    category = "soup",
                    nameZh = "汤与粥",
                    gradient = listOf("#33271A", "#261D14"),
                    accent = "#E0A85C",
                    tint = "#F4D2A2",
                    icon = PlaceholderIcon(slug = "soup"),
                ),
            ),
            fallback = PlaceholderCategory(
                category = null,
                nameZh = "未知",
                gradient = listOf("#25231E", "#1C1A16"),
                accent = "#B3AC97",
                tint = "#DAD5C6",
                icon = PlaceholderIcon(slug = "box"),
            ),
        )
        val palettes = PlaceholderPalettes.from(file)
        val soup = palettes.forCategory("soup")
        assertEquals("汤与粥", soup.nameZh)
        assertEquals(0xFF33271A.toInt(), soup.topColor)
        assertEquals(0xFF261D14.toInt(), soup.bottomColor)
        assertEquals(0xFFE0A85C.toInt(), soup.accent)
        assertEquals(0xFFF4D2A2.toInt(), soup.tint)
        assertEquals("soup", soup.iconSlug)

        val fallback = palettes.forCategory("missing")
        assertEquals("未知", fallback.nameZh)
        assertEquals("box", fallback.iconSlug)
        assertEquals(PlaceholderPalettes.DEFAULT_FALLBACK, PlaceholderPalettes.from(PlaceholderFile()).forCategory(null))
    }
}
