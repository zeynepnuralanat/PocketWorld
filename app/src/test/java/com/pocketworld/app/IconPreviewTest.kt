package com.pocketworld.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Saves the launcher icon as PNG */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class IconPreviewTest {
    @Test fun renderIcon() {
        val ctx = ApplicationProvider.getApplicationContext<PocketWorldApp>()
        val size = 432
        val out = Bitmap.createBitmap(size * 3 + 80, size + 40, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.parseColor("#F5EFE4"))
        fun layer(id: Int, tint: Int? = null): Bitmap {
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            ContextCompat.getDrawable(ctx, id)!!.mutate().apply { tint?.let { setTint(it) }; setBounds(0, 0, size, size); draw(Canvas(b)) }
            return b
        }
        val inset = size * 18f / 108f
        fun icon(x: Float, mask: Path, layers: List<Bitmap>, bg: Int? = null) {
            c.save(); c.translate(x, 20f); c.clipPath(mask)
            bg?.let { c.drawColor(it) }
            val scale = size / (size - 2 * inset)
            c.scale(scale, scale); c.translate(-inset, -inset)
            layers.forEach { c.drawBitmap(it, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) }
            c.restore()
        }
        val circle = Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) }
        val squircle = Path().apply { addRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.28f, size * 0.28f, Path.Direction.CW) }
        icon(20f, circle, listOf(layer(R.drawable.ic_launcher_background), layer(R.drawable.ic_launcher_foreground)))
        icon(size + 40f, squircle, listOf(layer(R.drawable.ic_launcher_background), layer(R.drawable.ic_launcher_foreground)))
        icon(size * 2 + 60f, circle, listOf(layer(R.drawable.ic_launcher_monochrome, Color.parseColor("#1E4D57"))), Color.parseColor("#CFE6EA"))
        val dir = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }
        File(dir, "00_icon.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
