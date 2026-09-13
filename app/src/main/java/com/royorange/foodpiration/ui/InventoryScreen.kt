@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.royorange.foodpiration.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import com.royorange.foodpiration.domain.ExpiryWindow
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.domain.FoodSort
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import java.time.LocalDate

@Composable
fun InventoryScreen(state: UiState, vm: MainViewModel, modifier: Modifier, onDelete: (FoodItem) -> Unit, onZeroQuantity: (FoodItem) -> Unit, onAdd: () -> Unit) {
    val appColors = AppTheme.colors
    var showTodayMeal by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var overviewExpanded by rememberSaveable { mutableStateOf(false) }
    var expiredNoticeDismissed by rememberSaveable(state.today, state.foods.count { it.status == FoodStatus.ACTIVE && it.expiryDate.isBefore(state.today) }) { mutableStateOf(false) }
    var revealedFoodId by remember { mutableStateOf<Long?>(null) }
    var foodSwipeResetKey by remember { mutableIntStateOf(0) }
    fun resetFoodSwipes(){
        revealedFoodId=null
        foodSwipeResetKey++
    }
    val listState=rememberLazyListState()
    val pullToRefreshState=rememberPullToRefreshState()
    val hapticFeedback=LocalHapticFeedback.current
    LaunchedEffect(listState) {
        var wasScrolling=false
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if(wasScrolling&&!scrolling)resetFoodSwipes()
            wasScrolling=scrolling
        }
    }
    LaunchedEffect(state.filter,state.foods,state.selectionMode,showFilters,showTodayMeal) {
        resetFoodSwipes()
    }
    Box(
        modifier=modifier.fillMaxSize().pullToRefresh(
            isRefreshing=state.isRefreshingInventory,
            state=pullToRefreshState,
            threshold=96.dp,
            onRefresh={
                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                overviewExpanded=true
                vm.refreshInventory()
            },
        ).testTag("inventory-pull-refresh"),
    ){
        LazyColumn(state=listState,modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(start=AppSpacing.lg,end=AppSpacing.lg,top=AppSpacing.xs,bottom=96.dp),verticalArrangement=Arrangement.spacedBy(AppSpacing.sm)) {
            if(state.foods.isNotEmpty()) item(key="inventory-overview") {
                if(overviewExpanded) CompactExpiryOverview(state,vm,{
                    resetFoodSwipes()
                    showTodayMeal=true
                }){
                    resetFoodSwipes()
                    overviewExpanded=false
                }
                else HomeExpirySummary(state,vm,{ resetFoodSwipes(); showTodayMeal=true }) {
                    resetFoodSwipes(); hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm); overviewExpanded=true; vm.refreshInventory()
                }
            }
            if(state.foods.isNotEmpty() || state.hasFilters) stickyHeader(key="inventory-search") {
                Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.background) {
                    SearchFilterBar(state,vm,{
                        resetFoodSwipes()
                        showFilters=true
                    },Modifier.padding(vertical=AppSpacing.xs))
                }
            }
            if(state.hasFilters)item(key="active-filters"){ActiveFilterChips(state,vm)}
            val expiredCount=state.foods.count{it.status==FoodStatus.ACTIVE&&it.expiryDate.isBefore(state.today)}
            if(expiredCount>0&&!expiredNoticeDismissed) item(key="expired-food-notice") {
                ExpiredFoodNotice(
                    count=expiredCount,
                    onView={resetFoodSwipes();vm.showExpiredHistory()},
                    onDismiss={expiredNoticeDismissed=true},
                )
            }
            if (state.inventoryFoods.isEmpty()) item { EmptyState(state.hasFilters, onAdd) { vm.clearFilters(false) } }
            else if (state.filter.sort == FoodSort.EXPIRY && state.filter.ascending) {
                foodSection("7 天内", state.weekFoods, appColors.expiryWeek, state, vm, onDelete, onZeroQuantity, revealedFoodId, foodSwipeResetKey, {revealedFoodId=it}) {id->if(revealedFoodId==id)revealedFoodId=null}
                foodSection("8–30 天", state.monthFoods, appColors.expiryMonth, state, vm, onDelete, onZeroQuantity, revealedFoodId, foodSwipeResetKey, {revealedFoodId=it}) {id->if(revealedFoodId==id)revealedFoodId=null}
                foodSection("更晚", state.laterFoods, appColors.expiryLater, state, vm, onDelete, onZeroQuantity, revealedFoodId, foodSwipeResetKey, {revealedFoodId=it}) {id->if(revealedFoodId==id)revealedFoodId=null}
            } else {
                items(state.inventoryFoods, key = { it.uuid }) { item ->
                    FoodSwipeCard(item, vm, onDelete, onZeroQuantity, state.selectionMode,
                        item.id in state.selectedFoodIds, { vm.toggleSelection(item.id) },
                        item.id == revealedFoodId, foodSwipeResetKey, { revealedFoodId = item.id },
                        { if (revealedFoodId == item.id) revealedFoodId = null })
                }
            }
        }
        PullToRefreshDefaults.Indicator(
            state=pullToRefreshState,
            isRefreshing=state.isRefreshingInventory,
            modifier=Modifier.align(Alignment.TopCenter),
        )
    }
    if(showFilters)FilterSheet(state,vm){showFilters=false}
    if(showTodayMeal)TodayMealWheel(state,vm){showTodayMeal=false}
}

