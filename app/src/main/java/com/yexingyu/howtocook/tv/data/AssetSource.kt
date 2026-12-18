package com.yexingyu.howtocook.tv.data

import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * 数据层只依赖这个抽象：Android 端走 assets（[AndroidAssetSource]），
 * JVM 单测走本地目录（[DirectoryAssetSource]），同一套解析/搜索逻辑两边共用。
 *
 * 所有路径都是「相对数据包根」的路径（如 `data/recipes.json`、`covers/xxx.webp`），
 * 由具体实现决定根在哪（内置 assets 或 `filesDir/packs/<packId>/`）。
 */
interface AssetSource {
    fun exists(path: String): Boolean

    fun open(path: String): InputStream

    /** 列出目录下的直接子项名字（不含路径前缀）。 */
    fun list(dir: String): List<String>

    /**
     * 把包内相对路径解析成图片加载器（Glide）可读的 URI：
     * 内置 assets → `file:///android_asset/<path>`；外部目录 → `file://<absPath>`。
     */
    fun uri(path: String): String?
}

class DirectoryAssetSource(private val root: File) : AssetSource {
    override fun exists(path: String): Boolean = File(root, path).isFile

    override fun open(path: String): InputStream = FileInputStream(File(root, path))

    override fun list(dir: String): List<String> = File(root, dir).list()?.toList() ?: emptyList()

    override fun uri(path: String): String {
        val abs = File(root, path).absolutePath.replace('\\', '/')
        return "file://" + if (abs.startsWith("/")) abs else "/$abs"
    }
}

/** assets 下的固定路径（相对数据包根）。封面路径来自 recipes.json 的 cover.file / cover.fullFile。 */
object AssetPaths {
    const val RECIPES = MenuPackFiles.DEFAULT_RECIPES
    const val TIPS = MenuPackFiles.DEFAULT_TIPS
    const val SEARCH_INDEX = MenuPackFiles.DEFAULT_SEARCH_INDEX
    const val PLACEHOLDER = MenuPackFiles.DEFAULT_PLACEHOLDER
    const val MENU_PACK = MenuPackFiles.DEFAULT_MANIFEST
    const val COVERS = "covers"
    const val COVERS_FULL = "covers/full"
}
