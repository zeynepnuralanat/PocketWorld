package com.pocketworld.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pocketworld.app.data.model.FavoriteEntity
import com.pocketworld.app.data.model.PhotoEntity
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.data.model.ReviewEntity
import com.pocketworld.app.data.model.UserEntity
import com.pocketworld.app.data.model.VisitEntity

@Database(
    entities = [
        UserEntity::class,
        PlaceEntity::class,
        PhotoEntity::class,
        ReviewEntity::class,
        FavoriteEntity::class,
        VisitEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun placeDao(): PlaceDao
    abstract fun photoDao(): PhotoDao
    abstract fun reviewDao(): ReviewDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun visitDao(): VisitDao
    abstract fun statsDao(): StatsDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Added isAdmin to the users table */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN isAdmin INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pocketworld.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
