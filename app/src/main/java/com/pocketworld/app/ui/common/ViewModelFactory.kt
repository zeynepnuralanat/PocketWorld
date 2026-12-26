package com.pocketworld.app.ui.common

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pocketworld.app.PocketWorldApp
import com.pocketworld.app.ui.add.AddPlaceViewModel
import com.pocketworld.app.ui.auth.AuthViewModel
import com.pocketworld.app.ui.detail.PlaceDetailViewModel
import com.pocketworld.app.ui.explore.ExploreViewModel
import com.pocketworld.app.ui.nearby.NearbyViewModel
import com.pocketworld.app.ui.saved.SavedViewModel

object AppViewModelFactory {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            AuthViewModel(app().authRepository, createSavedStateHandle())
        }
        initializer {
            val app = app()
            ExploreViewModel(app.placeRepository, app.locationProvider, app.session.userId, createSavedStateHandle())
        }
        initializer {
            val app = app()
            NearbyViewModel(app.placeRepository, app.locationProvider, app.session.userId, createSavedStateHandle())
        }
        initializer {
            val app = app()
            PlaceDetailViewModel(app.placeRepository, app.locationProvider, app.session.userId, app.authRepository, createSavedStateHandle())
        }
        initializer {
            val app = app()
            AddPlaceViewModel(app, app.placeRepository, app.locationProvider, app.session.userId, createSavedStateHandle())
        }
        initializer {
            val app = app()
            SavedViewModel(app.placeRepository, app.authRepository, app.session, app.appScope, createSavedStateHandle())
        }
    }

    private fun androidx.lifecycle.viewmodel.CreationExtras.app(): PocketWorldApp =
        this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PocketWorldApp
}
