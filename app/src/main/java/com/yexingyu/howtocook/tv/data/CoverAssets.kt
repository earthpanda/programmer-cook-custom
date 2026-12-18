package com.yexingyu.howtocook.tv.data

/**
 * 封面 / 包内资源的 URI 解析入口：Application 启动时安装为「当前数据包根」解析
 * （`RecipeRepository.coverUri` → `AssetSource.uri`，内置包 = `file:///android_asset/...`，
 * 外部数据包 = `file://<filesDir/packs/...>`）。未安装时回退到内置 assets 根。
 */
object CoverAssets {
    @Volatile
    private var resolver: ((Recipe, Boolean) -> String?)? = null

    fun install(resolver: (Recipe, Boolean) -> String?) {
        this.resolver = resolver
    }

    fun uriFor(recipe: Recipe, full: Boolean = false): String? {
        resolver?.let { return it(recipe, full) }
        val path = if (full) {
            recipe.fullCoverAssetPath ?: recipe.coverAssetPath
        } else {
            recipe.coverAssetPath
        }
        if (!recipe.hasCover || path.isNullOrBlank()) return null
        return "file:///android_asset/$path"
    }
}
