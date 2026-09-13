@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.domain.FoodPicker
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun TodayMealWheel(state: UiState, vm: MainViewModel, onDismiss: () -> Unit) {
    val active = state.foods.filter { it.status == FoodStatus.ACTIVE && !it.expiryDate.isBefore(LocalFoodDate.current) }.sortedBy { it.expiryDate }
    var scopeMode by remember { mutableStateOf(MealScopeMode.ALL) }
    var selectedTags by remember { mutableStateOf(emptySet<String>()) }
    var selectedCustomLabels by remember { mutableStateOf(emptySet<String>()) }
    var selectedLocations by remember { mutableStateOf(emptySet<String>()) }
    var selectedFoodIds by remember { mutableStateOf(emptySet<Long>()) }
    var showScopeSheet by remember { mutableStateOf(false) }
    val candidates = when (scopeMode) {
        MealScopeMode.ALL -> FoodPicker.scopedCandidates(active)
        MealScopeMode.FILTER -> FoodPicker.scopedCandidates(
            active,
            tags = selectedTags,
            customLabels = selectedCustomLabels,
            locations = selectedLocations,
        )
        MealScopeMode.MANUAL -> FoodPicker.scopedCandidates(active, selectedIds = selectedFoodIds)
    }
    val candidateIds = candidates.map { it.id }
    var wheelItems by remember(candidateIds) { mutableStateOf(candidates.take(MAX_WHEEL_ITEMS)) }
    var result by remember(candidateIds) { mutableStateOf<FoodItem?>(null) }
    var spinning by remember { mutableStateOf(false) }
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun spin() {
        if (spinning || candidates.isEmpty()) return
        val chosen = vm.pickTodayMeal(candidates) ?: return
        val visible = if (wheelItems.any { it.id == chosen.id }) wheelItems else (listOf(chosen) + candidates.filterNot { it.id == chosen.id }).take(MAX_WHEEL_ITEMS)
        wheelItems = visible
        result = null
        spinning = true
        scope.launch {
            val sweep = 360f / visible.size
            val chosenIndex = visible.indexOfFirst { it.id == chosen.id }
            val targetModulo = ((-(chosenIndex * sweep + sweep / 2f)) % 360f + 360f) % 360f
            val start = ((rotation.value % 360f) + 360f) % 360f
            rotation.snapTo(start)
            val delta = ((targetModulo - start) % 360f + 360f) % 360f
            rotation.animateTo(start + 4 * 360f + delta, tween(2400, easing = FastOutSlowInEasing))
            result = chosen
            spinning = false
        }
    }

    Dialog(onDismissRequest = { if (!spinning) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().edgeSwipeBack(enabled=!spinning,onBack=onDismiss).testTag("meal-wheel"), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = AppSpacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().heightIn(min = AppSizes.topBar), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onDismiss, enabled = !spinning) { Icon(Icons.Default.Close, "关闭今天吃什么") }
                    Text("今天吃什么", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text("临期食品拥有更高的转中机会", color = AppTheme.colors.textSecondary)
                Text(if (candidates.size > 3) "候选超过 3 种：不会重复最近两次结果" else "候选不超过 3 种：允许重复结果", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                OutlinedButton(
                    onClick = { showScopeSheet = true },
                    enabled = !spinning,
                    modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.sm).testTag("meal-scope-button"),
                    shape = RoundedCornerShape(AppRadii.medium),
                ) {
                    Icon(Icons.Default.FilterList, null)
                    Spacer(Modifier.width(AppSpacing.sm))
                    Text(mealScopeSummary(scopeMode, candidates.size, selectedTags, selectedCustomLabels, selectedLocations))
                }
                Spacer(Modifier.height(8.dp))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val wheelSize = minOf(maxWidth, maxHeight, 430.dp)
                    MealWheel(wheelItems, rotation.value, Modifier.size(wheelSize))
                }
                Spacer(Modifier.height(12.dp))
                result?.let { item ->
                    Card(Modifier.semantics{liveRegion=LiveRegionMode.Polite},shape = RoundedCornerShape(AppRadii.large), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.fillMaxWidth().padding(AppSpacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("今天吃", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("${foodEmoji(item.name, item.tag)}  ${item.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(mealExpiryLabel(item), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .75f))
                            TextButton({ onDismiss(); vm.openDetails(item) }) { Text("查看食品详情") }
                        }
                    }
                }
                if (candidates.isEmpty()) {
                    Text(
                        if (scopeMode == MealScopeMode.MANUAL) "请至少选择一种食品" else "当前范围内没有在库食品",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = AppSpacing.xs),
                    )
                }
                Button(::spin, Modifier.fillMaxWidth().heightIn(min = AppSizes.controlLarge).padding(bottom = AppSpacing.xs).testTag("spin-meal-wheel"), enabled = candidates.isNotEmpty() && !spinning,shape=RoundedCornerShape(AppRadii.medium)) {
                    Icon(Icons.Default.RestaurantMenu, null)
                    Text(when { spinning -> "  转动中…"; result == null -> "  开始转动"; else -> "  再转一次" })
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }

    if (showScopeSheet) {
        MealScopeSheet(
            active = active,
            mode = scopeMode,
            selectedTags = selectedTags,
            selectedCustomLabels = selectedCustomLabels,
            selectedLocations = selectedLocations,
            selectedFoodIds = selectedFoodIds,
            onModeChange = { scopeMode = it },
            onTagsChange = { selectedTags = it },
            onCustomLabelsChange = { selectedCustomLabels = it },
            onLocationsChange = { selectedLocations = it },
            onFoodIdsChange = { selectedFoodIds = it },
            onDismiss = { showScopeSheet = false },
        )
    }
}

@Composable
private fun MealScopeSheet(
    active: List<FoodItem>,
    mode: MealScopeMode,
    selectedTags: Set<String>,
    selectedCustomLabels: Set<String>,
    selectedLocations: Set<String>,
    selectedFoodIds: Set<Long>,
    onModeChange: (MealScopeMode) -> Unit,
    onTagsChange: (Set<String>) -> Unit,
    onCustomLabelsChange: (Set<String>) -> Unit,
    onLocationsChange: (Set<String>) -> Unit,
    onFoodIdsChange: (Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val tags = active.mapNotNull { it.tag }.distinct().sorted()
    val customLabels = active.mapNotNull { it.customLabel }.distinct().sorted()
    val locations = active.mapNotNull { it.location }.distinct().sorted()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.xl)) {
            Text("转盘范围", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(AppSpacing.md))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MealScopeMode.entries.forEachIndexed { index, value ->
                    SegmentedButton(
                        selected = mode == value,
                        onClick = { onModeChange(value) },
                        shape = SegmentedButtonDefaults.itemShape(index, MealScopeMode.entries.size),
                        label = { Text(value.label) },
                    )
                }
            }
            Spacer(Modifier.height(AppSpacing.lg))
            when (mode) {
                MealScopeMode.ALL -> Text("全部 ${active.size} 种在库食品都会参与转盘。", color = AppTheme.colors.textSecondary)
                MealScopeMode.FILTER -> {
                    Text("类别", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (tags.isEmpty()) Text("暂无类别", color = AppTheme.colors.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        tags.forEach { tag ->
                            FilterChip(
                                selected = tag in selectedTags,
                                onClick = { onTagsChange(selectedTags.toggle(tag)) },
                                label = { Text(tag) },
                                leadingIcon = if (tag in selectedTags) {{ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }} else null,
                            )
                        }
                    }
                    if (customLabels.isNotEmpty()) {
                        Spacer(Modifier.height(AppSpacing.md))
                        Text("自定义标签", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            customLabels.forEach { label ->
                                FilterChip(
                                    selected = label in selectedCustomLabels,
                                    onClick = { onCustomLabelsChange(selectedCustomLabels.toggle(label)) },
                                    label = { Text("🏷️ $label") },
                                    leadingIcon = if (label in selectedCustomLabels) {{ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }} else null,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(AppSpacing.md))
                    Text("位置", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (locations.isEmpty()) Text("暂无位置", color = AppTheme.colors.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        locations.forEach { location ->
                            FilterChip(
                                selected = location in selectedLocations,
                                onClick = { onLocationsChange(selectedLocations.toggle(location)) },
                                label = { Text(location) },
                                leadingIcon = if (location in selectedLocations) {{ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }} else null,
                            )
                        }
                    }
                    Text("同类条件取并集；同时选择标签和位置时取交集。", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.textSecondary)
                }
                MealScopeMode.MANUAL -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("已选择 ${selectedFoodIds.size} 种", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row {
                            TextButton({ onFoodIdsChange(active.map { it.id }.toSet()) }) { Text("全选") }
                            TextButton({ onFoodIdsChange(emptySet()) }) { Text("清空") }
                        }
                    }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(active, key = { it.id }) { item ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onFoodIdsChange(selectedFoodIds.toggle(item.id)) }.padding(vertical = AppSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = item.id in selectedFoodIds,
                                    onCheckedChange = { onFoodIdsChange(selectedFoodIds.toggle(item.id)) },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("${foodEmoji(item.name, item.tag)}  ${item.name}", fontWeight = FontWeight.Medium)
                                    Text(listOfNotNull(item.tag, item.location).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.textSecondary)
                                }
                                Text(mealExpiryLabel(item), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.textSecondary)
                            }
                        }
                    }
                }
            }
            Button(onDismiss, Modifier.fillMaxWidth().padding(vertical = AppSpacing.lg)) { Text("完成") }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun MealWheel(items: List<FoodItem>, rotation: Float, modifier: Modifier = Modifier) {
    val colors = listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.tertiaryContainer)
    val border = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface
    val textSize = with(LocalDensity.current) { 12.sp.toPx() }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            if (items.isEmpty()) {
                drawCircle(colors.first())
                return@Canvas
            }
            val sweep = 360f / items.size
            rotate(rotation) {
                items.forEachIndexed { index, item ->
                    val start = -90f + index * sweep
                    drawArc(colors[index % colors.size], start, sweep, true)
                    drawArc(border, start, sweep, true, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                    val angle = start + sweep / 2f
                    val radians = Math.toRadians(angle.toDouble())
                    val radius = size.minDimension * .32f
                    val x = center.x + kotlin.math.cos(radians).toFloat() * radius
                    val y = center.y + kotlin.math.sin(radians).toFloat() * radius
                    drawContext.canvas.nativeCanvas.save()
                    drawContext.canvas.nativeCanvas.rotate(angle + 90f, x, y)
                    val label = if (items.size <= 8) "${foodEmoji(item.name, item.tag)} ${item.name.take(5)}" else foodEmoji(item.name, item.tag)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColor.toArgb(); this.textSize = textSize; textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
                    drawContext.canvas.nativeCanvas.drawText(label, x, y, paint)
                    drawContext.canvas.nativeCanvas.restore()
                }
            }
        }
        Surface(Modifier.size(62.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) { Box(contentAlignment = Alignment.Center) { Text("🍴", style = MaterialTheme.typography.headlineMedium) } }
        Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.TopCenter).size(58.dp).offset(y = (-10).dp))
    }
}

