package com.example.data.repository

import com.example.data.local.LocalStorageService
import com.example.data.local.db.FelScanDatabase
import com.example.data.local.db.FolderDao
import com.example.data.local.db.HistoryDao
import com.example.data.local.db.HistorySqlQueryBuilder
import com.example.data.local.db.toEntity
import com.example.model.AppSettings
import com.example.model.BackupConflictStrategy
import com.example.model.CodeFormat
import com.example.model.HistoryBackupParseOutcome
import com.example.model.HistoryDateRangeFilter
import com.example.model.HistoryFolder
import com.example.model.HistoryFolderFilter
import com.example.model.HistoryPagedResult
import com.example.model.HistoryQuery
import com.example.model.HistoryRestoreSummary
import com.example.model.HistorySortOrder
import com.example.model.HistorySource
import com.example.model.HistorySourceFilter
import com.example.model.HistoryStorageStats
import com.example.model.HistoryTypeFilter
import com.example.model.LiquidGlassThemePreset
import com.example.model.ScanHistoryItem
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemeMode
import com.example.service.export.HistoryBackupService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FelScanRepository(
    private val localStorage: LocalStorageService,
    private val database: FelScanDatabase? = null,
    private val historyDao: HistoryDao? = database?.historyDao(),
    private val folderDao: FolderDao? = database?.folderDao(),
) {
    private val migrationMutex = Mutex()
    private val foldersFallbackFlow = MutableStateFlow<List<HistoryFolder>>(emptyList())

    val themeMode: Flow<ThemeMode> = localStorage.themeModeFlow
    val appSettings: Flow<AppSettings> = localStorage.appSettingsFlow

    /**
     * Legacy stream preserved for existing callers and tests (unfiltered list sorted newest-first).
     * UI list screens should prefer [observeHistoryPaged] so large datasets remain paginated.
     */
    val historyItems: Flow<List<ScanHistoryItem>> = if (historyDao != null) {
        historyDao.observeFilteredPaged(
            HistorySqlQueryBuilder.buildPagedItemsQuery(
                query = HistoryQuery(loadedLimit = Int.MAX_VALUE),
                limit = Int.MAX_VALUE,
                offset = 0,
            )
        ).map { list -> list.map { it.toModel() } }
    } else {
        localStorage.historyItemsFlow
    }

    val folders: Flow<List<HistoryFolder>> = if (folderDao != null) {
        folderDao.observeAllFolders().map { rows -> rows.map { it.toModel() } }
    } else {
        foldersFallbackFlow
    }

    fun observeHistoryPaged(query: HistoryQuery): Flow<HistoryPagedResult> {
        return if (historyDao != null) {
            val pagedSql = HistorySqlQueryBuilder.buildPagedItemsQuery(
                query = query,
                limit = query.loadedLimit.coerceAtLeast(1),
                offset = 0,
            )
            val countSql = HistorySqlQueryBuilder.buildCountQuery(query)
            combine(
                historyDao.observeFilteredPaged(pagedSql),
                historyDao.observeFilteredCount(countSql),
            ) { entities, totalMatching ->
                HistoryPagedResult(
                    items = entities.map { it.toModel() },
                    totalMatchingCount = totalMatching,
                    loadedLimit = query.loadedLimit,
                )
            }
        } else {
            localStorage.historyItemsFlow.map { all ->
                val filtered = applyInMemoryQuery(all, query)
                HistoryPagedResult(
                    items = filtered.take(query.loadedLimit.coerceAtLeast(1)),
                    totalMatchingCount = filtered.size,
                    loadedLimit = query.loadedLimit,
                )
            }
        }
    }

    suspend fun getHistoryPageOnce(query: HistoryQuery, limit: Int, offset: Int): List<ScanHistoryItem> {
        ensureLegacyMigrated()
        return if (historyDao != null) {
            historyDao.queryPagedOnce(
                HistorySqlQueryBuilder.buildPagedItemsQuery(query = query, limit = limit, offset = offset)
            ).map { it.toModel() }
        } else {
            val filtered = applyInMemoryQuery(localStorage.historyItemsFlow.first(), query)
            filtered.drop(offset.coerceAtLeast(0)).take(limit.coerceAtLeast(0))
        }
    }

    fun observeStorageStats(filteredCountFlow: Flow<Int>): Flow<HistoryStorageStats> {
        return if (historyDao != null && folderDao != null) {
            combine(
                historyDao.observeStorageAggregate(),
                folderDao.observeAllFolders(),
                filteredCountFlow,
            ) { agg, foldersList, filteredCount ->
                HistoryStorageStats(
                    totalRecords = agg.totalCount,
                    favoriteRecords = agg.favoriteCount,
                    folderCount = foldersList.size,
                    estimatedBytes = agg.totalChars * 2L,
                    filteredRecords = filteredCount,
                )
            }
        } else {
            combine(
                localStorage.historyItemsFlow,
                foldersFallbackFlow,
                filteredCountFlow,
            ) { items, foldersList, filteredCount ->
                val bytes = items.sumOf { (it.content.length + it.notes.length + 64) * 2L }
                HistoryStorageStats(
                    totalRecords = items.size,
                    favoriteRecords = items.count { it.isFavorite },
                    folderCount = foldersList.size,
                    estimatedBytes = bytes,
                    filteredRecords = filteredCount,
                )
            }
        }
    }

    suspend fun ensureLegacyMigrated() {
        val dao = historyDao ?: return
        migrationMutex.withLock {
            if (localStorage.isLegacyHistoryMigrated()) return
            val legacyItems = localStorage.historyItemsFlow.first()
            if (legacyItems.isNotEmpty()) {
                val existingIds = dao.getAllIds().toSet()
                val missingEntities = legacyItems
                    .filter { it.id.isNotBlank() && it.id !in existingIds }
                    .map { it.toEntity() }
                if (missingEntities.isNotEmpty()) {
                    dao.upsertAll(missingEntities)
                }
            }
            localStorage.markLegacyHistoryMigrated()
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        localStorage.saveThemeMode(mode)
    }

    suspend fun toggleThemeMode(current: ThemeMode): ThemeMode {
        val next = if (current == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        val settings = localStorage.appSettingsFlow.first()
        val tc = settings.themeCustomization
        val nextAppearance = if (next == ThemeMode.DARK) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT
        val nextPreset = when {
            tc.preset == LiquidGlassThemePreset.LIGHT_GLASS && next == ThemeMode.DARK ->
                LiquidGlassThemePreset.DARK_GLASS
            tc.preset == LiquidGlassThemePreset.DARK_GLASS && next == ThemeMode.LIGHT ->
                LiquidGlassThemePreset.LIGHT_GLASS
            else -> tc.preset
        }
        localStorage.saveAppSettings(
            settings.copy(
                themeMode = next,
                themeCustomization = tc.copy(
                    preset = nextPreset,
                    appearanceMode = nextAppearance,
                ),
            )
        )
        return next
    }

    suspend fun updateAppSettings(settings: AppSettings) {
        localStorage.saveAppSettings(settings)
        if (settings.historyAutoCleanup) {
            applyRetentionPolicy(settings)
        }
    }

    suspend fun resetThemeToDefault() {
        val current = localStorage.appSettingsFlow.first()
        localStorage.saveAppSettings(
            current.copy(
                themeMode = ThemeMode.LIGHT,
                themeCustomization = com.example.model.ThemeCustomizationSettings(),
            )
        )
    }

    suspend fun addHistoryRecord(item: ScanHistoryItem) {
        ensureLegacyMigrated()
        val settings = localStorage.appSettingsFlow.first()
        if (historyDao != null) {
            historyDao.upsert(item.toEntity())
            enforceCapacityAndRetentionIfEnabled(settings)
        } else {
            val existing = localStorage.historyItemsFlow.first()
            val merged = listOf(item) + existing.filterNot { it.id == item.id }
            val trimmed = if (settings.historyMaxRecords > 0) {
                merged.take(settings.historyMaxRecords)
            } else {
                merged
            }
            localStorage.saveHistoryItems(trimmed)
        }
    }

    suspend fun addHistoryRecords(items: List<ScanHistoryItem>): Int {
        if (items.isEmpty()) return 0
        ensureLegacyMigrated()
        val settings = localStorage.appSettingsFlow.first()
        return if (historyDao != null) {
            historyDao.upsertAll(items.map { it.toEntity() })
            enforceCapacityAndRetentionIfEnabled(settings)
            val existingIds = historyDao.getAllIds().toSet()
            items.count { it.id in existingIds }
        } else {
            val existing = localStorage.historyItemsFlow.first()
            val newIds = items.map { it.id }.toSet()
            val orderedNew = items.reversed()
            val merged = orderedNew + existing.filterNot { it.id in newIds }
            val trimmed = if (settings.historyMaxRecords > 0) {
                merged.take(settings.historyMaxRecords)
            } else {
                merged
            }
            localStorage.saveHistoryItems(trimmed)
            trimmed.count { it.id in newIds }
        }
    }

    suspend fun getHistoryItemById(id: String): ScanHistoryItem? {
        ensureLegacyMigrated()
        return if (historyDao != null) {
            historyDao.getById(id)?.toModel()
        } else {
            localStorage.historyItemsFlow.first().firstOrNull { it.id == id }
        }
    }

    suspend fun setItemFavorite(id: String, isFavorite: Boolean) {
        ensureLegacyMigrated()
        if (historyDao != null) {
            historyDao.setFavorite(id, isFavorite)
        } else {
            val updated = localStorage.historyItemsFlow.first().map { item ->
                if (item.id == id) item.copy(isFavorite = isFavorite) else item
            }
            localStorage.saveHistoryItems(updated)
        }
    }

    suspend fun setItemsFavorite(ids: List<String>, isFavorite: Boolean) {
        if (ids.isEmpty()) return
        ensureLegacyMigrated()
        val idSet = ids.toSet()
        if (historyDao != null) {
            historyDao.setFavoriteBulk(ids, isFavorite)
        } else {
            val updated = localStorage.historyItemsFlow.first().map { item ->
                if (item.id in idSet) item.copy(isFavorite = isFavorite) else item
            }
            localStorage.saveHistoryItems(updated)
        }
    }

    suspend fun updateItemNotes(id: String, notes: String) {
        ensureLegacyMigrated()
        if (historyDao != null) {
            historyDao.updateNotes(id, notes)
        } else {
            val updated = localStorage.historyItemsFlow.first().map { item ->
                if (item.id == id) item.copy(notes = notes) else item
            }
            localStorage.saveHistoryItems(updated)
        }
    }

    suspend fun moveItemsToFolder(ids: List<String>, folderId: String?) {
        if (ids.isEmpty()) return
        ensureLegacyMigrated()
        val idSet = ids.toSet()
        if (historyDao != null) {
            historyDao.moveItemsToFolder(ids, folderId)
        } else {
            val updated = localStorage.historyItemsFlow.first().map { item ->
                if (item.id in idSet) item.copy(folderId = folderId) else item
            }
            localStorage.saveHistoryItems(updated)
        }
    }

    suspend fun deleteHistoryRecord(id: String) {
        ensureLegacyMigrated()
        if (historyDao != null) {
            historyDao.deleteById(id)
        } else {
            val existing = localStorage.historyItemsFlow.first()
            localStorage.saveHistoryItems(existing.filterNot { it.id == id })
        }
    }

    suspend fun deleteHistoryRecords(ids: List<String>) {
        if (ids.isEmpty()) return
        ensureLegacyMigrated()
        val idSet = ids.toSet()
        if (historyDao != null) {
            historyDao.deleteByIds(ids)
        } else {
            val existing = localStorage.historyItemsFlow.first()
            localStorage.saveHistoryItems(existing.filterNot { it.id in idSet })
        }
    }

    suspend fun clearHistory() {
        if (historyDao != null) {
            historyDao.deleteAll()
        }
        localStorage.saveHistoryItems(emptyList())
    }

    // --- Folder CRUD ---

    suspend fun createFolder(
        name: String,
        colorArgb: Int = 0xFF174D3D.toInt(),
        id: String = "fld_${System.currentTimeMillis()}_${(100..999).random()}",
        createdAtEpochMs: Long = System.currentTimeMillis(),
    ): HistoryFolder {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Nama folder tidak boleh kosong" }
        val folder = HistoryFolder(
            id = id,
            name = cleanName,
            colorArgb = colorArgb,
            createdAtEpochMs = createdAtEpochMs,
        )
        if (folderDao != null) {
            folderDao.upsert(folder.toEntity())
        } else {
            foldersFallbackFlow.value = (foldersFallbackFlow.value + folder).sortedBy { it.name.lowercase() }
        }
        return folder
    }

    suspend fun renameFolder(folderId: String, newName: String) {
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "Nama folder tidak boleh kosong" }
        if (folderDao != null) {
            folderDao.rename(folderId, cleanName)
        } else {
            foldersFallbackFlow.value = foldersFallbackFlow.value
                .map { if (it.id == folderId) it.copy(name = cleanName) else it }
                .sortedBy { it.name.lowercase() }
        }
    }

    suspend fun deleteFolder(folderId: String, deleteContainedItems: Boolean) {
        ensureLegacyMigrated()
        if (database != null) {
            database.deleteFolderAtomically(folderId, deleteContainedItems)
        } else if (folderDao != null && historyDao != null) {
            if (deleteContainedItems) {
                historyDao.deleteItemsInFolder(folderId)
            } else {
                historyDao.clearFolderFromItems(folderId)
            }
            folderDao.deleteById(folderId)
        } else {
            foldersFallbackFlow.value = foldersFallbackFlow.value.filterNot { it.id == folderId }
            val currentItems = localStorage.historyItemsFlow.first()
            val updatedItems = if (deleteContainedItems) {
                currentItems.filterNot { it.folderId == folderId }
            } else {
                currentItems.map { if (it.folderId == folderId) it.copy(folderId = null) else it }
            }
            localStorage.saveHistoryItems(updatedItems)
        }
    }

    // --- Retention & Storage Management ---

    suspend fun applyRetentionPolicy(
        settings: AppSettings,
        nowEpochMs: Long = System.currentTimeMillis(),
        keepFavoritesOnAgeCleanup: Boolean = true,
    ): Int {
        ensureLegacyMigrated()
        var deletedCount = 0
        if (historyDao != null) {
            if (settings.historyRetentionDays > 0) {
                val cutoff = nowEpochMs - settings.historyRetentionDays.toLong() * 86_400_000L
                deletedCount += if (keepFavoritesOnAgeCleanup) {
                    historyDao.deleteNonFavoriteOlderThan(cutoff)
                } else {
                    historyDao.deleteAllOlderThan(cutoff)
                }
            }
            if (settings.historyMaxRecords > 0) {
                deletedCount += historyDao.trimToMaxRecords(settings.historyMaxRecords)
            }
        } else {
            val original = localStorage.historyItemsFlow.first()
            var updated = original
            if (settings.historyRetentionDays > 0) {
                val cutoff = nowEpochMs - settings.historyRetentionDays.toLong() * 86_400_000L
                updated = updated.filter {
                    it.createdAtEpochMs >= cutoff || (keepFavoritesOnAgeCleanup && it.isFavorite)
                }
            }
            if (settings.historyMaxRecords > 0 && updated.size > settings.historyMaxRecords) {
                updated = updated.sortedByDescending { it.createdAtEpochMs }.take(settings.historyMaxRecords)
            }
            deletedCount = (original.size - updated.size).coerceAtLeast(0)
            if (deletedCount > 0) {
                localStorage.saveHistoryItems(updated)
            }
        }
        return deletedCount
    }

    private suspend fun enforceCapacityAndRetentionIfEnabled(settings: AppSettings) {
        val dao = historyDao ?: return
        if (settings.historyAutoCleanup && settings.historyRetentionDays > 0) {
            val cutoff = System.currentTimeMillis() - settings.historyRetentionDays.toLong() * 86_400_000L
            dao.deleteNonFavoriteOlderThan(cutoff)
        }
        if (settings.historyMaxRecords > 0) {
            dao.trimToMaxRecords(settings.historyMaxRecords)
        }
    }

    // --- Backup & Restore ---

    suspend fun getAllHistoryAndFoldersForExport(): Pair<List<ScanHistoryItem>, List<HistoryFolder>> {
        ensureLegacyMigrated()
        val items = if (historyDao != null) {
            historyDao.getAllSnapshot().map { it.toModel() }
        } else {
            localStorage.historyItemsFlow.first()
        }
        val folderList = if (folderDao != null) {
            folderDao.getAllFoldersOnce().map { it.toModel() }
        } else {
            foldersFallbackFlow.value
        }
        return items to folderList
    }

    suspend fun previewBackupJson(rawJson: String): HistoryBackupParseOutcome {
        ensureLegacyMigrated()
        val existingItemIds = if (historyDao != null) {
            historyDao.getAllIds().toSet()
        } else {
            localStorage.historyItemsFlow.first().map { it.id }.toSet()
        }
        val existingFolderIds = if (folderDao != null) {
            folderDao.getAllFoldersOnce().map { it.id }.toSet()
        } else {
            foldersFallbackFlow.value.map { it.id }.toSet()
        }
        return HistoryBackupService.parseBackupForPreview(
            rawJson = rawJson,
            existingItemIds = existingItemIds,
            existingFolderIds = existingFolderIds,
        )
    }

    suspend fun restoreBackupJson(
        rawJson: String,
        strategy: BackupConflictStrategy,
    ): Result<HistoryRestoreSummary> {
        ensureLegacyMigrated()
        val payload = HistoryBackupService.parseBackupPayload(rawJson).getOrElse {
            return Result.failure(it)
        }

        val (existingItems, existingFolders) = getAllHistoryAndFoldersForExport()
        val existingItemsById = existingItems.associateBy { it.id }
        val existingFoldersById = existingFolders.associateBy { it.id }

        val (foldersToUpsert, itemsToUpsert, counts) = HistoryBackupService.resolveRestorePlan(
            payload = payload,
            existingItemsById = existingItemsById,
            existingFoldersById = existingFoldersById,
            strategy = strategy,
        )

        if (database != null) {
            database.restoreBackupAtomically(
                folders = foldersToUpsert.map { it.toEntity() },
                items = itemsToUpsert.map { it.toEntity() },
            )
        } else if (historyDao != null && folderDao != null) {
            if (foldersToUpsert.isNotEmpty()) folderDao.upsertAll(foldersToUpsert.map { it.toEntity() })
            if (itemsToUpsert.isNotEmpty()) historyDao.upsertAll(itemsToUpsert.map { it.toEntity() })
        } else {
            val mergedFolders = (existingFoldersById + foldersToUpsert.associateBy { it.id })
                .values
                .sortedBy { it.name.lowercase() }
            foldersFallbackFlow.value = mergedFolders

            val mergedItems = (existingItemsById + itemsToUpsert.associateBy { it.id })
                .values
                .sortedByDescending { it.createdAtEpochMs }
            localStorage.saveHistoryItems(mergedItems)
        }

        val (addedNew, skipped, updatedExisting) = counts
        val overwrittenCount = if (strategy == BackupConflictStrategy.OVERWRITE) updatedExisting else 0
        val mergedCount = if (strategy == BackupConflictStrategy.MERGE) updatedExisting else 0

        return Result.success(
            HistoryRestoreSummary(
                restoredItems = addedNew,
                skippedItems = skipped,
                overwrittenItems = overwrittenCount,
                mergedItems = mergedCount,
                restoredFolders = foldersToUpsert.size,
            )
        )
    }

    suspend fun resetLocalPreferences() {
        if (historyDao != null) {
            historyDao.deleteAll()
        }
        if (folderDao != null) {
            folderDao.deleteAll()
        }
        foldersFallbackFlow.value = emptyList()
        localStorage.clearAll()
    }

    private fun applyInMemoryQuery(all: List<ScanHistoryItem>, query: HistoryQuery): List<ScanHistoryItem> {
        val search = query.searchQuery.trim().lowercase()
        val now = query.referenceNowEpochMs
        val dayMs = 86_400_000L

        val filtered = all.filter { item ->
            val matchSearch = search.isEmpty() ||
                item.content.lowercase().contains(search) ||
                item.notes.lowercase().contains(search) ||
                item.categoryLabel.lowercase().contains(search)

            val matchType = if (query.specificFormat != null) {
                item.detailedFormat == query.specificFormat
            } else {
                when (query.typeFilter) {
                    HistoryTypeFilter.ALL -> true
                    HistoryTypeFilter.QR_ONLY -> item.format == CodeFormat.QR_CODE
                    HistoryTypeFilter.BARCODE_ONLY -> item.format == CodeFormat.BARCODE
                }
            }

            val matchSource = when (query.sourceFilter) {
                HistorySourceFilter.ALL -> true
                HistorySourceFilter.CAMERA -> item.source == HistorySource.CAMERA
                HistorySourceFilter.GALLERY -> item.source == HistorySource.GALLERY
                HistorySourceFilter.CONTINUOUS -> item.source == HistorySource.CONTINUOUS
                HistorySourceFilter.BATCH ->
                    item.source == HistorySource.BATCH_CAMERA || item.source == HistorySource.BATCH_IMAGE
            }

            val matchDate = when (query.dateRange) {
                HistoryDateRangeFilter.ALL_TIME -> true
                HistoryDateRangeFilter.TODAY -> item.createdAtEpochMs >= (now - dayMs)
                HistoryDateRangeFilter.LAST_7_DAYS -> item.createdAtEpochMs >= (now - 7L * dayMs)
                HistoryDateRangeFilter.LAST_30_DAYS -> item.createdAtEpochMs >= (now - 30L * dayMs)
            }

            val matchFavorite = !query.favoritesOnly || item.isFavorite

            val matchFolder = when (val f = query.folderFilter) {
                HistoryFolderFilter.All -> true
                HistoryFolderFilter.Unfiled -> item.folderId == null
                is HistoryFolderFilter.Folder -> item.folderId == f.folderId
            }

            matchSearch && matchType && matchSource && matchDate && matchFavorite && matchFolder
        }

        return when (query.sortOrder) {
            HistorySortOrder.NEWEST -> filtered.sortedByDescending { it.createdAtEpochMs }
            HistorySortOrder.OLDEST -> filtered.sortedBy { it.createdAtEpochMs }
            HistorySortOrder.ALPHA_ASC -> filtered.sortedBy { it.content.lowercase() }
            HistorySortOrder.ALPHA_DESC -> filtered.sortedByDescending { it.content.lowercase() }
        }
    }
}
