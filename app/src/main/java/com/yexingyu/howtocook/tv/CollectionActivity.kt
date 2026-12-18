package com.yexingyu.howtocook.tv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.RecipeFilters
import com.yexingyu.howtocook.tv.logic.RecipeMeta
import com.yexingyu.howtocook.tv.ui.CardSubtitle
import com.yexingyu.howtocook.tv.ui.ContinuousRecipeGrid
import com.yexingyu.howtocook.tv.ui.HintBarView
import com.yexingyu.howtocook.tv.ui.TvActivity
import com.yexingyu.howtocook.tv.ui.TvConfirmDialog
import com.yexingyu.howtocook.tv.ui.Widgets
import com.yexingyu.howtocook.tv.ui.color
import com.yexingyu.howtocook.tv.ui.frameParams
import com.yexingyu.howtocook.tv.ui.linearParams
import com.yexingyu.howtocook.tv.ui.setDesignPadding
import com.yexingyu.howtocook.tv.ui.textView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 收藏页 / 最近观看页（同一页面两种模式）：
 * 4 列连续纵向滚动网格（与分类页一致的「一直往下出新品」交互，无整页切换、无页码）；
 * 卡片长按 OK 切换收藏；顶部「清空」需确认；空态给出引导入口；
 * 从详情返回时按 uid 恢复焦点。最近观看卡显示做饭进度（步骤 x / y · 百分比）与相对时间。
 */
class CollectionActivity : TvActivity() {

    private lateinit var root: FrameLayout
    private lateinit var loadingView: TextView
    private lateinit var titleView: TextView
    private lateinit var countView: TextView
    private lateinit var clearBtn: TextView
    private lateinit var gridRecycler: RecyclerView
    private lateinit var emptyContainer: LinearLayout
    private lateinit var emptyTitle: TextView
    private lateinit var emptySub: TextView
    private lateinit var emptyAction: TextView
    private lateinit var grid: ContinuousRecipeGrid
    private lateinit var hintBar: HintBarView

    private var palettes: PlaceholderPaletteMap? = null
    private var loaded = false
    private var mode = MODE_FAVORITES
    private var subtitleMap: Map<String, CardSubtitle> = emptyMap()

