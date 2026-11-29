package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Instant

/** Where a day's times came from. CALCULATED days must be labelled "Calculated" in the UI. */
enum class TimesSource { MUIS, CALCULATED }

/**
 * The six times for one civil day, as wall-clock times in [timeZone] (Asia/Singapore for MUIS days;
 * the location's own zone for days calculated elsewhere).
 * Invariant: every time falls on [date] and Subuh < Syuruk < Zohor < Asar < Maghrib < Isyak.
 */
data class PrayerDay(
    val date: LocalDate,
    val subuh: LocalDateTime,
    val syuruk: LocalDateTime,
    val zohor: LocalDateTime,
    val asar: LocalDateTime,
    val maghrib: LocalDateTime,
    val isyak: LocalDateTime,
    val source: TimesSource,
    val timeZone: TimeZone = SingaporeTimeZone,
) {
    init {
        val times = listOf(subuh, syuruk, zohor, asar, maghrib, isyak)
        require(times.all { it.date == date }) { "All times must fall on $date: $times" }
        require(times.zipWithNext().all { (a, b) -> a < b }) { "Times must be strictly ascending on $date: $times" }
    }

    operator fun get(prayer: Prayer): LocalDateTime = when (prayer) {
        Prayer.FAJR -> subuh
        Prayer.SUNRISE -> syuruk
        Prayer.DHUHR -> zohor
        Prayer.ASR -> asar
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isyak
    }

    /** The absolute moment of [prayer], for scheduling alarms. */
    fun instantOf(prayer: Prayer): Instant = get(prayer).toInstant(timeZone)
}