@Composable private fun ExpiredFoodNotice(count:Int,onView:()->Unit,onDismiss:()->Unit) {
    Card(
        modifier=Modifier.fillMaxWidth().testTag("expired-food-notice").clickable(onClick=onView),
        shape=RoundedCornerShape(AppRadii.large),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.errorContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start=AppSpacing.md,top=AppSpacing.sm,bottom=AppSpacing.sm),
            verticalAlignment=Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.WarningAmber,null,tint=MaterialTheme.colorScheme.onErrorContainer)
            Column(Modifier.weight(1f).padding(horizontal=AppSpacing.md)) {
                Text("有 $count 个食品已过期",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.onErrorContainer)
                Text("前往“过期待处理”",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onErrorContainer.copy(alpha=.75f))
            }
            IconButton(onDismiss,Modifier.testTag("dismiss-expired-food-notice")) {
                Icon(Icons.Default.Close,"关闭过期食品提醒",tint=MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.foodSection(title: String, foods: List<FoodItem>, color: Color, state: UiState, vm: MainViewModel, onDelete: (FoodItem) -> Unit, onZeroQuantity: (FoodItem) -> Unit, revealedFoodId:Long?, resetKey:Int, onReveal:(Long)->Unit, onClose:(Long)->Unit) {
    if (foods.isEmpty()) return
    item(key="heading-$title") { Text("$title  ${foods.size}", style=MaterialTheme.typography.titleSmall, color=color, modifier=Modifier.padding(top=AppSpacing.sm)) }
    items(foods,key={it.uuid}) { item -> FoodSwipeCard(item, vm, onDelete, onZeroQuantity, state.selectionMode, item.id in state.selectedFoodIds, { vm.toggleSelection(item.id) }, item.id==revealedFoodId, resetKey, {onReveal(item.id)}, {onClose(item.id)}) }
}

@Composable private fun HomeExpirySummary(state:UiState,vm:MainViewModel,onTodayMeal:()->Unit,onReveal:()->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("overview-hint")) {
      val stacked=maxWidth<340.dp||androidx.compose.ui.platform.LocalDensity.current.fontScale>=1.3f
      if(stacked) Column { Row(Modifier.fillMaxWidth()){OverviewMetric("今天到期",state.todayCount,false,Modifier.weight(1f),enabled=false){};OverviewMetric("7 天内",state.nextSevenDaysCount,state.filter.window==ExpiryWindow.WEEK,Modifier.weight(1f)){vm.setWindow(ExpiryWindow.WEEK)}};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onTodayMeal,Modifier.heightIn(min=AppSizes.touch)){Icon(Icons.Default.Casino,null);Text(" 今天吃什么")};IconButton(onReveal,Modifier.size(AppSizes.touch)){Icon(Icons.Default.Refresh,"刷新并展开概览")}} }
      else Row(Modifier.fillMaxWidth().heightIn(min=64.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(AppSpacing.xs)){OverviewMetric("今天到期",state.todayCount,false,Modifier.weight(1f),enabled=false){};OverviewMetric("7 天内",state.nextSevenDaysCount,state.filter.window==ExpiryWindow.WEEK,Modifier.weight(1f)){vm.setWindow(ExpiryWindow.WEEK)};IconButton(onTodayMeal,Modifier.size(AppSizes.touch)){Icon(Icons.Default.Casino,"今天吃什么",tint=MaterialTheme.colorScheme.primary)};IconButton(onReveal,Modifier.size(AppSizes.touch)){Icon(Icons.Default.Refresh,"刷新并展开概览")}}
    }
}

