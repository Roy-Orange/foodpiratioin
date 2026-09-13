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
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex

enum class AppTab { INVENTORY, HISTORY }
enum class HistorySection { EXPIRED, CONSUMED, DISCARDED }
enum class DateField { PRODUCTION, SHELF_LIFE, EXPIRY }
enum class FormNameSource { LOCAL, OPEN_FOOD_FACTS }

data class FormState(
    val editingId: Long = 0, val name: String = "", val barcode: String? = null, val nameSource: FormNameSource? = null, val barcodeMessage: String? = null, val lookupInProgress: Boolean = false, val tag: String = "", val customLabel: String = "",
    val productionDate: LocalDate? = null, val shelfLifeValue: String = "", val shelfLifeUnit: ShelfLifeUnit = ShelfLifeUnit.DAYS,
    val expiryDate: LocalDate? = null, val location: String = "", val quantity: String = "", val quantityUnit: String = "", val photoPath: String? = null,
    val remindDay: Boolean = true, val remindWeek: Boolean = true, val remindMonth: Boolean = false, val remindTwoMonths: Boolean = false, val remindThreeMonths: Boolean = false,
    val derivedField: DateField? = null, val inheritedSummary: String? = null, val error: String? = null, val nameError: String? = null, val expiryError: String? = null, val quantityError: String? = null,
)

data class BackupUiState(val summary: BackupSummary? = null, val source: Uri? = null, val shareUri: Uri? = null, val busy: Boolean = false, val message: String? = null)

internal fun repurchaseForm(item:FoodItem):FormState {
    val positiveQuantity=item.quantity?.let(FoodQuantities::parse)?.takeIf{it>BigDecimal.ZERO}
    val quantity=positiveQuantity?.let(FoodQuantities::storageValue).orEmpty()
    val unit=item.quantityUnit.orEmpty().takeIf{quantity.isNotEmpty()}.orEmpty()
    val inherited=listOfNotNull(item.tag?.let{"类别 $it"},item.location?.let{"位置 $it"},quantity.takeIf(String::isNotEmpty)?.let{"数量 $it${unit.takeIf(String::isNotEmpty)?.let{" $it"}.orEmpty()}"}).joinToString(" · ").ifBlank{"名称和提醒设置"}
    return FormState(name=item.name,barcode=item.barcode,tag=item.tag.orEmpty(),customLabel=item.customLabel.orEmpty(),location=item.location.orEmpty(),quantity=quantity,quantityUnit=unit,remindDay=item.remindDay,remindWeek=item.remindWeek,remindMonth=item.remindMonth,inheritedSummary=inherited)
}

internal fun continuationForm(form:FormState)=FormState(tag=form.tag,customLabel=form.customLabel,location=form.location,remindDay=form.remindDay,remindWeek=form.remindWeek,remindMonth=form.remindMonth)

internal fun choicesByUsage(choices: List<String>, usedValues: List<String?>): List<String> {
    val counts = usedValues.filterNotNull().groupingBy { it }.eachCount()
    return choices.distinct().withIndex()
        .sortedWith(compareByDescending<IndexedValue<String>> { counts[it.value] ?: 0 }.thenBy { it.index })
        .map { it.value }
}

