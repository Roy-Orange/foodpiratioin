@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.royorange.foodpiration.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import com.royorange.foodpiration.domain.FoodDates
import com.royorange.foodpiration.domain.Urgency
import com.royorange.foodpiration.domain.FoodQuantities
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FoodSwipeCard(item:FoodItem,vm:MainViewModel,onDelete:(FoodItem)->Unit,onZeroQuantity:(FoodItem)->Unit,selectionMode:Boolean,selected:Boolean,onToggleSelection:()->Unit,revealed:Boolean=false,resetKey:Int=0,onReveal:()->Unit={},onClose:()->Unit={}){
    if(selectionMode){FoodCard(item,vm,onDelete,onZeroQuantity,true,selected,onToggleSelection);return}
    val scope=rememberCoroutineScope()
    val revealDistancePx=with(LocalDensity.current){FoodSwipeRevealDistance.toPx()}
    var cardWidth by remember{mutableFloatStateOf(0f)}
    var dragOffset by remember{mutableFloatStateOf(0f)}
    var settleJob by remember{mutableStateOf<Job?>(null)}
    val nestedScrollDispatcher=remember{NestedScrollDispatcher()}
    val nestedScrollConnection=remember{object:NestedScrollConnection{}}
    fun revealDistance()=minOf(cardWidth,revealDistancePx)
    fun settle(revealActions:Boolean){
        settleJob?.cancel()
        val target=if(revealActions)-revealDistance() else 0f
        settleJob=scope.launch{
            animate(dragOffset,target){value,_->dragOffset=value}
            if(revealActions)onReveal()else onClose()
        }
    }
    LaunchedEffect(revealed) {
        if(!revealed&&dragOffset!=0f){
            settleJob?.cancel()
            dragOffset=0f
        }
    }
    LaunchedEffect(resetKey) {
        if(resetKey>0){
            settleJob?.cancel()
            dragOffset=0f
        }
    }
    fun closeThen(action:()->Unit){
        onClose()
        action()
        settle(false)
    }
    Box(
        Modifier.fillMaxWidth().onSizeChanged{cardWidth=it.width.toFloat()},
    ){
        if(dragOffset<0f){
            Row(
                Modifier.matchParentSize().background(MaterialTheme.colorScheme.secondaryContainer,RoundedCornerShape(AppRadii.large)).padding(horizontal=AppSpacing.sm),
                horizontalArrangement=Arrangement.End,
                verticalAlignment=Alignment.CenterVertically,
            ){
                TextButton(
                    onClick={closeThen{vm.edit(item)}},
                    modifier=Modifier.heightIn(min=AppSizes.control).testTag("food-swipe-edit-${item.id}"),
                ){Icon(Icons.Default.Edit,null);Text(" 编辑")}
                VerticalDivider(Modifier.height(24.dp),color=MaterialTheme.colorScheme.outlineVariant)
                TextButton(
                    onClick={closeThen{vm.consume(item)}},
                    modifier=Modifier.heightIn(min=AppSizes.control).testTag("food-swipe-consume-${item.id}"),
                ){Icon(Icons.Default.Done,null);Text(" 已吃完")}
            }
        }
        Box(
            Modifier.offset{IntOffset(dragOffset.roundToInt(),0)}
                .nestedScroll(nestedScrollConnection,nestedScrollDispatcher)
                .pointerInput(cardWidth,revealDistancePx){
                    awaitEachGesture {
                        val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                        var total=Offset.Zero
                        var horizontalDragging=false
                        var verticalLocked=false
                        var horizontalEvidence=0f
                        var verticalEvidence=0f
                        while(true){
                            val event=awaitPointerEvent(PointerEventPass.Initial)
                            val change=event.changes.firstOrNull{it.id==down.id}
                            if(change==null||!change.pressed){
                                if(horizontalDragging)settle(dragOffset<=-revealDistance()*FoodSwipeCommitFraction)
                                break
                            }
                            // positionChange keeps the drag delta stable when LazyColumn moves this card.
                            val delta=change.positionChange()
                            total+=delta
                            if(!horizontalDragging&&!verticalLocked){
                                val crossedHorizontal=abs(total.x)>viewConfiguration.touchSlop&&abs(total.x)>=abs(total.y)*FoodSwipeDirectionBias
                                val crossedVertical=abs(total.y)>viewConfiguration.touchSlop&&abs(total.y)>abs(total.x)
                                if(crossedHorizontal){
                                    horizontalDragging=true
                                    horizontalEvidence=abs(delta.x)
                                    settleJob?.cancel()
                                }else if(crossedVertical){
                                    verticalLocked=true
                                }
                            }
                            if(horizontalDragging){
                                horizontalEvidence=horizontalEvidence*FoodSwipeIntentDecay+abs(delta.x)
                                verticalEvidence=verticalEvidence*FoodSwipeIntentDecay+abs(delta.y)
                                val verticalScrolling=
                                    verticalEvidence>viewConfiguration.touchSlop
                                        &&verticalEvidence>horizontalEvidence*FoodSwipeVerticalDominance
                                val vertical=Offset(0f,delta.y)
                                val preConsumed=nestedScrollDispatcher.dispatchPreScroll(vertical,NestedScrollSource.UserInput)
                                nestedScrollDispatcher.dispatchPostScroll(Offset.Zero,vertical-preConsumed,NestedScrollSource.UserInput)
                                if(!verticalScrolling)dragOffset=(dragOffset+delta.x).coerceIn(-revealDistance(),0f)
                                change.consume()
                            }
                        }
                    }
                },
        ){FoodCard(item,vm,onDelete,onZeroQuantity,false,false,onToggleSelection)}
    }
}

