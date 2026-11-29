package com.deenhustle.app.core

import com.deenhustle.app.core.places.Place
import com.deenhustle.app.core.places.PlaceFinder
import com.deenhustle.app.core.places.PlaceKind
import com.deenhustle.app.core.places.PlacesContent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

/** Test places are fictional and only exercise the rules; they never ship. */
class PlacesTest {
    private fun place(id: String, name: String, kind: PlaceKind, lat: Double, lon: Double, address: String = "Test address", directions: String = "") =
        Place(id, name, kind, lat, lon, address, directions = directions, source = "test fixture", verifiedOn = "2026-11-29")

    private val a = place("test-a", "Alpha Musollah", PlaceKind.MUSOLLAH, 1.2840, 103.8510, directions = "Level 3, near the lift lobby")
    private val b = place("test-b", "Bravo Mosque", PlaceKind.MOSQUE, 1.3000, 103.8550)
    private val c = place("test-c", "Charlie Musollah", PlaceKind.MUSOLLAH, 1.4360, 103.7860)
    private val here = GeoPoint(1.2830, 103.8510)

    @Test
    fun bundledFileIsValid() {
        val text = File(System.getProperty("content.dir") ?: "../content", "places.json").readText()
        val c = PlacesContent.parse(text)
        assertTrue(c.source.isNotBlank())
    }

    @Test
    fun nearestFirstWhenLocationIsKnown() {
        val hits = PlaceFinder.search(listOf(c, b, a), here)
        assertEquals(listOf("test-a", "test-b", "test-c"), hits.map { it.place.id })
        assertEquals(0.11, hits[0].distanceKm!!, 0.01)
    }

    @Test
    fun byNameWithoutLocation() {
        val hits = PlaceFinder.search(listOf(c, b, a), from = null)
        assertEquals(listOf("test-a", "test-b", "test-c"), hits.map { it.place.id })
        assertNull(hits[0].distanceKm)
    }

    @Test
    fun filtersByKindAndText() {
        assertEquals(listOf("test-b"), PlaceFinder.search(listOf(a, b, c), here, kinds = setOf(PlaceKind.MOSQUE)).map { it.place.id })
        assertEquals(listOf("test-a"), PlaceFinder.search(listOf(a, b, c), here, query = "lift lobby").map { it.place.id })
    }

    @Test
    fun distanceMatchesAKnownValue() {
        // ~1 degree of latitude ≈ 111.2 km.
        assertEquals(111.2, PlaceFinder.distanceKm(GeoPoint(1.0, 103.8), GeoPoint(2.0, 103.8)), 0.1)
    }

    @Test
    fun validationRejectsBadEntries() {
        fun bad(p: Place) = assertThrows<IllegalArgumentException> { PlacesContent.validate(PlacesContent("s", places = listOf(p))) }
        bad(a.copy(source = ""))
        bad(a.copy(verifiedOn = "29/11/2026"))
        bad(a.copy(lat = 3.14, lon = 101.69)) // Kuala Lumpur
        bad(a.copy(id = "Has Spaces"))
        assertThrows<IllegalArgumentException> { PlacesContent.validate(PlacesContent("s", places = listOf(a, a))) }
        assertThrows<IllegalArgumentException> { PlacesContent.validate(PlacesContent("")) }
    }
}
