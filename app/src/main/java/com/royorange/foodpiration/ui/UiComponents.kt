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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.royorange.foodpiration.R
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

private val photoCache = object : android.util.LruCache<String, ImageBitmap>(12 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4 / 1024).coerceAtLeast(1)
}

private fun decodeSampled(path: String, requestedWidth: Int, requestedHeight: Int): ImageBitmap? {
    val cacheKey = "$path@$requestedWidth:$requestedHeight"
    photoCache.get(cacheKey)?.let { return it }
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= requestedWidth && bounds.outHeight / (sample * 2) >= requestedHeight) sample *= 2
    val bitmap = android.graphics.BitmapFactory.decodeFile(path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    return bitmap.asImageBitmap().also { photoCache.put(cacheKey, it) }
}

@Composable private fun SampledPhoto(path:String,widthPx:Int,heightPx:Int,description:String,modifier:Modifier){
    val loaded by produceState(false to null as ImageBitmap?,path,widthPx,heightPx){value=true to withContext(Dispatchers.IO){decodeSampled(path,widthPx,heightPx)}}
    Box(modifier,contentAlignment=Alignment.Center){when{!loaded.first->CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp);loaded.second==null->Icon(Icons.Default.BrokenImage,stringResource(R.string.photo_unreadable));else->Image(loaded.second!!,description,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}}
}
@Composable fun PhotoThumb(path:String){val px=with(LocalDensity.current){56.dp.roundToPx()};SampledPhoto(path,px,px,stringResource(R.string.food_photo),Modifier.size(56.dp))}
@Composable fun PhotoPreview(path:String){SampledPhoto(path,1080,540,stringResource(R.string.food_photo_preview),Modifier.fillMaxWidth().height(180.dp))}

fun showDatePicker(context:android.content.Context,initial:LocalDate?,onDate:(LocalDate)->Unit){val date=initial?:LocalDate.now();DatePickerDialog(context,{_,year,month,day->onDate(LocalDate.of(year,month+1,day))},date.year,date.monthValue-1,date.dayOfMonth).show()}
fun formatDate(date:LocalDate):String=date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
