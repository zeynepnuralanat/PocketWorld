package com.pocketworld.app.ui.explore

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.pocketworld.app.R
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.ui.common.dp

/** Draws the map pins (category color + icon) and caches them. */
class MarkerFactory(private val context: Context) {

    private val cache = HashMap<String, BitmapDescriptor>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun icon(category: Category, selected: Boolean): BitmapDescriptor {
        val key = "${category.name}_$selected"
        return cache.getOrPut(key) { BitmapDescriptorFactory.fromBitmap(draw(category, selected)) }
    }

    private fun draw(category: Category, selected: Boolean): Bitmap {
        val scale = if (selected) 1.3f else 1f
        val radius = 17f.dp * scale
        val tail = 10f.dp * scale
        val stroke = 2.5f.dp * scale
        val shadow = 3f.dp
        val w = (radius * 2 + stroke * 2 + shadow * 2).toInt()
        val h = (radius * 2 + tail + stroke * 2 + shadow * 2).toInt()
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val cx = w / 2f
        val cy = radius + stroke + shadow

        val color = ContextCompat.getColor(context, category.colorRes)
        val ring = if (selected) ContextCompat.getColor(context, R.color.lemon)
        else ContextCompat.getColor(context, R.color.sand_50)

        // Circle + pointed tip
        val path = Path().apply {
            addCircle(cx, cy, radius + stroke, Path.Direction.CW)
            moveTo(cx - radius * 0.62f, cy + radius * 0.72f)
            lineTo(cx, cy + radius + tail)
            lineTo(cx + radius * 0.62f, cy + radius * 0.72f)
            close()
        }

        paint.color = ColorUtils.setAlphaComponent(0xFF000000.toInt(), 60)
        canvas.save()
        canvas.translate(0f, shadow * 0.8f)
        canvas.drawPath(path, paint)
        canvas.restore()

        paint.color = ring
        canvas.drawPath(path, paint)
        paint.color = color
        canvas.drawCircle(cx, cy, radius - stroke * 0.2f, paint)

        ContextCompat.getDrawable(context, category.iconRes)?.mutate()?.let { d ->
            d.setTint(ContextCompat.getColor(context, R.color.white))
            val iconHalf = (radius * 0.62f).toInt()
            d.setBounds((cx - iconHalf).toInt(), (cy - iconHalf).toInt(), (cx + iconHalf).toInt(), (cy + iconHalf).toInt())
            d.draw(canvas)
        }
        return bitmap
    }
}
