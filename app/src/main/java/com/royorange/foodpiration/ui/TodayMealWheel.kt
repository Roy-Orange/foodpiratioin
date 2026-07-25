@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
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
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun TodayMealWheel(state: UiState, vm: MainViewModel, onDismiss: () -> Unit) {
    val active = state.foods.filter { it.status == FoodStatus.ACTIVE }.sortedBy { it.expiryDate }
    var wheelItems by remember(active.map { it.id }) { mutableStateOf(active.take(MAX_WHEEL_ITEMS)) }
    var result by remember { mutableStateOf<FoodItem?>(null) }
    var spinning by remember { mutableStateOf(false) }
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun spin() {
        if (spinning || active.isEmpty()) return
        val chosen = vm.pickTodayMeal() ?: return
        val visible = if (wheelItems.any { it.id == chosen.id }) wheelItems else (listOf(chosen) + active.filterNot { it.id == chosen.id }).take(MAX_WHEEL_ITEMS)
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
                Text(if (active.size > 3) "库存超过 3 种：不会重复最近两次结果" else "库存不超过 3 种：允许重复结果", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(16.dp))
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
                Button(::spin, Modifier.fillMaxWidth().heightIn(min = AppSizes.controlLarge).padding(bottom = AppSpacing.xs).testTag("spin-meal-wheel"), enabled = active.isNotEmpty() && !spinning,shape=RoundedCornerShape(AppRadii.medium)) {
                    Icon(Icons.Default.RestaurantMenu, null)
                    Text(when { spinning -> "  转动中…"; result == null -> "  开始转动"; else -> "  再转一次" })
                }
                Spacer(Modifier.navigationBarsPadding())
            }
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

private fun mealExpiryLabel(item: FoodItem): String {
    val days = FoodDates.daysBetween(LocalDate.now(), item.expiryDate)
    return when { days < 0 -> "已过期 ${-days} 天，请优先处理"; days == 0 -> "今天到期"; days == 1 -> "明天到期"; else -> "剩 $days 天" }
}

private const val MAX_WHEEL_ITEMS = 12
