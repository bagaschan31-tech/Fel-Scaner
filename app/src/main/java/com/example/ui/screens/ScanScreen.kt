package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.CameraPermissionStatus
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.ScanHistoryItem
import com.example.model.ScanResult
import com.example.model.ScannerError
import com.example.model.ScannerUiState
import com.example.model.ToastTone
import com.example.service.export.LocalFileExportService
import com.example.service.scanner.CameraBarcodeScanner
import com.example.service.scanner.ImageBarcodeScanner
import com.example.service.scanner.ImageScanOutcome
import com.example.ui.components.FelScanLoadingIndicator
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.scanner.FullscreenCameraScanner
import com.example.ui.components.scanner.ScanResultBottomSheet
import com.example.ui.components.subtlePressScale
import kotlinx.coroutines.launch

@Composable
fun ScanScreen(
    state: ScannerUiState,
    lastScan: ScanHistoryItem?,
    isActiveTab: Boolean,
    autoFlashlight: Boolean,
    vibrateOnScan: Boolean,
    contentPadding: PaddingValues,
    onSyncPermission: (Boolean) -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onCameraStoppedByLifecycle: () -> Unit,
    onCameraBound: (Boolean) -> Unit,
    onCameraError: (ScannerError) -> Unit,
    onTorchToggled: (Result<Boolean>) -> Unit,
    onCodeDetected: (ScanResult) -> Unit,
    onGalleryScanStarted: () -> Unit,
    onGalleryScanOutcome: (ImageScanOutcome) -> Unit,
    onGalleryScanCancelled: () -> Unit,
    onClearError: () -> Unit,
    onScanNext: () -> Unit,
    onBackToScanner: () -> Unit,
    onOpenLastScanDetail: (ScanHistoryItem) -> Unit,
    onShortcutGenerator: (DetectedBarcodeFormat) -> Unit,
    onShortcutBatch: () -> Unit,
    onShowToast: (String, ToastTone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val cameraScanner = remember(context) { CameraBarcodeScanner(context.applicationContext) }
    val imageScanner = remember { ImageBarcodeScanner() }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var autoTorchAppliedForSession by remember { mutableStateOf(false) }
    var lastVibratedResultId by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionResult(granted)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) {
            onGalleryScanCancelled()
            return@rememberLauncherForActivityResult
        }
        onGalleryScanStarted()
        coroutineScope.launch {
            val outcome = imageScanner.scanFromUri(context.applicationContext, uri)
            onGalleryScanOutcome(outcome)
        }
    }

    LaunchedEffect(isActiveTab) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        onSyncPermission(granted)
    }

    SideEffect {
        cameraScanner.setReadingPaused(state.isReadingPaused)
    }

    LaunchedEffect(
        isActiveTab,
        state.isScanningActive,
        state.permissionStatus,
        previewViewRef,
    ) {
        val preview = previewViewRef
        if (isActiveTab &&
            state.isScanningActive &&
            state.permissionStatus == CameraPermissionStatus.GRANTED &&
            preview != null
        ) {
            cameraScanner.startCamera(
                lifecycleOwner = lifecycleOwner,
                previewView = preview,
                onCodeDetected = onCodeDetected,
                onCameraReady = onCameraBound,
                onError = onCameraError,
            )
        } else {
            cameraScanner.stopCamera()
        }
    }

    LaunchedEffect(
        isActiveTab,
        state.isScanningActive,
        state.isCameraBound,
        state.hasFlashUnit,
        autoFlashlight,
    ) {
        if (!isActiveTab || !state.isScanningActive) {
            autoTorchAppliedForSession = false
        } else if (autoFlashlight &&
            state.isCameraBound &&
            state.hasFlashUnit &&
            !autoTorchAppliedForSession &&
            !state.isTorchEnabled
        ) {
            autoTorchAppliedForSession = true
            onTorchToggled(cameraScanner.setTorchEnabled(true))
        }
    }

    LaunchedEffect(state.currentResult?.id, vibrateOnScan) {
        val current = state.currentResult
        if (current != null && vibrateOnScan && current.id != lastVibratedResultId) {
            lastVibratedResultId = current.id
            triggerScanVibration(context.applicationContext)
        }
    }

    DisposableEffect(lifecycleOwner, isActiveTab) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    onSyncPermission(granted)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    cameraScanner.stopCamera()
                    onCameraStoppedByLifecycle()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isActiveTab) {
                cameraScanner.stopCamera()
                onCameraStoppedByLifecycle()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraScanner.release()
        }
    }

    if (state.isScanningActive && state.currentResult == null) {
        BackHandler {
            cameraScanner.stopCamera()
            onStopScan()
        }

        FullscreenCameraScanner(
            isScanningActive = state.isScanningActive,
            isCameraBound = state.isCameraBound,
            isTorchEnabled = state.isTorchEnabled,
            isDecodingImage = state.isDecodingImage,
            permissionStatus = state.permissionStatus,
            onPreviewViewCreated = { previewViewRef = it },
            onTapToFocus = {
                previewViewRef?.let { cameraScanner.focusAtCenter(it) }
            },
            onToggleTorch = {
                if (!state.isCameraBound) {
                    onShowToast("Menunggu kamera siap...", ToastTone.INFO)
                } else {
                    onTorchToggled(cameraScanner.setTorchEnabled(!state.isTorchEnabled))
                }
            },
            onPickGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onCloseScanner = {
                cameraScanner.stopCamera()
                onStopScan()
            },
            onRequestPermission = {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onOpenAppSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            },
            modifier = modifier,
        )
    } else {
        // Minimalist Home Screen
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Clean Hero Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Scan Anything",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Pindai QR & Barcode, urai data terstruktur secara otomatis, atau buat kode instan offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Primary Scan CTA + Gallery CTA
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val startInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            onSyncPermission(granted)
                            if (granted) {
                                onStartScan()
                            } else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        interactionSource = startInteraction,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .subtlePressScale(startInteraction)
                            .testTag("scan_toggle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Mulai Scan",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }

                    val galleryInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !state.isDecodingImage,
                        interactionSource = galleryInteraction,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .subtlePressScale(galleryInteraction)
                            .testTag("scan_pick_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = "Scan dari Galeri",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }

                if (state.isDecodingImage) {
                    FelScanLoadingIndicator(
                        label = "Membaca kode dari gambar...",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (state.error != null) {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = 12.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = state.error.userMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = onClearError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup pesan",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // 3 Compact Quick Shortcuts
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pintasan Cepat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HomeShortcutTile(
                            icon = Icons.Rounded.QrCode2,
                            label = "QR Generator",
                            onClick = { onShortcutGenerator(DetectedBarcodeFormat.QR_CODE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shortcut_qr"),
                        )
                        HomeShortcutTile(
                            icon = Icons.Rounded.ViewWeek,
                            label = "Barcode Gen",
                            onClick = { onShortcutGenerator(DetectedBarcodeFormat.CODE_128) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shortcut_barcode"),
                        )
                        HomeShortcutTile(
                            icon = Icons.Rounded.DynamicFeed,
                            label = "Batch Gen",
                            onClick = onShortcutBatch,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shortcut_batch"),
                        )
                    }
                }

                // Latest Scan Summary (if available)
                if (lastScan != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Scan Terakhir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiquidGlassCard(
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = 14.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenLastScanDetail(lastScan) }
                                .testTag("home_last_scan_card"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (lastScan.format == CodeFormat.QR_CODE) {
                                        Icons.Rounded.QrCode2
                                    } else {
                                        Icons.Rounded.ViewWeek
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        StatusBadge(label = lastScan.categoryLabel, highlight = true)
                                        Text(
                                            text = lastScan.formattedTime,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = lastScan.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Lihat detail",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Liquid Glass Result Bottom Sheet (triggers from Camera or Gallery scan)
    val captured = state.currentResult
    if (captured != null) {
        ScanResultBottomSheet(
            result = captured,
            onCopyText = { text, label ->
                clipboardManager.setText(AnnotatedString(text))
                onShowToast("$label disalin", ToastTone.SUCCESS)
            },
            onShareText = { text, title ->
                runCatching {
                    LocalFileExportService.sharePlainText(context, text, title)
                }.onFailure {
                    onShowToast("Gagal membuka menu berbagi", ToastTone.WARNING)
                }
            },
            onScanNext = {
                onScanNext()
                if (state.permissionStatus != CameraPermissionStatus.GRANTED) {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onDismiss = {
                cameraScanner.stopCamera()
                onStopScan()
                onBackToScanner()
            },
        )
    }
}

@Composable
private fun HomeShortcutTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        contentPadding = 12.dp,
        modifier = modifier
            .heightIn(min = 78.dp)
            .subtlePressScale(interaction)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun triggerScanVibration(context: Context) {
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(60L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(60L)
            }
        }
    }
}
