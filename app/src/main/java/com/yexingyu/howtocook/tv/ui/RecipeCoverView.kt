package com.yexingyu.howtocook.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.yexingyu.howtocook.tv.R
import com.yexingyu.howtocook.tv.data.CoverAssets
import com.yexingyu.howtocook.tv.data.PlaceholderPaletteMap
import com.yexingyu.howtocook.tv.data.Recipe

/**
 * 16:9 封面位：有真实封面时用 Glide 加载 assets 里的 WebP（`cover.file` / `cover.fullFile`），
 * 无封面时切换为 [PlaceholderCoverView] 占位（分类渐变 + 图标 + 首字水印）。
 * 底部可叠加进度条（「继续做饭」卡的步骤进度）。
 */
class RecipeCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    /** 圆角（设计 dp）：0.4.0 起可按卡片风格指定（默认 8，与旧卡片一致；首页 Hero / 一桌菜用 10–11.5）。 */
    private val cornerRadiusDesign: Float = 8f,
) : FrameLayout(context, attrs) {

    private val imageView = ImageView(context)
    private val placeholderView = PlaceholderCoverView(context)
    private val progressView = ProgressOverlayView(context)
    private var boundPath: String? = null

    init {
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, UiScale.dpf(cornerRadiusDesign))
            }
        }
        imageView.scaleType = ImageView.ScaleType.CENTER_CROP
        imageView.visibility = GONE
        addView(placeholderView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(imageView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        progressView.visibility = GONE
        addView(progressView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun bind(recipe: Recipe, palettes: PlaceholderPaletteMap, full: Boolean = false) {
        // 相对路径（covers/xxx.webp）按当前数据包根解析成 URI（内置 assets 或外部数据包目录）
        val uri = CoverAssets.uriFor(recipe, full)
        if (recipe.hasCover && !uri.isNullOrBlank()) {
            placeholderView.visibility = GONE
            imageView.visibility = VISIBLE
            if (boundPath != uri) {
                boundPath = uri
                Glide.with(this)
                    .load(uri)
                    .centerCrop()
                    .into(imageView)
            }
        } else {
            if (boundPath != null) {
                Glide.with(this).clear(imageView)
                imageView.setImageDrawable(null)
                boundPath = null
            }
            imageView.visibility = GONE
            placeholderView.visibility = VISIBLE
            placeholderView.bind(recipe, palettes)
        }
        contentDescription = recipe.name
    }

    /** 传入 0..100 显示底部进度条，null 隐藏。 */
    fun setProgress(percent: Int?) {
        if (percent == null) {
            progressView.visibility = GONE
        } else {
            progressView.visibility = VISIBLE
            progressView.setPercent(percent)
        }
    }
}

/** 封面底部的步骤进度条：半透明轨道 + 橙色进度。 */
class ProgressOverlayView @JvmOverloads constructor(context: Context) : View(context) {
    private var percent = 0
    private val trackPaint = Paint().apply {
        color = 0x8C0A0705.toInt()
        style = Paint.Style.FILL
    }
    private val fillPaint = Paint().apply {
        // 进度条用暖白（橙色只保留给焦点环 / 外描边）
        color = context.color(R.color.on_surface)
        style = Paint.Style.FILL
    }

    fun setPercent(value: Int) {
        percent = value.coerceIn(0, 100)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val h = UiScale.dpf(3f).coerceAtLeast(2f)
        val w = width.toFloat()
        val bottom = height.toFloat()
        canvas.drawRect(0f, bottom - h, w, bottom, trackPaint)
        if (percent > 0) {
            canvas.drawRect(0f, bottom - h, w * percent / 100f, bottom, fillPaint)
        }
    }
}
