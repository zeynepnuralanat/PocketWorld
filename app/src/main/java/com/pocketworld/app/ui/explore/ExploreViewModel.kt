package com.pocketworld.app.ui.explore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.data.PlaceRepository
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.location.LocationProvider
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * [query] is the text being typed and only changes the suggestions.
 * [appliedQuery] is set with the search button and filters the pins.
 */
class ExploreViewModel(
    private val repository: PlaceRepository,
    private val locationProvider: LocationProvider,
    private val userId: Long,
    private val state: SavedStateHandle
) : ViewModel() {

    val query: StateFlow<String> = state.getStateFlow(KEY_QUERY, "")
    val appliedQuery: StateFlow<String> = state.getStateFlow(KEY_APPLIED_QUERY, "")
    val category: StateFlow<String?> = state.getStateFlow(KEY_CATEGORY, null)
    val selectedId: StateFlow<Long> = state.getStateFlow(KEY_SELECTED, NONE)

    private val allPlaces = repository.observeAll(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val places: StateFlow<List<PlaceSummary>> = combine(allPlaces, appliedQuery, category) { list, q, cat ->
        val needle = normalize(q)
        list.filter { p ->
            (cat == null || p.place.category == cat) &&
                (needle.isEmpty() || score(p, needle) > 0)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val suggestions: StateFlow<List<PlaceSummary>> = combine(allPlaces, query) { list, q ->
        val needle = normalize(q)
        if (needle.isEmpty()) return@combine emptyList()
        val here = locationProvider.bestLocation
        list.map { it to score(it, needle) }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<PlaceSummary, Int>> { it.second }
                    .thenBy { LocationProvider.distanceMeters(here, LatLng(it.first.place.latitude, it.first.place.longitude)) }
            )
            .take(MAX_SUGGESTIONS)
            .map { it.first }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selected: StateFlow<PlaceSummary?> = combine(allPlaces, selectedId) { list, id ->
        list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val userLocation: StateFlow<LatLng?> = locationProvider.lastLocation

    val bestLocation: LatLng get() = locationProvider.bestLocation

    fun hasLocationPermission() = locationProvider.hasPermission()

    fun setQuery(text: String) {
        state[KEY_QUERY] = text
        if (text.isBlank()) state[KEY_APPLIED_QUERY] = ""
    }

    fun applyQuery() { state[KEY_APPLIED_QUERY] = query.value.trim() }

    fun clearAppliedQuery() { state[KEY_APPLIED_QUERY] = "" }

    fun setCategory(category: Category?) {
        state[KEY_CATEGORY] = category?.name
        // Clear the selection if it is not in the new category
        val sel = selected.value
        if (sel != null && category != null && sel.category != category) select(NONE)
    }

    fun select(id: Long) { state[KEY_SELECTED] = id }

    var savedCamera: Triple<Double, Double, Float>?
        get() {
            val lat = state.get<Double>(KEY_CAM_LAT) ?: return null
            val lng = state.get<Double>(KEY_CAM_LNG) ?: return null
            val zoom = state.get<Float>(KEY_CAM_ZOOM) ?: return null
            return Triple(lat, lng, zoom)
        }
        set(value) {
            state[KEY_CAM_LAT] = value?.first
            state[KEY_CAM_LNG] = value?.second
            state[KEY_CAM_ZOOM] = value?.third
        }

    fun refreshLocation(onResult: (LatLng?) -> Unit = {}) {
        viewModelScope.launch { onResult(locationProvider.fetchCurrentLocation()) }
    }

    fun toggleFavorite(summary: PlaceSummary) {
        viewModelScope.launch { repository.setFavorite(userId, summary.id, !summary.isFavorite) }
    }

    /** Play the drop animation only once */
    var dropAnimationPlayed: Boolean
        get() = state[KEY_DROPPED] ?: false
        set(value) { state[KEY_DROPPED] = value }

    companion object {
        const val NONE = -1L
        const val MAX_SUGGESTIONS = 5
        private const val KEY_QUERY = "query"
        private const val KEY_APPLIED_QUERY = "applied_query"
        private const val KEY_CATEGORY = "category"
        private const val KEY_SELECTED = "selected"
        private const val KEY_CAM_LAT = "cam_lat"
        private const val KEY_CAM_LNG = "cam_lng"
        private const val KEY_CAM_ZOOM = "cam_zoom"
        private const val KEY_DROPPED = "dropped"

        /** Turkish locale because of İ/i and I/ı */
        private val TR = Locale.forLanguageTag("tr")

        /**
         * Lower case without Turkish letters, so "yuruyus" finds "yürüyüş".
         * The length must not change because the bold part uses the same positions.
         */
        fun normalize(text: String): String = text.trim().lowercase(TR).map { FOLD[it] ?: it }.joinToString("")

        private val FOLD = mapOf(
            'ı' to 'i', 'ş' to 's', 'ğ' to 'g', 'ü' to 'u', 'ö' to 'o', 'ç' to 'c', 'â' to 'a', 'î' to 'i', 'û' to 'u'
        )

        /** Search score, 0 = no match. The rating is added so better places come first. */
        fun score(p: PlaceSummary, needle: String): Int {
            val name = normalize(p.place.name)
            val base = when {
                name.startsWith(needle) -> 100
                name.split(' ', '-', '\'').any { it.startsWith(needle) } -> 80
                name.contains(needle) -> 60
                normalize(p.place.address).contains(needle) -> 40
                normalize(p.place.description).contains(needle) -> 20
                else -> 0
            }
            return if (base == 0) 0 else base + p.rating.toInt()
        }
    }
}
