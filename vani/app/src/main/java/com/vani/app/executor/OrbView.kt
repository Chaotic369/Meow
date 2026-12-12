package com.vani.app.executor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.Settings
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Smooth reactive dot-matrix particle orb for the floating Live overlay:
 * blends seamlessly between Idle, Listening, Thinking/Working, and Speaking styles.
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
    @Volatile private var level = 0f
    fun push(l: Float) { if (l > level) level = l.coerceIn(0f, 1f) }

    private val still = false
    private val darkInk = Color.parseColor("#111827")
    private val dot = Paint().apply { style = Paint.Style.FILL; isAntiAlias = false }
    private val idleTick = Runnable { if (isAttachedToWindow && visibility == VISIBLE) invalidate() }

    private data class Dot(val ri: Int, val a: Float, val r0: Float, val sz: Float, val al: Float, val sp: Float)
    private val dots = ArrayList<Dot>().apply {
        val specs = arrayOf(
            floatArrayOf(16f, 12f, 5.2f, 0.94f, 0.24f),
            floatArrayOf(28f, 18f, 3.8f, 0.54f, -0.16f),
            floatArrayOf(39f, 24f, 3.0f, 0.30f, 0.11f)
        )
        for (ri in specs.indices) {
            val sp = specs[ri]
            val n = sp[1].toInt()
            for (i in 0 until n) {
                add(Dot(ri, (i * 2.0 * PI / n).toFloat(), sp[0], sp[2], sp[3], sp[4]))
            }
        }
    }

    private var t = 0f
    private var last = 0L
    private var wL = 0f
    private var wS = 0f
    private var wW = 0f

    override fun onDraw(c: Canvas) {
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val now = System.nanoTime()
        val dt = if (last == 0L) 0.016f else min(0.05f, (now - last) / 1_000_000_000f)
        last = now
        if (!still) t += dt
        level *= exp(-dt * 3.4f)

        val k = min(1f, dt * 2.4f)
        wL += ((if (mode == 1) 1f else 0f) - wL) * k
        wS += ((if (mode == 2) 1f else 0f) - wS) * k
        wW += ((if (mode == 3) 1f else 0f) - wW) * k
        val wI = (1f - wL - wS - wW).coerceAtLeast(0f)
        val act = (wL + wS + wW).coerceIn(0f, 1f)

        val baseInk = if (onLight) darkInk else Color.WHITE
        val acLum = (Color.red(accent) * 299 + Color.green(accent) * 587 + Color.blue(accent) * 114) / 1000
        val activeInk = if ((onLight && acLum > 150) || (!onLight && acLum < 85)) baseInk else accent
        val ink = ColorUtils.blendARGB(baseInk, activeInk, act * 0.85f)

        val s = size / 100f
        val cx = 50f + sin(t * 0.75f) * 1.2f
        val cy = 50f + cos(t * 0.6f) * 1.2f

        c.save()
        c.translate((width - size) / 2f, (height - size) / 2f)
        c.scale(s, s)

        for (i in dots.indices) {
            val d = dots[i]
            val ang = d.a +
                (t * d.sp * 1.3f) * wI +
                (t * d.sp * 1.9f) * wL +
                (t * (if (d.ri % 2 == 0) 1.55f else -1.2f)) * wW +
                (t * d.sp * 2.2f) * wS
            val iw = sin(t * 1.5f - d.ri * 0.75f)
            val lw = sin(t * 3.3f - d.ri * 0.95f)
            val rI = iw * (2.2f + d.ri * 0.45f)
            val rL = lw * (4.4f + d.ri * 0.8f) + level * 6.0f
            val rW = -2.4f + sin(ang * 2f + t * 3.2f + d.ri * 0.9f) * 3.2f
            val rS = (sin(ang * 3f + t * 3.6f) * 4.8f + cos(ang * 2f - t * 2.4f) * 3.0f + level * 5.4f) * (0.6f + d.ri * 0.2f)
            val rad = d.r0 + rI * wI + rL * wL + rW * wW + rS * wS
            val ws = 0.5f + 0.5f * cos(ang - t * 3.5f - d.ri * 0.55f)
            val sz = d.sz * (1f + wL * maxOf(0f, lw) * 0.34f + wW * ws * 0.46f + wS * 0.32f + level * 0.36f)
            val al = (d.al * (0.86f + 0.24f * act + wW * ws * 0.54f + wL * maxOf(0f, lw) * 0.38f + level * 0.28f)).coerceIn(0f, 1f)
            dot.color = ColorUtils.setAlphaComponent(ink, (al * 255).toInt())
            val px = cx + cos(ang) * rad - sz / 2f
            val py = cy + sin(ang) * rad - sz / 2f
            c.drawRect(px, py, px + sz, py + sz, dot)
        }

        val satSp = 0.78f + wW * 2.5f + wS * 1.25f + wL * 0.9f
        for (tr in 1 downTo 0) {
            val sa = t * satSp - tr * 0.18f - (PI / 3.0).toFloat()
            val sr = 22f + sin(t * 1.8f - tr * 0.2f) * 1.6f + wS * sin(t * 3.4f) * 2.4f
            val sz = if (tr == 0) 5.2f else 3.6f
            dot.color = ColorUtils.setAlphaComponent(activeInk, if (tr == 0) 245 else 110)
            val px = cx + cos(sa) * sr - sz / 2f
            val py = cy + sin(sa) * sr - sz / 2f
            c.drawRect(px, py, px + sz, py + sz, dot)
        }

        c.restore()
        if (!still && isAttachedToWindow && visibility == VISIBLE) {
            removeCallbacks(idleTick)
            if (mode == 0 && level < 0.01f && wL < 0.02f && wS < 0.02f && wW < 0.02f) {
                postDelayed(idleTick, 33L)
            } else {
                postInvalidateOnAnimation()
            }
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(idleTick)
        super.onDetachedFromWindow()
    }
}