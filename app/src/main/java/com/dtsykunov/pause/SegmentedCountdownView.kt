package com.dtsykunov.pause

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.google.android.material.R
import com.google.android.material.color.MaterialColors

class SegmentedCountdownView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@SegmentedCountdownView, R.attr.colorPrimary)
        style = Paint.Style.STROKE
    }

    private var segments = 0
    private var remaining = 0

    /** One segment per second of the pause; each tick removes one. */
    fun update(secondsLeft: Int, duration: Int) {
        segments = duration
        if (secondsLeft != remaining) {
            remaining = secondsLeft
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (remaining == 0) return
        val step = 360f / segments
        // Shrink the gap on long pauses (up to 60 segments) so the arcs stay visible.
        val gap = minOf(4f, step / 4f)
        paint.strokeWidth = minOf(width, height) * 0.18f
        val inset = paint.strokeWidth / 2f
        repeat(remaining) { index ->
            canvas.drawArc(inset, inset, width - inset, height - inset, -90f + index * step, step - gap, false, paint)
        }
    }
}
