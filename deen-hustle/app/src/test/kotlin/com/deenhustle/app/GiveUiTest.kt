package com.deenhustle.app

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.give.GiveLink
import com.deenhustle.app.core.plus.PlusKind
import com.deenhustle.app.data.GiveRepository
import com.deenhustle.app.give.GiveCard
import com.deenhustle.app.give.GiveIntents
import com.deenhustle.app.plus.PlusContent
import com.deenhustle.app.plus.PlusUi
import com.deenhustle.app.ui.theme.DeenHustleTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A fictional partner link: exercises the card only; the shipped link comes from content/give.json. */
internal val testGiveLink = GiveLink("Test Partner", "Funds test projects.", "https://example.org/give")

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class GiveUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun shippedGiveLinkIsValidAndHiddenUntilFilledIn() {
        val content = GiveRepository(ApplicationProvider.getApplicationContext()).content
        assertTrue(content.source != "unavailable")
        if (!content.hastras.enabled) {
            compose.setContent { DeenHustleTheme { Column { GiveCard(content.hastras) {} } } }
            compose.onNodeWithText("Give with", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun giveCardOpensThePartnerPage() {
        var opened = false
        compose.setContent { DeenHustleTheme { GiveCard(testGiveLink) { opened = true } } }
        compose.onNodeWithText("Give with Test Partner").assertIsDisplayed()
        compose.onNodeWithText("Funds test projects.").assertIsDisplayed()
        compose.onNodeWithText("Open Test Partner").performClick()
        assertTrue(opened)
    }

    @Test
    fun membersCanPayItForwardNonMembersDont() {
        var shared = false
        compose.setContent { DeenHustleTheme { PlusContent(PlusUi(active = true, kind = PlusKind.LIFETIME, loading = false), onShare = { shared = true }) } }
        compose.onNodeWithText("Pay it forward").assertIsDisplayed()
        compose.onNodeWithText("Share Deen Hustle").performScrollTo().performClick()
        assertTrue(shared)
    }

    @Test
    fun nonMembersSeeNoPayItForward() {
        compose.setContent { DeenHustleTheme { PlusContent(PlusUi(active = false, loading = false)) } }
        compose.onNodeWithText("Pay it forward").assertDoesNotExist()
    }

    @Test
    fun shareMessageCarriesOnlyThePlayLink() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val msg = GiveIntents.shareMessage(app.getString(R.string.forward_message), "com.deenhustle.app")
        assertTrue(msg.endsWith("https://play.google.com/store/apps/details?id=com.deenhustle.app"))
        assertFalse(msg.contains("%"))
        assertEquals(1, Regex("https://").findAll(msg).count())
    }
}
