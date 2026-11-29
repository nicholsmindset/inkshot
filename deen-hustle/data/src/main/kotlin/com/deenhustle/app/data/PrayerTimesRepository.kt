package com.deenhustle.app.data

import com.deenhustle.app.core.MuisTimetable
import com.deenhustle.app.core.PrayerDay
import com.deenhustle.app.data.muis.MuisAssetSource
import com.deenhustle.app.data.muis.MuisDatasetInfo
import com.deenhustle.app.data.muis.MuisManifest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Prayer times for Singapore (FR-01). Source of truth is the bundled MUIS timetable; every day it
 * returns has `source = MUIS`.
 *
 * Dates outside the bundled years return null from [getDay] and are skipped by [getRange] (see
 * [missingDates]). The adhan-kotlin fallback (`source = CALCULATED`) is added in Prompt 2 (FR-02).
 */
@Singleton
class PrayerTimesRepository internal constructor(
    private val assets: MuisAssetSource,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(assets: MuisAssetSource) : this(assets, Dispatchers.IO)

    private val mutex = Mutex()
    private var loaded: Loaded? = null

    suspend fun getDay(date: LocalDate): PrayerDay? = load().timetable[date]

    /** Days in [from]..[to] inclusive, in date order. Dates without MUIS data are skipped. */
    suspend fun getRange(from: LocalDate, to: LocalDate): List<PrayerDay> = load().timetable.range(from, to)

    /** Dates in [from]..[to] inclusive that the bundled MUIS data does not cover. */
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
