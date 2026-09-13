@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.royorange.foodpiration.ui

import android.net.Uri
import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.royorange.foodpiration.data.FoodItem
import com.royorange.foodpiration.data.FoodStatus
import com.royorange.foodpiration.data.RestoreMode
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import com.royorange.foodpiration.ui.theme.AppTheme

@Composable
fun FoodpirationApp(viewModel: MainViewModel, state: UiState, requestedFoodId: Long? = null, incomingBackupUri: Uri? = null, onIncomingBackupConsumed: () -> Unit = {}) {
    CalendarRefresh(viewModel)
    CompositionLocalProvider(LocalFoodDate provides state.today) {
        FoodpirationContent(viewModel, state, requestedFoodId, incomingBackupUri, onIncomingBackupConsumed)
    }
}

@Composable
private fun FoodpirationContent(viewModel: MainViewModel, state: UiState, requestedFoodId: Long?, incomingBackupUri: Uri?, onIncomingBackupConsumed: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var confirmDiscardForm by remember { mutableStateOf(false) }
    var pendingFormNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingDelete by remember { mutableStateOf<FoodItem?>(null) }
    var zeroQuantityItem by remember { mutableStateOf<FoodItem?>(null) }
    var batchStatus by remember { mutableStateOf<FoodStatus?>(null) }
    var showMoveSheet by remember { mutableStateOf(false) }
    var showAddMethod by remember { mutableStateOf(false) }
    val formDirty = state.showForm && hasUnsavedFormChanges(state.form,state.formBaseline)
    val closeForm = { if (formDirty) confirmDiscardForm = true else viewModel.closeForm() }
    val pagerState = rememberPagerState(initialPage = state.tab.ordinal, pageCount = { AppTab.entries.size })

    val backupPrefs = remember { context.getSharedPreferences("backup", android.content.Context.MODE_PRIVATE) }
    val chooseBackupFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            backupPrefs.edit().putString("tree", it.toString()).apply()
            viewModel.exportBackup(it)
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(viewModel::inspectBackup) }

    LaunchedEffect(requestedFoodId) { requestedFoodId?.let(viewModel::openFood) }
    LaunchedEffect(state.tab) { if (pagerState.currentPage != state.tab.ordinal) pagerState.animateScrollToPage(state.tab.ordinal) }
    LaunchedEffect(pagerState) { snapshotFlow { pagerState.settledPage }.collect { page -> viewModel.selectTab(AppTab.entries[page]) } }
    LaunchedEffect(incomingBackupUri) { incomingBackupUri?.let { viewModel.inspectBackup(it); onIncomingBackupConsumed() } }
    LaunchedEffect(state.backup.shareUri) {
        state.backup.shareUri?.let { uri ->
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "Foodpiration backup", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, "分享 Foodpiration 备份"))
            viewModel.consumeShareBackup()
        }
    }
    LaunchedEffect(state.savedMessage, state.backup.message) {
        (state.savedMessage ?: state.backup.message)?.let {
            val canUndo = state.undoEventIds.isNotEmpty()
            val result = snackbar.showSnackbar(
                message = it,
                actionLabel = if (canUndo) "撤销" else null,
                withDismissAction = canUndo,
                duration = if (canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoLastAction()
            if (state.savedMessage != null) viewModel.consumeSavedMessage() else viewModel.clearBackupMessage()
        }
    }
    BackHandler(state.selectionMode) { viewModel.clearSelection() }
    BackHandler(state.showScanner) { viewModel.closeScanner() }
    BackHandler(state.showForm && !state.showScanner) { closeForm() }
    BackHandler(state.showSettings) { viewModel.closeSettings() }
    BackHandler(state.detailFoodId != null) { viewModel.closeDetails() }

    if (state.showScanner) {
        BarcodeScannerScreen(viewModel::acceptScannedBarcode, viewModel::closeScanner, viewModel::manualFromScanner)
        return
    }

    Scaffold(
        modifier = Modifier.edgeSwipeBack(
            enabled = state.showForm || state.showSettings || state.detailFoodId != null,
            onBack = { when { state.showForm -> closeForm(); state.showSettings -> viewModel.closeSettings(); else -> viewModel.closeDetails() } },
        ).testTag("app-scaffold"),
        snackbarHost = { SnackbarHost(snackbar) { data -> Snackbar(data, shape = RoundedCornerShape(AppRadii.medium), containerColor = AppTheme.colors.glassStrong, contentColor = AppTheme.colors.textPrimary) } },
        topBar = { AppTopBar(state, { when { state.showForm -> closeForm(); state.showSettings -> viewModel.closeSettings(); else -> viewModel.closeDetails() } }, viewModel::openSettings, viewModel::selectTab, viewModel::clearSelection, viewModel::selectAllCurrent) },
        bottomBar = {
            when {
                state.showForm -> SaveBar(state.form.editingId != 0L, state.form.barcode != null, state.isSaving, { viewModel.save() }, { viewModel.save(true) })
                state.selectionMode -> SelectionBar({ batchStatus = FoodStatus.CONSUMED }, { batchStatus = FoodStatus.DISCARDED }, { showMoveSheet = true })
            }
        },
        floatingActionButton = {
            if (!state.showForm && !state.showSettings && state.detailFoodId == null && !state.selectionMode && (state.tab != AppTab.INVENTORY || state.inventoryFoods.isNotEmpty())) ExtendedFloatingActionButton(onClick = { showAddMethod = true }, modifier = Modifier.heightIn(min=AppSizes.controlLarge).testTag("add-food"), shape=RoundedCornerShape(AppRadii.medium)) { Icon(Icons.Default.Add, "添加食品"); Spacer(Modifier.width(AppSpacing.sm)); Text("添加") }
        },
    ) { padding ->
        when {
            state.showForm -> FoodFormScreen(state, viewModel, Modifier.padding(padding), onDelete = { pendingDelete = it }, onNavigateAway = { action ->
                if (formDirty) { pendingFormNavigation = action; confirmDiscardForm = true } else action()
            })
            state.showSettings -> SettingsScreen(state, viewModel, Modifier.padding(padding),
                onQuickExport = { backupPrefs.getString("tree", null)?.let(Uri::parse)?.let(viewModel::exportBackup) ?: chooseBackupFolder.launch(null) },
                onChooseExport = { chooseBackupFolder.launch(null) }, onShareExport = viewModel::shareBackup, onImport = { importBackup.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) })
            state.detailFoodId != null -> FoodDetailScreen(state, viewModel, Modifier.padding(padding), { pendingDelete = it })
            else -> HorizontalPager(pagerState, Modifier.fillMaxSize().padding(padding).testTag("main-pager"), userScrollEnabled = !state.selectionMode) { page ->
                when (AppTab.entries[page]) {
                    AppTab.INVENTORY -> InventoryScreen(state.copy(tab = AppTab.INVENTORY), viewModel, Modifier.fillMaxSize(), { pendingDelete = it }, { zeroQuantityItem = it }) { showAddMethod = true }
                    AppTab.HISTORY -> HistoryScreen(state.copy(tab = AppTab.HISTORY), viewModel, Modifier.fillMaxSize(), onDelete = { pendingDelete = it }, onZeroQuantity = { zeroQuantityItem = it })
                }
            }
        }
    }

    if (showAddMethod) AddMethodSheet(
        onDismiss = { showAddMethod = false },
        onScan = { showAddMethod = false; viewModel.openScanner() },
        onManual = { showAddMethod = false; viewModel.openNew() },
    )
    pendingDelete?.let { item -> ConfirmDeleteDialog(item, { pendingDelete = null }) { viewModel.delete(item); pendingDelete = null; if (state.showForm) viewModel.closeForm(); if (state.detailFoodId != null) viewModel.closeDetails() } }
    zeroQuantityItem?.let { item -> ZeroQuantityDialog(item, { zeroQuantityItem = null }, { viewModel.consume(item); zeroQuantityItem = null }, { viewModel.discard(item); zeroQuantityItem = null }) }
    batchStatus?.let { status -> BatchStatusDialog(state.selectedFoodIds.size, status, { batchStatus = null }) { viewModel.batchMark(status); batchStatus = null } }
    if (showMoveSheet) MoveLocationSheet(state.locations, { showMoveSheet = false }, { viewModel.batchMove(it); showMoveSheet = false })
    if (confirmDiscardForm) AlertDialog({ confirmDiscardForm = false; pendingFormNavigation = null }, title = { Text("放弃未保存的修改？") }, text = { Text("当前修改尚未保存，离开后将丢失。") }, confirmButton = { TextButton({ val action=pendingFormNavigation; pendingFormNavigation=null; confirmDiscardForm=false; if(action!=null) action() else viewModel.closeForm() }) { Text("放弃修改", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ confirmDiscardForm = false; pendingFormNavigation = null }) { Text("继续编辑") } })
    state.backup.summary?.let { summary -> BackupDialog(summary.exportedAt, summary.foodCount, summary.photoCount, state.backup.busy, viewModel::clearBackupMessage, { viewModel.restoreBackup(RestoreMode.REPLACE) }, { viewModel.restoreBackup(RestoreMode.MERGE) }) }
}

