package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Typeface
import com.yexingyu.howtocook.tv.StartupTrace
import java.util.concurrent.atomic.AtomicBoolean

/**
 * vc28/vc29「宋韵食帖」公共字体工厂（随包 assets/fonts，OFL 授权；不依赖系统字体、不用 emoji）。
 *
 * ### 字体角色（宋体只做标题 / 序号 / 卡名，黑体做正文 / 标签 / 数字，小楷只做点缀）
 * | 角色 | 字体 | API |
 * |---|---|---|
 * | 大标题 / 页标题 / 区块标题 / 栏头 / 阶段小标题 / 序号 壹贰叁 | **Noto Serif SC 700 / 600** | [Fonts.serifBold]（700）/ [Fonts.serifSemiBold]（600） |
 * | 卡片菜名（一桌菜 / 内容行 / 详情卡） | **Noto Serif SC 600** | [Fonts.serifSemiBold] |
 * | 顶栏标语 / 引文 / 页码（全稿仅 3 处点缀） | **ZCOOL XiaoWei**（`fonts/ZCOOLXiaoWei-Regular.ttf`） | [Fonts.tagline] |
 * | 正文 / 摘要 / 步骤 / 原料 / 标签 / 数字 / 按钮 / 导航 | 系统 sans-serif | 不调用本对象（`context.textView(...)` 默认） |
 *
 * ### vc29 性能
 * `Typeface.createFromAsset` 首次解析 OTF/TTF（尤其 6.3MB 的 ZCOOL）较重，绝不能在首帧主线程连做三次：
 * - [warmUp] 在进程启动（[HowToCookApplication.onCreate]）时用后台线程把三套字体预先 `createFromAsset` 好，
 *   缓存写入各自的 `@Volatile` 字段；通常等页面内容构建时（菜谱仓库解析之后）已全部就绪，主线程零等待；
 *   vc30：6.3MB 的 ZCOOL（顶栏标语）与 700KB×2 的 Noto 分**两个线程并行**解析 ——
 *   首页顶栏第一个用到的是 ZCOOL + Noto Bold，单线程队列会让主线程等最慢的那一套；
 * - 每套字体各自一把锁（互不串行阻塞）：若主线程确实早于预热完成，只等该字体的剩余加载时间，且不会重复解析；
 * - `Typeface.createFromAsset` 失败回退 [Typeface.DEFAULT]（不崩、不白屏）。
 */
object Fonts {

    /** 站酷小薇（书卷小楷）字体资源路径 —— 顶栏标语 / 引文 / 页码。 */
    const val TAGLINE_ASSET = "fonts/ZCOOLXiaoWei-Regular.ttf"

    /** 思源宋体 SemiBold（600）—— 区块标题 / 栏头 / 卡名 / 阶段小标题。 */
    const val SERIF_SEMIBOLD_ASSET = "fonts/NotoSerifSC-SemiBold.otf"

    /** 思源宋体 Bold（700）—— 大标题 / 页标题 / 序号 壹贰叁。 */
    const val SERIF_BOLD_ASSET = "fonts/NotoSerifSC-Bold.otf"

    @Volatile
    private var taglineCache: Typeface? = null

    @Volatile
    private var serifSemiBoldCache: Typeface? = null

    @Volatile
    private var serifBoldCache: Typeface? = null

    private val taglineLock = Any()
    private val serifSemiBoldLock = Any()
    private val serifBoldLock = Any()

    private val warmStarted = AtomicBoolean(false)

    /**
     * vc29/vc30：进程启动预热三套字体（后台线程，不阻塞主线程；幂等）。
     * vc30：ZCOOL tagline（6.3MB）单独一线程，Noto serifBold（Hero 菜名 / 顶栏品牌）+ serifSemiBold（区块标题 / 卡名）
     * 在 `howtocook-fonts` 线程（先 Bold 后 SemiBold：首屏构建顺序先 Bold）；两路线程并行 → 主线程只等最慢一条。
     */
    fun warmUp(context: Context) {
        if (!warmStarted.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread({
            val t0 = StartupTrace.nowMs()
            runCatching { tagline(app) }
            StartupTrace.mark("warm_font_tagline_done", StartupTrace.nowMs() - t0)
        }, "howtocook-font-tagline").apply { isDaemon = true }.start()
        Thread({
            val t0 = StartupTrace.nowMs()
            runCatching { serifBold(app) }
            StartupTrace.mark("warm_font_bold_done", StartupTrace.nowMs() - t0)
            val t1 = StartupTrace.nowMs()
            runCatching { serifSemiBold(app) }
            StartupTrace.mark("warm_font_semibold_done", StartupTrace.nowMs() - t1)
        }, "howtocook-fonts").apply { isDaemon = true }.start()
    }

    /** 站酷小薇（书卷小楷，顶栏标语 / 引文 / 页码）；失败回退默认字体（不返回 null，不崩）。 */
    fun tagline(context: Context): Typeface {
        taglineCache?.let { return it }
        val t0 = StartupTrace.nowMs()
        val tf = synchronized(taglineLock) {
            taglineCache ?: load(context, TAGLINE_ASSET).also { taglineCache = it }
        }
        StartupTrace.mark("font_tagline_ready", StartupTrace.nowMs() - t0)
        return tf
    }

    /** Noto Serif SC SemiBold（600）：区块标题 / 栏头 / 卡片菜名 / 阶段小标题；失败回退默认字体。 */
    fun serifSemiBold(context: Context): Typeface {
        serifSemiBoldCache?.let { return it }
        val t0 = StartupTrace.nowMs()
        val tf = synchronized(serifSemiBoldLock) {
            serifSemiBoldCache ?: load(context, SERIF_SEMIBOLD_ASSET).also { serifSemiBoldCache = it }
        }
        StartupTrace.mark("font_semibold_ready", StartupTrace.nowMs() - t0)
        return tf
    }

    /** Noto Serif SC Bold（700）：大标题 / 页标题 / 序号；失败回退默认字体。 */
    fun serifBold(context: Context): Typeface {
        serifBoldCache?.let { return it }
        val t0 = StartupTrace.nowMs()
        val tf = synchronized(serifBoldLock) {
            serifBoldCache ?: load(context, SERIF_BOLD_ASSET).also { serifBoldCache = it }
        }
        StartupTrace.mark("font_bold_ready", StartupTrace.nowMs() - t0)
        return tf
    }

    /** 从 assets 解析字体；失败回退 [Typeface.DEFAULT]。 */
    private fun load(context: Context, assetPath: String): Typeface =
        runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrElse { Typeface.DEFAULT }
}
