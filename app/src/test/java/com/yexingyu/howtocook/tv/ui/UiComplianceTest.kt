package com.yexingyu.howtocook.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * W4（0.2.9）UI 整改护栏单测（不渲染界面，直接核对源码 / 资源 / 常量）：
 * - P0：顶栏不再重复「推荐/分类/收藏/最近」Tab；全工程无内部设计标签（方向 A/B/C、1920×1080）；
 * - P1：7 屏统一安全区（顶部 27 / 左右 48 设计 dp）与底部余量（提示条 28 + 10 = 38 设计 dp）；
 * - P1：分类侧栏不再有「其他」组重复全局导航；设置页 5 分组 + loading / 禁用 / 上次检查 / 重试；
 * - P1/P2：搜索页语义（输入条归结果区、键盘无行尾热门词 / 阶梯对称居中、无 T9 / 食材入口）、空态文案、资源清理、卡片副信息；
 * - 回归：0.2.8 面板 / 深链（catalog / 全部菜谱）未被 W4 改回。
 */
class UiComplianceTest {

    private val appMain: File = appMainDir()
    private val kotlinRoot: File = File(appMain, "java")
    private val resRoot: File = File(appMain, "res")
    private val tvRoot: File = File(kotlinRoot, "com/yexingyu/howtocook/tv")

    private val mainKotlin: List<File> =
        kotlinRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    private val mainRes: List<File> =
        resRoot.walkTopDown().filter { it.isFile && it.extension == "xml" }.toList()

    private fun src(name: String): String = File(tvRoot, name).readText(Charsets.UTF_8)

    @Test
    fun noInternalDesignLabelsAnywhereInMain() {
        val regex = Regex("方向 ?[ABC]|1920[×xX]1080")
        val hits = ArrayList<String>()
        for (file in mainKotlin + mainRes) {
            file.readText(Charsets.UTF_8).lineSequence().forEachIndexed { index, line ->
                if (regex.containsMatchIn(line)) hits += "${file.name}:${index + 1}: ${line.trim()}"
            }
        }
        assertTrue("不得出现内部设计标签（方向 A/B/C、1920×1080）：\n${hits.joinToString("\n")}", hits.isEmpty())
    }

    @Test
    fun mainTopBarHasNoDuplicateNavigationTabs() {
        val main = src("MainActivity.kt")
        assertFalse("顶栏不应再有 recommendTab", main.contains("recommendTab"))
        assertFalse("顶栏不应再有 tabSpecs", main.contains("tabSpecs"))
        assertTrue("顶栏应有唯一搜索入口 topSearchChip", main.contains("topSearchChip"))
        assertTrue("顶栏状态应为「离线 · N 道」", main.contains("离线 · \${repo.recipeCount} 道"))
        // 左栏仍是唯一全局导航（推荐/分类/收藏/最近/搜索 + 设置）
        for (key in listOf("recommend", "catalog", "favorites", "recent", "search", "settings")) {
            assertTrue("左栏应保留 $key 入口", main.contains("railItem(\"$key\""))
        }
        // 焦点链：Hero ↑ → 顶部搜索入口；提示条按钮 ↑ → 顶部搜索入口
        assertTrue(main.contains("heroStartBtn.nextFocusUpId = searchId"))
        assertTrue(main.contains("topSearchChip?.nextFocusDownId = heroStartBtn.id"))
        assertTrue(main.contains("updateBtn.nextFocusUpId = upId"))
    }

    @Test
    fun catalogSidebarNoLongerDuplicatesGlobalNavigation() {
        val catalog = src("CatalogActivity.kt")
        assertFalse(catalog.contains("sectionLabel(\"其他\")"))
        assertFalse(catalog.contains("recentItem"))
        assertFalse(catalog.contains("favItem"))
        assertFalse("侧栏不应再有「最近观看」项", catalog.contains("sidebarItem(this, \"最近观看\""))
        assertFalse("侧栏不应再有「收藏」项", catalog.contains("sidebarItem(this, \"收藏\""))
        assertFalse("侧栏不应再有「设置」项", catalog.contains("sidebarItem(this, \"设置\""))
        assertTrue("侧栏保留全部分类组", catalog.contains("sectionLabel(\"分类\")"))
        assertTrue(catalog.contains("Widgets.sidebarItem(this, \"全部\""))
    }

