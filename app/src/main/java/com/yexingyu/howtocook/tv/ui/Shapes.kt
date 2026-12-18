package com.yexingyu.howtocook.tv.ui

import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable

/** 背景 / 选择器 drawable 的代码工厂（每个 View 各自 new 一份，避免共享状态）。 */
object Shapes {
    val STATE_FOCUSED: IntArray = intArrayOf(android.R.attr.state_focused)
    val STATE_SELECTED: IntArray = intArrayOf(android.R.attr.state_selected)
    val STATE_PRESSED: IntArray = intArrayOf(android.R.attr.state_pressed)
    val STATE_SELECTED_FOCUSED: IntArray = intArrayOf(android.R.attr.state_selected, android.R.attr.state_focused)
    val STATE_DEFAULT: IntArray = intArrayOf()

    fun roundRect(
        fill: Int,
        radiusPx: Float,
        strokeColor: Int? = null,
        strokePx: Int = 0,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
        setColor(fill)
        if (strokeColor != null && strokePx > 0) setStroke(strokePx, strokeColor)
    }

    fun gradient(
        colors: IntArray,
        orientation: GradientDrawable.Orientation,
        radiusPx: Float,
        strokeColor: Int? = null,
        strokePx: Int = 0,
    ): GradientDrawable = GradientDrawable(orientation, colors).apply {
        cornerRadius = radiusPx
        if (strokeColor != null && strokePx > 0) setStroke(strokePx, strokeColor)
    }

    fun oval(fill: Int, strokeColor: Int? = null, strokePx: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
            if (strokeColor != null && strokePx > 0) setStroke(strokePx, strokeColor)
        }

    fun stateList(vararg entries: Pair<IntArray, Drawable>): StateListDrawable =
        StateListDrawable().apply {
            entries.forEach { (states, drawable) -> addState(states, drawable) }
        }

    fun layer(vararg layers: Drawable): LayerDrawable = LayerDrawable(layers)

    fun colorStateList(vararg entries: Pair<IntArray, Int>): ColorStateList =
        ColorStateList(entries.map { it.first }.toTypedArray(), entries.map { it.second }.toIntArray())
}
