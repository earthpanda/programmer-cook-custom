package com.yexingyu.howtocook.tv

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Rect
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.yexingyu.howtocook.tv.data.AppUpdateCheckOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateDownloadOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateInstallOutcome
import com.yexingyu.howtocook.tv.data.AppUpdateManifest
import com.yexingyu.howtocook.tv.data.AppUpdateVerifyOutcome
import com.yexingyu.howtocook.tv.data.MenuPack
import com.yexingyu.howtocook.tv.data.PackCheckOutcome
import com.yexingyu.howtocook.tv.data.PackInstallOutcome
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.data.RemotePackManifest
import com.yexingyu.howtocook.tv.ui.Fonts
import com.yexingyu.howtocook.tv.ui.HomeContent
import com.yexingyu.howtocook.tv.ui.HorizontalFocusGuard
import com.yexingyu.howtocook.tv.ui.Shapes
import com.yexingyu.howtocook.tv.ui.TextMetrics
import com.yexingyu.howtocook.tv.ui.TopNavBar
import com.yexingyu.howtocook.tv.ui.TopNavTab
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvSurfaces
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.UiScale
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 设置页（vc28「宋韵食帖」A 方案）：4 个分组「应用信息 / 数据包 / 更新 / 存储」（vc25 已删除整张「关于与许可」卡片 ——
 * 菜谱许可 / 封面许可 / 网页图说明 / 逐图署名 / 估算声明 / 免责 / 更新说明全部移除；只删 UI 入口，
 * assets/attribution.json、logic/LicenseSummary.kt 与数据不动；设置页没有其它「来源与许可」按钮/面板入口），
 * 面向普通用户（不出现开发术语与内部标识）；
 * 版式（vc28）：页标题「设置」= 宋体 700 22 设计 sp；分组 = **细双线分组头**（[TvSurfaces.doubleRuleH]）+
 * 宋体 600 15 设计 sp 分组名（t_1）+ 行高 36 设计 dp（vc29 收紧）的「label 黑体 11 / 值黑体 12」行；
 * 按钮 = 墨底主按钮（[Widgets.primaryPill]：检查菜单更新 / 检查应用更新）与 ghost 次按钮（[Widgets.ghostPill]：
 * 回滚到内置数据包 / 取消下载 / 清空最近观看 / 清空收藏）；页脚一句 ZCOOL 小字（[Fonts.tagline]）；
 * 检查更新带 loading 转圈 + 进行中禁用 + 上次检查时间 + 失败原因（如「尚未发布菜单数据包（HTTP 404）」
 * 「网络请求失败（请求超时）」）+ 失败后按钮变「重试」；保留当前数据包、回滚到内置数据包、清空收藏 / 最近观看。
 * 焦点顺序（vc24 修复，vc25/vc28 保持不变）：回滚到内置数据包（有外部包时）→ 检查菜单更新 → 检查应用更新
 * （同行右侧：下载中 取消下载）→ 清空最近观看 → 清空收藏（同行左右互通）；↑ 反向，首项 ↑ 回顶栏，末项 ↓ 自停。
 */
class SettingsActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var contentScroll: ScrollView
    private lateinit var loadingView: TextView
    private lateinit var checkUpdateBtn: TextView
    private lateinit var updateSpinner: ProgressBar
    private lateinit var updateStatusValue: TextView
    private lateinit var storageValue: TextView
    private lateinit var clearRecentBtn: TextView
    private lateinit var clearFavoritesBtn: TextView
    private var rollbackBtn: TextView? = null

    /** 全站公共顶栏导航（WA 的 TopNavBar）：设置页不属于 5 个主导航，挂顶栏但不高亮任何 tab。 */
    private var topNav: TopNavBar? = null

    // 应用自更新（WP1.8–10）：当前版本 / 状态 / 检查按钮 / 取消按钮 / spinner
    private lateinit var appVersionValue: TextView
    private lateinit var appUpdateStatusValue: TextView
    private lateinit var appCheckBtn: TextView
    private lateinit var appCancelBtn: TextView
    private lateinit var appUpdateSpinner: ProgressBar
    private var appBusyStatus: String? = null
    private var appBusyButtonLabel: String? = null
    private var appUpdateStatusSummary: String? = null
    private var appUpdateFailed = false
    private var appDownloading = false
    private var appPendingManifest: AppUpdateManifest? = null

    private var loaded = false
    /** 进行中的状态行文案（检查中 / 下载中 / 回滚中；null = 空闲）。 */
    private var busyStatus: String? = null
    /** 进行中的按钮文案（正在检查… / 正在更新… / 正在回滚…）。 */
    private var busyButtonLabel: String? = null
    /** 本次会话最近一次检查 / 更新的结果摘要（展示在「上次检查」之后）。 */
    private var updateStatusSummary: String? = null
    /** 最近一次检查是否失败（失败后主按钮变「重试」）。 */
    private var updateFailed = false

    private val packBusy: Boolean get() = busyStatus != null

    /** 应用自更新是否在进行中（检查 / 下载 / 校验）；菜单数据包更新用独立的 [packBusy]。 */
    private val appBusy: Boolean get() = appDownloading || appBusyStatus != null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = newRoot()
        setContentView(root)
        // P0-2（vc18）：加载文字居中完整显示（旧写法把 Gravity.CENTER=17 当成 width 传给 frameParams → 竖排被裁）
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.t_2)).apply {
            gravity = Gravity.CENTER
            setDesignPadding(TvActivity.SAFE_SIDE_DP, 0f, TvActivity.SAFE_SIDE_DP, 0f)
        }
        root.addView(loadingView, frameParams(gravity = Gravity.CENTER))
        loadData()
    }

    override fun onResume() {
        super.onResume()
        refreshClock()
        if (loaded) {
            updateTexts()
            // vc22 P0（audit-1223）：设置页焦点永远落设置内容（顶栏 currentTab = null，任何 tab 都不该拿焦点）
            root.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }
        }
    }

    private fun loadData() {
        if (repo.isCatalogLoaded) {
            onCatalogReady()
            return
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { onCatalogReady() },
                onFailure = { error ->
                    loadingView.text = getString(
                        R.string.main_status_failed,
                        error.message ?: error.javaClass.simpleName,
                    )
                },
            )
        }
    }

    private fun onCatalogReady() {
        loaded = true
        buildContent()
        updateTexts()
    }

    // ---------------------------------------------------------------- 布局

    private fun buildContent() {
        root.removeAllViews()

        // 全站顶栏导航（v0.5.1 §6 / §10 vc18 P0-3）：设置页不属于 5 个主导航 → currentTab = null
        // （WA 的 TopNavBar 支持可空：5 个 tab 全部无选中样式、无焦点环，也不会自动聚焦任何 tab）；
        // tab 停留 250ms / OK / 点击才切页；已在设置页时齿轮 = 回上一页（不叠一层设置页）。
        // 初始焦点仍落主操作「检查菜单更新」（不受上方「回滚到内置数据包」是否存在影响；见本方法末尾 checkUpdateBtn.post）。
        val nav = attachTopNav(
            currentTab = null,
            onSelect = { tab -> onNavTabSelected(tab) },
            onSettings = { finish() },
        )
        topNav = nav
        nav?.tabViews()?.forEach { tabView ->
            tabView.setOnKeyListener { _, keyCode, event -> onNavKey(keyCode, event) }
        }
        nav?.settingsView()?.let { gear ->
            gear.setOnKeyListener { _, keyCode, event -> onNavKey(keyCode, event) }
        }
        refreshClock()

        val app = application as HowToCookApplication
        val pack = app.activePack
        val hasExternal = !pack.isBuiltin || app.menuPacks.externalPacks().isNotEmpty()

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // vc33（G-13）：滚动区上下各留 ≥8 设计 dp 安全内距，防止页首/组标题与顶栏双线贴边或被裁
            setDesignPadding(0f, SCROLL_TOP_PAD_DP, 0f, SCROLL_BOTTOM_PAD_DP)
            clipChildren = false
        }
        // vc33（G-13）：大屏下内容区最大宽度收在 ~580 设计 dp（1160px @1080p）居中，避免左侧 30% 拥挤 + 右侧大片空白
        val sideInsetPx = dp(TopNavBar.SIDE_INSET_DP)
        val availWidthPx = (resources.displayMetrics.widthPixels - sideInsetPx * 2).coerceAtLeast(0)
        val columnWidthPx = minOf(availWidthPx, dp(CONTENT_MAX_WIDTH_DP))
        // vc24 C：滚动后焦点控件必须完整可见 —— 给「滚动到焦点」上下各加 [SCROLL_FOCUS_PAD_DP] 余量，
        // 焦点按钮不会紧贴顶栏（52 设计 dp）/ 底部提示条，也不会被视口上下边缘裁到
        val scroll = object : ScrollView(this) {
            override fun requestChildRectangleOnScreen(child: View, rectangle: Rect, immediate: Boolean): Boolean {
                val pad = dp(SCROLL_FOCUS_PAD_DP)
                rectangle.top -= pad
                rectangle.bottom += pad
                return super.requestChildRectangleOnScreen(child, rectangle, immediate)
            }
        }.apply {
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY)
            setScrollBarSize(dp(SCROLLBAR_SIZE_DP).coerceAtLeast(2))
            setVerticalScrollbarThumbDrawable(Shapes.roundRect(color(R.color.rule_main), UiScale.dpf(SCROLLBAR_SIZE_DP / 2f)))
            // vc26（#3 快速连按 ↓ 重叠修复）：恢复视口裁剪（旧 clipChildren=false + clipToPadding=false 时
            // ViewGroup 不做 clipRect → 滚动中的面板会画到视口外；按钮焦点环在自身 bounds 内，吃裁剪不受影响）
            clipChildren = true
            clipToPadding = true
            // 滚动容器本身不接收焦点：焦点只在 回滚 / 检查更新 / 清空 之间移动
            isFocusable = false
            isFocusableInTouchMode = false
        }
        contentScroll = scroll
        scroll.addView(
            column,
            FrameLayout.LayoutParams(columnWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL),
        )
        root.addView(
            scroll,
            frameParams(
                height = ViewGroup.LayoutParams.MATCH_PARENT,
                top = contentTopInsetDp(),
                bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP,
            ),
        )

        // 页面标题（滚动容器内，随内容顶部对齐；返回已由顶栏取代，不再放返回胶囊）
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        // vc28 宋韵食帖：页标题「设置」= 宋体 700 22 设计 sp（notes ① 页标题档）；按钮 / 行值 / 正文保持黑体 sans
        val titleView = textView("设置", PAGE_TITLE_SP, color(R.color.t_1))
        titleView.typeface = Fonts.serifBold(this)
        TextMetrics.applySafeTitle(titleView)
        head.minimumHeight = dp(PAGE_TITLE_HEIGHT_DP)
        // vc38（M-02）：回收 vc36 标题安全高带来的不可见上下 font padding（同首页 SECTION_HEAD_TRIM_V_DP 做法）——
        // 负竖向 margin 只收回字形上下的不可见留白（applySafeTitle 的完整行盒 / 安全高不变 → 不裁字），
        // 页标题行回到 PAGE_TITLE_HEIGHT_DP（30 设计 dp）。
        head.addView(
            titleView,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = -dp(PAGE_TITLE_TRIM_TOP_DP)
                bottomMargin = -dp(PAGE_TITLE_TRIM_BOTTOM_DP)
            },
        )
        column.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // 分组 1：应用信息
        val appPanel = panel("应用信息")
        appPanel.addView(infoRow("版本", "HowToCook TV v${BuildConfig.VERSION_NAME}"))
        appPanel.addView(infoRow("菜谱", "${repo.recipeCount} 道 · ${repo.categories().size} 个分类"))
        appPanel.addView(infoRow("离线使用", "菜谱与封面随应用保存，无需联网"))
        column.addView(appPanel, linearParams(top = PANEL_TOP_DP))

        // 分组 2：数据包
        val packPanel = panel("数据包")
        packPanel.addView(infoRow("当前数据包", packTitle(pack)))
        packPanel.addView(infoRow("数据包内容", packContentLine(pack)))
        if (hasExternal) {
            val rollback = Widgets.ghostPill(this, "回滚到内置数据包", BUTTON_SP).apply {
                id = View.generateViewId()
                setOnClickListener { confirmRollback() }
            }
            HorizontalFocusGuard.lockHorizontalSelf(rollback)
            rollbackBtn = rollback
            packPanel.addView(rollback, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BUTTON_HEIGHT_DP), top = BUTTON_ROW_TOP_DP))
        }
        column.addView(packPanel, linearParams(top = PANEL_TOP_DP))

        // 分组 3：更新
        val updatePanel = panel("更新")
        val (statusRow, statusValue) = valueRow("菜单数据包")
        updateStatusValue = statusValue
        updatePanel.addView(statusRow)
        val updateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, BUTTON_ROW_TOP_DP, 0f, 0f)
        }
        updateSpinner = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(color(R.color.t_1))
            visibility = View.GONE
        }
        updateRow.addView(
            updateSpinner,
            LinearLayout.LayoutParams(dp(16f), dp(16f)).apply { marginEnd = dp(6f) },
        )
        checkUpdateBtn = Widgets.primaryPill(this, "检查菜单更新", BUTTON_SP).apply {
            id = View.generateViewId()
            setOnClickListener { checkMenuUpdate() }
        }
        updateRow.addView(checkUpdateBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BUTTON_HEIGHT_DP)))
        updatePanel.addView(updateRow)

        // ---- 应用自更新（WP1.8–10）：当前版本 / 应用更新状态 / [检查应用更新] + 下载中 [取消下载]
        val (appVersionRow, appVersionView) = valueRow("应用版本")
        appVersionValue = appVersionView
        updatePanel.addView(appVersionRow)
        val (appStatusRow, appStatusView) = valueRow("应用更新")
        appUpdateStatusValue = appStatusView
        updatePanel.addView(appStatusRow)
        val appRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, BUTTON_ROW_TOP_DP, 0f, 0f)
        }
        appUpdateSpinner = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(color(R.color.t_1))
            visibility = View.GONE
        }
        appRow.addView(
            appUpdateSpinner,
            LinearLayout.LayoutParams(dp(16f), dp(16f)).apply { marginEnd = dp(6f) },
        )
        appCheckBtn = Widgets.primaryPill(this, "检查应用更新", BUTTON_SP).apply {
            id = View.generateViewId()
            setOnClickListener { checkAppUpdate() }
        }
        appRow.addView(appCheckBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BUTTON_HEIGHT_DP)))
        appCancelBtn = Widgets.ghostPill(this, "取消下载", BUTTON_SP).apply {
            id = View.generateViewId()
            visibility = View.GONE
            isFocusable = false
            setOnClickListener { cancelAppDownload() }
        }
        appRow.addView(appCancelBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BUTTON_HEIGHT_DP), left = 8f))
        updatePanel.addView(appRow)
        column.addView(updatePanel, linearParams(top = PANEL_TOP_DP))

        // 分组 4：存储
        val storagePanel = panel("存储")
        val (storageRow, storageValueView) = valueRow("本地数据")
        storageValue = storageValueView
        storagePanel.addView(storageRow)
        val storageActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            setDesignPadding(0f, BUTTON_ROW_TOP_DP, 0f, 0f)
        }
        clearRecentBtn = Widgets.ghostPill(this, "清空最近观看", BUTTON_SP).apply {
            id = View.generateViewId()
            setOnClickListener { confirmClearRecent() }
        }
        clearFavoritesBtn = Widgets.ghostPill(this, "清空收藏", BUTTON_SP).apply {
            id = View.generateViewId()
            setOnClickListener { confirmClearFavorites() }
        }
        storageActions.addView(clearRecentBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BUTTON_HEIGHT_DP)))
        storageActions.addView(clearFavoritesBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(BUTTON_HEIGHT_DP), left = 8f))
        storagePanel.addView(storageActions)
        column.addView(storagePanel, linearParams(top = PANEL_TOP_DP))

        // vc25 A：整张「关于与许可」卡片已删除（panel(关于与许可) + LicenseSummary.aboutRows 的 菜谱许可 / 封面许可 /
        // 网页图说明 / 逐图署名 / 估算声明 / 免责说明 + 更新说明全部移除；设置页没有其它「来源与许可」入口；
        // assets/attribution.json、logic/LicenseSummary.kt 与数据不动）
        // vc28 页脚：一句 ZCOOL 小字（全稿 ZCOOL 只 3 处：顶栏标语 / 详情引文 / 这里）
        val footer = textView("— 一册宋体菜谱 · 慢慢做，好好吃 —", FOOTER_SP, color(R.color.t_3), minSp = 11f).apply {
            typeface = Fonts.tagline(this@SettingsActivity)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        column.addView(footer, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, top = 12f, bottom = 8f))

        // vc26（#3）：顶栏 attach 在内容之前，内容后加会排到顶栏之后 —— 再置顶一次（顶栏永远压住滚动内容）
        topNav?.bringToFront()
        wireFocus()
        // vc22 P0（audit-1223：设置页打开约 370ms 后自己跳回「推荐」）：初始焦点必须稳稳落在设置内容第一项
        // 「检查菜单更新」—— 同帧 post 一次 + 首帧布局后再校验一次（焦点为 null 或被系统默认焦点落到顶栏 → 拉回内容；
        // 顶栏 tab 一旦离焦，WA 的 dwell 立即取消，不会再触发 onSelect / 切回推荐）
        checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }
        // vc29（audit-1223 vc28\settings-01）：进入设置页停在**页首** —— 初始焦点「检查菜单更新」在首屏内（行高收紧到
        // 36 设计 dp 后，首屏可完整看到「设置」→「应用信息」→「数据包」→ 检查菜单更新），再把滚动位置显式归零，
        // 不再出现「一进来就被带到中段、顶部「应用信息」被截掉」；此后方向键导航照常滚动（8 设计 dp 安全余量）
        contentScroll.post { if (contentScroll.scrollY != 0) contentScroll.scrollTo(0, 0) }
        pullFocusToContentOnFirstLayout()
    }

    /**
     * 初始焦点兜底（vc22 P0）：首帧布局后再确认焦点在设置内容上；若为 null 或被系统默认焦点落到顶栏（tab / 齿轮）→
     * 拉回「检查菜单更新」。焦点已在内容上就撤掉监听（最多重试 20 次防呆）；不调用任何 focusTab。
     */
    private fun pullFocusToContentOnFirstLayout() {
        val guard = object : ViewTreeObserver.OnGlobalLayoutListener {
            private var tries = 0
            override fun onGlobalLayout() {
                val cur = currentFocus
                if (cur != null && !isNavView(cur)) {
                    root.viewTreeObserver.removeOnGlobalLayoutListener(this)
                    return
                }
                if (checkUpdateBtn.requestFocus() && checkUpdateBtn.isFocused) {
                    // vc29：拉回焦点后同样把滚动位置钉在页首（不让聚焦动作把页面带偏到中段）
                    contentScroll.scrollTo(0, 0)
                    root.viewTreeObserver.removeOnGlobalLayoutListener(this)
                } else if (++tries >= 20) {
                    root.viewTreeObserver.removeOnGlobalLayoutListener(this)
                }
            }
        }
        root.viewTreeObserver.addOnGlobalLayoutListener(guard)
    }

    /** 内容区顶部起点（设计 dp）：已挂公共顶栏 → `CONTENT_TOP_DP`；顶栏缺失时退回顶部安全区。 */
    private fun contentTopInsetDp(): Float =
        if (topNav != null) TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP

    private fun refreshClock() {
        val now = Calendar.getInstance()
        topNav?.setClock(HomeContent.clockLine(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)))
    }

    /** 顶栏 tab / 齿轮上的方向键：↓ 回设置项（检查菜单更新）；其余交系统。 */
    private fun onNavKey(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            checkUpdateBtn.requestFocus()
            return true
        }
        return false
    }

    private fun isNavView(view: View): Boolean {
        val nav = topNav ?: return false
        if (view === nav.settingsView()) return true
        return nav.tabViews().any { it === view }
    }

    /**
     * 顶栏 tab 停留（[TopNavBar] 去抖后回调，需最近有真实用户方向键）/ 点击 / OK 选中：进对应页面；
     * 设置页无当前 tab（`attachTopNav(currentTab = null)`，5 个 tab 无高亮、不自动聚焦）；
     * 切页防堆栈（vc22）统一走 [TopNavBar.switchTab]（CLEAR_TOP | SINGLE_TOP + finish 本页）；
     * 回首页带 [MainActivity.EXTRA_FOCUS_NAV_TAB]。
     */
    private fun onNavTabSelected(tab: TopNavTab) {
        when (tab) {
            TopNavTab.RECOMMEND -> TopNavBar.switchTab(
                this,
                Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true),
            )
            TopNavTab.CATALOG -> TopNavBar.switchTab(this, CatalogActivity.intent(this, null))
            TopNavTab.FAVORITES -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_FAVORITES))
            TopNavTab.RECENT -> TopNavBar.switchTab(this, CollectionActivity.intent(this, CollectionActivity.MODE_RECENT))
            TopNavTab.SEARCH -> TopNavBar.switchTab(this, SearchActivity.intent(this, query = null))
        }
    }

    /**
     * 分组（vc28 宋韵食帖）：**细双线分组头**（WA 的 [TvSurfaces.doubleRuleH]：1px rule_strong + 2 设计 dp gap + 1px rule_soft）
     * + **宋体 600 15 设计 sp 分组名**（t_1）+ 行（vc29 行高 [ROW_HEIGHT_DP] = 36 设计 dp，label 黑体 11 设计 sp，值黑体 12 设计 sp）。
     * 不再用纸卡底（纸底只留给覆盖层）；分组之间留 [PANEL_TOP_DP]（18 设计 dp）。
     */
    private fun panel(title: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        clipChildren = false
        val rule = View(this@SettingsActivity).apply { background = TvSurfaces.doubleRuleH(this@SettingsActivity) }
        addView(rule, linearParams(width = ViewGroup.LayoutParams.MATCH_PARENT, height = dp(RULE_HEIGHT_DP)))
        val titleView = textView(title, PANEL_TITLE_SP, color(R.color.t_1))
        titleView.typeface = Fonts.serifSemiBold(this@SettingsActivity)
        TextMetrics.applySafeTitle(titleView)
        // vc38（M-02）：分组名回收不可见上下 font padding（负竖向 margin，保留 applySafeTitle 完整行盒 → 不裁字），
        // 每处分组头行盒约省 26 设计 dp，设置页首屏重新容纳 设置→应用信息→数据包→回滚→更新→检查菜单更新。
        addView(
            titleView,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, top = RULE_TITLE_TOP_DP).apply {
                topMargin -= dp(PANEL_TITLE_TRIM_TOP_DP)
                bottomMargin = -dp(PANEL_TITLE_TRIM_BOTTOM_DP)
            },
        )
    }

    /**
     * 一行「标签 + 值」（vc28 宋韵食帖）：**行高 [ROW_HEIGHT_DP] 36 设计 dp**（vc29 收紧：56 太稀疏）；label 黑体 11 设计 sp（t_3，t_3 只做弱辅助）、
     * 值黑体 12 设计 sp（t_1）；返回 (行, 值 TextView)，便于动态刷新。
     */
    private fun valueRow(label: String): Pair<LinearLayout, TextView> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ROW_HEIGHT_DP))
        row.addView(
            textView(label, LABEL_SP, color(R.color.t_3), minSp = 11f),
            LinearLayout.LayoutParams(dp(LABEL_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        val value = textView("", VALUE_SP, color(R.color.t_1)).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(1f, 1.25f)
        }
        row.addView(value, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return row to value
    }

    private fun infoRow(label: String, value: String): LinearLayout {
        val (row, valueView) = valueRow(label)
        valueView.text = value
        return row
    }

    /**
     * D-pad 焦点顺序（vc24 重写：按屏幕从上到下实际视图顺序硬接线，修掉 vc23「检查菜单更新↓→检查应用更新↓→
     * 回滚(跳回上)↓→清空最近↓×6 卡住 / 清空最近↑→回滚跳两项」的错乱）：
     *
     * 屏幕从上到下：**回滚到内置数据包**（有外部包时才在）→ **检查菜单更新** → **检查应用更新**（同行右侧：
     * 下载中 **取消下载**）→ **清空最近观看** → **清空收藏**（同一行左右互通）。
     * - ↓ 链：回滚 → 检查菜单更新 → 检查应用更新 → 清空最近观看 → 清空收藏 →（末项自停）
     * - ↑ 链反向：清空收藏 → 清空最近观看 → 检查应用更新 → 检查菜单更新 → 回滚 → 顶栏
     * - 首项（有回滚则回滚，否则检查菜单更新）↑ → 顶栏锚点（「推荐」tab id，无高亮 tab 的落点）；顶栏 tab / 齿轮 ↓ → 首项
     * - 同一行：检查应用更新 ↔ 取消下载（下载中）、清空最近观看 ↔ 清空收藏；行首 ← / 行尾 → 原地停住
     */
    private fun wireFocus() {
        val rollback = rollbackBtn
        val first: View = rollback ?: checkUpdateBtn
        // 顶栏 tab / 齿轮 ↓ → 内容首项；返回「首项 ↑」要落的顶栏锚点 id（顶栏无当前 tab）
        val upId = wireNavFocus(first)
        // 首项 ↑ → 顶栏
        first.nextFocusUpId = upId
        if (rollback != null) {
            rollback.nextFocusUpId = upId
            rollback.nextFocusDownId = checkUpdateBtn.id
        }
        // ↓ 链：检查菜单更新 → 检查应用更新 → 清空最近观看 → 清空收藏
        HorizontalFocusGuard.lockHorizontalSelf(checkUpdateBtn)
        checkUpdateBtn.nextFocusUpId = if (rollback != null) rollback.id else upId
        checkUpdateBtn.nextFocusDownId = appCheckBtn.id
        // 同行右：取消下载（仅下载中可见）与检查应用更新左右互通；↑ 同检查应用更新，↓ 同进清空最近观看
        appCheckBtn.nextFocusUpId = checkUpdateBtn.id
        appCheckBtn.nextFocusDownId = clearRecentBtn.id
        appCancelBtn.nextFocusUpId = checkUpdateBtn.id
        appCancelBtn.nextFocusDownId = clearRecentBtn.id
        HorizontalFocusGuard.wireHorizontalRow(listOf(appCheckBtn, appCancelBtn))
        // ↓ 链续：清空最近观看 → 清空收藏（同行左右互通）；↑ 反向：清空收藏 → 清空最近观看 → 检查应用更新
        clearRecentBtn.nextFocusUpId = appCheckBtn.id
        clearRecentBtn.nextFocusDownId = clearFavoritesBtn.id
        clearRecentBtn.nextFocusRightId = clearFavoritesBtn.id
        clearFavoritesBtn.nextFocusUpId = clearRecentBtn.id
        // 末项 ↓ 自停（指向自己）
        clearFavoritesBtn.nextFocusDownId = clearFavoritesBtn.id
        clearFavoritesBtn.nextFocusLeftId = clearRecentBtn.id
        // 行首 ← / 行尾 → 原地停住（消费事件，不让系统默认焦点搜索跨区乱跳）
        // vc32（G-11）：若同行另一颗清空按钮已置灰（不可聚焦），该方向也原地停住（不跨区乱跳）
        clearRecentBtn.setOnKeyListener { _, keyCode, event ->
            stayOnEdge(keyCode, event, KeyEvent.KEYCODE_DPAD_LEFT) ||
                (!clearFavoritesBtn.isFocusable && stayOnEdge(keyCode, event, KeyEvent.KEYCODE_DPAD_RIGHT))
        }
        clearFavoritesBtn.setOnKeyListener { _, keyCode, event ->
            stayOnEdge(keyCode, event, KeyEvent.KEYCODE_DPAD_RIGHT) ||
                (!clearRecentBtn.isFocusable && stayOnEdge(keyCode, event, KeyEvent.KEYCODE_DPAD_LEFT))
        }
        // vc32（G-11）：按「清空最近 / 清空收藏」当前可用态重排焦点链（跳过置灰项）
        wireStorageFocus(store.recentCount() > 0, store.favoriteCount() > 0)
        // 检查应用更新：未下载（取消下载不可见）时按 → 原地停住；下载中交给 nextFocusRightId = 取消下载
        appCheckBtn.setOnKeyListener { _, keyCode, event ->
            event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && !appDownloading
        }
        // 取消下载在行尾：按 → 原地停住
        appCancelBtn.setOnKeyListener { _, keyCode, event -> stayOnEdge(keyCode, event, KeyEvent.KEYCODE_DPAD_RIGHT) }
    }

    /**
     * vc32（G-11）：存储区焦点链按「清空最近观看 / 清空收藏」是否可用重排 —— 0 条的按钮不可聚焦，
     * ↓ / ↑ / ← / → 自动跳过置灰项（两者都置灰时检查应用更新 ↓ 自停）。
     */
    private fun wireStorageFocus(recentOn: Boolean, favoritesOn: Boolean) {
        if (!::appCheckBtn.isInitialized || !::clearRecentBtn.isInitialized || !::clearFavoritesBtn.isInitialized) return
        appCheckBtn.nextFocusDownId = when {
            recentOn -> clearRecentBtn.id
            favoritesOn -> clearFavoritesBtn.id
            else -> appCheckBtn.id
        }
        appCancelBtn.nextFocusDownId = appCheckBtn.nextFocusDownId
        clearRecentBtn.nextFocusDownId = if (favoritesOn) clearFavoritesBtn.id else clearRecentBtn.id
        clearFavoritesBtn.nextFocusUpId = if (recentOn) clearRecentBtn.id else appCheckBtn.id
        HorizontalFocusGuard.wireHorizontalRow(listOf(clearRecentBtn, clearFavoritesBtn))
    }

    /** 行首 ← / 行尾 → 原地停住：ACTION_DOWN 且是 [edgeKey] 时消费事件（焦点不动）。 */
    private fun stayOnEdge(keyCode: Int, event: KeyEvent, edgeKey: Int): Boolean =
        event.action == KeyEvent.ACTION_DOWN && keyCode == edgeKey

    /**
     * 顶栏 ↔ 设置项焦点链：顶栏 tab / 齿轮 ↓ → 内容首项 [firstContent]（回滚或检查菜单更新）；
     * 返回「首项 ↑」的顶栏锚点 id（「推荐」tab；顶栏 currentTab = null，不调任何 focusTab）。
     */
    private fun wireNavFocus(firstContent: View): Int {
        val nav = topNav ?: return View.NO_ID
        val anchor = ensureNavViewIds()
        nav.tabViews().forEach { view -> view.nextFocusDownId = firstContent.id }
        nav.settingsView().nextFocusDownId = firstContent.id
        return anchor
    }

    /** 给 WA 的顶栏视图补上稳定 id（页面接 nextFocus 链用），返回「推荐」tab 的 id。 */
    private fun ensureNavViewIds(): Int {
        val nav = topNav ?: return View.NO_ID
        nav.tabViews().forEach { v -> if (v.id == View.NO_ID) v.id = View.generateViewId() }
        val gear = nav.settingsView()
        if (gear.id == View.NO_ID) gear.id = View.generateViewId()
        return nav.tabView(TopNavTab.RECOMMEND).id
    }

    private fun packTitle(pack: MenuPack): String =
        if (pack.isBuiltin) "内置数据包 · 第 ${pack.packVersion} 版" else "已下载数据包 v${pack.packVersion}"

    private fun packContentLine(pack: MenuPack): String = buildString {
        append(repo.recipeCount).append(" 道菜谱")
        append(" · ").append(coverCount(Recipe.COVER_STATUS_HAS_COVER)).append(" 张封面")
        val placeholders = coverCount(Recipe.COVER_STATUS_PLACEHOLDER)
        if (placeholders > 0) append(" · 占位封面 ").append(placeholders).append(" 道")
        append(" · ").append(pack.manifest.sources.size).append(" 个来源")
    }

    private fun coverCount(status: String): Int =
        repo.allRecipes().count { it.coverStatus == status }

    // ---------------------------------------------------------------- 状态刷新

    private fun updateTexts() {
        val favorites = store.favoriteCount()
        val recent = store.recentCount()
        if (::storageValue.isInitialized) {
            // vc32（G-14）：全站菜谱计数统一量词「道」（最近观看也写 N 道）
            storageValue.text = "收藏 $favorites 道 · 最近观看 $recent 道"
        }
        refreshStorageButtons(favorites, recent)
        renderUpdateUi()
        renderAppUpdateUi()
    }

    /**
     * vc32（G-11）：本地收藏 / 最近 0 条时，对应「清空收藏 / 清空最近观看」置灰（alpha [CLEAR_DISABLED_ALPHA] = 0.45）、
     * 不可聚焦 / 不可点；焦点链按可用态跳过置灰项；若焦点正好落在刚置灰的按钮上则移到最近可用按钮。
     */
    private fun refreshStorageButtons(favorites: Int, recent: Int) {
        if (!::clearRecentBtn.isInitialized || !::clearFavoritesBtn.isInitialized) return
        val recentOn = recent > 0
        val favoritesOn = favorites > 0
        bindClearButton(clearRecentBtn, recentOn)
        bindClearButton(clearFavoritesBtn, favoritesOn)
        wireStorageFocus(recentOn, favoritesOn)
        root.post {
            if (!loaded) return@post
            val cur = currentFocus ?: return@post
            val lost = (cur === clearRecentBtn && !recentOn) || (cur === clearFavoritesBtn && !favoritesOn)
            if (lost) focusAfterStorageChange()
        }
    }

    /** 清空 / 置灰后把焦点落到最近的可用按钮（其余清空按钮可用则优先，否则回「检查应用更新」）。 */
    private fun focusAfterStorageChange() {
        if (!::clearRecentBtn.isInitialized || !::clearFavoritesBtn.isInitialized || !::appCheckBtn.isInitialized) return
        val target = when {
            store.recentCount() > 0 -> clearRecentBtn
            store.favoriteCount() > 0 -> clearFavoritesBtn
            else -> appCheckBtn
        }
        if (target.isFocusable) target.requestFocus()
    }

    /** 清空按钮可用态：可用 = 正常描边 / 可点 / 可聚焦；0 条 = 置灰 0.45、不可聚焦 / 不可点。 */
    private fun bindClearButton(button: TextView, enabled: Boolean) {
        button.isEnabled = enabled
        button.isFocusable = enabled
        button.isFocusableInTouchMode = false
        button.isClickable = enabled
        button.alpha = if (enabled) 1f else CLEAR_DISABLED_ALPHA
    }

    // ---------------------------------------------------------------- 应用自更新（WP1.8–10）

    /** 刷新应用自更新区：当前版本 / 状态行 / 按钮文案与禁用态 / spinner / 取消按钮显隐与焦点右链。 */
    private fun renderAppUpdateUi() {
        if (!::appUpdateStatusValue.isInitialized) return
        val app = application as HowToCookApplication
        appVersionValue.text = "v${BuildConfig.VERSION_NAME}"
        appUpdateStatusValue.text = when {
            appBusyStatus != null -> appBusyStatus
            appUpdateStatusSummary != null -> appUpdateStatusSummary
            else -> "尚未检查"
        }
        appCheckBtn.text = when {
            appDownloading -> "正在下载…"
            appBusyButtonLabel != null -> appBusyButtonLabel
            appUpdateFailed -> "重试"
            else -> "检查应用更新"
        }
        // vc32（G-11）：同「检查菜单更新」—— 进行中保持焦点在原按钮（置灰 + isClickable=false，不设 isEnabled=false）
        val appHadFocus = appCheckBtn.isFocused
        appCheckBtn.isClickable = !appBusy
        appCheckBtn.isFocusable = true
        appCheckBtn.alpha = if (appBusy) 0.45f else 1f
        if (appHadFocus && !appCheckBtn.isFocused) appCheckBtn.requestFocus()
        appUpdateSpinner.visibility = if (appBusy) View.VISIBLE else View.GONE
        appCancelBtn.visibility = if (appDownloading) View.VISIBLE else View.GONE
        appCancelBtn.isEnabled = appDownloading
        appCancelBtn.isFocusable = appDownloading
        HorizontalFocusGuard.wireHorizontalRow(listOf(appCheckBtn, appCancelBtn))
    }

    private fun checkAppUpdate() {
        if (appBusy || packBusy) return
        appUpdateFailed = false
        appPendingManifest = null
        appBusyStatus = "正在检查应用更新…"
        appBusyButtonLabel = "正在检查…"
        renderAppUpdateUi()
        val app = application as HowToCookApplication
        val currentName = BuildConfig.VERSION_NAME
        lifecycleScope.launch {
            val outcome = try {
                app.appUpdateClient.check()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                AppUpdateCheckOutcome.Failed("网络请求失败（${t.javaClass.simpleName}）")
            } finally {
                appBusyStatus = null
                appBusyButtonLabel = null
                if (!isFinishing && !isDestroyed) renderAppUpdateUi()
            }
            if (isFinishing || isDestroyed) return@launch
            val summary = outcome.summaryText(currentName)
            appUpdateStatusSummary = summary
            appUpdateFailed = outcome is AppUpdateCheckOutcome.Failed
            if (outcome is AppUpdateCheckOutcome.Available) appPendingManifest = outcome.manifest
            renderAppUpdateUi()
            toast(summary)
            if (outcome is AppUpdateCheckOutcome.Available) promptAppUpdate(outcome.manifest)
        }
    }

    private fun promptAppUpdate(manifest: AppUpdateManifest) {
        val app = application as HowToCookApplication
        val currentName = BuildConfig.VERSION_NAME
        showGuardedDialog(
            TvConfirmDialog(
                context = this,
                title = "发现新版本 v${manifest.versionName}（当前 $currentName）",
                message = "当前 ${app.appUpdateClient.currentVersionLabel()} · 新版本 ${manifest.versionLabel()}" +
                    " · ${formatUpdateSize(manifest.size)}。\n" +
                    "下载后校验大小、SHA-256、应用标识、版本与签名；失败或过慢会自动换线路。",
                confirmText = "更新",
                cancelText = "稍后",
                onConfirm = { startAppDownload(manifest) },
                onCancel = {
                    appUpdateStatusSummary = "已推迟 v${manifest.versionName} 的更新提示"
                    appPendingManifest = null
                    renderAppUpdateUi()
                },
            ),
        )
    }

    private fun startAppDownload(manifest: AppUpdateManifest) {
        if (appBusy) return
        appUpdateFailed = false
        appPendingManifest = manifest
        appDownloading = true
        appBusyStatus = "正在下载 v${manifest.versionName}… 0%"
        appBusyButtonLabel = "正在下载…"
        renderAppUpdateUi()
        appCancelBtn.post { if (appCancelBtn.visibility == View.VISIBLE) appCancelBtn.requestFocus() }
        val app = application as HowToCookApplication
        lifecycleScope.launch {
            val downloadOutcome = try {
                app.appUpdateClient.download(manifest) { done, total, speedKb ->
                    val percent = com.yexingyu.howtocook.tv.data.AppUpdatePolicy.percent(done, total)
                    runOnUiThread {
                        if (isFinishing || isDestroyed || !appDownloading) return@runOnUiThread
                        appBusyStatus = "正在下载 ${percent}% · ${speedKb} KB/s"
                        renderAppUpdateUi()
                    }
                }
            } catch (c: CancellationException) {
                appDownloading = false
                appBusyStatus = null
                appBusyButtonLabel = null
                if (!isFinishing && !isDestroyed) {
                    appUpdateStatusSummary = "已取消下载"
                    renderAppUpdateUi()
                }
                throw c
            } finally {
                appDownloading = false
            }
            if (isFinishing || isDestroyed) return@launch
            when (downloadOutcome) {
                is AppUpdateDownloadOutcome.Failed -> {
                    appBusyStatus = null
                    appBusyButtonLabel = null
                    appUpdateStatusSummary = downloadOutcome.reason
                    appUpdateFailed = true
                    renderAppUpdateUi()
                    toast(downloadOutcome.reason)
                    appCheckBtn.requestFocus()
                }
                is AppUpdateDownloadOutcome.Success -> {
                    appBusyStatus = "正在校验安装包…"
                    appBusyButtonLabel = "正在校验…"
                    renderAppUpdateUi()
                    val verifyOutcome = try {
                        app.appUpdateClient.verify(downloadOutcome.file, manifest)
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        AppUpdateVerifyOutcome.Failed("安装包校验失败（${t.javaClass.simpleName}）")
                    }
                    appBusyStatus = null
                    appBusyButtonLabel = null
                    when (verifyOutcome) {
                        is AppUpdateVerifyOutcome.Failed -> {
                            appUpdateStatusSummary = verifyOutcome.reason
                            appUpdateFailed = true
                            renderAppUpdateUi()
                            toast(verifyOutcome.reason)
                        }
                        is AppUpdateVerifyOutcome.Ok -> {
                            when (val install = app.appUpdateClient.install(downloadOutcome.file)) {
                                AppUpdateInstallOutcome.NeedPermission -> {
                                    appUpdateStatusSummary = "需要允许「安装未知应用」后重试"
                                    appUpdateFailed = true
                                    renderAppUpdateUi()
                                    toast("请在系统设置中允许本应用安装应用，返回后再点「重试」")
                                    app.appUpdateClient.openUnknownSourcesSettings()
                                }
                                AppUpdateInstallOutcome.Launched -> {
                                    appUpdateStatusSummary =
                                        "已校验并调起系统安装器（${downloadOutcome.mirror} 线路）· 安装完成后重新打开应用"
                                    appUpdateFailed = false
                                    renderAppUpdateUi()
                                    toast("已调起系统安装器，请完成安装")
                                }
                                is AppUpdateInstallOutcome.Failed -> {
                                    appUpdateStatusSummary = install.reason
                                    appUpdateFailed = true
                                    renderAppUpdateUi()
                                    toast(install.reason)
                                }
                            }
                        }
                    }
                    appCheckBtn.requestFocus()
                }
            }
        }
    }

    private fun cancelAppDownload() {
        if (!appDownloading) return
        val app = application as HowToCookApplication
        app.appUpdateClient.cancelDownload()
        appDownloading = false
        appBusyStatus = null
        appBusyButtonLabel = null
        appUpdateStatusSummary = "已取消下载"
        renderAppUpdateUi()
        appCheckBtn.post { if (!appCheckBtn.isFocused) appCheckBtn.requestFocus() }
    }

    override fun onDestroy() {
        // 页面销毁时取消进行中的安装包下载（断开连接，避免后台空跑）
        if (appDownloading) runCatching { (application as HowToCookApplication).appUpdateClient.cancelDownload() }
        super.onDestroy()
    }

    /** 刷新「更新」分组：上次检查时间 + 最近结果 / 失败原因；按钮 loading / 重试 / 禁用态；spinner 显隐。 */
    private fun renderUpdateUi() {
        if (!::updateStatusValue.isInitialized) return
        val app = application as HowToCookApplication
        val activeVersion = app.activePack.packVersion
        val last = app.packStore.lastCheckAt
        val lastText = if (last > 0L) {
            "上次检查 ${CHECK_TIME_FORMAT.format(Date(last))}"
        } else {
            "上次检查：尚未检查"
        }
        val pending = app.updateCoordinator.pendingUpdate
        val summary = updateStatusSummary
        updateStatusValue.text = when {
            busyStatus != null -> busyStatus
            summary != null -> "$lastText · $summary"
            pending != null && pending.packVersion > activeVersion ->
                "$lastText · 发现新版本 v${pending.packVersion}（当前 v$activeVersion）"
            else -> lastText
        }
        checkUpdateBtn.text = when {
            busyButtonLabel != null -> busyButtonLabel
            updateFailed -> "重试"
            else -> "检查菜单更新"
        }
        // vc32（G-11）：进行中不把按钮设成 isEnabled=false（那会把焦点弹到「回滚到内置数据包」）——
        // 改为置灰 + isClickable=false（保留焦点在原按钮；OK 不再触发点击，点击处理仍有 packBusy 守卫）
        val hadFocus = checkUpdateBtn.isFocused
        checkUpdateBtn.isClickable = !packBusy
        checkUpdateBtn.isFocusable = true
        checkUpdateBtn.alpha = if (packBusy) 0.45f else 1f
        if (hadFocus && !checkUpdateBtn.isFocused) checkUpdateBtn.requestFocus()
        updateSpinner.visibility = if (packBusy) View.VISIBLE else View.GONE
    }

    // ---------------------------------------------------------------- 检查菜单更新 / 下载 / 回滚

    private fun checkMenuUpdate() {
        if (packBusy) return
        updateFailed = false
        busyStatus = "正在检查菜单数据包…"
        busyButtonLabel = "正在检查…"
        renderUpdateUi()
        val app = application as HowToCookApplication
        val activeVersion = app.activePack.packVersion
        lifecycleScope.launch {
            val outcome = try {
                app.packUpdateClient.checkManually(activeVersion)
            } catch (t: Throwable) {
                PackCheckOutcome.Failed("网络请求失败（${t.javaClass.simpleName}）")
            } finally {
                busyStatus = null
                busyButtonLabel = null
            }
            if (isFinishing || isDestroyed) return@launch
            val summary = outcome.summaryText(activeVersion)
            updateStatusSummary = summary
            updateFailed = outcome is PackCheckOutcome.Failed
            renderUpdateUi()
            toast(summary)
            if (outcome is PackCheckOutcome.Available) promptUpdate(outcome.manifest)
        }
    }

    private fun promptUpdate(manifest: RemotePackManifest) {
        val app = application as HowToCookApplication
        val currentVersion = app.activePack.packVersion
        showGuardedDialog(
            TvConfirmDialog(
                context = this,
                title = "发现新菜单数据包 v${manifest.packVersion}（当前 v$currentVersion）",
                message = "共 ${manifest.recipeCount} 道菜谱 · ${manifest.sources.size} 个来源 · ${formatPackSize(manifest.size)}。\n" +
                    "校验大小与 SHA-256 通过后才切换；失败保留当前数据包，可重试。",
                confirmText = "更新",
                cancelText = "稍后",
                onConfirm = { startPackUpdate(manifest) },
                onCancel = {
                    app.packUpdateClient.dismiss(manifest)
                    updateStatusSummary = "已推迟 v${manifest.packVersion} 的更新提示"
                    renderUpdateUi()
                },
            ),
        )
    }

    private fun startPackUpdate(manifest: RemotePackManifest) {
        if (packBusy) return
        updateFailed = false
        busyStatus = "正在下载并校验数据包 v${manifest.packVersion}…"
        busyButtonLabel = "正在更新…"
        renderUpdateUi()
        val app = application as HowToCookApplication
        lifecycleScope.launch {
            val outcome = try {
                app.packUpdateClient.install(manifest)
            } catch (t: Throwable) {
                PackInstallOutcome.Failed(t.message ?: t.javaClass.simpleName)
            } finally {
                busyStatus = null
                busyButtonLabel = null
            }
            if (isFinishing || isDestroyed) return@launch
            when (outcome) {
                is PackInstallOutcome.Installed -> {
                    toast("已更新到菜单数据包 v${outcome.packVersion}（${outcome.recipeCount} 道）")
                    recreate()
                }
                is PackInstallOutcome.Failed -> {
                    updateStatusSummary = "更新失败：${outcome.message}（可重试）"
                    updateFailed = true
                    renderUpdateUi()
                    toast("更新失败：${outcome.message}")
                }
            }
        }
    }

    private fun confirmRollback() {
        if (packBusy) return
        val app = application as HowToCookApplication
        val active = app.activePack
        val activeText = if (!active.isBuiltin) "已下载数据包（v${active.packVersion}）" else "外部数据包记录"
        showGuardedDialog(
            TvConfirmDialog(
                context = this,
                title = "回滚到内置数据包？",
                message = "将删除${activeText}并恢复内置数据包。收藏与最近观看保留。",
                confirmText = "回滚",
                cancelText = "取消",
                danger = true,
                onConfirm = { doRollback() },
            ),
        )
    }

    private fun doRollback() {
        if (packBusy) return
        busyStatus = "正在回滚到内置数据包…"
        busyButtonLabel = "正在回滚…"
        renderUpdateUi()
        val app = application as HowToCookApplication
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { runCatching { app.rollbackToBuiltinPack() } }
            } finally {
                busyStatus = null
                busyButtonLabel = null
            }
            if (isFinishing || isDestroyed) return@launch
            result.fold(
                onSuccess = { loadedPack ->
                    toast("已回滚到内置数据包 v${loadedPack.pack.packVersion}（${loadedPack.repository.recipeCount} 道）")
                    recreate()
                },
                onFailure = { error ->
                    updateStatusSummary = "回滚失败：${error.message ?: error.javaClass.simpleName}"
                    renderUpdateUi()
                    toast("回滚失败")
                },
            )
        }
    }

    // ---------------------------------------------------------------- 清空

    private fun confirmClearRecent() {
        if (store.recentCount() == 0) {
            toast("没有最近观看记录")
            return
        }
        showGuardedDialog(
            TvConfirmDialog(
                context = this,
                title = "清空最近观看？",
                message = "将删除 ${store.recentCount()} 道最近观看记录，操作不可撤销。",
                confirmText = "清空",
                cancelText = "取消",
                danger = true,
                onConfirm = {
                    store.clearRecents()
                    toast("已清空最近观看")
                    updateTexts()
                    root.post { focusAfterStorageChange() }
                },
            ),
        )
    }

    private fun confirmClearFavorites() {
        if (store.favoriteCount() == 0) {
            toast("没有收藏")
            return
        }
        showGuardedDialog(
            TvConfirmDialog(
                context = this,
                title = "清空收藏？",
                message = clearFavoritesMessage(store.favoriteCount()),
                confirmText = "清空",
                cancelText = "取消",
                danger = true,
                onConfirm = {
                    store.clearFavorites()
                    toast("已清空收藏")
                    updateTexts()
                    root.post { focusAfterStorageChange() }
                },
            ),
        )
    }

    /** Dialog 拥有独立 Window（不经过 TvActivity.dispatchKeyEvent），需为按钮行与 Window 补齐水平带守卫。 */
    private fun showGuardedDialog(dialog: TvConfirmDialog): TvConfirmDialog {
        dialog.show()
        dialog.window?.let { win ->
            val buttons = collectFocusableViews(win.decorView)
            if (buttons.size > 1) {
                HorizontalFocusGuard.wireHorizontalRow(buttons)
            } else if (buttons.size == 1) {
                HorizontalFocusGuard.lockHorizontalSelf(buttons[0])
            }
            val origCallback = win.callback
            if (origCallback != null) {
                win.callback = object : Window.Callback by origCallback {
                    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                        if (origCallback.dispatchKeyEvent(event)) return true
                        if (event.action == KeyEvent.ACTION_DOWN && HorizontalFocusGuard.isHorizontalKey(event.keyCode)) {
                            return HorizontalFocusGuard.handleUnconsumedHorizontalKey(win.currentFocus, event.keyCode)
                        }
                        return false
                    }
                }
            }
        }
        return dialog
    }

    private fun collectFocusableViews(root: View): List<View> {
        val result = ArrayList<View>()
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE) return
            if (v.isFocusable) result.add(v)
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    walk(v.getChildAt(i))
                }
            }
        }
        walk(root)
        return result
    }

    companion object {
        /**
         * vc30（QA-VC28-12）清空收藏确认弹窗正文（纯逻辑，可单测）：
         * N == 1 不说「全部 1 道」，用「将删除 1 道收藏，操作不可撤销。」（与「清空最近观看」弹窗同句式）；
         * N > 1 才用「将删除全部 N 道收藏，操作不可撤销。」。
         */
        fun clearFavoritesMessage(count: Int): String =
            if (count == 1) "将删除 1 道收藏，操作不可撤销。"
            else "将删除全部 $count 道收藏，操作不可撤销。"

        private val CHECK_TIME_FORMAT = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

        /** 页面标题字号（vc28 宋体 700 · 22 设计 sp = 44px，notes ① 页标题档）。 */
        private const val PAGE_TITLE_SP = 22f

        /** 页面标题行高度（设计 dp）：34 = 68px（容 22 设计 sp 标题行盒 + 顶栏下方留白）。 */
        private const val PAGE_TITLE_HEIGHT_DP = 30f

        /** 分组标题（vc28 宋体 600 · 15 设计 sp = 30px，t_1）。 */
        private const val PANEL_TITLE_SP = 15f

        /** 分组之间的间距（设计 dp）：18（细双线分组头之上）。 */
        private const val PANEL_TOP_DP = 10f

        /** 分组头细双线视图高度（设计 dp）：3 = 1px rule_strong + 2 设计 dp gap + 1px rule_soft。 */
        private const val RULE_HEIGHT_DP = 3f

        /** 细双线与分组名之间的间距（设计 dp）：8。 */
        private const val RULE_TITLE_TOP_DP = 6f

        /** 行 label（辅助档 11 设计 sp = 22px，黑体 400）。 */
        private const val LABEL_SP = 11f

        /** 行 value（正文档 12 设计 sp = 24px，黑体 400）。 */
        private const val VALUE_SP = 12f

        /** 行 label 列宽（设计 dp）：76 = 152px（≈150px），左列固定宽 + 右列值左对齐。 */
        private const val LABEL_WIDTH_DP = 76f

        /** 内容区最大宽度（设计 dp）：580 = 1160px @1080p（居中，避免大屏左侧拥挤与右侧大面积留白）。 */
        private const val CONTENT_MAX_WIDTH_DP = 580f

        /** 滚动区上下安全内距（设计 dp）：8 = 16px，避免组标题贴近/被顶栏双线裁切。 */
        private const val SCROLL_TOP_PAD_DP = 8f
        private const val SCROLL_BOTTOM_PAD_DP = 8f

        /** 行高（设计 dp）：36 = 72px（vc29 收紧：vc28 用 56 行距过大、首屏信息太少；label 11 / 值 12 单行或两行都容得下）。 */
        private const val ROW_HEIGHT_DP = 36f

        /** 页脚 ZCOOL 小字字号（设计 sp）：12 = 24px（notes ① 标语·引文·页码档）。 */
        private const val FOOTER_SP = 12f

        /** 按钮 / 胶囊字号（正文档 12.5 设计 sp = 25px）。 */
        private const val BUTTON_SP = 12.5f

        /** 按钮高度（设计 dp）：28 = 56px（vc28 按钮档：高 28 设计 dp、圆角 4 设计 dp；容 25px 字行盒）。 */
        private const val BUTTON_HEIGHT_DP = 28f

        /** 按钮行（回滚 / 检查菜单更新 / 检查应用更新 / 清空）顶部内距（设计 dp）：6（与行间 row 垂直留白一致）。 */
        private const val BUTTON_ROW_TOP_DP = 6f

        /**
         * vc38（M-02）：vc37 自检主盒（1920×1080 @ 240dpi，1 设计 dp = 2px）实测的标题完整行盒（设计 dp）——
         * Noto Serif SC 在 `includeFontPadding = true`（[TextMetrics.applySafeTitle]）下：
         * 页标题 22 设计 sp 行盒 131px = 65.5 设计 dp；分组名 15 设计 sp 行盒 91px = 45.5 设计 dp。
         */
        const val PAGE_TITLE_BOX_DP = 65.5f
        const val PANEL_TITLE_BOX_DP = 45.5f

        /**
         * vc38（M-02）：回收标题行盒上下不可见 font padding 的负竖向 margin（设计 dp）——同首页
         * `SECTION_HEAD_TRIM_V_DP` 做法，只收回字形之外的不可见留白（按主盒实测：页标题字形上 20.4 / 下 23.2；
         * 分组名字形上 13.9 / 下 16.6），保留字形上下 ≥ 2 设计 dp 余量，不裁字、不改 applySafeTitle 安全高。
         */
        const val PAGE_TITLE_TRIM_TOP_DP = 18f
        const val PAGE_TITLE_TRIM_BOTTOM_DP = 20f
        const val PANEL_TITLE_TRIM_TOP_DP = 12f
        const val PANEL_TITLE_TRIM_BOTTOM_DP = 14f

        /**
         * 滚动到焦点时给滚动视口上下留的余量（设计 dp）：8 = 16px —— 焦点按钮不紧贴顶栏（52 设计 dp）
         * 与底部提示条（内容视口底 = 屏幕底 − 38 设计 dp），保证滚动后焦点控件完整可见（vc24 C）。
         */
        const val SCROLL_FOCUS_PAD_DP = 8f

        /** 设置页滚动条宽度（设计 dp）：2（浅褐 rule_main #D9C9AE 圆角滑块，常显不淡出，与分类磁贴列一致）。 */
        const val SCROLLBAR_SIZE_DP = 2f

        /** 清空按钮不可用（0 条）时的置灰透明度（vc32 G-11）。 */
        const val CLEAR_DISABLED_ALPHA = 0.45f

        /**
         * vc38（M-02）设置页首屏纵向预算（设计 dp，从滚动视口顶算起）——与 [buildContent] / [panel] /
         * [valueRow] 的布局常量同源：滚动顶部内距 8 + 页标题行（≥ [PAGE_TITLE_HEIGHT_DP]，回收 font padding 后取较大者）
         * + 应用信息（3 行）+ 数据包（2 行 + 可选回滚按钮）+ 更新（1 行状态 + 检查菜单更新按钮）。
         * 结果 ≤ [settingsFirstScreenViewportHeightDp] 即「检查菜单更新」完整落在首屏（含焦点环余量）；
         * 默认参数 = vc38 修复后布局，把 trim 传 0 即 vc37 原布局（用于回归对照）。
         */
        fun settingsFirstScreenContentBottomDp(
            hasRollback: Boolean = true,
            pageTitleBoxDp: Float = PAGE_TITLE_BOX_DP,
            panelTitleBoxDp: Float = PANEL_TITLE_BOX_DP,
            pageTitleTrimTopDp: Float = PAGE_TITLE_TRIM_TOP_DP,
            pageTitleTrimBottomDp: Float = PAGE_TITLE_TRIM_BOTTOM_DP,
            panelTitleTrimTopDp: Float = PANEL_TITLE_TRIM_TOP_DP,
            panelTitleTrimBottomDp: Float = PANEL_TITLE_TRIM_BOTTOM_DP,
        ): Float {
            val pageTitleRow = maxOf(PAGE_TITLE_HEIGHT_DP, pageTitleBoxDp - pageTitleTrimTopDp - pageTitleTrimBottomDp)
            val panelTitleRow = panelTitleBoxDp - panelTitleTrimTopDp - panelTitleTrimBottomDp
            val panelHead = RULE_HEIGHT_DP + RULE_TITLE_TOP_DP + panelTitleRow
            val appInfo = panelHead + 3 * ROW_HEIGHT_DP
            val pack = panelHead + 2 * ROW_HEIGHT_DP +
                (if (hasRollback) BUTTON_ROW_TOP_DP + BUTTON_HEIGHT_DP else 0f)
            val update = panelHead + ROW_HEIGHT_DP + BUTTON_ROW_TOP_DP + BUTTON_HEIGHT_DP
            return SCROLL_TOP_PAD_DP + pageTitleRow +
                (PANEL_TOP_DP + appInfo) + (PANEL_TOP_DP + pack) + (PANEL_TOP_DP + update)
        }

        /** vc38（M-02）设置页首屏可视高度（设计 dp）= 540 − 顶栏 52 − 底部余量 38（提示条 28 + 10）。 */
        fun settingsFirstScreenViewportHeightDp(
            screenHeightDp: Float = UiScale.DESIGN_HEIGHT_DP,
            navHeightDp: Float = TopNavBar.CONTENT_TOP_DP,
            bottomMarginDp: Float = TvActivity.CONTENT_BOTTOM_MARGIN_DP,
        ): Float = screenHeightDp - navHeightDp - bottomMarginDp
    }
}