data class UiState(
    val tab: AppTab = AppTab.INVENTORY, val historySection: HistorySection = HistorySection.EXPIRED, val showForm: Boolean = false, val showScanner: Boolean = false, val showSettings: Boolean = false, val detailFoodId: Long? = null, val detailSnapshot: FoodItem? = null, val foods: List<FoodItem> = emptyList(), val inventoryFilter: FoodFilter = FoodFilter(), val historyFilter: FoodFilter = FoodFilter(), val isRefreshingInventory: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val form: FormState = FormState(), val formBaseline: FormState = FormState(), val isSaving: Boolean = false, val reminderTime: ReminderTime = ReminderTime(), val themeMode: AppThemeMode = AppThemeMode.SYSTEM, val selectedFoodIds: Set<Long> = emptySet(), val savedMessage: String? = null, val undoEventIds: List<Long> = emptyList(), val detailEvents: List<FoodEvent> = emptyList(), val customCategories: List<String> = emptyList(), val customLocations: List<String> = emptyList(), val customUnits: List<String> = emptyList(), val backup: BackupUiState = BackupUiState(),
) {
    val categories get() = choicesByUsage(DefaultFoodTags + customCategories + foods.mapNotNull { it.tag }, foods.map { it.tag })
    val customLabels get() = foods.sortedByDescending { it.createdAt }.mapNotNull { it.customLabel }.distinct()
    val locations get() = choicesByUsage(DefaultFoodLocations + customLocations + foods.mapNotNull { it.location }, foods.map { it.location })
    val quantityUnits get() = choicesByUsage(DefaultQuantityUnits + customUnits + foods.mapNotNull { it.quantityUnit }, foods.map { it.quantityUnit })
    val filter get() = if (tab == AppTab.INVENTORY) inventoryFilter else historyFilter
    fun withFilter(value: FoodFilter) = if (tab == AppTab.INVENTORY) copy(inventoryFilter = value)
        else copy(historyFilter = value.copy(window = ExpiryWindow.ALL))
    val filteredFoods get() = foods.applyFilter(filter, today)
    private val unfilteredInventoryFoods get() = foods.filter { it.status == FoodStatus.ACTIVE && !it.expiryDate.isBefore(today) }
    val inventoryFoods get() = foods.applyFilter(inventoryFilter, today).filter { it.status == FoodStatus.ACTIVE && !it.expiryDate.isBefore(today) }
    private val historyFoods get() = foods.applyFilter(historyFilter.copy(window = ExpiryWindow.ALL), today)
    val expiredFoods get() = historyFoods.filter { it.status == FoodStatus.ACTIVE && it.expiryDate.isBefore(today) }
    val weekFoods get() = inventoryFoods.filter { FoodDates.daysBetween(today, it.expiryDate) in 0..7 }
    val todayCount get() = unfilteredInventoryFoods.count { it.expiryDate == today }
    val nextSevenDaysCount get() = unfilteredInventoryFoods.count { FoodDates.daysBetween(today, it.expiryDate) in 0..7 }
    val monthFoods get() = inventoryFoods.filter { FoodDates.daysBetween(today, it.expiryDate) in 8..30 }
    val laterFoods get() = inventoryFoods.filter { FoodDates.daysBetween(today, it.expiryDate) > 30 }
    val activeFoods get() = inventoryFoods
    val consumedFoods get() = historyFoods.filter { it.status == FoodStatus.CONSUMED }
    val discardedFoods get() = historyFoods.filter { it.status == FoodStatus.DISCARDED }
    val hasFilters get() = filter.query.isNotBlank() || filter.tags.isNotEmpty() || filter.customLabels.isNotEmpty() || filter.locations.isNotEmpty() || filter.quantityUnits.isNotEmpty() || filter.window != ExpiryWindow.ALL || filter.sort != FoodSort.EXPIRY || !filter.ascending
    val selectionMode get() = selectedFoodIds.isNotEmpty()
    val selectedFoods get() = foods.filter { it.id in selectedFoodIds }
    val detailFood get() = foods.firstOrNull { it.id == detailFoodId } ?: detailSnapshot?.takeIf { it.id == detailFoodId }
}

class MainViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: FoodRepository = (application as FoodpirationApplication).repository,
    private val productLookup: ProductLookupService = (application as FoodpirationApplication).productLookup,
) : AndroidViewModel(application) {
    private val app = application as FoodpirationApplication
    private val preferences = ReminderPreferences(application)
    private val backups = BackupManager(application, repository)
    private val photos = app.photoStore
    private val appPreferences = application.getSharedPreferences("app_settings", android.content.Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = mutable.asStateFlow()
    private var detailEventsJob: Job? = null
    private val saveMutex = Mutex()
    private var photoImportGeneration = 0L
    private var barcodeLookupJob: Job? = null
    private var barcodeLookupGeneration = 0L

    private fun cancelBarcodeLookup() {
        barcodeLookupGeneration++
        barcodeLookupJob?.cancel()
    }

    fun refreshToday(today: LocalDate = LocalDate.now()) = mutable.update { it.copy(today = today) }

    init {
        mutable.update { it.copy(
            themeMode = runCatching { AppThemeMode.valueOf(appPreferences.getString("theme", AppThemeMode.SYSTEM.name)!!) }.getOrDefault(AppThemeMode.SYSTEM),
            customCategories = readDictionary("categories"), customLocations = readDictionary("locations"), customUnits = readDictionary("units"),
        ) }
        viewModelScope.launch { combine(repository.foods, preferences.time) { foods, time -> foods to time }.collect { (foods, time) -> mutable.update { it.copy(foods = foods, reminderTime = time) } } }
    }

    fun selectTab(tab: AppTab) = mutable.update { it.copy(tab = tab, showForm = false, showScanner = false, showSettings = false, detailFoodId = null, selectedFoodIds = emptySet()) }
    fun selectHistorySection(section: HistorySection) = mutable.update { it.copy(historySection = section) }
    fun showExpiredHistory() = mutable.update { state ->
        state.copy(
            tab = AppTab.HISTORY,
            historySection = HistorySection.EXPIRED,
            showForm = false,
            showScanner = false,
            showSettings = false,
            detailFoodId = null,
            selectedFoodIds = emptySet(),
            historyFilter = state.historyFilter.copy(
                query = "",
                tags = emptySet(),
                customLabels = emptySet(),
                locations = emptySet(),
                quantityUnits = emptySet(),
                window = ExpiryWindow.ALL,
            ),
        )
    }
    fun consumeSavedMessage() = mutable.update { it.copy(savedMessage = null, undoEventIds = emptyList()) }
    fun openNew() = openForm(FormState())
    fun openScanner() {
        cancelBarcodeLookup()
        mutable.update { it.copy(showScanner = true, showForm = false, showSettings = false, detailFoodId = null, selectedFoodIds = emptySet(), form = FormState(), formBaseline = FormState()) }
    }
    fun rescanBarcode() = mutable.update { it.copy(showScanner = true) }
    fun closeScanner() = mutable.update { it.copy(showScanner = false) }
    fun manualFromScanner() {
        cancelBarcodeLookup()
        mutable.update {
            val form = it.form.copy(barcode = null, nameSource = null, barcodeMessage = null, lookupInProgress = false)
            it.copy(showScanner = false, showForm = true, form = form)
        }
    }
    fun acceptScannedBarcode(raw: String) {
        val barcode = BarcodeNormalizer.normalize(raw)
        if (barcode == null) {
            mutable.update { it.copy(savedMessage = "无法识别这个商品条码，请重新扫描") }
            return
        }
        cancelBarcodeLookup()
        val generation = barcodeLookupGeneration
        val initial = state.value.form.copy(
            barcode = barcode,
            name = "",
            nameSource = null,
            barcodeMessage = "正在查询商品名称…",
            lookupInProgress = true,
            error = null,
            nameError = null,
        )
        mutable.update { it.copy(showScanner = false, showForm = true, form = initial) }
        barcodeLookupJob = viewModelScope.launch {
            val local = repository.getBarcodeEntry(barcode)
            if (local != null) {
                mutable.update { current ->
                    if (generation != barcodeLookupGeneration || current.form.barcode != barcode) current else {
                        val canFill = current.form.name.isBlank()
                        val updated = current.form.copy(
                            name = if (canFill) local.preferredName else current.form.name,
                            nameSource = if (canFill) FormNameSource.LOCAL else current.form.nameSource,
                            barcodeMessage = if (canFill) "来自本机记录" else "名称已由你修改",
                            lookupInProgress = false,
                        )
                        current.copy(form = updated)
                    }
                }
                return@launch
            }
            runCatching { productLookup.lookup(barcode) }
                .onSuccess { result ->
                    val remoteName = result.name
                    if (remoteName != null) repository.saveBarcodeEntry(BarcodeCatalogEntry(barcode, remoteName, BarcodeNameSource.OPEN_FOOD_FACTS))
                    mutable.update { current ->
                        if (generation != barcodeLookupGeneration || current.form.barcode != barcode) current else {
                            val canFill = current.form.name.isBlank()
                            val message = when {
                                !canFill -> "名称已由你修改"
                                remoteName == null -> "未查询到商品名称，请手动填写"
                                else -> "来自 Open Food Facts，可修改"
                            }
                            val updated = current.form.copy(
                                name = if (canFill) remoteName.orEmpty() else current.form.name,
                                nameSource = if (canFill) remoteName?.let { FormNameSource.OPEN_FOOD_FACTS } else current.form.nameSource,
                                barcodeMessage = message,
                                lookupInProgress = false,
                            )
                            current.copy(form = updated)
                        }
                    }
                }
                .onFailure {
                    mutable.update { current ->
                        if (generation != barcodeLookupGeneration || current.form.barcode != barcode) current else {
                            val updated = current.form.copy(barcodeMessage = if (current.form.name.isBlank()) "暂时无法联网查询，请手动填写" else "名称已由你修改", lookupInProgress = false)
                            current.copy(form = updated)
                        }
                    }
                }
        }
    }
    fun closeForm() {
        cancelBarcodeLookup()
        photoImportGeneration++
        val pendingPath = state.value.form.photoPath
        mutable.update { it.copy(showForm = false, showScanner = false, form = FormState(), formBaseline = FormState()) }
        viewModelScope.launch { photos.discardPending(pendingPath) }
    }
    fun openSettings() = mutable.update { it.copy(showSettings = true, showForm = false, detailFoodId = null, selectedFoodIds = emptySet()) }
    fun closeSettings() = mutable.update { it.copy(showSettings = false) }
    fun setQuery(v: String) = mutable.update { it.withFilter(it.filter.copy(query = v)) }
    fun setAscending(v: Boolean) = mutable.update { it.withFilter(it.filter.copy(ascending = v)) }
    fun setSort(v: FoodSort) = mutable.update { it.withFilter(it.filter.copy(sort = v)) }
    fun setWindow(v: ExpiryWindow) = mutable.update { it.withFilter(it.filter.copy(window = v)) }
    fun refreshInventory() = viewModelScope.launch {
        mutable.update { it.copy(isRefreshingInventory = true) }
        try {
            val foods = repository.getAll()
            mutable.update { it.copy(foods = foods) }
        } finally {
            mutable.update { it.copy(isRefreshingInventory = false) }
        }
    }
    fun toggleTag(v: String) = mutable.update { s -> s.withFilter(s.filter.copy(tags = s.filter.tags.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun toggleCustomLabel(v: String) = mutable.update { s -> s.withFilter(s.filter.copy(customLabels = s.filter.customLabels.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun toggleLocation(v: String) = mutable.update { s -> s.withFilter(s.filter.copy(locations = s.filter.locations.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun toggleQuantityUnit(v: String) = mutable.update { s -> s.withFilter(s.filter.copy(quantityUnits = s.filter.quantityUnits.toMutableSet().apply { if (!add(v)) remove(v) })) }
    fun clearFilters(keepQuery: Boolean = true) = mutable.update { it.withFilter(FoodFilter(query = if (keepQuery) it.filter.query else "")) }
    fun toggleSelection(id: Long) = mutable.update { state -> state.copy(selectedFoodIds = state.selectedFoodIds.toMutableSet().apply { if (!add(id)) remove(id) }) }
    fun clearSelection() = mutable.update { it.copy(selectedFoodIds = emptySet()) }
    fun selectAllCurrent() = mutable.update { it.copy(selectedFoodIds = it.inventoryFoods.map(FoodItem::id).toSet()) }
    fun updateForm(transform: (FormState) -> FormState) = mutable.update { it.copy(form = recalculate(transform(it.form).copy(error = null, nameError = null, expiryError = null, quantityError = null))) }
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

    fun save(continueAdding: Boolean = false) {
        if (!saveMutex.tryLock()) return
        val f = state.value.form; val expiry = f.expiryDate
        val quantity = f.quantity.trim().takeIf(String::isNotEmpty)?.let { runCatching { BigDecimal(it) }.getOrNull() }
        val nameError = "请输入食品名称".takeIf { f.name.isBlank() }
        val expiryError = when { expiry == null -> "请选择到期日"; f.productionDate != null && expiry.isBefore(f.productionDate) -> "到期日不能早于生产日期"; else -> null }
        val quantityError = when { quantity != null && quantity <= BigDecimal.ZERO -> "数量必须大于 0"; f.quantity.isNotBlank() && quantity == null -> "请输入正确的小数数量"; f.quantity.isBlank() && f.quantityUnit.isNotBlank() -> "填写单位前请先填写数量"; else -> null }
        if (nameError != null || expiryError != null || quantityError != null) {
            mutable.update { it.copy(form = f.copy(nameError = nameError, expiryError = expiryError, quantityError = quantityError)) }
            saveMutex.unlock()
            return
        }
        mutable.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                runCatching {
                    val old = f.editingId.takeIf { it != 0L }?.let { repository.get(it) }
                    val uuid = old?.uuid ?: java.util.UUID.randomUUID().toString()
                    val photoPath = photos.promote(f.photoPath, uuid)
                    repository.save(FoodItem(id=f.editingId, uuid=uuid, name=f.name.trim(), barcode=f.barcode, tag=f.tag.trim().ifBlank { null }, customLabel=f.customLabel.trim().ifBlank { null }, productionDate=f.productionDate, shelfLifeValue=f.shelfLifeValue.toIntOrNull(), shelfLifeUnit=f.shelfLifeUnit.takeIf { f.shelfLifeValue.isNotBlank() }, expiryDate=expiry!!, location=f.location.trim().ifBlank { null }, quantity=quantity?.stripTrailingZeros()?.toPlainString(), quantityUnit=f.quantityUnit.trim().ifBlank { null }, photoPath=photoPath, remindDay=f.remindDay, remindWeek=f.remindWeek, remindMonth=f.remindMonth, remindTwoMonths=f.remindTwoMonths, remindThreeMonths=f.remindThreeMonths, status=old?.status ?: FoodStatus.ACTIVE, createdAt=old?.createdAt ?: System.currentTimeMillis(), consumedAt=old?.consumedAt))
                    f.barcode?.let { repository.saveBarcodeEntry(BarcodeCatalogEntry(it, f.name.trim(), BarcodeNameSource.LOCAL)) }
                    photos.deleteIfReplaced(old?.photoPath, photoPath)
                }.onSuccess {
                    if (f.quantityUnit.isNotBlank() && f.quantityUnit !in DefaultQuantityUnits) addDictionaryValue("units", f.quantityUnit)
                    val next = if (continueAdding) continuationForm(f) else FormState()
                    val continueScanning = continueAdding && f.barcode != null
                    mutable.update { it.copy(showForm=continueAdding&&!continueScanning, showScanner=continueScanning, form=next, formBaseline=next, savedMessage=if(continueAdding)"已保存 ${f.name.trim()}，可以继续添加" else "已保存 ${f.name.trim()}") }
                }.onFailure { error ->
                    mutable.update { it.copy(form = it.form.copy(error = "保存失败：${error.message}")) }
                }
            } finally {
                mutable.update { it.copy(isSaving = false) }
                saveMutex.unlock()
            }
        }
    }

    private fun openForm(form: FormState) {
        cancelBarcodeLookup()
        photoImportGeneration++
        mutable.update { it.copy(showForm=true, showScanner=false, showSettings=false, detailFoodId=null, selectedFoodIds=emptySet(), form=form, formBaseline=form) }
    }
    fun edit(item: FoodItem) = openForm(FormState(editingId=item.id,name=item.name,barcode=item.barcode,tag=item.tag.orEmpty(),customLabel=item.customLabel.orEmpty(),productionDate=item.productionDate,shelfLifeValue=item.shelfLifeValue?.toString().orEmpty(),shelfLifeUnit=item.shelfLifeUnit?:ShelfLifeUnit.DAYS,expiryDate=item.expiryDate,location=item.location.orEmpty(),quantity=item.quantity.orEmpty(),quantityUnit=item.quantityUnit.orEmpty(),photoPath=item.photoPath,remindDay=item.remindDay,remindWeek=item.remindWeek,remindMonth=item.remindMonth,remindTwoMonths=item.remindTwoMonths,remindThreeMonths=item.remindThreeMonths,derivedField=when { item.productionDate!=null&&item.shelfLifeValue!=null->DateField.EXPIRY;item.productionDate!=null->DateField.SHELF_LIFE;item.shelfLifeValue!=null->DateField.PRODUCTION;else->null }))
    fun duplicate(item: FoodItem) = openForm(FormState(name=item.name,barcode=item.barcode,tag=item.tag.orEmpty(),customLabel=item.customLabel.orEmpty(),productionDate=item.productionDate,shelfLifeValue=item.shelfLifeValue?.toString().orEmpty(),shelfLifeUnit=item.shelfLifeUnit?:ShelfLifeUnit.DAYS,expiryDate=item.expiryDate,location=item.location.orEmpty(),quantity=item.quantity.orEmpty(),quantityUnit=item.quantityUnit.orEmpty(),remindDay=item.remindDay,remindWeek=item.remindWeek,remindMonth=item.remindMonth,remindTwoMonths=item.remindTwoMonths,remindThreeMonths=item.remindThreeMonths,derivedField=when { item.productionDate!=null&&item.shelfLifeValue!=null->DateField.EXPIRY;item.productionDate!=null->DateField.SHELF_LIFE;else->null }))
    fun repurchase(item: FoodItem) = openForm(repurchaseForm(item))
    fun delete(item: FoodItem) = viewModelScope.launch { repository.delete(item); photos.delete(item.photoPath) }
    fun consume(item: FoodItem) = recordAction("已将 ${item.name} 标记为吃完") { repository.consume(item.id) }
    fun discard(item: FoodItem) = recordAction("已将 ${item.name} 标记为丢弃") { repository.discard(item.id) }
    fun restore(item: FoodItem) = recordAction("已恢复 ${item.name}") { repository.restore(item.id) }
    fun changeQuantity(item: FoodItem, raw: String) { val n=FoodQuantities.parse(raw)?:return; if(n>BigDecimal.ZERO) viewModelScope.launch { repository.save(item.copy(quantity=FoodQuantities.storageValue(n))) } }
    fun setPhoto(uri: Uri?) = importPhoto(uri, null)
    fun setCameraPhoto(uri: Uri?, sourcePath: String) = importPhoto(uri, sourcePath)
    private fun importPhoto(uri: Uri?, cleanupSourcePath: String?) {
        if (uri == null) return
        val generation = ++photoImportGeneration
        val previous = state.value.form.photoPath
        viewModelScope.launch {
            runCatching { photos.import(uri, previous) }
                .onSuccess { path ->
                    if (generation == photoImportGeneration) mutable.update { it.copy(form=it.form.copy(photoPath=path,error=null)) }
                    else photos.discardPending(path)
                }
                .onFailure { error -> if (generation == photoImportGeneration) mutable.update { it.copy(form=it.form.copy(error="读取照片失败：${error.message}")) } }
            cleanupSourcePath?.let { java.io.File(it).delete() }
        }
    }
    fun removePhoto() { photoImportGeneration++; val path=state.value.form.photoPath; mutable.update { it.copy(form=it.form.copy(photoPath=null)) }; viewModelScope.launch { photos.discardPending(path) } }

    fun batchMark(status: FoodStatus) { val ids=state.value.selectedFoodIds; viewModelScope.launch { val events=repository.markAll(ids,status); mutable.update { it.copy(selectedFoodIds=emptySet(),savedMessage=if(status==FoodStatus.CONSUMED)"已将 ${events.size} 件食品标记为吃完" else "已将 ${events.size} 件食品标记为丢弃",undoEventIds=events) } } }
    fun batchMove(location: String?) { val ids=state.value.selectedFoodIds; viewModelScope.launch { val events=repository.moveAll(ids,location); mutable.update { it.copy(selectedFoodIds=emptySet(),savedMessage="已移动 ${events.size} 件食品",undoEventIds=events) } } }
    private fun recordAction(message:String, action:suspend()->List<Long>) = viewModelScope.launch { val events=action(); mutable.update { it.copy(savedMessage=message,undoEventIds=events) } }
    fun undoLastAction() { val ids=state.value.undoEventIds;if(ids.isEmpty())return;viewModelScope.launch{repository.undo(ids);mutable.update{it.copy(savedMessage="已撤销操作",undoEventIds=emptyList())}} }
    fun setReminderTime(time: ReminderTime)=viewModelScope.launch{preferences.set(time);ReminderScheduler.scheduleAt(getApplication(),time)}
    fun setThemeMode(mode: AppThemeMode) {
        appPreferences.edit().putString("theme", mode.name).apply()
        mutable.update { it.copy(themeMode = mode) }
    }

    fun pickTodayMeal(candidates: List<FoodItem> = state.value.activeFoods): FoodItem? {
        val history = appPreferences.getString("meal_picker_history", "").orEmpty().split(',').mapNotNull(String::toLongOrNull).takeLast(2)
        val result = FoodPicker.choose(candidates, history) ?: return null
        appPreferences.edit().putString("meal_picker_history", (history + result.id).takeLast(2).joinToString(",")).apply()
        return result
    }

    private fun readDictionary(key: String): List<String> = appPreferences.getStringSet("dictionary_$key", emptySet()).orEmpty().sorted()
    fun addDictionaryValue(key: String, raw: String) {
        val value = raw.trim(); if (value.isBlank()) return
        val values = (readDictionary(key) + value).distinct().sorted()
        appPreferences.edit().putStringSet("dictionary_$key", values.toSet()).apply()
        updateDictionaries(key, values)
    }
    fun removeDictionaryValue(key: String, value: String) {
        val values = readDictionary(key).filterNot { it == value }
        appPreferences.edit().putStringSet("dictionary_$key", values.toSet()).apply()
        updateDictionaries(key, values)
    }
    fun addAndSelectCategory(raw: String) {
        val value = raw.trim(); if (value.isBlank()) return
        addDictionaryValue("categories", value)
        updateForm { it.copy(tag = value) }
    }
    fun addAndSelectLocation(raw: String) {
        val value = raw.trim(); if (value.isBlank()) return
        addDictionaryValue("locations", value)
        updateForm { it.copy(location = value) }
    }
    fun addAndSelectUnit(raw: String) {
        val value = raw.trim(); if (value.isBlank()) return
        addDictionaryValue("units", value)
        updateForm { it.copy(quantityUnit = value) }
    }
    fun removeCategory(value: String) {
        if (state.value.foods.any { it.tag == value }) return
        removeDictionaryValue("categories", value)
        updateForm { if (it.tag == value) it.copy(tag = "") else it }
    }
    fun removeLocation(value: String) {
        if (state.value.foods.any { it.location == value }) return
        removeDictionaryValue("locations", value)
        updateForm { if (it.location == value) it.copy(location = "") else it }
    }
    fun removeUnit(value: String) {
        if (state.value.foods.any { it.quantityUnit == value }) return
        removeDictionaryValue("units", value)
        updateForm { if (it.quantityUnit == value) it.copy(quantityUnit = "") else it }
    }
    fun showFoodsUsingCategory(value: String) = showFoodsUsing(FoodFilter(tags = setOf(value))) { it.tag == value }
    fun showFoodsUsingLocation(value: String) = showFoodsUsing(FoodFilter(locations = setOf(value))) { it.location == value }
    fun showFoodsUsingUnit(value: String) = showFoodsUsing(FoodFilter(quantityUnits = setOf(value))) { it.quantityUnit == value }
    private fun showFoodsUsing(filter: FoodFilter, matches: (FoodItem) -> Boolean) {
        val matching = state.value.foods.filter(matches)
        if (matching.isEmpty()) return
        closeForm()
        mutable.update { state ->
            val today = LocalDate.now()
            state.copy(
                tab = if (matching.any { food -> food.status == FoodStatus.ACTIVE && !food.expiryDate.isBefore(today) }) AppTab.INVENTORY else AppTab.HISTORY,
            ).withFilter(filter)
        }
    }
    private fun updateDictionaries(key: String, values: List<String>) = mutable.update { state -> when (key) {
        "categories" -> state.copy(customCategories = values)
        "locations" -> state.copy(customLocations = values)
        "units" -> state.copy(customUnits = values)
        else -> state
    } }

    fun openDetails(item: FoodItem) {
        detailEventsJob?.cancel()
        mutable.update { it.copy(detailFoodId=item.id,detailSnapshot=item,showForm=false,showSettings=false,selectedFoodIds=emptySet(),detailEvents=emptyList()) }
        detailEventsJob = viewModelScope.launch { repository.events(item.id).collect { events -> mutable.update { it.copy(detailEvents=events) } } }
    }
    fun closeDetails() { detailEventsJob?.cancel(); mutable.update { it.copy(detailFoodId=null,detailSnapshot=null,detailEvents=emptyList()) } }

    fun exportBackup(tree: Uri) = viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true))}; runCatching{backups.export(tree)}.onSuccess{n->mutable.update{it.copy(backup=BackupUiState(message="已导出 $n"))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="导出失败：${e.message}"))}} }
    fun shareBackup() = viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true,message=null))};runCatching{backups.createShareUri()}.onSuccess{uri->mutable.update{it.copy(backup=BackupUiState(shareUri=uri))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="生成分享备份失败：${e.message}"))}} }
    fun consumeShareBackup() = mutable.update { it.copy(backup=it.backup.copy(shareUri=null)) }
    fun inspectBackup(uri: Uri) = viewModelScope.launch { mutable.update{it.copy(backup=BackupUiState(busy=true))}; runCatching{backups.inspect(uri)}.onSuccess{s->mutable.update{it.copy(backup=BackupUiState(summary=s,source=uri))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="无法读取备份：${e.message}"))}} }
    fun restoreBackup(mode: RestoreMode) { val uri=state.value.backup.source?:return; viewModelScope.launch { mutable.update{it.copy(backup=it.backup.copy(busy=true))}; runCatching{backups.restore(uri,mode)}.onSuccess{n->ReminderScheduler.schedule(getApplication());mutable.update{it.copy(backup=BackupUiState(message="已恢复 $n 条食品"))}}.onFailure{e->mutable.update{it.copy(backup=BackupUiState(message="恢复失败：${e.message}"))}} } }
    fun clearBackupMessage()=mutable.update{it.copy(backup=BackupUiState())}

    fun openFood(id: Long) = viewModelScope.launch {
        repository.get(id)?.let { item ->
            mutable.update {
                val isCurrentInventory = item.status == FoodStatus.ACTIVE && !item.expiryDate.isBefore(LocalDate.now())
                it.copy(showSettings=false, tab=if(isCurrentInventory) AppTab.INVENTORY else AppTab.HISTORY)
            }
            openDetails(item)
        }
    }
}
