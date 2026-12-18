package com.yexingyu.howtocook.tv.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * 0.4.0 语音播报纯逻辑单测（不启动 Android TextToSpeech：JVM 单测里只覆盖
 * [CookSpeechPolicy] 的文本清洗、locale 回退链、setLanguage 返回值判定 与状态枚举契约）。
 */
class CookSpeechTest {

    @Test
    fun sanitizeKeepsPlainCookingTextIntact() {
        val text = "鸡翅中清洗后擦干水分，每个鸡翅两面各划 2 刀，方便入味。"
        assertEquals(text, CookSpeechPolicy.sanitize(text))
        assertEquals("放入空气炸锅 180 度 10 分钟", CookSpeechPolicy.sanitize("  放入空气炸锅 180 度 10 分钟  "))
    }

    @Test
    fun sanitizeStripsMarkdownHtmlLinksAndZeroWidth() {
        assertEquals("腌制 10 分钟", CookSpeechPolicy.sanitize("**腌制** 10 分钟"))
        assertEquals("点击这里查看", CookSpeechPolicy.sanitize("点击[这里](https://example.com/a?b=1)查看"))
        assertEquals("步骤", CookSpeechPolicy.sanitize("![图](a.webp)步骤"))
        assertEquals("加盐", CookSpeechPolicy.sanitize("<b>加盐</b>"))
        assertEquals("淀粉 30g", CookSpeechPolicy.sanitize("`淀粉` 30g"))
        assertEquals("加盐", CookSpeechPolicy.sanitize("加\u200B盐\uFEFF"))
        assertEquals("第一行 第二行", CookSpeechPolicy.sanitize("第一行\n第二行"))
        assertEquals("注意", CookSpeechPolicy.sanitize("# 注意 ###"))

        val cleaned = CookSpeechPolicy.sanitize("**关键** [步骤](x) <i>别糊锅</i>\n~真的~")
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("<"))
        assertFalse(cleaned.contains("("))
        assertFalse(cleaned.contains("\n"))
        assertTrue(cleaned.contains("关键"))
        assertTrue(cleaned.contains("步骤"))
        assertTrue(cleaned.contains("别糊锅"))
    }

    @Test
    fun sanitizeBlankInputsAndLengthCap() {
        assertEquals("", CookSpeechPolicy.sanitize(""))
        assertEquals("", CookSpeechPolicy.sanitize("   \n\t  "))
        assertEquals("", CookSpeechPolicy.sanitize("** **"))

        val long = CookSpeechPolicy.sanitize("长".repeat(CookSpeechPolicy.MAX_SPEAK_CHARS + 300))
        assertEquals(CookSpeechPolicy.MAX_SPEAK_CHARS, long.length)

        val sentenceCap = CookSpeechPolicy.sanitize(("大火翻炒。" .repeat(200)))
        assertTrue(sentenceCap.length <= CookSpeechPolicy.MAX_SPEAK_CHARS)
        assertTrue(sentenceCap.isNotEmpty())
    }

    @Test
    fun localeChainFallsBackFromSimplifiedChineseToChinese() {
        assertEquals(
            listOf(Locale.SIMPLIFIED_CHINESE, Locale.CHINESE),
            CookSpeechPolicy.localeChain,
        )
        // 有简体中文 → 用简体中文
        assertEquals(
            Locale.SIMPLIFIED_CHINESE,
            CookSpeechPolicy.chooseLocale(listOf(Locale.US, Locale.SIMPLIFIED_CHINESE)),
        )
        // 没有简体中文、只有泛中文 → 回退
        assertEquals(Locale.CHINESE, CookSpeechPolicy.chooseLocale(listOf(Locale.US, Locale.CHINESE)))
        // 只有繁体中文 → 用现成的中文语言（不再硬套简体）
        assertEquals(Locale.TRADITIONAL_CHINESE, CookSpeechPolicy.chooseLocale(listOf(Locale.US, Locale.TRADITIONAL_CHINESE)))
        // 完全没有中文 → null（→ UNAVAILABLE 静默降级）
        assertNull(CookSpeechPolicy.chooseLocale(listOf(Locale.US, Locale.JAPANESE)))
        assertNull(CookSpeechPolicy.chooseLocale(emptyList()))
    }

    @Test
    fun setLanguageResultJudgement() {
        // TextToSpeech.setLanguage：0/1/2 可用（LANG_AVAILABLE / LANG_COUNTRY_AVAILABLE / LANG_COUNTRY_VAR_AVAILABLE）
        assertTrue(CookSpeechPolicy.isLanguageSupported(0))
        assertTrue(CookSpeechPolicy.isLanguageSupported(1))
        assertTrue(CookSpeechPolicy.isLanguageSupported(2))
        // -1（LANG_MISSING_DATA / ERROR）、-2（LANG_NOT_SUPPORTED）不可用
        assertFalse(CookSpeechPolicy.isLanguageSupported(-1))
        assertFalse(CookSpeechPolicy.isLanguageSupported(-2))
        assertFalse(CookSpeechPolicy.isLanguageSupported(Int.MIN_VALUE))
    }

    @Test
    fun stateEnumContract() {
        assertEquals(
            listOf("IDLE", "INITIALIZING", "READY", "UNAVAILABLE"),
            CookSpeechState.entries.map { it.name },
        )
    }
}
