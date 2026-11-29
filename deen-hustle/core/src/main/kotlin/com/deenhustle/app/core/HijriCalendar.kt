package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

data class HijriDate(val year: Int, val month: Int, val day: Int) {
    init {
        require(month in 1..12) { "month $month" }
        require(day in 1..30) { "day $day" }
    }

    fun format(style: NameStyle): String = when (style) {
        NameStyle.ENGLISH -> "$day ${HijriCalendar.MONTHS_EN[month - 1]} $year AH"
        NameStyle.MALAY -> "$day ${HijriCalendar.MONTHS_MS[month - 1]} $year H"
    }
}

/**
 * Hijri date for display (FR-03). Uses the Umm al-Qura calendar (java.time `HijrahDate`), which
 * can differ by a day from MUIS's announced dates; the UI says so, and MUIS overrides for Ramadan
 * and Syawal come in Ramadan mode (v2 Prompt 11). JVM-only for now — swap for a KMP implementation
 * if `:core` goes multiplatform.
 */
object HijriCalendar {
    val MONTHS_EN = listOf(
        "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah",
    )

    // Malay spellings as used in Singapore. TODO(ms-review): confirm against MUIS usage.
    val MONTHS_MS = listOf(
        "Muharam", "Safar", "Rabiulawal", "Rabiulakhir", "Jamadilawal", "Jamadilakhir",
        "Rejab", "Syaaban", "Ramadan", "Syawal", "Zulkaedah", "Zulhijah",
    )

    fun from(date: LocalDate): HijriDate {
        val h = HijrahDate.from(date.toJavaLocalDate())
        return HijriDate(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    }
}
