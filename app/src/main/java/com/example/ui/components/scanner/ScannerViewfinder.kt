package com.example.ui.components.scanner

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.BatchDetectedItem
import com.example.model.BatchProcessingStatus
import com.example.model.BatchScannerSessionState
import com.example.model.CameraPermissionStatus
import com.example.model.ContinuousScanItem
import com.example.model.ContinuousSessionState
import com.example.model.ContinuousSessionStatus
import com.example.model.ScanMode
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AmberGlassWarning
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LocalMotionConfig

@Composable
fun FullscreenCameraScanner(
    isScanningActive: Boolean,
    isCameraBound: Boolean,
    isTorchEnabled: Boolean,
    isDecodingImage: Boolean,
    permissionStatus: CameraPermissionStatus,
    scanMode: ScanMode = ScanMode.SINGLE,
    continuousSession: ContinuousSessionState = ContinuousSessionState(),
    batchSession: BatchScannerSessionState = BatchScannerSessionState(),
    onPreviewViewCreated: (PreviewView) -> Unit,
    onTapToFocus: () -> Unit,
    onToggleTorch: () -> Unit,
    onPickGallery: () -> Unit,
    onCloseScanner: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSelectScanMode: (ScanMode) -> Unit = {},
    onPauseContinuous: () -> Unit = {},
    onResumeContinuous: () -> Unit = {},
    onFinishContinuous: () -> Unit = {},
    onCopyContinuousItem: (ContinuousScanItem) -> Unit = {},
    onInspectContinuousItem: (ContinuousScanItem) -> Unit = {},
    onRemoveContinuousItem: (String) -> Unit = {},
    onPauseBatchCamera: () -> Unit = {},
    onResumeBatchCamera: () -> Unit = {},
    onFinishBatchCamera: () -> Unit = {},
    onToggleBatchDuplicatePolicy: () -> Unit = {},
    onInspectBatchItem: (BatchDetectedItem) -> Unit = {},
    onOpenBatchResults: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionConfig.current
    val isContinuous = scanMode == ScanMode.CONTINUOUS
    val isBatch = scanMode == ScanMode.BATCH
    val isContinuousPaused = isContinuous && continuousSession.status == ContinuousSessionStatus.PAUSED
    val isBatchPaused = isBatch && batchSession.status == BatchProcessingStatus.CAMERA_PAUSED
    val beamProgress: Float
    val pulseAlpha: Float
    if (motion.isMotionReduced) {
        beamProgress = 0.5f
        pulseAlpha = 1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "scanner_beam")
        val animatedBeam by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "beam_y",
        )
        val animatedPulse by infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "active_dot_pulse",
        )
        beamProgress = animatedBeam
        pulseAlpha = animatedPulse
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepNavy)
            .testTag("scanner_viewfinder_box"),
    ) {
        // Camera fills the primary area unobstructed
        if (isScanningActive && permissionStatus == CameraPermissionStatus.GRANTED) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        onPreviewViewCreated(this)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onTapToFocus() },
            )
        }

        // Live multi-code bounding-box overlay in Batch mode
        if (isBatch && isScanningActive && permissionStatus == CameraPermissionStatus.GRANTED && !isBatchPaused) {
            BatchCameraDetectionOverlay(
                boxes = batchSession.liveOverlayBoxes,
                frameMeta = batchSession.liveFrameMeta,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Elegant centered reticle + thin emerald laser scan line (or wide multi-code frame in Batch mode)
        if (permissionStatus == CameraPermissionStatus.GRANTED && isScanningActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameWidth = when {
                    isBatch -> (size.width * 0.84f).coerceAtMost(420.dp.toPx())
                    isContinuous -> (minOf(size.width, size.height) * 0.56f).coerceAtMost(256.dp.toPx())
                    else -> (minOf(size.width, size.height) * 0.68f).coerceAtMost(320.dp.toPx())
                }
                val frameHeight = when {
                    isBatch -> (size.height * 0.44f).coerceAtLeast(220.dp.toPx())
                    else -> frameWidth
                }
                val left = (size.width - frameWidth) / 2f
                val top = when {
                    isBatch -> ((size.height - frameHeight) * 0.30f).coerceAtLeast(116.dp.toPx())
                    isContinuous -> ((size.height - frameHeight) * 0.28f).coerceAtLeast(112.dp.toPx())
                    else -> (size.height - frameHeight) / 2f
                }
                val right = left + frameWidth
                val bottom = top + frameHeight
                val cornerLen = 30.dp.toPx()
                val stroke = 3.2.dp.toPx()

                if (!isBatch) {
                    // Subtle vignette around single/continuous scan zone
                    val scrimColor = Color.Black.copy(alpha = 0.32f)
                    drawRect(scrimColor, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, top))
                    drawRect(scrimColor, Offset(0f, bottom), androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
                    drawRect(scrimColor, Offset(0f, top), androidx.compose.ui.geometry.Size(left, frameHeight))
                    drawRect(scrimColor, Offset(right, top), androidx.compose.ui.geometry.Size(size.width - right, frameHeight))
                }

                val bracketColor = if (isContinuousPaused || isBatchPaused) {
                    AmberGlassWarning.copy(alpha = 0.92f)
                } else {
                    Color.White.copy(alpha = 0.94f)
                }
                drawLine(bracketColor, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)

                drawLine(bracketColor, Offset(right, top), Offset(right - cornerLen, top), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(right, top), Offset(right, top + cornerLen), stroke, StrokeCap.Round)

                drawLine(bracketColor, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke, StrokeCap.Round)

                drawLine(bracketColor, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke, StrokeCap.Round)

                if (!isBatch && isScanningActive && isCameraBound && !isContinuousPaused) {
                    val scanY = top + 16.dp.toPx() + (frameHeight - 32.dp.toPx()) * beamProgress
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                EmeraldAccent.copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.95f),
                                EmeraldAccent.copy(alpha = 0.85f),
                                Color.Transparent,
                            )
                        ),
                        start = Offset(left + 12.dp.toPx(), scanY),
                        end = Offset(right - 12.dp.toPx(), scanY),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        // Top minimalist glass bar + compact mode selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                ) {
                    IconButton(
                        onClick = onCloseScanner,
                        modifier = Modifier.testTag("scanner_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup scanner",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                Surface(
                    modifier = Modifier.testTag("camera_status_pill"),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isContinuousPaused || isBatchPaused -> AmberGlassWarning
                                        isCameraBound -> EmeraldAccent.copy(alpha = pulseAlpha)
                                        else -> Color.White.copy(alpha = 0.65f)
                                    }
                                ),
                        )
                        val statusText = when {
                            isBatch && isBatchPaused ->
                                "Batch Dijeda • ${batchSession.totalCount} kode"
                            isBatch && isCameraBound ->
                                "Batch • ${batchSession.totalCount} kode"
                            isContinuous && isContinuousPaused ->
                                "Dijeda • ${continuousSession.totalCount} kode"
                            isContinuous && isCameraBound ->
                                "Continuous • ${continuousSession.totalCount} kode"
                            isCameraBound -> "Auto Fokus"
                            else -> "Menyiapkan Kamera..."
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (isTorchEnabled) {
                        EmeraldAccent.copy(alpha = 0.85f)
                    } else {
                        Color.Black.copy(alpha = 0.42f)
                    },
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                ) {
                    IconButton(
                        onClick = onToggleTorch,
                        modifier = Modifier.testTag("scan_torch_button"),
                    ) {
                        Icon(
                            imageVector = if (isTorchEnabled) {
                                Icons.Rounded.FlashlightOff
                            } else {
                                Icons.Rounded.FlashlightOn
                            },
                            contentDescription = if (isTorchEnabled) "Matikan Flashlight" else "Nyalakan Flashlight",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            // Compact Mode Pill Switcher
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScanMode.entries.forEach { mode ->
                        val selected = mode == scanMode
                        Surface(
                            onClick = { onSelectScanMode(mode) },
                            shape = CircleShape,
                            color = if (selected) EmeraldAccent else Color.Transparent,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("scanner_mode_${mode.name.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Permission Denied centered prompt if needed
        if (permissionStatus != CameraPermissionStatus.GRANTED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassCard(elevated = true, contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NoPhotography,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "Izin Kamera Diperlukan",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Izinkan akses kamera untuk memindai langsung, atau pilih gambar dari galeri.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onRequestPermission,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("scanner_retry_permission_button"),
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Izinkan", modifier = Modifier.padding(start = 6.dp))
                            }
                            OutlinedButton(
                                onClick = onOpenAppSettings,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("scanner_open_settings_button"),
                            ) {
                                Text("Pengaturan")
                            }
                        }
                    }
                }
            }
        } else if (isContinuousPaused && !isScanningActive) {
            // Foreground restoration card when Continuous session was paused by lifecycle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 140.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassCard(elevated = true, contentPadding = 18.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PauseCircleOutline,
                            contentDescription = null,
                            tint = AmberGlassWarning,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = "Sesi Continuous Dijeda",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "${continuousSession.totalCount} kode sudah tercatat pada sesi ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onResumeContinuous,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("continuous_overlay_resume_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Lanjutkan Kamera", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        } else if (isBatchPaused && !isScanningActive) {
            // Foreground restoration card when Batch Camera session was paused by lifecycle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 150.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassCard(elevated = true, contentPadding = 18.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PauseCircleOutline,
                            contentDescription = null,
                            tint = AmberGlassWarning,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = "Sesi Batch Kamera Dijeda",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "${batchSession.totalCount} kode sudah terkumpul pada batch ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onResumeBatchCamera,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("batch_overlay_resume_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Lanjutkan Kamera", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }

        // Bottom Area: Live panel in Continuous / Batch Mode, or Gallery button in Single Mode
        if (isBatch) {
            BatchCameraLivePanel(
                session = batchSession,
                onPause = onPauseBatchCamera,
                onResume = onResumeBatchCamera,
                onFinish = onFinishBatchCamera,
                onToggleDuplicatePolicy = onToggleBatchDuplicatePolicy,
                onInspectItem = onInspectBatchItem,
                onOpenResults = onOpenBatchResults,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (isContinuous) {
            ContinuousResultsLivePanel(
                session = continuousSession,
                onPause = onPauseContinuous,
                onResume = onResumeContinuous,
                onFinish = onFinishContinuous,
                onCopyItem = onCopyContinuousItem,
                onInspectItem = onInspectContinuousItem,
                onRemoveItem = onRemoveContinuousItem,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Arahkan QR atau Barcode ke bingkai • Ketuk layar untuk fokus",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                    textAlign = TextAlign.Center,
                )

                Surface(
                    onClick = onPickGallery,
                    enabled = !isDecodingImage,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.50f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("scan_pick_image_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isDecodingImage) "Membaca Gambar..." else "Scan dari Galeri",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
