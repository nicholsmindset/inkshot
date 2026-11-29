package com.deenhustle.app

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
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
import com.deenhustle.app.core.PrayerTimesCalculator
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.data.muis.MuisDatasetInfo
import com.deenhustle.app.today.TodayContent
import com.deenhustle.app.today.TodayRow
import com.deenhustle.app.today.TodayState
import com.deenhustle.app.today.countdownText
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
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TodayUiTest {

    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val table by lazy { MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026) }
    private val dataset = MuisDatasetInfo("d_d441e7242e78efc566024dd5b0d9829c", "Muslim Prayer Timetable 2026", "2026-04-02T19:08:20+08:00", "2026-11-29", 365)

    /** 29 Nov 2026 at 17:43 SG: inside Asar (16:18–18:55). */
    private fun state(style: NameStyle = NameStyle.ENGLISH, muis: Boolean = true): TodayState {
        val date = LocalDate(2026, 11, 29)
        val now = LocalDateTime(2026, 11, 29, 17, 43).toInstant(SingaporeTimeZone)
        val today = if (muis) table[date]!! else PrayerTimesCalculator().calculate(date, GeoPoint.SINGAPORE)
        val moment = PrayerClock.moment(now, table[LocalDate(2026, 11, 28)]!!, today, table[LocalDate(2026, 11, 30)]!!)
        val rows = Prayer.entries.map { p ->
            TodayRow(p, today.instantOf(p), if (p.isFard) AlertMode.SOUND else null, p.isFard, isCurrent = p == Prayer.ASR)
        }
        return TodayState(date, HijriCalendar.from(date), SingaporeTimeZone, style, moment, today, rows, PrayerLocation.Singapore, if (muis) dataset else null)
    }

    private fun show(s: TodayState, needsAttention: Boolean = false, fontScale: Float = 1f, onCycle: (Prayer) -> Unit = {}) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                DeenHustleTheme { TodayContent(s, needsAttention, onOpenHealth = {}, onCycleMode = onCycle) }
            }
        }
    }

    @Test
    fun showsNextPrayerCountdownAndWindowProgress() {
        show(state())
        compose.onAllNodesWithText("Maghrib", useUnmergedTree = true)[0].assertIsDisplayed() // card (list has it too)
        compose.onNodeWithText("1:12:00", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Asr ends in 1 hr 12 min").assertIsDisplayed()
        // The card reads as one minute-level sentence, not a ticking number.
        compose.onNode(hasContentDescription("Next prayer: Maghrib in 1 hr 12 min, at 18:55")).assertIsDisplayed()
    }

    @Test
    fun malayNamesWhenChosen() {
        show(state(NameStyle.MALAY))
        compose.onNodeWithText("Asar berakhir dalam", substring = true).assertDoesNotExist() // app language is English
        compose.onNodeWithText("Asar ends in 1 hr 12 min").assertIsDisplayed()
        compose.onNodeWithText("Subuh").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Syuruk").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Isyak").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dayListShowsSixTimesAndModeButtonsOnlyForFard() {
        val cycled = mutableListOf<Prayer>()
        show(state(), onCycle = { cycled += it })
        listOf("05:30", "06:52", "12:55", "16:18", "18:55", "20:09").forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onAllNodesWithContentDescription("alert: Sound", substring = true).assertCountEquals(5)
        compose.onAllNodesWithContentDescription("Sunrise alert", substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Asr alert: Sound").performScrollTo().performClick()
        assertEquals(listOf(Prayer.ASR), cycled)
        compose.onNodeWithText("Now").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun gregorianAndHijriDates() {
        show(state())
        compose.onNodeWithText("Sunday, November 29, 2026").assertIsDisplayed()
        compose.onNodeWithText("AH", substring = true).assertIsDisplayed()
    }

    @Test
    fun muisChipOpensSourceSheet() {
        show(state())
        compose.onNodeWithText("Matches MUIS ✓").performClick()
        compose.onNodeWithText("Source: Muslim Prayer Timetable 2026", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Last updated by MUIS: April 2, 2026").assertIsDisplayed()
        compose.onNodeWithText("Asr: Shafi'i method", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun calculatedDaysShowAmberCalculatedChip() {
        show(state(muis = false))
        compose.onNodeWithText("Matches MUIS ✓").assertDoesNotExist()
        compose.onNodeWithText("Calculated").performClick()
        compose.onNodeWithText("MUIS has no timetable", substring = true).assertIsDisplayed()
    }

    @Test
    fun bannerOnlyWhenSomethingIsRed() {
        show(state(), needsAttention = true)
        compose.onNodeWithText("Adhan may not play reliably", substring = true).assertIsDisplayed()
    }

    @Test
    fun noBannerWhenHealthy() {
        show(state(), needsAttention = false)
        compose.onNode(hasText("Adhan may not play reliably", substring = true)).assertDoesNotExist()
    }

    @Test
    fun everythingReachableAt200PercentFont() {
        show(state(), fontScale = 2f)
        compose.onNodeWithText("1:12:00", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Asr ends in 1 hr 12 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("20:09").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Isha alert: Sound").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun bottomBarHasIconAndTextForEveryTab() {
        val route = mutableStateOf<String?>(Routes.TODAY)
        compose.setContent { DeenHustleTheme { BottomBar(route.value) { route.value = it.route } } }
        listOf("Today", "Track", "Qibla", "Alarms", "More").forEach {
            compose.onNode(hasText(it) and hasClickAction(), useUnmergedTree = false).assertIsDisplayed()
        }
        compose.onNodeWithText("Qibla").performClick()
        assertEquals(Routes.QIBLA, route.value)
    }

    @Test
    fun countdownFormat() {
        assertEquals("0:00:59", countdownText(59.seconds))
        assertEquals("1:12:00", countdownText(72.minutes))
        assertEquals("0:00:00", countdownText((-5).seconds))
    }
}
