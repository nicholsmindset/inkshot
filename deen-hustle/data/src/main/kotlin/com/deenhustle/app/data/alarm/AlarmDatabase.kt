package com.deenhustle.app.data.alarm

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** What happened to an alarm. */
enum class AlarmEvent { SCHEDULED, FIRED, SKIPPED_STALE, CANCELLED, VERIFIED, ERROR }

/** `alarm_log`: every scheduled and fired alarm (FR-04), read by Alarm Health (FR-07). */
@Entity(tableName = "alarm_log", indices = [Index("loggedAtMillis"), Index("event")])
data class AlarmLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val event: AlarmEvent,
    /** AlarmKind name, or "TEST" / "SCHEDULER" for non-prayer rows. */
    val kind: String,
    /** Prayer name, or null for scheduler-level rows. */
    val prayer: String?,
    /** ISO date of the prayer day, or null. */
    val date: String?,
    val triggerAtMillis: Long?,
    val loggedAtMillis: Long,
    val detail: String? = null,
)

/** `scheduled_alarm`: the current plan, replaced on every reschedule. Lets us cancel stale alarms. */
@Entity(tableName = "scheduled_alarm")
data class ScheduledAlarmEntity(
    @PrimaryKey val requestCode: Int,
    val kind: String,
    val prayer: String,
    val date: String,
    @ColumnInfo(name = "triggerAtMillis") val triggerAtMillis: Long,
    val prayerTimeMillis: Long,
    /** False when exact alarms were not permitted and an inexact fallback was used. */
    val exact: Boolean,
)

@Dao
interface AlarmLogDao {
    @Insert
    suspend fun insert(entries: List<AlarmLogEntry>)

    @Query("SELECT * FROM alarm_log WHERE event = 'FIRED' ORDER BY loggedAtMillis DESC LIMIT 1")
    fun lastFired(): Flow<AlarmLogEntry?>

    /** The last adhan that actually sounded (real or test), for Alarm Health. */
    @Query("SELECT * FROM alarm_log WHERE event = 'FIRED' AND kind IN ('ADHAN', 'TEST') ORDER BY loggedAtMillis DESC, id DESC LIMIT 1")
    suspend fun lastFiredAdhan(): AlarmLogEntry?

    @Query("SELECT * FROM alarm_log ORDER BY loggedAtMillis DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<AlarmLogEntry>

    @Query("DELETE FROM alarm_log WHERE loggedAtMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}

@Dao
interface ScheduledAlarmDao {
    @Query("SELECT * FROM scheduled_alarm ORDER BY triggerAtMillis")
    suspend fun all(): List<ScheduledAlarmEntity>

    @Query("SELECT * FROM scheduled_alarm ORDER BY triggerAtMillis")
    fun observe(): Flow<List<ScheduledAlarmEntity>>

    @Insert
    suspend fun insertAll(rows: List<ScheduledAlarmEntity>)

    @Query("DELETE FROM scheduled_alarm")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(rows: List<ScheduledAlarmEntity>) {
        clear()
        insertAll(rows)
    }
}

@Database(entities = [AlarmLogEntry::class, ScheduledAlarmEntity::class], version = 1, exportSchema = true)
abstract class AlarmDatabase : RoomDatabase() {
    abstract fun alarmLogDao(): AlarmLogDao
    abstract fun scheduledAlarmDao(): ScheduledAlarmDao

    companion object {
        const val NAME = "alarms.db"
    }
}
