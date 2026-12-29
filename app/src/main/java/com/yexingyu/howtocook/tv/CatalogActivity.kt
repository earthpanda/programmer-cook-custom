package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.RecipeCatalog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.yexingyu.howtocook.tv.data.FocusMemory
import com.yexingyu.howtocook.tv.data.FocusMemoryContext
import com.yexingyu.howtocook.tv.data.FocusScreens
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.logic.GridNavigation
import com.yexingyu.howtocook.tv.logic.RecipeFilter
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.ui.CardSubtitle
import com.yexingyu.howtocook.tv.ui.ContinuousRecipeGrid
import com.yexingyu.howtocook.tv.ui.FocusTier
import com.yexingyu.howtocook.tv.ui.FocusVisual
import com.yexingyu.howtocook.tv.ui.Fonts
import com.yexingyu.howtocook.tv.ui.GridClipLayout
import com.yexingyu.howtocook.tv.ui.HorizontalFocusGuard
import com.yexingyu.howtocook.tv.ui.TextMetrics
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TopNavBar
import com.yexingyu.howtocook.tv.ui.TopNavTab
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvRadii
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.installFocusScale
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * 分类页（vc28「宋韵食帖」A 方案 · 宋体标题 + 朱砂点色 + 三列大卡）：
 * - **全站顶栏导航**（[TopNavBar]）：`attachTopNav(currentTab = TopNavTab.CATALOG, …)`，内容从 `CONTENT_TOP_DP`（52 设计 dp）起、
 *   左右 `SIDE_INSET_DP`（40）；顶栏样式归 WA，本页不动；
 * - **左列 10 个分类磁贴**（[TILE_COLUMN_WIDTH_DP] 136 设计 dp，可纵向滚动，带常显极细浅褐 `rule_main` 滚动位置指示
 *   （vc32 G-04：右移留间隙不压焦点环）+ 上下纸底渐隐 + 底部 [TILE_LIST_BOTTOM_PAD_DP] 留白，`clipToPadding=false`
 *   保证焦点四边橙环完整）：84 设计 dp 水彩图标（`ic_cat_*`，框内 4 设计 dp 内边距防贴边）+
 *   **宋体 600 16 设计 sp** 分类名 + 黑体 11 设计 sp 件数；**当前分类 = 左缘 1 设计 dp 朱砂竖杠 + 名称转朱砂**；
 *   方向键 ↑↓ 走 10 类（跳过置灰）、OK = 切换分类、→ 进右列（网格）、最上 ↑ 回顶栏；
 * - **右列**：筛选 chips（全部筛选 / 30 分钟内 / 难度 ≤2 / 15 分钟内 / 新手友好 / 空气炸锅，带当前分类命中数；
 *   样式 = 纸白底 `paper_frame` + 1px `rule_card` 圆角 4 设计 dp，**选中 = 朱砂细框 + 朱砂字**；命中 0 → 置灰 + 不可聚焦；聚焦 = 3px 橙环）
 *   + 「共 N 道」+ **3 列连续纵向滚动网格**（[ContinuousRecipeGrid]，[ContinuousRecipeGrid.COLUMNS] = 3；vc28 新网格卡 =
 *   16:9 封面 3 设计 dp 圆角 + 1px rule_card + 轻阴影 + 下方无卡底直排宋体卡名 15 设计 sp / 黑体 meta 10 设计 sp）；
 *   保留 [GridClipLayout] 视口裁剪、按 uid 恢复焦点与滚动、连续加载（到底追加下一批）、BACK 语义；
 * - 焦点 / 几何邻接：顶栏 tab ↓ → 当前分类磁贴；磁贴 ↑↓ 走 10 类（最上 ↑ → 顶栏）、→ 进网格；筛选 chip ↑ → 当前分类磁贴、
 *   ↓ → 网格、← 行首 → 当前分类磁贴；网格首行 ↑ → 当前筛选 chip、行首 ← → 当前分类磁贴；从详情返回按 uid 恢复焦点；
 * - 提示条随当前焦点区域（顶栏导航 / 分类磁贴 / 筛选 chip / 网格）；列表刷新同帧提交，不闪骨架。
 * 入口 [intent] 可带分类 key 与初始筛选（首页「30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥」内容行）。
 */
class CatalogActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var categoryScroll: ScrollView
    private lateinit var categoryColumn: LinearLayout
    private lateinit var filterRow: LinearLayout
    private lateinit var countText: TextView
    private lateinit var gridHost: FrameLayout
    private lateinit var gridRecycler: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var grid: ContinuousRecipeGrid

    /** 全站公共顶栏导航（WA 的 TopNavBar）：当前页 = 分类。 */
    private var topNav: TopNavBar? = null

    /** 左列分类磁贴（key = category.key）；顺序跟 [CatalogChips.orderIndex]（vc28 磁贴序）。 */
    private val categoryTiles = LinkedHashMap<String, CategoryTileView>()
    private val categoryLabels = LinkedHashMap<String, String>()
    private val categoryTotals = LinkedHashMap<String, Int>()
    private val filterChips = LinkedHashMap<RecipeFilter, TextView>()
    private var palettes: PlaceholderPaletteMap? = null

    private var categoryKey = RecipeRepository.ALL_CATEGORIES
    private var filter = RecipeFilter.ALL
    private var loaded = false

    /** 当前分类下每个筛选的命中数（渲染进筛选 chip 文案，并决定置灰 / 跳过焦点）。 */
    private var chipCounts: Map<RecipeFilter, Int> = emptyMap()

    /** 进程重建后要恢复焦点的卡片 uid（从详情返回 / 配置变化）。 */
    private var restoreUid: String? = null
    /** 深链 / 面板 `howtocooktv://category/<key>` 传入的分类（数据加载完成后校验并选中；非法则「全部」）。 */
    private var requestedCategory: String? = null
    /** 首页内容行传入的初始筛选 key（`RecipeFilter.key`；非法 / 缺省 → 全部）。 */
    private var requestedFilter: String? = null
    /** 是否有真实用户交互（仅真实交互后的焦点变化才写入 FocusMemory，避免程序初始设焦覆盖记忆）。 */
    private var userInteracted = false
    /** 程序性设焦恢复期间暂时抑制 FocusMemory 写入。 */
    private var suppressFocusMemorySave = false

    private val saveFocusMemoryRunnable = Runnable { saveFocusMemoryNow() }
    private val globalFocusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus ->
        if (newFocus != null && loaded && userInteracted && !suppressFocusMemorySave) {
            scheduleSaveFocusMemory()
        }
    }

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
        root.viewTreeObserver.addOnGlobalFocusChangeListener(globalFocusListener)
        // P0-2（vc18）：加载文字居中完整显示 —— 旧写法把 Gravity.CENTER(=17) 当成 width 传给 frameParams，
        // 文字被压成一列竖排贴左边；这里用 gravity = Gravity.CENTER 并让 TextView 自身居中。
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_3)).apply {
            gravity = Gravity.CENTER
            setDesignPadding(TvActivity.SAFE_SIDE_DP, 0f, TvActivity.SAFE_SIDE_DP, 0f)
        }
        root.addView(loadingView, frameParams(gravity = Gravity.CENTER))
        loadData()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val reqCategory = intent.getStringExtra(EXTRA_CATEGORY)
        val reqFilter = intent.getStringExtra(EXTRA_FILTER)
        if (!loaded) {
            requestedCategory = reqCategory
            requestedFilter = reqFilter
            return
        }
        applyEntryIntentOrMemory(reqCategory, reqFilter)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER -> userInteracted = true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        if (!loaded) return
        refreshClock()
        root.post {
            if (currentFocus == null) restoreGridFocus()
        }
    }

    override fun onPause() {
        if (::root.isInitialized) {
            root.removeCallbacks(saveFocusMemoryRunnable)
        }
        if (loaded && userInteracted) {
            saveFocusMemoryNow()
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::root.isInitialized) {
            root.removeCallbacks(saveFocusMemoryRunnable)
            root.viewTreeObserver.removeOnGlobalFocusChangeListener(globalFocusListener)
        }
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CATEGORY, categoryKey)
        outState.putString(KEY_FILTER, filter.key)
        val uid = if (::grid.isInitialized) grid.focusedUid else restoreUid
        if (uid != null) outState.putString(KEY_FOCUS_UID, uid)
    }

    /** 目录就绪（同步快路径 / 异步 preload 成功）后的内容构建与入口意图 / 记忆恢复。 */
    private fun onCatalogReady(catalog: RecipeCatalog) {
        val tReady = com.yexingyu.howtocook.tv.StartupTrace.nowMs()
        palettes = catalog.palettes
        loaded = true
        val requested = requestedCategory
        val reqFilter = requestedFilter
        requestedCategory = null
        requestedFilter = null
        val tBuild = com.yexingyu.howtocook.tv.StartupTrace.nowMs()
        if (restoreUid != null) {
            buildContent()
            refresh(resetScroll = true)
            centerCurrentTileAfterLayout(smooth = false)
            grid.focusByUid(restoreUid)
        } else {
            buildContent()
            applyEntryIntentOrMemory(requested, reqFilter)
        }
        com.yexingyu.howtocook.tv.StartupTrace.markExtra(
            "catalog_ready_done",
            "fast=true build=${tBuild - tReady}ms total=${com.yexingyu.howtocook.tv.StartupTrace.nowMs() - tReady}ms",
        )
    }

    private fun loadData() {
        // vc60（CATALOG-UX P2）：仓库目录已解析完成（热缓存 / 后台预热命中）→ 同步快路径：
        // 不经 Dispatchers.IO 那一跳、也不显示「正在加载菜谱…」占位帧（首帧直接是真实内容）。
        if (repo.isCatalogLoaded) {
            onCatalogReady(repo.catalog())
            return
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { catalog -> onCatalogReady(catalog) },
                onFailure = { error ->
                    loadingView.text = getString(
                        R.string.main_status_failed,
                        error.message ?: error.javaClass.simpleName,
                    )
                },
            )
        }
    }

    /**
     * 处理入口 Intent（显式 EXTRA_CATEGORY / EXTRA_FILTER）或恢复 FocusMemory：
     * - 显式传了 category / filter：切换并立即刷新，覆写 FocusMemory，左列居中显示并聚焦对应区域；
     * - 未显式传入：读取 `store.focusMemory(FocusScreens.CATALOG)` 恢复上次上下文与焦点，若为 null 则走默认焦点。
     */
    private fun applyEntryIntentOrMemory(reqCategory: String?, reqFilter: String?) {
        val hasExplicitCategory = !reqCategory.isNullOrBlank()
        val hasExplicitFilter = !reqFilter.isNullOrBlank()
        restoreUid = null
        suppressFocusMemorySave = true
        try {
            if (hasExplicitCategory || hasExplicitFilter) {
                if (hasExplicitCategory) {
                    categoryKey = if (repo.categories().any { it.key == reqCategory }) {
                        reqCategory
                    } else {
                        RecipeRepository.ALL_CATEGORIES
                    }
                    filter = if (hasExplicitFilter) RecipeFilter.fromKey(reqFilter) else RecipeFilter.ALL
                } else {
                    filter = RecipeFilter.fromKey(reqFilter)
                }
                refresh(resetScroll = true)
                val targetTag = if (hasExplicitCategory) FOCUS_TAG_TILE else FOCUS_TAG_CHIP
                store.saveFocusMemory(
                    FocusScreens.CATALOG,
                    FocusMemory(
                        focusTag = targetTag,
                        context = FocusMemoryContext(
                            categoryKey = categoryKey,
                            filterKey = filter.key,
                        ),
                    ),
                )
                centerCurrentTileAfterLayout(smooth = false)
                if (hasExplicitCategory) {
                    if (!focusSelectedCategoryTile()) focusCurrentNavTabOrGrid()
                } else {
                    focusSelectedChip()
                }
                return
            }

            val saved = store.focusMemory(FocusScreens.CATALOG)
            if (saved == null) {
                refresh(resetScroll = true)
                // §10（vc18 P1-1）：从顶栏停留切换进入后焦点留在当前 tab（分类），按 ↓ 再进内容（不再自动聚焦首卡）
                focusCurrentNavTabOrGrid()
                return
            }

            val savedCategory = saved.context?.categoryKey
            if (!savedCategory.isNullOrBlank() &&
                (savedCategory == RecipeRepository.ALL_CATEGORIES || repo.categories().any { it.key == savedCategory })
            ) {
                categoryKey = savedCategory
            }
            val savedFilter = saved.context?.filterKey
            if (!savedFilter.isNullOrBlank()) {
                filter = RecipeFilter.fromKey(savedFilter)
            }
            refresh(resetScroll = true)
            centerCurrentTileAfterLayout(smooth = false)
            restoreFromFocusMemory(saved)
        } finally {
            root.post { suppressFocusMemorySave = false }
        }
    }

    private fun restoreFromFocusMemory(saved: FocusMemory) {
        when (saved.focusTag) {
            FOCUS_TAG_TILE -> {
                if (!focusSelectedCategoryTile()) focusCurrentNavTabOrGrid()
            }
            FOCUS_TAG_CHIP -> {
                focusSelectedChip()
            }
            FOCUS_TAG_NAV -> {
                focusCurrentNavTabOrGrid()
            }
            FOCUS_TAG_GRID, null -> {
                if (saved.focusTag == FOCUS_TAG_GRID || saved.recipeUid != null || saved.itemIndex != null) {
                    if (grid.items.isNotEmpty()) {
                        val uidIndex = saved.recipeUid?.let { uid ->
                            grid.items.indexOfFirst { it.uid == uid }.takeIf { it >= 0 }
                        }
                        val targetIndex = uidIndex
                            ?: saved.itemIndex?.takeIf { it in grid.items.indices }
                            ?: 0
                        grid.focusIndex(targetIndex)
                    } else {
                        focusFirstEnabledChip()
                    }
                } else {
                    focusCurrentNavTabOrGrid()
                }
            }
            else -> focusCurrentNavTabOrGrid()
        }
    }

    private fun centerCurrentTileAfterLayout(smooth: Boolean) {
        if (!::categoryScroll.isInitialized) return
        categoryScroll.post {
            currentTile()?.let { centerTileInScroll(it, smooth = smooth) }
        }
    }

    /** 内容区顶部起点（设计 dp）：已挂公共顶栏 → `CONTENT_TOP_DP`；顶栏缺失时退回顶部安全区。 */
    private fun contentTopInsetDp(): Float =
        if (topNav != null) TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP

    private fun refreshClock() {
        val now = Calendar.getInstance()
        topNav?.setClock(HomeContent.clockLine(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)))
    }

    /**
     * 顶栏 tab 停留（[TopNavBar] 去抖后回调，需最近有真实用户方向键）/ 点击 / OK 选中：分类 = 当前页；其余进对应页面。
     * 切页防堆栈（vc22）：统一走 [TopNavBar.switchTab]（CLEAR_TOP | SINGLE_TOP + startActivity + finish）→
     * 栈里始终只有「MainActivity → 当前 tab 页」，任意 tab 页按 BACK 直接回首页；
     * 回首页带 [MainActivity.EXTRA_FOCUS_NAV_TAB] → 首页把焦点停在顶栏「推荐」tab（当前 tab 不会再次触发停留切换）。
     */
    private fun onNavTabSelected(tab: TopNavTab) {
        if (tab != TopNavTab.CATALOG && loaded && userInteracted) {
            root.removeCallbacks(saveFocusMemoryRunnable)
            saveFocusMemoryNow()
        }
        when (tab) {
            TopNavTab.RECOMMEND -> TopNavBar.switchTab(
                this,
                Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true),
            )
            // 当前页 = 当前 tab：no-op（dwell 本身也不会触发）
            TopNavTab.CATALOG -> Unit
            TopNavTab.FAVORITES -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
            TopNavTab.RECENT -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
            TopNavTab.SEARCH -> TopNavBar.switchTab(this, SearchActivity.intent(this, query = null))
        }
    }

    private fun buildContent() {
        root.removeAllViews()

        // 全站顶栏导航（品牌 + 5 tab + 时间 / 离线 / 齿轮设置）：替代 v0.5.0 左侧大分类栏
        val nav = attachTopNav(
            currentTab = TopNavTab.CATALOG,
            onSelect = { tab -> onNavTabSelected(tab) },
            onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
        )
        topNav = nav
        nav?.tabViews()?.forEach { tab ->
            tab.setOnKeyListener { _, keyCode, event -> onNavKey(keyCode, event) }
        }
        nav?.settingsView()?.let { gear ->
            gear.setOnKeyListener { _, keyCode, event -> onNavKey(keyCode, event) }
        }
        refreshClock()

        // 内容区（vc28 宋韵食帖）：顶栏下方（52 设计 dp）起、左右 40 设计 dp 安全边距、底部让出提示条；
        // 左列 = 10 个分类磁贴（136 设计 dp，可纵向滚动）；右列 = 筛选 chips 行 + 3 列网格（撑满剩余高度）
        // vc26 裁剪保留：页面级 clipChildren / clipToPadding = true（chips / 磁贴 / 卡片焦点环都画在自身 bounds 内）
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = true
            clipToPadding = true
            setDesignPadding(TopNavBar.SIDE_INSET_DP, 0f, TopNavBar.SIDE_INSET_DP, 0f)
        }
        root.addView(
            content,
            frameParams(
                height = ViewGroup.LayoutParams.MATCH_PARENT,
                top = contentTopInsetDp(),
                bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP,
            ),
        )

        // ---- 左列：10 个分类磁贴（84 设计 dp 水彩图标 + 宋体 600 16 分类名 + 黑体 11 件数；可纵向滚动）----
        categoryColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
        }
        val fadePaint = Paint()
        categoryScroll = object : ScrollView(this) {
            override fun requestChildRectangleOnScreen(child: View, rectangle: Rect, immediate: Boolean): Boolean {
                val targetTile = (child as? CategoryTileView) ?: (findFocus() as? CategoryTileView)
                if (targetTile != null) {
                    centerTileInScroll(targetTile, smooth = true)
                } else {
                    centerTileInScroll(child, smooth = true)
                }
                return true
            }

            /**
             * vc32（G-04）：左列上下沿 [TILE_FADE_DP] 设计 dp 纸底渐隐 —— 滚出视口的磁贴柔和淡出，不再硬切。
             * 画在子 View 之后（盖在视口最上 / 最下窄条）；焦点磁贴由 [TILE_SCROLL_PAD_DP]（12 > 10）避开渐隐区。
             * CATALOG-RAIL-FIX：ScrollView.dispatchDraw 的 canvas 处于内容坐标系，必须叠加 scrollY 才能钉在视口上下沿，
             * 否则滚动后下渐隐带会上移并横切居中磁贴文字（「水产」等）。
             */
            override fun dispatchDraw(canvas: Canvas) {
                super.dispatchDraw(canvas)
                val fade = dp(TILE_FADE_DP)
                if (fade <= 0 || width <= 0 || height <= 0) return
                val paper = color(R.color.bg_0)
                val clear = paper and 0x00FFFFFF
                val topY = scrollY.toFloat()
                val bottomY = (scrollY + height).toFloat()
                fadePaint.shader = LinearGradient(
                    0f, topY, 0f, topY + fade.toFloat(), paper, clear, Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, topY, width.toFloat(), topY + fade.toFloat(), fadePaint)
                fadePaint.shader = LinearGradient(
                    0f, bottomY - fade.toFloat(), 0f, bottomY, clear, paper, Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, bottomY - fade.toFloat(), width.toFloat(), bottomY, fadePaint)
            }
        }.apply {
            // vc29（QA-VC28-08）：左列 10 枚磁贴一屏只放得下 3 枚 —— 常显极细滚动位置指示（2 设计 dp 滑块，不淡出）；
            // vc32（G-04）：滑块颜色改浅褐 rule_main #D9C9AE（不再用朱砂，避免被误当成「当前分类朱砂竖杠」），
            // 右侧留 [TILE_SCROLLBAR_GAP_DP] 间隙（≥6 设计 dp）→ 滚动条不压磁贴 / 焦点环
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY)
            setScrollBarSize(dp(TILE_SCROLLBAR_SIZE_DP).coerceAtLeast(2))
            setVerticalScrollbarThumbDrawable(Shapes.roundRect(color(R.color.rule_main), UiScale.dpf(TILE_SCROLLBAR_SIZE_DP / 2f)))
            isFocusable = false
            isFocusableInTouchMode = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = true
            // vc32（G-04）：焦点环底边不再被容器硬切 —— clipToPadding = false（子 View 的可视区扩到 padding 盒），
            // 上下 padding ≥ [TILE_FADE_DP]（10 设计 dp ≥ 8）：末枚「甜品」/ 中部「早餐」焦点四边橙环完整
            clipToPadding = false
            setPadding(0, dp(TILE_ROW_PAD_V_DP), 0, dp(TILE_LIST_BOTTOM_PAD_DP))
        }
        // vc32（G-04）：子列右侧收 [TILE_SCROLLBAR_GAP_DP] 间隙（滚动条画在 ScrollView 右缘 → 不压磁贴 / 焦点环）
        categoryScroll.addView(
            categoryColumn,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = dp(TILE_SCROLLBAR_GAP_DP)
            },
        )
        content.addView(
            categoryScroll,
            LinearLayout.LayoutParams(dp(TILE_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT),
        )
        buildCategoryTiles()

        // ---- 右列：筛选 chips 行 + 3 列连续纵向滚动网格 ----
        val rightColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = true
        }
        content.addView(
            rightColumn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(TILE_COLUMN_GAP_DP)
            },
        )
        filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true // chip 环在自身 bounds 内，行恢复裁剪（不越界）
        }
        RecipeFilter.entries.forEach { f ->
            val chip = Widgets.chip(this, f.label, CHIP_SP)
            chip.id = View.generateViewId()
            chip.setDesignPadding(CHIP_PAD_H_DP, CHIP_PAD_V_DP, CHIP_PAD_H_DP, CHIP_PAD_V_DP)
            // vc28 筛选 chip：纸白底 + 1px rule_card 圆角 4 设计 dp；选中 = 朱砂细框 + 朱砂字；聚焦 = 3px 橙环
            styleFilterChip(chip)
            chip.setOnClickListener {
                if (!chip.isEnabled || !chip.isFocusable) return@setOnClickListener
                userInteracted = true
                if (filter != f) {
                    filter = f
                    refresh(resetScroll = true)
                    scheduleSaveFocusMemory()
                    // HTC-20261229-CATALOG-FILTER-FOCUS：点击筛选 chip 后焦点留当前 chip（不自动跳首卡），用户按 ↓ 再进网格
                    if (chip.isEnabled && chip.isFocusable) {
                        chip.requestFocus()
                    } else {
                        focusSelectedChip()
                    }
                }
            }
            // 筛选 chip 的焦点链：↑ → 顶栏当前「分类」tab；↓ → 网格（按记忆卡片 / 首卡）；行首 ← 原地停住；行尾 → 原地停住（vc64 严格水平带）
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
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        focusCurrentNavTab()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> f == CatalogChips.firstAvailable(chipCounts)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> f == CatalogChips.lastAvailable(chipCounts)
                    else -> false
                }
            }
            filterChips[f] = chip
            filterRow.addView(
                chip,
                linearParams(
                    width = ViewGroup.LayoutParams.WRAP_CONTENT,
                    left = if (f == RecipeFilter.entries.first()) 0f else CHIP_GAP_DP,
                ),
            )
        }
        filterRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        countText = textView("", COUNT_SP, color(R.color.t_3)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        filterRow.addView(countText)
        rightColumn.addView(filterRow, linearParams(top = 2f))

        // ---- 3 列连续纵向滚动网格（撑满右列剩余高度；vc28：3 列大卡，见 ContinuousRecipeGrid.COLUMNS）----
        // vc26（#3 快速连按 ↓ 重叠修复）：gridHost 用 [GridClipLayout]（dispatchDraw 显式 clipRect）把网格裁在
        // 自己的视口里 —— 滚动时 top<0 的半行卡片绝不画到上方 chips 行 / 顶栏上（旧写法 clipChildren=false 完全不裁）
        gridHost = GridClipLayout(this)
        rightColumn.addView(
            gridHost,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(GRID_TOP_GAP_DP)
            },
        )
        gridRecycler = RecyclerView(this)
        gridHost.addView(
            gridRecycler,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        emptyText = textView("", EMPTY_SP, color(R.color.t_2)).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
            setLineSpacing(0f, 1.3f)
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
            onOpen = { recipe ->
                userInteracted = true
                saveFocusMemoryNow()
                startActivity(DetailActivity.intent(this, recipe.id))
            },
            onLongPress = { recipe -> toggleFavorite(recipe) },
            columns = CATALOG_GRID_COLUMNS,
            coverRadiusDesign = CATALOG_COVER_RADIUS_DP,
        )
        grid.onDataChanged = { updateCountText() }
        grid.onWindowChanged = {}
        // 网格第一行按 ↑ → 当前选中的筛选 chip；第一行卡片的 nextFocusUpId 也指向它作兜底
        grid.upFocusTargetId = { filterChips[filter]?.id ?: View.NO_ID }
        grid.onUpFromFirstRow = { focusSelectedChip() }
        // HTC-20261229-CATALOG-LEFT-ANY-ROW（明确跨带例外）：
        // 分类页右网格任意行第 1 列按 ← 直接回到左列当前选中分类磁贴（不受同水平带限制，允许左栏居中跟随）
        grid.onLeftEdge = {
            focusSelectedCategoryTile()
            true
        }

        // vc26（#3）：顶栏 attach 在内容之前，内容后加会排到顶栏之后 —— 再把顶栏置顶一次（z 序 = 顶栏压住一切内容，
        // 与首页 MainActivity 的二次 bringToFront 同款；配合 elevation 2 设计 dp 双保险）
        topNav?.bringToFront()
    }

    // ---------------------------------------------------------------- 顶栏 / 分类磁贴

    /** 顶栏 tab / 齿轮上的方向键：↓ 回左列当前分类磁贴（几何邻接）；其余交系统。 */
    private fun onNavKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return focusSelectedCategoryTile()
        return false
    }

    /**
     * 左列 10 个分类磁贴（vc28 宋韵食帖）：按 [CatalogChips.CATEGORY_ORDER]（磁贴序）排，每个磁贴带真实件数。
     * 「全部」不再是磁贴（默认未选分类 = ALL → 无磁贴高亮）；数据里多出来的分类按数据顺序追加在末尾。
     */
    private fun buildCategoryTiles() {
        categoryTiles.clear()
        categoryLabels.clear()
        categoryTotals.clear()
        categoryColumn.removeAllViews()
        val categories = repo.categories().sortedBy { CatalogChips.orderIndex(it.nameZh) }
        categories.forEach { cat ->
            categoryLabels[cat.key] = cat.nameZh
            categoryTotals[cat.key] = cat.count
        }
        categories.forEachIndexed { index, cat ->
            val tile = CategoryTileView(this, cat.key)
            tile.id = View.generateViewId()
            tile.setOnClickListener {
                if (!tile.isEnabled || !tile.isFocusable) return@setOnClickListener
                selectCategory(cat.key)
            }
            tile.onFocusChanged = { focused ->
                if (focused) {
                    centerTileInScroll(tile, smooth = true)
                    scheduleSaveFocusMemory()
                }
            }
            tile.setOnKeyListener { _, keyCode, event -> onTileKey(cat.key, keyCode, event) }
            categoryColumn.addView(
                tile,
                linearParams(
                    width = ViewGroup.LayoutParams.MATCH_PARENT,
                    height = ViewGroup.LayoutParams.WRAP_CONTENT,
                    top = if (index == 0) 0f else TILE_GAP_DP,
                ),
            )
            categoryTiles[cat.key] = tile
        }
    }

    /**
     * 磁贴方向键（vc28 / vc64）：↑↓ 上下走 10 类（跳过置灰）；最上 ↑ → 顶栏当前 tab（分类）、最下 ↓ 原地停住；
     * OK / 点击 = 切换分类；→ 仅跳到同一水平带内的第 0 列可见网格卡片，无同水平带卡片时原地停住；← 原地停住。
     */
    private fun onTileKey(key: String, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val order = categoryTiles.keys.toList()
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                val prev = CatalogTiles.neighbor(order, key, -1, categoryTotals)
                if (prev != null) {
                    categoryTiles[prev]?.requestFocus()
                    true
                } else {
                    topNav?.focusTab(TopNavTab.CATALOG) ?: true
                }
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                val next = CatalogTiles.neighbor(order, key, +1, categoryTotals)
                if (next != null) categoryTiles[next]?.requestFocus()
                true
            }
            // HTC-20261229-CATALOG-LEFT-ANY-ROW：左列磁贴按 → 自然进入右侧网格（优先记忆/最近卡，空网格停磁贴不锁死）
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (::grid.isInitialized && grid.items.isNotEmpty()) {
                    focusGridFromChips()
                }
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> true
            else -> false
        }
    }

    /** 磁贴：名称 + 件数 + 水彩图标 + 当前态（朱砂竖杠 + 朱砂名）；数量 0 置灰 + 不可点 + 不可聚焦。 */
    private fun updateCategoryTiles() {
        categoryTiles.forEach { (key, tile) ->
            val count = categoryTotals[key] ?: 0
            val available = count > 0
            val name = categoryLabels[key] ?: key
            tile.bind(
                name = name,
                count = count,
                iconRes = CatalogTiles.iconRes(name),
                selected = key == categoryKey,
                available = available,
            )
        }
        // 顶栏 tab / 齿轮按 ↓ → 当前选中的分类磁贴（未选分类 / 全部 → 第一个可用磁贴；几何邻接，不乱落）
        val downId = currentTile()?.id ?: View.NO_ID
        topNav?.tabViews()?.forEach { it.nextFocusDownId = downId }
        topNav?.settingsView()?.nextFocusDownId = downId
    }

    /** 当前分类对应的磁贴；当前无选中（「全部」）或该磁贴置灰时退回第一个可用磁贴。 */
    private fun currentTile(): CategoryTileView? =
        categoryTiles[categoryKey]?.takeIf { it.isEnabled } ?: categoryTiles.values.firstOrNull { it.isEnabled }

    /** 将左侧分类磁贴滚动到 `categoryScroll` 垂直居中位置（边界处自动钳制到 `[0, maxScrollY]`）。 */
    private fun centerTileInScroll(tile: View, smooth: Boolean) {
        if (!::categoryScroll.isInitialized || !::categoryColumn.isInitialized) return
        if (categoryScroll.height <= 0 || tile.height <= 0) {
            categoryScroll.post {
                if (::categoryScroll.isInitialized && categoryScroll.height > 0 && tile.height > 0) {
                    centerTileInScroll(tile, smooth)
                }
            }
            return
        }
        val maxScrollY = (categoryScroll.paddingTop + categoryColumn.height + categoryScroll.paddingBottom - categoryScroll.height)
            .coerceAtLeast(0)
        val tileCenterY = categoryScroll.paddingTop + categoryColumn.top + tile.top + tile.height / 2
        val targetY = (tileCenterY - categoryScroll.height / 2).coerceIn(0, maxScrollY)
        if (smooth) {
            categoryScroll.smoothScrollTo(0, targetY)
        } else {
            categoryScroll.scrollTo(0, targetY)
        }
    }

    private fun scheduleSaveFocusMemory() {
        if (!loaded || !userInteracted || suppressFocusMemorySave || !::root.isInitialized) return
        root.removeCallbacks(saveFocusMemoryRunnable)
        root.postDelayed(saveFocusMemoryRunnable, FOCUS_SAVE_DEBOUNCE_MS)
    }

    private fun saveFocusMemoryNow() {
        if (!loaded || suppressFocusMemorySave) return
        val memory = captureCurrentFocusMemory() ?: return
        store.saveFocusMemory(FocusScreens.CATALOG, memory)
    }

    private fun captureCurrentFocusMemory(): FocusMemory? {
        if (!loaded) return null
        val focus = currentFocus
        val focusTag = when {
            isFocusInView(focus, gridRecycler) -> FOCUS_TAG_GRID
            focus is CategoryTileView -> FOCUS_TAG_TILE
            filterChips.values.any { it === focus } -> FOCUS_TAG_CHIP
            topNav?.let { isFocusInView(focus, it) } == true -> FOCUS_TAG_NAV
            else -> null
        }
        val uid = if (::grid.isInitialized) grid.focusedUid else null
        val idx = if (uid != null && ::grid.isInitialized) {
            grid.items.indexOfFirst { it.uid == uid }.takeIf { it >= 0 }
        } else {
            null
        }
        val scrollY = when (focusTag) {
            FOCUS_TAG_GRID -> if (::gridRecycler.isInitialized) gridRecycler.computeVerticalScrollOffset().coerceAtLeast(0) else null
            FOCUS_TAG_TILE -> if (::categoryScroll.isInitialized) categoryScroll.scrollY.coerceAtLeast(0) else null
            else -> null
        }
        return FocusMemory(
            focusTag = focusTag,
            recipeUid = uid,
            itemIndex = idx,
            scrollY = scrollY,
            context = FocusMemoryContext(
                categoryKey = categoryKey,
                filterKey = filter.key,
            ),
        )
    }

    private fun isFocusInView(focus: View?, container: View): Boolean {
        var cur: View? = focus
        while (cur != null) {
            if (cur === container) return true
            cur = cur.parent as? View
        }
        return false
    }

    /**
     * 筛选 chip 样式（vc28 宋韵食帖）：纸白底 `paper_frame` + 1px `rule_card` 圆角 4 设计 dp；
     * **选中 = 朱砂细框 + 朱砂字**；聚焦 = 3px 橙焦点环（`ring` #D9741F，全屏唯一橙；不放大、不发光）。
     */
    private fun styleFilterChip(chip: TextView) {
        val cinnabar = color(R.color.cinnabar)
        chip.background = FocusVisual.chipStates(
            context = this,
            radiusDesign = CHIP_RADIUS_DP,
            normalBg = color(R.color.paper_frame),
            normalStroke = color(R.color.rule_card),
            selectedStroke = cinnabar,
            focusedBg = color(R.color.paper_frame),
        )
        chip.setTextColor(
            Shapes.colorStateList(
                Shapes.STATE_SELECTED_FOCUSED to cinnabar,
                Shapes.STATE_SELECTED to cinnabar,
                Shapes.STATE_PRESSED to color(R.color.t_1),
                Shapes.STATE_FOCUSED to color(R.color.t_1),
                Shapes.STATE_DEFAULT to color(R.color.t_2),
            ),
        )
    }

    // ---------------------------------------------------------------- 焦点落点

    /** 把焦点放到顶栏当前 tab（分类）；§10：从顶栏停留切换进入后焦点留在该 tab，按 ↓ 才进内容。 */
    private fun focusCurrentNavTab(): Boolean = topNav?.focusTab(TopNavTab.CATALOG) ?: false

    /** 首次进入的默认焦点：优先顶栏当前 tab；顶栏缺失（异常兜底）才退回内容默认焦点（首卡 / 可用筛选 chip）。 */
    private fun focusCurrentNavTabOrGrid() {
        if (!focusCurrentNavTab()) focusFirstCardOrChip()
    }

    /** 当前分类磁贴（可用才落；否则第一个可用磁贴；都没有返回 false）。 */
    private fun focusSelectedCategoryTile(): Boolean {
        val tile = currentTile() ?: return false
        tile.requestFocus()
        return true
    }

    /** 聚焦当前选中的筛选 chip；它无结果（已置灰）时跳到最近的可用 chip，再无则回分类 chip。 */
    private fun focusSelectedChip(): Boolean {
        val chip = filterChips[filter]
        if (chip != null && chip.isEnabled && chip.isFocusable) {
            chip.requestFocus()
            return true
        }
        return focusFirstEnabledChip()
    }

    /** 跳过置灰（无结果）的 chip：从当前选中的筛选起，先往后、再往前找最近的可用 chip。 */
    private fun focusFirstEnabledChip(): Boolean {
        val target = CatalogChips.focusOrder(filter, chipCounts).firstOrNull()
        if (target != null) {
            filterChips[target]?.requestFocus()
            return true
        }
        return focusSelectedCategoryTile()
    }

    /** 从筛选 chip 按 ↓ 回网格：按记忆的卡片恢复，没有记忆则回第 0 项。 */
    private fun focusGridFromChips() {
        if (!::grid.isInitialized || grid.items.isEmpty()) return
        val uid = grid.focusedUid
        if (uid != null) {
            grid.focusByUid(uid)
        } else {
            grid.focusIndex(0)
        }
    }

    // ---------------------------------------------------------------- 数据刷新

    /** 分类 chip OK：只按 OK（点击）才切换分类；切换后焦点留在该分类 chip 上（不自动跳走）。 */
    private fun selectCategory(key: String) {
        if (categoryKey == key) return
        userInteracted = true
        categoryKey = key
        refresh(resetScroll = true)
        categoryTiles[key]?.let { centerTileInScroll(it, smooth = true) }
        scheduleSaveFocusMemory()
    }

    /** [resetScroll] = true：切换分类 / 筛选后回到顶部并清掉 uid 记忆（不再有页码）。 */
    private fun refresh(resetScroll: Boolean) {
        val base = repo.recipesByCategory(categoryKey)
        // 命中数一次算全（6 个筛选 × 当前分类），渲染进 chip 文案并决定置灰 / 跳过焦点
        chipCounts = CatalogChips.counts(base)
        val items = RecipeFilters.apply(base, filter)
        val isEmpty = items.isEmpty()
        gridRecycler.visibility = if (isEmpty) View.GONE else View.VISIBLE
        emptyText.visibility = if (isEmpty) View.VISIBLE else View.GONE
        emptyText.text = CatalogChips.emptyText(filter, base.size)
        grid.submit(items, resetScroll = resetScroll)
        updateCategoryTiles()
        updateChips()
        updateCountText()
    }

    /**
     * 筛选 chip：文案 = `标签 命中数`（如「30 分钟内 156」）；命中 0 → 置灰（alpha 0.38）、不可点、
     * **不可聚焦**（方向键自动跳过）。当前选中项即使无结果也保持选中样式，但同样不可聚焦。
     */
    private fun updateChips() {
        filterChips.forEach { (f, chip) ->
            val count = chipCounts[f] ?: 0
            val available = CatalogChips.isAvailable(count)
            val label = CatalogChips.label(f, count)
            if (chip.text.toString() != label) chip.text = label
            chip.isSelected = f == filter
            chip.isEnabled = available
            chip.isFocusable = available
            chip.isFocusableInTouchMode = false
            chip.alpha = if (available) 1f else CHIP_DISABLED_ALPHA
            chip.contentDescription = label
        }
        HorizontalFocusGuard.wireHorizontalRow(RecipeFilter.entries.mapNotNull { filterChips[it] })
    }

    private fun updateCountText() {
        if (!::countText.isInitialized || !::grid.isInitialized) return
        val count = grid.items.size
        countText.text = "共 $count 道"
        // 无结果：结果计数与结果区一起置灰（只降对比，不闪烁）
        countText.alpha = if (count == 0) CHIP_DISABLED_ALPHA else 1f
    }

    private fun focusFirstCardOrChip() {
        if (grid.items.isEmpty()) {
            // 无结果：跳过置灰的筛选 chip，落到最近的可用 chip（再没有回分类 chip）
            focusFirstEnabledChip()
        } else {
            grid.focusIndex(0)
        }
    }

    /**
     * 焦点丢失（从详情返回 / 重建）时按 uid 恢复（必要时滚回原卡片）；
     * 还没进过网格（焦点本应在顶栏当前 tab）→ 保持 / 回到当前 tab，不抢首卡（§10）。
     */
    private fun restoreGridFocus() {
        val uid = grid.focusedUid ?: restoreUid
        if (uid == null) {
            focusCurrentNavTabOrGrid()
            return
        }
        if (grid.items.isEmpty()) {
            focusFirstEnabledChip()
            return
        }
        grid.focusByUid(uid)
    }

    private fun toggleFavorite(recipe: Recipe) {
        val nowFavorite = store.toggleFavorite(recipe.uid)
        toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
    }

    companion object {
        /** 分类页右侧网格列数（CATALOG-UX P1 Item 1：4 列）。 */
        const val CATALOG_GRID_COLUMNS = 4

        /** 分类页右侧网格封面圆角（设计 dp）：10 = 20px（与 TvRadii.PHOTO_MIN_DP 协调）。 */
        const val CATALOG_COVER_RADIUS_DP = 10f

        /** 「全部」的显示名（分类不再是磁贴：「全部」= 未选分类的默认状态；仅深链 / 文案兼容保留）。 */
        const val ALL_LABEL = "全部"

        /** 左列分类磁贴列宽（设计 dp）：136（notes ⑥ 120–140 区间）；84 图标 + 宋体 600 16 名称 + 黑体 11 件数。 */
        const val TILE_COLUMN_WIDTH_DP = 136f

        /** 左列与右列之间的间距（设计 dp）：12。 */
        const val TILE_COLUMN_GAP_DP = 12f

        /** 磁贴之间的纵向间距（设计 dp）：6。 */
        const val TILE_GAP_DP = 6f

        /** 磁贴列顶部呼吸位（设计 dp，vc32 G-04）：10（= 渐隐带高度，首枚磁贴焦点环不落进渐隐区）。 */
        const val TILE_ROW_PAD_V_DP = 10f

        /** 磁贴列底部留白（设计 dp，vc32 G-04）：10（≥ 8）—— 滚到底时末枚「甜品」焦点环四边完整、不贴视口底。 */
        const val TILE_LIST_BOTTOM_PAD_DP = 10f

        /** 磁贴列滚动位置指示条宽（设计 dp）：2（浅褐 rule_main #D9C9AE 圆角滑块，常显不淡出）。 */
        const val TILE_SCROLLBAR_SIZE_DP = 2f

        /** 滚动条与磁贴 / 焦点环的右侧间隙（设计 dp，vc32 G-04）：8（≥ 6）—— 滚动条不压焦点环。 */
        const val TILE_SCROLLBAR_GAP_DP = 8f

        /** 磁贴列上下沿纸底渐隐带高度（设计 dp，vc32 G-04）：10 —— 滚出项柔和淡出，不硬切。 */
        const val TILE_FADE_DP = 10f

        /** 磁贴列滚动到焦点时上下留的余量（设计 dp，vc32 G-04）：12（> 渐隐带 10）—— 焦点环不贴边也不落进渐隐。 */
        const val TILE_SCROLL_PAD_DP = 12f

        /** 筛选 chips 行与网格之间的间距（设计 dp）：8。 */
        const val GRID_TOP_GAP_DP = 8f

        /** 筛选 chip 圆角（设计 dp）：4（纸白底 + 1px rule_card；选中 = 朱砂细框 + 朱砂字）。 */
        const val CHIP_RADIUS_DP = 4f

        /** 筛选 / 计数 chip 字号（正文档 12.5 设计 sp = 25px）。 */
        const val CHIP_SP = 12.5f

        /** 筛选 chip 左右内边距（设计 dp）：从 11 收到 8，为「标签 + 命中数」让宽。 */
        const val CHIP_PAD_H_DP = 8f

        /** chip 上下内边距（设计 dp）：与 Widgets.chip 口径一致。 */
        const val CHIP_PAD_V_DP = 4.5f

        /** chip 之间的间距（设计 dp）。 */
        const val CHIP_GAP_DP = 5f

        /** 无结果 chip / 空结果计数的置灰透明度。 */
        const val CHIP_DISABLED_ALPHA = 0.38f

        /** 空结果提示字号（正文档 12.5 设计 sp）。 */
        const val EMPTY_SP = 12.5f

        /** 右侧「共 N 道」字号（辅助档 10.5 设计 sp）。 */
        const val COUNT_SP = 10.5f

        private const val KEY_CATEGORY = "catalog_category"
        private const val KEY_FILTER = "catalog_filter"
        private const val KEY_FOCUS_UID = "catalog_focus_uid"
        private const val EXTRA_CATEGORY = "category"
        private const val EXTRA_FILTER = "filter"
        private const val FOCUS_SAVE_DEBOUNCE_MS = 250L
        private const val FOCUS_TAG_NAV = "nav"
        private const val FOCUS_TAG_TILE = "tile"
        private const val FOCUS_TAG_CHIP = "chip"
        private const val FOCUS_TAG_GRID = "grid"

        /**
         * 分类页入口：深链 `howtocooktv://category/<key>` 用 [categoryKey]（空 / 非法则「全部」）；
         * 首页内容行另可带初始筛选 [filter]（null / ALL 表示「全部」）。
         */
        fun intent(context: Context, categoryKey: String? = null, filter: RecipeFilter? = null): Intent =
            Intent(context, CatalogActivity::class.java).apply {
                if (!categoryKey.isNullOrBlank()) putExtra(EXTRA_CATEGORY, categoryKey)
                if (filter != null && filter != RecipeFilter.ALL) putExtra(EXTRA_FILTER, filter.key)
            }
    }
}

