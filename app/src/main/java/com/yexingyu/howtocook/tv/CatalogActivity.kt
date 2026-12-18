package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.ui.CardSubtitle
import com.yexingyu.howtocook.tv.ui.ContinuousRecipeGrid
import com.yexingyu.howtocook.tv.ui.HintBarView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.SidebarItemView
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 分类页：左侧分类栏（全部 + 10 类及计数；全局导航统一在首页左栏，这里不再放「其他」组）+ 顶部搜索入口 +
 * 筛选 chip（全部 / 30 分钟内 / 难度 ≤2 / 15 分钟内 / 新手友好 / 空气炸锅，0.4.0 起第 6 个自动出现；
 * 6 个 chip 宽约 360 设计 dp +「共 N 道」远小于内容宽 743，不挤爆，最右 chip → 原地停住、最左 chip ← 回侧栏）+
 * 4 列连续纵向滚动网格（RecyclerView + GridLayoutManager，一直往下出新品：
 * 焦点到已加载的最后一行自动追加下一批，没有整页切换 / 页码边界）。
 * 入口 [intent] 可带分类 key 与初始筛选（首页「按场景找」场景卡：30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥）。
 *
 * 左右键只在行内移动（左边缘可回侧栏）；从详情返回时按 uid 恢复焦点；切换分类 / 筛选后回到顶部。
 */
class CatalogActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var headTitle: TextView
    private lateinit var headCount: TextView
    private lateinit var chipsRow: LinearLayout
    private lateinit var countText: TextView
    private lateinit var gridHost: FrameLayout
    private lateinit var gridRecycler: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var grid: ContinuousRecipeGrid
    private lateinit var hintBar: HintBarView

    private val categoryItems = LinkedHashMap<String, SidebarItemView>()
    private val filterChips = LinkedHashMap<RecipeFilter, TextView>()
    private var palettes: PlaceholderPaletteMap? = null

    private var categoryKey = RecipeRepository.ALL_CATEGORIES
    private var filter = RecipeFilter.ALL
    private var loaded = false

    /** 进程重建后要恢复焦点的卡片 uid（从详情返回 / 配置变化）。 */
    private var restoreUid: String? = null
    /** 深链 / 面板 `howtocooktv://category/<key>` 传入的分类（数据加载完成后校验并选中；非法则「全部」）。 */
    private var requestedCategory: String? = null
    /** 0.4.0：首页场景卡传入的初始筛选 key（`RecipeFilter.key`；非法 / 缺省 → 全部）。 */
    private var requestedFilter: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            categoryKey = savedInstanceState.getString(KEY_CATEGORY, RecipeRepository.ALL_CATEGORIES) ?: RecipeRepository.ALL_CATEGORIES
            filter = RecipeFilter.fromKey(savedInstanceState.getString(KEY_FILTER))
            restoreUid = savedInstanceState.getString(KEY_FOCUS_UID)
        } else {
            requestedCategory = intent?.getStringExtra(EXTRA_CATEGORY)
            requestedFilter = intent?.getStringExtra(EXTRA_FILTER)
        }
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        loadData()
    }

    override fun onResume() {
        super.onResume()
        if (!loaded) return
        root.post {
            if (currentFocus == null) restoreGridFocus()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CATEGORY, categoryKey)
        outState.putString(KEY_FILTER, filter.key)
        val uid = if (::grid.isInitialized) grid.focusedUid else restoreUid
        if (uid != null) outState.putString(KEY_FOCUS_UID, uid)
    }

    private fun loadData() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { catalog ->
                    palettes = catalog.palettes
                    loaded = true
                    // 深链请求的分类：只接受数据里真实存在的 categoryKey，否则留在「全部」
                    val requested = requestedCategory
                    requestedCategory = null
                    if (requested != null && repo.categories().any { it.key == requested }) {
                        categoryKey = requested
                    }
                    // 首页场景卡传入的初始筛选（30 分钟内 / 新手友好 / 空气炸锅 …）
                    val reqFilter = requestedFilter
                    requestedFilter = null
                    if (reqFilter != null) {
                        filter = RecipeFilter.fromKey(reqFilter)
                    }
                    buildContent()
                    refresh(resetScroll = true)
                    if (restoreUid != null) {
                        grid.focusByUid(restoreUid)
                    } else {
                        focusFirstCardOrChip()
                    }
                },
                onFailure = { error ->
                    loadingView.text = getString(
                        R.string.main_status_failed,
                        error.message ?: error.javaClass.simpleName,
                    )
                },
            )
        }
    }

    private fun buildContent() {
        root.removeAllViews()
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }
        root.addView(body, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        // 侧栏宽 = 左安全内缩 36 + 分类项 112 + 右 9 = 157 设计 dp；分类项左缘 = 72px（≥72px 安全线）
        body.addView(buildSidebar(), LinearLayout.LayoutParams(dp(157f), ViewGroup.LayoutParams.MATCH_PARENT))

        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // 顶 27 设计 dp = 54px 安全区；左 12 设计 dp 与侧栏间隔；右 48 设计 dp = 96px 安全区
            setDesignPadding(12f, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        body.addView(main, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        // 标题行
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headTitle = textView("", 20f, color(R.color.on_surface), bold = true)
        headCount = textView("", 10f, color(R.color.on_surface_variant))
        head.addView(headTitle)
        head.addView(headCount, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f))
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val search = Widgets.chip(this, "搜索菜名 / 首字母", 9.5f)
        search.setOnClickListener { startActivity(Intent(this, SearchActivity::class.java)) }
        // 从右上「搜索」chip 按 ↓ 回到网格（按记忆的卡片 / 首卡），不让系统焦点搜索乱落
        search.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                focusGridFromChips()
                true
            } else {
                false
            }
        }
        head.addView(search)
        // 标题行 24 设计 dp（顶栏内缩 27 后由 26 收到 24，回收 2 设计 dp）
        main.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24f)))

        // 筛选 chip 行 + 「共 N 道」（连续浏览，不显示页码）
        chipsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        RecipeFilter.entries.forEachIndexed { index, f ->
            val chip = Widgets.chip(this, f.label, 9.5f)
            chip.id = View.generateViewId()
            chip.setOnClickListener {
                if (filter != f) {
                    filter = f
                    refresh(resetScroll = true)
                    focusFirstCardOrChip()
                }
            }
            // 筛选 chip 的焦点链（0.2.3 主盒复验：列表非空时 chip 不可达）：
            // ↓ 回网格（按记忆的卡片 / 首卡）；最左 chip ← 回侧栏当前选中分类；最右 chip → 原地停住不跨区
            chip.setOnKeyListener { _, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (grid.items.isNotEmpty()) {
                            focusGridFromChips()
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (index == 0) {
                            val target = categoryItems[categoryKey]
                            if (target != null) {
                                target.requestFocus()
                                true
                            } else {
                                false
                            }
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> index == RecipeFilter.entries.lastIndex
                    else -> false
                }
            }
            filterChips[f] = chip
            chipsRow.addView(
                chip,
                linearParams(
                    width = ViewGroup.LayoutParams.WRAP_CONTENT,
                    left = if (index == 0) 0f else 5f,
                ),
            )
        }
        chipsRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        countText = textView("", 9.5f, color(R.color.on_surface_variant))
        countText.maxLines = 1
        chipsRow.addView(countText)
        main.addView(chipsRow, linearParams(top = 4f))

        // 4 列连续纵向滚动网格（撑满剩余高度）
        gridHost = FrameLayout(this).apply { clipChildren = false }
        main.addView(
            gridHost,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(4f)
            },
        )
        gridRecycler = RecyclerView(this)
        gridHost.addView(
            gridRecycler,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        emptyText = textView(
            "没有符合条件的菜 · 把筛选换成「全部」或换个分类",
            12f,
            color(R.color.on_surface_variant),
        ).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        gridHost.addView(
            emptyText,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

        grid = ContinuousRecipeGrid(
            context = this,
            recyclerView = gridRecycler,
            palettesProvider = { palettes },
            subtitleProvider = { recipe: Recipe, _ ->
                CardSubtitle(RecipeFilters.cardSubtitle(recipe))
            },
            onOpen = { recipe -> startActivity(DetailActivity.intent(this, recipe.id)) },
            onLongPress = { recipe -> toggleFavorite(recipe) },
        )
        grid.onDataChanged = { updateCountText() }
        grid.onWindowChanged = { updateHintBar() }
        // 网格第一行按 ↑ → 当前选中的筛选 chip（chip 可达）；第一行卡片的 nextFocusUpId 也指向它作兜底
        grid.upFocusTargetId = { filterChips[filter]?.id ?: View.NO_ID }
        grid.onUpFromFirstRow = { focusSelectedChip() }

        hintBar = addHintBar(
            root,
            listOf(
                "方向键" to "浏览 / 选择",
                "OK" to "查看详情",
                "长按 OK" to "收藏 / 取消",
                "▼" to "到底继续加载",
                "BACK" to "返回",
            ),
            rightText = HINT_RIGHT,
        )
        updateHintBar()
    }

    /** 底部提示条：「▼ 到底继续加载」只在还有未加载条目时显示（0.2.3 主盒复验小项）。 */
    private fun updateHintBar() {
        if (!::hintBar.isInitialized) return
        val hints = ArrayList<Pair<String, String>>(5)
        hints += "方向键" to "浏览 / 选择"
        hints += "OK" to "查看详情"
        hints += "长按 OK" to "收藏 / 取消"
        if (!::grid.isInitialized || grid.hasMore) hints += "▼" to "到底继续加载"
        hints += "BACK" to "返回"
        hintBar.setHints(hints, rightText = HINT_RIGHT)
    }

    /** 聚焦当前选中的筛选 chip（网格第一行 ↑ / 空列表时用）。 */
    private fun focusSelectedChip(): Boolean {
        val chip = filterChips[filter] ?: return false
        chip.requestFocus()
        return true
    }

    /** 从 chip / 搜索 chip 按 ↓ 回网格：按记忆的卡片恢复，没有记忆则回第 0 项。 */
    private fun focusGridFromChips() {
        if (!::grid.isInitialized || grid.items.isEmpty()) return
        val uid = grid.focusedUid
        if (uid != null) {
            grid.focusByUid(uid)
        } else {
            grid.focusIndex(0)
        }
    }

    private fun buildSidebar(): LinearLayout {
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Shapes.roundRect(0xFF110E0C.toInt(), 0f, color(R.color.outline), dp(0.5f).coerceAtLeast(1))
            // 左内缩 36 设计 dp = 72px：分类项不落安全区外
            setDesignPadding(36f, 11f, 9f, 9f)
            clipChildren = false
        }
        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        // 品牌标：深色底 + 细描边 + 暖白火焰小图标（橙色只保留给焦点环）
        val logo = FrameLayout(this).apply {
            background = Shapes.roundRect(
                0xFF2A1F18.toInt(),
                UiScale.dpf(7f),
                color(R.color.outline),
                dp(1f).coerceAtLeast(1),
            )
        }
        val flame = ImageView(this).apply {
            setImageResource(R.drawable.ic_logo_flame)
            setColorFilter(color(R.color.on_surface))
        }
        logo.addView(flame, FrameLayout.LayoutParams(dp(11f), dp(11f), Gravity.CENTER))
        brandRow.addView(logo, LinearLayout.LayoutParams(dp(21f), dp(21f)))
        val brandTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brandTexts.addView(textView("HowToCook", 10.5f, color(R.color.on_surface), bold = true))
        brandTexts.addView(textView("离线菜谱 · ${repo.recipeCount} 道", 8.5f, color(R.color.on_surface_variant)))
        brandRow.addView(brandTexts, linearParams(width = 0, left = 6f).apply { weight = 1f })
        side.addView(brandRow, linearParams(bottom = 4f))

        side.addView(sectionLabel("分类"))
        val all = Widgets.sidebarItem(this, "全部", "${repo.recipeCount}") { selectCategory(RecipeRepository.ALL_CATEGORIES) }
        all.id = View.generateViewId()
        categoryItems[RecipeRepository.ALL_CATEGORIES] = all
        side.addView(all, linearParams(height = dp(24f)))
        repo.categories().forEach { cat ->
            val item = Widgets.sidebarItem(this, cat.nameZh, "${cat.count}") { selectCategory(cat.key) }
            item.id = View.generateViewId()
            categoryItems[cat.key] = item
            side.addView(item, linearParams(height = dp(24f), top = 0.5f))
        }
        return side
    }

    private fun sectionLabel(text: String): TextView =
        textView(text, 7.5f, color(R.color.text_tertiary), bold = true).apply {
            setDesignPadding(6f, 6f, 0f, 3f)
        }

    private fun updateSidebarSelection() {
        categoryItems.forEach { (key, item) -> item.isSelected = key == categoryKey }
    }

    private fun selectCategory(key: String) {
        if (categoryKey == key) return
        categoryKey = key
        refresh(resetScroll = true)
        focusFirstCardOrChip()
    }

    /** [resetScroll] = true：切换分类 / 筛选后回到顶部并清掉 uid 记忆（不再有页码）。 */
    private fun refresh(resetScroll: Boolean) {
        val base = repo.recipesByCategory(categoryKey)
        val items = RecipeFilters.apply(base, filter)
        val isEmpty = items.isEmpty()
        gridRecycler.visibility = if (isEmpty) View.GONE else View.VISIBLE
        emptyText.visibility = if (isEmpty) View.VISIBLE else View.GONE
        grid.submit(items, resetScroll = resetScroll)
        updateHeader(base.size, items.size)
        updateSidebarSelection()
        updateChips()
        updateCountText()
    }

    private fun updateHeader(baseCount: Int, filteredCount: Int) {
        val categoryName = if (categoryKey == RecipeRepository.ALL_CATEGORIES) {
            "全部菜谱"
        } else {
            repo.categories().firstOrNull { it.key == categoryKey }?.nameZh ?: categoryKey
        }
        headTitle.text = categoryName
        headCount.text = if (filter == RecipeFilter.ALL) {
            "$baseCount 道 · 按分类浏览"
        } else {
            "$baseCount 道中筛出 $filteredCount 道"
        }
    }

    private fun updateChips() {
        filterChips.forEach { (f, chip) -> chip.isSelected = f == filter }
    }

    private fun updateCountText() {
        if (!::countText.isInitialized || !::grid.isInitialized) return
        countText.text = "共 ${grid.items.size} 道"
    }

    private fun focusFirstCardOrChip() {
        if (grid.items.isEmpty()) {
            filterChips[filter]?.requestFocus()
        } else {
            grid.focusIndex(0)
        }
    }

    /** 焦点丢失（从详情返回 / 重建）时按 uid 恢复，找不到回第 0 项。 */
    private fun restoreGridFocus() {
        if (grid.items.isEmpty()) {
            filterChips[filter]?.requestFocus()
            return
        }
        val uid = grid.focusedUid ?: restoreUid
        if (uid != null) {
            grid.focusByUid(uid)
        } else {
            grid.focusIndex(0)
        }
    }

    private fun toggleFavorite(recipe: Recipe) {
        val nowFavorite = store.toggleFavorite(recipe.uid)
        toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
    }

    companion object {
        private const val HINT_RIGHT = "分类 · 离线"
        private const val KEY_CATEGORY = "catalog_category"
        private const val KEY_FILTER = "catalog_filter"
        private const val KEY_FOCUS_UID = "catalog_focus_uid"
        private const val EXTRA_CATEGORY = "category"
        private const val EXTRA_FILTER = "filter"

        /**
         * 分类页入口：深链 `howtocooktv://category/<key>` 用 [categoryKey]（空 / 非法则「全部」）；
         * 0.4.0 首页场景卡另可带初始筛选 [filter]（null / ALL 表示「全部」）。
         */
        fun intent(context: Context, categoryKey: String? = null, filter: RecipeFilter? = null): Intent =
            Intent(context, CatalogActivity::class.java).apply {
                if (!categoryKey.isNullOrBlank()) putExtra(EXTRA_CATEGORY, categoryKey)
                if (filter != null && filter != RecipeFilter.ALL) putExtra(EXTRA_FILTER, filter.key)
            }
    }
}
