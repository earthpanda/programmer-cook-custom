package com.yexingyu.howtocook.tv.ui

import com.yexingyu.howtocook.tv.DetailActivity
import com.yexingyu.howtocook.tv.data.Additional
import com.yexingyu.howtocook.tv.data.Calculation
import com.yexingyu.howtocook.tv.data.CoverImage
import com.yexingyu.howtocook.tv.data.CoverInfo
import com.yexingyu.howtocook.tv.data.IngredientGroup
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.StepItem
import com.yexingyu.howtocook.tv.data.Steps
import com.yexingyu.howtocook.tv.data.Tip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 详情页纯文案 / 份量提示 / 用量行（原料含份量，不再有「计算」大段）/ 小技巧 / 来源与许可数据的断言。 */
class DetailContentTest {

    private fun recipe(
        id: String = "meat_dish/宫保鸡丁/宫保鸡丁",
        name: String = "宫保鸡丁",
        categoryName: String = "荤菜",
        minutes: Int? = 90,
        difficulty: Int = 4,
        calories: Int = 1790,
        summary: String = "鸡丁滑嫩、花生酥香。",
        tipsRefs: List<String> = emptyList(),
    ): Recipe = Recipe(
        id = id,
        name = name,
        categoryName = categoryName,
        estimatedMinutes = minutes,
        difficulty = difficulty,
        calories = calories,
        summary = summary,
        tipsRefs = tipsRefs,
    )

    private fun tip(id: String, title: String = id, summary: String = "摘要 $id"): Tip =
        Tip(id = id, title = title, summary = summary)

    @Test
    fun crumbIsCategoryThenDishName() {
        assertEquals("荤菜 · 宫保鸡丁", DetailContent.crumb(recipe()))
        assertEquals("宫保鸡丁", DetailContent.crumb(recipe(categoryName = "")))
    }

    @Test
    fun metaLineFollowsDesignOrderAndEstimateMarkers() {
        // 顺序同 03-detail：分类 · 时长 · 难度 · 卡路里（估算）；时长文案沿用 RecipeMeta（≥60 分钟拆小时）
        assertEquals(
            "荤菜 · 约 1 小时 30 分钟 · 难度 ★★★★ · 约 1790 大卡（估算）",
            DetailContent.metaLine(recipe()),
        )
        assertEquals(
            "荤菜 · 约 40 分钟 · 难度 ★★★★ · 约 1790 大卡（估算）",
            DetailContent.metaLine(recipe(minutes = 40)),
        )
        // 无时长 → 时长未知；无卡路里 → 省略卡路里段
        assertEquals(
            "素菜 · 时长未知 · 难度 ★★",
            DetailContent.metaLine(recipe(categoryName = "素菜", minutes = null, difficulty = 2, calories = 0)),
        )
    }

    @Test
    fun cleanInlineRemovesMarkdownAndCodeMarks() {
        assertEquals("先焯水再炒", DetailContent.cleanInline("先`焯水`再**炒**"))
        assertEquals("看宫保鸡丁", DetailContent.cleanInline("看[宫保鸡丁](../../x.md)"))
        assertEquals("标题", DetailContent.cleanInline("### 标题"))
        assertEquals("", DetailContent.summary(recipe(summary = "   ")))
    }

    /**
     * vc20d：详情页底部「小技巧：xxx ›」整行删除 —— `tipLine` / `TIP_PREFIX` 不再存在，
     * 详情三文件不含 `TipActivity` 跳转入口 / 小技巧行；菜谱原文提示（附加内容）保留，
     * 首页「今日小技巧」与 `TipActivity` 本身不动（TipActivity 仍在 Manifest 注册）。
     */
    @Test
    fun detailHasNoTipLineOrTipActivityEntry() {
        val content = mainKotlin("ui/DetailContent.kt")
        assertFalse("DetailContent 不再有 tipLine", content.contains("fun tipLine"))
        assertFalse("DetailContent 不再有 TIP_PREFIX", content.contains("TIP_PREFIX"))
        val sections = mainKotlin("ui/DetailSections.kt")
        assertFalse("DetailSections 不再生成 tip 行", sections.contains("DetailContent.tipLine") || sections.contains("TipActivity") || sections.contains("tipView"))
        assertFalse("DetailSections 不再有 tip 常量", sections.contains("TIP_PAD_") || sections.contains("TIP_RADIUS_DP"))
        val detail = mainKotlin("DetailActivity.kt")
        assertFalse("DetailActivity 不再有 TipActivity 入口 / tip 控件与按键", detail.contains("TipActivity") || detail.contains("tipBtn") || detail.contains("wireTipKeys") || detail.contains("scrollReadingAreaUp") || detail.contains("DetailTipPicker"))
        // 菜谱原文的附加内容（提示 / 小贴士）保留（vc28 起小标题常量 DetailContent.SECTION_NOTES = 附加内容）
        assertEquals("附加内容", DetailContent.SECTION_NOTES)
        assertTrue("附加内容保留", sections.contains("DetailContent.noteItems(recipe)") && sections.contains("subHead(context, \"附加内容\")"))
        // TipActivity 仍在（首页今日小技巧用），Detail 之外不受影响
        val manifest = File(appMainDir(), "AndroidManifest.xml")
        assertTrue("Manifest 仍注册 TipActivity", manifest.isFile && manifest.readText(Charsets.UTF_8).contains("android:name=\".TipActivity\""))
    }

