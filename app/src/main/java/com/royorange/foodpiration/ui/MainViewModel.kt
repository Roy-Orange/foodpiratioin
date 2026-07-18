package com.royorange.foodpiration.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.royorange.foodpiration.FoodpirationApplication
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.*
import com.royorange.foodpiration.notifications.*
import com.royorange.foodpiration.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

enum class AppTab { INVENTORY, HISTORY }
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
    val tab: AppTab = AppTab.INVENTORY, val showForm: Boolean = false, val showSettings: Boolean = false, val foods: List<FoodItem> = emptyList(), val filter: FoodFilter = FoodFilter(),
    val form: FormState = FormState(), val reminderTime: ReminderTime = ReminderTime(), val themeMode: AppThemeMode = AppThemeMode.SYSTEM, val selectedFoodIds: Set<Long> = emptySet(), val savedMessage: String? = null, val backup: BackupUiState = BackupUiState(),
) {
    val tags get() = (foods.sortedByDescending { it.createdAt }.mapNotNull { it.tag } + DefaultFoodTags).distinct()
    val locations get() = (foods.sortedByDescending { it.createdAt }.mapNotNull { it.location } + DefaultFoodLocations).distinct()
    val filteredFoods get() = foods.applyFilter(filter)
    val inventoryFoods get() = filteredFoods.filter { it.status == FoodStatus.ACTIVE }
    val expiredFoods get() = inventoryFoods.filter { it.expiryDate.isBefore(LocalDate.now()) }
    val weekFoods get() = inventoryFoods.filter { FoodDates.daysBetween(LocalDate.now(), it.expiryDate) in 0..7 }
    val monthFoods get() = inventoryFoods.filter { FoodDates.daysBetween(LocalDate.now(), it.expiryDate) in 8..30 }
    val laterFoods get() = inventoryFoods.filter { FoodDates.daysBetween(LocalDate.now(), it.expiryDate) > 30 }
    val activeFoods get() = inventoryFoods.filterNot { it.expiryDate.isBefore(LocalDate.now()) }
    val consumedFoods get() = filteredFoods.filter { it.status == FoodStatus.CONSUMED }.sortedByDescending { it.consumedAt }
    val discardedFoods get() = filteredFoods.filter { it.status == FoodStatus.DISCARDED }.sortedByDescending { it.consumedAt }
    val hasFilters get() = filter.query.isNotBlank() || filter.tags.isNotEmpty() || filter.locations.isNotEmpty() || filter.window != ExpiryWindow.ALL
    val selectionMode get() = selectedFoodIds.isNotEmpty()
    val selectedFoods get() = foods.filter { it.id in selectedFoodIds }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FoodpirationApplication
    private val repository = app.repository
    private val preferences = ReminderPreferences(application)
    private val backups = BackupManager(application, repository)
    private val photos = app.photoStore
    private val appPreferences = application.getSharedPreferences("app_settings", android.content.Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = mutable.asStateFlow()

    init {
        mutable.update { it.copy(themeMode = runCatching { AppThemeMode.valueOf(appPreferences.getString("theme", AppThemeMode.SYSTEM.name)!!) }.getOrDefault(AppThemeMode.SYSTEM)) }
        viewModelScope.launch { combine(repository.foods, preferences.time) { foods, time -> foods to time }.collect { (foods, time) -> mutable.update { it.copy(foods = foods, reminderTime = time) } } }
    }

    fun selectTab(tab: AppTab) = mutable.update { it.copy(tab = tab, showForm = false, showSettings = false, selectedFoodIds = emptySet(), savedMessage = null) }
    fun consumeSavedMessage() = mutable.update { it.copy(savedMessage = null) }
    fun openNew() = mutable.update { it.copy(showForm = true, showSettings = false, selectedFoodIds = emptySet(), form = FormState()) }
    fun closeForm() {
        val pendingPath = state.value.form.photoPath
        mutable.update { it.copy(showForm = false, form = FormState()) }
        viewModelScope.launch { photos.discardPending(pendingPath) }
    }
    fun openSettings() = mutable.update { it.copy(showSettings = true, showForm = false, selectedFoodIds = emptySet()) }
    fun closeSettings() = mutable.update { it.copy(showSettings = false) }
    fun setQuery(v: String) = mutable.update { it.copy(filter = it.filter.copy(query = v)) }
    fun setAscending(v: Boolean) = mutable.update { it.copy(filter = it.filter.copy(ascending = v)) }
    fun setWindow(v: ExpiryWindow) = mutable.update { it.copy(filter = it.filter.copy(window = v)) }
    fun toggleTag(v: String) = mutable.update { s -> s.copy(filter = s.filter.copy(tags = s.filter.tags.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun toggleLocation(v: String) = mutable.update { s -> s.copy(filter = s.filter.copy(locations = s.filter.locations.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun clearFilters(keepQuery: Boolean = true) = mutable.update { it.copy(filter = FoodFilter(query = if (keepQuery) it.filter.query else "")) }
    fun toggleSelection(id: Long) = mutable.update { state -> state.copy(selectedFoodIds = state.selectedFoodIds.toMutableSet().apply { if (!add(id)) remove(id) }) }
    fun clearSelection() = mutable.update { it.copy(selectedFoodIds = emptySet()) }
    fun selectAllCurrent() = mutable.update { it.copy(selectedFoodIds = it.inventoryFoods.map(FoodItem::id).toSet()) }
    fun updateForm(transform: (FormState) -> FormState) = mutable.update { it.copy(form = recalculate(transform(it.form).copy(error = null))) }
    fun setProduction(v: LocalDate?) = updateDate(DateField.PRODUCTION, v)
    fun setExpiry(v: LocalDate?) = updateDate(DateField.EXPIRY, v)
    fun setShelfLife(v: String) = updateForm { if (it.derivedField == DateField.SHELF_LIFE) it else it.copy(shelfLifeValue = v.filter(Char::isDigit)) }
    fun setShelfLifeUnit(v: ShelfLifeUnit) = updateForm { it.copy(shelfLifeUnit = v) }
    private fun updateDate(f: DateField, v: LocalDate?) = updateForm { if (it.derivedField == f) it else when (f) { DateField.PRODUCTION -> it.copy(productionDate = v); DateField.EXPIRY -> it.copy(expiryDate = v); else -> it } }

    fun clearDateField(field: DateField) { mutable.update { s ->
        var f = s.form
        f.derivedField?.takeIf { it != field }?.let { derived -> f = clearField(f, derived).copy(derivedField = null) }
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
        val error = when { f.name.isBlank() -> "请输入食品名称"; expiry == null -> "请选择到期日"; f.productionDate != null && expiry.isBefore(f.productionDate) -> "到期日不能早于生产日期"; quantity != null && quantity <= BigDecimal.ZERO -> "数量必须大于 0"; f.quantity.isNotBlank() && quantity == null -> "请输入正确的小数数量"; f.quantity.isBlank() && f.quantityUnit.isNotBlank() -> "填写单位前请先填写数量"; else -> null }
        if (error != null) { mutable.update { it.copy(form = f.copy(error = error)) }; return }
        viewModelScope.launch {
            val old = f.editingId.takeIf { it != 0L }?.let { repository.get(it) }
            val uuid = old?.uuid ?: java.util.UUID.randomUUID().toString()
            runCatching {
                val photoPath = photos.promote(f.photoPath, uuid)
                repository.save(FoodItem(id=f.editingId, uuid=uuid, name=f.name.trim(), tag=f.tag.trim().ifBlank { null }, productionDate=f.productionDate, shelfLifeValue=f.shelfLifeValue.toIntOrNull(), shelfLifeUnit=f.shelfLifeUnit.takeIf { f.shelfLifeValue.isNotBlank() }, expiryDate=expiry!!, location=f.location.trim().ifBlank { null }, quantity=quantity?.stripTrailingZeros()?.toPlainString(), quantityUnit=f.quantityUnit.trim().ifBlank { null }, photoPath=photoPath, remindDay=f.remindDay, remindWeek=f.remindWeek, remindMonth=f.remindMonth, remindTwoMonths=f.remindTwoMonths, remindThreeMonths=f.remindThreeMonths, status=old?.status ?: FoodStatus.ACTIVE, createdAt=old?.createdAt ?: System.currentTimeMillis(), consumedAt=old?.consumedAt))
                photos.deleteIfReplaced(old?.photoPath, photoPath)
            }.onSuccess {
                mutable.update { it.copy(showForm=false, form=FormState(), savedMessage="已保存 ${f.name.trim()}") }
            }.onFailure { error ->
                mutable.update { it.copy(form = it.form.copy(error = "保存失败：${error.message}")) }
            }
        }
    }

    fun edit(item: FoodItem) = mutable.update { it.copy(showForm=true, showSettings=false, selectedFoodIds=emptySet(), form=FormState(editingId=item.id,name=item.name,tag=item.tag.orEmpty(),productionDate=item.productionDate,shelfLifeValue=item.shelfLifeValue?.toString().orEmpty(),shelfLifeUnit=item.shelfLifeUnit?:ShelfLifeUnit.DAYS,expiryDate=item.expiryDate,location=item.location.orEmpty(),quantity=item.quantity.orEmpty(),quantityUnit=item.quantityUnit.orEmpty(),photoPath=item.photoPath,remindDay=item.remindDay,remindWeek=item.remindWeek,remindMonth=item.remindMonth,remindTwoMonths=item.remindTwoMonths,remindThreeMonths=item.remindThreeMonths,derivedField=when { item.productionDate!=null&&item.shelfLifeValue!=null->DateField.EXPIRY;item.productionDate!=null->DateField.SHELF_LIFE;item.shelfLifeValue!=null->DateField.PRODUCTION;else->null })) }
    fun duplicate(item: FoodItem) = mutable.update { it.copy(showForm=true, showSettings=false, selectedFoodIds=emptySet(), form=FormState(name=item.name,tag=item.tag.orEmpty(),productionDate=item.productionDate,shelfLifeValue=item.shelfLifeValue?.toString().orEmpty(),shelfLifeUnit=item.shelfLifeUnit?:ShelfLifeUnit.DAYS,expiryDate=item.expiryDate,location=item.location.orEmpty(),quantity=item.quantity.orEmpty(),quantityUnit=item.quantityUnit.orEmpty(),remindDay=item.remindDay,remindWeek=item.remindWeek,remindMonth=item.remindMonth,remindTwoMonths=item.remindTwoMonths,remindThreeMonths=item.remindThreeMonths,derivedField=when { item.productionDate!=null&&item.shelfLifeValue!=null->DateField.EXPIRY;item.productionDate!=null->DateField.SHELF_LIFE;else->null })) }
    fun delete(item: FoodItem) = viewModelScope.launch { repository.delete(item); photos.delete(item.photoPath) }
    fun consume(item: FoodItem) = viewModelScope.launch { repository.consume(item.id) }
    fun discard(item: FoodItem) = viewModelScope.launch { repository.discard(item.id) }
    fun restore(item: FoodItem) = viewModelScope.launch { repository.restore(item.id) }
    fun changeQuantity(item: FoodItem, raw: String) { val n=FoodQuantities.parse(raw)?:return; if(n>BigDecimal.ZERO) viewModelScope.launch { repository.save(item.copy(quantity=FoodQuantities.storageValue(n))) } }
    fun setPhoto(uri: Uri?) = importPhoto(uri, null)
    fun setCameraPhoto(uri: Uri?, sourcePath: String) = importPhoto(uri, sourcePath)
    private fun importPhoto(uri: Uri?, cleanupSourcePath: String?) { if(uri==null)return; viewModelScope.launch { runCatching { photos.import(uri, state.value.form.photoPath) }.onSuccess { path -> mutable.update{it.copy(form=it.form.copy(photoPath=path,error=null))} }.onFailure { e -> mutable.update{it.copy(form=it.form.copy(error="读取照片失败：${e.message}"))} }; cleanupSourcePath?.let { java.io.File(it).delete() } } }
    fun removePhoto() { val path=state.value.form.photoPath; mutable.update { it.copy(form=it.form.copy(photoPath=null)) }; viewModelScope.launch { photos.discardPending(path) } }

    fun batchMark(status: FoodStatus) { val ids=state.value.selectedFoodIds; viewModelScope.launch { val count=repository.markAll(ids,status); mutable.update { it.copy(selectedFoodIds=emptySet(),savedMessage=if(status==FoodStatus.CONSUMED)"已将 $count 件食品标记为吃完" else "已将 $count 件食品标记为丢弃") } } }
    fun batchMove(location: String?) { val ids=state.value.selectedFoodIds; viewModelScope.launch { val count=repository.moveAll(ids,location); mutable.update { it.copy(selectedFoodIds=emptySet(),savedMessage="已移动 $count 件食品") } } }
    fun setReminderTime(time: ReminderTime)=viewModelScope.launch{preferences.set(time);ReminderScheduler.scheduleAt(getApplication(),time)}
    fun setThemeMode(mode: AppThemeMode) {
        appPreferences.edit().putString("theme", mode.name).apply()
        mutable.update { it.copy(themeMode = mode) }
    }

    fun exportBackup(tree: Uri) = viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true))}; runCatching{backups.export(tree)}.onSuccess{n->mutable.update{it.copy(backup=BackupUiState(message="已导出 $n"))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="导出失败：${e.message}"))}} }
    fun inspectBackup(uri: Uri) = viewModelScope.launch { mutable.update{it.copy(backup=BackupUiState(busy=true))}; runCatching{backups.inspect(uri)}.onSuccess{s->mutable.update{it.copy(backup=BackupUiState(summary=s,source=uri))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="无法读取备份：${e.message}"))}} }
    fun restoreBackup(mode: RestoreMode) { val uri=state.value.backup.source?:return; viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true))}; runCatching{backups.restore(uri,mode)}.onSuccess{n->ReminderScheduler.schedule(getApplication());mutable.update{it.copy(backup=BackupUiState(message="已恢复 $n 条食品"))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="恢复失败：${e.message}"))}} } }
    fun clearBackupMessage()=mutable.update{it.copy(backup=BackupUiState())}

    fun openFood(id: Long) = viewModelScope.launch {
        repository.get(id)?.let { item ->
            mutable.update { it.copy(showSettings=false, tab=if(item.status==FoodStatus.ACTIVE) AppTab.INVENTORY else AppTab.HISTORY) }
            edit(item)
        }
    }
}
