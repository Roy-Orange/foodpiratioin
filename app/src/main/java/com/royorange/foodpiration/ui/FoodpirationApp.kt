@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.*
import com.royorange.foodpiration.notifications.ReminderTime
import com.royorange.foodpiration.ui.theme.AppThemeMode
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FoodpirationApp(viewModel: MainViewModel, requestedFoodId: Long? = null) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var confirmDiscardForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FoodItem?>(null) }
    val formBaseline = remember(state.showForm, state.form.editingId) { state.form.copy(error = null) }
    val formDirty = state.showForm && state.form.copy(error = null) != formBaseline
    val closeForm = { if (formDirty) confirmDiscardForm = true else viewModel.closeForm() }

    val backupPrefs = remember { context.getSharedPreferences("backup", android.content.Context.MODE_PRIVATE) }
    val chooseBackupFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            backupPrefs.edit().putString("tree", it.toString()).apply()
            viewModel.exportBackup(it)
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(viewModel::inspectBackup) }

    LaunchedEffect(requestedFoodId) { requestedFoodId?.let(viewModel::openFood) }
    LaunchedEffect(state.savedMessage, state.backup.message) {
        (state.savedMessage ?: state.backup.message)?.let {
            snackbar.showSnackbar(it)
            if (state.savedMessage != null) viewModel.consumeSavedMessage() else viewModel.clearBackupMessage()
        }
    }
    BackHandler(state.showForm) { closeForm() }
    BackHandler(state.showSettings) { viewModel.closeSettings() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(
                state = state,
                onBack = { if (state.showForm) closeForm() else viewModel.closeSettings() },
                onSettings = viewModel::openSettings,
                onTab = viewModel::selectTab,
            )
        },
        bottomBar = {
            if (state.showForm) {
                Surface(shadowElevation = 10.dp) {
                    Button(viewModel::save, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(54.dp)) {
                        Icon(Icons.Default.Save, null)
                        Text(if (state.form.editingId == 0L) "  保存食品" else "  保存修改")
                    }
                }
            }
        },
        floatingActionButton = {
            if (!state.showForm && !state.showSettings) {
                ExtendedFloatingActionButton(onClick = viewModel::openNew) { Icon(Icons.Default.Add, "添加食品"); Spacer(Modifier.width(8.dp)); Text("添加") }
            }
        },
    ) { padding ->
        when {
            state.showForm -> FoodFormScreen(state, viewModel, Modifier.padding(padding), onDelete = { pendingDelete = it })
            state.showSettings -> SettingsScreen(
                state = state,
                vm = viewModel,
                modifier = Modifier.padding(padding),
                onQuickExport = {
                    val saved = backupPrefs.getString("tree", null)?.let(Uri::parse)
                    if (saved != null) viewModel.exportBackup(saved) else chooseBackupFolder.launch(null)
                },
                onChooseExport = { chooseBackupFolder.launch(null) },
                onImport = { importBackup.launch(arrayOf("application/zip", "application/octet-stream")) },
            )
            state.tab == AppTab.INVENTORY -> InventoryScreen(state, viewModel, Modifier.padding(padding), onDelete = { pendingDelete = it })
            else -> HistoryScreen(state, viewModel, Modifier.padding(padding), onDelete = { pendingDelete = it })
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("永久删除 ${item.name}？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = { TextButton({ viewModel.delete(item); pendingDelete = null; if (state.showForm) viewModel.closeForm() }) { Text("删除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ pendingDelete = null }) { Text("取消") } },
        )
    }
    if (confirmDiscardForm) {
        AlertDialog(
            onDismissRequest = { confirmDiscardForm = false },
            title = { Text("放弃未保存的修改？") },
            text = { Text("当前修改尚未保存，离开后将丢失。") },
            confirmButton = { TextButton({ confirmDiscardForm = false; viewModel.closeForm() }) { Text("放弃修改", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ confirmDiscardForm = false }) { Text("继续编辑") } },
        )
    }
    state.backup.summary?.let { summary ->
        AlertDialog(
            onDismissRequest = { if (!state.backup.busy) viewModel.clearBackupMessage() },
            title = { Text("导入备份") },
            text = { Column { Text("导出时间：${summary.exportedAt}\n食品：${summary.foodCount} 条\n照片：${summary.photoCount} 张\n\n请选择恢复方式。"); if (state.backup.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp)) } },
            confirmButton = { TextButton({ viewModel.restoreBackup(RestoreMode.REPLACE) }, enabled = !state.backup.busy) { Text("覆盖当前数据") } },
            dismissButton = { Row { TextButton(viewModel::clearBackupMessage, enabled = !state.backup.busy) { Text("取消") }; TextButton({ viewModel.restoreBackup(RestoreMode.MERGE) }, enabled = !state.backup.busy) { Text("合并") } } },
        )
    }
}

