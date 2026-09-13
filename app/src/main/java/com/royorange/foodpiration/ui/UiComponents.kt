@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import com.royorange.foodpiration.R
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

fun categoryEmoji(tag:String?):String=when(tag){"零食"->"🍪";"饮料"->"🥤";"甜品"->"🍰";"水果"->"🍎";"蔬菜"->"🥬";"乳品"->"🥛";"配料"->"🥣";"调味料"->"🧂";"肉类"->"🥩";"冷冻","冻货"->"❄️";"粉面"->"🍜";else->"🍽️"}

fun foodEmoji(name:String,tag:String?):String {
    val value=name.lowercase()
    val matches=listOf(
        listOf("蛋糕","cake") to "🍰", listOf("冰淇淋","雪糕","ice cream") to "🍨", listOf("饼干","曲奇","cookie") to "🍪",
        listOf("披萨","pizza") to "🍕", listOf("汉堡","burger") to "🍔", listOf("面包","吐司","bread") to "🍞", listOf("米饭","大米","rice") to "🍚", listOf("面","粉","noodle","pasta") to "🍜",
        listOf("奶酪","芝士","cheese") to "🧀", listOf("酸奶","yogurt") to "🥛", listOf("牛奶","羊奶","milk") to "🥛", listOf("鸡蛋","鸭蛋","egg") to "🥚",
        listOf("苹果","apple") to "🍎", listOf("香蕉","banana") to "🍌", listOf("橙","橘","orange") to "🍊", listOf("柠檬","lemon") to "🍋", listOf("葡萄","grape") to "🍇", listOf("草莓","strawberry") to "🍓", listOf("西瓜","watermelon") to "🍉", listOf("桃","peach") to "🍑", listOf("梨","pear") to "🍐",
        listOf("番茄","西红柿","tomato") to "🍅", listOf("胡萝卜","carrot") to "🥕", listOf("玉米","corn") to "🌽", listOf("土豆","马铃薯","potato") to "🥔", listOf("蘑菇","香菇","mushroom") to "🍄", listOf("蔬菜","青菜","生菜","白菜") to "🥬",
        listOf("鸡肉","鸡腿","chicken") to "🍗", listOf("猪肉","牛肉","羊肉","肉","beef","pork") to "🥩", listOf("鱼","fish") to "🐟", listOf("虾","蟹","seafood") to "🦐",
        listOf("咖啡","coffee") to "☕", listOf("茶","tea") to "🍵", listOf("啤酒","beer") to "🍺", listOf("红酒","葡萄酒","wine") to "🍷", listOf("果汁","juice") to "🧃", listOf("水","water") to "💧",
    )
    return matches.firstOrNull{(keywords,_)->keywords.any{value.contains(it)}}?.second?:categoryEmoji(tag)
}

fun Modifier.edgeSwipeBack(enabled:Boolean=true,onBack:()->Unit):Modifier = composed {
    if(!enabled) return@composed this
    val currentOnBack by rememberUpdatedState(onBack)
    val density=LocalDensity.current
    pointerInput(enabled){
        val edgeWidth=with(density){32.dp.toPx()}
        val returnDistance=with(density){80.dp.toPx()}
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            if(down.position.x>edgeWidth)return@awaitEachGesture
            val pointerId=down.id
            val start=down.position
            while(true){
                val event=awaitPointerEvent()
                val change=event.changes.firstOrNull{it.id==pointerId}?:break
                val horizontal=change.position.x-start.x
                val vertical=change.position.y-start.y
                if(horizontal>=returnDistance&&horizontal>abs(vertical)*1.25f){
                    change.consume()
                    currentOnBack()
                    break
                }
                if(!change.pressed||horizontal<0f)break
            }
        }
    }
}

@Composable fun FoodCategoryAvatar(name:String,tag:String?){Surface(Modifier.size(AppSizes.avatar),shape=RoundedCornerShape(AppRadii.medium),color=AppTheme.colors.surfaceSecondary){Box(contentAlignment=Alignment.Center){Text(foodEmoji(name,tag),style=MaterialTheme.typography.headlineSmall)}}}
@Composable fun FormSection(title:String,icon:ImageVector,content:@Composable ColumnScope.()->Unit){Card(shape=RoundedCornerShape(AppRadii.large),colors=CardDefaults.cardColors(containerColor=AppTheme.colors.surfacePrimary),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.28f))){Column(Modifier.fillMaxWidth().padding(AppSpacing.lg)){Row(verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(AppSpacing.sm));Text(title,style=MaterialTheme.typography.titleMedium)};Spacer(Modifier.height(AppSpacing.md));content()}}}
@Composable fun Field(value:String,onValue:(String)->Unit,label:String,modifier:Modifier=Modifier.fillMaxWidth(),keyboard:KeyboardType=KeyboardType.Text,error:String?=null,readOnly:Boolean=false){OutlinedTextField(value,onValue,modifier.heightIn(min=AppSizes.control),label={Text(label)},singleLine=true,readOnly=readOnly,keyboardOptions=KeyboardOptions(keyboardType=keyboard),isError=error!=null,supportingText=error?.let{{Text(it)}},shape=RoundedCornerShape(AppRadii.medium))}
@Composable fun FixedChoice(label:String,value:String,options:List<String>,modifier:Modifier=Modifier.fillMaxWidth(),enabled:Boolean=true,onValue:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    ExposedDropdownMenuBox(open,{if(enabled)open=it},modifier){
        OutlinedTextField(
            value=value,
            onValueChange={},
            modifier=Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth().heightIn(min=AppSizes.control),
            label={Text(if(enabled)label else "$label（自动，只读）")},
            enabled=enabled,
            readOnly=true,
            singleLine=true,
            trailingIcon={if(enabled)ExposedDropdownMenuDefaults.TrailingIcon(open)},
            shape=RoundedCornerShape(AppRadii.medium),
        )
        ExposedDropdownMenu(open,{open=false}){
            options.forEach{option->DropdownMenuItem({Text(option)},{onValue(option);open=false})}
        }
    }
}

