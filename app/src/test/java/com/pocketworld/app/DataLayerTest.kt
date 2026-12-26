package com.pocketworld.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pocketworld.app.data.PasswordHasher
import com.pocketworld.app.data.SeedData
import com.pocketworld.app.data.db.AppDatabase
import com.pocketworld.app.data.model.FavoriteEntity
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.data.model.UserEntity
import com.pocketworld.app.ui.explore.ExploreViewModel
import com.pocketworld.app.util.Formatters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataLayerTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun seedCreatesUsersPlacesAndReviews() = runBlocking<Unit> {
        SeedData.seedIfNeeded(db)
        assertEquals(7, db.userDao().count())
        assertEquals("Hedera Aşkar", db.userDao().findByUsername("hedera")!!.displayName)
        assertEquals(1, db.userDao().adminCount())
        val demo = db.userDao().findByUsername(SeedData.DEMO_USERNAME)!!
        val all = db.placeDao().observeAll(demo.id).first()
        assertEquals(44, all.size)
        assertEquals("Every place name is unique", 44, all.map { it.place.name }.toSet().size)
        assertTrue(all.all { it.reviewCount in 2..4 })
        listOf("hedera", "zeynepnur", "mert", "yigit", "gorkem", "kerem", "zeynepunver").forEach { name ->
            val stats = db.statsDao().observe(db.userDao().findByUsername(name)!!.id).first()
            println("$name $stats")
            assertTrue("$name: $stats", stats.addedCount >= 3 && stats.savedCount >= 3 && stats.reviewCount >= 5 && stats.visitCount > 0)
        }
        // Reviews can't be older than the place or in the future
        val now = System.currentTimeMillis()
        all.forEach { p ->
            db.reviewDao().observeForPlace(p.id).first().forEach { assertTrue(it.review.createdAt in p.place.createdAt..now) }
        }
        // Second call should not add anything
        SeedData.seedIfNeeded(db)
        assertEquals(7, db.userDao().count())
        assertEquals(44, db.placeDao().observeAll(demo.id).first().size)
    }

    /** Update from an older version: sample users change, the user's own data stays */
    @Test
    fun updateReplacesOldSampleUsersAndKeepsOwnData() = runBlocking<Unit> {
        fun user(name: String, display: String) = UserEntity(username = name, displayName = display, passwordHash = "h", salt = "s")
        val deniz = db.userDao().insert(user("deniz", "Deniz Aksoy"))
        val oldMert = db.userDao().insert(user("mert", "Mert Demir"))
        val me = db.userDao().insert(user("yigit", "Kendi Hesabım")) // already has a sample username
        fun place(name: String, owner: Long) = PlaceEntity(name = name, category = "CAFE", description = "", latitude = 38.0, longitude = 27.0, address = "", ownerId = owner)
        val clock = db.placeDao().insert(place("Konak Saat Kulesi", oldMert))
        val own = db.placeDao().insert(place("Benim Kafem", deniz))
        db.favoriteDao().insert(FavoriteEntity(me, clock))

        SeedData.seedIfNeeded(db)

        assertEquals(null, db.userDao().findByUsername("deniz"))
        assertEquals("Mert Akyıldız", db.userDao().findByUsername("mert")!!.displayName)
        assertEquals("Kendi Hesabım", db.userDao().findByUsername("yigit")!!.displayName)
        val demo = db.userDao().findByUsername(SeedData.DEMO_USERNAME)!!
        assertEquals(demo.id, db.placeDao().get(own)!!.ownerId)
        assertEquals(45, db.placeDao().observeAll(me).first().size)
        assertTrue(db.placeDao().observeFavorites(me).first().any { it.id == clock })
    }

    @Test
    fun migrationFromVersion1() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, "migration.db")
            .addMigrations(AppDatabase.MIGRATION_1_2).allowMainThreadQueries().build()
        open().apply {
            userDao().insert(UserEntity(username = "x", displayName = "X", passwordHash = "h", salt = "s"))
            close()
        }
        android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath("migration.db").path, null, 0).use {
            // users table of version 1
            it.execSQL("CREATE TABLE v1 (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `username` TEXT NOT NULL, `displayName` TEXT NOT NULL, `passwordHash` TEXT NOT NULL, `salt` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            it.execSQL("INSERT INTO v1 SELECT id, username, displayName, passwordHash, salt, createdAt FROM users")
            it.execSQL("DROP TABLE users")
            it.execSQL("ALTER TABLE v1 RENAME TO users")
            it.execSQL("CREATE UNIQUE INDEX `index_users_username` ON users (`username`)")
            it.version = 1
        }
        open().apply {
            assertEquals(false, userDao().findByUsername("x")!!.isAdmin)
            close()
        }
    }

    @Test
    fun pastSampleEventsAreRenewed() = runBlocking<Unit> {
        SeedData.seedIfNeeded(db)
        val owner = db.userDao().findByUsername("yigit")!!
        val event = db.placeDao().getOwned(owner.id).first { it.name == "Ege Caz Gecesi" }
        db.placeDao().update(event.copy(eventStart = 1000, eventEnd = 2000))
        SeedData.seedIfNeeded(db)
        assertTrue(db.placeDao().get(event.id)!!.eventStart!! > System.currentTimeMillis())
    }

    @Test
    fun eventTexts() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        fun at(day: Int, hour: Int) = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, day, hour, 0, 0) }
        fun event(start: Calendar, hours: Int) = PlaceEntity(name = "x", category = "CONCERT", description = "", latitude = 0.0, longitude = 0.0,
            address = "", openMinute = 9 * 60, closeMinute = 22 * 60, ownerId = 1, eventStart = start.timeInMillis, eventEnd = start.timeInMillis + hours * 3_600_000L)
        val concert = event(at(24, 21), 3)
        // 35 hours before is still "tomorrow"
        assertEquals(context.getString(R.string.event_tomorrow, "21:00"), Formatters.eventShortText(context, concert, at(23, 10).timeInMillis))
        assertEquals(context.resources.getQuantityString(R.plurals.event_in_days, 2, 2), Formatters.eventShortText(context, concert, at(22, 10).timeInMillis))
        // An event is open only while it is on
        assertFalse(Formatters.isOpenNow(concert, at(23, 21)))
        assertTrue(Formatters.isOpenNow(concert, at(24, 23)))
        val exhibition = event(at(20, 10), 24 * 14)
        assertTrue(Formatters.isOpenNow(exhibition, at(24, 12)))
        assertFalse(Formatters.isOpenNow(exhibition, at(24, 23)))
    }

    @Test
    fun searchIgnoresTurkishAccents() {
        assertEquals(ExploreViewModel.normalize("İZMİR"), ExploreViewModel.normalize("Izmir"))
        assertEquals("yuruyus", ExploreViewModel.normalize("Yürüyüş"))
    }

    @Test
    fun passwordHashVerifies() {
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash("123456", salt)
        assertTrue(PasswordHasher.verify("123456", salt, hash))
        assertFalse(PasswordHasher.verify("1234567", salt, hash))
    }

    @Test
    fun openHoursAcrossMidnight() {
        val p = PlaceEntity(name = "x", category = "FOOD", description = "", latitude = 0.0, longitude = 0.0,
            address = "", openMinute = 12 * 60, closeMinute = 26 * 60, ownerId = 1)
        fun at(h: Int) = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, 0) }
        assertTrue(Formatters.isOpenNow(p, at(13)))
        assertTrue(Formatters.isOpenNow(p, at(1)))
        assertFalse(Formatters.isOpenNow(p, at(3)))
        assertFalse(Formatters.isOpenNow(p, at(10)))
        assertEquals("12:00 – 02:00", Formatters.hoursText(p))
    }
}
