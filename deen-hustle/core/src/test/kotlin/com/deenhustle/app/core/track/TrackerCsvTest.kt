package com.deenhustle.app.core.track

import com.deenhustle.app.core.Prayer
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Instant

class TrackerCsvTest {
    @Test
    fun `rows are sorted by date then prayer order and qada is appended`() {
        val t = Instant.parse("2026-11-29T10:00:00Z")
        val csv = TrackerCsv.format(
            listOf(
                PrayerLog(LocalDate(2026, 11, 29), Prayer.ISHA, PrayerStatus.MOSQUE, t),
                PrayerLog(LocalDate(2026, 11, 28), Prayer.ASR, PrayerStatus.LATE, t),
                PrayerLog(LocalDate(2026, 11, 29), Prayer.FAJR, PrayerStatus.ON_TIME, t),
            ),
            qadaOutstanding = 3,
        )
        assertEquals(
            """
            date,prayer,status,logged_at_utc
            2026-11-28,ASR,LATE,2026-11-29T10:00:00Z
            2026-11-29,FAJR,ON_TIME,2026-11-29T10:00:00Z
            2026-11-29,ISHA,MOSQUE,2026-11-29T10:00:00Z

            qada_outstanding
            3

            """.trimIndent(),
            csv,
        )
    }
}
