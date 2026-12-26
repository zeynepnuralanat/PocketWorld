package com.pocketworld.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper

/**
 * Location with the classic LocationManager, from the Vogella tutorial (vogella.com/tutorials/AndroidLocationAPI).
 * The app uses [LocationProvider], this one is for devices without Google Play Services.
 */
class LegacyLocationHelper(context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var listener: LocationListener? = null

    fun isAnyProviderEnabled(): Boolean =
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

    /** Newest of the last known locations */
    @SuppressLint("MissingPermission")
    fun lastKnownLocation(): Location? {
        val providers = locationManager.getProviders(true)
        return providers
            .mapNotNull { runCatching { locationManager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    fun start(minTimeMs: Long = 5_000, minDistanceM: Float = 10f, onLocation: (Location) -> Unit) {
        stop()
        val l = LocationListener { location -> onLocation(location) }
        listener = l
        val provider = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
            LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
        locationManager.requestLocationUpdates(provider, minTimeMs, minDistanceM, l, Looper.getMainLooper())
    }

    /** Call in onPause / onStop */
    fun stop() {
        listener?.let { locationManager.removeUpdates(it) }
        listener = null
    }
}
