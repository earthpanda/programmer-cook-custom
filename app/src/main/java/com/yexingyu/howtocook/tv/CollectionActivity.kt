package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.RecipeCatalog
import android.content.Context
import android.content.Intent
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
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.yexingyu.howtocook.tv.data.FocusMemory
import com.yexingyu.howtocook.tv.data.FocusScreens
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.ui.CardSubtitle
import com.yexingyu.howtocook.tv.ui.ContinuousRecipeGrid
import com.yexingyu.howtocook.tv.ui.Fonts
import com.yexingyu.howtocook.tv.ui.GridClipLayout
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.HorizontalFocusGuard
import com.yexingyu.howtocook.tv.ui.TextMetrics
import com.yexingyu.howtocook.tv.ui.TopNavBar
import com.yexingyu.howtocook.tv.ui.TopNavTab
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.TvSurfaces
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * 收藏页 / 最近观看页（同一页面两种模式；vc28「宋韵食帖」A 方案）：
 * - **全站顶栏导航**（[TopNavBar]）：收藏页高亮「收藏」tab、最近页高亮「最近」tab；内容从 `CONTENT_TOP_DP` 起、
 *   左右 `SIDE_INSET_DP`（40 设计 dp）；tab 只有 OK / 点击才切页（焦点移动只显焦点态）；
 * - **栏头**（[CollectionHeader]）：「已收藏 · N 道」/「最近观看 · N 道」（vc32 G-14：量词统一「道」）= 朱砂序号「壹」
 *   （宋体 700）+ 宋体 600 18 设计 sp 标题 + 细双线（WA 的 [TvSurfaces.doubleRuleH]）+ 右侧纯文本提示「按 MENU 键清空」
 *   （有数据才显示，不可聚焦/不可点击，空态隐藏）；不再放返回胶囊与清空按钮；
 * - **MENU 键清空**（vc44 UI-010）：Activity 级 `dispatchKeyEvent` 监听 `KEYCODE_MENU`（仅 `ACTION_DOWN`、忽略 repeat、
 *   确认框已开不叠加），仅列表非空时弹出 `confirmClear()`；空态无动作；
 * - **4 列**连续纵向滚动网格（vc32 G-05 紧凑化：首屏两行「封面 + 菜名 + meta」完整可见，不压提示条；
 *   16:9 封面 3 设计 dp 圆角 + 1px rule_card + 轻阴影 + 下方无卡底直排宋体 600 卡名 15 设计 sp / 黑体 meta 10 设计 sp）；
 * - **空态** = 48 设计 dp 印章（`seal_shi`）+ 系统无衬线副文案（vc32 G-07：t_2 / 13 设计 sp）+ 墨底主按钮「回推荐」，
 *   整块在栏头下方区域垂直居中（空态时网格容器收起）；
 * - 焦点与刷新：从详情返回按 uid 恢复焦点与滚动位置；被取消收藏的那张消失后落到它原来的位置，不跳回第 0 项；
 *   **内容没变就不重新 submit**（uid + 副信息签名一致）→ 保留旧内容 / 滚动位置，不重绑定、不闪骨架；
 * - 底部提示条随焦点区域切换（顶栏导航统一 [HintBarSpec] / 清空 / 空态按钮 / 菜品网格），每轮按真实焦点区计算；
 * - 最近观看卡显示相对时间（0.5.0 起不再有做饭进度）。
 */
class CollectionActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var titleView: TextView
    private lateinit var clearHintView: TextView
    private lateinit var gridHost: FrameLayout
    private lateinit var gridRecycler: RecyclerView
    private lateinit var emptyContainer: LinearLayout
    private lateinit var emptySeal: ImageView
    private lateinit var emptyTitle: TextView
    private lateinit var emptySub: TextView
    private lateinit var emptyAction: TextView
    private lateinit var grid: ContinuousRecipeGrid

    /** 全站公共顶栏导航（WA 的 TopNavBar）：收藏页 / 最近页各自的当前 tab。 */
    private var topNav: TopNavBar? = null

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private var mode = MODE_FAVORITES
    private var subtitleMap: Map<String, CardSubtitle> = emptyMap()

    /** 已经提交给网格的条目签名（uid + 副信息）：一致就不再 submit（保留旧内容 / 滚动位置，不闪）。 */
    private var submittedKeys: List<String> = emptyList()

    /** 进程重建后要恢复焦点的卡片 uid。 */
    private var restoreUid: String? = null

    /** 当前打开的清空确认弹窗（防止重复按 MENU 叠加弹出）。 */
    private var clearDialog: TvConfirmDialog? = null

    private var focusListener: ViewTreeObserver.OnGlobalFocusChangeListener? = null
    private var restoringFocus = false
    private val focusSaveRunnable = Runnable { saveFocusMemoryNow() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_FAVORITES
        restoreUid = savedInstanceState?.getString(KEY_FOCUS_UID)
        root = newRoot()
        setContentView(root)
        // P0-2（vc18）：加载文字居中完整显示（旧写法把 Gravity.CENTER=17 当成 width 传给 frameParams → 竖排被裁）
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_3)).apply {
            gravity = Gravity.CENTER
            setDesignPadding(TvActivity.SAFE_SIDE_DP, 0f, TvActivity.SAFE_SIDE_DP, 0f)
        }
        root.addView(loadingView, frameParams(gravity = Gravity.CENTER))
        loadData()
    }

    override fun onResume() {
        super.onResume()
        if (!loaded) return
        refreshClock()
        // 收藏 / 最近可能在详情页里变了：只有内容真的变了才重新提交（内容没变 → 保留旧内容与滚动位置，不闪骨架）
        val focusedUidBefore = if (::grid.isInitialized) grid.focusedUid else null
        val indexBefore = if (::grid.isInitialized) grid.items.indexOfFirst { it.uid == focusedUidBefore } else -1
        val focusWasLost = currentFocus == null
        refresh(restoreFocus = true)
        // 焦点丢了，或焦点那张卡已被取消收藏（uid 不在列表里）→ 下一轮恢复焦点（被移除时落到原位置）
        val uidGone = focusedUidBefore != null && grid.items.none { it.uid == focusedUidBefore }
        if (focusWasLost || uidGone) {
            root.post {
                if (focusedUidBefore == null && grid.items.isNotEmpty()) {
                    val saved = store.focusMemory(screenKey)
                    if (saved != null) {
                        restoreFocusFromMemory(saved)
                        return@post
                    }
                }
                restoreFocusOrEmpty(indexBefore)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        flushFocusMemorySave()
    }

    override fun onDestroy() {
        if (::root.isInitialized) {
            root.removeCallbacks(focusSaveRunnable)
            focusListener?.let { root.viewTreeObserver.removeOnGlobalFocusChangeListener(it) }
        }
        focusListener = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val uid = if (::grid.isInitialized) grid.focusedUid else restoreUid
        if (uid != null) outState.putString(KEY_FOCUS_UID, uid)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (CollectionMenuClear.shouldTrigger(
                keyCode = event.keyCode,
                action = event.action,
                repeatCount = event.repeatCount,
                loaded = loaded,
                hasItems = !isListEmpty(),
                dialogShowing = clearDialog?.isShowing == true,
            )
        ) {
            TopNavBar.onKeyDown(event)
            confirmClear()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun loadData() {
        // vc60（CATALOG-UX P2）：仓库目录已解析完成（热缓存 / 后台预热命中）→ 同步快路径（不闪加载占位）
        if (repo.isCatalogLoaded) {
            onCatalogReady(repo.catalog())
            return
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val catalog = repo.preload()
                    store.focusMemory(screenKey)
                    catalog
                }
            }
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

    /** 目录就绪（同步快路径 / 异步 preload 成功）后的内容构建与焦点恢复。 */
    private fun onCatalogReady(catalog: RecipeCatalog) {
        val tReady = com.yexingyu.howtocook.tv.StartupTrace.nowMs()
        palettes = catalog.palettes
        loaded = true
        val tBuild = com.yexingyu.howtocook.tv.StartupTrace.nowMs()
        buildContent()
        refresh(restoreFocus = false)
        val saved = store.focusMemory(screenKey)
        if (saved != null && grid.items.isNotEmpty()) {
            restoreFocusFromMemory(saved)
        } else {
            focusInitial()
        }
        com.yexingyu.howtocook.tv.StartupTrace.markExtra(
            "collection_ready_done",
            "screen=$screenKey fast=true build=${tBuild - tReady}ms total=${com.yexingyu.howtocook.tv.StartupTrace.nowMs() - tReady}ms",
        )
    }

    private val isFavorites: Boolean get() = mode == MODE_FAVORITES

    private val screenKey: String get() = if (isFavorites) FocusScreens.FAVORITES else FocusScreens.RECENT

    /** 本页对应的顶栏 tab：收藏页 = 收藏，最近页 = 最近。 */
    private val navTab: TopNavTab get() = if (isFavorites) TopNavTab.FAVORITES else TopNavTab.RECENT

    /** 内容区顶部起点（设计 dp）：已挂公共顶栏 → `CONTENT_TOP_DP`；顶栏缺失时退回顶部安全区。 */
    private fun contentTopInsetDp(): Float =
        if (topNav != null) TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP

    private fun refreshClock() {
        val now = Calendar.getInstance()
        topNav?.setClock(HomeContent.clockLine(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)))
    }

    /**
     * 顶栏 tab 停留（[TopNavBar] 去抖后回调，需最近有真实用户方向键）/ 点击 / OK 选中：
     * 收藏 ↔ 最近在本页原地换模式，其余进对应页面；切页防堆栈（vc22）走 [TopNavBar.switchTab]；
     * 回首页带 [MainActivity.EXTRA_FOCUS_NAV_TAB] → 焦点停在「推荐」tab。
     */
    private fun onNavTabSelected(tab: TopNavTab) {
        when (tab) {
            TopNavTab.RECOMMEND -> goHome(focusNavTab = true)
            TopNavTab.CATALOG -> {
                flushFocusMemorySave()
                TopNavBar.switchTab(this, CatalogActivity.intent(this, null))
            }
            TopNavTab.FAVORITES -> if (!isFavorites) switchMode(MODE_FAVORITES)
            TopNavTab.RECENT -> if (isFavorites) switchMode(MODE_RECENT)
            TopNavTab.SEARCH -> {
                flushFocusMemorySave()
                TopNavBar.switchTab(this, SearchActivity.intent(this, query = null))
            }
        }
    }

    /**
     * 回首页（推荐）：走 [TopNavBar.switchTab]（CLEAR_TOP | SINGLE_TOP + finish 本页 → 栈里只剩 MainActivity）。
     * [focusNavTab] = true（顶栏切过来）→ 带 [MainActivity.EXTRA_FOCUS_NAV_TAB]，首页把焦点停在顶栏「推荐」tab；
     * 空态「去逛逛」走 [focusNavTab] = false，按首页默认焦点落在主操作「看做法」。
     */
    private fun goHome(focusNavTab: Boolean) {
        flushFocusMemorySave()
        val target = Intent(this, MainActivity::class.java)
        if (focusNavTab) target.putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)
        TopNavBar.switchTab(this, target)
    }

    /**
     * 收藏 ↔ 最近（顶栏 dwell / 点击 / OK 选中）：同一页原地换模式、不叠栈 ——
     * `CLEAR_TOP | SINGLE_TOP` 复用本实例（栈里已有本页实例则清掉其上的页面并把新 intent 交给它），
     * 由 [onNewIntent] 原地换模式（不新开 Activity、不丢返回栈：BACK 仍直接回 MainActivity）。
     */
    private fun switchMode(newMode: String) {
        if (newMode == mode) return
        flushFocusMemorySave()
        startActivity(
            intent(this, newMode).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    /** 收藏 ↔ 最近 换模式落到已存在的本实例上（CLEAR_TOP | SINGLE_TOP）：[mode] 变了就原地重建内容。 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newMode = intent.getStringExtra(EXTRA_MODE) ?: MODE_FAVORITES
        if (newMode == mode) return
        mode = newMode
        if (!loaded) return
        // 清掉落单签名强制重新提交；顶栏当前 tab 随 mode 变（收藏 / 最近），恢复目标模式记忆或默认焦点
        submittedKeys = emptyList()
        buildContent()
        refresh(restoreFocus = false)
        val saved = store.focusMemory(screenKey)
        if (saved != null && grid.items.isNotEmpty()) {
            restoreFocusFromMemory(saved)
        } else {
            focusInitial()
        }
    }

    private fun buildContent() {
        root.removeAllViews()

        // 全站顶栏导航：当前 tab = 收藏 / 最近（深褐实底 + 奶白字）；tab 只有 OK / 点击才切页
        val nav = attachTopNav(
            currentTab = navTab,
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

        // vc26（#3 快速连按 ↓ 重叠修复）：恢复页面级裁剪（vc21 取消放大后焦点环都画在自身 bounds 内，不再需要放行溢出）
        // —— 标题行 / 网格不许画到内容 padding 盒之外（顶栏 52dp / 提示条 / 页面 40 设计 dp 边距）
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = true
            setDesignPadding(TopNavBar.SIDE_INSET_DP, 0f, TopNavBar.SIDE_INSET_DP, 0f)
        }
        root.addView(
            main,
            frameParams(
                height = ViewGroup.LayoutParams.MATCH_PARENT,
                top = contentTopInsetDp(),
                bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP,
            ),
        )

        // 栏头（vc28 宋韵食帖 / vc32 G-14 / vc44 UI-010）：「已收藏 · N 道」/「最近观看 · N 道」= 朱砂序号「壹」（宋体 700）
        // + 宋体 600 18 设计 sp 标题 + 细双线（1px rule_strong + 2 设计 dp gap + 1px rule_soft，
        // WA 的 [TvSurfaces.doubleRuleH]）；右侧纯提示文本「按 MENU 键清空」（不可聚焦/不可点击，空态隐藏）
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
        }
        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true
        }
        // vc32（G-14）：去掉孤立深褐竖杠 —— 改朱砂序号「壹」+ 纯宋体标题 + 细双线
        val headOrdinal = textView(CollectionHeader.ORDINAL, HEAD_ORDINAL_SP, color(R.color.cinnabar))
        headOrdinal.typeface = Fonts.serifBold(this)
        TextMetrics.applySafeTitle(headOrdinal)
        headRow.addView(headOrdinal, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        titleView = textView("", TITLE_SP, color(R.color.t_1))
        titleView.typeface = Fonts.serifSemiBold(this)
        titleView.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        TextMetrics.applySafeTitle(titleView)
        headRow.addView(
            titleView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(8f)
            },
        )
        clearHintView = textView(
            CollectionMenuClear.HINT_TEXT,
            CollectionMenuClear.HINT_SP,
            color(R.color.t_3),
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            isFocusable = false
            isFocusableInTouchMode = false
            isClickable = false
            background = null
            visibility = View.GONE
        }
        headRow.addView(
            clearHintView,
            linearParams(
                width = ViewGroup.LayoutParams.WRAP_CONTENT,
                left = 12f,
            ),
        )
        head.addView(headRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // 细双线（WA 的 TvSurfaces.doubleRuleH：1px rule_strong + 2 设计 dp gap + 1px rule_soft）
        val headRule = View(this).apply { background = TvSurfaces.doubleRuleH(this@CollectionActivity) }
        head.addView(
            headRule,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(HEAD_RULE_HEIGHT_DP)).apply {
                topMargin = dp(HEAD_RULE_TOP_DP)
            },
        )
        main.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // 3 列连续纵向滚动网格（撑满剩余高度；vc28：三列大卡，见 ContinuousRecipeGrid.COLUMNS）
        // vc26（#3 快速连按 ↓ 重叠修复）：套 [GridClipLayout]（dispatchDraw 显式 clipRect）—— 滚动时 top<0 的半行卡片
        // 绝不画到栏头 / 顶栏 / 提示条上（旧写法直接挂 main、clipChildren=false，网格完全不裁）
        gridHost = GridClipLayout(this)
        main.addView(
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

        // 空态（vc28）：48 设计 dp 印章 + 系统无衬线副文案（vc32 G-07：13 设计 sp、t_2，不再用 ZCOOL）+ 墨底主按钮「回推荐」
        emptyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            clipChildren = false
        }
        emptySeal = ImageView(this).apply {
            setImageResource(R.drawable.seal_shi)
            scaleType = ImageView.ScaleType.FIT_CENTER
            // vc29：印章四周留 2 设计 dp 内边距（印章 PNG 自身 128 方图有 ~2 设计 dp 边）→ 可见留白 ≥ 4 设计 dp，印面完整不贴边
            setDesignPadding(EMPTY_SEAL_INSET_DP, EMPTY_SEAL_INSET_DP, EMPTY_SEAL_INSET_DP, EMPTY_SEAL_INSET_DP)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        emptyContainer.addView(emptySeal, linearParams(width = dp(EMPTY_SEAL_DP), height = dp(EMPTY_SEAL_DP)))
        emptyTitle = textView("", EMPTY_TITLE_SP, color(R.color.t_1)).apply {
            typeface = Fonts.serifSemiBold(this@CollectionActivity)
            gravity = Gravity.CENTER
            TextMetrics.applySafeTitle(this)
        }
        emptyContainer.addView(emptyTitle, linearParams(top = 8f))
        // vc32（G-07）：空态副文案改系统无衬线（t_2，13 设计 sp）—— ZCOOL 的「菜」字形与「蒂」易混
        emptySub = textView("", EMPTY_SUB_SP, color(R.color.t_2)).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.35f)
        }
        emptyContainer.addView(emptySub, linearParams(top = 6f))
        emptyAction = Widgets.primaryPill(this, EMPTY_ACTION_LABEL, 12.5f)
        HorizontalFocusGuard.lockHorizontalSelf(emptyAction)
        emptyContainer.addView(
            emptyAction,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(EMPTY_ACTION_HEIGHT_DP), top = 14f),
        )
        main.addView(emptyContainer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        grid = ContinuousRecipeGrid(
            context = this,
            recyclerView = gridRecycler,
            palettesProvider = { palettes },
            subtitleProvider = { recipe, _ -> subtitleMap[recipe.uid] ?: CardSubtitle("") },
            onOpen = { recipe -> startActivity(DetailActivity.intent(this, recipe.id)) },
            onLongPress = { recipe -> onCardLongPress(recipe) },
            // vc32（G-05）：收藏 / 最近用 4 列紧凑网格（v0.5.1 §6）——首屏两行「封面 + 菜名 + meta」完整可见、不压提示条
            columns = GRID_COLUMNS,
        )
        grid.onWindowChanged = {}
        // 网格首行 ↑ → 顶栏当前 tab（几何邻接）；行首 ← 原地停住（本页没有左侧栏）
        grid.onUpFromFirstRow = { topNav?.focusTab(navTab) ?: false }
        grid.onLeftEdge = { true }

        // vc26（#3）：顶栏 attach 在内容之前，内容后加会排到顶栏之后 —— 再置顶一次（顶栏永远压住内容，同为首页同款）
        topNav?.bringToFront()

        focusListener?.let { root.viewTreeObserver.removeOnGlobalFocusChangeListener(it) }
        val listener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus ->
            if (!loaded || restoringFocus || newFocus == null) return@OnGlobalFocusChangeListener
            if (isInside(newFocus, gridRecycler)) {
                scheduleFocusMemorySave()
            }
        }
        root.viewTreeObserver.addOnGlobalFocusChangeListener(listener)
        focusListener = listener
    }

    /** 顶栏 tab / 齿轮上的方向键：↓ 回内容（网格记忆卡片 / 空态按钮）；其余交系统。 */
    private fun onNavKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) return focusGridOrEmpty()
        return false
    }

    /** 从顶栏 / 标题行按 ↓ 回内容：有菜品 → 网格（按记忆卡片 / 第 0 项）；空列表 → 空态「去逛逛」。 */
    private fun focusGridOrEmpty(): Boolean {
        if (!::grid.isInitialized) return false
        if (grid.items.isEmpty()) return emptyAction.requestFocus()
        val uid = grid.focusedUid
        if (uid != null) {
            grid.focusByUid(uid)
        } else {
            grid.focusIndex(0)
        }
        return true
    }

    /** 列表是否为空（空态）。 */
    private fun isListEmpty(): Boolean = !::grid.isInitialized || grid.items.isEmpty()

    private fun refresh(restoreFocus: Boolean) {
        if (palettes == null) return
        val entries = store.recents()
        val now = System.currentTimeMillis()

        val items: List<Recipe>
        val subs = HashMap<String, CardSubtitle>()
        if (isFavorites) {
            items = repo.recipesByUids(store.favoriteUids())
            items.forEach { recipe ->
                subs[recipe.uid] = CardSubtitle(RecipeFilters.cardSubtitle(recipe))
            }
        } else {
            items = repo.recipesByUids(entries.map { it.uid })
            items.forEach { recipe ->
                val entry = entries.firstOrNull { it.uid == recipe.uid }
                val sub = if (entry == null) {
                    RecipeFilters.cardSubtitle(recipe)
                } else {
                    "看过 · ${RecipeMeta.relativeTime(now, entry.viewedAt)}"
                }
                subs[recipe.uid] = CardSubtitle(sub)
            }
        }
        subtitleMap = subs

        // vc32 栏头：「已收藏 · N 道」/「最近观看 · N 道」（N = 当前列表条数；量词统一「道」）
        titleView.text = CollectionHeader.title(isFavorites, items.size)
        // vc44 UI-010：有数据时在栏头右侧显示「按 MENU 键清空」纯提示文本；空列表时隐藏
        val hasItems = items.isNotEmpty()
        clearHintView.visibility = if (CollectionMenuClear.shouldShowHint(hasItems)) View.VISIBLE else View.GONE

        if (items.isEmpty()) {
            // vc32（G-14）：空态把网格容器也收起（旧写法 gridHost 与空态同权重各占一半 → 空态重心沉到下半屏）
            gridHost.visibility = View.GONE
            gridRecycler.visibility = View.GONE
            emptyContainer.visibility = View.VISIBLE
            if (isFavorites) {
                emptyTitle.text = "还没有收藏"
                emptySub.text = "「看到喜欢的菜，按一下收藏，改天慢慢做」"
            } else {
                emptyTitle.text = "还没有观看记录"
                emptySub.text = "「打开任意一道菜，看过的会记在这里」"
            }
            // 空态主按钮（墨底）= 回推荐（不带 extra → 首页默认焦点落主操作「看做法」）
            emptyAction.text = EMPTY_ACTION_LABEL
            emptyAction.setOnClickListener { goHome(focusNavTab = false) }
            // 已经是空列表就不再重复提交（不重绑定、不闪）；从有数据变空才清一次
            if (submittedKeys.isNotEmpty() || grid.items.isNotEmpty()) {
                submittedKeys = emptyList()
                grid.submit(emptyList(), resetScroll = true)
            }
        } else {
            gridHost.visibility = View.VISIBLE
            emptyContainer.visibility = View.GONE
            gridRecycler.visibility = View.VISIBLE
            val keys = CollectionListDiff.keys(items, subs)
            // 内容没变（uid 顺序 + 副信息都一致）→ 保留旧内容 / 滚动位置 / 焦点，不重新 submit（不闪骨架）
            if (!CollectionListDiff.isUnchanged(submittedKeys, keys)) {
                submittedKeys = keys
                // restoreFocus 时保留上次焦点 uid（submit 不清），好让 onResume 里按 uid 恢复
                grid.submit(items, resetScroll = !restoreFocus)
            }
        }
    }

    /** 把焦点放到顶栏当前 tab（收藏 / 最近）；§10：从顶栏停留切换进入后焦点留在该 tab，按 ↓ 才进内容。 */
    private fun focusCurrentNavTab(): Boolean = topNav?.focusTab(navTab) ?: false

    /**
     * 进入页面的默认焦点（§10 vc18 P1-1）：从顶栏停留切换进来 → 焦点留在当前 tab（收藏 / 最近），按 ↓ 再进内容
     * （不再自动聚焦首卡）；进程重建（有 [restoreUid]）→ 回原卡片 / 空态按钮；顶栏缺失才退回内容默认焦点。
     */
    private fun focusInitial() {
        restoringFocus = true
        try {
            if (restoreUid != null) {
                if (grid.items.isEmpty()) emptyAction.requestFocus() else grid.focusByUid(restoreUid)
                return
            }
            if (focusCurrentNavTab()) return
            if (grid.items.isEmpty()) emptyAction.requestFocus() else grid.focusIndex(0)
        } finally {
            root.post { restoringFocus = false }
        }
    }

    private fun restoreFocusFromMemory(saved: FocusMemory) {
        if (grid.items.isEmpty()) {
            focusInitial()
            return
        }
        restoringFocus = true
        val uid = saved.recipeUid?.takeIf { it.isNotBlank() }
        val targetIndex = when {
            uid != null -> grid.items.indexOfFirst { it.uid == uid }.let { idx ->
                if (idx >= 0) idx else (saved.itemIndex ?: 0).coerceIn(0, grid.items.lastIndex)
            }
            saved.itemIndex != null -> saved.itemIndex.coerceIn(0, grid.items.lastIndex)
            else -> 0
        }
        val savedScrollY = saved.scrollY ?: 0
        grid.focusIndex(targetIndex)
        gridRecycler.post {
            if (savedScrollY > 0) {
                val delta = savedScrollY - gridRecycler.computeVerticalScrollOffset()
                if (delta != 0) gridRecycler.scrollBy(0, delta)
            }
            root.post { restoringFocus = false }
        }
    }

    private fun isInside(view: View, container: View?): Boolean {
        var current: View? = view
        while (current != null) {
            if (current === container) return true
            current = current.parent as? View
        }
        return false
    }

    private fun scheduleFocusMemorySave() {
        if (!loaded || !::root.isInitialized) return
        root.removeCallbacks(focusSaveRunnable)
        root.postDelayed(focusSaveRunnable, FOCUS_SAVE_DEBOUNCE_MS)
    }

    private fun flushFocusMemorySave() {
        if (::root.isInitialized) root.removeCallbacks(focusSaveRunnable)
        saveFocusMemoryNow()
    }

    private fun saveFocusMemoryNow() {
        if (!loaded || !::grid.isInitialized || grid.items.isEmpty()) return
        val uid = grid.focusedUid ?: return
        val idx = grid.items.indexOfFirst { it.uid == uid }.takeIf { it >= 0 }
        val scrollY = if (::gridRecycler.isInitialized) gridRecycler.computeVerticalScrollOffset() else null
        store.saveFocusMemory(
            screenKey,
            FocusMemory(
                recipeUid = uid,
                itemIndex = idx,
                scrollY = scrollY,
            ),
        )
    }

    /** 清空之后：空列表聚焦空态「去逛逛」；否则走默认落点。 */
    private fun focusAfterClear() {
        if (grid.items.isEmpty()) emptyAction.requestFocus() else focusInitial()
    }

    /**
     * 焦点丢失时恢复：按 uid（当前记住的 / 重建前的）恢复；该条目已被移除（取消收藏 / 清空过）时
     * 落到它原来的位置（或末项），不跳回第 0 项；还没进过网格（焦点在顶栏当前 tab）→ 保持 tab 焦点，不抢首卡。
     */
    private fun restoreFocusOrEmpty(fallbackIndex: Int = -1) {
        val uid = grid.focusedUid ?: restoreUid
        if (uid != null) {
            if (grid.items.any { it.uid == uid }) {
                grid.focusByUid(uid)
                return
            }
            if (grid.items.isEmpty()) {
                emptyAction.requestFocus()
                return
            }
            val target = if (fallbackIndex >= 0) fallbackIndex.coerceIn(0, grid.items.lastIndex) else 0
            grid.focusIndex(target)
            return
        }
        // 还没进过网格（默认焦点在顶栏当前 tab）：保持 tab 焦点，不抢首卡
        if (focusCurrentNavTab()) return
        if (grid.items.isEmpty()) emptyAction.requestFocus() else grid.focusIndex(0)
    }

    private fun onCardLongPress(recipe: Recipe) {
        // 取消收藏后这张卡会消失：记住它原来的位置，焦点落在原位置而不是跳回第 0 项
        val indexBefore = grid.items.indexOfFirst { it.uid == recipe.uid }
        val nowFavorite = store.toggleFavorite(recipe.uid)
        toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
        if (isFavorites) {
            refresh(restoreFocus = true)
            root.post {
                if (currentFocus == null) restoreFocusOrEmpty(indexBefore)
            }
        }
    }

    private fun confirmClear() {
        if (clearDialog?.isShowing == true) return
        val dialog = if (isFavorites) {
            if (store.favoriteCount() == 0) return
            TvConfirmDialog(
                context = this,
                title = "清空收藏？",
                message = clearFavoritesMessage(store.favoriteCount()),
                confirmText = "清空",
                cancelText = "取消",
                danger = true,
                onConfirm = {
                    root.removeCallbacks(focusSaveRunnable)
                    store.clearFavorites()
                    store.clearFocusMemory(FocusScreens.FAVORITES)
                    toast("已清空收藏")
                    refresh(restoreFocus = false)
                    focusAfterClear()
                },
            )
        } else {
            if (store.recentCount() == 0) return
            TvConfirmDialog(
                context = this,
                title = "清空最近观看？",
                message = clearRecentMessage(store.recentCount()),
                confirmText = "清空",
                cancelText = "取消",
                danger = true,
                onConfirm = {
                    root.removeCallbacks(focusSaveRunnable)
                    store.clearRecents()
                    store.clearFocusMemory(FocusScreens.RECENT)
                    toast("已清空最近观看")
                    refresh(restoreFocus = false)
                    focusAfterClear()
                },
            )
        }
        clearDialog = dialog
        dialog.show()
    }

    companion object {
        const val MODE_FAVORITES = "favorites"
        const val MODE_RECENT = "recent"
        private const val EXTRA_MODE = "mode"
        private const val KEY_FOCUS_UID = "collection_focus_uid"
        private const val FOCUS_SAVE_DEBOUNCE_MS = 250L

        /** 栏头标题字号（vc28 宋体 600 18 设计 sp = 36px：notes ① 栏目标题档）。 */
        const val TITLE_SP = 18f

        /** 栏头朱砂序号字号（设计 sp，vc32 G-14 替代孤立竖杠）：18（宋体 700「壹」）。 */
        const val HEAD_ORDINAL_SP = 18f

        /**
         * 收藏 / 最近页网格列数（vc32 G-05）：**4 列紧凑网格**（v0.5.1 §6）——
         * 卡片宽 ≈ 211 设计 dp、16:9 封面 ≈ 119 设计 dp，首屏两行「封面 + 菜名 + meta」完整可见，不压提示条。
         */
        const val GRID_COLUMNS = 4

        /** 栏头细双线视图高度（设计 dp）：3 = 1px rule_strong + 2 设计 dp gap + 1px rule_soft。 */
        const val HEAD_RULE_HEIGHT_DP = 3f

        /** 栏头标题行与细双线之间的间距（设计 dp）：6。 */
        const val HEAD_RULE_TOP_DP = 6f

        /** 栏头细双线与网格之间的间距（设计 dp）：8。 */
        const val GRID_TOP_GAP_DP = 8f

        /** 空态标题字号（宋体 600 · 18 设计 sp = 36px）。 */
        const val EMPTY_TITLE_SP = 18f

        /** 空态副文案字号（vc32 G-07：系统无衬线 · 13 设计 sp = 26px）。 */
        const val EMPTY_SUB_SP = 13f

        /** 空态印章边长（设计 dp）：48（notes ⑥ 收藏空态 = 印章 48dp）。 */
        const val EMPTY_SEAL_DP = 48f

        /** 印章框内留白（设计 dp，vc29）：2 —— 与 PNG 自带 ~2 设计 dp 透明边叠加 → 印面四周 ≥ 4 设计 dp 余量。 */
        const val EMPTY_SEAL_INSET_DP = 2f

        /** 空态主按钮文案（墨底主按钮，回推荐）。 */
        const val EMPTY_ACTION_LABEL = "回推荐"

        /** 空态「回推荐」按钮高度（设计 dp）：28 = 56px（vc28 按钮档：主按钮高 28 设计 dp）。 */
        const val EMPTY_ACTION_HEIGHT_DP = 28f

        /**
         * vc30（QA-VC28-12，与设置页同规则）清空收藏确认弹窗正文（纯逻辑，可单测）：
         * N == 1 不说「全部 1 道」；N > 1 才用「全部 N 道」。
         */
        fun clearFavoritesMessage(count: Int): String =
            if (count == 1) "将删除 1 道收藏，操作不可撤销。"
            else "将删除全部 $count 道收藏，操作不可撤销。"

        /** vc30（QA-VC28-12）清空最近观看确认弹窗正文：N == 1 不说「全部 1 条」。 */
        fun clearRecentMessage(count: Int): String =
            if (count == 1) "将删除 1 道最近观看记录，操作不可撤销。"
            else "将删除全部 $count 道最近观看记录，操作不可撤销。"

        fun intent(context: Context, mode: String): Intent =
            Intent(context, CollectionActivity::class.java).putExtra(EXTRA_MODE, mode)
    }
}

/**
 * vc28 收藏 / 最近页栏头文案（纯逻辑，可单测）：
 * 「已收藏 · N 道」/「最近观看 · N 条」（N = 当前列表条数；收藏按「道」，最近按「条」）。
 */
object CollectionHeader {

    /** 栏头朱砂序号（vc32 G-14，宋体 700）：收藏 / 最近各一栏 → 「壹」。 */
    const val ORDINAL = "壹"

    /** 栏头标题：「已收藏 · N 道」/「最近观看 · N 道」（vc32 G-14：全站菜谱计数统一量词「道」）。 */
    fun title(favorites: Boolean, count: Int): String =
        if (favorites) "已收藏 · $count 道" else "最近观看 · $count 道"
}

/**
 * v0.5.1 收藏 / 最近页「列表刷新不闪骨架」的纯逻辑（不依赖 Android，可单测）：
 * 每条目用 `uid + 副信息` 组成签名；新旧签名序列完全一致 → 保留旧内容，不重新 submit（滚动位置 / 焦点 / 画面都不动）。
 */
object CollectionListDiff {

    /** uid 与副信息之间的分隔（不会出现在菜名 / 副信息里的控制字符）。 */
    const val KEY_SEPARATOR = "\u0001"

    fun key(uid: String, subtitle: String): String = uid + KEY_SEPARATOR + subtitle

    fun keys(recipes: List<Recipe>, subtitles: Map<String, CardSubtitle>): List<String> =
        recipes.map { key(it.uid, subtitles[it.uid]?.text.orEmpty()) }

    /** 旧签名与新签名完全一致（顺序也算）→ 列表没变。 */
    fun isUnchanged(old: List<String>, new: List<String>): Boolean = old == new
}

/**
 * vc44 UI-010 收藏 / 最近页 MENU 键清空与栏头提示语纯逻辑（不依赖 Android，可单测）：
 * - 仅非空列表在栏头右侧显示「按 MENU 键清空」纯提示文本，空态隐藏；
 * - 仅在已加载、列表非空、未弹出确认框、`KEYCODE_MENU`、`ACTION_DOWN` 且 `repeatCount == 0` 时触发清空确认弹窗。
 */
object CollectionMenuClear {

    /** 对应 `KeyEvent.KEYCODE_MENU`。 */
    const val KEY_MENU = 82

    /** 对应 `KeyEvent.ACTION_DOWN`。 */
    const val ACTION_DOWN = 0

    /** 栏头右侧 MENU 清空提示文案。 */
    const val HINT_TEXT = "按 MENU 键清空"

    /** 栏头右侧 MENU 清空提示字号（设计 sp，12.5 对应 25px，3 米清晰且弱于标题/菜名）。 */
    const val HINT_SP = 12.5f

    fun hintText(hasItems: Boolean): String = if (hasItems) HINT_TEXT else ""

    fun shouldShowHint(hasItems: Boolean): Boolean = hasItems

    fun shouldTrigger(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        loaded: Boolean,
        hasItems: Boolean,
        dialogShowing: Boolean,
    ): Boolean =
        loaded &&
            hasItems &&
            !dialogShowing &&
            keyCode == KEY_MENU &&
            action == ACTION_DOWN &&
            repeatCount == 0
}
