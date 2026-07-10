package com.royorange.foodpiration.domain

import com.royorange.foodpiration.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FoodLogicTest {
    @Test fun `calendar month calculation normalizes month end`() {
        assertEquals(
            LocalDate.of(2025, 2, 28),
            FoodDates.add(LocalDate.of(2025, 1, 31), 1, ShelfLifeUnit.MONTHS),
        )
        assertEquals(
            LocalDate.of(2024, 2, 29),
            FoodDates.add(LocalDate.of(2024, 1, 31), 1, ShelfLifeUnit.MONTHS),
        )
    }

    @Test fun `urgency boundaries are stable`() {
        val today = LocalDate.of(2026, 7, 11)
        assertEquals(Urgency.EXPIRED, FoodDates.urgency(today.minusDays(1), today))
        assertEquals(Urgency.WEEK, FoodDates.urgency(today, today))
        assertEquals(Urgency.WEEK, FoodDates.urgency(today.plusDays(7), today))
        assertEquals(Urgency.MONTH, FoodDates.urgency(today.plusDays(8), today))
        assertEquals(Urgency.MONTH, FoodDates.urgency(today.plusDays(30), today))
        assertEquals(Urgency.NORMAL, FoodDates.urgency(today.plusDays(31), today))
    }

    @Test fun `reminder stages use calendar dates`() {
        val expiry = LocalDate.of(2026, 5, 31)
        assertEquals(LocalDate.of(2026, 5, 24), FoodDates.reminderDate(expiry, ReminderStage.WEEK))
        assertEquals(LocalDate.of(2026, 4, 30), FoodDates.reminderDate(expiry, ReminderStage.MONTH))
        assertEquals(LocalDate.of(2026, 2, 28), FoodDates.reminderDate(expiry, ReminderStage.THREE_MONTHS))
    }

    @Test fun `filter combines query tags and sort`() {
        val foods = listOf(
            FoodItem(id = 1, name = "苹果汁", type = FoodType.DRINK, location = FoodLocation.FRIDGE, expiryDate = LocalDate.of(2026, 8, 1)),
            FoodItem(id = 2, name = "苹果", type = FoodType.FRUIT, location = FoodLocation.OUTSIDE, expiryDate = LocalDate.of(2026, 7, 20)),
            FoodItem(id = 3, name = "牛奶", type = FoodType.DRINK, location = FoodLocation.FRIDGE, expiryDate = LocalDate.of(2026, 7, 15)),
        )
        val filtered = foods.applyFilter(FoodFilter(
            query = "苹果",
            types = setOf(FoodType.DRINK),
            locations = setOf(FoodLocation.FRIDGE),
        ))
        assertEquals(listOf(1L), filtered.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), foods.applyFilter(FoodFilter(ascending = false)).map { it.id })
    }
}
