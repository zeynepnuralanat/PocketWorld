package com.pocketworld.app.ui.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.pocketworld.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Animated background of the login screen: sunset, contour lines and sea. */
class ContourView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val sky1 = ContextCompat.getColor(context, R.color.petrol_900)
    private val sky2 = ContextCompat.getColor(context, R.color.petrol_700)
    private val sunset = ContextCompat.getColor(context, R.color.sunset)
    private val lemon = ContextCompat.getColor(context, R.color.lemon)
    private val sand = ContextCompat.getColor(context, R.color.sand_100)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f.dp
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    /** In seconds */
    private var time = 0f

    /** 0 = below the horizon, 1 = in place */
    var sunRise = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val startedAt = SystemClock.uptimeMillis()

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            // Real time, so the speed is the same on 60 and 120 Hz screens
            time = (SystemClock.uptimeMillis() - startedAt) / 1000f
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator.start()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600
            interpolator = android.view.animation.DecelerateInterpolator(2f)
            addUpdateListener { sunRise = it.animatedValue as Float }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        // Sky
        fill.shader = LinearGradient(0f, 0f, 0f, h, sky1, sky2, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, fill)

        // Sun
        val horizon = h * 0.46f
        val r = minOf(w, h) * 0.20f
        val cx = w * 0.70f
        val cy = horizon - r * 0.35f + (1f - sunRise) * r * 1.6f
        fill.shader = RadialGradient(cx, cy, r * 3.2f,
            ColorUtils.setAlphaComponent(sunset, 90), ColorUtils.setAlphaComponent(sunset, 0), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r * 3.2f, fill)
        fill.shader = LinearGradient(cx, cy - r, cx, cy + r, lemon, sunset, Shader.TileMode.CLAMP)
        canvas.save()
        canvas.clipRect(0f, 0f, w, horizon)
        canvas.drawCircle(cx, cy, r, fill)
        canvas.restore()
        fill.shader = null

        // Contour lines
        val ox = w * 0.22f
        val oy = h * 0.20f
        for (i in 1..9) {
            val base = i * minOf(w, h) * 0.055f
            path.reset()
            val steps = 72
            for (s in 0..steps) {
                val a = s / steps.toFloat() * 2f * PI.toFloat()
                val wobble = 1f +
                    0.10f * sin(3 * a + time * 0.6f + i * 0.5f) +
                    0.06f * cos(5 * a - time * 0.4f + i) +
                    0.04f * sin(2 * a + time * 0.9f)
                val rr = base * wobble
                val x = ox + cos(a) * rr * 1.25f
                val y = oy + sin(a) * rr
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            line.color = ColorUtils.setAlphaComponent(sand, (70 - i * 6).coerceAtLeast(14))
            canvas.drawPath(path, line)
        }

        // Sea
        fill.color = ColorUtils.blendARGB(sky1, sky2, 0.4f)
        canvas.drawRect(0f, horizon, w, h, fill)
        var y = horizon + 6f.dp
        var k = 0
        while (y < h) {
            val shimmer = (sin(time * 1.6f + k * 0.8f) + 1f) / 2f
            line.color = ColorUtils.setAlphaComponent(
                ColorUtils.blendARGB(sunset, lemon, shimmer), (110 - k * 9).coerceAtLeast(0)
            )
            val half = (r * (1.3f - k * 0.08f)).coerceAtLeast(r * 0.2f) * (0.8f + 0.2f * shimmer)
            canvas.drawLine(cx - half, y, cx + half, y, line)
            y += (5f + k * 2.2f).dp
            k++
        }
    }
}
