package com.pocketworld.app

import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.maps.model.LatLng
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.pocketworld.app.data.SeedData
import com.pocketworld.app.data.model.PhotoEntity
import com.pocketworld.app.ui.add.AddPlaceViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Double taps, tabs, switching accounts and editing a place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "tr-rTR-w393dp-h852dp-xxhdpi")
class NavigationSafetyTest {

    private val app get() = ApplicationProvider.getApplicationContext<PocketWorldApp>()

    private fun settle(ms: Long = 1200) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(30) }
    }

    private fun userId(name: String) = runBlocking { app.seedJob.join(); app.database.userDao().findByUsername(name)!!.id }
    private val MainActivity.nav: NavController
        get() = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
    private fun MainActivity.tab(id: Int) { findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = id }
    private fun MainActivity.login(name: String) {
        findViewById<EditText>(R.id.et_username).setText(name)
        findViewById<EditText>(R.id.et_password).setText(SeedData.DEMO_PASSWORD)
        findViewById<View>(R.id.btn_submit).performClick()
    }
    private fun ActivityScenario<MainActivity>.at(id: Int) = onActivity { assertEquals(id, it.nav.currentDestination?.id) }

    @Test fun doubleTapsDoNotCrash() {
        app.session.userId = userId("zeynepnur")
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle()
            sc.onActivity { a -> a.findViewById<View>(R.id.fab_add).let { it.performClick(); it.performClick() } }
            settle()
            sc.at(R.id.addPlaceFragment)
            sc.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            settle()
            sc.onActivity { it.tab(R.id.nearbyFragment) }
            settle(2000)
            sc.onActivity { a ->
                val card = a.findViewById<RecyclerView>(R.id.recycler).getChildAt(0).findViewById<View>(R.id.card)
                card.performClick(); card.performClick()
            }
            settle()
            sc.at(R.id.placeDetailFragment)
            sc.onActivity { a -> a.findViewById<View>(R.id.btn_back).let { it.performClick(); it.performClick() } }
            settle()
            sc.at(R.id.nearbyFragment)
        }
    }

    @Test fun switchingAccountsAfterReopening() {
        app.session.userId = userId("mert")
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle()
            for (tab in listOf(R.id.nearbyFragment, R.id.savedFragment, R.id.exploreFragment, R.id.savedFragment)) { sc.onActivity { it.tab(tab) }; settle(700) }
            sc.onActivity { it.logout() }
            settle()
            sc.onActivity { it.login("yigit") }
            settle(2000)
            for (tab in listOf(R.id.nearbyFragment, R.id.savedFragment)) {
                sc.onActivity { it.tab(tab) }
                settle()
                sc.onActivity { a -> assertEquals(app.session.userId, a.userIdOfTab()) }
            }
        }
    }

    private fun MainActivity.userIdOfTab(): Long {
        val fragment = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).childFragmentManager.primaryNavigationFragment!!
        val vm = fragment.javaClass.getDeclaredMethod("getViewModel").apply { isAccessible = true }.invoke(fragment)!!
        return vm.javaClass.getDeclaredField("userId").apply { isAccessible = true }.getLong(vm)
    }

    @Test fun tabsAfterLoginAndSwitchingAccounts() {
        app.session.logout()
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle()
            sc.onActivity { it.login("mert") }
            settle(2000)
            repeat(2) {
                for (tab in listOf(R.id.nearbyFragment, R.id.savedFragment, R.id.exploreFragment)) { sc.onActivity { it.tab(tab) }; settle(500) }
            }
            sc.onActivity { it.tab(R.id.savedFragment) }
            settle()
            // Back should go to the map from every tab
            sc.onActivity { it.nav.popBackStack() }
            settle()
            sc.at(R.id.exploreFragment)
            sc.onActivity { assertEquals(null, it.nav.previousBackStackEntry) }

            // Second user should not see the lists of the first one
            sc.onActivity { it.tab(R.id.savedFragment) }
            settle()
            sc.onActivity { assertEquals("Mert Akyıldız", it.findViewById<TextView>(R.id.tv_name).text.toString()) }
            sc.onActivity { it.logout() }
            settle()
            sc.at(R.id.authFragment)
            sc.onActivity { it.login("yigit") }
            settle(2000)
            sc.at(R.id.exploreFragment)
            for (tab in listOf(R.id.nearbyFragment, R.id.savedFragment)) {
                sc.onActivity { it.tab(tab) }
                settle()
                sc.at(tab)
                sc.onActivity { a -> assertEquals("The tab belongs to the new user", app.session.userId, a.userIdOfTab()) }
            }
            sc.onActivity { assertEquals("Yiğit Çakar", it.findViewById<TextView>(R.id.tv_name).text.toString()) }
        }
    }

    @Test fun missingUserIsAskedToLogIn() {
        userId("mert")
        app.session.userId = 987_654
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(2000)
            sc.at(R.id.authFragment)
            assertFalse(app.session.isLoggedIn)
        }
    }

    @Test fun adminManagesEveryPlace() {
        val admin = userId("hedera")
        val place = runBlocking { app.database.placeDao().observeAll(admin).first() }.first { it.place.name == "Ege Caz Gecesi" }
        for ((user, visible) in listOf("mert" to View.GONE, "hedera" to View.VISIBLE)) {
            app.session.userId = userId(user)
            ActivityScenario.launch(MainActivity::class.java).use { sc ->
                settle()
                sc.onActivity { it.nav.navigate(R.id.placeDetailFragment, androidx.core.os.bundleOf("placeId" to place.id)) }
                settle(2000)
                sc.onActivity {
                    assertEquals(visible, it.findViewById<View>(R.id.btn_delete_place).visibility)
                    assertEquals(visible, it.findViewById<View>(R.id.btn_edit).visibility)
                }
            }
        }
    }

    @Test fun editingKeepsAddressEventLengthAndPhotosUntilSaved() {
        val id = userId("zeynepnur")
        val place = runBlocking { app.database.placeDao().getOwned(id) }.first { it.name.startsWith("Liman") }
        val photo = runBlocking {
            app.database.photoDao().insert(PhotoEntity(placeId = place.id, uri = "file:///none.jpg"))
            app.database.photoDao().getForPlace(place.id).single()
        }
        val vm = AddPlaceViewModel(app, app.placeRepository, app.locationProvider, id, SavedStateHandle(mapOf("placeId" to place.id)))
        settle()
        vm.setCategory(place.categoryEnum) // same as what the form does
        vm.setIsEvent(true)
        assertFalse("Opening the form is not a change", vm.dirty)
        assertEquals(LatLng(place.latitude, place.longitude), vm.location.value)

        vm.removeExistingPhoto(photo)
        settle(300)
        assertEquals("Not deleted before saving", 1, runBlocking { app.database.photoDao().getForPlace(place.id) }.size)
        assertTrue(vm.save("Yeni ad", "Açıklama", "", "").isEmpty())
        settle()
        val saved = runBlocking { app.database.placeDao().get(place.id)!! }
        assertEquals("Yeni ad", saved.name)
        assertEquals(place.address, saved.address)
        assertEquals(place.eventEnd, saved.eventEnd)
        assertEquals(0, runBlocking { app.database.photoDao().getForPlace(place.id) }.size)
    }
}
