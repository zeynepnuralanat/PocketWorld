package com.pocketworld.app.data.model

import androidx.room.Embedded

/* Query results, not tables */

/** Place with rating, review count, favorite state and cover photo. */
data class PlaceSummary(
    @Embedded val place: PlaceEntity,
    val avgRating: Double?,
    val reviewCount: Int,
    val isFavorite: Boolean,
    val coverUri: String?
) {
    val id: Long get() = place.id
    val category: Category get() = place.categoryEnum
    val rating: Double get() = avgRating ?: 0.0
}

data class ReviewWithAuthor(
    @Embedded val review: ReviewEntity,
    val authorName: String,
    val authorUsername: String,
    /** For the explorer level */
    val authorVisitCount: Int = 0,
    val authorIsAdmin: Boolean = false
)

/** Counters on the profile screen */
data class UserStats(
    val savedCount: Int,
    val addedCount: Int,
    val reviewCount: Int,
    val visitCount: Int
)
