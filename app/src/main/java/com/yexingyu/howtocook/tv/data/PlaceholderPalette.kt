package com.yexingyu.howtocook.tv.data

/**
 * 占位封面的分类配色与首字规则（纯 Kotlin，无 Android 依赖，JVM 单测可直接验证）。
 * 色值来源：assets/data/placeholder.json（paletteA：gradient 两色 / accent / tint / icon）。
 */
data class PlaceholderPalette(
    val categoryKey: String,
    val nameZh: String,
    /** 135° 渐变两色（ARGB Int）。 */
    val gradient: List<Int>,
    val accent: Int,
    val tint: Int,
    val iconSlug: String,
) {
    val topColor: Int get() = gradient.getOrElse(0) { accent }
    val bottomColor: Int get() = gradient.getOrElse(1) { topColor }
}

data class PlaceholderPaletteMap(
    val byCategory: Map<String, PlaceholderPalette>,
    val fallback: PlaceholderPalette,
) {
    fun forCategory(categoryKey: String?): PlaceholderPalette =
        categoryKey?.let { byCategory[it] } ?: fallback
}

/** 0xRRGGBB / 0xAARRGGBB / #RGB 形式色值解析。 */
object ColorHex {
    fun parse(hex: String?, fallback: Int = 0xFF000000.toInt()): Int {
        val text = hex?.trim()?.removePrefix("#") ?: return fallback
        return try {
            when (text.length) {
                6 -> (0xFF000000.toInt() or text.toLong(16).toInt())
                8 -> text.toLong(16).toInt()
                3 -> {
                    val r = text[0].digitToInt(16)
                    val g = text[1].digitToInt(16)
                    val b = text[2].digitToInt(16)
                    0xFF000000.toInt() or (r * 17 shl 16) or (g * 17 shl 8) or (b * 17)
                }
                else -> fallback
            }
        } catch (_: NumberFormatException) {
            fallback
        }
    }
}

/** 占位封面首字：菜名第一个字符（汉字取首字，字母/数字开头取首字符）。 */
object PlaceholderGlyph {
    fun firstChar(name: String): String {
        val text = name.trim()
        if (text.isEmpty()) return "菜"
        val first = text.codePointAt(0)
        return String(Character.toChars(first))
    }
}

object PlaceholderPalettes {
    const val FALLBACK_CATEGORY = "unknown"
    const val FALLBACK_NAME = "未知"
    const val FALLBACK_ICON = "box"

    /** 内置兜底配色（= placeholder.json fallback / 深色暖调 surface2 + outline）。 */
    val DEFAULT_FALLBACK = PlaceholderPalette(
        categoryKey = FALLBACK_CATEGORY,
        nameZh = FALLBACK_NAME,
        gradient = listOf(0xFF25231E.toInt(), 0xFF1C1A16.toInt()),
        accent = 0xFFB3AC97.toInt(),
        tint = 0xFFDAD5C6.toInt(),
        iconSlug = FALLBACK_ICON,
    )

    fun from(file: PlaceholderFile): PlaceholderPaletteMap {
        val palettes = file.categories
            .mapNotNull { category -> toPalette(category) }
            .associateBy { it.categoryKey }
        val fallback = file.fallback?.let { toPalette(it, FALLBACK_CATEGORY) } ?: DEFAULT_FALLBACK
        return PlaceholderPaletteMap(palettes, fallback)
    }

    private fun toPalette(
        category: PlaceholderCategory,
        defaultKey: String? = null,
    ): PlaceholderPalette? {
        val key = category.category ?: defaultKey ?: return null
        val gradient = category.gradient.map { ColorHex.parse(it) }
        if (gradient.isEmpty() && category.accent.isEmpty() && category.tint.isEmpty()) return null
        return PlaceholderPalette(
            categoryKey = key,
            nameZh = category.nameZh,
            gradient = gradient,
            accent = ColorHex.parse(category.accent, ColorHex.parse(category.tint, 0xFFFFFFFF.toInt())),
            tint = ColorHex.parse(category.tint, ColorHex.parse(category.accent, 0xFFFFFFFF.toInt())),
            iconSlug = category.icon.slug.ifEmpty { FALLBACK_ICON },
        )
    }
}
