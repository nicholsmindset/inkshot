package com.deenhustle.app.alarms

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.PrayerTimesCalculator
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.data.DisplaySettingsStore
import com.deenhustle.app.data.LocationSettings
import com.deenhustle.app.data.PrayerTimesRepository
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
import kotlin.time.Clock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrayerWindowNotifierTest {

    @get:Rule val tmp = TemporaryFolder()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var display: DisplaySettingsStore
    private lateinit var notifier: PrayerWindowNotifier
    private val nm get() = context.getSystemService(NotificationManager::class.java)
    private val am get() = context.getSystemService(AlarmManager::class.java)

    @Before
    fun setUp() {
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        AlarmChannels.ensure(context)
        val store = PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("d.preferences_pb") }
        display = DisplaySettingsStore(store)
        val now = LocalDateTime(2026, 11, 29, 17, 43).toInstant(SingaporeTimeZone) // inside Asar
        notifier = PrayerWindowNotifier(
            context, PrayerTimesRepository(AndroidMuisAssetSource(context), PrayerTimesCalculator()),
            LocationSettings(store), display, object : Clock { override fun now() = now },
        )
    }

    @After fun tearDown() = scope.cancel()

    @Test
    fun offByDefaultPostsNothing() = runBlocking {
        notifier.refresh()
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun onShowsCurrentWindowAndSchedulesNextBoundary() = runBlocking {
        display.setOngoingWindowNotification(true)
        notifier.refresh()
        val n = shadowOf(nm).getNotification(PrayerWindowNotifier.NOTIFICATION_ID)
        assertEquals("Asar · until 18:55", shadowOf(n).contentTitle) // Malay names by default
        assertEquals(AlarmChannels.SILENT, n.channelId)
        assertTrue(n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
        val maghrib = LocalDateTime(2026, 11, 29, 18, 55).toInstant(SingaporeTimeZone).toEpochMilliseconds()
        assertEquals(maghrib, n.`when`) // countdown target
        assertEquals(maghrib + 1_000, shadowOf(am).nextScheduledAlarm!!.triggerAtTime)
    }

    @Test
    fun followsNameStyleAndTurnsOffCleanly() = runBlocking {
        display.setOngoingWindowNotification(true)
        display.setNameStyle(NameStyle.ENGLISH)
        notifier.refresh()
        assertEquals("Asr · until 18:55", shadowOf(shadowOf(nm).getNotification(PrayerWindowNotifier.NOTIFICATION_ID)).contentTitle)
        display.setOngoingWindowNotification(false)
        notifier.refresh()
        assertNull(shadowOf(nm).getNotification(PrayerWindowNotifier.NOTIFICATION_ID))
        assertNull(shadowOf(am).nextScheduledAlarm)
    }
}
