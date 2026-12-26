package com.pocketworld.app.ui.explore

import android.Manifest
import android.animation.ValueAnimator
import androidx.core.animation.doOnEnd
import android.annotation.SuppressLint
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.animation.BounceInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.transition.MaterialFadeThrough
import com.pocketworld.app.BuildConfig
import com.pocketworld.app.R
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.databinding.FragmentExploreBinding
import com.pocketworld.app.location.LocationProvider
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.IntentHelper
import com.pocketworld.app.ui.common.app
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.dp
import com.pocketworld.app.ui.common.loadPlaceImage
import com.pocketworld.app.ui.common.navigateSafely
import com.pocketworld.app.ui.common.pop
import com.pocketworld.app.ui.common.revealWhenLoaded
import com.pocketworld.app.util.Formatters

/** Map screen (main screen of the app). */
class ExploreMapFragment : Fragment(R.layout.fragment_explore) {

    /** [selected] pins are bigger and have a yellow ring */
    private class Pin(val marker: Marker, val place: PlaceSummary, val selected: Boolean)

    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ExploreViewModel by viewModels { AppViewModelFactory.Factory }

    private var map: GoogleMap? = null
    private lateinit var markerFactory: MarkerFactory
    private lateinit var suggestionAdapter: SuggestionAdapter
    /** Pins on the map by place id */
    private val pins = HashMap<Long, Pin>()
    private var searchActive = false
    private var imeWasVisible = false
    private val dropAnimators = ArrayList<ValueAnimator>()
    private var cardSpring: SpringAnimation? = null
    private var cardShown = false
    /** New place, the camera moves to it when its pin is added */
    private var pendingFocusId: Long = ExploreViewModel.NONE
    private var zoomToResultsPending = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        if (granted) {
            enableMyLocation()
            goToMyLocation(animate = true)
        } else {
            _binding?.let {
                Snackbar.make(it.coordinator, R.string.explore_location_denied, Snackbar.LENGTH_LONG)
                    .setAnchorView(it.bottomContainer).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = MaterialFadeThrough()
        exitTransition = MaterialFadeThrough()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentExploreBinding.bind(view)
        markerFactory = MarkerFactory(requireContext())

        // For the return animation from the detail screen
        postponeEnterTransition()
        view.doOnLayout { startPostponedEnterTransition() }

        setupInsets()
        setupSearch()
        setupChips()
        setupButtons()
        setupSummaryCard()
        binding.tvKeyWarning.isVisible = !BuildConfig.HAS_MAPS_KEY

        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync { googleMap -> onMapReady(googleMap) }

        // Id of the new place, set by the add screen
        findNavController().currentBackStackEntry?.savedStateHandle
            ?.getLiveData<Long>(com.pocketworld.app.ui.add.AddPlaceFragment.KEY_NEW_PLACE)
            ?.observe(viewLifecycleOwner) { id ->
                if (id != null && id > 0) {
                    pendingFocusId = id
                    viewModel.select(id)
                    findNavController().currentBackStackEntry?.savedStateHandle
                        ?.remove<Long>(com.pocketworld.app.ui.add.AddPlaceFragment.KEY_NEW_PLACE)
                }
            }

        collectWhileStarted(app.authRepository.observeUser(app.session.userId)) { user ->
            binding.tvAvatar.text = Formatters.initials(user?.displayName ?: "?")
        }
    }

    private fun setupInsets() {
        val topBar = binding.topBar
        val initialTop = topBar.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(topBar) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = initialTop + bars.top)
            v.post { updateMapPadding() }
            // Keyboard was closed with the back gesture, close the search too
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeWasVisible && !imeVisible && _binding?.etSearch?.hasFocus() == true) {
                v.post { hideKeyboard() }
            }
            imeWasVisible = imeVisible
            insets
        }
    }

    @SuppressLint("PotentialBehaviorOverride")
    private fun onMapReady(googleMap: GoogleMap) {
        if (_binding == null) return
        map = googleMap
        googleMap.revealWhenLoaded(binding.mapCover)

        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        googleMap.setMapStyle(
            MapStyleOptions.loadRawResourceStyle(requireContext(), if (night) R.raw.map_style_dark else R.raw.map_style_light)
        )
        googleMap.uiSettings.apply {
            isMyLocationButtonEnabled = false
            isMapToolbarEnabled = false
            isCompassEnabled = true
            isRotateGesturesEnabled = true
        }
        updateMapPadding()

        // Go back to the old position after rotation
        val saved = viewModel.savedCamera
        if (saved != null) {
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(saved.first, saved.second), saved.third))
        } else {
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(viewModel.bestLocation, 12.6f))
        }
        googleMap.setOnCameraIdleListener {
            val pos = googleMap.cameraPosition
            viewModel.savedCamera = Triple(pos.target.latitude, pos.target.longitude, pos.zoom)
        }

        googleMap.setOnMarkerClickListener { marker ->
            val id = marker.tag as? Long ?: return@setOnMarkerClickListener false
            // select() replaces this marker, so get the position first
            val position = pins[id]?.place?.latLng ?: marker.position
            viewModel.select(id)
            googleMap.animateCamera(CameraUpdateFactory.newLatLng(position), 450, null)
            true
        }
        googleMap.setOnMapClickListener {
            viewModel.select(ExploreViewModel.NONE)
            hideKeyboard()
        }

        if (viewModel.hasLocationPermission()) {
            enableMyLocation()
            if (saved == null) goToMyLocation(animate = true)
        } else if (saved == null) {
            askLocationPermission()
        }

        googleMap.clear()
        pins.clear()
        collectWhileStarted(viewModel.places) { places -> syncMarkers(places) }
        collectWhileStarted(viewModel.selectedId) { id -> updateSelectedMarker(id) }
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        if (viewModel.hasLocationPermission()) map?.isMyLocationEnabled = true
    }

    private fun goToMyLocation(animate: Boolean) {
        viewModel.refreshLocation { latLng ->
            if (latLng == null) {
                _binding?.let {
                    Snackbar.make(it.coordinator, R.string.location_unavailable, Snackbar.LENGTH_LONG)
                        .setAnchorView(it.bottomContainer).show()
                }
                return@refreshLocation
            }
            val target: LatLng = latLng
            val update = CameraUpdateFactory.newLatLngZoom(target, 14f)
            if (animate) map?.animateCamera(update, 900, null) else map?.moveCamera(update)
        }
    }

    private fun askLocationPermission() {
        val perms = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (app.session.locationRationaleShown) {
            permissionLauncher.launch(perms)
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setIcon(R.drawable.ic_my_location)
            .setTitle(R.string.explore_location_rationale_title)
            .setMessage(R.string.explore_location_rationale)
            .setPositiveButton(R.string.explore_allow) { _, _ -> permissionLauncher.launch(perms) }
            .setNegativeButton(R.string.explore_not_now, null)
            .show()
        app.session.locationRationaleShown = true
    }

    /** Only adds / removes the pins that changed. */
    private fun syncMarkers(places: List<PlaceSummary>) {
        val googleMap = map ?: return
        val ids = places.map { it.id }.toSet()
        pins.keys.filter { it !in ids }.forEach { id -> pins.remove(id)?.marker?.remove() }
        val selected = viewModel.selectedId.value
        val playDrop = !viewModel.dropAnimationPlayed && places.isNotEmpty()
        var order = 0
        places.forEach { p ->
            val isNew = pins[p.id] == null
            drawPin(p, p.id == selected)
            if (isNew && playDrop) pins[p.id]?.let { animateDrop(it, order++ * 35L) }
        }
        if (playDrop) viewModel.dropAnimationPlayed = true
        // Move to the newly added place
        pins[pendingFocusId]?.let { pin ->
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pin.place.latLng, 16f), 900, null)
            pendingFocusId = ExploreViewModel.NONE
        }
        if (zoomToResultsPending) {
            zoomToResultsPending = false
            zoomToResults(places)
        }
        val filtering = viewModel.appliedQuery.value.isNotBlank() || viewModel.category.value != null
        binding.tvResultCount.isVisible = filtering
        binding.tvResultCount.text = if (places.isEmpty()) getString(R.string.explore_no_results)
        else resources.getQuantityString(R.plurals.explore_results, places.size, places.size)
    }

    private fun animateDrop(pin: Pin, delay: Long) {
        val googleMap = map ?: return
        val marker = pin.marker
        val target = pin.place.latLng
        val projection = googleMap.projection
        val screen = projection.toScreenLocation(target)
        screen.offset(0, -(140.dp))
        val start = projection.fromScreenLocation(screen)
        marker.alpha = 0f
        val animator = ValueAnimator.ofFloat(0f, 1f)
        dropAnimators += animator
        animator.apply {
            duration = 700
            startDelay = delay
            interpolator = BounceInterpolator()
            addUpdateListener { anim ->
                // Pin was removed or replaced while falling
                if (pins[pin.place.id] !== pin) return@addUpdateListener
                val t = anim.animatedValue as Float
                marker.position = LatLng(
                    start.latitude + (target.latitude - start.latitude) * t,
                    start.longitude + (target.longitude - start.longitude) * t
                )
                marker.alpha = (anim.animatedFraction * 4f).coerceAtMost(1f)
            }
            doOnEnd { dropAnimators.remove(animator) }
            start()
        }
    }

    private fun updateSelectedMarker(id: Long) {
        pins.values.toList().forEach { drawPin(it.place, it.place.id == id) }
    }

    /**
     * Adds the pin or replaces it if it changed.
     * setIcon() left the yellow ring on old pins on some phones, so a new marker is added instead.
     */
    private fun drawPin(p: PlaceSummary, selected: Boolean) {
        val googleMap = map ?: return
        val old = pins[p.id]
        if (old != null && old.selected == selected && old.place.category == p.category &&
            old.place.latLng == p.latLng && old.place.place.name == p.place.name
        ) return
        val marker = googleMap.addMarker(
            MarkerOptions()
                .position(p.latLng)
                .title(p.place.name)
                .icon(markerFactory.icon(p.category, selected))
                .anchor(0.5f, 1f)
                .zIndex(if (selected) 10f else 0f)
        ) ?: return
        marker.tag = p.id
        pins[p.id] = Pin(marker, p, selected)
        old?.marker?.remove()
    }

    private val PlaceSummary.latLng get() = LatLng(place.latitude, place.longitude)

    private fun updateMapPadding() {
        val b = _binding ?: return
        val googleMap = map ?: return
        val visibleBottom = if (cardShown) b.bottomContainer.height else (b.bottomContainer.height - b.summary.summaryCard.height)
        googleMap.setPadding(0, b.topBar.height, 0, visibleBottom.coerceAtLeast(0))
    }

    private fun setupSearch() {
        val et = binding.etSearch

        suggestionAdapter = SuggestionAdapter { summary -> onSuggestionPicked(summary) }
        binding.rvSuggestions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSuggestions.adapter = suggestionAdapter
        binding.rvSuggestions.itemAnimator = null
        collectWhileStarted(viewModel.suggestions) { list -> showSuggestions(list) }
        collectWhileStarted(viewModel.userLocation) { loc ->
            suggestionAdapter.userLocation = loc ?: viewModel.bestLocation
        }

        if (et.text.isNullOrEmpty() && viewModel.query.value.isNotEmpty()) et.setText(viewModel.query.value)
        binding.btnClear.isVisible = !et.text.isNullOrEmpty()
        et.doAfterTextChanged { text ->
            viewModel.setQuery(text?.toString().orEmpty())
            binding.btnClear.isVisible = !text.isNullOrEmpty()
        }
        et.setOnFocusChangeListener { _, hasFocus ->
            showSuggestions(viewModel.suggestions.value)
            setSearchActive(hasFocus)
        }
        binding.btnClear.setOnClickListener {
            et.setText("")
            viewModel.clearAppliedQuery()
        }
        et.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (viewModel.query.value.isNotBlank()) requestZoomToResults()
                viewModel.applyQuery()
                hideKeyboard()
                true
            } else false
        }
        binding.tvAvatar.setOnClickListener {
            requireActivity().findViewById<BottomNavigationView>(R.id.bottom_nav).selectedItemId = R.id.savedFragment
        }
    }

    /** Hides the summary card while searching. It comes back when the search is closed. */
    private fun setSearchActive(active: Boolean) {
        val b = _binding ?: return
        if (searchActive == active) return
        searchActive = active
        val bottom = b.bottomContainer
        bottom.animate().cancel()
        if (active) {
            bottom.animate().alpha(0f).setDuration(150)
                .withEndAction { if (searchActive) _binding?.bottomContainer?.visibility = View.INVISIBLE }
                .start()
        } else {
            bottom.visibility = View.VISIBLE
            bottom.animate().alpha(1f).setDuration(200).start()
        }
    }

    private fun showSuggestions(list: List<PlaceSummary>) {
        val b = _binding ?: return
        suggestionAdapter.query = viewModel.query.value
        suggestionAdapter.submitList(list) {
            // Bind again so the bold part is updated
            suggestionAdapter.notifyItemRangeChanged(0, suggestionAdapter.itemCount)
        }
        b.suggestionCard.isVisible = b.etSearch.hasFocus() && list.isNotEmpty()
    }

    private fun onSuggestionPicked(s: PlaceSummary) {
        val b = _binding ?: return
        viewModel.clearAppliedQuery()
        // The place may be in another category
        if (viewModel.category.value != null && viewModel.category.value != s.category.name) {
            checkCategoryChip(null)
            viewModel.setCategory(null)
        }
        b.etSearch.setText(s.place.name)
        b.etSearch.setSelection(b.etSearch.text?.length ?: 0)
        hideKeyboard()
        viewModel.select(s.id)
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(s.place.latitude, s.place.longitude), 16f), 700, null)
    }

    /**
     * Moves the camera when the filtered list arrives. If the list doesn't change
     * nothing arrives, so use the current one after a short wait.
     */
    private fun requestZoomToResults() {
        zoomToResultsPending = true
        binding.root.postDelayed({
            if (_binding != null && zoomToResultsPending) {
                zoomToResultsPending = false
                zoomToResults(viewModel.places.value)
            }
        }, 500)
    }

    private fun zoomToResults(places: List<PlaceSummary>) {
        val googleMap = map ?: return
        when {
            places.isEmpty() -> return
            places.size == 1 -> {
                val p = places.first()
                viewModel.select(p.id)
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.place.latitude, p.place.longitude), 15f))
            }
            else -> {
                val bounds = LatLngBounds.builder().apply {
                    places.forEach { include(LatLng(it.place.latitude, it.place.longitude)) }
                }.build()
                // Google Maps throws an exception if the padding doesn't fit (landscape), so try smaller ones
                val fits = listOf(64.dp, 24.dp, 0).any { margin ->
                    runCatching { googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, margin)) }.isSuccess
                }
                if (!fits) googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(bounds.center, 11f))
            }
        }
    }

    /** "All" + one chip for each category. */
    private fun setupChips() {
        val group = binding.chipGroup
        group.setOnCheckedStateChangeListener(null)
        group.removeAllViews()
        val inflater = layoutInflater
        val all = (inflater.inflate(R.layout.item_filter_chip, group, false) as Chip).apply {
            id = View.generateViewId()
            isSaveEnabled = false
            setText(R.string.cat_all)
            setChipIconResource(R.drawable.ic_explore)
            tag = null
        }
        group.addView(all)
        Category.entries.forEach { cat ->
            val chip = (inflater.inflate(R.layout.item_filter_chip, group, false) as Chip).apply {
                id = View.generateViewId()
                isSaveEnabled = false
                setText(cat.titleRes)
                setChipIconResource(cat.iconRes)
                chipIconTint = android.content.res.ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(
                        ContextCompat.getColor(context, R.color.k_on_ink),
                        ContextCompat.getColor(context, cat.colorRes)
                    )
                )
                tag = cat
            }
            group.addView(chip)
        }
        checkCategoryChip(viewModel.category.value)

        for (i in 0 until group.childCount) {
            val chip = group.getChildAt(i) as Chip
            chip.setOnClickListener {
                chip.isChecked = true // the selected chip can't be unselected
                chip.pop()
                onCategoryPicked(chip.tag as? Category)
            }
        }
    }

    /** Checks the chip without filtering again */
    private fun checkCategoryChip(categoryName: String?) {
        val group = _binding?.chipGroup ?: return
        for (i in 0 until group.childCount) {
            val chip = group.getChildAt(i) as Chip
            val match = (chip.tag as? Category)?.name == categoryName
            if (chip.isChecked != match) chip.isChecked = match
        }
    }

    private fun onCategoryPicked(category: Category?) {
        if (viewModel.category.value == category?.name) return
        requestZoomToResults()
        viewModel.setCategory(category)
    }

    private fun setupButtons() {
        binding.fabLocation.setOnClickListener {
            it.pop()
            if (viewModel.hasLocationPermission()) goToMyLocation(animate = true) else askLocationPermission()
        }
        binding.fabAdd.setOnClickListener {
            navigateSafely(R.id.action_explore_to_add)
        }
    }

    private fun setupSummaryCard() {
        val container = binding.bottomContainer
        cardSpring = SpringAnimation(container, DynamicAnimation.TRANSLATION_Y).apply {
            spring = SpringForce().apply {
                dampingRatio = SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY
                stiffness = SpringForce.STIFFNESS_LOW
            }
            addEndListener { _, _, _, _ -> updateMapPadding() }
        }
        container.doOnLayout {
            if (!cardShown) container.translationY = hiddenOffset()
            updateMapPadding()
        }
        collectWhileStarted(viewModel.selected) { summary ->
            if (summary == null) showCard(false) else {
                bindSummary(summary)
                showCard(true)
            }
        }
        collectWhileStarted(viewModel.userLocation) {
            viewModel.selected.value?.let { bindSummary(it) }
        }
    }

    private fun hiddenOffset(): Float = ((_binding?.summary?.summaryCard?.height ?: 0) + 24.dp).toFloat()

    private fun showCard(show: Boolean) {
        if (show == cardShown && cardSpring?.isRunning != true) return
        cardShown = show
        val b = _binding ?: return
        b.bottomContainer.doOnLayout {
            cardSpring?.animateToFinalPosition(if (show) 0f else hiddenOffset())
        }
    }

    private fun bindSummary(s: PlaceSummary) {
        val card = binding.summary
        val p = s.place
        val ctx = requireContext()
        card.summaryCard.transitionName = "place_card_${p.id}"
        card.ivCover.loadPlaceImage(s.coverUri, s.category, p.id)
        card.tvCategory.text = getString(s.category.titleRes)
        card.tvCategory.setTextColor(ContextCompat.getColor(ctx, s.category.colorRes))
        card.tvName.text = p.name

        val distance = LocationProvider.distanceMeters(viewModel.bestLocation, LatLng(p.latitude, p.longitude))
        val ratingPart = if (s.reviewCount > 0) "${Formatters.rating(ctx, s.rating)} (${s.reviewCount})" else getString(R.string.explore_new)
        card.tvMeta.text = "$ratingPart  ·  ${LocationProvider.formatDistance(ctx, distance)}"

        // Short text, otherwise it doesn't fit next to the heart
        val eventText = if (Formatters.eventState(p) == Formatters.EventState.LIVE) getString(R.string.event_live_tag)
        else Formatters.eventShortText(ctx, p)
        card.tvEventBadge.isVisible = eventText != null
        card.tvEventBadge.text = eventText

        val open = Formatters.isOpenNow(p)
        card.tvOpen.text = "${getString(if (open) R.string.detail_open else R.string.detail_closed)} · ${Formatters.hoursText(ctx, p)}"
        card.tvOpen.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (open) R.drawable.bg_dot_open else R.drawable.bg_dot_closed, 0, 0, 0
        )

        card.btnFav.setIconResource(if (s.isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite)
        card.btnFav.setOnClickListener {
            it.pop()
            viewModel.toggleFavorite(s)
        }
        card.btnRoute.setOnClickListener { IntentHelper.openDirections(ctx, p) }
        val openDetail = View.OnClickListener { openDetail(s) }
        card.summaryCard.setOnClickListener(openDetail)
        card.btnDetails.setOnClickListener(openDetail)
    }

    private fun openDetail(s: PlaceSummary) {
        val card = binding.summary.summaryCard
        val extras = FragmentNavigatorExtras(card to card.transitionName)
        navigateSafely(
            R.id.action_explore_to_detail,
            bundleOf("placeId" to s.id),
            extras
        )
    }

    private fun hideKeyboard() {
        val b = _binding ?: return
        val imm = requireContext().getSystemService<InputMethodManager>()
        imm?.hideSoftInputFromWindow(b.etSearch.windowToken, 0)
        b.etSearch.clearFocus()
        b.suggestionCard.isVisible = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cardSpring?.cancel()
        _binding?.bottomContainer?.animate()?.cancel()
        // Remove the listeners, otherwise the old view and map stay in memory after rotation
        dropAnimators.toList().forEach { it.removeAllUpdateListeners(); it.cancel() }
        dropAnimators.clear()
        map?.let { m ->
            runCatching { // map view may already be destroyed
                m.setOnMarkerClickListener(null)
                m.setOnMapClickListener(null)
                m.setOnCameraIdleListener(null)
                @SuppressLint("MissingPermission")
                if (viewModel.hasLocationPermission()) m.isMyLocationEnabled = false
            }
        }
        searchActive = false
        imeWasVisible = false
        zoomToResultsPending = false
        pins.clear()
        map = null
        _binding = null
    }
}
