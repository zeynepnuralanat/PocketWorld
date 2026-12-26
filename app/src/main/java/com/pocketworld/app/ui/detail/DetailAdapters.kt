package com.pocketworld.app.ui.detail

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.pocketworld.app.R
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.data.model.ReviewWithAuthor
import com.pocketworld.app.databinding.ItemPhotoPageBinding
import com.pocketworld.app.databinding.ItemReviewBinding
import com.pocketworld.app.ui.common.loadPlaceImage
import com.pocketworld.app.util.ExplorerLevel
import com.pocketworld.app.util.Formatters

/** Photo gallery. Shows the generated poster if the place has no photos. */
class PhotoPagerAdapter : RecyclerView.Adapter<PhotoPagerAdapter.Holder>() {

    private var uris: List<String?> = listOf(null)
    private var category: Category = Category.CAFE
    private var seed: Long = 0

    fun submit(photoUris: List<String>, category: Category, seed: Long) {
        val newList: List<String?> = photoUris.ifEmpty { listOf(null) }
        if (newList == uris && category == this.category && seed == this.seed) return
        uris = newList
        this.category = category
        this.seed = seed
        @Suppress("NotifyDataSetChanged")
        notifyDataSetChanged()
    }

    override fun getItemCount() = uris.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemPhotoPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.b.ivPhoto.loadPlaceImage(uris[position], category, seed + position)
    }

    class Holder(val b: ItemPhotoPageBinding) : RecyclerView.ViewHolder(b.root)
}

/** Reviews. Long press deletes your own review, the admin can delete all of them. */
class ReviewAdapter(
    private val currentUserId: Long,
    private val onDelete: (ReviewWithAuthor) -> Unit
) : ListAdapter<ReviewWithAuthor, ReviewAdapter.Holder>(DIFF) {

    var isAdmin = false

    /** Avatar colors, picked by username */
    private val avatarColors = intArrayOf(
        R.color.cat_cafe, R.color.cat_work, R.color.cat_concert,
        R.color.cat_exhibition, R.color.cat_nature, R.color.cat_history, R.color.petrol_600
    )

    /** Tag color for each explorer level (lowest first) */
    private val levelColors = intArrayOf(R.color.cat_work, R.color.cat_nature, R.color.petrol_600, R.color.cat_food)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val b = holder.b
        val ctx = b.root.context
        b.tvAvatar.text = Formatters.initials(item.authorName)
        val color = avatarColors[item.authorUsername.hashCode().mod(avatarColors.size)]
        b.tvAvatar.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, color))
        val own = item.review.userId == currentUserId
        b.tvAuthor.text = if (own) ctx.getString(R.string.review_you, item.authorName) else item.authorName
        val level = ExplorerLevel.forVisits(item.authorVisitCount)
        b.tvLevel.setText(if (item.authorIsAdmin) R.string.role_admin else level.titleRes)
        b.tvLevel.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(ctx, if (item.authorIsAdmin) R.color.cat_concert else levelColors[level.index])
        )
        b.tvTime.text = Formatters.relativeTime(ctx, item.review.createdAt)
        b.rating.rating = item.review.rating.toFloat()
        // Comment is optional, a review can be just stars
        b.tvComment.text = item.review.comment
        b.tvComment.isVisible = item.review.comment.isNotBlank()
        b.reviewRoot.setOnLongClickListener {
            if (own || isAdmin) { onDelete(item); true } else false
        }
    }

    class Holder(val b: ItemReviewBinding) : RecyclerView.ViewHolder(b.root)

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ReviewWithAuthor>() {
            override fun areItemsTheSame(o: ReviewWithAuthor, n: ReviewWithAuthor) = o.review.id == n.review.id
            override fun areContentsTheSame(o: ReviewWithAuthor, n: ReviewWithAuthor) = o == n
        }
    }
}
