package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.model.BatchDetectedItem
import com.example.model.BatchDuplicatePolicy
import com.example.model.BatchExportFormat
import com.example.model.BatchProcessingStatus
import com.example.model.BatchScanEntryMode
import com.example.model.CameraFrameMeta
import com.example.model.CameraPermissionStatus
import com.example.model.CodeFormat
import com.example.model.ContinuousScanItem
import com.example.model.ContinuousSessionStatus
import com.example.model.DetectedBarcodeFormat
import com.example.model.RawCameraBarcodeDetection
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import com.example.model.ScanResult
import com.example.model.ScannerError
import com.example.model.ScannerUiState
import com.example.model.SelectedBatchImage
import com.example.model.ToastTone
import com.example.service.export.LocalFileExportService
import com.example.service.scanner.CameraBarcodeScanner
import com.example.service.scanner.ImageBarcodeScanner
import com.example.service.scanner.ImageScanOutcome
import com.example.service.scanner.ScanFeedbackPlayer
import com.example.ui.components.FelScanLoadingIndicator
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.scanner.BatchImageScannerScreen
import com.example.ui.components.scanner.BatchResultsModalSheet
import com.example.ui.components.scanner.BatchScannerEntrySheet
import com.example.ui.components.scanner.ContinuousSessionSummarySheet
import com.example.ui.components.scanner.FullscreenCameraScanner
import com.example.ui.components.scanner.ScanResultBottomSheet
import com.example.ui.components.subtlePressScale
import com.example.util.Constants
import kotlinx.coroutines.launch

