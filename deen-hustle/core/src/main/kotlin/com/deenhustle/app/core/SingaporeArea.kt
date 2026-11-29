package com.deenhustle.app.core

/**
 * Is a location fix in Singapore (→ MUIS times) or not (→ calculated)? Used once, after the
 * optional one-time GPS fix in onboarding; the user can always override with "Singapore".
 *
 * A coarse outline (~20 vertices) of mainland Singapore plus Jurong Island, Sentosa and the
 * southern islands, Pulau Ubin and Pulau Tekong. Along the Johor Strait it follows the middle of
 * the strait, so Johor Bahru is outside. Accuracy is a few hundred metres at the border — fine for
 * choosing a timetable, and the result is always shown to the user to confirm.
 */
object SingaporeArea {
    // (latitude, longitude), clockwise from Tuas.
    private val OUTLINE = listOf(
        1.3480 to 103.6330, // Tuas, Second Link
        1.4300 to 103.6750, // Lim Chu Kang
        1.4470 to 103.7280, // Kranji / Sungei Buloh
        1.4520 to 103.7690, // Woodlands, Causeway (JB customs ~1.463)
        1.4540 to 103.7900, // Woodlands Waterfront
        1.4660 to 103.8350, // Sembawang
        1.4350 to 103.8700, // Seletar
        1.4260 to 103.9500, // Pulau Ubin (north)
        1.4380 to 104.0400, // Pulau Tekong (north)
        1.4120 to 104.0950, // Pulau Tekong (east)
        1.3300 to 104.0400, // Changi (south-east)
        1.2950 to 103.9300, // East Coast
        1.2550 to 103.8650, // Marina South
        1.1950 to 103.8500, // St John's / Kusu
        1.1550 to 103.7400, // Raffles Lighthouse
        1.2350 to 103.6600, // Jurong Island (south-west)
        1.2950 to 103.6150, // Tuas (south)
    )

    fun contains(point: GeoPoint): Boolean {
        // Ray casting on lat/lon — fine at this scale near the equator.
        var inside = false
        var j = OUTLINE.lastIndex
        for (i in OUTLINE.indices) {
            val (yi, xi) = OUTLINE[i]
            val (yj, xj) = OUTLINE[j]
            val crosses = (yi > point.latitude) != (yj > point.latitude)
            if (crosses && point.longitude < (xj - xi) * (point.latitude - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }
}
