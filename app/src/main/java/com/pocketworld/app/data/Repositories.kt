package com.pocketworld.app.data

import android.content.Context
import android.net.Uri
import android.database.sqlite.SQLiteConstraintException
import com.pocketworld.app.data.db.AppDatabase
import com.pocketworld.app.data.model.FavoriteEntity
import com.pocketworld.app.data.model.PhotoEntity
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.data.model.PlaceSummary
import com.pocketworld.app.data.model.ReviewEntity
import com.pocketworld.app.data.model.UserEntity
import com.pocketworld.app.data.model.VisitEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed class AuthResult {
    data class Success(val user: UserEntity) : AuthResult()
    data class Error(val reason: Reason) : AuthResult()

    enum class Reason { USER_NOT_FOUND, WRONG_PASSWORD, USERNAME_TAKEN }
}

class AuthRepository(
    private val db: AppDatabase,
    private val session: SessionManager,
    /** Only matters on the first launch */
    private val awaitReady: suspend () -> Unit = {}
) {
    suspend fun login(username: String, password: String): AuthResult {
        awaitReady()
        val user = db.userDao().findByUsername(username.trim().lowercase())
            ?: return AuthResult.Error(AuthResult.Reason.USER_NOT_FOUND)
        if (!PasswordHasher.verify(password, user.salt, user.passwordHash)) {
            return AuthResult.Error(AuthResult.Reason.WRONG_PASSWORD)
        }
        session.userId = user.id
        return AuthResult.Success(user)
    }

    suspend fun register(displayName: String, username: String, password: String): AuthResult {
        awaitReady()
        val cleanUsername = username.trim().lowercase()
        if (db.userDao().findByUsername(cleanUsername) != null) {
            return AuthResult.Error(AuthResult.Reason.USERNAME_TAKEN)
        }
        val salt = PasswordHasher.newSalt()
        val user = UserEntity(
            username = cleanUsername,
            displayName = displayName.trim(),
            passwordHash = PasswordHasher.hash(password, salt),
            salt = salt
        )
        return try {
            val id = db.userDao().insert(user)
            session.userId = id
            AuthResult.Success(user.copy(id = id))
        } catch (e: SQLiteConstraintException) {
            // Username was taken in the meantime
            AuthResult.Error(AuthResult.Reason.USERNAME_TAKEN)
        }
    }

    fun observeUser(id: Long) = db.userDao().observe(id)

    /** True if the logged-in user is no longer in the database */
    suspend fun isSessionStale(): Boolean {
        awaitReady()
        return session.isLoggedIn && !db.userDao().exists(session.userId)
    }

    fun logout() = session.logout()
}

class PlaceRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    fun observeAll(userId: Long): Flow<List<PlaceSummary>> = db.placeDao().observeAll(userId)
    fun observePlace(placeId: Long, userId: Long) = db.placeDao().observeOne(placeId, userId)
    fun observeFavorites(userId: Long) = db.placeDao().observeFavorites(userId)
    fun observeOwned(userId: Long) = db.placeDao().observeOwned(userId)
    fun observePhotos(placeId: Long) = db.photoDao().observeForPlace(placeId)
    fun observeReviews(placeId: Long) = db.reviewDao().observeForPlace(placeId)
    fun observeVisited(userId: Long, placeId: Long) = db.visitDao().observeVisited(userId, placeId)
    fun observeStats(userId: Long) = db.statsDao().observe(userId)

    suspend fun getPlace(id: Long) = db.placeDao().get(id)
    suspend fun getPhotos(placeId: Long) = db.photoDao().getForPlace(placeId)

    suspend fun setFavorite(userId: Long, placeId: Long, favorite: Boolean) {
        if (favorite) db.favoriteDao().insert(FavoriteEntity(userId, placeId))
        else db.favoriteDao().delete(userId, placeId)
    }

    suspend fun setVisited(userId: Long, placeId: Long, visited: Boolean) {
        if (visited) db.visitDao().insert(VisitEntity(userId, placeId))
        else db.visitDao().delete(userId, placeId)
    }

    suspend fun addReview(userId: Long, placeId: Long, rating: Int, comment: String) {
        db.reviewDao().insert(
            ReviewEntity(placeId = placeId, userId = userId, rating = rating, comment = comment.trim())
        )
    }

    suspend fun deleteReview(reviewId: Long) = db.reviewDao().delete(reviewId)

    /**
     * Adds or updates a place and returns its id.
     * Photos are copied to the app folder, so they stay even if deleted from the gallery.
     */
    suspend fun savePlace(
        place: PlaceEntity,
        newPhotoUris: List<Uri>,
        removedPhotos: List<PhotoEntity> = emptyList()
    ): Long = withContext(NonCancellable) { // don't stop halfway if the screen is closed
        val placeId = if (place.id == 0L) {
            db.placeDao().insert(place)
        } else {
            db.placeDao().update(place)
            place.id
        }
        newPhotoUris.forEach { uri ->
            copyToAppStorage(uri)?.let { localUri ->
                db.photoDao().insert(PhotoEntity(placeId = placeId, uri = localUri))
            }
        }
        removedPhotos.forEach { deletePhoto(it) }
        placeId
    }

    suspend fun deletePhoto(photo: PhotoEntity) {
        db.photoDao().delete(photo.id)
        deleteFile(photo.uri)
    }

    /** Photos, reviews and favorites are deleted with CASCADE */
    suspend fun deletePlace(placeId: Long) {
        val photos = db.photoDao().getForPlace(placeId)
        db.placeDao().delete(placeId)
        photos.forEach { deleteFile(it.uri) }
    }

    private suspend fun deleteFile(uri: String) = withContext(Dispatchers.IO) {
        runCatching { Uri.parse(uri).path?.let { File(it).delete() } }
    }

    private suspend fun copyToAppStorage(source: Uri): String? = withContext(Dispatchers.IO) {
        // Camera photos are already in our folder
        if (source.scheme == "file") return@withContext source.toString()
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val target = File(dir, "${UUID.randomUUID()}.jpg")
        runCatching {
            context.contentResolver.openInputStream(source)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            Uri.fromFile(target).toString()
        }.onFailure { target.delete() }.getOrNull()
    }
}