@Composable
private fun AppTopBar(state: UiState, onBack: () -> Unit, onSettings: () -> Unit, onTab: (AppTab) -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.showForm || state.showSettings) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Default.Kitchen, "Foodpiration", tint = MaterialTheme.colorScheme.primary) }
            Text(
                when { state.showSettings -> "设置"; state.showForm -> if (state.form.editingId == 0L) "添加食品" else "编辑食品"; else -> "Foodpiration" },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
            )
            if (!state.showForm && !state.showSettings) IconButton(onSettings) { Icon(Icons.Default.Settings, "设置") }
        }
        if (!state.showForm && !state.showSettings) {
            PrimaryTabRow(state.tab.ordinal) {
                Tab(state.tab == AppTab.INVENTORY, { onTab(AppTab.INVENTORY) }, text = { Text("库存") }, icon = { Icon(Icons.Default.Inventory2, null) })
                Tab(state.tab == AppTab.HISTORY, { onTab(AppTab.HISTORY) }, text = { Text("记录") }, icon = { Icon(Icons.Default.History, null) })
            }
        }
    }
}

@Composable
private fun InventoryScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit) {
    val errorColor = MaterialTheme.colorScheme.error
    val primaryColor = MaterialTheme.colorScheme.primary
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ExpiryOverview(state, vm) }
        item { SearchAndFilters(state, vm) }
        if (state.inventoryFoods.isEmpty()) {
            item { EmptyState(state.hasFilters, vm::openNew, { vm.clearFilters(false) }) }
        } else {
            foodSection("已过期", state.expiredFoods, errorColor, vm, onDelete)
            foodSection("7 天内", state.weekFoods, Color(0xFFD97706), vm, onDelete)
            foodSection("30 天内", state.monthFoods, Color(0xFFB7791F), vm, onDelete)
            foodSection("更晚", state.laterFoods, primaryColor, vm, onDelete)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.foodSection(
    title: String,
    foods: List<FoodItem>,
    color: Color,
    vm: MainViewModel,
    onDelete: (FoodItem) -> Unit,
) {
    if (foods.isEmpty()) return
    item(key = "heading-$title") { Text("$title  ${foods.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(top = 6.dp)) }
    items(foods, key = { it.uuid }) { item -> FoodSwipeCard(item, vm, onDelete) }
}

@Composable
private fun ExpiryOverview(state: UiState, vm: MainViewModel) {
    val active = state.foods.filter { it.status == FoodStatus.ACTIVE }
    val today = LocalDate.now()
    val week = active.count { FoodDates.daysBetween(today, it.expiryDate) in 0..7 }
    val month = active.count { FoodDates.daysBetween(today, it.expiryDate) in 8..30 }
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(18.dp)) {
            Text("先吃什么？", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("优先处理临期食品，减少浪费", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .75f))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewMetric("库存", active.size, state.filter.window == ExpiryWindow.ALL, Modifier.weight(1f)) { vm.setWindow(ExpiryWindow.ALL) }
                OverviewMetric("7 天内", week, state.filter.window == ExpiryWindow.WEEK, Modifier.weight(1f)) { vm.setWindow(ExpiryWindow.WEEK) }
                OverviewMetric("30 天内", month, state.filter.window == ExpiryWindow.MONTH, Modifier.weight(1f)) { vm.setWindow(ExpiryWindow.MONTH) }
            }
        }
    }
}