@Composable private fun CompactExpiryOverview(state: UiState, vm: MainViewModel, onTodayMeal:()->Unit, onCollapse:()->Unit) {
    val active=state.foods.filter{it.status==FoodStatus.ACTIVE&&!it.expiryDate.isBefore(state.today)};val today=state.today
    val week=active.count{FoodDates.daysBetween(today,it.expiryDate) in 0..7};val month=active.count{FoodDates.daysBetween(today,it.expiryDate) in 0..30}
    Card(shape=RoundedCornerShape(AppRadii.large),colors=CardDefaults.cardColors(containerColor=AppTheme.colors.surfacePrimary),border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.22f))) {
        FlowRow(Modifier.fillMaxWidth().padding(AppSpacing.xs),verticalArrangement=Arrangement.Center,horizontalArrangement=Arrangement.spacedBy(AppSpacing.xs)){
            OverviewMetric("库存",active.size,state.filter.window==ExpiryWindow.ALL,Modifier.widthIn(min=72.dp)){vm.setWindow(ExpiryWindow.ALL)}
            OverviewMetric("7 天内",week,state.filter.window==ExpiryWindow.WEEK,Modifier.widthIn(min=72.dp)){vm.setWindow(ExpiryWindow.WEEK)}
            OverviewMetric("30 天内",month,state.filter.window==ExpiryWindow.MONTH,Modifier.widthIn(min=72.dp)){vm.setWindow(ExpiryWindow.MONTH)}
            Surface(
                modifier=Modifier.widthIn(min=72.dp).heightIn(min=56.dp).testTag("today-meal").clickable(enabled=active.isNotEmpty(),onClick=onTodayMeal),
                shape=RoundedCornerShape(AppRadii.medium),
                color=Color.Transparent,
            ){
                Column(Modifier.padding(horizontal=AppSpacing.xs,vertical=AppSpacing.sm),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Icon(Icons.Default.Casino,"今天吃什么",Modifier.size(AppSizes.icon),tint=if(active.isNotEmpty())MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha=.38f))
                    Text("吃点啥？",style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Clip)
                }
            }
            IconButton(onCollapse,Modifier.size(40.dp).testTag("collapse-overview")){
                Icon(Icons.Default.ExpandLess,"收起库存概览",Modifier.size(AppSizes.icon))
            }
        }
    }
}

