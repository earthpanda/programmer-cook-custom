package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * 数据层单测：直接读 `app/src/main/assets`（与打包进 APK 的是同一份文件），
 * 校验 374 条菜谱、封面路径、steps 分段、搜索与占位封面参数。
 */
class RecipeRepositoryTest {

    private lateinit var repo: RecipeRepository

    @Before
    fun setUp() {
        repo = RecipeRepository(DirectoryAssetSource(assetsRoot()))
    }

    @Test
    fun loadsAllRecipesFromAssets() {
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        assertEquals(374, all.map { it.id }.distinct().size)
        assertTrue(all.all { it.name.isNotBlank() && it.category.isNotBlank() })
        assertTrue(all.all { it.steps.flat.isNotEmpty() })

        val catalog = repo.catalog()
        assertEquals(1, catalog.recipesFile.schemaVersion)
        assertEquals(10, catalog.recipesFile.categories.size)
        assertEquals(374, catalog.searchIndex.entries.size)
        assertEquals(374, catalog.searchIndex.count)
        assertEquals(19, catalog.tips.size)
        assertEquals(374, repo.recipeCount)
    }

    @Test
    fun coverStatusCountsAre374HasCoverAnd0Placeholder() {
        val counts = repo.coverStatusCounts()
        assertEquals(374, counts[Recipe.COVER_STATUS_HAS_COVER])
        assertEquals(0, counts[Recipe.COVER_STATUS_PLACEHOLDER] ?: 0)
        assertEquals(374, counts.values.sum())
        assertEquals(374, repo.hasCoverRecipes().size)
        assertEquals(0, repo.placeholderRecipes().size)
        assertEquals(374, repo.hasCoverRecipes().size + repo.placeholderRecipes().size)
    }

    @Test
    fun allRecipesAreHasCoverWithBundledCoverAndFullFiles() {
        val source = DirectoryAssetSource(assetsRoot())
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        assertTrue(
            "所有菜谱 coverStatus 都应为 has-cover",
            all.all { it.coverStatus == Recipe.COVER_STATUS_HAS_COVER },
        )
        assertTrue("所有菜谱都应有真实封面", all.all { it.hasCover })
        assertTrue("全部有封面后 cover.placeholder 应为 null", all.all { it.cover.placeholder == null })
        for (recipe in all) {
            val file = recipe.cover.file
            val fullFile = recipe.cover.fullFile
            assertNotNull("${recipe.name} 缺 cover.file", file)
            assertNotNull("${recipe.name} 缺 cover.fullFile", fullFile)
            assertTrue("cover.file 不在 assets 中: $file", source.exists(file!!))
            assertTrue("cover.fullFile 不在 assets 中: $fullFile", source.exists(fullFile!!))
            assertTrue("${recipe.name} 缺 cover.images", recipe.cover.images.isNotEmpty())
            assertEquals("${recipe.name} cover.images[0].file 应与 cover.file 一致", file, recipe.cover.images[0].file)
            assertEquals("bundled", recipe.cover.images[0].sourceStatus)
            assertTrue("${recipe.name} 封面许可应已标注", !recipe.cover.images[0].license.isNullOrBlank())
        }
        val cards = source.list(AssetPaths.COVERS).filter { it.endsWith(".webp") }
        val fulls = source.list(AssetPaths.COVERS_FULL).filter { it.endsWith(".webp") }
        assertEquals(374, cards.size)
        assertEquals(374, fulls.size)
    }

    /**
     * 补图硬规则（0.2.3）：只补封面字段，绝不新增 / 改名 / 覆盖 HowToCook 原条目。
     * 断言 recipes 仍恰好 374 条，id / slug / 菜名 / uid 均唯一，且 coverStatus 全部为 has-cover。
     */
    @Test
    fun recipesStayExactly374WithUniqueIdSlugNameUidAndAllHasCover() {
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        assertEquals(374, all.map { it.id }.distinct().size)
        assertEquals(374, all.map { it.slug }.distinct().size)
        assertEquals(374, all.map { it.name }.distinct().size)
        assertEquals(374, all.map { it.uid }.distinct().size)
        assertTrue("uid 应为 howtocook:<id>", all.all { it.uid == "howtocook:${it.id}" })
        assertTrue(
            "374 条 coverStatus 应全部为 has-cover",
            all.all { it.coverStatus == Recipe.COVER_STATUS_HAS_COVER },
        )
        assertEquals(emptySet<String>(), all.map { it.id }.toSet() - repo.searchIndex().entries.map { it.id }.toSet())
        assertEquals(374, repo.searchIndex().entries.size)
        assertEquals(374, repo.searchIndex().entries.count { it.hasCover })
    }