    @Test
    fun sharedSafeAreaAndBottomMarginConstantsAndUsage() {
        assertEquals(28f, TvActivity.HINT_BAR_HEIGHT_DP)
        assertEquals(38f, TvActivity.CONTENT_BOTTOM_MARGIN_DP)
        assertEquals(27f, TvActivity.SAFE_TOP_DP)
        assertEquals(48f, TvActivity.SAFE_SIDE_DP)
        // 内容底边距 ≥ 提示条高度 + 10 设计 dp 安全余量（20px）
        assertTrue(TvActivity.CONTENT_BOTTOM_MARGIN_DP >= TvActivity.HINT_BAR_HEIGHT_DP + 10f)

        val screens = listOf(
            "MainActivity.kt",
            "CatalogActivity.kt",
            "CollectionActivity.kt",
            "DetailActivity.kt",
            "CookActivity.kt",
            "SearchActivity.kt",
            "SettingsActivity.kt",
        )
        for (name in screens) {
            val text = src(name)
            assertFalse("$name 不应再用旧底部边距 bottom = 28f", text.contains("bottom = 28f"))
            assertTrue("$name 应使用 TvActivity.CONTENT_BOTTOM_MARGIN_DP", text.contains("TvActivity.CONTENT_BOTTOM_MARGIN_DP"))
            assertTrue("$name 应使用 TvActivity.SAFE_TOP_DP", text.contains("TvActivity.SAFE_TOP_DP"))
        }
        // 首页顶栏：顶部安全留白 = SAFE_TOP_DP（27）+ 栏高 31 = 58；右内边距用 SAFE_SIDE_DP；左栏 84 / 内缩 36
        val main = src("MainActivity.kt")
        assertTrue(main.contains("TOPBAR_PADDING_TOP_DP = TvActivity.SAFE_TOP_DP"))
        assertTrue(main.contains("TOPBAR_HEIGHT_DP = TOPBAR_PADDING_TOP_DP + 31f"))
        assertTrue(main.contains("setDesignPadding(24f, 0f, TvActivity.SAFE_SIDE_DP, 0f)"))
        assertTrue(main.contains("dp(84f)"))
        assertTrue(main.contains("setDesignPadding(36f, 11f, 0f, 9f)"))
        // 分类页：侧栏 157 宽 / 内缩 36；主区顶 27 右 48 左 12
        val catalog = src("CatalogActivity.kt")
        assertTrue(catalog.contains("dp(157f)"))
        assertTrue(catalog.contains("setDesignPadding(36f, 11f, 9f, 9f)"))
        assertTrue(catalog.contains("setDesignPadding(12f, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)"))
        // 设置页用 SAFE_SIDE_DP（左 48）
        assertTrue(src("SettingsActivity.kt").contains("setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)"))
    }

    @Test
    fun settingsPageIsGroupedWithLoadingAndRetryStates() {
        val settings = src("SettingsActivity.kt")
        for (group in listOf("应用信息", "数据包", "更新", "存储", "关于与许可")) {
            assertTrue("设置页缺少分组「$group」", settings.contains("panel(\"$group\")"))
        }
        assertTrue("检查更新应有 spinner", settings.contains("ProgressBar(this)"))
        assertTrue("检查更新进行中应禁用按钮", settings.contains("checkUpdateBtn.isEnabled = !packBusy"))
        assertTrue("应有上次检查时间", settings.contains("上次检查"))
        assertTrue("失败后按钮应显示重试", settings.contains("\"重试\""))
        assertTrue("应调用手动检查", settings.contains("checkManually("))
        assertTrue("应尝试/捕获后复位 busy（finally）", settings.contains("finally"))
        assertTrue("应保留回滚到内置包", settings.contains("回滚到内置数据包") && settings.contains("rollbackToBuiltinPack()"))
        assertTrue("应保留清空最近 / 收藏", settings.contains("清空最近观看") && settings.contains("清空收藏"))
        assertTrue("初始焦点应落在检查菜单更新", settings.contains("checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }"))
        // 去开发术语：不出现 versionCode / 包名 / builtin-v1 / 原子写入 / 返回首页 / 本地 JSON
        for (banned in listOf("versionCode", "包名", "builtin-v1", "原子写入", "返回首页", "本地 JSON")) {
            assertFalse("设置页不应出现开发术语「$banned」", settings.contains(banned))
        }
    }

    @Test
    fun searchPageNoLegacyInputsAndNoIngredientEntry() {
        val qaRegex = Regex("常用食材|按食材|搜索.*食材|T9|九宫格")
        val hits = ArrayList<String>()
        for (file in mainKotlin + mainRes) {
            file.readText(Charsets.UTF_8).lineSequence().forEachIndexed { index, line ->
                if (qaRegex.containsMatchIn(line)) hits += "${file.name}:${index + 1}: ${line.trim()}"
            }
        }
        assertTrue("UI 层不得出现食材推荐 / T9 / 九宫格入口或字样：\n${hits.joinToString("\n")}", hits.isEmpty())

        val search = src("SearchActivity.kt")
        assertTrue("result sub 统一用 RecipeFilters.cardSubtitle", search.contains("RecipeFilters.cardSubtitle(hit.recipe)"))
        assertTrue("BACK 区域判定走纯函数 SearchBackPolicy.zoneFor", search.contains("SearchBackPolicy.zoneFor("))
        // v0.3.1：删除键盘行尾热门词 chips（干净 0 残留）；键盘改「阶梯对称式」居中（QwertyLayout 纯函数）
        assertFalse("SearchActivity 不应再有 tailChip", search.contains("tailChip"))
        assertFalse("SearchActivity 不应再有 TailChip", search.contains("TailChip"))
        assertFalse("SearchActivity 不应再有 tailCounts", search.contains("tailCounts"))
        assertFalse("SearchActivity 不应再有 chipsHolder", search.contains("chipsHolder"))
        assertTrue("键盘容器水平居中（每行以屏幕中心线为轴）", search.contains("gravity = Gravity.CENTER_HORIZONTAL"))
        assertTrue("键盘几何走 QwertyLayout", search.contains("QwertyLayout.keyWidthDp(key, rowIndex)"))
        assertTrue("无命中时候选行留空（不重复）", search.contains("if (currentHits.isEmpty()) return \"\""))
    }

