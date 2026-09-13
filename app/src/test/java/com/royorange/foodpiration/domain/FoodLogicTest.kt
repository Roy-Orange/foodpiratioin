package com.royorange.foodpiration.domain

import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.notifications.ReminderTime
import com.royorange.foodpiration.notifications.ReminderPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.math.BigDecimal

class FoodLogicTest {
    @Test fun `reminder time rejects values outside a clock day`() {
        assertThrows(IllegalArgumentException::class.java) { ReminderTime(-1, 0) }
        assertThrows(IllegalArgumentException::class.java) { ReminderTime(24, 0) }
        assertThrows(IllegalArgumentException::class.java) { ReminderTime(9, 60) }
        assertEquals(ReminderTime(23, 59), ReminderTime(23, 59))
    }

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
            FoodItem(id = 1, name = "苹果汁", tag = "饮料", location = "冰箱", expiryDate = LocalDate.of(2026, 8, 1)),
            FoodItem(id = 2, name = "苹果", tag = "水果", location = "外面", expiryDate = LocalDate.of(2026, 7, 20)),
            FoodItem(id = 3, name = "牛奶", tag = "饮料", location = "冰箱", expiryDate = LocalDate.of(2026, 7, 15)),
        )
        val filtered = foods.applyFilter(FoodFilter(
            query = "苹果",
            tags = setOf("饮料"),
            locations = setOf("冰箱"),
        ))
        assertEquals(listOf(1L), filtered.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), foods.applyFilter(FoodFilter(ascending = false)).map { it.id })
    }

    @Test fun `thirty day filter includes today and the first week`() {
        val today = LocalDate.now()
        val foods = listOf(
            FoodItem(id = 1, name = "今天", expiryDate = today),
            FoodItem(id = 2, name = "七天", expiryDate = today.plusDays(7)),
            FoodItem(id = 3, name = "八天", expiryDate = today.plusDays(8)),
            FoodItem(id = 4, name = "三十天", expiryDate = today.plusDays(30)),
            FoodItem(id = 5, name = "更晚", expiryDate = today.plusDays(31)),
            FoodItem(id = 6, name = "过期", expiryDate = today.minusDays(1)),
        )

        assertEquals(listOf(1L, 2L), foods.applyFilter(FoodFilter(window = ExpiryWindow.WEEK)).map { it.id })
        assertEquals(listOf(1L, 2L, 3L, 4L), foods.applyFilter(FoodFilter(window = ExpiryWindow.MONTH)).map { it.id })
        assertEquals(listOf(5L), foods.applyFilter(FoodFilter(window = ExpiryWindow.LATER)).map { it.id })
    }

    @Test fun `custom labels participate in search filter and sort`() {
        val date = LocalDate.now().plusDays(5)
        val foods = listOf(
            FoodItem(id=1,name="牛奶",customLabel="孩子的",expiryDate=date),
            FoodItem(id=2,name="酸奶",customLabel="优先吃",expiryDate=date),
            FoodItem(id=3,name="果汁",expiryDate=date),
        )
        assertEquals(listOf(1L), foods.applyFilter(FoodFilter(query="孩子")).map { it.id })
        assertEquals(listOf(2L), foods.applyFilter(FoodFilter(customLabels=setOf("优先吃"))).map { it.id })
        assertEquals(listOf(2L,1L,3L), foods.applyFilter(FoodFilter(sort=FoodSort.LABEL)).map { it.id })
    }

    @Test fun `foods can sort by creation time in both directions`() {
        val date = LocalDate.now().plusDays(5)
        val foods = listOf(
            FoodItem(id=1,name="先录入",expiryDate=date,createdAt=100L),
            FoodItem(id=2,name="最后录入",expiryDate=date,createdAt=300L),
            FoodItem(id=3,name="中间录入",expiryDate=date,createdAt=200L),
        )
        assertEquals(listOf(1L,3L,2L),foods.applyFilter(FoodFilter(sort=FoodSort.CREATED,ascending=true)).map{it.id})
        assertEquals(listOf(2L,3L,1L),foods.applyFilter(FoodFilter(sort=FoodSort.CREATED,ascending=false)).map{it.id})
    }

    @Test fun `custom quantity units can filter foods`() {
        val date = LocalDate.now().plusDays(5)
        val foods = listOf(
            FoodItem(id=1,name="牛奶",quantity="2",quantityUnit="提",expiryDate=date),
            FoodItem(id=2,name="酸奶",quantity="3",quantityUnit="盒",expiryDate=date),
            FoodItem(id=3,name="苹果",expiryDate=date),
        )
        assertEquals(listOf(1L),foods.applyFilter(FoodFilter(quantityUnits=setOf("提"))).map{it.id})
    }

    @Test fun `discarded is a distinct terminal status`() {
        assertEquals(setOf(FoodStatus.ACTIVE, FoodStatus.CONSUMED, FoodStatus.DISCARDED), FoodStatus.entries.toSet())
    }

    @Test fun `reminder catch up stops after three expired days`() {
        val today = LocalDate.of(2026, 7, 18)
        fun item(expiry: LocalDate) = FoodItem(name = "牛奶", expiryDate = expiry, remindDay = true, remindWeek = false)

        assertEquals(listOf(ReminderStage.DAY), ReminderPolicy.dueStages(item(today), today))
        assertEquals(listOf(ReminderStage.DAY), ReminderPolicy.dueStages(item(today.minusDays(1)), today))
        assertEquals(listOf(ReminderStage.DAY), ReminderPolicy.dueStages(item(today.minusDays(3)), today))
        assertEquals(emptyList<ReminderStage>(), ReminderPolicy.dueStages(item(today.minusDays(4)), today))
    }

    @Test fun `reminder messages describe expired food without negative days`() {
        val today = LocalDate.of(2026, 7, 18)
        assertEquals("今天到期，请尽快处理", ReminderPolicy.message(today, today))
        assertEquals("已过期 1 天，请尽快处理", ReminderPolicy.message(today.minusDays(1), today))
        assertEquals("已过期 3 天", ReminderPolicy.shortLabel(today.minusDays(3), today))
    }

    @Test fun `quantity stepping supports decimals and missing quantities`() {
        assertEquals(BigDecimal("3"), FoodQuantities.step("2", 1))
        assertEquals(BigDecimal("0.5"), FoodQuantities.step("1.5", -1))
        assertEquals(BigDecimal("0"), FoodQuantities.step("1", -1))
        assertEquals(null, FoodQuantities.step(null, 1))
        assertEquals("1.5", FoodQuantities.storageValue(BigDecimal("1.500")))
    }

    @Test fun `meal picker excludes the previous two results only when inventory exceeds three`() {
        val date=LocalDate.now().plusDays(5)
        val four=(1L..4L).map{FoodItem(id=it,name="食品$it",expiryDate=date)}
        assertEquals(listOf(3L,4L),FoodPicker.candidates(four,listOf(1L,2L)).map{it.id})
        assertEquals(listOf(1L,2L,3L),FoodPicker.candidates(four.take(3),listOf(1L,2L)).map{it.id})
    }

    @Test fun `meal picker gives expiring food higher weight`() {
        val today=LocalDate.of(2026,7,18)
        assertEquals(12,FoodPicker.expiryWeight(FoodItem(name="过期",expiryDate=today.minusDays(1)),today))
        assertEquals(10,FoodPicker.expiryWeight(FoodItem(name="今天",expiryDate=today),today))
        assertEquals(1,FoodPicker.expiryWeight(FoodItem(name="很久",expiryDate=today.plusDays(60)),today))
    }

    @Test fun `meal picker scope combines multiple tags and locations`() {
        val date = LocalDate.of(2026, 8, 1)
        val foods = listOf(
            FoodItem(id=1,name="牛奶",tag="饮料",customLabel="早餐",location="冰箱",expiryDate=date),
            FoodItem(id=2,name="果汁",tag="饮料",location="柜子",expiryDate=date),
            FoodItem(id=3,name="苹果",tag="水果",customLabel="早餐",location="冰箱",expiryDate=date),
            FoodItem(id=4,name="面包",tag="主食",location="外面",expiryDate=date,status=FoodStatus.CONSUMED),
        )

        assertEquals(
            listOf(1L, 3L),
            FoodPicker.scopedCandidates(
                foods,
                tags=setOf("饮料", "水果"),
                customLabels=setOf("早餐"),
                locations=setOf("冰箱"),
            ).map { it.id },
        )
    }

    @Test fun `meal picker scope supports an explicit empty or partial selection`() {
        val date = LocalDate.of(2026, 8, 1)
        val foods = (1L..3L).map { FoodItem(id=it,name="食品$it",expiryDate=date) }

        assertEquals(emptyList<FoodItem>(), FoodPicker.scopedCandidates(foods, selectedIds=emptySet()))
        assertEquals(listOf(1L, 3L), FoodPicker.scopedCandidates(foods, selectedIds=setOf(1L, 3L)).map { it.id })
    }
}
