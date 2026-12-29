package com.yexingyu.howtocook.tv

import android.content.Context
import android.animation.ObjectAnimator
import android.content.Intent
import android.view.animation.DecelerateInterpolator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.FocusMemory
import com.yexingyu.howtocook.tv.data.FocusScreens
import com.yexingyu.howtocook.tv.data.MenuPack
import com.yexingyu.howtocook.tv.data.PackCheckOutcome
import com.yexingyu.howtocook.tv.data.PackInstallOutcome
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RemotePackManifest
import com.yexingyu.howtocook.tv.logic.DeepLinkRoute
import com.yexingyu.howtocook.tv.logic.DeepLinks
import com.yexingyu.howtocook.tv.logic.PanelProtocol
import com.yexingyu.howtocook.tv.logic.StepHighlighter
import com.yexingyu.howtocook.tv.logic.TableCombo
import com.yexingyu.howtocook.tv.logic.TableComboPicker
import com.yexingyu.howtocook.tv.logic.TableDish
import com.yexingyu.howtocook.tv.logic.TipOfDay
import com.yexingyu.howtocook.tv.logic.TonightPicker
import com.yexingyu.howtocook.tv.ui.FocusTier
import com.yexingyu.howtocook.tv.ui.FocusVisual
import com.yexingyu.howtocook.tv.ui.FocusableCardView
import com.yexingyu.howtocook.tv.ui.Fonts
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.HomeScene
import com.yexingyu.howtocook.tv.ui.LoadingMarkView
import com.yexingyu.howtocook.tv.ui.MetaStars
import com.yexingyu.howtocook.tv.ui.RecipeCoverView
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TextMetrics
import com.yexingyu.howtocook.tv.ui.TipFormatter
import com.yexingyu.howtocook.tv.ui.TopNavBar
import com.yexingyu.howtocook.tv.ui.TopNavTab
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.TvRadii
import com.yexingyu.howtocook.tv.ui.TvSurfaces
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.designTextSize
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * 首页（0.5.1 布局改版 v3 · 方案 B「晨光暖纸」浅色）：
 * - **顶栏导航**（[TopNavBar]，WA 公共组件）：品牌 + 推荐 / 分类 / 收藏 / 最近 / 搜索 + 右侧时间 / 离线 / 齿轮设置；
 *   当前 tab 深褐实底 + 奶白字，tab 只有 OK / 点击才切换（焦点移动只显焦点态）；
 * - 内容左右 40 设计 dp（80px）安全边距，顶栏下 8 设计 dp 起，底部让出提示条；首屏顺序 = 顶栏 → Hero → 一桌菜 → 「30 分钟内」内容行；
 * - **Hero**：左文右大图 —— 左：kicker `今晚吃什么`、菜名 37 设计 sp/800（长名自适应最小 26）、事实条一行
 *   `约 90 分钟 ｜ ★★★★ 难度 ｜ 1790 大卡 · 估算`（时长 / 热量数字暖橙，星级深褐，单位弱文字）、简介 2 行、
 *   `看做法`（深褐主按钮）+ `换一道`（暖卡其次按钮）；右：成品图 360×178 设计 dp（720×356px，右侧贴屏边出血，
 *   左侧 28% 渐隐融入纸底，左圆角 20 设计 dp），文字不压图；
 * - **一桌菜**（功能全保留：自动搭配 / 今晚菜单 / 换一桌 / 清空 / 点菜进详情）：标题前 2.5×12 设计 dp 暖橙竖条 + 今晚搭配 /
 *   我选的菜 + 右侧 `换一桌` / `清空`；一排 3 张横向白卡（图 103×58 设计 dp + 菜名 13 设计 sp + `荤 · 40 分钟`）；
 * - **按场景找 → 5 个菜谱内容行**（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥）：标题 + 真实数量 +
 *   一排等宽铺满 5 张菜品卡（图高 86 设计 dp，圆角 8，菜名 11 设计 sp + `约 25 分钟 · 难度 ★★★`），行内左右滚动；
 * - **今日小技巧**：低高度一条入口（整条可聚焦，OK 进 [TipActivity]）；
 * - 焦点：默认焦点 = Hero「看做法」，方向键按屏幕几何邻接（[HomeContent.focusBelow] / [focusUp] / [focusRight] / [focusLeft]，
 *   内容行左右先走行内相邻卡），无合法邻接原地停住、不回绕；提示条（[HintBarView]）随焦点更新 OK 文案；
 *   从其它页返回时焦点与页面（推荐）同步；所有颜色 / 圆角 / 描边走 `R.color.*` token 与 [TvSurfaces] / [TvRadii]，不写十六进制字面量。
 *
 * 状态边界：文案 / 尺寸常量 / 事实条 / 自适应字号 / 场景取数 / 几何邻接 / 焦点 tag 与提示条都走 [HomeContent]，
 * 本 Activity 只做布局、焦点、渲染与页面跳转。
 */
class MainActivity : TvActivity() {

    private lateinit var root: FrameLayout
    /** vc33：宋韵食帖冷启动加载标记（seal_shi + 文案 + 自绘三点脉动进度），首屏内容构建 / 失败后移除或切错误态。 */
    private lateinit var loadingMark: LoadingMarkView
    private lateinit var homeScroll: ScrollView
    private lateinit var homeContent: LinearLayout
    private lateinit var bannerHost: LinearLayout
    private lateinit var heroTitle: TextView
    /** vc25：Hero 菜名行（毛笔菜名 + 右侧朱砂印章 seal_shi）与印章本身。 */
    private lateinit var heroTitleRow: LinearLayout
    private lateinit var heroSeal: ImageView
    private lateinit var heroFactsRow: LinearLayout
    private lateinit var heroTextColumn: LinearLayout
    /** vc32 G-15a：Hero kicker（「早饭 / 午饭 / 今晚 吃什么」按时段刷新，与顶栏同一时间源）。 */
    private lateinit var heroKickerText: TextView
    private lateinit var heroSummary: TextView
    private lateinit var heroCover: RecipeCoverView
    private lateinit var heroDetailBtn: TextView
    private lateinit var heroShuffleBtn: TextView
    private lateinit var tableHost: LinearLayout
    private lateinit var tipHost: LinearLayout

    private var topNav: TopNavBar? = null

    /** 一桌菜右上药丸（自动搭配 = 换一桌；今晚菜单 = 清空），每次渲染重建。 */
    private var tableActionView: TextView? = null
    private val tableItemViews = ArrayList<View>()
    /** 内容行菜品卡（含行内左右邻居；行内用左右键移动并让该行横向滚动）。 */
    private val dishCardViews = ArrayList<View>()
    private val dishStops = ArrayList<Pair<View, String>>()
    private val dishRowNeighbors = HashMap<View, Pair<View?, View?>>()
    /** vc19 P1-2 分批加载：每张内容行菜品卡的封面与菜谱（第 6–10 张先不 bind，行滚动 / 聚焦时懒绑）。 */
    private val dishCardCover = HashMap<View, RecipeCoverView>()
    private val dishCardRecipe = HashMap<View, Recipe>()
    private val boundDishCards = HashSet<View>()
    /** 今日小技巧入口行（每次渲染重建）。 */
    private var tipRowView: View? = null
    /** 数据包更新提示条的按钮（非空时才可聚焦）。 */
    private var bannerButtons: List<View> = emptyList()

    /** 焦点注册表：view ↔ tag（顶栏 / Hero / 一桌菜 / 内容行 / 小技巧 / 更新提示条）。 */
    private val stopTag = LinkedHashMap<View, String>()
    private val tagView = HashMap<String, View>()
    private var navViews: List<View> = emptyList()

    // Hero 事实条 / 自适应字号
    /** vc28：当前 Hero 事实条数据（难度星 / 大卡 / 时长）。 */
    private var heroFacts: HomeContent.HeroFacts? = null
    private var titleFitKey = ""

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private var currentHero: Recipe? = null
    private var savedHeroId: String? = null
    private var shuffleOnLaunch = false
    /** 启动 / 新 Intent 是否要求「焦点停在顶栏当前 tab」（`EXTRA_FOCUS_NAV_TAB = focus_nav_tab`）；冷启动无 extra 默认焦点仍「看做法」。 */
    private var focusNavTabOnLaunch = false
    /** 自动搭配（「一桌菜」）当前结果；今晚菜单非空时首页显示今晚菜单，但仍保留它。 */
    private var autoCombo: TableCombo = TableCombo.EMPTY
    /** 最近聚焦的控件 tag（返回首页 / 重建后恢复焦点）。 */
    private var lastFocusTag: String? = null
    private var lastContentFocusTag: String? = null
    /** 会话级横向行焦点记忆（按行记录最后聚焦的卡片 tag；与跨页 vc59 lastContentFocusTag 独立）。 */
    private val rowFocusMemory = HomeContent.RowFocusMemory()
    private var returningFromTabSwitch = false
    private var suppressingFocusSave = false
    private var pendingRestoreMemory: FocusMemory? = null
    private val focusSaveRunnable = Runnable { persistFocusMemoryNow() }
    private val picker: TonightPicker by lazy { TonightPicker(repo, poolProvider = { repo.homeRecipes() }) }
    private val app: HowToCookApplication get() = application as HowToCookApplication

    // ---------------------------------------------------------------- vc30：冷启动首屏内容就绪（≤2.5s）

    /**
     * vc30：首屏只同步构建「顶栏 + Hero + 一桌菜 + 第 1 个内容行（30 分钟内）」，其余 4 个内容行与今日小技巧在首帧后补齐：
     * - [deferCovers]：首帧前封面只绑占位剪影（不发 Glide 请求），首帧后 [flushDeferredCovers] 统一发起；
     * - [sceneRowsHost] / [sceneRowIndex]：场景行宿主与下一待建行下标（[appendNextSceneRow] 每帧补 1 行）；
     * - [tipReady]：今日小技巧依赖全量 tips（后台 preload 完成后才渲染）；
     * - [fullPreloadStarted]：后台全量解析只启动一次；[afterFrameWorkStarted]：首帧后工作单飞。
     */
    private var deferCovers = true
    private val tableCoverViews = ArrayList<RecipeCoverView>()
    private var sceneRowsHost: LinearLayout? = null
    private var sceneRowPalette: PlaceholderPaletteMap? = null
    private var sceneRowIndex = 0
    /** vc32 G-09：5 个场景行按日期算好的展示菜（跨行去重 + 确定性轮换；同一天幂等）。 */
    private var sceneRowPlan: List<List<Recipe>> = emptyList()
    private var tipReady = false
    private var fullPreloadStarted = false
    private var afterFrameWorkStarted = false
    private var loadRetried = false
    private var bannerUpdating = false
    private var bannerError: String? = null
    /** 本次页面加载时使用的数据包标识（packId:v版本）；回到首页发现数据包已切换则重建页面。 */
    private var loadedPackKey: String? = null
    /** 一桌菜右上药丸当前文案（自动搭配 = 换一桌；今晚菜单 = 清空），提示条同步用。 */
    private var tableActionLabel: String = HomeContent.TABLE_REPLACE_LABEL
    /** 尚未处理的深链 / 面板 actionId（数据加载完成后再落地；onNewIntent 时若未加载完也先存这里）。 */
    private var pendingRoute: DeepLinkRoute? = null

    // ---------------------------------------------------------------- 方向键（几何邻接）

