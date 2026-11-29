package com.deenhustle.app.core.ramadan

import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.PrayerDay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Ramadan mode (v2 Prompt 11): AUTO follows the calendar; ON/OFF force it. */
@Serializable
enum class RamadanMode { AUTO, ON, OFF }

/** Where a Ramadan date came from, shown to the user. */
@Serializable
enum class RamadanSource { USER, MUIS_ANNOUNCED, UMM_AL_QURA }

/** One Ramadan's dates: the first day and its length (29 or 30). */
@Serializable
data class RamadanDates(val hijriYear: Int, val firstDay: LocalDate, val days: Int) {
    init {
        require(days == 29 || days == 30) { "Ramadan has 29 or 30 days, not $days" }
    }

    val lastDay: LocalDate get() = firstDay.plus(DatePeriod(days = days - 1))
    operator fun contains(date: LocalDate) = date >= firstDay && date <= lastDay
    fun dayNumber(date: LocalDate) = firstDay.daysUntil(date) + 1
}

/**
 * `content/ramadan.json`. [announced] holds MUIS-announced dates, added only when MUIS announces them —
 * never guessed. [imsakMinutesBeforeSubuh]: TODO(asatizah-review), confirm against MUIS's Ramadan timetable.
 */
@Serializable
data class RamadanContent(
    val source: String,
    val reviewedOn: String,
    val imsakMinutesBeforeSubuh: Int = 10,
    val announced: List<AnnouncedRamadan> = emptyList(),
) {
    init {
        require(imsakMinutesBeforeSubuh in 0..20) { "imsak offset out of range" }
    }

    companion object {
        val DEFAULT = RamadanContent(source = "built-in defaults", reviewedOn = "", imsakMinutesBeforeSubuh = 10)

        fun parse(text: String): RamadanContent = Json { ignoreUnknownKeys = true }.decodeFromString<RamadanContent>(text).also { c ->
            require(c.source.isNotBlank()) { "ramadan.json needs a source" }
            c.announced.forEach { require(it.source.isNotBlank()) { "announced Ramadan ${it.dates.hijriYear} needs a source" } }
        }
    }
}

/** A MUIS announcement, with where it was published. */
@Serializable
data class AnnouncedRamadan(val dates: RamadanDates, val source: String)

/** Persisted with the alarm settings (device-protected), because the Tarawih reminder is scheduled from it. */
@Serializable
data class RamadanSettings(
    val mode: RamadanMode = RamadanMode.AUTO,
    /** The user's own dates (e.g. as announced by MUIS this year). Wins over everything else. */
    val userDates: RamadanDates? = null,
    val tarawihReminder: Boolean = false,
    val tarawihMinutesAfterIsha: Int = 20,
) {
    init {
        require(tarawihMinutesAfterIsha in 0..90) { "tarawih offset out of range" }
    }
}

/** Today is day [dayNumber] of Ramadan [hijriYear] according to [source]. */
data class RamadanDay(val hijriYear: Int, val dayNumber: Int, val source: RamadanSource)

object RamadanCalendar {
    /**
     * Is [date] in Ramadan? Priority: the user's dates → MUIS-announced dates → Umm al-Qura.
     * If an override exists for this Hijri year, it is authoritative: a date outside it is NOT Ramadan,
     * even if Umm al-Qura says otherwise (that is the point of the MUIS override).
     */
    fun dayOf(date: LocalDate, settings: RamadanSettings, content: RamadanContent): RamadanDay? {
        val hijri = HijriCalendar.from(date)
        val overrides = listOfNotNull(settings.userDates?.let { it to RamadanSource.USER }) +
            content.announced.map { it.dates to RamadanSource.MUIS_ANNOUNCED }
        overrides.firstOrNull { (d, _) -> date in d }?.let { (d, src) -> return RamadanDay(d.hijriYear, d.dayNumber(date), src) }
        if (hijri.month != 9) return null
        // Umm al-Qura says Ramadan, but an override exists for this year and doesn't include the date → not Ramadan.
        if (overrides.any { it.first.hijriYear == hijri.year }) return null
        return RamadanDay(hijri.year, hijri.day, RamadanSource.UMM_AL_QURA)
    }

    /** Whether the Ramadan UI shows on [date]. */
    fun active(date: LocalDate, settings: RamadanSettings, content: RamadanContent): Boolean = when (settings.mode) {
        RamadanMode.OFF -> false
        RamadanMode.ON -> true
        RamadanMode.AUTO -> dayOf(date, settings, content) != null
    }

    /** The Ramadan containing [today], or else the next one, as resolved by [dayOf] (whatever source decides it). */
    fun currentOrNext(today: LocalDate, settings: RamadanSettings, content: RamadanContent): Pair<RamadanDates, RamadanSource>? {
        var d = today
        val first = dayOf(today, settings, content)?.let { today.plus(DatePeriod(days = -(it.dayNumber - 1))) } ?: run {
            var found: LocalDate? = null
            repeat(400) {
                if (found == null) {
                    if (dayOf(d, settings, content)?.dayNumber == 1) found = d
                    d = d.plus(DatePeriod(days = 1))
                }
            }
            found
        } ?: return null
        val day1 = dayOf(first, settings, content) ?: return null
        var len = 0
        while (len < 30 && dayOf(first.plus(DatePeriod(days = len)), settings, content) != null) len++
        if (len < 29) return null // calendar data incomplete; never show a bogus length
        return RamadanDates(day1.hijriYear, first, len) to day1.source
    }

    /** Umm al-Qura's first day of Ramadan for the Hijri year containing/after [near] — a starting point for the override picker. */
    fun ummAlQuraStart(near: LocalDate): LocalDate {
        var d = near
        repeat(400) {
            val h = HijriCalendar.from(d)
            if (h.month == 9 && h.day == 1) return d
            d = d.plus(DatePeriod(days = 1))
        }
        return near
    }
}

/** What the Ramadan countdown is counting to. */
enum class RamadanTarget { IMSAK, IFTAR }

data class RamadanTimes(val imsak: Instant, val subuh: Instant, val iftar: Instant)

object RamadanClock {
    /** Imsak = Subuh − offset (a precaution before dawn); Iftar = Maghrib. */
    fun times(day: PrayerDay, content: RamadanContent): RamadanTimes {
        val subuh = day.instantOf(Prayer.FAJR)
        return RamadanTimes(subuh - content.imsakMinutesBeforeSubuh.minutes, subuh, day.instantOf(Prayer.MAGHRIB))
    }

    /** Before Imsak → Imsak today; until Maghrib → Iftar today; after → Imsak tomorrow. */
    fun next(now: Instant, today: PrayerDay, tomorrow: PrayerDay, content: RamadanContent): Pair<RamadanTarget, Instant> {
        val t = times(today, content)
        return when {
            now < t.imsak -> RamadanTarget.IMSAK to t.imsak
            now < t.iftar -> RamadanTarget.IFTAR to t.iftar
            else -> RamadanTarget.IMSAK to times(tomorrow, content).imsak
        }
    }
}

/** The user's own fasting record (v2 Prompt 11). Neutral; copy never judges. */
enum class FastStatus { FASTED, NOT_FASTED }