/**
 * v0.5.1 §5 分类页 chips 的纯逻辑（不依赖 Android，可单测）：
 * - 文案：`名称 数量`（如「全部 374」「荤菜 111」「30 分钟内 156」），数量为真实计数；
 * - 数量 0 → 不可用 → 置灰 + 不可点 + 不可聚焦（方向键自动跳过）；
 * - 筛选 chip 焦点落点：当前选中（可用才留）→ 其后最近可用 → 其前最近可用；
 * - 分类 chip 顺序：按 [CATEGORY_ORDER]（荤菜 / 素菜 / 汤与粥 / 早餐 / 主食 / 水产 / 甜品 / 饮料 / 酱料 / 半成品），
 *   数据里多出来的分类按原顺序追加；
 * - 行宽估算 [rowWidthDp]：确认「分类 chips 一行 / 筛选 chips + 共 N 道一行」在主盒内容宽 880 设计 dp 内放得下。
 */
object CatalogChips {

    /** 标签与数量之间的分隔（半角空格）。 */
    const val COUNT_SEPARATOR = " "

    /**
     * 分类磁贴 / 分类的展示顺序（vc28 宋韵食帖设计稿 ⑥ 的磁贴序：荤菜 / 素菜 / 水产 / 早餐 / 主食 /
     * 半成品加工 / 汤与粥 / 饮料 / 酱料和其它材料 / 甜品；与 10 个水彩图标 `ic_cat_*` 一一对应）。
     * 数据里多出来的分类按数据顺序追加在末尾。
     */
    val CATEGORY_ORDER = listOf("荤菜", "素菜", "水产", "早餐", "主食", "半成品加工", "汤与粥", "饮料", "酱料和其它材料", "甜品")

