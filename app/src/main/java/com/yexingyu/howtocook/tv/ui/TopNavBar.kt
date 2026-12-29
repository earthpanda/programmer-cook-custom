package com.yexingyu.howtocook.tv.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.SettingsActivity
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 0.5.1 全站顶栏导航（替代 v0.5.0 的左侧导航栏；所有页面共用，一行接入）：
 *
 * ```
 * // 在 Activity 的 buildContent() 里（root 已由 TvActivity.newRoot() 创建）：
 * val nav = TopNavBar.attach(root, TopNavTab.RECOMMEND, onSelect = { tab -> ... },
 *     autoFocusCurrentTab = false /* 冷启动首页不抢焦点；从其它页切来首页传 true */)
 * nav.setClock(...)
 * nav.setOfflineCount(repo.recipeCount)
 * // 或（rootView 由 TvActivity.newRoot() 记录，TvActivity 子类内更短）：
 * val nav = attachTopNav(TopNavTab.SEARCH, onSelect = { tab -> openTab(tab) })
 * ```
 *
 * 结构（来自 `design/v051-options/light/home-v3.html`）：
 * `[食印 seal_shi + 宋体 HowToCook] [推荐 / 分类 / 收藏 / 最近 / 搜索] ——空白 + 标语「今天好好吃饭了吗」（朱砂线头圆点）+ 空白—— [时间·问候] [● 离线 · N 道] [齿轮设置]`
 *
 * 交互与样式（v0.5.1 §9 实测反馈后）：
 * - vc28 宋韵食帖：当前 tab = **朱砂 `cinnabar` 文字 + 2dp 下划线**（无深褐药丸底）；
 *   vc29（QA-VC28-07）：下划线**居中文字正下方**、**与焦点环底边错开**（环贴 view 边 3px，下划线在文字下方 1dp 处）、
 *   **长度按文字实测宽**（`paint.measureText`，两字 ≈ 24 设计 dp；5 个 tab 等宽一致；测不到回落 17 设计 dp）；
 *   非激活 `t_2`；品牌 = 食印 `seal_shi` 17dp + 宋体 700 `HowToCook`；标语 ZCOOL + 两侧线头朱砂圆点；
 *   顶栏底 = 不透明纸色 `nav_bar_bg` + 底部细双线（`rule_strong` + `rule_soft`）；离线点 `offline_green`；
 *   **`currentTab` 可为 `null`**：本页不属于任何 tab（设置页）→ 5 个 tab 全部无选中样式、不参与 autoFocusCurrentTab
 *   （[setCurrentTab]`(null)` / [clearCurrentTab]`()`）；非空传参的旧调用完全兼容；
 * - 非当前 tab = `t_2` 次文字；焦点 = ring `#D9741F` 3px 环（[TvRadii.ringPx]），**不做放大**（vc21 全站取消焦点放大，
 *   [TvRadii.FOCUS_SCALE] = 1.0；焦点反馈只保留焦点环 + `card_2` 轻微底色变化）；
 * - **立即切换（vc26 去掉 dwell 延迟 + 用户按键门控）**：焦点因真实用户方向键（[USER_KEY_WINDOW_MS] = 800ms 内
 *   有过 ACTION_DOWN DPAD_*）落到某个**非当前** tab → 下一帧（`post(switchRunnable)`，≈16ms，≤1 帧 coalesce 只取最后落点）
 *   立即调 [onSelect] 切页；调 onSelect 前置 `switchInFlight` 防重复（本次页面 finish，忽略后续残余焦点事件）；
 *   任何焦点变化（tab 失焦 / 全局焦点离开顶栏）、任何按键 ACTION_DOWN、页面 pause、离开窗口都取消 pending；
 *   初始布局 / `requestFocus()` / [focusTab] / `autoFocusCurrentTab` / 无障碍或程序设焦（无真实方向键）不排程不触发；
 *   `currentTab == null`（设置页）时 5 个 tab 无选中、不自动聚焦任何 tab，没有真实用户按键也不触发；
 *   `tab == currentTab` 永不触发；点击（OK / 触摸）仍直接触发 [onSelect]（保留兜底）；
 * - **防堆栈切页约定**：各页 onSelect 用 [switchTab]`(activity, targetIntent)` —— `FLAG_ACTIVITY_CLEAR_TOP or
 *   FLAG_ACTIVITY_SINGLE_TOP` + `startActivity` + `finish()`（切回「推荐」= MainActivity 也 finish 当前页），
 *   使任意 tab 页 BACK 都直接回 MainActivity；
 * - **顶栏 ↑ 原地停住**：焦点在顶栏（tab / 齿轮）时按 ↑ 被 [dispatchKeyEvent] 吃掉，不跳走（vc18 P1-4）；
 * - 齿轮设置入口：可聚焦（焦点环 3px，`contentDescription = "设置"`，不放大），OK / 点击进 [SettingsActivity]；
 * - **实底遮挡**：顶栏自身背景为完全不透明的 `bg_1 → bg_0` 实底（下缘 [BAR_FADE_DP] 渐隐），
 *   并设 `elevation`（[BAR_ELEVATION_DP]）+ `bringToFront()`，保证 z-order 在滚动内容之上，内容不会透到顶栏字上；
 *   attach 后视图高 [CONTENT_TOP_DP]（0 .. 52 设计 dp，含顶部 [TOP_INSET_DP] 安全留白），实底从屏幕最顶端 y=0
 *   铺满到 bar 下缘，滚动内容不会从 top inset 那条缝里露出（vc17 主盒复检修复）；
 * - 所有颜色取自 `R.color.*` token，圆角 / 描边 / 尺寸取自 [TvRadii] 与本类常量，不写十六进制字面量；
 * - 所有视图 `clipChildren = false`，焦点环 / 暖光不会被顶栏裁切；文字四周留足 11 设计 dp 横向内边距，环不压字。
 */
class TopNavBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val tabViews = LinkedHashMap<TopNavTab, TextView>()
    private val clockView: TextView
    private val settingsButton: FrameLayout

    private var currentTab: TopNavTab? = TopNavTab.RECOMMEND
    private var onSelect: ((TopNavTab) -> Unit)? = null
    private var onSettings: (() -> Unit)? = null
    private var onTabFocused: ((TopNavTab?) -> Unit)? = null

    /** vc26 立即切换：待触发的 tab（同帧 ≤1 帧 coalesce，只取最后落点；null = 没有 pending）。 */
    private var pendingSwitchTab: TopNavTab? = null

    /** vc26：下一帧立即触发切换的 runnable（不再有 500ms dwell；焦点移走 / 按键 / 全局焦点变化 / 离窗 / pause 取消）。 */
    private val switchRunnable = Runnable { fireSwitch() }

    /** vc26 防重复触发：已调用 onSelect（本次页面即将 finish）→ 忽略后续残余焦点事件。 */
    private var switchInFlight: Boolean = false

    /** 挂载到的页面根容器（vc22：全局焦点变化监听用，离窗时摘掉）。 */
    private var hostRoot: View? = null

    /** vc22：全局焦点变化监听 —— 焦点离开顶栏（或变空）立即取消 pending 切换。 */
    private val globalFocusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus ->
        if (!isOwnFocus(newFocus)) cancelSwitch()
    }

    /** 当前选中（= 当前页面）的 tab；`null` = 本页不属于任何 tab（如设置页：5 个 tab 全部无选中样式）。 */
    val selectedTab: TopNavTab? get() = currentTab

    /** 是否有当前 tab（设置页等不属于任何 tab 的页面为 false）。 */
    val hasCurrentTab: Boolean get() = currentTab != null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
        setDesignPadding(SIDE_INSET_DP, 0f, SIDE_INSET_DP, 0f)
        // 实底遮挡：完全不透明的纸色 `nav_bar_bg` 实底 + 底部细双线（1px rule_strong + 4px gap + 1px rule_soft）
        // + 抬 elevation → 滚动内容永远压在顶栏下面（vc28 宋韵食帖）
        background = NavBarSolidDrawable(context)
        elevation = UiScale.dpf(BAR_ELEVATION_DP)

        // ---- 品牌：食印 seal_shi 17dp + 宋体 700 HowToCook（vc28 宋韵食帖；去掉旧火苗标）----
        val brand = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
        }
        val seal = ImageView(context).apply {
            setImageResource(R.drawable.seal_shi)
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        brand.addView(seal, LinearLayout.LayoutParams(UiScale.dp(BADGE_SIZE_DP), UiScale.dp(BADGE_SIZE_DP)))
        val brandText = context.textView(BRAND_TEXT, BRAND_SP, context.color(R.color.t_1), bold = true).apply {
            maxLines = 1
            gravity = Gravity.CENTER_VERTICAL
            // 宋体 700（Noto Serif SC Bold）：品牌字是「宋韵食帖」的题签
            typeface = Fonts.serifBold(context)
        }
        brand.addView(
            brandText,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = UiScale.dp(BRAND_GAP_DP)
            },
        )
        addView(
            brand,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = UiScale.dp(BRAND_MARGIN_END_DP)
            },
        )

        // ---- 5 个 tab：推荐 / 分类 / 收藏 / 最近 / 搜索 ----
        val tabsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        TopNavTab.entries.forEachIndexed { index, tab ->
            val tabView = buildTab(tab)
            tabsRow.addView(
                tabView,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, UiScale.dp(TAB_HEIGHT_DP)).apply {
                    marginStart = if (index == 0) 0 else UiScale.dp(TAB_GAP_DP)
                },
            )
            tabViews[tab] = tabView
        }
        addView(tabsRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        // ---- vc23 顶栏标语「书卷小楷」（非焦点装饰）：夹在 5 tab 与右侧时间之间，两侧 [weight=1] 空白让它居中于剩余空间 ----
        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val tagline = buildTagline()
        addView(tagline, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))

        // ---- 时间 · 问候 ----
        clockView = context.textView("", AUX_SP, context.color(R.color.t_2)).apply {
            maxLines = 1
            gravity = Gravity.CENTER_VERTICAL
        }
        addView(
            clockView,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = UiScale.dp(CLOCK_MARGIN_END_DP)
            },
        )

        // ---- 齿轮设置入口 ----
        settingsButton = FrameLayout(context).apply {
            clipChildren = false
            contentDescription = SETTINGS_DESC
            isFocusable = true
            isFocusableInTouchMode = false
            isClickable = true
            background = FocusVisual.buttonStates(
                context = context,
                tier = FocusTier.SMALL,
                radiusDesign = TvRadii.BADGE_DP,
                normalBg = Color.TRANSPARENT,
                normalStroke = context.color(R.color.line_1),
                focusedBg = context.color(R.color.paper_frame),
            )
            installFocusScale(TvRadii.FOCUS_SCALE)
            setOnClickListener { handleSettingsClick() }
        }
        settingsButton.addView(
            GearMarkView(context),
            FrameLayout.LayoutParams(UiScale.dp(GEAR_ICON_DP), UiScale.dp(GEAR_ICON_DP), Gravity.CENTER),
        )
        addView(
            settingsButton,
            LinearLayout.LayoutParams(UiScale.dp(GEAR_BOX_DP), UiScale.dp(GEAR_BOX_DP)),
        )

        wireHorizontalNavigation()
        setCurrentTab(currentTab)
    }

    /** 顶栏 5 个 tab + 右侧设置齿轮组成单行水平焦点链，首尾（推荐 ← 与 齿轮/搜索 →）钳位到自身。 */
    fun wireHorizontalNavigation() {
        HorizontalFocusGuard.wireHorizontalRow(tabViews.values.toList() + settingsButton)
    }

    /**
     * 构建单个 tab（vc28 宋韵食帖）：激活 = **朱砂 cinnabar 文字 + 2dp 短下划线**（去掉深褐药丸底）；
     * 非激活 = `t_2`；焦点 = ring 3px 环（vc21 不放大）+ 纸白淡底；tab 文字保持系统 sans 粗体（不走宋体 / 小楷）。
     * vc26 立即切换（焦点因真实用户方向键进入非当前 tab → 下一帧 [fireSwitch] 立即 onSelect）；
     * 点击 / OK 仍直接回调（兜底）。
     */
    private fun buildTab(tab: TopNavTab): TextView {
        val v = context.textView(tab.label, TAB_SP, context.color(R.color.t_2), bold = true)
        v.gravity = Gravity.CENTER
        v.maxLines = 1
        v.setDesignPadding(TAB_PAD_H_DP, 0f, TAB_PAD_H_DP, 0f)
        v.isClickable = true
        v.installFocusScale(TvRadii.FOCUS_SCALE) { focused ->
            if (focused) scheduleSwitch(tab) else if (pendingSwitchTab == tab) cancelSwitch()
            onTabFocused?.invoke(if (focused) tab else null)
        }
        v.setOnClickListener { onSelect?.invoke(tab) }
        // 激活 = 朱砂文字 + 文字正下方居中 2dp 下划线；焦点 = 3px ring；无深褐药丸底。
        // vc29（QA-VC28-07）：位置按文字度量（centerY + 文字半高 + 1dp 间隙，与焦点环底边错开），
        // 长度按文字实测宽（paint.measureText；5 个 tab 均两字 → 等宽一致，不再固定 17dp 偏短）
        val fm = v.paint.fontMetrics
        val textHalf = (fm.descent - fm.ascent) / 2f
        val textWidth = v.paint.measureText(tab.label)
        v.background = NavTabDrawable(context, textHalf, textWidth)
        v.setTextColor(
            Shapes.colorStateList(
                Shapes.STATE_SELECTED_FOCUSED to context.color(R.color.cinnabar),
                Shapes.STATE_SELECTED to context.color(R.color.cinnabar),
                Shapes.STATE_PRESSED to context.color(R.color.t_1),
                Shapes.STATE_FOCUSED to context.color(R.color.t_1),
                Shapes.STATE_DEFAULT to context.color(R.color.t_2),
            ),
        )
        return v
    }

    /**
     * 设置当前 tab（只改选中态，不触发 onSelect；同时取消任何待触发的停留切换）。
     * 传 `null`（或调 [clearCurrentTab]）= 本页不属于任何 tab：5 个 tab 全部无选中样式（设置页），
     * 其它页面照常传 [TopNavTab]（非空调用完全兼容）。
     */
    fun setCurrentTab(tab: TopNavTab?) {
        currentTab = tab
        cancelSwitch()
        tabViews.forEach { (t, view) -> view.isSelected = (t == tab) }
    }

    /** 清空当前 tab（= `setCurrentTab(null)`）：5 个 tab 全部取消选中（设置页用）。 */
    fun clearCurrentTab() {
        setCurrentTab(null)
    }

    /**
     * 顶栏已在屏幕最顶端：焦点在顶栏（tab / 齿轮）时按 ↑ 原地停住、不跳走（vc18 P1-4）。
     * 只拦 DPAD_UP；↓ / ← / → / OK 仍交给子 View 与页面自己的 OnKeyListener。
     * vc22/vc26：任何 ACTION_DOWN 都会取消 pending 切换（并清 in-flight）且刷新「最近用户按键」时间戳（[onKeyDown]）。
     * 因为 KeyEvent 只沿焦点视图的祖先链下发，内容区焦点时的 ↑ 不会进到这里。
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        onKeyDown(event)
        if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) return true
        return super.dispatchKeyEvent(event)
    }

    /** 焦点是否仍在顶栏自己身上（某个 tab 或齿轮）；用于全局焦点变化时判断是否要取消 pending 切换。 */
    private fun isOwnFocus(v: View?): Boolean =
        v != null && (v === settingsButton || tabViews.containsValue(v))

    /**
     * vc26 立即切换（去掉 500ms dwell，操作者：焦点一进入 tab 立即切页）：
     * 1) 先 `cancelSwitch()` —— 同帧（≤ 1 帧 coalesce）内多次焦点变化只保留最后落点；
     * 2) `switchInFlight` 直接返回（本次页面已触发切页，忽略后续残余焦点事件，防重复触发）；
     * 3) `tab == currentTab` 不排程（当前 tab / 初始聚焦当前 tab / 设置页无选中状态永不触发）；
     * 4) **真实用户按键门控**：只有最近 [USER_KEY_WINDOW_MS] 内有过用户方向键（ACTION_DOWN DPAD_*）才排程 ——
     *    初始布局、`requestFocus()` / [focusTab] / `autoFocusCurrentTab`、无障碍或程序设焦都不触发；
     * 5) `post(switchRunnable)`：下一帧（约 16ms，不是 500ms dwell）立即 `fireSwitch()` 调 onSelect 切页。
     */
    private fun scheduleSwitch(tab: TopNavTab) {
        cancelSwitch()
        if (switchInFlight) return
        if (tab == currentTab) return
        if (!hasRecentUserKey()) return
        pendingSwitchTab = tab
        post(switchRunnable)
    }

    /** 取消 pending 的立即切换（焦点移走 / 全局焦点变化 / 按键 ACTION_DOWN / 页面 pause / 窗口分离 / 切 tab 时调用）。 */
    private fun cancelSwitch() {
        removeCallbacks(switchRunnable)
        pendingSwitchTab = null
    }

    /**
     * 下一帧到：仍在焦点 + 已附着窗口 + 仍是非当前 tab + 最近仍有真实用户按键（≤ 窗口）才切；
     * 调 onSelect 前置 `switchInFlight = true`（本次页面 finish，忽略后续残余焦点事件，防重复触发）。
     */
    private fun fireSwitch() {
        val tab = pendingSwitchTab ?: return
        pendingSwitchTab = null
        if (switchInFlight) return
        val view = tabViews[tab] ?: return
        if (!view.isFocused || !isAttachedToWindow) return
        if (tab == currentTab) return
        if (!hasRecentUserKey()) return
        switchInFlight = true
        onSelect?.invoke(tab)
    }

    /** 齿轮点击：优先回调宿主；未给回调时——已在设置页则回上一页（finish），否则进 [SettingsActivity]。 */
    private fun handleSettingsClick() {
        val handler = onSettings
        if (handler != null) {
            handler()
            return
        }
        val ctx = context
        if (ctx is SettingsActivity) {
            ctx.finish()
            return
        }
        ctx.startActivity(Intent(ctx, SettingsActivity::class.java))
    }

    /**
     * vc23 顶栏标语「书卷小楷」（样式 C）：`●—— 今天好好吃饭了吗 ——●`。
     * - 字体：assets 里的 ZCOOL XiaoWei（[Fonts.tagline] 缓存一份 Typeface，不依赖系统字体 / 不用 emoji）；
     * - 文案：`今天好好吃饭了吗`，13.5 设计 sp（27px @主盒，走 UiScale 自适应小屏），字距 [TAGLINE_LETTER_SPACING]，
     *   颜色 token `tagline_text`；
     * - 两侧各一条 23×1 设计 dp 细线（`tagline_line`）+ 3 设计 dp 暖橙圆点（`tagline_dot`），线距文字 9 设计 dp；
     * - **非焦点装饰**：`isFocusable = false`、`isClickable = false`、`importantForAccessibility = NO`，
     *   不参与 D-pad / 无障碍焦点，不影响顶栏高度与其它控件位置（只用两侧 weight=1 空白居中于剩余空间）。
     */
    private fun buildTagline(): LinearLayout {
        val group = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            contentDescription = TAGLINE_TEXT
        }
        group.addView(
            taglineDot(),
            LinearLayout.LayoutParams(UiScale.dp(TAGLINE_DOT_DP), UiScale.dp(TAGLINE_DOT_DP)),
        )
        group.addView(
            taglineLine(),
            LinearLayout.LayoutParams(UiScale.dp(TAGLINE_LINE_LEN_DP), UiScale.dp(TAGLINE_LINE_THICK_DP)).apply {
                marginStart = UiScale.dp(TAGLINE_DOT_LINE_GAP_DP)
            },
        )
        val label = context.textView(TAGLINE_TEXT, TAGLINE_SP, context.color(R.color.tagline_text)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            letterSpacing = TAGLINE_LETTER_SPACING
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = false
            isClickable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        // vc25：字体工厂统一收敛到 ui/Fonts.kt（Fonts.tagline = ZCOOL XiaoWei，@Volatile 缓存，失败回退默认字体）
        label.typeface = Fonts.tagline(context)
        TextMetrics.applySafeTitle(label)
        group.addView(
            label,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = UiScale.dp(TAGLINE_LINE_TEXT_GAP_DP)
            },
        )
        group.addView(
            taglineLine(),
            LinearLayout.LayoutParams(UiScale.dp(TAGLINE_LINE_LEN_DP), UiScale.dp(TAGLINE_LINE_THICK_DP)).apply {
                marginStart = UiScale.dp(TAGLINE_LINE_TEXT_GAP_DP)
            },
        )
        group.addView(
            taglineDot(),
            LinearLayout.LayoutParams(UiScale.dp(TAGLINE_DOT_DP), UiScale.dp(TAGLINE_DOT_DP)).apply {
                marginStart = UiScale.dp(TAGLINE_DOT_LINE_GAP_DP)
            },
        )
        return group
    }

    /** 标语暖橙圆点（3 设计 dp = 6px，`tagline_dot` token）。 */
    private fun taglineDot(): View = View(context).apply {
        background = Shapes.oval(context.color(R.color.tagline_dot))
    }

    /** 标语两侧细线（23×1 设计 dp = 46×2px，`tagline_line` token）。 */
    private fun taglineLine(): View = View(context).apply {
        background = Shapes.roundRect(context.color(R.color.tagline_line), UiScale.dpf(TAGLINE_LINE_THICK_DP))
    }

    override fun onDetachedFromWindow() {
        cancelSwitch()
        attachedBars.remove(this)
        hostRoot?.let { root ->
            if (root.viewTreeObserver.isAlive) {
                root.viewTreeObserver.removeOnGlobalFocusChangeListener(globalFocusListener)
            }
        }
        hostRoot = null
        super.onDetachedFromWindow()
    }

    /** 右侧时间 · 问候文本（如 `18:30 · 晚饭时间`）。 */
    fun setClock(text: CharSequence) {
        clockView.text = text
    }

    /**
     * tab 切换回调：**立即切换**（vc26：真实用户方向键把焦点移入非当前 tab → 下一帧立即触发，无 dwell）或
     * 点击 / OK 时触发；程序设焦 / 初始聚焦当前 tab / 无真实用户按键不触发。
     * 页面在回调里请用 [switchTab]（CLEAR_TOP + SINGLE_TOP + finish）切页，避免 Activity 堆栈越切越深。
     */
    fun setOnTabSelected(listener: ((TopNavTab) -> Unit)?) {
        onSelect = listener
    }

    /** 齿轮设置入口点击回调；为 null 时默认：已在设置页 → `finish()` 回上一页，否则进 [SettingsActivity]。 */
    fun setOnSettingsClick(listener: (() -> Unit)?) {
        onSettings = listener
    }

    /** 焦点落在某个 tab / 离开顶栏 tab 时回调（供页面同步底部提示条）。 */
    fun setOnTabFocused(listener: ((TopNavTab?) -> Unit)?) {
        onTabFocused = listener
    }

    /** 取某个 tab 的视图（页面接焦点链 / 提示条用）。 */
    fun tabView(tab: TopNavTab): TextView = tabViews.getValue(tab)

    /** 全部 tab 视图（按 推荐 → 搜索 顺序）。 */
    fun tabViews(): List<TextView> = tabViews.values.toList()

    /** 设置齿轮视图（页面接焦点链 / 提示条用）。 */
    fun settingsView(): View = settingsButton

    /** 把焦点放到指定 tab（页面返回 / 切换后恢复焦点用；聚焦当前 tab 不会触发停留切换）。 */
    fun focusTab(tab: TopNavTab): Boolean = tabViews.getValue(tab).requestFocus()

    /** 把焦点放到齿轮设置入口（当前 tab 为 null 的页面，如设置页，可把默认焦点交给齿轮）。 */
    fun focusSettings(): Boolean = settingsButton.requestFocus()

    companion object {
        /** 顶栏高度（设计 dp）：32 = 64px @主盒。 */
        const val BAR_HEIGHT_DP = 32f

        /** 顶栏顶部安全留白（设计 dp）：20 = 40px。 */
        const val TOP_INSET_DP = 20f

        /** 顶栏左右安全边距（设计 dp）：40 = 80px（内容区同此边距）。 */
        const val SIDE_INSET_DP = 40f

        /** tab 高（设计 dp）：24 = 48px。 */
        const val TAB_HEIGHT_DP = 24f

        /** tab 横向内边距（设计 dp）：11 = 22px。 */
        const val TAB_PAD_H_DP = 11f

        /** tab 字号（导航档 12 设计 sp = 24px）。 */
        const val TAB_SP = 12f

        /** tab 间距（设计 dp）：3 = 6px。 */
        const val TAB_GAP_DP = 3f

        /** 品牌文字（vc28：宋体 700，33px @1080p = 16.5 设计 sp）。 */
        const val BRAND_SP = 16.5f

        /** 品牌文字固定为 HowToCook（不加 TV 后缀，与样张一致）。 */
        const val BRAND_TEXT = "HowToCook"

        /** 品牌食印（seal_shi）尺寸（设计 dp）：17 = 34px（vc28 宋韵食帖；旧火苗标 22dp 已撤）。 */
        const val BADGE_SIZE_DP = 17f

        /** 旧火苗图标尺寸常量（vc28 已不用火苗标，保留常量名防外部引用断裂）。 */
        const val FLAME_ICON_DP = 13f

        /** 激活 tab 下划线兜底宽（设计 dp）：17（vc29 起优先用实测文字宽，测不到时回落到这里）；高 1 设计 dp（2px），朱砂。 */
        const val TAB_UNDERLINE_DP = 17f
        const val TAB_UNDERLINE_THICK_DP = 1f

        /** 下划线与文字底部的间隙（设计 dp）：1 = 2px（vc29：下划线紧跟文字，不再贴药丸框底边）。 */
        const val TAB_UNDERLINE_GAP_DP = 1f

        /** 品牌图标与文字间距（设计 dp）：6 = 12px。 */
        const val BRAND_GAP_DP = 6f

        /** 品牌块与 tabs 的间距（设计 dp）：24 = 48px。 */
        const val BRAND_MARGIN_END_DP = 24f

        /** 辅助文字（时间 / 离线）字号（辅助档 10.5 设计 sp = 21px）。 */
        const val AUX_SP = 10.5f

        /** 时间文本右间距（设计 dp）：10 = 20px。 */
        const val CLOCK_MARGIN_END_DP = 10f

        /** 离线状态圆点直径（设计 dp）：4.5 = 9px。 */
        const val OFFLINE_DOT_DP = 4.5f

        /** 圆点与文字间距（设计 dp）：4 = 8px。 */
        const val OFFLINE_DOT_GAP_DP = 4f

        /** 离线状态右间距（设计 dp）：10 = 20px。 */
        const val OFFLINE_MARGIN_END_DP = 10f

        /** 齿轮按钮边长（设计 dp）：22 = 44px。 */
        const val GEAR_BOX_DP = 22f

        /** 齿轮图标（设计 dp）：12 = 24px。 */
        const val GEAR_ICON_DP = 12f

        /** 齿轮无障碍描述。 */
        const val SETTINGS_DESC = "设置"

        /** 齿轮按钮 / 页面 tab 的 view id 生成用 tag 前缀（页面接焦点链时可用 tag 查找）。 */
        const val TAG_TAB = "top_nav_tab"
        const val TAG_SETTINGS = "top_nav_settings"

        /**
         * vc26：顶栏切页**不再有 dwell 延迟**（去掉 vc22 的 500ms 停留）——焦点因真实用户方向键进入非当前 tab
         * 后下一帧（`post(switchRunnable)`，≈16ms，≤1 帧 coalesce 只取最后落点）**立即**调 onSelect 切页；
         * 本常量保留 = 0 作为口径（无延迟）。
         */
        const val SWITCH_DELAY_MS = 0L

        /**
         * 「真实用户按键」有效期（毫秒）= 800：切页只在最近 [USER_KEY_WINDOW_MS] 内出现过用户方向键
         * （ACTION_DOWN DPAD_*）时才排程 / 触发 —— 初始布局、requestFocus()、autoFocusCurrentTab、无障碍或
         * 程序设焦都不会触发切页。
         */
        const val USER_KEY_WINDOW_MS = 800L

        /** 最近一次用户方向键 ACTION_DOWN 的 uptimeMillis（0 = 还没有过）。 */
        @Volatile
        private var lastUserKeyAt: Long = 0L

        /** 当前已挂载的顶栏（按键 / pause 时统一取消 pending 切换）。 */
        private val attachedBars = CopyOnWriteArraySet<TopNavBar>()

        /** 方向键（用户真实移动焦点才会用到）：DPAD 四向。 */
        fun isDirectionKey(keyCode: Int): Boolean = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            -> true
            else -> false
        }

        /**
         * vc22/vc26：所有按键 ACTION_DOWN 统一入口（由 [TvActivity.dispatchKeyEvent] / [TopNavBar.dispatchKeyEvent] 调用）：
         * - 任何 ACTION_DOWN → 取消所有顶栏的 pending 立即切换并清 in-flight（绝不误触发 / 可再次触发）；
         * - 方向键 ACTION_DOWN → 刷新 [lastUserKeyAt]（后续焦点落到 tab 才允许排程 / 触发）。
         */
        @JvmStatic
        fun onKeyDown(event: KeyEvent) {
            if (event.action != KeyEvent.ACTION_DOWN) return
            cancelAllDwell()
            if (isDirectionKey(event.keyCode)) {
                lastUserKeyAt = SystemClock.uptimeMillis()
            }
        }

        /** 取消全部已挂载顶栏的 pending 切换并清 in-flight（页面 onPause / 按键 ACTION_DOWN / 程序设焦时调用）。 */
        @JvmStatic
        fun cancelAllDwell() {
            attachedBars.forEach { bar ->
                bar.cancelSwitch()
                bar.switchInFlight = false
            }
        }

        /** 最近 [USER_KEY_WINDOW_MS] 内是否有真实用户方向键（切页的用户按键门控）。 */
        @JvmStatic
        fun hasRecentUserKey(now: Long = SystemClock.uptimeMillis()): Boolean {
            val last = lastUserKeyAt
            if (last <= 0L) return false
            val dt = now - last
            return dt in 0..USER_KEY_WINDOW_MS
        }

        /**
         * 切 tab 约定（vc22 防 Activity 堆栈，各页 onSelect 里统一这么切页）：
         * ```
         * TopNavBar.switchTab(this, CatalogActivity.intent(this, null))  // 当前页 = 当前 tab 时 no-op，不要调
         * ```
         * 行为：给目标 Intent 加 `FLAG_ACTIVITY_CLEAR_TOP or FLAG_ACTIVITY_SINGLE_TOP` → `startActivity` →
         * `activity.finish()`（切回「推荐」= MainActivity 也 finish 当前页）。这样栈里始终只有
         * 「MainActivity → 当前 tab 页」，任意 tab 页按 BACK 都直接回 MainActivity，不会越切越深。
         * 当前页 == 当前 tab 时 TopNavBar 本身不触发（`tab == currentTab` no-op）。
         */
        @JvmStatic
        fun switchTab(activity: Activity, target: Intent) {
            target.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            activity.startActivity(target)
            activity.finish()
        }

        /** 顶栏实底下缘渐隐高度（设计 dp）：10 = 20px（下缘从 bg_1 渐隐到 bg_0，保证不透明遮挡）。 */
        const val BAR_FADE_DP = 10f

        /** vc23 顶栏标语文案（样式 C「书卷小楷」）。 */
        const val TAGLINE_TEXT = "今天好好吃饭了吗"

        /** 标语字体资源（站酷小薇 ZCOOL XiaoWei，OFL，随包 assets/fonts 提供；不依赖系统字体 / 不用 emoji）。 */
        const val TAGLINE_FONT_ASSET = "fonts/ZCOOLXiaoWei-Regular.ttf"

        /** 标语字号（设计 sp）：13.5 = 27px @主盒（按 UiScale 自适应小屏）。 */
        const val TAGLINE_SP = 13.5f

        /** 标语字距（letterSpacing，相对字号）：≈ 5px / 27px ≈ 0.185。 */
        const val TAGLINE_LETTER_SPACING = 0.185f

        /** 标语两侧细线：长 23 设计 dp（46px） × 粗 1 设计 dp（2px）。 */
        const val TAGLINE_LINE_LEN_DP = 23f
        const val TAGLINE_LINE_THICK_DP = 1f

        /** 细线与文字间距（设计 dp）：9 = 18px。 */
        const val TAGLINE_LINE_TEXT_GAP_DP = 9f

        /** 暖橙圆点直径（设计 dp）：3 = 6px；圆点与细线间距（设计 dp）：2 = 4px。 */
        const val TAGLINE_DOT_DP = 3f
        const val TAGLINE_DOT_LINE_GAP_DP = 2f

        /** 顶栏 elevation（设计 dp）：2 → z-order 在滚动内容之上（内容不会透到顶栏字上）。 */
        const val BAR_ELEVATION_DP = 2f

        /**
         * 一行接入：把顶栏加到页面 root 的 **0 .. [CONTENT_TOP_DP] 整条**（含顶部 [TOP_INSET_DP] 安全留白）：
         * - 视图本身高 [CONTENT_TOP_DP]（52 设计 dp），从屏幕最顶端 y=0 起铺；实底背景覆盖 0..52，
         *   滚动/裁切残留的内容不会再从 top inset（0..20）那条缝里露出来（vc17 实测复检）；
         * - 用 `paddingTop = TOP_INSET_DP` 把品牌 / tab / 时钟 / 齿轮等内容让到 y=20..52（与 32 设计 dp 的 bar 几何一致）；
         * - 下缘 [BAR_FADE_DP] 渐隐到 bg_0，仍在 0..52 内。
         *
         * @param root 页面根容器（TvActivity.newRoot() 返回的 FrameLayout）
         * @param currentTab 当前页面所属 tab；传 **null** = 本页不属于任何 tab（设置页：5 个 tab 全部无选中样式，
         *   不参与 autoFocusCurrentTab）；原有非空调用完全兼容
         * @param onSelect tab 切换回调：vc26 立即切换 —— 真实用户方向键把焦点移入非当前 tab 后**下一帧立即**触发
         *   （无 dwell 延迟），或点击 / OK 时触发；切页请用 [switchTab]（CLEAR_TOP + SINGLE_TOP + finish）；
         *   初始 / 程序设焦不触发、当前 tab 不触发
         * @param onSettings 齿轮点击回调；传 null 时默认：已在设置页 → finish()（回上一页），否则进 SettingsActivity
         * @param onTabFocused 顶栏 tab 焦点变化回调（同步提示条用，可空）
         * @param autoFocusCurrentTab 挂载后是否自动把焦点放到当前 tab（默认 true：从其它页切来时焦点留在该 tab；
         *   冷启动首页传 false，交给首页自己的默认焦点）；**仅当 currentTab != null 时生效**；程序设焦不会触发切换
         */
        @JvmStatic
        @JvmOverloads
        fun attach(
            root: FrameLayout,
            currentTab: TopNavTab?,
            onSelect: (TopNavTab) -> Unit,
            onSettings: (() -> Unit)? = null,
            onTabFocused: ((TopNavTab?) -> Unit)? = null,
            autoFocusCurrentTab: Boolean = true,
        ): TopNavBar {
            val bar = TopNavBar(root.context)
            bar.setCurrentTab(currentTab)
            bar.onSelect = onSelect
            bar.onSettings = onSettings
            bar.onTabFocused = onTabFocused
            bar.tabViews.forEach { (tab, view) -> view.tag = TAG_TAB to tab }
            bar.settingsButton.tag = TAG_SETTINGS
            // 实底从 y=0 铺满到 CONTENT_TOP_DP（含 top inset 20 设计 dp + bar 32 设计 dp）；
            // paddingTop 让内容仍落在 20..52（bar 视觉几何不变）
            bar.setDesignPadding(SIDE_INSET_DP, TOP_INSET_DP, SIDE_INSET_DP, 0f)
            root.addView(
                bar,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    UiScale.dp(CONTENT_TOP_DP),
                    Gravity.TOP,
                ),
            )
            // z-order 置顶（配合 elevation）：滚动内容永远在顶栏实底之下
            bar.bringToFront()
            // vc22：注册进 attachedBars（按键 / pause 统一取消 pending），并在 root 上监听全局焦点变化（离开顶栏即取消）
            attachedBars.add(bar)
            bar.hostRoot = root
            root.viewTreeObserver.addOnGlobalFocusChangeListener(bar.globalFocusListener)
            val initialTab = currentTab
            if (autoFocusCurrentTab && initialTab != null) {
                // 双 post：先让页面自己的初始焦点（同步或同帧 post 的 requestFocus）落到内容上；
                // 两帧后仍无人拿到焦点才把焦点放到当前 tab（聚焦当前 tab 不会触发切换；程序设焦也不触发）
                bar.post {
                    bar.post {
                        if (root.findFocus() == null) bar.focusTab(initialTab)
                    }
                }
            }
            return bar
        }

        /** 一行接入（Activity 版）：用 TvActivity.newRoot() 记录的 root 自动挂到页面顶部。 */
        @JvmStatic
        @JvmOverloads
        fun attach(
            activity: TvActivity,
            currentTab: TopNavTab?,
            onSelect: (TopNavTab) -> Unit,
            onSettings: (() -> Unit)? = null,
            onTabFocused: ((TopNavTab?) -> Unit)? = null,
            autoFocusCurrentTab: Boolean = true,
        ): TopNavBar? {
            val root = activity.rootView ?: return null
            return attach(root, currentTab, onSelect, onSettings, onTabFocused, autoFocusCurrentTab)
        }

        /** 内容区顶部起点（设计 dp）= 顶部留白 + 顶栏高 = 52（顶栏下方内容从 y=104px 起）。 */
        const val CONTENT_TOP_DP = TOP_INSET_DP + BAR_HEIGHT_DP
    }
}

