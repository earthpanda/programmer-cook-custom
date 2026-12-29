package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Rect
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewParent
import android.view.ViewTreeObserver
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe
import com.yexingyu.howtocook.tv.logic.BatchWindow
import com.yexingyu.howtocook.tv.logic.GridNavigation

/** 网格卡片副信息（文字 + 可选进度百分比）。 */
data class CardSubtitle(val text: String)

/**
 * 连续纵向滚动的菜谱网格（4 列，RecyclerView + GridLayoutManager）：
 * - 「一直往下出新品」：首屏只加载 [BATCH_SIZE] 项（24 = 6 行），焦点落到已加载的最后一行时
 *   自动追加下一批（+24），到底后不再追加，没有整页切换 / 页码边界；
 * - 方向键自己接管（0.2.3 主盒复验：默认 focus search 在已布局末行找不到下方焦点时会跳到左栏侧栏）：
 *   ↓/↑ 按整行移动（[GridNavigation.verticalTarget]，目标超出现有窗口时先追加数据），
 *   到底 / 到顶原地不动（不再跳区）；第一行 ↑ 交 [onUpFromFirstRow]（分类页去筛选 chip）；
 *   ←/→ 只在行内移动，行尾 → 原地不动（不再跳到右上搜索 chip），行首 ← 交 [onLeftEdge]（缺省让系统回侧栏）；
 * - 焦点按 uid 记忆：[focusByUid] 可按上次那张卡恢复（必要时先追加窗口并 scrollToPosition）；
 *   焦点离开网格（如按 ← 去侧栏）时记住离开的卡片，下次进入网格若落点不同则按记忆位置恢复。
 */
