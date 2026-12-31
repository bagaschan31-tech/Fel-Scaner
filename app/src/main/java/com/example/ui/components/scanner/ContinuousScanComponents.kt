package com.example.ui.components.scanner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ContinuousScanItem
import com.example.model.ContinuousSessionState
import com.example.model.ContinuousSessionStatus
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberGlassWarning
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LocalGlassTokens

@Composable
fun ContinuousResultsLivePanel(
    session: ContinuousSessionState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onCopyItem: (ContinuousScanItem) -> Unit,
    onInspectItem: (ContinuousScanItem) -> Unit,
    onRemoveItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val listState = rememberLazyListState()
    val isPaused = session.status == ContinuousSessionStatus.PAUSED

    LaunchedEffect(session.items.size) {
        if (session.items.isNotEmpty()) {
            listState.animateScrollToItem(session.items.lastIndex)
        }
    }

    val panelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.cardSpecularTop, glass.cardSpecularBottom),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = panelShape,
                ambientColor = glass.shadowColor,
                spotColor = glass.shadowColor,
            )
            .clip(panelShape)
            .background(glass.cardFillElevated.copy(alpha = 0.94f))
            .border(width = 1.dp, brush = borderBrush, shape = panelShape)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("continuous_live_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isPaused) {
                        AmberGlassWarning.copy(alpha = 0.18f)
                    } else {
                        EmeraldAccent.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isPaused) AmberGlassWarning else EmeraldAccent,
                    ),
                ) {
                    Text(
                        text = session.status.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPaused) AmberGlassWarning else EmeraldAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                StatusBadge(
                    label = "${session.totalCount} kode",
                    highlight = session.totalCount > 0,
                    modifier = Modifier.testTag("continuous_live_count_badge"),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = if (isPaused) onResume else onPause,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("continuous_pause_resume_button"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Lanjutkan sesi" else "Jeda sesi",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPaused) "Lanjut" else "Jeda",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onFinish,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("continuous_finish_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selesaikan sesi continuous",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Selesai",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        HorizontalDivider(color = glass.dividerColor)

        AnimatedVisibility(
            visible = session.items.isEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Text(
                text = if (isPaused) {
                    "Pemindaian dijeda. Tekan Lanjut untuk melanjutkan atau Selesai untuk menutup sesi."
                } else {
                    "Arahkan QR atau Barcode secara berurutan. Setiap hasil tampil otomatis di bawah."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .testTag("continuous_empty_hint"),
            )
        }

        if (session.items.isNotEmpty()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp, max = 180.dp)
                    .testTag("continuous_live_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = session.items,
                    key = { it.id },
                ) { item ->
                    ContinuousLiveItemRow(
                        item = item,
                        onCopy = { onCopyItem(item) },
                        onInspect = { onInspectItem(item) },
                        onRemove = { onRemoveItem(item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuousLiveItemRow(
    item: ContinuousScanItem,
    onCopy: () -> Unit,
    onInspect: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("continuous_live_item_${item.sequenceNumber}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onInspect() }
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "#${item.sequenceNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.format.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "• ${item.parsingSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = item.rawValue,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag("continuous_copy_item_${item.sequenceNumber}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Salin hasil #${item.sequenceNumber}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(
                onClick = onInspect,
                modifier = Modifier.testTag("continuous_inspect_item_${item.sequenceNumber}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = "Detail hasil #${item.sequenceNumber}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("continuous_remove_item_${item.sequenceNumber}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Hapus hasil #${item.sequenceNumber}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContinuousSessionSummarySheet(
    session: ContinuousSessionState,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCopySingle: (ContinuousScanItem) -> Unit,
    onCopyAll: () -> Unit,
    onInspectItem: (ContinuousScanItem) -> Unit,
    onSaveToHistory: () -> Unit,
    onExportTxt: () -> Unit,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onStartNewSession: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasItems = session.items.isNotEmpty()
    val allSelected = hasItems && session.selectedIds.size == session.items.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = glass.cardFillElevated.copy(alpha = 0.98f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .testTag("continuous_summary_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringkasan Continuous Scan",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Mulai ${session.formattedStartTime ?: "-"} • Selesai ${session.formattedFinishTime ?: "-"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("continuous_summary_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup ringkasan sesi",
                    )
                }
            }

            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                contentPadding = 14.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    SessionStatColumn(label = "Total", value = "${session.totalCount}")
                    SessionStatColumn(label = "QR Code", value = "${session.qrCount}")
                    SessionStatColumn(label = "Barcode", value = "${session.barcodeCount}")
                }
            }

            if (hasItems) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FilterChip(
                        selected = allSelected,
                        onClick = onSelectAll,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CheckBox,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        label = {
                            Text(if (allSelected) "Batal Pilih" else "Pilih Semua (${session.totalCount})")
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("continuous_select_all_chip"),
                    )

                    if (session.selectedIds.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onDeleteSelected,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("continuous_delete_selected_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus (${session.selectedIds.size})")
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 230.dp)
                        .testTag("continuous_summary_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = session.items,
                        key = { it.id },
                    ) { item ->
                        val isSelected = item.id in session.selectedIds
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInspectItem(item) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleSelection(item.id) },
                                    modifier = Modifier.testTag("continuous_summary_checkbox_${item.sequenceNumber}"),
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        StatusBadge(
                                            label = "#${item.sequenceNumber} • ${item.format.displayName}",
                                            highlight = true,
                                        )
                                        Text(
                                            text = item.formattedTime,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = item.rawValue,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                IconButton(
                                    onClick = { onCopySingle(item) },
                                    modifier = Modifier.testTag("continuous_summary_copy_${item.sequenceNumber}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Salin #${item.sequenceNumber}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                IconButton(
                                    onClick = { onInspectItem(item) },
                                    modifier = Modifier.testTag("continuous_summary_inspect_${item.sequenceNumber}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = "Buka detail #${item.sequenceNumber}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCopyAll,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("continuous_copy_all_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Semua")
                    }

                    FilledTonalButton(
                        onClick = onSaveToHistory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("continuous_save_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan Riwayat")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onExportTxt,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("continuous_export_txt_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TXT")
                    }

                    OutlinedButton(
                        onClick = onExportCsv,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("continuous_export_csv_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TableChart,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CSV")
                    }

                    OutlinedButton(
                        onClick = onShareCsv,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("continuous_share_csv_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bagikan")
                    }
                }
            } else {
                LiquidGlassCard(contentPadding = 16.dp) {
                    Text(
                        text = "Belum ada kode yang berhasil dipindai dalam sesi ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("continuous_summary_dismiss_button"),
                ) {
                    Text("Tutup")
                }

                Button(
                    onClick = onStartNewSession,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("continuous_new_session_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sesi Baru")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SessionStatColumn(
    label: String,
    value: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