internal fun hasUnsavedFormChanges(current:FormState,baseline:FormState):Boolean {
    fun comparable(form:FormState)=form.copy(error=null,nameError=null,expiryError=null,quantityError=null,barcodeMessage=null,lookupInProgress=false,nameSource=null)
    return comparable(current)!=comparable(baseline)
}

@Composable
private fun AppTopBar(state: UiState, onBack: () -> Unit, onSettings: () -> Unit, onTab: (AppTab) -> Unit, onClearSelection: () -> Unit, onSelectAll: () -> Unit) {
    val home= !state.showForm && !state.showSettings && state.detailFoodId == null && !state.selectionMode
    Surface(color=AppTheme.colors.glassRegular,shadowElevation=2.dp){Row(Modifier.statusBarsPadding().fillMaxWidth().height(AppSizes.topBar).padding(horizontal=AppSpacing.sm),verticalAlignment=Alignment.CenterVertically) {
        when {
            state.selectionMode -> {
                IconButton(onClearSelection) { Icon(Icons.Default.Close, "退出多选") }
                Text("已选择 ${state.selectedFoodIds.size} 项", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onSelectAll) { Text("全选") }
            }
            home -> {
                Box(Modifier.size(AppSizes.touch),contentAlignment=Alignment.Center){Icon(Icons.Default.Kitchen,"Foodpiration",tint=MaterialTheme.colorScheme.primary)}
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center){SingleChoiceSegmentedButtonRow(Modifier.width(168.dp)){AppTab.entries.forEachIndexed{index,tab->SegmentedButton(state.tab==tab,{onTab(tab)},SegmentedButtonDefaults.itemShape(index,AppTab.entries.size),icon={}){Text(if(tab==AppTab.INVENTORY)"库存" else "记录")}}}}
                IconButton(onSettings){Icon(Icons.Default.Settings,"设置")}
            }
            else -> {
                IconButton(onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"返回")}
                Text(when{state.showSettings->"设置";state.showForm->if(state.form.editingId==0L)"添加食品" else "编辑食品";else->"食品详情"},style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            }
        }
    }}
}

