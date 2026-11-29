package com.deenhustle.app.core.track

/** CSV export of the tracker (FR-10). Produced on-device and handed to the share sheet; no cloud. */
object TrackerCsv {
    const val HEADER = "date,prayer,status,logged_at_utc"

    fun format(logs: Collection<PrayerLog>, qadaOutstanding: Int): String = buildString {
        appendLine(HEADER)
        logs.sortedWith(compareBy({ it.date }, { it.prayer.ordinal })).forEach {
            appendLine("${it.date},${it.prayer.name},${it.status.name},${it.loggedAt}")
        }
        appendLine()
        appendLine("qada_outstanding")
        appendLine(qadaOutstanding)
    }
}
