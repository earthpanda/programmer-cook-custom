package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.StartupTrace
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * vc28/vc29「宋韵食帖」全屏纸底（单张底图，运行期零计算）：
 * - 只铺一张 assets `backdrop/bg_paper.webp`（1920×1080，纸底渐变 + 纸浆低频斑 + 细颗粒 + 短纤维 + 四周
 *   约 10% 极淡远山，中间留白干净；已由 `prep_assets.py` 烘焙，替代旧 bg_xuan 山水）；
 * - **center-crop 铺满**（按视口比例居中裁源图，不拉伸）；不再叠老渐变 / 暖光 / 暗角；
 * - **vc29 性能**：底图**绝不在主线程同步 decode** —— [BackdropPaper.warm] 在单个后台线程里解码一次并 `@Volatile`
 *   缓存（[HowToCookApplication.onCreate] 启动即预热、[EmberBackdropDrawable] 首次构造也会触发），
 *   解码完成后 post 到主线程通知各页 drawable `invalidateSelf()`；
 *   在此之前 [draw] 立即画纯色 `bg_fallback`（#F7F1E6 纸底基色，与底图顶部同色，无白屏 / 无跳变），
 *   就绪后同一帧位全部换成纸纹底图 —— 最终视觉与同步 decode 完全一致；
 * - 底图缺失 / 解码失败 → 一直用纯色 `bg_fallback`，不崩、不黑屏；
 * - 以 [View.background] 作为最底层：页面 `root.removeAllViews()` 不会清掉它，不新增子 View / 不拦截焦点 /
 *   无障碍无干扰；全部页面（Home / Catalog / Collection / Search / Settings / Detail / Tip）经
 *   [TvActivity.newRoot] 自动生效。
 *
 * 实现要点：源 / 目标 Rect 只在 [onBoundsChange] 或底图就绪时算一次（复用的字段），[draw] 内零对象分配。
 */
class EmberBackdropDrawable(context: Context) : Drawable() {

    private val appContext: Context = context.applicationContext

    /** 底图失败 / 尚未解码时的纯色兜底（token `bg_fallback` #F7F1E6）。 */
    private val fallbackColor: Int = context.color(R.color.bg_fallback)

    /** 纸底图（[BackdropPaper] 后台解码；未就绪为 null → 先画纯色兜底，就绪后 invalidate 换图）。 */
    private val paper: Bitmap? get() = BackdropPaper.bitmap()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()
    private val dst = Rect()

    private var alphaValue = 255
    private var colorFilterValue: ColorFilter? = null
    private var lastWidth = -1
    private var lastHeight = -1
    private var rectsForBitmap: Bitmap? = null

    init {
        paint.alpha = 255
        // 触发 / 加入后台解码（若 Application 已预热则只是挂监听）；不阻塞主线程
        BackdropPaper.addListener(this)
        BackdropPaper.warm(appContext)
    }

    override fun onBoundsChange(bounds: Rect) {
        val w = bounds.width()
        val h = bounds.height()
        if (w <= 0 || h <= 0) return
        lastWidth = w
        lastHeight = h
        updatePaperRects(bounds, paper)
    }

    /** 按视口与位图比例算 center-crop 的源 / 目标 Rect（复用字段，不分配对象）。 */
    private fun updatePaperRects(bounds: Rect, bmp: Bitmap?) {
        rectsForBitmap = bmp
        if (bmp == null || bmp.width <= 0 || bmp.height <= 0) {
            src.setEmpty()
            dst.setEmpty()
            return
        }
        val wf = bounds.width().toFloat()
        val hf = bounds.height().toFloat()
        if (wf <= 0f || hf <= 0f) return
        // center-crop：按视口比例居中裁源图（等比铺满、不拉伸）
        val viewAspect = wf / hf
        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
        if (bmpAspect > viewAspect) {
            val cropW = (bmp.height * viewAspect).toInt().coerceIn(1, bmp.width)
            val sx = (bmp.width - cropW) / 2
            src.set(sx, 0, sx + cropW, bmp.height)
        } else {
            val cropH = (bmp.width / viewAspect).toInt().coerceIn(1, bmp.height)
            val sy = (bmp.height - cropH) / 2
            src.set(0, sy, bmp.width, sy + cropH)
        }
        dst.set(bounds)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val bmp = paper
        if (bmp != null && !bmp.isRecycled) {
            if (b.width() != lastWidth || b.height() != lastHeight || rectsForBitmap !== bmp) {
                lastWidth = b.width()
                lastHeight = b.height()
                updatePaperRects(b, bmp)
            }
            canvas.drawBitmap(bmp, src, dst, paint)
        } else {
            // 后台解码尚未完成 / 失败：先铺纯色纸底（token bg_fallback），就绪后自动换纸纹底图
            paint.color = fallbackColor
            canvas.drawRect(b, paint)
            paint.color = 0
        }
    }

