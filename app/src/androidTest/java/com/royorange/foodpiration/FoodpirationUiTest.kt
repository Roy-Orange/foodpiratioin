package com.royorange.foodpiration

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import kotlinx.coroutines.runBlocking
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.lifecycle.ViewModelProvider
import com.royorange.foodpiration.ui.MainViewModel
import com.royorange.foodpiration.domain.FoodSort
import com.royorange.foodpiration.domain.ExpiryWindow
import org.junit.rules.RuleChain
import java.time.LocalDate

class FoodpirationUiTest {
    private val permissionRule = GrantPermissionRule.grant(
        android.Manifest.permission.POST_NOTIFICATIONS,
        android.Manifest.permission.CAMERA,
    )
    private val composeRule = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(permissionRule).around(composeRule)

    @Test fun appStartsOnInventoryTab() {
        resetData()
        waitForCompose()
        composeRule.onNodeWithContentDescription("Foodpiration").assertIsDisplayed()
        composeRule.onAllNodesWithText("库存")[0].assertIsDisplayed()
        composeRule.onNodeWithText("还没有食品").assertIsDisplayed()
    }

    @Test fun expiredFoodNoticeOpensExpiredHistorySection() {
        resetData()
        seedFood("过期提醒测试",expiryDate=LocalDate.now().minusDays(1))
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("expired-food-notice").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithText("有 1 个食品已过期").assertIsDisplayed()
        composeRule.onNodeWithTag("expired-food-notice").performClick()
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("history-screen").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("history-section-expired").assertIsSelected()
        composeRule.onNodeWithText("过期提醒测试").assertIsDisplayed()
    }

    @Test fun expiredFoodNoticeCanBeDismissed() {
        resetData()
        seedFood("关闭过期提醒测试",expiryDate=LocalDate.now().minusDays(1))
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("dismiss-expired-food-notice").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("dismiss-expired-food-notice").performClick()
        composeRule.onAllNodesWithTag("expired-food-notice").assertCountEquals(0)
        composeRule.onAllNodesWithText("库存")[0].assertIsDisplayed()
    }

    @Test fun creationSortIsGlobalAcrossExpirySections() {
        resetData()
        val today = LocalDate.now()
        runBlocking {
            app().repository.save(FoodItem(name = "旧临期", expiryDate = today.plusDays(1), createdAt = 1))
            app().repository.save(FoodItem(name = "新远期", expiryDate = today.plusDays(60), createdAt = 3))
            app().repository.save(FoodItem(name = "中期", expiryDate = today.plusDays(15), createdAt = 2))
        }
        composeRule.runOnIdle {
            ViewModelProvider(composeRule.activity)[MainViewModel::class.java].apply {
                setSort(FoodSort.CREATED)
                setAscending(false)
            }
        }
        val newestTop = composeRule.onNodeWithText("新远期").fetchSemanticsNode().boundsInRoot.top
        val middleTop = composeRule.onNodeWithText("中期").fetchSemanticsNode().boundsInRoot.top
        val oldestTop = composeRule.onNodeWithText("旧临期").fetchSemanticsNode().boundsInRoot.top
        assertTrue(newestTop < middleTop && middleTop < oldestTop)
    }

    @Test fun switchingToHistoryKeepsExpiredRecordsVisibleAfterWeekFilter() {
        resetData()
        seedFood("过期筛选测试", expiryDate = LocalDate.now().minusDays(1))
        composeRule.runOnIdle {
            ViewModelProvider(composeRule.activity)[MainViewModel::class.java].setWindow(ExpiryWindow.WEEK)
        }
        composeRule.onAllNodesWithText("记录")[0].performClick()
        composeRule.onNodeWithText("过期筛选测试").assertIsDisplayed()
        composeRule.onAllNodesWithText("库存")[0].performClick()
        composeRule.runOnIdle {
            assertEquals(ExpiryWindow.WEEK, ViewModelProvider(composeRule.activity)[MainViewModel::class.java].state.value.filter.window)
        }
    }

