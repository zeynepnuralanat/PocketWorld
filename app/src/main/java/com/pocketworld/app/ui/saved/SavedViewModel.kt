package com.pocketworld.app.ui.saved

import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketworld.app.data.AuthRepository
import com.pocketworld.app.data.PlaceRepository
import com.pocketworld.app.data.SessionManager
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.data.model.UserStats
import com.pocketworld.app.util.ExplorerLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SavedViewModel(
    private val repository: PlaceRepository,
    authRepository: AuthRepository,
    private val session: SessionManager,
    private val appScope: CoroutineScope,
    @Suppress("unused") private val state: SavedStateHandle
) : ViewModel() {

    val userId = session.userId

    val user = authRepository.observeUser(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val stats: StateFlow<UserStats?> = repository.observeStats(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val favorites: StateFlow<List<PlaceSummary>> = repository.observeFavorites(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Hidden from the list until the undo time is over */
    private val pendingDeletes = MutableStateFlow<Set<Long>>(emptySet())

    val owned: StateFlow<List<PlaceSummary>> = combine(repository.observeOwned(userId), pendingDeletes) { list, pending ->
        list.filter { it.id !in pending }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setFavorite(placeId: Long, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(userId, placeId, favorite) }
    }

    fun markForDelete(placeId: Long) { pendingDeletes.value = pendingDeletes.value + placeId }
    fun undoDelete(placeId: Long) { pendingDeletes.value = pendingDeletes.value - placeId }
    fun commitDelete(placeId: Long) {
        if (placeId !in pendingDeletes.value) return
        // appScope, so it finishes even if the screen is closed
        appScope.launch {
            repository.deletePlace(placeId)
            pendingDeletes.update { it - placeId }
        }
    }

    /** Finish the delete if the screen is closed before the undo time is over */
    override fun onCleared() {
        pendingDeletes.value.forEach { commitDelete(it) }
    }

    /** 0 = light, 1 = dark, 2 = system */
    fun currentThemeIndex(): Int = when (session.themeMode) {
        AppCompatDelegate.MODE_NIGHT_NO -> 0
        AppCompatDelegate.MODE_NIGHT_YES -> 1
        else -> 2
    }

    fun setTheme(index: Int) {
        val mode = when (index) {
            0 -> AppCompatDelegate.MODE_NIGHT_NO
            1 -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        session.themeMode = mode
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun levelFor(visits: Int): ExplorerLevel = ExplorerLevel.forVisits(visits)
}