    private fun appMainDir(): File {
        val cwd = System.getProperty("user.dir") ?: "."
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File(cwd, "src/main"),
            File(cwd, "app/src/main"),
        )
        return candidates.firstOrNull { it.isDirectory } ?: error("找不到 app/src/main（cwd=$cwd）")
    }

    @Test
    fun servingHintSitsBesideIngredientHeading() {
        // 1) rawLines 首行是「…：」份量标签 → 取标签（如「每份」「按照 1 人的份量」）
        assertEquals(
            "每份",
            DetailContent.servingHint(
                Recipe(
                    id = "a",
                    name = "拔丝土豆",
                    calculation = Calculation(
                        rawLines = listOf("每份：", "土豆 2 个"),
                        baseServings = 1,
                        scalable = true,
                    ),
                ),
            ),
        )
        // 2) servingHint 字段优先
        assertEquals(
            "一份正好够 2 个人吃",
            DetailContent.servingHint(
                Recipe(id = "b", name = "b", calculation = Calculation(servingHint = "一份正好够 2 个人吃")),
            ),
        )
        // 3) 首行不是标签且 baseServings=1 → 「1 人份」
        assertEquals(
            "1 人份",
            DetailContent.servingHint(Recipe(id = "c", name = "c", calculation = Calculation(baseServings = 1))),
        )
        assertEquals(
            "3 人份",
            DetailContent.servingHint(Recipe(id = "d", name = "d", calculation = Calculation(baseServings = 3))),
        )
        // 4) 都没有 → null（标题旁不显示）
        assertNull(DetailContent.servingHint(Recipe(id = "e", name = "e")))
    }

    @Test
    fun amountEntriesMergeIntoIngredientBlockWithoutCalculationSection() {
        val recipe = Recipe(
            id = "a",
            name = "宫保鸡丁",
            calculation = Calculation(
                rawLines = listOf(
                    "每份：",
                    "必须配料",
                    "手枪腿 = 1 支（约 350g）",
                    "盐、糖 5g",
                    "大蒜四五瓣、小米辣一两根",
                    "调一个灵魂料汁儿",
                    "注意，这道菜默认一人版本，两人也够吃，理论上多人只需简单加倍即可。",
                    "使用上述条件，计算出计划使用的原材料比例，依口味调整。",
                ),
                baseServings = 1,
            ),
        )
        val entries = DetailContent.amountEntries(recipe)
        // 首行「每份：」已作为份量标签展示在原料标题旁，不再重复进用量列表
        assertEquals(
            listOf(
                "必须配料" to AmountKind.GROUP,
                "手枪腿 = 1 支（约 350g）" to AmountKind.ITEM,
                "盐、糖 5g" to AmountKind.ITEM,
                "大蒜四五瓣、小米辣一两根" to AmountKind.ITEM,
                "调一个灵魂料汁儿" to AmountKind.ITEM,
                "注意，这道菜默认一人版本，两人也够吃，理论上多人只需简单加倍即可。" to AmountKind.NOTE,
                "使用上述条件，计算出计划使用的原材料比例，依口味调整。" to AmountKind.NOTE,
            ),
            entries.map { it.text to it.kind },
        )
        // 全部清洗后不含 markdown 链接 / 反引号
        for (entry in entries) {
            assertFalse(entry.text.contains("]("))
            assertFalse(entry.text.contains("`"))
        }
    }

    @Test
    fun realRecipesExposeServingAndAmountsWithoutStandaloneCalculation() {
        val repo = com.yexingyu.howtocook.tv.data.RecipeRepository(
            com.yexingyu.howtocook.tv.data.DirectoryAssetSource(
                com.yexingyu.howtocook.tv.data.RecipeRepositoryTest.assetsRoot(),
            ),
        )
        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        assertEquals("每份", DetailContent.servingHint(potato))
        val potatoAmounts = DetailContent.amountEntries(potato)
        assertTrue(potatoAmounts.any { it.kind == AmountKind.ITEM && it.text.startsWith("土豆 2 个") })
        assertTrue("份量标签行不应重复进用量列表", potatoAmounts.none { it.text == "每份：" || it.text == "每份" })

        val chicken = repo.allRecipes().first { it.name == "宫保鸡丁" }
        val chickenAmounts = DetailContent.amountEntries(chicken)
        assertTrue(chickenAmounts.any { it.kind == AmountKind.GROUP && it.text == "必须配料" })
        assertTrue(chickenAmounts.any { it.kind == AmountKind.ITEM && it.text.contains("手枪腿") })
    }

    /**
     * 0.5.0 Wave 2（§6 #12「合并两层列表」）：左卡「必备原料」直接渲染用量行（食材名 + 克数一体）——
     * 可乐鸡翅（效果图那道菜）9 行全是 ITEM 正文行、份量标签「按照 1 盘的份量：」不进列表。
     */
    @Test
    fun mergedIngredientRowsUseAmountsWithQuantityFirst() {
        val repo = realRepo()
        val coke = repo.allRecipes().first { it.name == "可乐鸡翅" }
        assertEquals("按照 1 盘的份量", DetailContent.servingHint(coke))
        val rows = DetailContent.ingredientRows(coke)
        assertEquals(9, rows.size)
        assertTrue("9 行都应是正文用量行：${rows.map { it.text to it.kind }}", rows.all { it.kind == AmountKind.ITEM })
        assertEquals("鸡翅 10 ～ 12 只", rows.first().text)
        assertEquals("可乐 500ml", rows[1].text)
        // 「小葱挽成结」无数字，但命中食材名（ingredients 里的「小葱」）→ 仍是正文行，不降级成分组小标
        assertEquals("小葱挽成结", rows.last().text)
    }

    @Test
    fun mergedIngredientRowsKeepRealGroupHeadingsLowWeight() {
        val chicken = realRepo().allRecipes().first { it.name == "宫保鸡丁" }
        val rows = DetailContent.ingredientRows(chicken)
        // 「必须配料 / 进阶配料 / 可选配料」不是食材 → 保持 GROUP（低权重分组小标）
        for (heading in listOf("必须配料", "进阶配料", "可选配料")) {
            assertTrue("$heading 应是 GROUP：${rows.map { it.text to it.kind }}", rows.any { it.kind == AmountKind.GROUP && it.text == heading })
        }
        // 用量行与低权重说明保持
        assertTrue(rows.any { it.kind == AmountKind.ITEM && it.text.contains("手枪腿") })
        assertTrue(rows.any { it.kind == AmountKind.NOTE && it.text.contains("依口味调整") })
    }

    @Test
    fun mergedIngredientRowsFallBackToIngredientNamesWithoutAnyAmount() {
        val recipe = Recipe(
            id = "x",
            name = "x",
            ingredients = listOf(
                IngredientGroup(title = "必备原料和工具", type = "ingredient", items = listOf("盐", "**糖**")),
                IngredientGroup(title = "工具", type = "tool", items = listOf("炒锅")),
            ),
            calculation = Calculation(
                // 只有分组小标 + 说明，一条用量行都没有 → 回退食材名列表
                rawLines = listOf("调味", "注意，这道菜需要小火慢炖一直到完全入味为止才好吃，千万别着急开大火收汁。"),
            ),
        )
        assertEquals(listOf("盐", "糖"), DetailContent.ingredientNames(recipe))
        val rows = DetailContent.ingredientRows(recipe)
        assertEquals(
            listOf("盐" to AmountKind.ITEM, "糖" to AmountKind.ITEM),
            rows.map { it.text to it.kind },
        )
        // 工具不进食材名 / 原料行，走单独一行低权重提示
        assertEquals(listOf("炒锅"), DetailContent.toolItems(recipe))
        assertEquals("工具：炒锅", DetailContent.toolLine(recipe))
        assertEquals("", DetailContent.toolLine(recipe(id = "no_tool", name = "no_tool")))
    }

    @Test
    fun toolLineUsesToolsArrayWhenNoToolGroup() {
        val recipe = recipe(id = "t", name = "t").copy(tools = listOf("烤箱", "`烤盘`"))
        assertEquals("工具：烤箱 · 烤盘", DetailContent.toolLine(recipe))
    }

    @Test
    fun stepCountLineShowsStepsAndNotes() {
        val coke = realRepo().allRecipes().first { it.name == "可乐鸡翅" }
        // vc32 G-12：第一条附加内容已选为左栏引文，不再重复出现在右栏（3 → 2）
        assertEquals("共 7 步 · 附注 2 条", DetailContent.stepCountLine(coke))
        // 没有附加内容 → 只写步数
        val noNotes = recipe(id = "s", name = "s").copy(
            steps = Steps(flat = listOf(StepItem(index = 0, text = "第一步"), StepItem(index = 1, text = "第二步"))),
        )
        assertEquals("共 2 步", DetailContent.stepCountLine(noNotes))
        // 没有步骤 → 空串（标题右侧不显示）
        assertEquals("", DetailContent.stepCountLine(recipe(id = "e", name = "e")))
        // 附注条数与 noteItems（清洗后非空）一致
        val withNotes = noNotes.copy(
            additional = Additional(items = listOf("第一条", "`第二条`", "  "), hasContent = true),
        )
        assertEquals(listOf("第一条", "第二条"), DetailContent.noteItems(withNotes))
        assertEquals("共 2 步 · 附注 2 条", DetailContent.stepCountLine(withNotes))
        // hasContent = false 时即使有 items 也不显示附注（与右栏「附加内容」块同口径）
        assertEquals(listOf<String>(), DetailContent.noteItems(noNotes.copy(additional = Additional(items = listOf("x")))))
    }

    private fun realRepo(): com.yexingyu.howtocook.tv.data.RecipeRepository =
        com.yexingyu.howtocook.tv.data.RecipeRepository(
            com.yexingyu.howtocook.tv.data.DirectoryAssetSource(
                com.yexingyu.howtocook.tv.data.RecipeRepositoryTest.assetsRoot(),
            ),
        )

    @Test
    fun tonightAndFavoriteLabels() {
        assertEquals("加入今晚菜单", DetailContent.tonightLabel(false))
        assertTrue(DetailContent.tonightLabel(true).startsWith("✓"))
        assertEquals("收藏", DetailContent.favoriteLabel(false))
        assertEquals("已收藏", DetailContent.favoriteLabel(true))
    }

    /**
     * vc20d：底部「小技巧」行已整行删除 —— 向下焦点链 = 主操作「加入今晚菜单」→ 操作步骤栏（`stepsAnchor`）；
     * 焦点区域枚举里不再有 TIP。
     */
    @Test
    fun downFocusChainStopsAtStepsColumnWithoutTip() {
        val chain = DetailContent.downFocusChain()
        assertEquals(listOf(DetailFocusArea.TONIGHT, DetailFocusArea.STEPS), chain)
        assertEquals("步骤栏紧跟主操作", DetailFocusArea.STEPS, chain[1])
        assertTrue("焦点区域枚举不再有 TIP", DetailFocusArea.values().none { it.name == "TIP" })
    }

    /**
     * 0.5.0-dev 手测必修 §11.6：底部提示条随焦点变化，且默认焦点在「加入今晚菜单」时不写会误导的合并文案。
     * vc20d：去掉 TIP 区域后，剩余区域（BACK / TONIGHT / FAVORITE / SOURCE / INGREDIENTS / STEPS）各有提示。
     */
    @Test
    fun hintsFollowFocusedControl() {
        val tonight = DetailContent.hintsFor(DetailFocusArea.TONIGHT)
        assertTrue("默认焦点：OK 加入今晚菜单", tonight.contains("OK" to "加入今晚菜单"))
        assertFalse(
            "不得再写会误导的「加入今晚菜单 · 收藏」",
            tonight.any { it.second.contains("·") },
        )
        assertTrue(
            "已加入今晚菜单后提示改为移出",
            DetailContent.hintsFor(DetailFocusArea.TONIGHT, inTonightMenu = true).contains("OK" to "移出今晚菜单"),
        )
        assertTrue(DetailContent.hintsFor(DetailFocusArea.FAVORITE).contains("OK" to "收藏"))
        assertTrue(
            DetailContent.hintsFor(DetailFocusArea.FAVORITE, favorite = true).contains("OK" to "取消收藏"),
        )
        assertTrue(DetailContent.hintsFor(DetailFocusArea.STEPS).contains("方向键" to "滚动步骤"))
        assertTrue(DetailContent.hintsFor(DetailFocusArea.INGREDIENTS).contains("方向键" to "滚动原料"))
        assertTrue(DetailContent.hintsFor(DetailFocusArea.BACK).contains("OK" to "返回"))
        // 每个区域都有非空提示（vc20d 去掉 TIP、vc25 去掉 SOURCE → 只剩 5 个区域）
        assertEquals(5, DetailFocusArea.values().size)
        assertEquals(
            listOf("BACK", "TONIGHT", "FAVORITE", "INGREDIENTS", "STEPS"),
            DetailFocusArea.values().map { it.name },
        )
        for (area in DetailFocusArea.values()) {
            val hints = DetailContent.hintsFor(area)
            assertTrue("$area 应有提示条文案", hints.isNotEmpty())
            assertTrue("$area 的键 / 说明不得为空", hints.all { it.first.isNotBlank() && it.second.isNotBlank() })
        }
    }

    /**
     * vc28「宋韵食帖 A」焦点与容器样式：
     * - 焦点框不压字（按钮横向内边距 ≥ 6 设计 dp）；焦点环 `ring` 不变、不放大（无 scale / animate）；
     * - 两栏为「书页两栏」（不再白卡盒子）：未聚焦透明、聚焦 `paper_frame` 轻底 + 3px `ring` 环；
     * - 无小技巧行焦点目标，步骤栏滚到底停住，提示条随焦点刷新，右端固定「菜谱详情 · 离线」。
     */
    @Test
    fun focusRingPaddingAndPageColumnsMatchSongyunDesign() {
        assertTrue("详情按钮横向内边距 ≥ 6 设计 dp", DetailActivity.PILL_CONTENT_PAD_H_DP >= 6f)
        assertTrue("详情按钮纵向内边距常量 ≥ 6 设计 dp", DetailActivity.PILL_CONTENT_PAD_V_DP >= 6f)
        val sections = mainKotlin("ui/DetailSections.kt")
        assertTrue("未聚焦书页栏透明（Shapes.roundRect 透明底）", sections.contains("Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(COLUMN_RADIUS_DP))"))
        assertTrue("聚焦书页栏 paper_frame 轻底", sections.contains("Shapes.roundRect(context.color(R.color.paper_frame), UiScale.dpf(COLUMN_RADIUS_DP))"))
        assertEquals("书页圆角 4 设计 dp", 4f, DetailSections.COLUMN_RADIUS_DP)
        assertFalse("详情页不自绘卡片渐变", sections.contains("Shapes.gradient("))
        val detail = mainKotlin("DetailActivity.kt")
        assertTrue("动作行 ↓ 先进操作步骤阅读区（stepsAnchor 锚点）", detail.contains("tonightBtn.nextFocusDownId = anchor.id"))
        assertTrue("步骤栏滚到底 ↓ 原地停住（不跳任何行）", detail.contains("anchor.nextFocusDownId = anchor.id"))
        assertFalse("不再有小技巧行焦点目标", detail.contains("tipView") || detail.contains("rightScroll.nextFocusDownId = tipView.id"))
        assertFalse("不再有正文选中框（旧的旧式焦点环写法）", detail.contains("v.foreground = if (hasFocus)"))
        assertTrue("提示条随焦点刷新", detail.contains("bindHints(") && detail.contains("DetailContent.hintsFor("))
        assertTrue("提示条右端留空（去掉离线字样）", detail.contains("rightText = \"\""))
    }

    private fun mainKotlin(relative: String): String {
        val cwd = System.getProperty("user.dir") ?: "."
        val candidates = listOf(
            java.io.File("src/main/java/com/yexingyu/howtocook/tv/$relative"),
            java.io.File("app/src/main/java/com/yexingyu/howtocook/tv/$relative"),
            java.io.File(cwd, "src/main/java/com/yexingyu/howtocook/tv/$relative"),
            java.io.File(cwd, "app/src/main/java/com/yexingyu/howtocook/tv/$relative"),
        )
        return candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8)
            ?: error("找不到 $relative（cwd=$cwd）")
    }

    @Test
    fun tipPickerPrefersRecipeRefsThenExistingTechniqueTips() {
        val tips = listOf(
            tip("厨房准备"),
            tip("learn/学习焯水"),
            tip("advanced/油温判断技巧"),
            tip("如何洗碗"),
        )
        // 有关联篇目 → 取关联的
        val linked = DetailTipPicker.pick(recipe(tipsRefs = listOf("learn/学习焯水")), tips)
        assertEquals("learn/学习焯水", linked?.id)
        // 关联 id 不在 tips.json 里 → 退回现有手法篇目
        val missing = DetailTipPicker.pick(recipe(tipsRefs = listOf("learn/不存在")), tips)
        assertNotNull(missing)
        assertTrue(missing!!.id.startsWith("learn/") || missing.id.startsWith("advanced/"))
        // 无关联 → 手法篇目池内确定性挑选（同一道菜稳定）
        val a = DetailTipPicker.pick(recipe(), tips)
        val b = DetailTipPicker.pick(recipe(), tips)
        assertEquals(a?.id, b?.id)
        assertTrue(a!!.id in listOf("learn/学习焯水", "advanced/油温判断技巧"))
        // tips 为空（外部数据包不带技巧）→ null（调用方隐藏该块）
        assertNull(DetailTipPicker.pick(recipe(), emptyList()))
    }

    @Test
    fun sourceInfoCoversRecipeCoverAndEstimate() {
        val withCover = recipe().copy(
            sourceUrl = "https://github.com/Anduin2017/HowToCook/blob/abc/dishes/meat_dish/宫保鸡丁/宫保鸡丁.md",
            sourceRepo = "Anduin2017/HowToCook",
            sourceAuthor = "HowToCook contributors",
            license = "Unlicense",
            licenseName = "The Unlicense（公有领域）",
            licenseUrl = "https://unlicense.org/",
            cover = CoverInfo(
                file = "covers/a.webp",
                fullFile = "covers/full/a.webp",
                images = listOf(
                    CoverImage(
                        author = "HowToCook contributors",
                        license = "Unlicense",
                        licenseUrl = "https://example.com/LICENSE",
                        sourcePageUrl = "https://github.com/Anduin2017/HowToCook/blob/abc/a.jpg",
                    ),
                ),
            ),
        )
        val sections = DetailSourceInfo.sections(withCover)
        assertEquals(listOf("菜谱", "封面", "估算与说明"), sections.map { it.title })

        val recipeRows = sections[0].rows.associate { it.label to it.value }
        assertEquals("HowToCook · Anduin2017/HowToCook", recipeRows["来源"])
        assertEquals("HowToCook contributors", recipeRows["作者"])
        assertEquals("The Unlicense（公有领域）", recipeRows["许可"])
        assertTrue(recipeRows["原文链接"]!!.startsWith("https://github.com/Anduin2017/HowToCook"))

        val coverRows = sections[1].rows.associate { it.label to it.value }
        assertEquals("HowToCook contributors", coverRows["作者"])
        assertEquals("Unlicense", coverRows["许可"])
        assertTrue(coverRows["来源页"]!!.startsWith("https://github.com/Anduin2017/HowToCook"))

        val notice = sections[2].rows.associate { it.label to it.value }
        assertTrue(notice["估算声明"]!!.contains("估算"))
        assertTrue(notice["免责说明"]!!.isNotBlank())
    }

    @Test
    fun sourceInfoHandlesWebUnknownCoverAndMissingCover() {
        val webCover = recipe().copy(
            cover = CoverInfo(
                images = listOf(CoverImage(author = "", license = "unknown (web)", sourcePageUrl = "https://example.com/page")),
            ),
        )
        val webRows = DetailSourceInfo.sections(webCover)[1].rows.associate { it.label to it.value }
        assertEquals("未署名", webRows["作者"])
        assertEquals("网络检索图片 · 许可未标注（仅作菜品示意图）", webRows["许可"])
        assertFalse(webRows.containsKey("许可全文"))

        val noCover = DetailSourceInfo.sections(recipe())[1].rows
        assertEquals(listOf(SourceRow("封面", "占位封面（无图片署名）")), noCover)
    }

    /**
     * 0.5.0 收敛 P1-2 / P1-3：Hero 元信息一行 = 图标 + 数值（时间 / 难度 / 份量 / 热量）；
     * `Recipe` 没有「准备 / 烹饪 / 总计」分项时间字段 → 只用 `estimatedMinutes`，不编造分项。
     */
    @Test
    fun heroMetaItemsAreIconValuePairsWithoutInventedTimeBreakdown() {
        val full = recipe().copy(
            estimatedMinutes = 40,
            calories = 960,
            calculation = Calculation(baseServings = 2),
        )
        val items = DetailContent.metaItems(full)
        assertEquals(
            listOf(
                MetaItem(MetaIcon.TIME, "约 40 分钟"),
                MetaItem(MetaIcon.DIFFICULTY, "难度 ★★★★"),
                MetaItem(MetaIcon.SERVINGS, "2 人份"),
                MetaItem(MetaIcon.CALORIES, "约 960 大卡（估算）"),
            ),
            items,
        )
        val joined = items.joinToString(" | ") { it.text }
        for (banned in listOf("准备", "烹饪", "总计")) {
            assertFalse("不得编造时间分项「$banned」：$joined", joined.contains(banned))
        }
        // vc19 P0-3：无时长数据（null / ≤ 0）→ 时间项整项隐藏，不写「时长未知」；其余确定信息照常（无难度 / 无热量 / 无份量 → 对应项省略）
        val bare = Recipe(id = "b", name = "b", categoryName = "素菜", estimatedMinutes = null, difficulty = 2)
        assertEquals(
            listOf(MetaItem(MetaIcon.DIFFICULTY, "难度 ★★")),
            DetailContent.metaItems(bare),
        )
        assertEquals(
            listOf(MetaItem(MetaIcon.DIFFICULTY, "难度 ★★")),
            DetailContent.metaItems(bare.copy(estimatedMinutes = 0)),
        )
        // 长份量说明不进元信息（留在「必备原料」标题旁），短标签才进
        val longHint = Recipe(id = "c", name = "c", calculation = Calculation(servingHint = "一份正好够 2 个人吃"))
        assertTrue(DetailContent.metaItems(longHint).none { it.icon == MetaIcon.SERVINGS })
        assertEquals("一份正好够 2 个人吃", DetailContent.servingHint(longHint))
        val shortHint = Recipe(id = "d", name = "d", calculation = Calculation(servingHint = "每份"))
        assertEquals(
            listOf(MetaItem(MetaIcon.SERVINGS, "每份")),
            DetailContent.metaItems(shortHint),
        )
        // 全量 374 道：有时间数据才有时间项（「约 …」）；无时长数据时没有时间项、也不出现「时长未知」
        var withTime = 0
        for (r in realRepo().allRecipes()) {
            val meta = DetailContent.metaItems(r)
            val timeItems = meta.filter { it.icon == MetaIcon.TIME }
            val hasMinutes = (r.estimatedMinutes ?: 0) > 0
            assertEquals("${r.name} 时间项数量应与 estimatedMinutes 一致", if (hasMinutes) 1 else 0, timeItems.size)
            if (hasMinutes) {
                withTime++
                assertTrue("${r.name} 时间项应以「约 」开头：${timeItems[0].text}", timeItems[0].text.startsWith("约 "))
            }
            assertTrue(
                "${r.name} 元信息不得出现「时长未知」：${meta.map { it.text }}",
                meta.none { it.text.contains("时长未知") },
            )
        }
        assertTrue("应有带时长的菜谱（时间项照常显示）", withTime > 0)
        assertTrue("应有缺时长的菜谱（时间项隐藏）", withTime < realRepo().allRecipes().size)
        assertEquals("1 人份", DetailContent.servingValue(recipe().copy(calculation = Calculation(baseServings = 1))))
        assertNull(DetailContent.servingValue(Recipe(id = "x", name = "x")))
    }

    /**
     * vc19 P0-3：详情 Hero 元信息在没有时长数据时不显示「时长未知」、不编造分项；
     * 全 374 道菜谱的 metaItems 文本里 0 次「时长未知」，且 UI 走 metaItems（不再用会写「时长未知」的旧 metaLine）。
     */
    @Test
    fun missingDurationHidesTimeItemAndNeverShowsUnknown() {
        val repo = realRepo()
        val all = repo.allRecipes()
        assertTrue("全量菜谱应为 374 道", all.size == 374)
        val missing = all.filter { (it.estimatedMinutes ?: 0) <= 0 }
        assertTrue("应有缺时长的菜谱（数据事实）", missing.isNotEmpty())
        for (r in missing) {
            val meta = DetailContent.metaItems(r)
            assertTrue("${r.name} 缺时长时不应有时间项：$meta", meta.none { it.icon == MetaIcon.TIME })
            assertTrue("${r.name} 元信息不应出现「时长未知」：$meta", meta.none { it.text.contains("时长未知") })
            assertTrue("${r.name} 仍保留确定信息（难度 / 份量 / 热量）", meta.isNotEmpty())
            assertTrue("${r.name} 难度项应保留", meta.any { it.icon == MetaIcon.DIFFICULTY })
        }
        for (r in all) {
            val text = DetailContent.metaItems(r).joinToString(" | ") { it.text }
            assertFalse("${r.name} 元信息出现「时长未知」：$text", text.contains("时长未知"))
        }
        // 明确有值的样本：30 分钟 → 「约 30 分钟」；无难度 / 无热量 / 无份量 → 只剩时间项
        assertEquals(
            listOf(MetaItem(MetaIcon.TIME, "约 30 分钟")),
            DetailContent.metaItems(Recipe(id = "t", name = "t", estimatedMinutes = 30)),
        )
        // 源码护栏（vc28）：详情 Hero 事实条走 DetailContent.facts（不调用会写「时长未知」的旧 metaLine）
        val detail = mainKotlin("DetailActivity.kt")
        assertTrue("Hero 事实条走 DetailContent.facts", detail.contains("DetailContent.facts(recipe)"))
        assertFalse("详情不再调用旧 metaLine（其文案含「时长未知」）", detail.contains("DetailContent.metaLine("))
        val content = mainKotlin("ui/DetailContent.kt")
        assertTrue("facts 只在有分钟数时才给 time（不写「时长未知」）",
            content.contains("if (minutes != null && minutes > 0) RecipeMeta.durationText(minutes) else null"))
        assertTrue("metaItems 只在有分钟数时才加 TIME 项", content.contains("if (minutes != null && minutes > 0)") && content.contains("MetaIcon.TIME"))
    }

    /** 0.5.0 收敛 P1-1：原料行拆两列（左食材名 / 右用量），无用量右列留空、名称独占一行。 */
    @Test
    fun ingredientColumnsAlignNamesLeftAndAmountsRight() {
        val coke = realRepo().allRecipes().first { it.name == "可乐鸡翅" }
        val rows = DetailContent.ingredientRows(coke)
        val cols = rows.map { DetailContent.ingredientColumns(it.text) }
        assertEquals(IngredientColumns("鸡翅", "10 ～ 12 只"), cols.first())
        assertEquals(IngredientColumns("可乐", "500ml"), cols[1])
        assertEquals(IngredientColumns("白糖", "10 克"), cols[2])
        assertEquals(IngredientColumns("小葱挽成结", ""), cols.last())
        assertTrue(cols.none { it.name.contains("500ml") || it.name.contains("克") })
        assertEquals(
            IngredientColumns("手枪腿", "1 支（约 350g）"),
            DetailContent.ingredientColumns("手枪腿 = 1 支（约 350g）"),
        )
        assertEquals(IngredientColumns("盐、糖", "5g"), DetailContent.ingredientColumns("盐、糖 5g"))
        assertEquals(
            IngredientColumns("大蒜", "四五瓣、小米辣一两根"),
            DetailContent.ingredientColumns("大蒜四五瓣、小米辣一两根"),
        )
        assertEquals(IngredientColumns("", ""), DetailContent.ingredientColumns("   "))
        assertEquals(IngredientColumns("盐", ""), DetailContent.ingredientColumns("盐"))
    }

    /** 0.5.0 收敛 P0-3：右卡标题 `操作步骤 · 共 N 步` + 右侧 `附注 M 条`（无附注 / 无步骤时省略）。 */
    @Test
    fun stepTitleShowsStepCountAndNoteTag() {
        val coke = realRepo().allRecipes().first { it.name == "可乐鸡翅" }
        assertEquals("操作步骤 · 共 7 步", DetailContent.stepTitle(coke))
        assertEquals("附注 2 条", DetailContent.stepNoteTag(coke))
        val two = recipe(id = "s", name = "s").copy(
            steps = Steps(flat = listOf(StepItem(index = 0, text = "第一步"), StepItem(index = 1, text = "第二步"))),
        )
        assertEquals("操作步骤 · 共 2 步", DetailContent.stepTitle(two))
        assertEquals("", DetailContent.stepNoteTag(two))
        assertEquals("操作步骤", DetailContent.stepTitle(recipe(id = "e", name = "e")))
        assertEquals("", DetailContent.stepNoteTag(recipe(id = "e", name = "e")))
    }

    /** 0.5.0 收敛 P0-3：当前步骤游标 = 最靠顶（顶边 ≤ scrollY 的最后一个）步骤；布局未完成时不误亮最后一步。 */
    @Test
    fun activeStepIndexHighlightsTopmostVisibleStep() {
        val tops = listOf(40, 140, 320, 520)
        assertEquals(0, DetailContent.activeStepIndex(tops, 0))
        assertEquals(0, DetailContent.activeStepIndex(tops, 39))
        assertEquals(1, DetailContent.activeStepIndex(tops, 140))
        assertEquals(2, DetailContent.activeStepIndex(tops, 330))
        assertEquals(3, DetailContent.activeStepIndex(tops, 9999))
        assertEquals(-1, DetailContent.activeStepIndex(emptyList(), 0))
        assertEquals(0, DetailContent.activeStepIndex(listOf(0, 0, 0), 0))
        assertEquals(0, DetailContent.activeStepIndex(listOf(12), 0))
    }

    /** 0.5.0 收敛 P0-3：步骤内数字 / 单位词（amber 小面积着色）与状态词（加粗）的纯文本区间。 */
    @Test
    fun stepSpansMarkNumbersAndStatusWords() {
        val text = "倒入 10 分钟，加 5g 盐，180℃ 烤到变色再收汁，取 10 ～ 12 只"
        val numbers = StepSpans.numberRanges(text).map { text.substring(it.first, it.last + 1) }
        assertEquals(listOf("10 分钟", "5g", "180℃", "10 ～ 12 只"), numbers)
        val status = StepSpans.statusRanges(text).map { text.substring(it.first, it.last + 1) }
        assertEquals(listOf("变色", "收汁"), status)
        // 真实数据：多数步骤含可着色的数字 / 单位词
        var stepsWithNumbers = 0
        for (r in realRepo().allRecipes()) {
            for (s in r.steps.flat) {
                if (StepSpans.numberRanges(DetailContent.cleanInline(s.text)).isNotEmpty()) stepsWithNumbers++
            }
        }
        assertTrue("应有多数步骤含数字 / 单位词（实际 $stepsWithNumbers）", stepsWithNumbers > 1000)
    }

    /**
     * vc28「宋韵食帖 A」源码级护栏（不渲染界面）：
     * - 帖头：返回 ghost 小胶囊（1px rule_strong 圆角 4）+ 面包屑「分类 · 菜名」+ ZCOOL 帖号；封面纸相框（paper_frame 内衬 5dp +
     *   1px rule_main + 圆角 3dp）+ 图注；标题行菜名 serifBold 52 + 25 seal_shi + 52 分类水彩小景（ic_cat_*）；事实条；
     * - 书页两栏：序号 壹/贰（serifBold 18 朱砂）+ 竖杠 cinnabar_soft + 标题 serifSemiBold 18 + 右侧 sans 辅助；双线/竖双线；
     *   原料行 sans bold 12 + sans 11.5 + 点线 + 可额外朱砂 + 引文（朱砂竖条 2dp + ZCOOL + seal_wei 17dp）；
     * - 阶段（朱砂方点 4dp + serifSemiBold 14）/ 步骤（朱砂序号 sans bold + 正文 12 设计 sp 行距 1.55 + 数字朱砂 + 当前步浅朱砂底 + 朱砂左条）；
     * - 无小技巧行 / 无来源入口；只用 R.color token（新 tokens：cinnabar / paper_card / paper_frame / rule_* / offline_green），无十六进制色值。
     */
    @Test
    fun detailMatchesVc28SongyunDesign() {
        val detail = mainKotlin("DetailActivity.kt")
        val sections = mainKotlin("ui/DetailSections.kt")
        val spans = mainKotlin("ui/StepSpans.kt")
        val content = mainKotlin("ui/DetailContent.kt")
        val dialog = mainKotlin("ui/DetailSourceDialog.kt")

        // 1) 帖头
        val backStart = detail.indexOf("private fun buildBackPill(")
        val backEnd = detail.indexOf("private fun buildTitleRow(")
        assertTrue("应有 buildBackPill", backStart >= 0 && backEnd > backStart)
        val backBlock = detail.substring(backStart, backEnd)
        assertTrue("返回 ghost 小胶囊：FocusVisual.buttonStates（1px btn_ghost_line / 圆角 4 设计 dp）+ 聚焦 ring",
            backBlock.contains("FocusVisual.buttonStates(") && backBlock.contains("R.color.btn_ghost_line") && backBlock.contains("R.color.btn_ghost_bg") && backBlock.contains("TvRadii.BTN_DP"))
        assertTrue("返回胶囊聚焦不放大", !backBlock.contains("scale"))
        assertEquals("面包屑：分类 · 菜名", "荤菜 · 宫保鸡丁", DetailContent.crumb(recipe()))
        assertTrue("帖号 ZCOOL 小楷（Fonts.tagline）+ 食帖 · 第 N 帖",
            detail.contains("typeface = Fonts.tagline(this@DetailActivity)") && detail.contains("DetailContent.folioText(recipe)"))
        assertTrue("封面纸相框走公共 helper TvSurfaces.frame + 纸白内衬 5 设计 dp",
            detail.contains("TvSurfaces.frame(this@DetailActivity, TvRadii.FRAME_DP)") &&
                detail.contains("PHOTO_FRAME_RADIUS_DP = 3f") && detail.contains("PHOTO_FRAME_PAD_DP = 5f"))
        assertTrue("图注：DetailContent.photoCaptionLeft / photoCaptionRight",
            detail.contains("DetailContent.photoCaptionLeft(recipe)") && detail.contains("DetailContent.photoCaptionRight(recipe)"))

        // 2) 标题行：菜名 serifBold 52 设计 sp（字距 ≈3 设计 dp）+ 25 设计 dp seal_shi + 52 设计 dp 分类水彩小景
        assertEquals(52f, DetailActivity.TITLE_SP)
        val titleStart = detail.indexOf("private fun buildTitleRow(")
        val titleEnd = detail.indexOf("private fun decorativeImage(")
        assertTrue("应有 buildTitleRow", titleStart >= 0 && titleEnd > titleStart)
        val titleFn = detail.substring(titleStart, titleEnd)
        assertTrue("菜名用 Fonts.serifBold + 墨色 ink + bold",
            titleFn.contains("typeface = Fonts.serifBold(this@DetailActivity)") &&
                titleFn.contains("textView(recipe.name, TITLE_SP, color(R.color.ink), bold = true)"))
        assertTrue("菜名单行省略 + maxWidth 不溢出",
            titleFn.contains("maxLines = 1") && titleFn.contains("ellipsize = TextUtils.TruncateAt.END") && titleFn.contains("maxWidth = dp(TITLE_MAX_WIDTH_DP)"))
        assertTrue("印章 seal_shi 25 设计 dp + 分类水彩小景 sceneIconRes",
            titleFn.contains("decorativeImage(R.drawable.seal_shi") && titleFn.contains("decorativeImage(sceneIconRes(DetailContent.categoryScene(recipe)), null)"))
        assertEquals(25f, DetailActivity.SEAL_SIZE_DP)
        assertEquals(52f, DetailActivity.CHAPTER_ICON_DP)
        val decoStart = detail.indexOf("private fun decorativeImage(")
        val decoEnd = detail.indexOf("private fun sceneIconRes(")
        assertTrue("应有 decorativeImage", decoStart >= 0 && decoEnd > decoStart)
        val deco = detail.substring(decoStart, decoEnd)
        assertTrue("装饰图不可聚焦 / 不可点 / 无障碍忽略",
            deco.contains("isFocusable = false") && deco.contains("isFocusableInTouchMode = false") &&
                deco.contains("isClickable = false") && deco.contains("importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO"))
        assertFalse("装饰图不进焦点链", deco.contains("generateViewId") || deco.contains("requestFocus") || deco.contains("OnKeyListener"))
        val sceneStart = detail.indexOf("private fun sceneIconRes(")
        val sceneEnd = detail.indexOf("private fun buildFactsRow(")
        val sceneFn = detail.substring(sceneStart, sceneEnd)
        for (ic in listOf("huncai", "sucai", "tangzhou", "zaocan", "zhushi", "shuichan", "tianpin", "yinliao", "jiangliao", "banjiayou")) {
            assertTrue("分类水彩映射 ic_cat_$ic", sceneFn.contains("R.drawable.ic_cat_$ic"))
        }

        // 事实条：buildFactsRow + DetailContent.facts，星标朱砂，大卡数字 16 设计 sp 粗体
        val factsStart = detail.indexOf("private fun buildFactsRow(")
        val factsEnd = detail.indexOf("private fun buildActionPill(")
        assertTrue("应有 buildFactsRow", factsStart >= 0 && factsEnd > factsStart)
        val factsFn = detail.substring(factsStart, factsEnd)
        assertTrue("事实条走 DetailContent.facts(recipe)", factsFn.contains("DetailContent.facts(recipe)"))
        assertTrue("星标朱砂 cinnabar", factsFn.contains("color(R.color.cinnabar)"))
        assertTrue("大卡数字 16 设计 sp 粗体", factsFn.contains("FACT_NUM_SP") && detail.contains("FACT_NUM_SP = 16f"))
        assertTrue("事实条分隔线 rule_main", factsFn.contains("R.color.rule_main"))
        assertTrue("简介 ≤ 2 行", detail.contains("maxLines = 2"))

        // 动作行：墨底主按钮 28 设计 dp 圆角 4 设计 dp + ghost 1px rule_strong；无来源入口
        val actStart = detail.indexOf("private fun buildActionPill(")
        val actEnd = detail.indexOf("private fun updateActiveStep(")
        assertTrue("应有 buildActionPill", actStart >= 0 && actEnd > actStart)
        val actFn = detail.substring(actStart, actEnd)
        assertTrue("主按钮走公共 helper TvSurfaces.primaryButtonStates（墨底 btn_primary_bg + ring）+ 奶白 on_primary",
            actFn.contains("TvSurfaces.primaryButtonStates(this, TvRadii.BTN_DP)") && actFn.contains("R.color.on_primary"))
        assertTrue("次按钮走公共 helper FocusVisual.buttonStates（1px btn_ghost_line #C6B292）+ 聚焦 ring",
            actFn.contains("FocusVisual.buttonStates(") && actFn.contains("R.color.btn_ghost_line") && actFn.contains("R.color.btn_ghost_bg"))
        assertTrue("按钮圆角 TvRadii.BTN_DP（4 设计 dp）", actFn.contains("TvRadii.BTN_DP"))
        assertEquals(28f, DetailActivity.ACTION_HEIGHT_DP)
        assertEquals(13f, DetailActivity.ACTION_SP)
        assertTrue("动作行两个按钮：buildActionPill(primary=true/false)",
            detail.contains("buildActionPill(DetailContent.tonightLabel(false), primary = true)") &&
                detail.contains("buildActionPill(DetailContent.favoriteLabel(false), primary = false)"))
        assertFalse("无来源链接入口", detail.contains("sourceLink") || detail.contains("DetailSourceDialog"))

        // 3) 书页两栏栏头 / 双线 / 序号
        assertEquals("壹", DetailContent.ORDINAL_ONE)
        assertEquals("贰", DetailContent.ORDINAL_TWO)
        assertEquals("必备原料", DetailContent.COLUMN_INGREDIENTS)
        assertEquals("操作步骤", DetailContent.COLUMN_STEPS)
        assertTrue("栏头序号（ORDINAL_ONE/TWO）+ 标题「必备原料 / 操作步骤」",
            sections.contains("DetailContent.ORDINAL_ONE") && sections.contains("DetailContent.ORDINAL_TWO") &&
                sections.contains("columnHead(context, DetailContent.ORDINAL_ONE, \"必备原料\"") &&
                sections.contains("columnHead(context, DetailContent.ORDINAL_TWO, \"操作步骤\""))
        assertTrue("序号 serifBold 18 + 标题 serifSemiBold 18（HEAD_SP = 18f / ORDINAL_SP = 18f）",
            sections.contains("private const val ORDINAL_SP = 18f") && sections.contains("const val HEAD_SP = 18f") &&
                sections.contains("Fonts.serifBold(context)") && sections.contains("Fonts.serifSemiBold(context)"))
        assertTrue("序号朱砂 + 竖杠 cinnabar_soft", sections.contains("context.color(R.color.cinnabar)") && sections.contains("context.color(R.color.cinnabar_soft)"))
        assertTrue("栏头下细双线 + 两栏间竖双线走公共 helper TvSurfaces.doubleRuleH/V",
            sections.contains("TvSurfaces.doubleRuleH(context)") && sections.contains("TvSurfaces.doubleRuleV(context)") &&
                sections.contains("fun verticalDoubleRule(") && detail.contains("DetailSections.verticalDoubleRule(this)"))
        assertTrue("左栏辅助 ingredientsAux / 右栏辅助 stepsAux", sections.contains("DetailContent.ingredientsAux(recipe)") && sections.contains("DetailContent.stepsAux(recipe)"))
        assertEquals(29f, DetailSections.HEAD_ROW_HEIGHT_DP, 0.01f)

        // 4) 原料行 / 可额外 / 点线 / 引文
        assertTrue("原料行拆列走 DetailContent.ingredientColumns", sections.contains("DetailContent.ingredientColumns(text)"))
        assertTrue("名称 sans bold 12 / 用量 sans 11.5",
            sections.contains("private const val ING_NAME_SP = 12f") && sections.contains("private const val ING_AMOUNT_SP = 11.5f") && sections.contains("bold = !optional"))
        assertTrue("可额外：OPTIONAL_LABEL + isOptionalIngredient（朱砂）",
            sections.contains("DetailContent.OPTIONAL_LABEL") && sections.contains("DetailContent.isOptionalIngredient(entry.text, optionalNames)"))
        assertTrue("行底点线 DottedRuleView（rule_card）", sections.contains("DottedRuleView") && sections.contains("R.color.rule_card") && sections.contains("dottedRule(context)"))
        assertTrue("引文：朱砂竖条 2 设计 dp + ZCOOL + seal_wei 17 设计 dp",
            sections.contains("DetailContent.quoteText(recipe)") && sections.contains("QUOTE_BAR_WIDTH_DP = 2f") &&
                sections.contains("QUOTE_SEAL_DP = 17f") && sections.contains("typeface = Fonts.tagline(context)") && sections.contains("R.drawable.seal_wei"))
        val rowStart = sections.indexOf("private fun ingredientRow(")
        val rowEnd = sections.indexOf("private fun quoteRow(")
        assertTrue("应能定位 ingredientRow", rowStart >= 0 && rowEnd > rowStart)
        val rowFn = sections.substring(rowStart, rowEnd)
        assertFalse("原料行不截断（无 ellipsize / maxLines）", rowFn.contains("ellipsize") || rowFn.contains("maxLines"))

        // 5) 阶段 / 步骤
        assertTrue("阶段小标题：朱砂方点 4 设计 dp + serifSemiBold 14",
            sections.contains("STAGE_DOT_DP = 4f") && sections.contains("private const val STAGE_SP = 14f") && sections.contains("stageRow(context, headingText)"))
        assertTrue("步骤正文 12 设计 sp / 行距 1.55", sections.contains("private const val STEP_SP = 12f") && sections.contains("private const val STEP_LINE_SPACING = 1.55f"))
        assertTrue("编号列独立 20 设计 dp", sections.contains("const val STEP_NUM_WIDTH_DP = 20f"))
        assertTrue("步骤序号朱砂 sans bold", sections.contains("context.color(R.color.cinnabar), bold = true"))
        assertTrue("步骤内数字 / 单位词朱砂着色", sections.contains("numberColor = context.color(R.color.cinnabar)"))
        assertTrue("时间 / 火力 / 状态词加粗", sections.contains("keywordBold = true") && spans.contains("STATUS_REGEX") && spans.contains("statusBold: Boolean = true"))
        val holderStart = sections.indexOf("class StepRowHolder")
        val holderEnd = sections.indexOf("data class DetailRightColumn")
        val holder = sections.substring(holderStart, holderEnd)
        assertFalse("当前步骤高亮不是焦点环", holder.contains("ring"))
        assertTrue("当前步骤极淡朱砂底 + 朱砂左条", sections.contains("fillColor = context.color(R.color.cinnabar_wash)") && sections.contains("barColor = context.color(R.color.cinnabar)"))
        assertTrue("当前步骤高亮不是焦点环", sections.contains("STEP_BAR_WIDTH_DP = 2f") && !holder.contains("ring"))
        assertTrue("步骤间 rule_weak 细线", sections.contains("solidRule(context)") && sections.contains("R.color.rule_weak"))
        assertTrue("滚动时更新当前步骤", detail.contains("setOnScrollChangeListener") && detail.contains("DetailContent.highlightedStepIndex("))
        assertTrue("高亮最靠顶步骤", detail.contains("rows.map { it.row.top }, scrollY"))

        // 6) 无小技巧行 / 附加内容保留 / 时间不编造
        assertFalse("DetailContent 无 tipLine", content.contains("fun tipLine"))
        assertFalse("两栏都不再有小技巧行", sections.contains("DetailContent.tipLine") || sections.contains("tipView") || sections.contains("TipActivity"))
        assertFalse("DetailActivity 不再有 tip 相关入口", detail.contains("TipActivity") || detail.contains("tipBtn") || detail.contains("wireTipKeys") || detail.contains("scrollReadingAreaUp"))
        assertTrue("附加内容（菜谱原文提示）保留", sections.contains("DetailContent.noteItems(recipe)") && sections.contains("subHead(context, \"附加内容\")"))
        for (banned in listOf("准备", "烹饪", "总计")) {
            assertFalse("DetailContent 不得出现时间分项「$banned」", content.contains(banned))
        }
        assertTrue("时间项沿用 RecipeMeta.durationText", content.contains("RecipeMeta.durationText("))

        // 7) 视觉 token：只用 R.color token，不写十六进制色值、不引用旧 token 名
        for ((name, text) in listOf(
            "DetailActivity.kt" to detail,
            "DetailSections.kt" to sections,
            "DetailSourceDialog.kt" to dialog,
            "ui/DetailContent.kt" to content,
            "ui/StepSpans.kt" to spans,
        )) {
            for (legacy in listOf("R.color.on_surface", "R.color.on_surface_variant", "R.color.text_desc", "R.color.text_tertiary", "R.color.surface_focus", "R.color.primary")) {
                assertFalse("$name 不应引用旧 token $legacy", text.contains(legacy))
            }
            val hex = Regex("0x[0-9A-Fa-f]{6,8}|#[0-9A-Fa-f]{6}").findAll(text).map { it.value }.toList()
            assertTrue("$name 不应写死十六进制色值（发现 $hex）", hex.isEmpty())
        }
        for ((name, text) in listOf(
            "DetailActivity.kt" to detail,
            "DetailSections.kt" to sections,
            "DetailSourceDialog.kt" to dialog,
        )) {
            assertTrue("$name 使用 R.color token / 公共主题 API", text.contains("R.color.cinnabar") || text.contains("R.color.t_1") || text.contains("R.color.t_3"))
        }
        assertTrue("来源弹层文件保留（无入口，仍走 TvSurfaces.card）", dialog.contains("TvSurfaces.card(context, TvRadii.CARD_DP)"))
        assertFalse("来源弹层不再写死黑色遮罩 0x99000000", dialog.contains("0x99000000"))
        assertTrue("焦点环宽度走 FocusVisual / FocusTokens", sections.contains("FocusVisual.ringDrawable(") && mainKotlin("ui/FocusVisual.kt").contains("ringWidthDp("))
        val surfaces = mainKotlin("ui/TvSurfaces.kt")
        assertTrue("细线宽度走 TvRadii.hairlinePx()（Detail / Sections / 公共 helper）",
            sections.contains("TvRadii.hairlinePx()") && (detail.contains("TvRadii.hairlinePx()") || surfaces.contains("TvRadii.hairlinePx()")))
        assertEquals(20f, DetailSections.STEP_NUM_WIDTH_DP)
        val colorMap = Regex("<color name=\"([^\"]+)\">#([0-9A-Fa-f]{6,8})</color>")
            .findAll(resFile("values/colors.xml"))
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
        for (token in listOf(
            "cinnabar", "cinnabar_soft", "paper_card", "paper_frame", "rule_strong", "rule_main", "rule_card", "rule_weak",
            "offline_green", "ring", "t_1", "t_2", "t_3", "ink", "bg_0",
        )) {
            assertTrue("colors.xml 缺少 vc28 详情页用到的 token $token", colorMap.containsKey(token))
        }
        assertEquals("朱砂 #B0422A", "B0422A", colorMap.getValue("cinnabar").takeLast(6))
        assertEquals("焦点环仍为 #D9741F", "D9741F", colorMap.getValue("ring").takeLast(6))
        assertEquals("paper_card #FCF9F2", "FCF9F2", colorMap.getValue("paper_card").takeLast(6))
        assertEquals("paper_frame #FDFBF5", "FDFBF5", colorMap.getValue("paper_frame").takeLast(6))
        assertEquals("rule_strong #CBB794", "CBB794", colorMap.getValue("rule_strong").takeLast(6))
        assertEquals("rule_main #D9C9AE", "D9C9AE", colorMap.getValue("rule_main").takeLast(6))
        assertEquals("rule_card #E2D5BF", "E2D5BF", colorMap.getValue("rule_card").takeLast(6))
        assertEquals("rule_weak #EADFCB", "EADFCB", colorMap.getValue("rule_weak").takeLast(6))
    }

    /**
     * vc18 P1-4：详情「必备原料」长条原料（红烧鱼）—— 每行横向布局：名称列 weight=1 自然折行（不截断），
     * 用量列 wrap_content 固定右对齐 + 与名称第一行对齐（不整体掉到下一行）；行距 / 细线保持。
     */
    @Test
    fun ingredientRowKeepsLongNameWrappedAndAmountOnFirstLine() {
        val fish = realRepo().allRecipes().first { it.name == "红烧鱼" }
        val rows = DetailContent.mergedIngredientRows(fish, DetailContent.amountEntries(fish))
            .filter { it.kind == AmountKind.ITEM }
            .map { DetailContent.ingredientColumns(it.text) }
        // 长名称：名称只在自己的列里（拆分不把用量混进名称），用量仍完整保留、不丢字
        assertTrue(rows.contains(IngredientColumns("姜丝，以正常老姜切", "2-3 片，然后片丝即可")))
        assertTrue(rows.contains(IngredientColumns("蒜瓣", "3-4 个，拍碎或者切碎或者切片")))
        assertTrue(rows.contains(IngredientColumns("干辣椒（依照个人口味）", "2-3 个，切碎")))
        // 无用量：右列留空、左列独占一行（不占用量列）
        assertTrue(rows.contains(IngredientColumns("香菜按照个人口味", "")))
        assertTrue(rows.contains(IngredientColumns("盐", "10g，如果辣椒辣度高，建议多一点")))

        // 源码护栏（vc28 书页表）：横向布局（名称 weight=1 / 用量 wrap_content 右对齐 TOP / 上限只防挤没 / 无截断）
        val sections = mainKotlin("ui/DetailSections.kt")
        assertEquals(1f, DetailSections.INGREDIENT_NAME_WEIGHT)
        assertTrue("用量列宽度上限在合理范围（120–170 设计 dp）", DetailSections.INGREDIENT_AMOUNT_MAX_WIDTH_DP in 120f..170f)
        val rowStart = sections.indexOf("private fun ingredientRow(")
        val rowEnd = sections.indexOf("private fun quoteRow(")
        assertTrue("应能定位 ingredientRow", rowStart >= 0 && rowEnd > rowStart)
        val rowFn = sections.substring(rowStart, rowEnd)
        assertTrue("行是横向布局且顶部对齐", rowFn.contains("orientation = LinearLayout.HORIZONTAL") && rowFn.contains("gravity = Gravity.TOP"))
        val amountStart = rowFn.indexOf("val amountView")
        assertTrue("应能定位用量列", amountStart > 0)
        val namePart = rowFn.substring(0, amountStart)
        val amountPart = rowFn.substring(amountStart)
        assertTrue(
            "名称列 weight = 1（LinearLayout.LayoutParams(0, WRAP_CONTENT, INGREDIENT_NAME_WEIGHT)）",
            namePart.contains("LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, INGREDIENT_NAME_WEIGHT)"),
        )
        assertFalse("名称列不截断（无 maxLines / ellipsize / maxWidth）",
            namePart.contains("maxLines") || namePart.contains("ellipsize") || namePart.contains("maxWidth"))
        assertTrue(
            "用量列 wrap_content（不占 weight、按内容定宽）",
            Regex("LinearLayout\\.LayoutParams\\(\\s*ViewGroup\\.LayoutParams\\.WRAP_CONTENT,\\s*ViewGroup\\.LayoutParams\\.WRAP_CONTENT,?\\s*\\)")
                .containsMatchIn(amountPart),
        )
        assertTrue("用量列固定右对齐 + 首行顶部对齐（Gravity.TOP or Gravity.END）", amountPart.contains("gravity = Gravity.TOP or Gravity.END"))
        assertTrue("用量列宽度上限防挤没名称列", amountPart.contains("maxWidth = UiScale.dp(INGREDIENT_AMOUNT_MAX_WIDTH_DP)"))
        assertFalse("用量列不截断（无 maxLines / ellipsize）", amountPart.contains("maxLines") || amountPart.contains("ellipsize"))
        assertTrue("行距保持 1.4", rowFn.contains("setLineSpacing(0f, ROW_LINE_SPACING)"))
        assertTrue("行底点线（vc28 DottedRuleView）", sections.contains("DottedRuleView") && sections.contains("dottedRule(context)"))
    }

    /**
     * vc18 加载页竖排同 bug + vc19 P0-5 加载页左对齐：`frameParams` 第 1 个位置参数是 `width`，旧写法
     * `frameParams(Gravity.CENTER)` 把 Gravity 当宽度 → 加载文字被压成竖排；且 `TextView` 自身 gravity 默认
     * START/TOP，width = MATCH_PARENT 时文字靠左。详情加载视图必须：① 容器 `frameParams(gravity = Gravity.CENTER)`；
     * ② `loadingView.gravity = Gravity.CENTER`（文字水平 + 垂直居中）。
     */
    @Test
    fun loadingViewIsCenteredWithNamedGravityParam() {
        val detail = mainKotlin("DetailActivity.kt")
        assertTrue(
            "详情加载视图用命名参数 gravity 居中",
            detail.contains("root.addView(loadingView, frameParams(gravity = Gravity.CENTER))"),
        )
        assertFalse(
            "不得再把 Gravity 值当 width 位置参数传给 frameParams",
            Regex("frameParams\\(\\s*Gravity\\.").containsMatchIn(detail),
        )
        // DetailActivity 里所有 frameParams(...) 调用都必须走命名参数（不出现位置参数误用）
        val calls = Regex("frameParams\\(([^)]*)\\)").findAll(detail).map { it.groupValues[1].trim() }.toList()
        assertTrue("DetailActivity 应有 frameParams 调用", calls.isNotEmpty())
        for (args in calls) {
            assertTrue(
                "frameParams 参数必须命名（width/height/gravity/left/top/right/bottom），实际：$args",
                args.isEmpty() || Regex("^(width|height|gravity|left|top|right|bottom)\\s*=").containsMatchIn(args),
            )
        }
        // vc19 P0-5：TextView 自身 gravity 也要居中（否则 width = MATCH_PARENT 文字仍靠左）
        val loadingStart = detail.indexOf("loadingView = textView(")
        val loadingEnd = detail.indexOf("root.addView(loadingView", loadingStart)
        assertTrue("应能定位 loadingView 构造", loadingStart >= 0 && loadingEnd > loadingStart)
        val loadingBlock = detail.substring(loadingStart, loadingEnd)
        assertTrue(
            "loadingView 自身 gravity 必须显式设为 CENTER（水平 + 垂直居中）",
            Regex("gravity\\s*=\\s*Gravity\\.CENTER").containsMatchIn(loadingBlock),
        )
        // 加载中 / 失败文案仍走原字符串资源
        assertTrue("加载文案仍用 main_status_loading", detail.contains("getString(R.string.main_status_loading)"))
    }

    /**
     * vc20 必修：详情焦点卡死在底部「小技巧」行（↑/↓ 无反应、提示条写「▲ 回到步骤」却不回）。
     * 根因 = `FocusableScrollView.onKeyDown` 没判断「自身是否持有焦点」，子 View（tip）聚焦时 ↑ 冒泡到它被
     * smoothScrollBy 吞掉；修复 = 只在 `isFocused()` 时才消费 ↑↓，子 View 聚焦直接 `super.onKeyDown`。
     * 注意不能用 `hasFocus()`（子 View 聚焦时它同样为 true）。
     */
    @Test
    fun focusableScrollViewOnlyConsumesArrowsWhenItOwnsFocus() {
        val scroll = mainKotlin("ui/FocusableScrollView.kt")
        val onKeyStart = scroll.indexOf("override fun onKeyDown(")
        val onKeyEnd = scroll.indexOf("companion object")
        assertTrue("应能定位 FocusableScrollView.onKeyDown", onKeyStart >= 0 && onKeyEnd > onKeyStart)
        val body = scroll.substring(onKeyStart, onKeyEnd)
        assertTrue(
            "只在 scrollKeysEnabled && isFocused() 时才用 ↑↓ 滚动",
            body.contains("if (scrollKeysEnabled && isFocused())"),
        )
        assertFalse("不得用 hasFocus() 判断（子 View 聚焦时也为 true，会继续抢键）", body.contains("hasFocus()"))
        assertTrue("非自身聚焦时交给焦点系统（return super.onKeyDown）", body.contains("return super.onKeyDown(keyCode, event)"))
        // 滚到顶 / 底仍返回 false，把 ↑↓ 交还焦点系统（nextFocus 走通）
        assertTrue("可继续滚动才消费", body.contains("if (canScrollVertically(1))") && body.contains("if (canScrollVertically(-1))"))
        assertTrue("到边返回 false（不设焦点陷阱）", body.contains("return false"))
        // 滚动手势步长统一常量（详情 tip ↑ 回阅读区同档）
        assertEquals(35f, FocusableScrollView.SCROLL_STEP_DP)
        assertTrue("滚动步长走 SCROLL_STEP_DP", body.contains("UiScale.dp(SCROLL_STEP_DP)"))
        // 其它页面依赖的默认裁剪设置不变
        assertTrue(scroll.contains("clipToPadding = false") && scroll.contains("clipChildren = false"))
        // vc20 复检根因：ScrollView 构造里默认 descendantFocusability = FOCUS_AFTER_DESCENDANTS（子 View 优先）→
        // 有可聚焦子 View（tip）的 rightScroll 永远拿不到焦点；必须改回容器自身优先
        assertTrue("容器自身优先（可聚焦子 View 不会顶掉 ScrollView 焦点）", scroll.contains("descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS"))
        assertTrue("容器自身可聚焦", scroll.contains("isFocusable = true"))
    }

    /**
     * vc20 复检方案 B：主盒实测 ScrollView 自身聚焦不可靠（右栏含可聚焦 tip 子 View 时，`requestFocus` /
     * nextFocus 落到 rightScroll 会被 tip 顶掉，改 descendantFocusability 也无效果）→ 右栏焦点改由
     * **`stepsAnchor`**（右栏内容顶部、步骤区上方的普通 focusable `View`，宽 match_parent / 高 1 设计 dp /
     * 透明不绘制 / `isFocusableInTouchMode=false` / contentDescription「步骤区」）承担：
     * - 今晚菜单 / 收藏 / 来源与许可 ↓、左栏 →、tip ↑ 都落到锚点；
     * - 锚点 OnKeyListener 的 ↑↓ 直接驱动 `rightScroll.smoothScrollBy(0, ±35dp)` 滚动步骤区，
     *   滚到底 ↓（返回 false → `anchor.nextFocusDownId = tip`）到小技巧，滚到顶 ↑（返回 false →
     *   `anchor.nextFocusUpId = tonightBtn`）回动作行。
     */
    @Test
    fun stepsAnchorIsReadingFocusTargetWithoutScrollViewFocus() {
        // 1) 锚点在右栏内容顶部：普通 View（不是 ScrollView / ViewGroup），focusable 且非触摸模式
        val sections = mainKotlin("ui/DetailSections.kt")
        assertEquals(1f, DetailSections.STEPS_ANCHOR_HEIGHT_DP)
        assertEquals("步骤区", DetailSections.STEPS_ANCHOR_DESCRIPTION)
        val anchorFnStart = sections.indexOf("private fun buildStepsAnchor(")
        assertTrue("应有 buildStepsAnchor", anchorFnStart >= 0)
        val anchorFn = sections.substring(anchorFnStart, anchorFnStart + 700)
        assertTrue("锚点是 focusable", anchorFn.contains("isFocusable = true"))
        assertTrue("锚点非触摸模式", anchorFn.contains("isFocusableInTouchMode = false"))
        assertTrue("锚点生成 id", anchorFn.contains("id = View.generateViewId()"))
        assertTrue("锚点无障碍名「步骤区」", anchorFn.contains("contentDescription = STEPS_ANCHOR_DESCRIPTION"))
        assertTrue("锚点用普通 View（不依赖 ScrollView 聚焦）", anchorFn.contains(": View = View(context).apply"))
        assertTrue("锚点加在栏头之前（步骤区上方）",
            sections.indexOf("val stepsAnchor = buildStepsAnchor(context)") in 0 until sections.indexOf("columnHead(context, DetailContent.ORDINAL_TWO"),
        )
        assertTrue("锚点按 1 设计 dp 高加入右栏", sections.contains("linearParams(height = UiScale.dp(STEPS_ANCHOR_HEIGHT_DP).coerceAtLeast(1))"))
        assertTrue("DetailRightColumn 回传 stepsAnchor", sections.contains("stepsAnchor = stepsAnchor"))
        assertTrue("DetailRightColumn 携带固定栏头字段", sections.contains("val header: LinearLayout") && sections.contains("val headerHeightPx: Int"))
        assertTrue("DetailRightColumn 含 stepsAnchor 字段", sections.contains("val stepsAnchor: View? = null"))
        assertFalse("DetailRightColumn 不再有 tipView", sections.contains("val tipView"))

        // 2) DetailActivity 接线：锚点成为步骤栏焦点目标；无小技巧行
        val detail = mainKotlin("DetailActivity.kt")
        assertTrue("保存锚点", detail.contains("stepsAnchor = right.stepsAnchor"))
        assertTrue("wireFocus 取锚点", detail.contains("val anchor = stepsAnchor"))
        assertTrue("今晚菜单 ↓ 落锚点", detail.contains("tonightBtn.nextFocusDownId = anchor.id"))
        assertTrue("收藏 ↓ 落锚点", detail.contains("favBtn.nextFocusDownId = anchor.id"))
        assertFalse("vc25：不再有来源链接（sourceLink 已删）", detail.contains("sourceLink"))
        assertTrue("锚点 ↑ 回今晚菜单", detail.contains("anchor.nextFocusUpId = tonightBtn.id"))
        assertTrue("锚点 ◀ 回左栏", detail.contains("anchor.nextFocusLeftId = leftScroll.id"))
        assertTrue("左栏 ▶ 进锚点", detail.contains("leftScroll.nextFocusRightId = anchor.id"))
        assertTrue("锚点 ↓ 原地停住（无小技巧行，不再跳任何行）", detail.contains("anchor.nextFocusDownId = anchor.id"))
        assertTrue("wireFocus 给锚点挂按键", detail.contains("wireAnchorKeys(anchor)"))
        assertTrue("左栏底部 ↓ 原地停住（nextFocusDownId 指向自身，不跳步骤栏）", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertTrue("锚点 → 原地停住", detail.contains("anchor.nextFocusRightId = anchor.id"))
        assertTrue("左栏 ← 原地停住", detail.contains("leftScroll.nextFocusLeftId = leftScroll.id"))
        assertTrue("左栏 ↑ 回返回", detail.contains("leftScroll.nextFocusUpId = backBtn.id"))
        assertTrue("动作行 ↑ 回返回", detail.contains("tonightBtn.nextFocusUpId = backBtn.id"))
        assertTrue("不再依赖 ScrollView 自身聚焦（无 rightScroll.requestFocus）", !detail.contains("rightScroll.requestFocus()"))
        assertFalse("无 tip 控件 / tip 按键", detail.contains("tipView") || detail.contains("tipBtn") || detail.contains("wireTipKeys"))

        // 3) 锚点自身按键：↑↓ 滚 rightScroll 一档；可滚才消费，滚不动返回 false 交给 nextFocus（到底停住 / 到顶回动作行）
        val anchorKeysStart = detail.indexOf("private fun wireAnchorKeys(")
        val anchorKeysEnd = detail.indexOf("private fun bindHints(")
        assertTrue("应有 wireAnchorKeys / handleAnchorScrollKey", anchorKeysStart >= 0 && anchorKeysEnd > anchorKeysStart)
        val anchorKeys = detail.substring(anchorKeysStart, anchorKeysEnd)
        assertTrue("锚点 ↓ 调 handleAnchorScrollKey(forward = true)", anchorKeys.contains("KeyEvent.KEYCODE_DPAD_DOWN -> handleAnchorScrollKey(event, forward = true)"))
        assertTrue("锚点 ↑ 调 handleAnchorScrollKey(forward = false)", anchorKeys.contains("KeyEvent.KEYCODE_DPAD_UP -> handleAnchorScrollKey(event, forward = false)"))
        assertTrue("按 canScrollVertically 判断能否滚", anchorKeys.contains("rightScroll.canScrollVertically(if (forward) 1 else -1)"))
        assertTrue("能滚返回 true（消费）", anchorKeys.contains("return true"))
        assertTrue("滚不动返回 false（交还 nextFocus：到底停住 / 到顶回 tonightBtn）", anchorKeys.contains("if (!canScroll) return false"))
        assertTrue("滚动步长 = SCROLL_STEP_DP（35 设计 dp）", anchorKeys.contains("FocusableScrollView.SCROLL_STEP_DP") && anchorKeys.contains("rightScroll.smoothScrollBy"))
        assertTrue("锚点获焦时提示条为步骤区（方向键 滚动步骤）", detail.contains("stepsAnchor?.let { bindHints(it, DetailFocusArea.STEPS) }"))

        // 4) 滚动容器侧：isFocused 才消费方向键（兜底），buildColumnScroll 的默认设置不变
        val scroll = mainKotlin("ui/FocusableScrollView.kt")
        assertTrue("scrollKeysEnabled && isFocused()", scroll.contains("if (scrollKeysEnabled && isFocused())"))
        assertTrue(detail.contains("leftScroll = buildColumnScroll()") && detail.contains("rightScroll = buildColumnScroll()"))
    }

    /**
     * vc20d（删除底部小技巧行之后）的完整焦点链：
     * 默认焦点「加入今晚菜单」→ ↓ 步骤栏锚点（整栏焦点环）→ ↓ 滚步骤（当前步高亮移动）→ 到底 ↓ 原地停住
     * → ↑ 一路滚到顶 → ↑ 回动作行（今晚菜单 ←→ 收藏；vc25 起动作行只剩这两个）→ ↑ 回「‹ 返回」；
     * ←/→ 在 原料栏（leftScroll）↔ 步骤栏（stepsAnchor）互换，各自 ↑↓ 滚动（左栏 ↑ 回返回、底部 ↓ 原地停住）。
     */
    @Test
    fun focusChainWithoutTipStopsAtStepsBottomAndSwapsColumns() {
        val detail = mainKotlin("DetailActivity.kt")
        val sections = mainKotlin("ui/DetailSections.kt")
        val content = mainKotlin("ui/DetailContent.kt")

        // 1) 无小技巧行（无控件 / 无按键 / 无字符串 / 无跳转）
        assertFalse("DetailActivity 无 tip 相关", detail.contains("tipView") || detail.contains("tipBtn") || detail.contains("wireTipKeys") || detail.contains("scrollReadingAreaUp") || detail.contains("TipActivity"))
        assertFalse("DetailSections 无 tip 行", sections.contains("tipView") || sections.contains("DetailContent.tipLine") || sections.contains("TipActivity"))
        assertFalse("DetailContent 无 tipLine / TIP 区域", content.contains("fun tipLine") || content.contains("DetailFocusArea.TIP"))

        // 2) 竖向链路：动作行 ↓ → 锚点；锚点 ↓ 到底停住；锚点 ↑ 到顶回今晚菜单；动作行 ↑ 回返回
        assertTrue("默认专注「加入今晚菜单」↓ 进步骤栏锚点",
            detail.indexOf("tonightBtn.nextFocusDownId = anchor.id") in 0 until detail.indexOf("tonightBtn.nextFocusDownId = rightScroll.id"))
        assertTrue("收藏 ↓ 也进锚点", detail.contains("favBtn.nextFocusDownId = anchor.id"))
        assertFalse("动作行不再有来源链接（vc25）", detail.contains("sourceLink") || detail.contains("SOURCE_LINK_LABEL"))
        assertTrue("步骤栏滚到底 ↓ 原地停住（nextFocusDownId 指向自己）", detail.contains("anchor.nextFocusDownId = anchor.id"))
        assertTrue("步骤栏滚到顶 ↑ 回今晚菜单", detail.contains("anchor.nextFocusUpId = tonightBtn.id"))
        assertTrue("动作行 ↑ 回顶栏返回（今晚菜单 / 收藏）", detail.contains("tonightBtn.nextFocusUpId = backBtn.id") && detail.contains("favBtn.nextFocusUpId = backBtn.id"))
        assertTrue("动作行 ←→：加入今晚菜单 ↔ 收藏（收藏行尾 → 原地停住）",
            detail.contains("tonightBtn.nextFocusRightId = favBtn.id") &&
                detail.contains("favBtn.nextFocusLeftId = tonightBtn.id") &&
                detail.contains("favBtn.nextFocusRightId = favBtn.id"))
        assertTrue("返回 ↓ 回「加入今晚菜单」", detail.contains("backBtn.nextFocusDownId = tonightBtn.id"))

        // 3) 横向两栏互换：原料栏 ↔ 步骤栏（←/→），左栏 ↑ 回返回、底部 ↓ 原地停住（不换栏）
        assertTrue("左栏 ▶ 进步骤栏锚点", detail.contains("leftScroll.nextFocusRightId = anchor.id"))
        assertTrue("步骤栏 ◀ 回原料栏", detail.contains("anchor.nextFocusLeftId = leftScroll.id"))
        assertTrue("左栏底部 ↓ 原地停住", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertFalse("左栏 ↓ 不得指向步骤栏锚点 / rightScroll", detail.contains("leftScroll.nextFocusDownId = anchor.id") || detail.contains("leftScroll.nextFocusDownId = rightScroll.id"))
        assertTrue("左栏 ↑ 回返回", detail.contains("leftScroll.nextFocusUpId = backBtn.id"))
        assertTrue("左栏 ← 原地停住", detail.contains("leftScroll.nextFocusLeftId = leftScroll.id"))
        assertTrue("两栏都是 FocusableScrollView", detail.contains("private fun buildColumnScroll(): FocusableScrollView"))

        // 4) 提示条与焦点一致（无 TIP 提示）
        assertTrue("步骤栏提示：方向键 滚动步骤", DetailContent.hintsFor(DetailFocusArea.STEPS).contains("方向键" to "滚动步骤"))
        assertTrue("原料栏提示：方向键 滚动原料", DetailContent.hintsFor(DetailFocusArea.INGREDIENTS).contains("方向键" to "滚动原料"))
        assertTrue("步骤栏提示含 ◀ 看原料（两栏互换）", DetailContent.hintsFor(DetailFocusArea.STEPS).contains("◀" to "看原料"))
        assertTrue("原料栏提示含 ▶ 阅读步骤（两栏互换）", DetailContent.hintsFor(DetailFocusArea.INGREDIENTS).contains("▶" to "阅读步骤"))
        assertTrue("锚点获焦 → 提示条 STEPS", detail.contains("stepsAnchor?.let { bindHints(it, DetailFocusArea.STEPS) }"))
        assertTrue("左栏获焦 → 提示条 INGREDIENTS", detail.contains("bindHints(leftScroll, DetailFocusArea.INGREDIENTS)"))
    }

    /**
     * vc20d：两栏聚焦边框 —— 焦点落原料栏（leftScroll）或步骤栏（stepsAnchor）时，该栏整栏 3px 暖橙焦点环
     * （`ring` token，[TvRadii.ringPx]）+ `card_2` 淡底亮起；全屏同时只有一个环（只有当前聚焦栏挂 foreground）。
     */
    @Test
    fun twoColumnsShowWholeColumnFocusRingAndPaleBackground() {
        val sections = mainKotlin("ui/DetailSections.kt")
        val detail = mainKotlin("DetailActivity.kt")

        // 1) 栏外观 API：正常白卡 / 聚焦 card_2 淡底 / 3px ring 圆角环
        assertTrue("未聚焦书页栏透明", sections.contains("fun columnNormalBackground(context: Context): Drawable =") && sections.contains("Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(COLUMN_RADIUS_DP))"))
        assertTrue("聚焦淡底 paper_frame", sections.contains("fun columnFocusedBackground(context: Context): Drawable =") && sections.contains("Shapes.roundRect(context.color(R.color.paper_frame), UiScale.dpf(COLUMN_RADIUS_DP))"))
        assertTrue("焦点环走 FocusVisual.ringDrawable（FocusTier.LARGE_TILE + COLUMN_RADIUS_DP）",
            sections.contains("fun columnFocusRing(context: Context): Drawable =") &&
                sections.contains("FocusVisual.ringDrawable(context, FocusTier.LARGE_TILE, COLUMN_RADIUS_DP)"))

        // 2) DetailActivity 绑定：原料栏 leftScroll 与 步骤栏 stepsAnchor 各自挂外观；只切当前聚焦栏
        assertTrue("原料栏绑定", detail.contains("bindColumnFocus(leftScroll, leftCard, leftScroll)"))
        assertTrue("步骤栏绑定（stepsAnchor 承载焦点）", detail.contains("bindColumnFocus(anchor, rightCard, rightScroll)"))
        val bindStart = detail.indexOf("private fun bindColumnFocus(")
        val bindEnd = detail.indexOf("private fun buildColumnScroll(")
        assertTrue("应能定位 bindColumnFocus", bindStart >= 0 && bindEnd > bindStart)
        val bindFn = detail.substring(bindStart, bindEnd)
        assertTrue("聚焦 → 换 card_2 淡底", bindFn.contains("card.background = if (hasFocus) focused else normal"))
        assertTrue("聚焦 → 该栏 scroll.overlayFocusRing 画 3px ring；失焦清空（全屏只有一个环）", bindFn.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue("切换环后重绘 overlay", bindFn.contains("scroll.invalidate()"))
        assertFalse("不再用 View.foreground 画栏环（foreground 会随滚动偏移，vc20e 根因）", bindFn.contains("scroll.foreground"))
        assertTrue("栏外观挂在 onFocusChangeListener 上", bindFn.contains("onFocusChangeListener = View.OnFocusChangeListener"))
        // 先挂栏外观再 bindHints（bindHints 会包装 previous listener，不会覆盖）
        assertTrue("先 bindColumnFocus 再 bindHints",
            detail.indexOf("bindColumnFocus(leftScroll, leftCard, leftScroll)") < detail.indexOf("bindHints(leftScroll, DetailFocusArea.INGREDIENTS)") &&
                detail.indexOf("bindColumnFocus(anchor, rightCard, rightScroll)") < detail.indexOf("stepsAnchor?.let { bindHints(it, DetailFocusArea.STEPS) }"))
        // 两栏各自卡片引用均来自 DetailSections
        assertTrue("左栏构建", detail.contains("val left = DetailSections.leftColumn(this, recipe)"))
        assertTrue("左卡外壳", detail.contains("leftCard = buildColumnShell()"))
        assertTrue("右栏构建", detail.contains("val right = DetailSections.rightColumn(this, recipe)"))
        assertTrue("右卡外壳", detail.contains("rightCard = buildColumnShell()"))
    }

    /**
     * vc20d：两栏右侧 overlay 细滚动条 —— 自绘在 dispatchDraw（不占布局 / 不新增子 View / 不影响焦点），
     * 宽 2.5 设计 dp、圆角、颜色取 t_3 token 调 alpha，thumb 高按 可视/内容 比例、y 按 scrollY 比例，
     * 内容不足一屏隐藏；纯函数 [FocusableScrollView.scrollbarThumb] 单测锁定。
     */
    @Test
    fun columnScrollbarsAreOverlayAndProportional() {
        val scroll = mainKotlin("ui/FocusableScrollView.kt")
        val detail = mainKotlin("DetailActivity.kt")

        // 1) 自绘 overlay：不新增子 View / 不改布局
        assertTrue("overlay 开关/宽度/颜色字段", scroll.contains("var overlayScrollbarEnabled") && scroll.contains("var overlayScrollbarWidthDp") && scroll.contains("var overlayScrollbarColor"))
        assertTrue("在 dispatchDraw 之后自绘", scroll.contains("override fun dispatchDraw(canvas: Canvas)") && scroll.contains("drawViewportOverlay(canvas)"))
        assertTrue("滚动时重绘", scroll.contains("override fun onScrollChanged(") && scroll.contains("if (overlayScrollbarEnabled || overlayFocusRing != null) invalidate()"))
        assertFalse("overlay 滚动条不新增子 View（不占位）", scroll.contains("addView("))
        assertTrue("用 drawRoundRect 画圆角细条", scroll.contains("canvas.drawRoundRect(left, top, right, top + metrics.height, radius, radius, scrollbarPaint)"))
        assertTrue("内容不足一屏隐藏（scrollbarThumb 返回 null）", scroll.contains("if (viewport <= 0 || content <= viewport) return null"))

        // 2) 纯函数几何：高 = 可视/内容比例（下限 minThumb），top = scrollY/range × (可视 - 高)
        assertNull("内容不足一屏 → 隐藏", FocusableScrollView.scrollbarThumb(viewport = 400, content = 400, scrollY = 0, minThumb = 18))
        assertNull("内容更短 → 隐藏", FocusableScrollView.scrollbarThumb(viewport = 400, content = 200, scrollY = 0, minThumb = 18))
        assertNull("视口无效 → 隐藏", FocusableScrollView.scrollbarThumb(viewport = 0, content = 800, scrollY = 0, minThumb = 18))
        val top = FocusableScrollView.scrollbarThumb(viewport = 400, content = 800, scrollY = 0, minThumb = 18)!!
        assertEquals("比例高 = 400×400/800 = 200", 200f, top.height, 0.01f)
        assertEquals("滚到顶 top = 0", 0f, top.top, 0.01f)
        val mid = FocusableScrollView.scrollbarThumb(viewport = 400, content = 800, scrollY = 200, minThumb = 18)!!
        assertEquals("滚一半 top = 100", 100f, mid.top, 0.01f)
        val end = FocusableScrollView.scrollbarThumb(viewport = 400, content = 800, scrollY = 400, minThumb = 18)!!
        assertEquals("滚到底贴底 top = 200", 200f, end.top, 0.01f)
        val clampEnd = FocusableScrollView.scrollbarThumb(viewport = 400, content = 800, scrollY = 9999, minThumb = 18)!!
        assertEquals("scrollY 越界夹到底", 200f, clampEnd.top, 0.01f)
        val clampStart = FocusableScrollView.scrollbarThumb(viewport = 400, content = 800, scrollY = -50, minThumb = 18)!!
        assertEquals("scrollY 负值夹到顶", 0f, clampStart.top, 0.01f)
        val minThumb = FocusableScrollView.scrollbarThumb(viewport = 400, content = 40000, scrollY = 40000 - 400, minThumb = 18)!!
        assertEquals("超长内容 → thumb 高夹到最短 18", 18f, minThumb.height, 0.01f)
        assertEquals("最短 thumb 滚到底贴底 382", 382f, minThumb.top, 0.01f)

        // 3) 详情两栏开启：宽 2–3 设计 dp、颜色 = t_3 token + alpha（无十六进制），两栏均走 buildColumnScroll
        assertTrue("宽 2.5 设计 dp（2–3）", DetailActivity.SCROLLBAR_WIDTH_DP in 2f..3f)
        assertTrue("alpha 低对比（1–200）", DetailActivity.SCROLLBAR_ALPHA in 1..200)
        assertTrue("buildColumnScroll 开启 overlay 滚动条", detail.contains("overlayScrollbarEnabled = true"))
        assertTrue("宽度走常量", detail.contains("overlayScrollbarWidthDp = SCROLLBAR_WIDTH_DP"))
        assertTrue("颜色走 t_3 token + alpha（不写色值）", detail.contains("overlayScrollbarColor = withAlpha(color(R.color.t_3), SCROLLBAR_ALPHA)"))
        assertTrue("withAlpha 用 Color.argb 派生", detail.contains("private fun withAlpha(tokenColor: Int, alpha: Int): Int") && detail.contains("Color.argb(alpha, Color.red(tokenColor)"))
        assertTrue("左右两栏都走 buildColumnScroll", detail.contains("leftScroll = buildColumnScroll()") && detail.contains("rightScroll = buildColumnScroll()"))
    }

    /**
     * vc20e 复检修复（vc20d 主盒：滚到底后橙环/卡片只到半栏、步骤文字画出栏外）：
     * 1) 内容裁剪：FocusableScrollView.dispatchDraw 在 super 之前显式 `clipRect` 到可视区（内容坐标 = 视口 + scrollX/scrollY），
     *    硬件加速 / 部分机型 `clipChildren=true` 不生效时兜底 → 滚动后的步骤文字仍被裁在栏边界内；
     * 2) 栏焦点环：不再用 `View.foreground`（滚动容器的 foreground 画在滚动后的画布上，随 scrollY 上移只包半栏），
     *    改为 `overlayFocusRing` 在**视口坐标** overlay 绘制（`canvas.translate(scrollX, scrollY)` 抵消滚动偏移），
     *    整栏固定覆盖「栏顶 → 栏底」，与左栏同高同宽；
     * 3) 细滚动条同在该视口 overlay 里绘制（同样不随内容偏移）。
     */
    @Test
    fun scrollContentClippedToViewportAndFocusRingFixedOnScroll() {
        val scroll = mainKotlin("ui/FocusableScrollView.kt")
        val detail = mainKotlin("DetailActivity.kt")

        // 1) 子内容显式裁到可视区（scrollX/scrollY 换算的内容坐标窗口），在 super.dispatchDraw 之前
        assertTrue("overlay 栏焦点环字段", scroll.contains("var overlayFocusRing: Drawable? = null"))
        val clipLeftIdx = scroll.indexOf("val clipLeft = if (clipToPadding) sx + paddingLeft else sx")
        val clipRectIdx = scroll.indexOf("canvas.clipRect(clipLeft, clipTop, clipRight, clipBottom)")
        val superIdx = scroll.indexOf("super.dispatchDraw(canvas)")
        val overlayIdx = scroll.indexOf("drawViewportOverlay(canvas)")
        assertTrue("clip 计算存在", clipLeftIdx >= 0)
        assertTrue("超界 clip 存在（clipRect 视口窗口）", clipRectIdx > clipLeftIdx)
        assertTrue("先 clip 再 super.dispatchDraw 再 overlay", superIdx > clipRectIdx && overlayIdx > superIdx)
        assertTrue("clip 用 scrollX/scrollY 换算内容坐标（不随滚动移动的可见窗口）",
            scroll.contains("val sx = scrollX") && scroll.contains("val sy = scrollY") &&
                scroll.contains("val clipTop = if (clipToPadding) sy + paddingTop else sy") &&
                scroll.contains("val clipBottom = if (clipToPadding) sy + height - paddingBottom else sy + height"))
        assertTrue("clip 用 save/restore 包裹子内容绘制", scroll.contains("val save = canvas.save()") && scroll.contains("canvas.restoreToCount(save)"))

        // 2) 栏焦点环 / 滚动条在视口坐标 overlay 绘制：抵消 -scroll 平移后从 (0,0) 画到 (width,height)
        val ovStart = scroll.indexOf("private fun drawViewportOverlay(")
        val ovEnd = scroll.indexOf("private fun drawOverlayScrollbar(")
        assertTrue("应有 drawViewportOverlay", ovStart >= 0 && ovEnd > ovStart)
        val ov = scroll.substring(ovStart, ovEnd)
        assertTrue("视口 overlay 抵消滚动偏移（translate scrollX/scrollY）", ov.contains("canvas.translate(scrollX.toFloat(), scrollY.toFloat())"))
        assertTrue("视口 overlay 裁到栏可视区", ov.contains("canvas.clipRect(0, 0, width, height)"))
        assertTrue("环以整栏 bounds (0,0,width,height) 绘制（固定栏顶→栏底，不随 scrollY 上移）",
            ov.contains("ring.setBounds(0, 0, width, height)") && ov.contains("ring.draw(canvas)"))
        assertTrue("滚动条同在视口 overlay 绘制", ov.contains("drawOverlayScrollbar(canvas)"))
        // 环绘制不含 scrollY 偏移（除了抵消用 translate）→ 不随内容滚动
        assertFalse("drawOverlayScrollbar 内不再叠加 scrollY（在视口坐标画）", scroll.substring(ovEnd, scroll.indexOf("companion object")).contains("+ scrollY"))
        assertFalse("不再用 foreground 画栏环", detail.contains("scroll.foreground"))

        // 3) 详情接线：bindColumnFocus 走 overlayFocusRing + invalidate；卡片淡底 + 裁剪 → 淡底覆盖整栏可视区
        assertTrue("bindColumnFocus 设置 overlayFocusRing", detail.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue("bindColumnFocus 触发重绘", detail.contains("scroll.invalidate()"))
        assertTrue("卡片聚焦淡底仍走 card_2", detail.contains("card.background = if (hasFocus) focused else normal"))
        assertTrue("左/右两栏都走同一 buildColumnScroll（同一裁剪与 overlay 行为）",
            detail.contains("leftScroll = buildColumnScroll()") && detail.contains("rightScroll = buildColumnScroll()"))
        // 4) 焦点链保持不变：滚到底停住、↑ 回顶再回动作行/返回（无小技巧行）
        assertTrue("滚到底原地停住", detail.contains("anchor.nextFocusDownId = anchor.id"))
        assertTrue("到顶 ↑ 回今晚菜单", detail.contains("anchor.nextFocusUpId = tonightBtn.id"))
        assertTrue("动作行 ↑ 回返回", detail.contains("tonightBtn.nextFocusUpId = backBtn.id"))
        assertFalse("仍无小技巧行", detail.contains("tipView") || detail.contains("TIP"))
    }

    /**
     * vc20f（操作者实测 bug）：焦点在左栏「必备原料」滚到底按 ↓ 不能跳到右栏「操作步骤」——
     * `leftScroll.nextFocusDownId = leftScroll.id`（原地停住），只有 ◀▶ 才在原料栏 ↔ 步骤栏互换；
     * 步骤栏滚到底 ↓ 仍原地停住（anchor.nextFocusDownId = anchor.id）、↑ 回今晚菜单保持不变。
     */
    @Test
    fun ingredientColumnBottomDownStaysPutInsteadOfJumpingToSteps() {
        val detail = mainKotlin("DetailActivity.kt")
        val scroll = mainKotlin("ui/FocusableScrollView.kt")

        // 1) 原料栏底部 ↓ 原地停住（nextFocusDownId 指向自身；不得指向 stepsAnchor / rightScroll）
        assertTrue("leftScroll ↓ 指向自身", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertFalse("leftScroll ↓ 不得指向步骤栏锚点", detail.contains("leftScroll.nextFocusDownId = anchor.id"))
        assertFalse("leftScroll ↓ 不得指向 rightScroll", detail.contains("leftScroll.nextFocusDownId = rightScroll.id"))
        // 2) 两栏切换只靠 ◀▶：左栏 ▶ = 锚点、锚点 ◀ = 左栏、左栏 ← 原地停住；↑ 仍回返回
        assertTrue("左栏 ▶ 进步骤栏锚点", detail.contains("leftScroll.nextFocusRightId = anchor.id"))
        assertTrue("步骤栏 ◀ 回原料栏", detail.contains("anchor.nextFocusLeftId = leftScroll.id"))
        assertTrue("左栏 ← 原地停住", detail.contains("leftScroll.nextFocusLeftId = leftScroll.id"))
        assertTrue("左栏 ↑ 回返回（保持现状）", detail.contains("leftScroll.nextFocusUpId = backBtn.id"))

        // 3) 边界行为：粗滚动容器在底/顶返回 false（交还 nextFocus），配合 nextFocus 指向自身 → 停住不换栏
        assertTrue("FocusableScrollView 自身聚焦时才消费 ↑↓", scroll.contains("if (scrollKeysEnabled && isFocused())"))
        assertTrue("滚到底 ↓ 返回 false", scroll.contains("if (canScrollVertically(1))") && scroll.contains("return false"))
        assertTrue("FocusableScrollView 自身可聚焦", scroll.contains("isFocusable = true"))
        assertTrue("左栏走 buildColumnScroll（FocusableScrollView）", detail.contains("leftScroll = buildColumnScroll()"))
        // 4) 步骤栏不变：底部 ↓ 停住、顶部 ↑ 回今晚菜单
        assertTrue("步骤栏滚到底停住", detail.contains("anchor.nextFocusDownId = anchor.id"))
        assertTrue("步骤栏滚到顶 ↑ 回今晚菜单", detail.contains("anchor.nextFocusUpId = tonightBtn.id"))
        assertFalse("步骤栏 ↓ 未指向 old rightScroll/tip", detail.contains("rightScroll.nextFocusDownId = tipView.id"))
        // 5) 提示条一致
        assertTrue("原料栏提示：方向键 滚动原料", DetailContent.hintsFor(DetailFocusArea.INGREDIENTS).contains("方向键" to "滚动原料"))
        assertTrue("步骤栏提示：方向键 滚动步骤", DetailContent.hintsFor(DetailFocusArea.STEPS).contains("方向键" to "滚动步骤"))
    }

    /**
     * vc21（操作者指示）：全站取消焦点放大（focusedScale 全 1.0），焦点只留 3px 橙环 + 轻底色 / 描边。
     * 详情域：`buildSourceLink` 不再做 1.03 scale 动画（保持 scale 1，只留文字色 + 背景焦点态）；
     * 详情各文件无其它 scale / installFocusScale / 为放大加的负 margin/halo 补偿；上一轮改动保持不动。
     */
    @Test
    fun detailHasNoFocusScaleAnimation() {
        val files = listOf(
            "DetailActivity.kt",
            "ui/DetailContent.kt",
            "ui/DetailSections.kt",
            "ui/DetailSourceDialog.kt",
            "ui/DetailTipPicker.kt",
            "ui/FocusableScrollView.kt",
            "ui/StepSpans.kt",
        )
        val scaleRegex = Regex("\\.scaleX\\(|\\.scaleY\\(|installFocusScale|focusedScale|FOCUS_SCALE")
        val scaleValues = Regex("\\b1\\.0[23456]f\\b")
        val negMarginRegex = Regex("(left|top|right|bottom|marginStart|marginEnd)\\s*=\\s*-\\s*[0-9]")
        for (name in files) {
            val text = mainKotlin(name)
            assertFalse("$name 不应再有焦点 scale 动画 / 放大 API", scaleRegex.containsMatchIn(text))
            assertFalse("$name 不应再有放大系数字面量（1.02–1.06f）", scaleValues.containsMatchIn(text))
            assertFalse("$name 不应有「为放大预留」的负 margin/halo 补偿", negMarginRegex.containsMatchIn(text))
        }
        val detail = mainKotlin("DetailActivity.kt")
        // vc25：旧来源链接（buildSourceLink）已删；详情不再有任何 animate() 缩放
        assertFalse("DetailActivity 不再走 animate() 缩放", detail.contains(".animate()"))
        assertFalse("旧来源链接构造已删", detail.contains("buildSourceLink") || detail.contains("sourceLink"))
        // 焦点态只留 3px 橙环 + 柔晕 + 轻底色（栏焦点环在 DetailSections：FocusVisual.ringDrawable + paper_frame 淡底）
        val sections = mainKotlin("ui/DetailSections.kt")
        assertTrue("栏焦点环走 FocusVisual.ringDrawable", sections.contains("FocusVisual.ringDrawable(context, FocusTier.LARGE_TILE, COLUMN_RADIUS_DP)"))
        assertTrue("栏聚焦轻底 paper_frame 仍在（vc28 书页栏）", sections.contains("context.color(R.color.paper_frame)"))
        // 上一轮改动保持不动：无小技巧行 / stepsAnchor / 视口 overlay 焦点环 / overlay 滚动条 / 左栏底 ↓ 停住
        assertTrue("stepsAnchor 锚点仍在", detail.contains("stepsAnchor = right.stepsAnchor") && detail.contains("wireAnchorKeys(anchor)"))
        assertTrue("栏焦点环走 overlayFocusRing", detail.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue("overlay 滚动条仍在", detail.contains("overlayScrollbarEnabled = true"))
        assertTrue("左栏底部 ↓ 原地停住", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertFalse("仍无小技巧行 / tip 入口", detail.contains("tipView") || detail.contains("wireTipKeys") || detail.contains("TipActivity"))
    }

    /**
     * vc25 A（操作者要求，重新执行 vc24 方案）：删除详情 Hero 动作行的「来源与许可 ›」UI 入口及其焦点节点 /
     * 按键 / 提示条；动作行只剩「加入今晚菜单」「收藏」；焦点链与提示条同步。
     * 只删 UI 入口：`DetailSourceDialog.kt` 文件保留但无入口 / 不被引用，assets（attribution.json / 许可文本 / 菜谱数据）未动。
     */
    @Test
    fun sourceLicenseUiEntryRemoved() {
        val detail = mainKotlin("DetailActivity.kt")
        val content = mainKotlin("ui/DetailContent.kt")
        val sections = mainKotlin("ui/DetailSections.kt")

        // 1) DetailContent：删除 SOURCE_LINK_LABEL / DetailFocusArea.SOURCE / 查看来源与许可 提示
        assertFalse("DetailContent 不再有 SOURCE_LINK_LABEL", content.contains("SOURCE_LINK_LABEL"))
        assertFalse("DetailContent 不再有 SOURCE 焦点区域", content.contains("DetailFocusArea.SOURCE"))
        assertFalse("DetailContent 不再有「查看来源与许可」提示", content.contains("查看来源与许可"))
        assertFalse("DetailContent 不再有来源入口文案", content.contains("来源与许可"))
        assertEquals(
            listOf("BACK", "TONIGHT", "FAVORITE", "INGREDIENTS", "STEPS"),
            DetailFocusArea.values().map { it.name },
        )
        for (area in DetailFocusArea.values()) {
            assertTrue("$area 提示条不得再含来源入口：${DetailContent.hintsFor(area)}",
                DetailContent.hintsFor(area).none { it.second.contains("来源") || (it.first == "OK" && it.second.contains("许可")) })
        }

        // 2) DetailActivity：无 sourceLink / buildSourceLink / showSourceDialog / DetailSourceDialog / 入口文案
        for (banned in listOf("sourceLink", "buildSourceLink", "showSourceDialog", "DetailSourceDialog", "SOURCE_LINK_LABEL", "来源与许可", "查看来源与许可")) {
            assertFalse("DetailActivity 不应再有「$banned」", detail.contains(banned))
        }
        assertFalse("DetailSections 不再有来源入口文案", sections.contains("来源与许可"))

        // 3) 动作行只剩两个按钮：加入今晚菜单（主按钮）+ 收藏（ghost）
        assertTrue("主按钮仍是加入今晚菜单（vc28 buildActionPill primary）", detail.contains("buildActionPill(DetailContent.tonightLabel(false), primary = true)"))
        assertTrue("次按钮收藏（vc28 buildActionPill ghost）", detail.contains("buildActionPill(DetailContent.favoriteLabel(false), primary = false)"))
        val actionsStart = detail.indexOf("val actions = LinearLayout")
        val actionsEnd = detail.indexOf("heroRight.addView(actions")
        assertTrue("应能定位动作行", actionsStart >= 0 && actionsEnd > actionsStart)
        val actionsBlock = detail.substring(actionsStart, actionsEnd)
        assertEquals("动作行只有 2 个按钮", 2, Regex("actions\\.addView\\(").findAll(actionsBlock).count())

        // 4) 焦点链与提示条同步：今晚菜单 ↔ 收藏；↑ 回返回；↓ 进步骤栏
        assertTrue("今晚菜单 → 收藏", detail.contains("tonightBtn.nextFocusRightId = favBtn.id"))
        assertTrue("收藏 ← 今晚菜单", detail.contains("favBtn.nextFocusLeftId = tonightBtn.id"))
        assertTrue("收藏行尾 → 原地停住", detail.contains("favBtn.nextFocusRightId = favBtn.id"))
        assertTrue("今晚菜单 ↑ 回返回", detail.contains("tonightBtn.nextFocusUpId = backBtn.id"))
        assertTrue("收藏 ↑ 回返回", detail.contains("favBtn.nextFocusUpId = backBtn.id"))
        assertTrue("今晚菜单 ↓ 进步骤栏", detail.contains("tonightBtn.nextFocusDownId = anchor.id"))
        assertTrue("收藏 ↓ 进步骤栏", detail.contains("favBtn.nextFocusDownId = anchor.id"))
        assertTrue("提示条绑定：TONIGHT / FAVORITE", detail.contains("bindHints(tonightBtn, DetailFocusArea.TONIGHT)") && detail.contains("bindHints(favBtn, DetailFocusArea.FAVORITE)"))
        assertFalse("无 SOURCE 提示绑定", detail.contains("DetailFocusArea.SOURCE"))
        assertFalse("无 TIP 提示绑定", detail.contains("DetailFocusArea.TIP"))
        assertEquals(
            "6 处 bindHints 调用（返回 / 今晚菜单 / 收藏 / 原料 / 右栏 / 步骤锚点）+ 1 处定义",
            7,
            Regex("bindHints\\(").findAll(detail).count(),
        )

        // 5) 数据层 / 文件保留：DetailSourceDialog.kt 仍在但无入口；attribution.json / recipes.json 未动
        assertTrue("DetailSourceDialog.kt 文件保留（仅无 UI 入口）",
            File(appMainDir(), "java/com/yexingyu/howtocook/tv/ui/DetailSourceDialog.kt").isFile)
        assertTrue("attribution.json 未动（仍存在）", File(appMainDir(), "assets/data/attribution.json").isFile)
        assertTrue("recipes.json 未动（仍存在）", File(appMainDir(), "assets/data/recipes.json").isFile)

        // 6) 前几轮改动保持：无小技巧行 / stepsAnchor / 视口 overlay 焦点环 / 左栏底 ↓ 停住
        assertTrue("stepsAnchor 仍在", detail.contains("stepsAnchor = right.stepsAnchor") && detail.contains("wireAnchorKeys(anchor)"))
        assertTrue("overlay 焦点环仍在", detail.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue("左栏底部 ↓ 停住仍在", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertFalse("仍无小技巧行", detail.contains("tipView"))
    }

    /**
     * vc28「宋韵食帖 A」字体分工（不用 Ma Shan Zheng 毛笔 `Fonts.brush`）：
     * - 宋体只做标题 / 序号 / 栏名 / 阶段小标题 / 引文：`Fonts.serifBold`（Hero 菜名、壹贰序号）、`Fonts.serifSemiBold`
     *   （栏头标题、阶段小标题）、`Fonts.tagline`（ZCOOL 引文）；
     * - 正文 / 步骤 / 原料名与用量保持清晰 sans（无 typeface 覆盖）；
     * - 印章 `seal_shi` / `seal_wei`、两栏等高、环、滚动条、焦点链全部保留。
     */
    @Test
    fun detailDomainUsesSerifTitlesAndSansBodyWithoutBrush() {
        val detail = mainKotlin("DetailActivity.kt")
        val sections = mainKotlin("ui/DetailSections.kt")

        // 0) 详情域无 Fonts.brush（毛笔已撤）
        val domainFiles = listOf(
            "DetailActivity.kt",
            "ui/DetailContent.kt",
            "ui/DetailSections.kt",
            "ui/DetailSourceDialog.kt",
            "ui/DetailTipPicker.kt",
            "ui/FocusableScrollView.kt",
            "ui/StepSpans.kt",
        )
        for (name in domainFiles) {
            val text = mainKotlin(name)
            assertFalse("$name 不得使用 Fonts.brush（毛笔已撤）", text.contains("Fonts.brush") || text.contains("brush("))
        }

        // 1) Hero 菜名：serifBold 52 设计 sp + 墨色 + 单行省略 maxWidth；印章结构保留
        assertEquals(52f, DetailActivity.TITLE_SP)
        val titleStart = detail.indexOf("private fun buildTitleRow(")
        val titleEnd = detail.indexOf("private fun decorativeImage(")
        assertTrue("应能定位 buildTitleRow", titleStart >= 0 && titleEnd > titleStart)
        val titleFn = detail.substring(titleStart, titleEnd)
        assertTrue("Hero 菜名用 Fonts.serifBold（Noto Serif SC 700）", titleFn.contains("typeface = Fonts.serifBold(this@DetailActivity)"))
        assertTrue("菜名墨色 ink + 单行省略 + maxWidth 不溢出",
            titleFn.contains("color(R.color.ink)") && titleFn.contains("maxLines = 1") &&
                titleFn.contains("ellipsize = TextUtils.TruncateAt.END") && titleFn.contains("maxWidth = dp(TITLE_MAX_WIDTH_DP)"))
        assertEquals(25f, DetailActivity.SEAL_SIZE_DP)
        assertTrue("印章间距 > 0", DetailActivity.SEAL_GAP_DP > 0f)

        // 2) 印章 seal_shi（25 设计 dp）经 decorativeImage：不可聚焦 / 不可点 / 无障碍忽略 / 不进焦点链
        val decoStart = detail.indexOf("private fun decorativeImage(")
        val decoEnd = detail.indexOf("private fun sceneIconRes(")
        val deco = detail.substring(decoStart, decoEnd)
        assertTrue("印章 seel_shi 仍用 decorativeImage", titleFn.contains("decorativeImage(R.drawable.seal_shi"))
        assertTrue("decorativeImage 不可聚焦 / 不可点", deco.contains("isFocusable = false") && deco.contains("isFocusableInTouchMode = false") && deco.contains("isClickable = false"))
        assertTrue("decorativeImage 无障碍忽略", deco.contains("importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO"))
        assertFalse("装饰图不生成焦点 id / 不挂按键 / 不请求焦点",
            deco.contains("generateViewId") || deco.contains("setOnKeyListener") || deco.contains("requestFocus"))
        // 焦点链里不含印章 / 分类水彩
        assertFalse("印章不进焦点链", detail.contains("seal.id") || detail.contains("seal.requestFocus") || detail.contains("scene.id"))

        // 3) 两栏栏头 / 阶段：serifBold（序号）+ serifSemiBold（标题 / 阶段）+ tagline（引文），正文 sans
        assertTrue("序号 serifBold（壹 / 贰）", sections.contains("typeface = Fonts.serifBold(context)"))
        assertTrue("栏头标题 serifSemiBold 18", sections.contains("typeface = Fonts.serifSemiBold(context)") && sections.contains("const val HEAD_SP = 18f"))
        assertTrue("阶段小标题 serifSemiBold 14", sections.contains("private const val STAGE_SP = 14f") && sections.contains("stageRow(context, headingText)"))
        assertTrue("引文 ZCOOL（Fonts.tagline）", sections.contains("typeface = Fonts.tagline(context)"))
        assertTrue("栏头行高安全值 ≥ 29 设计 dp", sections.contains("val HEAD_ROW_HEIGHT_DP = TextMetrics.safeSerifHeightDp(HEAD_SP)"))
        assertTrue("右栏标题「操作步骤」+ 辅助 stepsAux", sections.contains("columnHead(context, DetailContent.ORDINAL_TWO, \"操作步骤\"") && sections.contains("DetailContent.stepsAux(recipe)"))
        assertTrue("左栏标题「必备原料」+ 辅助 ingredientsAux", sections.contains("columnHead(context, DetailContent.ORDINAL_ONE, \"必备原料\"") && sections.contains("DetailContent.ingredientsAux(recipe)"))
        // 正文 / 步骤 / 原料用量保持 sans（无 Fonts / 无 typeface 覆盖）
        for ((name, block) in listOf(
            "rightColumn 步骤正文" to sections.substring(sections.indexOf("fun rightColumn("), sections.indexOf("private fun buildStepsAnchor(")),
            "ingredientRow 原料行" to sections.substring(sections.indexOf("private fun ingredientRow("), sections.indexOf("private fun quoteRow(")),
        )) {
            assertFalse("$name 不使用宋体 / 毛笔", block.contains("Fonts") || block.contains("typeface ="))
        }

        // 4) 回归：两栏等高 / overlay 焦点环 / 滚动条 / 锚点 / 左栏底停住 / 无小技巧行 / 无放大保持
        assertTrue("两栏等高保留（MATCH_PARENT 高 + isFillViewport=true）",
            detail.contains("isFillViewport = true") &&
                detail.contains("columns.addView(leftCard, LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT))") &&
                detail.contains("columns.addView(rightCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))"))
        assertTrue("stepsAnchor 仍在", detail.contains("stepsAnchor = right.stepsAnchor") && detail.contains("wireAnchorKeys(anchor)"))
        assertTrue("overlay 焦点环仍在", detail.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue("overlay 滚动条仍在", detail.contains("overlayScrollbarEnabled = true"))
        assertTrue("左栏底部 ↓ 停住仍在", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertFalse("仍无小技巧行", detail.contains("tipView") || detail.contains("wireTipKeys"))
        assertFalse("仍无焦点放大", detail.contains(".animate()") || detail.contains("scaleX("))
    }

    /**
     * vc26（#4 两栏等高）：`columns` 占满剩余高度（weight = 1），左右滚动容器都用 `MATCH_PARENT` 高 →
     * 「必备原料」与「操作步骤」两卡 top/bottom 完全对齐（同一 top / 同一 bottom）；短内容卡片由
     * `isFillViewport = true` 撑满到栏底，内容长时各自在栏内滚动；overlay 环 / 滚动条 / 锚点等保持。
     */
    @Test
    fun columnsAreEqualHeightAndScrollIndependently() {
        val detail = mainKotlin("DetailActivity.kt")

        // 1) 两栏容器行占满剩余高度：columns LayoutParams(MATCH_PARENT, 0, weight 1) + topMargin
        assertTrue("columns 占满剩余高度（weight = 1）",
            detail.contains("LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply") &&
                detail.contains("topMargin = dp(SECTION_GAP_DP)"))
        // 2) 左右滚动容器都 MATCH_PARENT 高 → 同一 top / 同一 bottom（不再 wrap_content 各随内容）
        assertTrue("左栏容器 width 固定 + 高 MATCH_PARENT",
            detail.contains("columns.addView(leftCard, LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT))"))
        assertTrue("右栏容器 weight 1 + 高 MATCH_PARENT",
            detail.contains("columns.addView(rightCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))"))
        assertTrue("栏间距竖线也撑满高（顶底对齐）",
            detail.contains("DetailSections.verticalDoubleRule(this)") &&
                detail.contains("leftMargin = dp(COLUMN_GAP_DP)") && detail.contains("rightMargin = dp(COLUMN_GAP_DP)"))
        assertFalse("两栏不再各自 wrap_content 高（会高低不齐）",
            detail.contains("columns.addView(leftCard, LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT))") ||
                detail.contains("columns.addView(rightCard, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))"))
        // 3) 卡片内层 root 在 ScrollView 里保持 MATCH_PARENT 宽 + WRAP_CONTENT 高，由 isFillViewport 撑满视口
        assertTrue("左栏滚动内容加入滚动容器", detail.contains("left.root,") && detail.contains("val left = DetailSections.leftColumn(this, recipe)"))
        assertTrue("右栏滚动内容加入滚动容器", detail.contains("right.root,") && detail.contains("val right = DetailSections.rightColumn(this, recipe)") && detail.contains("FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)"))
        assertTrue("isFillViewport = true（短内容卡片撑满到栏底、两卡等高）", detail.contains("isFillViewport = true"))
        assertFalse("不再 isFillViewport = false（那会让短卡缩高、两栏不等高）", detail.contains("isFillViewport = false"))
        // 4) 两栏各自内部滚动：同一 buildColumnScroll（FocusableScrollView + isFocused 才消费 ↑↓ + 边界交还 nextFocus）
        assertTrue("左右栏共用 buildColumnScroll", detail.contains("leftScroll = buildColumnScroll()") && detail.contains("rightScroll = buildColumnScroll()"))
        val scroll = mainKotlin("ui/FocusableScrollView.kt")
        assertTrue("滚动容器自身聚焦才消费方向键", scroll.contains("if (scrollKeysEnabled && isFocused())"))
        assertTrue("内容不足一屏隐藏滚动条（scrollbarThumb 返回 null）", scroll.contains("if (viewport <= 0 || content <= viewport) return null"))
        // 5) 滚动条 thumb 比例按各自 content/viewport：同一视口、不同内容长 → 比例各自算
        assertEquals("视口 400 / 内容 800 → thumb 高 200", 200f, FocusableScrollView.scrollbarThumb(400, 800, 0, 18)!!.height, 0.01f)
        assertEquals("视口 400 / 内容 1600 → thumb 高 100", 100f, FocusableScrollView.scrollbarThumb(400, 1600, 0, 18)!!.height, 0.01f)
        assertNull("短栏（内容 = 视口）→ 无滚动条", FocusableScrollView.scrollbarThumb(400, 400, 0, 18))
        assertNull("短栏（内容 < 视口，fillViewport 撑满前后）→ 无滚动条", FocusableScrollView.scrollbarThumb(400, 260, 0, 18))
        // 6) 回归：overlay 焦点环 / overlay 滚动条 / 步骤锚点 / 左栏底 ↓ 停住 / 无小技巧行 / 无放大保持
        assertTrue("overlay 焦点环仍在", detail.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue("overlay 滚动条仍开", detail.contains("overlayScrollbarEnabled = true"))
        assertTrue("stepsAnchor 锚点仍在", detail.contains("stepsAnchor = right.stepsAnchor") && detail.contains("wireAnchorKeys(anchor)"))
        assertTrue("左栏底部 ↓ 原地停住仍在", detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertFalse("无小技巧行 / 无 tip 入口", detail.contains("tipView") || detail.contains("wireTipKeys"))
        assertFalse("无焦点放大", detail.contains(".animate()") || detail.contains("scaleX("))
    }

    /**
     * vc28「宋韵食帖 A」纯数据 helper：
     * - 事实条 facts（无时长 → time = null 不写「时长未知」；难度星 / 热量）；
     * - 帖号 folioNumber 稳定 1..374 + folioText「食帖 · 第 N 帖」；
     * - 分类水彩小景 categoryScene（10 类映射 + 兜底）；
     * - 图注 caption left/right；原料计数 ingredientCount / ingredientsAux（必需 + 可额外合并 1 行）；
     * - 可选食材 optionalIngredientNames / isOptionalIngredient；引文 quoteText（优先第一条 NOTE）。
     */
    @Test
    fun songyunDetailHelpersFactsFolioSceneCaptionAndQuote() {
        // 事实条：有值→约 N 分钟 / 星 / 热量；无时长→time=null；无难度/热量→对应 null
        val full = DetailContent.facts(recipe(minutes = 40, difficulty = 4, calories = 570))
        assertEquals("约 40 分钟", full.time)
        assertEquals("★★★★", full.stars)
        assertEquals(570, full.calories)
        val bare = DetailContent.facts(recipe(minutes = null, difficulty = 0, calories = 0))
        assertNull(bare.time)
        assertNull(bare.stars)
        assertNull(bare.calories)
        for (r in realRepo().allRecipes()) {
            val f = DetailContent.facts(r)
            if (f.time != null) assertFalse("时间项不得出现「时长未知」：${r.name}", f.time!!.contains("时长未知"))
        }

        // 帖号：稳定 1..374，同菜一致；文案「食帖 · 第 N 帖」
        val coke = realRepo().allRecipes().first { it.name == "可乐鸡翅" }
        assertEquals(DetailContent.folioNumber(coke), DetailContent.folioNumber(coke))
        assertTrue(DetailContent.folioNumber(coke) in 1..374)
        assertEquals("食帖 · 第 ${DetailContent.folioNumber(coke)} 帖", DetailContent.folioText(coke))
        assertEquals("食帖 · 第", DetailContent.FOLIO_PREFIX)
        assertEquals("帖", DetailContent.FOLIO_SUFFIX)

        // 分类水彩小景映射：10 类 key 一一对应；中文兜底；未知回落荤菜
        assertEquals(CategoryScene.SHUICHAN, DetailContent.categoryScene(recipe(categoryName = "水产")))
        assertEquals(CategoryScene.HUNCAI, DetailContent.categoryScene(recipe(categoryName = "荤菜")))
        for ((key, scene) in listOf(
            "meat_dish" to CategoryScene.HUNCAI,
            "vegetable_dish" to CategoryScene.SUCAI,
            "aquatic" to CategoryScene.SHUICHAN,
            "breakfast" to CategoryScene.ZAOCAN,
            "staple" to CategoryScene.ZHUSHI,
            "semi-finished" to CategoryScene.BANJIAYOU,
            "soup" to CategoryScene.TANGZHOU,
            "drink" to CategoryScene.YINLIAO,
            "condiment" to CategoryScene.JIANGLIAO,
            "dessert" to CategoryScene.TIANPIN,
        )) {
            assertEquals(scene, DetailContent.categoryScene(recipe().copy(category = key, categoryName = "")))
        }
        val sceneKeys = CategoryScene.values().map { it.key }.toSet()
        assertEquals(
            setOf("huncai", "sucai", "tangzhou", "zaocan", "zhushi", "shuichan", "tianpin", "yinliao", "jiangliao", "banjiayou"),
            sceneKeys,
        )
        // 全量菜谱都能映射（无异常）
        for (r in realRepo().allRecipes()) {
            assertTrue(DetailContent.categoryScene(r) in CategoryScene.values())
        }

        // 图注：左「菜名 · 分类」；右「共 N 步 · 约 X 分钟」（无时长只写步数）
        assertEquals("红烧鱼 · 水产", DetailContent.photoCaptionLeft(recipe(name = "红烧鱼", categoryName = "水产")))
        val fish = realRepo().allRecipes().first { it.name == "红烧鱼" }
        assertEquals("共 13 步 · 约 40 分钟", DetailContent.photoCaptionRight(fish))
        assertEquals("共 2 步", DetailContent.photoCaptionRight(recipe(minutes = null).copy(
            steps = Steps(flat = listOf(StepItem(index = 0, text = "a"), StepItem(index = 1, text = "b"))),
        )))
        assertEquals("", DetailContent.photoCaptionRight(recipe(minutes = null)))

        // 原料：可选食材 + 「可额外」计数（必需 ITEM + 可额外合并 1 行）+ 引文取第一条 NOTE
        val optNames = DetailContent.optionalIngredientNames(fish)
        assertTrue("红烧鱼应有可选食材（蚝油/葱/香菜/小米椒/味精）", optNames.isNotEmpty())
        assertTrue(DetailContent.isOptionalIngredient("蚝油，5g 即可，和味精一个道理", optNames))
        assertTrue(DetailContent.isOptionalIngredient("香菜按照个人口味", optNames))
        assertFalse(DetailContent.isOptionalIngredient("盐 10g，如果辣椒辣度高，建议多一点", optNames))
        val count = DetailContent.ingredientCount(fish)
        assertTrue("红烧鱼原料计数为正", count > 0)
        assertEquals("共 $count 项", DetailContent.ingredientsAux(fish))
        assertTrue("红烧鱼步数辅助以「共 13 步」开头", DetailContent.stepsAux(fish).startsWith("共 13 步"))
        assertEquals(DetailContent.stepCountLine(fish), DetailContent.stepsAux(fish))
        val quote = DetailContent.quoteText(fish)
        assertNotNull("红烧鱼应有左栏引文（第一条说明性 NOTE）", quote)
        assertTrue("引文来自原料说明", quote!!.contains("花刀"))
        assertEquals("可额外", DetailContent.OPTIONAL_LABEL)
        assertEquals("附加内容", DetailContent.SECTION_NOTES)
    }

    /**
     * vc28b 主盒 P0 回归：标题行里的「弹簧」裸 View 必须显式给极小高度——
     * 裸 `View` 的 `onMeasure` 在 `AT_MOST` 下会把 `wrap_content` 高度取成整段可用高度（hundreds px），
     * 结果标题行被量成 ~900px，事实条 / 摘要 / 动作行 / 两栏全被顶出屏（vc28 主盒只显示封面 + 标题的根因）。
     * 同时校验宋体资产是真实 sfnt（OTTO/TTF）而不是 WOFF2（wOF2 在 Android Typeface.createFromAsset 解析失败会回退 sans）。
     */
    @Test
    fun titleRowSpacerIsTinyAndSerifFontsAreRealSfnt() {
        val detail = mainKotlin("DetailActivity.kt")
        assertTrue("标题行弹簧显式高度 dp(1f)（防 AT_MOST 下裸 View 占满可用高度）",
            detail.contains("row.addView(View(this), linearParams(width = 0, height = dp(1f)).apply { weight = 1f })"))
        assertFalse("不得再用默认 WRAP 高度的裸 View 弹簧",
            detail.contains("row.addView(View(this), linearParams(width = 0).apply { weight = 1f })"))
        // 帖头各段与两栏都在 buildContent 中无条件加入
        assertTrue("事实条已加入 heroRight", detail.contains("buildFactsRow(recipe)?.let { heroRight.addView(it, linearParams(top = 4f)) }"))
        assertTrue("摘要已加入 heroRight", detail.contains("heroRight.addView(summary, linearParams(top = 5f))"))
        assertTrue("动作行已加入 heroRight", detail.contains("heroRight.addView(actions, linearParams(top = 6f))"))
        assertTrue("heroRow 与 columns 都加入 content", detail.contains("content.addView(heroRow, linearParams())") && detail.contains("content.addView(\n            columns,"))
        // 宋体资产必须是真实 sfnt，而不是 WOFF2
        for (name in listOf("NotoSerifSC-Bold.otf", "NotoSerifSC-SemiBold.otf")) {
            val f = File(appMainDir(), "assets/fonts/$name")
            assertTrue("字体 $name 应存在", f.isFile)
            val head = f.inputStream().use { input ->
                val b = ByteArray(4)
                val n = input.read(b)
                if (n == 4) String(b, 0, 4, Charsets.ISO_8859_1) else ""
            }
            assertFalse("字体 $name 不能是 WOFF2（wOF2）：Android createFromAsset 不支持 WOFF2", head.startsWith("wOF2"))
            assertTrue("字体 $name 应为真实 OTF/TTF 文件头（实际 ${head.map { it.code }}）", head == "OTTO" || head == "\u0000\u0001\u0000\u0000")
        }
    }

    /**
     * vc29 底部安全区（主盒 evidence audit-1223\vc28\detail-01.png：步骤栏最后一条被裁半行、紧贴底部提示条）：
     * - 两栏滚动内容底部统一 [DetailSections.COLUMN_BOTTOM_SAFE_DP] = 16 设计 dp（≥12–16）：滚到底时最后一条步骤
     *   完整显示在视口裁切线之上；左栏（原料）用同一常量，不额外加大空白（等高撑满的空白仍由 isFillViewport 提供）；
     * - 详情 content 底边在共用 `CONTENT_BOTTOM_MARGIN_DP`(38) 上再加 `DETAIL_BOTTOM_INSET_DP`(8) → 视口底距
     *   提示条顶 18 设计 dp（`HINT_BAR_HEIGHT_DP`=28），不再紧贴提示条；视口 clip 仍按 height 裁剪（FocusableScrollView 不变）；
     * - 长步骤（红烧鱼 13 步）/ 短步骤 / 少原料 / 多原料四类数据都存在，且两栏共用同一 columnRoot → padding 与内容长短无关；
     *   `TvActivity.CONTENT_BOTTOM_MARGIN_DP` 全局常量不动（其它 6 页不受影响）。
     */
    @Test
    fun columnsHaveBottomSafeAreaAndViewportInset() {
        val sections = mainKotlin("ui/DetailSections.kt")
        val detail = mainKotlin("DetailActivity.kt")
        val scroll = mainKotlin("ui/FocusableScrollView.kt")

        // 1) 两栏底部安全留白常量（vc29 补充 QA-VC28-02：≥ 一整行高度差值，取 32 设计 dp）与 columnRoot 统一 padding
        assertEquals(32f, DetailSections.COLUMN_BOTTOM_SAFE_DP)
        assertTrue("底部安全留白应 ≥ 一行（单行步骤行高 ≈ 29 设计 dp），实际 ${DetailSections.COLUMN_BOTTOM_SAFE_DP}",
            DetailSections.COLUMN_BOTTOM_SAFE_DP >= 29f)
        assertTrue("底部安全留白不应夸张（≤ 48 设计 dp）", DetailSections.COLUMN_BOTTOM_SAFE_DP <= 48f)
        assertTrue("columnRoot 底部用 COLUMN_BOTTOM_SAFE_DP 统一留白 + vc32 左右内边距 COLUMN_PAD_H",
            sections.contains("setDesignPadding(COLUMN_PAD_H, 0f, COLUMN_PAD_H, COLUMN_BOTTOM_SAFE_DP)"))
        val leftStart = sections.indexOf("fun leftColumn(")
        val rightStart = sections.indexOf("fun rightColumn(")
        assertTrue("左右栏都用 columnRoot（同一底部 padding，左栏不额外加大空白）",
            leftStart >= 0 && rightStart > leftStart &&
                sections.substring(leftStart, rightStart).contains("val col = columnRoot(context)") &&
                sections.substring(rightStart).contains("val col = columnRoot(context)"))
        // 最后一条步骤后不再追加分隔线（最后一行 + 底部 16dp 留白一起构成安全区）
        assertTrue("最后一步后不加分隔线", sections.contains("if (flatIndex < flat.size - 1)"))

        // 2) 视口底与提示条之间的额外 inset（详情节）：38 + 8 = 46 dp 距屏底，提示条 28 dp → 18 dp 间隙
        assertEquals(8f, DetailActivity.DETAIL_BOTTOM_INSET_DP)
        assertTrue("额外 inset 应为 6–12 设计 dp", DetailActivity.DETAIL_BOTTOM_INSET_DP in 6f..12f)
        assertTrue("content 底边 = 共用 CONTENT_BOTTOM_MARGIN_DP + DETAIL_BOTTOM_INSET_DP（仍使用共用常量）",
            detail.contains("bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP + DETAIL_BOTTOM_INSET_DP") &&
                detail.contains("TvActivity.CONTENT_BOTTOM_MARGIN_DP"))
        val viewportGapDp = TvActivity.CONTENT_BOTTOM_MARGIN_DP + DetailActivity.DETAIL_BOTTOM_INSET_DP - TvActivity.HINT_BAR_HEIGHT_DP
        assertTrue("视口底距提示条顶 ≥ 12 设计 dp（实际 $viewportGapDp）", viewportGapDp >= 12f)
        assertTrue("滚到底最后一步距提示条 ≥ 40 设计 dp（视口间隙 + 内容底部整行留白 = ${viewportGapDp + DetailSections.COLUMN_BOTTOM_SAFE_DP}）",
            viewportGapDp + DetailSections.COLUMN_BOTTOM_SAFE_DP >= 40f)
        // 2b) QA-VC28-02 + vc32 G-06：中段行被视口裁切时用底部纸底渐隐柔化（10 → 16 设计 dp）；其它页面默认关闭
        assertEquals(16f, DetailActivity.VERTICAL_BOTTOM_FADE_DP)
        assertTrue("视口底部渐隐 14–18 设计 dp", DetailActivity.VERTICAL_BOTTOM_FADE_DP in 14f..18f)
        assertTrue("两栏滚动容器开启视口底部渐隐（纸底 bg_0）",
            detail.contains("viewportFadeHeightDp = VERTICAL_BOTTOM_FADE_DP") && detail.contains("viewportFadeColor = color(R.color.bg_0)"))
        assertTrue("FocusableScrollView 提供视口底部渐隐 overlay（LinearGradient，滚动重绘不重复分配）",
            scroll.contains("var viewportFadeHeightDp: Float = 0f") && scroll.contains("var viewportFadeColor: Int = 0") &&
                scroll.contains("LinearGradient(") && scroll.contains("drawBottomFade(canvas, fadePx)"))
        assertTrue("渐隐在视口坐标 overlay 中绘制（不受 scrollY 影响）", scroll.contains("if (fadePx > 0f) drawBottomFade(canvas, fadePx)"))
        // vc32 G-06：视口顶部 8 设计 dp 纸底渐隐（固定栏头下方裁切柔化）
        assertEquals(8f, DetailActivity.VERTICAL_TOP_FADE_DP)
        assertTrue("视口顶部渐隐 6–10 设计 dp", DetailActivity.VERTICAL_TOP_FADE_DP in 6f..10f)
        assertTrue("两栏滚动容器开启视口顶部渐隐（同纸底机制）",
            detail.contains("viewportTopFadeHeightDp = VERTICAL_TOP_FADE_DP"))
        assertTrue("FocusableScrollView 提供视口顶部渐隐（LinearGradient + drawTopFade）",
            scroll.contains("var viewportTopFadeHeightDp: Float = 0f") &&
                scroll.contains("private fun drawTopFade(canvas: Canvas, fadePx: Float)") &&
                scroll.contains("if (topFadePx > 0f) drawTopFade(canvas, topFadePx)"))
        // 2c) QA-VC28-03：短原料菜左栏底部用 weight 弹簧 + 尾注收尾（与右栏最后一步同一 32dp 基线）
        assertTrue("左栏末尾 weight 弹簧（裸 View 显式 height=0，防 AT_MOST 量满）",
            sections.contains("LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)"))
        assertTrue("左栏底部尾注走 DetailContent.ingredientsTail + tailRow",
            sections.contains("tailRow(context, DetailContent.ingredientsTail(recipe))"))
        assertTrue("尾注含 1px rule_weak 细线 + 尾注文案",
            sections.contains("setBackgroundColor(context.color(R.color.rule_weak))") && sections.contains("TvRadii.hairlinePx(), 1f"))
        // 共用常量不动（其它页不受影响）
        assertEquals(38f, TvActivity.CONTENT_BOTTOM_MARGIN_DP)
        assertEquals(28f, TvActivity.HINT_BAR_HEIGHT_DP)

        // 3) 视口 clip / 滚动条逻辑保持：按 height 裁剪、不额外减 padding；等高 fillViewport 不变
        assertTrue("FocusableScrollView 视口裁剪仍按 height（padding 0）", scroll.contains("sy + height"))
        assertTrue("两栏统一 buildColumnScroll（等高 + fillViewport）",
            detail.contains("leftScroll = buildColumnScroll()") && detail.contains("rightScroll = buildColumnScroll()") &&
                detail.contains("isFillViewport = true"))

        // 4) 长步骤 / 短步骤 / 少原料 / 多原料四类都存在于 374 道离线数据（同一 columnRoot padding 适配所有长度）
        val all = realRepo().allRecipes()
        val fish = all.first { it.name == "红烧鱼" }
        assertEquals("红烧鱼 13 步（长步骤）", 13, fish.steps.flat.size)
        assertTrue("应有长步骤菜谱（≥10 步）", all.any { it.steps.flat.size >= 10 })
        assertTrue("应有短步骤菜谱（≤3 步）", all.any { it.steps.flat.size in 1..3 })
        assertTrue("应有多原料菜谱（≥10 项）", all.any { DetailContent.ingredientCount(it) >= 10 })
        assertTrue("应有少原料菜谱（≤3 项）", all.any { DetailContent.ingredientCount(it) in 1..3 })
        // 尾注文案（QA-VC28-03）：短料 / 长料都带「共 N 项 · 按人数换算」，N 与栏头计数一致
        assertEquals("共 ${DetailContent.ingredientCount(fish)} 项 · 按人数换算", DetailContent.ingredientsTail(fish))
        assertEquals(DetailContent.ingredientsAux(fish).removePrefix("共 ").removeSuffix(" 项") + " 项 · 按人数换算",
            DetailContent.ingredientsTail(fish).removePrefix("共 "))
    }

    /**
     * vc29 详情冷启动 / 首屏配合 WA 提速：主线程不做重活——
     * - `repo.preload()` / `recipeById` 与字体解析（宋体 600/700 + ZCOOL 首次 createFromAsset）全在 `Dispatchers.IO` 预热；
     * - 封面走 Glide 异步（[RecipeCoverView.bind] 不直接 decode）；
     * - buildContent 内不做文件 IO（无 `File(` / `readText` / `repo.preload`）；
     * - 当前步高亮用 `post` 延后到首帧后。
     */
    @Test
    fun coldStartPreloadsFontsAndRecipeOffMainThread() {
        val detail = mainKotlin("DetailActivity.kt")
        val ioStart = detail.indexOf("withContext(Dispatchers.IO)")
        val ioEnd = detail.indexOf("result.fold(", ioStart)
        assertTrue("应能定位 IO 预载块", ioStart >= 0 && ioEnd > ioStart)
        val ioBlock = detail.substring(ioStart, ioEnd)
        assertTrue("IO 块预载菜谱目录", ioBlock.contains("repo.preload()") && ioBlock.contains("repo.recipeById("))
        assertTrue("IO 块预热三种字体（宋体 700 / 600 / ZCOOL）",
            ioBlock.contains("Fonts.serifBold(app)") && ioBlock.contains("Fonts.serifSemiBold(app)") && ioBlock.contains("Fonts.tagline(app)"))
        val buildStart = detail.indexOf("private fun buildContent(recipe: Recipe)")
        val buildEnd = detail.indexOf("private fun bindColumnFocus(", buildStart)
        assertTrue("应能定位 buildContent", buildStart >= 0 && buildEnd > buildStart)
        val buildBlock = detail.substring(buildStart, buildEnd)
        assertFalse("buildContent 不做文件 / 仓库 IO", buildBlock.contains("File(") || buildBlock.contains("readText") || buildBlock.contains("repo.preload"))
        assertTrue("封面走 Glide 异步绑定（RecipeCoverView.bind）", detail.contains("cover.bind(recipe, paletteMap, full = true)"))
        assertTrue("当前步高亮延后到首帧后（post）", detail.contains("rightScroll.post { updateActiveStep(rightScroll.scrollY) }"))
    }

    /**
     * vc30（QA-VC28-11）：详情 Hero 菜名自适应缩号 —— 374 道全部在可用宽 430 设计 dp 内单行完整显示（不省略）；
     * 基准 52 设计 sp、逐 0.5 缩、下限 34 设计 sp，只有缩到下限仍放不下（约 >12 字）才交给 END 兜底。
     */
    @Test
    fun heroTitleAutoShrinksSoAll374NamesFitWithoutEllipsis() {
        val all = realRepo().allRecipes()
        assertEquals("全量菜谱应为 374 道", 374, all.size)
        assertEquals(52f, DetailContent.TITLE_BASE_SP)
        assertEquals(34f, DetailContent.TITLE_MIN_SP)
        assertEquals(430f, DetailContent.TITLE_MAX_WIDTH_DP)
        assertEquals(430f, DetailActivity.TITLE_MAX_WIDTH_DP)
        assertEquals(52f, DetailActivity.TITLE_SP)
        assertEquals(0.06f, DetailContent.TITLE_LETTER_SPACING, 0.0001f)
        assertTrue("缩号步长 0.5–1 设计 sp", DetailContent.TITLE_SHRINK_STEP_SP in 0.5f..1f)

        // 短名 / 空名保持基准 52 设计 sp
        assertEquals(52f, DetailContent.titleSpFor("红烧鱼", DetailContent.TITLE_MAX_WIDTH_DP), 0.001f)
        assertEquals(52f, DetailContent.titleSpFor("", DetailContent.TITLE_MAX_WIDTH_DP), 0.001f)

        var shrunk = 0
        for (r in all) {
            val sp = DetailContent.titleSpFor(r.name, DetailContent.TITLE_MAX_WIDTH_DP)
            assertTrue(
                "${r.name} 字号应在 34–52 设计 sp：$sp",
                sp >= DetailContent.TITLE_MIN_SP && sp <= DetailContent.TITLE_BASE_SP,
            )
            val steps = (DetailContent.TITLE_BASE_SP - sp) / DetailContent.TITLE_SHRINK_STEP_SP
            assertEquals("${r.name} 应按 0.5 设计 sp 逐级缩：$sp", 0f, steps - Math.round(steps).toFloat(), 0.0001f)
            val width = DetailContent.titleWidthDp(r.name, sp)
            assertTrue(
                "${r.name} @${sp}sp 宽 $width 应 ≤ 可用宽 ${DetailContent.TITLE_MAX_WIDTH_DP}（不省略）",
                width <= DetailContent.TITLE_MAX_WIDTH_DP + 0.001f,
            )
            if (sp < DetailContent.TITLE_BASE_SP) shrunk++
        }
        assertEquals("8 字以上中文长名共 13 道（QA-VC28-11）触发缩号", 13, shrunk)

        // 13 道长名（纯中文 ≥8 字）：按宽度缩号，10 字 40 / 9 字 44.5 / 8 字 50 设计 sp
        val longNames = all.map { it.name }.filter { name -> name.count { it.code >= 0x2E80 } >= 8 }
        assertEquals("应检出 13 道 8 字以上中文长名", 13, longNames.size)
        for (name in longNames) {
            val sp = DetailContent.titleSpFor(name, DetailContent.TITLE_MAX_WIDTH_DP)
            assertTrue("$name 应缩到 34–50 设计 sp：$sp", sp in 34f..50f)
            assertTrue(
                "$name 缩号后宽应 ≤ 430：${DetailContent.titleWidthDp(name, sp)}",
                DetailContent.titleWidthDp(name, sp) <= DetailContent.TITLE_MAX_WIDTH_DP + 0.001f,
            )
        }
        // 代表例断言具体 sp
        assertEquals("10 字：烤箱版巴斯克芝士蛋糕 → 40 设计 sp", 40f, DetailContent.titleSpFor("烤箱版巴斯克芝士蛋糕", 430f), 0.001f)
        assertEquals("9 字：澳门湿版免治牛肉饭 → 44.5 设计 sp", 44.5f, DetailContent.titleSpFor("澳门湿版免治牛肉饭", 430f), 0.001f)
        assertEquals("8 字：金针菇日本豆腐煲 → 50 设计 sp", 50f, DetailContent.titleSpFor("金针菇日本豆腐煲", 430f), 0.001f)
        // 拉丁 + 汉字混合（Mojito莫吉托，6 拉丁 + 3 汉字）宽 358.8 ≤ 430 → 保持 52
        assertEquals(52f, DetailContent.titleSpFor("Mojito莫吉托", 430f), 0.001f)

        // 下限 34：缩到下限仍放不下（约 >12 字中文）→ 返回 34，由 TextView END 兜底
        val thirteen = "一二三四五六七八九十一二三"
        assertEquals(34f, DetailContent.titleSpFor(thirteen, 430f), 0.001f)
        assertTrue("13 字 @34sp 宽应超 430（交给 END）", DetailContent.titleWidthDp(thirteen, 34f) > 430f)
        // 11 字仍能在下限以上放下（不触发省略）
        val eleven = "一二三四五六七八九十一"
        val elevenSp = DetailContent.titleSpFor(eleven, 430f)
        assertTrue("11 字仍应缩到 34 以上：$elevenSp", elevenSp > 34f && elevenSp < 52f)
        assertTrue("11 字缩号后宽应 ≤ 430", DetailContent.titleWidthDp(eleven, elevenSp) <= 430f)
    }

    /**
     * vc30（QA-VC28-11）源码护栏：buildTitleRow 走 DetailContent.titleSpFor 自适应缩号（缩号结果 designTextSize
     * 应用到菜名 TextView），保留 titleRow 结构（nameGroup + 弹簧显式 height = dp(1f)）、25dp 印章（非焦点）、
     * 52dp 分类小景、宋体 serifBold、字距 0.06、END 兜底。
     */
    @Test
    fun detailTitleRowUsesAdaptiveTitleSpAndKeepsSealSceneAndTinySpacer() {
        val detail = mainKotlin("DetailActivity.kt")
        val titleStart = detail.indexOf("private fun buildTitleRow(")
        val titleEnd = detail.indexOf("private fun decorativeImage(")
        assertTrue("应能定位 buildTitleRow", titleStart >= 0 && titleEnd > titleStart)
        val titleFn = detail.substring(titleStart, titleEnd)
        assertTrue(
            "菜名自适应缩号走 DetailContent.titleSpFor(recipe.name, TITLE_MAX_WIDTH_DP)",
            titleFn.contains("val titleSp = DetailContent.titleSpFor(recipe.name, TITLE_MAX_WIDTH_DP)"),
        )
        assertTrue("缩号结果应用到菜名 TextView（designTextSize(titleSp)）", titleFn.contains("designTextSize(titleSp)"))
        assertTrue(
            "不再固定 52 设计 sp（TITLE_SP 只作初始值，随后 designTextSize 覆盖）",
            titleFn.indexOf("designTextSize(titleSp)") > titleFn.indexOf("textView(recipe.name, TITLE_SP"),
        )
        assertTrue(
            "保留宋体 serifBold + 墨色 ink + bold",
            titleFn.contains("typeface = Fonts.serifBold(this@DetailActivity)") &&
                titleFn.contains("textView(recipe.name, TITLE_SP, color(R.color.ink), bold = true)"),
        )
        assertTrue(
            "字距走常量 0.06",
            titleFn.contains("letterSpacing = DetailContent.TITLE_LETTER_SPACING") &&
                DetailContent.TITLE_LETTER_SPACING == 0.06f,
        )
        assertTrue(
            "单行 + END 兜底 + maxWidth 430 不溢出",
            titleFn.contains("maxLines = 1") && titleFn.contains("ellipsize = TextUtils.TruncateAt.END") &&
                titleFn.contains("maxWidth = dp(TITLE_MAX_WIDTH_DP)"),
        )
        assertTrue(
            "印章 25 设计 dp + 间距 10 + 分类小景 52 设计 dp 不变",
            titleFn.contains("decorativeImage(R.drawable.seal_shi") &&
                titleFn.contains("decorativeImage(sceneIconRes(DetailContent.categoryScene(recipe)), null)") &&
                DetailActivity.SEAL_SIZE_DP == 25f && DetailActivity.SEAL_GAP_DP == 10f && DetailActivity.CHAPTER_ICON_DP == 52f,
        )
        assertTrue(
            "titleRow 结构保持：nameGroup + 弹簧（显式 height = dp(1f)，防 AT_MOST 撑高回归）",
            titleFn.contains("row.addView(nameGroup") &&
                titleFn.contains("row.addView(View(this), linearParams(width = 0, height = dp(1f)).apply { weight = 1f })"),
        )
        // 可用宽不被印章 / 小景挤掉：菜名 430 + 间距 10 + 印章 25 + 小景 52 = 517 ≤ 标题列宽 544
        val contentWidthDp = UiScale.DESIGN_WIDTH_DP - TvActivity.SAFE_SIDE_DP * 2f
        val heroRightWidthDp = contentWidthDp -
            (DetailActivity.COVER_WIDTH_DP + DetailActivity.PHOTO_FRAME_PAD_DP * 2f) - DetailActivity.HERO_GAP_DP
        assertEquals("详情标题列宽 544 设计 dp", 544f, heroRightWidthDp, 0.01f)
        val titleRowWidthDp = DetailContent.TITLE_MAX_WIDTH_DP + DetailActivity.SEAL_GAP_DP +
            DetailActivity.SEAL_SIZE_DP + DetailActivity.CHAPTER_ICON_DP
        assertTrue(
            "标题行（菜名+印章+小景=$titleRowWidthDp）≤ 标题列宽 $heroRightWidthDp，印章 / 小景不被挤掉",
            titleRowWidthDp <= heroRightWidthDp,
        )
        // 装饰图仍不可聚焦（非焦点）
        val decoStart = detail.indexOf("private fun decorativeImage(")
        val decoEnd = detail.indexOf("private fun sceneIconRes(")
        val deco = detail.substring(decoStart, decoEnd)
        assertTrue(
            "印章 / 分类小景不可聚焦、不进焦点链",
            deco.contains("isFocusable = false") && deco.contains("isFocusableInTouchMode = false") &&
                !deco.contains("generateViewId") && !deco.contains("requestFocus"),
        )
        // 其它页的盒模型常量未受影响
        assertEquals(52f, DetailActivity.TITLE_SP)
        assertEquals(430f, DetailActivity.TITLE_MAX_WIDTH_DP)
    }

    /**
     * vc32 G-01：当前步高亮极淡（8% 朱砂，底色 alpha ≤0x20，不再用浓砖红 cinnabar_soft），
     * 保留左侧朱砂 2–3dp 竖条；且只有步骤栏获焦才启用高亮（首屏默认焦点在「加入今晚菜单」不罩步骤 1）。
     */
    @Test
    fun currentStepHighlightIsVeryLightAndOnlyWhenStepsColumnFocused() {
        val sections = mainKotlin("ui/DetailSections.kt")
        val detail = mainKotlin("DetailActivity.kt")
        assertTrue("当前步高亮走 cinnabar_wash 极淡底",
            sections.contains("fillColor = context.color(R.color.cinnabar_wash)"))
        assertFalse("当前步高亮不再用 cinnabar_soft 浓砖红",
            sections.contains("fillColor = context.color(R.color.cinnabar_soft)"))
        assertTrue("保留左侧朱砂竖条 2–3 设计 dp",
            DetailSections.STEP_BAR_WIDTH_DP in 2f..3f &&
                sections.contains("barColor = context.color(R.color.cinnabar)"))

        val colorMap = Regex("<color name=\"([^\"]+)\">#([0-9A-Fa-f]{6,8})</color>")
            .findAll(resFile("values/colors.xml"))
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
        val wash = colorMap["cinnabar_wash"] ?: error("colors.xml 缺少 cinnabar_wash")
        val alpha = wash.take(2).toInt(16)
        assertTrue("高亮底 alpha ≤ 0x20（6–8% 朱砂，实际 0x${wash.take(2)}）", alpha <= 0x20)
        assertTrue("高亮底 alpha ≥ 0x0C（仍可见，实际 0x${wash.take(2)}）", alpha >= 0x0C)
        assertEquals("高亮底 RGB 仍为朱砂 #B0422A", "B0422A", wash.takeLast(6))

        // 未聚焦步骤栏 → 不启用高亮（-1）；获焦后才按最靠顶步骤高亮
        val tops = listOf(40, 140, 320)
        assertEquals(-1, DetailContent.highlightedStepIndex(tops, 0, stepsFocused = false))
        assertEquals(-1, DetailContent.highlightedStepIndex(tops, 200, stepsFocused = false))
        assertEquals(-1, DetailContent.highlightedStepIndex(emptyList(), 0, stepsFocused = true))
        assertEquals(0, DetailContent.highlightedStepIndex(tops, 0, stepsFocused = true))
        assertEquals(1, DetailContent.highlightedStepIndex(tops, 140, stepsFocused = true))
        assertEquals(2, DetailContent.highlightedStepIndex(tops, 999, stepsFocused = true))

        // 源码护栏：初始 stepsFocused = false；焦点进入 / 离开步骤栏切换高亮；滚动监听仍更新
        assertTrue("初始未聚焦步骤栏", detail.contains("private var stepsFocused: Boolean = false"))
        assertTrue("高亮索引走 highlightedStepIndex(stepsFocused)",
            detail.contains("DetailContent.highlightedStepIndex(rows.map { it.row.top }, scrollY, stepsFocused)"))
        assertTrue("步骤栏焦点态绑定 rightScroll / stepsAnchor",
            detail.contains("bindStepsFocusState(rightScroll)") &&
                detail.contains("stepsAnchor?.let { bindStepsFocusState(it) }"))
        assertTrue("滚动监听仍更新当前步",
            detail.contains("rightScroll.setOnScrollChangeListener") &&
                detail.contains("rightScroll.post { updateActiveStep(rightScroll.scrollY) }"))
    }

    /**
     * vc32 G-06：两栏栏头固定在各自 ScrollView 之外的顶部（只滚内容）；栏内左右 padding ≥8 设计 dp；
     * 视口顶部渐隐 8 设计 dp、底部渐隐 10 → 16 设计 dp；等高、各自滚动、橙环、滚动条、stepsAnchor、
     * 左栏底停住、焦点链全部保持。
     */
    @Test
    fun fixedColumnHeadersOutsideScrollWithInnerPaddingAndFades() {
        val sections = mainKotlin("ui/DetailSections.kt")
        val detail = mainKotlin("DetailActivity.kt")
        val scroll = mainKotlin("ui/FocusableScrollView.kt")

        // 1) 栏内左右 padding ≥8 设计 dp（焦点橙环不贴正文；只缩内容、不改栏宽）
        assertEquals(8f, DetailSections.COLUMN_PAD_H)
        assertTrue("栏内左右 padding ≥8 设计 dp", DetailSections.COLUMN_PAD_H >= 8f)
        assertEquals(32f, DetailSections.COLUMN_BOTTOM_SAFE_DP)
        assertTrue("栏头容器同样左右内缩 ≥8",
            sections.contains("setDesignPadding(COLUMN_PAD_H, COLUMN_PAD_V, COLUMN_PAD_H, 0f)"))
        assertTrue("左栏整体宽度仍 264 设计 dp（宽度不算错）", DetailActivity.LEFT_COLUMN_WIDTH_DP == 264f)

        // 2) 栏头（壹 / 贰 + 细双线）在 ScrollView 之外的固定顶部
        assertTrue("左栏返回 root / header / headerHeightPx",
            sections.contains("data class DetailIngredientsColumn(") &&
                sections.contains("return DetailIngredientsColumn(root = col, header = header, headerHeightPx = leftHeaderHeightPx())"))
        assertTrue("右栏携带 header / headerHeightPx",
            sections.contains("data class DetailRightColumn(") && sections.contains("headerHeightPx = rightHeaderHeightPx()"))
        assertTrue("固定栏头构建 fixedHeader",
            sections.contains("private fun fixedHeader(") &&
                sections.contains("leftHeaderHeightPx()") && sections.contains("rightHeaderHeightPx()"))
        assertTrue("DetailActivity 左右栏卡 = 非滚动外壳，栏头叠在 ScrollView 外顶部",
            detail.contains("leftCard = buildColumnShell()") && detail.contains("rightCard = buildColumnShell()") &&
                Regex("leftCard\\.addView\\(\\s*left\\.header,").containsMatchIn(detail) &&
                Regex("rightCard\\.addView\\(\\s*right\\.header,").containsMatchIn(detail))
        assertTrue("滚动内容从栏头下方开始（scroll paddingTop = headerHeightPx）",
            detail.contains("leftScroll.setPadding(0, left.headerHeightPx, 0, 0)") &&
                detail.contains("rightScroll.setPadding(0, right.headerHeightPx, 0, 0)"))
        assertTrue("栏头固定在 ScrollView 外顶部（Gravity.TOP + headerHeightPx）",
            Regex("FrameLayout\\.LayoutParams\\(ViewGroup\\.LayoutParams\\.MATCH_PARENT, left\\.headerHeightPx, Gravity\\.TOP\\)").containsMatchIn(detail) &&
                Regex("FrameLayout\\.LayoutParams\\(ViewGroup\\.LayoutParams\\.MATCH_PARENT, right\\.headerHeightPx, Gravity\\.TOP\\)").containsMatchIn(detail))
        assertTrue("栏头内容不在滚动内容 root 里（columnRoot 只放内容：无 columnHead / horizontalDoubleRule）",
            !sections.substring(sections.indexOf("fun leftColumn("), sections.indexOf("fun rightColumn("))
                .substringAfter("val col = columnRoot(context)").contains("columnHead(") &&
                !sections.substring(sections.indexOf("fun rightColumn("), sections.indexOf("private fun buildStepsAnchor("))
                    .substringAfter("val col = columnRoot(context)").contains("columnHead("))

        // 3) 视口顶部渐隐 6–10 设计 dp（纸底，同底部机制；从 paddingTop=栏头下方开始）
        assertEquals(8f, DetailActivity.VERTICAL_TOP_FADE_DP)
        assertTrue(DetailActivity.VERTICAL_TOP_FADE_DP in 6f..10f)
        assertTrue(detail.contains("viewportTopFadeHeightDp = VERTICAL_TOP_FADE_DP"))
        assertTrue(scroll.contains("var viewportTopFadeHeightDp: Float = 0f") && scroll.contains("drawTopFade(canvas, topFadePx)"))
        val topFadeStart = scroll.indexOf("private fun drawTopFade(")
        val topFadeEnd = scroll.indexOf("private fun drawOverlayScrollbar(")
        assertTrue("应有 drawTopFade", topFadeStart >= 0 && topFadeEnd > topFadeStart)
        assertTrue("顶部渐隐起点 = paddingTop（不盖固定栏头）",
            scroll.substring(topFadeStart, topFadeEnd).contains("val top = paddingTop"))

        // 4) 底部渐隐 10 → 16 设计 dp
        assertEquals(16f, DetailActivity.VERTICAL_BOTTOM_FADE_DP)
        assertTrue(DetailActivity.VERTICAL_BOTTOM_FADE_DP in 14f..18f)

        // 5) 保持：等高、各自滚动、橙环、滚动条、stepsAnchor、左栏底停住、焦点链
        assertTrue(detail.contains("isFillViewport = true"))
        assertTrue(detail.contains("leftScroll = buildColumnScroll()") && detail.contains("rightScroll = buildColumnScroll()"))
        assertTrue(detail.contains("scroll.overlayFocusRing = if (hasFocus) ring else null"))
        assertTrue(detail.contains("overlayScrollbarEnabled = true"))
        assertTrue(detail.contains("stepsAnchor = right.stepsAnchor") && detail.contains("wireAnchorKeys(anchor)"))
        assertTrue(detail.contains("leftScroll.nextFocusDownId = leftScroll.id"))
        assertTrue(detail.contains("tonightBtn.nextFocusDownId = anchor.id") && detail.contains("anchor.nextFocusLeftId = leftScroll.id"))
    }

    /**
     * vc32 G-12：引文过滤（冒号结尾 / <8 字 / 参考资料·参考·来源·链接·关键参数）且不与右栏附加内容重复；
     * 附加内容清洗参考资料整行与装饰 emoji；374 道逐条断言，引文为空时不显示引文块（布局保留）。
     */
    @Test
    fun quoteFiltersBadLinesAndRightNotesDropReferenceAndEmoji() {
        val all = realRepo().allRecipes()
        assertEquals(374, all.size)
        var withQuote = 0
        for (r in all) {
            val q = DetailContent.quoteText(r)
            if (q == null) continue
            withQuote++
            assertTrue("${r.name} 引文应 ≤2 行：$q", q.lines().size <= 2)
            assertTrue("${r.name} 引文应 ≥8 字：$q", q.length >= DetailContent.QUOTE_MIN_CHARS)
            assertFalse("${r.name} 引文不得以冒号结尾：$q", q.endsWith("：") || q.endsWith(":"))
            for (kw in listOf("参考资料", "参考", "来源", "链接", "关键参数")) {
                assertFalse("${r.name} 引文不应含 $kw：$q", q.contains(kw))
            }
            assertFalse("${r.name} 引文不应含装饰 emoji：$q", DetailContent.containsDecorativeEmoji(q))
            val rightNotes = DetailContent.noteItems(r)
            assertFalse("${r.name} 已选引文不应重复出现在右栏附加内容：$q", rightNotes.contains(q))
            for (n in rightNotes) {
                assertFalse("${r.name} 右栏附加内容不应含参考资料：$n", n.contains("参考资料"))
                assertFalse("${r.name} 右栏附加内容不应含装饰 emoji：$n", DetailContent.containsDecorativeEmoji(n))
            }
        }
        assertTrue("应有引文（实际 $withQuote）", withQuote > 0)

        // 完美水煮蛋：跳过「关键参数：」（冒号结尾 / 短行）
        val egg = all.first { it.name == "完美水煮蛋" }
        val eggQuote = DetailContent.quoteText(egg)
        assertNotNull("完美水煮蛋应选到合格引文", eggQuote)
        assertFalse("$eggQuote", eggQuote!!.endsWith("：") || eggQuote.endsWith(":"))
        assertFalse(eggQuote.contains("关键参数"))
        assertTrue(eggQuote.length >= DetailContent.QUOTE_MIN_CHARS)

        // 巴斯克：引文不与右栏重复，右栏附加内容去掉「参考资料…🔥」整行
        val basque = all.first { it.name == "烤箱版巴斯克芝士蛋糕" }
        val bQuote = DetailContent.quoteText(basque)
        assertNotNull(bQuote)
        val bNotes = DetailContent.noteItems(basque)
        assertFalse("巴斯克引文不得在右栏重复", bNotes.contains(bQuote))
        assertTrue("巴斯克附加内容不得含参考资料", bNotes.none { it.contains("参考资料") })
        assertTrue("巴斯克附加内容不得含装饰 emoji", bNotes.none { DetailContent.containsDecorativeEmoji(it) })

        // 规则单测：短行 / 冒号结尾 / 关键词都过滤
        val picky = recipe(id = "q", name = "q").copy(
            additional = Additional(
                items = listOf("关键参数：", "太短了", "参考资料：某某下厨房", "这是一条足够长的正常附加说明。"),
                hasContent = true,
            ),
        )
        assertEquals("这是一条足够长的正常附加说明。", DetailContent.quoteText(picky))
        // 引文为空 → 不显示引文块（保留布局：左栏仍走 weight 弹簧 + 尾注）
        val sections = mainKotlin("ui/DetailSections.kt")
        assertTrue("引文为空不添加引文块", sections.contains("quote?.takeIf { it.isNotBlank() }?.let"))
    }

    /**
     * vc32 G-15f：无数字用量的原料（老抽 半汤匙 / 白糖 半汤匙 / 桂皮 一小片）也统一「名称左 · 用量右对齐」两列；
     * 左栏滚动条在栏内侧右缘，与中缝竖双线留 ≥2 设计 dp。
     */
    @Test
    fun nonNumericAmountsAlignRightAndScrollbarKeepsDividerGap() {
        assertEquals(IngredientColumns("老抽", "半汤匙"), DetailContent.ingredientColumns("老抽 半汤匙"))
        assertEquals(IngredientColumns("白糖", "半汤匙"), DetailContent.ingredientColumns("白糖 半汤匙"))
        assertEquals(IngredientColumns("桂皮", "一小片"), DetailContent.ingredientColumns("桂皮 一小片"))
        assertEquals(IngredientColumns("洋葱", "一头"), DetailContent.ingredientColumns("洋葱 一头"))
        // 非用量尾巴不误拆（保持整行名称）
        assertEquals(IngredientColumns("白糖 or 冰糖", ""), DetailContent.ingredientColumns("白糖 or 冰糖"))
        assertEquals(IngredientColumns("米饭 （根据个人食量决定）", ""), DetailContent.ingredientColumns("米饭 （根据个人食量决定）"))

        // 374 道遍历：名称列不残留「半汤匙」类用量；无数字用量也能拆出右列
        val all = realRepo().allRecipes()
        var nonNumericSplits = 0
        for (r in all) {
            for (row in DetailContent.ingredientRows(r).filter { it.kind == AmountKind.ITEM }) {
                val cols = DetailContent.ingredientColumns(row.text)
                assertFalse("${r.name} 名称列不应含用量「半汤匙」：${row.text}", cols.name.contains("半汤匙"))
                if (cols.amount.contains("半汤匙") || cols.amount.contains("一小片") || cols.amount.contains("一头")) {
                    assertTrue("${r.name} 无数字用量应拆到右列：${row.text}", cols.amount.isNotEmpty())
                    nonNumericSplits++
                }
            }
        }
        assertTrue("应检出中文数字 / 非数字用量拆分（实际 $nonNumericSplits）", nonNumericSplits > 0)
        val beef = all.first { it.name == "澳门湿版免治牛肉饭" }
        val beefCols = DetailContent.ingredientRows(beef).map { DetailContent.ingredientColumns(it.text) }
        assertTrue("老抽 半汤匙 → 左名右量", beefCols.contains(IngredientColumns("老抽", "半汤匙")))
        assertTrue("白糖 半汤匙 → 左名右量", beefCols.contains(IngredientColumns("白糖", "半汤匙")))

        // 统一行结构：名称 weight=1 左列 + 用量 wrap_content 右对齐（无论用量是否数字）
        val sections = mainKotlin("ui/DetailSections.kt")
        val rowStart = sections.indexOf("private fun ingredientRow(")
        val rowEnd = sections.indexOf("private fun quoteRow(")
        assertTrue("应能定位 ingredientRow", rowStart >= 0 && rowEnd > rowStart)
        val rowFn = sections.substring(rowStart, rowEnd)
        assertTrue(rowFn.contains("gravity = Gravity.TOP or Gravity.END") && rowFn.contains("INGREDIENT_NAME_WEIGHT"))
        // 左栏滚动条在栏内侧右缘，与中缝竖双线留 ≥2 设计 dp
        assertTrue("滚动条距栏右侧内缩 ≥2 设计 dp", FocusableScrollView.SCROLLBAR_INSET_DP >= 2f)
        val gapDp = DetailActivity.COLUMN_GAP_DP + FocusableScrollView.SCROLLBAR_INSET_DP
        assertTrue("滚动条与中缝竖双线间距 ≥2 设计 dp（实际 $gapDp）", gapDp >= 2f)
    }

    /**
     * UI-008：详情首屏 hero 版式重新平衡 ——
     * 大标题改用 [TextMetrics.applyCompactSafeTitle]（关闭 Noto Serif SC 虚高 font padding，保留 `descent - ascent`
     * + 上下各 3dp 余量 + `clipChildren = false` 保证 0 裁切），并收紧 hero 标题顶距与两栏间距，使两栏明显上移。
     */
    @Test
    fun heroTitleUsesCompactSafeTitleAndBalancedSpacing() {
        val detail = mainKotlin("DetailActivity.kt")
        val titleStart = detail.indexOf("private fun buildTitleRow(")
        val titleEnd = detail.indexOf("private fun decorativeImage(")
        assertTrue("应能定位 buildTitleRow", titleStart >= 0 && titleEnd > titleStart)
        val titleFn = detail.substring(titleStart, titleEnd)

        assertTrue("Hero 大标题应调用 TextMetrics.applyCompactSafeTitle", titleFn.contains("TextMetrics.applyCompactSafeTitle(this)"))
        assertTrue("compact pad ≥ 2dp", TextMetrics.TITLE_COMPACT_PAD_V_DP >= 2f)
        assertTrue("Hero 标题顶距收紧到 ≤ 5dp", DetailActivity.HERO_TITLE_TOP_DP <= 5f)
        assertTrue("两栏间距收紧到 ≤ 8dp", DetailActivity.SECTION_GAP_DP <= 8f)
        assertTrue("印章顶距与紧凑标题协调（4..8dp）", DetailActivity.SEAL_TOP_MARGIN_DP in 4f..8f)
    }

    private fun resFile(relative: String): String {
        val cwd = System.getProperty("user.dir") ?: "."
        val candidates = listOf(
            java.io.File("src/main/res/$relative"),
            java.io.File("app/src/main/res/$relative"),
            java.io.File(cwd, "src/main/res/$relative"),
            java.io.File(cwd, "app/src/main/res/$relative"),
        )
        return candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8)
            ?: error("找不到 res/$relative（cwd=$cwd）")
    }
}
