package com.royorange.foodpiration

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class FoodpirationUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test fun appStartsOnExpiryTab() {
        composeRule.onNodeWithText("Foodpiration").assertIsDisplayed()
        composeRule.onNodeWithText("到期").assertIsDisplayed()
        composeRule.onNodeWithText("还没有食品记录").assertIsDisplayed()
    }
}
