package com.pocketworld.app.ui.explore

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.maps.model.LatLng
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.databinding.ItemSearchSuggestionBinding
import com.pocketworld.app.location.LocationProvider

/** Search suggestions. The matching part of the name is bold. */
class SuggestionAdapter(
    private val onClick: (PlaceSummary) -> Unit
) : ListAdapter<PlaceSummary, SuggestionAdapter.Holder>(DIFF) {

    var query: String = ""

    /** For the distance on the right */
    var userLocation: LatLng = LocationProvider.DEFAULT_LOCATION

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemSearchSuggestionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val s = getItem(position)
        val b = holder.b
        val ctx = b.root.context
        b.ivIcon.setImageResource(s.category.iconRes)
        b.ivIcon.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, s.category.colorRes))
        b.tvName.text = highlight(s.place.name, query)
        // Second part of the address is the neighborhood ("1453. Sk. No:12, Alsancak, Konak/İzmir")
        val area = s.place.address.split(",").getOrNull(1)?.trim()?.substringBefore("/")?.trim()
        b.tvSubtitle.text = listOfNotNull(ctx.getString(s.category.titleRes), area?.takeIf { it.isNotEmpty() })
            .joinToString(" · ")
        b.tvDistance.text = LocationProvider.formatDistance(
            ctx,
            LocationProvider.distanceMeters(userLocation, LatLng(s.place.latitude, s.place.longitude))
        )
        b.root.setOnClickListener { onClick(s) }
    }

    private fun highlight(text: String, query: String): CharSequence {
        val needle = ExploreViewModel.normalize(query)
        if (needle.isEmpty()) return text
        val index = ExploreViewModel.normalize(text).indexOf(needle)
        // Lower-casing can change the length of some letters
        if (index < 0 || index + needle.length > text.length) return text
        return SpannableString(text).apply {
            setSpan(StyleSpan(Typeface.BOLD), index, index + needle.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    class Holder(val b: ItemSearchSuggestionBinding) : RecyclerView.ViewHolder(b.root)

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<PlaceSummary>() {
            override fun areItemsTheSame(o: PlaceSummary, n: PlaceSummary) = o.id == n.id
            override fun areContentsTheSame(o: PlaceSummary, n: PlaceSummary) = o == n
        }
    }
}
