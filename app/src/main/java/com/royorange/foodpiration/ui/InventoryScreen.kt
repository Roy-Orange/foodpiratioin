@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import com.royorange.foodpiration.domain.ExpiryWindow
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.domain.FoodSort
import java.time.LocalDate

@Composable
fun InventoryScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit, onZeroQuantity: (FoodItem) -> Unit) {
    val errorColor = MaterialTheme.colorScheme.error
    val primaryColor = MaterialTheme.colorScheme.primary
    var showTodayMeal by remember { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ExpiryOverview(state, vm) { showTodayMeal = true } }
        item { SearchAndFilters(state, vm) }
        if (state.inventoryFoods.isEmpty()) item { EmptyState(state.hasFilters, vm::openNew) { vm.clearFilters(false) } }
        else {
            foodSection("已过期", state.expiredFoods, errorColor, state, vm, onDelete, onZeroQuantity)
            foodSection("7 天内", state.weekFoods, Color(0xFFD97706), state, vm, onDelete, onZeroQuantity)
            foodSection("30 天内", state.monthFoods, Color(0xFFB7791F), state, vm, onDelete, onZeroQuantity)
            foodSection("更晚", state.laterFoods, primaryColor, state, vm, onDelete, onZeroQuantity)
        }
    }
    if(showTodayMeal)TodayMealWheel(state,vm){showTodayMeal=false}
}

private fun androidx.compose.foundation.lazy.LazyListScope.foodSection(title: String, foods: List<FoodItem>, color: Color, state: UiState, vm: MainViewModel, onDelete: (FoodItem) -> Unit, onZeroQuantity: (FoodItem) -> Unit) {
    if (foods.isEmpty()) return
    item(key="heading-$title") { Text("$title  ${foods.size}", style=MaterialTheme.typography.titleSmall, fontWeight=FontWeight.Bold, color=color, modifier=Modifier.padding(top=6.dp)) }
    items(foods,key={it.uuid}) { item -> FoodSwipeCard(item, vm, onDelete, onZeroQuantity, state.selectionMode, item.id in state.selectedFoodIds, { vm.toggleSelection(item.id) }) }
}

@Composable private fun ExpiryOverview(state: UiState, vm: MainViewModel, onTodayMeal:()->Unit) {
    val active=state.foods.filter{it.status==FoodStatus.ACTIVE};val today=LocalDate.now()
    val week=active.count{FoodDates.daysBetween(today,it.expiryDate) in 0..7};val month=active.count{FoodDates.daysBetween(today,it.expiryDate) in 8..30}
    Card(shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)) { Column(Modifier.padding(18.dp)) {
        Text("先吃什么？",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimaryContainer)
        Text("优先处理临期食品，减少浪费",color=MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=.75f));Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) { val stacked=maxWidth<300.dp||LocalDensity.current.fontScale>=1.5f
            if(stacked)Column(verticalArrangement=Arrangement.spacedBy(6.dp)){OverviewMetric("库存",active.size,state.filter.window==ExpiryWindow.ALL,Modifier.fillMaxWidth()){vm.setWindow(ExpiryWindow.ALL)};OverviewMetric("7 天内",week,state.filter.window==ExpiryWindow.WEEK,Modifier.fillMaxWidth()){vm.setWindow(ExpiryWindow.WEEK)};OverviewMetric("30 天内",month,state.filter.window==ExpiryWindow.MONTH,Modifier.fillMaxWidth()){vm.setWindow(ExpiryWindow.MONTH)}}
            else Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OverviewMetric("库存",active.size,state.filter.window==ExpiryWindow.ALL,Modifier.weight(1f)){vm.setWindow(ExpiryWindow.ALL)};OverviewMetric("7 天内",week,state.filter.window==ExpiryWindow.WEEK,Modifier.weight(1f)){vm.setWindow(ExpiryWindow.WEEK)};OverviewMetric("30 天内",month,state.filter.window==ExpiryWindow.MONTH,Modifier.weight(1f)){vm.setWindow(ExpiryWindow.MONTH)}}
        }
        FilledTonalButton(onTodayMeal,Modifier.fillMaxWidth().padding(top=12.dp).heightIn(min=52.dp).testTag("today-meal"),enabled=active.isNotEmpty()){Icon(Icons.Default.Casino,null);Text(" 今天吃什么")}
    } }
}

