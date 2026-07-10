package com.royorange.foodpiration

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.RootMatchers.isDialog
import org.junit.Rule
import org.junit.Test

class FoodpirationUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Test fun appStartsOnExpiryTab() {
        waitForCompose()
        composeRule.onNodeWithText("到期").performClick()
        composeRule.onNodeWithText("Foodpiration").assertIsDisplayed()
        composeRule.onNodeWithText("到期").assertIsDisplayed()
        composeRule.onNodeWithText("还没有食品记录").assertIsDisplayed()
    }

    @Test fun productionDateOpensCalendar() {
        waitForCompose()
        composeRule.onNodeWithText("输入").performClick()
        composeRule.onNodeWithContentDescription("生产日期 日期选择器").performClick()
        onView(withId(android.R.id.button1)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    private fun waitForCompose() {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onAllNodesWithText("Foodpiration").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }
}
