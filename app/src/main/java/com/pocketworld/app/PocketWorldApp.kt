package com.pocketworld.app

import android.app.Application
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.pocketworld.app.data.AuthRepository
import com.pocketworld.app.data.PlaceRepository
import com.pocketworld.app.data.SeedData
import com.pocketworld.app.data.SessionManager
import com.pocketworld.app.data.db.AppDatabase
import com.pocketworld.app.location.LocationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Creates the database, repositories and session once for the whole app. */
class PocketWorldApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: AppDatabase
        private set
    lateinit var session: SessionManager
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var placeRepository: PlaceRepository
        private set
    lateinit var locationProvider: LocationProvider
        private set

    /** Login waits for this */
    lateinit var seedJob: Job
        private set

    override fun onCreate() {
        super.onCreate()
        com.pocketworld.app.util.CrashReporter.install(this)
        database = AppDatabase.get(this)
        session = SessionManager(this)
        authRepository = AuthRepository(database, session, awaitReady = { seedJob.join() })
        placeRepository = PlaceRepository(this, database)
        locationProvider = LocationProvider(this)

        AppCompatDelegate.setDefaultNightMode(session.themeMode)

        // If this fails the app still opens and it is tried again on the next launch
        seedJob = appScope.launch {
            runCatching { SeedData.seedIfNeeded(database) }
                .onFailure { Log.e("PocketWorldApp", "Sample data could not be loaded", it) }
        }
    }
}