    /** 筛选行「全部」的显示名（§10 vc18 P1-3：与分类行首「全部 374」区分，避免两行同名重复）。 */
    const val ALL_FILTER_LABEL = "全部筛选"

    /** 分类 chip 文案：`名称 数量`（如「全部 374」「荤菜 111」）。 */
    fun label(name: String, count: Int): String = "$name$COUNT_SEPARATOR$count"

    /** 筛选 chip 的显示名：ALL → 「全部筛选」（与分类行区分），其余用 [RecipeFilter.label]。 */
    fun filterLabel(filter: RecipeFilter): String = if (filter == RecipeFilter.ALL) ALL_FILTER_LABEL else filter.label

    /** 筛选 chip 文案：`显示名 命中数`（如「全部筛选 374」「30 分钟内 156」）。 */
    fun label(filter: RecipeFilter, count: Int): String = label(filterLabel(filter), count)

    /** 数量 > 0 才可用（可点、可聚焦）；0 → 置灰并跳过焦点。 */
    fun isAvailable(count: Int): Boolean = count > 0

    /** 当前分类下每个筛选的命中数（全部 = base.size）。 */
    fun counts(base: List<Recipe>): Map<RecipeFilter, Int> =
        RecipeFilter.entries.associateWith { RecipeFilters.count(base, it) }

