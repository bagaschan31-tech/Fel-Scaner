package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.BatchDuplicatePolicy
import com.example.model.CodeFormat
import com.example.model.DuplicateCooldownPreset
import com.example.model.HistoryExportFormat
import com.example.model.HistoryRetentionDaysOption
import com.example.model.HistoryRetentionLimitOption
import com.example.model.HistoryStorageStats
import com.example.model.LiquidGlassThemePreset
import com.example.model.ScanHistoryItem
import com.example.service.generator.BarcodeGeneratorService
import com.example.ui.theme.AmberGlassWarning
import com.example.ui.theme.LocalGlassTokens
import com.example.util.Constants

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryItemCard(
    item: ScanHistoryItem,
    isPreviewDesign: Boolean = false,
    folderName: String? = null,
    folderColorArgb: Int? = null,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onDetailClick: (() -> Unit)? = null,
    onCopyClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleSelection: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val cardInteraction = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape((glass.cornerRadiusDp - 2.dp).coerceAtLeast(14.dp))

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = cardShape,
                    )
                } else {
                    Modifier
                }
            )
            .then(
                if ((onDetailClick != null || onToggleSelection != null) && !isPreviewDesign) {
                    Modifier
                        .subtlePressScale(cardInteraction, pressedScale = 0.985f)
                        .clip(cardShape)
                        .combinedClickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {
                                if (selectionMode && onToggleSelection != null) {
                                    onToggleSelection()
                                } else {
                                    onDetailClick?.invoke()
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPress?.invoke()
                            },
                        )
                } else {
                    Modifier
                }
            ),
        shape = cardShape,
        contentPadding = 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectionMode && onToggleSelection != null) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelection() },
                    modifier = Modifier.testTag("history_select_${item.id}"),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (item.format == CodeFormat.QR_CODE) {
                            Icons.Rounded.QrCode2
                        } else {
                            Icons.Rounded.ViewWeek
                        },
                        contentDescription = item.format.label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusBadge(
                        label = item.detailedFormat?.displayName ?: item.categoryLabel,
                        highlight = true,
                    )
                    StatusBadge(label = item.source.label)
                    if (!folderName.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = (folderColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary)
                                .copy(alpha = 0.14f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = folderColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    if (item.fieldCount > 0) {
                        StatusBadge(label = "${item.fieldCount} Field")
                    }
                }
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.formattedTime} • ${item.parsingSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = "Catatan: ${item.notes}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                if (onToggleFavorite != null && !isPreviewDesign) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("history_fav_${item.id}"),
                    ) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (item.isFavorite) "Hapus dari favorit" else "Tandai favorit",
                            tint = if (item.isFavorite) AmberGlassWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (!selectionMode) {
                    Row {
                        if (onCopyClick != null && !isPreviewDesign) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCopyClick()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin data riwayat",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (onDeleteClick != null) {
                            IconButton(
                                onClick = onDeleteClick,
                                enabled = !isPreviewDesign,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus riwayat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                        alpha = if (isPreviewDesign) 0.4f else 1f
                                    ),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (onDetailClick != null && !isPreviewDesign && !selectionMode) {
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = glass.dividerColor)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${item.content.length} karakter",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onDetailClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Lihat Detail")
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(15.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    historyCount: Int,
    storageStats: HistoryStorageStats = HistoryStorageStats(totalRecords = historyCount),
    onUpdateSettings: (AppSettings) -> Unit,
    onSelectThemePreset: (LiquidGlassThemePreset) -> Unit = { preset ->
        onUpdateSettings(
            settings.copy(
                themeCustomization = settings.themeCustomization.copy(
                    preset = preset,
                    customPrimaryColorArgb = null,
                    customAccentColorArgb = null,
                    customBackgroundColorArgb = null,
                )
            )
        )
    },
    onResetTheme: () -> Unit = {},
    onManualRetentionCleanup: () -> Unit = {},
    onBuildExportFileName: (HistoryExportFormat) -> String = { fmt -> "FelScan_History.${fmt.extension}" },
    onExportHistoryToSaf: (Uri, HistoryExportFormat) -> Unit = { _, _ -> },
    onRestoreBackupFromSaf: (Uri) -> Unit = {},
    onRequestClearHistory: () -> Unit,
    onRequestResetPreferences: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingExportFormat by remember { mutableStateOf(HistoryExportFormat.JSON) }

    val exportSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) {
            onExportHistoryToSaf(uri, pendingExportFormat)
        }
    }

    val restoreSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onRestoreBackupFromSaf(uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Pengaturan",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${Constants.APP_NAME} v${Constants.APP_VERSION} • ${Constants.APP_TAGLINE}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pengaturan",
                    )
                }
            }

            // 1. Live Preview + Built-In Themes + Customizer + Animations
            ThemeCustomizationSection(
                customization = settings.themeCustomization,
                onSelectPreset = onSelectThemePreset,
                onUpdateCustomization = { nextCustomization ->
                    val nextMode = if (nextCustomization.isDark) {
                        com.example.model.ThemeMode.DARK
                    } else {
                        com.example.model.ThemeMode.LIGHT
                    }
                    onUpdateSettings(
                        settings.copy(
                            themeMode = nextMode,
                            themeCustomization = nextCustomization,
                        )
                    )
                },
                onResetTheme = onResetTheme,
            )

            // 2. Manajemen Riwayat & Penyimpanan
            LiquidGlassCard(contentPadding = 16.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "MANAJEMEN RIWAYAT & PENYIMPANAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.testTag("settings_storage_stats"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${storageStats.totalRecords} riwayat • ${storageStats.favoriteRecords} favorit • ${storageStats.folderCount} folder",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Perkiraan ukuran database lokal: ${storageStats.formattedEstimatedSize}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Batas Maksimal Riwayat",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(HistoryRetentionLimitOption.entries) { option ->
                        FilterChip(
                            selected = settings.historyMaxRecords == option.maxRecords,
                            onClick = {
                                onUpdateSettings(settings.copy(historyMaxRecords = option.maxRecords))
                            },
                            label = { Text(option.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_limit_${option.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Retensi Usia Riwayat (Non-Favorit)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(HistoryRetentionDaysOption.entries) { option ->
                        FilterChip(
                            selected = settings.historyRetentionDays == option.days,
                            onClick = {
                                onUpdateSettings(settings.copy(historyRetentionDays = option.days))
                            },
                            label = { Text(option.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_retention_${option.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pembersihan Otomatis", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Bersihkan item lama sesuai batas retensi saat aplikasi aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.historyAutoCleanup,
                        onCheckedChange = {
                            onUpdateSettings(settings.copy(historyAutoCleanup = it))
                        },
                        modifier = Modifier.testTag("settings_auto_cleanup_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onManualRetentionCleanup,
                    enabled = settings.historyMaxRecords > 0 || settings.historyRetentionDays > 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_manual_cleanup_button"),
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Jalankan Pembersihan Sekarang", modifier = Modifier.padding(start = 6.dp))
                }
            }

            // 3. Backup & Restore Lokal
            LiquidGlassCard(contentPadding = 16.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Backup,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "BACKUP & RESTORE (100% LOKAL)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Backup menyimpan seluruh riwayat, catatan, favorit, dan folder dalam file JSON terstruktur di penyimpanan pilihan Anda. Restore mendukung pratinjau dan resolusi duplikat aman tanpa mengunggah data ke server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            pendingExportFormat = HistoryExportFormat.JSON
                            exportSafLauncher.launch(onBuildExportFileName(HistoryExportFormat.JSON))
                        },
                        enabled = historyCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_backup_json_button"),
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text("Backup JSON", modifier = Modifier.padding(start = 6.dp))
                    }

                    OutlinedButton(
                        onClick = {
                            restoreSafLauncher.launch(
                                arrayOf("application/json", "text/plain", "application/octet-stream")
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_restore_json_button"),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text("Restore JSON", modifier = Modifier.padding(start = 6.dp))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            pendingExportFormat = HistoryExportFormat.CSV
                            exportSafLauncher.launch(onBuildExportFileName(HistoryExportFormat.CSV))
                        },
                        enabled = historyCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_export_csv_button"),
                    ) {
                        Text("Ekspor CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingExportFormat = HistoryExportFormat.TXT
                            exportSafLauncher.launch(onBuildExportFileName(HistoryExportFormat.TXT))
                        },
                        enabled = historyCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_export_txt_button"),
                    ) {
                        Text("Ekspor TXT")
                    }
                }
            }

            // 4. Bahasa
            LiquidGlassCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Bahasa",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    StatusBadge(label = settings.languageName, highlight = true)
                }
            }

            // 5. Scanner & Getaran
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "SCANNER & UMPAN BALIK",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateSettings(settings.copy(autoFlashlight = !settings.autoFlashlight))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FlashlightOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text("Auto Flashlight", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Nyalakan lampu otomatis saat scan dimulai",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.autoFlashlight,
                        onCheckedChange = {
                            onUpdateSettings(settings.copy(autoFlashlight = it))
                        },
                        modifier = Modifier.testTag("settings_auto_torch_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateSettings(settings.copy(vibrateOnScan = !settings.vibrateOnScan))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text("Getaran Saat Scan", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Getar singkat saat kode berhasil terbaca",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.vibrateOnScan,
                        onCheckedChange = {
                            onUpdateSettings(settings.copy(vibrateOnScan = it))
                        },
                        modifier = Modifier.testTag("settings_vibrate_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdateSettings(settings.copy(soundOnScan = !settings.soundOnScan))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text("Suara Saat Scan", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Bunyi singkat saat kode berhasil terbaca",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.soundOnScan,
                        onCheckedChange = {
                            onUpdateSettings(settings.copy(soundOnScan = it))
                        },
                        modifier = Modifier.testTag("settings_sound_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Jeda Duplikat Continuous Scan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(DuplicateCooldownPreset.entries) { preset ->
                        FilterChip(
                            selected = settings.continuousCooldownMs == preset.durationMs,
                            onClick = {
                                onUpdateSettings(settings.copy(continuousCooldownMs = preset.durationMs))
                            },
                            label = { Text(preset.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_cooldown_${preset.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Kebijakan Duplikat Batch Scanner",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BatchDuplicatePolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = settings.batchDuplicatePolicy == policy,
                            onClick = {
                                onUpdateSettings(settings.copy(batchDuplicatePolicy = policy))
                            },
                            label = { Text(policy.label) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_batch_policy_${policy.name.lowercase()}"),
                        )
                    }
                }
            }

            // 6. Pengaturan Generator
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "PENGATURAN GENERATOR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Resolusi Default PNG",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(BarcodeGeneratorService.resolutionOptions) { res ->
                        FilterChip(
                            selected = settings.defaultPngResolution == res,
                            onClick = {
                                onUpdateSettings(settings.copy(defaultPngResolution = res))
                            },
                            label = { Text("${res}px") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Warna Default QR Code",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ColorPresetRow(
                    selectedColorArgb = settings.defaultQrColorArgb,
                    onSelectColor = { color ->
                        onUpdateSettings(settings.copy(defaultQrColorArgb = color))
                    },
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Warna Default Barcode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ColorPresetRow(
                    selectedColorArgb = settings.defaultBarcodeColorArgb,
                    onSelectColor = { color ->
                        onUpdateSettings(settings.copy(defaultBarcodeColorArgb = color))
                    },
                )
            }

            // 7. Informasi Aplikasi
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "INFORMASI APLIKASI",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OfflineBolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "100% Offline & Tanpa Login",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Seluruh pemindaian, riwayat, tema, dan backup diproses lokal pada perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${Constants.APP_NAME} v${Constants.APP_VERSION} • ${Constants.APP_TAGLINE}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onRequestClearHistory,
                    enabled = historyCount > 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_clear_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Hapus Riwayat",
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                OutlinedButton(
                    onClick = onRequestResetPreferences,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Reset Semua",
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun ColorPresetRow(
    selectedColorArgb: Int,
    onSelectColor: (Int) -> Unit,
    presets: List<Pair<String, Int>> = BarcodeGeneratorService.codeColorPresets,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        presets.forEach { (name, argb) ->
            val selected = selectedColorArgb == argb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        },
                        shape = CircleShape,
                    )
                    .clickable { onSelectColor(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    val isLightBg = (argb and 0x00FFFFFF) > 0x00AAAAAA
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Warna $name dipilih",
                        tint = if (isLightBg) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
