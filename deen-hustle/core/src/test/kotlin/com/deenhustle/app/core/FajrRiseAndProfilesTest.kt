package com.deenhustle.app.core

import com.deenhustle.app.core.alarm.AlarmKind
import com.deenhustle.app.core.alarm.AlarmPlanner
import com.deenhustle.app.core.alarm.AlarmSettings
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseQr
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.deenhustle.app.core.fajrrise.StepMission
import com.deenhustle.app.core.profiles.LastSeenNetwork
import com.deenhustle.app.core.profiles.Playback
import com.deenhustle.app.core.profiles.ProfileResolver
import com.deenhustle.app.core.profiles.ProfileSettings
import com.deenhustle.app.core.profiles.SoundProfile
import com.deenhustle.app.core.profiles.SsidHasher
import com.deenhustle.app.core.profiles.WorkSchedule
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import java.util.Random

class FajrRiseAndProfilesTest {

    @Nested
    inner class FajrRise {
        @Test fun `settings validate offset, snooze and QR token`() {
            assertThrows<IllegalArgumentException> { FajrRiseSettings(offsetMinutes = -11) }
            assertThrows<IllegalArgumentException> { FajrRiseSettings(offsetMinutes = 21) }
            assertThrows<IllegalArgumentException> { FajrRiseSettings(snoozeLimit = 4) }
            assertThrows<IllegalArgumentException> { FajrRiseSettings(mission = DismissMission.QR) }
            FajrRiseSettings(offsetMinutes = -10, snoozeLimit = 0, mission = DismissMission.QR, qrToken = "abc")
        }

        @Test fun `step mission counts from the first reading`() {
            val m = StepMission(target = 30)
            m.onCounter(10_500f)
            assertEquals(0, m.walked)
            m.onCounter(10_520f)
            assertEquals(10, m.remaining)
            assertFalse(m.done)
            m.onCounter(10_531f)
            assertTrue(m.done)
        }

        @Test fun `qr matches only our payload and token`() {
            val token = FajrRiseQr.newToken(Random(1))
            assertEquals(32, token.length)
            assertTrue(FajrRiseQr.matches(FajrRiseQr.payload(token), token))
            assertTrue(FajrRiseQr.matches(" ${FajrRiseQr.payload(token)}\n", token))
            assertFalse(FajrRiseQr.matches(FajrRiseQr.payload("other"), token))
            assertFalse(FajrRiseQr.matches("https://example.com", token))
            assertFalse(FajrRiseQr.matches(FajrRiseQr.payload(token), null))
            assertNotEquals(token, FajrRiseQr.newToken(Random(2)))
        }

        @Test fun `planner schedules fajr rise at subuh plus offset only when enabled`() {
            val table = MuisTimetable.parse(File(System.getProperty("muis.assets.dir"), "2026.json").readText(), 2026)
            val start = LocalDate(2026, 11, 29)
            val days = (0 until AlarmPlanner.DAYS_NEEDED).map { table[start.plus(DatePeriod(days = it))]!! }
            val now = LocalDateTime(2026, 11, 29, 0, 0).toInstant(SingaporeTimeZone)
            assertTrue(AlarmPlanner.plan(now, days, AlarmSettings()).none { it.kind == AlarmKind.FAJR_RISE })
            val plan = AlarmPlanner.plan(now, days, AlarmSettings(fajrRise = FajrRiseSettings(enabled = true, offsetMinutes = -10)))
            val rises = plan.filter { it.kind == AlarmKind.FAJR_RISE }
            assertEquals(7, rises.size)
            assertEquals(LocalDateTime(2026, 11, 29, 5, 20).toInstant(SingaporeTimeZone), rises.first().triggerAt) // 05:30 − 10
            assertEquals(plan.size, plan.map { it.requestCode }.toSet().size)
        }
    }

    @Nested
    inner class Profiles {
        private val salt = "s4lt"
        private val home = SsidHasher.hash(salt, "MyHome")
        private val settings = ProfileSettings(enabled = true, salt = salt, homeHashes = setOf(home), workHashes = setOf(SsidHasher.hash(salt, "Office")))
        private val monMorning = LocalDateTime(2026, 11, 30, 10, 0) // Monday
        private val monNight = LocalDateTime(2026, 11, 30, 20, 0)

        @Test fun `ssids are normalised and hashed with salt, never stored raw`() {
            assertEquals("MyHome", SsidHasher.normalise("\"MyHome\""))
            assertNull(SsidHasher.normalise("<unknown ssid>"))
            assertNull(SsidHasher.normalise(""))
            assertEquals(64, home.length)
            assertFalse(home.contains("MyHome"))
            assertNotEquals(home, SsidHasher.hash("other-salt", "MyHome"))
            assertEquals(SoundProfile.HOME, settings.profileForHash(home))
            assertEquals(SoundProfile.UNKNOWN, settings.profileForHash(SsidHasher.hash(salt, "Cafe")))
        }

        @Test fun `same connection as last seen uses its profile`() {
            val s = settings.copy(lastSeen = LastSeenNetwork(SoundProfile.HOME, networkHandle = 42, seenAtMillis = 0))
            assertEquals(SoundProfile.HOME, ProfileResolver.resolve(s, activeWifiHandle = 42, now = monMorning))
        }

        @Test fun `a different connection falls back to the work schedule`() {
            val s = settings.copy(lastSeen = LastSeenNetwork(SoundProfile.HOME, 42, 0), schedule = WorkSchedule(enabled = true))
            assertEquals(SoundProfile.WORK, ProfileResolver.resolve(s, activeWifiHandle = 7, now = monMorning))
            assertEquals(SoundProfile.UNKNOWN, ProfileResolver.resolve(s, activeWifiHandle = 7, now = monNight))
            assertEquals(SoundProfile.UNKNOWN, ProfileResolver.resolve(s, activeWifiHandle = null, now = LocalDateTime(2026, 11, 29, 10, 0))) // Sunday
        }

        @Test fun `disabled profiles are always unknown`() {
            val s = settings.copy(enabled = false, lastSeen = LastSeenNetwork(SoundProfile.WORK, 42, 0))
            assertEquals(SoundProfile.UNKNOWN, ProfileResolver.resolve(s, 42, monMorning))
        }

        @Test fun `home is full adhan, work is vibrate plus chime, unknown keeps the user mode, silent always wins`() {
            assertEquals(Playback(AlertMode.SOUND, false), ProfileResolver.apply(SoundProfile.HOME, AlertMode.VIBRATE))
            assertEquals(Playback(AlertMode.VIBRATE, true), ProfileResolver.apply(SoundProfile.WORK, AlertMode.SOUND))
            assertEquals(Playback(AlertMode.VIBRATE, false), ProfileResolver.apply(SoundProfile.UNKNOWN, AlertMode.VIBRATE))
            assertEquals(Playback(AlertMode.SILENT, false), ProfileResolver.apply(SoundProfile.HOME, AlertMode.SILENT))
        }

        @Test fun `work schedule validates hours`() {
            assertThrows<IllegalArgumentException> { WorkSchedule(startMinute = 18 * 60, endMinute = 9 * 60) }
        }
    }
}