    /** 第一个可用的筛选（没有可用返回 null）。 */
    fun firstAvailable(counts: Map<RecipeFilter, Int>): RecipeFilter? =
        RecipeFilter.entries.firstOrNull { isAvailable(counts[it] ?: 0) }

    /** 最后一个可用的筛选（没有可用返回 null）。 */
    fun lastAvailable(counts: Map<RecipeFilter, Int>): RecipeFilter? =
        RecipeFilter.entries.lastOrNull { isAvailable(counts[it] ?: 0) }

    /**
     * 焦点落点顺序：先当前选中的筛选（可用才保留）→ 其后最近的可用 → 其前最近的可用。
     * 全部不可用时返回空表（调用方回分类 chip）。
     */
    fun focusOrder(current: RecipeFilter, counts: Map<RecipeFilter, Int>): List<RecipeFilter> {
        val entries = RecipeFilter.entries
        val start = entries.indexOf(current).coerceAtLeast(0)
        val after = entries.subList(start, entries.size)
        val before = entries.subList(0, start).reversed()
        return (after + before).filter { isAvailable(counts[it] ?: 0) }
    }

    /** 分类在 [CATEGORY_ORDER] 里的位置（未列出的排到最后，保持数据原顺序的稳定排序）。 */
    fun orderIndex(nameZh: String): Int = CATEGORY_ORDER.indexOf(nameZh).let { if (it < 0) CATEGORY_ORDER.size else it }

