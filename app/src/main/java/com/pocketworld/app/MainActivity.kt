package com.pocketworld.app

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.pocketworld.app.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

/** The only Activity. Sets up the splash screen, the bottom navigation and the start screen. */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    private val topLevelDestinations = setOf(
        R.id.exploreFragment, R.id.nearbyFragment, R.id.savedFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        // must be called before super.onCreate
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        navController = navHost.navController

        // On rotation Navigation restores its own state, so the start screen is only set the first time
        val graph = navController.navInflater.inflate(R.navigation.nav_graph)
        val app = application as PocketWorldApp
        graph.setStartDestination(if (app.session.isLoggedIn) R.id.exploreFragment else R.id.authFragment)
        navController.setGraph(graph, null)

        binding.bottomNav.setupWithNavController(navController)
        // Tapping the current tab again should not reload it
        binding.bottomNav.setOnItemReselectedListener { }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            setBottomNavVisible(destination.id in topLevelDestinations)
            // Tabs go back to the start screen of the graph. After login this has to be the map,
            // otherwise every tab tap adds a new screen to the back stack.
            navController.graph.setStartDestination(
                if (destination.id == R.id.authFragment) R.id.authFragment else R.id.exploreFragment
            )
        }

        // User may have been deleted from the database
        lifecycleScope.launch {
            if (app.authRepository.isSessionStale()) lifecycle.withStarted { logout() }
        }

        if (savedInstanceState == null) com.pocketworld.app.util.CrashReporter.showLastProblem(this)
    }

    /** Logs out and clears the saved tabs, so the next user doesn't see this user's lists. */
    fun logout() {
        (application as PocketWorldApp).authRepository.logout()
        navController.navigate(R.id.action_global_auth)
        topLevelDestinations.forEach { navController.clearBackStack(it) }
    }

    private fun setBottomNavVisible(visible: Boolean) {
        val nav = binding.bottomNav
        if (nav.isVisible == visible) return
        binding.bottomDivider.isVisible = visible
        if (visible) {
            nav.isVisible = true
            nav.translationY = nav.height.toFloat()
            nav.animate().translationY(0f).setDuration(220).start()
        } else {
            nav.animate().cancel()
            nav.translationY = 0f
            nav.visibility = View.GONE
        }
    }
}
