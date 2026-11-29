package com.deenhustle.app.core

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Thrown when a bundled MUIS timetable is malformed. A bad asset must fail loudly, never silently. */
class MuisTimetableException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

/**
 * The official MUIS timetable (FR-01), parsed from `assets/muis/<year>.json`:
 * `[{"date":"2026-11-29","subuh":"05:30","syuruk":"06:52","zohor":"12:55","asar":"16:18","maghrib":"18:55","isyak":"20:09"}, ...]`
 *
 * Lookups for dates outside the table return null; callers decide on the calculated fallback.
 */
class MuisTimetable private constructor(private val days: Map<LocalDate, PrayerDay>) {

    val size: Int get() = days.size
    val firstDate: LocalDate? get() = days.keys.minOrNull()
    val lastDate: LocalDate? get() = days.keys.maxOrNull()

    operator fun get(date: LocalDate): PrayerDay? = days[date]

    operator fun contains(date: LocalDate): Boolean = date in days

    /** Days in [from]..[to] (inclusive) that the table has, in date order. Dates it lacks are skipped. */
    fun range(from: LocalDate, to: LocalDate): List<PrayerDay> = datesBetween(from, to).mapNotNull { days[it] }

    /** Dates in [from]..[to] (inclusive) that the table does not cover. */
    fun missingDates(from: LocalDate, to: LocalDate): List<LocalDate> = datesBetween(from, to).filterNot { it in days }

    /** This table plus [other]; a date present in both must not happen (each year is its own file). */
    operator fun plus(other: MuisTimetable): MuisTimetable {
        val overlap = days.keys intersect other.days.keys
        if (overlap.isNotEmpty()) throw MuisTimetableException("Timetables overlap on ${overlap.sorted().take(3)}")
        return MuisTimetable(days + other.days)
    }

    companion object {
        val EMPTY = MuisTimetable(emptyMap())

        private val json = Json { ignoreUnknownKeys = false }

        /**
         * Parses one year's JSON. With [expectedYear], also requires exactly one row for every
         * date of that year (365 or 366 rows).
         */
        fun parse(text: String, expectedYear: Int? = null): MuisTimetable {
            val rows = try {
                json.decodeFromString<List<MuisRow>>(text)
            } catch (e: SerializationException) {
                throw MuisTimetableException("Malformed MUIS timetable JSON: ${e.message}", e)
            } catch (e: IllegalArgumentException) {
                throw MuisTimetableException("Malformed MUIS timetable JSON: ${e.message}", e)
            }

            val days = LinkedHashMap<LocalDate, PrayerDay>(rows.size)
            for (row in rows) {
                val day = row.toPrayerDay()
                if (days.put(day.date, day) != null) throw MuisTimetableException("Duplicate date ${day.date}")
            }

            if (expectedYear != null) {
                val start = LocalDate(expectedYear, 1, 1)
                val end = LocalDate(expectedYear, 12, 31)
                val expected = datesBetween(start, end)
                val missing = expected.filterNot { it in days }
                val stray = days.keys.filterNot { it.year == expectedYear }
                if (missing.isNotEmpty() || stray.isNotEmpty()) {
                    throw MuisTimetableException(
                        "Timetable for $expectedYear incomplete: ${days.size}/${expected.size} rows, " +
                            "missing=${missing.take(5)}, other years=${stray.take(5)}",
                    )
                }
            }
            return MuisTimetable(days)
        }

        private fun datesBetween(from: LocalDate, to: LocalDate): List<LocalDate> {
            if (from > to) return emptyList()
            val out = ArrayList<LocalDate>()
            var d = from
            while (d <= to) {
                out += d
                d = d.plus(DatePeriod(days = 1))
            }
            return out
        }
    }
}

@Serializable
private data class MuisRow(
    val date: String,
    val subuh: String,
    val syuruk: String,
    val zohor: String,
    val asar: String,
    val maghrib: String,
    val isyak: String,
) {
    fun toPrayerDay(): PrayerDay {
        val day = try {
            LocalDate.parse(date)
        } catch (e: IllegalArgumentException) {
            throw MuisTimetableException("Bad date '$date'", e)
        }
        fun at(field: String, value: String) = day.atTime(parseTime(day, field, value))
        return try {
            PrayerDay(
                date = day,
                subuh = at("subuh", subuh),
                syuruk = at("syuruk", syuruk),
                zohor = at("zohor", zohor),
                asar = at("asar", asar),
                maghrib = at("maghrib", maghrib),
                isyak = at("isyak", isyak),
                source = TimesSource.MUIS,
            )
        } catch (e: MuisTimetableException) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw MuisTimetableException("Invalid row for $day: ${e.message}", e)
        }
    }

    private fun parseTime(day: LocalDate, field: String, value: String): LocalTime {
        if (!HHMM_24.matches(value)) throw MuisTimetableException("$day $field: expected HH:MM 24-hour, got '$value'")
        val (h, m) = value.split(":").map(String::toInt)
        return LocalTime(h, m)
    }
}

private val HHMM_24 = Regex("([01]\\d|2[0-3]):[0-5]\\d")