private val ChoiceChipMinWidth=76.dp
private val ChoiceChipHeight=AppSizes.touch
private val ChoiceChipCornerRadius=AppRadii.medium

@Composable fun DashedAddChip(description:String,modifier:Modifier=Modifier,onClick:()->Unit){
    val color=MaterialTheme.colorScheme.primary
    Box(modifier.width(ChoiceChipMinWidth).height(ChoiceChipHeight).clickable(onClick=onClick).semantics{contentDescription=description}.drawBehind{val width=1.5.dp.toPx();drawRoundRect(color=color,style=Stroke(width=width,pathEffect=PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(),5.dp.toPx()))),cornerRadius=androidx.compose.ui.geometry.CornerRadius(ChoiceChipCornerRadius.toPx()))},contentAlignment=Alignment.Center){Icon(Icons.Default.Add,null,tint=color)}
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun ManageableChoiceChip(value:String,selected:Boolean,deletable:Boolean,emoji:String?=null,onSelect:()->Unit,onDelete:()->Unit){
    var deleting by remember(value){mutableStateOf(false)}
    Box(Modifier.padding(top=5.dp,end=5.dp)){
        Surface(
            modifier=Modifier.testTag("choice-$value").widthIn(min=ChoiceChipMinWidth).height(ChoiceChipHeight).combinedClickable(onClick={deleting=false;onSelect()},onLongClick={if(deletable)deleting=true}),
            shape=RoundedCornerShape(ChoiceChipCornerRadius),
            color=if(selected)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
            border=BorderStroke(1.dp,if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha=.45f)),
        ){Box(Modifier.padding(horizontal=13.dp,vertical=10.dp),contentAlignment=Alignment.Center){Text(listOfNotNull(emoji,value).joinToString(" "))}}
        if(deleting) Surface(Modifier.align(Alignment.TopEnd).size(24.dp).clickable{deleting=false;onDelete()},shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.error){Box(contentAlignment=Alignment.Center){Icon(Icons.Default.Close,"删除$value",Modifier.size(15.dp),tint=MaterialTheme.colorScheme.onError)}}
    }
}
@Composable fun DateInput(label:String,value:LocalDate?,derived:Boolean,onPick:(LocalDate?)->Unit,onClear:()->Unit,error:String?=null){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f).padding(top=AppSpacing.xs)){OutlinedTextField(value?.let(::formatDate).orEmpty(),{},Modifier.fillMaxWidth().heightIn(min=AppSizes.control).then(if(!derived)Modifier.clearAndSetSemantics{}else Modifier),label={Text(if(derived)"$label（自动计算，只读）" else "$label（点按选择）")},readOnly=true,enabled=!derived,isError=error!=null,supportingText=error?.let{{Text(it)}},trailingIcon={if(!derived)Icon(Icons.Default.CalendarMonth,null)},shape=RoundedCornerShape(AppRadii.medium));if(!derived){val description=listOfNotNull("选择$label",value?.let(::formatDate),error).joinToString("，");Box(Modifier.matchParentSize().clickable(role=Role.Button){onPick(value)}.semantics{contentDescription=description})}};if(value!=null&&!derived)IconButton(onClear,Modifier.size(AppSizes.touch)){Icon(Icons.Default.Close,"清除$label")}}}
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
@Composable fun PhotoThumb(path:String){val px=with(LocalDensity.current){AppSizes.avatar.roundToPx()};Surface(Modifier.size(AppSizes.avatar),shape=RoundedCornerShape(AppRadii.medium),color=AppTheme.colors.surfaceSecondary){SampledPhoto(path,px,px,stringResource(R.string.food_photo),Modifier.fillMaxSize().clip(RoundedCornerShape(AppRadii.medium)))}}
@Composable fun PhotoPreview(path:String){SampledPhoto(path,1080,540,stringResource(R.string.food_photo_preview),Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(AppRadii.medium)))}

fun showDatePicker(context:android.content.Context,initial:LocalDate?,onDate:(LocalDate)->Unit){val date=initial?:LocalDate.now();DatePickerDialog(context,{_,year,month,day->onDate(LocalDate.of(year,month+1,day))},date.year,date.monthValue-1,date.dayOfMonth).show()}
fun formatDate(date:LocalDate):String=date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
