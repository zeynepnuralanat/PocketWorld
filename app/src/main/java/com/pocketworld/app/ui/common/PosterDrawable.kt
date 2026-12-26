package com.pocketworld.app.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.pocketworld.app.R
import com.pocketworld.app.data.model.Category
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generated image for places without a photo.
 * The place id is the random seed, so a place always gets the same image. The shape depends on the category.
 */
class PosterDrawable(
    context: Context,
    private val category: Category,
    private val seed: Long
) : Drawable() {

    private val baseColor = ContextCompat.getColor(context, category.colorRes)
    private val ink = ContextCompat.getColor(context, R.color.petrol_900)
    private val sand = ContextCompat.getColor(context, R.color.sand_100)
    private val lemon = ContextCompat.getColor(context, R.color.lemon)
    private val sunset = ContextCompat.getColor(context, R.color.sunset)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    /** 0 = a, 1 = b */
    private fun mix(a: Int, b: Int, ratio: Float) = ColorUtils.blendARGB(a, b, ratio)

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0 || h <= 0) return
        val rnd = Random(seed * 7919 + category.ordinal)

        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())

        // Sky
        val skyTop = mix(baseColor, ink, 0.62f)
        val skyBottom = mix(baseColor, sunset, 0.25f)
        paint.shader = LinearGradient(0f, 0f, 0f, h, skyTop, skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Sun
        val r = minOf(w, h) * (0.20f + rnd.nextFloat() * 0.10f)
        val cx = w * (0.22f + rnd.nextFloat() * 0.56f)
        val cy = h * (0.30f + rnd.nextFloat() * 0.16f)
        val sunColor = if (rnd.nextBoolean()) lemon else mix(lemon, sand, 0.4f)
        paint.color = sunColor
        canvas.drawCircle(cx, cy, r, paint)
        // Stripes on the lower half
        paint.color = mix(skyTop, skyBottom, cy / h)
        var stripeY = cy + r * 0.15f
        var stripeH = r * 0.06f
        while (stripeY < cy + r) {
            canvas.drawRect(cx - r, stripeY, cx + r, stripeY + stripeH, paint)
            stripeY += stripeH * 3.2f
            stripeH *= 1.35f
        }

        when (category) {
            Category.HISTORY -> drawArches(canvas, w, h, rnd)
            Category.NATURE -> drawHills(canvas, w, h, rnd)
            Category.CONCERT -> { drawRings(canvas, w, h, rnd); drawWaves(canvas, w, h, rnd, 2) }
            Category.EXHIBITION -> drawShapes(canvas, w, h, rnd)
            else -> drawWaves(canvas, w, h, rnd, 4)
        }

        // Grain
        paint.color = Color.WHITE
        paint.alpha = 18
        repeat(((w * h) / 900).toInt().coerceAtMost(900)) {
            canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, 1.2f, paint)
        }
        paint.alpha = 255
        canvas.restore()
    }

    private fun drawWaves(canvas: Canvas, w: Float, h: Float, rnd: Random, layers: Int) {
        for (i in 0 until layers) {
            val baseY = h * (0.58f + i * (0.38f / layers))
            val amp = h * (0.025f + rnd.nextFloat() * 0.03f)
            val freq = 1.2f + rnd.nextFloat() * 1.6f
            val phase = rnd.nextFloat() * 2f * PI.toFloat()
            path.reset()
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w) {
                val y = baseY + amp * sin(freq * 2 * PI.toFloat() * x / w + phase)
                path.lineTo(x, y)
                x += w / 48f
            }
            path.lineTo(w, h)
            path.close()
            paint.color = mix(mix(baseColor, ink, 0.15f + i * 0.17f), sand, if (i == 0) 0.12f else 0f)
            canvas.drawPath(path, paint)
        }
    }

    private fun drawHills(canvas: Canvas, w: Float, h: Float, rnd: Random) {
        for (i in 0 until 3) {
            val top = h * (0.52f + i * 0.12f)
            path.reset()
            path.moveTo(0f, h)
            path.lineTo(0f, top + h * 0.08f)
            val peakX = w * (0.2f + rnd.nextFloat() * 0.6f)
            path.quadTo(peakX * 0.5f, top - h * 0.06f, peakX, top)
            path.quadTo(peakX + (w - peakX) * 0.5f, top + h * 0.1f, w, top + h * 0.02f)
            path.lineTo(w, h)
            path.close()
            paint.color = mix(baseColor, ink, 0.1f + i * 0.22f)
            canvas.drawPath(path, paint)
        }
    }

    private fun drawArches(canvas: Canvas, w: Float, h: Float, rnd: Random) {
        val groundY = h * 0.66f
        paint.color = mix(baseColor, ink, 0.35f)
        canvas.drawRect(0f, groundY, w, h, paint)
        val count = 3 + rnd.nextInt(3)
        val archW = w / (count + 0.5f)
        val gap = archW * 0.25f
        for (i in 0 until count) {
            val left = gap + i * archW
            val right = left + archW - gap
            val archTop = groundY - h * (0.16f + rnd.nextFloat() * 0.06f)
            paint.color = mix(baseColor, ink, 0.55f)
            rect.set(left, archTop, right, groundY + h * 0.2f)
            canvas.drawRect(rect, paint)
            val inset = (right - left) * 0.22f
            paint.color = mix(baseColor, sunset, 0.35f)
            val innerTop = archTop + inset * 1.6f
            rect.set(left + inset, innerTop, right - inset, groundY + h * 0.2f)
            canvas.drawRect(rect, paint)
            val radius = (right - left - 2 * inset) / 2
            canvas.drawCircle((left + right) / 2, innerTop, radius, paint)
        }
    }

    private fun drawRings(canvas: Canvas, w: Float, h: Float, rnd: Random) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = minOf(w, h) * 0.018f
        val cx = w * (0.2f + rnd.nextFloat() * 0.6f)
        val cy = h * 0.55f
        for (i in 1..5) {
            paint.color = mix(sand, baseColor, i / 6f)
            paint.alpha = 220 - i * 30
            canvas.drawCircle(cx, cy, minOf(w, h) * 0.09f * i, paint)
        }
        paint.alpha = 255
        paint.style = Paint.Style.FILL
    }

    private fun drawShapes(canvas: Canvas, w: Float, h: Float, rnd: Random) {
        paint.color = mix(baseColor, ink, 0.4f)
        canvas.drawRect(0f, h * 0.7f, w, h, paint)
        path.reset()
        val tx = w * (0.1f + rnd.nextFloat() * 0.3f)
        path.moveTo(tx, h * 0.7f)
        path.lineTo(tx + w * 0.22f, h * 0.38f)
        path.lineTo(tx + w * 0.44f, h * 0.7f)
        path.close()
        paint.color = sunset
        canvas.drawPath(path, paint)
        paint.color = sand
        val sx = w * (0.5f + rnd.nextFloat() * 0.2f)
        canvas.drawRect(sx, h * 0.48f, sx + w * 0.2f, h * 0.7f, paint)
        paint.color = mix(baseColor, sand, 0.3f)
        canvas.drawCircle(sx + w * 0.1f, h * 0.42f, w * 0.05f, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
