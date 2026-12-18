package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.Serializable
import java.io.File

/**
 * 菜单数据包（MenuPack）模型：
 * - 当前只读随 APK 内置的 assets 数据包（`assets/data/menu-pack.json`）；
 * - 预留将来从 `filesDir/packs/<packId>/` 加载可热更新的外部数据包（同 packId 且 packVersion 更高则覆盖内置包）；
 * - 数据包内的资源（`data/` 目录下的 JSON 与 `covers/` 目录下的 WebP）都按「数据包根」解析相对路径。
 */
@Serializable
data class MenuPackManifest(
    @Serializable(with = FlexibleIntSerializer::class)
    val schemaVersion: Int = 1,
    val packId: String = "",
    /** 0.2.6 起容错：字符串数字（如 `"3"`）也接受为 Int；非整数仍拒绝。 */
    @Serializable(with = FlexibleIntSerializer::class)
    val packVersion: Int = 1,
    val generatedAt: String? = null,
    /** 兼容旧字段名（只有 version 的包也能读）。 */
    @Serializable(with = FlexibleIntSerializer::class)
    val version: Int? = null,
    /** 最低要求的 App versionCode（0 = 不限制）。 */
    @Serializable(with = FlexibleIntSerializer::class)
    val minAppVersion: Int = 0,
    val name: String = "",
    val description: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val recipeCount: Int = 0,
    /** 预留：外部数据包 zip/清单的 sha256 校验值（内置包为空）。 */
    val sha256: String = "",
    val sources: List<MenuPackSource> = emptyList(),
    val files: MenuPackFiles = MenuPackFiles(),
    val coversRoot: String = "covers",
) {
    /** 实际生效的 packVersion（优先 `packVersion`，缺省回落旧字段 `version`，再缺省 1）。 */
    val effectiveVersion: Int
        get() = if (packVersion > 0) packVersion else (version ?: 1)
}

@Serializable
data class MenuPackSource(
    val sourceId: String = SourceIds.DEFAULT,
    val name: String = SourceIds.DEFAULT_NAME,
    val url: String = SourceIds.DEFAULT_URL,
    val author: String = SourceIds.DEFAULT_AUTHOR,
    val license: String = SourceIds.DEFAULT_LICENSE,
    val licenseName: String = SourceIds.DEFAULT_LICENSE_NAME,
    val licenseUrl: String = SourceIds.DEFAULT_LICENSE_URL,
    @Serializable(with = FlexibleIntSerializer::class)
    val recipeCount: Int = 0,
)

/** 数据包内各数据文件的相对路径（相对数据包根）。 */
@Serializable
data class MenuPackFiles(
    val recipes: String = DEFAULT_RECIPES,
    val searchIndex: String = DEFAULT_SEARCH_INDEX,
    val placeholder: String = DEFAULT_PLACEHOLDER,
    val tips: String = DEFAULT_TIPS,
) {
    companion object {
        const val DEFAULT_MANIFEST = "data/menu-pack.json"
        const val DEFAULT_RECIPES = "data/recipes.json"
        const val DEFAULT_SEARCH_INDEX = "data/search-index.json"
        const val DEFAULT_PLACEHOLDER = "data/placeholder.json"
        const val DEFAULT_TIPS = "data/tips.json"
    }
}

/** 数据包存放位置：内置 assets（随 APK）或外部目录（filesDir/packs/<packId>/）。 */
enum class PackLocation { BUILTIN_ASSETS, EXTERNAL_DIR }

data class MenuPack(
    val manifest: MenuPackManifest,
    val location: PackLocation = PackLocation.BUILTIN_ASSETS,
    /** EXTERNAL_DIR 时指向 `filesDir/packs/<packId>`；内置包为 null。 */
    val rootDir: File? = null,
    /** 内置包在 assets 里的前缀（当前为 ""；预留给 `assets/packs/<packId>/`）。 */
    val assetPrefix: String = "",
) {
    val packId: String get() = manifest.packId
    val packVersion: Int get() = manifest.effectiveVersion
    val isBuiltin: Boolean get() = location == PackLocation.BUILTIN_ASSETS
    val displayName: String get() = manifest.name.ifBlank { packId }
    val recipeCount: Int get() = manifest.recipeCount

    /** 主来源（数据包声明的第一个 source；缺省 howtocook）。 */
    val primarySourceId: String
        get() = manifest.sources.firstOrNull()?.sourceId?.takeIf { it.isNotBlank() } ?: SourceIds.DEFAULT

    val primarySource: MenuPackSource
        get() = manifest.sources.firstOrNull() ?: MenuPackSource(sourceId = primarySourceId)
}
