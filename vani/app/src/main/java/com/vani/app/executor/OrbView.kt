package com.vani.app.executor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.min

/**
 * Minimalist static overlay Vani orb matching the borderless white UI:
 * zero animations, soft circular badge, crisp mic or waveform icon.
 */
class OrbView(ctx: Context) : View(ctx) {
    var accent = 0xFF18181B.toInt()
        set(v) {
            if (field != v) {
                field = v
                postInvalidate()
            }
        }

    var onLight = true
        set(v) {
            if (field != v) {
                field = v
                postInvalidate()
            }
        }

    /** 0 idle, 1 listening, 2 speaking, 3 working. */
    @Volatile var mode = 0
        set(v) {
            if (field != v) {
                field = v
                postInvalidate()
            }
        }

    @Volatile var liveActive = false
    @Volatile var strokeMul = 1f
    fun push(l: Float) {}

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rect = RectF()

    override fun onDraw(c: Canvas) {
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val s = size / 100f
        val active = mode != 0
        val ink = when {
            active -> if (onLight && ColorUtils.calculateLuminance(accent) > 0.72) Color.parseColor("#111827") else accent
            onLight -> Color.parseColor("#111827")
            else -> Color.WHITE
        }
        val bg = when {
            active && onLight -> ColorUtils.setAlphaComponent(ink, 0x1A)
            active -> ColorUtils.setAlphaComponent(ink, 0x26)
            onLight -> Color.parseColor("#F3F4F7")
            else -> 0x1EFFFFFF
        }

        c.save()
        c.translate((width - size) / 2f, (height - size) / 2f)
        c.scale(s, s)

        fill.color = bg
        c.drawCircle(50f, 50f, 44f, fill)

        if (mode == 1) {
            bar.color = ink
            val hs = floatArrayOf(12f, 22f, 30f, 22f, 12f)
            for (i in 0 until 5) {
                val h = hs[i]
                val x = 50f - 18f + i * 9f
                rect.set(x - 2.3f, 50f - h / 2f, x + 2.3f, 50f + h / 2f)
                c.drawRoundRect(rect, 2.3f, 2.3f, bar)
            }
        } else {
            line.color = ink
            line.strokeWidth = 4.2f * strokeMul
            rect.set(43.5f, 31f, 56.5f, 52.5f)
            c.drawRoundRect(rect, 6.5f, 6.5f, line)
            rect.set(36f, 36.5f, 64f, 64f)
            c.drawArc(rect, 0f, 180f, false, line)
            c.drawLine(36f, 49f, 36f, 50.5f, line)
            c.drawLine(64f, 49f, 64f, 50.5f, line)
            c.drawLine(50f, 64f, 50f, 71f, line)
            c.drawLine(44f, 71f, 56f, 71f, line)
        }

        c.restore()
    }
}