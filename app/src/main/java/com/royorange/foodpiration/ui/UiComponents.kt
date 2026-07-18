@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun categoryEmoji(tag:String?):String=when(tag){"零食"->"🍪";"饮料"->"🥤";"甜品"->"🍰";"水果"->"🍎";"蔬菜"->"🥬";"肉类"->"🥩";"冷冻"->"❄️";"粉面"->"🍜";else->"🍽️"}

@Composable fun FoodCategoryAvatar(tag:String?){Surface(Modifier.size(56.dp),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.primaryContainer){Box(contentAlignment=Alignment.Center){Text(categoryEmoji(tag),style=MaterialTheme.typography.headlineSmall)}}}
@Composable fun FormSection(title:String,icon:ImageVector,content:@Composable ColumnScope.()->Unit){Card(shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.28f))){Column(Modifier.fillMaxWidth().padding(16.dp)){Row(verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(8.dp));Text(title,fontWeight=FontWeight.Bold)};Spacer(Modifier.height(12.dp));content()}}}
@Composable fun Field(value:String,onValue:(String)->Unit,label:String,modifier:Modifier=Modifier.fillMaxWidth(),keyboard:KeyboardType=KeyboardType.Text){OutlinedTextField(value,onValue,modifier,label={Text(label)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=keyboard),shape=RoundedCornerShape(14.dp))}
@Composable fun EditableChoice(label:String,value:String,options:List<String>,modifier:Modifier=Modifier.fillMaxWidth(),onValue:(String)->Unit){var open by remember{mutableStateOf(false)};ExposedDropdownMenuBox(open,{open=it},modifier){OutlinedTextField(value,onValue,Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable).fillMaxWidth(),label={Text(label)},singleLine=true,trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(open)});ExposedDropdownMenu(open,{open=false}){options.filter{value.isBlank()||it.contains(value,true)}.forEach{option->DropdownMenuItem({Text(option)},{onValue(option);open=false})}}}}
@Composable fun DateInput(label:String,value:LocalDate?,derived:Boolean,onPick:(LocalDate?)->Unit,onClear:()->Unit){OutlinedTextField(value?.let(::formatDate).orEmpty(),{},Modifier.fillMaxWidth().padding(top=6.dp),label={Text(if(derived)"$label（自动）" else label)},readOnly=true,enabled=!derived,trailingIcon={Row{if(value!=null&&!derived)IconButton(onClear){Icon(Icons.Default.Close,"清除")};if(!derived)IconButton({onPick(value)}){Icon(Icons.Default.CalendarMonth,"选择日期")}}},shape=RoundedCornerShape(14.dp))}
@Composable fun ReminderSwitch(label:String,checked:Boolean,onChecked:(Boolean)->Unit){Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(checked,onChecked)}}

@Composable fun PhotoThumb(path:String){val loaded by produceState(false to null as androidx.compose.ui.graphics.ImageBitmap?,path){value=true to withContext(Dispatchers.IO){android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()}};Box(Modifier.size(56.dp),contentAlignment=Alignment.Center){when{!loaded.first->CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp);loaded.second==null->Icon(Icons.Default.BrokenImage,"照片无法读取");else->Image(loaded.second!!,"食品照片",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}}}
@Composable fun PhotoPreview(path:String){val loaded by produceState(false to null as androidx.compose.ui.graphics.ImageBitmap?,path){value=true to withContext(Dispatchers.IO){android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()}};Box(Modifier.fillMaxWidth().height(180.dp),contentAlignment=Alignment.Center){when{!loaded.first->CircularProgressIndicator();loaded.second==null->Icon(Icons.Default.BrokenImage,"照片无法读取");else->Image(loaded.second!!,"食品照片预览",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}}}

fun showDatePicker(context:android.content.Context,initial:LocalDate?,onDate:(LocalDate)->Unit){val date=initial?:LocalDate.now();DatePickerDialog(context,{_,year,month,day->onDate(LocalDate.of(year,month+1,day))},date.year,date.monthValue-1,date.dayOfMonth).show()}
fun formatDate(date:LocalDate):String=date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