@Composable
fun FoodCard(item:FoodItem,vm:MainViewModel,onDelete:(FoodItem)->Unit,onZeroQuantity:(FoodItem)->Unit= {},selectionMode:Boolean=false,selected:Boolean=false,onToggleSelection:()->Unit={}){
    var menu by remember{mutableStateOf(false)};var quantityDialog by remember{mutableStateOf(false)}
    val urgency=FoodDates.urgency(item.expiryDate, LocalFoodDate.current)
    val colors=AppTheme.colors
    val accent=when{item.status==FoodStatus.DISCARDED->colors.expiryExpired;item.status==FoodStatus.CONSUMED->colors.expiryInactive;urgency==Urgency.EXPIRED->colors.expiryExpired;FoodDates.daysBetween(LocalFoodDate.current,item.expiryDate)==0->colors.expiryToday;urgency==Urgency.WEEK->colors.expiryWeek;urgency==Urgency.MONTH->colors.expiryMonth;else->colors.expiryLater}
    Card(modifier=Modifier.testTag("food-card-${item.id}").semantics{this.selected=selected}.combinedClickable(onClickLabel=if(selectionMode)"切换选择 ${item.name}" else "查看 ${item.name}",onLongClickLabel="选择 ${item.name}",onClick={if(selectionMode)onToggleSelection()else vm.openDetails(item)},onLongClick=onToggleSelection),shape=RoundedCornerShape(AppRadii.large),colors=CardDefaults.cardColors(containerColor=if(selected)MaterialTheme.colorScheme.primaryContainer.copy(alpha=.45f)else colors.surfacePrimary),border=BorderStroke(if(selected)2.dp else 1.dp,if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha=.22f))){
        Column(Modifier.fillMaxWidth()) {
          Row(Modifier.fillMaxWidth().heightIn(min=AppSizes.cardMinHeight),verticalAlignment=Alignment.CenterVertically){Box(Modifier.width(4.dp).heightIn(min=AppSizes.cardMinHeight).background(accent));Spacer(Modifier.width(AppSpacing.md));if(selected)Icon(Icons.Default.CheckCircle,"已选择 ${item.name}",tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(40.dp))else if(item.photoPath==null)FoodCategoryAvatar(item.name,item.tag)else PhotoThumb(item.photoPath);Spacer(Modifier.width(AppSpacing.md))
            Column(Modifier.weight(1f).padding(vertical=AppSpacing.md),verticalArrangement=Arrangement.spacedBy(AppSpacing.xs)){Text(item.name,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis);Text(statusLabel(item),style=MaterialTheme.typography.bodyMedium,color=accent,fontWeight=FontWeight.SemiBold);val meta=listOfNotNull(item.location?.let{"📍 $it"},item.tag,item.customLabel?.let{"🏷️ $it"}).joinToString("  ·  ");if(meta.isNotBlank())Text(meta,style=MaterialTheme.typography.bodySmall,color=colors.textSecondary,maxLines=2,overflow=TextOverflow.Ellipsis)}
            if(!selectionMode)Box{IconButton({menu=true},Modifier.size(AppSizes.touch)){Icon(Icons.Default.MoreVert,"${item.name} 的更多操作")};DropdownMenu(menu,{menu=false},shape=RoundedCornerShape(AppRadii.medium),containerColor=colors.surfacePrimary){DropdownMenuItem({Text("查看详情")},{menu=false;vm.openDetails(item)},leadingIcon={Icon(Icons.Default.Info,null)});DropdownMenuItem({Text("编辑")},{menu=false;vm.edit(item)},leadingIcon={Icon(Icons.Default.Edit,null)});DropdownMenuItem({Text("再次购买")},{menu=false;vm.repurchase(item)},leadingIcon={Icon(Icons.Default.AddShoppingCart,null)});DropdownMenuItem({Text("复制并新增")},{menu=false;vm.duplicate(item)},leadingIcon={Icon(Icons.Default.ContentCopy,null)});if(item.status==FoodStatus.ACTIVE){if(item.quantity==null)DropdownMenuItem({Text("设置数量")},{menu=false;vm.edit(item)},leadingIcon={Icon(Icons.Default.Numbers,null)});DropdownMenuItem({Text("标记为已吃完")},{menu=false;vm.consume(item)},leadingIcon={Icon(Icons.Default.Done,null)});DropdownMenuItem({Text("标记为已丢弃")},{menu=false;vm.discard(item)},leadingIcon={Icon(Icons.Default.DeleteSweep,null)})}else DropdownMenuItem({Text("恢复到库存")},{menu=false;vm.restore(item)},leadingIcon={Icon(Icons.Default.Restore,null)});HorizontalDivider();DropdownMenuItem({Text("永久删除",color=MaterialTheme.colorScheme.error)},{menu=false;onDelete(item)},leadingIcon={Icon(Icons.Default.DeleteOutline,null,tint=MaterialTheme.colorScheme.error)})}}
          }
          if(!selectionMode&&item.status==FoodStatus.ACTIVE&&item.quantityDecimal()!=null){HorizontalDivider(Modifier.padding(horizontal=AppSpacing.md),color=MaterialTheme.colorScheme.outline.copy(alpha=.16f));Row(Modifier.fillMaxWidth().padding(horizontal=AppSpacing.sm),horizontalArrangement=Arrangement.End){QuantityStepper(item,{raw->vm.changeQuantity(item,raw)},{quantityDialog=true},{onZeroQuantity(item)})}}
        }
    }
    if(quantityDialog)QuantityDialog(item,{quantityDialog=false},{raw->val value=runCatching{BigDecimal(raw)}.getOrNull();if(value!=null&&value>BigDecimal.ZERO)vm.changeQuantity(item,raw)else onZeroQuantity(item);quantityDialog=false})
}