    @Test fun dateRefreshUpdatesCardTextAndMovesExpiredFood() {
        resetData()
        val today = LocalDate.now()
        seedFood("跨日食品", expiryDate = today)
        seedFood("明日食品", expiryDate = today.plusDays(1))
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("今天到期").fetchSemanticsNodes().isNotEmpty() }
        composeRule.runOnIdle {
            ViewModelProvider(composeRule.activity)[MainViewModel::class.java].refreshToday(today.plusDays(1))
        }
        composeRule.onNodeWithText("明日食品").assertIsDisplayed()
        composeRule.onAllNodesWithText("今天到期")[0].assertIsDisplayed()
        composeRule.onNodeWithTag("expired-food-notice").performClick()
        composeRule.onNodeWithText("跨日食品").assertIsDisplayed()
        composeRule.onNodeWithText("已过期 1 天").assertIsDisplayed()
    }

    @Test fun systemBackFromRescanReturnsToUnsavedEdit() {
        resetData()
        val id = seedFood("重扫返回测试")
        val item = runBlocking { app().repository.get(id)!! }
        composeRule.runOnIdle {
            ViewModelProvider(composeRule.activity)[MainViewModel::class.java].apply {
                edit(item)
                updateForm { it.copy(quantity = "3") }
                rescanBarcode()
            }
        }
        composeRule.onNodeWithTag("barcode-scanner-page").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        composeRule.onNodeWithText("编辑食品").assertIsDisplayed()
        composeRule.runOnIdle {
            val state = ViewModelProvider(composeRule.activity)[MainViewModel::class.java].state.value
            assertTrue(state.showForm && !state.showScanner)
            assertEquals(id, state.form.editingId)
            assertEquals("3", state.form.quantity)
        }
        composeRule.onNodeWithContentDescription("返回").performClick()
        composeRule.onNodeWithText("放弃未保存的修改？").assertIsDisplayed()
    }

    @Test fun settingsCanCloseWithRightSwipeFromLeftEdge() {
        resetData()
        waitForCompose()
        composeRule.onNodeWithContentDescription("设置").performClick()
        composeRule.onNodeWithText("设置").assertIsDisplayed()
        composeRule.onNodeWithTag("app-scaffold").performTouchInput {
            down(Offset(1f,center.y))
            moveTo(Offset(width*.45f,center.y),300)
            up()
        }
        composeRule.onAllNodesWithText("设置").assertCountEquals(0)
        composeRule.onAllNodesWithText("库存")[0].assertIsDisplayed()
    }

    @Test fun addFoodOffersScanAndManualMethods() {
        resetData()
        waitForCompose()
        composeRule.onNodeWithTag("add-food").performClick()
        composeRule.onNodeWithTag("scan-add").assertIsDisplayed()
        composeRule.onNodeWithTag("manual-add").assertIsDisplayed()
        composeRule.onNodeWithText("扫码只填写商品名称，到期日仍需手动选择。").assertIsDisplayed()
    }

    @Test fun barcodeScannerCanCloseWithRightSwipeFromLeftEdge() {
        resetData()
        waitForCompose()
        composeRule.onNodeWithTag("add-food").performClick()
        composeRule.onNodeWithTag("scan-add").performClick()
        composeRule.onNodeWithTag("barcode-scanner-page").assertIsDisplayed().performTouchInput {
            down(Offset(1f, center.y))
            moveTo(Offset(width * .45f, center.y), 300)
            up()
        }
        composeRule.onAllNodesWithTag("barcode-scanner-page").assertCountEquals(0)
        composeRule.onAllNodesWithText("库存")[0].assertIsDisplayed()
    }

    @Test fun productionDateOpensCalendar() {
        resetData()
        waitForCompose()
        openManualAdd()
        composeRule.onNodeWithContentDescription("选择到期日 *").performTouchInput { down(center); up() }
        onView(withId(android.R.id.button1)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(androidx.test.espresso.action.ViewActions.click())
    }

    @Test fun longPressCanSelectAllAndBatchDiscard() {
        resetData()
        val first = seedFood("测试牛奶")
        val second = seedFood("测试酸奶")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("测试牛奶").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("测试牛奶").performTouchInput { longClick() }
        composeRule.onNodeWithText("已选择 1 项").assertIsDisplayed()
        composeRule.onNodeWithText("全选").performClick()
        composeRule.onNodeWithText("已选择 2 项").assertIsDisplayed()
        composeRule.onNodeWithTag("batch-discard").performClick()
        composeRule.onNodeWithText("标记为已丢弃？").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm-batch").performClick()
        composeRule.waitUntil(5_000) { runBlocking { app().repository.get(first)?.status == FoodStatus.DISCARDED && app().repository.get(second)?.status == FoodStatus.DISCARDED } }
    }

    @Test fun quantityReachingZeroAsksAndCanDiscard() {
        resetData()
        val id = seedFood("数量测试", quantity = "1")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithContentDescription("减少 数量测试 的数量").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithContentDescription("减少 数量测试 的数量").performClick()
        composeRule.onNodeWithText("数量测试 数量已归零").assertIsDisplayed()
        composeRule.onNodeWithText("已丢弃").performClick()
        composeRule.waitUntil(5_000) { runBlocking { app().repository.get(id)?.status == FoodStatus.DISCARDED } }
    }

    @Test fun expiredQuantityReachingZeroUsesTheSameResolutionDialog() {
        resetData()
        val id=seedFood("过期数量测试",quantity="1",expiryDate=LocalDate.now().minusDays(1))
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("expired-food-notice").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("expired-food-notice").performClick()
        composeRule.onNodeWithContentDescription("减少 过期数量测试 的数量").performClick()
        composeRule.onNodeWithText("过期数量测试 数量已归零").assertIsDisplayed()
        composeRule.onNodeWithTag("zero-consume").performClick()
        composeRule.waitUntil(5_000){runBlocking{app().repository.get(id)?.status==FoodStatus.CONSUMED}}
    }

    @Test fun tappingFoodOpensReadOnlyDetails() {
        resetData()
        seedFood("详情测试")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("详情测试").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("详情测试").performClick()
        composeRule.onNodeWithText("食品详情").assertIsDisplayed()
        composeRule.onNodeWithText("再次购买").performScrollTo().assertIsDisplayed()
    }

    @Test fun tappingDateFieldBodyOpensSystemDatePicker() {
        resetData()
        openManualAdd()
        composeRule.onNodeWithContentDescription("选择到期日 *").performTouchInput { down(center); up() }
        onView(withId(android.R.id.button1)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(androidx.test.espresso.action.ViewActions.click())
    }

    @Test fun shortHorizontalDragDoesNotTriggerFoodAction() {
        resetData()
        val id=seedFood("防误触测试")
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("food-card-$id").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("food-card-$id").performTouchInput {
            down(Offset(width*.2f,center.y))
            moveTo(Offset(width*.5f,center.y),200)
            up()
        }
        composeRule.waitForIdle()
        assertEquals(FoodStatus.ACTIVE,runBlocking{app().repository.get(id)?.status})
    }

    @Test fun leftSwipeRequiresAnExplicitFoodActionTap() {
        resetData()
        val id=seedFood("二次确认测试")
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("food-card-$id").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("food-card-$id").performTouchInput{swipeLeft()}
        composeRule.onNodeWithTag("food-swipe-edit-$id").assertIsDisplayed()
        composeRule.onNodeWithTag("food-swipe-consume-$id").assertIsDisplayed()
        assertEquals(FoodStatus.ACTIVE,runBlocking{app().repository.get(id)?.status})
        composeRule.onNodeWithTag("food-swipe-consume-$id").performClick()
        composeRule.waitUntil(5_000){runBlocking{app().repository.get(id)?.status==FoodStatus.CONSUMED}}
    }

    @Test fun revealedFoodActionsCloseAfterAnotherOperation() {
        resetData()
        val id=seedFood("自动收起测试")
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("food-card-$id").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("food-card-$id").performTouchInput{swipeLeft()}
        composeRule.onNodeWithTag("food-swipe-edit-$id").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("筛选").performClick()
        composeRule.onNodeWithText("查看结果").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food-swipe-edit-$id").assertIsNotDisplayed()
        composeRule.onNodeWithTag("food-swipe-consume-$id").assertIsNotDisplayed()
        assertEquals(FoodStatus.ACTIVE,runBlocking{app().repository.get(id)?.status})
    }

    @Test fun revealedFoodActionsCanSwipeRightToClose() {
        resetData()
        val id=seedFood("右滑收起测试")
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("food-card-$id").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("food-card-$id").performTouchInput{swipeLeft()}
        composeRule.onNodeWithTag("food-swipe-edit-$id").assertIsDisplayed()
        composeRule.onNodeWithTag("food-card-$id").performTouchInput{swipeRight()}
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food-swipe-edit-$id").assertIsNotDisplayed()
        composeRule.onNodeWithTag("food-swipe-consume-$id").assertIsNotDisplayed()
        assertEquals(FoodStatus.ACTIVE,runBlocking{app().repository.get(id)?.status})
    }

    @Test fun continuousLeftThenRightDragKeepsFollowingTheFinger() {
        resetData()
        val id=seedFood("连续反向滑动测试")
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithTag("food-card-$id").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithTag("food-card-$id").performTouchInput {
            down(center)
            moveTo(Offset(center.x-width*.35f,center.y-8f),120)
            moveTo(Offset(center.x-width*.05f,center.y-220f),360)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food-swipe-edit-$id").assertIsNotDisplayed()
        composeRule.onNodeWithTag("food-swipe-consume-$id").assertIsNotDisplayed()
        assertEquals(FoodStatus.ACTIVE,runBlocking{app().repository.get(id)?.status})
    }

    @Test fun diagonalDragCanScrollInventoryAfterSwipeActionsStartOpening() {
        resetData()
        runBlocking {
            repeat(12) { index ->
                app().repository.save(FoodItem(name="斜向滚动 $index",expiryDate=LocalDate.now().plusDays(index.toLong()+1)))
            }
        }
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithText("斜向滚动 0").fetchSemanticsNodes().isNotEmpty()}
        composeRule.onNodeWithText("斜向滚动 0").performTouchInput {
            down(center)
            moveTo(Offset(center.x-width*.35f,center.y-8f),120)
            moveTo(Offset(center.x-width*.4f,center.y-560f),500)
            up()
        }
        composeRule.waitUntil(5_000){composeRule.onAllNodesWithText("斜向滚动 8").fetchSemanticsNodes().isNotEmpty()}
    }

    @Test fun inventoryAndHistoryCanSwitchByHorizontalSwipe() {
        resetData()
        waitForCompose()
        composeRule.onNodeWithTag("main-pager").performTouchInput { swipeLeft() }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("暂无记录").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("暂无记录").assertIsDisplayed()
        composeRule.onNodeWithTag("main-pager").performTouchInput { swipeRight() }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("还没有食品").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("还没有食品").assertIsDisplayed()
    }

    @Test fun todayMealButtonOpensWeightedWheel() {
        resetData()
        seedFood("转盘牛奶")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("inventory-pull-refresh").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("inventory-pull-refresh").performTouchInput {
            down(center)
            moveTo(Offset(center.x,center.y+40f),100)
            up()
        }
        composeRule.onAllNodesWithTag("today-meal").assertCountEquals(0)
        composeRule.onNodeWithTag("inventory-pull-refresh").performTouchInput { swipeDown() }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("today-meal").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("collapse-overview").performClick()
        composeRule.onNodeWithTag("overview-hint").assertIsDisplayed()
        composeRule.onNodeWithTag("inventory-pull-refresh").performTouchInput { swipeDown() }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("today-meal").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("today-meal").performClick()
        composeRule.onNodeWithTag("meal-wheel").assertIsDisplayed()
        composeRule.onNodeWithText("临期食品拥有更高的转中机会").assertIsDisplayed()
        composeRule.onNodeWithText("候选不超过 3 种：允许重复结果").assertIsDisplayed()
    }

    @Test fun customCategoryIsAddedAndRemainsAvailable() {
        resetData()
        waitForCompose()
        openManualAdd()
        composeRule.onNodeWithTag("toggle-more").performClick()
        composeRule.onNodeWithTag("category-choices").performScrollTo()
            .performScrollToNode(hasContentDescription("添加自定义类别"))
        composeRule.onNodeWithContentDescription("添加自定义类别").performClick()
        composeRule.onNodeWithTag("custom-choice-input").performTextInput("早餐专用")
        composeRule.onNodeWithTag("confirm-custom-choice").performClick()
        composeRule.onNodeWithTag("category-choices").performScrollToNode(hasTestTag("choice-早餐专用"))
        composeRule.onNodeWithTag("choice-早餐专用").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("返回").performClick()
        composeRule.onNodeWithText("放弃修改").performClick()
        openManualAdd()
        composeRule.onNodeWithTag("toggle-more").performClick()
        composeRule.onNodeWithTag("category-choices").performScrollTo()
            .performScrollToNode(hasTestTag("choice-早餐专用"))
        composeRule.onNodeWithTag("choice-早餐专用").assertIsDisplayed()
    }

    @Test fun usedCustomCategoryCannotBeDeletedAndCanBeOpened() {
        resetData()
        seedFood("标签保护测试", tag = "测试专用类别")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("标签保护测试").fetchSemanticsNodes().isNotEmpty() }
        openManualAdd()
        composeRule.onNodeWithText("名称 *").performTextInput("未保存草稿")
        composeRule.onNodeWithTag("toggle-more").performClick()
        composeRule.onNodeWithTag("choice-测试专用类别").performScrollTo().performTouchInput { longClick() }
        composeRule.onNodeWithContentDescription("删除测试专用类别").performClick()
        composeRule.onNodeWithText("无法删除类别").assertIsDisplayed()
        composeRule.onNodeWithText("查看相关食品").performClick()
        composeRule.onNodeWithText("放弃未保存的修改？").assertIsDisplayed()
        composeRule.onNodeWithText("继续编辑").performClick()
        composeRule.onNodeWithText("未保存草稿").assertIsDisplayed()
        composeRule.onNodeWithTag("choice-测试专用类别").performScrollTo().performTouchInput { longClick() }
        composeRule.onNodeWithContentDescription("删除测试专用类别").performClick()
        composeRule.onNodeWithText("查看相关食品").performClick()
        composeRule.onNodeWithText("放弃修改").performClick()
        composeRule.onNodeWithText("标签保护测试").assertIsDisplayed()
    }

    @Test fun customUnitUsesTheSameAddAndProtectedDeleteFlow() {
        resetData()
        seedFood("单位保护测试", quantity = "2", quantityUnit = "测试桶")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("单位保护测试").fetchSemanticsNodes().isNotEmpty() }
        openManualAdd()
        composeRule.onNodeWithTag("toggle-more").performClick()
        composeRule.onNodeWithText("点按选择；长按自定义选项可管理。").performScrollTo()
        composeRule.onNodeWithTag("unit-choices").performScrollToNode(hasTestTag("add-unit"))
        composeRule.onNodeWithTag("add-unit").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("custom-choice-input").performTextInput("测试箱")
        composeRule.onNodeWithTag("confirm-custom-choice").performClick()
        closeSoftKeyboard()
        composeRule.onNodeWithText("点按选择；长按自定义选项可管理。").performScrollTo()
        composeRule.onNodeWithTag("unit-choices").performScrollToNode(hasTestTag("choice-测试箱"))
        composeRule.runOnIdle { assertTrue(ViewModelProvider(composeRule.activity)[MainViewModel::class.java].state.value.quantityUnits.contains("测试箱")) }
        composeRule.onNodeWithTag("unit-choices").performScrollToNode(hasTestTag("choice-测试桶"))
        composeRule.onNodeWithTag("choice-测试桶").performSemanticsAction(SemanticsActions.OnLongClick)
        composeRule.onNodeWithContentDescription("删除测试桶").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("无法删除单位").assertIsDisplayed()
        composeRule.onNodeWithText("查看相关食品").performClick()
        composeRule.onNodeWithText("放弃修改").performClick()
        composeRule.onNodeWithText("单位保护测试").assertIsDisplayed()
    }

    private fun app() = composeRule.activity.application as FoodpirationApplication

    private fun openManualAdd() {
        composeRule.onNodeWithTag("add-food").performClick()
        composeRule.onNodeWithTag("manual-add").performClick()
    }

    private fun resetData() {
        runBlocking { app().database.clearAllTables() }
        composeRule.waitForIdle()
    }

    private fun seedFood(name: String, quantity: String? = null, tag: String? = null, quantityUnit: String? = quantity?.let { "盒" }, expiryDate: LocalDate = LocalDate.now().plusDays(2)): Long = runBlocking {
        app().repository.save(FoodItem(name = name, tag = tag, quantity = quantity, quantityUnit = quantityUnit, expiryDate = expiryDate))
    }

    private fun waitForCompose() {
        composeRule.waitUntil(timeoutMillis = 15_000) {
            runCatching {
                composeRule.onAllNodesWithContentDescription("Foodpiration").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }
}