    private val directionKeyListener = View.OnKeyListener { v, keyCode, event ->
        if (event.action != KeyEvent.ACTION_DOWN) return@OnKeyListener false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                moveFocus(v, DIR_DOWN)
                true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                moveFocus(v, DIR_UP)
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                moveFocus(v, DIR_RIGHT)
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                moveFocus(v, DIR_LEFT)
                true
            }
            else -> false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StartupTrace.mark("main_oncreate_begin")
        root = newRoot()
        setContentView(root)
        loadingMark = LoadingMarkView(this, getString(R.string.main_status_loading))
        root.addView(
            loadingMark,
            frameParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, gravity = Gravity.CENTER),
        )
        // 全局焦点监听：① 聚焦控件完整露出（顶栏 52 / 提示条 38 安全区内）；② lastFocusTag + 提示条 OK 文案；
        // ③ vc19 P0-1：焦点落回 Hero 两个按钮（看做法 / 换一道）→ 整块 Hero 回到可视区（滚回顶部 0）；
        // ④ vc19 P1-2：聚焦到内容行第 6–10 张卡（懒绑）时立即补绑封面与左右邻居。
        root.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
            if (newFocus == null) return@addOnGlobalFocusChangeListener
            if (newFocus === heroDetailBtn || newFocus === heroShuffleBtn) scrollHeroToTop()
            bindDishCardNeighborhood(newFocus)
            ensureFocusedVisible(newFocus)
            val tag = stopTag[newFocus] ?: return@addOnGlobalFocusChangeListener
            if (tag != lastFocusTag) {
                lastFocusTag = tag
            }
            rowFocusMemory.record(tag)
            if (HomeContent.isMemoryCardTag(tag)) {
                lastContentFocusTag = tag
                if (!suppressingFocusSave) scheduleSaveFocusMemory()
            }
        }
        savedHeroId = savedInstanceState?.getString(KEY_HERO_ID)
        shuffleOnLaunch = intent?.getBooleanExtra(EXTRA_SHUFFLE, false) == true
        focusNavTabOnLaunch = intent?.getBooleanExtra(EXTRA_FOCUS_NAV_TAB, false) == true
        pendingRoute = resolveIncomingRoute(intent)
        loadData()
        StartupTrace.mark("main_oncreate_end", 0)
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
                ensureFocusedVisible(heroShuffleBtn)
            } else {
                shuffleOnLaunch = true
            }
            return
        }
        // §9 顶栏停留切换配套：外部带 focus_nav_tab=true 进来 → 切回推荐时恢复上次内容焦点（无记忆才落默认）
        if (intent.getBooleanExtra(EXTRA_FOCUS_NAV_TAB, false)) {
            intent.removeExtra(EXTRA_FOCUS_NAV_TAB)
            if (loaded) {
                returningFromTabSwitch = true
            } else {
                focusNavTabOnLaunch = true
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
        // HTC-20261229-RETURN-RECOMMEND-FOCUS：
        // 跨顶部导航 tab（分类/收藏/最近/搜索/设置）切回/返回推荐页时，焦点停在顶栏「推荐」tab（不自动落菜卡/不自动滚到菜卡）；
        // 从详情 / 小技巧按 BACK 返回时（非 tab 切换且当前焦点不在顶栏），按既有记忆恢复原内容卡片。
        val saved = app.userStore.focusMemory(FocusScreens.RECOMMEND)
        val curTag = currentFocus?.let { stopTag[it] }
        val stayOnRecommendNavTab = returningFromTabSwitch || curTag?.startsWith(HomeContent.FOCUS_TAG_NAV_PREFIX) == true
        returningFromTabSwitch = false
        val target = if (stayOnRecommendNavTab) {
            pendingRestoreMemory = null
            null
        } else {
            HomeContent.restoreFocusTag(curTag, lastContentFocusTag ?: saved?.focusTag ?: lastFocusTag)
        }
        refreshClock()
        renderTable()
        // vc30：tips 依赖全量数据，全量就绪（tipReady）前小技巧行留空，不在这里阻塞主线程
        if (tipReady) renderTipRow()
        wireFocus()
        refreshUpdateBanner()
        root.post {
            suppressingFocusSave = true
            try {
                if (stayOnRecommendNavTab) {
                    focusOwnNavTab()
                } else if (saved != null && target == saved.focusTag) {
                    restoreHomeFocusTag(target, saved.scrollX, saved.scrollY)
                    currentFocus?.let { ensureFocusedVisible(it) }
                } else {
                    restoreHomeFocusTag(target)
                    currentFocus?.let { ensureFocusedVisible(it) }
                }
            } finally {
                suppressingFocusSave = false
            }
        }
    }

    override fun onPause() {
        homeScrollAnimator?.cancel()
        rowScrollAnimator?.cancel()
        super.onPause()
        root.removeCallbacks(focusSaveRunnable)
        if (loaded && !suppressingFocusSave) persistFocusMemoryNow()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        currentHero?.let { outState.putString(KEY_HERO_ID, it.id) }
    }

    private fun loadData() {
        // vc30：重置首屏策略状态（数据包重建 / 回退重试时也从头来一遍）
        deferCovers = true
        rowFocusMemory.clear()
        tableCoverViews.clear()
        sceneRowsHost = null
        sceneRowPalette = null
        sceneRowIndex = 0
        afterFrameWorkStarted = false
        StartupTrace.mark("home_loaddata_begin")
        lifecycleScope.launch {
            // vc30：首页只等「首页字段」的轻量索引（data/home-index.json ~235KB，~50ms 级），不等 3MB recipes.json 全量解析
            val ioStart = StartupTrace.nowMs()
            val result = withContext(Dispatchers.IO) {
                runCatching { repo.preloadHome() }.also {
                    StartupTrace.mark("home_io_preload_done", StartupTrace.nowMs() - ioStart)
                }
            }
            result.fold(
                onSuccess = { home ->
                    palettes = home.palettes
                    loaded = true
                    loadedPackKey = packKey(app.activePack)
                    tipReady = home.complete
                    fullPreloadStarted = home.complete
                    logPerf("home_data_ready")
                    val tBuild = StartupTrace.nowMs()
                    buildContent()
                    StartupTrace.mark("phase_build_content", StartupTrace.nowMs() - tBuild)
                    val hero = savedHeroId?.let { repo.homeRecipeById(it) }
                        ?: currentHero
                        ?: (if (shuffleOnLaunch) picker.next(null) else picker.pickForDate(todayKey()))
                    shuffleOnLaunch = false
                    val tHero = StartupTrace.nowMs()
                    if (hero != null) bindHero(hero) else bindEmptyHero()
                    StartupTrace.mark("phase_bind_hero", StartupTrace.nowMs() - tHero)
                    refreshClock()
                    val tTable = StartupTrace.nowMs()
                    renderTable()
                    StartupTrace.mark("phase_render_table", StartupTrace.nowMs() - tTable)
                    // vc30：今日小技巧行依赖 tips（全量数据）——索引路径先留空，后台全量就绪后 startFullCatalogIfNeeded 再渲染
                    if (tipReady) renderTipRow()
                    wireFocus()
                    StartupTrace.mark("home_content_built")
                    // 默认焦点 = Hero 主操作「看做法」（不在顶栏）；若已有焦点记忆则恢复（含延迟场景行）
                    val savedMemory = app.userStore.focusMemory(FocusScreens.RECOMMEND)
                    heroDetailBtn.post {
                        suppressingFocusSave = true
                        try {
                            if (focusNavTabOnLaunch) {
                                focusNavTabOnLaunch = false
                                pendingRestoreMemory = null
                                focusOwnNavTab()
                            } else if (savedMemory != null) {
                                val restored = restoreHomeFocusTag(
                                    savedMemory.focusTag,
                                    savedMemory.scrollX,
                                    savedMemory.scrollY,
                                )
                                if (!restored && savedMemory.focusTag != null) {
                                    pendingRestoreMemory = savedMemory
                                    if (!heroDetailBtn.isFocused) heroDetailBtn.requestFocus()
                                }
                                currentFocus?.let { ensureFocusedVisible(it) }
                            } else {
                                if (!heroDetailBtn.isFocused) heroDetailBtn.requestFocus()
                                currentFocus?.let { ensureFocusedVisible(it) }
                            }
                        } finally {
                            suppressingFocusSave = false
                        }
                    }
                    // 后台检查菜单数据包更新：不阻塞首页显示与操作，失败静默，24h 节流
                    launchUpdateCheck()
                    // 冷启动深链 / 面板 actionId：首页数据就绪后再落地（Back 回首页）
                    consumePendingRoute()
                    // vc30：首屏内容帧绘制后再做延后工作（封面 Glide / 其余内容行 / 后台全量解析）
                    scheduleAfterFirstContentFrame()
                },
                onFailure = { error ->
                    // vc30：快速解析的外部数据包内容损坏 → 回退内置包后重试一次（同旧版 loadActiveRepository 回落语义）
                    val fallback = if (!loadRetried) {
                        loadRetried = true
                        withContext(Dispatchers.IO) { runCatching { app.fallbackFromBrokenActivePack() }.getOrNull() }
                    } else {
                        null
                    }
                    if (fallback != null) {
                        loaded = false
                        loadData()
                    } else {
                        loadingMark.showError(
                            getString(
                                R.string.main_status_failed,
                                error.message ?: error.javaClass.simpleName,
                            ),
                        )
                    }
                },
            )
        }
    }

    // ---------------------------------------------------------------- vc30：首帧后延后工作（封面 / 其余行 / 全量目录）

    /** 首屏关键节点日志（QA 验收：`adb logcat -s HowToCookStartup`；耗时 = 进程启动至今 ms）。 */
    private fun logPerf(stage: String) {
        val elapsed = SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()
        Log.i(PERF_TAG, "$stage sinceProcessStart=${elapsed}ms")
    }

    /**
     * vc30：等首屏内容帧（顶栏 + Hero + 一桌菜 + 30 分钟内首行）真正开始绘制时再排延后工作：
     * - OnPreDraw 里记 `home_content_first_frame` 日志，并 `postOnAnimation` 把延后工作放到下一帧；
     * - 另加 400ms 兜底（极端情况下窗口未走绘制回调时也要继续），由 [afterFrameWorkStarted] 保证只跑一次。
     */
    private fun scheduleAfterFirstContentFrame() {
        StartupTrace.mark("schedule_first_frame_wait", 0)
        val observer = root.viewTreeObserver
        observer.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val current = root.viewTreeObserver
                if (current.isAlive) current.removeOnPreDrawListener(this)
                logPerf("home_content_first_frame")
                root.postOnAnimation { runAfterFirstContentFrameOnce() }
                return true
            }
        })
        root.postDelayed({ runAfterFirstContentFrameOnce() }, FIRST_FRAME_FALLBACK_MS)
    }

    private fun runAfterFirstContentFrameOnce() {
        if (afterFrameWorkStarted || !loaded || isFinishing || isDestroyed) return
        afterFrameWorkStarted = true
        flushDeferredCovers()
        buildDeferredSceneRows()
    }

    /** vc30：首帧后统一发起挂起的封面图片请求（占位剪影已在首帧显示，Glide 解码在后台线程）。 */
    private fun flushDeferredCovers() {
        deferCovers = false
        if (::heroCover.isInitialized) heroCover.startPendingImage()
        tableCoverViews.forEach { it.startPendingImage() }
        dishCardCover.values.forEach { it.startPendingImage() }
    }

    /** vc30：逐帧补齐其余 4 个内容行（每帧 1 行，主线程不长时间卡顿）；补完后启动后台全量解析。 */
    private fun buildDeferredSceneRows() {
        if (isFinishing || isDestroyed) return
        if (!appendNextSceneRow()) {
            wireFocus()
            tryFulfillPendingRestore()
            logPerf("home_deferred_rows_done")
            startFullCatalogIfNeeded()
            return
        }
        wireFocus()
        tryFulfillPendingRestore()
        homeScroll.postOnAnimation { buildDeferredSceneRows() }
    }

    /**
     * vc30：首帧后后台解析全量目录（3MB recipes.json + search-index + tips；双线程并发），完成后渲染今日小技巧行。
     * 不阻塞首屏显示与操作；外部数据包全量解析失败时回退内置包并重建页面。
     */
    private fun startFullCatalogIfNeeded() {
        if (fullPreloadStarted || !loaded) return
        fullPreloadStarted = true
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { repo.preload() }.isSuccess }
            if (isFinishing || isDestroyed) return@launch
            if (!ok) {
                val fallback = withContext(Dispatchers.IO) { runCatching { app.fallbackFromBrokenActivePack() }.getOrNull() }
                if (fallback != null) {
                    recreate()
                    return@launch
                }
            }
            logPerf("home_full_catalog_ready")
            tipReady = true
            renderTipRow()
            wireFocus()
            tryFulfillPendingRestore()
        }
    }

    private fun todayKey(): Int = DeepLinks.dateKey(System.currentTimeMillis())

    // ---------------------------------------------------------------- 深链 / GHCP 面板 actionId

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

    /** 深链落点；未知路由 / 坏参数 → 留在首页不崩溃。 */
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
                heroDetailBtn.post { heroDetailBtn.requestFocus() }
            }
            DeepLinkRoute.Continue -> {
                // 0.5.0 起不再有旧逐步引导模式：旧深链 `howtocooktv://continue` 只保留解析兼容，路由落首页「看做法」
                heroDetailBtn.post { if (!heroDetailBtn.isFocused) heroDetailBtn.requestFocus() }
            }
            is DeepLinkRoute.Category -> {
                // 非法 / 缺失分类 key → 分类页「全部」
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
                // 0.5.0 起不再有旧逐步引导模式：旧深链 `howtocooktv://cook?id=...` 改落对应菜谱详情页
                val recipe = repo.recipeById(route.id)
                if (recipe != null) startActivity(DetailActivity.intent(this, recipe.id))
            }
            is DeepLinkRoute.Search -> {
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

    // ---------------------------------------------------------------- 顶栏导航（WA 的 TopNavBar）

    /** 顶栏 tab 被 OK / 点击选中（焦点移动不触发）：推荐 = 当前页；其余进对应页面。 */
    private fun onNavTabSelected(tab: TopNavTab) {
        when (tab) {
            TopNavTab.RECOMMEND -> Unit
            TopNavTab.CATALOG -> startActivity(CatalogActivity.intent(this, null))
            TopNavTab.FAVORITES -> startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
            TopNavTab.RECENT -> startActivity(CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
            TopNavTab.SEARCH -> startActivity(SearchActivity.intent(this, query = null))
        }
    }

    // ---------------------------------------------------------------- UI 骨架

    private fun buildContent() {
        val tAll = StartupTrace.nowMs()
        root.removeAllViews()

        // 顶栏导航（品牌 + 5 tab + 时间 / 离线 / 齿轮设置）：挂到 root 顶部（topMargin 20 设计 dp、高 32 设计 dp；实底 + 抬升压住滚动内容）
        // §9 顶栏停留切换配套：冷启动（无 extra）autoFocusCurrentTab = false → 默认焦点仍「看做法」；
        // Intent 带 focus_nav_tab=true 时才自动把焦点放到顶栏「推荐」tab。
        val tNav = StartupTrace.nowMs()
        val nav = attachTopNav(
            currentTab = TopNavTab.RECOMMEND,
            onSelect = { tab -> onNavTabSelected(tab) },
            onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
            autoFocusCurrentTab = focusNavTabOnLaunch,
        )
        topNav = nav
        navViews = ArrayList<View>().apply {
            nav?.let { bar -> TopNavTab.entries.forEach { tab -> add(bar.tabView(tab)) } }
            nav?.settingsView()?.let { add(it) }
        }
        refreshClock()
        StartupTrace.mark("build_topnav", StartupTrace.nowMs() - tNav)

        // 内容滚动区：顶栏下（CONTENT_TOP_DP = 52 设计 dp）起，底部让出提示条（38 设计 dp）
        // vc26：用 [HomeScrollView]（屏蔽 ScrollView 自带 requestChildFocus 即时跳滚），视口在顶栏下方干净裁剪（clipChildren/clipToPadding=true）
        val scroll = HomeScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = true
            clipToPadding = true
            isFocusable = false
            isFocusableInTouchMode = false
        }
        homeScroll = scroll
        // 内容容器带 40 设计 dp 左右 padding：vc26 起恢复裁剪（**clipChildren = true**：裁到整页 0..960，子项不许越出页面），
        // 但 **clipToPadding = false** 必须保留：clipToPadding 默认 true 会按「padding 盒」(40..920) 裁子 View，
        // 把 Hero 右出血图切在 920（vc17/vc18 的坑）。外层视口裁剪仍由 ScrollView 负责（0..960 / 52..502，干净裁在顶栏下方）。
        homeContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = false
            setDesignPadding(HomeContent.CONTENT_SIDE_PAD_DP, 0f, HomeContent.CONTENT_SIDE_PAD_DP, 0f)
        }
        // 数据包更新提示条（非模态）：只有发现新版且用户未「稍后」时才显示，位于 Hero 上方
        bannerHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = false
            visibility = View.GONE
        }
        homeContent.addView(bannerHost, linearParams())
        val tHero = StartupTrace.nowMs()
        homeContent.addView(buildHero(), linearParams(top = HomeContent.CONTENT_TOP_GAP_DP))
        StartupTrace.mark("build_hero", StartupTrace.nowMs() - tHero)
        // 第一内容区：一桌菜（标题行 + 3 张横向白卡，renderTable 重建）
        tableHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = false
        }
        homeContent.addView(tableHost, linearParams(top = HomeContent.SECTION_GAP_DP))
        // 第二内容区：按场景找 → 5 个菜谱内容行
        val tScene = StartupTrace.nowMs()
        homeContent.addView(buildSceneRows(), linearParams())
        StartupTrace.mark("build_scene_row1", StartupTrace.nowMs() - tScene)
        // 第三内容区：今日小技巧（低高度一条入口，整条可聚焦）
        tipHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = false
        }
        homeContent.addView(tipHost, linearParams(top = HomeContent.SECTION_GAP_DP))
        homeContent.addView(View(this), linearParams(height = dp(10f)))
        scroll.addView(homeContent)
        root.addView(
            scroll,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                topMargin = dp(TopNavBar.CONTENT_TOP_DP)
                bottomMargin = dp(TvActivity.CONTENT_BOTTOM_MARGIN_DP)
            },
        )

        // 顶栏（实底 + elevation）再次置顶：滚动内容（52 设计 dp 以下才可绘制）永远压在顶栏实底之下
        topNav?.bringToFront()
        wireFocus()
        refreshUpdateBanner()
        StartupTrace.mark("build_content_done", StartupTrace.nowMs() - tAll)
    }

    private fun refreshClock() {
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        topNav?.setClock(HomeContent.clockLine(hour, now.get(Calendar.MINUTE)))
        // vc32 G-15a：时段文案与顶栏同一时间源（跨时段回到首页 / 重建时同步）
        if (::heroKickerText.isInitialized) heroKickerText.text = HomeContent.heroKicker(hour)
    }

    /** 当前本机小时（0–23）：顶栏问候、Hero kicker、一桌菜副标共用同一时间源。 */
    private fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    // ---------------------------------------------------------------- 第一区：Hero（左文右大图）

    private fun buildHero(): FrameLayout {
        val hero = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            minimumHeight = dp(HomeContent.HERO_HEIGHT_DP)
        }
        // vc28 宋韵食帖：右侧纸相框成品图 —— 纸白内衬 5 设计 dp + 1px rule_main + 圆角 3 设计 dp + 阴影 10%；
        // 图 320×180 设计 dp（640×360px）、圆角 1.5 设计 dp；相框右缘对齐内容右缘 920（不再出血屏外）
        val frame = FrameLayout(this).apply {
            background = TvSurfaces.frame(this@MainActivity, HomeContent.HERO_FRAME_RADIUS_DP)
            setDesignPadding(
                HomeContent.HERO_FRAME_PAD_DP,
                HomeContent.HERO_FRAME_PAD_DP,
                HomeContent.HERO_FRAME_PAD_DP,
                HomeContent.HERO_FRAME_PAD_DP,
            )
            clipChildren = true
            clipToPadding = true
        }
        heroCover = RecipeCoverView(this, cornerRadiusDesign = HomeContent.HERO_COVER_RADIUS_DP)
        frame.addView(
            heroCover,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        hero.addView(
            frame,
            FrameLayout.LayoutParams(
                dp(HomeContent.HERO_FRAME_WIDTH_DP),
                dp(HomeContent.HERO_FRAME_HEIGHT_DP),
                Gravity.END or Gravity.TOP,
            ),
        )

        // 左文列：宽 500 设计 dp（1000px），垂直居中
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true
            clipToPadding = false
            setDesignPadding(0f, HomeContent.HERO_TEXT_TOP_PAD_DP, 0f, 0f)
        }
        heroTextColumn = left
        // kicker：朱砂圆点 3.5 设计 dp + 「{早饭/午饭/今晚}吃什么 · 已经替你想好了」无衬线 11 设计 sp（t_2）；vc32 G-15a 按时段
        val kicker = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        kicker.addView(
            View(this).apply { background = Shapes.oval(color(R.color.cinnabar)) },
            LinearLayout.LayoutParams(dp(HomeContent.HERO_KICKER_DOT_DP), dp(HomeContent.HERO_KICKER_DOT_DP)),
        )
        heroKickerText = textView(HomeContent.heroKicker(currentHour()), HomeContent.HERO_KICKER_SP, color(R.color.t_2)).apply {
            gravity = Gravity.CENTER_VERTICAL
            letterSpacing = 0.07f
        }
        kicker.addView(
            heroKickerText,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = HomeContent.HERO_KICKER_GAP_DP),
        )
        kicker.addView(
            textView(HomeContent.HERO_KICKER_SUB, HomeContent.HERO_KICKER_SUB_SP, color(R.color.t_2)).apply {
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 1
                letterSpacing = 0.07f
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 4f),
        )
        kicker.minimumHeight = dp(HomeContent.HERO_KICKER_HEIGHT_DP)
        left.addView(kicker, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))

        // 菜名 Noto Serif SC 700 70 设计 dp（140px）、字距 5 设计 dp、t_1；长名自适应缩到最小 26 设计 sp（不省略）；
        // 右上朱砂印章 seal_shi 27 设计 dp（非焦点 / 不可点 / 无障碍隐藏、不进焦点链），上偏移 13 设计 dp
        heroTitle = textView("", HomeContent.HERO_TITLE_SP, color(R.color.t_1), bold = true).apply {
            maxLines = 1
            gravity = Gravity.CENTER_VERTICAL
            letterSpacing = HomeContent.HERO_TITLE_LETTER_SPACING
            typeface = Fonts.serifBold(this@MainActivity)
        }
        heroTitleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            clipChildren = false
        }
        heroTitleRow.addView(heroTitle, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT))
        heroSeal = ImageView(this).apply {
            id = View.generateViewId()
            setImageResource(R.drawable.seal_shi)
            scaleType = ImageView.ScaleType.FIT_CENTER
            isFocusable = false
            isFocusableInTouchMode = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            contentDescription = null
        }
        heroTitleRow.addView(
            heroSeal,
            linearParams(
                width = dp(HomeContent.HERO_SEAL_SIZE_DP),
                height = dp(HomeContent.HERO_SEAL_SIZE_DP),
                left = HomeContent.HERO_SEAL_GAP_DP,
                top = HomeContent.HERO_SEAL_TOP_DP,
            ),
        )
        left.addView(
            heroTitleRow,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = HomeContent.HERO_TITLE_TOP_DP),
        )

        // 事实条：难度 ★★★★ ｜ 1185 大卡 · 估算 ｜ 约 1 小时（内容由 rebuildHeroFacts 按数据重建）
        heroFactsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true
            clipToPadding = false
        }
        left.addView(
            heroFactsRow,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = HomeContent.HERO_FACT_TOP_DP),
        )

        heroSummary = textView("", HomeContent.HERO_SUMMARY_SP, color(R.color.t_2)).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            // 行高 1.6（CJK 字形行高约 1.3 em → 倍率 1.23）
            setLineSpacing(0f, HomeContent.HERO_SUMMARY_LINE_FACTOR)
            gravity = Gravity.CENTER_VERTICAL
        }
        left.addView(heroSummary, linearParams(top = HomeContent.HERO_SUMMARY_TOP_DP))

        // 按钮：看做法 = 墨 #2A1C12 实底 + #FCF6EA 字；换一道 = 透明 + 1px #C6B292；高 28 设计 dp、圆角 4、字 13 设计 sp 粗体
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true
            clipToPadding = false
        }
        heroDetailBtn = Widgets.primaryPill(this, "看做法", HomeContent.HERO_BUTTON_SP).apply {
            id = View.generateViewId()
            text = "看做法"
            letterSpacing = HomeContent.HERO_BUTTON_LETTER_SPACING
            setDesignPadding(HomeContent.HERO_BUTTON_PAD_H_DP, 0f, HomeContent.HERO_BUTTON_PAD_H_DP, 0f)
        }
        heroShuffleBtn = Widgets.ghostPill(this, "换一道", HomeContent.HERO_BUTTON_SP).apply {
            id = View.generateViewId()
            text = "换一道"
            letterSpacing = HomeContent.HERO_BUTTON_LETTER_SPACING
            setDesignPadding(HomeContent.HERO_BUTTON_PAD_H_DP, 0f, HomeContent.HERO_BUTTON_PAD_H_DP, 0f)
        }
        buttons.addView(
            heroDetailBtn,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(HomeContent.HERO_BUTTON_HEIGHT_DP)),
        )
        buttons.addView(
            heroShuffleBtn,
            linearParams(
                width = ViewGroup.LayoutParams.WRAP_CONTENT,
                height = dp(HomeContent.HERO_BUTTON_HEIGHT_DP),
                left = HomeContent.HERO_BUTTON_GAP_DP,
            ),
        )
        left.addView(buttons, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = HomeContent.HERO_ACTIONS_TOP_DP))

        hero.addView(
            left,
            FrameLayout.LayoutParams(
                dp(HomeContent.HERO_TEXT_WIDTH_DP),
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START or Gravity.CENTER_VERTICAL,
            ),
        )
        left.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val maxWidth = v.width - v.paddingLeft - v.paddingRight
            if (::heroTitle.isInitialized) fitHeroTitle(maxWidth)
        }
        return hero
    }
    private fun bindHero(recipe: Recipe) {
        currentHero = recipe
        heroTitle.text = recipe.name
        titleFitKey = ""
        val maxWidth = heroTextMaxWidth()
        // vc28：菜名右侧固定 27 设计 dp 印章 + 11 设计 dp 间距 → 菜名自适应/实测宽度按「文字列 500 − 38 = 462」计算
        val titleMaxWidth = maxWidth - dp(HomeContent.HERO_SEAL_SIZE_DP + HomeContent.HERO_SEAL_GAP_DP)
        if (titleMaxWidth > 0) {
            fitHeroTitle(titleMaxWidth)
        } else {
            heroTitle.designTextSize(HomeContent.heroTitleSp(recipe.name), HomeContent.HERO_TITLE_MIN_SP)
        }
        rebuildHeroFacts(recipe)
        // 去掉「简介：」前缀并允许 2 行；再过 stripMarkdown 兜底旧外部数据包的 Markdown 链接 / 强调
        heroSummary.text = StepHighlighter.stripMarkdown(recipe.summary).ifBlank { recipe.categoryName }
        // Hero 用大图（covers/full 960×540）+ 按显示尺寸 override（760×356px）解码
        heroCover.bind(
            recipe,
            palettes!!,
            full = true,
            targetWidthPx = dp(HomeContent.HERO_COVER_WIDTH_DP + HomeContent.HERO_COVER_OFFSCREEN_DP),
            targetHeightPx = dp(HomeContent.HERO_COVER_HEIGHT_DP),
            deferImage = deferCovers,
        )
        heroDetailBtn.text = "看做法"
        heroDetailBtn.isEnabled = true
        heroDetailBtn.isFocusable = true
        heroShuffleBtn.text = "换一道"
        heroShuffleBtn.isEnabled = true
        heroShuffleBtn.isFocusable = true
        heroDetailBtn.setOnClickListener { openDetail(recipe) }
        heroShuffleBtn.setOnClickListener {
            val next = picker.next(recipe.id) ?: return@setOnClickListener
            bindHero(next)
            // 换一道后滚回首页顶部，保证新菜名 / 封面完整可见；「一桌菜」的选择保持不变
            scrollHeroToTop()
            toast("换了一道：${next.name}")
        }
        heroDetailBtn.contentDescription = "看做法：${recipe.name}"
        heroShuffleBtn.contentDescription = "换一道"
    }

    private fun heroTextMaxWidth(): Int {
        if (!::heroTextColumn.isInitialized) return 0
        val w = heroTextColumn.width - heroTextColumn.paddingLeft - heroTextColumn.paddingRight
        return if (w > 0) w else 0
    }

    /**
     * Hero 菜名自适应：从 [HomeContent.heroTitleSp]（37 设计 sp 起按文字列 380 − 印章 24 = 356 设计 dp 粗估）开始，
     * 再用真实字宽（含字距）逐 0.5 缩，最小 26 设计 sp → 长菜名（最长 10 字）整行完整显示、不被省略，
     * 右侧 12 设计 dp 印章也不会被挤掉（[maxWidth] 已扣掉印章 + 间距）。
     */
    private fun fitHeroTitle(maxWidth: Int) {
        if (!::heroTitle.isInitialized || maxWidth <= 0) return
        val text = heroTitle.text?.toString().orEmpty()
        if (text.isEmpty()) return
        val key = "$text#$maxWidth"
        if (titleFitKey == key) return
        titleFitKey = key
        var sp = HomeContent.heroTitleSp(text)
        heroTitle.designTextSize(sp, HomeContent.HERO_TITLE_MIN_SP)
        while (sp > HomeContent.HERO_TITLE_MIN_SP && heroTitleWidthPx(text) > maxWidth) {
            sp = (sp - 0.5f).coerceAtLeast(HomeContent.HERO_TITLE_MIN_SP)
            heroTitle.designTextSize(sp, HomeContent.HERO_TITLE_MIN_SP)
        }
    }

    /** 菜名实际像素宽 = paint 实测 + 字距（(n−1) × letterSpacing × textSize）。 */
    private fun heroTitleWidthPx(text: String): Float =
        heroTitle.paint.measureText(text) +
            (text.length - 1).coerceAtLeast(0) * HomeContent.HERO_TITLE_LETTER_SPACING * heroTitle.textSize

    /** 按 [HomeContent.heroFacts] 重建事实条（数字 15 设计 sp/800 + 单位 10 设计 sp + 1px 分隔线；时长 / 热量暖橙）。 */
    /** vc28 Hero 事实条：`难度 ★★★★ ｜ 1185 大卡 · 估算 ｜ 约 1 小时` —— 星朱砂、数字 16 设计 sp 粗体 t_1、其余无衬线 11 设计 sp t_3。 */
    private fun rebuildHeroFacts(recipe: Recipe?) {
        if (!::heroFactsRow.isInitialized) return
        heroFactsRow.removeAllViews()
        val f = if (recipe == null) null else HomeContent.heroFacts(recipe)
        heroFacts = f
        if (f == null) return
        heroFactsRow.addView(factText("难度", HomeContent.HERO_FACT_TEXT_SP, R.color.t_3, bold = false))
        heroFactsRow.addView(
            textView(f.stars, HomeContent.HERO_STARS_SP, color(R.color.cinnabar), bold = true).apply {
                gravity = Gravity.CENTER_VERTICAL
                includeFontPadding = false
                maxLines = 1
                letterSpacing = HomeContent.HERO_STARS_LETTER_SPACING
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = HomeContent.HERO_FACT_GAP_DP),
        )
        f.calories?.let { c ->
            heroFactsRow.addView(factDivider())
            heroFactsRow.addView(factText(c, HomeContent.HERO_FACT_NUM_SP, R.color.t_1, bold = true))
            heroFactsRow.addView(
                factText(f.caloriesUnit, HomeContent.HERO_FACT_TEXT_SP, R.color.t_3, bold = false),
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 3f),
            )
        }
        f.duration?.let { d ->
            heroFactsRow.addView(factDivider())
            heroFactsRow.addView(factText(d, HomeContent.HERO_FACT_TEXT_SP, R.color.t_3, bold = false))
        }
    }

    /** 事实条文字（无衬线；数字可粗体）。 */
    private fun factText(text: String, sp: Float, colorRes: Int, bold: Boolean): TextView =
        textView(text, sp, color(colorRes), bold = bold).apply {
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = false
            maxLines = 1
        }

    /** 事实条分隔线：1px × 11 设计 dp（rule_main），左右各 9 设计 dp。 */
    private fun factDivider(): View = View(this).apply {
        setBackgroundColor(color(R.color.rule_main))
        layoutParams = LinearLayout.LayoutParams(TvRadii.hairlinePx(), dp(HomeContent.HERO_FACT_DIVIDER_H_DP)).apply {
            leftMargin = dp(HomeContent.HERO_FACT_DIVIDER_SIDE_DP)
            rightMargin = dp(HomeContent.HERO_FACT_DIVIDER_SIDE_DP)
            gravity = Gravity.CENTER_VERTICAL
        }
    }
    /** Hero 事实条自适应：三项合并超宽时只缩数字（15 → 最小 10.5 设计 sp，单位固定 10），三项都不截断。 */
    /** 空数据包时的 Hero 兜底：按钮禁用并给出明确文案（不留「点了没反应」的死按钮）。 */
    private fun bindEmptyHero() {
        currentHero = null
        heroTitle.text = "暂无菜谱"
        heroTitle.designTextSize(HomeContent.HERO_TITLE_SP, HomeContent.HERO_TITLE_MIN_SP)
        titleFitKey = ""
        rebuildHeroFacts(null)
        heroSummary.text = "当前数据包没有菜谱 · 可在设置里检查菜单更新"
        heroDetailBtn.text = "暂无菜谱"
        heroDetailBtn.isEnabled = false
        heroDetailBtn.isFocusable = false
        heroDetailBtn.setOnClickListener(null)
        heroShuffleBtn.isEnabled = false
        heroShuffleBtn.isFocusable = false
        heroShuffleBtn.setOnClickListener(null)
        heroDetailBtn.contentDescription = "暂无菜谱"
        heroShuffleBtn.contentDescription = "暂无菜谱"
        heroCover.bind(Recipe(id = "empty", name = "暂无菜谱"), palettes ?: return, full = true)
    }

    /** 把首页纵向滚动回到顶部（Hero 完整可见）；焦点保持在触发控件。 */
    private fun scrollHeroToTop() {
        if (!::homeScroll.isInitialized) return
        homeScroll.post { homeScroll.scrollTo(0, 0) }
    }

    // ---------------------------------------------------------------- 第二区：一桌菜（3 张横向白卡）

    /**
     * 区块标题行（一桌菜）：暖橙竖条 + 标题 800 + 副标题弱文字 + 蒜头小插图 + 弹性空白 + 碗小插图 + 右侧药丸。
     * 基线对齐：只有竖条 / 插图 / 药丸用 CENTER_VERTICAL，标题与副标题走 LinearLayout 默认基线对齐。
     */
    /**
     * vc28 区块头（宋韵食帖 ⑤）：朱砂序号 壹/贰/叁…（serifBold 16 设计 dp）+ 0.5 设计 dp 竖杠（cinnabar_soft）
     * + 标题 serifSemiBold 20 设计 dp（字距 1 设计 dp）+ 副标题无衬线 10.5 设计 dp + 细双线拉通（TvSurfaces.doubleRuleH）
     * + 右侧小按钮（换一桌 / 清空 / 全部 N 道 ›；高 22 设计 dp、圆角 3、1px #D3C1A6）。
     */
    private fun sectionHead(ordinal: Int, title: String, sub: String?, trailing: View?): LinearLayout {
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true
            minimumHeight = dp(HomeContent.SECTION_HEAD_HEIGHT_DP)
        }
        head.addView(
            textView(HomeContent.sectionOrdinal(ordinal), HomeContent.SECTION_ORD_SP, color(R.color.cinnabar), bold = true).apply {
                typeface = Fonts.serifBold(this@MainActivity)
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
                typeface = Fonts.serifSemiBold(this@MainActivity)
                letterSpacing = HomeContent.SECTION_TITLE_LETTER_SPACING
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 1
                TextMetrics.applySafeTitle(this)
            },
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        if (!sub.isNullOrBlank()) {
            head.addView(
                textView(sub, HomeContent.SECTION_SUB_SP, color(R.color.t_3)).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    includeFontPadding = true
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = HomeContent.SECTION_SUB_GAP_DP),
            )
        }
        head.addView(
            View(this).apply { background = TvSurfaces.doubleRuleH(this@MainActivity) },
            LinearLayout.LayoutParams(0, dp(HomeContent.SECTION_RULE_H_DP)).apply {
                weight = 1f
                leftMargin = dp(HomeContent.SECTION_RULE_SIDE_DP)
                rightMargin = dp(HomeContent.SECTION_RULE_SIDE_DP)
                gravity = Gravity.CENTER_VERTICAL
            },
        )
        if (trailing != null) {
            head.addView(
                trailing,
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(HomeContent.SECTION_MINI_HEIGHT_DP)),
            )
        }
        return head
    }

    /** vc28 区块头右侧小按钮：半透明纸白 + 1px #D3C1A6 + 圆角 3 设计 dp；聚焦暖杏淡底 + 柔晕 + 3px 焦点环（不放大）。 */
    private fun miniButton(text: String): TextView {
        val bg = color(R.color.btn_small_bg)
        val line = color(R.color.btn_small_line)
        return textView(text, HomeContent.SECTION_MINI_SP, color(R.color.t_2)).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setDesignPadding(HomeContent.SECTION_MINI_PAD_H_DP, 0f, HomeContent.SECTION_MINI_PAD_H_DP, 0f)
            background = FocusVisual.buttonStates(
                context = this@MainActivity,
                tier = FocusTier.SMALL,
                radiusDesign = HomeContent.SECTION_MINI_RADIUS_DP,
                normalBg = bg,
                normalStroke = line,
                focusedBg = color(R.color.paper_frame),
            )
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = false
        }
    }

    /** 一桌菜 / 今晚菜单区块头（序号 壹）：标题 + 副标题 + 细双线 + 右侧动作（换一桌 / 清空）。 */
    private fun buildTableHead(title: String, sub: String, trailing: View): LinearLayout =
        sectionHead(0, title, sub, trailing)

    /** 内容行区块头（序号 贰…陆）：标题 + 「N 道 · blurb」+ 细双线（无右侧全部按钮）。 */
    private fun buildRowHead(scene: HomeScene, ordinal: Int, countLabel: String): LinearLayout =
        sectionHead(ordinal, scene.title, "$countLabel ${HomeContent.sceneBlurb(scene.blurb)}", null)
    /** 自动搭配：首次（或换一桌 force=true）按 hero 排除当前 Hero；「换一道」不影响已选好的一桌。 */
    private fun ensureAutoCombo(force: Boolean = false): TableCombo {
        if (!force && autoCombo.size > 0) return autoCombo
        autoCombo = TableComboPicker.pick(
            recipes = repo.homeRecipes(),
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
        tableCoverViews.clear()
        tableActionView = null

        val uids = store.tonightMenuUids()
        val tonight = uids.isNotEmpty()
        val modeFlag = if (tonight) 1 else 0

        // 区块头（壹 | 一桌菜 · {早饭/午饭/今晚}搭配 · 一荤一素一汤，刚刚好 —— 换一桌 / 清空；vc32 G-15a 按时段）
        val actionLabel = if (tonight) HomeContent.TONIGHT_CLEAR_LABEL else HomeContent.TABLE_REPLACE_LABEL
        tableActionLabel = actionLabel
        val action = miniButton(actionLabel).apply {
            id = View.generateViewId()
            contentDescription = actionLabel
            setOnClickListener {
                if (tonight) {
                    confirmClearTonight()
                } else {
                    ensureAutoCombo(force = true)
                    renderTable()
                    wireFocus()
                    tableActionView?.requestFocus()
                }
            }
        }
        tableActionView = action
        tableHost.addView(
            buildTableHead(
                title = HomeContent.tableTitle(modeFlag),
                sub = HomeContent.tableSubtitle(modeFlag, currentHour()),
                trailing = action,
            ),
            linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                val trim = dp(HomeContent.SECTION_HEAD_TRIM_V_DP)
                topMargin = -trim
                bottomMargin = -trim
            },
        )

        val dishes: List<TableDish> = if (tonight) {
            HomeContent.tonightDishes(repo.homeRecipesByUids(uids))
        } else {
            ensureAutoCombo().dishes
        }.take(HomeContent.TONIGHT_MENU_VISIBLE)

        if (dishes.isEmpty()) {
            // 空数据包 / 无搭配：一张同高的占位纸卡
            val empty = TextView(this).apply {
                text = HomeContent.TABLE_EMPTY_TEXT
                setTextColor(color(R.color.t_3))
                designTextSize(HomeContent.TABLE_SUB_SP, 10f)
                gravity = Gravity.CENTER_VERTICAL
                setDesignPadding(HomeContent.TABLE_CARD_PAD_H_DP, 0f, HomeContent.TABLE_CARD_PAD_H_DP, 0f)
                background = TvSurfaces.card(this@MainActivity, HomeContent.TABLE_CARD_RADIUS_DP)
            }
            tableHost.addView(
                empty,
                linearParams(height = dp(HomeContent.TABLE_CARD_HEIGHT_DP), top = HomeContent.TABLE_ROW_TOP_DP),
            )
            return
        }

        // 一排 3 张横向纸卡：等宽（weight 1 等分 880 − 间距 14×2）、高 52 设计 dp、圆角 4
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = true
            clipToPadding = false
        }
        for (index in 0 until HomeContent.TONIGHT_MENU_VISIBLE) {
            val marginLeft = if (index == 0) 0f else HomeContent.TABLE_ROW_GAP_DP
            val dish = dishes.getOrNull(index)
            if (dish == null) {
                row.addView(
                    View(this),
                    linearParams(width = 0, height = dp(HomeContent.TABLE_CARD_HEIGHT_DP), left = marginLeft)
                        .apply { weight = 1f },
                )
                continue
            }
            val card = FocusableCardView(
                this,
                cornerRadiusDesign = HomeContent.TABLE_CARD_RADIUS_DP,
                focusedScale = TvRadii.FOCUS_SCALE,
            ).apply {
                id = View.generateViewId()
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = true
                clipToPadding = false
                background = TvSurfaces.card(this@MainActivity, HomeContent.TABLE_CARD_RADIUS_DP)
                setDesignPadding(
                    HomeContent.TABLE_CARD_PAD_H_DP,
                    HomeContent.TABLE_CARD_PAD_V_DP,
                    HomeContent.TABLE_CARD_PAD_H_DP,
                    HomeContent.TABLE_CARD_PAD_V_DP,
                )
                contentDescription = "${dish.recipe.name}，${HomeContent.tableItemSub(dish.label, dish.recipe.estimatedMinutes)}"
                setOnClickListener { openDetail(dish.recipe) }
            }
            // 缩略图 70×40 圆角 2.5 设计 dp + 1px rule_weak；图 480×270 缩略图按显示尺寸 override（140×80px）
            val thumb = FrameLayout(this).apply {
                background = Shapes.roundRect(
                    color(R.color.paper_frame),
                    UiScale.dpf(HomeContent.TABLE_COVER_RADIUS_DP),
                    color(R.color.rule_weak),
                    TvRadii.hairlinePx(),
                )
                clipChildren = true
                clipToPadding = true
            }
            val cover = RecipeCoverView(this, cornerRadiusDesign = HomeContent.TABLE_COVER_RADIUS_DP).apply {
                bind(
                    dish.recipe,
                    paletteMap,
                    full = false,
                    targetWidthPx = dp(HomeContent.TABLE_COVER_WIDTH_DP),
                    targetHeightPx = dp(HomeContent.TABLE_COVER_HEIGHT_DP),
                    deferImage = deferCovers,
                )
            }
            tableCoverViews.add(cover)
            thumb.addView(cover, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            card.addView(
                thumb,
                LinearLayout.LayoutParams(dp(HomeContent.TABLE_COVER_WIDTH_DP), dp(HomeContent.TABLE_COVER_HEIGHT_DP)),
            )
            // 右端水彩分类图标（42 设计 dp；荤 huncai / 素 sucai / 汤 tangzhou；非焦点、无障碍隐藏）
            val iconRes = when (HomeContent.tableIconKey(dish.label)) {
                "huncai" -> R.drawable.ic_cat_huncai
                "sucai" -> R.drawable.ic_cat_sucai
                "tangzhou" -> R.drawable.ic_cat_tangzhou
                else -> 0
            }
            // 信息列：菜名（Noto Serif SC 600 15 设计 dp，长名自动缩号；单行 END 兜底）+ [朱砂细框标签 荤/素/汤 + 时间 10]
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                clipToPadding = true
            }
            info.addView(
                textView(dish.recipe.name, HomeContent.TABLE_NAME_SP, color(R.color.t_1), bold = true).apply {
                    typeface = Fonts.serifSemiBold(this@MainActivity)
                    letterSpacing = HomeContent.TABLE_NAME_LETTER_SPACING
                    maxLines = HomeContent.TABLE_NAME_LINES
                    ellipsize = TextUtils.TruncateAt.END
                    // vc29：一桌菜卡名可用宽 139（有水彩图标）→ 9–10 字长名缩号到 13~14.5 设计 sp 完整显示，不出「…」
                    designTextSize(
                        HomeContent.cardNameSp(
                            dish.recipe.name,
                            HomeContent.tableNameWidthDp(iconRes != 0),
                            HomeContent.TABLE_NAME_SP,
                            12f,
                            HomeContent.TABLE_NAME_LETTER_SPACING,
                        ),
                        12f,
                    )
                },
                linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT),
            )
            val meta = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = false
                clipToPadding = true
            }
            meta.addView(
                textView(dish.label, HomeContent.TABLE_TAG_SP, color(R.color.cinnabar), bold = true).apply {
                    gravity = Gravity.CENTER
                    background = TvSurfaces.chipTag(this@MainActivity)
                    setDesignPadding(
                        HomeContent.TABLE_TAG_PAD_H_DP,
                        HomeContent.TABLE_TAG_PAD_V_DP,
                        HomeContent.TABLE_TAG_PAD_H_DP,
                        HomeContent.TABLE_TAG_PAD_V_DP,
                    )
                },
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = ViewGroup.LayoutParams.WRAP_CONTENT),
            )
            val timeText = HomeContent.tableTimeLabel(dish.recipe.estimatedMinutes)
            if (timeText.isNotEmpty()) {
                meta.addView(
                    textView(timeText, HomeContent.TABLE_SUB_SP, color(R.color.t_3)).apply { maxLines = 1 },
                    linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = HomeContent.TABLE_TAG_GAP_DP),
                )
            }
            info.addView(meta, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = HomeContent.TABLE_NAME_TOP_DP))
            card.addView(
                info,
                linearParams(width = 0, left = HomeContent.TABLE_COVER_GAP_DP).apply { weight = 1f },
            )
            if (iconRes != 0) {
                card.addView(
                    ImageView(this).apply {
                        setImageResource(iconRes)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        isFocusable = false
                        isFocusableInTouchMode = false
                        isClickable = false
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        contentDescription = null
                    },
                    linearParams(
                        width = dp(HomeContent.TABLE_ICON_SIZE_DP),
                        height = dp(HomeContent.TABLE_ICON_SIZE_DP),
                        left = HomeContent.TABLE_TAG_GAP_DP,
                    ),
                )
            }
            row.addView(
                card,
                linearParams(width = 0, height = dp(HomeContent.TABLE_CARD_HEIGHT_DP), left = marginLeft)
                    .apply { weight = 1f },
            )
            tableItemViews.add(card)
        }
        tableHost.addView(row, linearParams(top = HomeContent.TABLE_ROW_TOP_DP))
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
                root.post { if (currentFocus == null) focusHomeDefault() }
                toast("已清空今晚菜单")
            },
        ).show()
    }

    // ---------------------------------------------------------------- 第三区：按场景找（5 个菜谱内容行）

    /**
     * 按场景找（5 个内容行）容器：vc30 首屏只同步构建第 1 行（「30 分钟内」），
     * 其余 4 行由首帧后逐帧调用的 [appendNextSceneRow] 补齐（每帧 1 行，冷启动首屏不等全部 50 张卡）。
     */
    private fun buildSceneRows(): LinearLayout {
        val host = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = false
        }
        val paletteMap = palettes ?: return host
        dishCardCover.clear()
        dishCardRecipe.clear()
        boundDishCards.clear()
        dishCardViews.clear()
        dishStops.clear()
        dishRowNeighbors.clear()
        sceneRowsHost = host
        sceneRowPalette = paletteMap
        sceneRowIndex = 0
        // vc32 G-09：一次算好 5 行的展示菜（跨行去重 + 按日期确定性轮换；同一天结果稳定、次日变化）
        sceneRowPlan = HomeContent.sceneRowRecipes(repo.homeRecipes(), todayKey())
        appendNextSceneRow()
        return host
    }

    /**
     * vc30：构建下一个场景内容行（区块头 + 一排最多 10 张卡 + 行内横向滚动懒绑）。
     * @return 是否还有后续场景行待构建（false = 5 行已全部构完 / 无调色板）
     */
    private fun appendNextSceneRow(): Boolean {
        val host = sceneRowsHost ?: return false
        val paletteMap = sceneRowPalette ?: return false
        val scenes = HomeContent.scenes()
        val sceneIndex = sceneRowIndex
        if (sceneIndex >= scenes.size) return false
        val scene = scenes[sceneIndex]
        sceneRowIndex = sceneIndex + 1
        val all = repo.homeRecipes()
        val allMatches = HomeContent.sceneRecipes(all, scene)
        // vc32 G-09：用跨行去重 + 日期轮换后的行数据（去重后不够 10 张时按实际张数排卡，仍保证一屏 ≥ 5 张不空卡）
        val recipes = sceneRowPlan.getOrNull(sceneIndex) ?: allMatches.take(HomeContent.DISH_ROW_MAX_ITEMS)
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // vc26：取消放大后 section 无溢出子项 → 恢复裁剪（行与标题不许越出本区 40..920）
            clipChildren = true
            clipToPadding = false
        }
        section.addView(
            buildRowHead(
                scene = scene,
                ordinal = sceneIndex + 1,
                countLabel = HomeContent.sceneCountLabel(allMatches.size),
            ),
            linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                val trim = dp(HomeContent.SECTION_HEAD_TRIM_V_DP)
                topMargin = -trim
                bottomMargin = -trim
            },
        )
        // 行内横向滚动：一屏正好等宽铺满 5 张卡（卡宽 168.8 + 间距 9 = 880），左右键移动时该行自动滚动。
        // vc21b 取消放大 + vc26 恢复裁剪：hsv 走正常边距（左右 0，随 homeContent 的 40 设计 dp page inset；上下 3 设计 dp 呼吸位），
        // **clipChildren = true**（裁在内容盒 40..920：行内卡片与文字不再越出本行画到相邻行 / 顶栏下；首卡无放大、环内探在卡内 → 不会被裁）。
        val rowPadV = dp(HomeContent.DISH_ROW_PAD_V_DP)
        val hsv = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFocusable = false
            isFocusableInTouchMode = false
            clipToPadding = false
            clipChildren = true
            setPadding(0, rowPadV, 0, rowPadV)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = true
            clipToPadding = false
        }
        val rowCards = ArrayList<View>()
        recipes.forEachIndexed { index, recipe ->
            val tag = HomeContent.dishTag(scene.key, index)
            val card = buildDishCard(recipe, paletteMap)
            row.addView(
                card,
                linearParams(
                    width = dp(HomeContent.DISH_CARD_WIDTH_DP),
                    height = ViewGroup.LayoutParams.WRAP_CONTENT,
                    left = if (index == 0) 0f else HomeContent.DISH_ROW_GAP_DP,
                ),
            )
            rowCards.add(card)
            dishCardViews.add(card)
            dishStops.add(card to tag)
            // vc19 P1-2 分批加载：首帧只绑每行前 5 张（一屏可见），第 6–10 张等行滚动 / 聚焦时再绑
            if (HomeContent.shouldPreloadDish(index)) bindDishCard(card)
        }
        rowCards.forEachIndexed { index, card ->
            dishRowNeighbors[card] = Pair(rowCards.getOrNull(index - 1), rowCards.getOrNull(index + 1))
        }
        // 行内横向滚动 → 懒绑新进入视口的卡（含 +1 张预取）
        hsv.setOnScrollChangeListener { _, scrollX, _, _, _ ->
            val upTo = HomeContent.dishRowBindUpTo(scrollX / UiScale.dpf(1f))
            for (i in 0 until minOf(upTo, rowCards.size)) bindDishCard(rowCards[i])
        }
        hsv.addView(
            row,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        section.addView(hsv, linearParams(top = HomeContent.DISH_ROW_TOP_DP))
        host.addView(section, linearParams(top = HomeContent.SECTION_GAP_DP))
        return sceneRowIndex < scenes.size
    }

    /**
     * 懒绑一张内容行菜品卡的封面（P1-2 分批加载）：只绑一次；按显示尺寸 override（338×172px）解 480×270 缩略图。
     * 第 1–5 张在 build 时绑；第 6–10 张在行滚动 / 聚焦到该卡（或其相邻卡）时再绑。
     */
    private fun bindDishCard(card: View) {
        if (!boundDishCards.add(card)) return
        val cover = dishCardCover[card] ?: return
        val recipe = dishCardRecipe[card] ?: return
        val paletteMap = palettes ?: return
        cover.bind(
            recipe,
            paletteMap,
            full = false,
            targetWidthPx = dp(HomeContent.DISH_CARD_WIDTH_DP),
            targetHeightPx = dp(HomeContent.DISH_COVER_HEIGHT_DP),
            deferImage = deferCovers,
        )
    }

    /** 聚焦 / 移动焦点前：绑定该菜品卡（懒绑）以及行内左右相邻卡（预取）。 */
    private fun bindDishCardNeighborhood(card: View?) {
        if (card == null || !dishCardRecipe.containsKey(card)) return
        bindDishCard(card)
        dishRowNeighbors[card]?.let { (left, right) ->
            left?.let { bindDishCard(it) }
            right?.let { bindDishCard(it) }
        }
    }

    /** 一张内容行菜品卡：16:9 横图（高 86 设计 dp，圆角 8）+ 菜名 11 设计 sp + `约 X 分钟 · 难度 ★★` 9 设计 sp。 */
    /**
     * vc28 网格卡（宋韵食帖）：封面 16:9 高 84 设计 dp（圆角 3、1px rule_card + 轻阴影）+ 下方**无卡底**：
     * 菜名 Noto Serif SC 600 15 设计 dp（单行截断）+ meta 无衬线 10 设计 dp（难度星朱砂）。
     * 文字左右 9 / 底 9 设计 dp：焦点环（内探 5）不压字。
     */
    private fun buildDishCard(recipe: Recipe, paletteMap: PlaceholderPaletteMap): View {
        val card = FocusableCardView(
            this,
            cornerRadiusDesign = HomeContent.DISH_CARD_RADIUS_DP,
            focusedScale = TvRadii.FOCUS_SCALE,
        ).apply {
            id = View.generateViewId()
            orientation = LinearLayout.VERTICAL
            clipChildren = true
            clipToPadding = false
            isClickable = true
            contentDescription = "${recipe.name}，${HomeContent.dishMeta(recipe)}"
            setDesignPadding(0f, 0f, 0f, HomeContent.DISH_CARD_PAD_BOTTOM_DP)
            setOnClickListener { openDetail(recipe) }
        }
        val coverFrame = FrameLayout(this).apply {
            background = TvSurfaces.card(this@MainActivity, HomeContent.DISH_COVER_RADIUS_DP)
            clipChildren = true
            clipToPadding = true
        }
        val cover = RecipeCoverView(this, cornerRadiusDesign = HomeContent.DISH_COVER_RADIUS_DP)
        dishCardCover[card] = cover
        dishCardRecipe[card] = recipe
        coverFrame.addView(cover, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        card.addView(coverFrame, linearParams(height = dp(HomeContent.DISH_COVER_HEIGHT_DP)))
        val textPadH = HomeContent.DISH_TEXT_PAD_H_DP
        card.addView(
            textView(recipe.name, HomeContent.DISH_NAME_SP, color(R.color.t_1), bold = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                typeface = Fonts.serifSemiBold(this@MainActivity)
                letterSpacing = HomeContent.DISH_NAME_LETTER_SPACING
                // vc29：9–10 字长名自动缩号（15 → 最小 12 设计 sp）完整显示，不出现「…」半截；仍超宽才 END 兜底
                designTextSize(
                    HomeContent.cardNameSp(
                        recipe.name,
                        HomeContent.DISH_TEXT_WIDTH_DP,
                        HomeContent.DISH_NAME_SP,
                        12f,
                        HomeContent.DISH_NAME_LETTER_SPACING,
                    ),
                    12f,
                )
                TextMetrics.applySafeTitle(this)
                setDesignPadding(textPadH, 0f, textPadH, 0f)
            },
            linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT).apply {
                topMargin = -dp(-HomeContent.DISH_NAME_TOP_DP)
            },
        )
        // vc29：meta 用紧凑式（长时长「约 2 小时 30 分钟」→「约 150 分钟」），10 设计 sp 全部放得进 147.2 不截断
        val metaText = HomeContent.dishMeta(recipe)
        card.addView(
            textView(metaText, HomeContent.DISH_SUB_SP, color(R.color.t_3)).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                // vc32 G-03：难度星全部染朱砂（公共助手 MetaStars.tintStars，每颗 ★ 独立 span → N 颗全着色，不再前灰后红）
                setText(MetaStars.tintStars(this@MainActivity, metaText))
                setDesignPadding(textPadH, 0f, textPadH, 0f)
            },
            linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT).apply {
                topMargin = -dp(-HomeContent.DISH_SUB_TOP_DP)
            },
        )
        return card
    }

    private fun openDetail(recipe: Recipe) {
        startActivity(DetailActivity.intent(this, recipe.id))
    }

    // ---------------------------------------------------------------- 第四区：今日小技巧（低高度一条入口）

    /** vc28 第四区「今日小技巧」：区块头（柒 | 今日小技巧 + 细双线）+ 纸卡引文条（圆角 4 / paper_card / 1px rule_card + 轻阴影）。 */
    private fun renderTipRow() {
        if (!::tipHost.isInitialized || !tipReady) return
        tipHost.removeAllViews()
        tipRowView = null
        tipHost.addView(
            sectionHead(6, "今日小技巧", null, null),
            linearParams(height = ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                val trim = dp(HomeContent.SECTION_HEAD_TRIM_V_DP)
                topMargin = -trim
                bottomMargin = -trim
            },
        )
        val tip = TipOfDay.pickToday(repo.tips())
        if (tip == null) {
            val placeholder = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = TvSurfaces.tip(this@MainActivity, HomeContent.TABLE_CARD_RADIUS_DP)
                setDesignPadding(HomeContent.TIP_PAD_H_DP, 0f, HomeContent.TIP_PAD_H_DP, 0f)
            }
            placeholder.addView(textView("暂无小技巧", 12.5f, color(R.color.t_2)))
            tipHost.addView(
                placeholder,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(HomeContent.TIP_ROW_HEIGHT_DP)).apply {
                    topMargin = dp(HomeContent.TABLE_ROW_TOP_DP)
                },
            )
            return
        }
        val row = FocusableCardView(this, cornerRadiusDesign = HomeContent.TABLE_CARD_RADIUS_DP, focusedScale = 1.0f).apply {
            id = View.generateViewId()
            background = TvSurfaces.tip(this@MainActivity, HomeContent.TABLE_CARD_RADIUS_DP)
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = true
            isClickable = true
            minimumHeight = dp(HomeContent.TIP_ROW_HEIGHT_DP)
            setDesignPadding(HomeContent.TIP_PAD_H_DP, 5f, HomeContent.TIP_PAD_H_DP, 5f)
            contentDescription = "今日小技巧：${TipFormatter.cleanInline(tip.title)}"
            setOnClickListener { startActivity(TipActivity.intent(this@MainActivity, tip.id)) }
        }
        // 引文感：左侧 1 设计 dp 朱砂竖条
        row.addView(
            View(this).apply { setBackgroundColor(color(R.color.cinnabar_soft)) },
            LinearLayout.LayoutParams(TvRadii.hairlinePx(), dp(26f)).apply { rightMargin = dp(9f) },
        )
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = true
        }
        val tipTitle = TipFormatter.cleanInline(tip.title)
        val tipSummary = HomeContent.tipSummary(tip)
        textCol.addView(
            textView(HomeContent.tipKicker(tip.readMinutes), HomeContent.TIP_KICKER_SP, color(R.color.t_3)).apply {
                maxLines = 1
            },
        )
        textCol.addView(
            textView(tipTitle, HomeContent.TIP_TITLE_SP, color(R.color.t_1), bold = true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                // vc32 G-15c：小技巧标题回到宋体 600（16–18 设计 sp）
                typeface = Fonts.serifSemiBold(this@MainActivity)
                TextMetrics.applySafeTitle(this)
            },
            linearParams(top = 1f),
        )
        if (tipSummary.isNotEmpty()) {
            // vc32 G-15c：通栏卡补 1 行摘要（tips 副信息 / 正文首句，单行截断），不再 85% 空白
            textCol.addView(
                textView(tipSummary, HomeContent.TIP_SUMMARY_SP, color(R.color.t_3)).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                linearParams(top = HomeContent.TIP_SUMMARY_TOP_DP),
            )
        }
        row.addView(textCol, linearParams(width = 0).apply { weight = 1f })
        val link = Widgets.ghostPill(this, "查看技巧 ›", HomeContent.TIP_ACTION_SP).apply {
            gravity = Gravity.CENTER
            setDesignPadding(11f, 0f, 11f, 0f)
            isFocusable = false
            isClickable = false
        }
        row.addView(
            link,
            linearParams(
                width = ViewGroup.LayoutParams.WRAP_CONTENT,
                height = dp(HomeContent.TIP_ACTION_HEIGHT_DP),
                left = 12f,
            ),
        )
        tipHost.addView(
            row,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(HomeContent.TABLE_ROW_TOP_DP)
            },
        )
        tipRowView = row
    }
    // ---------------------------------------------------------------- 焦点注册 / 几何邻接 / 提示条

    /** 注册一个可聚焦控件（提示条 / 恢复焦点 / 方向键都用 tag 识别它）。 */
    private fun registerStop(v: View, tag: String) {
        stopTag[v] = tag
        tagView[tag] = v
        v.setOnKeyListener(directionKeyListener)
    }

    /** 主内容区的可聚焦控件（Hero 按钮、一桌菜药丸与 3 张卡、内容行菜品卡、小技巧、更新提示条按钮）。 */
    private fun collectContentStops(): List<View> {
        val list = ArrayList<View>()
        bannerButtons.forEach { list.add(it) }
        list.add(heroDetailBtn)
        list.add(heroShuffleBtn)
        tableActionView?.let { list.add(it) }
        tableItemViews.forEach { list.add(it) }
        dishCardViews.forEach { list.add(it) }
        tipRowView?.let { list.add(it) }
        return list
    }

    /** 更新提示条可见时，它的第一个按钮（Hero ↑ 落这里，而不是顶栏）。 */
    private fun bannerFirstButton(): View? =
        if (bannerHost.visibility == View.VISIBLE) bannerButtons.firstOrNull() else null

    /**
     * 视图在窗口中的**布局**矩形（所有控件同一坐标系）：沿父链累加 left/top、逐级减去父容器 scrollX/scrollY。
     *
     * 不用 `getLocationInWindow`：它会把视图自身可能存在的 scale 矩阵算进去，而本函数的 rect 宽高用的是
     * 未缩放的 `width/height` → 聚焦瞬间会得到「偏移且偏小 ~5 设计 dp」的矩形（vc17 实测：聚焦卡底部被提示条切半行）。
     * 改为纯布局矩形后保持稳定；vc21b 起全站取消焦点放大（FOCUS_SCALE = 1.0），[focusedVisualRect] 的外扩恒为 0。
     */
    private fun rectInWindow(v: View): HomeContent.FocusRect? {
        if (v.width <= 0 || v.height <= 0 || !v.isShown) return null
        var x = 0f
        var y = 0f
        var cur: View? = v
        while (cur != null) {
            x += cur.left
            y += cur.top
            val p = cur.parent
            if (p is View) {
                x -= p.scrollX
                y -= p.scrollY
                cur = p
            } else {
                cur = null
            }
        }
        return HomeContent.FocusRect(x, y, x + v.width, y + v.height)
    }

    /**
     * 聚焦元素的**可视**矩形：布局矩形按 [FOCUS_SCALE_MAX]（= `TvRadii.FOCUS_SCALE`，vc21b 起 = **1.0**，全站取消放大）
     * 四周外扩 `尺寸 × (FOCUS_SCALE − 1) / 2` = **0**（焦点环 / 暖光在 [FocusableCardView] 里是内探绘制，
     * 已含在 bounds 内，不再另加）。「聚焦元素必须完整露出」一律用这个矩形判定（含首/末列横向、顶部顶栏下缘、底部提示条上缘）。
     */
    private fun focusedVisualRect(v: View): HomeContent.FocusRect? {
        val r = rectInWindow(v) ?: return null
        val dx = HomeContent.focusOverflowDp(r.width, FOCUS_SCALE_MAX)
        val dy = HomeContent.focusOverflowDp(r.height, FOCUS_SCALE_MAX)
        return HomeContent.FocusRect(r.left - dx, r.top - dy, r.right + dx, r.bottom + dy)
    }

    /** `v` 是否在首页滚动容器 `homeScroll` 内（顶栏 / 提示条等滚动区外控件不参与滚动校正）。 */
    private fun isInHomeScroll(v: View): Boolean {
        var ancestor: Any? = v.parent
        var hops = 0
        while (ancestor is View && hops < 12) {
            if (ancestor === homeScroll) return true
            ancestor = ancestor.parent
            hops++
        }
        return false
    }

    /**
     * 方向键（按屏幕几何邻接，绝不回绕 / 不跨列乱跳 / 同排不互跳）：
     * - 内容行菜品卡 ←/→：先走行内相邻卡（行内末尾停住；HorizontalScrollView 自动滚到新卡）；
     * - 顶栏 ↑ 原地；↓ 回主内容（更新提示条按钮 → Hero「看做法」）；顶栏 ←/→ 只在顶栏内移动（含齿轮）；
     * - Hero 按钮 ↑ → 更新提示条按钮（有）→ 顶栏「推荐」；
     * - **一桌菜卡片 ↑ → 右上动作**（自动搭配 = 换一桌；今晚菜单 = 清空；P0-4，1 / 2 / 3 张卡都一样可达）；
     *   **动作 ↓ → 水平最近的桌菜卡**；动作 → / ← 仅在多个动作间切（现只有 1 个 → 原地）；
     * - **一桌菜动作 ↑ → Hero「换一道」**（vc19 复检：动作在标题行右侧，与 hero 按钮隔太远会被几何列宽规则剔掉，
     *   必须显式接上；焦点落到「换一道」即触发全局监听的 `scrollHeroToTop()` → 整块 Hero 回顶）；
     *   **Hero 两按钮 ↓ → 一桌菜第一张卡（无卡则右上动作）**；「换一道」←/→ ↔「看做法」（同行几何邻接）→
     *   从任何内容行一路 ↑：… → 30 分钟内 → 一桌菜卡 → 一桌菜动作 →「换一道」→「看做法」；
     * - 其余 ↑/↓/←/→ 一律 [HomeContent.focusBelow] / [focusUp] / [focusRight] / [focusLeft]（取当前真实矩形，
     *   同一行垂直重叠 ≥ 50% 的卡不参与 ↑/↓，行内已横向滚出屏外的卡不参与上下邻接）；
     * - **最后一行 ↓ 必进「今日小技巧」**（[verticalFallback] 兜底，即使几何列宽规则没命中也能到达），
     *   小技巧行再 ↓ 原地停住；↑ 回上方最近列的内容卡；无合法目标原地停住（消费事件，不交给系统乱跳）。
     */
    private fun moveFocus(from: View, dir: Int) {
        val rawTarget: View? = when {
            // vc19 复检：一桌菜动作（换一桌 / 清空）↑ → Hero「换一道」（落上去即触发 scrollHeroToTop 回顶）
            dir == DIR_UP && from === tableActionView ->
                heroShuffleBtn.takeIf { it.isFocusable } ?: geometricNeighbor(from, dir)
            // vc19 复检：Hero 两按钮 ↓ → 一桌菜第一张卡（无卡则右上动作）→ hero ↔ 内容区双向可达
            dir == DIR_DOWN && (from === heroDetailBtn || from === heroShuffleBtn) ->
                nearestTableCard(from) ?: tableActionView?.takeIf { it.isFocusable } ?: geometricNeighbor(from, dir)
            // P0-4：一桌菜卡片 ↑ 优先到右上动作（换一桌 / 清空）；没有动作时退回几何邻接
            dir == DIR_UP && tableItemViews.contains(from) ->
                tableActionView ?: geometricNeighbor(from, dir)
            // P0-4：动作 ↓ 回到水平最近的桌菜卡（1 / 2 / 3 张都可达）
            dir == DIR_DOWN && from === tableActionView ->
                nearestTableCard(from) ?: geometricNeighbor(from, dir)
            dir == DIR_LEFT || dir == DIR_RIGHT -> {
                val neighbors = dishRowNeighbors[from]
                if (neighbors != null) {
                    if (dir == DIR_LEFT) neighbors.first else neighbors.second
                } else {
                    geometricNeighbor(from, dir)
                }
            }
            else -> geometricNeighbor(from, dir)
        }
        val target = resolveRowFocusMemoryTarget(from, dir, rawTarget)
        if (target != null && target !== from) {
            // P1-2：目标若是内容行第 6–10 张懒绑卡，先补绑封面（含左右邻居预取）再请求焦点
            bindDishCardNeighborhood(target)
            recordRowFocus(target)
            target.requestFocus()
            ensureFocusedVisible(target)
        }
    }

    private fun recordRowFocus(v: View) {
        stopTag[v]?.let { rowFocusMemory.record(it) }
    }

    private fun isValidFocusStopTag(tag: String): Boolean {
        val v = tagView[tag] ?: return false
        return v.isAttachedToWindow && v.isShown && v.isFocusable
    }

    private fun lastDishRowKey(): String? =
        dishStops.lastOrNull()?.second?.let { HomeContent.rowKeyForTag(it) }

    /**
     * 上下跨行（或从「今日小技巧」↑ 返回最后一行）时优先回到目标行上次记住的卡片；
     * 左右行内移动直接沿用 [rawTarget]，目标行无记忆或记住的卡片已不可用时退回 [rawTarget]。
     */
    private fun resolveRowFocusMemoryTarget(from: View, dir: Int, rawTarget: View?): View? {
        if (dir != DIR_UP && dir != DIR_DOWN) return rawTarget
        val rawTag = rawTarget?.let { stopTag[it] }
        val fromRowKey = stopTag[from]?.let { HomeContent.rowKeyForTag(it) }
        val targetRowKey = when {
            from === tipRowView && dir == DIR_UP ->
                HomeContent.rowKeyForTag(rawTag) ?: lastDishRowKey()
            else -> HomeContent.rowKeyForTag(rawTag)
        } ?: return rawTarget
        if (targetRowKey == fromRowKey) return rawTarget
        val resolvedTag = rowFocusMemory.resolveVerticalTarget(targetRowKey, rawTag, ::isValidFocusStopTag)
        return resolvedTag?.let { tagView[it] } ?: rawTarget
    }

    /** 以 [anchor]（一桌菜动作 / Hero 按钮）的中心 x 为基准，取水平最近的桌菜卡片（无卡片返回 null → 退回几何邻接）。 */
    private fun nearestTableCard(anchor: View): View? {
        val anchorRect = rectInWindow(anchor) ?: return null
        val cards = tableItemViews.filter { it.isShown }
        if (cards.isEmpty()) return null
        val centers = cards.map { rectInWindow(it)?.centerX ?: Float.MAX_VALUE }
        val index = HomeContent.nearestByCenterX(centers, anchorRect.centerX)
        return cards.getOrNull(index)
    }

    private fun geometricNeighbor(from: View, dir: Int): View? {
        val fromRect = rectInWindow(from) ?: return null
        if (navViews.contains(from)) {
            when (dir) {
                DIR_UP -> return null
                DIR_DOWN -> return bannerFirstButton() ?: heroDetailBtn
            }
            val candidates = ArrayList<View>()
            val rects = ArrayList<HomeContent.FocusRect>()
            navViews.forEach { v ->
                if (v === from) return@forEach
                rectInWindow(v)?.let {
                    candidates.add(v)
                    rects.add(it)
                }
            }
            val index = if (dir == DIR_RIGHT) {
                HomeContent.focusRight(fromRect, rects, Float.MAX_VALUE)
            } else {
                HomeContent.focusLeft(fromRect, rects, Float.MAX_VALUE)
            }
            return candidates.getOrNull(index)
        }
        if (dir == DIR_UP && (from === heroDetailBtn || from === heroShuffleBtn)) {
            return bannerFirstButton() ?: topNav?.tabView(TopNavTab.RECOMMEND)
        }
        if (bannerButtons.contains(from)) {
            return when (dir) {
                DIR_UP -> topNav?.tabView(TopNavTab.RECOMMEND) ?: navViews.firstOrNull()
                DIR_DOWN -> heroDetailBtn.takeIf { it.isFocusable }
                    ?: nearestTableCard(from)
                    ?: tableActionView?.takeIf { it.isFocusable }
                    ?: tipRowView?.takeIf { it.isFocusable }
                DIR_LEFT -> bannerButtons.indexOf(from).let { idx -> if (idx > 0) bannerButtons[idx - 1] else null }
                DIR_RIGHT -> bannerButtons.indexOf(from).let { idx ->
                    if (idx >= 0 && idx + 1 < bannerButtons.size) bannerButtons[idx + 1] else null
                }
                else -> null
            }
        }
        val screenWidth = resources.displayMetrics.widthPixels.toFloat()
        val candidates = ArrayList<View>()
        val rects = ArrayList<HomeContent.FocusRect>()
        collectContentStops().forEach { v ->
            if (v === from) return@forEach
            val r = rectInWindow(v) ?: return@forEach
            // 行内左右滚出屏外的卡不参与上下邻接（避免 ↓ 落到看不见的卡上）
            if (r.right <= 0f || r.left >= screenWidth) return@forEach
            candidates.add(v)
            rects.add(r)
        }
        val maxGap = dp(HomeContent.FOCUS_EDGE_GAP_DP).toFloat()
        val index = when (dir) {
            DIR_DOWN -> HomeContent.focusBelow(fromRect, rects)
            DIR_UP -> HomeContent.focusUp(fromRect, rects)
            DIR_RIGHT -> HomeContent.focusRight(fromRect, rects, maxGap)
            else -> HomeContent.focusLeft(fromRect, rects, maxGap)
        }
        if (index >= 0) return candidates.getOrNull(index)
        // 上下兜底：最后一行 ↓ 必进「今日小技巧」；小技巧 ↑ 回上方最近列内容卡（保证 5 行 + 小技巧都到得了）
        return verticalFallback(from, fromRect, dir)
    }

    /**
     * 上下邻接兜底（几何规则没命中时）：
     * - ↓：不是小技巧行、且「今日小技巧」在下方 → 直接落到小技巧行（不被列宽 / 横向视口规则卡住）；
     * - ↑：当前在小技巧行 → 取正上方（垂直重叠之外）最近列的内容卡（优先当前横向可见的卡）。
     */
    private fun verticalFallback(from: View, fromRect: HomeContent.FocusRect, dir: Int): View? {
        val tip = tipRowView ?: return null
        val tipRect = rectInWindow(tip) ?: return null
        if (dir == DIR_DOWN) {
            if (from === tip) return null
            return if (tipRect.top >= fromRect.bottom - 1f) tip else null
        }
        if (dir != DIR_UP || from !== tip) return null
        val rememberedTag = rowFocusMemory.resolveVerticalTarget(lastDishRowKey(), null, ::isValidFocusStopTag)
        if (rememberedTag != null) {
            tagView[rememberedTag]?.let { return it }
        }
        val screenWidth = resources.displayMetrics.widthPixels.toFloat()
        var best: View? = null
        var bestScore = Float.MAX_VALUE
        dishCardViews.forEach { v ->
            val r = rectInWindow(v) ?: return@forEach
            if (r.right <= 0f || r.left >= screenWidth) return@forEach
            if (r.bottom > fromRect.top + 1f) return@forEach
            val score = (fromRect.top - r.bottom) + HomeContent.FOCUS_COLUMN_PENALTY * kotlin.math.abs(r.centerX - fromRect.centerX)
            if (score < bestScore) {
                bestScore = score
                best = v
            }
        }
        return best
    }

    /** vc26：合并后的滚动校正是否已有待执行任务（快速连按 ↓ 时把多次 ensure 请求合为每帧至多一次）。 */
    private var pendingEnsure = false
    private var homeScrollAnimator: ObjectAnimator? = null
    private var rowScrollAnimator: ObjectAnimator? = null

    /**
     * §9 / vc17 复检：任何时刻聚焦的控件必须**完整露出**——3px 焦点环 + 外发光（vc21b 取消放大，无 scale 外扩），
     * 完整落在「顶栏下缘」与「提示条上缘」之间，且四周留 ≥ [HomeContent.FOCUS_VISIBLE_MARGIN_DP]（4 设计 dp）余量。
     *
     * 可见安全带（[HomeContent.focusSafeBandDp]）= `[max(scroll 上缘, 顶栏下缘) + 余量, min(scroll 下缘, 提示条上缘) − 余量]`：
     * 首页实际 = 顶栏下缘 52、scroll 52..502、提示条上缘 540−28=512 → 安全带 [56, 498]（距提示条 14 设计 dp）。
     * 判定用 [focusedVisualRect]（纯布局矩形 + FOCUS_SCALE 外扩 = 0），不再用 `getLocationInWindow`。
     *
     * **vc26（#3 快速连按 ↓ 重叠修复）**：每次焦点变化会触发 2 次 ensure（全局焦点监听 + [moveFocus]），
     * 14 次快按会排 ~28 个滚动任务 —— 每个任务各自 `scrollBy`，且旧焦点的任务会把页面滚回旧位置，
     * 中间帧里焦点与滚动位置对不上（菜品名压到顶栏 / 区块标签上）。现在：**合并为每帧至多一次**（[pendingEnsure]），
     * 执行时按**当前焦点**（`currentFocus`）重算 → 每帧只有一个确定滚动位置；另配 [HomeScrollView] 屏蔽
     * ScrollView 自带的 `requestChildFocus` 即时跳滚（那是另一路与本函数打架的滚动）。
     */
    private fun ensureFocusedVisible(v: View) {
        if (!::homeScroll.isInitialized) return
        // 只校正滚动区内的控件（顶栏 tab / 齿轮不参与，免得把内容硬滚回顶部）
        if (!isInHomeScroll(v)) return
        if (pendingEnsure) return
        pendingEnsure = true
        homeScroll.post {
            pendingEnsure = false
            applyEnsureFocusedVisible(currentFocus ?: v)
        }
    }

    /** 真正执行一次居中滚动校正（vc64：受控平滑缓动 + 快速连按即时取消重定位，消除单帧硬跳与视觉拖影）。 */
    private fun applyEnsureFocusedVisible(v: View) {
        if (!isInHomeScroll(v)) return
        val scrollRect = rectInWindow(homeScroll) ?: return
        val vr = focusedVisualRect(v) ?: return
        val isTopHeroOrBanner = v === heroDetailBtn || v === heroShuffleBtn || bannerButtons.contains(v)
        val targetY = if (isTopHeroOrBanner) {
            0
        } else {
            val contentH = homeScroll.getChildAt(0)?.height?.toFloat() ?: 0f
            val viewportH = (homeScroll.height - homeScroll.paddingTop - homeScroll.paddingBottom).toFloat()
            val itemContentTop = (vr.top - scrollRect.top - homeScroll.paddingTop) + homeScroll.scrollY
            HomeContent.centeredScrollOffset(
                itemStart = itemContentTop,
                itemSize = vr.height,
                viewportSize = viewportH,
                contentSize = contentH,
            )
        }
        smoothScrollHomeY(targetY)
        // 横向：行内菜品卡在可滚动 HorizontalScrollView 里时平滑居中滚动；不可滚动行（maxScrollX == 0）保持 0 不动
        val hsv = findAncestorHorizontalScrollView(v) ?: return
        val hs = rectInWindow(hsv) ?: return
        val hsvChild = hsv.getChildAt(0) ?: return
        val viewportW = (hsv.width - hsv.paddingLeft - hsv.paddingRight).toFloat()
        val itemContentLeft = (vr.left - hs.left - hsv.paddingLeft) + hsv.scrollX
        val targetX = HomeContent.centeredScrollOffset(
            itemStart = itemContentLeft,
            itemSize = vr.width,
            viewportSize = viewportW,
            contentSize = hsvChild.width.toFloat(),
        )
        smoothScrollRowX(hsv, targetX)
    }

    private fun smoothScrollHomeY(targetY: Int) {
        homeScrollAnimator?.cancel()
        val currentY = homeScroll.scrollY
        if (kotlin.math.abs(targetY - currentY) <= 4) {
            if (targetY != currentY) homeScroll.scrollTo(homeScroll.scrollX, targetY)
            return
        }
        homeScrollAnimator = ObjectAnimator.ofInt(homeScroll, "scrollY", currentY, targetY).apply {
            duration = HOME_SCROLL_ANIM_MS
            interpolator = DecelerateInterpolator(1.6f)
            start()
        }
    }

    private fun smoothScrollRowX(hsv: HorizontalScrollView, targetX: Int) {
        rowScrollAnimator?.cancel()
        val currentX = hsv.scrollX
        if (kotlin.math.abs(targetX - currentX) <= 4) {
            if (targetX != currentX) hsv.scrollTo(targetX, hsv.scrollY)
            return
        }
        rowScrollAnimator = ObjectAnimator.ofInt(hsv, "scrollX", currentX, targetX).apply {
            duration = ROW_SCROLL_ANIM_MS
            interpolator = DecelerateInterpolator(1.6f)
            start()
        }
    }

    /** 重建焦点注册表并接线（每次渲染后调用）：顶栏 / Hero / 一桌菜 / 内容行 / 小技巧 / 更新提示条。 */
    private fun wireFocus() {
        if (!::heroDetailBtn.isInitialized) return
        stopTag.clear()
        tagView.clear()
        TopNavTab.entries.forEach { tab ->
            topNav?.tabView(tab)?.let { registerStop(it, HomeContent.navTag(tab.key)) }
        }
        topNav?.settingsView()?.let { registerStop(it, HomeContent.navTag("settings")) }
        registerStop(heroDetailBtn, HomeContent.FOCUS_TAG_HERO_DETAIL)
        registerStop(heroShuffleBtn, HomeContent.FOCUS_TAG_HERO_SHUFFLE)
        tableActionView?.let { registerStop(it, HomeContent.FOCUS_TAG_TABLE_ACTION) }
        tableItemViews.forEachIndexed { index, v -> registerStop(v, HomeContent.FOCUS_TAG_TABLE_PREFIX + index) }
        dishStops.forEach { (v, tag) -> registerStop(v, tag) }
        tipRowView?.let { registerStop(it, HomeContent.FOCUS_TAG_TIP) }
        bannerButtons.forEachIndexed { index, v ->
            registerStop(
                v,
                if (index == 0) HomeContent.FOCUS_TAG_BANNER_UPDATE else HomeContent.FOCUS_TAG_BANNER_LATER,
            )
        }
    }

    /**
     * §9 顶栏配套：把焦点放到顶栏当前 tab「推荐」（聚焦当前 tab 不会触发停留切换）。
     * 只在 Intent 带 `focus_nav_tab=true` 时调用；冷启动默认焦点仍是「看做法」。
     */
    private fun focusOwnNavTab() {
        topNav?.focusTab(TopNavTab.RECOMMEND)
    }

    /** 回到主内容默认焦点：Hero 主操作「看做法」（空数据包时退到顶栏「推荐」）。 */
    private fun focusHomeDefault() {
        if (!::heroDetailBtn.isInitialized || !heroDetailBtn.isFocusable) {
            topNav?.tabView(TopNavTab.RECOMMEND)?.requestFocus()
            return
        }
        heroDetailBtn.requestFocus()
    }

    /** 按 tag 恢复首页焦点（内容区按 tag 查；顶栏 / 找不到 → 默认「看做法」），返回是否命中并聚焦目标。 */
    private fun restoreHomeFocusTag(tag: String?, scrollX: Int? = null, scrollY: Int? = null): Boolean {
        if (tag == null || tag.startsWith(HomeContent.FOCUS_TAG_NAV_PREFIX)) {
            focusHomeDefault()
            return false
        }
        val restored = tagView[tag]
        if (restored != null && restored.isAttachedToWindow && restored.isShown && restored.isFocusable) {
            scrollY?.let { homeScroll.scrollTo(0, it) }
            scrollX?.let { sx -> findAncestorHorizontalScrollView(restored)?.scrollTo(sx, 0) }
            bindDishCardNeighborhood(restored)
            if (restored.requestFocus()) {
                return true
            }
        }
        focusHomeDefault()
        return false
    }

    private fun findAncestorHorizontalScrollView(v: View): HorizontalScrollView? {
        var parent: Any? = v.parent
        var depth = 0
        while (parent is View && parent !== homeScroll && depth < 8) {
            if (parent is HorizontalScrollView) return parent
            parent = parent.parent
            depth++
        }
        return null
    }

    private fun scheduleSaveFocusMemory() {
        root.removeCallbacks(focusSaveRunnable)
        root.postDelayed(focusSaveRunnable, 150L)
    }

    private fun persistFocusMemoryNow() {
        val tag = lastContentFocusTag ?: return
        val view = tagView[tag] ?: return
        app.userStore.saveFocusMemory(
            FocusScreens.RECOMMEND,
            FocusMemory(
                focusTag = tag,
                recipeUid = dishCardRecipe[view]?.uid,
                scrollY = homeScroll.scrollY,
                scrollX = findAncestorHorizontalScrollView(view)?.scrollX ?: 0,
            ),
        )
    }

    private fun tryFulfillPendingRestore() {
        val pending = pendingRestoreMemory ?: return
        val tag = pending.focusTag ?: run { pendingRestoreMemory = null; return }
        val target = tagView[tag] ?: return
        if (!target.isAttachedToWindow || !target.isShown || !target.isFocusable) return
        pendingRestoreMemory = null
        suppressingFocusSave = true
        try {
            pending.scrollY?.let { homeScroll.scrollTo(0, it) }
            pending.scrollX?.let { sx -> findAncestorHorizontalScrollView(target)?.scrollTo(sx, 0) }
            bindDishCardNeighborhood(target)
            if (target.requestFocus()) ensureFocusedVisible(target)
        } finally {
            suppressingFocusSave = false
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
        if (!::bannerHost.isInitialized) return
        val host = bannerHost
        val hadBannerFocus = bannerButtons.any { it.hasFocus() || it.isFocused }
        val pending = app.updateCoordinator.pendingUpdate
        val active = app.activePack
        if (pending == null ||
            pending.packVersion <= active.packVersion ||
            app.packStore.dismissedPackVersion == pending.packVersion
        ) {
            host.removeAllViews()
            host.visibility = View.GONE
            bannerButtons = emptyList()
            wireFocus()
            if (hadBannerFocus) focusHomeDefault()
            return
        }
        host.visibility = View.VISIBLE
        host.removeAllViews()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = TvSurfaces.soft(this@MainActivity, 10f)
            setDesignPadding(12f, 6f, 12f, 6f)
            clipChildren = true
            clipToPadding = false
        }
        val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = textView(
            "发现新菜单数据包 v${pending.packVersion}（当前 v${active.packVersion}）",
            12.5f,
            color(R.color.t_1),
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
        val sub = textView(subText, 10.5f, color(R.color.t_3)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(sub, linearParams(top = 2f))
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        if (!bannerUpdating) {
            val updateBtn = Widgets.primaryPill(this, if (bannerError != null) "重试" else "更新", 12.5f).apply {
                id = View.generateViewId()
                setDesignPadding(13f, 0f, 13f, 0f)
            }
            val laterBtn = Widgets.ghostPill(this, "稍后", 12.5f).apply {
                id = View.generateViewId()
                setDesignPadding(13f, 0f, 13f, 0f)
            }
            row.addView(
                updateBtn,
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(26f), left = 10f),
            )
            row.addView(
                laterBtn,
                linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(26f), left = 6f),
            )
            updateBtn.setOnClickListener { startUpdate(pending) }
            laterBtn.setOnClickListener {
                app.packUpdateClient.dismiss(pending)
                bannerError = null
                refreshUpdateBanner()
                focusHomeDefault()
            }
            bannerButtons = listOf(updateBtn, laterBtn)
        } else {
            bannerButtons = emptyList()
        }
        host.addView(row, linearParams(top = 5f))
        wireFocus()
        if (hadBannerFocus) {
            val nextTarget = bannerButtons.firstOrNull()
            if (nextTarget != null && nextTarget.isFocusable) {
                nextTarget.requestFocus()
            } else {
                focusHomeDefault()
            }
        }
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
                    heroDetailBtn.post { if (currentFocus == null) heroDetailBtn.requestFocus() }
                }
            }
        }
    }

    companion object {
        const val EXTRA_SHUFFLE = "shuffle"

        /**
         * §9 顶栏停留切换配套：Intent 带 `focus_nav_tab=true` 时，进入首页把焦点放到顶栏「推荐」tab
         * （传给 [TopNavBar.attach] 的 `autoFocusCurrentTab`；冷启动无 extra → false，默认焦点仍「看做法」）。
         */
        const val EXTRA_FOCUS_NAV_TAB = "focus_nav_tab"
        private const val HOME_SCROLL_ANIM_MS = 180L
        private const val ROW_SCROLL_ANIM_MS = 150L

        private const val KEY_HERO_ID = "hero_recipe_id"

        /** vc30：冷启动首屏关键节点日志 tag（QA：`adb logcat -s HowToCookStartup`）。 */
        private const val PERF_TAG = "HowToCookStartup"

        /** vc30：窗口绘制回调未触发时的延后工作兜底延迟（ms）。 */
        private const val FIRST_FRAME_FALLBACK_MS = 400L

        /** 聚焦缩放系数（= [TvRadii.FOCUS_SCALE]，vc21b 起 = 1.0 取消放大）：[focusedVisualRect] 外扩 = 尺寸 × (系数 − 1)/2 = 0。 */
        private const val FOCUS_SCALE_MAX = TvRadii.FOCUS_SCALE

        /** 方向键：几何邻接用（与 [moveFocus] 对应）。 */
        private const val DIR_UP = 0
        private const val DIR_DOWN = 1
        private const val DIR_LEFT = 2
        private const val DIR_RIGHT = 3
    }
}

