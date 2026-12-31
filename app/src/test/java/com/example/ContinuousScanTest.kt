package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.data.local.LocalStorageService
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.CameraPermissionStatus
import com.example.model.ContinuousScanItem
import com.example.model.ContinuousSessionState
import com.example.model.ContinuousSessionStatus
import com.example.model.DetectedBarcodeFormat
import com.example.model.DuplicateCooldownPreset
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ScannerError
import com.example.model.ScannerUiState
import com.example.model.ThemeMode
import com.example.service.export.LocalFileExportService
import com.example.service.scanner.ContinuousDuplicateTracker
import com.example.service.scanner.SmartParserHook
import com.example.ui.components.scanner.ContinuousSessionSummarySheet
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.FelScanTheme
import com.example.viewmodel.FelScanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private class ContinuousFakeLocalStorage : LocalStorageService {
    private val settingsFlow = MutableStateFlow(AppSettings())
    private val themeFlow = MutableStateFlow(ThemeMode.LIGHT)
    private val historyFlow = MutableStateFlow<List<ScanHistoryItem>>(emptyList())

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
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContinuousScanTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var storage: ContinuousFakeLocalStorage
    private lateinit var repository: FelScanRepository
    private val hookCaptures = mutableListOf<ScanResult>()
    private var fakeClockMs = 100_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        storage = ContinuousFakeLocalStorage()
        repository = FelScanRepository(storage)
        hookCaptures.clear()
        fakeClockMs = 100_000L
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): FelScanViewModel = FelScanViewModel(
        repository = repository,
        smartParserHook = object : SmartParserHook {
            override fun onRawScanCaptured(result: ScanResult) {
                hookCaptures.add(result)
            }
        },
        timeProviderMs = { fakeClockMs },
    )

    private fun sampleScan(
        id: String,
        raw: String,
        format: DetectedBarcodeFormat = DetectedBarcodeFormat.QR_CODE,
    ) = ScanResult(
        id = id,
        rawValue = raw,
        format = format,
        source = ScanSource.CAMERA,
        timestampEpochMs = fakeClockMs,
        formattedTime = "30 Des 2026, 09:00",
    )

    // Scenario 1: Single QR detection in continuous mode
    @Test
    fun `scenario 01 single QR detection in continuous mode`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        vm.onCodeDetected(sampleScan("qr_1", "https://felscan.app/product/42", DetectedBarcodeFormat.QR_CODE))
        advanceUntilIdle()

        val session = vm.scannerState.value.continuousSession
        assertEquals(ContinuousSessionStatus.SCANNING, session.status)
        assertEquals(1, session.totalCount)
        assertEquals(1, session.qrCount)
        assertEquals(0, session.barcodeCount)
        assertEquals(1, session.items.first().sequenceNumber)
        assertEquals("https://felscan.app/product/42", session.items.first().rawValue)
    }

    // Scenario 2: Single barcode detection preserving leading zeros
    @Test
    fun `scenario 02 single barcode preserves leading zeros`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        vm.onCodeDetected(sampleScan("bc_1", "0001234567890", DetectedBarcodeFormat.EAN_13))
        advanceUntilIdle()

        val session = vm.scannerState.value.continuousSession
        assertEquals(1, session.totalCount)
        assertEquals(0, session.qrCount)
        assertEquals(1, session.barcodeCount)
        assertEquals("0001234567890", session.items.first().rawValue)
        assertEquals(DetectedBarcodeFormat.EAN_13, session.items.first().format)
    }

    // Scenario 3: Sequential 10 different codes
    @Test
    fun `scenario 03 sequential 10 different codes keep chronological order`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        for (i in 1..10) {
            fakeClockMs += 150L
            val format = if (i % 2 == 0) DetectedBarcodeFormat.CODE_128 else DetectedBarcodeFormat.QR_CODE
            vm.onCodeDetected(sampleScan("id_$i", "SKU-00$i", format))
        }
        advanceUntilIdle()

        val session = vm.scannerState.value.continuousSession
        assertEquals(10, session.totalCount)
        assertEquals(5, session.qrCount)
        assertEquals(5, session.barcodeCount)
        assertEquals((1..10).toList(), session.items.map { it.sequenceNumber })
        assertEquals("SKU-001", session.items.first().rawValue)
        assertEquals("SKU-0010", session.items.last().rawValue)
    }

    // Scenario 4: Sequential 50 different codes
    @Test
    fun `scenario 04 sequential 50 different codes all captured`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        for (i in 1..50) {
            fakeClockMs += 100L
            vm.onCodeDetected(sampleScan("seq_$i", "ITEM-$i", DetectedBarcodeFormat.CODE_128))
        }
        advanceUntilIdle()

        val session = vm.scannerState.value.continuousSession
        assertEquals(50, session.totalCount)
        assertEquals(50, session.items.last().sequenceNumber)
    }

    // Scenario 5: Same QR continuously visible across many frames (stationary suppression)
    @Test
    fun `scenario 05 same QR continuously visible in frames is never duplicated`() = runTest(testDispatcher) {
        val tracker = ContinuousDuplicateTracker(absentRearmMs = 800L)
        var now = 1_000L

        assertTrue(tracker.shouldAccept(DetectedBarcodeFormat.QR_CODE, "STATIC-QR", now, 2500L))
        // Simulate 40 frames spaced 300ms apart (12 seconds total, > cooldownMs, while still visible)
        for (frame in 1..40) {
            now += 300L
            assertFalse(
                "Frame $frame should be suppressed while code remains continuously visible",
                tracker.shouldAccept(DetectedBarcodeFormat.QR_CODE, "STATIC-QR", now, 2500L),
            )
        }
        assertEquals(1, tracker.trackedUniqueCount())
    }

    // Scenario 6: Deliberate re-scan after absence + cooldown, plus SESSION_UNIQUE mode
    @Test
    fun `scenario 06 same QR accepted again after leaving frame and cooldown, blocked in SESSION_UNIQUE`() =
        runTest(testDispatcher) {
            val tracker = ContinuousDuplicateTracker(absentRearmMs = 800L)
            var now = 1_000L

            assertTrue(tracker.shouldAccept(DetectedBarcodeFormat.QR_CODE, "BOX-A", now, 2500L))
            // Absent for 1000ms (> 800ms), but total elapsed only 1000ms (< 2500ms cooldown)
            now += 1_000L
            assertFalse(tracker.shouldAccept(DetectedBarcodeFormat.QR_CODE, "BOX-A", now, 2500L))

            // Absent another 2600ms (> 800ms) and total elapsed >= 2500ms
            now += 2_600L
            assertTrue(tracker.shouldAccept(DetectedBarcodeFormat.QR_CODE, "BOX-A", now, 2500L))

            // SESSION_UNIQUE mode blocks identical code permanently for the session
            now += 20_000L
            assertFalse(
                tracker.shouldAccept(
                    DetectedBarcodeFormat.QR_CODE,
                    "BOX-A",
                    now,
                    DuplicateCooldownPreset.SESSION_UNIQUE.durationMs,
                )
            )
        }

    // Scenario 7: Pause & Resume behavior
    @Test
    fun `scenario 07 pause blocks detections and resume continues same session`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        val initialSessionId = vm.scannerState.value.continuousSession.sessionId
        assertNotNull(initialSessionId)

        vm.onCodeDetected(sampleScan("p_1", "CODE-1"))
        vm.pauseContinuousSession()
        assertEquals(ContinuousSessionStatus.PAUSED, vm.scannerState.value.continuousSession.status)
        assertTrue(vm.scannerState.value.isReadingPaused)

        // Detections during PAUSED must be ignored
        fakeClockMs += 5000L
        vm.onCodeDetected(sampleScan("p_2", "CODE-2"))
        assertEquals(1, vm.scannerState.value.continuousSession.totalCount)

        vm.resumeContinuousSession()
        assertEquals(ContinuousSessionStatus.SCANNING, vm.scannerState.value.continuousSession.status)
        assertFalse(vm.scannerState.value.isReadingPaused)
        assertEquals(initialSessionId, vm.scannerState.value.continuousSession.sessionId)

        fakeClockMs += 500L
        vm.onCodeDetected(sampleScan("p_3", "CODE-3"))
        assertEquals(2, vm.scannerState.value.continuousSession.totalCount)
    }

    // Scenario 8: Finish session & summary metrics
    @Test
    fun `scenario 08 finish session sets FINISHED status and summary statistics`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        vm.onCodeDetected(sampleScan("f_1", "https://example.com", DetectedBarcodeFormat.QR_CODE))
        fakeClockMs += 300L
        vm.onCodeDetected(sampleScan("f_2", "8992761111223", DetectedBarcodeFormat.EAN_13))
        fakeClockMs += 1_000L
        vm.finishContinuousSession()

        val state = vm.scannerState.value
        assertFalse(state.isScanningActive)
        assertEquals(ContinuousSessionStatus.FINISHED, state.continuousSession.status)
        assertNotNull(state.continuousSession.startedAtEpochMs)
        assertNotNull(state.continuousSession.finishedAtEpochMs)
        assertEquals(2, state.continuousSession.totalCount)
        assertEquals(1, state.continuousSession.qrCount)
        assertEquals(1, state.continuousSession.barcodeCount)
    }

    // Scenario 9: Camera permission denied
    @Test
    fun `scenario 09 denied camera permission blocks continuous session`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.setScanMode(ScanMode.CONTINUOUS)
        vm.onPermissionRequestResult(false)
        advanceUntilIdle()

        val state = vm.scannerState.value
        assertEquals(CameraPermissionStatus.DENIED, state.permissionStatus)
        assertFalse(state.isScanningActive)
        assertEquals(ContinuousSessionStatus.IDLE, state.continuousSession.status)
        assertTrue(state.error is ScannerError.PermissionDenied)
    }

    // Scenario 10: Camera error / interruption during continuous scan
    @Test
    fun `scenario 10 camera error pauses active continuous session without losing items`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        vm.onCameraBound(hasFlashUnit = false)

        vm.onCodeDetected(sampleScan("e_1", "KEEP-SAFE-01"))
        val sessionId = vm.scannerState.value.continuousSession.sessionId

        vm.onCameraError(ScannerError.CameraActivationFailed)

        val state = vm.scannerState.value
        assertFalse(state.isScanningActive)
        assertFalse(state.isCameraBound)
        assertTrue(state.error is ScannerError.CameraActivationFailed)
        assertEquals(ContinuousSessionStatus.PAUSED, state.continuousSession.status)
        assertEquals(sessionId, state.continuousSession.sessionId)
        assertEquals(1, state.continuousSession.totalCount)
    }

    // Scenario 11: App background & foreground transition
    @Test
    fun `scenario 11 lifecycle background and foreground preserves session without duplicate session`() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            vm.syncCameraPermission(true)
            vm.startContinuousSession()
            vm.onCameraBound(true)
            vm.onCodeDetected(sampleScan("bg_1", "ASSET-100"))
            val sessionId = vm.scannerState.value.continuousSession.sessionId

            // Simulate ON_PAUSE / ON_STOP
            vm.onCameraStoppedByLifecycle()

            var state = vm.scannerState.value
            assertFalse(state.isScanningActive)
            assertFalse(state.isCameraBound)
            assertEquals(ContinuousSessionStatus.PAUSED, state.continuousSession.status)
            assertEquals(sessionId, state.continuousSession.sessionId)
            assertEquals(1, state.continuousSession.totalCount)

            // Simulate foreground resume
            vm.resumeContinuousSession()
            state = vm.scannerState.value
            assertTrue(state.isScanningActive)
            assertEquals(ContinuousSessionStatus.SCANNING, state.continuousSession.status)
            assertEquals(sessionId, state.continuousSession.sessionId)
            assertEquals(1, state.continuousSession.totalCount)
        }

    // Scenario 12: Empty session & safe export guard
    @Test
    fun `scenario 12 empty session export formatting returns empty and does not crash`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        vm.finishContinuousSession()

        val session = vm.scannerState.value.continuousSession
        assertEquals(0, session.totalCount)
        assertEquals(ContinuousSessionStatus.FINISHED, session.status)
        assertEquals("", LocalFileExportService.formatContinuousResultsTxt(session))
        assertEquals("", LocalFileExportService.formatContinuousResultsCsv(session))

        val appContext = RuntimeEnvironment.getApplication()
        vm.exportContinuousCsv(appContext)
        assertEquals("Tidak ada hasil untuk diekspor", vm.toastMessage.value?.text)
        vm.exportContinuousTxt(appContext)
        assertEquals("Tidak ada hasil untuk diekspor", vm.toastMessage.value?.text)
        advanceUntilIdle()
    }

    // Scenario 13: CSV/TXT export escaping & multi-select delete
    @Test
    fun `scenario 13 csv txt export formatting and multi-select delete work accurately`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        vm.onCodeDetected(sampleScan("c_1", "SKU, \"ALPHA\"", DetectedBarcodeFormat.QR_CODE))
        fakeClockMs += 200L
        vm.onCodeDetected(sampleScan("c_2", "00998877", DetectedBarcodeFormat.EAN_8))
        fakeClockMs += 200L
        vm.finishContinuousSession()

        val csv = LocalFileExportService.formatContinuousResultsCsv(vm.scannerState.value.continuousSession)
        assertTrue(csv.startsWith("sequence,session_id,format,category,timestamp,epoch_ms,summary,raw_value"))
        assertTrue(csv.contains("\"SKU, \"\"ALPHA\"\"\""))
        assertTrue(csv.contains("\"00998877\""))

        val txt = LocalFileExportService.formatContinuousResultsTxt(vm.scannerState.value.continuousSession)
        assertTrue(txt.contains("[#1] QR Code"))
        assertTrue(txt.contains("[#2] EAN-8"))

        // Multi-select & delete #1
        vm.toggleContinuousItemSelection("c_1")
        vm.deleteSelectedContinuousItems()
        val remaining = vm.scannerState.value.continuousSession.items
        assertEquals(1, remaining.size)
        assertEquals("00998877", remaining.first().rawValue)
    }

    // Scenario 14: Integration with existing FelScanRepository history
    @Test
    fun `scenario 14 saving continuous session to history persists all 9 scanned items cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        for (i in 1..9) {
            fakeClockMs += 100L
            vm.onCodeDetected(sampleScan("h_$i", "HIST-$i"))
        }
        vm.finishContinuousSession()
        vm.saveContinuousSessionToHistory()
        advanceUntilIdle()

        val saved = repository.historyItems.first()
        assertEquals(9, saved.size)
        assertEquals("HIST-9", saved.first().content)
        assertEquals(9, vm.scannerState.value.continuousSession.savedToHistoryCount)
    }

    // Scenario 15: Large session stress benchmark (200 sequential scans)
    @Test
    fun `scenario 15 large 200 item continuous scan completes swiftly and accurately`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startContinuousSession()
        advanceUntilIdle()

        val startNano = System.nanoTime()
        for (i in 1..200) {
            fakeClockMs += 50L
            vm.onCodeDetected(sampleScan("perf_$i", "BATCH-ITEM-$i", DetectedBarcodeFormat.CODE_128))
        }
        val elapsedMs = (System.nanoTime() - startNano) / 1_000_000L

        val session = vm.scannerState.value.continuousSession
        assertEquals(200, session.totalCount)
        assertEquals(200, session.items.last().sequenceNumber)
        assertTrue("Expected 200 scans under 3000ms, took ${elapsedMs}ms", elapsedMs < 3000L)
    }

    // Compose UI checks for Scan Home Continuous CTA & Summary Sheet
    @Test
    fun `compose ui displays continuous scan entry button and summary sheet`() {
        composeRule.setContent {
            FelScanTheme(darkTheme = false) {
                ScanScreen(
                    state = ScannerUiState(),
                    lastScan = null,
                    isActiveTab = true,
                    autoFlashlight = false,
                    vibrateOnScan = false,
                    soundOnScan = false,
                    contentPadding = PaddingValues(),
                    onSyncPermission = {},
                    onPermissionResult = {},
                    onStartScan = {},
                    onStartContinuousScan = {},
                    onSetScanMode = {},
                    onPauseContinuous = {},
                    onResumeContinuous = {},
                    onFinishContinuous = {},
                    onInspectContinuousItem = {},
                    onCloseInspectedContinuousItem = {},
                    onRemoveContinuousItem = {},
                    onToggleContinuousSelection = {},
                    onSelectAllContinuous = {},
                    onDeleteSelectedContinuous = {},
                    onSaveContinuousToHistory = {},
                    onExportContinuousTxt = {},
                    onExportContinuousCsv = {},
                    onShareContinuousCsv = {},
                    onDismissContinuousSummary = {},
                    onStopScan = {},
                    onCameraStoppedByLifecycle = {},
                    onCameraBound = {},
                    onCameraError = {},
                    onTorchToggled = {},
                    onCodeDetected = {},
                    onGalleryScanStarted = {},
                    onGalleryScanOutcome = {},
                    onGalleryScanCancelled = {},
                    onClearError = {},
                    onScanNext = {},
                    onBackToScanner = {},
                    onOpenLastScanDetail = {},
                    onShortcutGenerator = {},
                    onShortcutBatch = {},
                    onShowToast = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scan_continuous_button").assertIsDisplayed()
        composeRule.onNodeWithText("Continuous Scan").assertIsDisplayed()
    }

    @Test
    fun `compose ui continuous summary sheet shows items and export controls`() {
        val sampleSession = ContinuousSessionState(
            sessionId = "cs_test",
            status = ContinuousSessionStatus.FINISHED,
            formattedStartTime = "30 Des 2026, 09:00",
            formattedFinishTime = "30 Des 2026, 09:02",
            items = listOf(
                ContinuousScanItem(
                    id = "item_1",
                    sessionId = "cs_test",
                    sequenceNumber = 1,
                    rawValue = "https://felscan.app",
                    format = DetectedBarcodeFormat.QR_CODE,
                    timestampEpochMs = 100_000L,
                    formattedTime = "30 Des 2026, 09:01",
                    parsingSummary = "URL",
                )
            ),
        )
        composeRule.setContent {
            FelScanTheme(darkTheme = false) {
                ContinuousSessionSummarySheet(
                    session = sampleSession,
                    onToggleSelection = {},
                    onSelectAll = {},
                    onDeleteSelected = {},
                    onCopySingle = {},
                    onCopyAll = {},
                    onInspectItem = {},
                    onSaveToHistory = {},
                    onExportTxt = {},
                    onExportCsv = {},
                    onShareCsv = {},
                    onStartNewSession = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("continuous_summary_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("continuous_export_csv_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("continuous_save_history_button").performScrollTo().assertIsDisplayed()
    }
}
