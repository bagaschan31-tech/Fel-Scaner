package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.local.LocalStorageService
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.BatchDetectedItem
import com.example.model.BatchDuplicatePolicy
import com.example.model.BatchExportFormat
import com.example.model.BatchProcessingStatus
import com.example.model.BatchScanEntryMode
import com.example.model.BatchScannerSessionState
import com.example.model.BatchSourceType
import com.example.model.BoundingBoxRect
import com.example.model.CameraFrameMeta
import com.example.model.CameraPermissionStatus
import com.example.model.DetectedBarcodeFormat
import com.example.model.RawCameraBarcodeDetection
import com.example.model.RawImageBarcodeDetection
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import com.example.model.ScanResult
import com.example.model.ScannerError
import com.example.model.ScannerUiState
import com.example.model.SelectedBatchImage
import com.example.model.ThemeMode
import com.example.service.batch.BatchScanProcessor
import com.example.service.export.LocalFileExportService
import com.example.service.generator.BarcodeGenerationResult
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.GeneratorConfig
import com.example.service.scanner.ImageBarcodeScanner
import com.example.service.scanner.ImageMultiScanOutcome
import com.example.service.scanner.SmartParserHook
import com.example.ui.components.scanner.BatchImageScannerScreen
import com.example.ui.components.scanner.BatchResultsModalSheet
import com.example.ui.components.scanner.FullscreenCameraScanner
import com.example.ui.components.scanner.mapBoundingBoxToPreviewViewport
import com.example.ui.theme.FelScanTheme
import com.example.util.Constants
import com.example.viewmodel.FelScanViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
import java.io.ByteArrayOutputStream
import java.io.File

