package com.deenhustle.app.core

import kotlinx.datetime.TimeZone

/** Where the user wants times for. Chosen in onboarding (manual Singapore default, or one-time GPS). */
sealed interface PrayerLocation {
    val point: GeoPoint
    val timeZone: TimeZone

    /** Singapore: MUIS timetable whenever it has the date. */
    data object Singapore : PrayerLocation {
        override val point: GeoPoint = GeoPoint.SINGAPORE
        override val timeZone: TimeZone = SingaporeTimeZone
    }

    /**
     * Anywhere else: always calculated. Deciding whether a GPS fix is inside Singapore (and so
     * should become [Singapore]) happens in onboarding (Prompt 4), not here.
     */
    data class Elsewhere(override val point: GeoPoint, override val timeZone: TimeZone) : PrayerLocation
}
