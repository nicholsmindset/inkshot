package com.deenhustle.app.alarms

import android.app.NotificationManager
import android.content.Context
import android.os.PowerManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.PrayerTimesCalculator
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
import com.deenhustle.app.data.RamadanRepository
import com.deenhustle.app.data.alarm.AlarmDatabase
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AlarmHealthCheckerTest {

    @get:Rule val tmp = TemporaryFolder()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var db: AlarmDatabase
    private lateinit var scheduler: AdhanScheduler
    private lateinit var checker: AlarmHealthChecker

    @Before
    fun setUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        db = Room.inMemoryDatabaseBuilder(context, AlarmDatabase::class.java).allowMainThreadQueries().build()
        val store = PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("d.preferences_pb") }
        val settings = AlarmSettingsStore(store)
        val now = LocalDateTime(2026, 11, 29, 0, 0).toInstant(SingaporeTimeZone)
        scheduler = AdhanScheduler(
            context, PrayerTimesRepository(AndroidMuisAssetSource(context), PrayerTimesCalculator()), settings,
            LocationSettings(store), db.scheduledAlarmDao(), db.alarmLogDao(), object : Clock { override fun now() = now }, RamadanRepository(context),
        )
        checker = AlarmHealthChecker(context, scheduler, db.scheduledAlarmDao(), db.alarmLogDao(), settings, LocationSettings(store))
        AlarmChannels.ensure(context)
    }

    @After
    fun tearDown() {
        db.close()
        scope.cancel()
    }

    private fun allGood() {
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
        shadowOf(context.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(context.packageName, true)
    }

    @Test
    fun everythingGrantedAndScheduledIsGreen() = runBlocking {
        allGood()
        scheduler.reschedule("test")
        val health = checker.check()
        assertFalse(health.rows.toString(), health.needsAttention)
        assertEquals(HealthStatus.OK, health[HealthItem.SCHEDULE].status)
        assertEquals(35, health.upcomingAdhans.size)
        assertTrue(health.systemNextAlarmIsOurs)
        assertEquals(HealthStatus.OPTIONAL, health[HealthItem.DND_ACCESS].status) // optional, never red
        assertEquals(HealthDetail.NONE_YET, health[HealthItem.LAST_ADHAN].detail)
    }

    @Test
    fun nothingScheduledIsRed() = runBlocking {
        allGood()
        val health = checker.check()
        assertTrue(health.needsAttention)
        assertEquals(HealthDetail.NOTHING_SCHEDULED, health[HealthItem.SCHEDULE].detail)
        assertNull(health.systemNextAlarm)
    }

    @Test
    fun notificationsOffIsRed() = runBlocking {
        allGood()
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        scheduler.reschedule("test")
        assertEquals(HealthStatus.NEEDS_FIX, checker.check()[HealthItem.NOTIFICATIONS].status)
    }

    @Test
    fun blockedAdhanChannelIsRed() = runBlocking {
        allGood()
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.getNotificationChannel(AlarmChannels.adhanChannelId("placeholder_a")).importance = NotificationManager.IMPORTANCE_NONE
        scheduler.reschedule("test")
        val row = checker.check()[HealthItem.NOTIFICATIONS]
        assertEquals(HealthStatus.NEEDS_FIX, row.status)
        assertEquals(HealthDetail.CHANNEL_BLOCKED, row.detail)
    }

    @Test
    fun noExactAlarmPermissionMakesExactAndScheduleRed() = runBlocking {
        allGood()
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.reschedule("test")
        val health = checker.check()
        assertEquals(HealthStatus.NEEDS_FIX, health[HealthItem.EXACT_ALARMS].status)
        assertEquals(HealthDetail.INEXACT, health[HealthItem.SCHEDULE].detail)
    }

    @Test
    fun batteryOptimisedIsRed() = runBlocking {
        allGood()
        shadowOf(context.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(context.packageName, false)
        scheduler.reschedule("test")
        assertEquals(HealthStatus.NEEDS_FIX, checker.check()[HealthItem.BATTERY_OPTIMIZATION].status)
    }
}
