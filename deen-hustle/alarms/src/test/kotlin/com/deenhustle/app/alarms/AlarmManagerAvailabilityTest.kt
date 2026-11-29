package com.deenhustle.app.alarms

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Smoke test for the :alarms test harness; Prompt 3 adds the real scheduler tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AlarmManagerAvailabilityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun alarmManagerIsAvailable() {
        assertNotNull(context.getSystemService(AlarmManager::class.java))
    }

    @Test
    fun noAlarmClockIsScheduledOnFreshInstall() {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        assertNull(alarmManager.nextAlarmClock)
    }
}
