package com.deenhustle.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deenhustle.app.ui.theme.DeenHustleTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaceholderScreenInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsAppName() {
        composeRule.setContent { DeenHustleTheme { PlaceholderScreen() } }
        composeRule.onNodeWithText("Deen Hustle").assertIsDisplayed()
    }
}
