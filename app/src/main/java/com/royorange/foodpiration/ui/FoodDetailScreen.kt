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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.royorange.foodpiration.data.*
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun FoodDetailScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit) {
    val item = state.detailFood ?: return
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(AppSpacing.lg), verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        Card(shape = RoundedCornerShape(AppRadii.xLarge), colors = CardDefaults.cardColors(containerColor = AppTheme.colors.surfacePrimary), border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.22f))) {
            Column(Modifier.fillMaxWidth().padding(AppSpacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                if (item.photoPath != null) PhotoPreview(item.photoPath) else FoodCategoryAvatar(item.name,item.tag)
                Text(item.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = AppSpacing.md))
                Text(detailStatus(item), color = detailStatusColor(item), style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=AppSpacing.sm))
                if (item.customLabel != null) Surface(shape=RoundedCornerShape(AppRadii.small),color=MaterialTheme.colorScheme.secondaryContainer,modifier=Modifier.padding(top=AppSpacing.sm)){Text("🏷️ ${item.customLabel}",modifier=Modifier.padding(horizontal=AppSpacing.md,vertical=AppSpacing.sm),style=MaterialTheme.typography.labelLarge)}
            }
        }
        FormSection("食品信息", Icons.Default.Info) {
            DetailRow("到期日", formatDate(item.expiryDate))
            item.barcode?.let { DetailRow("商品条码", it) }
            item.productionDate?.let { DetailRow("生产日期", formatDate(it)) }
            item.tag?.let { DetailRow("类别", "${categoryEmoji(it)} $it") }
            item.location?.let { DetailRow("位置", it) }
            item.quantity?.let { DetailRow("数量", "$it ${item.quantityUnit.orEmpty()}".trim()) }
        }
        AdaptiveActions(
            { modifier -> Button({ vm.edit(item) }, modifier.heightIn(min=AppSizes.control), shape=RoundedCornerShape(AppRadii.medium), contentPadding = PaddingValues(horizontal = AppSpacing.md)) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(AppSpacing.sm)); Text("编辑") } },
            { modifier -> FilledTonalButton({ vm.repurchase(item) }, modifier.heightIn(min=AppSizes.control), shape=RoundedCornerShape(AppRadii.medium), contentPadding = PaddingValues(horizontal = AppSpacing.md)) { Icon(Icons.Default.AddShoppingCart, null); Spacer(Modifier.width(AppSpacing.sm)); Text("再次购买") } },
        )
        if (item.status == FoodStatus.ACTIVE) AdaptiveActions(
            { modifier -> OutlinedButton({ vm.consume(item) }, modifier) { Text("标记吃完") } },
            { modifier -> OutlinedButton({ vm.discard(item) }, modifier) { Text("标记丢弃") } },
        ) else OutlinedButton({ vm.restore(item) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Restore, null); Text(" 恢复到库存") }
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

@Composable private fun DetailRow(label: String, value: String) { BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { if(maxWidth<320.dp||LocalDensity.current.fontScale>=1.3f)Column{Text(label,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(value,fontWeight=FontWeight.Medium)}else Row{Text(label,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.width(88.dp));Text(value,fontWeight=FontWeight.Medium)} } }
@Composable private fun AdaptiveActions(first:@Composable (Modifier)->Unit,second:@Composable (Modifier)->Unit){BoxWithConstraints(Modifier.fillMaxWidth()){if(maxWidth<320.dp||LocalDensity.current.fontScale>=1.3f)Column(verticalArrangement=Arrangement.spacedBy(8.dp)){first(Modifier.fillMaxWidth());second(Modifier.fillMaxWidth())}else Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){first(Modifier.weight(1f));second(Modifier.weight(1f))}}}
@Composable private fun detailStatus(item: FoodItem): String = when (item.status) {
    FoodStatus.CONSUMED -> "已吃完"
    FoodStatus.DISCARDED -> "已丢弃"
    FoodStatus.ACTIVE -> FoodDates.daysBetween(LocalFoodDate.current, item.expiryDate).let { when { it < 0 -> "已过期 ${-it} 天"; it == 0 -> "今天到期"; else -> "${it} 天后到期" } }
}
@Composable private fun detailStatusColor(item: FoodItem) = when(item.status){
    FoodStatus.CONSUMED -> AppTheme.colors.expiryInactive
    FoodStatus.DISCARDED -> AppTheme.colors.expiryExpired
    FoodStatus.ACTIVE -> FoodDates.daysBetween(LocalFoodDate.current,item.expiryDate).let { when { it < 0 -> AppTheme.colors.expiryExpired; it == 0 -> AppTheme.colors.expiryToday; it <= 7 -> AppTheme.colors.expiryWeek; it <= 30 -> AppTheme.colors.expiryMonth; else -> AppTheme.colors.expiryLater } }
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
private fun formatEventTime(value: Long): String = Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM,FormatStyle.SHORT))
