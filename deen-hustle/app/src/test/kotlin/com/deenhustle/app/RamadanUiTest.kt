package com.deenhustle.app

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.ramadan.FastStatus
import com.deenhustle.app.core.ramadan.RamadanClock
import com.deenhustle.app.core.ramadan.RamadanContent
import com.deenhustle.app.core.ramadan.RamadanDates
import com.deenhustle.app.core.ramadan.RamadanDay
import com.deenhustle.app.core.ramadan.RamadanMode
import com.deenhustle.app.core.ramadan.RamadanSettings
import com.deenhustle.app.core.ramadan.RamadanSource
import com.deenhustle.app.ramadan.RamadanScreenState
import com.deenhustle.app.today.RamadanUi
import com.deenhustle.app.today.TodayContent
import com.deenhustle.app.today.TodayRow
import com.deenhustle.app.today.TodayState
import com.deenhustle.app.ui.theme.DeenHustleTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.deenhustle.app.ramadan.RamadanContent as RamadanScreenContent

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RamadanUiTest {

    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val table by lazy { MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026) }

    /** 29 Nov 2026 at 17:43 (between Subuh and Maghrib → counting to Iftar), as if it were day 5 of Ramadan. */
    private fun state(fast: FastStatus? = null): TodayState {
        val date = LocalDate(2026, 11, 29)
        val now = LocalDateTime(2026, 11, 29, 17, 43).toInstant(SingaporeTimeZone)
        val t = table[date]!!
        val n = table[LocalDate(2026, 11, 30)]!!
        val m = PrayerClock.moment(now, table[LocalDate(2026, 11, 28)]!!, t, n)
        val rows = Prayer.entries.map { p -> TodayRow(p, t.instantOf(p), if (p.isFard) AlertMode.SOUND else null, p.isFard, p == Prayer.ASR) }
        val (target, at) = RamadanClock.next(now, t, n, RamadanContent.DEFAULT)
        val r = RamadanUi(RamadanDay(1447, 5, RamadanSource.MUIS_ANNOUNCED), RamadanClock.times(t, RamadanContent.DEFAULT), target, at, fast)
        return TodayState(date, HijriCalendar.from(date), SingaporeTimeZone, NameStyle.MALAY, m, t, rows, PrayerLocation.Singapore, null, r)
    }

    @Test
    fun todayShowsTheRamadanCardWithIftarCountdownAndTimes() {
        var logged: FastStatus? = FastStatus.NOT_FASTED
        compose.setContent { DeenHustleTheme { TodayContent(state(), false, onOpenHealth = {}, onCycleMode = {}, onLogFast = { logged = it }) } }
        compose.onNodeWithText("Ramadan, day 5").assertIsDisplayed()
        compose.onNodeWithText("Dates announced by MUIS").assertIsDisplayed()
        // Times come straight from the MUIS row for the day; Iftar = Maghrib.
        val t = table[LocalDate(2026, 11, 29)]!!
        val subuh = com.deenhustle.app.ui.Format.time(t.instantOf(Prayer.FAJR), SingaporeTimeZone)
        val maghrib = com.deenhustle.app.ui.Format.time(t.instantOf(Prayer.MAGHRIB), SingaporeTimeZone)
        compose.onNodeWithText("Iftar in", substring = true).assertIsDisplayed()
        compose.onNodeWithText("($maghrib)", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Subuh $subuh", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Fasted").performClick()
        assertEquals(FastStatus.FASTED, logged)
    }

    @Test
    fun tappingTheSelectedFastChipClearsIt() {
        var logged: FastStatus? = FastStatus.FASTED
        compose.setContent { DeenHustleTheme { TodayContent(state(FastStatus.FASTED), false, onOpenHealth = {}, onCycleMode = {}, onLogFast = { logged = it }) } }
        compose.onNodeWithText("Fasted").assertIsSelected()
        compose.onNodeWithText("Fasted").performClick()
        assertEquals(null, logged)
    }

    @Test
    fun settingsShowDatesSourceAndFastingRecord() {
        val dates = RamadanDates(1448, LocalDate(2027, 2, 8), 30)
        var mode: RamadanMode? = null
        var makeup = 0
        compose.setContent {
            DeenHustleTheme {
                RamadanScreenContent(
                    RamadanScreenState(RamadanSettings(), dates, RamadanSource.UMM_AL_QURA, dates.firstDay, fasted = 3, notFasted = 1, makeup = 2),
                    onMode = { mode = it }, onMakeup = { makeup += it },
                )
            }
        }
        compose.onNodeWithText("30 days", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Estimated (Umm al-Qura calendar)", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Always on").performClick()
        assertEquals(RamadanMode.ON, mode)
        compose.onNodeWithText("Fasted: 3 · Not fasting: 1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Add one fast to make up").performScrollTo().performClick()
        assertEquals(1, makeup)
    }

    @Test
    fun setAnnouncedDatesSavesTheDayTheUserPicked() {
        val dates = RamadanDates(1448, LocalDate(2027, 2, 8), 30)
        var saved: RamadanDates? = null
        compose.setContent {
            DeenHustleTheme {
                RamadanScreenContent(RamadanScreenState(RamadanSettings(), dates, RamadanSource.UMM_AL_QURA, dates.firstDay), onDates = { saved = it })
            }
        }
        compose.onNodeWithText("Set announced dates").performScrollTo().performClick()
        compose.onNodeWithContentDescription("One day later").performScrollTo().performClick()
        compose.onNodeWithText("29 days").performScrollTo().performClick()
        compose.onNodeWithText("Save dates").performScrollTo().performClick()
        assertEquals(RamadanDates(1448, LocalDate(2027, 2, 9), 29), saved)
    }
}
