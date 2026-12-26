package com.pocketworld.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.pocketworld.app.data.model.FavoriteEntity
import com.pocketworld.app.data.model.PhotoEntity
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.data.model.ReviewEntity
import com.pocketworld.app.data.model.ReviewWithAuthor
import com.pocketworld.app.data.model.UserEntity
import com.pocketworld.app.data.model.VisitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun findByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id")
    fun observe(id: Long): Flow<UserEntity?>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM users WHERE isAdmin = 1")
    suspend fun adminCount(): Int

    @Query("UPDATE users SET isAdmin = 1 WHERE id = :id")
    suspend fun makeAdmin(id: Long)

    @Query("UPDATE users SET username = :username WHERE id = :id")
    suspend fun rename(id: Long, username: String)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM users WHERE id = :id)")
    suspend fun exists(id: Long): Boolean
}

/** Common part of the place queries (rating, review count, favorite, first photo). */
private const val SUMMARY_SELECT = """
    SELECT p.*,
        (SELECT AVG(r.rating) FROM reviews r WHERE r.placeId = p.id) AS avgRating,
        (SELECT COUNT(*) FROM reviews r WHERE r.placeId = p.id) AS reviewCount,
        EXISTS(SELECT 1 FROM favorites f WHERE f.placeId = p.id AND f.userId = :userId) AS isFavorite,
        (SELECT ph.uri FROM photos ph WHERE ph.placeId = p.id ORDER BY ph.id LIMIT 1) AS coverUri
    FROM places p
"""

@Dao
interface PlaceDao {
    @Insert
    suspend fun insert(place: PlaceEntity): Long

    @Update
    suspend fun update(place: PlaceEntity)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM places WHERE id = :id")
    suspend fun get(id: Long): PlaceEntity?

    @Query("SELECT * FROM places WHERE ownerId = :ownerId")
    suspend fun getOwned(ownerId: Long): List<PlaceEntity>

    @Query("UPDATE places SET ownerId = :newOwnerId WHERE ownerId = :oldOwnerId")
    suspend fun changeOwner(oldOwnerId: Long, newOwnerId: Long)

    @Query("$SUMMARY_SELECT ORDER BY p.name COLLATE NOCASE")
    fun observeAll(userId: Long): Flow<List<PlaceSummary>>

    @Query("$SUMMARY_SELECT WHERE p.id = :placeId")
    fun observeOne(placeId: Long, userId: Long): Flow<PlaceSummary?>

    @Query("$SUMMARY_SELECT WHERE p.id IN (SELECT placeId FROM favorites WHERE userId = :userId) ORDER BY p.name COLLATE NOCASE")
    fun observeFavorites(userId: Long): Flow<List<PlaceSummary>>

    @Query("$SUMMARY_SELECT WHERE p.ownerId = :userId ORDER BY p.createdAt DESC")
    fun observeOwned(userId: Long): Flow<List<PlaceSummary>>
}

@Dao
interface PhotoDao {
    @Insert
    suspend fun insert(photo: PhotoEntity): Long

    @Query("SELECT * FROM photos WHERE placeId = :placeId ORDER BY id")
    fun observeForPlace(placeId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE placeId = :placeId ORDER BY id")
    suspend fun getForPlace(placeId: Long): List<PhotoEntity>

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ReviewDao {
    @Insert
    suspend fun insert(review: ReviewEntity): Long

    @Insert
    suspend fun insertAll(reviews: List<ReviewEntity>)

    @Query(
        """
        SELECT r.*, u.displayName AS authorName, u.username AS authorUsername,
            (SELECT COUNT(*) FROM visits v WHERE v.userId = r.userId) AS authorVisitCount,
            u.isAdmin AS authorIsAdmin
        FROM reviews r INNER JOIN users u ON u.id = r.userId
        WHERE r.placeId = :placeId
        ORDER BY r.createdAt DESC
        """
    )
    fun observeForPlace(placeId: Long): Flow<List<ReviewWithAuthor>>

    @Query("DELETE FROM reviews WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favorite: FavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE userId = :userId AND placeId = :placeId")
    suspend fun delete(userId: Long, placeId: Long)
}

@Dao
interface VisitDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(visit: VisitEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(visits: List<VisitEntity>)

    @Query("DELETE FROM visits WHERE userId = :userId AND placeId = :placeId")
    suspend fun delete(userId: Long, placeId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM visits WHERE userId = :userId AND placeId = :placeId)")
    fun observeVisited(userId: Long, placeId: Long): Flow<Boolean>
}

@Dao
interface StatsDao {
    @Query(
        """
        SELECT
          (SELECT COUNT(*) FROM favorites WHERE userId = :userId) AS savedCount,
          (SELECT COUNT(*) FROM places WHERE ownerId = :userId) AS addedCount,
          (SELECT COUNT(*) FROM reviews WHERE userId = :userId) AS reviewCount,
          (SELECT COUNT(*) FROM visits WHERE userId = :userId) AS visitCount
        """
    )
    fun observe(userId: Long): Flow<com.pocketworld.app.data.model.UserStats>
}
