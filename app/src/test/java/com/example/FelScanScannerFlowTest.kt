package com.example

import com.example.data.local.LocalStorageService
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.CameraPermissionStatus
import com.example.model.DetectedBarcodeFormat
import com.example.model.ScanHistoryItem
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ScannerError
import com.example.model.ThemeMode
import com.example.service.scanner.ImageScanOutcome
import com.example.service.scanner.SmartParserHook
import com.example.util.Constants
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeLocalStorageService : LocalStorageService {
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
        historyFlow.value = items.take(Constants.MAX_HISTORY_ITEMS)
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
class FelScanScannerFlowTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var storage: FakeLocalStorageService
    private lateinit var repository: FelScanRepository
    private val capturedByHook = mutableListOf<ScanResult>()
    private var fakeClockMs = 10_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        storage = FakeLocalStorageService()
        repository = FelScanRepository(storage)
        capturedByHook.clear()
        fakeClockMs = 10_000L
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): FelScanViewModel = FelScanViewModel(
        repository = repository,
        smartParserHook = object : SmartParserHook {
            override fun onRawScanCaptured(result: ScanResult) {
                capturedByHook.add(result)
            }
        },
        timeProviderMs = { fakeClockMs },
    )

    @Test
    fun `denied camera permission sets error and prevents scanning`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(false)
        advanceUntilIdle()

        assertEquals(CameraPermissionStatus.DENIED, vm.scannerState.value.permissionStatus)
        assertFalse(vm.scannerState.value.isScanningActive)
        assertTrue(vm.scannerState.value.error is ScannerError.PermissionDenied)
    }

    @Test
    fun `torch toggle updates state and handles unavailable flash`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onTorchToggled(Result.success(true))
        assertTrue(vm.scannerState.value.isTorchEnabled)

        vm.onTorchToggled(Result.success(false))
        assertFalse(vm.scannerState.value.isTorchEnabled)

        vm.onTorchToggled(Result.failure(UnsupportedOperationException("No flash")))
        assertFalse(vm.scannerState.value.isTorchEnabled)
        assertTrue(vm.scannerState.value.error is ScannerError.TorchUnavailable)
    }

    @Test
    fun `lifecycle stop turns off active scanner and torch`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startScanning()
        vm.onCameraBound(hasFlashUnit = true)
        vm.onTorchToggled(Result.success(true))

        vm.onCameraStoppedByLifecycle()

        assertFalse(vm.scannerState.value.isScanningActive)
        assertFalse(vm.scannerState.value.isCameraBound)
        assertFalse(vm.scannerState.value.isTorchEnabled)
    }

    @Test
    fun `scan dedup, smart parser hook, scanNext, and max 7 history cap work cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.syncCameraPermission(true)
        vm.startScanning()

        val sample = ScanResult(
            id = "id_1",
            rawValue = "0001234567890",
            format = DetectedBarcodeFormat.EAN_13,
            source = ScanSource.CAMERA,
            timestampEpochMs = fakeClockMs,
            formattedTime = "26 Des 2026, 21:00",
        )
        vm.onCodeDetected(sample)
        advanceUntilIdle()

        // Duplicate call while paused should be ignored
        vm.onCodeDetected(sample.copy(id = "id_dup"))
        advanceUntilIdle()

        assertEquals(1, capturedByHook.size)
        assertEquals("0001234567890", vm.scannerState.value.currentResult?.rawValue)
        assertTrue(vm.scannerState.value.isReadingPaused)
        assertEquals(1, repository.historyItems.first().size)

        // Scan next resets result and allows scanning 8 more items, keeping max 7 in repository
        for (i in 2..9) {
            vm.scanNext()
            assertNull(vm.scannerState.value.currentResult)
            assertFalse(vm.scannerState.value.isReadingPaused)
            fakeClockMs += 2500L
            vm.onCodeDetected(
                sample.copy(
                    id = "id_$i",
                    rawValue = "000123456789$i",
                    timestampEpochMs = fakeClockMs,
                )
            )
            advanceUntilIdle()
        }

        val savedHistory = repository.historyItems.first()
        assertEquals(Constants.MAX_HISTORY_ITEMS, savedHistory.size)
        assertEquals("0001234567899", savedHistory.first().content)
    }

    @Test
    fun `gallery scan failure surfaces user friendly message`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onGalleryScanStarted()
        assertTrue(vm.scannerState.value.isDecodingImage)

        vm.onGalleryScanOutcome(ImageScanOutcome.Failure(ScannerError.CodeNotFound))
        assertFalse(vm.scannerState.value.isDecodingImage)
        assertTrue(vm.scannerState.value.error is ScannerError.CodeNotFound)
    }
}
