package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File
import kotlin.time.Instant

class MuisTimetableTest {

    private fun row(date: String, vararg t: String = arrayOf("05:30", "06:52", "12:55", "16:18", "18:55", "20:09")) =
        """{"date":"$date","subuh":"${t[0]}","syuruk":"${t[1]}","zohor":"${t[2]}","asar":"${t[3]}","maghrib":"${t[4]}","isyak":"${t[5]}"}"""

    private fun table(vararg rows: String) = "[" + rows.joinToString(",") + "]"

    @Nested
    inner class Parsing {
        @Test
        fun `parses a row into six Singapore wall-clock times`() {
            val day = MuisTimetable.parse(table(row("2026-11-29")))[LocalDate(2026, 11, 29)]!!
            assertEquals(LocalDateTime(2026, 11, 29, 5, 30), day.subuh)
            assertEquals(LocalDateTime(2026, 11, 29, 20, 9), day.isyak)
            assertEquals(TimesSource.MUIS, day.source)
        }

        @Test
        fun `prayer lookup maps English names to MUIS columns`() {
            val day = MuisTimetable.parse(table(row("2026-11-29")))[LocalDate(2026, 11, 29)]!!
            assertEquals(day.subuh, day[Prayer.FAJR])
            assertEquals(day.syuruk, day[Prayer.SUNRISE])
            assertEquals(day.zohor, day[Prayer.DHUHR])
            assertEquals(day.asar, day[Prayer.ASR])
            assertEquals(day.maghrib, day[Prayer.MAGHRIB])
            assertEquals(day.isyak, day[Prayer.ISHA])
        }

        @Test
        fun `instant uses Singapore offset UTC+8`() {
            val day = MuisTimetable.parse(table(row("2026-11-29")))[LocalDate(2026, 11, 29)]!!
            assertEquals(Instant.parse("2026-11-28T21:30:00Z"), day.instantOf(Prayer.FAJR))
        }

        @Test
        fun `rejects malformed JSON`() {
            assertThrows<MuisTimetableException> { MuisTimetable.parse("not json") }
        }

        @Test
        fun `rejects a row with a missing field`() {
            assertThrows<MuisTimetableException> {
                MuisTimetable.parse("""[{"date":"2026-11-29","subuh":"05:30"}]""")
            }
        }

        @Test
        fun `rejects 12-hour or malformed times`() {
            assertThrows<MuisTimetableException> {
                MuisTimetable.parse(table(row("2026-11-29", "05:30", "06:52", "12:55", "4:18", "18:55", "20:09")))
            }
            assertThrows<MuisTimetableException> {
                MuisTimetable.parse(table(row("2026-11-29", "05:30", "06:52", "12:55", "16:18", "24:00", "20:09")))
            }
        }

        @Test
        fun `rejects times out of order`() {
            assertThrows<MuisTimetableException> {
                MuisTimetable.parse(table(row("2026-11-29", "05:30", "06:52", "12:55", "16:18", "20:09", "18:55")))
            }
        }

        @Test
        fun `rejects a bad date`() {
            assertThrows<MuisTimetableException> { MuisTimetable.parse(table(row("2026-02-30"))) }
        }

        @Test
        fun `rejects duplicate dates`() {
            assertThrows<MuisTimetableException> {
                MuisTimetable.parse(table(row("2026-11-29"), row("2026-11-29")))
            }
        }
    }

    @Nested
    inner class MissingDates {
        private val t = MuisTimetable.parse(table(row("2026-11-28"), row("2026-11-30")))

        @Test
        fun `a date not in the table returns null`() {
            assertNull(t[LocalDate(2026, 11, 29)])
            assertFalse(LocalDate(2026, 11, 29) in t)
        }

        @Test
        fun `range skips missing dates and missingDates reports them`() {
            val from = LocalDate(2026, 11, 27)
            val to = LocalDate(2026, 12, 1)
            assertEquals(listOf(LocalDate(2026, 11, 28), LocalDate(2026, 11, 30)), t.range(from, to).map { it.date })
            assertEquals(
                listOf(LocalDate(2026, 11, 27), LocalDate(2026, 11, 29), LocalDate(2026, 12, 1)),
                t.missingDates(from, to),
            )
        }

        @Test
        fun `reversed range is empty`() {
            assertTrue(t.range(LocalDate(2026, 12, 1), LocalDate(2026, 11, 1)).isEmpty())
        }

        @Test
        fun `expectedYear rejects an incomplete year`() {
            assertThrows<MuisTimetableException> { MuisTimetable.parse(table(row("2026-11-29")), expectedYear = 2026) }
        }

        @Test
        fun `merging years keeps both and rejects overlap`() {
            val a = MuisTimetable.parse(table(row("2026-12-31")))
            val b = MuisTimetable.parse(table(row("2027-01-01")))
            val merged = a + b
            assertEquals(2, merged.range(LocalDate(2026, 12, 31), LocalDate(2027, 1, 1)).size)
            assertThrows<MuisTimetableException> { a + a }
        }
    }

    /** Reads the real bundled asset; see core/build.gradle.kts for the path. */
    @Nested
    inner class Bundled2026 {
        private val table2026: MuisTimetable by lazy {
            val dir = System.getProperty("muis.assets.dir") ?: error("muis.assets.dir not set")
            MuisTimetable.parse(File(dir, "2026.json").readText(), expectedYear = 2026)
        }

        @Test
        fun `has all 365 days of 2026`() {
            assertEquals(365, table2026.size)
            assertEquals(LocalDate(2026, 1, 1), table2026.firstDate)
            assertEquals(LocalDate(2026, 12, 31), table2026.lastDate)
        }

        @Test
        fun `29 Nov 2026 matches MUIS 0530 0652 1255 1618 1855 2009`() {
            val day = table2026[LocalDate(2026, 11, 29)]!!
            val d = LocalDate(2026, 11, 29)
            fun at(h: Int, m: Int) = LocalDateTime(d.year, d.month, d.day, h, m)
            assertEquals(at(5, 30), day.subuh)
            assertEquals(at(6, 52), day.syuruk)
            assertEquals(at(12, 55), day.zohor)
            assertEquals(at(16, 18), day.asar)
            assertEquals(at(18, 55), day.maghrib)
            assertEquals(at(20, 9), day.isyak)
        }
    }
}
