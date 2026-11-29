package com.deenhustle.app.data

import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.core.PrayerTimesCalculator
import com.deenhustle.app.data.muis.MuisAssetSource
import com.deenhustle.app.data.muis.MuisDatasetInfo
import com.deenhustle.app.data.muis.MuisManifest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Prayer times (FR-01, FR-02). The rule:
 *  - location is [PrayerLocation.Singapore] AND the bundled MUIS table has the date → MUIS (`source = MUIS`);
 *  - otherwise → calculated by [PrayerTimesCalculator] (`source = CALCULATED`, shown as "Calculated").
 */
@Singleton
class PrayerTimesRepository internal constructor(
    private val assets: MuisAssetSource,
    private val calculator: PrayerTimesCalculator,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(assets: MuisAssetSource, calculator: PrayerTimesCalculator) : this(assets, calculator, Dispatchers.IO)

    private val mutex = Mutex()
    private var loaded: Loaded? = null

    suspend fun getDay(date: LocalDate, location: PrayerLocation = PrayerLocation.Singapore): PrayerDay {
        if (location is PrayerLocation.Singapore) load().timetable[date]?.let { return it }
        return calculator.calculate(date, location.point, location.timeZone)
    }

    /** Every day in [from]..[to] inclusive, in date order; MUIS where available, else calculated. */
    suspend fun getRange(
        from: LocalDate,
        to: LocalDate,
        location: PrayerLocation = PrayerLocation.Singapore,
    ): List<PrayerDay> {
        val out = ArrayList<PrayerDay>()
        var d = from
        while (d <= to) {
            out += getDay(d, location)
            d = d.plus(DatePeriod(days = 1))
        }
        return out
    }

    /** Dates in [from]..[to] inclusive that the bundled MUIS data does not cover (they will be calculated). */
    suspend fun missingDates(from: LocalDate, to: LocalDate): List<LocalDate> =
        load().timetable.missingDates(from, to)

    /** Provenance for the year containing [date], or null if that year is not bundled. */
    suspend fun datasetInfo(date: LocalDate): MuisDatasetInfo? = load().manifest.years[date.year.toString()]

    suspend fun bundledYears(): List<Int> = load().manifest.years.keys.map(String::toInt).sorted()

    private suspend fun load(): Loaded = loaded ?: mutex.withLock {
        loaded ?: withContext(ioDispatcher) { readAll() }.also { loaded = it }
    }

    private fun readAll(): Loaded {
        val manifest = assets.manifest()
        val timetable = manifest.years.keys.map(String::toInt).sorted().fold(MuisTimetable.EMPTY) { acc, year ->
            val text = assets.timetableJson(year) ?: error("Manifest lists $year but assets/muis/$year.json is missing")
            acc + MuisTimetable.parse(text, expectedYear = year)
        }
        return Loaded(manifest, timetable)
    }

    private class Loaded(val manifest: MuisManifest, val timetable: MuisTimetable)
}
