package com.royorange.foodpiration.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.royorange.foodpiration.data.BarcodeDeliveryGate
import com.royorange.foodpiration.ui.theme.AppRadii
import com.royorange.foodpiration.ui.theme.AppSizes
import com.royorange.foodpiration.ui.theme.AppSpacing
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun BarcodeScannerScreen(
    onBarcode: (String) -> Unit,
    onBack: () -> Unit,
    onManual: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context.findActivity()
    val hasCameraHardware = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var requested by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        requested = true
        permissionGranted = it
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        if (hasCameraHardware && !permissionGranted && !requested) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(
        Modifier
            .fillMaxSize()
            .edgeSwipeBack(onBack = onBack)
            .testTag("barcode-scanner-page"),
    ) {
        when {
            !hasCameraHardware -> ScannerUnavailable(
                title = "此设备没有可用相机",
                detail = "你仍然可以使用现有表单手动添加食品。",
                onBack = onBack,
                onManual = onManual,
            )
            permissionGranted -> CameraScanner(onBarcode, onBack, onManual)
            else -> {
                val permanentlyDenied = requested && activity?.let {
                    !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA)
                } == true
                ScannerPermission(
                    permanentlyDenied = permanentlyDenied,
                    onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                        )
                    },
                    onBack = onBack,
                    onManual = onManual,
                )
            }
        }
    }
}

@Composable
@SuppressLint("UnsafeOptInUsageError")
private fun CameraScanner(onBarcode: (String) -> Unit, onBack: () -> Unit, onManual: () -> Unit) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val processing = remember { AtomicBoolean(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    val deliveryGate = remember { BarcodeDeliveryGate() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
            ).build(),
        )
    }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    Box(Modifier.fillMaxSize().background(Color.Black).testTag("barcode-scanner")) {
        AndroidView(
            factory = { viewContext ->
                PreviewView(viewContext).also { previewView ->
                    previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                    val future = ProcessCameraProvider.getInstance(viewContext)
                    future.addListener({
                        val cameraProvider = future.get()
                        provider = cameraProvider
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(executor) { proxy ->
                            val mediaImage = proxy.image
                            if (mediaImage == null || !processing.compareAndSet(false, true)) {
                                proxy.close()
                                return@setAnalyzer
                            }
                            scanner.process(InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees))
                                .addOnSuccessListener { barcodes ->
                                    val value = barcodes.firstNotNullOfOrNull { it.rawValue }
                                    if (value != null && deliveryGate.tryDeliver()) {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onBarcode(value)
                                    }
                                }
                                .addOnCompleteListener {
                                    processing.set(false)
                                    proxy.close()
                                }
                        }
                        runCatching {
                            cameraProvider.unbindAll()
                            camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis,
                            )
                        }
                    }, ContextCompat.getMainExecutor(viewContext))
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text(
                "扫描商品条码",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(horizontal = AppSpacing.md),
            )
            FilledTonalIconButton(
                onClick = {
                    torchEnabled = !torchEnabled
                    camera?.cameraControl?.enableTorch(torchEnabled)
                },
                enabled = camera?.cameraInfo?.hasFlashUnit() == true,
            ) {
                Icon(if (torchEnabled) Icons.Default.FlashOff else Icons.Default.FlashOn, if (torchEnabled) "关闭手电筒" else "打开手电筒")
            }
        }

        Box(
            Modifier.align(Alignment.Center).fillMaxWidth(.78f).aspectRatio(1.55f)
                .border(BorderStroke(3.dp, Color.White), RoundedCornerShape(AppRadii.large)),
        )

        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            color = Color.Black.copy(alpha = .72f),
        ) {
            Column(
                Modifier.navigationBarsPadding().padding(AppSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                Text("将包装上的 EAN 或 UPC 条码放入框内", color = Color.White)
                OutlinedButton(
                    onClick = onManual,
                    modifier = Modifier.fillMaxWidth().heightIn(min = AppSizes.control),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Keyboard, null)
                    Text(" 改为手动添加")
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            provider?.unbindAll()
            scanner.close()
            executor.shutdown()
        }
    }
}

@Composable
private fun ScannerPermission(
    permanentlyDenied: Boolean,
    onRequest: () -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit,
    onManual: () -> Unit,
) = ScannerUnavailable(
    title = "需要相机权限",
    detail = if (permanentlyDenied) "相机权限已被拒绝，请在系统设置中允许，或改为手动添加。" else "Foodpiration 只在扫码页面使用相机识别条码。",
    primaryLabel = if (permanentlyDenied) "前往系统设置" else "允许使用相机",
    onPrimary = if (permanentlyDenied) onSettings else onRequest,
    onBack = onBack,
    onManual = onManual,
)

@Composable
private fun ScannerUnavailable(
    title: String,
    detail: String,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    onBack: () -> Unit,
    onManual: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(AppSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(detail, modifier = Modifier.padding(top = AppSpacing.sm, bottom = AppSpacing.xl))
        if (primaryLabel != null && onPrimary != null) {
            Button(onPrimary, Modifier.fillMaxWidth().heightIn(min = AppSizes.control)) { Text(primaryLabel) }
            Spacer(Modifier.height(AppSpacing.sm))
        }
        OutlinedButton(onManual, Modifier.fillMaxWidth().heightIn(min = AppSizes.control)) { Text("改为手动添加") }
        TextButton(onBack, Modifier.fillMaxWidth().heightIn(min = AppSizes.touch)) { Text("返回") }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
