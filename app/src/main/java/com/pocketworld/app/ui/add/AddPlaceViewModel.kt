package com.pocketworld.app.ui.add

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.data.PlaceRepository
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.data.model.PhotoEntity
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.location.LocationProvider
import com.pocketworld.app.util.GeocoderHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Form values are kept in SavedStateHandle so they are not lost on rotation
 * or while the camera app is open.
 */
class AddPlaceViewModel(
    private val appContext: Context,
    private val repository: PlaceRepository,
    private val locationProvider: LocationProvider,
    private val userId: Long,
    private val state: SavedStateHandle
) : ViewModel() {

    /** 0 = new place */
    val editingId: Long = state.get<Long>("placeId") ?: 0L
    val isEditing: Boolean get() = editingId > 0

    private val locationFlow = MutableStateFlow(
        state.get<Double>(K_LAT)?.let { LatLng(it, state.get<Double>(K_LNG) ?: 0.0) }
    )
    val location: StateFlow<LatLng?> = locationFlow.asStateFlow()

    val address: StateFlow<String> = state.getStateFlow(K_ADDRESS, "")
    val category: StateFlow<String?> = state.getStateFlow(K_CATEGORY, null)
    val openMinute: StateFlow<Int> = state.getStateFlow(K_OPEN, 9 * 60)
    val closeMinute: StateFlow<Int> = state.getStateFlow(K_CLOSE, 22 * 60)
    val allDay: StateFlow<Boolean> = state.getStateFlow(K_ALL_DAY, false)
    val isEvent: StateFlow<Boolean> = state.getStateFlow(K_IS_EVENT, false)
    val eventStart: StateFlow<Long?> = state.getStateFlow(K_EVENT_START, null)

    val newPhotos: StateFlow<ArrayList<String>> = state.getStateFlow(K_NEW_PHOTOS, arrayListOf())

    private val _existingPhotos = MutableStateFlow<List<PhotoEntity>>(emptyList())
    val existingPhotos: StateFlow<List<PhotoEntity>> = _existingPhotos.asStateFlow()

    private val _geocoding = MutableStateFlow(false)
    val geocoding: StateFlow<Boolean> = _geocoding.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    data class Prefill(val name: String, val description: String, val phone: String, val website: String)

    sealed class Event {
        data class Prefilled(val data: Prefill) : Event()
        data class Saved(val placeId: Long, val wasNew: Boolean) : Event()
    }

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Needed when coming back from the camera */
    var pendingCameraUri: String?
        get() = state[K_CAMERA]
        set(value) { state[K_CAMERA] = value }

    var dirty: Boolean
        get() = state[K_DIRTY] ?: false
        set(value) { state[K_DIRTY] = value }

    init {
        if (isEditing && state.get<Boolean>(K_LOADED) != true) {
            viewModelScope.launch {
                val place = repository.getPlace(editingId) ?: return@launch
                state[K_LOADED] = true
                setLocationInternal(LatLng(place.latitude, place.longitude), geocode = false)
                state[K_ADDRESS] = place.address
                state[K_CATEGORY] = place.category
                state[K_OPEN] = place.openMinute
                state[K_CLOSE] = place.closeMinute
                state[K_ALL_DAY] = place.openMinute == 0 && place.closeMinute >= 24 * 60
                state[K_IS_EVENT] = place.eventStart != null
                state[K_EVENT_START] = place.eventStart
                _events.send(Event.Prefilled(Prefill(place.name, place.description, place.phone.orEmpty(), place.website.orEmpty())))
            }
        }
        if (isEditing) {
            viewModelScope.launch {
                _existingPhotos.value = repository.getPhotos(editingId).filter { it.id !in removedPhotoIds }
            }
        }
    }

    fun initialLocation(): LatLng = location.value ?: locationProvider.bestLocation

    fun hasLocationPermission() = locationProvider.hasPermission()

    private var geocodeJob: Job? = null

    /** Last address found by the Geocoder (not typed by the user) */
    private var lastFoundAddress: String? = null

    /** Waits 400 ms before looking up the address, so it is not called for every small map move. */
    fun setLocation(latLng: LatLng, fromUser: Boolean) {
        if (fromUser) dirty = true
        setLocationInternal(latLng, geocode = true)
    }

    private fun setLocationInternal(latLng: LatLng, geocode: Boolean) {
        locationFlow.value = latLng
        state[K_LAT] = latLng.latitude
        state[K_LNG] = latLng.longitude
        geocodeJob?.cancel()
        _geocoding.value = false
        if (!geocode) return
        geocodeJob = viewModelScope.launch {
            delay(400)
            _geocoding.value = true
            val text = GeocoderHelper.fullAddress(appContext, latLng)
            _geocoding.value = false
            if (text != null) {
                state[K_ADDRESS] = text
                lastFoundAddress = text
            } else if (address.value == lastFoundAddress) {
                // No internet: clear the old address
                state[K_ADDRESS] = ""
            }
        }
    }

    fun useMyLocation(onResult: (LatLng?) -> Unit) {
        viewModelScope.launch {
            val loc = locationProvider.fetchCurrentLocation()
            if (loc != null) setLocation(loc, fromUser = true)
            onResult(loc)
        }
    }

    fun setAddress(text: String) { if (text != address.value) { state[K_ADDRESS] = text } }

    // Setting the same value should not count as a change
    fun setCategory(cat: Category?) {
        if (cat?.name == category.value) return
        dirty = true
        state[K_CATEGORY] = cat?.name
        // Concerts and exhibitions are always events
        if (cat?.isEvent == true) state[K_IS_EVENT] = true
    }

    fun setHours(open: Int? = null, close: Int? = null) {
        dirty = true
        open?.let { state[K_OPEN] = it }
        close?.let { state[K_CLOSE] = it }
    }

    fun setAllDay(value: Boolean) { if (value == allDay.value) return; dirty = true; state[K_ALL_DAY] = value }
    fun setIsEvent(value: Boolean) { if (value == isEvent.value) return; dirty = true; state[K_IS_EVENT] = value }
    fun setEventStart(time: Long) { dirty = true; state[K_EVENT_START] = time }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        dirty = true
        state[K_NEW_PHOTOS] = ArrayList(newPhotos.value + uris.map { it.toString() })
    }

    fun removeNewPhoto(uri: String) {
        state[K_NEW_PHOTOS] = ArrayList(newPhotos.value - uri)
    }

    /** Deleted only when the form is saved */
    private val removedPhotoIds: LongArray get() = state[K_REMOVED_PHOTOS] ?: longArrayOf()

    fun removeExistingPhoto(photo: PhotoEntity) {
        dirty = true
        state[K_REMOVED_PHOTOS] = removedPhotoIds + photo.id
        _existingPhotos.value = _existingPhotos.value - photo
    }

    enum class Error { NAME, CATEGORY, DESCRIPTION, EVENT_DATE }

    /** Returns the errors. If the list is empty, saving has started. */
    fun save(name: String, description: String, phone: String, website: String): List<Error> {
        val errors = mutableListOf<Error>()
        if (name.isBlank()) errors += Error.NAME
        if (category.value == null) errors += Error.CATEGORY
        if (description.isBlank()) errors += Error.DESCRIPTION
        if (isEvent.value && eventStart.value == null) errors += Error.EVENT_DATE
        if (errors.isNotEmpty() || _saving.value) return errors

        val loc = initialLocation()
        val start = if (isEvent.value) eventStart.value else null
        _saving.value = true
        viewModelScope.launch {
            val existing = if (isEditing) repository.getPlace(editingId) else null
            // Keep the length of an existing event, new ones take 3 hours
            val oldStart = existing?.eventStart
            val oldEnd = existing?.eventEnd
            val duration = if (oldStart != null && oldEnd != null) oldEnd - oldStart else 3 * 60 * 60 * 1000L
            val entity = PlaceEntity(
                id = editingId,
                name = name.trim(),
                category = category.value!!,
                description = description.trim(),
                latitude = loc.latitude,
                longitude = loc.longitude,
                address = address.value.ifBlank { "%.5f, %.5f".format(Locale.ROOT, loc.latitude, loc.longitude) },
                phone = phone.trim().ifBlank { null },
                website = website.trim().ifBlank { null },
                openMinute = if (allDay.value) 0 else openMinute.value,
                // Closes after midnight (18:00 - 02:00)
                closeMinute = when {
                    allDay.value -> 24 * 60
                    closeMinute.value <= openMinute.value -> closeMinute.value + 24 * 60
                    else -> closeMinute.value
                },
                eventStart = start,
                eventEnd = start?.let { it + duration },
                ownerId = existing?.ownerId ?: userId,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            val removed = if (isEditing) repository.getPhotos(editingId).filter { it.id in removedPhotoIds } else emptyList()
            val id = repository.savePlace(entity, newPhotos.value.map(Uri::parse), removed)
            _saving.value = false
            dirty = false
            _events.send(Event.Saved(id, wasNew = !isEditing))
        }
        return emptyList()
    }

    companion object {
        private const val K_LAT = "lat"
        private const val K_LNG = "lng"
        private const val K_ADDRESS = "address"
        private const val K_CATEGORY = "category"
        private const val K_OPEN = "open"
        private const val K_CLOSE = "close"
        private const val K_ALL_DAY = "all_day"
        private const val K_IS_EVENT = "is_event"
        private const val K_EVENT_START = "event_start"
        private const val K_NEW_PHOTOS = "new_photos"
        private const val K_REMOVED_PHOTOS = "removed_photos"
        private const val K_CAMERA = "camera_uri"
        private const val K_DIRTY = "dirty"
        private const val K_LOADED = "loaded"
    }
}
