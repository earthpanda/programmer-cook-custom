package com.yexingyu.howtocook.tv.ui

import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.yexingyu.howtocook.tv.HowToCookApplication
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.UserStore

/** 全应用 Activity 基类：统一 UiScale 初始化、仓库/本地状态访问、底部提示条与 Toast。 */
abstract class TvActivity : ComponentActivity() {

    protected val repo: RecipeRepository
        get() = (application as HowToCookApplication).repository

    protected val store: UserStore
        get() = (application as HowToCookApplication).userStore

    /**
     * 当前页面的根容器（[newRoot] 创建；[TopNavBar.attach] 等公共组件用一行方式挂到页面顶部时读它）。
     * 页面重建内容用 `root.removeAllViews()` 时该引用不变。
     */
    var rootView: FrameLayout? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        UiScale.init(this)
        super.onCreate(savedInstanceState)
    }

    /**
     * vc22：把每个用户按键 ACTION_DOWN 交给 [TopNavBar.onKeyDown] ——
     * 任何按键都取消顶栏 pending dwell（重置去抖），方向键才刷新「最近用户按键」时间戳（dwell 的用户按键门控，
     * 程序设焦 / 初始布局 / 无障碍都不触发停留切换）。
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        TopNavBar.onKeyDown(event)
        return super.dispatchKeyEvent(event)
    }

    /** vc22：页面 pause 时取消所有顶栏的 pending dwell（切页 / 回桌面都不会误触发停留切换）。 */
    override fun onPause() {
        super.onPause()
        TopNavBar.cancelAllDwell()
    }

    /**
     * 页面根容器：统一挂 0.5.1 方案 B「晨光暖纸」全屏底（[EmberBackdrop]，颜色取 colors.xml token）。
     * 全部 7 个 [TvActivity] 子页（首页 / 分类 / 收藏·最近 / 详情 / 搜索 / 设置 / 技巧）都经这里建根，
     * 所以浅色暖光（顶部渐层 + 右上主光 + 左下环境光 + 轻微暗角）在每一页都生效；
     * 页面里 `root.removeAllViews()` 不会清掉 background，也不新增子 View / 不拦截焦点。
     */
    protected fun newRoot(): FrameLayout = FrameLayout(this).apply {
        EmberBackdrop.attach(this)
        // 焦点环 / 暖光（vc21 起不做焦点放大）不允许被根容器裁掉
        clipChildren = false
        clipToPadding = false
        this@TvActivity.rootView = this
    }

    /**
     * 顶栏导航一行接入（见 [TopNavBar.attach]）：在 [newRoot] 之后调用即可把顶栏挂到页面顶部。
     * 例：`val nav = attachTopNav(TopNavTab.CATALOG, onSelect = { tab -> openTab(tab) })`；
     * 不属于任何 tab 的页面（设置页）传 `currentTab = null`：5 个 tab 全部无选中样式，且不参与 autoFocusCurrentTab。
     *
     * @param currentTab 当前页面所属 tab；`null` = 本页无当前 tab（设置页）
     * @param autoFocusCurrentTab 挂载后是否自动把焦点放到当前 tab（默认 true：从其它页切来时焦点留在该 tab；
     *   冷启动首页传 false，交给首页自己的默认焦点）；仅当 currentTab != null 时生效
     */
    protected fun attachTopNav(
        currentTab: TopNavTab?,
        onSelect: (TopNavTab) -> Unit,
        onSettings: (() -> Unit)? = null,
        onTabFocused: ((TopNavTab?) -> Unit)? = null,
        autoFocusCurrentTab: Boolean = true,
    ): TopNavBar? = rootView?.let {
        TopNavBar.attach(it, currentTab, onSelect, onSettings, onTabFocused, autoFocusCurrentTab)
    }

    /** 设计 dp → 实际 px（见 [UiScale]）。 */
    protected fun dp(designDp: Float): Int = UiScale.dp(designDp)

    protected fun addHintBar(
        root: FrameLayout,
        hints: List<Pair<String, String>>,
        rightText: String? = null,
    ): HintBarView {
        val bar = HintBarView(this)
        bar.setHints(hints, rightText)
        root.addView(
            bar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                UiScale.dp(HINT_BAR_HEIGHT_DP),
                Gravity.BOTTOM,
            ),
        )
        return bar
    }

    protected fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        /** 底部提示条高度（设计 dp）= 28（56px @主盒）。 */
        const val HINT_BAR_HEIGHT_DP = 28f

        /**
         * 内容区底边距（设计 dp）= 提示条 28 + 10 安全余量 = 38（76px）；
         * 7 个页面统一 `frameParams(bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP)`，内容底 = 1004px（距提示条顶 1024px 留 20px）。
         */
        const val CONTENT_BOTTOM_MARGIN_DP = 38f

        /** 顶部安全区（设计 dp）= 27（54px @主盒，满足 41px 任务线与 54px 设计 5% 线）。 */
        const val SAFE_TOP_DP = 27f

        /** 左右安全边距（设计 dp）= 48（96px @主盒，满足 72px 任务线与 96px 设计 5% 线）。 */
        const val SAFE_SIDE_DP = 48f
    }
}
