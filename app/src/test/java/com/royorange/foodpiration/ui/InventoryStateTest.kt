package com.royorange.foodpiration.ui

import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import com.royorange.foodpiration.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class InventoryStateTest {
    private val today = LocalDate.of(2026, 9, 10)

    @Test fun `history does not inherit inventory time or text filters`() {
        val expired = FoodItem(name = "过期牛奶", expiryDate = today.minusDays(1))
        val state = UiState(today = today, foods = listOf(expired))
            .withFilter(FoodFilter(query = "苹果", window = ExpiryWindow.WEEK))
            .copy(tab = AppTab.HISTORY)
        assertEquals(listOf(expired), state.expiredFoods)
        assertEquals(FoodFilter(), state.filter)
        val history = state.withFilter(FoodFilter(query = "牛奶", window = ExpiryWindow.MONTH))
        assertEquals(ExpiryWindow.ALL, history.filter.window)
        assertEquals(listOf(expired), history.expiredFoods)
        assertEquals("苹果", history.copy(tab = AppTab.INVENTORY).filter.query)
        assertEquals(ExpiryWindow.WEEK, history.copy(tab = AppTab.INVENTORY).filter.window)
    }

    @Test fun `date change moves expired stock and updates time filters`() {
        val expiresToday = FoodItem(id = 1, name = "牛奶", expiryDate = today)
        val eighthDay = FoodItem(id = 2, name = "酸奶", expiryDate = today.plusDays(8))
        val state = UiState(today = today, foods = listOf(expiresToday, eighthDay))
        assertEquals(listOf(1L), state.weekFoods.map { it.id })
        val tomorrow = state.copy(today = today.plusDays(1))
        assertEquals(listOf(2L), tomorrow.weekFoods.map { it.id })
        assertEquals(listOf(1L), tomorrow.expiredFoods.map { it.id })
        assertEquals(listOf(2L), tomorrow.inventoryFoods.map { it.id })
    }

    @Test fun `creation order includes all expiry buckets`() {
        val foods = listOf(
            FoodItem(id = 1, name = "旧临期", expiryDate = today.plusDays(1), createdAt = 1),
            FoodItem(id = 2, name = "新远期", expiryDate = today.plusDays(60), createdAt = 3),
            FoodItem(id = 3, name = "中期", expiryDate = today.plusDays(15), createdAt = 2),
        )
        val state = UiState(today = today, foods = foods, inventoryFilter = FoodFilter(sort = FoodSort.CREATED, ascending = false))
        assertEquals(listOf(2L, 3L, 1L), state.inventoryFoods.map { it.id })
        assertEquals(listOf(1L, 3L, 2L), state.withFilter(state.filter.copy(ascending = true)).inventoryFoods.map { it.id })
    }

    @Test fun `home summary ignores active filters and excludes processed foods`() {
        val foods=listOf(
            FoodItem(id=1,name="今天",expiryDate=today),
            FoodItem(id=2,name="本周",expiryDate=today.plusDays(6)),
            FoodItem(id=3,name="吃完",expiryDate=today,status=FoodStatus.CONSUMED),
        )
        val state=UiState(today=today,foods=foods,inventoryFilter=FoodFilter(query="不存在"))
        assertTrue(state.inventoryFoods.isEmpty())
        assertEquals(1,state.todayCount)
        assertEquals(2,state.nextSevenDaysCount)
    }

    @Test fun `repurchase keeps a positive quantity with its unit and clears a zero pair`() {
        val positive=repurchaseForm(FoodItem(name="牛奶",expiryDate=today,quantity="2",quantityUnit="盒"))
        assertEquals("2",positive.quantity)
        assertEquals("盒",positive.quantityUnit)
        assertTrue(positive.inheritedSummary!!.contains("数量 2 盒"))

        val processed=repurchaseForm(FoodItem(name="酸奶",expiryDate=today,quantity="0",quantityUnit="杯",status=FoodStatus.CONSUMED))
        assertEquals("",processed.quantity)
        assertEquals("",processed.quantityUnit)
        assertFalse(processed.inheritedSummary!!.contains("数量"))
    }

    @Test fun `draft comparison ignores lookup status but protects entered values`() {
        val baseline=FormState()
        assertFalse(hasUnsavedFormChanges(baseline.copy(lookupInProgress=true,barcodeMessage="查询中"),baseline))
        assertTrue(hasUnsavedFormChanges(baseline.copy(name="牛奶"),baseline))
        assertTrue(hasUnsavedFormChanges(baseline.copy(quantity="2",quantityUnit="盒"),baseline))
    }

    @Test fun `save and continue never carries a unit without quantity`() {
        val next=continuationForm(FormState(tag="乳品",location="冰箱",quantity="2",quantityUnit="盒"))
        assertEquals("乳品",next.tag)
        assertEquals("冰箱",next.location)
        assertEquals("",next.quantity)
        assertEquals("",next.quantityUnit)
    }
}
