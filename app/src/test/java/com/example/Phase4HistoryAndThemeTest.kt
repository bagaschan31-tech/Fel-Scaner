package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.example.data.local.DataStoreLocalStorageService
import com.example.data.local.LocalStorageService
import com.example.data.local.db.FelScanDatabase
import com.example.data.local.db.FelScanMigrations
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.BackupConflictStrategy
import com.example.model.BatchDetectedItem
import com.example.model.BatchSourceType
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistoryBackupParseOutcome
import com.example.model.HistoryDateRangeFilter
import com.example.model.HistoryFolderFilter
import com.example.model.HistoryQuery
import com.example.model.HistorySortOrder
import com.example.model.HistorySource
import com.example.model.HistorySourceFilter
import com.example.model.HistoryTypeFilter
import com.example.model.LiquidGlassThemePreset
import com.example.model.RawCameraBarcodeDetection
import com.example.model.CameraFrameMeta
import com.example.model.ScanHistoryItem
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemeCustomizationSettings
import com.example.model.ThemeMode
import com.example.service.export.HistoryBackupService
import com.example.ui.components.BackupRestorePreviewDialog
import com.example.ui.components.ThemeCustomizationSection
import com.example.ui.screens.HistoryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.extractSafeHttpUrl
import com.example.ui.theme.FelScanTheme
import com.example.ui.theme.LiquidGlassThemeEngine
import com.example.ui.theme.MotionConfig
import com.example.util.Constants
import com.example.viewmodel.FelScanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private class Phase4InMemoryStorage : LocalStorageService {
    private val settingsFlow = MutableStateFlow(AppSettings())
    private val themeFlow = MutableStateFlow(ThemeMode.LIGHT)
    private val historyFlow = MutableStateFlow<List<ScanHistoryItem>>(emptyList())
    private var migrated = false

    override val themeModeFlow: Flow<ThemeMode> = themeFlow
    override val appSettingsFlow: Flow<AppSettings> = settingsFlow
    override val historyItemsFlow: Flow<List<ScanHistoryItem>> = historyFlow

    override suspend fun saveThemeMode(mode: ThemeMode) {
        themeFlow.value = mode
        settingsFlow.value = settingsFlow.value.copy(themeMode = mode)
    }

    override suspend fun saveAppSettings(settings: AppSettings) {
        settingsFlow.value = settings
        themeFlow.value = settings.themeMode
    }

    override suspend fun saveHistoryItems(items: List<ScanHistoryItem>) {
        historyFlow.value = items
    }

    override suspend fun clearAll() {
        settingsFlow.value = AppSettings()
        themeFlow.value = ThemeMode.LIGHT
        historyFlow.value = emptyList()
        migrated = false
    }

    override suspend fun isLegacyHistoryMigrated(): Boolean = migrated

    override suspend fun markLegacyHistoryMigrated() {
        migrated = true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4HistoryAndThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var appContext: Context
    private lateinit var db: FelScanDatabase
    private lateinit var storage: Phase4InMemoryStorage
    private lateinit var repository: FelScanRepository
    private var clockMs = 1_750_000_000_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        appContext = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(appContext, FelScanDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        storage = Phase4InMemoryStorage()
        repository = FelScanRepository(localStorage = storage, database = db)
        clockMs = 1_750_000_000_000L
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun createViewModel(repo: FelScanRepository = repository): FelScanViewModel = FelScanViewModel(
        repository = repo,
        timeProviderMs = { clockMs },
        processingDispatcher = testDispatcher,
        ioDispatcher = testDispatcher,
    )

    private fun makeHistoryItem(
        id: String,
        content: String,
        format: DetectedBarcodeFormat = DetectedBarcodeFormat.QR_CODE,
        source: HistorySource = HistorySource.CAMERA,
        createdAtMs: Long = clockMs,
        isFavorite: Boolean = false,
        folderId: String? = null,
        notes: String = "",
        sessionId: String? = null,
    ) = ScanHistoryItem(
        id = id,
        content = content,
        format = format.codeFormat,
        categoryLabel = format.displayName,
        createdAtEpochMs = createdAtMs,
        formattedTime = "30 Des 2026, 10:00",
        fieldCount = 0,
        parsingSummary = "Raw teks",
        detailedFormat = format,
        source = source,
        sessionId = sessionId,
        isFavorite = isFavorite,
        folderId = folderId,
        notes = notes,
    )

    // =========================================================
    // HISTORY TESTS (1 - 16)
    // =========================================================

    // Test 1: Normal single scan saved to Room history with detailed metadata
    @Test
    fun `01 normal single scan saved to Room history with detailed metadata`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.onCodeDetected(
            ScanResult(
                id = "single_1",
                rawValue = "0089912345678",
                format = DetectedBarcodeFormat.EAN_13,
                source = ScanSource.CAMERA,
                timestampEpochMs = clockMs,
                formattedTime = "30 Des 2026, 10:00",
            )
        )
        advanceUntilIdle()

        val saved = repository.getHistoryItemById("single_1")
        assertNotNull(saved)
        assertEquals("0089912345678", saved!!.content)
        assertEquals(DetectedBarcodeFormat.EAN_13, saved.detailedFormat)
        assertEquals(HistorySource.CAMERA, saved.source)
        assertEquals(CodeFormat.BARCODE, saved.format)
    }

    // Test 2: Continuous scan session saved to Room history preserving sessionId & source
    @Test
    fun `02 continuous scan session saves items to Room history with sessionId`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        vm.onCodeDetected(
            ScanResult(
                id = "cs_item_1",
                rawValue = "https://felscan.app/c/1",
                format = DetectedBarcodeFormat.QR_CODE,
                source = ScanSource.CAMERA,
                timestampEpochMs = clockMs,
                formattedTime = "30 Des 2026, 10:01",
            )
        )
        clockMs += 500L
        vm.onCodeDetected(
            ScanResult(
                id = "cs_item_2",
                rawValue = "SKU-CONT-2",
                format = DetectedBarcodeFormat.CODE_128,
                source = ScanSource.CAMERA,
                timestampEpochMs = clockMs,
                formattedTime = "30 Des 2026, 10:02",
            )
        )
        vm.finishContinuousSession()
        val expectedSessionId = vm.scannerState.value.continuousSession.sessionId
        vm.saveContinuousSessionToHistory()
        advanceUntilIdle()

        val item1 = repository.getHistoryItemById("cs_item_1")
        val item2 = repository.getHistoryItemById("cs_item_2")
        assertNotNull(item1)
        assertNotNull(item2)
        assertEquals(HistorySource.CONTINUOUS, item1!!.source)
        assertEquals(expectedSessionId, item1.sessionId)
        assertEquals(DetectedBarcodeFormat.CODE_128, item2!!.detailedFormat)
    }

    // Test 3: Batch scan items saved to Room history preserving batchId & source
    @Test
    fun `03 batch scan saves items to Room history with batch source and sessionId`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(true)
        vm.startBatchCameraSession()
        val batchId = vm.scannerState.value.batchScanner.batchId
        vm.onBatchFrameDetected(
            detections = listOf(
                RawCameraBarcodeDetection("BATCH-QR-1", DetectedBarcodeFormat.QR_CODE, null, clockMs),
                RawCameraBarcodeDetection("00991234", DetectedBarcodeFormat.EAN_8, null, clockMs),
            ),
            frameMeta = CameraFrameMeta(720, 1280, 0),
        )
        vm.saveBatchResultsToHistory()
        advanceUntilIdle()

        val all = repository.historyItems.first()
        assertEquals(2, all.size)
        assertTrue(all.all { it.source == HistorySource.BATCH_CAMERA && it.sessionId == batchId })
    }

    // Test 4: Search by content and notes
    @Test
    fun `04 search matches content and personal notes case-insensitively`() = runTest(testDispatcher) {
        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("s1", "https://gudang-utara.example/rak-1", notes = "Paket prioritas"),
                makeHistoryItem("s2", "8991234567890", DetectedBarcodeFormat.EAN_13, notes = "Stok minuman"),
                makeHistoryItem("s3", "INVOICE-9921", DetectedBarcodeFormat.CODE_128, notes = "Arsip keuangan"),
            )
        )

        val byContent = repository.observeHistoryPaged(HistoryQuery(searchQuery = "gudang")).first()
        assertEquals(1, byContent.totalMatchingCount)
        assertEquals("s1", byContent.items.first().id)

        val byNotes = repository.observeHistoryPaged(HistoryQuery(searchQuery = "minuman")).first()
        assertEquals(1, byNotes.totalMatchingCount)
        assertEquals("s2", byNotes.items.first().id)
    }

    // Test 5: Combined filters by type, specific format, source, date range, favorite, and folder
    @Test
    fun `05 combined filters accurately narrow Room SQL query results`() = runTest(testDispatcher) {
        val folder = repository.createFolder("Logistik", 0xFF174D3D.toInt(), id = "fld_log", createdAtEpochMs = clockMs)
        val dayMs = 86_400_000L
        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("f1", "LOG-1", DetectedBarcodeFormat.CODE_128, HistorySource.CONTINUOUS, clockMs - 2 * dayMs, isFavorite = true, folderId = folder.id),
                makeHistoryItem("f2", "LOG-2", DetectedBarcodeFormat.CODE_128, HistorySource.CAMERA, clockMs - 2 * dayMs, isFavorite = true, folderId = folder.id),
                makeHistoryItem("f3", "LOG-OLD", DetectedBarcodeFormat.CODE_128, HistorySource.CONTINUOUS, clockMs - 45 * dayMs, isFavorite = true, folderId = folder.id),
                makeHistoryItem("f4", "QR-FAV", DetectedBarcodeFormat.QR_CODE, HistorySource.CONTINUOUS, clockMs - dayMs, isFavorite = true, folderId = folder.id),
                makeHistoryItem("f5", "LOG-UNFAV", DetectedBarcodeFormat.CODE_128, HistorySource.CONTINUOUS, clockMs - dayMs, isFavorite = false, folderId = folder.id),
            )
        )

        val query = HistoryQuery(
            typeFilter = HistoryTypeFilter.BARCODE_ONLY,
            specificFormat = DetectedBarcodeFormat.CODE_128,
            sourceFilter = HistorySourceFilter.CONTINUOUS,
            dateRange = HistoryDateRangeFilter.LAST_7_DAYS,
            favoritesOnly = true,
            folderFilter = HistoryFolderFilter.Folder(folder.id),
            referenceNowEpochMs = clockMs,
        )
        val result = repository.observeHistoryPaged(query).first()
        assertEquals(1, result.totalMatchingCount)
        assertEquals("f1", result.items.first().id)
    }

    // Test 6: Sort modes (newest, oldest, alphabetical A-Z, Z-A)
    @Test
    fun `06 sort modes order results by newest, oldest, alpha asc, and alpha desc`() = runTest(testDispatcher) {
        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("a1", "Charlie", createdAtMs = 200L),
                makeHistoryItem("a2", "Alpha", createdAtMs = 300L),
                makeHistoryItem("a3", "Bravo", createdAtMs = 100L),
            )
        )

        assertEquals(
            listOf("a2", "a1", "a3"),
            repository.observeHistoryPaged(HistoryQuery(sortOrder = HistorySortOrder.NEWEST)).first().items.map { it.id },
        )
        assertEquals(
            listOf("a3", "a1", "a2"),
            repository.observeHistoryPaged(HistoryQuery(sortOrder = HistorySortOrder.OLDEST)).first().items.map { it.id },
        )
        assertEquals(
            listOf("a2", "a3", "a1"),
            repository.observeHistoryPaged(HistoryQuery(sortOrder = HistorySortOrder.ALPHA_ASC)).first().items.map { it.id },
        )
        assertEquals(
            listOf("a1", "a3", "a2"),
            repository.observeHistoryPaged(HistoryQuery(sortOrder = HistorySortOrder.ALPHA_DESC)).first().items.map { it.id },
        )
    }

    // Test 7: Create, rename, and delete folder (both move-to-unfiled and delete-items)
    @Test
    fun `07 folder CRUD supports rename, safe move-to-unfiled delete, and cascade delete`() = runTest(testDispatcher) {
        val fKeep = repository.createFolder("Arsip", 0xFF174D3D.toInt(), id = "fld_keep", createdAtEpochMs = clockMs)
        val fDrop = repository.createFolder("Sementara", 0xFF0D4E7A.toInt(), id = "fld_drop", createdAtEpochMs = clockMs)
        repository.renameFolder(fKeep.id, "Arsip Utama")
        assertEquals("Arsip Utama", repository.folders.first().first { it.id == fKeep.id }.name)

        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("k1", "KEEP-1", folderId = fKeep.id),
                makeHistoryItem("d1", "DROP-1", folderId = fDrop.id),
            )
        )

        // Delete folder while preserving items -> items become Unfiled (folderId == null)
        repository.deleteFolder(fKeep.id, deleteContainedItems = false)
        val keptItem = repository.getHistoryItemById("k1")
        assertNotNull(keptItem)
        assertNull(keptItem!!.folderId)
        assertTrue(repository.folders.first().none { it.id == fKeep.id })

        // Delete folder AND contained items -> items removed atomically
        repository.deleteFolder(fDrop.id, deleteContainedItems = true)
        assertNull(repository.getHistoryItemById("d1"))
        assertTrue(repository.folders.first().none { it.id == fDrop.id })
    }

    // Test 8: Move single item and bulk move items to a folder
    @Test
    fun `08 move single and bulk selected items into folder via ViewModel`() = runTest(testDispatcher) {
        val target = repository.createFolder("Kantor", 0xFF174D3D.toInt(), id = "fld_office", createdAtEpochMs = clockMs)
        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("m1", "M-1"),
                makeHistoryItem("m2", "M-2"),
                makeHistoryItem("m3", "M-3"),
            )
        )
        val vm = createViewModel()
        vm.moveHistoryItemToFolder("m1", target.id)
        advanceUntilIdle()
        assertEquals(target.id, repository.getHistoryItemById("m1")?.folderId)

        vm.enterHistorySelectionMode("m2")
        vm.toggleHistorySelection("m3")
        vm.bulkMoveSelectedHistoryToFolder(target.id)
        advanceUntilIdle()

        assertEquals(target.id, repository.getHistoryItemById("m2")?.folderId)
        assertEquals(target.id, repository.getHistoryItemById("m3")?.folderId)
        assertFalse(vm.isHistorySelectionMode.value)
        assertTrue(vm.selectedHistoryIds.value.isEmpty())
    }

    // Test 9: Toggle favorites single and bulk
    @Test
    fun `09 toggle favorites single and bulk updates Room state cleanly`() = runTest(testDispatcher) {
        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("fav1", "FAV-1", isFavorite = false),
                makeHistoryItem("fav2", "FAV-2", isFavorite = false),
            )
        )
        val vm = createViewModel()
        vm.toggleHistoryFavorite("fav1")
        advanceUntilIdle()
        assertTrue(repository.getHistoryItemById("fav1")!!.isFavorite)

        vm.enterHistorySelectionMode("fav1")
        vm.toggleHistorySelection("fav2")
        vm.bulkSetSelectedHistoryFavorite(true)
        advanceUntilIdle()
        assertTrue(repository.getHistoryItemById("fav1")!!.isFavorite)
        assertTrue(repository.getHistoryItemById("fav2")!!.isFavorite)

        vm.toggleHistoryFavorite("fav1")
        advanceUntilIdle()
        assertFalse(repository.getHistoryItemById("fav1")!!.isFavorite)
    }

    // Test 10: Bulk delete selected items cleanly
    @Test
    fun `10 bulk delete removes selected items and preserves unselected items`() = runTest(testDispatcher) {
        repository.addHistoryRecords(
            listOf(
                makeHistoryItem("del1", "DEL-1"),
                makeHistoryItem("del2", "DEL-2"),
                makeHistoryItem("keep3", "KEEP-3"),
            )
        )
        val vm = createViewModel()
        vm.enterHistorySelectionMode("del1")
        vm.toggleHistorySelection("del2")
        vm.requestDeleteSelectedHistory()
        val dialog = vm.confirmDialog.value
        assertNotNull(dialog)
        dialog!!.onConfirm()
        vm.dismissConfirmDialog()
        advanceUntilIdle()

        assertNull(repository.getHistoryItemById("del1"))
        assertNull(repository.getHistoryItemById("del2"))
        assertNotNull(repository.getHistoryItemById("keep3"))
    }

    // Test 11: Pagination over 250+ records via Room SQL LIMIT/OFFSET
    @Test
    fun `11 pagination over 250 records loads incremental pages via SQL without truncating total`() = runTest(testDispatcher) {
        val batch = (1..250).map { i ->
            makeHistoryItem(
                id = "pg_$i",
                content = "ITEM-${i.toString().padStart(3, '0')}",
                createdAtMs = clockMs + i * 10L,
            )
        }
        repository.addHistoryRecords(batch)

        val page1 = repository.observeHistoryPaged(HistoryQuery(loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE)).first()
        assertEquals(250, page1.totalMatchingCount)
        assertEquals(Constants.DEFAULT_HISTORY_PAGE_SIZE, page1.items.size)
        assertTrue(page1.hasMore)
        assertEquals("ITEM-250", page1.items.first().content)

        val page2Offset = repository.getHistoryPageOnce(HistoryQuery(), limit = 30, offset = 30)
        assertEquals(30, page2Offset.size)
        assertEquals("ITEM-220", page2Offset.first().content)

        val vm = createViewModel()
        val vmPageInitial = vm.historyPaged.first { it.totalMatchingCount == 250 }
        assertEquals(30, vmPageInitial.items.size)
        vm.loadMoreHistory()
        val vmPageExpanded = vm.historyPaged.first { it.items.size == 60 }
        assertEquals(60, vmPageExpanded.items.size)
        assertEquals(250, vmPageExpanded.totalMatchingCount)
    }

    // Test 12: Export history & folders to valid JSON, CSV, and TXT
    @Test
    fun `12 export history and folders generates valid JSON schema, CSV, and TXT`() = runTest(testDispatcher) {
        val folder = repository.createFolder("Inventaris", 0xFF0D4E7A.toInt(), id = "fld_inv", createdAtEpochMs = clockMs)
        val item = makeHistoryItem(
            id = "exp_1",
            content = "https://felscan.app/doc?a=1",
            format = DetectedBarcodeFormat.QR_CODE,
            source = HistorySource.GALLERY,
            isFavorite = true,
            folderId = folder.id,
            notes = "Cek stok, \"rak A\"",
            sessionId = "sess_9",
        )
        repository.addHistoryRecord(item)

        val (items, folders) = repository.getAllHistoryAndFoldersForExport()
        val jsonText = HistoryBackupService.exportHistoryJson(items, folders, clockMs)
        val parsedJson = JSONObject(jsonText)
        assertEquals("FelScan", parsedJson.getString("app"))
        assertEquals(1, parsedJson.getInt("totalItems"))
        assertEquals(1, parsedJson.getInt("totalFolders"))
        assertEquals("exp_1", parsedJson.getJSONArray("items").getJSONObject(0).getString("id"))

        val csv = HistoryBackupService.exportHistoryCsv(items, folders)
        assertTrue(csv.contains("Inventaris"))
        assertTrue(csv.contains("\"Cek stok, \"\"rak A\"\"\""))

        val txt = HistoryBackupService.exportHistoryTxt(items, folders)
        assertTrue(txt.contains("FelScan - Riwayat Scan Export"))
        assertTrue(txt.contains("Folder: Inventaris"))
    }

    // Test 13: Restore JSON backup preview & conflict strategies (SKIP_DUPLICATES, OVERWRITE, MERGE)
    @Test
    fun `13 restore JSON backup resolves SKIP_DUPLICATES, OVERWRITE, and MERGE atomically`() = runTest(testDispatcher) {
        val localExisting = makeHistoryItem(
            id = "shared_1",
            content = "CONTENT-SHARED",
            isFavorite = false,
            notes = "Catatan lokal",
        )
        repository.addHistoryRecord(localExisting)

        val backupFolder = listOf(com.example.model.HistoryFolder("fld_bkp", "Backup Folder", 0xFF174D3D.toInt(), clockMs))
        val backupItems = listOf(
            makeHistoryItem("shared_1", "CONTENT-SHARED-UPDATED", isFavorite = true, folderId = "fld_bkp", notes = "Catatan backup"),
            makeHistoryItem("new_2", "NEW-BACKUP-CODE", DetectedBarcodeFormat.EAN_13, folderId = "fld_bkp"),
        )
        val json = HistoryBackupService.exportHistoryJson(backupItems, backupFolder, clockMs)

        val previewOutcome = repository.previewBackupJson(json)
        assertTrue(previewOutcome is HistoryBackupParseOutcome.Valid)
        val preview = (previewOutcome as HistoryBackupParseOutcome.Valid).preview
        assertEquals(1, preview.newItemsCount)
        assertEquals(1, preview.duplicateItemsCount)
        assertEquals(1, preview.newFoldersCount)

        // 1) SKIP_DUPLICATES keeps local shared_1 and adds new_2
        val skipSummary = repository.restoreBackupJson(json, BackupConflictStrategy.SKIP_DUPLICATES).getOrThrow()
        assertEquals(1, skipSummary.restoredItems)
        assertEquals(1, skipSummary.skippedItems)
        assertEquals("Catatan lokal", repository.getHistoryItemById("shared_1")?.notes)
        assertNotNull(repository.getHistoryItemById("new_2"))

        // 2) MERGE combines favorite + folder + notes (both shared_1 and new_2 now exist locally)
        val mergeSummary = repository.restoreBackupJson(json, BackupConflictStrategy.MERGE).getOrThrow()
        assertEquals(2, mergeSummary.mergedItems)
        val merged = repository.getHistoryItemById("shared_1")!!
        assertTrue(merged.isFavorite)
        assertEquals("fld_bkp", merged.folderId)
        assertTrue(merged.notes.contains("Catatan lokal") && merged.notes.contains("Catatan backup"))

        // 3) OVERWRITE replaces local shared_1 and new_2 content with backup version
        val overwriteSummary = repository.restoreBackupJson(json, BackupConflictStrategy.OVERWRITE).getOrThrow()
        assertEquals(2, overwriteSummary.overwrittenItems)
        assertEquals("CONTENT-SHARED-UPDATED", repository.getHistoryItemById("shared_1")?.content)
    }

    // Test 14: Corrupted / malformed / wrong-app JSON backup rejected safely
    @Test
    fun `14 corrupted or foreign JSON backup is rejected without altering existing data`() = runTest(testDispatcher) {
        repository.addHistoryRecord(makeHistoryItem("safe_1", "DO-NOT-TOUCH"))

        val malformed = HistoryBackupService.parseBackupForPreview("{broken json", emptySet(), emptySet())
        assertTrue(malformed is HistoryBackupParseOutcome.Invalid)

        val emptyBackup = HistoryBackupService.parseBackupForPreview("   ", emptySet(), emptySet())
        assertTrue(emptyBackup is HistoryBackupParseOutcome.Invalid)

        val wrongApp = HistoryBackupService.parseBackupForPreview(
            """{"app":"OtherScanner","schemaVersion":1,"items":[]}""",
            emptySet(),
            emptySet(),
        )
        assertTrue(wrongApp is HistoryBackupParseOutcome.Invalid)

        val vm = createViewModel()
        vm.prepareBackupRestoreFromJson("{invalid_payload")
        assertNull(vm.backupPreviewState.value)
        assertNotNull(vm.toastMessage.value)
        assertNotNull(repository.getHistoryItemById("safe_1"))
    }

    // Test 15: Room database MIGRATION_1_2 preserves existing v1 rows and adds v2 columns/tables/indices
    @Test
    fun `15 Room MIGRATION_1_2 preserves version 1 records and adds Phase 4 schema`() {
        val dbName = "felscan_migration_test_${System.nanoTime()}.db"
        appContext.deleteDatabase(dbName)

        // Create authentic SQLite version-1 table and insert legacy record
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(appContext)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `history_items` (
                                    `id` TEXT NOT NULL,
                                    `content` TEXT NOT NULL,
                                    `format` TEXT NOT NULL,
                                    `category_label` TEXT NOT NULL,
                                    `created_at_epoch_ms` INTEGER NOT NULL,
                                    `formatted_time` TEXT NOT NULL,
                                    `field_count` INTEGER NOT NULL,
                                    `parsing_summary` TEXT NOT NULL,
                                    PRIMARY KEY(`id`)
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `history_items` (`id`, `content`, `format`, `category_label`, `created_at_epoch_ms`, `formatted_time`, `field_count`, `parsing_summary`)
                                VALUES ('v1_row_1', '008991234', 'BARCODE', 'EAN-13', 1700000000000, '01 Jan 2026', 0, 'Barcode')
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        // Open same SQLite file through Room v2 with MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(appContext, FelScanDatabase::class.java, dbName)
            .addMigrations(FelScanMigrations.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val loaded = migratedDb.historyDao().getById("v1_row_1")
            assertNotNull(loaded)
            assertEquals("008991234", loaded!!.content)
            assertEquals(false, loaded.isFavorite)
            assertEquals("", loaded.notes)

            migratedDb.folderDao().upsert(
                com.example.data.local.db.FolderEntity("fld_m1", "Migrated Folder", 0xFF174D3D.toInt(), 100L)
            )
            assertEquals(1, migratedDb.folderDao().getAllFoldersOnce().size)
        }
        migratedDb.close()
        appContext.deleteDatabase(dbName)
    }

    // Test 16: Legacy DataStore items migrate into Room once without loss + retention policy cleanup
    @Test
    fun `16 legacy DataStore history migrates into Room automatically and retention cleanup respects favorites`() = runTest(testDispatcher) {
        val legacyItem1 = makeHistoryItem("leg_1", "LEGACY-QR-1", createdAtMs = clockMs - 40L * 86_400_000L, isFavorite = true)
        val legacyItem2 = makeHistoryItem("leg_2", "LEGACY-QR-2", createdAtMs = clockMs - 40L * 86_400_000L, isFavorite = false)
        storage.saveHistoryItems(listOf(legacyItem1, legacyItem2))

        repository.ensureLegacyMigrated()
        assertEquals(2, repository.getAllHistoryAndFoldersForExport().first.size)

        // Retention age cleanup removes non-favorite 40-day-old record while keeping favorite
        val removed = repository.applyRetentionPolicy(
            settings = AppSettings(historyRetentionDays = 30, historyMaxRecords = 0, historyAutoCleanup = true),
            nowEpochMs = clockMs,
            keepFavoritesOnAgeCleanup = true,
        )
        assertEquals(1, removed)
        assertNotNull(repository.getHistoryItemById("leg_1"))
        assertNull(repository.getHistoryItemById("leg_2"))
    }

    // =========================================================
    // THEME TESTS (17 - 26)
    // =========================================================

    // Test 17: Switch Light Glass -> Dark Glass
    @Test
    fun `17 switch Light Glass to Dark Glass updates theme settings and dark tokens`() = runTest(testDispatcher) {
        val vm = createViewModel()
        assertEquals(LiquidGlassThemePreset.LIGHT_GLASS, vm.themeCustomization.value.preset)
        assertFalse(vm.themeCustomization.value.isDark)

        vm.selectThemePreset(LiquidGlassThemePreset.DARK_GLASS)
        advanceUntilIdle()

        val updated = vm.themeCustomization.first { it.preset == LiquidGlassThemePreset.DARK_GLASS }
        assertTrue(updated.isDark)
        assertEquals(ThemeMode.DARK, vm.themeMode.value)
        val resolved = LiquidGlassThemeEngine.resolve(updated)
        assertTrue(resolved.glassTokens.isDark)
        assertEquals(Color(0xFF102B3F), resolved.glassTokens.backdropTop)
    }

    // Test 18: Apply Emerald Glass preset
    @Test
    fun `18 apply Emerald Glass preset resolves emerald palette cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectThemePreset(LiquidGlassThemePreset.EMERALD_GLASS)
        advanceUntilIdle()

        val tc = vm.themeCustomization.first { it.preset == LiquidGlassThemePreset.EMERALD_GLASS }
        val resolved = LiquidGlassThemeEngine.resolve(tc)
        assertFalse(resolved.glassTokens.isDark)
        assertEquals(Color(0xFF0F5C44), resolved.colorScheme.primary)
        assertEquals(Color(0xFFEAF5F0), resolved.glassTokens.backdropTop)
    }

    // Test 19: Apply Lavender Glass preset
    @Test
    fun `19 apply Lavender Glass preset resolves lavender palette cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectThemePreset(LiquidGlassThemePreset.LAVENDER_GLASS)
        advanceUntilIdle()

        val tc = vm.themeCustomization.first { it.preset == LiquidGlassThemePreset.LAVENDER_GLASS }
        val resolved = LiquidGlassThemeEngine.resolve(tc)
        assertEquals(Color(0xFF5B3BA3), resolved.colorScheme.primary)
        assertEquals(Color(0xFFF3EFFC), resolved.glassTokens.backdropTop)
    }

    // Test 20: Apply Ocean Glass and Rose Glass presets
    @Test
    fun `20 apply Ocean Glass and Rose Glass presets resolve distinct color schemes`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectThemePreset(LiquidGlassThemePreset.OCEAN_GLASS)
        advanceUntilIdle()
        val ocean = LiquidGlassThemeEngine.resolve(vm.themeCustomization.first { it.preset == LiquidGlassThemePreset.OCEAN_GLASS })
        assertEquals(Color(0xFF0D4E7A), ocean.colorScheme.primary)

        vm.selectThemePreset(LiquidGlassThemePreset.ROSE_GLASS)
        advanceUntilIdle()
        val rose = LiquidGlassThemeEngine.resolve(vm.themeCustomization.first { it.preset == LiquidGlassThemePreset.ROSE_GLASS })
        assertEquals(Color(0xFF9F2852), rose.colorScheme.primary)
    }

    // Test 21: Custom primary, accent, and background colors override preset with safe contrast
    @Test
    fun `21 custom primary accent and background colors override preset cleanly`() {
        val customPrimary = 0xFF3730A3.toInt()
        val customAccent = 0xFFD97706.toInt()
        val customDarkBg = 0xFF0F172A.toInt()

        val resolved = LiquidGlassThemeEngine.resolve(
            ThemeCustomizationSettings(
                preset = LiquidGlassThemePreset.LIGHT_GLASS,
                appearanceMode = ThemeAppearanceMode.LIGHT,
                customPrimaryColorArgb = customPrimary,
                customAccentColorArgb = customAccent,
                customBackgroundColorArgb = customDarkBg,
            )
        )
        assertEquals(Color(customPrimary), resolved.colorScheme.primary)
        assertEquals(Color(customAccent), resolved.colorScheme.tertiary)
        assertEquals(Color(customDarkBg), resolved.glassTokens.backdropTop)
        // Dark background luminance auto-adapts dark surface tokens for readability
        assertTrue(resolved.glassTokens.isDark)
    }

    // Test 22: Transparency slider adjusts glass card & navbar alpha
    @Test
    fun `22 transparency slider adjusts glass card and navbar alpha within safe bounds`() {
        val lowAlpha = LiquidGlassThemeEngine.resolve(ThemeCustomizationSettings(glassAlpha = 0.42f))
        val highAlpha = LiquidGlassThemeEngine.resolve(ThemeCustomizationSettings(glassAlpha = 0.92f))

        assertEquals(0.42f, lowAlpha.glassTokens.glassAlpha, 0.001f)
        assertEquals(0.92f, highAlpha.glassTokens.glassAlpha, 0.001f)
        assertTrue(highAlpha.glassTokens.cardFill.alpha > lowAlpha.glassTokens.cardFill.alpha)
        assertTrue(highAlpha.glassTokens.navBarFill.alpha >= lowAlpha.glassTokens.navBarFill.alpha)
    }

    // Test 23: Blur intensity slider and corner radius adjust Liquid Glass tokens
    @Test
    fun `23 blur intensity slider and corner radius dynamically adjust GlassTokens and Shapes`() {
        val crisp = LiquidGlassThemeEngine.resolve(ThemeCustomizationSettings(blurIntensity = 0f, cornerRadiusDp = 12f))
        val frosted = LiquidGlassThemeEngine.resolve(ThemeCustomizationSettings(blurIntensity = 1f, cornerRadiusDp = 30f))

        assertEquals(0.dp, crisp.glassTokens.blurRadiusDp)
        assertEquals(24.dp, frosted.glassTokens.blurRadiusDp)
        assertEquals(12.dp, crisp.glassTokens.cornerRadiusDp)
        assertEquals(30.dp, frosted.glassTokens.cornerRadiusDp)
    }

    // Test 24: Theme customization persists in DataStore across simulated app restart
    @Test
    fun `24 theme customization persists in DataStore across simulated restart`() = runBlocking {
        val storageFirst = DataStoreLocalStorageService(appContext)
        val repoFirst = FelScanRepository(localStorage = storageFirst)
        val custom = ThemeCustomizationSettings(
            preset = LiquidGlassThemePreset.LAVENDER_GLASS,
            appearanceMode = ThemeAppearanceMode.DARK,
            customPrimaryColorArgb = 0xFF6D28D9.toInt(),
            customAccentColorArgb = 0xFFA855F7.toInt(),
            glassAlpha = 0.64f,
            blurIntensity = 0.85f,
            cornerRadiusDp = 28f,
            textScale = 1.15f,
            animationsEnabled = true,
            reducedMotion = true,
        )
        repoFirst.updateAppSettings(
            AppSettings(
                themeMode = ThemeMode.DARK,
                themeCustomization = custom,
            )
        )

        // Simulate fresh repository instance reading the same DataStore after app restart
        val storageRestarted = DataStoreLocalStorageService(appContext)
        val repoRestarted = FelScanRepository(localStorage = storageRestarted)
        val restored = withTimeout(5_000L) {
            repoRestarted.appSettings.first {
                it.themeCustomization.preset == LiquidGlassThemePreset.LAVENDER_GLASS
            }
        }
        assertEquals(ThemeAppearanceMode.DARK, restored.themeCustomization.appearanceMode)
        assertEquals(0xFF6D28D9.toInt(), restored.themeCustomization.customPrimaryColorArgb)
        assertEquals(0.64f, restored.themeCustomization.glassAlpha, 0.001f)
        assertEquals(0.85f, restored.themeCustomization.blurIntensity, 0.001f)
        assertEquals(28f, restored.themeCustomization.cornerRadiusDp, 0.001f)
        assertEquals(1.15f, restored.themeCustomization.textScale, 0.001f)
        assertTrue(restored.themeCustomization.reducedMotion)
    }

    // Test 25: Reset Theme restores default Light Glass configuration
    @Test
    fun `25 resetThemeToDefault restores default Light Glass preset and sliders`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.updateThemeCustomization(
            ThemeCustomizationSettings(
                preset = LiquidGlassThemePreset.ROSE_GLASS,
                appearanceMode = ThemeAppearanceMode.DARK,
                customPrimaryColorArgb = 0xFFBE123C.toInt(),
                glassAlpha = 0.50f,
                blurIntensity = 0.90f,
                cornerRadiusDp = 30f,
                textScale = 1.20f,
                reducedMotion = true,
            )
        )
        advanceUntilIdle()
        assertEquals(LiquidGlassThemePreset.ROSE_GLASS, vm.themeCustomization.value.preset)

        vm.resetThemeToDefault()
        advanceUntilIdle()
        val reset = vm.themeCustomization.first { it.preset == LiquidGlassThemePreset.LIGHT_GLASS }
        assertEquals(ThemeCustomizationSettings(), reset)
        assertEquals(ThemeMode.LIGHT, vm.themeMode.value)
    }

    // Test 26: Compose UI renders Phase 4 screens smoothly across theme transitions & URL safety guard
    @Test
    fun `26 compose UI renders HistoryScreen, HistoryDetailScreen, BackupPreview, and ThemeSettings across presets`() {
        val sampleItem = makeHistoryItem(
            id = "ui_hist_1",
            content = "https://felscan.app/manual",
            format = DetectedBarcodeFormat.QR_CODE,
            source = HistorySource.CAMERA,
            isFavorite = true,
            notes = "Dokumen penting",
        )
        assertEquals("https://felscan.app/manual", extractSafeHttpUrl("https://felscan.app/manual"))
        assertNull(extractSafeHttpUrl("javascript:alert(1)"))
        assertNull(extractSafeHttpUrl("file:///etc/passwd"))
        assertEquals(0, MotionConfig(reducedMotion = true).duration(260))

        var selectedPreset: LiquidGlassThemePreset? = null
        var detailClicked = false
        var activeStage by mutableIntStateOf(0)
        var currentCustomization by mutableStateOf(
            ThemeCustomizationSettings(
                preset = LiquidGlassThemePreset.OCEAN_GLASS,
                appearanceMode = ThemeAppearanceMode.DARK,
                glassAlpha = 0.72f,
                cornerRadiusDp = 24f,
            )
        )

        composeRule.setContent {
            FelScanTheme(customization = currentCustomization) {
                when (activeStage) {
                    0 -> {
                        Column(modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                            ThemeCustomizationSection(
                                customization = currentCustomization,
                                onSelectPreset = {
                                    selectedPreset = it
                                    currentCustomization = currentCustomization.copy(preset = it)
                                },
                                onUpdateCustomization = { currentCustomization = it },
                                onResetTheme = {},
                            )
                        }
                    }
                    1 -> {
                        HistoryDetailScreen(
                            item = sampleItem,
                            folders = emptyList(),
                            contentPadding = PaddingValues(),
                            onCopyText = { _, _ -> },
                            onShareText = { _, _ -> },
                            onScanAgain = {},
                            onBack = {},
                        )
                    }
                    else -> {
                        HistoryScreen(
                            pagedResult = com.example.model.HistoryPagedResult(
                                items = listOf(sampleItem),
                                totalMatchingCount = 1,
                            ),
                            query = HistoryQuery(),
                            folders = emptyList(),
                            capacity = com.example.model.HistoryCapacity(count = 1, max = 0),
                            storageStats = com.example.model.HistoryStorageStats(totalRecords = 1, favoriteRecords = 1),
                            selectedIds = emptySet(),
                            isSelectionMode = false,
                            onSearchChange = {},
                            onTypeFilterChange = {},
                            onSpecificFormatChange = {},
                            onSourceFilterChange = {},
                            onDateRangeChange = {},
                            onToggleFavoritesOnly = {},
                            onFolderFilterChange = {},
                            onSortOrderChange = {},
                            onResetFilters = {},
                            onLoadMore = {},
                            onOpenDetail = { detailClicked = true },
                            onToggleFavorite = {},
                            onDeleteItem = {},
                            onEnterSelectionMode = {},
                            onToggleSelection = {},
                            onSelectAllVisible = {},
                            onClearSelection = {},
                            onBulkMoveToFolder = {},
                            onBulkSetFavorite = {},
                            onRequestDeleteSelected = {},
                            onCreateFolder = { _, _ -> },
                            onRenameFolder = { _, _ -> },
                            onDeleteFolder = { _, _ -> },
                            onRequestClearHistory = {},
                            onShowToast = { _, _ -> },
                            contentPadding = PaddingValues(),
                        )
                    }
                }
            }
        }

        // Stage 0: ThemeCustomizationSection live preview & preset click
        composeRule.onNodeWithTag("theme_live_preview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_list")
            .performScrollTo()
            .performScrollToNode(hasTestTag("theme_preset_emerald_glass"))
        composeRule.onNodeWithTag("theme_preset_emerald_glass").performClick()
        assertEquals(LiquidGlassThemePreset.EMERALD_GLASS, selectedPreset)

        // Stage 1: HistoryDetailScreen URL confirmation dialog gate & controls
        composeRule.runOnIdle {
            activeStage = 1
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_open_url_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Buka Tautan Eksternal?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_open_url_button").assertIsDisplayed()
        composeRule.onNodeWithText("Batal").performClick()

        // Stage 2: HistoryScreen rendered under Lavender Glass preset
        composeRule.runOnIdle {
            currentCustomization = ThemeCustomizationSettings(preset = LiquidGlassThemePreset.LAVENDER_GLASS)
            activeStage = 2
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("history_item_ui_hist_1").assertIsDisplayed().performClick()
        assertTrue(detailClicked)
    }
}
