package com.deenhustle.app.data.track

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.ramadan.FastStatus
import com.deenhustle.app.core.track.PrayerLog
import com.deenhustle.app.core.track.PrayerStatus
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.Instant

/** `prayer_log(date, prayer, status, loggedAt)` (FR-10). One row per (date, prayer); re-logging replaces. */
@Entity(tableName = "prayer_log", primaryKeys = ["date", "prayer"])
data class PrayerLogEntity(
    /** ISO date of the prayer day. */
    val date: String,
    val prayer: String,
    val status: String,
    val loggedAt: Long,
)

/** `fast_log(date, status)` (v2 Prompt 11): one row per day the user logged a fast. */
@Entity(tableName = "fast_log")
data class FastLogEntity(@PrimaryKey val date: String, val status: String, val loggedAt: Long)

/** Fasting days to make up: a single row the user adds to or subtracts from. */
@Entity(tableName = "fast_makeup")
data class FastMakeupEntity(@PrimaryKey val id: Int = 0, val count: Int)

/** Qada (make-up) counter: a single row the user adds to or subtracts from. */
@Entity(tableName = "qada")
data class QadaEntity(@PrimaryKey val id: Int = 0, val count: Int)

@Dao
interface TrackerDao {
    @Upsert suspend fun upsert(row: PrayerLogEntity)

    @Query("DELETE FROM prayer_log WHERE date = :date AND prayer = :prayer")
    suspend fun delete(date: String, prayer: String)

    @Query("SELECT * FROM prayer_log WHERE date BETWEEN :from AND :to ORDER BY date, prayer")
    fun observeRange(from: String, to: String): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_log ORDER BY date, prayer")
    fun observeAll(): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_log ORDER BY date, prayer")
    suspend fun all(): List<PrayerLogEntity>

    @Query("SELECT * FROM prayer_log WHERE date = :date AND prayer = :prayer")
    suspend fun get(date: String, prayer: String): PrayerLogEntity?

    @Query("SELECT count FROM qada WHERE id = 0")
    fun observeQada(): Flow<Int?>

    @Query("SELECT count FROM qada WHERE id = 0")
    suspend fun qada(): Int?

    @Upsert suspend fun setQada(row: QadaEntity)

    @Upsert suspend fun upsertFast(row: FastLogEntity)

    @Query("DELETE FROM fast_log WHERE date = :date")
    suspend fun deleteFast(date: String)

    @Query("SELECT * FROM fast_log WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeFasts(from: String, to: String): Flow<List<FastLogEntity>>

    @Query("SELECT count FROM fast_makeup WHERE id = 0")
    fun observeFastMakeup(): Flow<Int?>

    @Query("SELECT count FROM fast_makeup WHERE id = 0")
    suspend fun fastMakeup(): Int?

    @Upsert suspend fun setFastMakeup(row: FastMakeupEntity)
}

@Database(entities = [PrayerLogEntity::class, QadaEntity::class, FastLogEntity::class, FastMakeupEntity::class], version = 2, exportSchema = true)
abstract class TrackerDatabase : RoomDatabase() {
    abstract fun dao(): TrackerDao

    companion object {
        /** v1 → v2: add the fasting tables. Existing prayer logs are untouched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `fast_log` (`date` TEXT NOT NULL, `status` TEXT NOT NULL, `loggedAt` INTEGER NOT NULL, PRIMARY KEY(`date`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `fast_makeup` (`id` INTEGER NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }
    }
}

/**
 * The prayer tracker (FR-10). Credential-protected storage (the default): personal data, only
 * needed once the phone is unlocked. Never leaves the device except via the user's own CSV export.
 */
@Singleton
class TrackerRepository @Inject constructor(private val dao: TrackerDao, private val clock: Clock) {

    fun logsBetween(from: LocalDate, to: LocalDate): Flow<List<PrayerLog>> =
        dao.observeRange(from.toString(), to.toString()).map { rows -> rows.mapNotNull { it.toModel() } }

    val allLogs: Flow<List<PrayerLog>> = dao.observeAll().map { rows -> rows.mapNotNull { it.toModel() } }

    suspend fun snapshot(): List<PrayerLog> = dao.all().mapNotNull { it.toModel() }

    suspend fun log(date: LocalDate, prayer: Prayer, status: PrayerStatus) {
        require(prayer.isFard) { "Only fard prayers are tracked" }
        dao.upsert(PrayerLogEntity(date.toString(), prayer.name, status.name, clock.now().toEpochMilliseconds()))
    }

    /** From the notification "I've prayed": never overwrites a status the user already chose. */
    suspend fun logIfAbsent(date: LocalDate, prayer: Prayer, status: PrayerStatus): Boolean {
        if (dao.get(date.toString(), prayer.name) != null) return false
        log(date, prayer, status)
        return true
    }

    suspend fun clear(date: LocalDate, prayer: Prayer) = dao.delete(date.toString(), prayer.name)

    val qada: Flow<Int> = dao.observeQada().map { it ?: 0 }

    /** Never below zero. */
    suspend fun adjustQada(delta: Int) {
        dao.setQada(QadaEntity(count = ((dao.qada() ?: 0) + delta).coerceAtLeast(0)))
    }

    suspend fun qadaNow(): Int = dao.qada() ?: 0

    // --- Fasting (v2 Prompt 11) ---

    fun fastsBetween(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, FastStatus>> =
        dao.observeFasts(from.toString(), to.toString()).map { rows ->
            rows.mapNotNull { r -> runCatching { LocalDate.parse(r.date) to FastStatus.valueOf(r.status) }.getOrNull() }.toMap()
        }

    suspend fun logFast(date: LocalDate, status: FastStatus?) {
        if (status == null) dao.deleteFast(date.toString())
        else dao.upsertFast(FastLogEntity(date.toString(), status.name, clock.now().toEpochMilliseconds()))
    }

    val fastMakeup: Flow<Int> = dao.observeFastMakeup().map { it ?: 0 }

    /** Never below zero. */
    suspend fun adjustFastMakeup(delta: Int) {
        dao.setFastMakeup(FastMakeupEntity(count = ((dao.fastMakeup() ?: 0) + delta).coerceAtLeast(0)))
    }

    private fun PrayerLogEntity.toModel(): PrayerLog? = try {
        PrayerLog(LocalDate.parse(date), Prayer.valueOf(prayer), PrayerStatus.valueOf(status), Instant.fromEpochMilliseconds(loggedAt))
    } catch (_: IllegalArgumentException) {
        null // ignore rows from a future/unknown version rather than crash
    }
}

@Module
@InstallIn(SingletonComponent::class)
object TrackerModule {
    @Provides
    @Singleton
    fun provideTrackerDatabase(@ApplicationContext context: Context): TrackerDatabase =
        Room.databaseBuilder(context, TrackerDatabase::class.java, "tracker.db")
            .addMigrations(TrackerDatabase.MIGRATION_1_2) // never destructive: this is the user's own record
            .build()

    @Provides
    fun provideTrackerDao(db: TrackerDatabase): TrackerDao = db.dao()
}
