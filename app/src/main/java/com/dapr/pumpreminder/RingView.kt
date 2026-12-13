package com.dapr.pumpreminder

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/** A big circular countdown: coloured arc for time left, number in the middle. */
class RingView(ctx: Context) : View(ctx) {
    var progress = 1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var big = ""
        set(v) { field = v; invalidate() }
    var small = ""
        set(v) { field = v; invalidate() }
    var color = Ui.BLUE
        set(v) { field = v; invalidate() }
    var trackColor = 0xFFE3EAF3.toInt()

    private val arc = RectF()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val bigText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val smallText = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w)
    }

    override fun onDraw(c: Canvas) {
        val size = minOf(width, height).toFloat()
        val stroke = size * 0.075f
        val pad = stroke / 2 + size * 0.02f
        val left = (width - size) / 2 + pad
        val top = (height - size) / 2 + pad
        arc.set(left, top, left + size - 2 * pad, top + size - 2 * pad)

        track.strokeWidth = stroke
        track.color = trackColor
        bar.strokeWidth = stroke
        bar.color = color

        c.drawArc(arc, 0f, 360f, false, track)
        if (progress > 0f) c.drawArc(arc, -90f, 360f * progress, false, bar)

        bigText.textSize = size * 0.22f
        bigText.color = Ui.INK
        smallText.textSize = size * 0.075f
        smallText.color = Ui.MUTED
        val cx = width / 2f
        val cy = height / 2f
        c.drawText(big, cx, cy + bigText.textSize * 0.3f, bigText)
        c.drawText(small, cx, cy + bigText.textSize * 0.3f + smallText.textSize * 1.6f, smallText)
    }
}
