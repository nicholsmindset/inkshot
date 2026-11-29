package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/**
 * FR-02 parity: the fallback calculator must reproduce every MUIS row exactly, to the minute,
 * for the Singapore reference point. NON-NEGOTIABLE: never loosen this test (no tolerance, no
 * skipped dates). A mismatch means the calculator configuration is wrong — report the pattern
 * and fix the configuration with approval.
 *
 * Writes a mismatch table to build/reports/muis-parity.md on every run.
 */
class MuisParityTest {

    private val calculator = PrayerTimesCalculator()
    private val muisDir = File(System.getProperty("muis.assets.dir") ?: error("muis.assets.dir not set"))

    @Test
    fun `calculator matches MUIS 2026 on every day and every prayer`() {
        val year = 2026
        val table = MuisTimetable.parse(File(muisDir, "$year.json").readText(), expectedYear = year)
        val dates = table.range(LocalDate(year, 1, 1), LocalDate(year, 12, 31))

        val mismatches = dates.flatMap { muis ->
            val calc = calculator.calculate(muis.date, GeoPoint.SINGAPORE)
            Prayer.entries.mapNotNull { p ->
                val diffMinutes = (calc[p].toInstant(SingaporeTimeZone) - muis[p].toInstant(SingaporeTimeZone))
                    .inWholeMinutes
                if (diffMinutes == 0L) null else Mismatch(muis.date, p, muis[p].time.toString(), calc[p].time.toString(), diffMinutes)
            }
        }
        val matchingDays = dates.size - mismatches.map { it.date }.distinct().size

        val report = buildReport(year, dates.size, matchingDays, mismatches)
        File("build/reports").apply { mkdirs() }.resolve("muis-parity.md").writeText(report)
        println(report)

        assertEquals(dates.size, matchingDays, "MUIS parity: $matchingDays/${dates.size} days exact. See build/reports/muis-parity.md")
    }

    private data class Mismatch(val date: LocalDate, val prayer: Prayer, val muis: String, val calc: String, val diff: Long)

    private fun buildReport(year: Int, days: Int, matchingDays: Int, mismatches: List<Mismatch>): String = buildString {
        appendLine("# MUIS parity $year — $matchingDays/$days days exact")
        appendLine()
        appendLine("Location ${GeoPoint.SINGAPORE}, method SINGAPORE (Fajr 20°, Isha 18°, Dhuhr +1), Shafi'i Asr, rounding UP.")
        appendLine()
        if (mismatches.isEmpty()) return@buildString
        appendLine("## Summary by prayer (calc − MUIS, minutes)")
        appendLine()
        appendLine("| Prayer | Mismatched days | Diffs (minutes: count) | First | Last |")
        appendLine("|---|---|---|---|---|")
        for ((prayer, ms) in mismatches.groupBy { it.prayer }.toSortedMap()) {
            val diffs = ms.groupingBy { it.diff }.eachCount().toSortedMap().entries.joinToString(", ") { "${if (it.key > 0) "+" else ""}${it.key}: ${it.value}" }
            appendLine("| ${prayer.malay} | ${ms.size} | $diffs | ${ms.first().date} | ${ms.last().date} |")
        }
        appendLine()
        appendLine("## Every mismatch")
        appendLine()
        appendLine("| Date | Prayer | MUIS | Calculated | Diff |")
        appendLine("|---|---|---|---|---|")
        for (m in mismatches) appendLine("| ${m.date} | ${m.prayer.malay} | ${m.muis} | ${m.calc} | ${if (m.diff > 0) "+" else ""}${m.diff} |")
    }
}
