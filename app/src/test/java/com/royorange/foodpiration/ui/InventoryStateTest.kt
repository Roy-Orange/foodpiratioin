package com.royorange.foodpiration.ui

import com.royorange.foodpiration.data.FoodItem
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
}
