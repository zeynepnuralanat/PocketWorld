package com.pocketworld.app.ui.common

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.R
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.databinding.ItemPlaceCompactBinding
import com.pocketworld.app.databinding.ItemPlaceLargeBinding
import com.pocketworld.app.location.LocationProvider
import com.pocketworld.app.util.Formatters

/** Place list. LARGE is used in Nearby, COMPACT in Saved and My places. */
class PlaceCardAdapter(
    private val style: Style,
    private val onClick: (PlaceSummary, View) -> Unit,
    private val onFavorite: (PlaceSummary) -> Unit = {},
    private val compactAction: CompactAction = CompactAction.UNFAVORITE,
    private val onEdit: (PlaceSummary) -> Unit = {}
) : ListAdapter<PlaceSummary, RecyclerView.ViewHolder>(DIFF) {

    enum class Style { LARGE, COMPACT }
    enum class CompactAction { UNFAVORITE, EDIT }

    var userLocation: LatLng = LocationProvider.DEFAULT_LOCATION
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount, PAYLOAD_DISTANCE)
        }

    /** First cards slide up one after another when true */
    var entranceAnimation = false
    private val animatedPositions = HashSet<Int>()

    override fun getItemViewType(position: Int) = style.ordinal

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (style == Style.LARGE) LargeHolder(ItemPlaceLargeBinding.inflate(inflater, parent, false))
        else CompactHolder(ItemPlaceCompactBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        // Reset a half-finished animation, otherwise recycled cards overlap
        holder.itemView.resetAnimationState()
        when (holder) {
            is LargeHolder -> holder.bind(item)
            is CompactHolder -> holder.bind(item)
        }
        if (entranceAnimation && position < 6 && animatedPositions.add(position)) {
            holder.itemView.riseIn(delay = position * 70L, distance = 60f.dp)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        // Only the distance changed
        if (payloads.isNotEmpty() && payloads.all { it == PAYLOAD_DISTANCE }) {
            val item = getItem(position)
            when (holder) {
                is LargeHolder -> holder.b.tvDistance.text = distanceText(holder.itemView.context, item)
                is CompactHolder -> holder.bindCategory(item)
            }
        } else super.onBindViewHolder(holder, position, payloads)
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        holder.itemView.resetAnimationState()
        super.onViewRecycled(holder)
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        holder.itemView.resetAnimationState()
        super.onViewDetachedFromWindow(holder)
    }

    fun disableEntranceAnimation() {
        entranceAnimation = false
    }

    private fun distanceText(ctx: Context, p: PlaceSummary): String =
        LocationProvider.formatDistance(
            ctx,
            LocationProvider.distanceMeters(userLocation, LatLng(p.place.latitude, p.place.longitude))
        )

    inner class LargeHolder(val b: ItemPlaceLargeBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(s: PlaceSummary) {
            val ctx = b.root.context
            val p = s.place
            // Must be unique for the shared element transition
            b.card.transitionName = "place_card_${p.id}"
            b.ivCover.loadPlaceImage(s.coverUri, s.category, p.id)
            b.tvCategory.text = ctx.getString(s.category.titleRes)
            b.tvCategory.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, s.category.colorRes))
            b.tvName.text = p.name
            b.tvAddress.text = p.address
            b.tvDistance.text = distanceText(ctx, s)
            b.ratingBar.rating = s.rating.toFloat()
            b.tvRating.text = if (s.reviewCount > 0) "${Formatters.rating(ctx, s.rating)} (${s.reviewCount})"
            else ctx.getString(R.string.no_rating_yet)
            val open = Formatters.isOpenNow(p)
            b.tvOpen.text = ctx.getString(if (open) R.string.detail_open else R.string.detail_closed)
            b.tvOpen.setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (open) R.drawable.bg_dot_open else R.drawable.bg_dot_closed, 0, 0, 0
            )
            val event = Formatters.eventShortText(ctx, p)
            b.tvEventBadge.isVisible = event != null
            b.tvEventBadge.text = event
            b.btnFav.setIconResource(if (s.isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite)
            b.btnFav.setOnClickListener { it.pop(); onFavorite(s) }
            b.card.setOnClickListener { onClick(s, b.card) }
        }
    }

    inner class CompactHolder(val b: ItemPlaceCompactBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(s: PlaceSummary) {
            val p = s.place
            val ctx = b.root.context
            b.card.transitionName = "place_card_${p.id}"
            b.ivCover.loadPlaceImage(s.coverUri, s.category, p.id)
            bindCategory(s)
            b.tvName.text = p.name
            b.tvRating.text = if (s.reviewCount > 0) {
                ctx.resources.getQuantityString(R.plurals.rating_with_reviews, s.reviewCount, Formatters.rating(ctx, s.rating), s.reviewCount)
            } else ctx.getString(R.string.no_rating_yet)
            when (compactAction) {
                CompactAction.UNFAVORITE -> {
                    b.btnAction.setIconResource(R.drawable.ic_favorite_fill)
                    b.btnAction.contentDescription = ctx.getString(R.string.favorite)
                    b.btnAction.setOnClickListener { it.pop(); onFavorite(s) }
                }
                CompactAction.EDIT -> {
                    b.btnAction.setIconResource(R.drawable.ic_edit)
                    b.btnAction.contentDescription = ctx.getString(R.string.edit)
                    b.btnAction.setOnClickListener { onEdit(s) }
                }
            }
            b.card.setOnClickListener { onClick(s, b.card) }
        }

        fun bindCategory(s: PlaceSummary) {
            val ctx = b.root.context
            b.tvCategory.text = "${ctx.getString(s.category.titleRes)} · ${distanceText(ctx, s)}"
            b.tvCategory.setTextColor(ContextCompat.getColor(ctx, s.category.colorRes))
        }
    }

    companion object {
        private const val PAYLOAD_DISTANCE = "distance"

        private val DIFF = object : DiffUtil.ItemCallback<PlaceSummary>() {
            override fun areItemsTheSame(old: PlaceSummary, new: PlaceSummary) = old.id == new.id
            override fun areContentsTheSame(old: PlaceSummary, new: PlaceSummary) = old == new
        }
    }
}