    /**
     * v0.3.0（W2 清洗合入）后的基线对比：与上游导出基线 `seed/export-out/recipes.json` 逐条对比，
     * 只允许 W2 清洗文本与 WP4.4 来源 / 许可字段变化：
     * - 必须不变：id 顺序、slug、name、h1Title、category、categoryName、asciiId、sourcePath、readmeOrder、
     *   difficulty / difficultyRaw、calories / caloriesRaw、estimatedMinutes / estimatedTimeSource、coverStatus、
     *   cover（含 images，374 张封面逐字节同源）、search（pinyin / initials / t9 / initialsT9）、aliases、tags、
     *   tipsRefs、variantGroup、步骤结构（条数 / sectionIndex / rawIndexInSection / timers / images / hasRefWords）、
     *   ingredients 分组数与条数、tools 条数；additional 条数只能减少（纯图片 item / 分隔线被丢弃）；
     * - 允许不同（W2 清洗文本）：summary、calculation（rawLines / servingHint）、additional.items / hasContent、
     *   ingredients 内文本与标题、ingredientsRaw、tools 文本、steps 的 text / sectionTitle / chars、searchText；
     * - 允许新增（WP4.4）：sourceId / sourceUrl / sourceAuthor / license / licenseName / licenseUrl /
     *   sourceCommit / sourceRepo / sourceOrigin（以及 unknown (web) 封面的 author 标注）。
     * 基线文件不在时自动跳过（不参与打包）。
     */
    @Test
    fun w2CleaningOnlyChangesTextAndLicenseFieldsVsExportBaseline() {
        val baselineFile = listOf(
            File("../seed/export-out/recipes.json"),
            File("seed/export-out/recipes.json"),
            File(System.getProperty("user.dir") ?: ".", "../seed/export-out/recipes.json"),
            File(System.getProperty("user.dir") ?: ".", "seed/export-out/recipes.json"),
        ).firstOrNull { it.isFile } ?: return
        val json = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
        val baseline = json.decodeFromString(RecipesFile.serializer(), baselineFile.readText(Charsets.UTF_8))
        assertEquals(374, baseline.recipes.size)
        val current = repo.allRecipes()
        assertEquals("原条目顺序与 id 不应变化", baseline.recipes.map { it.id }, current.map { it.id })
        val currentById = current.associateBy { it.id }
        var changedRecipes = 0
        for (base in baseline.recipes) {
            val now = currentById.getValue(base.id)
            val allowedDiff = now.copy(
                summary = base.summary,
                calculation = base.calculation,
                ingredients = base.ingredients,
                ingredientsRaw = base.ingredientsRaw,
                tools = base.tools,
                steps = base.steps,
                additional = base.additional,
                searchText = base.searchText,
                sourceId = base.sourceId,
                sourceUrl = base.sourceUrl,
                sourceAuthor = base.sourceAuthor,
                license = base.license,
                licenseName = base.licenseName,
                licenseUrl = base.licenseUrl,
                sourceCommit = base.sourceCommit,
                sourceRepo = base.sourceRepo,
                sourceOrigin = base.sourceOrigin,
                cover = base.cover,
                coverStatus = base.coverStatus,
            )
            assertEquals("${base.name} 只允许 W2 清洗文本与来源/许可字段变化", base, allowedDiff)
            // 封面仍由 0.2.3 补图决定（seed 基线早于补图，故不与基线对比），当前必须 374 全部 has-cover 且带图
            assertEquals(Recipe.COVER_STATUS_HAS_COVER, now.coverStatus)
            assertTrue("${base.name} 缺封面", now.hasCover && now.cover.images.isNotEmpty())
            // 步骤结构不变（文本与 chars 可因清洗变化）
            assertEquals(base.steps.flat.size, now.steps.flat.size)
            assertEquals(base.steps.sections.size, now.steps.sections.size)
            base.steps.flat.zip(now.steps.flat).forEach { (b, n) ->
                assertEquals(b.index, n.index)
                assertEquals(b.sectionIndex, n.sectionIndex)
                assertEquals(b.rawIndexInSection, n.rawIndexInSection)
                assertEquals(b.timers, n.timers)
                assertEquals(b.images, n.images)
                assertEquals(b.hasRefWords, n.hasRefWords)
            }
            // 原料分组 / 工具条数不变；附加内容只减不增
            assertEquals(base.ingredients.size, now.ingredients.size)
            base.ingredients.zip(now.ingredients).forEach { (b, n) ->
                assertEquals("${base.name} 原料分组条数不应变化", b.items.size, n.items.size)
                assertEquals(b.type, n.type)
            }
            assertEquals("${base.name} 工具条数不应变化", base.tools.size, now.tools.size)
            assertTrue(
                "${base.name} 附加内容条数只能减少",
                now.additional.items.size <= base.additional.items.size,
            )
            if (now != base) changedRecipes++
        }
        assertTrue("应有一批菜谱文本被清洗（out/cleaning-patches.json 658 处 / 218 篇）", changedRecipes > 150)
    }

