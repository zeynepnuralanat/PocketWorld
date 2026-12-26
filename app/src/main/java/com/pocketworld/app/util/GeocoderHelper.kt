package com.pocketworld.app.util

import android.content.Context
import android.location.Geocoder
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Finds the address of a point with Geocoder. */
object GeocoderHelper {

    /** "1453. Sk. No:12, Alsancak, Konak/İzmir" */
    suspend fun fullAddress(context: Context, latLng: LatLng): String? = lookup(context, latLng) { a ->
        a.getAddressLine(0)?.removeSuffix(", Türkiye")
    }

    /** "Bornova, İzmir" */
    suspend fun shortArea(context: Context, latLng: LatLng): String? = lookup(context, latLng) { a ->
        listOfNotNull(a.subAdminArea ?: a.subLocality, a.adminArea).distinct().joinToString(", ").ifBlank { null }
    }

    @Suppress("DEPRECATION") // the new version needs API 33
    private suspend fun lookup(context: Context, latLng: LatLng, pick: (android.location.Address) -> String?): String? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            runCatching {
                Geocoder(context, Locale.forLanguageTag("tr"))
                    .getFromLocation(latLng.latitude, latLng.longitude, 1)
                    ?.firstOrNull()
                    ?.let(pick)
            }.getOrNull()
        }
}