@Composable private fun SaveBar(editing: Boolean, scanned: Boolean, saving: Boolean, onSave: () -> Unit, onSaveAndContinue: () -> Unit) { Surface(color=AppTheme.colors.glassStrong,shadowElevation = 10.dp) { BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().padding(AppSpacing.md)) { val stacked=!editing&&(maxWidth<320.dp||LocalDensity.current.fontScale>=1.3f);val continueLabel=if(scanned)"保存并继续扫描" else "保存并继续";if(stacked)Column(verticalArrangement=Arrangement.spacedBy(AppSpacing.sm)){OutlinedButton(onSaveAndContinue,Modifier.fillMaxWidth().heightIn(min=AppSizes.control),enabled=!saving,shape=RoundedCornerShape(AppRadii.medium)){Text(continueLabel)};Button(onSave,Modifier.fillMaxWidth().heightIn(min=AppSizes.control),enabled=!saving,shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Save,null);Text(if(saving)"  保存中…" else "  保存")}}else Row(horizontalArrangement=Arrangement.spacedBy(AppSpacing.sm)){if(!editing)OutlinedButton(onSaveAndContinue,Modifier.weight(1f).heightIn(min=AppSizes.control),enabled=!saving,shape=RoundedCornerShape(AppRadii.medium)){Text(continueLabel)};Button(onSave,Modifier.weight(1f).heightIn(min=AppSizes.control),enabled=!saving,shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Save,null);Text(if(saving)"  保存中…" else if(editing)"  保存修改" else "  保存")}}} } }

