package com.royorange.foodpiration.notifications

import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.ReminderStage
import com.royorange.foodpiration.domain.FoodDates
import java.time.LocalDate

object ReminderPolicy {
    const val CATCH_UP_DAYS = 3L

    fun dueStages(item: FoodItem, today: LocalDate): List<ReminderStage> {
        if (item.expiryDate.isBefore(today.minusDays(CATCH_UP_DAYS))) return emptyList()
        return FoodDates.enabledStages(item).filter { stage ->
            !FoodDates.reminderDate(item.expiryDate, stage).isAfter(today)
        }
    }

    fun message(expiry: LocalDate, today: LocalDate): String {
        val days = FoodDates.daysBetween(today, expiry)
        return when {
            days < 0 -> "已过期 ${-days} 天，请尽快处理"
            days == 0 -> "今天到期，请尽快处理"
            days == 1 -> "明天到期"
            else -> "还有 $days 天到期（$expiry）"
        }
    }

    fun shortLabel(expiry: LocalDate, today: LocalDate): String {
        val days = FoodDates.daysBetween(today, expiry)
        return when {
            days < 0 -> "已过期 ${-days} 天"
            days == 0 -> "今天到期"
            days == 1 -> "明天到期"
            else -> "剩 $days 天"
        }
    }
}
