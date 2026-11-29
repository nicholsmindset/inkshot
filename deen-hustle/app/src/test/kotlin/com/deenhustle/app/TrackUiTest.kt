package com.deenhustle.app

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.core.track.StreakSummary
import com.deenhustle.app.today.TodayContent
import com.deenhustle.app.today.TodayRow
import com.deenhustle.app.today.TodayState
import com.deenhustle.app.track.TrackContent
import com.deenhustle.app.track.TrackState
import com.deenhustle.app.track.YearMonth
import com.deenhustle.app.ui.theme.DeenHustleTheme
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TrackUiTest {

    @get:Rule val compose = createComposeRule()
    private val today = LocalDate(2026, 11, 29)

    private fun track(
        streak: StreakSummary = StreakSummary(current = 4, best = 9, graceUsedOn = null, graceAvailable = true),
        qada: Int = 2,
        statuses: Map<Pair<LocalDate, Prayer>, PrayerStatus> = mapOf((today to Prayer.ASR) to PrayerStatus.MOSQUE, (today to Prayer.FAJR) to PrayerStatus.LATE),
    ) = TrackState(
        today = today,
        week = (6 downTo 0).map { today.minus(DatePeriod(days = it)) },
        statuses = statuses,
        month = YearMonth.of(today),
        monthCounts = mapOf(today to 2, LocalDate(2026, 11, 28) to 5),
        streak = streak,
        qada = qada,
        duhaReminder = false,
        tahajjudReminder = true,
        nameStyle = NameStyle.ENGLISH,
    )

    private val qadaChanges = mutableListOf<Int>()
    private val duha = mutableListOf<Boolean>()
    private var exported = false

    private fun show(s: TrackState, fontScale: Float = 1f) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                DeenHustleTheme {
                    TrackContent(s, onMonth = {}, onQada = { qadaChanges += it }, onDuha = { duha += it }, onTahajjud = {}, onExport = { exported = true })
                }
            }
        }
    }

    @Test
    fun streakCardIsEncouraging() {
        show(track())
        compose.onNodeWithText("4-day streak").assertIsDisplayed()
        compose.onNodeWithText("Best: 9 days").assertIsDisplayed()
        compose.onNodeWithText("Keep going, one prayer at a time.").assertIsDisplayed()
        compose.onNodeWithText("One grace day is ready if you need it this week.").assertIsDisplayed()
    }

    @Test
    fun zeroStreakIsAFreshStartNotAFailure() {
        show(track(streak = StreakSummary(0, 0, null, true)))
        compose.onNodeWithText("Every prayer is a fresh start.").assertIsDisplayed()
        compose.onNode(hasText("Best:", substring = true)).assertDoesNotExist()
    }

    @Test
    fun graceDayIsShownWhenUsed() {
        show(track(streak = StreakSummary(5, 5, LocalDate(2026, 11, 27), false)))
        compose.onNodeWithText("A grace day on Fri 27 Nov kept your streak going.").assertIsDisplayed()
    }

    @Test
    fun weekGridCellsAreLabelledForTalkBack() {
        show(track())
        compose.onNodeWithContentDescription("Asr, Sun 29 Nov: At the mosque").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Fajr, Sun 29 Nov: Late").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Isha, Mon 23 Nov: Not logged").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun monthHeatmapCellsSayHowManyPrayers() {
        show(track())
        compose.onNodeWithText("November 2026").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("November 28, 2026: 5 prayers logged").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("November 29, 2026: 2 prayers logged").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun qadaCounterAddsAndSubtracts() {
        show(track(qada = 2))
        compose.onNodeWithText("2 prayers").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Add one qada prayer").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Remove one qada prayer").performClick()
        assertEquals(listOf(1, -1), qadaChanges)
    }

    @Test
    fun cannotSubtractBelowZero() {
        show(track(qada = 0))
        compose.onNodeWithContentDescription("Remove one qada prayer").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun sunnahTogglesAndExport() {
        show(track())
        compose.onNodeWithText("Duha").performScrollTo().performClick()
        assertEquals(listOf(true), duha)
        compose.onNodeWithText("Export to CSV").performScrollTo().performClick()
        assertEquals(true, exported)
        compose.onNodeWithText("Nothing is uploaded", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun readableAt200PercentFont() {
        show(track(), fontScale = 2f)
        compose.onNodeWithText("4-day streak").assertIsDisplayed()
        compose.onNodeWithText("Qada to make up").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Export to CSV").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun todayRowOpensStatusPickerAndLogs() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val table = MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026)
        val t = table[today]!!
        val now = LocalDateTime(2026, 11, 29, 17, 43).toInstant(SingaporeTimeZone)
        val moment = PrayerClock.moment(now, table[LocalDate(2026, 11, 28)]!!, t, table[LocalDate(2026, 11, 30)]!!)
        val rows = Prayer.entries.map { p ->
            TodayRow(p, t.instantOf(p), if (p.isFard) AlertMode.SOUND else null, p.isFard, p == Prayer.ASR, status = if (p == Prayer.FAJR) PrayerStatus.ON_TIME else null)
        }
        val state = TodayState(today, HijriCalendar.from(today), SingaporeTimeZone, NameStyle.ENGLISH, moment, t, rows, PrayerLocation.Singapore, null)
        val logged = mutableListOf<Pair<Prayer, PrayerStatus?>>()
        compose.setContent { DeenHustleTheme { TodayContent(state, false, {}, onCycleMode = {}, onLog = { p, s -> logged += p to s }) } }

        compose.onNodeWithText("On time").performScrollTo().assertIsDisplayed() // Fajr's logged status
        compose.onNodeWithText("Asr").performScrollTo().performClick()
        compose.onNodeWithText("Log Asr").assertIsDisplayed()
        compose.onNodeWithText("At the mosque").performClick()
        assertEquals(listOf(Prayer.ASR to PrayerStatus.MOSQUE), logged)
    }
}
