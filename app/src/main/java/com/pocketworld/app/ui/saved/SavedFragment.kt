package com.pocketworld.app.ui.saved

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.FragmentNavigatorExtras
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.BaseTransientBottomBar
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import com.google.android.material.transition.MaterialFadeThrough
import com.pocketworld.app.MainActivity
import com.pocketworld.app.R
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.databinding.FragmentSavedBinding
import com.pocketworld.app.databinding.IncludeStatBinding
import com.pocketworld.app.databinding.PagePlaceListBinding
import com.pocketworld.app.ui.common.AppViewModelFactory
import com.pocketworld.app.ui.common.PlaceCardAdapter
import com.pocketworld.app.ui.common.app
import com.pocketworld.app.ui.common.applySystemBarPadding
import com.pocketworld.app.ui.common.collectWhileStarted
import com.pocketworld.app.ui.common.dp
import com.pocketworld.app.ui.common.navigateSafely
import com.pocketworld.app.util.Formatters
import com.pocketworld.app.util.LanguageManager

/** Profile, saved places and the user's own places. */
class SavedFragment : Fragment(R.layout.fragment_saved) {

    private var _binding: FragmentSavedBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SavedViewModel by viewModels { AppViewModelFactory.Factory }

    private lateinit var favoritesAdapter: PlaceCardAdapter
    private lateinit var ownedAdapter: PlaceCardAdapter
    private val pages = arrayOfNulls<PageHolder>(2)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterTransition = MaterialFadeThrough()
        exitTransition = MaterialFadeThrough()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSavedBinding.bind(view)
        binding.appBar.applySystemBarPadding(top = true)

        postponeEnterTransition()
        view.post { startPostponedEnterTransition() }

