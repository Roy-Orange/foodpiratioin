package com.royorange.foodpiration.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.royorange.foodpiration.FoodpirationApplication
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.*
import com.royorange.foodpiration.notifications.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

enum class AppTab { EXPIRY, ARCHIVE }
enum class DateField { PRODUCTION, SHELF_LIFE, EXPIRY }

data class FormState(
    val editingId: Long = 0, val name: String = "", val tag: String = "",
    val productionDate: LocalDate? = null, val shelfLifeValue: String = "", val shelfLifeUnit: ShelfLifeUnit = ShelfLifeUnit.DAYS,
    val expiryDate: LocalDate? = null, val location: String = "", val quantity: String = "", val quantityUnit: String = "", val photoPath: String? = null,
    val remindDay: Boolean = true, val remindWeek: Boolean = true, val remindMonth: Boolean = false, val remindTwoMonths: Boolean = false, val remindThreeMonths: Boolean = false,
    val derivedField: DateField? = null, val error: String? = null,
)

data class BackupUiState(val summary: BackupSummary? = null, val source: Uri? = null, val busy: Boolean = false, val message: String? = null)

data class UiState(
    val tab: AppTab = AppTab.EXPIRY, val showForm: Boolean = false, val foods: List<FoodItem> = emptyList(), val filter: FoodFilter = FoodFilter(),
    val form: FormState = FormState(), val reminderTime: ReminderTime = ReminderTime(), val savedMessage: String? = null, val backup: BackupUiState = BackupUiState(),
) {
    val tags get() = (DefaultFoodTags + foods.mapNotNull { it.tag }).distinct()
    val locations get() = (DefaultFoodLocations + foods.mapNotNull { it.location }).distinct()
    val filteredFoods get() = foods.applyFilter(filter)
    val activeFoods get() = filteredFoods.filter { it.status == FoodStatus.ACTIVE && !it.expiryDate.isBefore(LocalDate.now()) }
    val expiredFoods get() = filteredFoods.filter { it.status == FoodStatus.ACTIVE && it.expiryDate.isBefore(LocalDate.now()) }
    val consumedFoods get() = filteredFoods.filter { it.status == FoodStatus.CONSUMED }.sortedByDescending { it.consumedAt }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FoodpirationApplication
    private val repository = app.repository
    private val preferences = ReminderPreferences(application)
    private val backups = BackupManager(application, repository)
    private val mutable = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = mutable.asStateFlow()

    init { viewModelScope.launch { combine(repository.foods, preferences.time) { foods, time -> foods to time }.collect { (foods, time) -> mutable.update { it.copy(foods = foods, reminderTime = time) } } } }

    fun selectTab(tab: AppTab) = mutable.update { it.copy(tab = tab, showForm = false, savedMessage = null) }
    fun openNew() = mutable.update { it.copy(showForm = true, form = FormState()) }
    fun closeForm() = mutable.update { it.copy(showForm = false, form = FormState()) }
    fun setQuery(v: String) = mutable.update { it.copy(filter = it.filter.copy(query = v)) }
    fun setAscending(v: Boolean) = mutable.update { it.copy(filter = it.filter.copy(ascending = v)) }
    fun toggleTag(v: String) = mutable.update { s -> s.copy(filter = s.filter.copy(tags = s.filter.tags.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun toggleLocation(v: String) = mutable.update { s -> s.copy(filter = s.filter.copy(locations = s.filter.locations.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun clearFilters() = mutable.update { it.copy(filter = FoodFilter(query = it.filter.query)) }
    fun updateForm(transform: (FormState) -> FormState) = mutable.update { it.copy(form = recalculate(transform(it.form).copy(error = null))) }
    fun setProduction(v: LocalDate?) = updateDate(DateField.PRODUCTION, v)
    fun setExpiry(v: LocalDate?) = updateDate(DateField.EXPIRY, v)
    fun setShelfLife(v: String) = updateForm { if (it.derivedField == DateField.SHELF_LIFE) it else it.copy(shelfLifeValue = v.filter(Char::isDigit)) }
    fun setShelfLifeUnit(v: ShelfLifeUnit) = updateForm { it.copy(shelfLifeUnit = v) }
    private fun updateDate(f: DateField, v: LocalDate?) = updateForm { if (it.derivedField == f) it else when (f) { DateField.PRODUCTION -> it.copy(productionDate = v); DateField.EXPIRY -> it.copy(expiryDate = v); else -> it } }

    fun clearDateField(field: DateField) { mutable.update { s ->
        var f = s.form
        if (f.derivedField != null && f.derivedField != field) f = clearField(f, f.derivedField!!).copy(derivedField = null)
        s.copy(form = recalculate(clearField(f, field).copy(error = null)))
    } }
    private fun clearField(f: FormState, field: DateField) = when (field) { DateField.PRODUCTION -> f.copy(productionDate = null); DateField.SHELF_LIFE -> f.copy(shelfLifeValue = ""); DateField.EXPIRY -> f.copy(expiryDate = null) }
    private fun recalculate(input: FormState): FormState {
        var f = input; val derived = f.derivedField
        val manual = listOf(f.productionDate != null && derived != DateField.PRODUCTION, f.shelfLifeValue.toIntOrNull()?.let { it > 0 } == true && derived != DateField.SHELF_LIFE, f.expiryDate != null && derived != DateField.EXPIRY).count { it }
        if (derived != null && manual < 2) f = clearField(f, derived).copy(derivedField = null)
        val shelf = f.shelfLifeValue.toIntOrNull()?.takeIf { it > 0 }
        return when (f.derivedField) {
            null -> when { f.productionDate != null && shelf != null -> f.copy(expiryDate = FoodDates.add(f.productionDate, shelf, f.shelfLifeUnit), derivedField = DateField.EXPIRY)
                f.productionDate != null && f.expiryDate != null && !f.expiryDate.isBefore(f.productionDate) -> f.copy(shelfLifeValue = FoodDates.daysBetween(f.productionDate, f.expiryDate).toString(), shelfLifeUnit = ShelfLifeUnit.DAYS, derivedField = DateField.SHELF_LIFE)
                shelf != null && f.expiryDate != null -> f.copy(productionDate = FoodDates.subtract(f.expiryDate, shelf, f.shelfLifeUnit), derivedField = DateField.PRODUCTION); else -> f }
            DateField.EXPIRY -> if (f.productionDate != null && shelf != null) f.copy(expiryDate = FoodDates.add(f.productionDate, shelf, f.shelfLifeUnit)) else f
            DateField.SHELF_LIFE -> if (f.productionDate != null && f.expiryDate != null) f.copy(shelfLifeValue = FoodDates.daysBetween(f.productionDate, f.expiryDate).coerceAtLeast(0).toString()) else f
            DateField.PRODUCTION -> if (f.expiryDate != null && shelf != null) f.copy(productionDate = FoodDates.subtract(f.expiryDate, shelf, f.shelfLifeUnit)) else f
        }
    }

    fun save() {
        val f = state.value.form; val expiry = f.expiryDate
        val quantity = f.quantity.trim().takeIf(String::isNotEmpty)?.let { runCatching { BigDecimal(it) }.getOrNull() }
        val error = when { f.name.isBlank() -> "请输入食品名称"; expiry == null || f.derivedField == null -> "生产日期、保质期、到期日请填写任意两项"; f.productionDate != null && expiry.isBefore(f.productionDate) -> "到期日不能早于生产日期"; quantity != null && quantity <= BigDecimal.ZERO -> "数量必须大于 0"; f.quantity.isNotBlank() && quantity == null -> "请输入正确的小数数量"; f.quantity.isBlank() && f.quantityUnit.isNotBlank() -> "填写单位前请先填写数量"; else -> null }
        if (error != null) { mutable.update { it.copy(form = f.copy(error = error)) }; return }
        viewModelScope.launch {
            val old = f.editingId.takeIf { it != 0L }?.let { repository.get(it) }
            repository.save(FoodItem(id=f.editingId, uuid=old?.uuid ?: java.util.UUID.randomUUID().toString(), name=f.name.trim(), tag=f.tag.trim().ifBlank { null }, productionDate=f.productionDate, shelfLifeValue=f.shelfLifeValue.toIntOrNull(), shelfLifeUnit=f.shelfLifeUnit, expiryDate=expiry!!, location=f.location.trim().ifBlank { null }, quantity=quantity?.stripTrailingZeros()?.toPlainString(), quantityUnit=f.quantityUnit.trim().ifBlank { null }, photoPath=f.photoPath, remindDay=f.remindDay, remindWeek=f.remindWeek, remindMonth=f.remindMonth, remindTwoMonths=f.remindTwoMonths, remindThreeMonths=f.remindThreeMonths, status=old?.status ?: FoodStatus.ACTIVE, createdAt=old?.createdAt ?: System.currentTimeMillis(), consumedAt=old?.consumedAt))
            mutable.update { it.copy(showForm=false, form=FormState(), savedMessage="已保存 ${f.name.trim()}") }
        }
    }

    fun edit(item: FoodItem) = mutable.update { it.copy(showForm=true, form=FormState(editingId=item.id,name=item.name,tag=item.tag.orEmpty(),productionDate=item.productionDate,shelfLifeValue=item.shelfLifeValue?.toString().orEmpty(),shelfLifeUnit=item.shelfLifeUnit?:ShelfLifeUnit.DAYS,expiryDate=item.expiryDate,location=item.location.orEmpty(),quantity=item.quantity.orEmpty(),quantityUnit=item.quantityUnit.orEmpty(),photoPath=item.photoPath,remindDay=item.remindDay,remindWeek=item.remindWeek,remindMonth=item.remindMonth,remindTwoMonths=item.remindTwoMonths,remindThreeMonths=item.remindThreeMonths,derivedField=when { item.productionDate!=null&&item.shelfLifeValue!=null->DateField.EXPIRY;item.productionDate!=null->DateField.SHELF_LIFE;else->DateField.PRODUCTION })) }
    fun delete(item: FoodItem) = viewModelScope.launch { item.photoPath?.let { File(it).delete() }; repository.delete(item) }
    fun consume(item: FoodItem) = viewModelScope.launch { repository.consume(item.id) }
    fun restore(item: FoodItem) = viewModelScope.launch { repository.restore(item.id) }
    fun changeQuantity(item: FoodItem, raw: String) { val n=runCatching{BigDecimal(raw)}.getOrNull()?:return; if(n<=BigDecimal.ZERO) consume(item) else viewModelScope.launch { repository.save(item.copy(quantity=n.stripTrailingZeros().toPlainString())) } }
    fun setPhoto(uri: Uri?) { if(uri==null)return; viewModelScope.launch { runCatching { val dir=File(getApplication<Application>().filesDir,"food_photos").apply{mkdirs()}; val target=File(dir,"pending-${System.currentTimeMillis()}.jpg"); getApplication<Application>().contentResolver.openInputStream(uri)!!.use{input->target.outputStream().use(input::copyTo)}; mutable.update{it.copy(form=it.form.copy(photoPath=target.absolutePath))} }.onFailure { e -> mutable.update{it.copy(form=it.form.copy(error="读取照片失败：${e.message}"))} } } }
    fun removePhoto() = mutable.update { it.copy(form=it.form.copy(photoPath=null)) }
    fun setReminderTime(time: ReminderTime)=viewModelScope.launch{preferences.set(time);ReminderScheduler.scheduleAt(getApplication(),time)}

    fun exportBackup(tree: Uri) = viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true))}; runCatching{backups.export(tree)}.onSuccess{n->mutable.update{it.copy(backup=BackupUiState(message="已导出 $n"))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="导出失败：${e.message}"))}} }
    fun inspectBackup(uri: Uri) = viewModelScope.launch { mutable.update{it.copy(backup=BackupUiState(busy=true))}; runCatching{backups.inspect(uri)}.onSuccess{s->mutable.update{it.copy(backup=BackupUiState(summary=s,source=uri))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="无法读取备份：${e.message}"))}} }
    fun restoreBackup(mode: RestoreMode) { val uri=state.value.backup.source?:return; viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true))}; runCatching{backups.restore(uri,mode)}.onSuccess{n->ReminderScheduler.schedule(getApplication());mutable.update{it.copy(backup=BackupUiState(message="已恢复 $n 条食品"))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="恢复失败：${e.message}"))}} } }
    fun clearBackupMessage()=mutable.update{it.copy(backup=BackupUiState())}
}
