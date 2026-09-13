package com.royorange.foodpiration.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.royorange.foodpiration.data.DefaultFoodTags
import com.royorange.foodpiration.data.DefaultFoodLocations
import com.royorange.foodpiration.data.DefaultQuantityUnits
import com.royorange.foodpiration.data.ShelfLifeUnit
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import java.io.File

private enum class CustomChoiceKind { CATEGORY, LOCATION, UNIT }
private data class UsedChoice(val kind:CustomChoiceKind,val value:String,val count:Int)

@Composable
fun FoodFormScreen(state:UiState,vm:MainViewModel,modifier:Modifier,onDelete:(com.royorange.foodpiration.data.FoodItem)->Unit,onNavigateAway:((()->Unit))->Unit){
    val form=state.form;val context=LocalContext.current
    val scrollState=rememberScrollState()
    var showMore by remember(form.editingId){mutableStateOf(form.editingId!=0L)};var showDateTools by remember(form.editingId){mutableStateOf(form.productionDate!=null||form.shelfLifeValue.isNotBlank())}
    var addChoice by remember{mutableStateOf<CustomChoiceKind?>(null)};var usedChoice by remember{mutableStateOf<UsedChoice?>(null)}
    val formCategories=state.categories
    val formLocations=state.locations
    val formUnits=state.quantityUnits
    fun deleteChoice(kind:CustomChoiceKind,value:String){val count=state.foods.count{when(kind){CustomChoiceKind.CATEGORY->it.tag==value;CustomChoiceKind.LOCATION->it.location==value;CustomChoiceKind.UNIT->it.quantityUnit==value}};if(count>0)usedChoice=UsedChoice(kind,value,count)else when(kind){CustomChoiceKind.CATEGORY->vm.removeCategory(value);CustomChoiceKind.LOCATION->vm.removeLocation(value);CustomChoiceKind.UNIT->vm.removeUnit(value)}}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent(),vm::setPhoto);var cameraUri by remember{mutableStateOf<Uri?>(null)};var cameraPath by remember{mutableStateOf<String?>(null)};val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->val path=cameraPath;if(ok&&path!=null)vm.setCameraPhoto(cameraUri,path)else path?.let(::File)?.delete();cameraPath=null}
    fun launchCamera(){val file=File(context.cacheDir,"camera-${System.currentTimeMillis()}.jpg");cameraPath=file.absolutePath;cameraUri=FileProvider.getUriForFile(context,"${context.packageName}.files",file);camera.launch(cameraUri!!)}
    LaunchedEffect(form.nameError,form.expiryError,form.quantityError){when{form.nameError!=null->scrollState.animateScrollTo(0);form.expiryError!=null->scrollState.animateScrollTo(180);form.quantityError!=null->{showMore=true;scrollState.animateScrollTo(520)}}}
    Column(modifier.fillMaxSize().verticalScroll(scrollState).padding(AppSpacing.lg),verticalArrangement=Arrangement.spacedBy(AppSpacing.md)){
        Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.sm)){
            form.barcode?.let{barcode->Surface(shape=RoundedCornerShape(AppRadii.medium),color=MaterialTheme.colorScheme.surfaceVariant){Row(Modifier.fillMaxWidth().padding(horizontal=AppSpacing.md,vertical=AppSpacing.sm),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("商品条码",style=MaterialTheme.typography.labelSmall,color=AppTheme.colors.textSecondary);Text(barcode,style=MaterialTheme.typography.bodyMedium)};TextButton(vm::rescanBarcode){Icon(Icons.Default.QrCodeScanner,null);Text(" 重扫")}}};Spacer(Modifier.height(AppSpacing.sm))}
            Field(form.name,{value->vm.updateForm{it.copy(name=value,nameSource=null,barcodeMessage=if(it.barcode!=null)"名称已由你修改" else null)}},"名称 *",error=form.nameError)
            if(form.lookupInProgress)LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=AppSpacing.sm))
            form.barcodeMessage?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=if(form.nameSource==FormNameSource.LOCAL)MaterialTheme.colorScheme.primary else AppTheme.colors.textSecondary,modifier=Modifier.padding(top=AppSpacing.xs))}
        }
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.2f))
        Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.xs)){DateInput("到期日 *",form.expiryDate,form.derivedField==DateField.EXPIRY,{showDatePicker(context,it,vm::setExpiry)},{vm.clearDateField(DateField.EXPIRY)},form.expiryError);TextButton({showDateTools=!showDateTools},Modifier.heightIn(min=AppSizes.touch)){Icon(if(showDateTools)Icons.Default.ExpandLess else Icons.Default.Calculate,null);Text(if(showDateTools)" 收起日期计算" else " 用生产日期和保质期计算")};if(showDateTools){DateInput("生产日期（可选）",form.productionDate,form.derivedField==DateField.PRODUCTION,{showDatePicker(context,it,vm::setProduction)},{vm.clearDateField(DateField.PRODUCTION)});AdaptiveFormRow({ modifier -> Field(form.shelfLifeValue,vm::setShelfLife,if(form.derivedField==DateField.SHELF_LIFE)"保质期（自动计算，只读）" else "保质期（手动填写）",modifier,KeyboardType.Number,readOnly=form.derivedField==DateField.SHELF_LIFE) }) { modifier -> FixedChoice("单位",form.shelfLifeUnit.label,ShelfLifeUnit.entries.map{it.label},modifier,enabled=form.derivedField!=DateField.SHELF_LIFE){value->ShelfLifeUnit.entries.firstOrNull{it.label==value}?.let(vm::setShelfLifeUnit)} };Text("手动填写任意两项，另一项会自动计算并标为只读。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
        form.inheritedSummary?.let{Surface(shape=RoundedCornerShape(AppRadii.medium),color=MaterialTheme.colorScheme.secondaryContainer.copy(alpha=.55f)){Column(Modifier.fillMaxWidth().padding(AppSpacing.md)){Text("已沿用上次购买信息",fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold);Text(it,style=MaterialTheme.typography.bodySmall,color=AppTheme.colors.textSecondary)}}}
        OutlinedButton({showMore=!showMore},Modifier.fillMaxWidth().testTag("toggle-more")){Icon(if(showMore)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null);Text(if(showMore)" 收起更多信息" else " 添加类别、位置、数量、照片和提醒")}
        if(showMore){Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.xs)){Text("类别、位置与数量",style=MaterialTheme.typography.titleMedium);Text("点按选择；长按自定义选项可管理。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text("类别",style=MaterialTheme.typography.labelMedium);LazyRow(modifier=Modifier.testTag("category-choices"),horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=6.dp)){items(formCategories,key={it}){tag->ManageableChoiceChip(tag,form.tag==tag,tag !in DefaultFoodTags,categoryEmoji(tag),{vm.updateForm{it.copy(tag=tag)}}){deleteChoice(CustomChoiceKind.CATEGORY,tag)}};item{DashedAddChip("添加自定义类别"){addChoice=CustomChoiceKind.CATEGORY}}};Spacer(Modifier.height(6.dp));Text("位置",style=MaterialTheme.typography.labelMedium);LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=6.dp)){items(formLocations,key={it}){location->ManageableChoiceChip(location,form.location==location,location !in DefaultFoodLocations,null,{vm.updateForm{it.copy(location=location)}}){deleteChoice(CustomChoiceKind.LOCATION,location)}};item{DashedAddChip("添加自定义位置"){addChoice=CustomChoiceKind.LOCATION}}};Spacer(Modifier.height(6.dp));Field(form.quantity,{value->vm.updateForm{it.copy(quantity=value.filter{c->c.isDigit()||c=='.'})}},"数量",keyboard=KeyboardType.Decimal,error=form.quantityError);Spacer(Modifier.height(6.dp));Text("单位",style=MaterialTheme.typography.labelMedium);LazyRow(modifier=Modifier.testTag("unit-choices"),horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=6.dp)){items(formUnits,key={it}){unit->ManageableChoiceChip(unit,form.quantityUnit==unit,unit !in DefaultQuantityUnits,null,{vm.updateForm{it.copy(quantityUnit=unit)}}){deleteChoice(CustomChoiceKind.UNIT,unit)}};item{DashedAddChip("添加自定义单位",Modifier.testTag("add-unit")){addChoice=CustomChoiceKind.UNIT}}}}
            FormSection("提醒",Icons.Default.NotificationsActive){ReminderSwitch("到期当天",form.remindDay){vm.updateForm{f->f.copy(remindDay=it)}};ReminderSwitch("提前一周",form.remindWeek){vm.updateForm{f->f.copy(remindWeek=it)}};ReminderSwitch("提前一个月",form.remindMonth){vm.updateForm{f->f.copy(remindMonth=it)}};Text("统一提醒时间可在设置中修改。",style=MaterialTheme.typography.bodySmall,color=AppTheme.colors.textSecondary)}
            FormSection("照片",Icons.Default.PhotoCamera){form.photoPath?.let{PhotoPreview(it);Spacer(Modifier.height(AppSpacing.md))};FlowRow(horizontalArrangement=Arrangement.spacedBy(AppSpacing.sm)){FilledTonalButton(::launchCamera,Modifier.heightIn(min=AppSizes.touch),shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.PhotoCamera,null);Text(" 拍照")};FilledTonalButton({gallery.launch("image/*")},Modifier.heightIn(min=AppSizes.touch),shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.PhotoLibrary,null);Text(" 相册")};if(form.photoPath!=null)TextButton(vm::removePhoto,Modifier.heightIn(min=AppSizes.touch)){Text("删除照片")}}} }
        form.error?.let{Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Assertive})};if(form.editingId!=0L){val item=state.foods.firstOrNull{it.id==form.editingId};OutlinedButton({item?.let(onDelete)},Modifier.fillMaxWidth()){Text("永久删除",color=MaterialTheme.colorScheme.error)}};Spacer(Modifier.height(16.dp))
    }
    addChoice?.let{kind->val label=when(kind){CustomChoiceKind.CATEGORY->"类别";CustomChoiceKind.LOCATION->"位置";CustomChoiceKind.UNIT->"单位"};val options=when(kind){CustomChoiceKind.CATEGORY->state.categories;CustomChoiceKind.LOCATION->state.locations;CustomChoiceKind.UNIT->state.quantityUnits};AddChoiceDialog("添加自定义$label",options,{addChoice=null}){value->when(kind){CustomChoiceKind.CATEGORY->vm.addAndSelectCategory(value);CustomChoiceKind.LOCATION->vm.addAndSelectLocation(value);CustomChoiceKind.UNIT->vm.addAndSelectUnit(value)};addChoice=null}}
    usedChoice?.let{choice->val label=when(choice.kind){CustomChoiceKind.CATEGORY->"类别";CustomChoiceKind.LOCATION->"位置";CustomChoiceKind.UNIT->"单位"};AlertDialog(onDismissRequest={usedChoice=null},title={Text("无法删除$label")},text={Text("已有 ${choice.count} 件食品使用“${choice.value}”，需要先修改这些食品。")},confirmButton={TextButton({usedChoice=null;onNavigateAway{when(choice.kind){CustomChoiceKind.CATEGORY->vm.showFoodsUsingCategory(choice.value);CustomChoiceKind.LOCATION->vm.showFoodsUsingLocation(choice.value);CustomChoiceKind.UNIT->vm.showFoodsUsingUnit(choice.value)}}}){Text("查看相关食品")}},dismissButton={TextButton({usedChoice=null}){Text("取消")}})}
}

