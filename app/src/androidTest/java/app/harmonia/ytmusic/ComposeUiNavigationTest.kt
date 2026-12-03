package app.harmonia.ytmusic

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComposeUiNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomNavigationAndNarzoOptimizationsRenderCleanly() {
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_Search").performClick()
        composeRule.onNodeWithTag("search_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("search_input").performTextInput("lofi")

        composeRule.onNodeWithTag("nav_Downloads").performClick()
        composeRule.onNodeWithTag("downloads_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_Library").performClick()
        composeRule.onNodeWithTag("library_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("library_tab_Liked").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_Home").performClick()
        composeRule.onNodeWithTag("home_settings_btn").performClick()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Device Hardware Optimization").assertIsDisplayed()
        composeRule.onNodeWithTag("switch_offline_mode").performClick()
        composeRule.onNodeWithTag("switch_offline_mode").performClick()

        composeRule.onNodeWithTag("nav_Home").performClick()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
    }
}
