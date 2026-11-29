package com.deenhustle.app.ui

import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.displayName
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant

/** Display-only formatting. Time maths stays in kotlinx-datetime (CLAUDE.md). */
object Format {
    fun time(instant: Instant, zone: TimeZone): String =
        instant.toLocalDateTime(zone).let { "%02d:%02d".format(it.hour, it.minute) }

    fun time(millis: Long, zone: TimeZone): String = time(Instant.fromEpochMilliseconds(millis), zone)

    /** "Mon 30 Nov" in the user's language, from an ISO date. */
    fun day(isoDate: String, locale: Locale = Locale.getDefault()): String =
        java.time.LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("EEE d MMM", locale))

    fun dayAndTime(instant: Instant, zone: TimeZone): String {
        val local = instant.toLocalDateTime(zone)
        return "${day(local.date.toString())} ${time(instant, zone)}"
    }

    fun prayerName(name: String?, style: NameStyle): String =
        name?.let { runCatching { Prayer.valueOf(it) }.getOrNull() }?.displayName(style) ?: name.orEmpty()
}
