package com.deenhustle.app.core.places

import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.SingaporeArea
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Musollah finder (v2 Prompt 14), fully offline. Places live in `content/places.json`; every entry names
 * where it came from and when it was checked. Entries are never invented: they are added only from a
 * source the owner may use, or from user suggestions the owner has verified.
 */
@Serializable
enum class PlaceKind { MOSQUE, MUSOLLAH }

@Serializable
enum class Facility { WUDU, WOMEN, WHEELCHAIR }

@Serializable
data class Place(
    val id: String,
    val name: String,
    val kind: PlaceKind,
    val lat: Double,
    val lon: Double,
    val address: String,
    /** How to find it inside a building, e.g. "Level 3, next to the nursing room". */
    val directions: String = "",
    /** e.g. "Mall opening hours", "Tenants only". */
    val access: String = "",
    val facilities: Set<Facility> = emptySet(),
    /** Short name of where the details came from, shown on the card (e.g. "Humble Halal", "Owner visit"). */
    val source: String,
    /** Link to the source page, if any (opened in the browser; the app itself never fetches it). */
    val sourceUrl: String = "",
    /** ISO date the details were last checked or imported from [source]. */
    val verifiedOn: String,
) {
    val point: GeoPoint get() = GeoPoint(lat, lon)
}

@Serializable
data class PlacesContent(
    val source: String,
    val reviewedOn: String = "",
    /** Where "Suggest a place" sends to. Empty: the share sheet lets the user choose. */
    val submitEmail: String = "",
    val places: List<Place> = emptyList(),
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses and validates; a bad entry fails the build (tools/places_check.py runs the same rules in CI). */
        fun parse(text: String): PlacesContent = json.decodeFromString<PlacesContent>(text).also { validate(it) }

        fun validate(c: PlacesContent) {
            require(c.source.isNotBlank()) { "places.json needs a source" }
            val dupes = c.places.groupBy { it.id }.filterValues { it.size > 1 }.keys
            require(dupes.isEmpty()) { "duplicate place ids: $dupes" }
            c.places.forEach { p ->
                require(p.id.matches(Regex("[a-z0-9-]+"))) { "${p.id}: id must be lowercase-kebab" }
                require(p.name.isNotBlank() && p.address.isNotBlank()) { "${p.id}: name and address required" }
                require(p.source.isNotBlank()) { "${p.id}: every place needs a source" }
                require(p.verifiedOn.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "${p.id}: verifiedOn must be YYYY-MM-DD" }
                require(SingaporeArea.contains(p.point)) { "${p.id}: (${p.lat}, ${p.lon}) is outside Singapore" }
            }
        }
    }
}

data class PlaceHit(val place: Place, val distanceKm: Double?)

object PlaceFinder {
    private const val EARTH_KM = 6371.0088

    fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_KM * asin(sqrt(h))
    }

    /**
     * Nearest first when [from] is known, otherwise by name. [query] matches name, address and directions
     * (case-insensitive); [kinds] empty means all.
     */
    fun search(places: List<Place>, from: GeoPoint?, query: String = "", kinds: Set<PlaceKind> = emptySet()): List<PlaceHit> {
        val q = query.trim().lowercase()
        return places
            .filter { kinds.isEmpty() || it.kind in kinds }
            .filter { q.isEmpty() || listOf(it.name, it.address, it.directions).any { s -> s.lowercase().contains(q) } }
            .map { PlaceHit(it, from?.let { f -> distanceKm(f, it.point) }) }
            .sortedWith(compareBy<PlaceHit> { it.distanceKm ?: Double.MAX_VALUE }.thenBy { it.place.name.lowercase() })
    }
}
