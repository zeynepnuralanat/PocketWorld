package com.pocketworld.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.widget.EditText
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.explore.ExploreViewModel
import com.pocketworld.app.data.SeedData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** The summary card should hide while searching and come back after it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "tr-rTR-w393dp-h852dp-xxhdpi")
class SearchCardCheckTest {
    private val app get() = ApplicationProvider.getApplicationContext<PocketWorldApp>()
    private val outDir = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }
    private fun settle(ms: Long = 1500) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(40) }
    }
    private fun snap(view: View, name: String) {
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun searchHidesCard() {
        runBlocking { var u = app.database.userDao().findByUsername(SeedData.DEMO_USERNAME); while (u == null) { Thread.sleep(100); u = app.database.userDao().findByUsername(SeedData.DEMO_USERNAME) }; app.session.userId = u.id }
        val id = runBlocking { var l = app.database.placeDao().observeAll(app.session.userId).first(); l.first { it.place.name.startsWith("Liman") }.id }
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2500)
            sc.onActivity {
                val host = it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
                val frag = host.childFragmentManager.primaryNavigationFragment!!
                ViewModelProvider(frag, AppViewModelFactory.Factory)[ExploreViewModel::class.java].select(id)
            }
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "20_card_event") }
            sc.onActivity { val et = it.findViewById<EditText>(R.id.et_search); et.requestFocus(); et.setText("ar") }
            settle(1500)
            sc.onActivity {
                check(it.findViewById<View>(R.id.bottom_container).visibility == View.INVISIBLE) { "card should hide" }
                snap(it.window.decorView, "21_search_open")
            }
            sc.onActivity { it.findViewById<EditText>(R.id.et_search).clearFocus() }
            settle(1500)
            sc.onActivity {
                val b = it.findViewById<View>(R.id.bottom_container)
                check(b.visibility == View.VISIBLE && b.alpha == 1f) { "card should return" }
                snap(it.window.decorView, "22_search_closed")
            }
        }
    }
}
