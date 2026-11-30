package com.deenhustle.app

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.alarms.AlarmHealth
import com.deenhustle.app.alarms.HealthDetail
import com.deenhustle.app.alarms.HealthItem
import com.deenhustle.app.alarms.HealthRow
import com.deenhustle.app.alarms.HealthStatus
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.device.Oem
import com.deenhustle.app.core.device.OemGuides
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.deenhustle.app.core.profiles.ProfileSettings
import com.deenhustle.app.core.profiles.WorkSchedule
import com.deenhustle.app.core.qibla.Angles
import com.deenhustle.app.core.qibla.QiblaCalculator
import com.deenhustle.app.core.qibla.SunPosition
import com.deenhustle.app.core.track.StreakSummary
import com.deenhustle.app.fajrrise.FajrRiseContent
import com.deenhustle.app.health.AlarmHealthContent
import com.deenhustle.app.oem.OemGuideScreen
import com.deenhustle.app.profiles.ProfilesContent
import com.deenhustle.app.profiles.WifiStatus
import com.deenhustle.app.qibla.CompassAccuracy
import com.deenhustle.app.qibla.HeadingSource
import com.deenhustle.app.qibla.QiblaContent
import com.deenhustle.app.qibla.QiblaState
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Release audit (Prompt 10, CLAUDE.md #5): on every main screen, at 100% and 200% font, every
 * tappable element must (1) have something for TalkBack to say, (2) be at least 32dp drawn (Compose
 * expands touch to 48dp) and (3) if it is a full-width row, be 48dp tall.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AccessibilityAuditTest {

    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val today = LocalDate(2026, 11, 29)
    private val table by lazy { MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026) }

    private fun todayState(): TodayState {
        val t = table[today]!!
        val now = LocalDateTime(2026, 11, 29, 17, 43).toInstant(SingaporeTimeZone)
        val m = PrayerClock.moment(now, table[LocalDate(2026, 11, 28)]!!, t, table[LocalDate(2026, 11, 30)]!!)
        val rows = Prayer.entries.map { p -> TodayRow(p, t.instantOf(p), if (p.isFard) AlertMode.SOUND else null, p.isFard, p == Prayer.ASR) }
        val content = com.deenhustle.app.core.ramadan.RamadanContent.DEFAULT
        val (target, at) = com.deenhustle.app.core.ramadan.RamadanClock.next(now, t, table[LocalDate(2026, 11, 30)]!!, content)
        val ramadan = com.deenhustle.app.today.RamadanUi(
            com.deenhustle.app.core.ramadan.RamadanDay(1447, 5, com.deenhustle.app.core.ramadan.RamadanSource.UMM_AL_QURA),
            com.deenhustle.app.core.ramadan.RamadanClock.times(t, content), target, at, null,
        )
        return TodayState(today, HijriCalendar.from(today), SingaporeTimeZone, NameStyle.MALAY, m, t, rows, PrayerLocation.Singapore, null, ramadan)
    }

    private val screens: Map<String, @Composable () -> Unit> by lazy {
        val qibla = QiblaCalculator.bearing(GeoPoint.SINGAPORE)
        val health = AlarmHealth(
            HealthItem.entries.map { if (it == HealthItem.SCHEDULE) HealthRow(it, HealthStatus.NEEDS_FIX, HealthDetail.NOTHING_SCHEDULED) else HealthRow(it, HealthStatus.OK) },
            emptyList(), null, false, null, SingaporeTimeZone,
        )
        val guides = OemGuides.parse(context.assets.open("oem_guides.json").bufferedReader().readText())
        mapOf(
            "Today" to { TodayContent(todayState(), needsAttention = true, onOpenHealth = {}, onCycleMode = {}) },
            "Track" to {
                TrackContent(
                    TrackState(today, (6 downTo 0).map { today.minus(DatePeriod(days = it)) }, emptyMap(), YearMonth.of(today), mapOf(today to 3),
                        StreakSummary(3, 5, null, true), 2, false, true, NameStyle.MALAY),
                    {}, {}, {}, {}, {},
                )
            },
            "Qibla" to {
                QiblaContent(QiblaState(qibla, Angles.cardinal16(qibla), 7268.0, HeadingSource.ROTATION_VECTOR, 280.0, Angles.delta(280.0, qibla), false, CompassAccuracy.LOW, SunPosition(245.0, 40.0), Angles.delta(245.0, qibla)))
            },
            "Alarm health" to { AlarmHealthContent(health, null, "Samsung", NameStyle.MALAY, onFix = {}, canFix = { true }, onTestAdhan = {}, onOpenOemGuide = {}) },
            "Fajr Rise" to { FajrRiseContent(FajrRiseSettings(enabled = true, mission = DismissMission.QR, qrToken = "0".repeat(32)), false, {}, {}, {}) },
            "Ramadan" to {
                com.deenhustle.app.ramadan.RamadanContent(
                    com.deenhustle.app.ramadan.RamadanScreenState(
                        settings = com.deenhustle.app.core.ramadan.RamadanSettings(tarawihReminder = true, userDates = com.deenhustle.app.core.ramadan.RamadanDates(1448, LocalDate(2027, 2, 8), 30)),
                        dates = com.deenhustle.app.core.ramadan.RamadanDates(1448, LocalDate(2027, 2, 8), 30),
                        source = com.deenhustle.app.core.ramadan.RamadanSource.USER,
                        fasted = 3, notFasted = 1, makeup = 2,
                    ),
                )
            },
            "Plus" to {
                com.deenhustle.app.plus.PlusContent(
                    com.deenhustle.app.plus.PlusUi(
                        offers = com.deenhustle.app.core.plus.PlusOption.entries.map { com.deenhustle.app.plus.PlusOffer(it, "S$9.98") },
                        loading = false,
                    ),
                )
            },
            "Today + supporter card" to {
                TodayContent(todayState(), needsAttention = false, onOpenHealth = {}, onCycleMode = {}, footer = {
                    com.deenhustle.app.plus.SupporterCard({}, {}, {})
                })
            },
            "Calendar guard" to {
                val start = LocalDateTime(2026, 12, 1, 12, 58).toInstant(SingaporeTimeZone)
                com.deenhustle.app.calendar.CalendarGuardContent(
                    com.deenhustle.app.calendar.GuardUi(
                        settings = com.deenhustle.app.core.calendar.CalendarGuardSettings(enabled = true, calendarId = 1),
                        plusActive = true, hasPermission = true,
                        calendars = listOf(com.deenhustle.app.calendar.PhoneCalendar(1, "Work", "me@work.example")),
                        outcome = com.deenhustle.app.calendar.GuardOutcome(
                            com.deenhustle.app.calendar.GuardStatus.ON,
                            listOf(com.deenhustle.app.core.calendar.Conflict(
                                com.deenhustle.app.core.calendar.PlannedBlock(LocalDate(2026, 12, 1), Prayer.DHUHR, start, start + kotlin.time.Duration.parse("15m")),
                                com.deenhustle.app.core.calendar.CalendarEvent(9, "Quarterly review", start, start + kotlin.time.Duration.parse("30m")),
                            )),
                        ),
                    ),
                )
            },
            "Places" to {
                com.deenhustle.app.places.PlacesContent(
                    com.deenhustle.app.places.PlacesUi(
                        hits = com.deenhustle.app.core.places.PlaceFinder.search(testPlaces, GeoPoint(1.2830, 103.8510)),
                        total = 2, from = GeoPoint(1.2830, 103.8510),
                    ),
                )
            },
            "Plus (member) + Give" to {
                androidx.compose.foundation.layout.Column {
                    com.deenhustle.app.give.GiveCard(testGiveLink) {}
                    com.deenhustle.app.plus.PlusContent(
                        com.deenhustle.app.plus.PlusUi(active = true, kind = com.deenhustle.app.core.plus.PlusKind.SUBSCRIPTION, loading = false),
                    )
                }
            },
            "Sound profiles" to { ProfilesContent(ProfileSettings(enabled = true, schedule = WorkSchedule(enabled = true)), WifiStatus.UNTAGGED, {}, {}, {}, {}, {}) },
            "Phone guide" to { OemGuideScreen(guides.forOem(Oem.SAMSUNG), guides.reviewedOn) },
            "Bottom bar" to { BottomBar(Routes.TODAY) {} },
        )
    }

    private fun label(n: SemanticsNode): String {
        val c = n.config
        val parts = c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(c.getOrNull(SemanticsActions.OnClick)?.label)
        return parts.joinToString(" ").trim()
    }

    private val current = mutableStateOf<(@Composable () -> Unit)?>(null)
    private val scale = mutableFloatStateOf(1f)

    private fun audit(name: String, fontScale: Float, content: @Composable () -> Unit): List<String> {
        current.value = content
        scale.floatValue = fontScale
        compose.waitForIdle()
        val density = context.resources.displayMetrics.density
        val problems = mutableListOf<String>()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes().forEach { n ->
            val l = label(n)
            val wDp = n.size.width / density
            val hDp = n.size.height / density
            if (l.isEmpty()) problems += "$name @${fontScale}x: tappable element with no label (${n.boundsInRoot})"
            // Compose expands every clickable's touch area to the 48dp minimum, so small controls
            // (icon buttons, chips) only need Material's 32dp visual minimum. Full-width rows sit
            // edge-to-edge with their neighbours, so they must be 48dp tall themselves.
            if (wDp < 31.5f || hDp < 31.5f) problems += "$name @${fontScale}x: '$l' is ${wDp.toInt()}×${hDp.toInt()}dp (< 32dp visual)"
            if (wDp >= 200f && hDp < 47.5f) problems += "$name @${fontScale}x: row '$l' is only ${hDp.toInt()}dp tall (< 48dp)"
        }
        return problems
    }

    @Test
    fun everyTappableElementHasALabelAndA48dpTarget() {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale.floatValue)) { DeenHustleTheme { current.value?.invoke() } }
        }
        val problems = screens.flatMap { (name, content) -> listOf(1f, 2f).flatMap { audit(name, it, content) } }
        assertTrue("Accessibility problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
