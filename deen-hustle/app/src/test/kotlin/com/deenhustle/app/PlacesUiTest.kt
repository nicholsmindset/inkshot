package com.deenhustle.app

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.places.Facility
import com.deenhustle.app.core.places.Place
import com.deenhustle.app.core.places.PlaceFinder
import com.deenhustle.app.core.places.PlaceKind
import com.deenhustle.app.data.PlacesRepository
import com.deenhustle.app.places.PlacesContent
import com.deenhustle.app.places.PlacesUi
import com.deenhustle.app.places.Suggestion
import com.deenhustle.app.ui.theme.DeenHustleTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fictional places: they exercise the UI and never ship. */
internal val testPlaces = listOf(
    Place("test-a", "Test Musollah A", PlaceKind.MUSOLLAH, 1.2840, 103.8510, "1 Example Road", "Level 3, near the lift lobby", "Building hours", setOf(Facility.WUDU, Facility.WOMEN), source = "test fixture", verifiedOn = "2026-11-29"),
    Place("test-b", "Test Mosque B", PlaceKind.MOSQUE, 1.3000, 103.8550, "2 Example Street", source = "test fixture", verifiedOn = "2026-11-29"),
)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PlacesUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun shippedListIsValidAndHonestWhenEmpty() {
        val repo = PlacesRepository(ApplicationProvider.getApplicationContext())
        assertTrue(repo.content.source.isNotBlank()) // parsed and validated, not the "unavailable" fallback
        assertTrue(repo.content.source != "unavailable")
        compose.setContent { DeenHustleTheme { PlacesContent(PlacesUi(total = repo.content.places.size, hits = PlaceFinder.search(repo.content.places, null))) } }
        if (repo.content.places.isEmpty()) compose.onNodeWithText("No places in this version yet", substring = true).assertIsDisplayed()
        else assertTrue(repo.content.places.all { it.source.isNotBlank() && it.verifiedOn.isNotBlank() })
    }

    @Test
    fun listShowsDistanceDetailsAndActions() {
        var directions: Place? = null
        val hits = PlaceFinder.search(testPlaces, GeoPoint(1.2830, 103.8510))
        compose.setContent { DeenHustleTheme { PlacesContent(PlacesUi(hits = hits, total = 2, from = GeoPoint(1.2830, 103.8510)), onDirections = { directions = it }) } }
        compose.onNodeWithText("Test Musollah A").assertIsDisplayed()
        compose.onNodeWithText("Musollah · 110 m away").assertIsDisplayed()
        compose.onNodeWithText("Level 3, near the lift lobby").assertIsDisplayed()
        compose.onNodeWithText("Wudu area · Women's section").assertIsDisplayed()
        compose.onAllNodes(androidx.compose.ui.test.hasText("Source: test fixture, 2026-11-29"))[0].assertIsDisplayed()
        compose.onNodeWithText("Test Mosque B").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Mosque · 1.9 km away").performScrollTo().assertIsDisplayed()
        compose.onAllNodes(androidx.compose.ui.test.hasText("Directions"))[0].performClick()
        assertEquals("test-a", directions?.id)
    }

    @Test
    fun suggestingNeedsANameAndAddress() {
        var sent: Suggestion? = null
        compose.setContent { DeenHustleTheme { PlacesContent(PlacesUi(total = 0), onSuggest = { sent = it }) } }
        compose.onNodeWithText("Suggest a place").performScrollTo().performClick()
        compose.onNodeWithText("Send").assertIsNotEnabled()
        compose.onNodeWithText("Name").performTextInput("Test Musollah C")
        compose.onNodeWithText("Address or building").performTextInput("3 Example Avenue")
        compose.onNodeWithText("Send").assertIsEnabled().performClick()
        assertEquals(Suggestion("Test Musollah C", PlaceKind.MUSOLLAH, "3 Example Avenue", ""), sent)
    }
}
