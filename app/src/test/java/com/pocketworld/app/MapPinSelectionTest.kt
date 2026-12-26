package com.pocketworld.app

import android.graphics.Bitmap
import android.os.Looper
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.dynamic.IObjectWrapper
import com.google.android.gms.dynamic.ObjectWrapper
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.internal.ICameraUpdateFactoryDelegate
import com.google.android.gms.maps.internal.IGoogleMapDelegate
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.ui.explore.ExploreMapFragment
import com.pocketworld.app.ui.explore.ExploreViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * Only the selected pin should be yellow.
 * Google Maps doesn't work in unit tests, so a fake map is used. Like on the phone,
 * setIcon() doesn't remove the yellow ring there, only remove() does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "tr-rTR-w393dp-h852dp-xxhdpi")
class MapPinSelectionTest {

    private class FakeMarker(val options: MarkerOptions, var width: Int) {
        var tag: Any? = null
        var position: LatLng = options.position
        var alpha = 1f
        lateinit var binder: Any
    }

    private val live = LinkedHashSet<FakeMarker>()
    private var clickListener: Any? = null

    /** Fake Maps SDK interface, returns empty values by default */
    private fun fake(type: Class<*>, handle: (String, Array<Any?>) -> Any? = { _, _ -> null }): Any =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { self, m, args ->
            val a = args ?: emptyArray()
            when (m.name) {
                "equals" -> self === a[0]
                "hashCode" -> System.identityHashCode(self)
                "toString" -> "fake ${type.simpleName}"
                else -> handle(m.name, a) ?: when (m.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Float::class.javaPrimitiveType -> 0f
                    Void.TYPE -> null
                    else -> if (m.returnType.isInterface) fake(m.returnType) else null
                }
            }
        }

    private fun unwrap(o: Any?): Any? = ObjectWrapper.unwrap(o as IObjectWrapper)

    private fun addMarker(options: MarkerOptions, type: Class<*>): Any {
        val marker = FakeMarker(options, (unwrap(options.icon!!.zza()) as Bitmap).width)
        marker.binder = fake(type) { name, a ->
            when (name) {
                "zzi" -> ObjectWrapper.wrap(marker.tag!!)
                "zzj" -> marker.position
                "zzo" -> { live.remove(marker); null }
                "zzp" -> { marker.alpha = a[0] as Float; null }
                "zzt" -> { marker.width = maxOf(marker.width, (unwrap(a[0]) as Bitmap).width); null }
                "zzw" -> { marker.position = a[0] as LatLng; null }
                "zzz" -> { marker.tag = unwrap(a[0]); null }
                else -> null
            }
        }
        live += marker
        return marker.binder
    }

    private fun fakeMap(): GoogleMap {
        val descriptors = BitmapDescriptorFactory::class.java.methods.first { it.name == "zza" && it.parameterCount == 1 }
        descriptors.invoke(null, fake(descriptors.parameterTypes[0]) { name, a -> if (name == "zzg") ObjectWrapper.wrap(a[0]!!) else null })
        CameraUpdateFactory::class.java.methods.first { it.name == "zza" && it.parameterCount == 1 }
            .invoke(null, fake(ICameraUpdateFactoryDelegate::class.java))
        val markerType = IGoogleMapDelegate::class.java.methods.first { it.name == "addMarker" }.returnType
        val delegate = fake(IGoogleMapDelegate::class.java) { name, a ->
            when (name) {
                "addMarker" -> addMarker(a[0] as MarkerOptions, markerType)
                "clear" -> { live.clear(); null }
                "getCameraPosition" -> CameraPosition.fromLatLngZoom(LatLng(38.46, 27.21), 12f)
                "setOnMarkerClickListener" -> { clickListener = a[0]; null }
                else -> null
            }
        }
        return GoogleMap(delegate as IGoogleMapDelegate)
    }

    private fun tap(id: Long) {
        val marker = live.single { it.tag == id }
        val method = clickListener!!.javaClass.methods.first {
            it.parameterCount == 1 && it.parameterTypes[0] != Any::class.java && it.parameterTypes[0].isInstance(marker.binder)
        }.apply { isAccessible = true }
        assertTrue("the tap was not handled", method.invoke(clickListener, marker.binder) as Boolean)
    }

    private fun settle(ms: Long = 800) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(20) }
    }

    private fun yellow(): List<Any?> {
        val normal = live.minOf { it.width }
        return live.filter { it.width > normal }.map { it.tag }
    }

    @Test fun onlyTheSelectedPinIsYellow() {
        val app = ApplicationProvider.getApplicationContext<PocketWorldApp>()
        app.session.userId = runBlocking { app.seedJob.join(); app.database.userDao().findByUsername("zeynepnur")!!.id }
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            settle(1500)
            lateinit var vm: ExploreViewModel
            sc.onActivity { a ->
                val fragment = (a.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment)
                    .childFragmentManager.primaryNavigationFragment as ExploreMapFragment
                vm = ExploreMapFragment::class.java.getDeclaredMethod("getViewModel").apply { isAccessible = true }.invoke(fragment) as ExploreViewModel
                vm.dropAnimationPlayed = true
                ExploreMapFragment::class.java.getDeclaredMethod("onMapReady", GoogleMap::class.java)
                    .apply { isAccessible = true }.invoke(fragment, fakeMap())
            }
            settle()
            val ids = live.map { it.tag as Long }
            assertTrue("pins on the map: ${ids.size}", ids.size > 10)
            assertEquals(emptyList<Any?>(), yellow())

            for (id in ids) {
                sc.onActivity { tap(id) }
                settle(60)
                assertEquals(listOf<Any?>(id), yellow())
                assertEquals("no pin is lost or doubled", ids.toSet(), live.map { it.tag }.toSet())
                assertEquals(ids.size, live.size)
            }
            // Quick taps
            sc.onActivity { ids.take(5).forEach { tap(it) } }
            settle(200)
            assertEquals(listOf<Any?>(ids[4]), yellow())
            // Same pin again
            sc.onActivity { tap(ids[4]) }
            settle(200)
            assertEquals(listOf<Any?>(ids[4]), yellow())
            // Category filter on and off
            sc.onActivity { vm.setCategory(Category.entries.first { c -> vm.selected.value!!.category == c }) }
            settle(300)
            assertEquals(listOf<Any?>(ids[4]), yellow())
            sc.onActivity { vm.setCategory(null) }
            settle(300)
            assertEquals(listOf<Any?>(ids[4]), yellow())
            assertEquals(ids.size, live.size)
            // Tap on an empty area
            sc.onActivity { vm.select(ExploreViewModel.NONE) }
            settle(200)
            assertEquals(emptyList<Any?>(), yellow())
            assertEquals(ids.size, live.size)
            assertTrue("every pin is fully visible", live.all { it.alpha == 1f })
        }
    }
}
