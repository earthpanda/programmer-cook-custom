package com.yexingyu.howtocook.tv.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * 10 个分类的线性图标（自绘线稿，归一化 0..1 坐标）。
 * slug 对应占位封面规范里的 meat / veg / fish / egg / grain / box / soup / cup / jar / cake。
 */
internal object PlaceholderIconArt {
    private const val ICON_STROKE_RATIO = 2f / (270f * 0.14f)
    private val oval = RectF()
    private val path = Path()

    fun draw(
        canvas: Canvas,
        slug: String,
        left: Float,
        top: Float,
        size: Float,
        paint: Paint,
    ) {
        if (size <= 0f) return
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(size, size)
        // 归一化坐标里：图标尺寸 = 480×270 卡高 × 0.14，线宽 = 2 设计 px → 比例恒定。
        val pen = Painter(canvas, paint, ICON_STROKE_RATIO)
        when (slug) {
            "meat" -> bowlWithSteam(pen)
            "veg" -> leaf(pen)
            "fish" -> fish(pen)
            "egg" -> friedEgg(pen)
            "grain" -> riceBowl(pen)
            "soup" -> soupPot(pen)
            "cup" -> cup(pen)
            "jar" -> jar(pen)
            "cake" -> cake(pen)
            else -> box(pen)
        }
        canvas.restore()
    }

    private fun bowlWithSteam(p: Painter) {
        p.arc(0.14f, 0.30f, 0.86f, 0.98f, 0f, 180f)
        p.line(0.08f, 0.48f, 0.92f, 0.48f)
        p.path {
            moveTo(0.40f, 0.36f)
            quadTo(0.34f, 0.24f, 0.42f, 0.12f)
        }
        p.path {
            moveTo(0.62f, 0.36f)
            quadTo(0.56f, 0.24f, 0.64f, 0.12f)
        }
    }

    private fun leaf(p: Painter) {
        p.path {
            moveTo(0.50f, 0.94f)
            cubicTo(0.12f, 0.70f, 0.16f, 0.30f, 0.50f, 0.10f)
            cubicTo(0.84f, 0.30f, 0.88f, 0.70f, 0.50f, 0.94f)
            close()
        }
        p.line(0.50f, 0.90f, 0.50f, 0.22f)
        p.line(0.50f, 0.62f, 0.32f, 0.48f)
        p.line(0.50f, 0.62f, 0.68f, 0.48f)
    }

    private fun fish(p: Painter) {
        p.path {
            moveTo(0.08f, 0.50f)
            cubicTo(0.26f, 0.22f, 0.58f, 0.22f, 0.74f, 0.50f)
            cubicTo(0.58f, 0.78f, 0.26f, 0.78f, 0.08f, 0.50f)
            close()
        }
        p.path {
            moveTo(0.72f, 0.50f)
            lineTo(0.94f, 0.28f)
            lineTo(0.94f, 0.72f)
            close()
        }
        p.dot(0.28f, 0.45f, 0.035f)
    }

    private fun friedEgg(p: Painter) {
        p.path {
            moveTo(0.14f, 0.50f)
            cubicTo(0.10f, 0.20f, 0.44f, 0.08f, 0.66f, 0.18f)
            cubicTo(0.92f, 0.28f, 0.92f, 0.66f, 0.72f, 0.80f)
            cubicTo(0.48f, 0.96f, 0.12f, 0.84f, 0.14f, 0.50f)
            close()
        }
        p.circle(0.50f, 0.50f, 0.20f)
    }

    private fun riceBowl(p: Painter) {
        p.arc(0.14f, 0.34f, 0.86f, 0.98f, 0f, 180f)
        p.line(0.08f, 0.52f, 0.92f, 0.52f)
        p.path {
            moveTo(0.24f, 0.50f)
            quadTo(0.30f, 0.24f, 0.50f, 0.24f)
            quadTo(0.70f, 0.24f, 0.76f, 0.50f)
        }
        p.line(0.16f, 0.92f, 0.84f, 0.92f)
    }