class ContinuousRecipeGrid(
    private val context: Context,
    private val recyclerView: RecyclerView,
    private val palettesProvider: () -> PlaceholderPaletteMap?,
    private val subtitleProvider: (Recipe, Int) -> CardSubtitle,
    private val onOpen: (Recipe) -> Unit,
    private val onLongPress: ((Recipe) -> Unit)? = null,
    /**
     * 网格列数（vc32 G-05）：默认 [COLUMNS] = 3（分类页三列大卡）；收藏 / 最近页传 4（紧凑网格，
     * 首屏两行「封面 + 菜名 + meta」完整可见、不压提示条）。
     */
    columns: Int = COLUMNS,
    private val coverRadiusDesign: Float = RecipeCardView.COVER_RADIUS_DP,
) {
    /** 本实例的网格列数（方向键整行移动 / 间距列宽 / 批次窗口都按它算）。 */
    private val columns: Int = columns.coerceAtLeast(1)

    var items: List<Recipe> = emptyList()
        private set

    /** 当前分批窗口（已加载多少 / 总共多少 / 每批多少）。 */
    var window: BatchWindow = BatchWindow.initial(0)
        private set

    /** 最近一次获得焦点的卡片 uid（用于返回列表时按 uid 恢复焦点）。 */
    var focusedUid: String? = null
        private set

    val loadedCount: Int get() = window.loadedCount

    /** 是否还有未加载的条目（提示条只在还有更多时显示「▼ 到底继续加载」）。 */
    val hasMore: Boolean get() = window.hasMore

    /** 数据变化（筛选 / 收藏 / 最近变化）时通知宿主刷新「共 N 道」等文案。 */
    var onDataChanged: (() -> Unit)? = null

    /** 分批窗口变化（提交 / 追加 / 到底）时通知宿主刷新提示条等。 */
    var onWindowChanged: (() -> Unit)? = null

    /** 网格第一行按 ↑：交给宿主（分类页聚焦当前选中的筛选 chip）；返回 true 表示已处理（消费事件）。 */
    var onUpFromFirstRow: (() -> Boolean)? = null

    /** 行首（第 1 列）按 ←：返回 true 表示宿主自行处理并消费；null / false 时交回系统默认（分类页回侧栏）。 */
    var onLeftEdge: (() -> Boolean)? = null

    /** 第一行卡片的 nextFocusUpId（分类页 = 当前选中的筛选 chip id），作为按键拦截之外的兜底。 */
    var upFocusTargetId: (() -> Int)? = null

    /** 最近一次聚焦的索引（-1 = 还没有）。 */
    private var lastFocusedIndex = -1

    /** 焦点离开网格时记住的索引（-1 = 无）；下次进入网格时恢复，避免回退 1–3 行。 */
    private var pendingRestoreIndex = -1

    /** 快速连按方向键时递增，使过期的 postFocusWhenAttached / attemptFocus 回调自动失效。 */
    private var focusRequestSeq = 0

    private val adapter = GridAdapter()

    // 焦点进出网格的全局监听：离开时记住卡片，回来时按记忆位置恢复（0.2.3 主盒复验：跳侧栏后回网格回退 1–3 行）
    private val globalFocusListener = ViewTreeObserver.OnGlobalFocusChangeListener { oldFocus, newFocus ->
        val oldIn = isInsideGrid(oldFocus)
        val newIn = isInsideGrid(newFocus)
        if (oldIn && !newIn) {
            if (lastFocusedIndex in items.indices) pendingRestoreIndex = lastFocusedIndex
        } else if (!oldIn && newIn) {
            val restore = pendingRestoreIndex
            pendingRestoreIndex = -1
            if (restore in items.indices) {
                val lm = recyclerView.layoutManager as? GridLayoutManager
                val landed = newFocus?.let { lm?.getPosition(it) } ?: RecyclerView.NO_POSITION
                if (landed != restore) {
                    recyclerView.post { restoreFocus(restore, landed) }
                }
            }
        }
    }

    init {
        recyclerView.layoutManager = GridLayoutManager(context, this.columns)
        recyclerView.adapter = adapter
        recyclerView.itemAnimator = null
        recyclerView.isFocusable = false
        recyclerView.isFocusableInTouchMode = false
        recyclerView.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        // vc26（#3 快速连按 ↓ 重叠修复）：恢复**视口裁剪** —— 旧写法 clipToPadding = false 时 ViewGroup.dispatchDraw
        // 不做 clipRect（Android 语义：clipChildren 只在「每个子自己 clipToBounds」，不等于整组裁到视口），
        // 网格里 top < 0 的半行卡片会继续画到上方 filterRow / categoryRow（chips 标签）上 —— 看起来就是「卡片文字压 chips」。
        // 现在：RecyclerView 自身 clipChildren = true + clipToPadding = true（裁到视口 padding 盒 = 网格区域，底部 8dp 内边距内也不画），
        // 外层再套 [GridClipLayout]（dispatchDraw 显式 clipRect(0, 0, w, h)，与 Search 的 ResultClipLayout 同一套做法）→ 双重保险。
        recyclerView.clipChildren = true
        recyclerView.clipToPadding = true
        // vc21（全站取消焦点放大）：不再为 1.04 缩放溢出留 halo —— 左右 padding 0、顶部 0、底部 8 设计 dp；
        // 列距 / 行距由 GridSpacing 给正常网格间距（列 12 / 行 12 设计 dp），首列左缘 / 末列右缘贴内容边（左右 40 设计 dp 安全边距）
        recyclerView.setPadding(
            0,
            UiScale.dp(GRID_PAD_TOP_DP),
            0,
            UiScale.dp(GRID_PAD_BOTTOM_DP),
        )
        // 列距 / 行距统一走 ItemDecoration：卡片宽 MATCH_PARENT 吃满列宽（4 列自适应，无列间空洞）
        recyclerView.addItemDecoration(GridSpacing())
        recyclerView.viewTreeObserver.addOnGlobalFocusChangeListener(globalFocusListener)
    }

    /**
     * 网格间距（vc21：取消焦点放大后回到正常网格间距，不再用「对称半列距」为 1.04 溢出做补偿）：
     * 4 列严格等宽、列间 [COLUMN_GAP]（12 设计 dp）、行间 [ROW_GAP]（12 设计 dp），
     * 首列左缘 / 末列右缘贴内容边（与上方 chips 行左缘对齐，内容本身左右 40 设计 dp 安全边距）。
     * 每列左右偏移之和恒为 3/4 gap；把 1/4 gap 按列号递增分到左缘（0 / ¼ / ½ / ¾），
     * 相邻两列（前列右偏移 + 后列左偏移）= gap，所以列间正好 gap、四列等宽。
     */
    private inner class GridSpacing : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            val gap = UiScale.dp(COLUMN_GAP)
            val pos = parent.getChildAdapterPosition(view)
            val cols = columns
            val col = if (pos == RecyclerView.NO_POSITION) 0 else pos % cols
            val left = gap * col / cols
            val right = gap * (cols - 1 - col) / cols
            outRect.set(left, 0, right, UiScale.dp(ROW_GAP))
        }
    }

    private fun isInsideGrid(view: View?): Boolean {
        if (view == null) return false
        var parent: ViewParent? = view.parent
        while (parent != null) {
            if (parent === recyclerView) return true
            parent = parent.parent
        }
        return false
    }

    /** 回到网格时把焦点移到离开前的那张卡（已布局就直接聚焦；不在视口内则滚动到它）。 */
    private fun restoreFocus(target: Int, landed: Int) {
        if (target !in items.indices) return
        val lm = recyclerView.layoutManager as? GridLayoutManager ?: return
        val attached = lm.findViewByPosition(target)
        if (attached != null) {
            if (!attached.isFocused) focusCard(attached)
            return
        }
        val rowDelta = when {
            landed == RecyclerView.NO_POSITION -> 0
            target > landed -> 1
            target < landed -> -1
            else -> 0
        }
        moveFocusTo(target, from = if (landed >= 0) landed else target, rowDelta = rowDelta)
    }

    /** 聚焦卡片（不再调用 requestRectangleOnScreen，避免与居中滚动冲突）。 */
    private fun focusCard(view: View) {
        if (!view.isFocused) {
            view.requestFocus()
        }
    }

    /** 把已附着的卡片平滑滚到 RecyclerView 视口垂直中心（上下边界做 clamp，不越界）。 */
    private fun scrollToCenter(view: View) {
        if (recyclerView.height <= 0 || view.height <= 0) return
        val dy = (view.top + view.height / 2) - (recyclerView.height / 2)
        val currentOffset = recyclerView.computeVerticalScrollOffset()
        val maxOffset = (recyclerView.computeVerticalScrollRange() - recyclerView.computeVerticalScrollExtent())
            .coerceAtLeast(0)
        val clampedDy = dy.coerceIn(-currentOffset, (maxOffset - currentOffset).coerceAtLeast(0))
        if (clampedDy != 0) {
            recyclerView.smoothScrollBy(0, clampedDy)
        }
    }

    /** 估算单行高度（含行距），用于未附着目标的居中偏移计算。 */
    private fun estimateRowHeight(lm: GridLayoutManager, from: Int): Int {
        val sampleHeight = lm.findViewByPosition(from)?.height
            ?: lm.getChildAt(0)?.height
            ?: UiScale.dp(CARD_WIDTH * 9f / 16f + 60f)
        return (sampleHeight + UiScale.dp(ROW_GAP)).coerceAtLeast(1)
    }

    /** 当前垂直滚动偏移（px）。 */
    fun currentScrollY(): Int = recyclerView.computeVerticalScrollOffset()

    /** 提交完整结果列表；[resetScroll] = true（切换分类 / 筛选 / 清空后）回到顶部并清掉 uid 记忆。 */
    fun submit(recipes: List<Recipe>, resetScroll: Boolean) {
        focusRequestSeq++
        items = recipes
        window = BatchWindow.initial(recipes.size, BATCH_SIZE)
        if (resetScroll) {
            focusedUid = null
            lastFocusedIndex = -1
            pendingRestoreIndex = -1
        }
        adapter.notifyDataSetChanged()
        if (resetScroll) recyclerView.scrollToPosition(0)
        onDataChanged?.invoke()
        onWindowChanged?.invoke()
    }

    /** 按 uid 恢复焦点（返回列表 / 进程重建）；找不到该 uid 时回第 0 项；空列表返回 false。 */
    fun focusByUid(uid: String?): Boolean {
        if (items.isEmpty()) return false
        pendingRestoreIndex = -1
        val index = uid?.let { wanted -> items.indexOfFirst { it.uid == wanted } } ?: -1
        focusIndex(if (index >= 0) index else 0)
        return true
    }

    /** 按 uid + 索引 + 可选 scrollY 恢复滚动位置与焦点（找不到 uid 时回退到 index）。 */
    fun restoreFocus(uid: String?, index: Int, scrollY: Int?) {
        if (items.isEmpty()) return
        pendingRestoreIndex = -1
        val matchedIndex = uid?.let { wanted -> items.indexOfFirst { it.uid == wanted } } ?: -1
        val target = if (matchedIndex >= 0) matchedIndex else index.coerceIn(0, items.lastIndex)
        ensureLoaded(target + 1)
        val seq = ++focusRequestSeq
        recyclerView.post { attemptRestoreFocus(target, scrollY, FOCUS_RETRIES, seq) }
    }

    private fun attemptRestoreFocus(target: Int, scrollY: Int?, retriesLeft: Int, seq: Int) {
        if (seq != focusRequestSeq) return
        if (recyclerView.isComputingLayout) {
            recyclerView.post { attemptRestoreFocus(target, scrollY, retriesLeft, seq) }
            return
        }
        val lm = recyclerView.layoutManager as? GridLayoutManager ?: return
        if (scrollY != null && recyclerView.childCount > 0) {
            val delta = scrollY - recyclerView.computeVerticalScrollOffset()
            if (delta != 0) {
                recyclerView.scrollBy(0, delta)
            }
        }
        val attached = lm.findViewByPosition(target)
        if (attached != null) {
            focusCard(attached)
            if (scrollY == null) {
                scrollToCenter(attached)
            }
            return
        }
        if (retriesLeft <= 0) return
        if (scrollY == null || retriesLeft == 1) {
            val rowHeight = estimateRowHeight(lm, target)
            val centerOffset = (recyclerView.height - rowHeight).coerceAtLeast(0) / 2
            lm.scrollToPositionWithOffset(target, centerOffset)
        }
        recyclerView.post { attemptRestoreFocus(target, if (retriesLeft == 1) null else scrollY, retriesLeft - 1, seq) }
    }

    /** 让第 [index] 项获得焦点（必要时先把加载窗口追加到该项并滚动到该行）。 */
    fun focusIndex(index: Int) {
        if (items.isEmpty()) return
        pendingRestoreIndex = -1
        val target = index.coerceIn(0, items.lastIndex)
        ensureLoaded(target + 1)
        val seq = ++focusRequestSeq
        recyclerView.post { attemptFocus(target, FOCUS_RETRIES, seq) }
    }

    /**
     * 反复尝试把焦点放到 [target]：首次进入 / 切换分类时 RecyclerView 还没完成布局，
     * `findViewByPosition` 会是 null → 先 scrollToPositionWithOffset 触发布局，下一轮再请求焦点。
     */
    private fun attemptFocus(target: Int, retriesLeft: Int, seq: Int) {
        if (seq != focusRequestSeq) return
        if (recyclerView.isComputingLayout) {
            recyclerView.post { attemptFocus(target, retriesLeft, seq) }
            return
        }
        val lm = recyclerView.layoutManager as? GridLayoutManager ?: return
        val attached = lm.findViewByPosition(target)
        if (attached != null) {
            focusCard(attached)
            return
        }
        if (retriesLeft <= 0) return
        lm.scrollToPositionWithOffset(target, 0)
        recyclerView.post { attemptFocus(target, retriesLeft - 1, seq) }
    }

    /**
     * 方向键移动：目标已在视口内直接聚焦并平滑居中；目标行在视口外时先按居中偏移
     * `scrollToPositionWithOffset` 触发布局，下一轮布局完成后再聚焦（不再依赖系统 focus search）。
     */
    private fun moveFocusTo(target: Int, from: Int, rowDelta: Int) {
        if (target !in items.indices) return
        ensureLoaded(target + 1)
        val lm = recyclerView.layoutManager as? GridLayoutManager ?: return
        val attached = lm.findViewByPosition(target)
        if (attached != null) {
            focusRequestSeq++
            focusCard(attached)
            scrollToCenter(attached)
            return
        }
        val seq = ++focusRequestSeq
        if (!recyclerView.isComputingLayout) {
            val rowHeight = estimateRowHeight(lm, from)
            val centerOffset = (recyclerView.height - rowHeight).coerceAtLeast(0) / 2
            lm.scrollToPositionWithOffset(target, centerOffset)
        }
        postFocusWhenAttached(target, FOCUS_RETRIES, seq)
    }

    /** 等目标卡片 attach 后再 requestFocus（布局/追加数据需要一两轮消息循环）；序列号过期则丢弃。 */
    private fun postFocusWhenAttached(target: Int, retriesLeft: Int, seq: Int) {
        recyclerView.post {
            if (seq != focusRequestSeq) return@post
            val lm = recyclerView.layoutManager as? GridLayoutManager ?: return@post
            val attached = lm.findViewByPosition(target)
            if (attached != null) {
                focusCard(attached)
                scrollToCenter(attached)
            } else if (retriesLeft > 0) {
                postFocusWhenAttached(target, retriesLeft - 1, seq)
            }
        }
    }

    /**
     * 卡片上的方向键：整行上下 / 行内左右都由本类计算并消费，避免 RecyclerView 默认 focus search
     * 在已布局边界外找不到目标时把焦点交给左栏侧栏或右上角搜索 chip。
     * 返回 true = 已消费（不再走系统焦点搜索）。
     */
    private fun handleCardKey(holder: GridAdapter.Holder, boundPosition: Int, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val total = items.size
        if (total == 0) return false
        val pos = holder.bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION } ?: boundPosition
        if (pos !in 0 until total) return false
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                val target = GridNavigation.verticalTarget(pos, total, +1, columns)
                if (target == GridNavigation.NONE) {
                    true // 已到最后一行：原地停住（消费事件，不跳侧栏）
                } else {
                    moveFocusTo(target, from = pos, rowDelta = +1)
                    true
                }
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                val target = GridNavigation.verticalTarget(pos, total, -1, columns)
                if (target == GridNavigation.NONE) {
                    // 第一行 ↑：交给宿主（分类页聚焦当前选中的筛选 chip）；宿主未处理则原地停住
                    val handler = onUpFromFirstRow
                    handler?.invoke() ?: true
                } else {
                    moveFocusTo(target, from = pos, rowDelta = -1)
                    true
                }
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val target = GridNavigation.horizontalTarget(pos, total, +1, columns)
                if (target == GridNavigation.NONE) {
                    true // 行尾：原地停住（不再跳到右上搜索 chip）
                } else {
                    moveFocusTo(target, from = pos, rowDelta = 0)
                    true
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                val target = GridNavigation.horizontalTarget(pos, total, -1, columns)
                if (target == GridNavigation.NONE) {
                    // 行首 ←：宿主可选消费；未消费时原地停住（不回绕上一行、不跨区乱跳）
                    onLeftEdge?.invoke()
                    true
                } else {
                    moveFocusTo(target, from = pos, rowDelta = 0)
                    true
                }
            }
            else -> false
        }
    }

    private fun onCardFocused(position: Int, recipe: Recipe) {
        lastFocusedIndex = position
        focusedUid = recipe.uid
        loadMoreIfNeeded(position)
    }

    /** 焦点进入已加载的最后一行时追加下一批（同步追加，保证焦点还能继续 ↓ 到新行）。 */
    private fun loadMoreIfNeeded(focusedIndex: Int) {
        if (!window.shouldLoadMore(focusedIndex, columns, PREFETCH_ROWS)) return
        appendWindow(window.next())
    }

    private fun ensureLoaded(requiredCount: Int) {
        appendWindow(window.ensure(requiredCount))
    }

    private fun appendWindow(next: BatchWindow) {
        val old = window.loadedCount
        if (next.loadedCount <= old) return
        window = next
        val added = window.loadedCount - old
        if (recyclerView.isComputingLayout) {
            // 布局过程中（焦点回调可能发生在 layout/scroll 内）不能直接 notify / 改别的视图层级
            recyclerView.post {
                val remaining = window.loadedCount - old
                if (remaining <= 0) return@post
                if (!recyclerView.isComputingLayout) {
                    adapter.notifyItemRangeInserted(old, remaining)
                } else {
                    adapter.notifyDataSetChanged()
                }
                onWindowChanged?.invoke()
            }
            return
        }
        adapter.notifyItemRangeInserted(old, added)
        onWindowChanged?.invoke()
    }

    private inner class GridAdapter : RecyclerView.Adapter<GridAdapter.Holder>() {

        inner class Holder(val card: RecipeCardView) : RecyclerView.ViewHolder(card)

        override fun getItemCount(): Int = window.loadedCount

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val card = RecipeCardView(
                parent.context,
                cardWidthDesign = CARD_WIDTH,
                nameDesignSp = NAME_SP,
                subDesignSp = SUBTITLE_SP,
                coverRadiusDesign = coverRadiusDesign,
            )
            // 卡片宽跟随列宽（MATCH_PARENT）；间距由 GridSpacing 给出 → 3 列等宽铺满、无列间空洞
            card.layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            return Holder(card)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val recipe = items.getOrNull(position) ?: return
            palettesProvider()?.let { palettes ->
                val subtitle = subtitleProvider(recipe, position)
                holder.card.bind(recipe, palettes, subtitle.text)
            }
            holder.card.tag = recipe.uid
            holder.card.setOnClickListener { onOpen(recipe) }
            val longPress = onLongPress
            if (longPress != null) {
                holder.card.setOnLongClickListener {
                    longPress.invoke(recipe)
                    true
                }
            } else {
                holder.card.isLongClickable = false
                holder.card.setOnLongClickListener(null)
            }
            // 第一行卡片的 ↑ 兜底指向筛选 chip（按键拦截之外的保险）
            holder.card.nextFocusUpId = if (position < columns) {
                upFocusTargetId?.invoke() ?: View.NO_ID
            } else {
                View.NO_ID
            }
            holder.card.setOnKeyListener { _, keyCode, event ->
                handleCardKey(holder, position, keyCode, event)
            }
            holder.card.onFocusChanged = { focused ->
                if (focused) {
                    val pos = holder.bindingAdapterPosition
                    val index = if (pos == RecyclerView.NO_POSITION) position else pos
                    onCardFocused(index, items.getOrNull(index) ?: recipe)
                }
            }
        }
    }

    companion object {
        /**
         * 网格列数（vc59 4 列紧凑卡）：分类页右列 732 设计 dp（(732 − 3×12) / 4 = 174 → 16:9 封面 ≈ 156×87.75dp）。
         */
        const val COLUMNS = 4

        /** 每批 24 项 = 6 行 × 4 列（首屏 24 项，之后每次 +24）。 */
        const val BATCH_SIZE = BatchWindow.DEFAULT_BATCH

        /** 焦点进入已加载的最后 [PREFETCH_ROWS] 行即预取下一批。 */
        const val PREFETCH_ROWS = 1

        /**
         * 列宽参考值（设计 dp）：4 列紧凑卡 —— 分类页右列 732 设计 dp（(732 − 3×12) / 4 = 174）；
         * 卡片实际宽跟随列宽（MATCH_PARENT），此值只作未测量时的封面高兜底。
         */
        const val CARD_WIDTH = 174f

        /** 卡片 meta 字号（vc28 辅助信息档 10 设计 sp = 20px，黑体 400）。 */
        const val SUBTITLE_SP = 10f

        /** 卡片菜名字号（vc59 4 列卡名档 14 设计 sp = 28px，宋体 600）；与 meta 10 拉开层级且 156dp 文宽下 10 字两行不截断。 */
        const val NAME_SP = 14f

        /** 行间距（设计 dp）：正常网格行距 12（vc21 取消焦点放大后不再为缩放溢出留余量）。 */
        const val ROW_GAP = 12f

        /** 列间距（设计 dp）：正常网格列距 12（8–16 区间），4 列等宽、首末列贴内容边（vc21 起不再是对称半列距）。 */
        const val COLUMN_GAP = 12f

        /** 网格顶部内边距（设计 dp）：0（vc21 取消放大后不再需要为首行溢出留 4）。 */
        const val GRID_PAD_TOP_DP = 0f

        /** 网格底部内边距（设计 dp）：8（末行与「▼ 到底继续加载」/ 底部提示条之间留白）。 */
        const val GRID_PAD_BOTTOM_DP = 8f

        /** 焦点重试次数（覆盖首次布局 / 深层 scrollToPosition 尚未完成的情况）。 */
        private const val FOCUS_RETRIES = 8
    }
}