    /** 无结果时结果区的置灰提示：说明是本分类没有菜，还是当前筛选把结果筛空了。 */
    fun emptyText(filter: RecipeFilter, baseCount: Int): String = when {
        baseCount <= 0 -> "这个分类暂时没有菜谱"
        filter == RecipeFilter.ALL -> "这个分类暂时没有菜谱"
        else -> "「${filter.label}」在本分类没有匹配的菜 · 换个筛选或分类"
    }

    /**
     * 估算一行 chips 的总宽（设计 dp，只作「放不放得下」判定）：
     * CJK / 全角按 1.07×sp、数字按 0.62×sp、空格 0.34×sp、其它 ASCII 0.6×sp，再加左右内边距与 chip 间距。
     */
    fun rowWidthDp(
        labels: List<String>,
        sp: Float,
        padH: Float,
        gap: Float,
    ): Float {
        if (labels.isEmpty()) return 0f
        var total = 0f
        labels.forEachIndexed { index, text ->
            if (index > 0) total += gap
            total += padH * 2f + textWidthDp(text, sp)
        }
        return total
    }

    /** 单个 chip 的文字宽估算（设计 dp，见 [rowWidthDp]）。 */
    fun textWidthDp(text: String, sp: Float): Float {
        var w = 0f
        for (ch in text) {
            w += when {
                ch == ' ' -> sp * 0.34f
                ch in '0'..'9' -> sp * 0.62f
                ch == '≤' -> sp * 0.62f
                ch.code < 128 -> sp * 0.60f
                else -> sp * 1.07f
            }
        }
        return w
    }
}

