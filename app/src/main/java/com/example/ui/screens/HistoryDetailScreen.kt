package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.HistoryFolder
import com.example.model.ScanHistoryItem
import com.example.model.ToastTone
import com.example.ui.components.CreateOrRenameFolderDialog
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.OpenExternalUrlDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.parser.SmartParserSection
import com.example.ui.theme.AmberGlassWarning
import java.net.URI

fun extractSafeHttpUrl(rawContent: String): String? {
    val trimmed = rawContent.trim()
    if (!trimmed.startsWith("http://", ignoreCase = true) &&
        !trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return null
    }
    return runCatching {
        val parsed = URI(trimmed)
        if (!parsed.host.isNullOrBlank()) trimmed else null
    }.getOrNull()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryDetailScreen(
    item: ScanHistoryItem,
    folders: List<HistoryFolder> = emptyList(),
    contentPadding: PaddingValues,
    onCopyText: (text: String, label: String) -> Unit,
    onShareText: (text: String, title: String) -> Unit,
    onToggleFavorite: () -> Unit = {},
    onMoveToFolder: (String?) -> Unit = {},
    onCreateFolderAndMove: (String, Int) -> Unit = { _, _ -> },
    onUpdateNotes: (String) -> Unit = {},
    onDeleteItem: () -> Unit = {},
    onShowToast: (String, ToastTone) -> Unit = { _, _ -> },
    onScanAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var noteDraft by remember(item.id, item.notes) { mutableStateOf(item.notes) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var pendingUrlConfirmation by remember { mutableStateOf<String?>(null) }

    val safeUrl = remember(item.content) { extractSafeHttpUrl(item.content) }
    val activeFolder = remember(folders, item.folderId) {
        item.folderId?.let { id -> folders.firstOrNull { it.id == id } }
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
            LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Detail Hasil Scan",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = item.formattedTime,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("detail_favorite_button"),
                    ) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (item.isFavorite) "Hapus dari favorit" else "Tandai favorit",
                            tint = if (item.isFavorite) AmberGlassWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusBadge(
                        label = item.detailedFormat?.displayName ?: item.categoryLabel,
                        highlight = true,
                    )
                    StatusBadge(label = item.source.label)
                    StatusBadge(label = activeFolder?.name ?: "Tanpa Folder")
                    if (!item.sessionId.isNullOrBlank()) {
                        StatusBadge(label = "Sesi: ${item.sessionId}")
                    }
                    if (item.fieldCount > 0) {
                        StatusBadge(label = "${item.fieldCount} Field")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onCopyText(item.content, "Konten scan") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detail_copy_button"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text("Salin", modifier = Modifier.padding(start = 6.dp))
                    }

                    OutlinedButton(
                        onClick = { onShareText(item.content, "Bagikan Hasil Scan FelScan") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detail_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text("Bagikan", modifier = Modifier.padding(start = 6.dp))
                    }

                    OutlinedButton(
                        onClick = { showMoveDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detail_move_folder_button"),
                    ) {
                        Icon(
                            imageVector = if (activeFolder != null) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.DriveFileMove,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(activeFolder?.name ?: "Atur Folder", modifier = Modifier.padding(start = 6.dp))
                    }

                    if (safeUrl != null) {
                        Button(
                            onClick = { pendingUrlConfirmation = safeUrl },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("detail_open_url_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                            Text("Buka URL", modifier = Modifier.padding(start = 6.dp))
                        }
                    }

                    OutlinedButton(
                        onClick = onDeleteItem,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detail_delete_button"),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            "Hapus",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("detail_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Kembali",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }

                    Button(
                        onClick = onScanAgain,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("detail_scan_again_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Scan Ulang",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }

            // Personal Notes Card
            LiquidGlassCard(contentPadding = 16.dp) {
                Text(
                    text = "CATATAN PRIBADI",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("Tambahkan catatan opsional untuk kode ini...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_notes_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = { onUpdateNotes(noteDraft) },
                        enabled = noteDraft.trim() != item.notes.trim(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detail_save_notes_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text("Simpan Catatan", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            SmartParserSection(
                rawText = item.content,
                onCopyText = onCopyText,
                onShareText = onShareText,
            )
        }
    }

    if (showMoveDialog) {
        MoveToFolderDialog(
            folders = folders,
            currentFolderId = item.folderId,
            onSelectFolder = onMoveToFolder,
            onCreateNewFolder = { showCreateFolderDialog = true },
            onDismiss = { showMoveDialog = false },
        )
    }

    if (showCreateFolderDialog) {
        CreateOrRenameFolderDialog(
            title = "Buat Folder Baru",
            confirmLabel = "Buat",
            onConfirm = onCreateFolderAndMove,
            onDismiss = { showCreateFolderDialog = false },
        )
    }

    OpenExternalUrlDialog(
        url = pendingUrlConfirmation,
        onConfirmOpen = { url ->
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                onShowToast("Tidak ada aplikasi browser untuk membuka URL ini", ToastTone.WARNING)
            }
        },
        onDismiss = { pendingUrlConfirmation = null },
    )
}
