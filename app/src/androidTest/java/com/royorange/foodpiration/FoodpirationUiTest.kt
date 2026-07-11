package com.royorange.foodpiration

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class FoodpirationUiTest {
    private val permissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    private val composeRule = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(permissionRule).around(composeRule)

    @Test fun appStartsOnExpiryTab() {
        waitForCompose()
        composeRule.onNodeWithText("到期").performClick()
        composeRule.onNodeWithText("Foodpiration").assertIsDisplayed()
        composeRule.onNodeWithText("到期").assertIsDisplayed()
        composeRule.onNodeWithText("还没有未到期食品").assertIsDisplayed()
    }

    @Test fun productionDateOpensCalendar() {
        waitForCompose()
        composeRule.onNodeWithContentDescription("添加食品").performClick()
        composeRule.onAllNodesWithContentDescription("选择日期")[0].performClick()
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
