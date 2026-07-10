package com.royorange.foodpiration.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.royorange.foodpiration.FoodpirationApplication
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.domain.FoodFilter
import com.royorange.foodpiration.domain.applyFilter
import com.royorange.foodpiration.notifications.ReminderPreferences
import com.royorange.foodpiration.notifications.ReminderScheduler
import com.royorange.foodpiration.notifications.ReminderTime
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class AppTab { EXPIRY, INPUT }
enum class DateField { PRODUCTION, SHELF_LIFE, EXPIRY }

data class FormState(
    val editingId: Long = 0,
    val name: String = "",
    val type: FoodType? = null,
    val productionDate: LocalDate? = null,
    val shelfLifeValue: String = "",
    val shelfLifeUnit: ShelfLifeUnit = ShelfLifeUnit.DAYS,
    val expiryDate: LocalDate? = null,
    val location: FoodLocation? = null,
    val remindDay: Boolean = true,
    val remindWeek: Boolean = true,
    val remindMonth: Boolean = false,
    val remindTwoMonths: Boolean = false,
    val remindThreeMonths: Boolean = false,
    val derivedField: DateField? = null,
    val error: String? = null,
)

data class UiState(
    val tab: AppTab = AppTab.EXPIRY,
    val foods: List<FoodItem> = emptyList(),
    val filter: FoodFilter = FoodFilter(),
    val showExpired: Boolean = false,
    val form: FormState = FormState(),
    val reminderTime: ReminderTime = ReminderTime(),
    val savedMessage: String? = null,
) {
    val filteredFoods get() = foods.applyFilter(filter)
    val activeFoods get() = filteredFoods.filter { !it.expiryDate.isBefore(LocalDate.now()) }
    val expiredFoods get() = filteredFoods.filter { it.expiryDate.isBefore(LocalDate.now()) }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FoodpirationApplication
    private val repository = app.repository
    private val preferences = ReminderPreferences(application)
    private val mutable = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repository.activeFoods, preferences.time) { foods, time -> foods to time }
                .collect { (foods, time) -> mutable.update { it.copy(foods = foods, reminderTime = time) } }
        }
    }

    fun selectTab(tab: AppTab) = mutable.update {
        it.copy(tab = tab, showExpired = if (tab == AppTab.EXPIRY) it.showExpired else false, savedMessage = null)
    }

    fun setQuery(value: String) = mutable.update { it.copy(filter = it.filter.copy(query = value)) }
    fun setAscending(value: Boolean) = mutable.update { it.copy(filter = it.filter.copy(ascending = value)) }
    fun toggleType(type: FoodType) = mutable.update {
        val selected = it.filter.types.toMutableSet().apply { if (!add(type)) remove(type) }
        it.copy(filter = it.filter.copy(types = selected))
    }
    fun toggleLocation(location: FoodLocation) = mutable.update {
        val selected = it.filter.locations.toMutableSet().apply { if (!add(location)) remove(location) }
        it.copy(filter = it.filter.copy(locations = selected))
    }
    fun clearFilters() = mutable.update { it.copy(filter = FoodFilter(query = it.filter.query)) }
    fun revealExpired() = mutable.update { it.copy(showExpired = true) }
    fun hideExpired() = mutable.update { it.copy(showExpired = false) }

    fun updateForm(transform: (FormState) -> FormState) = mutable.update {
        it.copy(form = recalculate(transform(it.form).copy(error = null)))
    }

    fun setProduction(value: LocalDate?) = updateDate(DateField.PRODUCTION, value)
    fun setExpiry(value: LocalDate?) = updateDate(DateField.EXPIRY, value)
    fun setShelfLife(value: String) = updateForm { form ->
        if (form.derivedField == DateField.SHELF_LIFE) form else form.copy(shelfLifeValue = value.filter(Char::isDigit))
    }
    fun setShelfLifeUnit(value: ShelfLifeUnit) = updateForm { it.copy(shelfLifeUnit = value) }

    private fun updateDate(field: DateField, value: LocalDate?) = updateForm { form ->
        if (form.derivedField == field) form else when (field) {
            DateField.PRODUCTION -> form.copy(productionDate = value)
            DateField.EXPIRY -> form.copy(expiryDate = value)
            DateField.SHELF_LIFE -> form
        }
    }

    fun clearDateField(field: DateField) {
        mutable.update { state ->
            var form = state.form
            if (form.derivedField != null && form.derivedField != field) {
                form = when (form.derivedField) {
                    DateField.PRODUCTION -> form.copy(productionDate = null)
                    DateField.SHELF_LIFE -> form.copy(shelfLifeValue = "")
                    DateField.EXPIRY -> form.copy(expiryDate = null)
                    null -> form
                }.copy(derivedField = null)
            }
            form = when (field) {
                DateField.PRODUCTION -> form.copy(productionDate = null)
                DateField.SHELF_LIFE -> form.copy(shelfLifeValue = "")
                DateField.EXPIRY -> form.copy(expiryDate = null)
            }
            state.copy(form = recalculate(form.copy(error = null)))
        }
    }

    private fun recalculate(input: FormState): FormState {
        var form = input
        val derived = form.derivedField
        val manualCount = listOf(
            form.productionDate != null && derived != DateField.PRODUCTION,
            form.shelfLifeValue.toIntOrNull()?.let { it > 0 } == true && derived != DateField.SHELF_LIFE,
            form.expiryDate != null && derived != DateField.EXPIRY,
        ).count { it }
        if (derived != null && manualCount < 2) {
            form = when (derived) {
                DateField.PRODUCTION -> form.copy(productionDate = null)
                DateField.SHELF_LIFE -> form.copy(shelfLifeValue = "")
                DateField.EXPIRY -> form.copy(expiryDate = null)
            }.copy(derivedField = null)
        }
        if (form.derivedField == null) {
            val shelf = form.shelfLifeValue.toIntOrNull()?.takeIf { it > 0 }
            form = when {
                form.productionDate != null && shelf != null -> form.copy(
                    expiryDate = FoodDates.add(form.productionDate, shelf, form.shelfLifeUnit),
                    derivedField = DateField.EXPIRY,
                )
                form.productionDate != null && form.expiryDate != null -> {
                    val days = FoodDates.daysBetween(form.productionDate, form.expiryDate)
                    if (days >= 0) form.copy(
                        shelfLifeValue = days.toString(),
                        shelfLifeUnit = ShelfLifeUnit.DAYS,
                        derivedField = DateField.SHELF_LIFE,
                    ) else form
                }
                shelf != null && form.expiryDate != null -> form.copy(
                    productionDate = FoodDates.subtract(form.expiryDate, shelf, form.shelfLifeUnit),
                    derivedField = DateField.PRODUCTION,
                )
                else -> form
            }
        } else {
            val shelf = form.shelfLifeValue.toIntOrNull()?.takeIf { it > 0 }
            form = when (form.derivedField) {
                DateField.EXPIRY -> if (form.productionDate != null && shelf != null)
                    form.copy(expiryDate = FoodDates.add(form.productionDate, shelf, form.shelfLifeUnit)) else form
                DateField.SHELF_LIFE -> if (form.productionDate != null && form.expiryDate != null)
                    form.copy(shelfLifeValue = FoodDates.daysBetween(form.productionDate, form.expiryDate).coerceAtLeast(0).toString()) else form
                DateField.PRODUCTION -> if (form.expiryDate != null && shelf != null)
                    form.copy(productionDate = FoodDates.subtract(form.expiryDate, shelf, form.shelfLifeUnit)) else form
                null -> form
            }
        }
        return form
    }

    fun save() {
        val form = state.value.form
        val expiry = form.expiryDate
        if (form.name.isBlank()) {
            mutable.update { it.copy(form = form.copy(error = "请输入食品名称")) }
            return
        }
        if (expiry == null || form.derivedField == null) {
            mutable.update { it.copy(form = form.copy(error = "生产日期、保质期、到期日请填写任意两项")) }
            return
        }
        if (form.productionDate != null && expiry.isBefore(form.productionDate)) {
            mutable.update { it.copy(form = form.copy(error = "到期日不能早于生产日期")) }
            return
        }
        viewModelScope.launch {
            val old = form.editingId.takeIf { it != 0L }?.let { repository.get(it) }
            repository.save(FoodItem(
                id = form.editingId,
                name = form.name.trim(),
                type = form.type,
                productionDate = form.productionDate,
                shelfLifeValue = form.shelfLifeValue.toIntOrNull(),
                shelfLifeUnit = form.shelfLifeUnit,
                expiryDate = expiry,
                location = form.location,
                remindDay = form.remindDay,
                remindWeek = form.remindWeek,
                remindMonth = form.remindMonth,
                remindTwoMonths = form.remindTwoMonths,
                remindThreeMonths = form.remindThreeMonths,
                createdAt = old?.createdAt ?: System.currentTimeMillis(),
            ))
            mutable.update { it.copy(tab = AppTab.EXPIRY, form = FormState(), savedMessage = "已保存 ${form.name.trim()}") }
        }
    }

    fun edit(item: FoodItem) = mutable.update { state ->
        state.copy(
            tab = AppTab.INPUT,
            form = FormState(
                editingId = item.id,
                name = item.name,
                type = item.type,
                productionDate = item.productionDate,
                shelfLifeValue = item.shelfLifeValue?.toString().orEmpty(),
                shelfLifeUnit = item.shelfLifeUnit ?: ShelfLifeUnit.DAYS,
                expiryDate = item.expiryDate,
                location = item.location,
                remindDay = item.remindDay,
                remindWeek = item.remindWeek,
                remindMonth = item.remindMonth,
                remindTwoMonths = item.remindTwoMonths,
                remindThreeMonths = item.remindThreeMonths,
                derivedField = when {
                    item.productionDate != null && item.shelfLifeValue != null -> DateField.EXPIRY
                    item.productionDate != null -> DateField.SHELF_LIFE
                    else -> DateField.PRODUCTION
                },
            ),
        )
    }

    fun resetForm() = mutable.update { it.copy(form = FormState()) }
    fun delete(item: FoodItem) = viewModelScope.launch { repository.delete(item) }
    fun consume(item: FoodItem) = viewModelScope.launch { repository.consume(item.id) }

    fun setReminderTime(time: ReminderTime) = viewModelScope.launch {
        preferences.set(time)
        ReminderScheduler.scheduleAt(getApplication(), time)
    }
}
