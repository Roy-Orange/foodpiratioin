package com.royorange.foodpiration.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.FoodDates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun FoodDetailScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit) {
    val item = state.detailFood ?: return
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (item.photoPath != null) PhotoPreview(item.photoPath) else FoodCategoryAvatar(item.tag)
                Text(item.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text(detailStatus(item), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                if (item.customLabel != null) AssistChip({}, { Text("🏷️ ${item.customLabel}") }, modifier = Modifier.padding(top = 8.dp))
            }
        }
        FormSection("食品信息", Icons.Default.Info) {
            DetailRow("到期日", item.expiryDate.toString())
            item.productionDate?.let { DetailRow("生产日期", it.toString()) }
            item.tag?.let { DetailRow("类别", "${categoryEmoji(it)} $it") }
            item.location?.let { DetailRow("位置", it) }
            item.quantity?.let { DetailRow("数量", "$it ${item.quantityUnit.orEmpty()}".trim()) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button({ vm.edit(item) }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(6.dp)); Text("编辑") }
            FilledTonalButton({ vm.repurchase(item) }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(Icons.Default.AddShoppingCart, null); Spacer(Modifier.width(6.dp)); Text("再次购买") }
        }
        if (item.status == FoodStatus.ACTIVE) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton({ vm.consume(item) }, Modifier.weight(1f)) { Text("标记吃完") }
            OutlinedButton({ vm.discard(item) }, Modifier.weight(1f)) { Text("标记丢弃") }
        } else OutlinedButton({ vm.restore(item) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Restore, null); Text(" 恢复到库存") }
        FormSection("最近操作", Icons.Default.History) {
            if (state.detailEvents.isEmpty()) Text("暂无操作记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.detailEvents.forEachIndexed { index, event ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(eventIcon(event.type), null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(eventLabel(event), fontWeight = FontWeight.SemiBold)
                        Text(formatEventTime(event.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        TextButton({ onDelete(item) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.DeleteOutline, null, tint = MaterialTheme.colorScheme.error); Text(" 永久删除", color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable private fun DetailRow(label: String, value: String) { Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(88.dp)); Text(value, fontWeight = FontWeight.Medium) } }
private fun detailStatus(item: FoodItem): String = when (item.status) {
    FoodStatus.CONSUMED -> "已吃完"
    FoodStatus.DISCARDED -> "已丢弃"
    FoodStatus.ACTIVE -> FoodDates.daysBetween(LocalDate.now(), item.expiryDate).let { when { it < 0 -> "已过期 ${-it} 天"; it == 0 -> "今天到期"; else -> "剩 $it 天" } }
}
private fun eventLabel(event: FoodEvent) = when (event.type) {
    FoodEventType.CREATED -> "添加食品"
    FoodEventType.UPDATED -> "更新食品信息"
    FoodEventType.CONSUMED -> "标记为已吃完"
    FoodEventType.DISCARDED -> "标记为已丢弃"
    FoodEventType.RESTORED -> "恢复到库存"
    FoodEventType.MOVED -> "移动到 ${event.newLocation ?: "未指定位置"}"
}
private fun eventIcon(type: FoodEventType) = when (type) {
    FoodEventType.CREATED -> Icons.Default.AddCircle
    FoodEventType.UPDATED -> Icons.Default.Edit
    FoodEventType.CONSUMED -> Icons.Default.Done
    FoodEventType.DISCARDED -> Icons.Default.DeleteSweep
    FoodEventType.RESTORED -> Icons.Default.Restore
    FoodEventType.MOVED -> Icons.Default.Place
}
private fun formatEventTime(value: Long): String = Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
