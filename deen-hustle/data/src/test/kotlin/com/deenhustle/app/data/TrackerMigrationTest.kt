package com.deenhustle.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.ramadan.FastStatus
import com.deenhustle.app.data.track.TrackerDatabase
import com.deenhustle.app.data.track.TrackerRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The v1 → v2 migration keeps the user's prayer log (they come from closed testing). The v1 database
 * is built from Room's own exported schema (schemas/…/1.json), so it is exactly what v1 created.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrackerMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun createV1(name: String) {
        val schema = Json.parseToJsonElement(File("schemas/com.deenhustle.app.data.track.TrackerDatabase/1.json").readText()).jsonObject["database"]!!.jsonObject
        val path = context.getDatabasePath(name).apply { parentFile?.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val table = e.jsonObject["tableName"]!!.jsonPrimitive.content
                db.execSQL(e.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO prayer_log (date, prayer, status, loggedAt) VALUES ('2026-11-29', 'ASR', 'MOSQUE', 1)")
            db.execSQL("INSERT INTO qada (id, count) VALUES (0, 4)")
            db.version = 1
        }
    }

    @Test
    fun v1PrayerLogsSurviveTheMigrationToV2() {
        createV1("migrate.db")
        val db = Room.databaseBuilder(context, TrackerDatabase::class.java, "migrate.db")
            .addMigrations(TrackerDatabase.MIGRATION_1_2).allowMainThreadQueries().build()
        val repo = TrackerRepository(db.dao(), object : Clock { override fun now() = Instant.parse("2026-11-29T10:00:00Z") })
        runBlocking {
            // Room validates the migrated schema against the v2 entities on open; then the old data must be intact.
            assertEquals("MOSQUE", repo.snapshot().single().status.name)
            assertEquals(4, repo.qadaNow())
            // The new tables work.
            val d = LocalDate(2026, 3, 1)
            repo.logFast(d, FastStatus.FASTED)
            repo.adjustFastMakeup(+2)
            repo.adjustFastMakeup(-5)
            assertEquals(mapOf(d to FastStatus.FASTED), repo.fastsBetween(d, d).first())
            assertEquals(0, repo.fastMakeup.first())
            repo.logFast(d, null)
            assertEquals(emptyMap<LocalDate, FastStatus>(), repo.fastsBetween(d, d).first())
        }
        db.close()
    }
}