    /**
     * v0.3.0 W2 数据事实（对应 `tools/content-clean/out/assertions.json` 31 项）：
     * 374 道 / 3548 步 / 附加内容 314 有 + 60 无 / 66 篇分段；展示文本与 searchText 无 Markdown 残留；
     * 步骤 chars 与清洗后文本一致；段标题无行首序号；WP4.4 来源与许可字段 374/374 齐全；许可统计与审计一致。
     */
    @Test
    fun w3CleanedDataFactsSourceLicenseCompleteAndNoMarkdownResidue() {
        val all = repo.allRecipes()
        assertEquals(374, all.size)
        assertEquals(3548, all.sumOf { it.steps.flat.size })
        assertEquals(314, all.count { it.additional.hasContent })
        assertEquals(60, all.count { !it.additional.hasContent })
        assertEquals(66, all.count { r -> r.steps.sections.any { !it.title.isNullOrBlank() } })

        val banned = listOf("**", "`", "](", "![", "```")
        val ordinal = Regex("^\\s*\\d+\\s*[.、)）]")
        for (r in all) {
            val fields = ArrayList<Pair<String, String>>()
            fields += "summary" to r.summary
            fields += "servingHint" to (r.calculation.servingHint ?: "")
            fields += "searchText" to r.searchText
            r.additional.items.forEachIndexed { i, t -> fields += "additional[$i]" to t }
            r.ingredientsRaw.forEachIndexed { i, t -> fields += "ingredientsRaw[$i]" to t }
            r.tools.forEachIndexed { i, t -> fields += "tools[$i]" to t }
            r.calculation.rawLines.forEachIndexed { i, t -> fields += "calc[$i]" to t }
            r.steps.flat.forEach { s -> fields += "steps[${s.index}]" to s.text }
            r.ingredients.forEachIndexed { gi, g ->
                (g.title ?: "").let { if (it.isNotEmpty()) fields += "ingredients[$gi].title" to it }
                g.items.forEachIndexed { ii, t -> fields += "ingredients[$gi][$ii]" to t }
            }
            for ((field, text) in fields) {
                if (text.isEmpty()) continue
                for (token in banned) {
                    assertFalse("${r.name}.$field 残留 Markdown「$token」：${text.take(60)}", text.contains(token))
                }
                assertFalse("${r.name}.$field 残留 ASCII 星号：${text.take(60)}", text.contains('*'))
            }
            // 步骤 chars 已按清洗后文本重算（按 Unicode 码点计，含 emoji 时与 UTF-16 length 差 1）
            for (s in r.steps.flat) {
                val codePoints = s.text.codePointCount(0, s.text.length)
                assertEquals("${r.name} 步骤 ${s.index} chars 与正文长度不一致", codePoints, s.chars)
            }
            for (sec in r.steps.sections) {
                val title = sec.title?.trim().orEmpty()
                if (title.isNotEmpty()) {
                    assertFalse("${r.name} 段标题自带序号：$title", ordinal.containsMatchIn(title))
                }
            }
        }

        // WP4.4 来源与许可字段（逐条 374 道）
        val commit = "d9766cbec47531dd500a3b4585a2d89115606c2e"
        val blob = "https://github.com/Anduin2017/HowToCook/blob/$commit/"
        assertEquals(374, all.count { it.sourceId == "howtocook" })
        assertEquals(374, all.count { it.sourceCommit == commit && it.sourceRepo == "Anduin2017/HowToCook" && it.sourceOrigin == "repo" })
        assertEquals(374, all.count { it.sourceAuthor == "HowToCook contributors" && it.license == "Unlicense" })
        assertEquals(374, all.count { it.licenseName == "The Unlicense（公有领域）" && it.licenseUrl == "https://unlicense.org/" })
        for (r in all) {
            assertEquals("${r.name} sourceUrl 应为上游 commit 的 blob 链接", blob + r.sourcePath, r.sourceUrl)
            assertTrue("${r.name} 缺主封面署名", !r.mainCoverImage?.license.isNullOrBlank() && !r.mainCoverImage?.author.isNullOrBlank())
            if (r.mainCoverImage?.license == "unknown (web)") {
                assertEquals("网页来源未署名", r.mainCoverImage?.author)
            }
        }
        val stats = com.yexingyu.howtocook.tv.logic.LicenseSummary.stats(all)
        assertEquals(374, stats.mainTotal)
        assertEquals(546, stats.allImages)
        // 封面成品图替换 41 道后：Unlicense 180→148、CC BY 50→48、CC0 27→23、unknown (web) 25→63
        assertEquals(148, stats.unlicense)
        assertEquals(88, stats.ccBySa)
        assertEquals(48, stats.ccBy)
        assertEquals(23, stats.cc0)
        assertEquals(4, stats.publicDomain)
        assertEquals(63, stats.unknownWeb)
        assertEquals(0, stats.other)
    }