@Composable
private fun OverviewMetric(label: String, value: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(16.dp), color = if (selected) MaterialTheme.colorScheme.surface.copy(alpha = .92f) else Color.Transparent) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SearchAndFilters(state: UiState, vm: MainViewModel) {
    var showFilters by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(state.filter.query, vm::setQuery, Modifier.weight(1f), placeholder = { Text("搜索食品名称") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(18.dp))
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton({ showFilters = true }, Modifier.size(52.dp)) { Icon(Icons.Default.Tune, "筛选") }
        }
        if (state.filter.tags.isNotEmpty() || state.filter.locations.isNotEmpty() || state.filter.window != ExpiryWindow.ALL || !state.filter.ascending) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.filter.window != ExpiryWindow.ALL) item { InputChip(true, { vm.setWindow(ExpiryWindow.ALL) }, { Text(windowLabel(state.filter.window)) }, trailingIcon = { Icon(Icons.Default.Close, "移除") }) }
                items(state.filter.tags.toList()) { value -> InputChip(true, { vm.toggleTag(value) }, { Text(value) }, trailingIcon = { Icon(Icons.Default.Close, "移除") }) }
                items(state.filter.locations.toList()) { value -> InputChip(true, { vm.toggleLocation(value) }, { Text(value) }, trailingIcon = { Icon(Icons.Default.Close, "移除") }) }
                if (!state.filter.ascending) item { InputChip(true, { vm.setAscending(true) }, { Text("由远到近") }, trailingIcon = { Icon(Icons.Default.Close, "移除") }) }
                item { AssistChip({ vm.clearFilters() }, { Text("清除") }) }
            }
        }
    }
    if (showFilters) FilterSheet(state, vm) { showFilters = false }
}

private fun windowLabel(window: ExpiryWindow) = when (window) { ExpiryWindow.ALL -> "全部"; ExpiryWindow.WEEK -> "7 天内"; ExpiryWindow.MONTH -> "30 天内"; ExpiryWindow.LATER -> "30 天后" }

@Composable
private fun FilterSheet(state: UiState, vm: MainViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("筛选与排序", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            FilterGroup("到期时间", ExpiryWindow.entries, state.filter.window, { windowLabel(it) }, vm::setWindow)
            Text("类别", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { state.tags.forEach { tag -> FilterChip(tag in state.filter.tags, { vm.toggleTag(tag) }, { Text("${categoryEmoji(tag)} $tag") }) } }
            Text("位置", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { state.locations.forEach { location -> FilterChip(location in state.filter.locations, { vm.toggleLocation(location) }, { Text(location) }) } }
            Text("排序", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(state.filter.ascending, { vm.setAscending(true) }, { Text("到期由近到远") })
                FilterChip(!state.filter.ascending, { vm.setAscending(false) }, { Text("到期由远到近") })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ vm.clearFilters(false) }, Modifier.weight(1f)) { Text("全部清除") }
                Button(onDismiss, Modifier.weight(1f)) { Text("查看结果") }
            }
        }
    }
}

@Composable
private fun <T> FilterGroup(title: String, values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { values.forEach { value -> FilterChip(value == selected, { onSelect(value) }, { Text(label(value)) }) } }
}

private enum class HistorySection { EXPIRED, CONSUMED, DISCARDED }

