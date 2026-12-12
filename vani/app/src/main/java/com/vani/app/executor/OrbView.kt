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

    private val still = runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private data class Dot(val ri: Int, val a: Float, val r0: Float, val sz: Float, val al: Float, val sp: Float)
    private val dots = ArrayList<Dot>().apply {
        val specs = arrayOf(
            floatArrayOf(18f, 14f, 3.0f, 0.92f, 0.22f),
            floatArrayOf(30f, 20f, 2.0f, 0.48f, -0.15f),
            floatArrayOf(41f, 24f, 1.55f, 0.28f, 0.10f)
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

        val k = min(1f, dt * 1.55f)
        wL += ((if (mode == 1) 1f else 0f) - wL) * k
        wS += ((if (mode == 2) 1f else 0f) - wS) * k
        wW += ((if (mode == 3) 1f else 0f) - wW) * k
        val wI = (1f - wL - wS - wW).coerceAtLeast(0f)
        val act = (wL + wS + wW).coerceIn(0f, 1f)

        val baseInk = if (onLight) Color.parseColor("#111827") else Color.WHITE
        val activeInk = if (onLight && ColorUtils.calculateLuminance(accent) > 0.72) baseInk else accent
        val ink = ColorUtils.blendARGB(baseInk, activeInk, act * 0.8f)

        val s = size / 100f
        val breath = sin(t * 0.9f) * 2.0f

        c.save()
        c.translate((width - size) / 2f, (height - size) / 2f)
        c.scale(s, s)

        for (i in dots.indices) {
            val d = dots[i]
            val ang = d.a +
                (t * d.sp * 0.62f) * wI +
                (t * d.sp * 0.96f) * wL +
                (t * (if (d.ri % 2 == 0) 0.65f else -0.5f)) * wW +
                (t * d.sp * 1.22f) * wS
            val lw = sin(t * 2.1f - d.ri * 1.0f)
            val rad = d.r0 +
                (breath * (0.6f + d.ri * 0.25f)) * wI +
                (lw * (2.8f + d.ri * 0.7f) + level * 5.0f) * wL +
                (-2.2f + sin(ang * 2f + t * 2.0f + d.ri) * 2.0f) * wW +
                ((sin(ang * 3f + t * 2.3f) * 3.8f + cos(ang * 2f - t * 1.7f) * 2.4f + level * 4.5f) * (0.6f + d.ri * 0.2f)) * wS
            val ws = 0.5f + 0.5f * cos(ang - t * 2.8f - d.ri * 0.6f)
            val sz = d.sz * (1f + wL * maxOf(0f, lw) * 0.30f + wW * ws * 0.42f + wS * 0.25f + level * 0.35f)
            val al = (d.al * (0.9f + 0.22f * act + wW * ws * 0.5f + wL * maxOf(0f, lw) * 0.35f + level * 0.25f)).coerceIn(0f, 1f)
            dot.color = ColorUtils.setAlphaComponent(ink, (al * 255).toInt())
            c.drawCircle(50f + cos(ang) * rad, 50f + sin(ang) * rad, sz, dot)
        }

        val sa = t * (0.4f + wW * 1.9f + wS * 0.8f + wL * 0.5f) - (PI / 3.0).toFloat()
        val sr = 24f + wS * sin(t * 3f) * 2f
        dot.color = activeInk
        c.drawCircle(50f + cos(sa) * sr, 50f + sin(sa) * sr, 3.2f, dot)

        c.restore()
        if (!still && isAttachedToWindow && visibility == VISIBLE) postInvalidateOnAnimation()
    }
}