    /**
     * v0.3.0 封面成品图替换（41 道，`images-v030-fix/cover-fix-manifest.json`）：
     * 主封面 `cover.images[0]` → origin=web-fix / unknown (web) / author=网页来源未署名 / downloadedAt=2026-12-18，
     * bytes 等于实际卡片封面文件大小；其余 333 道主封面来源不变；附加图条目保留（images 总数仍 546）。
     */
    @Test
    fun coverFix41MainCoversUseNewWebFixSourceAndFiles() {
        val all = repo.allRecipes()
        val fixed = all.filter { it.mainCoverImage?.origin == "web-fix" }
        assertEquals("成品图替换应为 41 道", 41, fixed.size)
        val expected = setOf(
            "蚝油三鲜菇", "红烧冬瓜", "凉拌木耳", "手撕包菜", "蒜蓉炒芹菜", "桂林十八酿", "徽派红烧肉", "回锅肉",
            "煎烤羊排", "茭白炒肉", "空气炸锅脆皮现腌炸鸡", "荔枝肉", "梅菜扣肉", "黔式腊肠娃娃菜", "台式卤肉饭", "糖醋排骨",
            "蛏抱蛋", "红烧鱼", "清蒸鲈鱼", "清蒸生蚝", "蒜蓉虾", "糖醋鲤鱼", "香煎翘嘴鱼", "手抓饼", "苏格兰蛋",
            "可乐炒饭", "披萨饼皮", "陕西油泼面", "西红柿鸡蛋挂面", "扬州炒饭", "炸薯条", "勾芡香菇汤",
            "奇异果菠菜特调", "泰国手标红茶", "草莓酱", "葱油", "油酥", "玛格丽特饼干", "魔芋蛋糕", "戚风蛋糕", "芋泥雪媚娘",
        )
        assertEquals("41 道替换清单应与 manifest 一致", expected, fixed.map { it.name }.toSet())
        val root = assetsRoot()
        for (r in fixed) {
            val img = r.mainCoverImage!!
            assertEquals(r.cover.file, img.file)
            assertEquals("web-fix", img.origin)
            assertEquals("bundled", img.sourceStatus)
            assertEquals("网页来源未署名", img.author)
            assertEquals("unknown (web)", img.license)
            assertNull(img.licenseUrl)
            assertEquals("2026-12-18", img.downloadedAt)
            assertEquals(480, img.width)
            assertEquals(270, img.height)
            assertEquals(r.name, img.alt)
            assertTrue("${r.name} 缺 sourcePageUrl", img.sourcePageUrl?.startsWith("http") == true)
            assertTrue("${r.name} 缺 directImageUrl", img.directImageUrl?.startsWith("http") == true)
            assertEquals("${r.name} bytes 应等于实际卡片封面大小", File(root, r.cover.file!!).length(), img.bytes?.toLong())
            assertEquals(Recipe.COVER_STATUS_HAS_COVER, r.coverStatus)
            assertTrue("${r.name} cover.sourcePath 应指向替换原图", r.cover.sourcePath?.startsWith("raw/") == true)
        }
        assertEquals("其余 333 道主封面来源应保持不变", 333, all.count { it.mainCoverImage?.origin != "web-fix" })
        assertEquals("附加图条目保留，images 总数仍 546", 546, all.sumOf { it.cover.images.size })
        assertEquals(63, all.count { it.mainCoverImage?.license == "unknown (web)" })
    }

