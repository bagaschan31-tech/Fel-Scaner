package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import com.example.data.local.LocalStorageService
import com.example.data.local.db.FelScanDatabase
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.CodeFormat
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistorySource
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import com.example.model.ScannerUiState
import com.example.service.generator.GeneratorConfig
import com.example.model.ThemeCustomizationSettings
import com.example.model.ThemeMode
import com.example.ui.components.FelScanLoadingIndicator
import com.example.ui.components.FelScanTopBar
import com.example.ui.components.HistoryItemCard
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.FelScanTheme
import com.example.ui.theme.MotionConfig
import com.example.util.Constants
import com.example.viewmodel.GeneratorUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private class Phase5FakeStorage : LocalStorageService {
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5PolishAndRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var appContext: Context
    private lateinit var db: FelScanDatabase

    @Before
    fun setUp() {
        appContext = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(appContext, FelScanDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `01 version constants and motion config reduced motion behave deterministically`() {
        assertEquals("FelScan", Constants.APP_NAME)
        assertEquals("Smart QR & Barcode", Constants.APP_TAGLINE)
        assertEquals("2.0.0", Constants.APP_VERSION)
        assertEquals(BuildConfig.VERSION_NAME, Constants.APP_VERSION)
        assertEquals(2, BuildConfig.VERSION_CODE)
        assertEquals("com.aistudio.felscan.qxmpzk", BuildConfig.APPLICATION_ID)

        val normalMotion = MotionConfig(animationsEnabled = true, reducedMotion = false)
        assertEquals(210, normalMotion.duration(210))

        val reducedMotion = MotionConfig(animationsEnabled = true, reducedMotion = true)
        assertEquals(0, reducedMotion.duration(210))

        val disabledMotion = MotionConfig(animationsEnabled = false, reducedMotion = false)
        assertEquals(0, disabledMotion.duration(210))
    }

    @Test
    fun `02 dashboard hierarchy renders hero, quick modes, generator shortcuts, recent scans, and history access`() {
        val sampleScans = listOf(
            ScanHistoryItem(
                id = "r1",
                content = "https://felscan.app/doc/1",
                format = CodeFormat.QR_CODE,
                categoryLabel = "QR Code",
                createdAtEpochMs = 2000L,
                formattedTime = "31 Des 2026, 09:00",
                fieldCount = 0,
                parsingSummary = "URL",
                detailedFormat = DetectedBarcodeFormat.QR_CODE,
                source = HistorySource.CAMERA,
            ),
            ScanHistoryItem(
                id = "r2",
                content = "8992761123451",
                format = CodeFormat.BARCODE,
                categoryLabel = "EAN-13",
                createdAtEpochMs = 1000L,
                formattedTime = "31 Des 2026, 08:45",
                fieldCount = 0,
                parsingSummary = "Barcode",
                detailedFormat = DetectedBarcodeFormat.EAN_13,
                source = HistorySource.GALLERY,
            ),
        )

        var historyOpened = false
        var batchOpened = false
        var shortcutFormat: DetectedBarcodeFormat? = null
        var inspectedDetailId: String? = null
        var showRecent by mutableStateOf(true)

        composeRule.setContent {
            FelScanTheme(darkTheme = false) {
                ScanScreen(
                    state = ScannerUiState(scanMode = ScanMode.SINGLE),
                    lastScan = if (showRecent) sampleScans.first() else null,
                    recentScans = if (showRecent) sampleScans else emptyList(),
                    onOpenHistoryTab = { historyOpened = true },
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
                    onOpenLastScanDetail = { inspectedDetailId = it.id },
                    onShortcutGenerator = { shortcutFormat = it },
                    onShortcutBatch = {},
                    onShowToast = { _, _ -> },
                    onOpenBatchScanner = { batchOpened = true },
                )
            }
        }

        composeRule.onNodeWithTag("home_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_pick_image_button").assertIsDisplayed()
        composeRule.onNodeWithTag("scan_continuous_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("scan_batch_scanner_button").performScrollTo().performClick()
        assertTrue(batchOpened)

        composeRule.onNodeWithTag("home_shortcut_qr").performScrollTo().performClick()
        assertEquals(DetectedBarcodeFormat.QR_CODE, shortcutFormat)

        composeRule.onNodeWithTag("home_shortcut_barcode").performScrollTo().performClick()
        assertEquals(DetectedBarcodeFormat.CODE_128, shortcutFormat)

        composeRule.onNodeWithTag("home_shortcut_batch").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("home_last_scan_card").performScrollTo().performClick()
        assertEquals("r1", inspectedDetailId)

        composeRule.onNodeWithTag("home_recent_scan_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_open_history_button").performScrollTo().performClick()
        assertTrue(historyOpened)

        composeRule.runOnIdle { showRecent = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_empty_history_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `03 topbar quick theme toggle, reduced motion loading indicator, and generator contrast warning work cleanly`() {
        var stage by mutableIntStateOf(0)
        var themeToggleClicks = 0
        var settingsClicks = 0

        composeRule.setContent {
            FelScanTheme(
                customization = ThemeCustomizationSettings(
                    reducedMotion = true,
                    animationsEnabled = false,
                )
            ) {
                when (stage) {
                    0 -> FelScanTopBar(
                        themeMode = ThemeMode.LIGHT,
                        onToggleTheme = { themeToggleClicks++ },
                        onOpenSettings = { settingsClicks++ },
                    )
                    1 -> FelScanLoadingIndicator(label = "Memproses tanpa animasi berlebih...")
                    2 -> GeneratorScreen(
                        state = GeneratorUiState(
                            config = GeneratorConfig(
                                format = DetectedBarcodeFormat.QR_CODE,
                                codeColorArgb = AndroidColor.WHITE,
                                backgroundColorArgb = AndroidColor.WHITE,
                            ),
                            inputData = "TEST-CONTRAST",
                        ),
                        previewBitmap = null,
                        onSelectFormat = {},
                        onInputChange = {},
                        onSelectResolution = {},
                        onSelectMargin = {},
                        onSelectCodeColor = {},
                        onSelectBackgroundColor = {},
                        onSelectErrorCorrection = {},
                        onGenerateClick = {},
                        onDownloadPngClick = {},
                        onSharePngClick = {},
                        onCopyDataClick = {},
                        onResetClick = {},
                        contentPadding = PaddingValues(),
                    )
                    else -> HistoryItemCard(
                        item = ScanHistoryItem(
                            id = "card_1",
                            content = "FELSCAN|2.0|PROD",
                            format = CodeFormat.QR_CODE,
                            categoryLabel = "QR Code",
                            createdAtEpochMs = 1000L,
                            formattedTime = "31 Des 2026",
                            fieldCount = 3,
                            parsingSummary = "3 Field (|)",
                            detailedFormat = DetectedBarcodeFormat.QR_CODE,
                            source = HistorySource.CAMERA,
                            notes = "Siap rilis",
                        ),
                        folderName = "Produksi",
                        folderColorArgb = 0xFF174D3D.toInt(),
                        onDetailClick = {},
                        onCopyClick = {},
                        onDeleteClick = {},
                        onToggleFavorite = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("theme_quick_toggle_button").assertIsDisplayed().performClick()
        assertEquals(1, themeToggleClicks)
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed().performClick()
        assertEquals(1, settingsClicks)

        composeRule.runOnIdle { stage = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loading_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Memproses tanpa animasi berlebih...").assertIsDisplayed()

        composeRule.runOnIdle { stage = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generator_advanced_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("generator_contrast_warning").performScrollTo().assertIsDisplayed()

        composeRule.runOnIdle { stage = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Produksi").assertIsDisplayed()
        composeRule.onNodeWithText("3 Field").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Salin data riwayat").assertIsDisplayed()
    }
}
