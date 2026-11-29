package com.deenhustle.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.deenhustle.app.ui.theme.DeenHustleTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class PlaceholderScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsAppName() {
        composeRule.setContent { DeenHustleTheme { PlaceholderScreen() } }
        composeRule.onNodeWithText("Deen Hustle").assertIsDisplayed()
    }
}
