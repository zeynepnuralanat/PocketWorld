package com.pocketworld.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.util.Formatters
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Location with FusedLocationProviderClient (developer.android.com/develop/sensors-and-location/location). */
class LocationProvider(private val context: Context) {

    private val fused = LocationServices.getFusedLocationProviderClient(context)

    private val _lastLocation = MutableStateFlow<LatLng?>(null)
    val lastLocation: StateFlow<LatLng?> = _lastLocation.asStateFlow()

    val bestLocation: LatLng get() = _lastLocation.value ?: DEFAULT_LOCATION

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Falls back to the last known location if there is no result in 8 seconds. */
    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): LatLng? {
        if (!hasPermission()) return null
        val location: Location? = runCatching {
            withTimeoutOrNull(8_000) {
                fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
            } ?: fused.lastLocation.await()
        }.getOrNull()
        return location?.let { LatLng(it.latitude, it.longitude) }?.also { _lastLocation.value = it }
    }

    /** Location updates while the Flow is collected. */
    @SuppressLint("MissingPermission")
    fun locationUpdates(intervalMs: Long = 10_000): Flow<LatLng> = callbackFlow {
        if (!hasPermission()) {
            close()
            return@callbackFlow
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, intervalMs)
            .setMinUpdateDistanceMeters(15f)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let {
                    val latLng = LatLng(it.latitude, it.longitude)
                    _lastLocation.value = latLng
                    trySend(latLng)
                }
            }
        }
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { fused.removeLocationUpdates(callback) }
    }

    companion object {
        /** Ege University, used when there is no location */
        val DEFAULT_LOCATION = LatLng(38.4560, 27.2270)

        /** In meters */
        fun distanceMeters(a: LatLng, b: LatLng): Float {
            val result = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, result)
            return result[0]
        }

        /** 850 m / 2.4 km */
        fun formatDistance(context: Context, meters: Float): String =
            if (meters < 1000) "${meters.toInt()} m"
            else String.format(Formatters.locale(context), "%.1f km", meters / 1000f)
    }
}
