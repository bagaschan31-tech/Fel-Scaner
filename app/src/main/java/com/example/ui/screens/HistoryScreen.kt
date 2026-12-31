package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistoryCapacity
import com.example.model.HistoryDateRangeFilter
import com.example.model.HistoryFolder
import com.example.model.HistoryFolderFilter
import com.example.model.HistoryPagedResult
import com.example.model.HistoryQuery
import com.example.model.HistorySortOrder
import com.example.model.HistorySourceFilter
import com.example.model.HistoryStorageStats
import com.example.model.HistoryTypeFilter
import com.example.model.ScanHistoryItem
import com.example.model.ToastTone
import com.example.ui.components.CreateOrRenameFolderDialog
import com.example.ui.components.DeleteFolderDialog
import com.example.ui.components.FelScanEmptyState
import com.example.ui.components.HistoryItemCard
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MoveToFolderDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberGlassWarning

@Composable
fun HistoryScreen(
    pagedResult: HistoryPagedResult,
    query: HistoryQuery,
    folders: List<HistoryFolder>,
    capacity: HistoryCapacity,
    storageStats: HistoryStorageStats,
    selectedIds: Set<String>,
    isSelectionMode: Boolean,
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onSpecificFormatChange: (DetectedBarcodeFormat?) -> Unit,
    onSourceFilterChange: (HistorySourceFilter) -> Unit,
    onDateRangeChange: (HistoryDateRangeFilter) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onFolderFilterChange: (HistoryFolderFilter) -> Unit,
    onSortOrderChange: (HistorySortOrder) -> Unit,
    onResetFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (ScanHistoryItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onEnterSelectionMode: (String?) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onBulkMoveToFolder: (String?) -> Unit,
    onBulkSetFavorite: (Boolean) -> Unit,
    onRequestDeleteSelected: () -> Unit,
    onCreateFolder: (String, Int) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String, Boolean) -> Unit,
    onRequestClearHistory: () -> Unit,
    onShowToast: (String, ToastTone) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<HistoryFolder?>(null) }
    var deletingFolder by remember { mutableStateOf<HistoryFolder?>(null) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }

    var showSortMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    var showSourceMenu by remember { mutableStateOf(false) }
    var showFormatMenu by remember { mutableStateOf(false) }

    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val activeFolder = when (val ff = query.folderFilter) {
        is HistoryFolderFilter.Folder -> foldersById[ff.folderId]
        else -> null
    }
    val hasActiveFilter = query.searchQuery.isNotBlank() ||
        query.typeFilter != HistoryTypeFilter.ALL ||
        query.specificFormat != null ||
        query.sourceFilter != HistorySourceFilter.ALL ||
        query.dateRange != HistoryDateRangeFilter.ALL_TIME ||
        query.favoritesOnly ||
        query.folderFilter != HistoryFolderFilter.All

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = contentPadding.calculateTopPadding() + 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            item(key = "header") {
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
                        val limitLabel = if (capacity.max > 0) "Maks ${capacity.max} item" else "Tanpa batas"
                        Text(
                            text = "$limitLabel • ${storageStats.formattedEstimatedSize} • ${storageStats.favoriteRecords} favorit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val capacityText = if (capacity.max > 0) {
                        "${capacity.count}/${capacity.max}"
                    } else {
                        "${capacity.count} item"
                    }
                    StatusBadge(label = capacityText, highlight = true)
                }
            }

            // Search bar
            item(key = "search_bar") {
                OutlinedTextField(
                    value = query.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Cari isi kode, format, atau catatan...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Cari riwayat",
                        )
                    },
                    trailingIcon = {
                        if (query.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("history_search_clear_button"),
                            ) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Bersihkan pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                )
            }

            // Filter & Sort chips
            item(key = "filter_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        FilterChip(
                            selected = query.favoritesOnly,
                            onClick = onToggleFavoritesOnly,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (query.favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = null,
                                    tint = if (query.favoritesOnly) AmberGlassWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Favorit") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("history_filter_favorites"),
                        )
                    }

                    HistoryTypeFilter.entries.forEach { typeFilter ->
                        item {
                            FilterChip(
                                selected = query.specificFormat == null && query.typeFilter == typeFilter,
                                onClick = { onTypeFilterChange(typeFilter) },
                                label = { Text(typeFilter.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_filter_type_${typeFilter.name.lowercase()}"),
                            )
                        }
                    }

                    // Specific format picker
                    item {
                        Box {
                            FilterChip(
                                selected = query.specificFormat != null,
                                onClick = { showFormatMenu = true },
                                label = {
                                    Text(query.specificFormat?.displayName ?: "Format Detail")
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_filter_specific_format"),
                            )
                            DropdownMenu(
                                expanded = showFormatMenu,
                                onDismissRequest = { showFormatMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Semua Format") },
                                    onClick = {
                                        onSpecificFormatChange(null)
                                        showFormatMenu = false
                                    },
                                )
                                DetectedBarcodeFormat.entries.filter { it.isSupported }.forEach { fmt ->
                                    DropdownMenuItem(
                                        text = { Text(fmt.displayName) },
                                        onClick = {
                                            onSpecificFormatChange(fmt)
                                            showFormatMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Source filter
                    item {
                        Box {
                            FilterChip(
                                selected = query.sourceFilter != HistorySourceFilter.ALL,
                                onClick = { showSourceMenu = true },
                                label = { Text(query.sourceFilter.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_filter_source"),
                            )
                            DropdownMenu(
                                expanded = showSourceMenu,
                                onDismissRequest = { showSourceMenu = false },
                            ) {
                                HistorySourceFilter.entries.forEach { src ->
                                    DropdownMenuItem(
                                        text = { Text(src.label) },
                                        onClick = {
                                            onSourceFilterChange(src)
                                            showSourceMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Date filter
                    item {
                        Box {
                            FilterChip(
                                selected = query.dateRange != HistoryDateRangeFilter.ALL_TIME,
                                onClick = { showDateMenu = true },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(query.dateRange.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_filter_date"),
                            )
                            DropdownMenu(
                                expanded = showDateMenu,
                                onDismissRequest = { showDateMenu = false },
                            ) {
                                HistoryDateRangeFilter.entries.forEach { range ->
                                    DropdownMenuItem(
                                        text = { Text(range.label) },
                                        onClick = {
                                            onDateRangeChange(range)
                                            showDateMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Sort selector
                    item {
                        Box {
                            FilterChip(
                                selected = query.sortOrder != HistorySortOrder.NEWEST,
                                onClick = { showSortMenu = true },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Urut: ${query.sortOrder.label}") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_sort_button"),
                            )
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                HistorySortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.label) },
                                        onClick = {
                                            onSortOrderChange(order)
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (hasActiveFilter) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onResetFilters,
                                leadingIcon = {
                                    Icon(Icons.Rounded.FilterListOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Reset Filter") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_reset_filters_button"),
                            )
                        }
                    }
                }
            }

            // Folders carousel
            item(key = "folders_row") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            FilterChip(
                                selected = query.folderFilter == HistoryFolderFilter.All,
                                onClick = { onFolderFilterChange(HistoryFolderFilter.All) },
                                label = { Text("Semua Folder") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("folder_chip_all"),
                            )
                        }
                        item {
                            FilterChip(
                                selected = query.folderFilter == HistoryFolderFilter.Unfiled,
                                onClick = { onFolderFilterChange(HistoryFolderFilter.Unfiled) },
                                label = { Text("Tanpa Folder") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("folder_chip_unfiled"),
                            )
                        }
                        items(folders, key = { it.id }) { folder ->
                            FilterChip(
                                selected = query.folderFilter == HistoryFolderFilter.Folder(folder.id),
                                onClick = { onFolderFilterChange(HistoryFolderFilter.Folder(folder.id)) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(folder.colorArgb))
                                    )
                                },
                                label = { Text(folder.name) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("folder_chip_${folder.id}"),
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { showCreateFolderDialog = true },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("history_create_folder_button"),
                            ) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(17.dp))
                                Text("+ Folder", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }

                    // Active Folder Manage Row (Rename / Delete)
                    if (activeFolder != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = Color(activeFolder.colorArgb),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Folder: ${activeFolder.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { renamingFolder = activeFolder },
                                        modifier = Modifier.testTag("folder_rename_button"),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Ubah nama folder", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { deletingFolder = activeFolder },
                                        modifier = Modifier.testTag("folder_delete_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Hapus folder",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Action & Selection Bar
            if (pagedResult.items.isNotEmpty() || isSelectionMode) {
                item(key = "actions_bar") {
                    AnimatedVisibility(visible = isSelectionMode) {
                        LiquidGlassCard(elevated = true, contentPadding = 10.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${selectedIds.size} dipilih",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onSelectAllVisible,
                                        modifier = Modifier.testTag("history_select_all_button"),
                                    ) {
                                        Icon(Icons.Rounded.SelectAll, contentDescription = "Pilih semua terlihat")
                                    }
                                    IconButton(
                                        onClick = { showBulkMoveDialog = true },
                                        enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.testTag("history_bulk_move_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Pindah folder")
                                    }
                                    IconButton(
                                        onClick = { onBulkSetFavorite(true) },
                                        enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.testTag("history_bulk_fav_button"),
                                    ) {
                                        Icon(Icons.Rounded.Star, contentDescription = "Tandai favorit", tint = AmberGlassWarning)
                                    }
                                    IconButton(
                                        onClick = onRequestDeleteSelected,
                                        enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.testTag("history_bulk_delete_button"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Hapus terpilih", tint = MaterialTheme.colorScheme.error)
                                    }
                                    TextButton(
                                        onClick = onClearSelection,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Batal")
                                    }
                                }
                            }
                        }
                    }

                    if (!isSelectionMode && pagedResult.items.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Menampilkan ${pagedResult.items.size} dari ${pagedResult.totalMatchingCount} hasil",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { onEnterSelectionMode(null) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_multi_select_button"),
                                ) {
                                    Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Pilih", modifier = Modifier.padding(start = 4.dp))
                                }
                                TextButton(
                                    onClick = onRequestClearHistory,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("history_clear_all_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Hapus Semua", modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Empty state or Paginated Items
            if (pagedResult.items.isEmpty()) {
                item(key = "empty_state") {
                    if (hasActiveFilter) {
                        FelScanEmptyState(
                            icon = Icons.Rounded.Search,
                            title = "Tidak Ada Hasil Cocok",
                            description = "Coba ubah kata kunci pencarian atau reset filter untuk melihat riwayat lain.",
                            actionLabel = "Reset Filter",
                            onAction = onResetFilters,
                            modifier = Modifier.testTag("history_filter_empty_state"),
                        )
                    } else {
                        FelScanEmptyState(
                            artworkRes = R.drawable.img_empty_history,
                            title = "Belum Ada Riwayat Scan",
                            description = "Hasil scan tunggal, Continuous Scan, dan Batch Scanner akan tersimpan otomatis secara terindeks di sini.",
                            modifier = Modifier.testTag("history_empty_state"),
                        )
                    }
                }
            } else {
                items(
                    items = pagedResult.items,
                    key = { it.id },
                ) { item ->
                    val folder = item.folderId?.let { foldersById[it] }
                    HistoryItemCard(
                        item = item,
                        folderName = folder?.name,
                        folderColorArgb = folder?.colorArgb,
                        selectionMode = isSelectionMode,
                        isSelected = item.id in selectedIds,
                        onDetailClick = { onOpenDetail(item) },
                        onCopyClick = {
                            clipboardManager.setText(AnnotatedString(item.content))
                            onShowToast("Data riwayat disalin", ToastTone.SUCCESS)
                        },
                        onDeleteClick = { onDeleteItem(item.id) },
                        onToggleFavorite = { onToggleFavorite(item.id) },
                        onToggleSelection = { onToggleSelection(item.id) },
                        onLongPress = { onEnterSelectionMode(item.id) },
                        modifier = Modifier.testTag("history_item_${item.id}"),
                    )
                }

                if (pagedResult.hasMore) {
                    item(key = "load_more") {
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onLoadMore,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("history_load_more_button"),
                        ) {
                            Text("Muat Lebih Banyak (${pagedResult.totalMatchingCount - pagedResult.items.size} tersisa)")
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        CreateOrRenameFolderDialog(
            title = "Buat Folder Baru",
            confirmLabel = "Buat",
            showColorPicker = true,
            onConfirm = { name, colorArgb -> onCreateFolder(name, colorArgb) },
            onDismiss = { showCreateFolderDialog = false },
        )
    }

    renamingFolder?.let { folder ->
        CreateOrRenameFolderDialog(
            title = "Ubah Nama Folder",
            initialName = folder.name,
            confirmLabel = "Simpan",
            showColorPicker = false,
            onConfirm = { newName, _ -> onRenameFolder(folder.id, newName) },
            onDismiss = { renamingFolder = null },
        )
    }

    deletingFolder?.let { folder ->
        DeleteFolderDialog(
            folder = folder,
            onMoveItemsToUnfiledAndDelete = { onDeleteFolder(folder.id, false) },
            onDeleteFolderAndItems = { onDeleteFolder(folder.id, true) },
            onDismiss = { deletingFolder = null },
        )
    }

    if (showBulkMoveDialog) {
        MoveToFolderDialog(
            folders = folders,
            currentFolderId = null,
            onSelectFolder = { targetFolderId -> onBulkMoveToFolder(targetFolderId) },
            onCreateNewFolder = { showCreateFolderDialog = true },
            onDismiss = { showBulkMoveDialog = false },
        )
    }
}
