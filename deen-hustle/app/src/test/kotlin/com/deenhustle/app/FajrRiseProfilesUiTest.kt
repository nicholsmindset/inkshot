package com.deenhustle.app

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.deenhustle.app.core.profiles.ProfileSettings
import com.deenhustle.app.core.profiles.SoundProfile
import com.deenhustle.app.core.profiles.WorkSchedule
import com.deenhustle.app.fajrrise.FajrRiseContent
import com.deenhustle.app.profiles.ProfilesContent
import com.deenhustle.app.profiles.WifiStatus
import com.deenhustle.app.ui.theme.DeenHustleTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FajrRiseProfilesUiTest {

    @get:Rule val compose = createComposeRule()

    private var rise = FajrRiseSettings(enabled = true, offsetMinutes = -10, snoozeLimit = 1)
    private val missions = mutableListOf<DismissMission>()
    private var tested = false

    private fun showRise(s: FajrRiseSettings) {
        compose.setContent {
            DeenHustleTheme { FajrRiseContent(s, testScheduled = false, onUpdate = { rise = it(rise) }, onMission = { missions += it }, onTest = { tested = true }) }
        }
    }

    @Test
    fun fajrRiseShowsOffsetSnoozeAndMissions() {
        showRise(rise)
        compose.onNodeWithText("10 min before Subuh").assertIsDisplayed()
        compose.onNodeWithText("Scan my QR code").performScrollTo().performClick()
        assertEquals(listOf(DismissMission.QR), missions)
        compose.onNodeWithText("Test Fajr Rise in 1 minute").performScrollTo().performClick()
        assertEquals(true, tested)
        compose.onNodeWithText("you're never locked out", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun qrMissionShowsThePrintableCode() {
        showRise(rise.copy(mission = DismissMission.QR, qrToken = "0123456789abcdef0123456789abcdef"))
        compose.onNodeWithContentDescription("Your private Fajr Rise QR code").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("nothing is uploaded", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun snoozeLimitChipsUpdate() {
        showRise(rise)
        compose.onNodeWithText("None").performScrollTo().performClick()
        assertEquals(0, rise.snoozeLimit)
    }

    private val tags = mutableListOf<SoundProfile>()
    private var permissionAsked = false

    private fun showProfiles(s: ProfileSettings, wifi: WifiStatus) {
        compose.setContent {
            DeenHustleTheme {
                ProfilesContent(s, wifi, onEnabled = {}, onRequestPermission = { permissionAsked = true }, onTag = { tags += it }, onForget = {}, onSchedule = {})
            }
        }
    }

    @Test
    fun profilesAsksForForegroundLocationWithAReason() {
        showProfiles(ProfileSettings(enabled = true), WifiStatus.NEEDS_PERMISSION)
        compose.onNodeWithText("never tracks where you are", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Allow while using the app").performScrollTo().performClick()
        assertEquals(true, permissionAsked)
    }

    @Test
    fun untaggedWifiCanBeTaggedHomeOrWork() {
        showProfiles(ProfileSettings(enabled = true), WifiStatus.UNTAGGED)
        compose.onNodeWithText("This Wi-Fi isn't tagged yet.").assertIsDisplayed()
        compose.onNodeWithText("Tag as Work").performScrollTo().performClick()
        assertEquals(listOf(SoundProfile.WORK), tags)
        compose.onNodeWithText("scrambled codes", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Silent prayers stay silent", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun workHoursAreShownWhenEnabled() {
        showProfiles(ProfileSettings(enabled = true, schedule = WorkSchedule(enabled = true)), WifiStatus.NOT_ON_WIFI)
        compose.onNodeWithText("Start: 09:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("End: 18:00").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("End one hour later").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun disabledProfilesHideTheDetails() {
        showProfiles(ProfileSettings(enabled = false), WifiStatus.UNTAGGED)
        compose.onNode(hasText("Tag as Home")).assertDoesNotExist()
    }
}
