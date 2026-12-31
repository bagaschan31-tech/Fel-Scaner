package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.QrErrorCorrection
import com.example.ui.components.ColorPresetRow
import com.example.ui.components.FormatSegmentedSelector
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.subtlePressScale
import com.example.ui.theme.AmberGlassWarning
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionConfig
import com.example.viewmodel.GeneratorUiState
import kotlin.math.abs

@Composable
fun GeneratorScreen(
    state: GeneratorUiState,
    previewBitmap: Bitmap?,
    onSelectFormat: (DetectedBarcodeFormat) -> Unit,
    onInputChange: (String) -> Unit,
    onSelectResolution: (Int) -> Unit,
    onSelectMargin: (Int) -> Unit,
    onSelectCodeColor: (Int) -> Unit,
    onSelectBackgroundColor: (Int) -> Unit,
    onSelectErrorCorrection: (QrErrorCorrection) -> Unit,
    onGenerateClick: () -> Unit,
    onDownloadPngClick: () -> Unit,
    onSharePngClick: () -> Unit,
    onCopyDataClick: () -> Unit,
    onResetClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val motion = LocalMotionConfig.current
    val haptic = LocalHapticFeedback.current
    val config = state.config
    var showAdvanced by remember { mutableStateOf(false) }
    val lowColorContrast = remember(config.codeColorArgb, config.backgroundColorArgb) {
        val fgLum = Color(config.codeColorArgb).luminance()
        val bgLum = Color(config.backgroundColorArgb).luminance()
        abs(fgLum - bgLum) < 0.25f
    }

    val selectedGroup = config.format.codeFormat
    val groupFormats = remember(selectedGroup) {
        BarcodeGeneratorService.generatableFormats.filter { it.codeFormat == selectedGroup }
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Generator Kode",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Buat QR Code & Barcode siap cetak dengan validasi checksum otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Input & Segmented Format Selection
            LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                FormatSegmentedSelector(
                    selectedFormat = selectedGroup,
                    onSelectFormat = { group ->
                        val defaultFormat = if (group == CodeFormat.QR_CODE) {
                            DetectedBarcodeFormat.QR_CODE
                        } else {
                            DetectedBarcodeFormat.CODE_128
                        }
                        if (config.format.codeFormat != group) {
                            onSelectFormat(defaultFormat)
                        }
                    },
                    testTagPrefix = "generator_group",
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.testTag("generator_format_list"),
                ) {
                    items(groupFormats) { format ->
                        FilterChip(
                            selected = config.format == format,
                            onClick = { onSelectFormat(format) },
                            label = { Text(format.displayName) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("generator_format_${format.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = state.inputData,
                    onValueChange = onInputChange,
                    label = { Text("Data ${config.format.displayName}") },
                    placeholder = {
                        Text(
                            when (config.format) {
                                DetectedBarcodeFormat.EAN_13 -> "13 digit (cth: 8992761123451)"
                                DetectedBarcodeFormat.EAN_8 -> "8 digit (cth: 01234565)"
                                DetectedBarcodeFormat.UPC_A -> "12 digit (cth: 012345678905)"
                                DetectedBarcodeFormat.UPC_E -> "8 digit diawali 0/1 (cth: 01234565)"
                                DetectedBarcodeFormat.ITF -> "Angka genap (cth: 0012345678)"
                                DetectedBarcodeFormat.CODE_39 -> "KAPITAL/ANGKA (cth: 007-FELSCAN)"
                                else -> "Masukkan teks, angka, atau URL"
                            }
                        )
                    },
                    supportingText = {
                        Text("${state.inputData.length} karakter • Nol di depan dipertahankan")
                    },
                    trailingIcon = {
                        if (state.inputData.isNotEmpty()) {
                            IconButton(
                                onClick = { onInputChange("") },
                                modifier = Modifier.testTag("generator_clear_input"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Hapus teks",
                                )
                            }
                        }
                    },
                    isError = state.validationError != null,
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = glass.inputFill,
                        unfocusedContainerColor = glass.inputFill,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generator_input_field"),
                )

                if (state.validationError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                            .padding(12.dp)
                            .testTag("generator_validation_error"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.validationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // Centered Preview & Primary Actions
            LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Pratinjau Kode",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    StatusBadge(
                        label = if (previewBitmap != null) "${config.resolutionPx}px PNG" else config.format.displayName,
                        highlight = previewBitmap != null,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.inputFill)
                        .border(1.dp, glass.dividerColor, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                        .testTag("generator_preview_area"),
                    contentAlignment = Alignment.Center,
                ) {
                    Crossfade(
                        targetState = previewBitmap,
                        animationSpec = tween(motion.duration(200)),
                        label = "generator_preview_fade",
                    ) { bmp ->
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Hasil ${config.format.displayName}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = "Tekan Generate untuk menampilkan ${config.format.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val genInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onGenerateClick()
                    },
                    enabled = state.inputData.isNotEmpty(),
                    interactionSource = genInteraction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .subtlePressScale(genInteraction)
                        .testTag("generator_generate_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Generate",
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDownloadPngClick()
                        },
                        enabled = previewBitmap != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("generator_download_png_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Download PNG",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }

                    OutlinedButton(
                        onClick = onSharePngClick,
                        enabled = previewBitmap != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("generator_share_png_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Bagikan",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = onCopyDataClick,
                        enabled = state.inputData.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("generator_copy_data_button"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Salin Data", modifier = Modifier.padding(start = 6.dp))
                    }

                    TextButton(
                        onClick = onResetClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("generator_reset_button"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Reset", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            // Expandable Advanced Settings
            LiquidGlassCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showAdvanced = !showAdvanced }
                        .padding(horizontal = 4.dp)
                        .testTag("generator_advanced_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                        Column {
                            Text("Pengaturan Lanjutan", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${config.resolutionPx}px • Margin ${config.marginModules}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showAdvanced) "Tutup pengaturan lanjutan" else "Buka pengaturan lanjutan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(
                    visible = showAdvanced,
                    enter = fadeIn(tween(motion.duration(180))) + expandVertically(tween(motion.duration(220))),
                    exit = fadeOut(tween(motion.duration(150))) + shrinkVertically(tween(motion.duration(180))),
                ) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Resolusi PNG", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BarcodeGeneratorService.resolutionOptions) { res ->
                                FilterChip(
                                    selected = config.resolutionPx == res,
                                    onClick = { onSelectResolution(res) },
                                    label = { Text("${res}px") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }

                        Text("Margin / Quiet Zone", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BarcodeGeneratorService.marginOptions) { margin ->
                                FilterChip(
                                    selected = config.marginModules == margin,
                                    onClick = { onSelectMargin(margin) },
                                    label = { Text("$margin modul") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }

                        if (config.format == DetectedBarcodeFormat.QR_CODE) {
                            Text("Koreksi Error QR", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(QrErrorCorrection.entries) { level ->
                                    FilterChip(
                                        selected = config.qrErrorCorrection == level,
                                        onClick = { onSelectErrorCorrection(level) },
                                        label = { Text(level.label) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        Text("Warna Kode", style = MaterialTheme.typography.labelMedium)
                        ColorPresetRow(
                            selectedColorArgb = config.codeColorArgb,
                            onSelectColor = onSelectCodeColor,
                            presets = BarcodeGeneratorService.codeColorPresets,
                        )

                        Text("Warna Background", style = MaterialTheme.typography.labelMedium)
                        ColorPresetRow(
                            selectedColorArgb = config.backgroundColorArgb,
                            onSelectColor = onSelectBackgroundColor,
                            presets = BarcodeGeneratorService.backgroundColorPresets,
                        )

                        if (lowColorContrast) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AmberGlassWarning.copy(alpha = 0.14f))
                                    .padding(10.dp)
                                    .testTag("generator_contrast_warning"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = AmberGlassWarning,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Kontras warna kode & latar rendah — gunakan kombinasi lebih kontras agar mudah dipindai.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
