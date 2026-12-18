package com.yexingyu.howtocook.tv

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.MenuPack
import com.yexingyu.howtocook.tv.data.PackCheckOutcome
import com.yexingyu.howtocook.tv.data.PackInstallOutcome
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RemotePackManifest
import com.yexingyu.howtocook.tv.data.RecentEntry
import com.yexingyu.howtocook.tv.logic.DeepLinkRoute
import com.yexingyu.howtocook.tv.logic.DeepLinks
import com.yexingyu.howtocook.tv.logic.PanelProtocol
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepHighlighter
import com.yexingyu.howtocook.tv.logic.TableCombo
import com.yexingyu.howtocook.tv.logic.TableComboPicker
import com.yexingyu.howtocook.tv.logic.TableDish
import com.yexingyu.howtocook.tv.logic.TipOfDay
import com.yexingyu.howtocook.tv.logic.TonightPicker
import com.yexingyu.howtocook.tv.ui.FocusableCardView
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.HomeScene
import com.yexingyu.howtocook.tv.ui.HomeTableDialog
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.TvProgressBar
import com.yexingyu.howtocook.tv.ui.TipFormatter
import com.yexingyu.howtocook.tv.ui.TvSurfaces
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
 * 首页（0.4.0 · 01-home）：左栏唯一全局导航 + 顶栏（品牌 + 本机时间问候 + 搜索入口 + 离线状态）+
 * 第一行 Hero「今晚吃什么」/ 右「一桌菜 · 今晚搭配」（有今晚菜单时切「今晚菜单 · 我选的菜」）+
 * 第二行「继续做饭」（最近 3 条进度，无进度整行隐藏）/ 右「今日小技巧」+
 * 第三行「按场景找」6 张场景卡（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥 / 一桌菜）。
 *
 * 状态边界：一桌菜 / 今晚菜单 / 今日小技巧 的文案与选择走 [HomeContent]（纯函数）与 [TableComboPicker] /
 * [TipOfDay] / [UserStore]，本 Activity 只做布局、焦点与渲染。
 */
class MainActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var clockText: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroMeta: TextView
    private lateinit var heroSummary: TextView
    private lateinit var heroCover: RecipeCoverView
    private lateinit var heroStartBtn: TextView
    private lateinit var heroShuffleBtn: TextView
    private lateinit var homeContent: LinearLayout
    private lateinit var tableHost: LinearLayout
    private lateinit var row2Host: LinearLayout
    private lateinit var scenesRow: LinearLayout

    private val railIds = HashMap<String, Int>()
    private val railViews = HashMap<String, LinearLayout>()
    /** 顶栏搜索入口（顶栏唯一可聚焦项；Hero 的 nextFocusUp 与更新提示条的 nextFocusUp 都指向它）。 */
    private var topSearchChip: TextView? = null

    // 焦点链用到的内部视图（每次渲染后由 wireFocus() 重新接线）
    private var tableActionView: TextView? = null
    private val tableItemViews = ArrayList<View>()
    private val continueViews = ArrayList<View>()
    private var tipCardView: View? = null
    private val sceneViews = ArrayList<View>()

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private var currentHero: Recipe? = null
    private var savedHeroId: String? = null
    private var shuffleOnLaunch = false
    /** 自动搭配（「一桌菜」）当前结果；今晚菜单非空时首页显示今晚菜单，但仍保留它。 */
    private var autoCombo: TableCombo = TableCombo.EMPTY
    /** 最近聚焦的控件 tag（返回首页 / 重建后恢复焦点）。 */
    private var lastFocusTag: String? = null
    /** Hero 元信息行自适应字号的缓存（同一文本 + 同一宽度只算一次，避免 layout ↔ 设字号死循环）。 */
    private var heroMetaFitWidth = -1
    private var heroMetaFitText = ""
    private val picker: TonightPicker by lazy { TonightPicker(repo) }
    private val app: HowToCookApplication get() = application as HowToCookApplication
    /** 首页顶部非模态「发现新菜单数据包」提示条容器（在 Hero 上方，不阻塞首页）。 */
    private var bannerHost: LinearLayout? = null
    private var bannerUpdating = false
    private var bannerError: String? = null
    /** 本次页面加载时使用的数据包标识（packId:v版本）；回到首页发现数据包已切换则重建页面。 */
    private var loadedPackKey: String? = null
    /** 首页纵向滚动容器（「换一道」后滚回顶部用）。 */
    private var homeScroll: ScrollView? = null
    /** 尚未处理的深链 / 面板 actionId（数据加载完成后再落地；onNewIntent 时若未加载完也先存这里）。 */
    private var pendingRoute: DeepLinkRoute? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        savedHeroId = savedInstanceState?.getString(KEY_HERO_ID)
        shuffleOnLaunch = intent?.getBooleanExtra(EXTRA_SHUFFLE, false) == true
        pendingRoute = resolveIncomingRoute(intent)
        loadData()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_SHUFFLE, false)) {
            intent.removeExtra(EXTRA_SHUFFLE)
            if (loaded) {
                picker.next(currentHero?.id)?.let { bindHero(it) }
                scrollHeroToTop()
                heroShuffleBtn.requestFocus()
            } else {
                shuffleOnLaunch = true
            }
            return
        }
        // 面板卡片点击（ACTION_ID extra）或 howtocooktv:// 深链（热启动）
        val route = resolveIncomingRoute(intent)
        if (route != null) {
            if (loaded) applyRoute(route) else pendingRoute = route
        }
    }

    override fun onResume() {
        super.onResume()
        if (!loaded) return
        val currentKey = packKey(app.activePack)
        if (loadedPackKey != null && currentKey != loadedPackKey) {
            // 设置页里更新 / 回滚过数据包：整页重建，用新包的数据渲染
            recreate()
            return
        }
        refreshClock()
        renderTable()
        renderRow2()
        wireFocus()
        refreshUpdateBanner()
        root.post { if (currentFocus == null) restoreFocusAfterResume() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        currentHero?.let { outState.putString(KEY_HERO_ID, it.id) }
    }

    private fun loadData() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { catalog ->
                    palettes = catalog.palettes
                    loaded = true
                    loadedPackKey = packKey(app.activePack)
                    buildContent()
                    val hero = savedHeroId?.let { repo.recipeById(it) }
                        ?: currentHero
                        ?: (if (shuffleOnLaunch) picker.next(null) else picker.pickForDate(todayKey()))
                    shuffleOnLaunch = false
                    if (hero != null) bindHero(hero) else bindEmptyHero()
                    refreshClock()
                    renderTable()
                    renderRow2()
                    wireFocus()
                    heroStartBtn.post { if (!heroStartBtn.isFocused) heroStartBtn.requestFocus() }
                    // 后台检查菜单数据包更新：不阻塞首页显示与操作，失败静默，24h 节流
                    launchUpdateCheck()
                    // 冷启动深链 / 面板 actionId：首页数据就绪后再落地（Back 回首页）
                    consumePendingRoute()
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

    private fun todayKey(): Int = DeepLinks.dateKey(System.currentTimeMillis())

    // ---------------------------------------------------------------- 深链 / GHCP 面板 actionId（0.2.8）

    /**
     * 从启动 / 新 Intent 里取路由：
     * - 面板点击 → 宿主发显式 ACTION_VIEW + 字符串 extra `com.gentv.tv.home.ACTION_ID`（= howtocooktv://...）；
     * - 外部深链 → `howtocooktv://...` 的 data URI；
     * 两者都没有（普通图标启动）返回 null。
     */
    private fun resolveIncomingRoute(intent: Intent?): DeepLinkRoute? {
        if (intent == null) return null
        val actionId = runCatching { intent.getStringExtra(PanelProtocol.EXTRA_ACTION_ID) }.getOrNull()
        val raw = when {
            !actionId.isNullOrBlank() -> actionId
            intent.data != null -> intent.dataString
            else -> null
        }
        if (raw.isNullOrBlank()) return null
        return DeepLinks.parse(raw)
    }

    private fun consumePendingRoute() {
        val route = pendingRoute ?: return
        pendingRoute = null
        applyRoute(route)
    }

    /** 深链落点（IA §1.3 + 任务 S 路由表）；未知路由 / 坏参数 → 留在首页不崩溃。 */
    private fun applyRoute(route: DeepLinkRoute) {
        when (route) {
            DeepLinkRoute.Home, DeepLinkRoute.Unknown -> Unit
            DeepLinkRoute.Daily -> {
                // 今日推荐：与首页 Hero 同 yyyyMMdd 种子，聚焦 Hero 并进入该菜详情（Back 回首页）
                val daily = picker.pickForDate(todayKey()) ?: return
                bindHero(daily)
                scrollHeroToTop()
                startActivity(DetailActivity.intent(this, daily.id))
            }
            DeepLinkRoute.Tonight -> {
                // 今晚吃什么：换一道并聚焦 Hero（Back 回首页）
                val next = picker.next(currentHero?.id) ?: picker.pickForDate(todayKey()) ?: return
                bindHero(next)
                scrollHeroToTop()
                toast("今晚吃什么：${next.name}")
                heroStartBtn.post { heroStartBtn.requestFocus() }
            }
            DeepLinkRoute.Continue -> {
                // 继续做饭：有进度 → 恢复做饭模式当前步；无 → 首页兜底（提示）
                val entry = store.inProgressRecents().firstOrNull()
                val recipe = entry?.let { repo.recipeByUid(it.uid) }
                if (recipe != null) {
                    startActivity(CookActivity.intent(this, recipe.id, resume = true))
                } else {
                    toast("还没有在做的菜 · 先在首页挑一道")
                }
            }
            is DeepLinkRoute.Category -> {
                // 非法 / 缺失分类 key → 分类页「全部」（IA §1.3）
                val key = route.key?.takeIf { k -> repo.categories().any { it.key == k } }
                startActivity(CatalogActivity.intent(this, key))
            }
            DeepLinkRoute.Catalog -> {
                // 面板快捷卡「全部菜谱」：分类页「全部」视图
                startActivity(CatalogActivity.intent(this, null))
            }
            is DeepLinkRoute.Recipe -> {
                val recipe = repo.recipeById(route.id)
                if (recipe != null) startActivity(DetailActivity.intent(this, recipe.id))
            }
            is DeepLinkRoute.Cook -> {
                val recipe = repo.recipeById(route.id)
                if (recipe != null) startActivity(CookActivity.intent(this, recipe.id))
            }
            is DeepLinkRoute.Search -> {
                // 搜索页（可带 ?q= 预填）；mode=favorites/recent 作别名。
                // 旧 howtocooktv://search?mode=ingredient 仅解析层兼容（落搜索页），面板与应用内不再暴露原料推荐入口。
                when (route.mode) {
                    "favorites" -> startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
                    "recent" -> startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
                    else -> startActivity(SearchActivity.intent(this, query = route.query))
                }
            }
            DeepLinkRoute.Favorites -> startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
            DeepLinkRoute.Recent -> startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
            DeepLinkRoute.Settings -> startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    // ---------------------------------------------------------------- UI 骨架

    private fun buildContent() {
        root.removeAllViews()
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }
        root.addView(body, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        // 左栏宽 84 设计 dp（内缩 36 + 图标项区 48）：可聚焦导航项左缘 ≈ 82px（≥72px 安全线）
        body.addView(buildRail(), LinearLayout.LayoutParams(dp(RAIL_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT))

        // 主区：顶部栏固定在上方（不透明 bg），滚动容器只占顶部栏下方区域；顶部栏最后加入，压住越界内容
        val main = FrameLayout(this).apply {
            setDesignPadding(24f, 0f, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = true
            clipToPadding = false
        }
        body.addView(main, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        val topBarHeight = dp(TOPBAR_HEIGHT_DP)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = true
            clipToPadding = true
            isFocusable = false
            isFocusableInTouchMode = false
        }
        homeScroll = scroll
        homeContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        // 数据包更新提示条（非模态）：只有发现新版且用户未「稍后」时才显示，位于第一行上方
        bannerHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            visibility = View.GONE
        }
        homeContent.addView(bannerHost, linearParams())
        homeContent.addView(buildRow1(), linearParams(top = 4f))
        row2Host = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        homeContent.addView(row2Host, linearParams(top = ROW_GAP_DP))
        homeContent.addView(buildRow3(), linearParams(top = ROW_GAP_DP))
        homeContent.addView(View(this), linearParams(height = dp(6f)))
        scroll.addView(homeContent)
        main.addView(
            scroll,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                topMargin = topBarHeight
            },
        )
        // 顶栏：高度 = 顶部安全留白 27dp + 自身 28dp；不透明 bg 实体盖在滚动内容之上
        val topBar = buildTopBar().apply {
            setPadding(0, dp(TOPBAR_PADDING_TOP_DP), 0, 0)
        }
        main.addView(
            topBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                topBarHeight,
                Gravity.TOP,
            ),
        )
        wireFocus()
        refreshUpdateBanner()

        addHintBar(
            root,
            listOf(
                "方向键" to "浏览 / 选择",
                "OK" to "打开 · 开始做饭",
                "BACK" to "退出",
            ),
            rightText = "HowToCook TV · 离线",
        )
    }

    // ---------------------------------------------------------------- 左栏

    private fun buildRail(): LinearLayout {
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Shapes.roundRect(0xFF100D0A.toInt(), 0f, color(R.color.card_line_soft), dp(0.5f).coerceAtLeast(1))
            // 左内缩 36 设计 dp = 72px：可聚焦导航项不落安全区外（焦点环不贴屏幕左缘）
            setDesignPadding(36f, 11f, 0f, 9f)
            clipChildren = false
        }
        // 品牌标：深色底 + 细描边 + 暖白火焰小图标（橙色只保留给焦点环 / 当前项指示条）
        val logo = FrameLayout(this).apply {
            background = Shapes.roundRect(
                0xFF2B1E17.toInt(),
                UiScale.dpf(10f),
                0xFF463324.toInt(),
                dp(0.5f).coerceAtLeast(1),
            )
        }
        val flame = ImageView(this).apply {
            setImageResource(R.drawable.ic_logo_flame)
            setColorFilter(color(R.color.on_surface))
        }
        logo.addView(flame, FrameLayout.LayoutParams(dp(14f), dp(14f), Gravity.CENTER))
        rail.addView(logo, linearParams(width = dp(28f), height = dp(28f), bottom = 12f))

        rail.addView(railItem("recommend", R.drawable.ic_nav_home, "推荐", active = true) { focusHero() })
        rail.addView(railItem("catalog", R.drawable.ic_nav_grid, "分类", active = false) {
            startActivity(Intent(this, CatalogActivity::class.java))
        })
        rail.addView(railItem("favorites", R.drawable.ic_nav_heart, "收藏", active = false) {
            startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
        })
        rail.addView(railItem("recent", R.drawable.ic_nav_clock, "最近", active = false) {
            startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
        })
        rail.addView(railItem("search", R.drawable.ic_nav_search, "搜索", active = false) {
            startActivity(Intent(this, SearchActivity::class.java))
        })
        rail.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        rail.addView(railItem("settings", R.drawable.ic_nav_settings, "设置", active = false) {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
        return rail
    }

    /** 左栏一项：深色底 / 选中项深色块 + 左侧 1.5 设计 dp 暖橙指示条；聚焦 = ring 外环 + 轻微放大。 */
    private fun railItem(
        key: String,
        iconRes: Int,
        label: String,
        active: Boolean,
        onClick: () -> Unit,
    ): FrameLayout {
        val radius = UiScale.dpf(9f)
        val surfaceFocus = color(R.color.surface_focus)
        val ring = color(R.color.ring)
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            background = Shapes.stateList(
                Shapes.STATE_PRESSED to Shapes.roundRect(surfaceFocus, radius, ring, dp(1f).coerceAtLeast(1)),
                Shapes.STATE_FOCUSED to Shapes.roundRect(surfaceFocus, radius, ring, dp(1.5f).coerceAtLeast(2)),
                Shapes.STATE_DEFAULT to if (active) {
                    Shapes.roundRect(0xFF2A1E17.toInt(), radius, color(R.color.card_line), dp(0.5f).coerceAtLeast(1))
                } else {
                    Shapes.roundRect(0x00000000, radius)
                },
            )
            installFocusScale(1.04f)
            setOnClickListener { onClick() }
        }
        val tint = if (active) color(R.color.on_surface) else color(R.color.on_surface_variant)
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(tint)
        }
        item.addView(icon, LinearLayout.LayoutParams(dp(12f), dp(12f)))
        val text = textView(label, 7f, tint, bold = true, minSp = 12f).apply { gravity = Gravity.CENTER }
        item.addView(text, linearParams(top = 1.5f))
        item.tag = "rail:$key"
        item.id = View.generateViewId()
        railIds[key] = item.id
        railViews[key] = item

        val wrap = FrameLayout(this).apply { clipChildren = false }
        wrap.addView(item, FrameLayout.LayoutParams(dp(38f), dp(34f), Gravity.CENTER))
        if (active) {
            val bar = View(this).apply { background = Shapes.roundRect(color(R.color.primary), UiScale.dpf(1.5f)) }
            wrap.addView(bar, FrameLayout.LayoutParams(dp(1.5f), dp(18f), Gravity.START or Gravity.CENTER_VERTICAL))
        }
        wrap.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38f)).apply {
            topMargin = dp(1f)
            bottomMargin = dp(1f)
        }
        return wrap
    }

    // ---------------------------------------------------------------- 顶栏

    private fun buildTopBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            // 不透明深色底：顶部栏固定在滚动内容之上，滚动时不会与内容文字重叠
            background = Shapes.roundRect(color(R.color.bg), 0f)
        }
        val brand = textView("HowToCook TV", 17f, color(R.color.on_surface), bold = true)
        bar.addView(brand)
        clockText = textView("", 12f, color(R.color.on_surface_variant)).apply { maxLines = 1 }
        bar.addView(clockText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        // 顶栏唯一可聚焦项：搜索入口（放大镜 + 文案），ring 外环 + 轻放大
        val search = Widgets.chip(this, SEARCH_LABEL, 11.5f).apply {
            id = View.generateViewId()
            setDesignPadding(11f, 0f, 13f, 0f)
            gravity = Gravity.CENTER
            background = Shapes.stateList(
                Shapes.STATE_FOCUSED to Shapes.layer(
                    Shapes.roundRect(color(R.color.surface_focus), UiScale.dpf(999f)),
                    Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(999f), color(R.color.ring), dp(1.5f).coerceAtLeast(2)),
                ),
                Shapes.STATE_DEFAULT to Shapes.roundRect(
                    color(R.color.pill_bg),
                    UiScale.dpf(999f),
                    color(R.color.card_line),
                    dp(0.5f).coerceAtLeast(1),
                ),
            )
            setOnClickListener { startActivity(Intent(this@MainActivity, SearchActivity::class.java)) }
        }
        val searchIcon = getDrawable(R.drawable.ic_nav_search)?.mutate()
        if (searchIcon != null) {
            searchIcon.setBounds(0, 0, dp(11f), dp(11f))
            searchIcon.setTint(color(R.color.on_surface_variant))
            search.setCompoundDrawables(searchIcon, null, null, null)
            search.compoundDrawablePadding = dp(4f)
        }
        topSearchChip = search
        bar.addView(search, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(23f)))

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = View(this).apply { background = Shapes.oval(color(R.color.dot_ok)) }
        status.addView(dot, LinearLayout.LayoutParams(dp(4.5f), dp(4.5f)))
        val statusText = textView("离线 · ${repo.recipeCount} 道", 11f, color(R.color.on_surface_variant)).apply { maxLines = 1 }
        status.addView(statusText, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 4.5f))
        bar.addView(status, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 10f))
        return bar
    }

    private fun refreshClock() {
        if (!::clockText.isInitialized) return
        val now = Calendar.getInstance()
        clockText.text = HomeContent.clockLine(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
    }

    // ---------------------------------------------------------------- 第一行：Hero + 一桌菜

    private fun buildRow1(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        row.addView(buildHero(), LinearLayout.LayoutParams(0, dp(HERO_HEIGHT_DP), 1f))
        row.addView(View(this), LinearLayout.LayoutParams(dp(COL_GAP_DP), 1))
        tableHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = TvSurfaces.card(this@MainActivity, 13f)
            clipChildren = false
            setDesignPadding(15f, 14f, 15f, 12f)
        }
        row.addView(tableHost, LinearLayout.LayoutParams(dp(SIDE_CARD_WIDTH_DP), dp(HERO_HEIGHT_DP)))
        return row
    }

    private fun buildHero(): FrameLayout {
        val hero = FrameLayout(this).apply {
            background = TvSurfaces.hero(this@MainActivity, 13f)
            clipChildren = false
        }
        heroCover = RecipeCoverView(this, cornerRadiusDesign = 11.5f)
        hero.addView(
            heroCover,
            frameParams(width = dp(199f), height = dp(142f), right = 14f, gravity = Gravity.END or Gravity.CENTER_VERTICAL),
        )

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setDesignPadding(18f, 13f, 221f, 12f)
        }
        // Hero kicker：非交互标签 = 深底 + 细描边 + 暖白字 + 小圆点（橙色只保留给焦点环）
        val kicker = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Shapes.roundRect(
                0xFF2D2119.toInt(),
                UiScale.dpf(999f),
                0xFF4A3527.toInt(),
                dp(0.5f).coerceAtLeast(1),
            )
            setDesignPadding(7.5f, 3f, 9f, 3f)
        }
        val kickerDot = View(this).apply { background = Shapes.oval(color(R.color.ring)) }
        kicker.addView(kickerDot, LinearLayout.LayoutParams(dp(4f), dp(4f)))
        kicker.addView(
            textView("今晚吃什么", 10f, color(R.color.on_surface), bold = true).apply { gravity = Gravity.CENTER_VERTICAL },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 4.5f),
        )
        left.addView(kicker, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(16f)))

        heroTitle = textView("", 32f, color(R.color.on_surface), bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        left.addView(heroTitle, linearParams(height = dp(38f), top = 3f))
        heroMeta = textView("", 11.5f, color(R.color.on_surface_variant)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        // 元信息行（约 3 小时 30 分钟 · 难度 ★★★★ · 约 282 大卡（估算））过长时自适应缩号，保证整行完整不截断
        heroMeta.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ -> fitHeroMeta(right - left) }
        left.addView(heroMeta, linearParams(height = dp(17f), top = 2f))
        heroSummary = textView("", 12f, color(R.color.text_desc)).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dp(1f).toFloat(), 1.45f)
            gravity = Gravity.CENTER_VERTICAL
        }
        left.addView(heroSummary, linearParams(top = 2f))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heroStartBtn = Widgets.primaryPill(this, "▶ 开始做饭", 13f).apply { id = View.generateViewId() }
        heroShuffleBtn = Widgets.ghostPill(this, "换一道", 13f).apply { id = View.generateViewId() }
        buttons.addView(heroStartBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(28f)))
        buttons.addView(heroShuffleBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(28f), left = 8f))
        left.addView(buttons, linearParams(top = 5f))
        hero.addView(left, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return hero
    }

    private fun bindHero(recipe: Recipe) {
        currentHero = recipe
        heroTitle.text = recipe.name
        heroMeta.text = RecipeMeta.metaLine(recipe)
        heroMetaFitText = ""
        fitHeroMeta(heroMeta.width)
        // 去掉「简介：」前缀并允许 2 行；再过 stripMarkdown 兜底旧外部数据包的 Markdown 链接 / 强调
        heroSummary.text = StepHighlighter.stripMarkdown(recipe.summary).ifBlank { recipe.categoryName }
        heroCover.bind(recipe, palettes!!, full = true)
        heroStartBtn.setOnClickListener { startActivity(CookActivity.intent(this, recipe.id)) }
        heroShuffleBtn.setOnClickListener {
            val next = picker.next(recipe.id) ?: return@setOnClickListener
            bindHero(next)
            // 换一道后滚回首页顶部，保证新菜名 / 封面完整可见；「一桌菜」的选择保持不变
            scrollHeroToTop()
            toast("换了一道：${next.name}")
        }
        heroStartBtn.contentDescription = "开始做饭：${recipe.name}"
        heroShuffleBtn.contentDescription = "换一道"
    }

    /**
     * Hero 元信息行自适应字号：从 [HERO_META_SP]（11.5 设计 sp）起每步缩 0.5，最小 [HERO_META_MIN_SP]（9.5），
     * 只要整行宽度 ≤ 可用宽度就停 → 长时长（如「约 3 小时 30 分钟 · 难度 ★★★★ · 约 282 大卡（估算）」）完整显示，
     * 不再被单行省略截掉末尾「（估算）」。
     */
    private fun fitHeroMeta(maxWidth: Int) {
        if (!::heroMeta.isInitialized || maxWidth <= 0) return
        val text = heroMeta.text?.toString().orEmpty()
        if (text.isEmpty()) return
        if (heroMetaFitWidth == maxWidth && heroMetaFitText == text) return
        heroMetaFitWidth = maxWidth
        heroMetaFitText = text
        var sp = HERO_META_SP
        heroMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, UiScale.sp(sp, 12f))
        while (sp > HERO_META_MIN_SP && heroMeta.paint.measureText(text) > maxWidth) {
            sp = (sp - 0.5f).coerceAtLeast(HERO_META_MIN_SP)
            heroMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, UiScale.sp(sp, 12f))
        }
    }

    /** 空数据包时的 Hero 兜底：按钮禁用并给出明确文案（不留「点了没反应」的死按钮）。 */
    private fun bindEmptyHero() {
        currentHero = null
        heroTitle.text = "暂无菜谱"
        heroMeta.text = ""
        heroMetaFitText = ""
        heroSummary.text = "当前数据包没有菜谱 · 可在设置里检查菜单更新"
        heroCover.bind(
            Recipe(id = "empty", name = "暂无菜谱"),
            palettes ?: return,
            full = true,
        )
        heroStartBtn.text = "暂无菜谱"
        heroStartBtn.isEnabled = false
        heroStartBtn.isFocusable = false
        heroStartBtn.setOnClickListener(null)
        heroShuffleBtn.isEnabled = false
        heroShuffleBtn.isFocusable = false
        heroShuffleBtn.setOnClickListener(null)
        heroStartBtn.contentDescription = "暂无菜谱"
        heroShuffleBtn.contentDescription = "暂无菜谱"
    }

    /** 把首页纵向滚动回到顶部（Hero 完整可见）；焦点保持在触发控件（「换一道」/「开始做饭」）。 */
    private fun scrollHeroToTop() {
        val scroll = homeScroll ?: return
        scroll.post { scroll.scrollTo(0, 0) }
    }

    private fun focusHero() {
        if (::heroStartBtn.isInitialized) {
            heroStartBtn.requestFocus()
            heroStartBtn.requestRectangleOnScreen(android.graphics.Rect(0, 0, heroStartBtn.width, heroStartBtn.height), true)
        }
    }

    // ---------------------------------------------------------------- 一桌菜 / 今晚菜单（第一行右）

    /** 自动搭配：首次（或换一桌 force=true）按 hero 排除当前 Hero；「换一道」不影响已选好的一桌。 */
    private fun ensureAutoCombo(force: Boolean = false): TableCombo {
        if (!force && autoCombo.size > 0) return autoCombo
        autoCombo = TableComboPicker.pick(
            recipes = repo.allRecipes(),
            excludeUid = currentHero?.uid,
            previous = autoCombo.takeIf { it.size > 0 },
        )
        return autoCombo
    }

    private fun renderTable() {
        if (!::tableHost.isInitialized) return
        val paletteMap = palettes ?: return
        tableHost.removeAllViews()
        tableItemViews.clear()
        tableActionView = null

        val uids = store.tonightMenuUids()
        val tonight = uids.isNotEmpty()
        val modeFlag = if (tonight) 1 else 0

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(textView(HomeContent.tableTitle(modeFlag), 15.5f, color(R.color.on_surface), bold = true))
        head.addView(
            textView(HomeContent.tableSubtitle(modeFlag), 10.5f, color(R.color.on_surface_variant)),
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 4f),
        )
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val actionLabel = if (tonight) HomeContent.TONIGHT_CLEAR_LABEL else HomeContent.TABLE_REPLACE_LABEL
        val action = buildSmallPill(actionLabel, "table-action")
        action.contentDescription = actionLabel
        action.setOnClickListener {
            if (tonight) {
                confirmClearTonight()
            } else {
                ensureAutoCombo(force = true)
                renderTable()
                wireFocus()
                tableActionView?.requestFocus()
            }
        }
        tableActionView = action
        head.addView(action, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(17f)))
        tableHost.addView(head, linearParams(height = dp(17f)))

        val dishes: List<TableDish> = if (tonight) {
            HomeContent.tonightDishes(repo.recipesByUids(uids))
        } else {
            ensureAutoCombo().dishes
        }.take(HomeContent.TONIGHT_MENU_VISIBLE)

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        for (index in 0 until HomeContent.TONIGHT_MENU_VISIBLE) {
            val marginLeft = if (index == 0) 0f else 7f
            val dish = dishes.getOrNull(index)
            if (dish == null) {
                grid.addView(View(this), linearParams(width = 0, left = marginLeft).apply { weight = 1f })
                continue
            }
            val focusTag = "table:$index"
            val item = FocusableCardView(this, cornerRadiusDesign = 8f, focusedScale = 1.03f).apply {
                background = Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(8f))
                orientation = LinearLayout.VERTICAL
                clipChildren = true
                setDesignPadding(1.5f, 1.5f, 1.5f, 1.5f)
                tag = focusTag
                contentDescription = "${dish.recipe.name}，${HomeContent.tableItemSub(dish.label, dish.recipe.estimatedMinutes)}"
                onFocusChanged = { focused -> if (focused) lastFocusTag = focusTag }
                setOnClickListener { openDetail(dish.recipe) }
            }
            val cover = RecipeCoverView(this, cornerRadiusDesign = 7.5f).apply {
                bind(dish.recipe, paletteMap, full = false)
            }
            item.addView(cover, linearParams(height = dp(52f)))
            val name = textView(dish.recipe.name, 11.5f, color(R.color.on_surface), bold = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
            }
            item.addView(name, linearParams(height = dp(17f), top = 4f))
            val sub = textView(
                HomeContent.tableItemSub(dish.label, dish.recipe.estimatedMinutes),
                9.5f,
                color(R.color.on_surface_variant),
            ).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
            }
            item.addView(sub, linearParams(height = dp(14f), top = 1.5f))
            grid.addView(item, linearParams(width = 0, left = marginLeft).apply { weight = 1f })
            tableItemViews.add(item)
        }
        tableHost.addView(grid, linearParams(top = 8f))

        val foot = if (tonight) HomeContent.tonightFoot(uids.size) else HomeContent.tableFoot(dishes.map { it.label })
        tableHost.addView(View(this), linearParams(height = 0).apply { weight = 1f })
        val footView = textView(foot, 10f, color(R.color.text_tertiary)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        tableHost.addView(footView, linearParams(height = dp(13f)))
    }

    private fun confirmClearTonight() {
        TvConfirmDialog(
            context = this,
            title = "清空今晚菜单？",
            message = "清空后首页「一桌菜」回到自动搭配。",
            confirmText = "清空",
            onConfirm = {
                store.clearTonightMenu()
                renderTable()
                wireFocus()
                toast("已清空今晚菜单")
            },
        ).show()
    }

    /** 小的描边药丸（「换一桌」/「清空」）：未聚焦透明底 + 暖白 10% 细线；聚焦 ring 外环 + 轻放大。 */
    private fun buildSmallPill(label: String, tag: String): TextView {
        val v = textView(label, 9.5f, color(R.color.on_surface), bold = true).apply {
            gravity = Gravity.CENTER
            setDesignPadding(8f, 0f, 8f, 0f)
            background = Shapes.stateList(
                Shapes.STATE_PRESSED to Shapes.roundRect(color(R.color.surface_focus), UiScale.dpf(999f), color(R.color.ring), dp(1f).coerceAtLeast(1)),
                Shapes.STATE_FOCUSED to Shapes.layer(
                    Shapes.roundRect(color(R.color.surface_focus), UiScale.dpf(999f)),
                    Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(999f), color(R.color.ring), dp(1.5f).coerceAtLeast(2)),
                ),
                Shapes.STATE_DEFAULT to Shapes.roundRect(
                    Color.TRANSPARENT,
                    UiScale.dpf(999f),
                    color(R.color.card_line),
                    dp(0.5f).coerceAtLeast(1),
                ),
            )
            isClickable = true
        }
        v.tag = tag
        v.installFocusScale(1.04f) { focused -> if (focused) lastFocusTag = tag }
        return v
    }

    // ---------------------------------------------------------------- 第二行：继续做饭 + 今日小技巧

    private fun renderRow2() {
        if (!::row2Host.isInitialized) return
        val paletteMap = palettes ?: return
        row2Host.removeAllViews()
        continueViews.clear()
        tipCardView = null

        val progress = store.inProgressRecents()
            .mapNotNull { entry -> repo.recipeByUid(entry.uid)?.let { recipe -> recipe to entry } }
            .take(MAX_CONTINUE_CARDS)
        if (progress.isNotEmpty()) {
            row2Host.addView(
                buildContinueSection(progress, paletteMap),
                LinearLayout.LayoutParams(0, dp(ROW2_HEIGHT_DP), 1f),
            )
            row2Host.addView(View(this), LinearLayout.LayoutParams(dp(COL_GAP_DP), 1))
        } else {
            // 无做饭进度：整行左侧隐藏，不空占位（小技巧卡仍贴右）
            row2Host.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        }
        val tipCard = buildTipCard(paletteMap)
        row2Host.addView(tipCard, LinearLayout.LayoutParams(dp(SIDE_CARD_WIDTH_DP), dp(ROW2_HEIGHT_DP)))
    }

    private fun buildContinueSection(
        progress: List<Pair<Recipe, RecentEntry>>,
        paletteMap: PlaceholderPaletteMap,
    ): LinearLayout {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(textView("继续做饭", 15.5f, color(R.color.on_surface), bold = true))
        head.addView(
            textView("${progress.size} 道", 10.5f, color(R.color.on_surface_variant)),
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 6f),
        )
        section.addView(head, linearParams(height = dp(17f)))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        for (index in 0 until MAX_CONTINUE_CARDS) {
            val marginLeft = if (index == 0) 0f else 8f
            val pair = progress.getOrNull(index)
            if (pair == null) {
                row.addView(View(this), linearParams(width = 0, left = marginLeft).apply { weight = 1f })
                continue
            }
            val (recipe, entry) = pair
            val focusTag = "continue:${recipe.uid}"
            val percent = entry.percent ?: 0
            val card = FocusableCardView(this, cornerRadiusDesign = 9.5f, focusedScale = 1.03f).apply {
                background = Shapes.roundRect(Color.TRANSPARENT, UiScale.dpf(9.5f))
                orientation = LinearLayout.VERTICAL
                clipChildren = true
                tag = focusTag
                contentDescription = "${recipe.name}，步骤 ${entry.stepNumber} / ${entry.stepTotal} · ${percent}%"
                onFocusChanged = { focused -> if (focused) lastFocusTag = focusTag }
                setOnClickListener { startActivity(CookActivity.intent(this@MainActivity, recipe.id, resume = true)) }
                setOnLongClickListener {
                    toggleFavorite(recipe)
                    true
                }
            }
            val cover = RecipeCoverView(this, cornerRadiusDesign = 9.5f).apply {
                bind(recipe, paletteMap, full = false)
            }
            card.addView(cover, linearParams(height = dp(80f)))
            val title = textView(recipe.name, 13f, color(R.color.on_surface), bold = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
            }
            card.addView(title, linearParams(height = dp(17f), top = 5f))
            val meta = textView(
                "步骤 ${entry.stepNumber} / ${entry.stepTotal} · ${percent}%",
                10f,
                color(R.color.on_surface_variant),
            ).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
            }
            card.addView(meta, linearParams(height = dp(13f), top = 1.5f))
            val bar = TvProgressBar(this).apply { setPercent(percent) }
            card.addView(bar, linearParams(height = dp(2.5f), top = 4f))
            row.addView(card, linearParams(width = 0, left = marginLeft).apply { weight = 1f })
            continueViews.add(card)
        }
        section.addView(row, linearParams(top = 5f))
        return section
    }

    private fun buildTipCard(paletteMap: PlaceholderPaletteMap): View {
        val tip = TipOfDay.pickToday(repo.tips())
        val card = FocusableCardView(this, cornerRadiusDesign = 13f, focusedScale = 1.02f).apply {
            background = TvSurfaces.tip(this@MainActivity, 13f)
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            setDesignPadding(14f, 12f, 14f, 10f)
            tag = "tip"
        }
        if (tip == null) {
            // 数据包不带 tips：显示占位文案且不参与焦点链（tipCardView 保持 null）
            card.addView(textView("暂无小技巧", 12f, color(R.color.on_surface_variant)))
            card.isFocusable = false
            card.isClickable = false
            return card
        }
        tipCardView = card
        card.onFocusChanged = { focused -> if (focused) lastFocusTag = "tip" }
        card.contentDescription = "今日小技巧：${tip.title}"
        card.setOnClickListener { startActivity(TipActivity.intent(this, tip.id)) }

        val kicker = textView(HomeContent.tipKicker(tip.readMinutes), 10.5f, color(R.color.on_surface_variant)).apply { maxLines = 1 }
        card.addView(kicker, linearParams(height = dp(14f)))
        val title = textView(TipFormatter.cleanInline(tip.title), 16f, color(R.color.on_surface), bold = true).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dp(1f).toFloat(), 1.2f)
        }
        card.addView(title, linearParams(top = 3f))
        val summary = textView(HomeContent.tipSummary(tip), 11f, color(R.color.on_surface_variant)).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dp(1f).toFloat(), 1.35f)
        }
        card.addView(summary, linearParams(top = 3f))
        card.addView(View(this), linearParams(height = 0).apply { weight = 1f })
        // 「查看技巧 ›」：卡片整体可聚焦（进入阅读页），按钮只作视觉引导，不单独抢焦点
        val more = textView("查看技巧 ›", 11f, color(R.color.on_surface), bold = true).apply {
            gravity = Gravity.CENTER
            setDesignPadding(11f, 0f, 11f, 0f)
            background = Shapes.roundRect(
                color(R.color.btn_ghost_bg),
                UiScale.dpf(999f),
                color(R.color.btn_ghost_line),
                dp(0.5f).coerceAtLeast(1),
            )
            isFocusable = false
            isClickable = false
        }
        card.addView(more, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f)))
        return card
    }

    // ---------------------------------------------------------------- 第三行：按场景找

    private fun buildRow3(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(textView("按场景找", 15.5f, color(R.color.on_surface), bold = true))
        head.addView(
            textView("换个心情，换一桌菜", 10.5f, color(R.color.on_surface_variant)),
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 6.5f),
        )
        row.addView(head, linearParams(height = dp(17f)))

        scenesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        sceneViews.clear()
        HomeContent.scenes().forEachIndexed { index, scene ->
            val card = buildSceneCard(scene)
            scenesRow.addView(
                card,
                linearParams(
                    width = 0,
                    height = dp(SCENE_HEIGHT_DP),
                    left = if (index == 0) 0f else 7f,
                ).apply { weight = 1f },
            )
            sceneViews.add(card)
        }
        row.addView(scenesRow, linearParams(top = 5f))
        return row
    }

    private fun buildSceneCard(scene: HomeScene): FocusableCardView {
        val focusTag = "scene:${scene.key}"
        val card = FocusableCardView(this, cornerRadiusDesign = 9.5f, focusedScale = 1.03f).apply {
            background = TvSurfaces.soft(this@MainActivity, 9.5f)
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            setDesignPadding(10.5f, 8.5f, 10.5f, 8.5f)
            tag = focusTag
            contentDescription = "${scene.title}，${scene.subtitle}"
            onFocusChanged = { focused -> if (focused) lastFocusTag = focusTag }
            setOnClickListener { onSceneClick(scene) }
        }
        card.addView(textView(scene.title, 13f, color(R.color.on_surface), bold = true).apply { maxLines = 1 })
        card.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        card.addView(textView(scene.subtitle, 9.5f, color(R.color.on_surface_variant)).apply { maxLines = 1 })
        return card
    }

    private fun onSceneClick(scene: HomeScene) {
        when {
            scene.opensTableDialog -> showTableDialog()
            scene.filter != null -> startActivity(CatalogActivity.intent(this, scene.categoryKey, scene.filter))
            else -> startActivity(CatalogActivity.intent(this, scene.categoryKey))
        }
    }

    /** 「一桌菜」弹层：自动搭配 / 今晚菜单两种模式共用（只复用 TableComboPicker，不新增频道）。 */
    private fun showTableDialog() {
        val paletteMap = palettes ?: return
        val uids = store.tonightMenuUids()
        val tonight = uids.isNotEmpty()
        val dishes: List<TableDish> = if (tonight) {
            HomeContent.tonightDishes(repo.recipesByUids(uids))
        } else {
            ensureAutoCombo().dishes
        }
        HomeTableDialog(
            context = this,
            dishes = dishes,
            tonightMode = tonight,
            totalSelected = if (tonight) uids.size else dishes.size,
            palettes = paletteMap,
            onReplace = if (tonight) null else {
                {
                    ensureAutoCombo(force = true)
                    renderTable()
                    autoCombo.dishes
                }
            },
            onClear = if (tonight) {
                {
                    store.clearTonightMenu()
                    renderTable()
                    wireFocus()
                    toast("已清空今晚菜单")
                }
            } else {
                null
            },
            onOpen = { recipe -> openDetail(recipe) },
        ).show()
    }

    private fun openDetail(recipe: Recipe) {
        startActivity(DetailActivity.intent(this, recipe.id))
    }

    private fun toggleFavorite(recipe: Recipe) {
        val nowFavorite = store.toggleFavorite(recipe.uid)
        toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
    }

    // ---------------------------------------------------------------- 焦点链

    /**
     * 首页焦点链（每次渲染后重新接线，保证「每个方向都有确定落点」，不会跳到屏幕外的历史控件）：
     * 顶栏搜索 → Hero（开始做饭 / 换一道）→ 一桌菜（换一桌 / 清空 + 3 道菜）→ 继续做饭（最多 3 张）→
     * 今日小技巧 → 按场景找（6 张）；每一行最左项 ← 回左栏对应导航项；最后一行 ↓ 原地停住。
     */
    private fun wireFocus() {
        if (!::heroStartBtn.isInitialized) return
        val searchId = topSearchChip?.id ?: View.NO_ID
        val recommendRail = railIds[RAIL_RECOMMEND] ?: View.NO_ID
        val catalogRail = railIds[RAIL_CATALOG] ?: View.NO_ID
        val recentRail = railIds[RAIL_RECENT] ?: View.NO_ID

        // 顶栏 ↔ Hero
        heroStartBtn.nextFocusUpId = searchId
        heroShuffleBtn.nextFocusUpId = searchId
        topSearchChip?.nextFocusDownId = heroStartBtn.id
        if (recommendRail != View.NO_ID) {
            heroStartBtn.nextFocusLeftId = recommendRail
            railViews[RAIL_RECOMMEND]?.nextFocusRightId = heroStartBtn.id
            topSearchChip?.nextFocusLeftId = recommendRail
        }
        heroStartBtn.nextFocusRightId = heroShuffleBtn.id
        heroShuffleBtn.nextFocusLeftId = heroStartBtn.id
        heroShuffleBtn.nextFocusRightId = heroStartBtn.id

        // Hero → 一桌菜
        val action = tableActionView
        val firstTable = tableItemViews.firstOrNull()
        val lastTable = tableItemViews.lastOrNull()
        heroStartBtn.nextFocusDownId = firstTable?.id ?: View.NO_ID
        heroShuffleBtn.nextFocusDownId = firstTable?.id ?: View.NO_ID
        action?.let { a ->
            a.nextFocusUpId = heroShuffleBtn.id
            a.nextFocusDownId = firstTable?.id ?: heroStartBtn.id
            a.nextFocusLeftId = heroShuffleBtn.id
            a.nextFocusRightId = a.id
        }
        tableItemViews.forEachIndexed { index, item ->
            item.nextFocusUpId = action?.id ?: heroShuffleBtn.id
            item.nextFocusDownId = continueViews.getOrNull(index)?.id ?: tipCardView?.id ?: View.NO_ID
            item.nextFocusLeftId = if (index == 0) heroShuffleBtn.id else tableItemViews[index - 1].id
            item.nextFocusRightId = if (index == tableItemViews.lastIndex) item.id else tableItemViews[index + 1].id
        }

        // 继续做饭
        val tip = tipCardView
        continueViews.forEachIndexed { index, card ->
            card.nextFocusUpId = tableItemViews.getOrNull(index)?.id ?: lastTable?.id ?: action?.id ?: heroStartBtn.id
            card.nextFocusDownId = sceneViews.getOrNull(index)?.id ?: View.NO_ID
            if (index == 0) {
                if (recentRail != View.NO_ID) card.nextFocusLeftId = recentRail
            } else {
                card.nextFocusLeftId = continueViews[index - 1].id
            }
            card.nextFocusRightId = (continueViews.getOrNull(index + 1)?.id ?: tip?.id) ?: card.id
        }

        // 今日小技巧
        tip?.let { t ->
            t.nextFocusUpId = lastTable?.id ?: action?.id ?: heroShuffleBtn.id
            t.nextFocusDownId = sceneViews.lastOrNull()?.id ?: View.NO_ID
            val leftTarget = continueViews.lastOrNull()?.id ?: recentRail
            if (leftTarget != View.NO_ID) t.nextFocusLeftId = leftTarget
            t.nextFocusRightId = t.id
        }

        // 按场景找
        sceneViews.forEachIndexed { index, card ->
            card.nextFocusUpId = continueViews.getOrNull(index)?.id ?: tip?.id ?: lastTable?.id ?: heroStartBtn.id
            card.nextFocusDownId = card.id
            if (index == 0) {
                if (catalogRail != View.NO_ID) card.nextFocusLeftId = catalogRail
            } else {
                card.nextFocusLeftId = sceneViews[index - 1].id
            }
            card.nextFocusRightId = if (index == sceneViews.lastIndex) card.id else sceneViews[index + 1].id
        }
    }

    private fun restoreFocusAfterResume() {
        if (currentFocus != null) return
        val tag = lastFocusTag
        val restored = tag?.let { t -> homeContent.findViewWithTag<View>(t) }
        if (restored != null && restored.isAttachedToWindow && restored.isShown && restored.isFocusable) {
            restored.requestFocus()
            return
        }
        if (::heroStartBtn.isInitialized && heroStartBtn.isFocusable) {
            heroStartBtn.requestFocus()
        }
    }

    // ---------------------------------------------------------------- 数据包更新提示（非模态）

    private fun packKey(pack: MenuPack): String = "${pack.packId}:${pack.packVersion}"

    private fun launchUpdateCheck() {
        val activeVersion = app.activePack.packVersion
        lifecycleScope.launch {
            val outcome = app.packUpdateClient.checkInBackground(activeVersion)
            if (isFinishing || isDestroyed) return@launch
            if (outcome is PackCheckOutcome.Available) refreshUpdateBanner()
        }
    }

    /** 首页顶部非模态提示条：发现新菜单数据包 → [更新] [稍后]；不阻塞首页显示与操作。 */
    private fun refreshUpdateBanner() {
        val host = bannerHost ?: return
        val pending = app.updateCoordinator.pendingUpdate
        val active = app.activePack
        if (pending == null ||
            pending.packVersion <= active.packVersion ||
            app.packStore.dismissedPackVersion == pending.packVersion
        ) {
            host.removeAllViews()
            host.visibility = View.GONE
            restoreHeroFocusUp()
            return
        }
        host.visibility = View.VISIBLE
        host.removeAllViews()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Shapes.roundRect(
                0xFF2A1F18.toInt(),
                UiScale.dpf(10f),
                color(R.color.outline),
                dp(1f).coerceAtLeast(1),
            )
            setDesignPadding(12f, 6f, 12f, 6f)
            clipChildren = false
        }
        val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = textView(
            "发现新菜单数据包 v${pending.packVersion}（当前 v${active.packVersion}）",
            11.5f,
            color(R.color.on_surface),
            bold = true,
        )
        title.maxLines = 1
        title.ellipsize = TextUtils.TruncateAt.END
        textCol.addView(title)
        val subText = when {
            bannerUpdating -> "正在下载并校验数据包 v${pending.packVersion}…"
            bannerError != null -> "更新失败：$bannerError（可重试）"
            else -> "共 ${pending.recipeCount} 道菜谱 · ${pending.sources.size} 个来源 · ${formatPackSize(pending.size)}"
        }
        val sub = textView(subText, 9.5f, color(R.color.on_surface_variant)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(sub, linearParams(top = 2f))
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        if (!bannerUpdating) {
            val updateBtn = Widgets.primaryPill(this, if (bannerError != null) "重试" else "更新", 10.5f).apply {
                id = View.generateViewId()
            }
            val laterBtn = Widgets.ghostPill(this, "稍后", 10.5f).apply { id = View.generateViewId() }
            row.addView(updateBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(23f), left = 10f))
            row.addView(laterBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(23f), left = 6f))
            updateBtn.setOnClickListener { startUpdate(pending) }
            laterBtn.setOnClickListener {
                app.packUpdateClient.dismiss(pending)
                bannerError = null
                refreshUpdateBanner()
                heroStartBtn.post { heroStartBtn.requestFocus() }
            }
            // 焦点链：Hero ↑ → 更新 / 稍后 → 顶部搜索入口
            val upId = topSearchChip?.id ?: 0
            heroStartBtn.nextFocusUpId = updateBtn.id
            updateBtn.nextFocusDownId = heroStartBtn.id
            updateBtn.nextFocusRightId = laterBtn.id
            if (upId != 0) updateBtn.nextFocusUpId = upId
            laterBtn.nextFocusLeftId = updateBtn.id
            laterBtn.nextFocusDownId = heroStartBtn.id
            if (upId != 0) laterBtn.nextFocusUpId = upId
        }
        host.addView(row, linearParams(top = 5f))
    }

    /** 提示条隐藏后恢复 Hero 按钮的「↑」目标为顶部搜索入口（避免保留已移除的 updateBtn / laterBtn 失效 id）。 */
    private fun restoreHeroFocusUp() {
        if (!::heroStartBtn.isInitialized) return
        val upId = topSearchChip?.id ?: View.NO_ID
        heroStartBtn.nextFocusUpId = upId
        if (::heroShuffleBtn.isInitialized) heroShuffleBtn.nextFocusUpId = upId
    }

    private fun startUpdate(manifest: RemotePackManifest) {
        if (bannerUpdating) return
        bannerUpdating = true
        bannerError = null
        refreshUpdateBanner()
        lifecycleScope.launch {
            val outcome = app.packUpdateClient.install(manifest)
            bannerUpdating = false
            if (isFinishing || isDestroyed) return@launch
            when (outcome) {
                is PackInstallOutcome.Installed -> {
                    toast("已更新菜单数据包 v${outcome.packVersion}（${outcome.recipeCount} 道）")
                    recreate()
                }
                is PackInstallOutcome.Failed -> {
                    bannerError = outcome.message
                    refreshUpdateBanner()
                    toast("更新失败：${outcome.message}")
                    heroStartBtn.post { if (currentFocus == null) heroStartBtn.requestFocus() }
                }
            }
        }
    }

    companion object {
        const val EXTRA_SHUFFLE = "shuffle"
        /** 顶栏总高度（设计 dp）= 顶部安全留白 27dp + 栏高 28dp = 55；滚动容器从它下方开始，顶栏不透明盖住越界内容。 */
        private const val TOPBAR_PADDING_TOP_DP = TvActivity.SAFE_TOP_DP
        private const val TOPBAR_HEIGHT_DP = TOPBAR_PADDING_TOP_DP + 28f
        private const val RAIL_WIDTH_DP = 84f
        /** 行间距（设计 dp）。 */
        private const val ROW_GAP_DP = 8f
        /** 左列与右侧卡片的列间距（设计 dp）。 */
        private const val COL_GAP_DP = 12f
        private const val HERO_HEIGHT_DP = 180f
        private const val SIDE_CARD_WIDTH_DP = 290f
        private const val ROW2_HEIGHT_DP = 150f
        private const val SCENE_HEIGHT_DP = 52f
        private const val MAX_CONTINUE_CARDS = 3
        /** Hero 元信息行字号（设计 sp）：默认 11.5，过长时自适应缩到最小 9.5（整行完整显示）。 */
        private const val HERO_META_SP = 11.5f
        private const val HERO_META_MIN_SP = 9.5f
        private const val SEARCH_LABEL = "搜索菜名 / 首字母"
        private const val KEY_HERO_ID = "hero_recipe_id"
        private const val RAIL_RECOMMEND = "recommend"
        private const val RAIL_CATALOG = "catalog"
        private const val RAIL_RECENT = "recent"
    }
}
