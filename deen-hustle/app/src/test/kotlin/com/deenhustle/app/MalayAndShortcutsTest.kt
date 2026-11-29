package com.deenhustle.app

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
import com.deenhustle.app.core.device.Oem
import com.deenhustle.app.core.device.OemGuides
import com.deenhustle.app.core.track.StreakSummary
import com.deenhustle.app.oem.OemGuideScreen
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** FR-13: every screen readable in Malay; shortcuts parse. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "ms")
class MalayAndShortcutsTest {

    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val today = LocalDate(2026, 11, 29)

    @Test
    fun todayIsInMalay() {
        val table = MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026)
        val t = table[today]!!
        val now = LocalDateTime(2026, 11, 29, 17, 43).toInstant(SingaporeTimeZone)
        val moment = PrayerClock.moment(now, table[LocalDate(2026, 11, 28)]!!, t, table[LocalDate(2026, 11, 30)]!!)
        val rows = Prayer.entries.map { p -> TodayRow(p, t.instantOf(p), if (p.isFard) AlertMode.SOUND else null, p.isFard, p == Prayer.ASR) }
        val state = TodayState(today, HijriCalendar.from(today), SingaporeTimeZone, NameStyle.MALAY, moment, t, rows, PrayerLocation.Singapore, null)
        compose.setContent { DeenHustleTheme { TodayContent(state, needsAttention = true, onOpenHealth = {}, onCycleMode = {}) } }
        compose.onNodeWithText("Solat seterusnya", useUnmergedTree = true).assertIsDisplayed() // inside the card, read as one sentence
        compose.onNodeWithText("Asar berakhir dalam 1 jam 12 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Dikira").assertIsDisplayed()
        compose.onNodeWithText("Azan mungkin tidak berbunyi", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Waktu hari ini").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Isyak").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trackIsInMalay() {
        val s = TrackState(today, (6 downTo 0).map { today.minus(DatePeriod(days = it)) }, emptyMap(), YearMonth.of(today), emptyMap(),
            StreakSummary(0, 0, null, true), 0, false, false, NameStyle.MALAY)
        compose.setContent { DeenHustleTheme { TrackContent(s, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Setiap solat ialah permulaan baharu.").assertIsDisplayed()
        compose.onNodeWithText("Minggu ini").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Eksport ke CSV").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun bottomBarIsInMalay() {
        compose.setContent { DeenHustleTheme { BottomBar(Routes.TODAY) {} } }
        listOf("Hari Ini", "Jejak", "Kiblat", "Penggera", "Lagi").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun phoneGuideIsInMalay() {
        val guides = OemGuides.parse(context.assets.open("oem_guides.json").bufferedReader().readText())
        compose.setContent { DeenHustleTheme { OemGuideScreen(guides.forOem(Oem.XIAOMI), guides.reviewedOn) } }
        compose.onNodeWithText("Xiaomi / Redmi / POCO: benarkan penggera latar belakang").assertIsDisplayed()
        compose.onNodeWithText("Hidupkan Autostart").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pilih: No restrictions").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun everyEnglishStringHasAMalayTranslation() {
        for (module in listOf(".", "../alarms")) {
            val en = keys(File("$module/src/main/res/values/strings.xml"), skipUntranslatable = true)
            val ms = keys(File("$module/src/main/res/values-ms/strings.xml"), skipUntranslatable = false)
            assertEquals("Missing Malay strings in $module: ${en - ms}", emptySet<String>(), en - ms)
        }
    }

    private fun keys(file: File, skipUntranslatable: Boolean): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val out = mutableSetOf<String>()
        for (tag in listOf("string", "plurals")) {
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as org.w3c.dom.Element
                if (skipUntranslatable && e.getAttribute("translatable") == "false") continue
                out += e.getAttribute("name")
            }
        }
        return out
    }

    @Test
    fun shortcutsParse() {
        fun intent(uri: String) = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        assertEquals(DeepLink.QIBLA, DeepLink.from(intent("deenhustle://qibla")))
        assertEquals(DeepLink.LOG_PRAYER, DeepLink.from(intent("deenhustle://log")))
        assertEquals(DeepLink.TEST_ADHAN, DeepLink.from(intent("deenhustle://test-adhan")))
        assertNull(DeepLink.from(intent("https://example.com/qibla")))
        assertNull(DeepLink.from(intent("deenhustle://unknown")))
        assertNull(DeepLink.from(null))
    }

    @Test
    fun shortcutsXmlTargetsTheFinalPackage() {
        val xml = File("src/main/res/xml/shortcuts.xml").readText()
        assertTrue(xml.contains("android:targetPackage=\"com.deenhustle.app\""))
        assertEquals(3, Regex("<shortcut ").findAll(xml).count())
    }
}