/**
 * vc26（#3 快速连按 ↓ 重叠修复）：首页滚动容器。
 *
 * ① **焦点照常落**（vc26b P0 修复）：`requestChildFocus` 必须调 `super`（父链要一路冒泡到 `ViewRootImpl` 才算落焦），
 * 但 ScrollView 的 super 会 `scrollToDescendant` 把页面即时 `scrollTo` 到焦点子 View 的顶边（无 4 设计 dp 安全带，
 * 且与 [MainActivity.ensureFocusedVisible] 的校正打架）→ 在 super 前后**保存/恢复滚动位置**抵消它，
 * 焦点滚动统一由 [MainActivity.ensureFocusedVisible] 合并为「下一帧一次、按当前焦点重算、带安全带」（不跳、不错位）。
 * ② 视口**显式 canvas.clipRect**（vc26 审计线索 + research/vc26/01 结论 3/§2.3-1，同 `FocusableScrollView` vc20e /
 * Search `ResultClipLayout`）：`clipChildren/clipToPadding = true` 在部分机型硬件加速下对滚动容器不可靠
 * （我们 vc20e 已踩过一次），快按 ↓ 时滚动内容仍可能画到顶栏（0..52 设计 dp）或提示条上 →
 * 在 `dispatchDraw` 里把画布裁到「不随滚动移动的可见窗口」`[scrollX .. scrollX+width] × [scrollY .. scrollY+height]`
 * （本视图 padding 0，等价于 0..960 × 52..502 设计 dp），顶栏 / 提示条永远盖在裁剪之外的区域（且顶栏实底 + elevation + bringToFront）。
 */
