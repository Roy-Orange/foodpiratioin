package com.royorange.foodpiration.domain

import com.royorange.foodpiration.data.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.math.BigDecimal
import kotlin.random.Random

enum class Urgency { EXPIRED, WEEK, MONTH, NORMAL }

object FoodDates {
    fun add(date: LocalDate, value: Int, unit: ShelfLifeUnit): LocalDate = when (unit) {
        ShelfLifeUnit.DAYS -> date.plusDays(value.toLong())
        ShelfLifeUnit.MONTHS -> date.plusMonths(value.toLong())
        ShelfLifeUnit.YEARS -> date.plusYears(value.toLong())
    }

    fun subtract(date: LocalDate, value: Int, unit: ShelfLifeUnit): LocalDate =
        add(date, -value, unit)

    fun daysBetween(start: LocalDate, end: LocalDate): Int =
        ChronoUnit.DAYS.between(start, end).toInt()

    fun urgency(expiry: LocalDate, today: LocalDate = LocalDate.now()): Urgency {
        val days = daysBetween(today, expiry)
        return when {
            days < 0 -> Urgency.EXPIRED
            days <= 7 -> Urgency.WEEK
            days <= 30 -> Urgency.MONTH
            else -> Urgency.NORMAL
        }
    }

    fun reminderDate(expiry: LocalDate, stage: ReminderStage): LocalDate = when (stage) {
        ReminderStage.DAY -> expiry
        ReminderStage.WEEK -> expiry.minusWeeks(1)
        ReminderStage.MONTH -> expiry.minusMonths(1)
        ReminderStage.TWO_MONTHS -> expiry.minusMonths(2)
        ReminderStage.THREE_MONTHS -> expiry.minusMonths(3)
    }

    fun enabledStages(item: FoodItem): List<ReminderStage> = buildList {
        if (item.remindDay) add(ReminderStage.DAY)
        if (item.remindWeek) add(ReminderStage.WEEK)
        if (item.remindMonth) add(ReminderStage.MONTH)
        if (item.remindTwoMonths) add(ReminderStage.TWO_MONTHS)
        if (item.remindThreeMonths) add(ReminderStage.THREE_MONTHS)
    }
}

object FoodQuantities {
    fun parse(raw: String?): BigDecimal? = raw?.let { runCatching { BigDecimal(it) }.getOrNull() }
    fun step(raw: String?, delta: Int): BigDecimal? = parse(raw)?.add(BigDecimal.valueOf(delta.toLong()))
    fun storageValue(value: BigDecimal): String = value.stripTrailingZeros().toPlainString()
}

object FoodPicker {
    fun scopedCandidates(
        items: List<FoodItem>,
        tags: Set<String> = emptySet(),
        customLabels: Set<String> = emptySet(),
        locations: Set<String> = emptySet(),
        selectedIds: Set<Long>? = null,
    ): List<FoodItem> = items.asSequence()
        .filter { it.status == FoodStatus.ACTIVE }
        .filter { selectedIds == null || it.id in selectedIds }
        .filter { tags.isEmpty() || it.tag in tags }
        .filter { customLabels.isEmpty() || it.customLabel in customLabels }
        .filter { locations.isEmpty() || it.location in locations }
        .sortedBy { it.expiryDate }
        .toList()

    fun candidates(items: List<FoodItem>, previousIds: List<Long>): List<FoodItem> {
        val active = items.filter { it.status == FoodStatus.ACTIVE }
        if (active.size <= 3) return active
        val excluded = previousIds.takeLast(2).toSet()
        return active.filterNot { it.id in excluded }
    }

    fun expiryWeight(item: FoodItem, today: LocalDate = LocalDate.now()): Int {
        val days = FoodDates.daysBetween(today, item.expiryDate)
        return when {
            days < 0 -> 12
            days == 0 -> 10
            days <= 3 -> 8
            days <= 7 -> 6
            days <= 30 -> 3
            else -> 1
        }
    }

    fun choose(items: List<FoodItem>, previousIds: List<Long>, today: LocalDate = LocalDate.now(), random: Random = Random.Default): FoodItem? {
        val candidates = candidates(items, previousIds)
        if (candidates.isEmpty()) return null
        val weights = candidates.map { expiryWeight(it, today) }
        var ticket = random.nextInt(weights.sum())
        candidates.forEachIndexed { index, item ->
            ticket -= weights[index]
            if (ticket < 0) return item
        }
        return candidates.last()
    }
}

data class FoodFilter(
    val query: String = "",
    val tags: Set<String> = emptySet(),
    val customLabels: Set<String> = emptySet(),
    val locations: Set<String> = emptySet(),
    val quantityUnits: Set<String> = emptySet(),
    val ascending: Boolean = true,
    val window: ExpiryWindow = ExpiryWindow.ALL,
    val sort: FoodSort = FoodSort.EXPIRY,
)

enum class ExpiryWindow { ALL, WEEK, MONTH, LATER }
enum class FoodSort { EXPIRY, CREATED, NAME, LABEL }

fun List<FoodItem>.applyFilter(filter: FoodFilter, today: LocalDate = LocalDate.now()): List<FoodItem> = asSequence()
    .filter { filter.query.isBlank() || listOfNotNull(it.name, it.tag, it.customLabel).any { value -> value.contains(filter.query.trim(), ignoreCase = true) } }
    .filter { filter.tags.isEmpty() || it.tag in filter.tags }
    .filter { filter.customLabels.isEmpty() || it.customLabel in filter.customLabels }
    .filter { filter.locations.isEmpty() || it.location in filter.locations }
    .filter { filter.quantityUnits.isEmpty() || it.quantityUnit in filter.quantityUnits }
    .filter {
        val days = FoodDates.daysBetween(today, it.expiryDate)
        when (filter.window) {
            ExpiryWindow.ALL -> true
            ExpiryWindow.WEEK -> days in 0..7
            ExpiryWindow.MONTH -> days in 0..30
            ExpiryWindow.LATER -> days > 30
        }
    }
    .sortedWith(when (filter.sort) {
        FoodSort.EXPIRY -> if (filter.ascending) compareBy { it.expiryDate } else compareByDescending { it.expiryDate }
        FoodSort.CREATED -> if (filter.ascending) compareBy { it.createdAt } else compareByDescending { it.createdAt }
        FoodSort.NAME -> compareBy<FoodItem> { it.name.lowercase() }.thenBy { it.expiryDate }
        FoodSort.LABEL -> compareBy<FoodItem> { it.customLabel.isNullOrBlank() }.thenBy { it.customLabel.orEmpty().lowercase() }.thenBy { it.expiryDate }
    })
    .toList()