@Composable private fun OverviewMetric(label:String,value:Int,selected:Boolean,modifier:Modifier,enabled:Boolean=true,onClick:()->Unit) { Surface(modifier.heightIn(min=56.dp).clickable(enabled=enabled,onClick=onClick),shape=RoundedCornerShape(AppRadii.medium),color=if(selected)MaterialTheme.colorScheme.primaryContainer.copy(alpha=.45f)else Color.Transparent) { Column(Modifier.padding(horizontal=AppSpacing.xs,vertical=AppSpacing.xs),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(value.toString(),style=MaterialTheme.typography.titleMedium);Text(label,style=MaterialTheme.typography.labelSmall,textAlign=androidx.compose.ui.text.style.TextAlign.Center)} } }

@Composable fun SearchAndFilters(state:UiState,vm:MainViewModel) {
    var showFilters by remember{mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.sm)) {
        SearchFilterBar(state,vm,{showFilters=true})
        ActiveFilterChips(state,vm)
    }
    if(showFilters)FilterSheet(state,vm){showFilters=false}
}

@Composable private fun SearchFilterBar(state:UiState,vm:MainViewModel,onShowFilters:()->Unit,modifier:Modifier=Modifier) {
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        OutlinedTextField(state.filter.query,vm::setQuery,Modifier.weight(1f).heightIn(min=AppSizes.control),placeholder={Text("搜索名称、类别或标签")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true,shape=RoundedCornerShape(AppRadii.medium));Spacer(Modifier.width(AppSpacing.sm))
        if(state.hasFilters)FilledIconButton(onShowFilters,Modifier.size(AppSizes.control)){Icon(Icons.Default.Tune,"筛选（已启用）")}
        else FilledTonalIconButton(onShowFilters,Modifier.size(AppSizes.control)){Icon(Icons.Default.Tune,"筛选")}
    }
}