@Composable private fun QuantityStepper(item:FoodItem,onChange:(String)->Unit,onExact:()->Unit,onZero:()->Unit){val quantity=item.quantityDecimal()?:return;Row(verticalAlignment=Alignment.CenterVertically){IconButton({val next=FoodQuantities.step(item.quantity,-1)!!;if(next<=BigDecimal.ZERO)onZero()else onChange(FoodQuantities.storageValue(next))},Modifier.size(AppSizes.touch)){Icon(Icons.Default.Remove,"减少 ${item.name} 的数量")};TextButton(onExact,contentPadding=PaddingValues(horizontal=AppSpacing.xs)){Text("${item.quantity}${item.quantityUnit?.let{" $it"}.orEmpty()}",style=MaterialTheme.typography.labelLarge,maxLines=1)};IconButton({onChange(FoodQuantities.storageValue(quantity+BigDecimal.ONE))},Modifier.size(AppSizes.touch)){Icon(Icons.Default.Add,"增加 ${item.name} 的数量")}}}
@Composable private fun QuantityDialog(item:FoodItem,onDismiss:()->Unit,onSave:(String)->Unit){var value by remember{mutableStateOf(item.quantity.orEmpty())};AlertDialog(onDismiss,title={Text("修改 ${item.name} 的数量")},text={OutlinedTextField(value,{value=it.filter{c->c.isDigit()||c=='.'}},label={Text("数量")},suffix={Text(item.quantityUnit.orEmpty())},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),shape=RoundedCornerShape(AppRadii.medium))},confirmButton={TextButton({onSave(value)}){Text("保存")}},dismissButton={TextButton(onDismiss){Text("取消")}},shape=RoundedCornerShape(AppRadii.xLarge),containerColor=AppTheme.colors.glassStrong)}

private fun FoodItem.quantityDecimal()=FoodQuantities.parse(quantity)
@Composable private fun statusLabel(item:FoodItem):String{if(item.status==FoodStatus.CONSUMED)return "已吃完";if(item.status==FoodStatus.DISCARDED)return "已丢弃";val days=FoodDates.daysBetween(LocalFoodDate.current,item.expiryDate);return when{days<0->"已过期 ${-days} 天";days==0->"今天到期";days==1->"明天到期";else->"$days 天后到期"}}
private val FoodSwipeRevealDistance=200.dp
private const val FoodSwipeCommitFraction=.6f
private const val FoodSwipeDirectionBias=.6f
private const val FoodSwipeIntentDecay=.65f
private const val FoodSwipeVerticalDominance=1.15f
