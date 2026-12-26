package com.pocketworld.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.data.AuthRepository
import com.pocketworld.app.data.PlaceRepository
import com.pocketworld.app.data.model.PhotoEntity
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.data.model.ReviewWithAuthor
import com.pocketworld.app.location.LocationProvider
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaceDetailViewModel(
    private val repository: PlaceRepository,
    private val locationProvider: LocationProvider,
    val userId: Long,
    authRepository: AuthRepository,
    state: SavedStateHandle
) : ViewModel() {

    val placeId: Long = state.get<Long>("placeId") ?: 0L

    val summary: StateFlow<PlaceSummary?> = repository.observePlace(placeId, userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val photos: StateFlow<List<PhotoEntity>> = repository.observePhotos(placeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reviews: StateFlow<List<ReviewWithAuthor>> = repository.observeReviews(placeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val visited: StateFlow<Boolean> = repository.observeVisited(userId, placeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val isAdmin: StateFlow<Boolean> = authRepository.observeUser(userId).map { it?.isAdmin == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Percentages, index 0 = 1 star, index 4 = 5 stars */
    val distribution: StateFlow<List<Int>> = reviews.map { list ->
        val counts = IntArray(5)
        list.forEach { counts[(it.review.rating - 1).coerceIn(0, 4)]++ }
        val total = list.size.coerceAtLeast(1)
        counts.map { it * 100 / total }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), List(5) { 0 })

    /** In meters */
    fun distanceTo(summary: PlaceSummary): Float =
        LocationProvider.distanceMeters(locationProvider.bestLocation, LatLng(summary.place.latitude, summary.place.longitude))

    fun toggleFavorite() {
        val s = summary.value ?: return
        viewModelScope.launch { repository.setFavorite(userId, placeId, !s.isFavorite) }
    }

    fun setVisited(value: Boolean) {
        viewModelScope.launch { repository.setVisited(userId, placeId, value) }
    }

    fun addReview(rating: Int, comment: String) {
        viewModelScope.launch { repository.addReview(userId, placeId, rating, comment) }
    }

    /** Admin only. [onDone] runs after the place is deleted. */
    fun deletePlace(onDone: () -> Unit) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            repository.deletePlace(placeId)
            onDone()
        }
    }

    fun deleteReview(reviewId: Long) {
        viewModelScope.launch { repository.deleteReview(reviewId) }
    }
}