    /** 内置数据包清单（v0.3.0：packVersion 2 → 3（W2 清洗）→ 4（封面成品图替换 41 道），packId 仍 builtin-v1；recipeCount 374）。 */
    @Test
    fun builtinMenuPackVersionIs4With374Recipes() {
        val manifestFile = File(assetsRoot(), AssetPaths.MENU_PACK)
        val manifest = manifestJson.decodeFromString(MenuPackManifest.serializer(), manifestFile.readText(Charsets.UTF_8))
        assertEquals("builtin-v1", manifest.packId)
        assertEquals(4, manifest.effectiveVersion)
        assertEquals(374, manifest.recipeCount)
        assertEquals(1, manifest.sources.size)
        assertEquals("howtocook", manifest.sources.first().sourceId)
        assertEquals(374, manifest.sources.first().recipeCount)
    }

    @Test
    fun coverAndFullCoverPathsResolveInsideAssets() {
        val source = DirectoryAssetSource(assetsRoot())
        val cards = source.list(AssetPaths.COVERS).filter { it.endsWith(".webp") }
        val fulls = source.list(AssetPaths.COVERS_FULL).filter { it.endsWith(".webp") }
        assertEquals(374, cards.size)
        assertEquals(374, fulls.size)

        var resolvedCards = 0
        var resolvedFulls = 0
        var placeholders = 0
        for (recipe in repo.allRecipes()) {
            val cover = recipe.cover
            val file = cover.file
            val fullFile = cover.fullFile
            if (recipe.coverStatus == Recipe.COVER_STATUS_HAS_COVER) {
                assertNotNull("${recipe.name} 缺 cover.file", file)
                assertNotNull("${recipe.name} 缺 cover.fullFile", fullFile)
                assertTrue("cover.file 形状异常: $file", file!!.startsWith("covers/"))
                assertTrue("cover.file 形状异常: $file", file.endsWith("-480.webp"))
                assertTrue("cover.file 不在 assets 中: $file", source.exists(file))
                assertTrue("cover.fullFile 形状异常: $fullFile", fullFile!!.startsWith("covers/full/"))
                assertTrue("cover.fullFile 形状异常: $fullFile", fullFile.endsWith("-960.webp"))
                assertTrue("cover.fullFile 不在 assets 中: $fullFile", source.exists(fullFile))
                assertEquals(480, cover.width)
                assertEquals(270, cover.height)
                resolvedCards++
                resolvedFulls++
            } else {
                placeholders++
                assertNull("placeholder 菜谱不应带 cover.file: ${recipe.name}", file)
                assertNull("placeholder 菜谱不应带 cover.fullFile: ${recipe.name}", fullFile)
                val hint = cover.placeholder
                assertNotNull("${recipe.name} 缺 cover.placeholder", hint)
                assertEquals("category-glyph", hint!!.style)
                assertEquals(recipe.category, hint.category)
                assertEquals(
                    "${recipe.name} 占位首字应为单个字符",
                    1,
                    recipe.placeholderGlyph.codePointCount(0, recipe.placeholderGlyph.length),
                )
            }
        }
        assertEquals(374, resolvedCards)
        assertEquals(374, resolvedFulls)
        assertEquals(0, placeholders)
    }

    @Test
    fun everyCoverAssetInAssetsIsReferencedBySomeRecipe() {
        val source = DirectoryAssetSource(assetsRoot())
        val referencedCards = repo.allRecipes().mapNotNull { it.cover.file }.toSet()
        val referencedFulls = repo.allRecipes().mapNotNull { it.cover.fullFile }.toSet()
        val cardFiles = source.list(AssetPaths.COVERS).filter { it.endsWith(".webp") }.map { "covers/$it" }.toSet()
        val fullFiles = source.list(AssetPaths.COVERS_FULL).filter { it.endsWith(".webp") }.map { "covers/full/$it" }.toSet()
        assertEquals(referencedCards, cardFiles)
        assertEquals(referencedFulls, fullFiles)
        assertFalse(cardFiles.any { it.contains("extra") })
    }

    @Test
    fun stepsFlatIsAccessibleAndSectionIndexMatchesSections() {
        var flatSteps = 0
        var sectioned = 0
        for (recipe in repo.allRecipes()) {
            val steps = recipe.steps
            val flat = steps.flat
            val sections = steps.sections
            assertTrue("${recipe.name} 没有 steps.flat", flat.isNotEmpty())
            assertTrue("${recipe.name} 没有 steps.sections", sections.isNotEmpty())

            val sectionTotal = sections.sumOf { it.steps.size }
            assertEquals("${recipe.name} sections/flat 数量不一致", flat.size, sectionTotal)

            if (sections.any { !it.title.isNullOrEmpty() }) sectioned++

            var cursor = 0
            sections.forEachIndexed { sectionIndex, section ->
                for ((rawIndex, step) in section.steps.withIndex()) {
                    val flatItem = flat[cursor]
                    assertEquals("${recipe.name} flat.index 应连续", cursor, flatItem.index)
                    assertEquals("${recipe.name} sectionIndex 错位", sectionIndex, flatItem.sectionIndex)
                    assertEquals("${recipe.name} rawIndexInSection 错位", rawIndex, flatItem.rawIndexInSection)
                    assertEquals("${recipe.name} sectionTitle 错位", section.title, flatItem.sectionTitle)
                    assertEquals("${recipe.name} 步骤正文错位", step.text, flatItem.text)
                    assertTrue(flatItem.text.isNotBlank())
                    cursor++
                }
            }
            assertEquals(flat.size, cursor)
            flatSteps += flat.size
        }
        assertEquals("带 ### 分段的菜谱数应为 66", 66, sectioned)
        assertTrue("flat 步骤总数应 > 3000", flatSteps > 3000)
    }

