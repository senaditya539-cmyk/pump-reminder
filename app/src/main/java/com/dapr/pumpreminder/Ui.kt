package com.dapr.pumpreminder

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Small helpers so the screens can be built in code without layout XML. */
object Ui {
    const val BLUE = 0xFF1565C0.toInt()
    const val BLUE_LIGHT = 0xFFE3EEFB.toInt()
    const val GREEN = 0xFF1E8E3E.toInt()
    const val GREEN_LIGHT = 0xFFE6F4EA.toInt()
    const val RED = 0xFFD93025.toInt()
    const val RED_LIGHT = 0xFFFCE8E6.toInt()
    const val BG = 0xFFF4F7FB.toInt()
    const val CARD = Color.WHITE
    const val INK = 0xFF102A43.toInt()
    const val MUTED = 0xFF52606D.toInt()
    const val LINE = 0xFFDCE3EB.toInt()

    fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    fun rounded(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (stroke > 0) setStroke(stroke, strokeColor)
    }

    /** Background with a touch ripple, so taps give visible feedback. */
    fun pressable(base: Drawable, rippleColor: Int = 0x33000000) =
        RippleDrawable(ColorStateList.valueOf(rippleColor), base, null)

    fun Context.text(s: String, size: Float, color: Int = INK, bold: Boolean = false, center: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            setLineSpacing(0f, 1.1f)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            if (center) gravity = Gravity.CENTER
        }

    fun Context.card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD, dp(24).toFloat(), dp(1), LINE)
        setPadding(dp(20), dp(18), dp(20), dp(18))
    }

    /** A large two-line button: big title, smaller subtitle. */
    fun Context.bigButton(
        title: String, sub: String?, fill: Int, textColor: Int = Color.WHITE,
        stroke: Int = 0, height: Int = 96, onClick: () -> Unit,
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        minimumHeight = dp(height)
        setPadding(dp(16), dp(12), dp(16), dp(12))
        background = pressable(rounded(fill, dp(22).toFloat(), if (stroke != 0) dp(2) else 0, stroke))
        isClickable = true
        isFocusable = true
        addView(text(title, 23f, textColor, bold = true, center = true))
        if (sub != null) addView(text(sub, 16f, textColor, center = true).apply { alpha = 0.9f })
        setOnClickListener { onClick() }
    }

    /** A pill you can select (durations, language). */
    fun Context.chip(label: String, selected: Boolean, onClick: () -> Unit) = text(
        label, 19f, if (selected) Color.WHITE else INK, bold = true, center = true
    ).apply {
        minHeight = dp(56)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        background = pressable(
            if (selected) rounded(BLUE, dp(16).toFloat()) else rounded(Color.WHITE, dp(16).toFloat(), dp(2), LINE)
        )
        isClickable = true
        setOnClickListener { onClick() }
    }

    fun Context.row(vararg views: View, gravity: Int = Gravity.CENTER_VERTICAL) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
        views.forEach { addView(it) }
    }

    fun weight(ctx: Context, leftDp: Int = 0) = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        marginStart = (leftDp * ctx.resources.displayMetrics.density).toInt()
    }

    fun spacer(ctx: Context) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
    }

    fun fullWidth(ctx: Context, topDp: Int = 0) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = (topDp * ctx.resources.displayMetrics.density).toInt() }
}
