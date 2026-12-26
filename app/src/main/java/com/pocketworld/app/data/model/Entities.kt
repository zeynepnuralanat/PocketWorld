package com.pocketworld.app.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["username"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val displayName: String,
    val passwordHash: String,
    val salt: String,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val isAdmin: Boolean = false
)

/**
 * [openMinute] and [closeMinute] are minutes of the day (08:30 = 510).
 * closing can be after midnight, 02:00 = 1560. [eventStart] and [eventEnd] are null for normal places.
 */
@Entity(
    tableName = "places",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["id"],
        childColumns = ["ownerId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("ownerId"), Index("category")]
)
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val phone: String? = null,
    val website: String? = null,
    val openMinute: Int = 9 * 60,
    val closeMinute: Int = 22 * 60,
    val eventStart: Long? = null,
    val eventEnd: Long? = null,
    val ownerId: Long,
    val createdAt: Long = System.currentTimeMillis()
) {
    val categoryEnum: Category get() = Category.from(category)
}

/** [uri] is the copy in the app folder */
@Entity(
    tableName = "photos",
    foreignKeys = [ForeignKey(
        entity = PlaceEntity::class,
        parentColumns = ["id"],
        childColumns = ["placeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("placeId")]
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val placeId: Long,
    val uri: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reviews",
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("placeId"), Index("userId")]
)
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val placeId: Long,
    val userId: Long,
    val rating: Int,
    val comment: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favorites",
    primaryKeys = ["userId", "placeId"],
    foreignKeys = [
        ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = PlaceEntity::class, parentColumns = ["id"], childColumns = ["placeId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("placeId")]
)
data class FavoriteEntity(
    val userId: Long,
    val placeId: Long,
    val savedAt: Long = System.currentTimeMillis()
)

/** Places marked as visited */
@Entity(
    tableName = "visits",
    primaryKeys = ["userId", "placeId"],
    foreignKeys = [
        ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["userId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = PlaceEntity::class, parentColumns = ["id"], childColumns = ["placeId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("placeId")]
)
data class VisitEntity(
    val userId: Long,
    val placeId: Long,
    val visitedAt: Long = System.currentTimeMillis()
)