    private fun soupPot(p: Painter) {
        p.path {
            moveTo(0.16f, 0.44f)
            lineTo(0.84f, 0.44f)
            lineTo(0.76f, 0.88f)
            lineTo(0.24f, 0.88f)
            close()
        }
        p.line(0.04f, 0.44f, 0.16f, 0.44f)
        p.line(0.84f, 0.44f, 0.96f, 0.44f)
        p.path {
            moveTo(0.40f, 0.34f)
            quadTo(0.34f, 0.24f, 0.42f, 0.14f)
        }
        p.path {
            moveTo(0.62f, 0.34f)
            quadTo(0.56f, 0.24f, 0.64f, 0.14f)
        }
    }

    private fun cup(p: Painter) {
        p.path {
            moveTo(0.28f, 0.36f)
            lineTo(0.72f, 0.36f)
            lineTo(0.64f, 0.90f)
            lineTo(0.36f, 0.90f)
        }
        p.line(0.24f, 0.36f, 0.76f, 0.36f)
        p.line(0.56f, 0.34f, 0.70f, 0.10f)
    }

    private fun jar(p: Painter) {
        p.path {
            moveTo(0.26f, 0.30f)
            lineTo(0.74f, 0.30f)
            lineTo(0.70f, 0.92f)
            lineTo(0.30f, 0.92f)
            close()
        }
        p.line(0.20f, 0.18f, 0.80f, 0.18f)
        p.line(0.22f, 0.30f, 0.78f, 0.30f)
        p.line(0.34f, 0.52f, 0.66f, 0.52f)
        p.line(0.34f, 0.68f, 0.66f, 0.68f)
    }

    private fun cake(p: Painter) {
        p.path {
            moveTo(0.16f, 0.56f)
            lineTo(0.84f, 0.56f)
            lineTo(0.84f, 0.88f)
            lineTo(0.16f, 0.88f)
            close()
        }
        p.path {
            moveTo(0.16f, 0.56f)
            quadTo(0.26f, 0.44f, 0.36f, 0.56f)
            quadTo(0.46f, 0.44f, 0.56f, 0.56f)
            quadTo(0.66f, 0.44f, 0.76f, 0.56f)
        }
        p.line(0.16f, 0.72f, 0.84f, 0.72f)
        p.circle(0.50f, 0.28f, 0.07f)
    }

    private fun box(p: Painter) {
        p.path {
            moveTo(0.18f, 0.34f)
            lineTo(0.50f, 0.14f)
            lineTo(0.86f, 0.34f)
            lineTo(0.54f, 0.54f)
            close()
        }
        p.path {
            moveTo(0.18f, 0.34f)
            lineTo(0.54f, 0.54f)
            lineTo(0.54f, 0.92f)
            lineTo(0.18f, 0.72f)
            close()
        }
        p.path {
            moveTo(0.54f, 0.54f)
            lineTo(0.86f, 0.34f)
            lineTo(0.86f, 0.72f)
            lineTo(0.54f, 0.92f)
        }
    }

    /** 在归一化坐标里画线稿；strokeWidth 采用「图标尺寸的比例」保证缩放一致。 */
    private class Painter(
        private val canvas: Canvas,
        private val paint: Paint,
        override val stroke: Float,
    ) : Strokes {
        init {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
        }

        override fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            canvas.drawLine(x1, y1, x2, y2, paint)
        }

        override fun circle(cx: Float, cy: Float, r: Float) {
            canvas.drawCircle(cx, cy, r, paint)
        }

        override fun dot(cx: Float, cy: Float, r: Float) {
            val style = paint.style
            paint.style = Paint.Style.FILL
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = style
        }

        override fun oval(left: Float, top: Float, right: Float, bottom: Float) {
            oval.set(left, top, right, bottom)
            canvas.drawOval(oval, paint)
        }

        override fun arc(left: Float, top: Float, right: Float, bottom: Float, start: Float, sweep: Float) {
            oval.set(left, top, right, bottom)
            canvas.drawArc(oval, start, sweep, false, paint)
        }

        override fun path(build: Path.() -> Unit) {
            path.reset()
            path.build()
            canvas.drawPath(path, paint)
        }
    }

    private interface Strokes {
        val stroke: Float
        fun line(x1: Float, y1: Float, x2: Float, y2: Float)
        fun circle(cx: Float, cy: Float, r: Float)
        fun dot(cx: Float, cy: Float, r: Float)
        fun oval(left: Float, top: Float, right: Float, bottom: Float)
        fun arc(left: Float, top: Float, right: Float, bottom: Float, start: Float, sweep: Float)
        fun path(build: Path.() -> Unit)
    }
}
