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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.royorange.foodpiration.notifications.*
import com.royorange.foodpiration.ui.theme.AppThemeMode

@Composable
fun SettingsScreen(state:UiState,vm:MainViewModel,modifier:Modifier,onQuickExport:()->Unit,onChooseExport:()->Unit,onShareExport:()->Unit,onImport:()->Unit){
    val context=LocalContext.current;val lifecycleOwner=LocalLifecycleOwner.current
    var notificationState by remember{mutableStateOf(NotificationSupport.state(context))};var testResult by remember{mutableStateOf<String?>(null)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){notificationState=NotificationSupport.state(context)}
    DisposableEffect(lifecycleOwner){val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)notificationState=NotificationSupport.state(context)};lifecycleOwner.lifecycle.addObserver(observer);onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}}
    fun openNotificationSettings(){context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))}
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        FormSection("提醒设置",Icons.Default.NotificationsActive){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("通知状态",fontWeight=FontWeight.SemiBold);Text(when(notificationState){NotificationState.ENABLED->"已启用";NotificationState.PERMISSION_REQUIRED->"需要通知权限";NotificationState.DISABLED->"已在系统或通知渠道中关闭"},style=MaterialTheme.typography.bodySmall,color=if(notificationState==NotificationState.ENABLED)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)};when(notificationState){NotificationState.PERMISSION_REQUIRED->if(Build.VERSION.SDK_INT>=33)TextButton({permission.launch(Manifest.permission.POST_NOTIFICATIONS)}){Text("允许")};NotificationState.DISABLED->TextButton(::openNotificationSettings){Text("系统设置")};else->Unit}}
            HorizontalDivider(Modifier.padding(vertical=10.dp));Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("统一提醒时间",fontWeight=FontWeight.SemiBold);Text("错过后可在过期 3 天内补发一次",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};FilledTonalButton({TimePickerDialog(context,{_,h,m->vm.setReminderTime(ReminderTime(h,m))},state.reminderTime.hour,state.reminderTime.minute,true).show()}){Text("%02d:%02d".format(state.reminderTime.hour,state.reminderTime.minute))}}
            OutlinedButton({testResult=if(NotificationSupport.sendTest(context))"测试通知已发送" else "无法发送，请检查通知设置"},Modifier.fillMaxWidth().padding(top=12.dp)){Icon(Icons.Default.Notifications,null);Text(" 发送测试通知")};testResult?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=if(it.startsWith("测试"))MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,modifier=Modifier.padding(top=6.dp))}}
        FormSection("外观",Icons.Default.Palette){SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()){AppThemeMode.entries.forEachIndexed{index,mode->SegmentedButton(state.themeMode==mode,{vm.setThemeMode(mode)},SegmentedButtonDefaults.itemShape(index,AppThemeMode.entries.size)){Text(when(mode){AppThemeMode.SYSTEM->"跟随系统";AppThemeMode.LIGHT->"浅色";AppThemeMode.DARK->"深色"})}}}}
        FormSection("常用选项",Icons.Default.AutoAwesome){Text("在这里维护自己的类别、位置和单位；添加食品时会优先显示。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(10.dp));DictionaryEditor("类别",state.customCategories,{vm.addDictionaryValue("categories",it)},{vm.removeDictionaryValue("categories",it)});DictionaryEditor("位置",state.customLocations,{vm.addDictionaryValue("locations",it)},{vm.removeDictionaryValue("locations",it)});DictionaryEditor("单位",state.customUnits,{vm.addDictionaryValue("units",it)},{vm.removeDictionaryValue("units",it)})}
        FormSection("数据与备份",Icons.Default.Backup){FilledTonalButton(onShareExport,Modifier.fillMaxWidth(),enabled=!state.backup.busy){Icon(Icons.Default.Share,null);Text(" 分享备份到其他 App")};OutlinedButton(onQuickExport,Modifier.fillMaxWidth(),enabled=!state.backup.busy){Icon(Icons.Default.Upload,null);Text(" 一键导出到目录")};OutlinedButton(onChooseExport,Modifier.fillMaxWidth(),enabled=!state.backup.busy){Icon(Icons.Default.Folder,null);Text(" 选择目录并导出")};OutlinedButton(onImport,Modifier.fillMaxWidth(),enabled=!state.backup.busy){Icon(Icons.Default.Download,null);Text(" 从文件导入备份")};Text("也可以在聊天、网盘或文件 App 中分享备份给 Foodpiration，直接打开导入。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);if(state.backup.busy)LinearProgressIndicator(Modifier.fillMaxWidth())}
    }
}

@Composable private fun DictionaryEditor(label:String,values:List<String>,add:(String)->Unit,remove:(String)->Unit){var input by remember{mutableStateOf("")};Text(label,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=8.dp));Row(verticalAlignment=Alignment.CenterVertically){OutlinedTextField(input,{input=it},Modifier.weight(1f),singleLine=true,placeholder={Text("添加$label")});IconButton({add(input);input=""},enabled=input.isNotBlank()){Icon(Icons.Default.Add,"添加$label")}};if(values.isNotEmpty())FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){values.forEach{value->InputChip(true,{remove(value)},{Text(value)},trailingIcon={Icon(Icons.Default.Close,"移除$value")})}}}