    /** 进程重建后要恢复焦点的卡片 uid。 */
    private var restoreUid: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_FAVORITES
        restoreUid = savedInstanceState?.getString(KEY_FOCUS_UID)
        root = newRoot()
        setContentView(root)
        loadingView = textView(getString(R.string.main_status_loading), 14f, color(R.color.on_surface_variant))
        root.addView(loadingView, frameParams(Gravity.CENTER))
        loadData()
    }

    override fun onResume() {
        super.onResume()
        if (!loaded) return
        // 重新提交数据（收藏 / 最近可能变了）后按 uid 恢复焦点；
        // 注意 submit 会让 RecyclerView 重新绑定，必须无条件在下一轮按 uid 恢复（不能只看 currentFocus）。
        refresh(restoreFocus = true)
        root.post {
            if (grid.items.isNotEmpty() || currentFocus == null) restoreFocusOrEmpty()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val uid = if (::grid.isInitialized) grid.focusedUid else restoreUid
        if (uid != null) outState.putString(KEY_FOCUS_UID, uid)
    }

    private fun loadData() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.preload() } }
            result.fold(
                onSuccess = { catalog ->
                    palettes = catalog.palettes
                    loaded = true
                    buildContent()
                    refresh(restoreFocus = false)
                    focusInitial()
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

    private fun buildContent() {
        root.removeAllViews()
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setDesignPadding(TvActivity.SAFE_SIDE_DP, TvActivity.SAFE_TOP_DP, TvActivity.SAFE_SIDE_DP, 0f)
            clipChildren = false
        }
        root.addView(main, frameParams(height = ViewGroup.LayoutParams.MATCH_PARENT, bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP))

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val back = Widgets.ghostPill(this, "‹ 返回", 9.5f)
        back.setOnClickListener { finish() }
        head.addView(back, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(22f)))
        titleView = textView(if (isFavorites) "我的收藏" else "最近观看", 20f, color(R.color.on_surface), bold = true)
        head.addView(titleView, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 12f))
        countView = textView("", 10f, color(R.color.on_surface))
        head.addView(countView, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, left = 8f))
        head.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        clearBtn = Widgets.ghostPill(this, "清空", 10f)
        clearBtn.setOnClickListener { confirmClear() }
        head.addView(clearBtn, linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(22f)))
        main.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(26f)))

        // 4 列连续纵向滚动网格（撑满剩余高度）
        gridRecycler = RecyclerView(this)
        main.addView(
            gridRecycler,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(10f)
            },
        )

        emptyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            clipChildren = false
        }
        emptyTitle = textView("", 18f, color(R.color.on_surface), bold = true).apply { gravity = Gravity.CENTER }
        emptySub = textView("", 11f, color(R.color.on_surface_variant)).apply {
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.3f)
        }
        emptyAction = Widgets.primaryPill(this, "", 12f)
        emptyContainer.addView(emptyTitle, linearParams())
        emptyContainer.addView(emptySub, linearParams(top = 6f))
        emptyContainer.addView(
            emptyAction,
            linearParams(width = ViewGroup.LayoutParams.WRAP_CONTENT, height = dp(27f), top = 12f),
        )
        main.addView(emptyContainer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        grid = ContinuousRecipeGrid(
            context = this,
            recyclerView = gridRecycler,
            palettesProvider = { palettes },
            subtitleProvider = { recipe, _ -> subtitleMap[recipe.uid] ?: CardSubtitle("") },
            onOpen = { recipe -> startActivity(DetailActivity.intent(this, recipe.id)) },
            onLongPress = { recipe -> onCardLongPress(recipe) },
        )
        // 本页没有侧栏：行首 ← 保持系统默认（回到顶部「返回 / 清空」按钮，README 按键表约定）；
        // 首行 ↑ 原地停住（不跨区乱跳）；离开网格时记住卡片，回来按记忆恢复。
        grid.onWindowChanged = { updateHintBar() }

        hintBar = addHintBar(
            root,
            listOf(
                "方向键" to "浏览 / 选择",
                "OK" to "查看详情",
                "长按 OK" to "收藏 / 取消收藏",
                "BACK" to "返回",
            ),
            rightText = hintRightText(),
        )
        updateHintBar()
    }

    private fun hintRightText(): String = if (isFavorites) "我的收藏 · 离线" else "最近观看 · 离线"

    /** 底部提示条：「▼ 到底继续加载」只在还有未加载条目时显示（0.2.3 主盒复验小项）。 */
    private fun updateHintBar() {
        if (!::hintBar.isInitialized) return
        val hints = ArrayList<Pair<String, String>>(5)
        hints += "方向键" to "浏览 / 选择"
        hints += "OK" to "查看详情"
        hints += "长按 OK" to "收藏 / 取消收藏"
        if (!::grid.isInitialized || grid.hasMore) hints += "▼" to "到底继续加载"
        hints += "BACK" to "返回"
        hintBar.setHints(hints, rightText = hintRightText())
    }

    private val isFavorites: Boolean get() = mode == MODE_FAVORITES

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
                val sub = when {
                    entry == null -> RecipeFilters.cardSubtitle(recipe)
                    entry.hasProgress -> "步骤 ${entry.stepNumber} / ${entry.stepTotal} · ${entry.percent ?: 0}%"
                    else -> "看过 · ${RecipeMeta.relativeTime(now, entry.viewedAt)}"
                }
                subs[recipe.uid] = CardSubtitle(
                    text = sub,
                    progressPercent = entry?.percent?.takeIf { entry.hasProgress },
                )
            }
        }
        subtitleMap = subs

        countView.text = if (isFavorites) {
            "共 ${items.size} 道 · 长按 OK 可取消收藏"
        } else {
            "共 ${items.size} 条 · 最多保留 ${com.yexingyu.howtocook.tv.data.UserStore.MAX_RECENTS} 条"
        }
        // 列表为空时「清空」不可聚焦（避免焦点落在禁用按钮上）；有数据时可正常聚焦
        val hasItems = items.isNotEmpty()
        clearBtn.isEnabled = hasItems
        clearBtn.isFocusable = hasItems
        clearBtn.isFocusableInTouchMode = false
        clearBtn.alpha = if (hasItems) 1f else 0.4f

        if (items.isEmpty()) {
            gridRecycler.visibility = View.GONE
            emptyContainer.visibility = View.VISIBLE
            grid.submit(emptyList(), resetScroll = true)
            if (isFavorites) {
                emptyTitle.text = "还没有收藏"
                emptySub.text = "在详情页按「收藏」，或在任意菜谱卡上长按 OK 收藏"
                emptyAction.text = "去分类逛逛"
                emptyAction.setOnClickListener { startActivity(Intent(this, CatalogActivity::class.java)) }
            } else {
                emptyTitle.text = "还没有观看记录"
                emptySub.text = "打开任意菜谱详情或开始做饭，这里会记下进度"
                emptyAction.text = "返回首页"
                emptyAction.setOnClickListener { finish() }
            }
        } else {
            emptyContainer.visibility = View.GONE
            gridRecycler.visibility = View.VISIBLE
            // restoreFocus 时保留上次焦点 uid（submit 不清），好让 onResume 里按 uid 恢复
            grid.submit(items, resetScroll = !restoreFocus)
        }
    }

    private fun focusInitial() {
        if (grid.items.isEmpty()) {
            emptyAction.requestFocus()
            return
        }
        if (restoreUid != null) {
            grid.focusByUid(restoreUid)
        } else {
            grid.focusIndex(0)
        }
    }

    /** 焦点丢失时：按 uid（当前记住的 / 重建前的）恢复，找不到回第 0 项；空列表聚焦空态按钮。 */
    private fun restoreFocusOrEmpty() {
        if (grid.items.isEmpty()) {
            emptyAction.requestFocus()
            return
        }
        val uid = grid.focusedUid ?: restoreUid
        if (uid != null) {
            grid.focusByUid(uid)
        } else {
            grid.focusIndex(0)
        }
    }

    private fun onCardLongPress(recipe: Recipe) {
        val nowFavorite = store.toggleFavorite(recipe.uid)
        toast(if (nowFavorite) "已收藏：${recipe.name}" else "已取消收藏：${recipe.name}")
        if (isFavorites) {
            refresh(restoreFocus = true)
            root.post {
                if (currentFocus == null) restoreFocusOrEmpty()
            }
        }
    }

    private fun confirmClear() {
        if (isFavorites) {
            if (store.favoriteCount() == 0) return
            TvConfirmDialog(
                context = this,
                title = "清空收藏？",
                message = "将删除全部 ${store.favoriteCount()} 道收藏，操作不可撤销。",
                confirmText = "清空",
                cancelText = "取消",
                onConfirm = {
                    store.clearFavorites()
                    toast("已清空收藏")
                    refresh(restoreFocus = false)
                    focusInitial()
                },
            ).show()
        } else {
            if (store.recentCount() == 0) return
            TvConfirmDialog(
                context = this,
                title = "清空最近观看？",
                message = "将删除全部 ${store.recentCount()} 条最近观看记录（包括做饭进度），操作不可撤销。",
                confirmText = "清空",
                cancelText = "取消",
                onConfirm = {
                    store.clearRecents()
                    toast("已清空最近观看")
                    refresh(restoreFocus = false)
                    focusInitial()
                },
            ).show()
        }
    }

    companion object {
        const val MODE_FAVORITES = "favorites"
        const val MODE_RECENT = "recent"
        private const val EXTRA_MODE = "mode"
        private const val KEY_FOCUS_UID = "collection_focus_uid"

        fun intent(context: Context, mode: String): Intent =
            Intent(context, CollectionActivity::class.java).putExtra(EXTRA_MODE, mode)
    }
}
