@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.domain.Urgency
import com.royorange.foodpiration.notifications.ReminderTime
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun FoodpirationApp(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.savedMessage) {
        state.savedMessage?.let { snackbar.showSnackbar(it) }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Kitchen, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Foodpiration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                PrimaryTabRow(selectedTabIndex = state.tab.ordinal) {
                    Tab(
                        selected = state.tab == AppTab.EXPIRY,
                        onClick = { viewModel.selectTab(AppTab.EXPIRY) },
                        text = { Text("到期") },
                        icon = { Icon(Icons.Default.Event, null) },
                    )
                    Tab(
                        selected = state.tab == AppTab.INPUT,
                        onClick = { viewModel.selectTab(AppTab.INPUT) },
                        text = { Text(if (state.form.editingId == 0L) "输入" else "编辑") },
                        icon = { Icon(Icons.Default.AddCircle, null) },
                    )
                }
            }
        },
    ) { padding ->
        when (state.tab) {
            AppTab.EXPIRY -> ExpiryScreen(state, viewModel, Modifier.padding(padding))
            AppTab.INPUT -> FoodFormScreen(state, viewModel, Modifier.padding(padding))
        }
    }
}

@Composable
private fun ExpiryScreen(state: UiState, viewModel: MainViewModel, modifier: Modifier) {
    var filterOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<FoodItem?>(null) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var pulled by remember { mutableFloatStateOf(0f) }
    val threshold = with(density) { 96.dp.toPx() }
    val connection = remember(state.showExpired, listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (!state.showExpired && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 && available.y > 0) {
                    pulled += available.y
                    if (pulled >= threshold) {
                        viewModel.revealExpired()
                        pulled = 0f
                    }
                } else if (available.y < 0) pulled = 0f
                return androidx.compose.ui.geometry.Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.filter.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.weight(1f),
                placeholder = { Text("搜索食品名称") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (state.filter.query.isNotEmpty()) IconButton(onClick = { viewModel.setQuery("") }) {
                        Icon(Icons.Default.Close, "清除搜索")
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = { filterOpen = true }, modifier = Modifier.size(52.dp)) {
                BadgedBox(badge = {
                    if (state.filter.types.isNotEmpty() || state.filter.locations.isNotEmpty() || !state.filter.ascending) Badge()
                }) { Icon(Icons.Default.Tune, "筛选") }
            }
        }

        if (!state.showExpired && state.expiredFoods.isNotEmpty()) {
            Text(
                "↓ 继续下拉可查看 ${state.expiredFoods.size} 个已过期食品",
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().nestedScroll(connection),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (state.showExpired && state.expiredFoods.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("已过期", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::hideExpired) { Text("收起") }
                    }
                }
                items(state.expiredFoods, key = { "expired-${it.id}" }) { item ->
                    FoodCard(item, onEdit = { viewModel.edit(item) }, onConsume = { viewModel.consume(item) }, onDelete = { deleteTarget = item })
                }
                item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
                item { Text("即将到期", fontWeight = FontWeight.Bold) }
            }
            if (state.activeFoods.isEmpty()) {
                item {
                    EmptyState(if (state.filter.query.isBlank()) "还没有食品记录" else "没有找到匹配的食品")
                }
            } else {
                items(state.activeFoods, key = { "active-${it.id}" }) { item ->
                    FoodCard(item, onEdit = { viewModel.edit(item) }, onConsume = { viewModel.consume(item) }, onDelete = { deleteTarget = item })
                }
            }
        }
    }

    if (filterOpen) FilterSheet(state, viewModel, onDismiss = { filterOpen = false })
    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.DeleteOutline, null) },
            title = { Text("删除 ${item.name}？") },
            text = { Text("删除后无法恢复。") },
            confirmButton = { TextButton(onClick = { viewModel.delete(item); deleteTarget = null }) { Text("删除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun FoodCard(item: FoodItem, onEdit: () -> Unit, onConsume: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val urgency = FoodDates.urgency(item.expiryDate)
    val container = when (urgency) {
        Urgency.EXPIRED -> Color(0xFFFEE2E2)
        Urgency.WEEK -> Color(0xFFFFEDD5)
        Urgency.MONTH -> Color(0xFFFEF9C3)
        Urgency.NORMAL -> MaterialTheme.colorScheme.surface
    }
    val accent = when (urgency) {
        Urgency.EXPIRED -> Color(0xFFDC2626)
        Urgency.WEEK -> Color(0xFFF59E0B)
        Urgency.MONTH -> Color(0xFFEAB308)
        Urgency.NORMAL -> MaterialTheme.colorScheme.primary
    }
    Card(
        onClick = onEdit,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, accent.copy(alpha = .28f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(58.dp).background(accent, RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                val tags = listOfNotNull(item.type?.label, item.location?.label).joinToString(" · ")
                if (tags.isNotBlank()) Text(tags, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                Text(
                    if (urgency == Urgency.EXPIRED) "食品已过期 · ${item.expiryDate}" else "到期日 ${item.expiryDate}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (urgency == Urgency.EXPIRED) accent else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (urgency == Urgency.EXPIRED) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "更多") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("编辑") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("已吃完") }, leadingIcon = { Icon(Icons.Default.CheckCircle, null) }, onClick = { menu = false; onConsume() })
                    DropdownMenuItem(text = { Text("删除") }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Inventory2, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = .5f))
        Spacer(Modifier.height(12.dp))
        Text(text, color = MaterialTheme.colorScheme.secondary)
        Text("切换到“输入”添加食品", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun FilterSheet(state: UiState, viewModel: MainViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("排序与筛选", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = viewModel::clearFilters) { Text("重置") }
            }
            Text("到期日排序", fontWeight = FontWeight.SemiBold)
            Row {
                FilterChip(state.filter.ascending, { viewModel.setAscending(true) }, { Text("由近到远") }, leadingIcon = if (state.filter.ascending) {{ Icon(Icons.Default.Check, null) }} else null)
                Spacer(Modifier.width(8.dp))
                FilterChip(!state.filter.ascending, { viewModel.setAscending(false) }, { Text("由远到近") }, leadingIcon = if (!state.filter.ascending) {{ Icon(Icons.Default.Check, null) }} else null)
            }
            Spacer(Modifier.height(14.dp))
            Text("类型", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FoodType.entries.forEach { type -> FilterChip(type in state.filter.types, { viewModel.toggleType(type) }, { Text(type.label) }) }
            }
            Spacer(Modifier.height(14.dp))
            Text("位置", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FoodLocation.entries.forEach { location -> FilterChip(location in state.filter.locations, { viewModel.toggleLocation(location) }, { Text(location.label) }) }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 18.dp), shape = RoundedCornerShape(16.dp)) { Text("完成") }
        }
    }
}

@Composable
private fun FoodFormScreen(state: UiState, viewModel: MainViewModel, modifier: Modifier) {
    val form = state.form
    val context = LocalContext.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (form.editingId != 0L) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("编辑食品", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = viewModel::resetForm) { Text("取消编辑") }
            }
        }
        FormSection("基本信息", Icons.Default.Restaurant) {
            OutlinedTextField(
                value = form.name,
                onValueChange = { value -> viewModel.updateForm { it.copy(name = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("名称 *") },
                placeholder = { Text("例如：牛奶") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(12.dp))
            EnumDropdown(
                label = "类型（可选）",
                selected = form.type?.label,
                options = FoodType.entries.map { it.label },
                onSelect = { label -> viewModel.updateForm { it.copy(type = FoodType.entries.firstOrNull { type -> type.label == label }) } },
                onClear = { viewModel.updateForm { it.copy(type = null) } },
            )
        }

        FormSection("日期与保质期", Icons.Default.CalendarMonth) {
            Text("填写任意两项，第三项会自动计算", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(10.dp))
            DateInput(
                label = "生产日期",
                value = form.productionDate,
                derived = form.derivedField == DateField.PRODUCTION,
                onPick = { initial -> showDatePicker(context, initial, viewModel::setProduction) },
                onClear = { viewModel.clearDateField(DateField.PRODUCTION) },
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = form.shelfLifeValue,
                    onValueChange = viewModel::setShelfLife,
                    modifier = Modifier.weight(1f),
                    label = { Text(if (form.derivedField == DateField.SHELF_LIFE) "保质期（自动）" else "保质期") },
                    enabled = form.derivedField != DateField.SHELF_LIFE,
                    singleLine = true,
                    trailingIcon = {
                        if (form.shelfLifeValue.isNotEmpty()) IconButton(onClick = { viewModel.clearDateField(DateField.SHELF_LIFE) }) {
                            Icon(Icons.Default.Close, "清除")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                )
                EnumDropdown(
                    label = "单位",
                    selected = form.shelfLifeUnit.label,
                    options = ShelfLifeUnit.entries.map { it.label },
                    modifier = Modifier.width(112.dp),
                    enabled = form.derivedField != DateField.SHELF_LIFE,
                    onSelect = { label -> viewModel.setShelfLifeUnit(ShelfLifeUnit.entries.first { it.label == label }) },
                )
            }
            Spacer(Modifier.height(10.dp))
            DateInput(
                label = "到期日",
                value = form.expiryDate,
                derived = form.derivedField == DateField.EXPIRY,
                onPick = { initial -> showDatePicker(context, initial, viewModel::setExpiry) },
                onClear = { viewModel.clearDateField(DateField.EXPIRY) },
            )
        }

        FormSection("存放位置", Icons.Default.Place) {
            EnumDropdown(
                label = "位置（可选）",
                selected = form.location?.label,
                options = FoodLocation.entries.map { it.label },
                onSelect = { label -> viewModel.updateForm { it.copy(location = FoodLocation.entries.firstOrNull { location -> location.label == label }) } },
                onClear = { viewModel.updateForm { it.copy(location = null) } },
            )
        }

        FormSection("提醒设置", Icons.Default.NotificationsActive) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("统一提醒时间", fontWeight = FontWeight.SemiBold)
                    Text("系统省电策略可能造成少量延迟", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                FilledTonalButton(onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute -> viewModel.setReminderTime(ReminderTime(hour, minute)) },
                        state.reminderTime.hour,
                        state.reminderTime.minute,
                        true,
                    ).show()
                }) { Text("%02d:%02d".format(state.reminderTime.hour, state.reminderTime.minute)) }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            ReminderSwitch("到期当天提醒", form.remindDay) { checked -> viewModel.updateForm { it.copy(remindDay = checked) } }
            ReminderSwitch("提前一周提醒", form.remindWeek) { checked -> viewModel.updateForm { it.copy(remindWeek = checked) } }
            ReminderSwitch("提前一个月提醒", form.remindMonth) { checked -> viewModel.updateForm { it.copy(remindMonth = checked) } }
            ReminderSwitch("提前两个月提醒", form.remindTwoMonths) { checked -> viewModel.updateForm { it.copy(remindTwoMonths = checked) } }
            ReminderSwitch("提前三个月提醒", form.remindThreeMonths) { checked -> viewModel.updateForm { it.copy(remindThreeMonths = checked) } }
        }

        form.error?.let {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(it, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        Button(
            onClick = viewModel::save,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Icon(Icons.Default.Save, null)
            Spacer(Modifier.width(8.dp))
            Text(if (form.editingId == 0L) "保存食品" else "保存修改", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FormSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun DateInput(label: String, value: LocalDate?, derived: Boolean, onPick: (LocalDate?) -> Unit, onClear: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value?.format(DateTimeFormatter.ISO_LOCAL_DATE).orEmpty(),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text(if (derived) "$label（自动）" else label) },
            placeholder = { Text("请选择日期") },
            readOnly = true,
            enabled = !derived,
            trailingIcon = {
                Row {
                    if (value != null) IconButton(onClick = onClear) { Icon(Icons.Default.Close, "清除") }
                    if (!derived) IconButton(onClick = { onPick(value) }) {
                        Icon(Icons.Default.CalendarMonth, "选择日期")
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
        )
        if (!derived) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(end = if (value == null) 48.dp else 96.dp)
                    .semantics {
                        contentDescription = "$label 日期选择器"
                        role = Role.Button
                    }
                    .clickable { onPick(value) },
            )
        }
    }
}

@Composable
private fun EnumDropdown(
    label: String,
    selected: String?,
    options: List<String>,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    onSelect: (String) -> Unit,
    onClear: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected.orEmpty(),
            onValueChange = {},
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selected != null && onClear != null) IconButton(onClick = onClear) { Icon(Icons.Default.Close, "清除") }
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded)
                }
            },
            shape = RoundedCornerShape(14.dp),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

@Composable
private fun ReminderSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChecked(!checked) }.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

private fun showDatePicker(context: android.content.Context, initial: LocalDate?, onDate: (LocalDate) -> Unit) {
    val date = initial ?: LocalDate.now()
    DatePickerDialog(
        context,
        { _, year, month, day -> onDate(LocalDate.of(year, month + 1, day)) },
        date.year,
        date.monthValue - 1,
        date.dayOfMonth,
    ).show()
}
