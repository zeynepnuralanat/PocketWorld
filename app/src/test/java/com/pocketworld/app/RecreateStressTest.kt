package com.pocketworld.app

import android.os.Looper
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Rotates the screen and changes the language many times on every main screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecreateStressTest {
    private val app get() = ApplicationProvider.getApplicationContext<PocketWorldApp>()
    private fun settle(ms: Long = 800) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(30) }
    }
    private fun login() = runBlocking {
        var u = app.database.userDao().findByUsername(SeedData.DEMO_USERNAME)
        while (u == null) { Thread.sleep(100); u = app.database.userDao().findByUsername(SeedData.DEMO_USERNAME) }
        app.session.userId = u.id
    }
    private val configs = listOf("+land", "+port", "+land", "+port", "+en-rUS", "+tr-rTR", "+en-rUS", "+land", "+port")

    private fun stress(sc: ActivityScenario<MainActivity>, name: String) {
        configs.forEachIndexed { i, q ->
            RuntimeEnvironment.setQualifiers(q)
            settle(700)
            sc.onActivity { check(!it.isFinishing) { "$name: the app closed after change #$i ($q)" } }
        }
    }

    @Test fun tabs() {
        login()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2000)
            stress(sc, "explore")
            for (tab in listOf(R.id.nearbyFragment, R.id.savedFragment)) {
                sc.onActivity { it.findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = tab }
                settle(1500)
                stress(sc, "tab$tab")
            }
        }
    }

    @Test fun detailAndAdd() {
        login()
        val id = runBlocking { app.database.placeDao().observeAll(app.session.userId).first() }.first().id
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2000)
            sc.onActivity { (it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController.navigate(R.id.placeDetailFragment, bundleOf("placeId" to id)) }
            settle(2000)
            stress(sc, "detail")
            sc.onActivity { (it.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController.navigate(R.id.addPlaceFragment) }
            settle(2000)
            stress(sc, "add")
        }
    }
}
