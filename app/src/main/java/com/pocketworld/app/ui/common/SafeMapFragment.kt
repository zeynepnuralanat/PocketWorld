package com.pocketworld.app.ui.common

import android.os.Bundle
import android.util.Log
import com.google.android.gms.maps.SupportMapFragment

/**
 * If the map tab is in the background and the screen is rotated twice, SupportMapFragment
 * crashes with "Map is not ready to invoke map.onSaveInstanceState()".
 * The camera position is saved in the ViewModel anyway, so the error is ignored here.
 */
class SafeMapFragment : SupportMapFragment() {

    override fun onSaveInstanceState(outState: Bundle) {
        try {
            super.onSaveInstanceState(outState)
        } catch (e: Exception) {
            Log.w("SafeMapFragment", "Map state not saved (map was not ready)", e)
        }
    }
}