@Composable private fun AddChoiceDialog(title:String,existing:List<String>,onDismiss:()->Unit,onAdd:(String)->Unit){var value by remember{mutableStateOf("")};val normalized=value.trim();AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={OutlinedTextField(value,{value=it},Modifier.testTag("custom-choice-input").heightIn(min=AppSizes.control),singleLine=true,label={Text("名称")},supportingText={if(normalized in existing)Text("该选项已存在，确认后会直接选中")},shape=RoundedCornerShape(AppRadii.medium))},confirmButton={TextButton({onAdd(normalized)},Modifier.testTag("confirm-custom-choice"),enabled=normalized.isNotEmpty()){Text("添加")}},dismissButton={TextButton(onDismiss){Text("取消")}},shape=RoundedCornerShape(AppRadii.xLarge),containerColor=AppTheme.colors.glassStrong)}

@Composable private fun AdaptiveFormRow(first:@Composable (Modifier)->Unit,second:@Composable (Modifier)->Unit){
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked=maxWidth<360.dp||LocalDensity.current.fontScale>=1.3f
        if(stacked) Column(verticalArrangement=Arrangement.spacedBy(8.dp)){first(Modifier.fillMaxWidth());second(Modifier.fillMaxWidth())}
        else Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){first(Modifier.weight(1f));second(Modifier.width(120.dp))}
    }
}
