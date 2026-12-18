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
        // 首页顶栏：顶部安全留白 = SAFE_TOP_DP（27）+ 栏高 28 = 55；右内边距用 SAFE_SIDE_DP；左栏 84 / 内缩 36
        val main = src("MainActivity.kt")
        assertTrue(main.contains("TOPBAR_PADDING_TOP_DP = TvActivity.SAFE_TOP_DP"))
        assertTrue(main.contains("TOPBAR_HEIGHT_DP = TOPBAR_PADDING_TOP_DP + 28f"))
        assertTrue(main.contains("setDesignPadding(24f, 0f, TvActivity.SAFE_SIDE_DP, 0f)"))
        assertTrue(main.contains("RAIL_WIDTH_DP = 84f"))
        assertTrue(main.contains("dp(RAIL_WIDTH_DP)"))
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
        // v0.4.0：顶部「候选：……」摘要行已整体删除（与结果列表重复、又挤占结果区高度）；命中数仍保留在顶栏右侧
        assertFalse("SearchActivity 不应再有顶部候选摘要行", search.contains("候选："))
        assertFalse("SearchActivity 不应再有 candidateText", search.contains("candidateText"))
        assertFalse("SearchActivity 不应再有 buildCandidateLine", search.contains("buildCandidateLine"))
        assertTrue("顶栏右侧保留「命中 N 道」", search.contains("\"命中 \${currentHits.size} 道\""))
        assertTrue("结果行继续标注命中方式（首字母 / 全拼 / 精确 等）", search.contains("SearchQueries.matchLabel(hit)"))
    }

    /**
     * v0.4.0：搜索页「结果 / 候选与键盘重合」修复护栏（源码级，不渲染界面）：
     * - 结果区（resultsScroll）**仅本页**严格裁剪：clipChildren=true + clipToPadding=true（全局 FocusableScrollView 默认 false 不动）；
     * - 结果区底部留 12–16 设计 dp（RESULT_BOTTOM_GAP_DP = 14），最后一条结果停在键盘上方不贴分隔线；
     * - 键盘区包在贴底的停靠区里：通栏不透明底色（bg_sunken）+ 顶部细分隔线 → 视觉彻底分层；
     * - 纵向三段：顶栏固定 → resultsScroll weight=1 → 键盘停靠区 wrap_content；不再有「候选：」摘要行。
     */
    @Test
    fun searchResultAreaClipIsolatedFromKeyboard() {
        val search = src("SearchActivity.kt")
        // 结果区严格裁剪（本页单独设置）
        assertTrue("resultsScroll 必须 clipChildren = true", search.contains("clipChildren = true"))
        assertTrue("resultsScroll 必须 clipToPadding = true", search.contains("clipToPadding = true"))
        assertTrue(
            "裁剪设置必须在 resultsScroll 的 apply 块内（仅本页生效）",
            Regex("resultsScroll = FocusableScrollView\\(this\\)\\.apply \\{[^}]*clipChildren = true", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(search),
        )
        // 底部留白 12–16 设计 dp
        assertTrue("RESULT_BOTTOM_GAP_DP 常量应为 14f", search.contains("const val RESULT_BOTTOM_GAP_DP = 14f"))
        val gap = Regex("const val RESULT_BOTTOM_GAP_DP = ([0-9.]+)f").find(search)?.groupValues?.get(1)?.toFloatOrNull()
        assertTrue("结果区底部留白应在 12–16 设计 dp 之间，实际=$gap", gap != null && gap >= 12f && gap <= 16f)
        assertTrue("结果区底部内边距使用 RESULT_BOTTOM_GAP_DP", search.contains("setDesignPadding(2f, 0f, 2f, RESULT_BOTTOM_GAP_DP)"))
        // 键盘停靠区：不透明底色 + 顶部细分隔线
        assertTrue("键盘停靠区不透明底色 bg_sunken", search.contains("setBackgroundColor(color(R.color.bg_sunken))"))
        assertTrue("分隔线用 outline 细线", search.contains("View(this).apply { setBackgroundColor(color(R.color.outline)) }"))
        assertTrue("键盘面板包在停靠区里", search.contains("keyboardDock.addView(") && search.contains("keyboardPanel"))
        // 纵向三段：结果区 weight=1、键盘停靠区 wrap_content 贴底
        assertTrue("结果区 weight=1 撑满上方", search.contains("linearParams(\n                height = 0,") || search.contains("apply { weight = 1f }"))
        // 全局 FocusableScrollView 不得被子页改动（默认 clipChildren=false / clipToPadding=false 保持）
        val scroll = File(File(kotlinRoot, "com/yexingyu/howtocook/tv/ui"), "FocusableScrollView.kt").readText(Charsets.UTF_8)
        assertTrue("FocusableScrollView 全局默认仍为 clipToPadding = false", scroll.contains("clipToPadding = false"))
        assertTrue("FocusableScrollView 全局默认仍为 clipChildren = false", scroll.contains("clipChildren = false"))
    }

    /**
     * 0.4.0（B1）首页按 01-home 落地：三段结构 + 一桌菜 / 今晚菜单 + 今日小技巧 + 按场景找 6 场景 + 新 token。
     * （源码级护栏，不渲染界面）
     */
    @Test
    fun homeFollowsV040Design() {
        val main = src("MainActivity.kt")
        val home = src("ui/HomeContent.kt")
        // 顶栏：本机时间 + 问候（HH:mm · 早饭/午饭/晚饭/夜宵时间）
        assertTrue("顶栏时间问候走 HomeContent.clockLine", main.contains("HomeContent.clockLine("))
        assertTrue(home.contains("GREETING_BREAKFAST") && home.contains("GREETING_LUNCH"))
        assertTrue(home.contains("GREETING_DINNER") && home.contains("GREETING_NIGHT"))
        // 第一行：Hero + 一桌菜（TableComboPicker.pick 排除当前 Hero）/ 今晚菜单联动（UserStore.tonightMenuUids）
        assertTrue("一桌菜走 TableComboPicker.pick", main.contains("TableComboPicker.pick("))
        assertTrue("自动搭配排除当前 Hero", main.contains("excludeUid = currentHero?.uid"))
        assertTrue("今晚菜单联动 UserStore.tonightMenuUids", main.contains("store.tonightMenuUids()"))
        assertTrue("今晚菜单标题 / 副标题走 HomeContent", main.contains("HomeContent.tableTitle(") && main.contains("HomeContent.tableSubtitle("))
        assertTrue("今晚菜单超过 3 道显示「还有 N 道」", home.contains("还有 \$extra 道") && main.contains("HomeContent.tonightFoot("))
        assertTrue("换一桌只在自动搭配模式出现", main.contains("HomeContent.TABLE_REPLACE_LABEL") && main.contains("HomeContent.TONIGHT_CLEAR_LABEL"))
        // 第二行：继续做饭（最多 3 张、无进度整行隐藏）+ 今日小技巧（TipOfDay.pickToday → TipActivity）
        assertTrue("今日小技巧走 TipOfDay.pickToday", main.contains("TipOfDay.pickToday(repo.tips())"))
        assertTrue("小技巧卡点击进 TipActivity", main.contains("TipActivity.intent(this, tip.id)"))
        assertTrue("继续做饭取最近 3 条", main.contains("MAX_CONTINUE_CARDS = 3") && main.contains(".take(MAX_CONTINUE_CARDS)"))
        assertTrue("无进度时左侧隐藏不空占位", main.contains("progress.isNotEmpty()"))
        // 第三行：按场景找 6 场景（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥 / 一桌菜）
        assertTrue("场景卡走 HomeContent.scenes()", main.contains("HomeContent.scenes()"))
        for (token in listOf("30 分钟内", "新手友好", "空气炸锅", "早餐", "汤与粥", "一桌菜")) {
            assertTrue("场景卡应有「$token」", home.contains("\"$token\""))
        }
        assertTrue("空气炸锅 → RecipeFilter.AIR_FRYER", home.contains("RecipeFilter.AIR_FRYER"))
        assertTrue("30 分钟内 → RecipeFilter.WITHIN_30", home.contains("RecipeFilter.WITHIN_30"))
        assertTrue("新手友好 → RecipeFilter.BEGINNER", home.contains("RecipeFilter.BEGINNER"))
        assertTrue("早餐 → 分类 breakfast", home.contains("categoryKey = \"breakfast\""))
        assertTrue("汤与粥 → 分类 soup", home.contains("categoryKey = \"soup\""))
        assertTrue("一桌菜 → 搭配弹层（不新增频道）", main.contains("HomeTableDialog(") && main.contains("opensTableDialog -> showTableDialog()"))
        // 旧的 0.3.x 行式首页已按 01-home 替换（收藏 / 省时菜 不再占首页行）
        assertFalse("首页不再有「省时菜」行", main.contains("省时菜"))
        assertFalse("首页不再有空态引导卡 guideCard", main.contains("guideCard"))
        // 焦点链护栏：Hero → 一桌菜 → 继续做饭 → 小技巧 → 场景卡
        assertTrue("继续做饭 ↑ → 一桌菜", main.contains("card.nextFocusUpId = tableItemViews.getOrNull(index)?.id"))
        assertTrue("场景卡 ↑ → 继续做饭 / 小技巧", main.contains("card.nextFocusUpId = continueViews.getOrNull(index)?.id ?: tip?.id"))
        // 视觉 token（方案 §1）：bg #14100D / 卡 #1F1813 / 焦点环 #FFB37A / 无橙色填充按钮
        val colors = File(resRoot, "values/colors.xml").readText(Charsets.UTF_8)
        assertTrue(colors.contains("<color name=\"bg\">#14100D</color>"))
        assertTrue(colors.contains("<color name=\"surface\">#1F1813</color>"))
        assertTrue(colors.contains("<color name=\"ring\">#FFB37A</color>"))
        // 新页面 TipActivity 已注册（只读技巧阅读页，无上下篇）
        val manifest = File(appMain, "AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue("Manifest 应注册 TipActivity", manifest.contains("android:name=\".TipActivity\""))
        val tip = src("TipActivity.kt")
        assertTrue("TipActivity 走 TipFormatter 清洗正文", tip.contains("TipFormatter.lines(tip)"))
        assertTrue("TipActivity 正文可滚动，字号 ≥ 12 设计 sp（= 24px @主盒）", tip.contains("FocusableScrollView") && tip.contains("13f"))
        // 分类页场景落点：CatalogActivity 支持初始筛选 extra（AIR_FRYER 第 6 chip 不挤爆）
        val catalog = src("CatalogActivity.kt")
        assertTrue(catalog.contains("EXTRA_FILTER") && catalog.contains("RecipeFilter.fromKey(reqFilter)"))
        assertTrue(catalog.contains("fun intent(context: Context, categoryKey: String? = null, filter: RecipeFilter? = null)"))
    }

    @Test
    fun emptyStatesCopyAndCardMetaCleanup() {
        val main = src("MainActivity.kt")
        assertTrue("空数据包 Hero 兜底保留", main.contains("bindEmptyHero()") && main.contains("暂无菜谱"))
        assertTrue("一桌菜空态文案走 HomeContent", src("ui/HomeContent.kt").contains("暂无搭配 · 先在分类页挑几道菜"))
        assertTrue("小技巧缺省文案", main.contains("暂无小技巧"))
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
        // 版本：v0.4.0 / vc14（正式发布）
        val gradle = File(appMain.parentFile?.parentFile, "build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(gradle.contains("versionCode = 14"))
        assertTrue(gradle.contains("versionName = \"0.4.0\""))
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