    @Test
    fun sectionedRecipeDiSanXianKeepsSectionIndexOrder() {
        val recipe = repo.allRecipes().first { it.name == "地三鲜" }
        val sections = recipe.steps.sections
        assertEquals(3, sections.size)
        assertEquals(listOf("准备原料", "初步煎炸", "最终煎炸"), sections.map { it.title })
        assertEquals(21, recipe.steps.flat.size)

        val flat = recipe.steps.flat
        assertTrue(flat.take(7).all { it.sectionIndex == 0 && it.sectionTitle == "准备原料" })
        assertTrue(flat.subList(7, 14).all { it.sectionIndex == 1 && it.sectionTitle == "初步煎炸" })
        assertTrue(flat.subList(14, 21).all { it.sectionIndex == 2 && it.sectionTitle == "最终煎炸" })
        assertEquals(sections[1].steps[0].text, flat[7].text)
        assertEquals("热锅，加入 150ml 油。", flat[7].text)

        // 第一条步骤带 5-7 分钟的计时器（做饭模式计时器数据源）
        val potato = repo.allRecipes().first { it.name == "拔丝土豆" }
        val timerStep = potato.steps.flat[1]
        assertEquals(1, timerStep.timers.size)
        assertEquals(300, timerStep.timers[0].seconds)
        assertEquals(420, timerStep.timers[0].secondsMax)
    }

    @Test
    fun searchHongShaoRanksNameMatchesFirst() {
        val hits = repo.search("红烧")
        val nameHits = hits.filter { MatchField.NAME in it.matchedOn }
        assertEquals(11, nameHits.size)
        assertTrue(hits.size >= 11)
        // 菜名命中权重最高，一定排在最前面
        assertTrue(hits.take(11).all { MatchField.NAME in it.matchedOn })
        assertTrue(hits.take(11).all { it.entry.name.contains("红烧") })
        assertTrue(hits.any { it.entry.name == "红烧鱼" })
        assertTrue(hits.any { it.entry.name == "简易红烧肉" })
        assertTrue(hits.all { it.score > 0 })
    }

    @Test
    fun searchJiDanCoversNameAndIngredientMatches() {
        val hits = repo.search("鸡蛋")
        val nameHits = hits.filter { MatchField.NAME in it.matchedOn }
        val ingredientOnly = hits.filter {
            MatchField.INGREDIENT in it.matchedOn && MatchField.NAME !in it.matchedOn
        }
        assertEquals(15, nameHits.size)
        assertTrue("按食材匹配应补充菜名之外的菜谱", ingredientOnly.isNotEmpty())
        assertTrue("前 15 条必须是菜名命中", hits.take(15).all { MatchField.NAME in it.matchedOn })
        assertTrue(hits.any { it.entry.name == "西红柿炒鸡蛋" })
        assertTrue(ingredientOnly.any { it.entry.name == "金钱蛋" })
        assertEquals(79, repo.recipesByIngredient("鸡蛋").size)
    }