@Composable private fun mealExpiryLabel(item: FoodItem): String {
    val days = FoodDates.daysBetween(LocalFoodDate.current, item.expiryDate)
    return when { days < 0 -> "已过期 ${-days} 天，请优先处理"; days == 0 -> "今天到期"; days == 1 -> "明天到期"; else -> "剩 $days 天" }
}

private enum class MealScopeMode(val label: String) {
    ALL("全部"),
    FILTER("标签/位置"),
    MANUAL("手动选择"),
}

private fun mealScopeSummary(
    mode: MealScopeMode,
    candidateCount: Int,
    tags: Set<String>,
    customLabels: Set<String>,
    locations: Set<String>,
): String = when (mode) {
    MealScopeMode.ALL -> "范围：全部（$candidateCount 种）"
    MealScopeMode.FILTER -> {
        val conditions = listOfNotNull(
            tags.takeIf { it.isNotEmpty() }?.joinToString("、"),
            customLabels.takeIf { it.isNotEmpty() }?.joinToString("、") { "🏷️$it" },
            locations.takeIf { it.isNotEmpty() }?.joinToString("、"),
        ).joinToString(" · ").ifBlank { "全部标签和位置" }
        "范围：$conditions（$candidateCount 种）"
    }
    MealScopeMode.MANUAL -> "范围：手动选择（$candidateCount 种）"
}

private fun <T> Set<T>.toggle(value: T): Set<T> =
    if (value in this) this - value else this + value

private const val MAX_WHEEL_ITEMS = 12