/**
 * vc28「宋韵食帖」分类磁贴的纯逻辑（不依赖 Android，可单测）：
 * - 图标映射：10 个分类名 ↔ `res/drawable-nodpi/ic_cat_*.png`（荤菜 / 素菜 / 水产 / 早餐 / 主食 / 半成品加工 / 汤与粥 /
 *   饮料 / 酱料和其它材料 / 甜品；未知分类回退荤菜图标，不崩）；
 * - 件数文案：`$count 道`（如「111 道」）；
 * - 方向键邻居 [neighbor]：在展示顺序里向上 / 向下走一格，跳过数量 0（置灰）的磁贴；越界返回 null。
 */
object CatalogTiles {

    /** 10 个分类 → 水彩图标（键 = `categories.json` 的 `nameZh`，与设计稿 ⑥ 的图标表一一对应）。 */
    val ICONS: Map<String, Int> = mapOf(
        "荤菜" to R.drawable.ic_cat_huncai,
        "素菜" to R.drawable.ic_cat_sucai,
        "水产" to R.drawable.ic_cat_shuichan,
        "早餐" to R.drawable.ic_cat_zaocan,
        "主食" to R.drawable.ic_cat_zhushi,
        "半成品加工" to R.drawable.ic_cat_banjiayou,
        "汤与粥" to R.drawable.ic_cat_tangzhou,
        "饮料" to R.drawable.ic_cat_yinliao,
        "酱料和其它材料" to R.drawable.ic_cat_jiangliao,
        "甜品" to R.drawable.ic_cat_tianpin,
    )

