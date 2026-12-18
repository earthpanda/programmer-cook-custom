package com.yexingyu.howtocook.tv

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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
import com.yexingyu.howtocook.tv.logic.DeepLinkRoute
import com.yexingyu.howtocook.tv.logic.DeepLinks
import com.yexingyu.howtocook.tv.logic.PanelProtocol
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.logic.StepHighlighter
import com.yexingyu.howtocook.tv.logic.TonightPicker
import com.yexingyu.howtocook.tv.ui.FocusableCardView
import com.yexingyu.howtocook.tv.ui.RecipeCardView
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TvActivity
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

/**
 * 首页（行式首页 + Hero =「今晚吃什么」）：
 * 左侧图标栏（唯一全局导航：推荐 / 分类 / 收藏 / 最近 / 搜索 + 底部设置）+
 * 顶部品牌 / 搜索入口 / 离线状态（不再重复左栏 Tab）+
 * Hero 大卡（今晚吃什么 · 开始做饭 · 换一道 · 16:9 封面）+
 * 行 1「继续做饭」（最近观看 + 步骤进度）、行 2「收藏」、行 3「省时菜 ≤15 分钟」。
 */
class MainActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var heroTitle: TextView
    private lateinit var heroMeta: TextView
    private lateinit var heroSummary: TextView
    private lateinit var heroCover: RecipeCoverView
    private lateinit var heroStartBtn: TextView
    private lateinit var heroShuffleBtn: TextView
    private lateinit var rowsContainer: LinearLayout
    private val railIds = HashMap<String, Int>()
    private val railViews = HashMap<String, LinearLayout>()
    /** 顶栏搜索入口（顶栏唯一可聚焦项；Hero 的 nextFocusUp 与更新提示条的 nextFocusUp 都指向它）。 */
    private var topSearchChip: TextView? = null

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private var currentHero: Recipe? = null
    private var savedHeroId: String? = null
    private var shuffleOnLaunch = false
    private var lastFocusedRecipeId: String? = null
    private var lastFocusedRow: String? = null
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
        if (loaded) {
            val currentKey = packKey(app.activePack)
            if (loadedPackKey != null && currentKey != loadedPackKey) {
                // 设置页里更新 / 回滚过数据包：整页重建，用新包的数据渲染
                recreate()
                return
            }
            renderRows()
            refreshUpdateBanner()
            restoreFocusAfterResume()
        }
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
                    renderRows()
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

        // 左栏宽 = 左安全内缩 36 + 图标项区 48 = 84 设计 dp；图标项实际左缘 ≈ 82px（≥72px 安全线）
        body.addView(buildRail(), LinearLayout.LayoutParams(dp(84f), ViewGroup.LayoutParams.MATCH_PARENT))

        // 主区改为 FrameLayout：顶部栏固定在上方（不透明 bg），滚动容器只占顶部栏下方区域；
        // 顶部栏最后加入 → 绘制在滚动内容之上，任何越界内容都被顶栏实体遮住（0.2.2 主盒复验 C1 未修好：
        // 仅靠 ScrollView.clipChildren 在真机上未生效，内容仍压住顶栏文字）。
        val main = FrameLayout(this).apply {
            // 右内边距 48 设计 dp = 96px（安全区）；左 24 + 左栏 84 = 108 设计 dp ≥ 96px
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
            // 滚动容器本身不接收焦点：焦点只在 Hero 按钮 / 行卡片之间移动
            isFocusable = false
            isFocusableInTouchMode = false
        }
        homeScroll = scroll
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        // 数据包更新提示条（非模态）：只有发现新版且用户未「稍后」时才显示，位于 Hero 上方
        bannerHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            visibility = View.GONE
        }
        content.addView(bannerHost, linearParams())
        // Hero 148 设计 dp：简介允许 2 行（H3）后左栏文字仍放得下
        content.addView(buildHero(), linearParams(height = dp(148f), top = 7f))
        rowsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        content.addView(rowsContainer, linearParams())
        // 内容区底部滚动余量（16 设计 dp = 32px，滚到底最后一行不贴提示条）
        content.addView(View(this), linearParams(height = dp(16f)))
        scroll.addView(content)
        main.addView(
            scroll,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                topMargin = topBarHeight
            },
        )
        // 顶栏：高度 = 顶部安全留白 27dp + 自身 31dp；不透明 bg 实体盖在滚动内容之上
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
        // 焦点链必须在 buildTopBar()（生成顶部搜索入口 id）之后接线
        wireFocus()
        refreshUpdateBanner()

        addHintBar(
            root,
            listOf(
                "方向键" to "浏览 / 选择",
                "OK" to "打开 · 开始做饭",
                "长按 OK" to "收藏 / 取消收藏",
                "BACK" to "退出",
            ),
            rightText = "HowToCook TV · 离线",
        )
    }

    private fun buildRail(): LinearLayout {
        val rail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Shapes.roundRect(0xFF120E0C.toInt(), 0f, color(R.color.outline), dp(0.5f).coerceAtLeast(1))
            // 左内缩 36 设计 dp = 72px：可聚焦导航项不落安全区外（焦点环不贴屏幕左缘）
            setDesignPadding(36f, 11f, 0f, 9f)
            clipChildren = false
        }
        // 品牌标：深色底 + 细描边 + 暖白火焰小图标（橙色只保留给焦点环 / 外描边）
        val logo = FrameLayout(this).apply {
            background = Shapes.roundRect(
                0xFF2A1F18.toInt(),
                UiScale.dpf(8f),
                color(R.color.outline),
                dp(1f).coerceAtLeast(1),
            )
        }
        val flame = ImageView(this).apply {
            setImageResource(R.drawable.ic_logo_flame)
            setColorFilter(color(R.color.on_surface))
        }
        logo.addView(flame, FrameLayout.LayoutParams(dp(14f), dp(14f), Gravity.CENTER))
        rail.addView(logo, linearParams(width = dp(26f), height = dp(26f), bottom = 7f))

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

    private fun railItem(
        key: String,
        iconRes: Int,
        label: String,
        active: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        val radius = com.yexingyu.howtocook.tv.ui.UiScale.dpf(8f)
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
                    Shapes.roundRect(0xFF2E2119.toInt(), radius, 0xFF4A3325.toInt(), dp(0.8f).coerceAtLeast(1))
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
        item.addView(icon, LinearLayout.LayoutParams(dp(13f), dp(13f)))
        val text = textView(label, 7f, tint, bold = true, minSp = 12f).apply { gravity = Gravity.CENTER }
        item.addView(text, linearParams(top = 2f))
        item.tag = key
        item.id = View.generateViewId()
        railIds[key] = item.id
        railViews[key] = item
        item.layoutParams = LinearLayout.LayoutParams(dp(38f), dp(36f)).apply {
            topMargin = dp(2f)
            bottomMargin = dp(2f)
        }
        return item
    }

    /** 说明：焦点链路显式对齐——Hero ↔ 顶部搜索入口（顶栏唯一可聚焦项）；内容区 LEFT 按所在行回左栏对应项（不再落到最底部「设置」）。 */
    private fun wireFocus() {
        heroStartBtn.id = View.generateViewId()
        heroShuffleBtn.id = View.generateViewId()
        val recommendRail = railIds[RAIL_RECOMMEND] ?: 0
        val searchId = topSearchChip?.id ?: 0
        if (recommendRail != 0) {
            heroStartBtn.nextFocusLeftId = recommendRail
            railViews[RAIL_RECOMMEND]?.nextFocusRightId = heroStartBtn.id
        }
        if (searchId != 0) {
            heroStartBtn.nextFocusUpId = searchId
            heroShuffleBtn.nextFocusUpId = searchId
            topSearchChip?.nextFocusDownId = heroStartBtn.id
            topSearchChip?.nextFocusLeftId = recommendRail
        }
        heroStartBtn.nextFocusRightId = heroShuffleBtn.id
        heroShuffleBtn.nextFocusLeftId = heroStartBtn.id
        heroShuffleBtn.nextFocusRightId = heroStartBtn.id
    }

    /** 内容区卡片按 LEFT 时回到左栏与所在行语义最接近的条目。 */
    private fun focusLeftForRow(rowKey: String): Int = when (rowKey) {
        ROW_CONTINUE -> railIds[RAIL_RECENT] ?: 0
        ROW_FAVORITES -> railIds[RAIL_FAVORITES] ?: 0
        ROW_QUICK -> railIds[RAIL_CATALOG] ?: 0
        else -> 0
    }

    private fun buildTopBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            // 不透明深色底：顶部栏固定在滚动内容之上，滚动时不会与内容文字重叠
            background = Shapes.roundRect(color(R.color.bg), 0f)
        }
        val brand = textView("HowToCook", 13.5f, color(R.color.on_surface), bold = true)
        bar.addView(brand)
        val brandAccent = textView("TV", 13.5f, color(R.color.on_surface), bold = true)
        bar.addView(brandAccent, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 2f))

        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        // 0.2.9：顶栏不再重复左栏的「推荐/分类/收藏/最近」Tab——左栏是唯一全局导航；
        // 顶栏只保留品牌 + 搜索入口（唯一可聚焦项）+ 离线状态。
        val search = Widgets.chip(this, "搜索菜名 / 首字母", 9.5f).apply {
            id = View.generateViewId()
            setOnClickListener { startActivity(Intent(this@MainActivity, SearchActivity::class.java)) }
        }
        topSearchChip = search
        bar.addView(search, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))

        val status = textView("离线 · ${repo.recipeCount} 道", 9.5f, color(R.color.on_surface_variant))
        status.maxLines = 1
        bar.addView(status, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f))
        return bar
    }

    private fun buildHero(): FrameLayout {
        val hero = FrameLayout(this).apply {
            background = Shapes.gradient(
                intArrayOf(0xFF2E1C12.toInt(), 0xFF3A2115.toInt(), 0xFF241713.toInt()),
                GradientDrawable.Orientation.LEFT_RIGHT,
                com.yexingyu.howtocook.tv.ui.UiScale.dpf(12f),
                strokeColor = 0xFF44301F.toInt(),
                strokePx = dp(1f).coerceAtLeast(1),
            )
            clipChildren = false
        }
        heroCover = RecipeCoverView(this)
        hero.addView(
            heroCover,
            frameParams(width = dp(200f), height = dp(112.5f), right = 15f, gravity = Gravity.END or Gravity.CENTER_VERTICAL),
        )

        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setDesignPadding(19f, 0f, 225f, 0f)
        }
        // Hero kicker：非交互标签 = 深色底 + 细描边 + 暖白文字（橙色只保留给焦点环）
        val kicker = textView("今晚吃什么", 9.5f, color(R.color.on_surface), bold = true).apply {
            gravity = Gravity.CENTER
            setDesignPadding(8f, 3f, 8f, 3f)
            background = Shapes.roundRect(
                0xFF2A1F18.toInt(),
                com.yexingyu.howtocook.tv.ui.UiScale.dpf(999f),
                color(R.color.outline),
                dp(1f).coerceAtLeast(1),
            )
        }
        left.addView(kicker, linearParams(width = dp(74f), height = dp(17f)))
        heroTitle = textView("", 31f, color(R.color.on_surface), bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        left.addView(heroTitle, linearParams(top = 4f))
        heroMeta = textView("", 11f, color(R.color.on_surface)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        left.addView(heroMeta, linearParams(top = 2f))
        heroSummary = textView("", 10f, color(R.color.on_surface_variant)).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.2f)
        }
        left.addView(heroSummary, linearParams(top = 1f))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heroStartBtn = Widgets.primaryPill(this, "▶ 开始做饭", 11f)
        heroShuffleBtn = Widgets.ghostPill(this, "换一道", 11f)
        buttons.addView(heroStartBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f)))
        buttons.addView(heroShuffleBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(25f), left = 8f))
        left.addView(buttons, linearParams(top = 6f))
        hero.addView(left, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return hero
    }

    private fun bindHero(recipe: Recipe) {
        currentHero = recipe
        heroTitle.text = recipe.name
        heroMeta.text = buildString {
            append(RecipeMeta.metaLine(recipe)).append(" · ").append(recipe.categoryName)
        }
        // 去掉「简介：」前缀并允许 2 行，避免单行截断丢信息（H3）；
        // 清洗后的内置数据已是纯文本，这里再过 stripMarkdown 兜底旧外部数据包的 Markdown 链接 / 强调（0.3.0）
        heroSummary.text = StepHighlighter.stripMarkdown(recipe.summary).ifBlank { recipe.categoryName }
        heroCover.bind(recipe, palettes!!, full = true)
        heroStartBtn.setOnClickListener { startActivity(CookActivity.intent(this, recipe.id)) }
        heroShuffleBtn.setOnClickListener {
            val next = picker.next(recipe.id) ?: return@setOnClickListener
            bindHero(next)
            // 0.2.6：换一道后滚回首页顶部，保证新菜名 / 封面完整可见（此前首页滚到底时只看到按钮 + toast）
            scrollHeroToTop()
            toast("换了一道：${next.name}")
        }
        heroStartBtn.contentDescription = "开始做饭：${recipe.name}"
        heroShuffleBtn.contentDescription = "换一道"
    }

    /** 空数据包时的 Hero 兜底：按钮禁用并给出明确文案（不留「点了没反应」的死按钮）。 */
    private fun bindEmptyHero() {
        currentHero = null
        heroTitle.text = "暂无菜谱"
        heroMeta.text = ""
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
        scroll.post {
            scroll.scrollTo(0, 0)
        }
    }

    private fun focusHero() {
        if (::heroStartBtn.isInitialized) {
            // 先回到 Hero 再请求焦点（列表可能已经滚动到底部）
            heroStartBtn.requestFocus()
            heroStartBtn.requestRectangleOnScreen(android.graphics.Rect(0, 0, heroStartBtn.width, heroStartBtn.height), true)
        }
    }

    // ---------------------------------------------------------------- 行

    private fun renderRows() {
        if (!::rowsContainer.isInitialized) return
        rowsContainer.removeAllViews()
        val paletteMap = palettes ?: return
        val targetId = lastFocusedRecipeId
        val targetRow = lastFocusedRow

        // 行 1：继续做饭（最近观看里带做饭进度的）
        val progressEntries = store.inProgressRecents().mapNotNull { entry ->
            repo.recipeByUid(entry.uid)?.let { recipe -> recipe to entry }
        }
        addRow(
            key = ROW_CONTINUE,
            title = "继续做饭",
            moreText = if (progressEntries.isEmpty()) "" else "${progressEntries.size} 道 ›",
        ) { row ->
            if (progressEntries.isEmpty()) {
                row.addView(guideCard("还没有在做的菜 · 按 OK 开始做饭", 162f, ROW_CONTINUE) { focusHero() })
            } else {
                progressEntries.take(12).forEach { (recipe, entry) ->
                    val sub = "步骤 ${entry.stepNumber} / ${entry.stepTotal} · ${entry.percent ?: 0}%"
                    row.addView(
                        rowCard(
                            recipe, paletteMap, sub, entry.percent,
                            rowKey = ROW_CONTINUE,
                            onClick = { startActivity(CookActivity.intent(this, recipe.id, resume = true)) },
                            onLongPress = { toggleFavorite(recipe) },
                        ),
                    )
                }
            }
        }

        // 行 2：收藏
        val favorites = repo.recipesByUids(store.favoriteUids())
        addRow(
            key = ROW_FAVORITES,
            title = "收藏",
            moreText = if (favorites.isEmpty()) "" else "共 ${favorites.size} 道 ›",
        ) { row ->
            if (favorites.isEmpty()) {
                row.addView(guideCard("还没有收藏 · 按 OK 去分类逛逛", 162f, ROW_FAVORITES) {
                    startActivity(Intent(this, CatalogActivity::class.java))
                })
            } else {
                favorites.take(12).forEach { recipe ->
                    row.addView(
                        rowCard(
                            recipe, paletteMap, RecipeFilters.cardSubtitle(recipe), null,
                            rowKey = ROW_FAVORITES,
                            onClick = { openDetail(recipe) },
                            onLongPress = { toggleFavorite(recipe) },
                        ),
                    )
                }
            }
        }

        // 行 3：省时菜 ≤15 分钟（0 道时给空态引导卡，不留空横滚）
        val quick = repo.allRecipes().filter { it.estimatedMinutes?.let { m -> m <= 15 } == true }.take(14)
        addRow(key = ROW_QUICK, title = "省时菜 · 15 分钟内", moreText = "共 ${quick.size} 道 ›") { row ->
            if (quick.isEmpty()) {
                row.addView(
                    guideCard("暂无 15 分钟内的菜 · 可在分类页按时间筛选", 162f, ROW_QUICK) {
                        startActivity(Intent(this, CatalogActivity::class.java))
                    },
                )
            } else {
                quick.forEach { recipe ->
                    row.addView(
                        rowCard(
                            recipe, paletteMap, RecipeFilters.cardSubtitle(recipe), null,
                            rowKey = ROW_QUICK,
                            onClick = { openDetail(recipe) },
                            onLongPress = { toggleFavorite(recipe) },
                        ),
                    )
                }
            }
        }

        // 焦点恢复（行重建后找回上次聚焦的卡片；找不到就落回 Hero 主 CTA，避免丢焦点）
        val restored = if (targetId != null && targetRow != null) findRowCard(targetRow, targetId) else null
        if (restored != null) {
            restored.post { if (!restored.isFocused) restored.requestFocus() }
        } else if (::heroStartBtn.isInitialized) {
            heroStartBtn.post { if (currentFocus == null) heroStartBtn.requestFocus() }
        }
    }

    private fun addRow(key: String, title: String, moreText: String, populate: (LinearLayout) -> Unit) {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        header.addView(textView(title, 15f, color(R.color.on_surface), bold = true))
        val more = textView(moreText, 10f, color(R.color.on_surface_variant)).apply { maxLineSuffix() }
        header.addView(more, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 7f))
        section.addView(header, linearParams(bottom = 3f))

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            isFocusable = false
            isFocusableInTouchMode = false
            setPadding(dp(4f), dp(4f), dp(4f), dp(0f))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
        }
        row.tag = "rowcontent:$key"
        populate(row)
        scroll.addView(
            row,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        section.addView(scroll, linearParams(top = 2f))
        rowsContainer.addView(section, linearParams(top = 4f))
    }

    private fun TextView.maxLineSuffix() {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun rowCard(
        recipe: Recipe,
        paletteMap: PlaceholderPaletteMap,
        subtitle: String,
        progressPercent: Int?,
        rowKey: String,
        onClick: () -> Unit,
        onLongPress: (() -> Unit)?,
    ): RecipeCardView {
        val card = RecipeCardView(this, cardWidthDesign = 162f, nameDesignSp = 12.5f, subDesignSp = 8.5f)
        card.bind(recipe, paletteMap, subtitle, progressPercent)
        card.tag = "row:$rowKey:${recipe.id}"
        card.setOnClickListener { onClick() }
        if (onLongPress != null) {
            card.setOnLongClickListener {
                onLongPress.invoke()
                true
            }
        }
        card.onFocusChanged = { focused ->
            if (focused) {
                lastFocusedRecipeId = recipe.id
                lastFocusedRow = rowKey
            }
        }
        val leftId = focusLeftForRow(rowKey)
        if (leftId != 0) card.nextFocusLeftId = leftId
        if (rowKey == ROW_QUICK) consumeBottomEdgeDown(card)
        card.layoutParams = LinearLayout.LayoutParams(dp(162f), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(12f)
        }
        return card
    }

    /**
     * 0.2.6：首页最后一行（省时菜）到底后按 ↓ 原地停住，不再落到左栏底部「设置」
     * （与 0.2.4 分类/收藏/最近网格的边界 ↓ 处理方式一致：卡片自己消费掉边界事件）。
     */
    private fun consumeBottomEdgeDown(card: View) {
        card.setOnKeyListener { _, keyCode, event ->
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
                (event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP)
        }
    }

    /** 空态引导卡：紧凑高度（96 设计 dp），避免首屏两张超大空卡把第 3 行挤到提示条下面（H1/H2）。 */
    private fun guideCard(text: String, widthDesign: Float, rowKey: String, onClick: () -> Unit): View {
        val card = FocusableCardView(this, cornerRadiusDesign = 8f)
        card.background = Shapes.roundRect(
            color(R.color.surface),
            com.yexingyu.howtocook.tv.ui.UiScale.dpf(8f),
            color(R.color.outline),
            dp(1f).coerceAtLeast(1),
        )
        val label = textView(text, 10.5f, color(R.color.on_surface)).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(0f, 1.25f)
        }
        card.addView(
            label,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                setMargins(dp(9f), dp(4f), dp(9f), dp(4f))
            },
        )
        card.setOnClickListener { onClick() }
        val leftId = focusLeftForRow(rowKey)
        if (leftId != 0) card.nextFocusLeftId = leftId
        if (rowKey == ROW_QUICK) consumeBottomEdgeDown(card)
        card.layoutParams = LinearLayout.LayoutParams(dp(widthDesign), dp(96f)).apply { marginEnd = dp(12f) }
        return card
    }

    private fun findRowCard(rowKey: String, recipeId: String): View? {
        val row = rowsContainer.findViewWithTag<View>("rowcontent:$rowKey") ?: return null
        return row.findViewWithTag("row:$rowKey:$recipeId")
    }

    private fun restoreFocusAfterResume() {
        if (currentFocus != null) return
        val targetId = lastFocusedRecipeId
        val targetRow = lastFocusedRow
        if (targetId != null && targetRow != null) {
            val restored = findRowCard(targetRow, targetId)
            if (restored != null) {
                restored.post { if (!restored.isFocused) restored.requestFocus() }
                return
            }
        }
        if (::heroStartBtn.isInitialized) {
            heroStartBtn.post { if (!heroStartBtn.isFocused) heroStartBtn.requestFocus() }
        }
    }

    private fun openDetail(recipe: Recipe) {
        lastFocusedRecipeId = recipe.id
        startActivity(DetailActivity.intent(this, recipe.id))
    }

    private fun toggleFavorite(recipe: Recipe) {
        val nowFavorite = store.toggleFavorite(recipe.uid)
        toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
        renderRows()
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
        /** 顶部栏总高度（设计 dp）= 顶部安全留白 27dp + 栏高 31dp = 58；滚动容器从它下方开始，顶栏不透明盖住越界内容。 */
        private const val TOPBAR_PADDING_TOP_DP = TvActivity.SAFE_TOP_DP
        private const val TOPBAR_HEIGHT_DP = TOPBAR_PADDING_TOP_DP + 31f
        private const val KEY_HERO_ID = "hero_recipe_id"
        private const val ROW_CONTINUE = "continue"
        private const val ROW_FAVORITES = "favorites"
        private const val ROW_QUICK = "quick"
        private const val RAIL_RECOMMEND = "recommend"
        private const val RAIL_CATALOG = "catalog"
        private const val RAIL_FAVORITES = "favorites"
        private const val RAIL_RECENT = "recent"
    }
}
