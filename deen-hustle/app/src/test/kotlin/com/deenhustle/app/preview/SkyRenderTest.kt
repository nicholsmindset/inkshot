package com.deenhustle.app.preview

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerClock
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.today.TodayContent
import com.deenhustle.app.today.TodayRow
import com.deenhustle.app.today.TodayState
import com.deenhustle.app.ui.theme.DeenHustleTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Dev-only renders of Today at six times of day; runs only with -PdhRenderDir=… (never in CI). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp-xxhdpi")
class SkyRenderTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val table by lazy { MuisTimetable.parse(context.assets.open("muis/2026.json").bufferedReader().readText(), 2026) }

    private fun state(h: Int, min: Int): TodayState {
        val date = LocalDate(2026, 11, 29)
        val now = LocalDateTime(2026, 11, 29, h, min).toInstant(SingaporeTimeZone)
        val t = table[date]!!
        val m = PrayerClock.moment(now, table[LocalDate(2026, 11, 28)]!!, t, table[LocalDate(2026, 11, 30)]!!)
        val rows = Prayer.entries.map { p -> TodayRow(p, t.instantOf(p), if (p.isFard) AlertMode.SOUND else null, p.isFard, m.current?.prayer == p) }
        return TodayState(date, HijriCalendar.from(date), SingaporeTimeZone, NameStyle.MALAY, m, t, rows, PrayerLocation.Singapore, null)
    }

    private fun go(n: String, dark: Boolean, h: Int, m: Int) {
        val dir = System.getProperty("dh.render.dir")
        assumeTrue(dir != null)
        val s = state(h, m)
        compose.setContent { DeenHustleTheme(darkTheme = dark) { TodayContent(s, false, onOpenHealth = {}, onCycleMode = {}) } }
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(dir!!, "${n}_${if (dark) "dark" else "light"}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun subuh() = go("subuh", true, 5, 45)
    @Test fun syuruk() = go("syuruk", false, 8, 10)
    @Test fun zohor() = go("zohor", false, 13, 30)
    @Test fun asar() = go("asar", true, 16, 41)
    @Test fun maghrib() = go("maghrib", true, 19, 10)
    @Test fun isyak() = go("isyak", true, 21, 30)
}
