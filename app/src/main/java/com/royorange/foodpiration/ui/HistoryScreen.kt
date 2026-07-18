@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.royorange.foodpiration.data.FoodItem

private enum class HistorySection{EXPIRED,CONSUMED,DISCARDED}

@Composable fun HistoryScreen(state:UiState,vm:MainViewModel,modifier:Modifier,onDelete:(FoodItem)->Unit){var section by remember{mutableStateOf(HistorySection.EXPIRED)};val records=when(section){HistorySection.EXPIRED->state.expiredFoods;HistorySection.CONSUMED->state.consumedFoods;HistorySection.DISCARDED->state.discardedFoods};Column(modifier.fillMaxSize().padding(horizontal=16.dp)){Spacer(Modifier.height(12.dp));SearchAndFilters(state,vm);SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical=10.dp)){HistorySection.entries.forEachIndexed{index,value->SegmentedButton(value==section,{section=value},SegmentedButtonDefaults.itemShape(index,HistorySection.entries.size)){Text(when(value){HistorySection.EXPIRED->"已过期";HistorySection.CONSUMED->"已吃完";HistorySection.DISCARDED->"已丢弃"})}}};if(records.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(if(state.hasFilters)"没有符合当前筛选的记录" else "暂无记录",color=MaterialTheme.colorScheme.onSurfaceVariant)}else LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=96.dp)){items(records,key={it.uuid}){FoodCard(it,vm,onDelete)}}}}