@Composable
private fun HistoryScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit) {
    var section by remember { mutableStateOf(HistorySection.EXPIRED) }
    val items = when (section) { HistorySection.EXPIRED -> state.expiredFoods; HistorySection.CONSUMED -> state.consumedFoods; HistorySection.DISCARDED -> state.discardedFoods }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        SearchAndFilters(state, vm)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            HistorySection.entries.forEachIndexed { index, value ->
                SegmentedButton(value == section, { section = value }, SegmentedButtonDefaults.itemShape(index, HistorySection.entries.size)) {
                    Text(when (value) { HistorySection.EXPIRED -> "已过期"; HistorySection.CONSUMED -> "已吃完"; HistorySection.DISCARDED -> "已丢弃" })
                }
            }
        }
        if (items.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(if (state.hasFilters) "没有符合当前筛选的记录" else "暂无记录", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 96.dp)) { items(items, key = { it.uuid }) { FoodCard(it, vm, onDelete) } }
    }
}

@Composable
private fun FoodSwipeCard(item: FoodItem, vm: MainViewModel, onDelete: (FoodItem) -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = { target ->
        when (target) { SwipeToDismissBoxValue.StartToEnd -> vm.consume(item); SwipeToDismissBoxValue.EndToStart -> vm.edit(item); else -> Unit }
        false
    })
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Row(
                Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 20.dp),
                horizontalArrangement = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) { Icon(if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Icons.Default.Done else Icons.Default.Edit, null); Text(if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) "  已吃完" else "  编辑") }
        },
    ) { FoodCard(item, vm, onDelete) }
}

@Composable
private fun FoodCard(item: FoodItem, vm: MainViewModel, onDelete: (FoodItem) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val urgency = FoodDates.urgency(item.expiryDate)
    val accent = when { item.status == FoodStatus.DISCARDED -> MaterialTheme.colorScheme.error; item.status == FoodStatus.CONSUMED -> MaterialTheme.colorScheme.outline; urgency == Urgency.EXPIRED -> MaterialTheme.colorScheme.error; urgency == Urgency.WEEK -> Color(0xFFD97706); urgency == Urgency.MONTH -> Color(0xFFB7791F); else -> MaterialTheme.colorScheme.primary }
    Card(
        onClick = { vm.edit(item) },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .22f)),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 92.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.fillMaxHeight().width(5.dp).heightIn(min = 92.dp).background(accent))
            Spacer(Modifier.width(12.dp))
            if (item.photoPath == null) FoodCategoryAvatar(item.tag) else PhotoThumb(item.photoPath)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(statusLabel(item), style = MaterialTheme.typography.bodyMedium, color = accent, fontWeight = FontWeight.SemiBold)
                val metadata = listOfNotNull(item.location?.let { "📍 $it" }, item.quantity?.let { q -> "$q${item.quantityUnit?.let { " $it" }.orEmpty()}" }, item.tag).joinToString("  ·  ")
                if (metadata.isNotBlank()) Text(metadata, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "${item.name} 的更多操作") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("编辑") }, { menu = false; vm.edit(item) }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                    DropdownMenuItem({ Text("复制并新增") }, { menu = false; vm.duplicate(item) }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) })
                    if (item.status == FoodStatus.ACTIVE) {
                        DropdownMenuItem({ Text("标记为已吃完") }, { menu = false; vm.consume(item) }, leadingIcon = { Icon(Icons.Default.Done, null) })
                        DropdownMenuItem({ Text("标记为已丢弃") }, { menu = false; vm.discard(item) }, leadingIcon = { Icon(Icons.Default.DeleteSweep, null) })
                    } else DropdownMenuItem({ Text("恢复到库存") }, { menu = false; vm.restore(item) }, leadingIcon = { Icon(Icons.Default.Restore, null) })
                    DropdownMenuItem({ Text("永久删除", color = MaterialTheme.colorScheme.error) }, { menu = false; onDelete(item) }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) })
                }
            }
        }
    }
}

