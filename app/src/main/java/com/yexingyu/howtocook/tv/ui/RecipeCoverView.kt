package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import com.bumptech.glide.GenericTransitionOptions
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.CoverAssets
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe

/**
 * 16:9 封面位（统一图片规范 · P2-1；vc19 首屏加载提速）：
 * - **成品图统一居中裁切**：固定 16:9 容器（[COVER_ASPECT_RATIO]）+ `ImageView.ScaleType.CENTER_CROP`
 *   + Glide `centerCrop()`，任何尺寸的成品图都铺满 16:9 且居中，不拉伸、不留黑边；
 * - **按实际显示尺寸解码（vc19 P1-2）**：[bind] 新增 `targetWidthPx` / `targetHeightPx`（默认 0 = 保持旧行为）：
 *   两者 > 0 时给 Glide `.override(w, h)`，让 Hero 720×356、一桌菜 206×117、行卡 338×172、分类卡等按
 *   实际显示 px 解码，不再按原图 960×540 解码后 50+ 张叠加拖慢首屏；
 *   Glide 的缓存 key 天然按 override 尺寸区分（full 与 thumb / 不同显示尺寸不会串图）；
 *   同一 `uri + 同一目标尺寸` 的重复 bind（RecyclerView 复用 / 状态刷新）直接命中 Glide 内存缓存、不重新发请求；
 * - **无过渡动画**：`.transition(GenericTransitionOptions.withNoTransition<Drawable>())`，去掉淡入等待；
 * - **首帧前不空白**：加载中先显示 [PlaceholderCoverView] 剪影（分类配色 + 线稿 + 首字），图就绪后
 *   （`RequestListener.onResourceReady`）再隐藏占位；加载失败回到占位，不出现破图 / 黑洞；
 * - **统一亮度 / 对比**：[COVER_TONE] 的轻量 ColorMatrix（饱和度 ×0.96、对比度 ×1.03）对每张封面一致生效；
 * - 照片外沿只叠一圈**极淡暖边** `photo_edge`（10% 暖褐细线）；圆角走 [TvRadii]（照片 18–20px = 9–10 设计 dp）。
 */
class RecipeCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    /** 圆角（设计 dp）：0.4.0 起可按卡片风格指定（默认 [TvRadii.PHOTO_MIN_DP] = 18px；卡片 / Hero / 一桌菜用 9–10）。 */
    private val cornerRadiusDesign: Float = TvRadii.PHOTO_MIN_DP,
) : FrameLayout(context, attrs) {

    /** 统一亮度 / 对比用的滤镜（每张封面一致，见 [COVER_TONE]）。 */
    private val toneFilter: ColorFilter = coverToneFilter()

    // 自定义 ImageView：Glide 每次 setImageDrawable 后都重新套上统一色调滤镜，不被加载流程冲掉
    private val imageView = object : ImageView(context) {
        override fun setImageDrawable(drawable: Drawable?) {
            super.setImageDrawable(drawable)
            colorFilter = toneFilter
        }
    }
    private val placeholderView = PlaceholderCoverView(context)

    /** 当前已发起的请求：uri + 目标尺寸（三者相同 → 命中缓存，不重复请求）。 */
    private var boundUri: String? = null
    private var boundWidthPx: Int = 0
    private var boundHeightPx: Int = 0

    /** vc30：挂起的 Glide 请求（首帧前只画占位剪影，首帧后由页面统一 [startPendingImage] 发起）。 */
    private var pendingUri: String? = null
    private var pendingWidthPx: Int = 0
    private var pendingHeightPx: Int = 0

    /** 当前图片是否已加载就绪（就绪后占位剪影隐藏；失败 / 清空回到占位）。 */
    private var imageReady: Boolean = false

    /** 加载结果监听：首帧前保留剪影占位，图就绪后隐藏占位；失败回到占位（不黑洞）。 */
    private val coverRequestListener = object : RequestListener<Drawable> {
        override fun onLoadFailed(
            e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean,
        ): Boolean {
            imageReady = false
            placeholderView.visibility = VISIBLE
            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean,
        ): Boolean {
            imageReady = true
            placeholderView.visibility = GONE
            return false
        }
    }

    init {
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, UiScale.dpf(cornerRadiusDesign))
            }
        }
        // 极淡暖边 photo_edge：叠在封面之上、裁到圆角轮廓内，不影响布局
        foreground = Shapes.roundRect(
            Color.TRANSPARENT,
            UiScale.dpf(cornerRadiusDesign),
            context.color(R.color.photo_edge),
            TvRadii.hairlinePx(),
        )
        imageView.scaleType = ImageView.ScaleType.CENTER_CROP
        imageView.visibility = GONE
        addView(placeholderView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(imageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /**
     * 绑定一条菜谱封面。
     *
     * @param full true = 大图（`covers/full/`，Hero / 详情）；false = 卡片缩略图（`covers/`）
     * @param targetWidthPx 目标解码宽（px）；与 [targetHeightPx] 同时 > 0 时走 Glide `.override(w, h)`
     *   按实际显示尺寸解码（调用方按设计 dp 用 `UiScale.dp(...)` 换算）；默认 0 = 保持旧行为（不 override）
     * @param targetHeightPx 目标解码高（px）；默认 0 = 保持旧行为
     * @param deferImage vc30：true = 本帧只绑占位剪影（不发 Glide 请求），等页面首帧后调用 [startPendingImage] 再发起；
     *   用于冷启动首屏：封面请求不参与首屏布局构建，首帧后批量发起
     */
    fun bind(
        recipe: Recipe,
        palettes: PlaceholderPaletteMap,
        full: Boolean = false,
        targetWidthPx: Int = 0,
        targetHeightPx: Int = 0,
        deferImage: Boolean = false,
    ) {
        // 相对路径（covers/xxx.webp）按当前数据包根解析成 URI（内置 assets 或外部数据包目录）
        val uri = CoverAssets.uriFor(recipe, full)
        val targetW = targetWidthPx.coerceAtLeast(0)
        val targetH = targetHeightPx.coerceAtLeast(0)
        if (recipe.hasCover && !uri.isNullOrBlank()) {
            imageView.visibility = VISIBLE
            val sameRequest = boundUri == uri && boundWidthPx == targetW && boundHeightPx == targetH
            if (sameRequest) {
                // 同一 uri + 同一目标尺寸：命中 Glide 内存缓存，不重新发请求
                placeholderView.visibility = if (imageReady) GONE else VISIBLE
                if (!imageReady) placeholderView.bind(recipe, palettes)
            } else {
                boundUri = uri
                boundWidthPx = targetW
                boundHeightPx = targetH
                imageReady = false
                // 首帧前先用剪影占位（不空白、不黑洞）；图就绪后由 listener 隐藏
                placeholderView.visibility = VISIBLE
                placeholderView.bind(recipe, palettes)
                if (deferImage) {
                    pendingUri = uri
                    pendingWidthPx = targetW
                    pendingHeightPx = targetH
                } else {
                    pendingUri = null
                    requestImage(uri, targetW, targetH)
                }
            }
        } else {
            clearImage()
            imageView.visibility = GONE
            placeholderView.visibility = VISIBLE
            placeholderView.bind(recipe, palettes)
        }
        contentDescription = recipe.name
    }

    /** vc30：发起 [bind] 时挂起的 Glide 请求（未挂起则无事发生；已绑过同一请求或已清图时跳过）。 */
    fun startPendingImage() {
        val uri = pendingUri ?: return
        pendingUri = null
        if (boundUri != uri) return
        requestImage(uri, pendingWidthPx, pendingHeightPx)
    }

    private fun requestImage(uri: String, targetW: Int, targetH: Int) {
        val builder = Glide.with(this)
            .load(uri)
            .centerCrop()
            .transition(GenericTransitionOptions.withNoTransition<Drawable>())
            .listener(coverRequestListener)
        if (targetW > 0 && targetH > 0) builder.override(targetW, targetH)
        builder.into(imageView)
    }

    /** 清掉当前图片与请求状态（无封面 / 切到无图分支时）。 */
    private fun clearImage() {
        pendingUri = null
        if (boundUri != null) {
            Glide.with(this).clear(imageView)
            imageView.setImageDrawable(null)
            boundUri = null
            boundWidthPx = 0
            boundHeightPx = 0
        }
        imageReady = false
    }

    companion object {
        /** 封面统一宽高比 16:9（容器 / 卡片封面高度都按它算，成品图居中裁切）。 */
        const val COVER_ASPECT_RATIO = 16f / 9f

        /** 统一色调：饱和度系数（轻微降低 → 避免个别封面过艳 / 过绿）。 */
        const val TONE_SATURATION = 0.96f

        /** 统一色调：对比度系数（轻微提高 → 压掉发灰的平图）。 */
        const val TONE_CONTRAST = 1.03f

        /** 对比度以中灰（127.5）为轴时的偏移量：127.5 × (1 − contrast)。 */
        private const val TONE_OFFSET = 127.5f * (1f - TONE_CONTRAST)

        /** 全站封面共用的轻量色调滤镜（饱和度 ×[TONE_SATURATION] → 对比度 ×[TONE_CONTRAST]）。 */
        fun coverToneFilter(): ColorFilter {
            val saturation = ColorMatrix().apply { setSaturation(TONE_SATURATION) }
            val contrast = ColorMatrix(
                floatArrayOf(
                    TONE_CONTRAST, 0f, 0f, 0f, TONE_OFFSET,
                    0f, TONE_CONTRAST, 0f, 0f, TONE_OFFSET,
                    0f, 0f, TONE_CONTRAST, 0f, TONE_OFFSET,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            saturation.postConcat(contrast)
            return ColorMatrixColorFilter(saturation)
        }
    }
}
