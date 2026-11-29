package com.deenhustle.app.alarms

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerTimesCalculator
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.core.alarm.AlarmRequestCodes
import com.deenhustle.app.core.alarm.PrayerAlarm
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import com.deenhustle.app.data.RamadanRepository
import com.deenhustle.app.data.alarm.AlarmDatabase
import com.deenhustle.app.data.alarm.AlarmEvent
import com.deenhustle.app.data.alarm.AlarmSettingsStore
import com.deenhustle.app.data.muis.AndroidMuisAssetSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AdhanSchedulerTest {

    @get:Rule val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val shadow get() = shadowOf(alarmManager)

    private lateinit var db: AlarmDatabase
    private lateinit var settings: AlarmSettingsStore
    private lateinit var scheduler: AdhanScheduler
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var now: Instant = sg(2026, 11, 29, 0, 0)
    private val clock = object : Clock { override fun now() = this@AdhanSchedulerTest.now }

    private fun sg(y: Int, mo: Int, d: Int, h: Int, mi: Int) = LocalDateTime(y, mo, d, h, mi).toInstant(SingaporeTimeZone)

    @Before
    fun setUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        db = Room.inMemoryDatabaseBuilder(context, AlarmDatabase::class.java).allowMainThreadQueries().build()
        // One device-protected store holds both alarm settings and location, as in production.
        val directBoot = PreferenceDataStoreFactory.create(scope = storeScope) { tmp.newFile("alarm_settings.preferences_pb").also { it.delete() } }
        settings = AlarmSettingsStore(directBoot)
        scheduler = AdhanScheduler(
            context,
            PrayerTimesRepository(AndroidMuisAssetSource(context), PrayerTimesCalculator()),
            settings,
            LocationSettings(directBoot),
            db.scheduledAlarmDao(),
            db.alarmLogDao(),
            clock,
            RamadanRepository(context),
        )
    }

    @After
    fun tearDown() {
        db.close()
        storeScope.cancel()
    }

    @Test
    fun schedulesSevenDaysOfAdhansWithSetAlarmClock() = runBlocking {
        val result = scheduler.reschedule("test")
        assertEquals(35, result.scheduled)
        assertEquals(35, shadow.scheduledAlarms.size)
        assertTrue(shadow.scheduledAlarms.all { it.alarmClockInfo != null }) // setAlarmClock, not plain alarms
        assertEquals(sg(2026, 11, 29, 5, 30).toEpochMilliseconds(), alarmManager.nextAlarmClock.triggerTime) // MUIS Subuh
        assertEquals(35, db.scheduledAlarmDao().all().size)
        assertTrue(db.scheduledAlarmDao().all().all { it.exact })
    }

    @Test
    fun rescheduleIsIdempotent() = runBlocking {
        scheduler.reschedule("first")
        val firstCodes = db.scheduledAlarmDao().all().map { it.requestCode }
        repeat(3) { scheduler.reschedule("again") }
        assertEquals(35, shadow.scheduledAlarms.size)
        assertEquals(firstCodes, db.scheduledAlarmDao().all().map { it.requestCode })
    }

    @Test
    fun disablingAPrayerCancelsItsAlarms() = runBlocking {
        scheduler.reschedule("first")
        val dhuhrCodes = db.scheduledAlarmDao().all().filter { it.prayer == Prayer.DHUHR.name }.map { it.requestCode }
        assertEquals(7, dhuhrCodes.size)

        settings.update { it.with(Prayer.DHUHR, PrayerAlarm(enabled = false)) }
        val result = scheduler.reschedule("settings-changed")

        assertEquals(7, result.cancelled)
        assertEquals(28, shadow.scheduledAlarms.size)
        dhuhrCodes.forEach { assertNull(AlarmIntents.existingFirePendingIntent(context, it)) }
        assertEquals(7, db.alarmLogDao().recent(500).count { it.event == AlarmEvent.CANCELLED })
    }

    @Test
    fun remindersAndIqamahAreExactButNotAlarmClocks() = runBlocking {
        settings.update { it.copy(reminderMinutesBefore = 10).with(Prayer.ASR, PrayerAlarm(iqamahOffsetMinutes = 15)) }
        val result = scheduler.reschedule("test")
        assertEquals(35 + 35 + 7, result.scheduled)
        assertEquals(35, shadow.scheduledAlarms.count { it.alarmClockInfo != null })
        val reminder = db.scheduledAlarmDao().all().first { it.kind == AlarmKind.REMINDER.name }
        assertEquals(sg(2026, 11, 29, 5, 20).toEpochMilliseconds(), reminder.triggerAtMillis)
    }

    @Test
    fun rollingWindowAdvancesWithTheClock() = runBlocking {
        scheduler.reschedule("day1")
        now = sg(2026, 11, 30, 0, 0)
        scheduler.reschedule("day2")
        assertEquals(35, shadow.scheduledAlarms.size)
        assertEquals(sg(2026, 11, 30, 5, 30).toEpochMilliseconds(), alarmManager.nextAlarmClock.triggerTime) // MUIS 30 Nov Subuh
        val rows = db.scheduledAlarmDao().all()
        assertTrue(rows.none { it.date == "2026-11-29" })
        assertTrue(rows.last().triggerAtMillis <= (now + 7.days).toEpochMilliseconds())
    }

    @Test
    fun withoutExactAlarmPermissionFallsBackToInexactAndLogsError() = runBlocking {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val result = scheduler.reschedule("no-permission")
        assertFalse(result.exactAllowed)
        assertEquals(35, shadow.scheduledAlarms.size)
        assertTrue(shadow.scheduledAlarms.none { it.alarmClockInfo != null })
        assertTrue(db.scheduledAlarmDao().all().none { it.exact })
        assertTrue(db.alarmLogDao().recent(10).any { it.event == AlarmEvent.ERROR })
    }

    @Test
    fun testAdhanIsAnAlarmClockOneMinuteOut() = runBlocking {
        val at = scheduler.scheduleTestAdhan()
        assertEquals(now + 1.minutes, at)
        assertNotNull(AlarmIntents.existingFirePendingIntent(context, AlarmRequestCodes.TEST_ADHAN))
        assertEquals(at.toEpochMilliseconds(), alarmManager.nextAlarmClock.triggerTime)
    }

    @Test
    fun fajrRiseIsAnAlarmClockAtSubuhPlusOffset() = runBlocking {
        settings.update { it.copy(fajrRise = FajrRiseSettings(enabled = true, offsetMinutes = -10)) }
        val result = scheduler.reschedule("rise")
        assertEquals(35 + 7, result.scheduled)
        assertEquals(42, shadow.scheduledAlarms.count { it.alarmClockInfo != null }) // adhans AND Fajr Rise
        assertEquals(sg(2026, 11, 29, 5, 20).toEpochMilliseconds(), alarmManager.nextAlarmClock.triggerTime) // 05:30 − 10
    }

    @Test
    fun fajrRiseSnoozeCarriesItsCount() = runBlocking {
        val at = sg(2026, 11, 29, 5, 35)
        scheduler.scheduleFajrRise(at, snoozeCount = 2, requestCode = AlarmRequestCodes.FAJR_RISE_SNOOZE)
        val pi = AlarmIntents.existingFirePendingIntent(context, AlarmRequestCodes.FAJR_RISE_SNOOZE)!!
        val fired = AlarmIntents.parse(shadowOf(pi).savedIntent)!!
        assertEquals(AlarmKind.FAJR_RISE, fired.kind)
        assertEquals(2, fired.snoozeCount)
        assertEquals(at, fired.triggerAt)
        assertEquals(false, AlarmRequestCodes.isPlanned(fired.requestCode)) // a snooze never triggers a full reschedule
    }

    @Test
    fun tarawihIsScheduledOnlyOnRamadanDays() = runBlocking {
        // Umm al-Qura: Ramadan 1447 runs 18 Feb – 19 Mar 2026.
        now = sg(2026, 3, 15, 0, 0)
        settings.update { it.copy(ramadan = it.ramadan.copy(tarawihReminder = true, tarawihMinutesAfterIsha = 20)) }
        scheduler.reschedule("ramadan")
        val tarawih = db.scheduledAlarmDao().all().filter { it.kind == AlarmKind.TARAWIH.name }
        assertEquals(listOf("2026-03-15", "2026-03-16", "2026-03-17", "2026-03-18", "2026-03-19"), tarawih.map { it.date })
        assertTrue(tarawih.all { it.triggerAtMillis - it.prayerTimeMillis == 20 * 60_000L })
    }

    @Test
    fun firedIntentRoundTrips() = runBlocking {
        scheduler.reschedule("test")
        val row = db.scheduledAlarmDao().all().first()
        val fired = FiredAlarm(row.requestCode, AlarmKind.ADHAN, Prayer.FAJR, kotlinx.datetime.LocalDate.parse(row.date), Instant.fromEpochMilliseconds(row.triggerAtMillis), Instant.fromEpochMilliseconds(row.prayerTimeMillis))
        val intent = shadowOf(AlarmIntents.firePendingIntent(context, fired)).savedIntent
        assertEquals(fired, AlarmIntents.parse(intent))
    }
}