@Composable private fun OverviewMetric(label:String,value:Int,selected:Boolean,modifier:Modifier,onClick:()->Unit) { Surface(modifier.clickable(onClick=onClick),shape=RoundedCornerShape(16.dp),color=if(selected)MaterialTheme.colorScheme.surface.copy(alpha=.92f)else Color.Transparent) { Column(Modifier.padding(horizontal=10.dp,vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(value.toString(),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.labelMedium)} } }

@Composable fun SearchAndFilters(state:UiState,vm:MainViewModel) {
    var showFilters by remember{mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) { Row(verticalAlignment=Alignment.CenterVertically) {
        OutlinedTextField(state.filter.query,vm::setQuery,Modifier.weight(1f),placeholder={Text("搜索名称、类别或标签")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true,shape=RoundedCornerShape(18.dp));Spacer(Modifier.width(8.dp));FilledTonalIconButton({showFilters=true},Modifier.size(52.dp)){Icon(Icons.Default.Tune,"筛选")}
    }
        if(state.hasFilters) LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            if(state.filter.window!=ExpiryWindow.ALL)item{InputChip(true,{vm.setWindow(ExpiryWindow.ALL)},{Text(windowLabel(state.filter.window))},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.tags.toList()){value->InputChip(true,{vm.toggleTag(value)},{Text(value)},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.customLabels.toList()){value->InputChip(true,{vm.toggleCustomLabel(value)},{Text("🏷️ $value")},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.locations.toList()){value->InputChip(true,{vm.toggleLocation(value)},{Text(value)},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.quantityUnits.toList()){value->InputChip(true,{vm.toggleQuantityUnit(value)},{Text("单位：$value")},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            if(state.filter.sort!=FoodSort.EXPIRY)item{InputChip(true,{vm.setSort(FoodSort.EXPIRY)},{Text(if(state.filter.sort==FoodSort.NAME)"按名称" else "按标签")},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            if(!state.filter.ascending)item{InputChip(true,{vm.setAscending(true)},{Text("由远到近")},trailingIcon={Icon(Icons.Default.Close,"移除")})};item{AssistChip({vm.clearFilters()},{Text("清除")})}
        }
    }
    if(showFilters)FilterSheet(state,vm){showFilters=false}
}

private fun windowLabel(window:ExpiryWindow)=when(window){ExpiryWindow.ALL->"全部";ExpiryWindow.WEEK->"7 天内";ExpiryWindow.MONTH->"30 天内";ExpiryWindow.LATER->"30 天后"}

@Composable private fun FilterSheet(state:UiState,vm:MainViewModel,onDismiss:()->Unit) {
    ModalBottomSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f).navigationBarsPadding()) {
            Text("筛选与排序",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(horizontal=20.dp,vertical=8.dp))
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(horizontal=20.dp,vertical=4.dp)) {
                item { Text("到期时间",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=8.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){ExpiryWindow.entries.forEach{value->FilterChip(value==state.filter.window,{vm.setWindow(value)},{Text(windowLabel(value))})}} }
                item { Text("类别",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.categories.forEach{tag->FilterChip(tag in state.filter.tags,{vm.toggleTag(tag)},{Text("${categoryEmoji(tag)} $tag")})}} }
                if(state.customLabels.isNotEmpty()) item { Text("自定义标签",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.customLabels.forEach{label->FilterChip(label in state.filter.customLabels,{vm.toggleCustomLabel(label)},{Text("🏷️ $label")})}} }
                item { Text("位置",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.locations.forEach{location->FilterChip(location in state.filter.locations,{vm.toggleLocation(location)},{Text(location)})}} }
                item { Text("数量单位",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));Text("可在添加食品时通过 + 管理自定义单位",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.quantityUnits.forEach{unit->FilterChip(unit in state.filter.quantityUnits,{vm.toggleQuantityUnit(unit)},{Text(unit)})}} }
                item { Text("排序",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(state.filter.sort==FoodSort.EXPIRY&&state.filter.ascending,{vm.setSort(FoodSort.EXPIRY);vm.setAscending(true)},{Text("到期由近到远")});FilterChip(state.filter.sort==FoodSort.EXPIRY&&!state.filter.ascending,{vm.setSort(FoodSort.EXPIRY);vm.setAscending(false)},{Text("到期由远到近")});FilterChip(state.filter.sort==FoodSort.NAME,{vm.setSort(FoodSort.NAME)},{Text("按名称")});FilterChip(state.filter.sort==FoodSort.LABEL,{vm.setSort(FoodSort.LABEL)},{Text("按标签")})} }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){OutlinedButton({vm.clearFilters(false)},Modifier.weight(1f)){Text("全部清除")};Button(onDismiss,Modifier.weight(1f)){Text("查看结果")}}
        }
    }
}

@Composable private fun EmptyState(filtered:Boolean,onAdd:()->Unit,onClear:()->Unit){Column(Modifier.fillMaxWidth().padding(vertical=64.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(if(filtered)Icons.Default.FilterAltOff else Icons.Default.Inventory2,null,Modifier.size(54.dp),tint=MaterialTheme.colorScheme.primary.copy(alpha=.55f));Text(if(filtered)"没有符合当前筛选的食品" else "还没有食品",modifier=Modifier.padding(top=10.dp),color=MaterialTheme.colorScheme.onSurfaceVariant);if(filtered)OutlinedButton(onClear,Modifier.padding(top=14.dp)){Text("清除筛选")}else Button(onAdd,Modifier.padding(top=14.dp).testTag("add-food")){Icon(Icons.Default.Add,null);Text(" 添加食品")}}}
