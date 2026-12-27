package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HistoryCapacity
import com.example.model.ScanHistoryItem
import com.example.model.ToastTone
import com.example.ui.components.FelScanEmptyState
import com.example.ui.components.HistoryItemCard
import com.example.ui.components.StatusBadge
import com.example.util.Constants

@Composable
fun HistoryScreen(
    items: List<ScanHistoryItem>,
    capacity: HistoryCapacity,
    onOpenDetail: (ScanHistoryItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onRequestClearHistory: () -> Unit,
    onShowToast: (String, ToastTone) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Riwayat Scan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Menyimpan hingga ${Constants.MAX_HISTORY_ITEMS} scan terbaru secara lokal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                StatusBadge(
                    label = "${capacity.count}/${capacity.max}",
                    highlight = true,
                )
            }

            if (items.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onRequestClearHistory,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_clear_all_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Hapus Semua",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                FelScanEmptyState(
                    artworkRes = R.drawable.img_empty_history,
                    title = "Belum Ada Riwayat Scan",
                    description = "Hasil scan dari kamera maupun galeri akan otomatis tersimpan di sini hingga ${Constants.MAX_HISTORY_ITEMS} item.",
                    modifier = Modifier.testTag("history_empty_state"),
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("history_items_list"),
                ) {
                    items.forEach { item ->
                        HistoryItemCard(
                            item = item,
                            onDetailClick = { onOpenDetail(item) },
                            onCopyClick = {
                                clipboardManager.setText(AnnotatedString(item.content))
                                onShowToast("Data riwayat disalin", ToastTone.SUCCESS)
                            },
                            onDeleteClick = { onDeleteItem(item.id) },
                        )
                    }
                }
            }
        }
    }
}
