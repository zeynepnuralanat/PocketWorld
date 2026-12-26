package com.pocketworld.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.core.os.bundleOf
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.bottomnavigation.BottomNavigationView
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

/** Opens all screens and saves screenshots to app/build/screenshots/ */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {

    private val app get() = ApplicationProvider.getApplicationContext<PocketWorldApp>()
    private val outDir = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }

    /** Waits for the main thread and Room */
    private fun settle(ms: Long = 1500) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            Thread.sleep(40)
        }
    }

    private fun snap(view: View, name: String) {
        // Some animations start with the first draw
        view.draw(Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)))
        repeat(12) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            view.draw(Canvas(Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)))
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun loginDemo() = runBlocking {
        app.seedJob.join()
        val user = app.database.userDao().findByUsername(SeedData.DEMO_USERNAME)!!
        app.session.userId = user.id
    }

    @Test
    fun auth() {
        app.session.logout()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "01_auth_login") }
            sc.onActivity { it.findViewById<View>(R.id.btn_mode_register).performClick() }
            settle(800)
            sc.onActivity { snap(it.window.decorView, "02_auth_register") }
        }
    }

    @Test
    fun mainScreens() {
        loginDemo()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "03_explore") }

            sc.onActivity { it.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nearbyFragment }
            settle(2500)
            sc.onActivity {
                val rv = it.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
                check(rv.adapter!!.itemCount == 44) { "Nearby list is incomplete" }
                snap(it.window.decorView, "04_nearby")
            }

            sc.onActivity { it.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.savedFragment }
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "05_saved") }

            val placeId = runBlocking { app.database.placeDao().observeAll(app.session.userId).first() }
                .first { it.place.name == "Ege Caz Gecesi" }.id
            sc.onActivity {
                val nav = (it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                nav.navigate(R.id.placeDetailFragment, bundleOf("placeId" to placeId))
            }
            settle(3000)
            sc.onActivity { snap(it.window.decorView, "06_detail_event") }

            val cafeId = runBlocking { app.database.placeDao().observeAll(app.session.userId).first() }
                .first { it.place.name == "Limon Ağacı Kahve" }.id
            sc.onActivity {
                val nav = (it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                nav.navigate(R.id.placeDetailFragment, bundleOf("placeId" to cafeId))
            }
            settle(3000)
            sc.onActivity { snap(it.window.decorView, "07_detail_cafe") }
            sc.onActivity {
                it.findViewById<androidx.core.widget.NestedScrollView>(R.id.scroll).scrollTo(0, 2400)
                it.findViewById<com.google.android.material.appbar.AppBarLayout>(R.id.app_bar).setExpanded(false, false)
            }
            settle(800)
            sc.onActivity { snap(it.window.decorView, "08_detail_reviews") }

            // Rotate while the review sheet is open
            sc.onActivity { it.findViewById<View>(R.id.fab_review).performClick() }
            settle(1200)
            sc.onActivity { snap(it.window.decorView, "08b_review_sheet") }
            sc.recreate()
            settle(2000)
            sc.onActivity {
                val host = it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
                val detail = host.childFragmentManager.primaryNavigationFragment!!
                check(detail.childFragmentManager.findFragmentByTag("add_review") != null) { "Review sheet was lost on rotation" }
            }

            sc.onActivity {
                val nav = (it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                nav.navigate(R.id.addPlaceFragment)
            }
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "09_add_place") }
            sc.onActivity { it.findViewById<android.widget.EditText>(R.id.et_name).setText("Test Mekanı") }
            sc.recreate()
            settle(2000)
            sc.onActivity {
                val name = it.findViewById<android.widget.EditText>(R.id.et_name).text.toString()
                check(name == "Test Mekanı") { "Form data was lost on rotation: '$name'" }
            }
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h852dp-night-xxhdpi")
    fun darkMode() {
        loginDemo()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2000)
            sc.onActivity { it.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.nearbyFragment }
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "10_nearby_dark") }
            sc.onActivity { it.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.savedFragment }
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "11_saved_dark") }
        }
    }

    @Test
    @Config(qualifiers = "w852dp-h393dp-land-xxhdpi")
    fun landscape() {
        app.session.logout()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2500)
            sc.onActivity { snap(it.window.decorView, "12_auth_landscape") }
        }
    }
}
