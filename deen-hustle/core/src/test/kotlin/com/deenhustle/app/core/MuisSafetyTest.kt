package com.deenhustle.app.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File

/**
 * FR-02 CI gate for the calculated fallback (owner decision 2026-11-29, see CLAUDE.md #1):
 * on every MUIS row of every year we hold (2026 bundled asset; 2024–2025 test fixtures), the calculated time (with precaution) must be
 *  - NEVER EARLIER than MUIS for start times (Subuh, Zohor, Asar, Maghrib, Isyak), and at most
 *    [MAX_LATE_MINUTES] later (Maghrib [MAX_LATE_MAGHRIB_MINUTES], Asar [MAX_LATE_ASR_MINUTES]);
 *  - NEVER LATER than MUIS for Syuruk (end of the Subuh window), and at most [MAX_SYURUK_EARLY_MINUTES] earlier.
 *
 * Do not widen these bounds or skip dates to make this pass — fix the calculator instead.
 * Writes the per-prayer distribution to build/reports/muis-safety-<year>.md.
 */
class MuisSafetyTest {

    private val calculator = PrayerTimesCalculator() // the configuration the app ships
    private val muisDir = File(System.getProperty("muis.assets.dir") ?: error("muis.assets.dir not set"))

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = [2024, 2025, 2026])
    fun `calculated times are never early and Syuruk is never late, on every day`(year: Int) {
        val table = MuisTimetable.parse(muisJson(year), expectedYear = year)
        val days = table.range(LocalDate(year, 1, 1), LocalDate(year, 12, 31))

        val diffs = Prayer.entries.associateWith { mutableListOf<Pair<LocalDate, Long>>() }
        for (muis in days) {
            val calc = calculator.calculate(muis.date, GeoPoint.SINGAPORE)
            for (p in Prayer.entries) {
                val d = (calc[p].toInstant(SingaporeTimeZone) - muis[p].toInstant(SingaporeTimeZone)).inWholeMinutes
                diffs.getValue(p) += muis.date to d
            }
        }

        val violations = diffs.flatMap { (p, list) ->
            list.filterNot { (_, d) -> allowed(p, d) }.map { (date, d) -> "$date ${p.malay} ${if (d > 0) "+" else ""}$d min" }
        }

        val report = buildString {
            appendLine("# MUIS safety $year — calculated (with precaution) minus MUIS, minutes")
            appendLine()
            appendLine("| Prayer | Rule | Distribution (minutes: days) | Violations |")
            appendLine("|---|---|---|---|")
            for (p in Prayer.entries) {
                val dist = diffs.getValue(p).groupingBy { it.second }.eachCount().toSortedMap()
                    .entries.joinToString(", ") { "${if (it.key > 0) "+" else ""}${it.key}: ${it.value}" }
                val rule = if (p == Prayer.SUNRISE) "−$MAX_SYURUK_EARLY_MINUTES..0" else "0..+${maxLate(p)}"
                appendLine("| ${p.malay} | $rule | $dist | ${diffs.getValue(p).count { !allowed(p, it.second) }} |")
            }
        }
        File("build/reports").apply { mkdirs() }.resolve("muis-safety-$year.md").writeText(report)
        println(report)

        assertTrue(violations.isEmpty(), "Safety violations (${violations.size}):\n" + violations.take(30).joinToString("\n"))
    }

    /** Bundled years come from the app assets; past years from test fixtures. */
    private fun muisJson(year: Int): String {
        val bundled = File(muisDir, "$year.json")
        if (bundled.exists()) return bundled.readText()
        val fixture = javaClass.getResource("/muis-history/$year.json") ?: error("No MUIS data for $year")
        return fixture.readText()
    }

    private fun allowed(p: Prayer, diff: Long): Boolean =
        if (p == Prayer.SUNRISE) diff in -MAX_SYURUK_EARLY_MINUTES..0 else diff in 0..maxLate(p)

    private fun maxLate(p: Prayer): Long = when (p) {
        Prayer.ASR -> MAX_LATE_ASR_MINUTES
        Prayer.MAGHRIB -> MAX_LATE_MAGHRIB_MINUTES
        else -> MAX_LATE_MINUTES
    }

    private companion object {
        // Late limits follow from the precaution margins (+1, or +2 for Maghrib/Asar) on top of the
        // raw model's ±1 min (Asar +2) spread. Never early is the safety property; never relax it.
        const val MAX_LATE_MINUTES = 2L
        const val MAX_LATE_MAGHRIB_MINUTES = 3L
        const val MAX_LATE_ASR_MINUTES = 4L
        const val MAX_SYURUK_EARLY_MINUTES = 2L
    }
}