/**
 * vc26（#3 快速连按 ↓ 重叠修复）：网格视口裁剪容器（分类 / 收藏 / 最近共用；对应搜索页的 `ResultClipLayout`）。
 *
 * 为什么不能只靠 `clipChildren = true` / `clipToPadding = true`：本机（Android 11 / HWUI）实测与源码审计都表明
 * `ViewGroup.dispatchDraw` 在 `clipToPadding = false` 时不做视口 `clipRect`，快速连按 ↓ 时 `GridLayoutManager`
 * 里 top < 0 的半行卡片会画到网格外（压到上方 chips 行 / 下面的空态）；而 `clipToPadding = true` 时裁的是
 * padding 盒、且会随版本 / 硬件加速路径有差异。这里在 `dispatchDraw` **显式** `canvas.clipRect(0, 0, width, height)`
 * 把整个网格（含 RecyclerView 的子 View 越界部分）裁在自己的视口里 —— 网格永远不可能画到 chips / 顶栏 / 提示条上。
 * 只裁绘制，不拦触摸 / 焦点事件（`clipChildren`/`clipToPadding` 只影响绘制，焦点搜索照样可达）。
 */
class GridClipLayout @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null,
) : android.widget.FrameLayout(context, attrs) {

    init {
        // 自身被子 View 撑满整块网格区域；左右 40 设计 dp 安全边距由外层 content / main 的 padding 给
        clipChildren = true
        clipToPadding = true
    }

    override fun dispatchDraw(canvas: android.graphics.Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) {
            super.dispatchDraw(canvas)
            return
        }
        val save = canvas.save()
        canvas.clipRect(0, 0, w, h)
        super.dispatchDraw(canvas)
        canvas.restoreToCount(save)
    }
}
