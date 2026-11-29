package com.deenhustle.app.data

import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.PrayerTimesCalculator
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.TimesSource
import com.deenhustle.app.data.muis.AndroidMuisAssetSource
import com.deenhustle.app.data.muis.MuisAssetSource
import com.deenhustle.app.data.muis.MuisDatasetInfo
import com.deenhustle.app.data.muis.MuisManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrayerTimesRepositoryTest {

    private val calculator = PrayerTimesCalculator()
    private val kualaLumpur = PrayerLocation.Elsewhere(GeoPoint(3.139, 101.6869), TimeZone.of("Asia/Kuala_Lumpur"))

    /** The real bundled assets, read through Android's AssetManager. */
    private fun bundled(dispatcher: TestDispatcher) =
        PrayerTimesRepository(AndroidMuisAssetSource(ApplicationProvider.getApplicationContext()), calculator, dispatcher)

    @Test
    fun singaporeDateInTableUsesMuis29Nov2026() = runTest {
        val day = bundled(StandardTestDispatcher(testScheduler)).getDay(LocalDate(2026, 11, 29))
        assertEquals(TimesSource.MUIS, day.source)
        assertEquals(LocalDateTime(2026, 11, 29, 5, 30), day.subuh)
        assertEquals(LocalDateTime(2026, 11, 29, 6, 52), day.syuruk)
        assertEquals(LocalDateTime(2026, 11, 29, 12, 55), day.zohor)
        assertEquals(LocalDateTime(2026, 11, 29, 16, 18), day.asar)
        assertEquals(LocalDateTime(2026, 11, 29, 18, 55), day.maghrib)
        assertEquals(LocalDateTime(2026, 11, 29, 20, 9), day.isyak)
    }

    @Test
    fun everyBundledSingaporeDayIsMuis() = runTest {
        val repo = bundled(StandardTestDispatcher(testScheduler))
        val days = repo.getRange(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31))
        assertEquals(365, days.size)
        assertTrue(days.all { it.source == TimesSource.MUIS })
    }

    @Test
    fun singaporeDateOutsideTableIsCalculatedInSingaporeTime() = runTest {
        val repo = bundled(StandardTestDispatcher(testScheduler))
        val day = repo.getDay(LocalDate(2027, 2, 15))
        assertEquals(TimesSource.CALCULATED, day.source)
        assertEquals(SingaporeTimeZone, day.timeZone)
        assertEquals(calculator.calculate(LocalDate(2027, 2, 15), GeoPoint.SINGAPORE), day)
        assertNull(repo.datasetInfo(LocalDate(2027, 2, 15)))
    }

    @Test
    fun outsideSingaporeIsAlwaysCalculatedEvenOnMuisDates() = runTest {
        val day = bundled(StandardTestDispatcher(testScheduler)).getDay(LocalDate(2026, 11, 29), kualaLumpur)
        assertEquals(TimesSource.CALCULATED, day.source)
        assertEquals(kualaLumpur.timeZone, day.timeZone)
    }

    @Test
    fun bundledYearsAndProvenance() = runTest {
        val repo = bundled(StandardTestDispatcher(testScheduler))
        assertTrue(2026 in repo.bundledYears())
        val info = repo.datasetInfo(LocalDate(2026, 6, 1))!!
        assertEquals("d_d441e7242e78efc566024dd5b0d9829c", info.datasetId)
        assertEquals(365, info.rows)
    }

    @Test
    fun rangeAcrossYearEndSwitchesFromMuisToCalculated() = runTest {
        val repo = PrayerTimesRepository(FakeAssets(year = 2026), calculator, StandardTestDispatcher(testScheduler))
        val from = LocalDate(2026, 12, 30)
        val to = LocalDate(2027, 1, 2)
        val days = repo.getRange(from, to)
        assertEquals(listOf(from, LocalDate(2026, 12, 31), LocalDate(2027, 1, 1), to), days.map { it.date })
        assertEquals(
            listOf(TimesSource.MUIS, TimesSource.MUIS, TimesSource.CALCULATED, TimesSource.CALCULATED),
            days.map { it.source },
        )
        assertEquals(listOf(LocalDate(2027, 1, 1), to), repo.missingDates(from, to))
    }

    @Test
    fun incompleteBundledYearFailsLoudly() {
        val repo = PrayerTimesRepository(FakeAssets(year = 2026, onlyDates = listOf("2026-12-31")), calculator, Dispatchers.Unconfined)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.getDay(LocalDate(2026, 12, 31)) }
        }
    }

    /** An in-memory bundled [year]: every date of the year, or only [onlyDates] to simulate a bad asset. */
    private class FakeAssets(private val year: Int, private val onlyDates: List<String>? = null) : MuisAssetSource {
        override fun manifest() = MuisManifest(
            source = "test",
            collectionId = "test",
            years = mapOf(year.toString() to MuisDatasetInfo("d_test", fetchedOn = "2026-11-29", rows = 365)),
        )

        override fun timetableJson(year: Int): String? {
            if (year != this.year) return null
            val dates = onlyDates ?: generateSequence(LocalDate(year, 1, 1)) { it.plus(DatePeriod(days = 1)) }
                .takeWhile { it.year == year }
                .map(LocalDate::toString)
                .toList()
            return dates.joinToString(",", "[", "]") { d ->
                """{"date":"$d","subuh":"05:30","syuruk":"06:52","zohor":"12:55","asar":"16:18","maghrib":"18:55","isyak":"20:09"}"""
            }
        }
    }
}
