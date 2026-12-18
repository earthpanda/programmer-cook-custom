package com.yexingyu.howtocook.tv.ui

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.yexingyu.howtocook.tv.HowToCookApplication
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.RecipeRepository
import com.yexingyu.howtocook.tv.data.UserStore

/** 全应用 Activity 基类：统一 UiScale 初始化、仓库/本地状态访问、底部提示条与 Toast。 */
abstract class TvActivity : ComponentActivity() {

    protected val repo: RecipeRepository
        get() = (application as HowToCookApplication).repository

    protected val store: UserStore
        get() = (application as HowToCookApplication).userStore

    override fun onCreate(savedInstanceState: Bundle?) {
        UiScale.init(this)
        super.onCreate(savedInstanceState)
    }

    protected fun newRoot(): FrameLayout = FrameLayout(this).apply {
        setBackgroundColor(getColor(R.color.bg))
        clipChildren = false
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
