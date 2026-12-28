package com.jigsawworld.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeIsTheStartDestination() {
        composeRule.onNodeWithText("Continue Playing").assertIsDisplayed()
    }

    @Test
    fun bottomBarOpensEveryTopLevelScreen() {
        composeRule.onNodeWithText("Collections").performClick()
        composeRule.onNodeWithText("Nature & Landscapes").assertIsDisplayed()

        composeRule.onNodeWithText("My Photos").performClick()
        composeRule.onNodeWithText("Your photos stay on this device.").assertIsDisplayed()
        composeRule.onNodeWithText("Add photo").assertIsDisplayed()

        composeRule.onNodeWithText("Gallery").performClick()
        composeRule.onNodeWithText("Your completed puzzles will appear here in Phase 5.").assertIsDisplayed()

        composeRule.onNodeWithText("Achievements").performClick()
        composeRule.onNodeWithText("Achievements arrive in Phase 5.").assertIsDisplayed()

        composeRule.onNodeWithText("Home").performClick()
        composeRule.onNodeWithText("Continue Playing").assertIsDisplayed()
    }
}