    /** 分类名 → 水彩图标；未在映射表里的分类回退荤菜图标（不崩）。 */
    fun iconRes(nameZh: String): Int = ICONS[nameZh] ?: R.drawable.ic_cat_huncai

    /** 磁贴件数文案：`111 道`。 */
    fun countLabel(count: Int): String = "$count 道"

    /**
     * 磁贴列里的上下邻居：[order] 是展示顺序（key 列表），从 [key] 起朝 [delta]（-1 / +1）方向找下一个
     * **可用**（件数 > 0）的磁贴 key；越界 / 全不可用返回 null（调用方：null → 顶栏 / 原地停住）。
     */
    fun neighbor(order: List<String>, key: String, delta: Int, totals: Map<String, Int>): String? {
        val start = order.indexOf(key)
        if (start < 0 || delta == 0) return null
        var i = start + delta
        while (i in order.indices) {
            val candidate = order[i]
            if ((totals[candidate] ?: 0) > 0) return candidate
            i += delta
        }
        return null
    }
}

/**
 * 分类页左列分类磁贴（vc28 宋韵食帖）：**84 设计 dp 水彩图标 + 宋体 600 16 设计 sp 分类名 + 黑体 11 设计 sp 件数**；
 * **当前分类 = 左缘 1 设计 dp 朱砂竖杠 + 名称转朱砂**；
 * 聚焦 = 轻纸底 `card_2` + 3px 橙焦点环（`ring`，不放大、不发光、不改字重）；置灰 = alpha 0.38 + 不可聚焦。
 */
private class CategoryTileView(context: Context, val categoryKey: String) : LinearLayout(context) {

    private val bar: View
    private val icon: ImageView
    private val nameView: TextView
    private val countView: TextView
    var onFocusChanged: ((Boolean) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        isClickable = true
        installFocusScale(1f) { focused -> onFocusChanged?.invoke(focused) }
        background = FocusVisual.catalogTileStates(context, TILE_RADIUS_DP)
        // 朱砂笔触竖杠（3 设计 dp 宽，圆头）：当前分类才显示（INVISIBLE 仍占位，切换分类时磁贴不左右跳）
        bar = View(context).apply {
            background = Shapes.roundRect(context.color(R.color.cinnabar), UiScale.dpf(1.5f))
            visibility = View.INVISIBLE
        }
        addView(bar, LayoutParams(UiScale.dp(BAR_WIDTH_DP).coerceAtLeast(3), UiScale.dp(BAR_HEIGHT_DP)))
        val body = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            setDesignPadding(4f, 6f, 4f, 6f)
        }
        icon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            // vc29（audit-1223 vc28\catalog-leftcol-2x）：图标四周留 [ICON_INSET_DP]（4 设计 dp）内边距 —— 水彩画边
            // （水产鱼尾 / 素菜泼彩 / 酱料与主食的紧边）不再贴 84 图标框边，配合 FIT_CENTER 绝不切边（PNG 自身另有 ≥4 设计 dp 透明边）
            setDesignPadding(ICON_INSET_DP, ICON_INSET_DP, ICON_INSET_DP, ICON_INSET_DP)
        }
        body.addView(icon, LayoutParams(UiScale.dp(ICON_DP), UiScale.dp(ICON_DP)))
        nameView = context.textView("", NAME_SP, context.color(R.color.t_1)).apply {
            typeface = Fonts.serifSemiBold(context)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            TextMetrics.applySafeTitle(this)
        }
        body.addView(
            nameView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = UiScale.dp(3f) },
        )
        countView = context.textView("", COUNT_SP, context.color(R.color.t_3), minSp = 10f).apply {
            maxLines = 1
            gravity = Gravity.CENTER
        }
        body.addView(countView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(body, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
    }

    /** 绑定一份分类数据：名称 / 件数 / 图标 / 是否当前分类 / 是否可用（件数 > 0）。 */
    fun bind(name: String, count: Int, iconRes: Int, selected: Boolean, available: Boolean) {
        icon.setImageResource(iconRes)
        nameView.text = name
        countView.text = CatalogTiles.countLabel(count)
        bar.visibility = if (selected) View.VISIBLE else View.INVISIBLE
        nameView.typeface = if (selected) Fonts.serifBold(context) else Fonts.serifSemiBold(context)
        nameView.setTextColor(context.color(if (selected) R.color.cinnabar else R.color.t_1))
        isSelected = selected
        isEnabled = available
        isFocusable = available
        isFocusableInTouchMode = false
        alpha = if (available) 1f else TILE_DISABLED_ALPHA
        contentDescription = "$name，${CatalogTiles.countLabel(count)}"
    }

    companion object {
        /** 磁贴圆角（设计 dp）：8（暖杏圆角底 + 左侧 3dp 朱砂笔触 + 聚焦柔晕细环）。 */
        const val TILE_RADIUS_DP = 8f

        /** 朱砂笔触宽度（设计 dp）：3dp。 */
        const val BAR_WIDTH_DP = 3f

        /** 水彩图标框边长（设计 dp）：84（设计稿 ⑥ 分类页大图）。 */
        const val ICON_DP = 84f

        /**
         * 图标框内四周留白（设计 dp，vc29）：4 —— 图标实际画在 76 设计 dp 内框里（FIT_CENTER），
         * 叠加 PNG 自身 ≥4 设计 dp 透明边 → 可见留白 ≥ 8 设计 dp，水彩边缘（鱼尾 / 泼彩 / 紧边图标）完整不贴框不切边。
         */
        const val ICON_INSET_DP = 4f

        /** 分类名字号（设计 sp）：16 = 32px（宋体 600 卡名/标题档）。 */
        const val NAME_SP = 16f

        /** 件数字号（设计 sp）：11 = 22px（黑体 400 辅助信息档）。 */
        const val COUNT_SP = 11f

        /** 朱砂竖杠高度（设计 dp）：58（与 84 图标列居中对齐，不撑满整磁贴）。 */
        const val BAR_HEIGHT_DP = 58f

        /** 件数 0 的磁贴置灰透明度。 */
        const val TILE_DISABLED_ALPHA = 0.38f
    }
}
