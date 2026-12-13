package com.dapr.pumpreminder

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Small helpers so the screens can be built in code without layout XML. */
object Ui {
    const val BLUE = 0xFF0B6BCB.toInt()
    const val BLUE_DARK = 0xFF084E96.toInt()
    const val BG = 0xFFF2F6FB.toInt()
    const val CARD = Color.WHITE
    const val INK = 0xFF13233A.toInt()
    const val MUTED = 0xFF5D6B7E.toInt()
    const val RED = 0xFFD64545.toInt()
    const val AMBER_BG = 0xFFFFF4DC.toInt()

    fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    fun rounded(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (stroke > 0) setStroke(stroke, strokeColor)
    }

    fun Context.text(s: String, size: Float, color: Int = INK, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun Context.card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD, dp(18).toFloat())
        setPadding(dp(18), dp(16), dp(18), dp(16))
        elevation = dp(1).toFloat()
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) }
    }

    fun Context.button(s: String, fill: Int = BLUE, textColor: Int = Color.WHITE, onClick: () -> Unit) =
        Button(this).apply {
            text = s
            isAllCaps = false
            textSize = 16f
            setTextColor(textColor)
            background = rounded(fill, dp(14).toFloat())
            stateListAnimator = null
            minHeight = dp(52)
            setOnClickListener { onClick() }
        }

    fun Context.row(vararg views: View, gravity: Int = Gravity.CENTER_VERTICAL) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
        views.forEach { addView(it) }
    }

    fun spacer(ctx: Context) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
    }

    fun fullWidth(ctx: Context, topDp: Int = 0) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = (topDp * ctx.resources.displayMetrics.density).toInt() }
}