private fun statusLabel(item: FoodItem): String {
    if (item.status == FoodStatus.CONSUMED) return "已吃完"
    if (item.status == FoodStatus.DISCARDED) return "已丢弃"
    val days = FoodDates.daysBetween(LocalDate.now(), item.expiryDate)
    return when { days < 0 -> "已过期 ${-days} 天"; days == 0 -> "今天到期"; days == 1 -> "明天到期"; else -> "剩 $days 天" }
}

@Composable
private fun EmptyState(filtered: Boolean, onAdd: () -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(if (filtered) Icons.Default.FilterAltOff else Icons.Default.Inventory2, null, Modifier.size(54.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = .55f))
        Text(if (filtered) "没有符合当前筛选的食品" else "还没有食品", modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (filtered) OutlinedButton(onClear, Modifier.padding(top = 14.dp)) { Text("清除筛选") } else Button(onAdd, Modifier.padding(top = 14.dp)) { Icon(Icons.Default.Add, null); Text(" 添加食品") }
    }
}

@Composable
private fun FoodFormScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit) {
    val form = state.form
    val context = LocalContext.current
    var showMore by remember(form.editingId) { mutableStateOf(form.editingId != 0L) }
    var showDateTools by remember(form.editingId) { mutableStateOf(form.productionDate != null || form.shelfLifeValue.isNotBlank()) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), vm::setPhoto)
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { if (it) vm.setPhoto(cameraUri) }
    fun launchCamera() {
        val file = File(context.cacheDir, "camera-${System.currentTimeMillis()}.jpg")
        cameraUri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        camera.launch(cameraUri!!)
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FormSection("必填信息", Icons.Default.Restaurant) {
            Field(form.name, { value -> vm.updateForm { it.copy(name = value) } }, "名称 *")
        }
        FormSection("到期日", Icons.Default.Event) {
            DateInput("到期日 *", form.expiryDate, form.derivedField == DateField.EXPIRY, { showDatePicker(context, it, vm::setExpiry) }) { vm.clearDateField(DateField.EXPIRY) }
            TextButton({ showDateTools = !showDateTools }) { Icon(if (showDateTools) Icons.Default.ExpandLess else Icons.Default.Calculate, null); Text(if (showDateTools) " 收起日期计算" else " 使用生产日期和保质期计算") }
            if (showDateTools) {
                DateInput("生产日期（可选）", form.productionDate, form.derivedField == DateField.PRODUCTION, { showDatePicker(context, it, vm::setProduction) }) { vm.clearDateField(DateField.PRODUCTION) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(form.shelfLifeValue, vm::setShelfLife, "保质期（可选）", Modifier.weight(1f), KeyboardType.Number)
                    EditableChoice("单位", form.shelfLifeUnit.label, ShelfLifeUnit.entries.map { it.label }, Modifier.width(110.dp)) { value -> vm.setShelfLifeUnit(ShelfLifeUnit.entries.first { it.label == value }) }
                }
                Text("填写任意两项时，第三项会自动计算。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedButton({ showMore = !showMore }, Modifier.fillMaxWidth()) { Icon(if (showMore) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null); Text(if (showMore) " 收起更多信息" else " 添加类别、位置、数量、照片和提醒") }
        if (showMore) {
            FormSection("类别与库存", Icons.Default.Inventory2) {
                Text("常用类别", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) { items(DefaultFoodTags) { tag -> FilterChip(form.tag == tag, { vm.updateForm { it.copy(tag = tag) } }, { Text("${categoryEmoji(tag)} $tag") }) } }
                EditableChoice("类别（可自定义）", form.tag, state.tags) { value -> vm.updateForm { it.copy(tag = value) } }
                Spacer(Modifier.height(10.dp))
                Text("常用位置", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) { items(state.locations.take(6)) { location -> FilterChip(form.location == location, { vm.updateForm { it.copy(location = location) } }, { Text(location) }) } }
                EditableChoice("存放位置", form.location, state.locations) { value -> vm.updateForm { it.copy(location = value) } }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(form.quantity, { value -> vm.updateForm { it.copy(quantity = value.filter { c -> c.isDigit() || c == '.' }) } }, "数量", Modifier.weight(1f), KeyboardType.Decimal)
                    EditableChoice("单位", form.quantityUnit, DefaultQuantityUnits, Modifier.width(120.dp)) { value -> vm.updateForm { it.copy(quantityUnit = value) } }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 6.dp)) { items(DefaultQuantityUnits.take(6)) { unit -> SuggestionChip({ vm.updateForm { it.copy(quantityUnit = unit) } }, { Text(unit) }) } }
            }
            FormSection("照片", Icons.Default.PhotoCamera) {
                form.photoPath?.let { PhotoPreview(it); Spacer(Modifier.height(10.dp)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(::launchCamera) { Icon(Icons.Default.PhotoCamera, null); Text(" 拍照") }
                    FilledTonalButton({ gallery.launch("image/*") }) { Icon(Icons.Default.PhotoLibrary, null); Text(" 相册") }
                    if (form.photoPath != null) TextButton(vm::removePhoto) { Text("删除照片") }
                }
            }
            FormSection("提醒", Icons.Default.NotificationsActive) {
                ReminderSwitch("到期当天", form.remindDay) { vm.updateForm { f -> f.copy(remindDay = it) } }
                ReminderSwitch("提前一周", form.remindWeek) { vm.updateForm { f -> f.copy(remindWeek = it) } }
                ReminderSwitch("提前一个月", form.remindMonth) { vm.updateForm { f -> f.copy(remindMonth = it) } }
                Text("统一提醒时间可在设置中修改。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (form.editingId != 0L) {
            val item = state.foods.firstOrNull { it.id == form.editingId }
            OutlinedButton({ item?.let(onDelete) }, Modifier.fillMaxWidth()) { Text("永久删除", color = MaterialTheme.colorScheme.error) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onQuickExport: () -> Unit, onChooseExport: () -> Unit, onImport: () -> Unit) {
    val context = LocalContext.current
    var notificationGranted by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notificationGranted = it }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FormSection("提醒设置", Icons.Default.NotificationsActive) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("通知权限", fontWeight = FontWeight.SemiBold); Text(if (notificationGranted) "已允许" else "未允许，无法发送到期提醒", style = MaterialTheme.typography.bodySmall, color = if (notificationGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
                if (!notificationGranted && Build.VERSION.SDK_INT >= 33) TextButton({ notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("允许") }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("统一提醒时间", fontWeight = FontWeight.SemiBold); Text("系统省电策略可能导致小幅延迟", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                FilledTonalButton({ TimePickerDialog(context, { _, h, m -> vm.setReminderTime(ReminderTime(h, m)) }, state.reminderTime.hour, state.reminderTime.minute, true).show() }) { Text("%02d:%02d".format(state.reminderTime.hour, state.reminderTime.minute)) }
            }
        }
        FormSection("外观", Icons.Default.Palette) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                AppThemeMode.entries.forEachIndexed { index, mode -> SegmentedButton(state.themeMode == mode, { vm.setThemeMode(mode) }, SegmentedButtonDefaults.itemShape(index, AppThemeMode.entries.size)) { Text(when (mode) { AppThemeMode.SYSTEM -> "跟随系统"; AppThemeMode.LIGHT -> "浅色"; AppThemeMode.DARK -> "深色" }) } }
            }
        }
        FormSection("数据与备份", Icons.Default.Backup) {
            FilledTonalButton(onQuickExport, Modifier.fillMaxWidth(), enabled = !state.backup.busy) { Icon(Icons.Default.Upload, null); Text(" 一键导出备份") }
            OutlinedButton(onChooseExport, Modifier.fillMaxWidth(), enabled = !state.backup.busy) { Icon(Icons.Default.Folder, null); Text(" 选择目录并导出") }
            OutlinedButton(onImport, Modifier.fillMaxWidth(), enabled = !state.backup.busy) { Icon(Icons.Default.Download, null); Text(" 导入备份") }
            if (state.backup.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

private fun categoryEmoji(tag: String?): String = when (tag) { "零食" -> "🍪"; "饮料" -> "🥤"; "甜品" -> "🍰"; "水果" -> "🍎"; "蔬菜" -> "🥬"; "肉类" -> "🥩"; "冷冻" -> "❄️"; "粉面" -> "🍜"; else -> "🍽️" }

@Composable private fun FoodCategoryAvatar(tag: String?) { Surface(Modifier.size(56.dp), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) { Box(contentAlignment = Alignment.Center) { Text(categoryEmoji(tag), style = MaterialTheme.typography.headlineSmall) } } }
@Composable private fun FormSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) { Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .28f))) { Column(Modifier.fillMaxWidth().padding(16.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp)); Text(title, fontWeight = FontWeight.Bold) }; Spacer(Modifier.height(12.dp)); content() } } }
@Composable private fun Field(value: String, onValue: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth(), keyboard: KeyboardType = KeyboardType.Text) { OutlinedTextField(value, onValue, modifier, label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = keyboard), shape = RoundedCornerShape(14.dp)) }
@Composable private fun EditableChoice(label: String, value: String, options: List<String>, modifier: Modifier = Modifier.fillMaxWidth(), onValue: (String) -> Unit) { var open by remember { mutableStateOf(false) }; ExposedDropdownMenuBox(open, { open = it }, modifier) { OutlinedTextField(value, onValue, Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable).fillMaxWidth(), label = { Text(label) }, singleLine = true, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }); ExposedDropdownMenu(open, { open = false }) { options.filter { value.isBlank() || it.contains(value, true) }.forEach { option -> DropdownMenuItem({ Text(option) }, { onValue(option); open = false }) } } } }
@Composable private fun DateInput(label: String, value: LocalDate?, derived: Boolean, onPick: (LocalDate?) -> Unit, onClear: () -> Unit) { OutlinedTextField(value?.let(::formatDate).orEmpty(), {}, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text(if (derived) "$label（自动）" else label) }, readOnly = true, enabled = !derived, trailingIcon = { Row { if (value != null && !derived) IconButton(onClear) { Icon(Icons.Default.Close, "清除") }; if (!derived) IconButton({ onPick(value) }) { Icon(Icons.Default.CalendarMonth, "选择日期") } } }, shape = RoundedCornerShape(14.dp)) }
@Composable private fun ReminderSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(checked, onChecked) } }

@Composable
private fun PhotoThumb(path: String) {
    val loaded by produceState(false to null as androidx.compose.ui.graphics.ImageBitmap?, path) { value = true to withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap() } }
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { when { !loaded.first -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); loaded.second == null -> Icon(Icons.Default.BrokenImage, "照片无法读取"); else -> Image(loaded.second!!, "食品照片", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
}

@Composable
private fun PhotoPreview(path: String) {
    val loaded by produceState(false to null as androidx.compose.ui.graphics.ImageBitmap?, path) { value = true to withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap() } }
    Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { when { !loaded.first -> CircularProgressIndicator(); loaded.second == null -> Icon(Icons.Default.BrokenImage, "照片无法读取"); else -> Image(loaded.second!!, "食品照片预览", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
}

private fun showDatePicker(context: android.content.Context, initial: LocalDate?, onDate: (LocalDate) -> Unit) { val date = initial ?: LocalDate.now(); DatePickerDialog(context, { _, year, month, day -> onDate(LocalDate.of(year, month + 1, day)) }, date.year, date.monthValue - 1, date.dayOfMonth).show() }
private fun formatDate(date: LocalDate): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
