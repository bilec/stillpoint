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

    fun update(secondsLeft: Int, duration: Int) {
        segments = minOf(duration, 12)
        val next = (secondsLeft * segments + duration - 1) / duration
        if (next != remaining) {
            remaining = next
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (remaining == 0) return
        val step = 360f / segments
        paint.strokeWidth = minOf(width, height) * 0.18f
        val inset = paint.strokeWidth / 2f
        repeat(remaining) { index ->
            canvas.drawArc(inset, inset, width - inset, height - inset, -90f + index * step, step - 4f, false, paint)
        }
    }
}
