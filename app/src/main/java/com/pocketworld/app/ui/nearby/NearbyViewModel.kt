package com.pocketworld.app.ui.nearby

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.data.PlaceRepository
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.location.LocationProvider
import com.pocketworld.app.util.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NearbyViewModel(
    private val repository: PlaceRepository,
    private val locationProvider: LocationProvider,
    private val userId: Long,
    private val state: SavedStateHandle
) : ViewModel() {

    enum class Sort { DISTANCE, RATING, NEWEST }

    val sort: StateFlow<String> = state.getStateFlow(KEY_SORT, Sort.DISTANCE.name)
    val openOnly: StateFlow<Boolean> = state.getStateFlow(KEY_OPEN, false)
    val eventsOnly: StateFlow<Boolean> = state.getStateFlow(KEY_EVENTS, false)

    val location: StateFlow<LatLng> = locationProvider.lastLocation
        .map { it ?: LocationProvider.DEFAULT_LOCATION }
        .stateIn(viewModelScope, SharingStarted.Eagerly, locationProvider.bestLocation)

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Hides the loading skeleton */
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val filters = combine(sort, openOnly, eventsOnly) { s, o, e -> Triple(s, o, e) }

    val places: StateFlow<List<PlaceSummary>> =
        combine(repository.observeAll(userId), location, filters) { list, loc, (sortName, open, events) ->
            _loaded.value = true
            val filtered = list.filter { p ->
                (!open || Formatters.isOpenNow(p.place)) &&
                    (!events || p.category.isEvent || p.place.eventStart != null)
            }
            when (Sort.valueOf(sortName)) {
                Sort.DISTANCE -> filtered.sortedBy { distance(loc, it) }
                Sort.RATING -> filtered.sortedWith(compareByDescending<PlaceSummary> { it.rating }.thenByDescending { it.reviewCount })
                Sort.NEWEST -> filtered.sortedByDescending { it.place.createdAt }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun distance(from: LatLng, p: PlaceSummary) =
        LocationProvider.distanceMeters(from, LatLng(p.place.latitude, p.place.longitude))

    fun setSort(sort: Sort) { state[KEY_SORT] = sort.name }
    fun setOpenOnly(value: Boolean) { state[KEY_OPEN] = value }
    fun setEventsOnly(value: Boolean) { state[KEY_EVENTS] = value }

    fun hasLocationPermission() = locationProvider.hasPermission()

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            locationProvider.fetchCurrentLocation()
            _refreshing.value = false
        }
    }

    fun toggleFavorite(summary: PlaceSummary) {
        viewModelScope.launch { repository.setFavorite(userId, summary.id, !summary.isFavorite) }
    }

    companion object {
        private const val KEY_SORT = "sort"
        private const val KEY_OPEN = "open_only"
        private const val KEY_EVENTS = "events_only"
    }
}