private class HomeScrollView(context: Context) : ScrollView(context) {
    /**
     * vc26b P0 回归修复：**必须调用 `super.requestChildFocus(child, focused)`** ——
     * `View.requestFocus` 在子 View 拿到焦点后要靠父链 `requestChildFocus` 一路冒泡到 `ViewRootImpl` 才算真正落焦；
     * vc26 把 super 吞掉 → ViewRootImpl 永远收不到新焦点 → 首页方向键焦点移动全部冻结（主盒实测）。
     *
     * ScrollView 的 super 会 `scrollToDescendant` 把页面即时 `scrollTo` 到焦点子 View 顶边（无 4 设计 dp 安全带）——
     * 这里在 super 前后**保存/恢复滚动位置**抵消它：焦点照常落、滚动仍由 [MainActivity.ensureFocusedVisible]
     * 合并为「下一帧一次、按当前焦点重算、带安全带」的确定性校正（不会跳、不会与旧焦点任务打架）。
     */
    override fun requestChildFocus(child: View?, focused: View?) {
        val sx = scrollX
        val sy = scrollY
        super.requestChildFocus(child, focused)
        // 抵消 ScrollView 自带的即时跳滚（恢复原位置；真正的滚动校正交给 ensureFocusedVisible）
        if (scrollX != sx || scrollY != sy) scrollTo(sx, sy)
    }

    override fun dispatchDraw(canvas: Canvas) {
        // 显式视口裁剪兜底：scrollX/scrollY 换算回内容坐标 → 只画可见窗口（同 FocusableScrollView.dispatchDraw 的做法）
        val save = canvas.save()
        canvas.clipRect(scrollX, scrollY, scrollX + width, scrollY + height)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
    }
}