    @Test
    fun searchMatchesInitialsPinyinExactAndAliases() {
        val initials = repo.search("bstd")
        assertEquals("拔丝土豆", initials.first().entry.name)
        assertTrue(MatchField.INITIALS in initials.first().matchedOn)

        val pinyin = repo.search("hongshao")
        assertTrue(pinyin.isNotEmpty())
        assertTrue(pinyin.all { it.entry.name.contains("红烧") })
        assertTrue(pinyin.any { MatchField.PINYIN in it.matchedOn })

        // 0.2.7：完整全拼 / 完整菜名 / 整词结尾 → 精确（排最前）；旧的数字键盘特殊匹配已移除
        val exactPinyin = repo.search("hongshaorou")
        assertEquals(4, exactPinyin.size)
        assertTrue(exactPinyin.all { it.entry.name.endsWith("红烧肉") })
        assertTrue(exactPinyin.all { MatchField.EXACT in it.matchedOn })
        val exactName = repo.search("红烧肉")
        assertTrue(exactName.all { MatchField.EXACT in it.matchedOn && it.entry.name.endsWith("红烧肉") })
        val exactDish = repo.search("basitudou")
        assertEquals("拔丝土豆", exactDish.first().entry.name)
        assertTrue(MatchField.EXACT in exactDish.first().matchedOn)
        // 纯数字查询不再走任何拼音 / 首字母字段（最多是正文兜底）
        val digits = repo.search("2783")
        assertTrue(digits.all { it.matchedOn == setOf(MatchField.SEARCH_TEXT) })

        val alias = repo.search("酸梅汤")
        assertTrue(alias.any { it.entry.name == "酸梅汤（半成品加工）" })
        assertTrue(alias.any { MatchField.ALIAS in it.matchedOn })
    }

    @Test
    fun blankQueryReturnsNothing() {
        assertTrue(repo.search("").isEmpty())
        assertTrue(repo.search("   ").isEmpty())
        assertTrue(repo.search("不存在的菜名xyz").isEmpty())
    }

    @Test
    fun categoriesCountsMatchDeclaredAndSumTo374() {
        val categories = repo.categories()
        assertEquals(10, categories.size)
        assertEquals(374, categories.sumOf { it.count })
        assertTrue(categories.all { it.count == it.declaredCount })
        val byKey = categories.associateBy { it.key }
        assertEquals("vegetable_dish", categories.first().key)
        assertEquals(listOf(1, 2), categories.take(2).map { it.order })
        assertEquals("meat_dish", categories[1].key)
        assertEquals(111, byKey.getValue("meat_dish").count)
        assertEquals(65, byKey.getValue("vegetable_dish").count)
        assertEquals(59, byKey.getValue("staple").count)
        assertEquals(28, byKey.getValue("aquatic").count)
        assertEquals(25, byKey.getValue("breakfast").count)
        assertEquals(24, byKey.getValue("soup").count)
        assertEquals(23, byKey.getValue("drink").count)
        assertEquals(19, byKey.getValue("dessert").count)
        assertEquals(10, byKey.getValue("condiment").count)
        assertEquals(10, byKey.getValue("semi-finished").count)
        assertEquals("荤菜", byKey.getValue("meat_dish").nameZh)
    }

    @Test
    fun recipesByCategoryAndIdLookup() {
        assertEquals(374, repo.allRecipes().size)
        assertEquals(374, repo.recipesByCategory(null).size)
        assertEquals(374, repo.recipesByCategory(RecipeRepository.ALL_CATEGORIES).size)
        assertEquals(111, repo.recipesByCategory("meat_dish").size)
        assertEquals(65, repo.recipesByCategory("vegetable_dish").size)
        assertTrue(repo.recipesByCategory("meat_dish").all { it.category == "meat_dish" })
        assertTrue(repo.recipesByCategory("no_such_category").isEmpty())

        val first = repo.allRecipes().first()
        assertEquals("拔丝土豆", first.name)
        assertEquals(first, repo.recipeById(first.id))
        assertEquals(first, repo.recipeByAsciiId("basitudou"))
        assertNull(repo.recipeById("no/such/id"))
    }

    @Test
    fun randomTonightIsAlwaysARealRecipe() {
        val seeded = RecipeRepository(DirectoryAssetSource(assetsRoot()), Random(20261217))
        val ids = seeded.allRecipes().map { it.id }.toSet()
        val picked = HashSet<String>()
        repeat(50) {
            val recipe = seeded.randomRecipe()
            assertNotNull(recipe)
            assertTrue(recipe!!.id in ids)
            assertTrue(recipe.name.isNotBlank())
            assertTrue(recipe.steps.flat.isNotEmpty())
            picked += recipe.id
        }
        assertTrue("50 次随机应命中多道不同菜谱", picked.size > 1)

        val excluded = seeded.allRecipes().first()
        repeat(50) {
            val recipe = seeded.randomRecipe(excludeId = excluded.id)!!
            assertTrue(recipe.id != excluded.id)
        }
    }

