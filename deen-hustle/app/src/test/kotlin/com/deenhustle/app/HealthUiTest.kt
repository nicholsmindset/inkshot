package com.deenhustle.app

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.alarms.AlarmHealth
import com.deenhustle.app.alarms.HealthDetail
import com.deenhustle.app.alarms.HealthItem
import com.deenhustle.app.alarms.HealthRow
import com.deenhustle.app.alarms.HealthStatus
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.device.Oem
import com.deenhustle.app.core.device.OemGuides
import com.deenhustle.app.data.alarm.ScheduledAlarmEntity
import com.deenhustle.app.health.AlarmHealthContent
import com.deenhustle.app.home.HomeScreen
import com.deenhustle.app.oem.OemGuideScreen
import com.deenhustle.app.ui.theme.DeenHustleTheme
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class HealthUiTest {

    @get:Rule val compose = createComposeRule()

    private fun ms(h: Int, m: Int, d: Int = 30) = LocalDateTime(2026, 11, d, h, m).toInstant(SingaporeTimeZone).toEpochMilliseconds()

    private fun health(red: Set<HealthItem>) = AlarmHealth(
        rows = HealthItem.entries.map { item ->
            when {
                item in red -> HealthRow(item, HealthStatus.NEEDS_FIX, if (item == HealthItem.SCHEDULE) HealthDetail.NOTHING_SCHEDULED else null)
                item == HealthItem.DND_ACCESS -> HealthRow(item, HealthStatus.OPTIONAL)
                item == HealthItem.LAST_ADHAN -> HealthRow(item, HealthStatus.INFO, HealthDetail.NONE_YET)
                else -> HealthRow(item, HealthStatus.OK)
            }
        },
        upcomingAdhans = listOf(
            ScheduledAlarmEntity(1, "ADHAN", "FAJR", "2026-11-30", ms(5, 30), ms(5, 30), true),
            ScheduledAlarmEntity(2, "ADHAN", "DHUHR", "2026-11-30", ms(12, 55), ms(12, 55), true),
        ),
        systemNextAlarm = null,
        systemNextAlarmIsOurs = false,
        lastAdhan = null,
        timeZone = SingaporeTimeZone,
    )

    private fun setHealth(h: AlarmHealth, fontScale: Float = 1f, onFix: (HealthRow) -> Unit = {}, onTest: () -> Unit = {}) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                DeenHustleTheme {
                    AlarmHealthContent(h, null, "Samsung", onFix = onFix, canFix = { true }, onTestAdhan = onTest, onOpenOemGuide = {})
                }
            }
        }
    }

    @Test
    fun redRowsHaveLabelledFixButtonsAndGreenRowsDoNot() {
        val fixed = mutableListOf<HealthItem>()
        setHealth(health(red = setOf(HealthItem.NOTIFICATIONS, HealthItem.BATTERY_OPTIMIZATION)), onFix = { fixed += it.item })
        compose.onNodeWithContentDescription("Fix: Notifications").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Fix: Battery optimisation off").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Fix: Exact alarms").assertCountEquals(0)
        assertEquals(listOf(HealthItem.NOTIFICATIONS), fixed)
    }

    @Test
    fun statusIsReadAsTextNotJustColour() {
        setHealth(health(red = setOf(HealthItem.EXACT_ALARMS)))
        compose.onNode(hasContentDescription("Exact alarms, Needs fixing", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("Notifications, OK", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onNode(hasContentDescription("Do Not Disturb access, Optional", substring = true)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun showsNextSevenDaysAndTestButton() {
        var tested = false
        setHealth(health(red = emptySet()), onTest = { tested = true })
        compose.onNodeWithText("Fajr 05:30", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Test adhan in 1 minute").performScrollTo().performClick()
        assertTrue(tested)
    }

    @Test
    fun worksAt200PercentFontScale() {
        setHealth(health(red = setOf(HealthItem.SCHEDULE)), fontScale = 2f)
        compose.onNodeWithContentDescription("Fix: Adhans scheduled").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Test adhan in 1 minute").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeShowsBannerOnlyWhenSomethingIsRed() {
        val needs = mutableStateOf(true)
        compose.setContent { DeenHustleTheme { HomeScreen(needsAttention = needs.value, onOpenHealth = {}, onOpenOemGuide = {}) } }
        compose.onNodeWithText("Adhan may not play reliably", substring = true).assertIsDisplayed()
        needs.value = false
        compose.onNode(hasText("Adhan may not play reliably", substring = true)).assertDoesNotExist()
    }

    @Test
    fun oemWizardShowsEveryBundledSamsungStep() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val guides = OemGuides.parse(context.assets.open("oem_guides.json").bufferedReader().readText())
        val samsung = guides.forOem(Oem.SAMSUNG)
        compose.setContent { DeenHustleTheme { OemGuideScreen(samsung, guides.reviewedOn) } }
        samsung.steps.forEach { compose.onNodeWithText(it.title).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithText("Choose: Never sleeping apps").performScrollTo().assertIsDisplayed()
    }
}
