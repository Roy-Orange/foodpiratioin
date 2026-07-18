package com.royorange.foodpiration.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.royorange.foodpiration.data.DefaultFoodTags
import com.royorange.foodpiration.data.DefaultQuantityUnits
import com.royorange.foodpiration.data.ShelfLifeUnit
import java.io.File

@Composable
fun FoodFormScreen(state:UiState,vm:MainViewModel,modifier:Modifier,onDelete:(com.royorange.foodpiration.data.FoodItem)->Unit){
    val form=state.form;val context=LocalContext.current
    var showMore by remember(form.editingId){mutableStateOf(form.editingId!=0L)};var showDateTools by remember(form.editingId){mutableStateOf(form.productionDate!=null||form.shelfLifeValue.isNotBlank())}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent(),vm::setPhoto);var cameraUri by remember{mutableStateOf<Uri?>(null)};var cameraPath by remember{mutableStateOf<String?>(null)};val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->val path=cameraPath;if(ok&&path!=null)vm.setCameraPhoto(cameraUri,path)else path?.let(::File)?.delete();cameraPath=null}
    fun launchCamera(){val file=File(context.cacheDir,"camera-${System.currentTimeMillis()}.jpg");cameraPath=file.absolutePath;cameraUri=FileProvider.getUriForFile(context,"${context.packageName}.files",file);camera.launch(cameraUri!!)}
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        FormSection("必填信息",Icons.Default.Restaurant){Field(form.name,{value->vm.updateForm{it.copy(name=value)}},"名称 *")}
        FormSection("到期日",Icons.Default.Event){DateInput("到期日 *",form.expiryDate,form.derivedField==DateField.EXPIRY,{showDatePicker(context,it,vm::setExpiry)}){vm.clearDateField(DateField.EXPIRY)};TextButton({showDateTools=!showDateTools}){Icon(if(showDateTools)Icons.Default.ExpandLess else Icons.Default.Calculate,null);Text(if(showDateTools)" 收起日期计算" else " 使用生产日期和保质期计算")};if(showDateTools){DateInput("生产日期（可选）",form.productionDate,form.derivedField==DateField.PRODUCTION,{showDatePicker(context,it,vm::setProduction)}){vm.clearDateField(DateField.PRODUCTION)};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Field(form.shelfLifeValue,vm::setShelfLife,"保质期（可选）",Modifier.weight(1f),KeyboardType.Number);EditableChoice("单位",form.shelfLifeUnit.label,ShelfLifeUnit.entries.map{it.label},Modifier.width(110.dp)){value->vm.setShelfLifeUnit(ShelfLifeUnit.entries.first{it.label==value})}};Text("填写任意两项时，第三项会自动计算。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
        OutlinedButton({showMore=!showMore},Modifier.fillMaxWidth()){Icon(if(showMore)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null);Text(if(showMore)" 收起更多信息" else " 添加类别、位置、数量、照片和提醒")}
        if(showMore){FormSection("类别、标签与库存",Icons.Default.Inventory2){Text("常用类别",style=MaterialTheme.typography.labelMedium);LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=6.dp)){items(state.categories.take(10)){tag->FilterChip(form.tag==tag,{vm.updateForm{it.copy(tag=tag)}},{Text("${categoryEmoji(tag)} $tag")})}};EditableChoice("类别（可自定义）",form.tag,state.categories){value->vm.updateForm{it.copy(tag=value)}};Spacer(Modifier.height(10.dp));EditableChoice("自定义标签（如：孩子的、优先吃）",form.customLabel,state.customLabels){value->vm.updateForm{it.copy(customLabel=value)}};Text("标签会显示在食品卡片中，也可用于筛选与排序。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(10.dp));Text("常用位置",style=MaterialTheme.typography.labelMedium);LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=6.dp)){items(state.locations.take(6)){location->FilterChip(form.location==location,{vm.updateForm{it.copy(location=location)}},{Text(location)})}};EditableChoice("存放位置",form.location,state.locations){value->vm.updateForm{it.copy(location=value)}};Spacer(Modifier.height(10.dp));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Field(form.quantity,{value->vm.updateForm{it.copy(quantity=value.filter{c->c.isDigit()||c=='.'})}},"数量",Modifier.weight(1f),KeyboardType.Decimal);EditableChoice("单位",form.quantityUnit,state.quantityUnits,Modifier.width(120.dp)){value->vm.updateForm{it.copy(quantityUnit=value)}}};LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(top=6.dp)){items(state.quantityUnits.take(6)){unit->SuggestionChip({vm.updateForm{it.copy(quantityUnit=unit)}},{Text(unit)})}}}
            FormSection("照片",Icons.Default.PhotoCamera){form.photoPath?.let{PhotoPreview(it);Spacer(Modifier.height(10.dp))};FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilledTonalButton(::launchCamera){Icon(Icons.Default.PhotoCamera,null);Text(" 拍照")};FilledTonalButton({gallery.launch("image/*")}){Icon(Icons.Default.PhotoLibrary,null);Text(" 相册")};if(form.photoPath!=null)TextButton(vm::removePhoto){Text("删除照片")}}}
            FormSection("提醒",Icons.Default.NotificationsActive){ReminderSwitch("到期当天",form.remindDay){vm.updateForm{f->f.copy(remindDay=it)}};ReminderSwitch("提前一周",form.remindWeek){vm.updateForm{f->f.copy(remindWeek=it)}};ReminderSwitch("提前一个月",form.remindMonth){vm.updateForm{f->f.copy(remindMonth=it)}};Text("统一提醒时间可在设置中修改。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)} }
        form.error?.let{Text(it,color=MaterialTheme.colorScheme.error)};if(form.editingId!=0L){val item=state.foods.firstOrNull{it.id==form.editingId};OutlinedButton({item?.let(onDelete)},Modifier.fillMaxWidth()){Text("永久删除",color=MaterialTheme.colorScheme.error)}};Spacer(Modifier.height(16.dp))
    }
}