@Composable private fun ActiveFilterChips(state:UiState,vm:MainViewModel) {
    if(state.hasFilters) LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            if(state.filter.window!=ExpiryWindow.ALL)item{InputChip(true,{vm.setWindow(ExpiryWindow.ALL)},{Text(windowLabel(state.filter.window))},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.tags.toList()){value->InputChip(true,{vm.toggleTag(value)},{Text(value)},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.customLabels.toList()){value->InputChip(true,{vm.toggleCustomLabel(value)},{Text("🏷️ $value")},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.locations.toList()){value->InputChip(true,{vm.toggleLocation(value)},{Text(value)},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            items(state.filter.quantityUnits.toList()){value->InputChip(true,{vm.toggleQuantityUnit(value)},{Text("单位：$value")},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            if(state.filter.sort!=FoodSort.EXPIRY)item{InputChip(true,{vm.setSort(FoodSort.EXPIRY);vm.setAscending(true)},{Text(when(state.filter.sort){FoodSort.CREATED->if(state.filter.ascending)"录入由旧到新" else "录入由新到旧";FoodSort.NAME->"按名称";FoodSort.LABEL->"按标签";FoodSort.EXPIRY->""})},trailingIcon={Icon(Icons.Default.Close,"移除")})}
            if(state.filter.sort==FoodSort.EXPIRY&&!state.filter.ascending)item{InputChip(true,{vm.setAscending(true)},{Text("到期由远到近")},trailingIcon={Icon(Icons.Default.Close,"移除")})};item{AssistChip({vm.clearFilters()},{Text("清除")})}
    }
}

private fun windowLabel(window:ExpiryWindow)=when(window){ExpiryWindow.ALL->"全部";ExpiryWindow.WEEK->"7 天内";ExpiryWindow.MONTH->"30 天内";ExpiryWindow.LATER->"30 天后"}

@Composable private fun FilterSheet(state:UiState,vm:MainViewModel,onDismiss:()->Unit) {
    ModalBottomSheet(onDismiss,shape=RoundedCornerShape(topStart=AppRadii.xLarge,topEnd=AppRadii.xLarge),containerColor=AppTheme.colors.glassStrong) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f).navigationBarsPadding()) {
            Text("筛选与排序",style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(horizontal=AppSpacing.xl,vertical=AppSpacing.sm))
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(horizontal=20.dp,vertical=4.dp)) {
                if (state.tab == AppTab.INVENTORY) item { Text("到期时间",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=8.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){ExpiryWindow.entries.forEach{value->FilterChip(value==state.filter.window,{vm.setWindow(value)},{Text(windowLabel(value))})}} }
                item { Text("类别",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.categories.forEach{tag->FilterChip(tag in state.filter.tags,{vm.toggleTag(tag)},{Text("${categoryEmoji(tag)} $tag")})}} }
                if(state.customLabels.isNotEmpty()) item { Text("自定义标签",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.customLabels.forEach{label->FilterChip(label in state.filter.customLabels,{vm.toggleCustomLabel(label)},{Text("🏷️ $label")})}} }
                item { Text("位置",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.locations.forEach{location->FilterChip(location in state.filter.locations,{vm.toggleLocation(location)},{Text(location)})}} }
                item { Text("数量单位",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){state.quantityUnits.forEach{unit->FilterChip(unit in state.filter.quantityUnits,{vm.toggleQuantityUnit(unit)},{Text(unit)})}} }
                item { Text("排序",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=16.dp,bottom=6.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(state.filter.sort==FoodSort.EXPIRY&&state.filter.ascending,{vm.setSort(FoodSort.EXPIRY);vm.setAscending(true)},{Text("到期由近到远")});FilterChip(state.filter.sort==FoodSort.EXPIRY&&!state.filter.ascending,{vm.setSort(FoodSort.EXPIRY);vm.setAscending(false)},{Text("到期由远到近")});FilterChip(state.filter.sort==FoodSort.CREATED&&!state.filter.ascending,{vm.setSort(FoodSort.CREATED);vm.setAscending(false)},{Text("录入由新到旧")});FilterChip(state.filter.sort==FoodSort.CREATED&&state.filter.ascending,{vm.setSort(FoodSort.CREATED);vm.setAscending(true)},{Text("录入由旧到新")});FilterChip(state.filter.sort==FoodSort.NAME,{vm.setSort(FoodSort.NAME)},{Text("按名称")});FilterChip(state.filter.sort==FoodSort.LABEL,{vm.setSort(FoodSort.LABEL)},{Text("按标签")})} }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal=AppSpacing.xl,vertical=AppSpacing.md),horizontalArrangement=Arrangement.spacedBy(AppSpacing.sm)){OutlinedButton({vm.clearFilters(false)},Modifier.weight(1f).heightIn(min=AppSizes.control),shape=RoundedCornerShape(AppRadii.medium)){Text("全部清除")};Button(onDismiss,Modifier.weight(1f).heightIn(min=AppSizes.control),shape=RoundedCornerShape(AppRadii.medium)){Text("查看结果")}}
        }
    }
}

@Composable private fun EmptyState(filtered:Boolean,onAdd:()->Unit,onClear:()->Unit){Column(Modifier.fillMaxWidth().padding(vertical=64.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(if(filtered)Icons.Default.FilterAltOff else Icons.Default.Inventory2,null,Modifier.size(AppSizes.avatar),tint=MaterialTheme.colorScheme.primary.copy(alpha=.55f));Text(if(filtered)"没有符合条件的食品" else "还没有食品",style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(top=AppSpacing.md));Text(if(filtered)"试试调整筛选条件，或清除全部筛选。" else "添加第一件食品，开始管理到期时间。",style=MaterialTheme.typography.bodyMedium,color=AppTheme.colors.textSecondary,modifier=Modifier.padding(top=AppSpacing.xs));if(filtered)OutlinedButton(onClear,Modifier.padding(top=AppSpacing.lg).heightIn(min=AppSizes.touch),shape=RoundedCornerShape(AppRadii.medium)){Text("清除筛选")}else Button(onAdd,Modifier.padding(top=AppSpacing.lg).heightIn(min=AppSizes.touch).testTag("add-food"),shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Add,null);Text(" 添加食品")}}}
