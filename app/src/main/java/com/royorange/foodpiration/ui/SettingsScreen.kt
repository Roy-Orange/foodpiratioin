@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.royorange.foodpiration.notifications.*
import com.royorange.foodpiration.ui.theme.AppThemeMode
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme

@Composable
fun SettingsScreen(state:UiState,vm:MainViewModel,modifier:Modifier,onQuickExport:()->Unit,onChooseExport:()->Unit,onShareExport:()->Unit,onImport:()->Unit){
    val context=LocalContext.current;val lifecycleOwner=LocalLifecycleOwner.current
    var notificationState by remember{mutableStateOf(NotificationSupport.state(context))};var testResult by remember{mutableStateOf<String?>(null)}
    var showExportOptions by remember{mutableStateOf(false)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){notificationState=NotificationSupport.state(context)}
    DisposableEffect(lifecycleOwner){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)notificationState=NotificationSupport.state(context)};lifecycleOwner.lifecycle.addObserver(observer);onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}}
    fun openNotificationSettings(){context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))}
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(AppSpacing.lg),verticalArrangement=Arrangement.spacedBy(AppSpacing.md)){
        FormSection("提醒设置",Icons.Default.NotificationsActive){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("通知状态",fontWeight=FontWeight.SemiBold);Text(when(notificationState){NotificationState.ENABLED->"已启用";NotificationState.PERMISSION_REQUIRED->"需要通知权限";NotificationState.DISABLED->"已在系统或通知渠道中关闭"},style=MaterialTheme.typography.bodySmall,color=if(notificationState==NotificationState.ENABLED)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)};when(notificationState){NotificationState.PERMISSION_REQUIRED->if(Build.VERSION.SDK_INT>=33)TextButton({permission.launch(Manifest.permission.POST_NOTIFICATIONS)}){Text("允许")};NotificationState.DISABLED->TextButton(::openNotificationSettings){Text("系统设置")};else->Unit}}
            HorizontalDivider(Modifier.padding(vertical=10.dp));Row(Modifier.fillMaxWidth().heightIn(min=64.dp).clickable{TimePickerDialog(context,{_,h,m->vm.setReminderTime(ReminderTime(h,m))},state.reminderTime.hour,state.reminderTime.minute,true).show()},verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("统一提醒时间",fontWeight=FontWeight.SemiBold);Text("错过后可在过期 3 天内补发一次",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Text("%02d:%02d".format(state.reminderTime.hour,state.reminderTime.minute),fontWeight=FontWeight.Medium);Icon(Icons.Default.ChevronRight,"修改提醒时间",Modifier.padding(start=AppSpacing.sm))}
            OutlinedButton({testResult=if(NotificationSupport.sendTest(context))"测试通知已发送" else "无法发送，请检查通知设置"},Modifier.fillMaxWidth().padding(top=AppSpacing.md).heightIn(min=AppSizes.control),shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Notifications,null);Text(" 发送测试通知")};testResult?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=if(it.startsWith("测试"))AppTheme.colors.success else MaterialTheme.colorScheme.error,modifier=Modifier.padding(top=AppSpacing.sm))}}
        FormSection("外观",Icons.Default.Palette){BoxWithConstraints(Modifier.fillMaxWidth()){val stacked=maxWidth<360.dp||LocalDensity.current.fontScale>=1.3f;if(stacked)Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.xs)){AppThemeMode.entries.forEach{mode->FilterChip(state.themeMode==mode,{vm.setThemeMode(mode)},{Text(when(mode){AppThemeMode.SYSTEM->"跟随系统";AppThemeMode.LIGHT->"浅色";AppThemeMode.DARK->"深色"})},Modifier.fillMaxWidth().heightIn(min=AppSizes.touch))}}else SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()){AppThemeMode.entries.forEachIndexed{index,mode->SegmentedButton(state.themeMode==mode,{vm.setThemeMode(mode)},SegmentedButtonDefaults.itemShape(index,AppThemeMode.entries.size)){Text(when(mode){AppThemeMode.SYSTEM->"跟随系统";AppThemeMode.LIGHT->"浅色";AppThemeMode.DARK->"深色"})}}}}}
        FormSection("数据与备份",Icons.Default.Backup){FilledTonalButton({showExportOptions=true},Modifier.fillMaxWidth().heightIn(min=AppSizes.control),enabled=!state.backup.busy,shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Upload,null);Text(" 导出备份")};Spacer(Modifier.height(AppSpacing.sm));OutlinedButton(onImport,Modifier.fillMaxWidth().heightIn(min=AppSizes.control),enabled=!state.backup.busy,shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Download,null);Text(" 导入备份")};Text("导出后可选择分享到其他 App，或保存到指定目录。",style=MaterialTheme.typography.bodySmall,color=AppTheme.colors.textSecondary);if(state.backup.busy)LinearProgressIndicator(Modifier.fillMaxWidth())}
    }
    if(showExportOptions)ModalBottomSheet(onDismissRequest={showExportOptions=false},containerColor=AppTheme.colors.surfacePrimary){Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal=AppSpacing.lg,vertical=AppSpacing.md)){Text("导出备份",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.padding(bottom=AppSpacing.sm));ListItem(headlineContent={Text("分享到其他 App")},supportingContent={Text("发送到聊天、网盘或文件 App")},leadingContent={Icon(Icons.Default.Share,null)},trailingContent={Icon(Icons.Default.ChevronRight,null)},modifier=Modifier.fillMaxWidth().heightIn(min=64.dp).clickable{showExportOptions=false;onShareExport()},colors=ListItemDefaults.colors(containerColor=androidx.compose.ui.graphics.Color.Transparent));ListItem(headlineContent={Text("保存到上次目录")},supportingContent={Text("直接使用之前选择的目录")},leadingContent={Icon(Icons.Default.Folder,null)},trailingContent={Icon(Icons.Default.ChevronRight,null)},modifier=Modifier.fillMaxWidth().heightIn(min=64.dp).clickable{showExportOptions=false;onQuickExport()},colors=ListItemDefaults.colors(containerColor=androidx.compose.ui.graphics.Color.Transparent));ListItem(headlineContent={Text("选择其他目录")},supportingContent={Text("选择新的保存位置")},leadingContent={Icon(Icons.Default.CreateNewFolder,null)},trailingContent={Icon(Icons.Default.ChevronRight,null)},modifier=Modifier.fillMaxWidth().heightIn(min=64.dp).clickable{showExportOptions=false;onChooseExport()},colors=ListItemDefaults.colors(containerColor=androidx.compose.ui.graphics.Color.Transparent))}}
}
