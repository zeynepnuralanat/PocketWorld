package com.pocketworld.app.ui.nearby

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.transition.MaterialFadeThrough
import com.pocketworld.app.R
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.databinding.FragmentNearbyBinding
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.PlaceCardAdapter
import com.pocketworld.app.ui.common.applySystemBarPadding
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.navigateSafely
import com.pocketworld.app.util.Formatters
import com.pocketworld.app.util.GeocoderHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Places as a list. Can be sorted by distance, rating or date and filtered. */
class NearbyFragment : Fragment(R.layout.fragment_nearby) {

    private var _binding: FragmentNearbyBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NearbyViewModel by viewModels { AppViewModelFactory.Factory }
    private lateinit var adapter: PlaceCardAdapter

    /** Set when a tab or filter is tapped, the next list is shown with a fade */
    private var fadeNextList = false
    private var fading = false
    /** Latest list, may arrive while the old one is still fading out */
    private var latestList: List<PlaceSummary> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = MaterialFadeThrough()
        exitTransition = MaterialFadeThrough()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNearbyBinding.bind(view)
        binding.appBar.applySystemBarPadding(top = true)

        // Wait for the list, needed for the return animation from the detail screen
        postponeEnterTransition()
        binding.recycler.doOnPreDraw { startPostponedEnterTransition() }

        adapter = PlaceCardAdapter(
            style = PlaceCardAdapter.Style.LARGE,
            onClick = { summary, card ->
                navigateSafely(
                    R.id.action_nearby_to_detail,
                    bundleOf("placeId" to summary.id),
                    FragmentNavigatorExtras(card to card.transitionName)
                )
            },
            onFavorite = { viewModel.toggleFavorite(it) }
        )
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter
        // Rows should not move around when the order changes
        binding.recycler.itemAnimator = null
        val firstOpen = savedInstanceState == null && !viewModel.loaded.value
        adapter.entranceAnimation = firstOpen

        binding.swipe.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.k_primary))
        binding.swipe.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(requireContext(), R.color.k_surface))
        binding.swipe.setOnRefreshListener { viewModel.refresh() }

        setupFilters()

        collectWhileStarted(viewModel.places) { list -> showList(list) }
        collectWhileStarted(viewModel.location) { loc ->
            adapter.userLocation = loc
            val area = GeocoderHelper.shortArea(requireContext(), loc)
            _binding?.tvArea?.text = (area ?: "İzmir").uppercase(Formatters.locale(requireContext()))
        }
        collectWhileStarted(viewModel.refreshing) { binding.swipe.isRefreshing = it }

        if (firstOpen) {
            binding.shimmer.startShimmer()
            viewLifecycleOwner.lifecycleScope.launch {
                delay(650)
                _binding?.let { b ->
                    b.shimmer.stopShimmer()
                    b.shimmer.animate().alpha(0f).setDuration(250).withEndAction { _binding?.shimmer?.isVisible = false }.start()
                }
            }
        } else {
            binding.shimmer.isVisible = false
        }

        if (viewModel.hasLocationPermission() && firstOpen) viewModel.refresh()
    }

    private fun showList(list: List<PlaceSummary>) {
        val b = _binding ?: return
        latestList = list
        b.tvCount.text = resources.getQuantityString(R.plurals.nearby_count, list.size, list.size)
        b.empty.isVisible = list.isEmpty() && viewModel.loaded.value

        if (fading) return // the running fade will use latestList
        if (!fadeNextList || adapter.itemCount == 0 || !b.recycler.isLaidOut) {
            fadeNextList = false
            adapter.submitList(list) { if (list.isNotEmpty()) adapter.disableEntranceAnimationAfterFirstFrame() }
            return
        }
        fadeNextList = false
        fading = true
        adapter.disableEntranceAnimation()
        b.recycler.animate().cancel()
        b.recycler.animate().alpha(0f).setDuration(110).withEndAction {
            val rv = _binding?.recycler
            if (rv == null) { fading = false; return@withEndAction }
            adapter.submitList(latestList) {
                fading = false
                val r = _binding?.recycler ?: return@submitList
                (r.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(0, 0)
                r.animate().alpha(1f).setDuration(180).start()
            }
        }.start()
    }

    private fun PlaceCardAdapter.disableEntranceAnimationAfterFirstFrame() {
        _binding?.recycler?.post { disableEntranceAnimation() }
    }

    /**
     * If the filter gives the same list no new list arrives, so cancel the fade request
     * after a while. Otherwise tapping a heart later would trigger it.
     */
    private fun requestFade() {
        fadeNextList = true
        binding.recycler.postDelayed({ fadeNextList = false }, 500)
    }

    private fun setupFilters() {
        val sortChip = when (NearbyViewModel.Sort.valueOf(viewModel.sort.value)) {
            NearbyViewModel.Sort.DISTANCE -> binding.chipDistance
            NearbyViewModel.Sort.RATING -> binding.chipRating
            NearbyViewModel.Sort.NEWEST -> binding.chipNew
        }
        sortChip.isChecked = true
        binding.chipOpen.isChecked = viewModel.openOnly.value
        binding.chipEvents.isChecked = viewModel.eventsOnly.value

        binding.sortGroup.setOnCheckedStateChangeListener { _, ids ->
            val sort = when (ids.firstOrNull()) {
                R.id.chip_rating -> NearbyViewModel.Sort.RATING
                R.id.chip_new -> NearbyViewModel.Sort.NEWEST
                else -> NearbyViewModel.Sort.DISTANCE
            }
            if (sort.name == viewModel.sort.value) return@setOnCheckedStateChangeListener
            requestFade()
            viewModel.setSort(sort)
        }
        binding.chipOpen.setOnCheckedChangeListener { _, checked ->
            requestFade()
            viewModel.setOpenOnly(checked)
        }
        binding.chipEvents.setOnCheckedChangeListener { _, checked ->
            requestFade()
            viewModel.setEventsOnly(checked)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding?.recycler?.animate()?.cancel()
        fading = false
        _binding = null
    }
}