        setupAdapters()
        setupPager()
        setupHeader()
    }

    private fun openDetail(summary: PlaceSummary, card: View) {
        navigateSafely(
            R.id.action_saved_to_detail,
            bundleOf("placeId" to summary.id),
            FragmentNavigatorExtras(card to card.transitionName)
        )
    }

    private fun setupAdapters() {
        favoritesAdapter = PlaceCardAdapter(
            style = PlaceCardAdapter.Style.COMPACT,
            onClick = ::openDetail,
            onFavorite = { removeFavorite(it) },
            compactAction = PlaceCardAdapter.CompactAction.UNFAVORITE
        )
        ownedAdapter = PlaceCardAdapter(
            style = PlaceCardAdapter.Style.COMPACT,
            onClick = ::openDetail,
            compactAction = PlaceCardAdapter.CompactAction.EDIT,
            onEdit = { navigateSafely(R.id.action_saved_to_add, bundleOf("placeId" to it.id)) }
        )
        app.locationProvider.bestLocation.let {
            favoritesAdapter.userLocation = it
            ownedAdapter.userLocation = it
        }
    }

    private fun setupPager() {
        binding.pager.adapter = object : RecyclerView.Adapter<PageHolder>() {
            override fun getItemCount() = 2
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
                PageHolder(PagePlaceListBinding.inflate(LayoutInflater.from(parent.context), parent, false))

            override fun onBindViewHolder(holder: PageHolder, position: Int) {
                pages[position] = holder
                val b = holder.b
                b.recycler.layoutManager = LinearLayoutManager(requireContext())
                if (position == 0) {
                    // Offline note + the list
                    b.recycler.adapter = ConcatAdapter(OfflineNoteAdapter(), favoritesAdapter)
                    b.ivEmpty.setImageResource(R.drawable.ic_bookmark)
                    b.tvEmpty.setText(R.string.profile_empty_saved)
                    attachSwipe(b.recycler, favorites = true)
                } else {
                    b.recycler.adapter = ownedAdapter
                    b.ivEmpty.setImageResource(R.drawable.ic_add_a_photo)
                    b.tvEmpty.setText(R.string.profile_empty_mine)
                    attachSwipe(b.recycler, favorites = false)
                }
                updateEmptyStates()
            }
        }
        TabLayoutMediator(binding.tabs, binding.pager) { tab, position ->
            tab.setText(if (position == 0) R.string.profile_tab_saved else R.string.profile_tab_mine)
            tab.setIcon(if (position == 0) R.drawable.ic_bookmark_fill else R.drawable.ic_location_on_fill)
        }.attach()

        collectWhileStarted(viewModel.favorites) { list ->
            favoritesAdapter.submitList(list)
            updateEmptyStates()
        }
        collectWhileStarted(viewModel.owned) { list ->
            ownedAdapter.submitList(list)
            updateEmptyStates()
        }
    }

    private fun updateEmptyStates() {
        pages[0]?.b?.empty?.isVisible = viewModel.favorites.value.isEmpty()
        pages[1]?.b?.empty?.isVisible = viewModel.owned.value.isEmpty()
    }

    /** Swipe left to delete, with a red background and trash icon. */
    private fun attachSwipe(recycler: RecyclerView, favorites: Boolean) {
        val ctx = requireContext()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(ctx, R.color.k_error) }
        val icon = ContextCompat.getDrawable(ctx, if (favorites) R.drawable.ic_favorite else R.drawable.ic_delete)!!.mutate().apply {
            setTint(ContextCompat.getColor(ctx, R.color.white))
        }
        val rect = RectF()
        val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false

            // The note can't be swiped
            override fun getSwipeDirs(rv: RecyclerView, vh: RecyclerView.ViewHolder): Int =
                if (vh is PlaceCardAdapter.CompactHolder) super.getSwipeDirs(rv, vh) else 0

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
                val adapter = if (favorites) favoritesAdapter else ownedAdapter
                val position = vh.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val item = adapter.currentList[position]
                if (favorites) removeFavorite(item) else confirmDelete(item, adapter)
            }

            override fun onChildDraw(c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder, dX: Float, dY: Float, state: Int, active: Boolean) {
                val v = vh.itemView
                if (dX < 0) {
                    val margin = 16.dp
                    rect.set(v.right + dX - 24.dp, v.top + 6f.dp, (v.right - margin).toFloat(), v.bottom - 6f.dp)
                    c.drawRoundRect(rect, 18f.dp, 18f.dp, paint)
                    val size = 24.dp
                    val left = v.right - margin - 24.dp - size / 2
                    val top = v.top + (v.height - size) / 2
                    icon.setBounds(left, top, left + size, top + size)
                    icon.alpha = (minOf(1f, -dX / (v.width * 0.3f)) * 255).toInt()
                    icon.draw(c)
                }
                super.onChildDraw(c, rv, vh, dX, dY, state, active)
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(recycler)
    }

    private fun removeFavorite(item: PlaceSummary) {
        viewModel.setFavorite(item.id, false)
        Snackbar.make(binding.coordinator, getString(R.string.profile_removed, item.place.name), Snackbar.LENGTH_LONG)
            .setAction(R.string.profile_undo) { viewModel.setFavorite(item.id, true) }
            .show()
    }

    /** The place is deleted when the Snackbar closes, until then it can be undone */
    private fun confirmDelete(item: PlaceSummary, adapter: PlaceCardAdapter) {
        // Position may have changed, find it again
        fun restoreRow() {
            val position = adapter.currentList.indexOfFirst { it.id == item.id }
            if (position >= 0) adapter.notifyItemChanged(position)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.profile_delete_title)
            .setMessage(item.place.name)
            .setPositiveButton(R.string.delete) { _, _ ->
                viewModel.markForDelete(item.id)
                Snackbar.make(binding.coordinator, getString(R.string.profile_deleted, item.place.name), Snackbar.LENGTH_LONG)
                    .setAction(R.string.profile_undo) { viewModel.undoDelete(item.id) }
                    .addCallback(object : BaseTransientBottomBar.BaseCallback<Snackbar>() {
                        override fun onDismissed(bar: Snackbar?, event: Int) {
                            if (event != DISMISS_EVENT_ACTION) viewModel.commitDelete(item.id)
                        }
                    })
                    .show()
            }
            .setNegativeButton(R.string.cancel) { _, _ -> restoreRow() }
            .setOnCancelListener { restoreRow() }
            .show()
    }

    private fun setupHeader() {
        binding.statSaved.tvLabel.setText(R.string.profile_saved)
        binding.statAdded.tvLabel.setText(R.string.profile_added)
        binding.statReviews.tvLabel.setText(R.string.profile_reviews)

        collectWhileStarted(viewModel.user) { user ->
            user ?: return@collectWhileStarted
            binding.tvAvatar.text = Formatters.initials(user.displayName)
            binding.tvName.text = user.displayName
            val role = if (user.isAdmin) "${getString(R.string.role_admin)} · " else ""
            binding.tvUsername.text = "@${user.username} · $role${getString(R.string.profile_member_since, Formatters.monthYear(requireContext(), user.createdAt))}"
        }
        collectWhileStarted(viewModel.stats) { stats ->
            stats ?: return@collectWhileStarted
            showStat(binding.statSaved, stats.savedCount)
            showStat(binding.statAdded, stats.addedCount)
            showStat(binding.statReviews, stats.reviewCount)
            val level = viewModel.levelFor(stats.visitCount)
            binding.tvLevel.setText(level.titleRes)
            binding.levelProgress.setProgressCompat(level.progress, false)
            val visits = resources.getQuantityString(R.plurals.profile_visits, stats.visitCount, stats.visitCount)
            val next = if (level.remaining > 0) resources.getQuantityString(R.plurals.profile_next_level, level.remaining, level.remaining) else getString(R.string.profile_max_level)
            binding.tvLevelHint.text = "$visits · $next"
        }

        binding.btnTheme.setOnClickListener {
            val options = arrayOf(
                getString(R.string.profile_theme_light),
                getString(R.string.profile_theme_dark),
                getString(R.string.profile_theme_system)
            )
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_theme)
                .setSingleChoiceItems(options, viewModel.currentThemeIndex()) { dialog, which ->
                    dialog.dismiss()
                    viewModel.setTheme(which)
                }
                .show()
        }
        binding.btnLanguage.setOnClickListener {
            val options = arrayOf(
                getString(R.string.language_turkish),
                getString(R.string.language_english),
                getString(R.string.language_system)
            )
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_language)
                .setSingleChoiceItems(options, LanguageManager.currentIndex()) { dialog, which ->
                    // Wait until the dialog is closed, changing the language before that can crash
                    val decor = requireActivity().window.decorView
                    (dialog as android.app.Dialog).setOnDismissListener { decor.post { LanguageManager.apply(which) } }
                    dialog.dismiss()
                }
                .show()
        }
        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_logout)
                .setMessage(R.string.profile_logout_confirm)
                .setPositiveButton(R.string.profile_logout) { _, _ ->
                    (requireActivity() as MainActivity).logout()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun showStat(stat: IncludeStatBinding, value: Int) {
        stat.tvValue.text = value.toString()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pages.fill(null)
        _binding = null
    }

    class PageHolder(val b: PagePlaceListBinding) : RecyclerView.ViewHolder(b.root)

    private class OfflineNoteAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = 1
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(
                LayoutInflater.from(parent.context).inflate(R.layout.item_offline_note, parent, false)
            ) {}
        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
    }
}