/** 顶栏 5 个主导航 tab（对应 v0.5.0 左栏五项：推荐 / 分类 / 收藏 / 最近 / 搜索）。 */
enum class TopNavTab(val label: String, val key: String) {
    RECOMMEND("推荐", "recommend"),
    CATALOG("分类", "catalog"),
    FAVORITES("收藏", "favorites"),
    RECENT("最近", "recent"),
    SEARCH("搜索", "search"),
    ;

    companion object {
        /** 由 key 找 tab（页面接入 / 测试用）。 */
        fun fromKey(key: String?): TopNavTab? = entries.firstOrNull { it.key == key }
    }
}

// vc28：旧品牌火焰标 FlameMarkView 已撤（改 ImageView 显示 res/drawable-nodpi/seal_shi.png 食印 17dp）。

/** 齿轮图标（线稿自绘：圆环 + 8 齿，颜色取 t_2）。 */
private class GearMarkView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = context.color(R.color.t_2)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        if (r <= 0f) return
        paint.strokeWidth = r * 0.26f
        canvas.drawCircle(cx, cy, r * 0.44f, paint)
        paint.strokeWidth = r * 0.32f
        for (i in 0 until 8) {
            val a = Math.toRadians((i * 45).toDouble())
            val ca = cos(a).toFloat()
            val sa = sin(a).toFloat()
            canvas.drawLine(
                cx + ca * r * 0.60f,
                cy + sa * r * 0.60f,
                cx + ca * r * 0.90f,
                cy + sa * r * 0.90f,
                paint,
            )
        }
    }
}

