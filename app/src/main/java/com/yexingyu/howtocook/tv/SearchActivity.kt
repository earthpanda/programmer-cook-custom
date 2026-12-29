package com.yexingyu.howtocook.tv

import com.yexingyu.howtocook.tv.data.RecipeCatalog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.CategorySummary
import com.yexingyu.howtocook.tv.data.FocusMemory
import com.yexingyu.howtocook.tv.data.FocusMemoryContext
import com.yexingyu.howtocook.tv.data.FocusScreens
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.SearchHit
import com.yexingyu.howtocook.tv.logic.CandidateWord
import com.yexingyu.howtocook.tv.logic.QwertyKey
import com.yexingyu.howtocook.tv.logic.QwertyKeyKind
import com.yexingyu.howtocook.tv.logic.QwertyKeyboard
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.SearchBackAction
import com.yexingyu.howtocook.tv.logic.SearchBackPolicy
import com.yexingyu.howtocook.tv.logic.SearchFocusZone
import com.yexingyu.howtocook.tv.logic.SearchInitialFocus
import com.yexingyu.howtocook.tv.logic.SearchInput
import com.yexingyu.howtocook.tv.logic.SearchQueries
import com.yexingyu.howtocook.tv.ui.DetailContent
import com.yexingyu.howtocook.tv.ui.FocusTier
import com.yexingyu.howtocook.tv.ui.FocusVisual
import com.yexingyu.howtocook.tv.ui.FocusableCardView
import com.yexingyu.howtocook.tv.ui.FocusableRowView
import com.yexingyu.howtocook.tv.ui.FocusableScrollView
import com.yexingyu.howtocook.tv.ui.Fonts
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TextMetrics
import com.yexingyu.howtocook.tv.ui.TopNavBar
import com.yexingyu.howtocook.tv.ui.TopNavTab
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvRadii
import com.yexingyu.howtocook.tv.ui.TvSurfaces
import com.yexingyu.howtocook.tv.ui.UiScale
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
 * 搜索页 · vc28 方向 A「宋韵食帖」+ 方向 4（结果优先 + 浮层键盘）+ 方向 2（候选行），输入条右侧不放外部输入入口：
 *
 * ### 三态（全屏唯一 3px `ring` 焦点环，不放大）
 * 1. **落地态**（默认，无键盘）：顶栏（当前 tab = 搜索）→ 细输入条 30 设计 dp（纸白 `paper_card` + 1px
 *    `rule_main` + 圆角 2dp，占位「按 OK 输入菜名或拼音首字母」，右侧「共 N 道 / 命中 N 道 / 精确命中 1 道」）→
 *    内容区：壹 分类（10 个水彩磁贴 28dp 图标 + 宋体类名 + 件数；OK 进对应分类页）→ 贰 热门搜索（10 个热词
 *    chip = 单行 10 个，全部可聚焦；OK 直接搜）→ 叁 最近在看（有最近观看：1 张 198dp 大图卡封面 + 宋体菜名 + 事实条 + 摘要 + 看做法/收藏；
 *    无则一行空态提示）；底部提示条 28 设计 dp。vc32（G-02）：单行热词 + 磁贴 78 设计 dp，首屏未滚动时
 *    「叁 最近在看」大图卡（含摘要 2 行 + 看做法 / 收藏）完整显示在底部提示条之上。
 * 2. **输入浮层态**（细输入条 OK 打开）：底部 `overlayHost` 高 178 设计 dp（≈33% 屏）：顶部细双线 → 候选行
 *    （最多 5 条，前缀亮（t_1 粗）+ 补全灰，←→ 选、OK 采用直接出结果）→ 3 行 26 键浮层键盘（键帽 60×32dp、
 *    1px `key_stroke`、圆角 2.5dp、15sp）+ 功能行（空格 300 / 删除 120 / 清空 95 / 收起 95）；浮层上方仍露出结果，
 *    不重排不缩；浮层展开时背景结果不可聚焦（焦点陷阱）；底行 ↓ / 收起 / BACK 收浮层。
 * 3. **结果态**（无键盘、满屏）：输入后即时出结果（收起浮层保留输入串）；模糊命中 = 56dp 行卡列表（12/6 内边距、
 *    70×40 缩略图、宋体 600 菜名 + 前缀朱砂高亮 + 命中标签 + `RecipeFilters.cardSubtitle` meta + ›）；
 *    **精确命中**（`SearchQueries.evaluate` / `exactRecipeMatch`：全名精确或唯一菜名命中）→ 首条升格 214dp 大图卡
 *    （632×356 纸相框封面 + serifBold 50 设计 sp 菜名 + 25dp 食印 + 事实条 + 摘要 2 行 + 墨底「看做法」），
 *    下方「壹 · 其他相关 共 N 道」3 列行卡网格（vc32 G-08：按查询前 2 字字头检索其它做法，如「红烧鱼」→「红烧」系列）；
 *    多命中 / `x` 等短查询保持列表；无结果 → 换词建议 chips（vc32 G-07：副文案改系统无衬线，不再用 ZCOOL）。
 *
 * ### 焦点 / 按键（保留已验收）
 * - 进入默认焦点 = 顶栏「搜索」tab（vc22，`autoFocusCurrentTab = true` + `focusTab`）；`↓` 细输入条 → `↓` 内容首项；
 * - 浮层键盘 `↑` 逐行上移（vc21c：`S↑→W`、`Z↑→A`），仅顶行 `↑` → 候选行；候选 `↓` 回键盘顶行同列、`↑` 回细输入条；
 * - 底行再 `↓` / 收起 / BACK → 收浮层（焦点回细输入条；底行 ↓ 收浮层后落内容首项）；
 * - BACK 逐级：浮层 → 收浮层；输入条 / 内容 → 顶栏搜索 tab；顶栏 → 退出搜索页（切页 `CLEAR_TOP|SINGLE_TOP + finish()`）；
 * - 结果区（`resultsScroll`）仍 `clipChildren = true` + `clipToPadding = false` + 外层 `ResultClipLayout` 显式
 *   `canvas.clipRect`，聚焦项 `ensureResultRowVisible` 按真实可视区校正滚动（4 设计 dp 余量）。
 */
class SearchActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var inputBar: LinearLayout
    private lateinit var inputDisplay: TextView
    private lateinit var hitCountText: TextView
    private lateinit var resultsScroll: FocusableScrollView
    private lateinit var resultsColumn: LinearLayout
    private lateinit var overlayHost: LinearLayout
    private lateinit var candidateRow: LinearLayout
    private lateinit var keyboardDock: LinearLayout
    private lateinit var keyboardPanel: LinearLayout

    /** 全站公共顶栏导航（TopNavBar）：当前页 = 搜索；§9 停留即切换（OK / 点击作兜底）。 */
    private var topNav: TopNavBar? = null

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private val input = SearchInput()
    private var currentHits: List<SearchHit> = emptyList()
    private var currentExact: SearchHit? = null
    private var currentCandidates: List<CandidateWord> = emptyList()

    private var focusListener: ViewTreeObserver.OnGlobalFocusChangeListener? = null
    private var restoringFocus = false
    private val focusSaveRunnable = Runnable { saveFocusMemoryNow() }
    private val focusMetaById = HashMap<Int, FocusTargetMeta>()

    /** vc32（G-15d）：输入条朱砂光标是否显示（仅聚焦输入条 / 浮层打字时显示）。 */
    private var inputCursorVisible = false

    /** 浮层键盘键 → View（保持 QwertyKeyboard 的 29 键语义 + 额外「收起」键）。 */
    private val keyViews = HashMap<QwertyKey, View>()
    private var firstKeyView: View? = null
    private var collapseKeyView: View? = null
    private var lastResultView: View? = null
    private var gridFirstView: View? = null
    /** vc61 S2：复用结果行视图（按 recipeUid + grid 缓存）与落地视图，避免每键/回退重建全部视图与封面。 */
    private val cachedResultRows = HashMap<String, CachedResultRow>()
    private var cachedLandingViews: List<View>? = null
    private var cachedLandingTiles: List<View> = emptyList()
    private var cachedLandingChips: List<View> = emptyList()
    private var cachedLandingRecent: View? = null
    private var cachedLandingMeta: Map<Int, FocusTargetMeta> = emptyMap()
    private var lastRenderedCandidates: List<CandidateWord> = emptyList()
    /** vc39：结果区主焦点项（精确命中大图卡）；模糊 / 空态 / 落地态为 null（首焦点取 resultViews / firstFocusableIn）。 */
    private var resultPrimaryView: View? = null
    private var overlayOpen = false

    /** vc29 首开提速：浮层键盘（29+ 键）懒构建——首次打开浮层时才创建，不在冷启动首帧做。 */
    private var keyboardBuilt = false

    /** 落地/结果内容里可聚焦项（焦点首项与导航接线用）。 */
    private var landingTiles: List<View> = emptyList()
    private var landingChips: List<View> = emptyList()
    private var recentCardView: View? = null
    private var resultViews: List<View> = emptyList()

    /** vc30（QA-VC28-11）：无结果空态块与「换词建议」标题引用（浮层打开时整块上移避让；超高块隐藏标题兜底）。 */
    private var noResultBlock: View? = null
    private var noResultHint: View? = null

    /** 深链 `howtocooktv://search?q=...` 预填的关键词（数据加载完成后填入并搜索，不抢默认焦点）。 */
    private var prefillQuery: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        // vc29 首开提速：onCreate 不碰 repo / store / Fonts / 键盘 / 候选 —— 先出「顶栏 + 细输入条 + 内容区 + 提示条」空骨架
        // （见 buildShell），再后台线程 preload + 预热数据，加载完成才填落地内容；期间「正在加载…」居中可见。
        // 「正在加载…」居中完整显示（命名参数 gravity，不能误当 width）。
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_3)).apply {
            gravity = Gravity.CENTER
        }
        buildShell()
        root.addView(loadingView, frameParams(gravity = Gravity.CENTER))
        prefillQuery = intent?.getStringExtra(EXTRA_QUERY)?.trim()?.takeIf { it.isNotEmpty() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (SearchBackPolicy.onBack(zoneOf(currentFocus), input.value.isNotEmpty())) {
                    SearchBackAction.BACKSPACE_QUERY -> {
                        val wasInCandidates = overlayOpen && currentFocus?.let { isInside(it, candidateRow) } == true
                        input.delete()
                        refreshResults()
                        if (wasInCandidates) focusFirstOverlayTarget()
                    }
                    SearchBackAction.CLOSE_OVERLAY -> closeOverlay(focusContent = false)
                    SearchBackAction.FOCUS_NAV -> focusTopNav()
                    SearchBackAction.EXIT_SEARCH -> finish()
                }
            }
        })
        loadData()
    }

    override fun onResume() {
        super.onResume()
        refreshNavClock()
    }

    override fun onPause() {
        super.onPause()
        flushFocusMemorySave()
    }

    override fun onDestroy() {
        if (::root.isInitialized) {
            root.removeCallbacks(focusSaveRunnable)
            focusListener?.let { listener ->
                root.viewTreeObserver.removeOnGlobalFocusChangeListener(listener)
            }
        }
        focusListener = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------- 顶栏导航（WA 的 TopNavBar）

    /**
     * 顶栏 tab 切换（§9 停留即切换；OK / 点击兜底）：搜索 = 当前页不跳转；其余进对应页面。
     * 切页防堆栈：CLEAR_TOP | SINGLE_TOP 复用栈中已有页面 + finish 当前搜索页，BACK 直接回 MainActivity。
     */
    private fun onNavTabSelected(tab: TopNavTab) {
        when (tab) {
            TopNavTab.SEARCH -> Unit
            TopNavTab.RECOMMEND -> openNavTab(
                Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true),
            )
            TopNavTab.CATALOG -> openNavTab(CatalogActivity.intent(this, null))
            TopNavTab.FAVORITES -> openNavTab(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
            TopNavTab.RECENT -> openNavTab(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
        }
    }

    /** 切页防堆栈：CLEAR_TOP | SINGLE_TOP 回到 / 复用目标页，再 finish 当前搜索页。 */
    private fun openNavTab(intent: Intent) {
        flushFocusMemorySave()
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(intent)
        finish()
    }

    /** 顶栏右侧「时间 · 问候」（随 onResume 刷新）。 */
    private fun refreshNavClock() {
        val now = Calendar.getInstance()
        topNav?.setClock(HomeContent.clockLine(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)))
    }

    /** ↑ 从细输入条 / 内容区回全站顶栏的「搜索」tab。 */
    private fun focusTopNav() {
        topNav?.focusTab(TopNavTab.SEARCH)
    }

    /** 内容区顶部起点（设计 dp）：已挂公共顶栏 → 顶栏下 CONTENT_TOP_DP；顶栏缺失时退回安全区 SAFE_TOP_DP。 */
    private fun contentTopInsetDp(): Float =
        if (topNav != null) TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP

    /**
     * vc29：全部重活在 IO 线程做完再回主线程——仓库 preload + 分类 / 热词 / 全量菜谱等 lazy 映射预热 +
     * 最近观看 uid（UserStore 首次读盘）+ 三个字体解析（Fonts 进程缓存）都不落在首帧主线程。
     */
    private fun loadData() {
        // vc60（CATALOG-UX P2）：仓库目录已解析完成（热缓存 / 后台预热命中）→ 同步快路径：
        // 不经 Dispatchers.IO 那一跳、首帧直接是真实内容（不闪「正在加载…」），其余预热项在后台补。
        if (repo.isCatalogLoaded) {
            warmSearchExtrasAsync()
            onCatalogReady(repo.catalog())
            return
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val catalog = repo.preload()
                    // 预热主线程落地页要用的映射（避免首次 access 在主线程做 374 条 associateBy / JSON 懒加载）
                    runCatching { repo.allRecipes() }
                    runCatching { repo.categories() }
                    runCatching { repo.hotKeywords() }
                    runCatching { repo.warmSearchFastIndex() }
                    // 最近观看 uid（UserStore 首次读盘也放后台）
                    runCatching { store.recents().firstOrNull()?.uid }
                    runCatching { store.focusMemory(FocusScreens.SEARCH) }
                    // 字体解析（assets OTF）后台预热；失败不影响（Fonts 内部回退默认字体）
                    runCatching {
                        Fonts.serifBold(applicationContext)
                        Fonts.serifSemiBold(applicationContext)
                        Fonts.tagline(applicationContext)
                    }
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

    /** vc60 快路径下后台补预热（字体 / 映射 / 用户态）；不阻塞首帧，失败不影响。 */
    private fun warmSearchExtrasAsync() {
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { repo.allRecipes() }
            runCatching { repo.categories() }
            runCatching { repo.hotKeywords() }
            runCatching { repo.warmSearchFastIndex() }
            runCatching { store.recents().firstOrNull()?.uid }
            runCatching {
                Fonts.serifBold(applicationContext)
                Fonts.serifSemiBold(applicationContext)
                Fonts.tagline(applicationContext)
            }
        }
    }

    /** 目录就绪（同步快路径 / 异步 preload 成功）后的落地页构建与焦点恢复。 */
    private fun onCatalogReady(catalog: RecipeCatalog) {
        palettes = catalog.palettes
        loaded = true
        refreshNavClock()
        val prefill = prefillQuery
        prefillQuery = null
        val saved = if (prefill == null) store.focusMemory(FocusScreens.SEARCH) else null
        if (prefill != null) {
            input.set(prefill)
        } else if (saved != null) {
            val savedQuery = saved.context?.query?.trim()?.takeIf { it.isNotEmpty() }
            if (savedQuery != null) input.set(savedQuery)
        }
        refreshResults()
        // 内容就绪后再撤掉居中「正在加载…」，首帧不是空白屏
        if (::loadingView.isInitialized && loadingView.parent === root) root.removeView(loadingView)
        restoringFocus = true
        // HTC-20261229-SEARCH-NAV-FOCUS：从顶栏导航进入搜索页（含已有历史搜索记忆）首帧必须停在顶栏「搜索」tab，
        // 不得自动掉进输入条 / 键盘 / 结果区；用户按 ↓ 或 OK 再进入输入条；从结果进详情按 BACK 返回走 onResume 保持原结果卡焦点。
        val initialFocus = SearchInitialFocus.NAV_TAB
        applyInitialFocus(initialFocus)
        root.post {
            applyInitialFocus(initialFocus)
            restoringFocus = false
        }
    }

    /**
     * 进入搜索页默认焦点（vc22）：优先顶栏当前「搜索」tab（TopNavBar autoFocusCurrentTab 同款）；
     * 顶栏缺失 → 细输入条；最后才键盘首键 Q。
     */
    private fun applyInitialFocus(initial: SearchInitialFocus) {
        when (initial) {
            SearchInitialFocus.NAV_TAB -> {
                if (topNav?.focusTab(TopNavTab.SEARCH) == true) return
                if (::inputBar.isInitialized && inputBar.requestFocus()) return
                focusKeyboardFirst()
            }
            SearchInitialFocus.INPUT -> {
                if (::inputBar.isInitialized && inputBar.requestFocus()) return
                focusKeyboardFirst()
            }
            SearchInitialFocus.KEYBOARD -> focusKeyboardFirst()
        }
    }

    // ---------------------------------------------------------------- 布局骨架

    /**
     * vc29：只搭首帧可见的空骨架（顶栏 + 细输入条 + 内容区 + 浮层容器 + 提示条），
     * **不读 repo / store / Fonts、不构建键盘 / 候选 / 落地内容**——这些都在 buildShell 之后由 loadData 在 IO 线程做完再填。
     */
    private fun buildShell() {
        root.removeAllViews()
        // 全站顶栏导航：挂到 root 顶部（0..CONTENT_TOP_DP = 52 设计 dp）；当前 tab = 搜索；autoFocusCurrentTab = true。
        val nav = attachTopNav(
            currentTab = TopNavTab.SEARCH,
            onSelect = { tab -> onNavTabSelected(tab) },
            onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
            autoFocusCurrentTab = true,
        )
        topNav = nav
        refreshNavClock()

        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        root.addView(
            main,
            frameParams(
                height = ViewGroup.LayoutParams.MATCH_PARENT,
                top = contentTopInsetDp(),
                bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP,
            ),
        )

        // ---- 细输入条（30 设计 dp）：纸白 + 1px rule_main + 圆角 2dp；左侧放大镜 + 输入串/占位 + 右侧计数 ----
        inputBar = LinearLayout(this).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(10f, 0f, 12f, 0f)
            // vc42：输入条聚焦只画轻暖 1dp 描边（+ 朱砂软光标），不再复用菜品卡同款 3px 焦点环 + 柔晕，
            // 避免与大卡焦点框同时出现时像两个并列选中框；失焦自动恢复普通 1px rule_main 边框。
            background = FocusVisual.inputBarStates(
                context = this@SearchActivity,
                radiusDesign = INPUT_CORNER_DP,
                normalBg = color(R.color.paper_card),
                normalStroke = color(R.color.rule_main),
                focusedBg = color(R.color.paper_card),
            )
            isClickable = true
            setOnClickListener { openOverlay() }
            setOnKeyListener { _, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        if (overlayOpen) focusFirstOverlayTarget() else openOverlay()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (overlayOpen) focusFirstOverlayTarget() else focusContentFirst()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (!overlayOpen) focusTopNav()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
            }
        }
        inputBar.installFocusScale(INPUT_FOCUS_SCALE)
        focusMetaById[inputBar.id] = FocusTargetMeta(focusTag = "input")
        val magnifier = ImageView(this).apply {
            setImageResource(R.drawable.ic_nav_search)
            scaleType = ImageView.ScaleType.FIT_CENTER
            colorFilter = PorterDuffColorFilter(color(R.color.t_3), PorterDuff.Mode.SRC_IN)
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        inputBar.addView(magnifier, LinearLayout.LayoutParams(dp(13f), dp(13f)))
        inputDisplay = textView("", 13.5f, color(R.color.t_1)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        inputBar.addView(inputDisplay, linearParams(width = 0, left = 7f).apply { weight = 1f })
        hitCountText = textView("", 11f, color(R.color.t_2), minSp = 11f).apply {
            maxLines = 1
            gravity = Gravity.CENTER_VERTICAL
        }
        inputBar.addView(hitCountText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 10f))
        main.addView(
            inputBar,
            linearParams(
                height = dp(INPUT_BAR_HEIGHT_DP),
                left = TopNavBar.SIDE_INSET_DP,
                top = TOP_BAR_TOP_GAP_DP,
                right = TopNavBar.SIDE_INSET_DP,
            ),
        )
        // 顶栏 tab / 齿轮 ↓ 直接落细输入条。
        topNav?.let { bar ->
            TopNavTab.entries.forEach { tab -> bar.tabView(tab).nextFocusDownId = inputBar.id }
            bar.settingsView().nextFocusDownId = inputBar.id
        }

        // ---- 内容区（weight=1）：外层 ResultClipLayout 显式 clipRect + resultsScroll（clipChildren=true / clipToPadding=false）
        val resultsClip = ResultClipLayout(this)
        resultsScroll = FocusableScrollView(this).apply {
            isFillViewport = true
            scrollKeysEnabled = false
            clipChildren = true
            clipToPadding = false
            // vc32（G-15d ③）：结果列表底部 10 设计 dp 纸底渐隐（同详情页），第 7 行 meta 不在视口底硬切。
            viewportFadeHeightDp = RESULT_BOTTOM_FADE_DP
            viewportFadeColor = color(R.color.bg_0)
            setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)
            isFocusable = false
            isFocusableInTouchMode = false
        }
        resultsColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        resultsScroll.addView(
            resultsColumn,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        resultsClip.addView(
            resultsScroll,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        main.addView(
            resultsClip,
            linearParams(
                height = 0,
                left = TopNavBar.SIDE_INSET_DP,
                top = CONTENT_TOP_GAP_DP,
                right = TopNavBar.SIDE_INSET_DP,
            ).apply { weight = 1f },
        )

        // ---- 输入浮层（默认 GONE）：高 178 设计 dp ≈ 33% 屏，贴内容区底（底 = 内容底 502 设计 dp）----
        buildOverlayHost()

        val listener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus ->
            updateInputCursor(newFocus)
            onGlobalFocusChanged(newFocus)
        }
        root.viewTreeObserver.addOnGlobalFocusChangeListener(listener)
        focusListener = listener
        // 输入条先显示占位文字（计数等加载完成后再填，不读 repo）
        updateInputBarDisplay()
        updateInputCursor(null)
    }

    // ---------------------------------------------------------------- 输入浮层（候选行 + 3 行键盘 + 功能行）

    private fun buildOverlayHost() {
        overlayHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            setBackgroundColor(color(R.color.nav_bar_bg))
            visibility = View.GONE
        }
        // 顶部细双线：1px line_1 + 2dp gap + 1px rule_soft
        overlayHost.addView(
            View(this).apply { setBackgroundColor(color(R.color.line_1)) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, TvRadii.hairlinePx()),
        )
        overlayHost.addView(
            View(this),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2f)),
        )
        overlayHost.addView(
            View(this).apply { setBackgroundColor(color(R.color.rule_soft)) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, TvRadii.hairlinePx()),
        )
        candidateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(12f, 0f, 12f, 0f)
            visibility = View.GONE
        }
        overlayHost.addView(
            candidateRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(CANDIDATE_HEIGHT_DP)).apply {
                topMargin = dp(3f)
            },
        )
        keyboardDock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.kb_bg))
            clipChildren = false
        }
        keyboardPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            setDesignPadding(4f, 3f, 4f, 3f)
        }
        // vc29：键盘键（29+ 个 View）不在首帧构建 —— 首次打开浮层时再懒构建
        keyboardDock.addView(
            keyboardPanel,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        overlayHost.addView(
            keyboardDock,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0).apply { weight = 1f },
        )
        root.addView(
            overlayHost,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(OVERLAY_HEIGHT_DP),
                Gravity.BOTTOM,
            ).apply {
                bottomMargin = dp(TvActivity.CONTENT_BOTTOM_MARGIN_DP)
            },
        )
    }

    private fun buildOverlayKeyboard() {
        keyboardPanel.removeAllViews()
        keyViews.clear()
        firstKeyView = null
        collapseKeyView = null
        // 3 行 26 键（vc28 A mockup：键帽 60×32dp、间隙 5dp、15sp、1px key_stroke、圆角 2.5dp）；
        // 旧版 46dp 几何 QwertyLayout.keyWidthDp(key, rowIndex) 不再用于浮层键盘，键位/上下行关系仍走 QwertyKeyboard。
        for (rowIndex in 0..2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
            }
            QwertyKeyboard.rows[rowIndex].forEachIndexed { col, key ->
                val view = buildOverlayLetterKey(key, rowIndex, col)
                row.addView(
                    view,
                    LinearLayout.LayoutParams(dp(OVERLAY_KEY_WIDTH_DP), dp(OVERLAY_KEY_HEIGHT_DP)).apply {
                        if (col > 0) marginStart = dp(OVERLAY_KEY_GAP_DP)
                    },
                )
            }
            keyboardPanel.addView(
                row,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(OVERLAY_KEY_HEIGHT_DP)).apply {
                    if (rowIndex > 0) topMargin = dp(OVERLAY_ROW_GAP_DP)
                },
            )
        }
        // 功能行：空格 300 / 删除 120 / 清空 95 / 收起 95
        val fnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            clipChildren = false
        }
        val widths = listOf(OVERLAY_SPACE_WIDTH_DP, OVERLAY_DELETE_WIDTH_DP, OVERLAY_CLEAR_WIDTH_DP)
        QwertyKeyboard.functionKeys.forEachIndexed { col, key ->
            val view = buildOverlayFnKey(key, col)
            fnRow.addView(
                view,
                LinearLayout.LayoutParams(dp(widths[col]), dp(OVERLAY_FN_HEIGHT_DP)).apply {
                    if (col > 0) marginStart = dp(OVERLAY_KEY_GAP_DP)
                },
            )
        }
        val collapse = buildCollapseKey().also { collapseKeyView = it }
        fnRow.addView(
            collapse,
            LinearLayout.LayoutParams(dp(OVERLAY_COLLAPSE_WIDTH_DP), dp(OVERLAY_FN_HEIGHT_DP)).apply {
                marginStart = dp(OVERLAY_KEY_GAP_DP)
            },
        )
        keyboardPanel.addView(
            fnRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(OVERLAY_FN_HEIGHT_DP)).apply {
                topMargin = dp(4f)
            },
        )
    }

    private fun keycapBackground(): android.graphics.drawable.StateListDrawable =
        FocusVisual.buttonStates(
            context = this,
            tier = FocusTier.SMALL,
            radiusDesign = TvRadii.KEYCAP_DP,
            normalBg = color(R.color.paper_frame),
            normalStroke = color(R.color.key_stroke),
            focusedBg = color(R.color.paper_frame),
        )

    private fun buildOverlayLetterKey(key: QwertyKey, rowIndex: Int, colIndex: Int): View {
        val view = textView(key.label, KEY_TEXT_SP, color(R.color.t_1), bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            background = keycapBackground()
            isClickable = true
            installFocusScale(TvRadii.FOCUS_SCALE) { focused -> if (focused) lastResultView = null }
            setOnClickListener { handleKey(key) }
            setOnKeyListener { _, keyCode, event -> handleLetterKeyNav(rowIndex, colIndex, keyCode, event) }
        }
        keyViews[key] = view
        if (rowIndex == 0 && colIndex == 0) firstKeyView = view
        return view
    }

    private fun buildOverlayFnKey(key: QwertyKey, colIndex: Int): View {
        val view = textView(key.label, FUNCTION_KEY_TEXT_SP, color(R.color.t_2), minSp = FUNCTION_KEY_TEXT_SP).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            background = keycapBackground()
            isClickable = true
            installFocusScale(TvRadii.FOCUS_SCALE)
            setOnClickListener { handleKey(key) }
            setOnKeyListener { _, keyCode, event -> handleFnKeyNav(colIndex, keyCode, event) }
        }
        keyViews[key] = view
        return view
    }

    private fun buildCollapseKey(): View = textView("收起", FUNCTION_KEY_TEXT_SP, color(R.color.t_2), minSp = FUNCTION_KEY_TEXT_SP).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        background = keycapBackground()
        isClickable = true
        installFocusScale(TvRadii.FOCUS_SCALE)
        setOnClickListener { closeOverlay(focusContent = false) }
        setOnKeyListener { _, keyCode, event -> handleCollapseKeyNav(keyCode, event) }
    }

    private fun handleKey(key: QwertyKey) {
        when (key.kind) {
            QwertyKeyKind.LETTER -> key.letter?.let { input.appendLetter(it) }
            QwertyKeyKind.SPACE -> input.appendSpace()
            QwertyKeyKind.DELETE -> input.delete()
            QwertyKeyKind.CLEAR -> input.clear()
        }
        refreshResults()
    }

    // 浮层键盘方向键：↑ 逐行上移（vc21c：S↑→W、Z↑→A）；顶行 ↑ → 候选行；↓ 逐行下移；功能行 ↓ → 收浮层回内容。
    private fun handleLetterKeyNav(rowIndex: Int, colIndex: Int, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (rowIndex == 0) focusCandidate(colIndex) else moveKeyFocus(rowIndex - 1, colIndex)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (rowIndex == 2) focusFunctionForColumn(colIndex) else moveKeyFocus(rowIndex + 1, colIndex)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (colIndex > 0) moveKeyFocus(rowIndex, colIndex - 1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (colIndex < QwertyKeyboard.rows[rowIndex].lastIndex) moveKeyFocus(rowIndex, colIndex + 1)
                return true
            }
        }
        return false
    }

    private fun handleFnKeyNav(colIndex: Int, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                moveKeyFocus(2, when (colIndex) { 0 -> 0; 1 -> 3; else -> 6 })
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                // 底行再 ↓ → 收浮层回落地 / 结果态
                closeOverlay(focusContent = true)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (colIndex > 0) keyViews[QwertyKeyboard.functionKeys[colIndex - 1]]?.requestFocus()
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (colIndex < QwertyKeyboard.functionKeys.lastIndex) {
                    keyViews[QwertyKeyboard.functionKeys[colIndex + 1]]?.requestFocus()
                } else {
                    collapseKeyView?.requestFocus()
                }
                return true
            }
        }
        return false
    }

    private fun handleCollapseKeyNav(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                moveKeyFocus(2, 6)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                closeOverlay(focusContent = true)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                keyViews[QwertyKeyboard.functionKeys.last()]?.requestFocus()
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> return true
        }
        return false
    }

    private fun handleCandidateKeyNav(index: Int, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (index > 0) candidateRow.getChildAt(index - 1)?.requestFocus()
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (index < candidateRow.childCount - 1) candidateRow.getChildAt(index + 1)?.requestFocus()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                focusInputBar()
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                // 候选 ↓ 回键盘顶行同列
                moveKeyFocus(0, index.coerceIn(0, QwertyKeyboard.rows[0].lastIndex))
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                adoptCandidate(index)
                return true
            }
        }
        return false
    }

    private fun moveKeyFocus(rowIndex: Int, colIndex: Int) {
        QwertyKeyboard.keyAt(rowIndex, colIndex)?.let { key -> keyViews[key]?.requestFocus() }
    }

    private fun focusCandidate(colIndex: Int) {
        if (overlayOpen && candidateRow.visibility == View.VISIBLE && candidateRow.childCount > 0) {
            candidateRow.getChildAt(colIndex.coerceIn(0, candidateRow.childCount - 1)).requestFocus()
        } else {
            focusInputBar()
        }
    }

    private fun focusFunctionForColumn(colIndex: Int) {
        val key = QwertyKeyboard.functionForColumn(colIndex)
        keyViews[key]?.requestFocus()
    }

    private fun focusKeyboardFirst() {
        firstKeyView?.requestFocus()
    }

    private fun focusInputBar() {
        if (::inputBar.isInitialized) inputBar.requestFocus()
    }

    private fun focusContentFirst() {
        firstFocusableIn(resultsColumn)?.requestFocus() ?: focusInputBar()
    }

    private fun focusFirstOverlayTarget() {
        if (candidateRow.visibility == View.VISIBLE && candidateRow.childCount > 0) {
            candidateRow.getChildAt(0).requestFocus()
        } else {
            focusKeyboardFirst()
        }
    }

    /** 细输入条 OK 打开输入浮层：背景结果不可聚焦（焦点陷阱），焦点落键盘首键 Q（可立刻打字）。 */
    private fun openOverlay() {
        if (overlayOpen || !::overlayHost.isInitialized) return
        overlayOpen = true
        overlayHost.visibility = View.VISIBLE
        resultsScroll.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        // vc29：键盘首次打开时才构建（不在冷启动首帧创建 29+ 键）；候选只在浮层打开期间才计算
        if (!keyboardBuilt) {
            buildOverlayKeyboard()
            keyboardBuilt = true
        }
        currentCandidates = if (input.value.isNotBlank()) {
            SearchQueries.candidates(input.value, currentHits, CANDIDATE_MAX)
        } else {
            emptyList()
        }
        rebuildCandidates()
        // vc30（QA-VC28-11）：浮层打开 → 无结果空态整块上移到浮层上沿之上（「换词建议」不再被键盘面板半行硬裁）
        refreshNoResultAvoidance()
        focusKeyboardFirst()
        updateInputCursor(currentFocus)
    }

    /**
     * 收浮层：恢复背景可聚焦；[focusContent] = true（底行 ↓）→ 落内容首项；否则 [focusInput] = true 时回细输入条。
     * vc39：候选采用（[adoptCandidate]）传 `focusInput = false`——浮层收起后由 [focusFirstResultAfterAdopt]
     * 直接把焦点落结果卡，中间不闪回细输入条；其余调用（BACK / 收起键 / 底行 ↓）沿用默认 `focusInput = true`。
     */
    private fun closeOverlay(focusContent: Boolean, focusInput: Boolean = true) {
        if (!overlayOpen) return
        overlayOpen = false
        overlayHost.visibility = View.GONE
        resultsScroll.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        // vc30（QA-VC28-11）：关浮层 → 无结果空态恢复垂直居中（vc29 布局）
        refreshNoResultAvoidance()
        if (focusContent) {
            focusContentFirst()
        } else if (focusInput) {
            focusInputBar()
        }
        updateInputCursor(currentFocus)
    }

    private fun rebuildCandidates() {
        val cands = currentCandidates
        if (!overlayOpen || cands.isEmpty()) {
            lastRenderedCandidates = emptyList()
            candidateRow.removeAllViews()
            candidateRow.visibility = View.GONE
            return
        }
        if (cands == lastRenderedCandidates && candidateRow.childCount == cands.size) {
            candidateRow.visibility = View.VISIBLE
            return
        }
        lastRenderedCandidates = cands
        candidateRow.removeAllViews()
        candidateRow.visibility = View.VISIBLE
        cands.forEachIndexed { index, cand ->
            val chip = buildCandidateChip(cand, index)
            candidateRow.addView(
                chip,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(CANDIDATE_HEIGHT_DP)).apply {
                    if (index > 0) marginStart = dp(CANDIDATE_GAP_DP)
                },
            )
        }
    }

    private fun buildCandidateChip(cand: CandidateWord, index: Int): View {
        val word = cand.word
        val text = SpannableString(word)
        val range = cand.highlight
        if (range != null && range.start < range.end && range.end <= word.length) {
            text.setSpan(ForegroundColorSpan(color(R.color.t_1)), range.start, range.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(StyleSpan(android.graphics.Typeface.BOLD), range.start, range.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (range.end < word.length) {
                text.setSpan(ForegroundColorSpan(color(R.color.t_3)), range.end, word.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (range.start > 0) {
                text.setSpan(ForegroundColorSpan(color(R.color.t_3)), 0, range.start, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else {
            text.setSpan(ForegroundColorSpan(color(R.color.t_3)), 0, word.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return textView(text, 14f, color(R.color.t_1), bold = true).apply {
            typeface = Fonts.serifSemiBold(this@SearchActivity)
            gravity = Gravity.CENTER
            maxLines = 1
            setDesignPadding(7f, 0f, 7f, 0f)
            background = FocusVisual.chipStates(
                context = this@SearchActivity,
                radiusDesign = CANDIDATE_CORNER_DP,
                normalBg = color(R.color.paper_frame),
                normalStroke = color(R.color.rule_card),
                focusedBg = color(R.color.paper_frame),
            )
            isClickable = true
            installFocusScale(TvRadii.FOCUS_SCALE)
            setOnClickListener { adoptCandidate(index) }
            setOnKeyListener { _, keyCode, event -> handleCandidateKeyNav(index, keyCode, event) }
        }
    }

    /**
     * vc39：候选 OK / 触摸采用 —— 填入候选词并触发精确搜索（保持既有行为），**立即收起软键盘浮层**
     * （不重开），并在同一次操作里把焦点移到中间结果区对应菜品卡（精确命中大卡优先，多条模糊结果取第一条）。
     */
    private fun adoptCandidate(index: Int) {
        val cand = currentCandidates.getOrNull(index) ?: return
        input.set(cand.word)
        // 先收浮层（overlayOpen=false / overlayHost GONE / 结果区恢复可聚焦），再刷新结果：
        // refreshResults 在 overlayOpen=false 下不再重建候选行，键盘浮层也不会遮挡结果区或残留「OK 采用」hint。
        if (overlayOpen) {
            closeOverlay(focusContent = false, focusInput = false)
        }
        refreshResults()
        focusFirstResultAfterAdopt()
    }

    /**
     * vc39：采用候选后落焦结果区首项 —— 立即请求一次焦点（常见路径同步成功），
     * 再 `post` 到布局完成（键盘浮层收起 + 新结果卡 attach / 测量）后兜底校正焦点与滚动，并同步 hint。
     * 使用 [View.requestFocusFromTouch]：触控点候选时即使设备处于 touch mode 也会回到 TV 焦点模型，
     * 让焦点环同样可见地落在这道菜上（纯 D-pad 路径无副作用）。
     */
    private fun focusFirstResultAfterAdopt() {
        val immediate = firstResultFocusTarget()
        if (immediate == null) {
            focusInputBar()
            updateInputCursor(currentFocus)
            return
        }
        immediate.requestFocusFromTouch()
        updateInputCursor(currentFocus)
        root.post {
            if (overlayOpen) return@post
            val focused = currentFocus
            val stillInResults = focused != null && isInside(focused, resultsColumn)
            // vc42：若用户已主动把焦点移到细输入条 / 顶栏（如 adopt 后立刻按 ↑ 回输入栏），
            // 尊重用户焦点，不把焦点抢回结果大卡（否则会出现输入栏与结果卡焦点来回争抢）。
            val userMovedAway = focused != null && !stillInResults &&
                (isInside(focused, inputBar) || (topNav?.let { isInside(focused, it) } ?: false))
            if (!stillInResults && !userMovedAway) {
                firstResultFocusTarget()?.requestFocusFromTouch() ?: focusInputBar()
            }
            val target = currentFocus
            if (target != null && isInside(target, resultsColumn)) ensureResultRowVisible(target)
            updateInputCursor(currentFocus)
        }
    }

    /**
     * vc39：结果区首焦点目标 —— 精确命中大图卡优先（[resultPrimaryView]），其次第一条模糊 / 相关行卡
     * （[resultViews]），最后空态换词建议等任意可聚焦项（[firstFocusableIn]）。
     */
    private fun firstResultFocusTarget(): View? {
        resultPrimaryView?.let { view ->
            if (view.visibility == View.VISIBLE && view.isFocusable) return view
        }
        resultViews.firstOrNull { it.visibility == View.VISIBLE && it.isFocusable }?.let { return it }
        return firstFocusableIn(resultsColumn)
    }

    // ---------------------------------------------------------------- 搜索状态 / 结果

    private fun refreshResults() {
        if (!loaded) return
        // vc30：状态重算前先丢掉旧的无结果空态引用（仅 buildNoResult 会重新赋值）
        noResultBlock = null
        noResultHint = null
        val query = input.value
        if (query.isBlank()) {
            currentHits = emptyList()
            currentExact = null
            currentCandidates = emptyList()
            buildLanding()
        } else {
            currentHits = SearchQueries.search(repo, query, DEFAULT_LIMIT)
            val outcome = SearchQueries.evaluate(query, currentHits)
            currentExact = outcome.exact
            // vc29：候选行只在浮层打开时才算（关闭态不构建候选，减少每次输入 / 首开的工作量）
            currentCandidates = if (overlayOpen) SearchQueries.candidates(query, currentHits, CANDIDATE_MAX) else emptyList()
            when {
                currentHits.isEmpty() -> buildNoResult(query)
                outcome.exact != null -> buildExactResult(query, outcome.exact, currentHits)
                else -> buildFuzzyResults(query, currentHits)
            }
        }
        updateInputBarDisplay()
        if (overlayOpen) rebuildCandidates()
        resultsScroll.scrollTo(0, 0)
        updateInputCursor(currentFocus)
    }

    private fun updateInputBarDisplay() {
        val query = input.value
        if (query.isBlank()) {
            // vc32（G-15d ①）：光标（朱砂 ▏）只在聚焦输入条 / 浮层打字时显示；未聚焦不常驻。
            val text = SpannableString(if (inputCursorVisible) "▏$PLACEHOLDER_INPUT" else PLACEHOLDER_INPUT)
            if (inputCursorVisible) {
                text.setSpan(ForegroundColorSpan(color(R.color.cinnabar)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                text.setSpan(ForegroundColorSpan(color(R.color.t_3)), 1, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                text.setSpan(ForegroundColorSpan(color(R.color.t_3)), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            inputDisplay.text = text
            // 首开骨架阶段（!loaded）不读 repo（避免主线程触发懒加载），计数留空；加载完成刷新后填「共 N 道」
            hitCountText.text = if (loaded) "共 ${repo.recipeCount} 道" else ""
            hitCountText.setTextColor(color(R.color.t_2))
            return
        }
        val text = SpannableString(if (inputCursorVisible) query + "▏" else query)
        if (inputCursorVisible) {
            text.setSpan(ForegroundColorSpan(color(R.color.cinnabar)), query.length, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        inputDisplay.text = text
        val exact = currentExact
        when {
            exact != null -> {
                hitCountText.text = "精确命中 1 道"
                hitCountText.setTextColor(color(R.color.cinnabar))
            }
            currentHits.isNotEmpty() -> {
                hitCountText.text = "命中 ${currentHits.size} 道"
                hitCountText.setTextColor(color(R.color.t_2))
            }
            else -> {
                hitCountText.text = "命中 0 道"
                hitCountText.setTextColor(color(R.color.t_3))
            }
        }
    }

    // ---- 落地态（无键盘）：壹 分类 / 贰 热门搜索 / 叁 最近在看 ----

    private fun buildLanding() {
        val paletteMap = palettes ?: return
        resetContentFocusMeta()
        resultsColumn.removeAllViews()
        resultsColumn.gravity = Gravity.TOP
        resultViews = emptyList()
        resultPrimaryView = null
        gridFirstView = null
        cachedLandingViews?.let { cached ->
            cached.forEach { child ->
                (child.parent as? ViewGroup)?.removeView(child)
                resultsColumn.addView(child)
            }
            landingTiles = cachedLandingTiles
            landingChips = cachedLandingChips
            recentCardView = cachedLandingRecent
            focusMetaById.putAll(cachedLandingMeta)
            wireLandingFocus()
            return
        }
        landingTiles = emptyList()
        landingChips = emptyList()
        recentCardView = null

        val headTrim = dp(HomeContent.SECTION_HEAD_TRIM_V_DP)
        // 壹 · 分类（10 个水彩磁贴）
        val categories = repo.categories()
        resultsColumn.addView(
            sectionHead("壹", "分类", "分门别类 · 点进去就是全部菜", "${categories.size} 类 · ${repo.recipeCount} 道"),
            linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = -headTrim
                bottomMargin = -headTrim
            },
        )
        val tilesRow = buildCategoryTiles(categories)
        resultsColumn.addView(
            tilesRow,
            linearParams(top = LANDING_BLOCK_TOP_GAP_DP, bottom = LANDING_BLOCK_BOTTOM_GAP_DP),
        )

        // 贰 · 热门搜索（vc32 G-02：10 个热词 chip 单行，全部可聚焦；栏头计数 = 实际渲染 chip 数）
        val hotWords = repo.hotKeywords().map { it.keyword }.filter { it.isNotBlank() }.distinct()
            .take(HOT_KEYWORD_COUNT)
        resultsColumn.addView(
            sectionHead("贰", "热门搜索", "大家都在找 · 点一下直接搜", "${hotWords.size} 个热词"),
            linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT, top = LANDING_SECTION_HEAD_TOP_DP).apply {
                topMargin -= headTrim
                bottomMargin = -headTrim
            },
        )
        val hotRows = buildHotRows(hotWords)
        if (hotRows != null) {
            resultsColumn.addView(
                hotRows,
                linearParams(top = LANDING_BLOCK_TOP_GAP_DP, bottom = LANDING_BLOCK_BOTTOM_GAP_DP),
            )
        }

        // 叁 · 最近在看（有最近观看 → 1 张大图卡；无 → 空态提示）
        val recent = store.recents().firstOrNull()?.let { repo.recipeByUid(it.uid) }
        resultsColumn.addView(
            sectionHead("叁", "最近在看", "最近刚看过 · 接着看", "最近观看 ${store.recentCount()} 道"),
            linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT, top = LANDING_SECTION_HEAD_TOP_DP).apply {
                topMargin -= headTrim
                bottomMargin = -headTrim
            },
        )
        if (recent != null) {
            val card = buildRecentCard(recent, paletteMap)
            recentCardView = card
            resultsColumn.addView(
                card,
                linearParams(height = dp(RECENT_CARD_HEIGHT_DP), top = LANDING_BLOCK_TOP_GAP_DP),
            )
        } else {
            resultsColumn.addView(
                textView("还没有最近在看 · 去分类里挑一道试试", 12.5f, color(R.color.t_3)),
                linearParams(top = 10f, bottom = 8f),
            )
        }
        wireLandingFocus()
        val snapshot = ArrayList<View>(resultsColumn.childCount)
        for (i in 0 until resultsColumn.childCount) {
            snapshot += resultsColumn.getChildAt(i)
        }
        cachedLandingViews = snapshot
        cachedLandingTiles = landingTiles
        cachedLandingChips = landingChips
        cachedLandingRecent = recentCardView
        cachedLandingMeta = HashMap(focusMetaById)
    }

    private fun sectionHead(ordinal: String, title: String, sub: String?, trailing: String?): LinearLayout {
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            minimumHeight = dp(HomeContent.SECTION_HEAD_HEIGHT_DP)
        }
        head.addView(
            textView(ordinal, HomeContent.SECTION_ORD_SP, color(R.color.cinnabar), bold = true).apply {
                typeface = Fonts.serifBold(this@SearchActivity)
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 1
                TextMetrics.applySafeTitle(this)
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        head.addView(
            View(this).apply { setBackgroundColor(color(R.color.cinnabar_soft)) },
            LinearLayout.LayoutParams(TvRadii.hairlinePx(), dp(HomeContent.SECTION_ORD_BAR_H_DP)).apply {
                leftMargin = dp(HomeContent.SECTION_ORD_BAR_LEFT_DP)
                rightMargin = dp(HomeContent.SECTION_ORD_BAR_RIGHT_DP)
            },
        )
        head.addView(
            textView(title, HomeContent.SECTION_TITLE_SP, color(R.color.t_1), bold = true).apply {
                typeface = Fonts.serifSemiBold(this@SearchActivity)
                letterSpacing = HomeContent.SECTION_TITLE_LETTER_SPACING
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 1
                TextMetrics.applySafeTitle(this)
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        if (!sub.isNullOrBlank()) {
            head.addView(
                textView(sub, HomeContent.SECTION_SUB_SP, color(R.color.t_3), minSp = HomeContent.SECTION_SUB_SP).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = HomeContent.SECTION_SUB_GAP_DP),
            )
        }
        head.addView(
            View(this).apply { background = TvSurfaces.doubleRuleH(this@SearchActivity) },
            LinearLayout.LayoutParams(0, dp(HomeContent.SECTION_RULE_H_DP)).apply {
                weight = 1f
                leftMargin = dp(HomeContent.SECTION_RULE_SIDE_DP)
                rightMargin = dp(HomeContent.SECTION_RULE_SIDE_DP)
                gravity = Gravity.CENTER_VERTICAL
            },
        )
        if (!trailing.isNullOrBlank()) {
            head.addView(
                textView(trailing, HomeContent.SECTION_SUB_SP, color(R.color.t_3), minSp = HomeContent.SECTION_SUB_SP).apply {
                    maxLines = 1
                },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = HomeContent.SECTION_SUB_GAP_DP),
            )
        }
        return head
    }

    private fun buildCategoryTiles(categories: List<CategorySummary>): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        val tiles = ArrayList<View>()
        categories.forEachIndexed { index, cat ->
            val tile = FocusableCardView(this, TvRadii.CARD_DP, TvRadii.FOCUS_SCALE).apply {
                id = View.generateViewId()
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                clipChildren = false
                isClickable = true
                // vc32（G-02）：磁贴回到 78 设计 dp（原设计 ~72），内部固定行高预算 = padding 2/2 + 图标 28 + 名称顶距 1 +
                // 名称 30（两行 12sp 仍完整不裁）+ 名称/件数间距 2（vc31 保留）+ 件数 13 = 78；
                // 10 枚名称块与件数块之间统一留 TILE_COUNT_TOP_DP = 2 设计 dp（4px），不再 0 间距贴边。
                setDesignPadding(TILE_PAD_H_DP, TILE_PAD_TOP_DP, TILE_PAD_H_DP, TILE_PAD_BOTTOM_DP)
                background = TvSurfaces.card(this@SearchActivity, TvRadii.CARD_DP)
                tag = TAG_LANDING
                setOnClickListener { startActivity(CatalogActivity.intent(this@SearchActivity, cat.key)) }
            }
            val icon = ImageView(this).apply {
                setImageResource(categoryIconRes(cat.key))
                scaleType = ImageView.ScaleType.FIT_CENTER
                isFocusable = false
                isClickable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            tile.addView(icon, LinearLayout.LayoutParams(dp(TILE_ICON_DP), dp(TILE_ICON_DP)))
            // vc29：磁贴名称允许两行折行，不再 ellipsize 截断；定高 32 设计 dp 两行居中，
            // 单行 / 两行名称与下方件数行保持同一基线（全部 10 个磁贴对齐）。
            // vc30（QA-VC28-12）：长名走 [searchTileLabel] 手动断点（「酱料和其它材料」→「酱料和 / 其它材料」两行均衡），
            // 不再自动折成 6+1；其余 9 枚 ≤ 6 字原样单行，磁贴宽高 / 行高 / 件数对齐不变。
            // vc31（P-002）：名称块与下方件数块之间统一留 [TILE_COUNT_TOP_DP] 间距（≥2 设计 dp / 4px）。
            tile.addView(
                textView(searchTileLabel(cat.nameZh), TILE_NAME_SP, color(R.color.t_1), bold = true).apply {
                    typeface = Fonts.serifSemiBold(this@SearchActivity)
                    maxLines = 2
                    gravity = Gravity.CENTER
                    setLineSpacing(0f, TILE_NAME_LINE_SPACING)
                },
                linearParams(height = dp(TILE_NAME_HEIGHT_DP), top = TILE_NAME_TOP_DP),
            )
            tile.addView(
                textView("${cat.count} 道", TILE_COUNT_SP, color(R.color.t_3), minSp = TILE_COUNT_SP).apply {
                    maxLines = 1
                    gravity = Gravity.CENTER
                },
                linearParams(height = dp(TILE_COUNT_HEIGHT_DP), top = TILE_COUNT_TOP_DP),
            )
            row.addView(
                tile,
                LinearLayout.LayoutParams(0, dp(TILE_HEIGHT_DP), 1f).apply {
                    if (index > 0) marginStart = dp(TILE_GAP_DP)
                },
            )
            tiles += tile
            focusMetaById[tile.id] = FocusTargetMeta(focusTag = "tile:$index", itemIndex = index)
        }
        landingTiles = tiles
        return row
    }

    private fun categoryIconRes(key: String): Int = when (key) {
        "vegetable_dish" -> R.drawable.ic_cat_sucai
        "meat_dish" -> R.drawable.ic_cat_huncai
        "aquatic" -> R.drawable.ic_cat_shuichan
        "breakfast" -> R.drawable.ic_cat_zaocan
        "staple" -> R.drawable.ic_cat_zhushi
        "semi-finished" -> R.drawable.ic_cat_banjiayou
        "soup" -> R.drawable.ic_cat_tangzhou
        "drink" -> R.drawable.ic_cat_yinliao
        "condiment" -> R.drawable.ic_cat_jiangliao
        "dessert" -> R.drawable.ic_cat_tianpin
        else -> R.drawable.ic_cat_huncai
    }

    /**
     * 热门搜索 chips（vc32 G-02：10 个热词按 [HOT_PER_ROW] = 10 排成 1 行，wrap_content 左对齐铺排，
     * 所有 chip 都在 [landingChips] 里可聚焦；栏头「N 个热词」的 N 与这里渲染的 chip 数一致）。
     */
    private fun buildHotRows(words: List<String>): LinearLayout? {
        if (words.isEmpty()) return null
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        val chips = ArrayList<View>()
        words.chunked(HOT_PER_ROW).forEachIndexed { rowIndex, rowWords ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                setDesignPadding(HOT_ROW_INSET_DP, 0f, HOT_ROW_INSET_DP, 0f)
            }
            rowWords.forEachIndexed { colIndex, word ->
                val chip = hotChipView(word, TAG_HOT) { applyKeyword(word) }
                row.addView(
                    chip,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(HOT_CHIP_HEIGHT_DP)).apply {
                        if (colIndex > 0) marginStart = dp(HOT_CHIP_GAP_DP)
                    },
                )
                chips += chip
                val chipIndex = chips.lastIndex
                focusMetaById[chip.id] = FocusTargetMeta(focusTag = "hot:$chipIndex", itemIndex = chipIndex)
            }
            container.addView(
                row,
                linearParams(
                    height = dp(HOT_CHIP_HEIGHT_DP),
                    top = if (rowIndex > 0) HOT_ROW_GAP_DP else 0f,
                ),
            )
        }
        landingChips = chips
        return container
    }

    private fun hotChipView(text: String, tagValue: String, onClick: () -> Unit): TextView {
        return textView(text, 12f, color(R.color.t_1)).apply {
            id = View.generateViewId()
            gravity = Gravity.CENTER
            maxLines = 1
            setDesignPadding(11f, 0f, 11f, 0f)
            background = FocusVisual.chipStates(
                context = this@SearchActivity,
                radiusDesign = HOT_CHIP_CORNER_DP,
                normalBg = color(R.color.paper_frame),
                normalStroke = color(R.color.rule_main),
                focusedBg = color(R.color.paper_frame),
            )
            isClickable = true
            installFocusScale(TvRadii.FOCUS_SCALE)
            this.tag = tagValue
            setOnClickListener { onClick() }
        }
    }

    private fun buildRecentCard(recipe: Recipe, paletteMap: PlaceholderPaletteMap): View {
        val card = FocusableCardView(this, TvRadii.CARD_DP, TvRadii.FOCUS_SCALE).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            isClickable = true
            setDesignPadding(10f, 8f, 12f, 8f)
            background = TvSurfaces.card(this@SearchActivity, TvRadii.CARD_DP)
            tag = TAG_LANDING
            // vc38（L-02）：整卡唯一焦点节点补充可读描述（菜名 + 约 X 分钟 + OK 动作），无障碍 / 自动化可识别。
            contentDescription = recentCardDescription(recipe.name, DetailContent.facts(recipe).time)
            setOnClickListener { openDetail(recipe) }
        }
        val frame = FrameLayout(this).apply {
            background = Shapes.roundRect(
                color(R.color.paper_frame),
                UiScale.dpf(TvRadii.FRAME_DP),
                color(R.color.rule_main),
                TvRadii.hairlinePx(),
            )
            setDesignPadding(RECENT_FRAME_PAD_DP, RECENT_FRAME_PAD_DP, RECENT_FRAME_PAD_DP, RECENT_FRAME_PAD_DP)
            clipChildren = false
            elevation = UiScale.dpf(2f)
        }
        val cover = RecipeCoverView(this, cornerRadiusDesign = TvRadii.FRAME_IMAGE_DP)
        cover.bind(
            recipe,
            paletteMap,
            full = true,
            targetWidthPx = dp(RECENT_COVER_WIDTH_DP),
            targetHeightPx = dp(RECENT_COVER_HEIGHT_DP),
        )
        frame.addView(cover, FrameLayout.LayoutParams(dp(RECENT_COVER_WIDTH_DP), dp(RECENT_COVER_HEIGHT_DP)))
        card.addView(
            frame,
            LinearLayout.LayoutParams(
                dp(RECENT_COVER_WIDTH_DP + RECENT_FRAME_PAD_DP * 2f),
                dp(RECENT_COVER_HEIGHT_DP + RECENT_FRAME_PAD_DP * 2f),
            ).apply { marginEnd = dp(14f) },
        )
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        right.addView(kickerRow("最近刚看过 · 接着看"))
        right.addView(
            titleWithSeal(recipe.name, RECENT_NAME_SP, RECENT_TITLE_MAX_WIDTH_DP, R.drawable.seal_wei, RECENT_SEAL_DP),
            linearParams(top = 2f),
        )
        factsRow(recipe, 15f, 11f)?.let { right.addView(it, linearParams(top = 4f)) }
        val summary = DetailContent.summary(recipe)
        if (summary.isNotBlank()) {
            right.addView(
                textView(summary, 12f, color(R.color.t_2)).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setLineSpacing(0f, 1.35f)
                },
                linearParams(top = 4f),
            )
        }
        card.addView(right, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        focusMetaById[card.id] = FocusTargetMeta(focusTag = "recent", recipeUid = recipe.uid)
        return card
    }

    private fun buildExactResult(query: String, exact: SearchHit, hits: List<SearchHit>) {
        val paletteMap = palettes ?: return
        resetContentFocusMeta()
        resultsColumn.removeAllViews()
        resultsColumn.gravity = Gravity.TOP
        resultViews = emptyList()
        resultPrimaryView = null
        gridFirstView = null
        val big = bigCard(exact, paletteMap)
        resultPrimaryView = big
        focusMetaById[big.id] = FocusTargetMeta(focusTag = "exact", recipeUid = exact.recipe.uid, itemIndex = 0)
        resultsColumn.addView(big, linearParams(height = dp(BIG_CARD_HEIGHT_DP)))
        // vc32（G-08）：关联列表按查询前 2 字字头重新检索（`红烧鱼` → 红烧鲤鱼 / 鸡翅 / 猪蹄…），
        // 与副标「同一字头『红烧』的其它做法」语义一致；无字头（拼音 / 英文）退回原模糊列表除精确项。
        val rest = SearchQueries.relatedHits(repo, query, exact, hits)
        if (rest.isNotEmpty()) {
            resultsColumn.addView(
                sectionHead("壹", "其他相关", SearchQueries.relatedSubtitle(query), "共 ${rest.size} 道"),
                linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT, top = 8f, bottom = 6f),
            )
            val gridRows = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                tag = TAG_RESULT
            }
            val cards = ArrayList<View>()
            rest.chunked(GRID_COLUMNS).forEachIndexed { rowIdx, chunk ->
                val gridRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    clipChildren = false
                }
                chunk.forEachIndexed { colIdx, hit ->
                    val card = resultRow(hit, paletteMap, query, grid = true)
                    gridRow.addView(
                        card,
                        LinearLayout.LayoutParams(0, dp(RESULT_ROW_HEIGHT_DP), 1f).apply {
                            if (colIdx > 0) marginStart = dp(GRID_GAP_DP)
                        },
                    )
                    cards += card
                    val cardIndex = cards.lastIndex
                    focusMetaById[card.id] = FocusTargetMeta(
                        focusTag = "result:$cardIndex",
                        recipeUid = hit.recipe.uid,
                        itemIndex = cardIndex,
                    )
                }
                for (k in chunk.size until GRID_COLUMNS) {
                    gridRow.addView(
                        View(this),
                        LinearLayout.LayoutParams(0, dp(RESULT_ROW_HEIGHT_DP), 1f).apply {
                            if (k > 0) marginStart = dp(GRID_GAP_DP)
                        },
                    )
                }
                gridRows.addView(
                    gridRow,
                    linearParams(height = dp(RESULT_ROW_HEIGHT_DP), top = if (rowIdx > 0) RESULT_ROW_GAP_DP else 0f),
                )
            }
            resultsColumn.addView(gridRows)
            if (rest.size > GRID_COLUMNS * 2) {
                resultsColumn.addView(
                    textView("还有 ${rest.size - GRID_COLUMNS * 2} 道 · 按下 ↓ 继续浏览", 10.5f, color(R.color.t_3), minSp = 10.5f),
                    linearParams(top = 5f, bottom = 6f),
                )
            }
            resultViews = cards
            gridFirstView = cards.firstOrNull()
            bindGridNav(cards, big)
        } else {
            big.nextFocusDownId = big.id
        }
        big.nextFocusUpId = inputBar.id
    }

    private fun bigCard(hit: SearchHit, paletteMap: PlaceholderPaletteMap): View {
        val recipe = hit.recipe
        val card = FocusableCardView(this, TvRadii.CARD_DP, TvRadii.FOCUS_SCALE).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            isClickable = true
            setDesignPadding(9f, 9f, 12f, 9f)
            background = TvSurfaces.card(this@SearchActivity, TvRadii.CARD_DP)
            tag = TAG_BIG_CARD
            setOnClickListener { openDetail(recipe) }
            setOnKeyListener { _, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        focusInputBar()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        val first = gridFirstView
                        if (first != null) first.requestFocus()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
            }
        }
        val frame = FrameLayout(this).apply {
            background = Shapes.roundRect(
                color(R.color.paper_frame),
                UiScale.dpf(TvRadii.FRAME_DP),
                color(R.color.rule_main),
                TvRadii.hairlinePx(),
            )
            setDesignPadding(BIG_FRAME_PAD_DP, BIG_FRAME_PAD_DP, BIG_FRAME_PAD_DP, BIG_FRAME_PAD_DP)
            clipChildren = false
            elevation = UiScale.dpf(2f)
        }
        val cover = RecipeCoverView(this, cornerRadiusDesign = TvRadii.FRAME_IMAGE_DP)
        cover.bind(
            recipe,
            paletteMap,
            full = true,
            targetWidthPx = dp(BIG_COVER_WIDTH_DP),
            targetHeightPx = dp(BIG_COVER_HEIGHT_DP),
        )
        frame.addView(cover, FrameLayout.LayoutParams(dp(BIG_COVER_WIDTH_DP), dp(BIG_COVER_HEIGHT_DP)))
        card.addView(
            frame,
            LinearLayout.LayoutParams(
                dp(BIG_COVER_WIDTH_DP + BIG_FRAME_PAD_DP * 2f),
                dp(BIG_COVER_HEIGHT_DP + BIG_FRAME_PAD_DP * 2f),
            ).apply { marginEnd = dp(17f) },
        )
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val category = hit.entry.categoryName.ifBlank { recipe.categoryName }
        right.addView(kickerRow(if (category.isBlank()) "精确命中" else "精确命中 · $category"))
        right.addView(
            titleWithSeal(recipe.name, BIG_NAME_SP, BIG_TITLE_MAX_WIDTH_DP, R.drawable.seal_shi, BIG_SEAL_DP),
            linearParams(top = 2f),
        )
        factsRow(recipe, 16f, 11f)?.let { right.addView(it, linearParams(top = 5f)) }
        val summary = DetailContent.summary(recipe)
        if (summary.isNotBlank()) {
            right.addView(
                textView(summary, 12f, color(R.color.t_2)).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setLineSpacing(0f, 1.4f)
                },
                linearParams(top = 5f),
            )
        }
        right.addView(primaryLabel("看做法"), LinearLayout.LayoutParams(dp(66f), dp(28f)).apply { topMargin = dp(7f) })
        card.addView(right, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.onFocusChanged = { focused ->
            if (focused) {
                lastResultView = card
                card.post { ensureResultRowVisible(card) }
            }
        }
        return card
    }

    private fun buildFuzzyResults(query: String, hits: List<SearchHit>) {
        val paletteMap = palettes ?: return
        resetContentFocusMeta()
        resultsColumn.removeAllViews()
        resultsColumn.gravity = Gravity.TOP
        resultViews = emptyList()
        resultPrimaryView = null
        gridFirstView = null
        val rows = ArrayList<View>()
        hits.forEachIndexed { index, hit ->
            val row = resultRow(hit, paletteMap, query, grid = false)
            resultsColumn.addView(
                row,
                linearParams(height = dp(RESULT_ROW_HEIGHT_DP), top = if (index > 0) RESULT_ROW_GAP_DP else 0f),
            )
            rows += row
            focusMetaById[row.id] = FocusTargetMeta(
                focusTag = "result:$index",
                recipeUid = hit.recipe.uid,
                itemIndex = index,
            )
        }
        rows.forEachIndexed { index, row ->
            row.nextFocusUpId = if (index == 0) inputBar.id else rows[index - 1].id
            row.nextFocusDownId = if (index == rows.lastIndex) row.id else rows[index + 1].id
            row.nextFocusLeftId = row.id
            row.nextFocusRightId = row.id
        }
        if (hits.size >= DEFAULT_LIMIT) {
            resultsColumn.addView(
                textView("只显示前 $DEFAULT_LIMIT 道 · 继续输入缩小范围", 10.5f, color(R.color.t_3), minSp = 10.5f),
                linearParams(top = 4f, bottom = 6f),
            )
        }
        resultViews = rows
    }

    /**
     * vc29（QA-VC28-10）：无结果空态不再是左上角两行 + 下方 ~600px 空白 —— 整块垂直居中：
     * 48 设计 dp 印章（`seal_shi`）+ serifSemiBold 标题「没有找到「X」」+ 系统无衬线副文案
     * 「没找到这道菜，换个菜名或首字母再试试」（vc32 G-07：不再用 ZCOOL `Fonts.tagline`，ZCOOL 的「菜」像「蒂」）
     * +「换词建议」6 个可聚焦热词 chips（←→ 选、OK 直接搜）。
     * 无结果时焦点仍落细输入条 / 浮层键盘，收浮层后首项 = 第一个换词 chip。
     */
    private fun buildNoResult(query: String) {
        resetContentFocusMeta()
        resultsColumn.removeAllViews()
        // fillViewport 下 resultsColumn 撑满内容区，垂直居中避免底部大片空白
        resultsColumn.gravity = Gravity.CENTER_VERTICAL
        resultViews = emptyList()
        resultPrimaryView = null
        gridFirstView = null
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
        }
        val seal = ImageView(this).apply {
            setImageResource(R.drawable.seal_shi)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setDesignPadding(NO_RESULT_SEAL_INSET_DP, NO_RESULT_SEAL_INSET_DP, NO_RESULT_SEAL_INSET_DP, NO_RESULT_SEAL_INSET_DP)
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        block.addView(seal, LinearLayout.LayoutParams(dp(NO_RESULT_SEAL_DP), dp(NO_RESULT_SEAL_DP)))
        block.addView(
            textView("没有找到「${query.trim()}」", NO_RESULT_TITLE_SP, color(R.color.t_1), bold = true).apply {
                typeface = Fonts.serifSemiBold(this@SearchActivity)
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.2f)
                setDesignPadding(20f, 0f, 20f, 0f)
                TextMetrics.applySafeTitle(this)
            },
            linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = 8f),
        )
        // vc32（G-07）：副文案改系统无衬线（t_2 #5B4635，13 设计 sp），不再用 ZCOOL `Fonts.tagline`
        // （ZCOOL 小楷「菜」形近「蒂」易误读）；标题宋体 + 印章 + 换词 chips 保留。
        block.addView(
            textView("没找到这道菜，换个菜名或首字母再试试", NO_RESULT_SUB_SP, color(R.color.t_2), minSp = 11f).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.3f)
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = 6f),
        )
        val suggestions = SearchQueries.noResultSuggestions(query, repo.hotKeywords().map { it.keyword }, NO_RESULT_SUGGESTION_COUNT)
        if (suggestions.isNotEmpty()) {
            val hint = textView("换词建议", NO_RESULT_HINT_SP, color(R.color.t_3), minSp = NO_RESULT_HINT_SP).apply {
                gravity = Gravity.CENTER
            }
            noResultHint = hint
            block.addView(
                hint,
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = 18f),
            )
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                clipChildren = false
            }
            val chips = ArrayList<View>()
            suggestions.forEachIndexed { index, word ->
                val chip = hotChipView(word, TAG_SUGGESTION) { applyKeyword(word) }
                row.addView(
                    chip,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(HOT_CHIP_HEIGHT_DP)).apply {
                        if (index > 0) marginStart = dp(HOT_CHIP_GAP_DP)
                    },
                )
                chips += chip
                focusMetaById[chip.id] = FocusTargetMeta(focusTag = "suggestion:$index", itemIndex = index)
            }
            block.addView(
                row,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dp(8f)
                },
            )
            chips.forEachIndexed { index, chip ->
                chip.nextFocusLeftId = if (index > 0) chips[index - 1].id else chip.id
                chip.nextFocusRightId = if (index < chips.lastIndex) chips[index + 1].id else chip.id
                chip.nextFocusUpId = inputBar.id
                chip.nextFocusDownId = chip.id
            }
        }
        resultsColumn.addView(
            block,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        noResultBlock = block
        // vc30（QA-VC28-11）：浮层开着时按键盘浮层高度避让；等测量完成再按实际块高居中
        applyNoResultAvoidance()
        block.post { applyNoResultAvoidance() }
    }

    /**
     * vc30（QA-VC28-11）：无结果空态避让刷新（浮层开 / 关、空态重建时调用）。
     * 先同步套一次状态，再 post 到测量之后按真实块高重算。
     */
    private fun refreshNoResultAvoidance() {
        if (noResultBlock == null) return
        applyNoResultAvoidance()
        noResultBlock?.post { applyNoResultAvoidance() }
    }

    /**
     * vc30（QA-VC28-11）：无结果空态块避让浮层键盘 ——
     * - 关浮层：resultsColumn 垂直居中（vc29 保持），标题可见，topMargin 归 0；
     * - 浮层打开：resultsColumn 顶对齐 + 块顶偏移（[noResultOverlayTopMarginPx]），把整块（印章 / 标题 / 引文 /
     *   「换词建议」标题 / chips）居中在 [内容顶 paddingTop, 浮层上沿 − NO_RESULT_OVERLAY_CLEARANCE_DP] 的可用区里，
     *   浮层上沿之上至少留 12 设计 dp，不再出现半行文字；
     * - 极端长查询导致块高于可用区：隐藏「换词建议」标题并顶对齐（chips 仍完整、可聚焦）。
     */
    private fun applyNoResultAvoidance() {
        val block = noResultBlock ?: return
        val lp = block.layoutParams as? LinearLayout.LayoutParams ?: return
        val hint = noResultHint
        if (!overlayOpen) {
            resultsColumn.gravity = Gravity.CENTER_VERTICAL
            lp.topMargin = 0
            hint?.visibility = View.VISIBLE
            block.layoutParams = lp
            resultsColumn.requestLayout()
            return
        }
        if (!::resultsScroll.isInitialized || resultsScroll.height <= 0) return
        val overlayPx = dp(OVERLAY_HEIGHT_DP)
        val clearancePx = dp(NO_RESULT_OVERLAY_CLEARANCE_DP)
        val available = resultsScroll.height - overlayPx - clearancePx - resultsScroll.paddingTop
        if (hint != null && hint.visibility == View.VISIBLE && block.height > 0 && block.height > available) {
            hint.visibility = View.GONE
            resultsColumn.gravity = Gravity.TOP
            lp.topMargin = 0
            block.layoutParams = lp
            resultsColumn.requestLayout()
            return
        }
        resultsColumn.gravity = Gravity.TOP
        lp.topMargin = noResultOverlayTopMarginPx(
            viewportHeightPx = resultsScroll.height,
            overlayHeightPx = overlayPx,
            clearancePx = clearancePx,
            padTopPx = resultsScroll.paddingTop,
            blockHeightPx = block.height,
        )
        block.layoutParams = lp
        resultsColumn.requestLayout()
    }

    private fun resultRow(hit: SearchHit, paletteMap: PlaceholderPaletteMap, query: String, grid: Boolean): View {
        val cacheKey = "${hit.recipe.uid}|$grid"
        val matchLabel = SearchQueries.matchLabel(hit)
        cachedResultRows[cacheKey]?.let { cached ->
            (cached.row.parent as? ViewGroup)?.removeView(cached.row)
            cached.nameView.text = highlightedName(hit, query)
            cached.tagView?.text = matchLabel
            return cached.row
        }
        val row = FocusableRowView(this, cornerRadiusDesign = TvRadii.ROW_DP, focusedScale = TvRadii.FOCUS_SCALE).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            isClickable = true
            setDesignPadding(RESULT_ROW_PAD_H_DP, RESULT_ROW_PAD_V_DP, RESULT_ROW_PAD_H_DP, RESULT_ROW_PAD_V_DP)
            background = TvSurfaces.card(this@SearchActivity, TvRadii.ROW_DP)
            tag = TAG_RESULT
            setOnClickListener { openDetail(hit.recipe) }
        }
        val cover = RecipeCoverView(this, cornerRadiusDesign = TvRadii.PHOTO_MIN_DP)
        cover.bind(hit.recipe, paletteMap, targetWidthPx = dp(RESULT_COVER_WIDTH_DP), targetHeightPx = dp(RESULT_COVER_HEIGHT_DP))
        row.addView(
            cover,
            LinearLayout.LayoutParams(dp(RESULT_COVER_WIDTH_DP), dp(RESULT_COVER_HEIGHT_DP)).apply {
                marginEnd = dp(if (grid) 8f else 9f)
            },
        )
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val nameLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val name = textView(hit.entry.name, 15f, color(R.color.t_1), bold = true).apply {
            typeface = Fonts.serifSemiBold(this@SearchActivity)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            text = highlightedName(hit, query)
        }
        nameLine.addView(name, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        var matchTagView: TextView? = null
        if (!grid) {
            val tag = textView(matchLabel, 9f, color(R.color.t_2), minSp = 9f).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                setDesignPadding(4f, 0f, 4f, 0f)
                background = Shapes.roundRect(
                    color(R.color.paper_frame),
                    UiScale.dpf(TAG_CORNER_DP),
                    color(R.color.rule_main),
                    TvRadii.hairlinePx(),
                )
            }
            matchTagView = tag
            nameLine.addView(
                tag,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(TAG_HEIGHT_DP)).apply {
                    marginStart = dp(TAG_GAP_DP)
                },
            )
        }
        texts.addView(nameLine, linearParams(height = dp(RESULT_NAME_LINE_HEIGHT_DP)))
        val sub = textView(metaLine(hit), 10f, color(R.color.t_3), minSp = 10f).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        texts.addView(sub, linearParams(height = dp(RESULT_SUB_HEIGHT_DP)))
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (!grid) {
            row.addView(
                textView("›", 14f, color(R.color.t_3), minSp = 12f),
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f),
            )
        }
        row.onFocusChanged = { focused ->
            if (focused) {
                lastResultView = row
                row.post { ensureResultRowVisible(row) }
            }
        }
        cachedResultRows[cacheKey] = CachedResultRow(row, name, matchTagView)
        return row
    }

    private fun bindGridNav(cards: List<View>, big: View) {
        cards.forEachIndexed { index, card ->
            val col = index % GRID_COLUMNS
            val row = index / GRID_COLUMNS
            card.nextFocusLeftId = if (col > 0) cards[index - 1].id else card.id
            card.nextFocusRightId = if (col < GRID_COLUMNS - 1 && index + 1 < cards.size) cards[index + 1].id else card.id
            card.nextFocusUpId = if (row > 0) cards[index - GRID_COLUMNS].id else big.id
            card.nextFocusDownId = if (index + GRID_COLUMNS < cards.size) cards[index + GRID_COLUMNS].id else card.id
        }
        big.nextFocusDownId = cards.firstOrNull()?.id ?: big.id
    }

    private fun wireLandingFocus() {
        landingTiles.forEachIndexed { index, tile ->
            tile.nextFocusLeftId = if (index > 0) landingTiles[index - 1].id else tile.id
            tile.nextFocusRightId = if (index < landingTiles.lastIndex) landingTiles[index + 1].id else tile.id
            tile.nextFocusUpId = inputBar.id
            tile.nextFocusDownId = landingChips.firstOrNull()?.id ?: recentCardView?.id ?: tile.id
        }
        landingChips.forEachIndexed { index, chip ->
            val col = index % HOT_PER_ROW
            val rowStart = (index / HOT_PER_ROW) * HOT_PER_ROW
            val rowEnd = minOf(rowStart + HOT_PER_ROW, landingChips.size) - 1
            chip.nextFocusLeftId = if (col > 0) landingChips[index - 1].id else chip.id
            chip.nextFocusRightId = if (index < rowEnd) landingChips[index + 1].id else chip.id
            chip.nextFocusUpId = if (index >= HOT_PER_ROW) {
                landingChips[index - HOT_PER_ROW].id
            } else {
                landingTiles.firstOrNull()?.id ?: inputBar.id
            }
            chip.nextFocusDownId = if (index + HOT_PER_ROW < landingChips.size) {
                landingChips[index + HOT_PER_ROW].id
            } else {
                recentCardView?.id ?: chip.id
            }
        }
        recentCardView?.let { card ->
            // vc38（M-01）：最近卡是落地态末项，←/→ 原地停住（显式指向自身，避免系统 FocusFinder 把右缘
            // 超出卡片右边的顶栏「设置」齿轮当右候选）；↑ 回热词、↓ 原地、OK 进详情不变。
            card.nextFocusLeftId = card.id
            card.nextFocusRightId = card.id
            card.nextFocusUpId = landingChips.firstOrNull()?.id ?: landingTiles.firstOrNull()?.id ?: inputBar.id
            card.nextFocusDownId = card.id
        }
    }

    private fun kickerRow(label: String): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        row.addView(
            textView("●", 9f, color(R.color.cinnabar), minSp = 9f),
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        row.addView(
            textView(label, 11f, color(R.color.t_2), minSp = 11f).apply { maxLines = 1 },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 4f),
        )
        return row
    }

    /**
     * 大标题 + 食印行：菜名按可用宽 [maxTextWidthDp] 自适应字号（[SearchQueries.titleSpFor]，最长 10 字菜名也不省略），
     * 保留单行 + END 作为极端数据兜底。
     */
    private fun titleWithSeal(name: String, nameSp: Float, maxTextWidthDp: Float, sealRes: Int, sealDp: Float): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }
        val fitSp = SearchQueries.titleSpFor(name, nameSp, maxTextWidthDp)
        row.addView(
            textView(name, fitSp, color(R.color.ink), bold = true).apply {
                typeface = Fonts.serifBold(this@SearchActivity)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                letterSpacing = 0.04f
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        val seal = ImageView(this).apply {
            setImageResource(sealRes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        row.addView(
            seal,
            LinearLayout.LayoutParams(dp(sealDp), dp(sealDp)).apply {
                marginStart = dp(8f)
                topMargin = dp(4f)
            },
        )
        return row
    }

    /** 事实条：约 X 分钟 ｜ 难度 ★★★★ ｜ 570 大卡 · 估算（竖线 1px rule_main；星标朱砂；无事实返回 null）。 */
    private fun factsRow(recipe: Recipe, numberSp: Float, factSp: Float): LinearLayout? {
        val facts = DetailContent.facts(recipe)
        val items = ArrayList<View>()
        facts.time?.let { items += textView(it, factSp, color(R.color.t_2), minSp = factSp) }
        facts.stars?.let { stars ->
            val group = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            group.addView(textView("难度 ", factSp, color(R.color.t_3), minSp = factSp))
            group.addView(textView(stars, factSp, color(R.color.cinnabar), bold = true, minSp = factSp))
            items += group
        }
        facts.calories?.let { kcal ->
            val group = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            group.addView(textView(kcal.toString(), numberSp, color(R.color.t_1), bold = true, minSp = numberSp))
            group.addView(textView(" 大卡 · 估算", factSp, color(R.color.t_3), minSp = factSp))
            items += group
        }
        if (items.isEmpty()) return null
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        items.forEachIndexed { index, item ->
            if (index > 0) {
                row.addView(
                    View(this).apply { setBackgroundColor(color(R.color.rule_main)) },
                    LinearLayout.LayoutParams(TvRadii.hairlinePx(), dp(10f)).apply {
                        leftMargin = dp(8f)
                        rightMargin = dp(8f)
                    },
                )
            }
            row.addView(item, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        return row
    }

    private fun primaryLabel(text: String): TextView = textView(text, 13f, color(R.color.on_primary), bold = true).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        minWidth = 0
        minimumWidth = 0
        setDesignPadding(12f, 0f, 12f, 0f)
        background = Shapes.roundRect(
            color(R.color.btn_primary_bg),
            UiScale.dpf(TvRadii.BTN_DP),
            color(R.color.btn_primary_line),
            TvRadii.hairlinePx(),
        )
        isFocusable = false
        isClickable = false
    }

    private fun ghostLabel(text: String): TextView = textView(text, 13f, color(R.color.t_2)).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        background = TV_GHOST_BG
        isFocusable = false
        isClickable = false
    }

    private val TV_GHOST_BG: android.graphics.drawable.Drawable get() =
        Shapes.roundRect(color(R.color.btn_ghost_bg), UiScale.dpf(TvRadii.BTN_DP), color(R.color.btn_ghost_line), TvRadii.hairlinePx())

    private fun highlightedName(hit: SearchHit, query: String): CharSequence {
        val name = hit.entry.name
        val ranges = SearchQueries.highlightRanges(query, hit)
        if (ranges.isEmpty()) return name
        val text = SpannableString(name)
        ranges.forEach { range ->
            if (range.start < range.end && range.end <= name.length) {
                text.setSpan(
                    ForegroundColorSpan(color(R.color.cinnabar)),
                    range.start,
                    range.end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        return text
    }

    private fun metaLine(hit: SearchHit): CharSequence {
        val category = hit.entry.categoryName.ifBlank { hit.recipe.categoryName }
        val base = RecipeFilters.cardSubtitle(hit.recipe)
        val line = if (category.isBlank()) base else "$category · $base"
        val starIndex = line.indexOf("难度 ")
        if (starIndex < 0) return line
        val text = SpannableString(line)
        text.setSpan(
            ForegroundColorSpan(color(R.color.cinnabar)),
            starIndex + "难度 ".length,
            line.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return text
    }

    private fun applyKeyword(keyword: String) {
        input.set(keyword)
        if (overlayOpen) closeOverlay(focusContent = false)
        refreshResults()
        root.post {
            firstFocusableIn(resultsColumn)?.requestFocus() ?: focusInputBar()
        }
    }

    private fun openDetail(recipe: Recipe) {
        startActivity(DetailActivity.intent(this, recipe.id))
    }

    // ---------------------------------------------------------------- 焦点 / 提示条 / BACK / 裁剪

    private fun zoneOf(view: View?): SearchFocusZone {
        if (view == null) return SearchFocusZone.OTHER
        val inOverlay = overlayOpen && isInside(view, overlayHost)
        val inNav = topNav?.let { bar -> isInside(view, bar) } ?: false
        val inInput = isInside(view, inputBar)
        val inContent = isInside(view, resultsScroll)
        return SearchBackPolicy.zoneFor(
            hasFocus = true,
            inOverlay = inOverlay,
            inInput = inInput,
            inNav = inNav,
            inContent = inContent,
        )
    }

    private fun isInside(view: View, container: View?): Boolean {
        var current: View? = view
        while (current != null) {
            if (current === container) return true
            current = current.parent as? View
        }
        return false
    }

    private fun updateInputCursor(focused: View? = currentFocus) {
        // vc32（G-15d ①）：光标只在聚焦输入条 / 浮层打字时显示。
        val cursor = inputCursorVisible(overlayOpen, focused != null && isInside(focused, inputBar))
        if (cursor != inputCursorVisible) {
            inputCursorVisible = cursor
            updateInputBarDisplay()
        }
    }

    /**
     * 聚焦项（大图卡 / 行卡 / 网格卡）按真实可视区校正滚动：统一留 FOCUS_SCROLL_MARGIN_DP = 4 设计 dp；
     * 行坐标按 resultsColumn 坐标系累加（网格卡嵌在行容器里也能算对）。
     */
    private fun ensureResultRowVisible(row: View) {
        if (!::resultsScroll.isInitialized || resultsScroll.height <= 0) return
        if (!::resultsColumn.isInitialized) return
        var offset = 0
        var current: View? = row
        while (current != null && current !== resultsColumn) {
            offset += current.top
            current = current.parent as? View
        }
        val margin = dp(FOCUS_SCROLL_MARGIN_DP)
        val scrollY = resultsScroll.scrollY
        val padTop = resultsScroll.paddingTop
        val visualTop = padTop + offset - scrollY
        val visualBottom = padTop + offset + row.height - scrollY
        val targetY = when {
            visualTop < margin -> scrollY - (margin - visualTop)
            visualBottom > resultsScroll.height - margin -> scrollY + (visualBottom - (resultsScroll.height - margin))
            else -> return
        }
        val contentHeight = padTop + resultsColumn.height + resultsScroll.paddingBottom
        val maxScroll = maxOf(0, contentHeight - resultsScroll.height)
        resultsScroll.scrollTo(0, targetY.coerceIn(0, maxScroll))
    }

    private fun firstFocusableIn(group: ViewGroup): View? {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child.visibility != View.VISIBLE) continue
            if (child.isFocusable) return child
            if (child is ViewGroup) {
                firstFocusableIn(child)?.let { return it }
            }
        }
        return null
    }

    private fun resetContentFocusMeta() {
        focusMetaById.clear()
        if (::inputBar.isInitialized) {
            focusMetaById[inputBar.id] = FocusTargetMeta(focusTag = "input")
        }
    }

    private fun onGlobalFocusChanged(newFocus: View?) {
        if (!loaded || restoringFocus || overlayOpen || newFocus == null) return
        if (focusMetaById.containsKey(newFocus.id)) {
            scheduleFocusMemorySave()
        }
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
        if (!loaded) return
        val focused = currentFocus
        val meta = focused?.let { focusMetaById[it.id] }
        val query = input.value.takeIf { it.isNotBlank() }
        if (meta == null && query == null) return
        val scrollY = if (::resultsScroll.isInitialized) resultsScroll.scrollY else null
        val memory = FocusMemory(
            focusTag = meta?.focusTag,
            recipeUid = meta?.recipeUid,
            itemIndex = meta?.itemIndex,
            scrollY = scrollY,
            context = if (query != null) FocusMemoryContext(query = query) else null,
        )
        if (memory.hasContent) {
            store.saveFocusMemory(FocusScreens.SEARCH, memory)
        }
    }

    private fun restoreFocusFromMemory(saved: FocusMemory) {
        val targetScrollY = saved.scrollY ?: 0
        if (::resultsScroll.isInitialized) {
            resultsScroll.scrollTo(0, targetScrollY)
        }
        val uid = saved.recipeUid?.takeIf { it.isNotBlank() }
        val tag = saved.focusTag?.takeIf { it.isNotBlank() }
        val targetId = when {
            uid != null -> focusMetaById.entries.firstOrNull { it.value.recipeUid == uid }?.key
            else -> null
        } ?: when {
            tag != null -> focusMetaById.entries.firstOrNull { it.value.focusTag == tag }?.key
            else -> null
        }
        val targetView = targetId?.let { root.findViewById<View>(it) }
            ?: saved.itemIndex?.let { idx -> resultViews.getOrNull(idx) }
            ?: firstResultFocusTarget()
        if (targetView != null && targetView.requestFocus()) {
            return
        }
        applyInitialFocus(SearchInitialFocus.NAV_TAB)
    }

    private data class FocusTargetMeta(
        val focusTag: String,
        val recipeUid: String? = null,
        val itemIndex: Int? = null,
    )

    private data class CachedResultRow(
        val row: View,
        val nameView: TextView,
        val tagView: TextView?,
    )

    companion object {
        private const val DEFAULT_LIMIT = 60
        private const val FOCUS_SAVE_DEBOUNCE_MS = 250L
        private const val PLACEHOLDER_INPUT = "按 OK 输入菜名或拼音首字母"
        private const val EXTRA_QUERY = "query"
        private const val TAG_PREFIX = "search_"

        /** 焦点项区域标记（提示条按焦点状态切换文案用；前缀 search_）。 */
        private const val TAG_LANDING = "search_landing"
        private const val TAG_HOT = "search_hot"
        private const val TAG_RESULT = "search_result"
        private const val TAG_BIG_CARD = "search_big_card"
        private const val TAG_SUGGESTION = "search_suggestion"
        private const val TAG_CANDIDATE = "search_candidate"
        private const val TAG_KEYBOARD = "search_keyboard"

        /** 细输入条与顶栏间距（设计 dp）：6.5（效果图 13px）。 */
        const val TOP_BAR_TOP_GAP_DP = 6.5f

        /** 细输入条高度（设计 dp）：30。 */
        const val INPUT_BAR_HEIGHT_DP = 30f

        /** 输入条与内容区间距（设计 dp）：8。 */
        const val CONTENT_TOP_GAP_DP = 8f

        /** 结果区底部内边距（设计 dp）= 31：仅作滚动余量，不进裁剪盒。 */
        const val RESULT_BOTTOM_GAP_DP = 31f

        /** vc32（G-15d ③）：结果区底部纸底渐隐高度（设计 dp）= 10（同详情页底部 fade）。 */
        const val RESULT_BOTTOM_FADE_DP = 10f

        /** 结果区顶部 padding（设计 dp）= 2：呼吸留白。 */
        const val RESULT_TOP_PAD_DP = 0f

        /** 聚焦项向上下边缘留的滚动余量（设计 dp）= 4。 */
        const val FOCUS_SCROLL_MARGIN_DP = 4f

        /** 结果行高（设计 dp）= 56（A 效果图）。 */
        const val RESULT_ROW_HEIGHT_DP = 56f

        /** 结果行左右内边距（设计 dp）= 12（焦点环内探 5dp 后仍留 7dp）。 */
        const val RESULT_ROW_PAD_H_DP = 12f

        /** 结果行上下内边距（设计 dp）= 6。 */
        const val RESULT_ROW_PAD_V_DP = 6f

        /** 结果行内菜名行 / 副信息高度（设计 dp）= 18 / 14（+ 12 padding = 44 ≤ 行高 56）。 */
        const val RESULT_NAME_LINE_HEIGHT_DP = 18f
        const val RESULT_SUB_HEIGHT_DP = 14f

        /** 输入框聚焦缩放 = 1（不放大，只保留 ring 3px）。 */
        const val INPUT_FOCUS_SCALE = 1f

        /** 结果行 / 大图卡 / 磁贴间距（设计 dp）= 5。 */
        const val RESULT_ROW_GAP_DP = 5f

        /** 缩略图 70×40 设计 dp（A 效果图行卡）。 */
        const val RESULT_COVER_WIDTH_DP = 70f
        const val RESULT_COVER_HEIGHT_DP = 40f

        /** 细输入条圆角（设计 dp）= 2。 */
        const val INPUT_CORNER_DP = 2f

        /** 行卡命中标签：高 14 / 圆角 1.5 / 间距 5（设计 dp）。 */
        const val TAG_HEIGHT_DP = 14f
        const val TAG_CORNER_DP = 1.5f
        const val TAG_GAP_DP = 5f

        /**
         * 热门搜索（vc32 G-02）：单行 10 个热词 chip（880 宽可容纳 10 词，栏头「10 个热词」= 实际 chip 数，
         * 全部可聚焦；不再 6×2 两行挤占首屏大图卡空间）。
         */
        const val HOT_PER_ROW = 10
        const val HOT_ROWS = 1
        const val HOT_KEYWORD_COUNT = HOT_PER_ROW * HOT_ROWS
        const val HOT_TITLE_HEIGHT_DP = 20f
        const val HOT_CHIP_HEIGHT_DP = 27f
        const val HOT_CHIP_GAP_DP = 8f
        const val HOT_ROW_GAP_DP = 6f
        const val HOT_CHIP_CORNER_DP = 3f
        const val HOT_ROW_INSET_DP = 0f

        /** 落地态区块间垂直间距（设计 dp，vc32 G-02 收紧凑以让首屏完整容纳「叁 最近在看」大图卡）。 */
        const val LANDING_BLOCK_TOP_GAP_DP = 1f
        const val LANDING_BLOCK_BOTTOM_GAP_DP = 1f
        const val LANDING_SECTION_HEAD_TOP_DP = 0f

        /** 浮层键盘字号（设计 sp）：字母 15 / 功能键 12。 */
        const val KEY_TEXT_SP = 15f
        const val FUNCTION_KEY_TEXT_SP = 12f

        /** 浮层键盘几何（设计 dp，vc28 A mockup）：键 60×32、间距 5、行距 4、功能行高 28。 */
        const val OVERLAY_KEY_WIDTH_DP = 60f
        const val OVERLAY_KEY_HEIGHT_DP = 32f
        const val OVERLAY_KEY_GAP_DP = 5f
        const val OVERLAY_ROW_GAP_DP = 4f
        const val OVERLAY_FN_HEIGHT_DP = 28f
        const val OVERLAY_SPACE_WIDTH_DP = 300f
        const val OVERLAY_DELETE_WIDTH_DP = 120f
        const val OVERLAY_CLEAR_WIDTH_DP = 95f
        const val OVERLAY_COLLAPSE_WIDTH_DP = 95f

        /** 浮层总高（设计 dp）= 178（≈33% 屏）。 */
        const val OVERLAY_HEIGHT_DP = 178f

        /** 候选行：高 27 / 间距 8 / 圆角 3 / 最多 5 条（设计 dp）。 */
        const val CANDIDATE_HEIGHT_DP = 27f
        const val CANDIDATE_GAP_DP = 8f
        const val CANDIDATE_CORNER_DP = 3f
        const val CANDIDATE_MAX = 5

        /**
         * 落地分类磁贴（vc32 G-02：回到设计 ~72 的合适值 78，容纳 padding 2/2 + 图标 28 + 名称顶距 1 +
         * 两行名称 30（12sp 两行完整不裁）+ 名称/件数间距 2（vc31 保留）+ 件数 13 = 78）：
         * 名称最多 2 行折行（「酱料和其它材料」→ 两行完整，无省略号）；件数行固定 13 设计 dp 不被裁；
         * 10 枚磁贴名称块与件数块之间统一留 [TILE_COUNT_TOP_DP] ≥ 2 设计 dp（4px），不再 0 间距贴边。
         */
        const val TILE_HEIGHT_DP = 78f
        const val TILE_GAP_DP = 8f
        const val TILE_ICON_DP = 28f
        const val TILE_NAME_HEIGHT_DP = 30f
        const val TILE_NAME_TOP_DP = 1f
        const val TILE_NAME_LINE_SPACING = 0.92f
        const val TILE_COUNT_TOP_DP = 2f
        const val TILE_COUNT_HEIGHT_DP = 13f
        const val TILE_PAD_H_DP = 2f
        const val TILE_PAD_TOP_DP = 2f
        const val TILE_PAD_BOTTOM_DP = 2f
        const val TILE_NAME_SP = 12f
        const val TILE_COUNT_SP = 10f

        /** 精确命中大图卡：高 214 / 封面 316×178 / 相框内衬 5 / 菜名 50（长名自适应）/ 食印 25；标题可用宽 483。 */
        const val BIG_CARD_HEIGHT_DP = 214f
        const val BIG_COVER_WIDTH_DP = 316f
        const val BIG_COVER_HEIGHT_DP = 178f
        const val BIG_FRAME_PAD_DP = 5f
        const val BIG_NAME_SP = 50f
        const val BIG_SEAL_DP = 25f
        const val BIG_TITLE_MAX_WIDTH_DP = 483f

        /** 最近在看大卡（UI-006 去按钮整卡可点）：高 184 / 封面 280×157.5 / 相框内衬 5 / 菜名 48（长名自适应）/ 印 23；标题可用宽 523。 */
        const val RECENT_CARD_HEIGHT_DP = 184f
        const val RECENT_COVER_WIDTH_DP = 280f
        const val RECENT_COVER_HEIGHT_DP = 157.5f
        const val RECENT_FRAME_PAD_DP = 5f
        const val RECENT_NAME_SP = 48f
        const val RECENT_SEAL_DP = 23f
        const val RECENT_TITLE_MAX_WIDTH_DP = 523f

        /** 「其他相关」3 列网格：列间距 8 设计 dp。 */
        const val GRID_COLUMNS = 3
        const val GRID_GAP_DP = 8f

        /** 无结果空态（QA-VC28-10 / vc32 G-07）：印章 48 / 标题 serifSemiBold 18 / 系统无衬线副文案 13 / 「换词建议」11；换词建议最多 6 条。 */
        const val NO_RESULT_SUGGESTION_COUNT = 6
        const val NO_RESULT_SEAL_DP = 48f
        const val NO_RESULT_SEAL_INSET_DP = 2f
        const val NO_RESULT_TITLE_SP = 18f
        const val NO_RESULT_SUB_SP = 13f
        const val NO_RESULT_HINT_SP = 11f

        /** vc30（QA-VC28-11）：浮层打开时无结果空态整块底边距浮层上沿的最小余量（设计 dp）= 12。 */
        const val NO_RESULT_OVERLAY_CLEARANCE_DP = 12f

        /** 搜索页入口（0.2.8 深链 `howtocooktv://search?q=...` 用）：[query] 非空则预填并直接搜索。 */
        fun intent(context: Context, query: String? = null): Intent =
            Intent(context, SearchActivity::class.java).apply {
                if (!query.isNullOrBlank()) putExtra(EXTRA_QUERY, query.trim())
            }
    }
}

/**
 * vc30（QA-VC28-12）：落地磁贴名称折行 —— 单行放得下（≤ [TILE_NAME_SINGLE_LINE_MAX_CHARS] 字 × 12sp = 72 设计 dp
 * ≤ 磁贴内宽 76.8dp）原样返回；超长名走 [TILE_LABEL_BREAKS] 手动断点（「酱料和其它材料」→「酱料和 / 其它材料」，
 * 3+4 均衡两行，语义在「和」后断开），其余超长名按均分兜底；避免自动折成 6+1 视觉参差；
 * 磁贴宽高 / 行高 / 件数对齐不变。
 */
const val TILE_NAME_SINGLE_LINE_MAX_CHARS = 6

/** 落地磁贴长名手动断点（名称 → 两行文案，`\n` 前为第一行）：语义最佳观感，不改分类数据本身。 */
private val TILE_LABEL_BREAKS = mapOf("酱料和其它材料" to "酱料和\n其它材料")

fun searchTileLabel(name: String): String {
    TILE_LABEL_BREAKS[name]?.let { return it }
    if (name.length <= TILE_NAME_SINGLE_LINE_MAX_CHARS) return name
    val breakAt = (name.length + 1) / 2
    return name.substring(0, breakAt) + "\n" + name.substring(breakAt)
}

/**
 * vc38（L-02）：搜索落地「最近在看」整卡的无障碍 / 自动化朗读标签：
 * 「最近在看，{菜名}，{约 X 分钟}，按 OK 打开」——时长缺失时省略该段（不写「时长未知」）。
 */
fun recentCardDescription(name: String, timeText: String?): String =
    listOfNotNull(
        "最近在看",
        name.trim().takeIf { it.isNotEmpty() },
        timeText?.trim()?.takeIf { it.isNotEmpty() },
        "按 OK 打开",
    ).joinToString("，")

/**
 * vc30（QA-VC28-11）：浮层打开时无结果空态整块的顶偏移（px）—— 居中在
 * [内容顶 paddingTop, 浮层上沿 − clearancePx] 的可用区里；块高于可用区 / 未测量时回 0（顶对齐）。
 */
fun noResultOverlayTopMarginPx(
    viewportHeightPx: Int,
    overlayHeightPx: Int,
    clearancePx: Int,
    padTopPx: Int,
    blockHeightPx: Int,
): Int {
    val available = viewportHeightPx - overlayHeightPx - clearancePx - padTopPx
    if (available <= 0 || blockHeightPx <= 0 || blockHeightPx > available) return 0
    return (available - blockHeightPx) / 2
}

/**
 * vc32（G-02）落地态结果区可用视口高度（设计 dp）：
 * 540 − 顶栏 52 − 输入条顶距 6.5 − 输入条 30 − 内容顶距 8 − 内容底边距 38（提示条 28 + 安全余量 10）= 405.5。
 * 首屏未滚动时落地内容底必须 ≤ 该高度，大图卡（含摘要 2 行 + 看做法 / 收藏）才完整在提示条之上。
 */
fun searchLandingViewportHeightDp(
    screenHeightDp: Float = UiScale.DESIGN_HEIGHT_DP,
    navHeightDp: Float = TopNavBar.CONTENT_TOP_DP,
    inputBarTopGapDp: Float = SearchActivity.TOP_BAR_TOP_GAP_DP,
    inputBarHeightDp: Float = SearchActivity.INPUT_BAR_HEIGHT_DP,
    contentTopGapDp: Float = SearchActivity.CONTENT_TOP_GAP_DP,
    bottomMarginDp: Float = TvActivity.CONTENT_BOTTOM_MARGIN_DP,
): Float = screenHeightDp - navHeightDp - inputBarTopGapDp - inputBarHeightDp - contentTopGapDp - bottomMarginDp

/**
 * vc32（G-02）落地态首屏内容底（设计 dp，不含结果区底部滚动余量 paddingBottom）：
 * 顶 padding 2 + 壹 栏头 22 + 磁贴块（5 + 78 + 5）+ 贰 栏头（2 + 22）+ 热词单行（5 + 27 + 5）+
 * 叁 栏头（2 + 22）+ 最近大卡（5 + 198）= 400 ≤ 可用视口 405.5（留 5.5 设计 dp 余量）。
 * 与 [SearchActivity.buildLanding] 的常量同源，供单测断言首屏不把大图卡 / 按钮挤出屏。
 */
fun searchLandingFirstScreenHeightDp(
    resultTopPadDp: Float = SearchActivity.RESULT_TOP_PAD_DP,
    sectionHeadHeightDp: Float = HomeContent.SECTION_HEAD_HEIGHT_DP,
    sectionHeadTopDp: Float = SearchActivity.LANDING_SECTION_HEAD_TOP_DP,
    blockTopGapDp: Float = SearchActivity.LANDING_BLOCK_TOP_GAP_DP,
    blockBottomGapDp: Float = SearchActivity.LANDING_BLOCK_BOTTOM_GAP_DP,
    tileHeightDp: Float = SearchActivity.TILE_HEIGHT_DP,
    hotRowHeightDp: Float = SearchActivity.HOT_CHIP_HEIGHT_DP,
    recentCardHeightDp: Float = SearchActivity.RECENT_CARD_HEIGHT_DP,
): Float = resultTopPadDp + sectionHeadHeightDp + blockTopGapDp + tileHeightDp + blockBottomGapDp +
    sectionHeadTopDp + sectionHeadHeightDp + blockTopGapDp + hotRowHeightDp + blockBottomGapDp +
    sectionHeadTopDp + sectionHeadHeightDp + blockTopGapDp + recentCardHeightDp

/** vc32（G-15d ①）：输入条朱砂光标（▏）只在浮层打字 / 聚焦输入条时显示。 */
fun inputCursorVisible(overlayOpen: Boolean, inputFocused: Boolean): Boolean = overlayOpen || inputFocused

/**
 * 结果区外层裁剪容器（FrameLayout，padding 0）：ScrollView 在 `clipToPadding = false` 时自身 clipChildren 不再可靠裁剪，
 * 这里在 [dispatchDraw] 里显式 `canvas.clipRect(0, 0, width, height)`，保证滚动内容严格限制在结果区 bounds 内
 * （顶 = 细输入条下、底 = 内容区底）。
 */
private class ResultClipLayout(context: Context) : FrameLayout(context) {

    init {
        clipChildren = true
        clipToPadding = true
    }

    override fun dispatchDraw(canvas: Canvas) {
        val save = canvas.save()
        canvas.clipRect(0, 0, width, height)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
    }
}