    @Test
    fun emptyStatesCopyAndCardMetaCleanup() {
        val main = src("MainActivity.kt")
        assertTrue(main.contains("暂无 15 分钟内的菜 · 可在分类页按时间筛选"))
        assertTrue(main.contains("bindEmptyHero()"))
        assertTrue(main.contains("暂无菜谱"))
        assertFalse(main.contains("\"约 \${quick.size} 道 ›\""))
        val detail = src("DetailActivity.kt")
        assertTrue(detail.contains("找不到这道菜谱 · 按 BACK 返回"))
        val cook = src("CookActivity.kt")
        assertTrue(cook.contains("\"备料清单\""))
        assertFalse(cook.contains("准备食材"))
        assertFalse(cook.contains("按 ▶ 继续下一步"))
        assertTrue(cook.contains("按 OK 或「下一步」继续"))
        val collection = src("CollectionActivity.kt")
        assertTrue(collection.contains("clearBtn.isFocusable = hasItems"))

        val card = File(File(kotlinRoot, "com/yexingyu/howtocook/tv/ui"), "RecipeCardView.kt").readText(Charsets.UTF_8)
        assertTrue("卡片副标题用次文字色", card.contains("subView = context.textView(\"\", subDesignSp, context.color(R.color.on_surface_variant))"))
    }

    @Test
    fun unusedResourcesRemovedAndNoDimenOrIntegerRefs() {
        assertFalse("dimens.xml 应已删除（未使用）", File(resRoot, "values/dimens.xml").exists())
        assertFalse("integers.xml 应已删除（未使用）", File(resRoot, "values/integers.xml").exists())
        val strings = File(resRoot, "values/strings.xml").readText(Charsets.UTF_8)
        for (removed in listOf("main_brand", "main_tagline", "main_status_loaded")) {
            assertFalse("strings.xml 不应再有未使用的 $removed", strings.contains(removed))
        }
        assertTrue(strings.contains("main_status_loading"))
        assertTrue(strings.contains("main_status_failed"))
        for (file in mainKotlin) {
            val text = file.readText(Charsets.UTF_8)
            assertFalse("${file.name} 不应引用 R.dimen", text.contains("R.dimen."))
            assertFalse("${file.name} 不应引用 R.integer", text.contains("R.integer."))
        }
    }

    @Test
    fun hintBarRightTextsAreFunctionalStatusNotDesignLabels() {
        val rightTextRegex = Regex("rightText\\s*=\\s*([^\n]+)")
        for (file in mainKotlin) {
            val text = file.readText(Charsets.UTF_8)
            if (file.name == "TvActivity.kt" || file.name == "HintBarView.kt") continue
            rightTextRegex.findAll(text).forEach { match ->
                val expr = match.groupValues[1]
                assertFalse("${file.name} rightText 不应是方向/画布标签：$expr", expr.contains("方向"))
            }
        }
        assertTrue(src("MainActivity.kt").contains("rightText = \"HowToCook TV · 离线\""))
        assertTrue(src("CatalogActivity.kt").contains("HINT_RIGHT = \"分类 · 离线\""))
        assertTrue(src("CookActivity.kt").contains("HINT_RIGHT = \"做饭模式 · 离线\""))
        assertTrue(src("SearchActivity.kt").contains("rightText = \"搜索 · 离线\""))
        assertTrue(src("SettingsActivity.kt").contains("rightText = \"设置 · 离线\""))
        assertTrue(src("DetailActivity.kt").contains("rightText = \"菜谱详情 · 离线\""))
        assertTrue(src("CollectionActivity.kt").contains("hintRightText()"))
    }

    @Test
    fun panelAndDeepLinksFrom028ArePreserved() {
        assertTrue(src("logic/DeepLinks.kt").contains("ACTION_CATALOG = \"howtocooktv://catalog\""))
        assertTrue(src("logic/PanelSnapshot.kt").contains("\"全部菜谱\""))
        assertTrue(src("logic/PanelSnapshot.kt").contains("\"catalog\""))
        assertFalse(src("logic/PanelSnapshot.kt").contains("按食材"))
        // 版本：v0.3.1 / vc13（v0.3.0 已发布 → 搜索页整改升版 v0.3.1）
        val gradle = File(appMain.parentFile?.parentFile, "build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(gradle.contains("versionCode = 13"))
        assertTrue(gradle.contains("versionName = \"0.3.1\""))
    }

    private fun appMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(System.getProperty("user.dir") ?: ".", "src/main"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main"),
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").isFile }
            ?: error("找不到 app/src/main（cwd=${System.getProperty("user.dir")}）")
    }
}