private class BatchFakeLocalStorage : LocalStorageService {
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
class BatchScannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var storage: BatchFakeLocalStorage
    private lateinit var repository: FelScanRepository
    private val hookCaptures = mutableListOf<ScanResult>()
    private var fakeClockMs = 200_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        storage = BatchFakeLocalStorage()
        repository = FelScanRepository(storage)
        hookCaptures.clear()
        fakeClockMs = 200_000L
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
        processingDispatcher = testDispatcher,
        ioDispatcher = testDispatcher,
    )

    private fun generateCodeBitmap(
        content: String,
        format: DetectedBarcodeFormat,
        sizePx: Int = 360,
    ): Bitmap {
        val result = BarcodeGeneratorService.generateBitmap(
            payload = content,
            config = GeneratorConfig(
                format = format,
                resolutionPx = sizePx,
                marginModules = 2,
            ),
        )
        return (result as BarcodeGenerationResult.Success).bitmap
    }

    private fun createWhiteBitmap(
        width: Int,
        height: Int,
        config: Bitmap.Config = Bitmap.Config.ARGB_8888,
    ): Bitmap = Bitmap.createBitmap(width, height, config).apply {
        eraseColor(Color.WHITE)
    }

    private fun copyOntoComposite(
        target: Bitmap,
        source: Bitmap,
        destX: Int,
        destY: Int,
    ) {
        val w = source.width
        val h = source.height
        val rowPixels = IntArray(w)
        for (y in 0 until h) {
            source.getPixels(rowPixels, 0, w, 0, y, w, 1)
            target.setPixels(rowPixels, 0, w, destX, destY + y, w, 1)
        }
    }

    private fun saveBitmapToTempFile(name: String, bitmap: Bitmap): Uri {
        val context = RuntimeEnvironment.getApplication()
        val file = File(context.cacheDir, name)
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return Uri.fromFile(file)
    }

    // Scenario 1: Image with 1 QR code -> 1 result detected
    @Test
    fun `scenario 01 image with single QR code decodes 1 result`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val qrBmp = generateCodeBitmap("https://felscan.app/single", DetectedBarcodeFormat.QR_CODE, 420)
        val uri = saveBitmapToTempFile("single_qr.png", qrBmp)
        qrBmp.recycle()

        val scanner = ImageBarcodeScanner()
        val outcome = scanner.scanMultipleFromUri(context, uri)

        assertTrue(outcome is ImageMultiScanOutcome.Success)
        val success = outcome as ImageMultiScanOutcome.Success
        assertEquals(1, success.detections.size)
        assertEquals(DetectedBarcodeFormat.QR_CODE, success.detections.first().format)
        assertEquals("https://felscan.app/single", success.detections.first().rawValue)
    }

    // Scenario 2: Image with multiple QR codes (9-grid composite) -> all codes detected & ordered
    @Test
    fun `scenario 02 image with 9 QR codes decodes multiple QR codes and orders deterministically`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val cellSize = 320
        val composite = Bitmap.createBitmap(cellSize * 3, cellSize * 3, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(composite)
        canvas.drawColor(Color.WHITE)

        val expectedPayloads = mutableListOf<String>()
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val payload = "FELSCAN-GRID-R${row}C${col}"
                expectedPayloads.add(payload)
                val qr = generateCodeBitmap(payload, DetectedBarcodeFormat.QR_CODE, cellSize - 24)
                canvas.drawBitmap(qr, (col * cellSize + 12).toFloat(), (row * cellSize + 12).toFloat(), null)
                qr.recycle()
            }
        }

        val uri = saveBitmapToTempFile("grid_9_qr.png", composite)
        composite.recycle()

        val scanner = ImageBarcodeScanner()
        val outcome = scanner.scanMultipleFromUri(context, uri)

        assertTrue(outcome is ImageMultiScanOutcome.Success)
        val success = outcome as ImageMultiScanOutcome.Success
        assertTrue("Expected all 9 QR codes detected, got ${success.detections.size}", success.detections.size == 9)

        val sorted = BatchScanProcessor.sortDetectionsReadingOrder(success.detections)
        assertEquals(expectedPayloads, sorted.map { it.rawValue })
    }

    // Scenario 3: Image with mixed QR codes and 1D barcodes -> mixed formats decoded as string
    @Test
    fun `scenario 03 image with mixed QR and barcodes decodes both formats accurately`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val composite = createWhiteBitmap(1000, 620, Bitmap.Config.ARGB_8888)

        val qrBmp = generateCodeBitmap("MIXED-QR-001", DetectedBarcodeFormat.QR_CODE, 420)
        val code128Bmp = generateCodeBitmap("SKU-128-99", DetectedBarcodeFormat.CODE_128, 460)

        copyOntoComposite(composite, qrBmp, 40, 90)
        copyOntoComposite(composite, code128Bmp, 500, 90)
        qrBmp.recycle()
        code128Bmp.recycle()

        val uri = saveBitmapToTempFile("mixed_qr_code128.png", composite)
        composite.recycle()

        val scanner = ImageBarcodeScanner(ioDispatcher = testDispatcher)
        val outcome = scanner.scanMultipleFromUri(context, uri)

        assertTrue("Expected Success but got $outcome", outcome is ImageMultiScanOutcome.Success)
        val success = outcome as ImageMultiScanOutcome.Success
        val sorted = BatchScanProcessor.sortDetectionsReadingOrder(success.detections)

        assertEquals(
            "Expected 2 detections, got: ${sorted.map { it.format to it.rawValue }}",
            2,
            sorted.size,
        )
        assertTrue(sorted.any { it.format == DetectedBarcodeFormat.QR_CODE && it.rawValue == "MIXED-QR-001" })
        assertTrue(sorted.any { it.format == DetectedBarcodeFormat.CODE_128 && it.rawValue == "SKU-128-99" })
    }

    // Scenario 4: Camera multi-QR simultaneous detection
    @Test
    fun `scenario 04 camera batch frame detects multiple QR codes simultaneously with overlays`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(true)
        vm.startBatchCameraSession()

        val detections = listOf(
            RawCameraBarcodeDetection("https://a.example", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(10f, 10f, 110f, 110f), 200_000L),
            RawCameraBarcodeDetection("https://b.example", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(200f, 10f, 300f, 110f), 200_000L),
            RawCameraBarcodeDetection("https://c.example", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(390f, 10f, 490f, 110f), 200_000L),
        )
        val meta = CameraFrameMeta(uprightWidth = 720, uprightHeight = 1280, rotationDegrees = 90)
        vm.onBatchFrameDetected(detections, meta)

        val batch = vm.scannerState.value.batchScanner
        assertEquals(3, batch.totalCount)
        assertEquals(3, batch.qrCount)
        assertEquals(3, batch.liveOverlayBoxes.size)
        assertTrue(batch.liveOverlayBoxes.all { it.isNew })
        assertEquals(3, hookCaptures.size)

        // Next identical frame marks boxes as already seen without duplicating
        fakeClockMs += 150L
        vm.onBatchFrameDetected(detections, meta)
        val nextBatch = vm.scannerState.value.batchScanner
        assertEquals(3, nextBatch.totalCount)
        assertTrue(nextBatch.liveOverlayBoxes.none { it.isNew })
    }

    // Scenario 5: Camera mixed QR + Barcode simultaneous detection preserves leading zeros
    @Test
    fun `scenario 05 camera batch frame detects mixed QR and EAN13 and Code128 as strings`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(true)
        vm.startBatchCameraSession()

        val meta = CameraFrameMeta(uprightWidth = 1080, uprightHeight = 1920, rotationDegrees = 0)
        vm.onBatchFrameDetected(
            detections = listOf(
                RawCameraBarcodeDetection("WIFI:S:Office;T:WPA;P:pass123;;", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(20f, 20f, 220f, 220f), 200_000L),
                RawCameraBarcodeDetection("0012345678905", DetectedBarcodeFormat.EAN_13, BoundingBoxRect(300f, 50f, 650f, 200f), 200_000L),
                RawCameraBarcodeDetection("00089-XYZ", DetectedBarcodeFormat.CODE_128, BoundingBoxRect(100f, 400f, 500f, 550f), 200_000L),
            ),
            frameMeta = meta,
        )

        val batch = vm.scannerState.value.batchScanner
        assertEquals(3, batch.totalCount)
        assertEquals(1, batch.qrCount)
        assertEquals(2, batch.barcodeCount)
        assertEquals("0012345678905", batch.items[1].rawValue)
        assertEquals("00089-XYZ", batch.items[2].rawValue)
    }

    // Scenario 6: Batch processing across multiple selected images sequentially
    @Test
    fun `scenario 06 batch processing across multiple selected images runs sequentially with progress`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val vm = createViewModel()
        val images = listOf(
            SelectedBatchImage("1", Uri.parse("file:///img1.png"), "nota_1.png"),
            SelectedBatchImage("2", Uri.parse("file:///img2.png"), "nota_2.png"),
            SelectedBatchImage("3", Uri.parse("file:///img3.png"), "nota_3.png"),
        )
        vm.addSelectedBatchImages(images)

        vm.startBatchImageProcessing(context) { uri ->
            fakeClockMs += 500L
            when (uri.lastPathSegment) {
                "img1.png" -> ImageMultiScanOutcome.Success(
                    listOf(RawImageBarcodeDetection("ITEM-1", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(0f, 0f, 50f, 50f))),
                    500, 500,
                )
                "img2.png" -> ImageMultiScanOutcome.Success(
                    listOf(
                        RawImageBarcodeDetection("ITEM-2A", DetectedBarcodeFormat.CODE_128, BoundingBoxRect(0f, 0f, 50f, 50f)),
                        RawImageBarcodeDetection("ITEM-2B", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(100f, 0f, 150f, 50f)),
                    ),
                    500, 500,
                )
                else -> ImageMultiScanOutcome.Success(
                    listOf(RawImageBarcodeDetection("ITEM-3", DetectedBarcodeFormat.EAN_13, BoundingBoxRect(0f, 0f, 50f, 50f))),
                    500, 500,
                )
            }
        }
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(BatchProcessingStatus.COMPLETED, batch.status)
        assertEquals(3, batch.processedImagesCount)
        assertEquals(4, batch.totalCount)
        assertEquals("nota_2.png", batch.items[1].sourceImageName)
        assertTrue(batch.isShowingResults)
    }

    // Scenario 7: Duplicate removal mode removes duplicates across camera and images
    @Test
    fun `scenario 07 remove duplicates policy prevents duplicate entries and reports removed count`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val vm = createViewModel()
        vm.setBatchDuplicatePolicy(BatchDuplicatePolicy.REMOVE_DUPLICATES)
        vm.addSelectedBatchImages(
            listOf(
                SelectedBatchImage("1", Uri.parse("file:///d1.png"), "dup1.png"),
                SelectedBatchImage("2", Uri.parse("file:///d2.png"), "dup2.png"),
            )
        )

        vm.startBatchImageProcessing(context) { uri ->
            val items = if (uri.lastPathSegment == "d1.png") {
                listOf(
                    RawImageBarcodeDetection("DUP-CODE", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(0f, 0f, 20f, 20f)),
                    RawImageBarcodeDetection("UNIQUE-1", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(50f, 0f, 70f, 20f)),
                )
            } else {
                listOf(
                    RawImageBarcodeDetection("DUP-CODE", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(0f, 0f, 20f, 20f)),
                    RawImageBarcodeDetection("UNIQUE-2", DetectedBarcodeFormat.CODE_128, BoundingBoxRect(50f, 0f, 70f, 20f)),
                )
            }
            ImageMultiScanOutcome.Success(items, 200, 200)
        }
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(3, batch.totalCount)
        assertEquals(1, batch.duplicatesRemovedCount)
        assertEquals(listOf("DUP-CODE", "UNIQUE-1", "UNIQUE-2"), batch.items.map { it.rawValue })
    }

    // Scenario 8: Keep-all mode preserves duplicate entries in images and re-armed camera
    @Test
    fun `scenario 08 keep all policy preserves duplicate occurrences cleanly`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val vm = createViewModel()
        vm.setBatchDuplicatePolicy(BatchDuplicatePolicy.KEEP_ALL)
        vm.addSelectedBatchImages(
            listOf(
                SelectedBatchImage("1", Uri.parse("file:///k1.png"), "keep1.png"),
                SelectedBatchImage("2", Uri.parse("file:///k2.png"), "keep2.png"),
            )
        )

        vm.startBatchImageProcessing(context) {
            ImageMultiScanOutcome.Success(
                listOf(RawImageBarcodeDetection("SAME-CODE", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(0f, 0f, 20f, 20f))),
                200, 200,
            )
        }
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(2, batch.totalCount)
        assertEquals(0, batch.duplicatesRemovedCount)

        // Manual deduplicate button cleans up duplicates afterward
        vm.removeDuplicatesFromCurrentBatch()
        val cleaned = vm.scannerState.value.batchScanner
        assertEquals(1, cleaned.totalCount)
        assertEquals(1, cleaned.duplicatesRemovedCount)
    }

    // Scenario 9: Corrupted / unreadable image fails safely without crashing batch
    @Test
    fun `scenario 09 corrupted or unreadable image fails gracefully and allows other images to finish`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val badFile = File(context.cacheDir, "corrupted_bad.jpg").apply {
            writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04))
        }
        val goodBmp = generateCodeBitmap("AFTER-CORRUPT-OK", DetectedBarcodeFormat.QR_CODE, 360)
        val goodUri = saveBitmapToTempFile("after_corrupt_ok.png", goodBmp)
        goodBmp.recycle()

        val vm = createViewModel()
        vm.addSelectedBatchImages(
            listOf(
                SelectedBatchImage("1", Uri.fromFile(badFile), "corrupted_bad.jpg"),
                SelectedBatchImage("2", goodUri, "after_corrupt_ok.png"),
            )
        )

        vm.startBatchImageProcessing(context)
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(BatchProcessingStatus.COMPLETED, batch.status)
        assertEquals(2, batch.processedImagesCount)
        assertEquals(1, batch.failedImagesCount)
        assertEquals(listOf("corrupted_bad.jpg"), batch.failedImageNames)
        assertEquals(1, batch.totalCount)
        assertEquals("AFTER-CORRUPT-OK", batch.items.first().rawValue)
    }

    // Scenario 10: Image with 0 barcodes is handled cleanly
    @Test
    fun `scenario 10 blank image with zero barcodes returns clean warning without crash`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val blankBmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        Canvas(blankBmp).drawColor(Color.WHITE)
        val blankUri = saveBitmapToTempFile("blank_white.png", blankBmp)
        blankBmp.recycle()

        val vm = createViewModel()
        vm.addSelectedBatchImages(listOf(SelectedBatchImage("1", blankUri, "blank_white.png")))
        vm.startBatchImageProcessing(context)
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(BatchProcessingStatus.COMPLETED, batch.status)
        assertEquals(0, batch.totalCount)
        assertEquals(1, batch.failedImagesCount)
        assertTrue(vm.toastMessage.value?.text?.contains("Tidak ada QR atau barcode") == true)
    }

    // Scenario 11: Large image resolution is safely downsampled and decoded within bounded memory
    @Test
    fun `scenario 11 large high resolution image is safely downsampled and decoded`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        // Create 3200x3200 image (> BATCH_MAX_IMAGE_DIMENSION 2048) with centered QR
        val largeBmp = createWhiteBitmap(3200, 3200, Bitmap.Config.ARGB_8888)
        val qrBmp = generateCodeBitmap("LARGE-IMG-QR-3200", DetectedBarcodeFormat.QR_CODE, 600)
        copyOntoComposite(largeBmp, qrBmp, 1300, 1300)
        qrBmp.recycle()

        val uri = saveBitmapToTempFile("large_3200.png", largeBmp)
        largeBmp.recycle()

        val scanner = ImageBarcodeScanner(ioDispatcher = testDispatcher)
        val outcome = scanner.scanMultipleFromUri(context, uri)
        assertTrue("Expected Success for 3200x3200 image, got $outcome", outcome is ImageMultiScanOutcome.Success)
        val success = outcome as ImageMultiScanOutcome.Success
        assertTrue(success.imageWidth <= Constants.BATCH_MAX_IMAGE_DIMENSION)
        assertTrue(success.imageHeight <= Constants.BATCH_MAX_IMAGE_DIMENSION)
        assertEquals("LARGE-IMG-QR-3200", success.detections.first().rawValue)
    }

    // Scenario 12: Batch with >= 25 images runs sequentially cleanly without state loss
    @Test
    fun `scenario 12 batch with 25 images completes sequentially with bounded state`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val vm = createViewModel()
        val images = (1..25).map { idx ->
            SelectedBatchImage(
                id = "id_$idx",
                uri = Uri.parse("file:///batch_$idx.png"),
                displayName = "batch_$idx.png",
            )
        }
        vm.addSelectedBatchImages(images)
        assertEquals(25, vm.scannerState.value.batchScanner.selectedImages.size)

        vm.startBatchImageProcessing(context) { uri ->
            val name = uri.lastPathSegment ?: ""
            ImageMultiScanOutcome.Success(
                listOf(RawImageBarcodeDetection("CODE-$name", DetectedBarcodeFormat.QR_CODE, BoundingBoxRect(0f, 0f, 40f, 40f))),
                300, 300,
            )
        }
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(BatchProcessingStatus.COMPLETED, batch.status)
        assertEquals(25, batch.processedImagesCount)
        assertEquals(25, batch.totalImagesToProcess)
        assertEquals(25, batch.totalCount)
    }

    // Scenario 13: User cancels image batch processing mid-batch
    @Test
    fun `scenario 13 user cancelling image batch mid-way preserves partial results`() = runTest(testDispatcher) {
        val context = RuntimeEnvironment.getApplication()
        val vm = createViewModel()
        val secondImageGate = CompletableDeferred<Unit>()
        vm.addSelectedBatchImages(
            listOf(
                SelectedBatchImage("1", Uri.parse("file:///c1.png"), "c1.png"),
                SelectedBatchImage("2", Uri.parse("file:///c2.png"), "c2.png"),
                SelectedBatchImage("3", Uri.parse("file:///c3.png"), "c3.png"),
            )
        )

        vm.startBatchImageProcessing(context) { uri ->
            if (uri.lastPathSegment == "c2.png") {
                secondImageGate.await()
            }
            ImageMultiScanOutcome.Success(
                listOf(RawImageBarcodeDetection("PARTIAL-${uri.lastPathSegment}", DetectedBarcodeFormat.QR_CODE, null)),
                100, 100,
            )
        }
        runCurrent()

        assertEquals(BatchProcessingStatus.PROCESSING_IMAGES, vm.scannerState.value.batchScanner.status)
        assertEquals(1, vm.scannerState.value.batchScanner.totalCount)

        vm.cancelBatchImageProcessing()
        runCurrent()

        val batch = vm.scannerState.value.batchScanner
        assertEquals(BatchProcessingStatus.CANCELLED, batch.status)
        assertEquals(1, batch.totalCount)
        assertEquals("PARTIAL-c1.png", batch.items.first().rawValue)
        assertTrue(batch.isShowingResults)
    }

    // Scenario 14: Export TXT produces valid human-readable text output
    @Test
    fun `scenario 14 export batch results to TXT produces complete formatted text`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(true)
        vm.startBatchCameraSession()
        vm.onBatchFrameDetected(
            detections = listOf(
                RawCameraBarcodeDetection("https://felscan.app", DetectedBarcodeFormat.QR_CODE, null, 200_000L),
                RawCameraBarcodeDetection("8993137013789", DetectedBarcodeFormat.EAN_13, null, 200_000L),
            ),
            frameMeta = CameraFrameMeta(720, 1280, 0),
        )

        val txt = vm.formatBatchExportContent(BatchExportFormat.TXT)
        assertTrue(txt.contains("FelScan - Batch Scan Export"))
        assertTrue(txt.contains("[#1] QR Code"))
        assertTrue(txt.contains("https://felscan.app"))
        assertTrue(txt.contains("[#2] EAN-13"))
        assertTrue(txt.contains("8993137013789"))
    }

    // Scenario 15: Export CSV escapes commas, quotes, and newlines safely
    @Test
    fun `scenario 15 export batch results to CSV properly escapes commas quotes and newlines`() {
        val trickyValue = "Item, \"Special\"\nLine2"
        val items = listOf(
            BatchDetectedItem(
                id = "id_csv_1",
                batchId = "bs_csv",
                sequenceNumber = 1,
                rawValue = trickyValue,
                format = DetectedBarcodeFormat.QR_CODE,
                sourceType = BatchSourceType.IMAGE,
                sourceImageName = "invoice, \"01\".png",
                timestampEpochMs = 200_000L,
                formattedTime = "12:00:00",
            )
        )

        val csv = LocalFileExportService.formatBatchResultsCsv(items)
        val lines = csv.lines()
        assertTrue(lines.first().startsWith("sequence_number,batch_id,raw_value,format,category,source_type,source_image_name,timestamp_epoch_ms,formatted_time"))
        assertTrue(csv.contains("\"Item, \"\"Special\"\"\nLine2\""))
        assertTrue(csv.contains("\"invoice, \"\"01\"\".png\""))
    }

    // Scenario 16: Export JSON matches structured schema with required metadata
    @Test
    fun `scenario 16 export batch results to JSON returns valid structured schema`() {
        val session = BatchScannerSessionState(
            batchId = "bi_json_1",
            entryMode = BatchScanEntryMode.IMAGE,
            items = listOf(
                BatchDetectedItem(
                    id = "id_j1",
                    batchId = "bi_json_1",
                    sequenceNumber = 1,
                    rawValue = "0042-ORDER",
                    format = DetectedBarcodeFormat.CODE_128,
                    sourceType = BatchSourceType.IMAGE,
                    sourceImageName = "label.jpg",
                    timestampEpochMs = 1_700_000_000_000L,
                    formattedTime = "14:13:20",
                )
            ),
        )

        val jsonText = LocalFileExportService.formatBatchResultsJson(
            session = session,
            exportTimestampEpochMs = 1_700_000_005_000L,
        )
        val parsed = JSONObject(jsonText)
        assertEquals("bi_json_1", parsed.getString("batchId"))
        assertEquals(1_700_000_005_000L, parsed.getLong("exportTimestampEpochMs"))
        assertTrue(parsed.getString("exportTimestampIso").endsWith("Z"))
        assertEquals(1, parsed.getInt("totalCount"))

        val results = parsed.getJSONArray("results")
        assertEquals(1, results.length())
        val first = results.getJSONObject(0)
        assertEquals(1, first.getInt("sequenceNumber"))
        assertEquals("0042-ORDER", first.getString("rawValue"))
        assertEquals("Code 128", first.getString("format"))
        assertEquals("Barcode", first.getString("category"))
        assertEquals("Gambar", first.getString("sourceType"))
        assertEquals("label.jpg", first.getString("sourceImageName"))
    }

    // Scenario 17: History integration saves selected/all batch items and enforces history limit
    @Test
    fun `scenario 17 saving batch results persists into repository history cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(true)
        vm.startBatchCameraSession()
        vm.onBatchFrameDetected(
            detections = listOf(
                RawCameraBarcodeDetection("HIST-1", DetectedBarcodeFormat.QR_CODE, null, 200_000L),
                RawCameraBarcodeDetection("HIST-2", DetectedBarcodeFormat.CODE_128, null, 200_000L),
            ),
            frameMeta = CameraFrameMeta(720, 1280, 0),
        )

        // Select only item #2 and save to history
        val item2Id = vm.scannerState.value.batchScanner.items[1].id
        vm.toggleBatchItemSelection(item2Id)
        vm.saveBatchResultsToHistory()
        runCurrent()

        val savedHistory = storage.historyItemsFlow.first()
        assertEquals(1, savedHistory.size)
        assertEquals("HIST-2", savedHistory.first().content)
        assertTrue(savedHistory.first().parsingSummary.contains("Batch"))
    }

    // Scenario 18: Background / foreground camera lifecycle pauses and restores batch session cleanly
    @Test
    fun `scenario 18 background and foreground camera lifecycle pauses and preserves batch items`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.onPermissionRequestResult(true)
        vm.startBatchCameraSession()
        val batchIdBefore = vm.scannerState.value.batchScanner.batchId
        assertNotNull(batchIdBefore)

        vm.onBatchFrameDetected(
            detections = listOf(RawCameraBarcodeDetection("LIFE-1", DetectedBarcodeFormat.QR_CODE, null, 200_000L)),
            frameMeta = CameraFrameMeta(720, 1280, 0),
        )

        // Simulate app going to background
        vm.onCameraStoppedByLifecycle()
        val pausedState = vm.scannerState.value
        assertFalse(pausedState.isScanningActive)
        assertEquals(BatchProcessingStatus.CAMERA_PAUSED, pausedState.batchScanner.status)
        assertEquals(batchIdBefore, pausedState.batchScanner.batchId)
        assertEquals(1, pausedState.batchScanner.totalCount)

        // Resume when app returns to foreground
        vm.resumeBatchCameraSession()
        val resumedState = vm.scannerState.value
        assertTrue(resumedState.isScanningActive)
        assertEquals(BatchProcessingStatus.CAMERA_SCANNING, resumedState.batchScanner.status)
        assertEquals(1, resumedState.batchScanner.totalCount)
    }

    @Test
    fun `overlay bounding box mapping converts FILL_CENTER coordinates accurately`() {
        // Frame 1000x1000 displayed in 500x1000 viewport -> scale = 1.0, x cropped by 250 on each side
        val mapped = mapBoundingBoxToPreviewViewport(
            box = BoundingBoxRect(left = 350f, top = 200f, right = 650f, bottom = 500f),
            frameMeta = CameraFrameMeta(uprightWidth = 1000, uprightHeight = 1000, rotationDegrees = 0),
            viewWidth = 500f,
            viewHeight = 1000f,
        )
        assertNotNull(mapped)
        assertEquals(100f, mapped!!.left, 0.5f)
        assertEquals(200f, mapped.top, 0.5f)
        assertEquals(400f, mapped.right, 0.5f)
        assertEquals(500f, mapped.bottom, 0.5f)

        // Out of bounds frame returns null instead of crashing
        assertNull(
            mapBoundingBoxToPreviewViewport(
                box = BoundingBoxRect(0f, 0f, 10f, 10f),
                frameMeta = CameraFrameMeta(0, 1000, 0),
                viewWidth = 500f,
                viewHeight = 1000f,
            )
        )
    }

    @Test
    fun `batch camera and results compose UI renders interactive controls cleanly`() {
        val sampleItems = listOf(
            BatchDetectedItem(
                id = "ui_1",
                batchId = "bs_ui",
                sequenceNumber = 1,
                rawValue = "https://felscan.app/ui-batch-test-long-content-to-trigger-detail-expand-button-cleanly-here",
                format = DetectedBarcodeFormat.QR_CODE,
                sourceType = BatchSourceType.CAMERA,
                timestampEpochMs = 200_000L,
                formattedTime = "10:15:00",
            ),
            BatchDetectedItem(
                id = "ui_2",
                batchId = "bs_ui",
                sequenceNumber = 2,
                rawValue = "8991234567890",
                format = DetectedBarcodeFormat.EAN_13,
                sourceType = BatchSourceType.IMAGE,
                sourceImageName = "product.png",
                timestampEpochMs = 200_000L,
                formattedTime = "10:15:02",
            ),
        )

        var finishTriggered = false
        var exportFormatTriggered: BatchExportFormat? = null
        var safUsed = false

        composeRule.setContent {
            FelScanTheme(darkTheme = false) {
                BatchResultsModalSheet(
                    session = BatchScannerSessionState(
                        isOpen = true,
                        batchId = "bs_ui",
                        entryMode = BatchScanEntryMode.IMAGE,
                        status = BatchProcessingStatus.COMPLETED,
                        processedImagesCount = 2,
                        totalImagesToProcess = 2,
                        duplicatesRemovedCount = 1,
                        items = sampleItems,
                        isShowingResults = true,
                    ),
                    onToggleSelection = {},
                    onSelectAll = {},
                    onDeselectAll = {},
                    onToggleExpand = {},
                    onDeleteSelected = {},
                    onRemoveDuplicates = {},
                    onCopySingle = {},
                    onCopySelectedOrAll = {},
                    onInspectItem = {},
                    onSaveToHistory = {},
                    onExportFormat = { fmt, saf ->
                        exportFormatTriggered = fmt
                        safUsed = saf
                    },
                    onShareFormat = {},
                    onStartNewScan = { finishTriggered = true },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("batch_results_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_stat_total").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_export_dest_saf").performScrollTo().performClick()
        composeRule.onNodeWithTag("batch_export_json_button").performScrollTo().performClick()
        assertEquals(BatchExportFormat.JSON, exportFormatTriggered)
        assertTrue(safUsed)

        composeRule.onNodeWithTag("batch_results_new_scan_button").performScrollTo().performClick()
        assertTrue(finishTriggered)
    }

    @Test
    fun `batch camera live panel and paused lifecycle card render on FullscreenCameraScanner`() {
        var resumeClicked = false
        composeRule.setContent {
            FelScanTheme(darkTheme = true) {
                FullscreenCameraScanner(
                    isScanningActive = false,
                    isCameraBound = false,
                    isTorchEnabled = false,
                    isDecodingImage = false,
                    permissionStatus = CameraPermissionStatus.GRANTED,
                    scanMode = ScanMode.BATCH,
                    batchSession = BatchScannerSessionState(
                        isOpen = true,
                        batchId = "bs_cam",
                        entryMode = BatchScanEntryMode.CAMERA,
                        status = BatchProcessingStatus.CAMERA_PAUSED,
                        items = listOf(
                            BatchDetectedItem(
                                id = "c1",
                                batchId = "bs_cam",
                                sequenceNumber = 1,
                                rawValue = "CAM-QR-1",
                                format = DetectedBarcodeFormat.QR_CODE,
                                sourceType = BatchSourceType.CAMERA,
                                timestampEpochMs = 200_000L,
                                formattedTime = "10:20:00",
                            )
                        ),
                    ),
                    onPreviewViewCreated = {},
                    onTapToFocus = {},
                    onToggleTorch = {},
                    onPickGallery = {},
                    onCloseScanner = {},
                    onRequestPermission = {},
                    onOpenAppSettings = {},
                    onResumeBatchCamera = { resumeClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("batch_camera_live_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_overlay_resume_button").performClick()
        assertTrue(resumeClicked)
    }

    @Test
    fun `batch image scanner screen displays queue count and start button`() {
        var startClicked = false
        composeRule.setContent {
            FelScanTheme(darkTheme = false) {
                BatchImageScannerScreen(
                    session = BatchScannerSessionState(
                        isOpen = true,
                        entryMode = BatchScanEntryMode.IMAGE,
                        selectedImages = listOf(
                            SelectedBatchImage("1", Uri.parse("file:///a.png"), "a.png"),
                            SelectedBatchImage("2", Uri.parse("file:///b.png"), "b.png"),
                        ),
                    ),
                    contentPadding = PaddingValues(),
                    onBack = {},
                    onSwitchToCameraBatch = {},
                    onPickSingleImage = {},
                    onPickMultipleImages = {},
                    onRemoveSelectedImage = {},
                    onClearSelectedImages = {},
                    onSelectPolicy = {},
                    onStartProcessing = { startClicked = true },
                    onCancelProcessing = {},
                    onOpenResults = {},
                )
            }
        }

        composeRule.onNodeWithTag("batch_image_scanner_screen").assertIsDisplayed()
        composeRule.onNodeWithText("2 foto").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_start_image_process_button").performScrollTo().performClick()
        assertTrue(startClicked)
    }
}
