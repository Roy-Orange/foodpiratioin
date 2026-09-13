@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme

@Composable
fun HistoryScreen(state:UiState,vm:MainViewModel,modifier:Modifier,onDelete:(FoodItem)->Unit,onZeroQuantity:(FoodItem)->Unit) {
    val records=when(state.historySection){
        HistorySection.EXPIRED->state.expiredFoods
        HistorySection.CONSUMED->state.consumedFoods
        HistorySection.DISCARDED->state.discardedFoods
    }
    Column(modifier.fillMaxSize().padding(horizontal=AppSpacing.lg).testTag("history-screen")) {
        Spacer(Modifier.height(AppSpacing.md))
        SearchAndFilters(state,vm)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical=AppSpacing.md)) {
            val stacked=maxWidth<360.dp||LocalDensity.current.fontScale>=1.3f
            if(stacked)Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.xs)){HistorySection.entries.forEach{value->FilterChip(selected=value==state.historySection,onClick={vm.selectHistorySection(value)},label={Text(when(value){HistorySection.EXPIRED->"过期待处理";HistorySection.CONSUMED->"已吃完";HistorySection.DISCARDED->"已丢弃"})},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("history-section-${value.name.lowercase()}"))}}
            else SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {HistorySection.entries.forEachIndexed { index,value -> SegmentedButton(selected=value==state.historySection,onClick={vm.selectHistorySection(value)},shape=SegmentedButtonDefaults.itemShape(index,HistorySection.entries.size),modifier=Modifier.testTag("history-section-${value.name.lowercase()}")){Text(when(value){HistorySection.EXPIRED->"过期待处理";HistorySection.CONSUMED->"已吃完";HistorySection.DISCARDED->"已丢弃"})}}}
        }
        if(records.isEmpty()) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Text(if(state.hasFilters)"没有符合条件的记录" else "暂无记录",style=MaterialTheme.typography.titleLarge)
                Text(if(state.hasFilters)"调整或清除筛选条件后再试。" else if(state.historySection==HistorySection.EXPIRED)"已过期但尚未处理的食品会显示在这里。" else "已处理的食品会显示在这里。",style=MaterialTheme.typography.bodyMedium,color=AppTheme.colors.textSecondary,modifier=Modifier.padding(top=AppSpacing.xs))
            }
        } else LazyColumn(verticalArrangement=Arrangement.spacedBy(AppSpacing.md),contentPadding=PaddingValues(bottom=96.dp)) {
            items(records,key={it.uuid}){FoodCard(it,vm,onDelete,onZeroQuantity)}
        }
    }
}