    @Test
    fun placeholderJsonHasAllTenCategories() {
        val placeholder = repo.catalog().placeholder
        assertEquals(1, placeholder.schemaVersion)
        assertEquals("category-glyph", placeholder.style)
        assertEquals(10, placeholder.categories.size)

        val expectedKeys = setOf(
            "meat_dish", "vegetable_dish", "aquatic", "breakfast", "staple",
            "semi-finished", "soup", "drink", "condiment", "dessert",
        )
        assertEquals(expectedKeys, placeholder.categories.mapNotNull { it.category }.toSet())
        assertTrue(placeholder.categories.all { it.gradient.size == 2 })
        assertTrue(placeholder.categories.all { ColorHex.parse(it.accent) != 0 })
        assertTrue(placeholder.categories.all { it.icon.slug.isNotBlank() })
        assertNotNull(placeholder.fallback)

        val palettes = repo.catalog().palettes
        assertEquals(10, palettes.byCategory.size)
        val veg = repo.placeholderPalette("vegetable_dish")
        assertEquals("素菜", veg.nameZh)
        assertEquals(0xFF1F2A18.toInt(), veg.topColor)
        assertEquals(0xFF182114.toInt(), veg.bottomColor)
        assertEquals(0xFF8FBF5F.toInt(), veg.accent)
        assertEquals(0xFFC3E09E.toInt(), veg.tint)
        assertEquals("veg", veg.iconSlug)

        val unknown = repo.placeholderPalette("no_such_category")
        assertEquals(PlaceholderPalettes.FALLBACK_NAME, unknown.nameZh)
        assertEquals(PlaceholderPalettes.FALLBACK_ICON, unknown.iconSlug)
    }

    @Test
    fun placeholderGlyphMatchesExportRule() {
        val examples = repo.catalog().placeholder.glyphRule.examples
        assertEquals(4, examples.size)
        for (example in examples) {
            assertEquals(example.name, example.glyph, PlaceholderGlyph.firstChar(example.name))
            assertTrue("示例菜名应存在于数据中: ${example.name}", repo.allRecipes().any { it.name == example.name })
        }
        assertEquals("西", PlaceholderGlyph.firstChar("西红柿炒鸡蛋"))
        assertEquals("B", PlaceholderGlyph.firstChar("B52轰炸机"))
        assertEquals("M", PlaceholderGlyph.firstChar("Mojito莫吉托"))
        assertEquals("酸", PlaceholderGlyph.firstChar("酸梅汤（半成品加工）"))

        // 每条 placeholder 菜谱都带首字（export.py 写入的 glyph 与规则一致）；
        // 0.2.3 起全部菜谱都有本地封面，placeholderRecipes 为空，断言对空集合仍成立（保留占位兼容路径）。
        val placeholderRecipes = repo.placeholderRecipes()
        assertTrue(placeholderRecipes.all { it.cover.placeholder?.glyph?.isNotEmpty() == true })
        assertTrue(placeholderRecipes.all { it.placeholderGlyph == it.cover.placeholder?.glyph })
    }

    @Test
    fun searchIndexCoversEveryRecipeAndFacetsAreConsistent() {
        val index = repo.searchIndex()
        val recipeIds = repo.allRecipes().map { it.id }.toSet()
        val entryIds = index.entries.map { it.id }.toSet()
        assertEquals(recipeIds, entryIds)
        assertTrue(index.entries.all { it.name.isNotBlank() && it.initials.isNotBlank() })
        assertTrue("全拼字段应齐全（0.2.7 起首字母 / 全拼 / 精确搜索的数据源）", index.entries.all { it.pinyin.isNotBlank() })
        assertTrue(index.entries.all { it.category.isNotBlank() })
        assertTrue(index.ingredientFacets.isNotEmpty())
        assertTrue(index.ingredientFacets.first().count > 0)
        assertEquals(12, repo.hotKeywords().size)
        assertTrue(repo.hotKeywords().all { hot -> hot.ids.all { it in recipeIds } })
    }

    @Test
    fun tipsAreLoadedButNotUsedByTheMainScreenYet() {
        val tips = repo.tips()
        assertEquals(19, tips.size)
        assertEquals("厨房准备", tips.first().title)
        assertTrue(tips.all { it.title.isNotBlank() && it.blocks.isNotEmpty() })
        assertTrue(tips.any { tip -> tip.blocks.any { it.type == "table" } })
    }

    companion object {
        private val manifestJson = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        /** Gradle 单测的工作目录是模块目录（app/），这里兼容从仓库根目录启动的情况。 */
        fun assetsRoot(): File {
            val candidates = listOf(
                File("src/main/assets"),
                File("app/src/main/assets"),
                File(System.getProperty("user.dir") ?: ".", "src/main/assets"),
                File(System.getProperty("user.dir") ?: ".", "app/src/main/assets"),
            )
            return candidates.firstOrNull { File(it, AssetPaths.RECIPES).isFile }
                ?: error("找不到 assets 目录（cwd=${System.getProperty("user.dir")}）")
        }
    }
}
