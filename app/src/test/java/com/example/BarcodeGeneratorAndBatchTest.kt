package com.example

import com.example.data.local.LocalStorageService
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.BatchEntry
import com.example.model.DetectedBarcodeFormat
import com.example.model.ScanHistoryItem
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ThemeMode
import com.example.service.batch.BatchProcessor
import com.example.service.generator.BarcodeGenerationResult
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.BarcodeValidationResult
import com.example.service.generator.GeneratorConfig
import com.example.service.generator.QrErrorCorrection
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

private class InMemoryStorageForGeneratorTest : LocalStorageService {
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
class BarcodeGeneratorAndBatchTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `single QR and barcode generator validates checksums and creates valid PNG bytes`() {
        // Valid EAN-13
        assertTrue(BarcodeGeneratorService.validate("8992761123451", DetectedBarcodeFormat.EAN_13) is BarcodeValidationResult.Valid)
        // Invalid EAN-13 checksum
        assertTrue(BarcodeGeneratorService.validate("8992761123450", DetectedBarcodeFormat.EAN_13) is BarcodeValidationResult.Invalid)
        // Invalid EAN-13 letters
        assertTrue(BarcodeGeneratorService.validate("899276112345A", DetectedBarcodeFormat.EAN_13) is BarcodeValidationResult.Invalid)
        // Valid EAN-8 with leading zero
        assertTrue(BarcodeGeneratorService.validate("01234565", DetectedBarcodeFormat.EAN_8) is BarcodeValidationResult.Valid)
        // Valid UPC-A with leading zero
        assertTrue(BarcodeGeneratorService.validate("012345678905", DetectedBarcodeFormat.UPC_A) is BarcodeValidationResult.Valid)
        // Invalid ITF odd digits
        assertTrue(BarcodeGeneratorService.validate("00123", DetectedBarcodeFormat.ITF) is BarcodeValidationResult.Invalid)
        // Valid ITF even digits
        assertTrue(BarcodeGeneratorService.validate("0012345678", DetectedBarcodeFormat.ITF) is BarcodeValidationResult.Valid)

        val qrResult = BarcodeGeneratorService.generateBitmap(
            payload = "C:008993137013789|Q:048",
            config = GeneratorConfig(
                format = DetectedBarcodeFormat.QR_CODE,
                resolutionPx = 512,
                codeColorArgb = 0xFF1E3A8A.toInt(),
                backgroundColorArgb = 0xFFFFFFFF.toInt(),
                marginModules = 4,
                qrErrorCorrection = QrErrorCorrection.H,
            ),
        )
        assertTrue(qrResult is BarcodeGenerationResult.Success)
        val bmp = (qrResult as BarcodeGenerationResult.Success).bitmap
        assertEquals(512, bmp.width)
        assertEquals(512, bmp.height)
        bmp.recycle()

        val pngBytes = BarcodeGeneratorService.encodePngBytes(
            payload = "0099123-FEL",
            config = GeneratorConfig(format = DetectedBarcodeFormat.CODE_128, resolutionPx = 512),
        ).getOrThrow()
        assertTrue(pngBytes.size > 100)
        // Check PNG magic header
        assertEquals(0x89.toByte(), pngBytes[0])
        assertEquals(0x50.toByte(), pngBytes[1])
        assertEquals(0x4E.toByte(), pngBytes[2])
        assertEquals(0x47.toByte(), pngBytes[3])
    }

    @Test
    fun `txt and csv import preserves leading zeros and quoted columns`() {
        val txt = "0012345\n\n0098765\r\nLM04A"
        assertEquals(listOf("0012345", "0098765", "LM04A"), BatchProcessor.parseTxtLines(txt))

        val csv = """
            sku,note
            "0012345","Lot A, Batch 1"
            "0009988","Normal"
        """.trimIndent()
        val preview = BatchProcessor.parseCsvPreview(
            rawText = csv,
            delimiter = ',',
            columnIndex = 0,
            skipHeader = true,
        )
        assertEquals(listOf("0012345", "0009988"), preview.extractedValues)
    }

    @Test
    fun `batch processor handles mixed valid and invalid entries and creates valid non-empty zip`() {
        val entries = listOf(
            BatchEntry(id = "1", payload = "8992761123451", format = DetectedBarcodeFormat.EAN_13),
            BatchEntry(id = "2", payload = "INVALID_EAN", format = DetectedBarcodeFormat.EAN_13),
            BatchEntry(id = "3", payload = "01234565", format = DetectedBarcodeFormat.EAN_8),
        )

        val processed = BatchProcessor.processBatchEntries(entries)
        assertEquals(true, processed[0].isValid)
        assertEquals("FelScan_001.png", processed[0].outputFileName)
        assertEquals(false, processed[1].isValid)
        assertTrue(!processed[1].errorReason.isNullOrBlank())
        assertEquals(true, processed[2].isValid)
        assertEquals("FelScan_002.png", processed[2].outputFileName)

        val zipResult = BatchProcessor.buildBatchZipBytes(
            entries = entries,
            baseConfig = GeneratorConfig(resolutionPx = 512),
            epochMs = 1_700_000_000_000L,
        ).getOrThrow()

        assertEquals(2, zipResult.includedCount)
        assertEquals(1, zipResult.skippedCount)
        assertEquals(listOf("FelScan_001.png", "FelScan_002.png"), zipResult.entryFileNames)

        val unzippedNames = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipResult.zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                unzippedNames.add(entry.name)
                val content = zis.readBytes()
                assertTrue(content.size > 100)
                zis.closeEntry()
            }
        }
        assertEquals(listOf("FelScan_001.png", "FelScan_002.png"), unzippedNames)
    }

    @Test
    fun `viewmodel records parsed history metadata, deletes single item, and updates settings`() = runTest(testDispatcher) {
        val storage = InMemoryStorageForGeneratorTest()
        val repository = FelScanRepository(storage)
        val vm = FelScanViewModel(repository = repository, timeProviderMs = { 5_000L })

        vm.onCodeDetected(
            ScanResult(
                id = "scan_1",
                rawValue = "C:001|O:002|B:LM04",
                format = DetectedBarcodeFormat.QR_CODE,
                source = ScanSource.CAMERA,
                timestampEpochMs = 5_000L,
                formattedTime = "26 Des 2026, 22:00",
            )
        )
        advanceUntilIdle()

        val saved = repository.historyItems.first()
        assertEquals(1, saved.size)
        assertEquals(3, saved[0].fieldCount)
        assertTrue(saved[0].parsingSummary.contains("3 field"))

        vm.deleteHistoryItem("scan_1")
        advanceUntilIdle()
        assertTrue(repository.historyItems.first().isEmpty())

        vm.updateSettings(
            AppSettings(
                themeMode = ThemeMode.DARK,
                defaultPngResolution = 1536,
                autoFlashlight = true,
                vibrateOnScan = false,
            )
        )
        advanceUntilIdle()

        val updatedSettings = repository.appSettings.first()
        assertEquals(ThemeMode.DARK, updatedSettings.themeMode)
        assertEquals(1536, updatedSettings.defaultPngResolution)
        assertTrue(updatedSettings.autoFlashlight)
        assertFalse(updatedSettings.vibrateOnScan)
    }
}