@Composable private fun AddMethodSheet(onDismiss:()->Unit,onScan:()->Unit,onManual:()->Unit) {
    ModalBottomSheet(onDismissRequest=onDismiss,shape=RoundedCornerShape(topStart=AppRadii.xLarge,topEnd=AppRadii.xLarge),containerColor=AppTheme.colors.glassStrong) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=AppSpacing.lg,vertical=AppSpacing.md),verticalArrangement=Arrangement.spacedBy(AppSpacing.sm)) {
            Text("添加食品",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Button(onScan,Modifier.fillMaxWidth().heightIn(min=AppSizes.controlLarge).testTag("scan-add"),shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.QrCodeScanner,null);Text(" 扫描条码")}
            OutlinedButton(onManual,Modifier.fillMaxWidth().heightIn(min=AppSizes.control).testTag("manual-add"),shape=RoundedCornerShape(AppRadii.medium)){Icon(Icons.Default.Edit,null);Text(" 手动添加")}
            Text("扫码只填写商品名称，到期日仍需手动选择。",style=MaterialTheme.typography.bodySmall,color=AppTheme.colors.textSecondary)
        }
    }
}
@Composable private fun SelectionBar(onConsume: () -> Unit, onDiscard: () -> Unit, onMove: () -> Unit) { Surface(color=AppTheme.colors.glassStrong,shadowElevation = 10.dp) { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(AppSpacing.sm), horizontalArrangement = Arrangement.SpaceEvenly) { TextButton(onConsume,Modifier.heightIn(min=AppSizes.touch)) { Icon(Icons.Default.Done, null); Text(" 吃完") }; TextButton(onDiscard, modifier = Modifier.heightIn(min=AppSizes.touch).testTag("batch-discard")) { Icon(Icons.Default.DeleteSweep, null); Text(" 丢弃") }; TextButton(onMove,Modifier.heightIn(min=AppSizes.touch)) { Icon(Icons.Default.Place, null); Text(" 移动") } } } }

@Composable private fun ConfirmDeleteDialog(item: FoodItem, dismiss: () -> Unit, confirm: () -> Unit) { AlertDialog(dismiss, title = { Text("永久删除 ${item.name}？") }, text = { Text("删除后无法恢复。") }, confirmButton = { TextButton(confirm) { Text("删除", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(dismiss) { Text("取消") } }) }
@Composable private fun ZeroQuantityDialog(item: FoodItem, dismiss: () -> Unit, consume: () -> Unit, discard: () -> Unit) { AlertDialog(dismiss, title = { Text("${item.name} 数量已归零") }, text = { Text("请选择这件食品的处理结果。") }, confirmButton = { TextButton(consume,Modifier.testTag("zero-consume")) { Text("已吃完") } }, dismissButton = { Row { TextButton(dismiss) { Text("取消") }; TextButton(discard,Modifier.testTag("zero-discard")) { Text("已丢弃", color = MaterialTheme.colorScheme.error) } } }) }
@Composable private fun BatchStatusDialog(count: Int, status: FoodStatus, dismiss: () -> Unit, confirm: () -> Unit) { val action=if(status==FoodStatus.CONSUMED)"标记为已吃完" else "标记为已丢弃"; AlertDialog(dismiss, title = { Text("$action？") }, text = { Text("将对已选择的 $count 件食品执行此操作。") }, confirmButton = { TextButton(confirm, modifier = Modifier.testTag("confirm-batch")) { Text("确认") } }, dismissButton = { TextButton(dismiss) { Text("取消") } }) }
@Composable private fun MoveLocationSheet(locations: List<String>, dismiss: () -> Unit, select: (String?) -> Unit) { ModalBottomSheet(dismiss) { Column(Modifier.fillMaxWidth().fillMaxHeight(.75f).navigationBarsPadding()) { Text("移动到", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,modifier=Modifier.padding(horizontal=20.dp,vertical=12.dp));LazyColumn(Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=20.dp,vertical=4.dp)){item{TextButton({select(null)},Modifier.fillMaxWidth()){Text("未指定位置")}};items(locations){location->TextButton({select(location)},Modifier.fillMaxWidth()){Text(location)}}} } } }
@Composable private fun BackupDialog(exportedAt: String, foodCount: Int, photoCount: Int, busy: Boolean, dismiss: () -> Unit, replace: () -> Unit, merge: () -> Unit) { AlertDialog({ if(!busy)dismiss() }, title={Text("导入备份")}, text={Column{Text("导出时间：$exportedAt\n食品：$foodCount 条\n照片：$photoCount 张\n\n请选择恢复方式。");if(busy)LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=16.dp))}}, confirmButton={TextButton(replace,enabled=!busy){Text("覆盖当前数据")}}, dismissButton={Row{TextButton(dismiss,enabled=!busy){Text("取消")};TextButton(merge,enabled=!busy){Text("合并")}}}) }
