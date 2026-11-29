package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Instant

/** How prayer names are shown (FR-03): English (Fajr…) or Malay (Subuh…), independent of app language. */
enum class NameStyle { ENGLISH, MALAY }

fun Prayer.displayName(style: NameStyle): String = if (style == NameStyle.MALAY) malay else english

/** A span during which [prayer] may be prayed, shown as "Asar ends in 1h 12m". */
data class PrayerWindow(val prayer: Prayer, val start: Instant, val end: Instant) {
    operator fun contains(t: Instant) = t >= start && t < end
    fun progress(now: Instant): Float =
        ((now - start) / (end - start)).toFloat().coerceIn(0f, 1f)
}

/** Where we are in the prayer day at [now]. */
data class PrayerMoment(
    val now: Instant,
    /** The fard window we are in, or null between Syuruk and Zohor. */
    val current: PrayerWindow?,
    val nextPrayer: Prayer,
    val nextAt: Instant,
) {
    val untilNext: Duration get() = nextAt - now
    val untilCurrentEnds: Duration? get() = current?.let { it.end - now }
}

/**
 * Pure prayer-day maths for Today (FR-03).
 *
 * Window ends, as displayed: Subuh → Syuruk, Zohor → Asar, Asar → Maghrib, Maghrib → Isyak,
 * Isyak → next Subuh. These are the outer limits shown for planning, not rulings on preferred
 * times. TODO(asatizah-review): confirm wording/limits (e.g. whether to show Isyak ending at
 * midnight, or Asar's preferred end) before launch.
 */
object PrayerClock {

    fun windows(yesterday: PrayerDay, today: PrayerDay, tomorrow: PrayerDay): List<PrayerWindow> = listOf(
        PrayerWindow(Prayer.ISHA, yesterday.instantOf(Prayer.ISHA), today.instantOf(Prayer.FAJR)),
        PrayerWindow(Prayer.FAJR, today.instantOf(Prayer.FAJR), today.instantOf(Prayer.SUNRISE)),
        PrayerWindow(Prayer.DHUHR, today.instantOf(Prayer.DHUHR), today.instantOf(Prayer.ASR)),
        PrayerWindow(Prayer.ASR, today.instantOf(Prayer.ASR), today.instantOf(Prayer.MAGHRIB)),
        PrayerWindow(Prayer.MAGHRIB, today.instantOf(Prayer.MAGHRIB), today.instantOf(Prayer.ISHA)),
        PrayerWindow(Prayer.ISHA, today.instantOf(Prayer.ISHA), tomorrow.instantOf(Prayer.FAJR)),
    )

    /** [today] must be the local calendar day containing [now]. */
    fun moment(now: Instant, yesterday: PrayerDay, today: PrayerDay, tomorrow: PrayerDay): PrayerMoment {
        val current = windows(yesterday, today, tomorrow).firstOrNull { now in it }
        val next = (listOf(today, tomorrow)).asSequence()
            .flatMap { day -> Prayer.entries.asSequence().filter { it.isFard }.map { it to day.instantOf(it) } }
            .first { (_, at) -> at > now }
        return PrayerMoment(now, current, next.first, next.second)
    }

    /**
     * The prayer to log "now" (Quick Settings tile, widget): the current window's prayer, dated by
     * the day the window STARTED — so Isyak logged at 01:00 belongs to yesterday. Null between
     * Syuruk and Zohor, when no prayer window is open.
     */
    fun loggableNow(moment: PrayerMoment, zone: TimeZone): Pair<Prayer, LocalDate>? =
        moment.current?.let { it.prayer to it.start.toLocalDateTime(zone).date }

    /** The next time anything on screen changes window (any of the six times), for timed refreshes. */
    fun nextBoundary(now: Instant, today: PrayerDay, tomorrow: PrayerDay): Instant =
        (Prayer.entries.map { today.instantOf(it) } + Prayer.entries.map { tomorrow.instantOf(it) }).filter { it > now }.min()
}
