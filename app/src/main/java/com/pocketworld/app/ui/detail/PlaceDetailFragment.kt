package com.pocketworld.app.ui.detail

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import com.google.android.material.transition.MaterialContainerTransform
import com.pocketworld.app.R
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.databinding.FragmentPlaceDetailBinding
import com.pocketworld.app.databinding.IncludeRatingRowBinding
import com.pocketworld.app.location.LocationProvider
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.IntentHelper
import com.pocketworld.app.ui.common.app
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.dp
import com.pocketworld.app.ui.common.navigateBackFrom
import com.pocketworld.app.ui.common.navigateSafely
import com.pocketworld.app.ui.common.pop
import com.pocketworld.app.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Place / event detail screen. */
class PlaceDetailFragment : Fragment(R.layout.fragment_place_detail) {

    private var _binding: FragmentPlaceDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PlaceDetailViewModel by viewModels { AppViewModelFactory.Factory }
    private val photoAdapter = PhotoPagerAdapter()
    private lateinit var reviewAdapter: ReviewAdapter
    private var lastRatingAnimated = -1.0
    private var dotsMediator: TabLayoutMediator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedElementEnterTransition = MaterialContainerTransform().apply {
            drawingViewId = R.id.nav_host
            duration = 480
            scrimColor = Color.TRANSPARENT
            setAllContainerColors(ContextCompat.getColor(requireContext(), R.color.k_background))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlaceDetailBinding.bind(view)
        // Must match the transitionName of the card
        binding.detailRoot.transitionName = "place_card_${viewModel.placeId}"

        setupInsets()
        setupToolbar()
        setupGallery()
        setupReviews()
        setupStaticLabels()

        binding.fabReview.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(AddReviewSheet.TAG) == null) {
                AddReviewSheet().show(childFragmentManager, AddReviewSheet.TAG)
            }
        }
        childFragmentManager.setFragmentResultListener(AddReviewSheet.RESULT_KEY, viewLifecycleOwner) { _, _ ->
            Snackbar.make(binding.detailRoot, R.string.review_thanks, Snackbar.LENGTH_SHORT)
                .setAnchorView(binding.fabReview).show()
            binding.appBar.setExpanded(false, true)
            binding.scroll.post { _binding?.let { b -> b.scroll.smoothScrollTo(0, b.rvReviews.top) } }
        }

        binding.scroll.setOnScrollChangeListener { _: View, _: Int, y: Int, _: Int, oldY: Int ->
            val fab = _binding?.fabReview ?: return@setOnScrollChangeListener
            if (y > oldY + 6) fab.shrink() else if (y < oldY - 6) fab.extend()
        }

        collectWhileStarted(viewModel.summary) { s ->
            if (s == null) return@collectWhileStarted
            bind(s)
        }
        collectWhileStarted(viewModel.photos) { photos ->
            val s = viewModel.summary.value
            photoAdapter.submit(photos.map { it.uri }, s?.category ?: com.pocketworld.app.data.model.Category.CAFE, viewModel.placeId)
            binding.dots.isVisible = photos.size > 1
        }
        collectWhileStarted(viewModel.reviews) { list ->
            reviewAdapter.submitList(list)
            binding.tvNoReviews.isVisible = list.isEmpty()
            binding.tvReviewsBadge.text = list.size.toString()
        }
        collectWhileStarted(viewModel.isAdmin) { admin ->
            reviewAdapter.isAdmin = admin
            viewModel.summary.value?.let { updateManageButtons(it) }
        }
        collectWhileStarted(viewModel.distribution) { percents -> bindDistribution(percents) }
        collectWhileStarted(viewModel.visited) { visited ->
            binding.btnVisited.isChecked = visited
            binding.tvVisitedBadge.isVisible = visited
            binding.btnVisited.setIconResource(if (visited) R.drawable.ic_check else R.drawable.ic_where_to_vote)
        }
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = bars.top }
            binding.fabReview.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = 20.dp + bars.bottom }
            binding.content.updatePadding(bottom = (120 * resources.displayMetrics.density).toInt() + bars.bottom)
            insets
        }
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { navigateBackFrom(R.id.placeDetailFragment) }
        binding.btnFav.setOnClickListener {
            it.pop()
            val wasFav = viewModel.summary.value?.isFavorite == true
            viewModel.toggleFavorite()
            Snackbar.make(binding.detailRoot, if (wasFav) R.string.detail_unsaved else R.string.detail_saved, Snackbar.LENGTH_SHORT)
                .setAnchorView(binding.fabReview).show()
        }
        // Show the title only when the photo area is collapsed
        binding.appBar.addOnOffsetChangedListener(AppBarLayout.OnOffsetChangedListener { bar, offset ->
            val fraction = abs(offset).toFloat() / bar.totalScrollRange.coerceAtLeast(1)
            _binding?.tvToolbarTitle?.alpha = ((fraction - 0.7f) / 0.3f).coerceIn(0f, 1f)
        })
    }

    private fun setupGallery() {
        binding.pager.adapter = photoAdapter
        dotsMediator = TabLayoutMediator(binding.dots, binding.pager) { _, _ -> }.also { it.attach() }
        binding.pager.setPageTransformer { page, position ->
            page.alpha = 1f - abs(position) * 0.4f
            page.scaleX = 1f - abs(position) * 0.06f
            page.scaleY = 1f - abs(position) * 0.06f
        }
    }

    private fun setupReviews() {
        reviewAdapter = ReviewAdapter(viewModel.userId) { review ->
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.detail_delete_review)
                .setMessage(review.review.comment)
                .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteReview(review.review.id) }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        binding.rvReviews.layoutManager = LinearLayoutManager(requireContext())
        binding.rvReviews.adapter = reviewAdapter
        binding.rvReviews.addItemDecoration(
            com.google.android.material.divider.MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL).apply {
                dividerColor = ContextCompat.getColor(requireContext(), R.color.k_outline)
                isLastItemDecorated = false
            }
        )
    }

    private fun setupStaticLabels() {
        val rows = listOf(binding.row1, binding.row2, binding.row3, binding.row4, binding.row5)
        rows.forEachIndexed { i, row -> row.tvStar.text = (i + 1).toString() }
        binding.cdDays.tvUnit.setText(R.string.detail_days)
        binding.cdHours.tvUnit.setText(R.string.detail_hours_short)
        binding.cdMinutes.tvUnit.setText(R.string.detail_minutes)
        binding.cdSeconds.tvUnit.setText(R.string.detail_seconds)
        (binding.cdSeconds.root.layoutParams as ViewGroup.MarginLayoutParams).marginEnd = 0
    }

    private fun bind(s: PlaceSummary) {
        val p = s.place
        val ctx = requireContext()
        binding.tvToolbarTitle.text = p.name
        binding.tvName.text = p.name
        binding.tvCategory.text = getString(s.category.titleRes)
        binding.tvCategory.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, s.category.colorRes))

        val open = Formatters.isOpenNow(p)
        binding.tvOpen.text = getString(if (open) R.string.detail_open else R.string.detail_closed)
        binding.tvOpen.setCompoundDrawablesRelativeWithIntrinsicBounds(if (open) R.drawable.bg_dot_open else R.drawable.bg_dot_closed, 0, 0, 0)

        val distance = LocationProvider.formatDistance(ctx, viewModel.distanceTo(s))
        val area = p.address.split(",").getOrNull(1)?.trim()?.substringBefore("/")?.trim()
        binding.tvSubtitle.text = listOfNotNull(getString(R.string.detail_distance_away, distance), area).joinToString(" · ")

        val rating = s.rating
        if (rating != lastRatingAnimated) {
            animateNumber(binding.tvRatingBig, rating, if (s.reviewCount == 0) "–" else null)
            lastRatingAnimated = rating
        }
        binding.ratingBar.rating = rating.toFloat()
        binding.tvReviewCount.text = resources.getQuantityString(R.plurals.detail_reviews_count, s.reviewCount, s.reviewCount)

        binding.tvHours.text = Formatters.hoursText(ctx, p)
        binding.tvAddress.text = p.address
        binding.tvDescription.text = p.description

        // Owner can edit, admin can edit and delete
        updateManageButtons(s)
        binding.btnEdit.setOnClickListener {
            navigateSafely(R.id.action_detail_to_add, bundleOf("placeId" to p.id))
        }
        collectOwnerName(p.ownerId)

        binding.btnFav.setImageResource(if (s.isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite)

        binding.btnDirections.setOnClickListener { IntentHelper.openDirections(ctx, p) }
        binding.btnShare.setOnClickListener { IntentHelper.sharePlace(ctx, p, s.avgRating) }
        binding.btnShareTop.setOnClickListener { IntentHelper.sharePlace(ctx, p, s.avgRating) }
        binding.btnCall.isEnabled = !p.phone.isNullOrBlank()
        binding.btnCall.alpha = if (binding.btnCall.isEnabled) 1f else 0.4f
        binding.btnCall.setOnClickListener { p.phone?.let { IntentHelper.dial(ctx, it) } }
        binding.btnWeb.isEnabled = !p.website.isNullOrBlank()
        binding.btnWeb.alpha = if (binding.btnWeb.isEnabled) 1f else 0.4f
        binding.btnWeb.setOnClickListener { p.website?.let { IntentHelper.openWebsite(ctx, it) } }
        binding.btnVisited.setOnClickListener {
            it.pop()
            viewModel.setVisited(binding.btnVisited.isChecked)
        }

        binding.eventCard.isVisible = p.eventStart != null
        if (p.eventStart != null) {
            binding.tvEventDate.text = Formatters.eventDate(ctx, p.eventStart)
            binding.btnCalendar.setOnClickListener { IntentHelper.addToCalendar(ctx, p) }
            startCountdown(s)
        }
    }

    private fun updateManageButtons(s: PlaceSummary) {
        val admin = viewModel.isAdmin.value
        binding.btnEdit.isVisible = admin || s.place.ownerId == viewModel.userId
        binding.btnDeletePlace.isVisible = admin
        binding.btnDeletePlace.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_delete_title)
                .setMessage(getString(R.string.detail_delete_place_msg, s.place.name))
                .setPositiveButton(R.string.delete) { _, _ ->
                    viewModel.deletePlace { if (_binding != null) navigateBackFrom(R.id.placeDetailFragment) }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private var ownerJobStarted = false

    private fun collectOwnerName(ownerId: Long) {
        if (ownerJobStarted) return
        ownerJobStarted = true
        collectWhileStarted(app.authRepository.observeUser(ownerId)) { user ->
            binding.tvAddedBy.text = getString(R.string.detail_added_by, user?.displayName ?: getString(R.string.app_name))
        }
    }

    private var countdownStarted = false

    /** Updates the countdown every second */
    private fun startCountdown(s: PlaceSummary) {
        if (countdownStarted) return
        countdownStarted = true
        val boxes = listOf(binding.cdDays, binding.cdHours, binding.cdMinutes, binding.cdSeconds)
        val last = arrayOfNulls<String>(4)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val place = viewModel.summary.value?.place ?: s.place
                    when (Formatters.eventState(place)) {
                        Formatters.EventState.UPCOMING -> {
                            binding.tvEventLabel.setText(R.string.detail_event_starts)
                            binding.countdownRow.isVisible = true
                            binding.btnCalendar.isVisible = true
                            val c = Formatters.countdown(place.eventStart!!)
                            val values = listOf(c.days, c.hours, c.minutes, c.seconds).map { it.toString().padStart(2, '0') }
                            values.forEachIndexed { i, v ->
                                if (last[i] != v) {
                                    // No animation for the first value
                                    if (last[i] == null) boxes[i].switcher.setCurrentText(v) else boxes[i].switcher.setText(v)
                                    last[i] = v
                                }
                            }
                        }
                        Formatters.EventState.LIVE -> {
                            binding.tvEventLabel.setText(R.string.detail_event_live)
                            binding.countdownRow.isVisible = false
                        }
                        else -> {
                            binding.tvEventLabel.setText(R.string.detail_event_ended)
                            binding.countdownRow.isVisible = false
                            binding.btnCalendar.isVisible = false
                        }
                    }
                    delay(1000)
                }
            }
        }
    }

    private fun bindDistribution(percents: List<Int>) {
        val rows: List<IncludeRatingRowBinding> = listOf(binding.row1, binding.row2, binding.row3, binding.row4, binding.row5)
        rows.forEachIndexed { i, row -> row.bar.setProgressCompat(percents[i], true) }
    }

    private fun animateNumber(tv: TextView, target: Double, placeholder: String?) {
        if (placeholder != null) {
            tv.text = placeholder
            return
        }
        android.animation.ValueAnimator.ofFloat(0f, target.toFloat()).apply {
            duration = 900
            startDelay = 250
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { tv.text = Formatters.rating(tv.context, (it.animatedValue as Float).toDouble()) }
            start()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countdownStarted = false
        ownerJobStarted = false
        lastRatingAnimated = -1.0
        // Detach the adapter so the old view can be freed
        dotsMediator?.detach()
        dotsMediator = null
        _binding?.pager?.adapter = null
        _binding = null
    }
}