/**
 * vc28 顶栏实底（宋韵食帖）：
 * 完全不透明的纸色 `nav_bar_bg #FAF5EB` 覆盖 [TopNavBar] 的整个视图边界（attach 后高 [TopNavBar.CONTENT_TOP_DP]
 * = 0..52 设计 dp，含 top inset 20），底部画**细双线**（1px `rule_strong #CBB794` + 4px gap + 1px `rule_soft #DDCDB2`，
 * 代替旧单线 / 渐隐）；颜色全部取 `R.color.*` token（不写十六进制）。
 * 配合 `elevation` + `bringToFront()` 压在滚动内容之上，滚动时 0..bar bottom 不透字。
 */
private class NavBarSolidDrawable(context: Context) : Drawable() {

    private val bgColor: Int = context.color(R.color.nav_bar_bg)
    private val strongColor: Int = context.color(R.color.rule_strong)
    private val softColor: Int = context.color(R.color.rule_soft)
    private val linePx: Float = TvRadii.hairlinePx().toFloat()
    private val gapPx: Float = UiScale.dpf(TvSurfaces.DOUBLE_RULE_GAP_DP)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = bgColor
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        // 纸色不透明实底（盖满 0..52）
        canvas.drawRect(b, paint)
        // 底部细双线：1px rule_strong + 4px gap + 1px rule_soft（对齐屏幕底缘）
        val l = b.left.toFloat()
        val r = b.right.toFloat()
        val bt = b.bottom.toFloat()
        val y2 = bt - linePx
        val y1 = y2 - gapPx - linePx
        paint.color = strongColor
        canvas.drawRect(l, y1, r, y1 + linePx, paint)
        paint.color = softColor
        canvas.drawRect(l, y2, r, bt, paint)
        paint.color = bgColor
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/**
 * vc28/vc29 顶栏 tab 背景（状态化 drawable）：
 * - 激活（state_selected）= **文字正下方居中**的 2dp 朱砂下划线（`cinnabar #B0422A`），**无深褐药丸底**；
 *   vc29（QA-VC28-07）：位置按文字度量定位 —— `centerY + 文字半高(textHalfPx) + 1dp 间隙`，
 *   位于焦点环底边（`h - ringPx .. h`）之上、与其错开不重合；长度按文字实测宽（`paint.measureText`，两字 ≈ 24 设计 dp）
 *   而不是固定 17dp（偏短），5 个 tab 均两字 → 完全一致（同一 drawable 规格，水平居中于文字）；
 * - 焦点（state_focused / state_pressed）= 3px `ring #D9741F` 焦点环（圆角 3dp，不放大、不发光、不填色）；
 * - 颜色全部取 `R.color.*` token，不写十六进制。
 */
private class NavTabDrawable(
    context: Context,
    private val textHalfPx: Float,
    private val textWidthPx: Float = 0f,
) : Drawable() {

    private val underlineColor: Int = context.color(R.color.cinnabar)
    private val ringColor: Int = context.color(R.color.ring)
    private val washColor: Int = context.color(R.color.focus_wash_apricot)
    private val haloColor: Int = context.color(R.color.focus_halo)
    private val ringPx: Float = FocusTokens.ringPx(FocusTier.BUTTON).toFloat()
    private val haloPx: Float = FocusTokens.haloPx(FocusTier.BUTTON)
    /** 下划线宽度：按文字实测宽（5 tab 一致）；测量值无效（<= 0）时回落 17 设计 dp 兜底。 */
    private val underlineW: Float = if (textWidthPx > 0f) textWidthPx else UiScale.dpf(TopNavBar.TAB_UNDERLINE_DP)
    private val underlineH: Float = UiScale.dpf(TopNavBar.TAB_UNDERLINE_THICK_DP).coerceAtLeast(2f)
    private val underlineGap: Float = UiScale.dpf(TopNavBar.TAB_UNDERLINE_GAP_DP)
    private val radius: Float = UiScale.dpf(TvRadii.BTN_DP)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = underlineColor
    }
    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = washColor
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = haloColor
        strokeWidth = haloPx
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = ringColor
        strokeWidth = ringPx
    }

    private var selected = false
    private var focused = false

    override fun isStateful(): Boolean = true

    override fun onStateChange(state: IntArray): Boolean {
        selected = state.contains(android.R.attr.state_selected)
        focused = state.contains(android.R.attr.state_focused) || state.contains(android.R.attr.state_pressed)
        invalidateSelf()
        return super.onStateChange(state)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (focused) {
            canvas.drawRoundRect(0f, 0f, w, h, radius, radius, washPaint)
            val haloInset = ringPx + haloPx * 0.35f
            if (w > haloInset * 2 && h > haloInset * 2) {
                canvas.drawRoundRect(haloInset, haloInset, w - haloInset, h - haloInset, radius, radius, haloPaint)
            }
            val inset = ringPx / 2f
            canvas.drawRoundRect(inset, inset, w - inset, h - inset, radius, radius, ringPaint)
        }
        if (selected) {
            val uw = minOf(underlineW, w)
            val cx = w / 2f
            // 文字垂直居中（Gravity.CENTER）→ 字底 = centerY + textHalfPx；下划线在其下 1dp，水平居中于文字
            val centerY = h / 2f
            // 上限再收 ringPx：保证任何缩放下下划线都停在焦点环底边（h - ringPx .. h）之上、不重合
            val ringSafeMaxTop = (h - ringPx - underlineH).coerceAtLeast(0f)
            val top = (centerY + textHalfPx + underlineGap).coerceIn(0f, ringSafeMaxTop)
            canvas.drawRect(cx - uw / 2f, top, cx + uw / 2f, top + underlineH, fillPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha.coerceIn(0, 255)
        ringPaint.alpha = alpha.coerceIn(0, 255)
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        ringPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

// vc25：原 TaglineFont 已迁到 ui/Fonts.kt（Fonts.tagline(context)，@Volatile 缓存 + 失败回退默认字体）；
// TopNavBar.TAGLINE_FONT_ASSET 仍保留同值常量，TopNavBar 行为不变。