    override fun setAlpha(alpha: Int) {
        alphaValue = alpha.coerceIn(0, 255)
        paint.alpha = alphaValue
    }

    override fun getAlpha(): Int = alphaValue

    override fun setColorFilter(colorFilter: ColorFilter?) {
        colorFilterValue = colorFilter
        paint.colorFilter = colorFilter
    }

    override fun getColorFilter(): ColorFilter? = colorFilterValue

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    internal fun onPaperReady() {
        invalidateSelf()
    }

    companion object {
        /** 纸底图资产路径（assets 相对路径；A 方向单张 1920×1080 纸纤维 + 边缘远山底图）。 */
        const val PAPER_ASSET = "backdrop/bg_paper.webp"
    }
}

/**
 * vc29 纸底图异步缓存：assets `backdrop/bg_paper.webp` 在**单个后台线程**里 decode 一次并 `@Volatile` 缓存一份
 * [Bitmap]（全进程共享，全部页面复用同一张；不阻塞主线程 / 不在 onCreate 同步解码 8MB 位图）。
 * 解码完成后 post 到主线程通知所有存活的 [EmberBackdropDrawable] `invalidateSelf()`（WeakReference，不泄漏）；
 * 失败返回 null → 绘制时用纯色 `bg_fallback`，下次新 drawable 创建时会重试。
 */
private object BackdropPaper {

    @Volatile
    private var cached: Bitmap? = null

    private val started = AtomicBoolean(false)
    private val listeners = CopyOnWriteArrayList<WeakReference<EmberBackdropDrawable>>()
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "howtocook-backdrop").apply { isDaemon = true }
    }

    /** 已解码的纸底图（未就绪返回 null；非阻塞）。 */
    fun bitmap(): Bitmap? = cached

    /** 确保后台解码已启动（幂等；不阻塞调用线程）。 */
    fun warm(context: Context) {
        if (cached != null) return
        if (!started.compareAndSet(false, true)) return
        val app = context.applicationContext
        executor.execute {
            val t0 = StartupTrace.nowMs()
            val bmp = runCatching {
                app.assets.open(EmberBackdropDrawable.PAPER_ASSET).use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
            if (bmp != null) {
                cached = bmp
                StartupTrace.mark("warm_backdrop_done", StartupTrace.nowMs() - t0)
                mainHandler.post { notifyReady() }
            } else {
                started.set(false)
            }
        }
    }

    /** 注册监听（WeakReference）：底图就绪后主线程回调 `invalidateSelf()`。 */
    fun addListener(drawable: EmberBackdropDrawable) {
        listeners.removeAll { it.get() == null }
        if (listeners.none { it.get() === drawable }) listeners.add(WeakReference(drawable))
    }

    private fun notifyReady() {
        val iterator = listeners.iterator()
        while (iterator.hasNext()) {
            val d = iterator.next().get()
            if (d == null) iterator.remove() else d.onPaperReady()
        }
    }
}

/**
 * 纸底的挂载入口：把 [EmberBackdropDrawable] 设为页面 root 的 background（最底层），
 * 由 [TvActivity.newRoot] 统一调用。重复调用幂等。
 */
object EmberBackdrop {

    /** 挂到页面根容器（FrameLayout）上：设置最底层背景 drawable。 */
    fun attach(root: FrameLayout) {
        applyTo(root)
    }

    /** 通用版本：任何 View 均可挂（作为 background，天然位于全部子 View 之下，不拦截焦点 / 点击 / 无障碍）。 */
    fun applyTo(view: View) {
        if (view.background is EmberBackdropDrawable) return
        view.background = EmberBackdropDrawable(view.context)
    }

    /** 生成一份新实例（View 各自持有，避免共享状态互相影响）。 */
    fun drawable(context: Context): Drawable = EmberBackdropDrawable(context)

    /**
     * vc29：进程启动预热纸底图（在后台线程 decode，不阻塞主线程）。
     * 由 [HowToCookApplication.onCreate] 调用；页面首次 [attach] 时若尚未解完也只会先画纯色纸底，随后自动换图。
     */
    fun warmUp(context: Context) {
        BackdropPaper.warm(context)
    }
}
