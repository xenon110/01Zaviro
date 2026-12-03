package com.pulse.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pulse.app.ui.onboarding.WelcomeScreen
import com.pulse.app.ui.theme.PulseTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PulseUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun welcomeScreen_rendersPrivacyCopy_andTriggersContinue() {
        var continued = false
        composeRule.setContent {
            PulseTheme {
                WelcomeScreen(onContinue = { continued = true })
            }
        }

        composeRule.onNodeWithText("Know your attention.").assertIsDisplayed()
        composeRule.onNodeWithText("Private by design. Your data stays on your device.").assertIsDisplayed()
        composeRule.onNodeWithText("Skip").performClick()
        composeRule.onNodeWithText("Get started").performClick()
        assertTrue(continued)
    }
}