@Composable
fun ScanScreen(
    state: ScannerUiState,
    lastScan: ScanHistoryItem?,
    isActiveTab: Boolean,
    autoFlashlight: Boolean,
    vibrateOnScan: Boolean,
    soundOnScan: Boolean,
    contentPadding: PaddingValues,
    onSyncPermission: (Boolean) -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStartContinuousScan: () -> Unit,
    onSetScanMode: (ScanMode) -> Unit,
    onPauseContinuous: () -> Unit,
    onResumeContinuous: () -> Unit,
    onFinishContinuous: () -> Unit,
    onInspectContinuousItem: (ContinuousScanItem) -> Unit,
    onCloseInspectedContinuousItem: () -> Unit,
    onRemoveContinuousItem: (String) -> Unit,
    onToggleContinuousSelection: (String) -> Unit,
    onSelectAllContinuous: () -> Unit,
    onDeleteSelectedContinuous: () -> Unit,
    onSaveContinuousToHistory: () -> Unit,
    onExportContinuousTxt: () -> Unit,
    onExportContinuousCsv: () -> Unit,
    onShareContinuousCsv: () -> Unit,
    onDismissContinuousSummary: () -> Unit,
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
    onOpenBatchScanner: () -> Unit = {},
    onSelectBatchEntryMode: (BatchScanEntryMode) -> Unit = {},
    onCloseBatchScanner: () -> Unit = {},
    onSetBatchDuplicatePolicy: (BatchDuplicatePolicy) -> Unit = {},
    onPauseBatchCamera: () -> Unit = {},
    onResumeBatchCamera: () -> Unit = {},
    onFinishBatchCamera: () -> Unit = {},
    onBatchFrameDetected: (List<RawCameraBarcodeDetection>, CameraFrameMeta) -> Unit = { _, _ -> },
    onAddSelectedBatchImages: (List<SelectedBatchImage>) -> Unit = {},
    onRemoveSelectedBatchImage: (String) -> Unit = {},
    onClearSelectedBatchImages: () -> Unit = {},
    onStartBatchImageProcessing: () -> Unit = {},
    onCancelBatchImageProcessing: () -> Unit = {},
    onShowBatchResults: () -> Unit = {},
    onHideBatchResults: () -> Unit = {},
    onToggleBatchItemSelection: (String) -> Unit = {},
    onSelectAllBatchItems: () -> Unit = {},
    onDeselectAllBatchItems: () -> Unit = {},
    onToggleBatchItemExpanded: (String) -> Unit = {},
    onDeleteSelectedBatchItems: () -> Unit = {},
    onRemoveBatchDuplicates: () -> Unit = {},
    onInspectBatchItem: (BatchDetectedItem) -> Unit = {},
    onCloseInspectedBatchItem: () -> Unit = {},
    onSaveBatchToHistory: () -> Unit = {},
    onExportBatchToDownloads: (BatchExportFormat) -> Unit = {},
    onExportBatchToSafUri: (Uri, BatchExportFormat) -> Unit = { _, _ -> },
    onShareBatchExport: (BatchExportFormat) -> Unit = {},
    onBuildBatchExportFileName: (BatchExportFormat) -> String = { "FelScan_Batch.${it.extension}" },
    recentScans: List<ScanHistoryItem> = emptyList(),
    onOpenHistoryTab: () -> Unit = {},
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
    val feedbackPlayer = remember { ScanFeedbackPlayer() }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var autoTorchAppliedForSession by remember { mutableStateOf(false) }
    var lastVibratedResultId by remember { mutableStateOf<String?>(null) }
    var lastContinuousFeedbackId by remember { mutableStateOf<String?>(null) }
    var lastBatchFeedbackId by remember { mutableStateOf<String?>(null) }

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

    val batchSingleImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) {
            onShowToast("Pemilihan gambar dibatalkan", ToastTone.INFO)
            return@rememberLauncherForActivityResult
        }
        val name = resolveBatchImageName(context, uri, 1)
        onAddSelectedBatchImages(
            listOf(
                SelectedBatchImage(
                    id = "img_${System.currentTimeMillis()}_0",
                    uri = uri,
                    displayName = name,
                )
            )
        )
    }

    val batchMultiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(Constants.BATCH_MAX_MULTI_IMAGES),
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) {
            onShowToast("Pemilihan gambar dibatalkan", ToastTone.INFO)
            return@rememberLauncherForActivityResult
        }
        val selected = uris.mapIndexed { index, uri ->
            SelectedBatchImage(
                id = "img_${System.currentTimeMillis()}_$index",
                uri = uri,
                displayName = resolveBatchImageName(context, uri, index + 1),
            )
        }
        onAddSelectedBatchImages(selected)
    }

    val exportTxtSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BatchExportFormat.TXT.mimeType),
    ) { uri ->
        if (uri != null) {
            onExportBatchToSafUri(uri, BatchExportFormat.TXT)
        } else {
            onShowToast("Ekspor TXT dibatalkan", ToastTone.INFO)
        }
    }

    val exportCsvSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BatchExportFormat.CSV.mimeType),
    ) { uri ->
        if (uri != null) {
            onExportBatchToSafUri(uri, BatchExportFormat.CSV)
        } else {
            onShowToast("Ekspor CSV dibatalkan", ToastTone.INFO)
        }
    }

    val exportJsonSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BatchExportFormat.JSON.mimeType),
    ) { uri ->
        if (uri != null) {
            onExportBatchToSafUri(uri, BatchExportFormat.JSON)
        } else {
            onShowToast("Ekspor JSON dibatalkan", ToastTone.INFO)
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
        cameraScanner.setScanMode(state.scanMode)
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
                onFrameBatchDetected = onBatchFrameDetected,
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

    LaunchedEffect(state.currentResult?.id, vibrateOnScan, soundOnScan) {
        val current = state.currentResult
        if (current != null && current.id != lastVibratedResultId) {
            lastVibratedResultId = current.id
            feedbackPlayer.playFeedback(
                context = context.applicationContext,
                vibrate = vibrateOnScan,
                sound = soundOnScan,
            )
        }
    }

    val latestContinuousId = state.continuousSession.items.lastOrNull()?.id
    LaunchedEffect(latestContinuousId, vibrateOnScan, soundOnScan) {
        if (latestContinuousId != null && latestContinuousId != lastContinuousFeedbackId) {
            lastContinuousFeedbackId = latestContinuousId
            feedbackPlayer.playFeedback(
                context = context.applicationContext,
                vibrate = vibrateOnScan,
                sound = soundOnScan,
            )
        }
    }

    val latestBatchId = state.batchScanner.items.lastOrNull()?.id
    LaunchedEffect(latestBatchId, vibrateOnScan, soundOnScan) {
        if (latestBatchId != null && latestBatchId != lastBatchFeedbackId) {
            lastBatchFeedbackId = latestBatchId
            feedbackPlayer.playFeedback(
                context = context.applicationContext,
                vibrate = vibrateOnScan,
                sound = soundOnScan,
            )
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
            feedbackPlayer.release()
        }
    }

    val isContinuousViewActive = state.scanMode == ScanMode.CONTINUOUS &&
        (state.continuousSession.status == ContinuousSessionStatus.SCANNING ||
            state.continuousSession.status == ContinuousSessionStatus.PAUSED)
    val isBatchCameraViewActive = state.scanMode == ScanMode.BATCH &&
        state.batchScanner.entryMode == BatchScanEntryMode.CAMERA &&
        (state.batchScanner.status == BatchProcessingStatus.CAMERA_SCANNING ||
            state.batchScanner.status == BatchProcessingStatus.CAMERA_PAUSED) &&
        !state.batchScanner.isShowingResults
    val isBatchImageScreenOpen = state.batchScanner.isOpen &&
        state.batchScanner.entryMode == BatchScanEntryMode.IMAGE
    val showFullscreenScanner = (state.isScanningActive && state.currentResult == null) ||
        isContinuousViewActive ||
        isBatchCameraViewActive

    if (showFullscreenScanner) {
        BackHandler {
            cameraScanner.stopCamera()
            when {
                isContinuousViewActive -> onFinishContinuous()
                isBatchCameraViewActive -> onFinishBatchCamera()
                else -> onStopScan()
            }
        }

        FullscreenCameraScanner(
            isScanningActive = state.isScanningActive,
            isCameraBound = state.isCameraBound,
            isTorchEnabled = state.isTorchEnabled,
            isDecodingImage = state.isDecodingImage,
            permissionStatus = state.permissionStatus,
            scanMode = state.scanMode,
            continuousSession = state.continuousSession,
            batchSession = state.batchScanner,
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
                when {
                    isContinuousViewActive -> onFinishContinuous()
                    isBatchCameraViewActive -> onFinishBatchCamera()
                    else -> onStopScan()
                }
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
            onSelectScanMode = onSetScanMode,
            onPauseContinuous = onPauseContinuous,
            onResumeContinuous = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                onSyncPermission(granted)
                if (granted) {
                    onResumeContinuous()
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onFinishContinuous = {
                cameraScanner.stopCamera()
                onFinishContinuous()
            },
            onCopyContinuousItem = { item ->
                clipboardManager.setText(AnnotatedString(item.rawValue))
                onShowToast("Hasil #${item.sequenceNumber} disalin", ToastTone.SUCCESS)
            },
            onInspectContinuousItem = onInspectContinuousItem,
            onRemoveContinuousItem = onRemoveContinuousItem,
            onPauseBatchCamera = onPauseBatchCamera,
            onResumeBatchCamera = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                onSyncPermission(granted)
                if (granted) {
                    onResumeBatchCamera()
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onFinishBatchCamera = {
                cameraScanner.stopCamera()
                onFinishBatchCamera()
            },
            onToggleBatchDuplicatePolicy = {
                val nextPolicy = if (state.batchScanner.duplicatePolicy == BatchDuplicatePolicy.REMOVE_DUPLICATES) {
                    BatchDuplicatePolicy.KEEP_ALL
                } else {
                    BatchDuplicatePolicy.REMOVE_DUPLICATES
                }
                onSetBatchDuplicatePolicy(nextPolicy)
            },
            onInspectBatchItem = onInspectBatchItem,
            onOpenBatchResults = onShowBatchResults,
            modifier = modifier,
        )
    } else if (isBatchImageScreenOpen) {
        BatchImageScannerScreen(
            session = state.batchScanner,
            contentPadding = contentPadding,
            onBack = onCloseBatchScanner,
            onSwitchToCameraBatch = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                onSyncPermission(granted)
                if (granted) {
                    onSelectBatchEntryMode(BatchScanEntryMode.CAMERA)
                } else {
                    onSetScanMode(ScanMode.BATCH)
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onPickSingleImage = {
                batchSingleImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickMultipleImages = {
                batchMultiImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemoveSelectedImage = onRemoveSelectedBatchImage,
            onClearSelectedImages = onClearSelectedBatchImages,
            onSelectPolicy = onSetBatchDuplicatePolicy,
            onStartProcessing = onStartBatchImageProcessing,
            onCancelProcessing = onCancelBatchImageProcessing,
            onOpenResults = onShowBatchResults,
            modifier = modifier,
        )
    } else {
        // Polished Liquid Glass Dashboard
        val displayedRecent = remember(recentScans, lastScan) {
            if (recentScans.isNotEmpty()) recentScans.take(3) else listOfNotNull(lastScan)
        }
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Primary Hero & Quick Scan Card
                LiquidGlassCard(
                    elevated = true,
                    contentPadding = 18.dp,
                    modifier = Modifier.testTag("home_hero_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Scan Anything",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Pindai QR & Barcode, urai data terstruktur, atau buat kode siap cetak offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val startInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetScanMode(ScanMode.SINGLE)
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
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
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

                    Spacer(modifier = Modifier.height(10.dp))

                    val galleryInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetScanMode(ScanMode.SINGLE)
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !state.isDecodingImage,
                        interactionSource = galleryInteraction,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .subtlePressScale(galleryInteraction)
                            .testTag("scan_pick_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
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

                // 2. Mode Pemindaian Lanjutan (Continuous & Batch Scanner)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Mode Pemindaian Cepat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val continuousInteraction = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetScanMode(ScanMode.CONTINUOUS)
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA,
                                ) == PackageManager.PERMISSION_GRANTED
                                onSyncPermission(granted)
                                if (granted) {
                                    onStartContinuousScan()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            interactionSource = continuousInteraction,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .subtlePressScale(continuousInteraction)
                                .testTag("scan_continuous_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AllInclusive,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "Continuous Scan",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }

                        val batchScannerInteraction = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenBatchScanner()
                            },
                            interactionSource = batchScannerInteraction,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .subtlePressScale(batchScannerInteraction)
                                .testTag("scan_batch_scanner_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "Batch Scanner",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }

                // 3. Pintasan Generator (QR, Barcode, Batch Gen)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pintasan Generator",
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

                // 4. Recent Scans & Quick Access to History
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (displayedRecent.isNotEmpty()) "Scan Terakhir" else "Riwayat Scan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = onOpenHistoryTab,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_open_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Semua Riwayat",
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }

                    if (displayedRecent.isEmpty()) {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = 14.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenHistoryTab() }
                                .testTag("home_empty_history_card"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Belum ada riwayat tersimpan",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Hasil scan tunggal, Continuous, dan Batch akan muncul di sini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Buka riwayat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        displayedRecent.forEachIndexed { index, scanItem ->
                            val cardTag = if (index == 0) "home_last_scan_card" else "home_recent_scan_$index"
                            LiquidGlassCard(
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = 14.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenLastScanDetail(scanItem) }
                                    .testTag(cardTag),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = if (scanItem.format == CodeFormat.QR_CODE) {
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
                                            StatusBadge(
                                                label = scanItem.detailedFormat?.displayName ?: scanItem.categoryLabel,
                                                highlight = true,
                                            )
                                            Text(
                                                text = scanItem.formattedTime,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = scanItem.content,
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
    }

    // Continuous Session Summary Sheet when FINISHED
    if (state.continuousSession.status == ContinuousSessionStatus.FINISHED) {
        ContinuousSessionSummarySheet(
            session = state.continuousSession,
            onToggleSelection = onToggleContinuousSelection,
            onSelectAll = onSelectAllContinuous,
            onDeleteSelected = onDeleteSelectedContinuous,
            onCopySingle = { item ->
                clipboardManager.setText(AnnotatedString(item.rawValue))
                onShowToast("Hasil #${item.sequenceNumber} disalin", ToastTone.SUCCESS)
            },
            onCopyAll = {
                val target = if (state.continuousSession.selectedIds.isNotEmpty()) {
                    state.continuousSession.items.filter { it.id in state.continuousSession.selectedIds }
                } else {
                    state.continuousSession.items
                }
                if (target.isEmpty()) {
                    onShowToast("Belum ada hasil untuk disalin", ToastTone.WARNING)
                } else {
                    clipboardManager.setText(AnnotatedString(target.joinToString("\n") { it.rawValue }))
                    onShowToast("${target.size} hasil disalin", ToastTone.SUCCESS)
                }
            },
            onInspectItem = onInspectContinuousItem,
            onSaveToHistory = onSaveContinuousToHistory,
            onExportTxt = onExportContinuousTxt,
            onExportCsv = onExportContinuousCsv,
            onShareCsv = onShareContinuousCsv,
            onStartNewSession = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
                onSyncPermission(granted)
                if (granted) {
                    onStartContinuousScan()
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onDismiss = onDismissContinuousSummary,
        )
    }

    // Inspect a Continuous item via existing SmartParser sheet
    val inspectedContinuous = state.continuousSession.inspectedItem
    if (inspectedContinuous != null) {
        ScanResultBottomSheet(
            result = inspectedContinuous.toScanResult(),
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
            onScanNext = onCloseInspectedContinuousItem,
            onDismiss = onCloseInspectedContinuousItem,
        )
    }

    // Batch Scanner Entry Chooser Sheet (Kamera Batch vs Gambar Batch)
    if (state.batchScanner.isOpen &&
        state.batchScanner.entryMode == null &&
        !state.batchScanner.isShowingResults
    ) {
        BatchScannerEntrySheet(
            duplicatePolicy = state.batchScanner.duplicatePolicy,
            onSelectPolicy = onSetBatchDuplicatePolicy,
            onSelectEntryMode = { entry ->
                if (entry == BatchScanEntryMode.CAMERA) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    onSyncPermission(granted)
                    if (granted) {
                        onSelectBatchEntryMode(BatchScanEntryMode.CAMERA)
                    } else {
                        onSelectBatchEntryMode(BatchScanEntryMode.CAMERA)
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                } else {
                    onSelectBatchEntryMode(BatchScanEntryMode.IMAGE)
                }
            },
            onDismiss = onCloseBatchScanner,
        )
    }

    // Batch Scanner Results & Export Sheet
    if (state.batchScanner.isShowingResults) {
        BatchResultsModalSheet(
            session = state.batchScanner,
            onToggleSelection = onToggleBatchItemSelection,
            onSelectAll = onSelectAllBatchItems,
            onDeselectAll = onDeselectAllBatchItems,
            onToggleExpand = onToggleBatchItemExpanded,
            onDeleteSelected = onDeleteSelectedBatchItems,
            onRemoveDuplicates = onRemoveBatchDuplicates,
            onCopySingle = { item ->
                clipboardManager.setText(AnnotatedString(item.rawValue))
                onShowToast("Hasil #${item.sequenceNumber} disalin", ToastTone.SUCCESS)
            },
            onCopySelectedOrAll = {
                val target = if (state.batchScanner.selectedIds.isNotEmpty()) {
                    state.batchScanner.items.filter { it.id in state.batchScanner.selectedIds }
                } else {
                    state.batchScanner.items
                }
                if (target.isEmpty()) {
                    onShowToast("Belum ada hasil untuk disalin", ToastTone.WARNING)
                } else {
                    clipboardManager.setText(AnnotatedString(target.joinToString("\n") { it.rawValue }))
                    onShowToast("${target.size} hasil batch disalin", ToastTone.SUCCESS)
                }
            },
            onInspectItem = onInspectBatchItem,
            onSaveToHistory = onSaveBatchToHistory,
            onExportFormat = { format, useSaf ->
                if (useSaf) {
                    val suggested = onBuildBatchExportFileName(format)
                    when (format) {
                        BatchExportFormat.TXT -> exportTxtSafLauncher.launch(suggested)
                        BatchExportFormat.CSV -> exportCsvSafLauncher.launch(suggested)
                        BatchExportFormat.JSON -> exportJsonSafLauncher.launch(suggested)
                    }
                } else {
                    onExportBatchToDownloads(format)
                }
            },
            onShareFormat = onShareBatchExport,
            onStartNewScan = {
                onHideBatchResults()
                if (state.batchScanner.entryMode == BatchScanEntryMode.CAMERA) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    onSyncPermission(granted)
                    if (granted) {
                        onSelectBatchEntryMode(BatchScanEntryMode.CAMERA)
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                } else {
                    onSelectBatchEntryMode(BatchScanEntryMode.IMAGE)
                }
            },
            onDismiss = {
                if (state.batchScanner.entryMode == BatchScanEntryMode.CAMERA) {
                    onCloseBatchScanner()
                } else {
                    onHideBatchResults()
                }
            },
        )
    }

    // Inspect a Batch item via existing SmartParser sheet
    val inspectedBatch = state.batchScanner.inspectedItem
    if (inspectedBatch != null) {
        ScanResultBottomSheet(
            result = inspectedBatch.toScanResult(),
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
            onScanNext = onCloseInspectedBatchItem,
            onDismiss = onCloseInspectedBatchItem,
        )
    }

    // Liquid Glass Result Bottom Sheet (Single Camera or Gallery scan)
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

private fun resolveBatchImageName(
    context: Context,
    uri: Uri,
    fallbackIndex: Int,
): String {
    val queried = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()
    return queried?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "gambar_$fallbackIndex.jpg"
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
