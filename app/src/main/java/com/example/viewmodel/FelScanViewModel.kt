package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.BackupConflictStrategy
import com.example.model.BatchDetectedItem
import com.example.model.BatchDuplicatePolicy
import com.example.model.BatchEntry
import com.example.model.BatchExportFormat
import com.example.model.BatchProcessingStatus
import com.example.model.BatchScanEntryMode
import com.example.model.BatchScannerSessionState
import com.example.model.BatchSourceType
import com.example.model.CameraFrameMeta
import com.example.model.CameraPermissionStatus
import com.example.model.ConfirmDialogState
import com.example.model.ContinuousScanItem
import com.example.model.ContinuousSessionState
import com.example.model.ContinuousSessionStatus
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistoryBackupParseOutcome
import com.example.model.HistoryBackupPreview
import com.example.model.HistoryCapacity
import com.example.model.HistoryDateRangeFilter
import com.example.model.HistoryExportFormat
import com.example.model.HistoryFolder
import com.example.model.HistoryFolderFilter
import com.example.model.HistoryPagedResult
import com.example.model.HistoryQuery
import com.example.model.HistorySortOrder
import com.example.model.HistorySource
import com.example.model.HistorySourceFilter
import com.example.model.HistoryStorageStats
import com.example.model.HistoryTypeFilter
import com.example.model.LiquidGlassThemePreset
import com.example.model.RawCameraBarcodeDetection
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ScannerError
import com.example.model.ScannerUiState
import com.example.model.SelectedBatchImage
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemeCustomizationSettings
import com.example.model.ThemeMode
import com.example.model.ToastMessage
import com.example.model.ToastTone
import com.example.service.batch.BatchCameraDedupEngine
import com.example.service.batch.BatchProcessor
import com.example.service.batch.BatchScanProcessor
import com.example.service.export.HistoryBackupService
import com.example.service.export.LocalFileExportService
import com.example.service.generator.BarcodeGenerationResult
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.BarcodeValidationResult
import com.example.service.generator.GeneratorConfig
import com.example.service.generator.QrErrorCorrection
import com.example.service.parser.SmartParser
import com.example.service.scanner.ContinuousDuplicateTracker
import com.example.service.scanner.ImageBarcodeScanner
import com.example.service.scanner.ImageMultiScanOutcome
import com.example.service.scanner.ImageScanOutcome
import com.example.service.scanner.NoOpSmartParserHook
import com.example.service.scanner.ScanTimestampFormatter
import com.example.service.scanner.SmartParserHook
import com.example.util.Constants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GeneratorUiState(
    val inputData: String = "",
    val config: GeneratorConfig = GeneratorConfig(),
    val validationError: String? = null,
)

data class BatchUiState(
    val multilineInput: String = "",
    val config: GeneratorConfig = GeneratorConfig(),
    val stagedItems: List<BatchEntry> = emptyList(),
    val hasProcessed: Boolean = false,
    val isZipInProgress: Boolean = false,
    val zipProgress: Float = 0f,
) {
    val totalCount: Int get() = stagedItems.size
    val successCount: Int get() = stagedItems.count { it.isValid == true }
    val failedCount: Int get() = stagedItems.count { it.isValid == false }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FelScanViewModel(
    private val repository: FelScanRepository,
    private val smartParserHook: SmartParserHook = NoOpSmartParserHook(),
    private val timeProviderMs: () -> Long = { System.currentTimeMillis() },
    private val processingDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    val appSettings: StateFlow<AppSettings> = repository.appSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings(),
    )

    val themeMode: StateFlow<ThemeMode> = appSettings
        .map { it.themeMode }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ThemeMode.LIGHT,
        )

    val themeCustomization: StateFlow<ThemeCustomizationSettings> = appSettings
        .map { it.themeCustomization }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ThemeCustomizationSettings(),
        )

    val historyItems: StateFlow<List<ScanHistoryItem>> = repository.historyItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _historyQuery = MutableStateFlow(HistoryQuery(referenceNowEpochMs = timeProviderMs()))
    val historyQuery: StateFlow<HistoryQuery> = _historyQuery.asStateFlow()

    val historyPaged: StateFlow<HistoryPagedResult> = _historyQuery
        .flatMapLatest { query -> repository.observeHistoryPaged(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryPagedResult(),
        )

    val historyFolders: StateFlow<List<HistoryFolder>> = repository.folders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val storageStats: StateFlow<HistoryStorageStats> = repository
        .observeStorageStats(historyPaged.map { it.totalMatchingCount })
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryStorageStats(),
        )

    val historyCapacity: StateFlow<HistoryCapacity> = combine(
        storageStats,
        appSettings,
    ) { stats, settings ->
        HistoryCapacity(count = stats.totalRecords, max = settings.historyMaxRecords)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryCapacity(count = 0, max = 0),
    )

    private val _selectedHistoryIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedHistoryIds: StateFlow<Set<String>> = _selectedHistoryIds.asStateFlow()

    private val _isHistorySelectionMode = MutableStateFlow(false)
    val isHistorySelectionMode: StateFlow<Boolean> = _isHistorySelectionMode.asStateFlow()

    private val _backupPreviewState = MutableStateFlow<HistoryBackupPreview?>(null)
    val backupPreviewState: StateFlow<HistoryBackupPreview?> = _backupPreviewState.asStateFlow()

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _generatorState = MutableStateFlow(GeneratorUiState())
    val generatorState: StateFlow<GeneratorUiState> = _generatorState.asStateFlow()

    private val _generatorPreviewBitmap = MutableStateFlow<Bitmap?>(null)
    val generatorPreviewBitmap: StateFlow<Bitmap?> = _generatorPreviewBitmap.asStateFlow()

    private val _batchState = MutableStateFlow(BatchUiState())
    val batchState: StateFlow<BatchUiState> = _batchState.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _toastMessage = MutableStateFlow<ToastMessage?>(null)
    val toastMessage: StateFlow<ToastMessage?> = _toastMessage.asStateFlow()

    private val _confirmDialog = MutableStateFlow<ConfirmDialogState?>(null)
    val confirmDialog: StateFlow<ConfirmDialogState?> = _confirmDialog.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var toastJob: Job? = null
    private var batchProcessingJob: Job? = null
    private var lastCapturedKey: String? = null
    private var lastCapturedAtMs: Long = 0L
    private val duplicateTracker = ContinuousDuplicateTracker()
    private val batchCameraEngine = BatchCameraDedupEngine()
    private val batchImageDecoder by lazy { ImageBarcodeScanner(ioDispatcher) }
    private var nextContinuousSequence = 1
    private var nextBatchSequence = 1

    init {
        viewModelScope.launch {
            repository.ensureLegacyMigrated()
            val saved = repository.appSettings.first()
            applySettingsDefaults(saved)
            if (saved.historyAutoCleanup) {
                repository.applyRetentionPolicy(saved, nowEpochMs = timeProviderMs())
            }
        }
    }

    private fun applySettingsDefaults(settings: AppSettings) {
        _scannerState.update { state ->
            if (!state.batchScanner.isOpen) {
                state.copy(
                    batchScanner = state.batchScanner.copy(
                        duplicatePolicy = settings.batchDuplicatePolicy,
                    )
                )
            } else {
                state
            }
        }
        _generatorState.update { state ->
            val defaultCodeColor = if (state.config.format == DetectedBarcodeFormat.QR_CODE) {
                settings.defaultQrColorArgb
            } else {
                settings.defaultBarcodeColorArgb
            }
            state.copy(
                config = state.config.copy(
                    resolutionPx = settings.defaultPngResolution,
                    codeColorArgb = defaultCodeColor,
                )
            )
        }
        _batchState.update { state ->
            val defaultCodeColor = if (state.config.format == DetectedBarcodeFormat.QR_CODE) {
                settings.defaultQrColorArgb
            } else {
                settings.defaultBarcodeColorArgb
            }
            state.copy(
                config = state.config.copy(
                    resolutionPx = settings.defaultPngResolution,
                    codeColorArgb = defaultCodeColor,
                )
            )
        }
    }

    fun syncCameraPermission(granted: Boolean) {
        _scannerState.update { state ->
            state.copy(
                permissionStatus = if (granted) {
                    CameraPermissionStatus.GRANTED
                } else {
                    CameraPermissionStatus.DENIED
                },
                error = if (granted && state.error is ScannerError.PermissionDenied) null else state.error,
            )
        }
    }

    fun onPermissionRequestResult(granted: Boolean) {
        syncCameraPermission(granted)
        if (granted) {
            val current = _scannerState.value
            when (current.scanMode) {
                ScanMode.CONTINUOUS -> {
                    if (current.continuousSession.status == ContinuousSessionStatus.PAUSED) {
                        resumeContinuousSession()
                    } else {
                        startContinuousSession()
                    }
                }
                ScanMode.BATCH -> {
                    if (current.batchScanner.status == BatchProcessingStatus.CAMERA_PAUSED) {
                        resumeBatchCameraSession()
                    } else {
                        startBatchCameraSession()
                    }
                }
                ScanMode.SINGLE -> startScanning()
            }
        } else {
            _scannerState.update {
                it.copy(
                    isScanningActive = false,
                    isCameraBound = false,
                    isCameraBusy = false,
                    error = ScannerError.PermissionDenied,
                )
            }
            showToast(ScannerError.PermissionDenied.userMessage, ToastTone.WARNING)
        }
    }

    fun setScanMode(mode: ScanMode) {
        val current = _scannerState.value
        if (current.scanMode == mode) return

        // Close any active Continuous session when leaving CONTINUOUS mode
        if (current.scanMode == ScanMode.CONTINUOUS && mode != ScanMode.CONTINUOUS) {
            if (current.continuousSession.status == ContinuousSessionStatus.SCANNING ||
                current.continuousSession.status == ContinuousSessionStatus.PAUSED
            ) {
                duplicateTracker.resetSession()
                nextContinuousSequence = 1
                _scannerState.update {
                    it.copy(continuousSession = ContinuousSessionState())
                }
            }
        }

        // Clear Batch overlay/flags when leaving BATCH mode for another mode
        if (current.scanMode == ScanMode.BATCH && mode != ScanMode.BATCH) {
            batchProcessingJob?.cancel()
            batchCameraEngine.resetSession()
            nextBatchSequence = 1
            _scannerState.update {
                it.copy(
                    batchScanner = BatchScannerSessionState(
                        duplicatePolicy = appSettings.value.batchDuplicatePolicy,
                    ),
                )
            }
        }

        when (mode) {
            ScanMode.CONTINUOUS -> {
                if (current.isScanningActive) {
                    startContinuousSession()
                } else {
                    _scannerState.update {
                        it.copy(
                            scanMode = ScanMode.CONTINUOUS,
                            error = null,
                        )
                    }
                }
            }
            ScanMode.BATCH -> {
                if (current.isScanningActive) {
                    startBatchCameraSession()
                } else {
                    _scannerState.update {
                        it.copy(
                            scanMode = ScanMode.BATCH,
                            error = null,
                        )
                    }
                }
            }
            ScanMode.SINGLE -> {
                _scannerState.update {
                    it.copy(
                        scanMode = ScanMode.SINGLE,
                        continuousSession = ContinuousSessionState(),
                        error = null,
                    )
                }
            }
        }
    }

    fun startScanning() {
        val current = _scannerState.value
        if (current.scanMode == ScanMode.CONTINUOUS) {
            when (current.continuousSession.status) {
                ContinuousSessionStatus.PAUSED -> resumeContinuousSession()
                ContinuousSessionStatus.SCANNING -> Unit
                ContinuousSessionStatus.IDLE, ContinuousSessionStatus.FINISHED -> startContinuousSession()
            }
            return
        }
        if (current.scanMode == ScanMode.BATCH) {
            when (current.batchScanner.status) {
                BatchProcessingStatus.CAMERA_PAUSED -> resumeBatchCameraSession()
                BatchProcessingStatus.CAMERA_SCANNING -> Unit
                else -> startBatchCameraSession()
            }
            return
        }
        if (current.isScanningActive || current.isCameraBusy) {
            return
        }
        if (current.permissionStatus != CameraPermissionStatus.GRANTED) {
            _scannerState.update { it.copy(error = ScannerError.PermissionDenied) }
            return
        }
        _scannerState.update {
            it.copy(
                scanMode = ScanMode.SINGLE,
                isScanningActive = true,
                isCameraBusy = true,
                isReadingPaused = false,
                currentResult = null,
                error = null,
            )
        }
    }

    fun startContinuousSession() {
        val current = _scannerState.value
        if (current.permissionStatus != CameraPermissionStatus.GRANTED) {
            _scannerState.update {
                it.copy(
                    scanMode = ScanMode.CONTINUOUS,
                    isScanningActive = false,
                    isCameraBound = false,
                    isCameraBusy = false,
                    error = ScannerError.PermissionDenied,
                )
            }
            return
        }

        duplicateTracker.resetSession()
        nextContinuousSequence = 1
        val now = timeProviderMs()
        val sessionId = "cs_${ScanTimestampFormatter.newId().take(8)}"
        _scannerState.update {
            it.copy(
                scanMode = ScanMode.CONTINUOUS,
                isScanningActive = true,
                isCameraBusy = !it.isCameraBound,
                isReadingPaused = false,
                currentResult = null,
                error = null,
                continuousSession = ContinuousSessionState(
                    sessionId = sessionId,
                    status = ContinuousSessionStatus.SCANNING,
                    startedAtEpochMs = now,
                    formattedStartTime = ScanTimestampFormatter.format(now),
                ),
            )
        }
    }

    fun pauseContinuousSession() {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.CONTINUOUS ||
            current.continuousSession.status != ContinuousSessionStatus.SCANNING
        ) {
            return
        }
        _scannerState.update {
            it.copy(
                isReadingPaused = true,
                continuousSession = it.continuousSession.copy(
                    status = ContinuousSessionStatus.PAUSED,
                ),
            )
        }
    }

    fun resumeContinuousSession() {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.CONTINUOUS ||
            current.continuousSession.status != ContinuousSessionStatus.PAUSED
        ) {
            return
        }
        if (current.permissionStatus != CameraPermissionStatus.GRANTED) {
            _scannerState.update { it.copy(error = ScannerError.PermissionDenied) }
            return
        }
        duplicateTracker.resetFramePresence()
        _scannerState.update {
            it.copy(
                isScanningActive = true,
                isCameraBusy = !it.isCameraBound,
                isReadingPaused = false,
                error = null,
                continuousSession = it.continuousSession.copy(
                    status = ContinuousSessionStatus.SCANNING,
                ),
            )
        }
    }

    fun finishContinuousSession() {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.CONTINUOUS) {
            stopScanning()
            return
        }
        val session = current.continuousSession
        val now = timeProviderMs()
        _scannerState.update {
            it.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                isReadingPaused = true,
                continuousSession = session.copy(
                    status = ContinuousSessionStatus.FINISHED,
                    finishedAtEpochMs = now,
                    formattedFinishTime = ScanTimestampFormatter.format(now),
                    inspectedItem = null,
                ),
            )
        }
        if (session.items.isEmpty()) {
            showToast("Sesi continuous selesai. Belum ada kode terbaca.", ToastTone.INFO)
        }
    }

    fun stopScanning() {
        _scannerState.update {
            it.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                isReadingPaused = false,
            )
        }
    }

    fun onCameraStoppedByLifecycle() {
        _scannerState.update { state ->
            val updatedContinuous = if (state.scanMode == ScanMode.CONTINUOUS &&
                state.continuousSession.status == ContinuousSessionStatus.SCANNING
            ) {
                state.continuousSession.copy(status = ContinuousSessionStatus.PAUSED)
            } else {
                state.continuousSession
            }
            val updatedBatch = if (state.scanMode == ScanMode.BATCH &&
                state.batchScanner.status == BatchProcessingStatus.CAMERA_SCANNING
            ) {
                state.batchScanner.copy(
                    status = BatchProcessingStatus.CAMERA_PAUSED,
                    liveOverlayBoxes = emptyList(),
                )
            } else {
                state.batchScanner.copy(liveOverlayBoxes = emptyList())
            }
            val shouldPauseReading = (state.scanMode == ScanMode.CONTINUOUS &&
                (updatedContinuous.status == ContinuousSessionStatus.PAUSED ||
                    updatedContinuous.status == ContinuousSessionStatus.FINISHED)) ||
                (state.scanMode == ScanMode.BATCH &&
                    updatedBatch.status == BatchProcessingStatus.CAMERA_PAUSED)
            state.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                isReadingPaused = if (state.scanMode == ScanMode.SINGLE) state.isReadingPaused else shouldPauseReading,
                continuousSession = updatedContinuous,
                batchScanner = updatedBatch,
            )
        }
    }

    fun onCameraBound(hasFlashUnit: Boolean) {
        _scannerState.update {
            it.copy(
                isCameraBound = true,
                isCameraBusy = false,
                hasFlashUnit = hasFlashUnit,
                error = null,
            )
        }
    }

    fun onCameraError(error: ScannerError) {
        _scannerState.update { state ->
            val updatedContinuous = if (state.scanMode == ScanMode.CONTINUOUS &&
                state.continuousSession.status == ContinuousSessionStatus.SCANNING
            ) {
                state.continuousSession.copy(status = ContinuousSessionStatus.PAUSED)
            } else {
                state.continuousSession
            }
            val updatedBatch = if (state.scanMode == ScanMode.BATCH &&
                state.batchScanner.status == BatchProcessingStatus.CAMERA_SCANNING
            ) {
                state.batchScanner.copy(
                    status = BatchProcessingStatus.CAMERA_PAUSED,
                    liveOverlayBoxes = emptyList(),
                )
            } else {
                state.batchScanner
            }
            state.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                error = error,
                continuousSession = updatedContinuous,
                batchScanner = updatedBatch,
            )
        }
        showToast(error.userMessage, ToastTone.WARNING)
    }

    fun onTorchToggled(result: Result<Boolean>) {
        result.fold(
            onSuccess = { enabled ->
                _scannerState.update { it.copy(isTorchEnabled = enabled) }
                showToast(
                    if (enabled) "Flashlight dinyalakan" else "Flashlight dimatikan",
                    ToastTone.INFO,
                )
            },
            onFailure = {
                _scannerState.update { it.copy(isTorchEnabled = false, error = ScannerError.TorchUnavailable) }
                showToast(ScannerError.TorchUnavailable.userMessage, ToastTone.WARNING)
            },
        )
    }

    fun onCodeDetected(result: ScanResult) {
        val current = _scannerState.value
        if (current.scanMode == ScanMode.CONTINUOUS) {
            onContinuousCodeDetected(result)
            return
        }
        if (current.isReadingPaused && current.currentResult != null) {
            return
        }

        val now = timeProviderMs()
        val dedupKey = "${result.format.name}:${result.rawValue}"
        if (dedupKey == lastCapturedKey && (now - lastCapturedAtMs) < Constants.SCAN_DEDUP_WINDOW_MS) {
            return
        }
        lastCapturedKey = dedupKey
        lastCapturedAtMs = now

        _scannerState.update {
            it.copy(
                isReadingPaused = true,
                currentResult = result,
                error = null,
            )
        }

        smartParserHook.onRawScanCaptured(result)
        val parsed = SmartParser.parse(result.rawValue)

        viewModelScope.launch {
            repository.addHistoryRecord(
                ScanHistoryItem(
                    id = result.id,
                    content = result.rawValue,
                    format = result.format.codeFormat,
                    categoryLabel = result.format.displayName,
                    createdAtEpochMs = result.timestampEpochMs,
                    formattedTime = result.formattedTime,
                    fieldCount = parsed.fields.size,
                    parsingSummary = parsed.summaryLabel,
                    detailedFormat = result.format,
                    source = if (result.source == ScanSource.GALLERY) HistorySource.GALLERY else HistorySource.CAMERA,
                )
            )
        }

        showToast("${result.format.displayName} berhasil terbaca", ToastTone.SUCCESS)
    }

    fun onContinuousCodeDetected(result: ScanResult) {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.CONTINUOUS) return
        val session = current.continuousSession
        if (session.status != ContinuousSessionStatus.SCANNING) return
        if (current.isReadingPaused || session.inspectedItem != null) return
        if (!result.format.isSupported || result.rawValue.isEmpty()) return

        val now = timeProviderMs()
        val cooldownMs = appSettings.value.continuousCooldownMs
        if (!duplicateTracker.shouldAccept(result.format, result.rawValue, now, cooldownMs)) {
            return
        }

        smartParserHook.onRawScanCaptured(result)
        val parsed = SmartParser.parse(result.rawValue)
        val activeSessionId = session.sessionId ?: "cs_${ScanTimestampFormatter.newId().take(8)}"
        val seq = nextContinuousSequence++
        val item = ContinuousScanItem(
            id = result.id,
            sessionId = activeSessionId,
            sequenceNumber = seq,
            rawValue = result.rawValue,
            format = result.format,
            timestampEpochMs = now,
            formattedTime = ScanTimestampFormatter.format(now),
            fieldCount = parsed.fields.size,
            parsingSummary = parsed.summaryLabel,
        )

        _scannerState.update { state ->
            state.copy(
                error = null,
                continuousSession = state.continuousSession.copy(
                    sessionId = activeSessionId,
                    items = state.continuousSession.items + item,
                ),
            )
        }
    }

    fun inspectContinuousItem(item: ContinuousScanItem) {
        _scannerState.update { state ->
            state.copy(
                isReadingPaused = true,
                continuousSession = state.continuousSession.copy(inspectedItem = item),
            )
        }
    }

    fun closeInspectedContinuousItem() {
        _scannerState.update { state ->
            val shouldPause = state.continuousSession.status != ContinuousSessionStatus.SCANNING
            state.copy(
                isReadingPaused = shouldPause,
                continuousSession = state.continuousSession.copy(inspectedItem = null),
            )
        }
    }

    fun removeContinuousItem(id: String) {
        _scannerState.update { state ->
            state.copy(
                continuousSession = state.continuousSession.copy(
                    items = state.continuousSession.items.filterNot { it.id == id },
                    selectedIds = state.continuousSession.selectedIds - id,
                )
            )
        }
    }

    fun toggleContinuousItemSelection(id: String) {
        _scannerState.update { state ->
            val selected = state.continuousSession.selectedIds
            val next = if (id in selected) selected - id else selected + id
            state.copy(
                continuousSession = state.continuousSession.copy(selectedIds = next)
            )
        }
    }

    fun selectAllContinuousItems() {
        _scannerState.update { state ->
            val allIds = state.continuousSession.items.map { it.id }.toSet()
            val next = if (state.continuousSession.selectedIds == allIds) emptySet() else allIds
            state.copy(
                continuousSession = state.continuousSession.copy(selectedIds = next)
            )
        }
    }

    fun deleteSelectedContinuousItems() {
        val selected = _scannerState.value.continuousSession.selectedIds
        if (selected.isEmpty()) return
        _scannerState.update { state ->
            state.copy(
                continuousSession = state.continuousSession.copy(
                    items = state.continuousSession.items.filterNot { it.id in selected },
                    selectedIds = emptySet(),
                )
            )
        }
        showToast("${selected.size} item dihapus dari sesi", ToastTone.INFO)
    }

    fun saveContinuousSessionToHistory() {
        val session = _scannerState.value.continuousSession
        val targetItems = if (session.selectedIds.isNotEmpty()) {
            session.items.filter { it.id in session.selectedIds }
        } else {
            session.items
        }
        if (targetItems.isEmpty()) {
            showToast("Belum ada hasil untuk disimpan ke riwayat", ToastTone.WARNING)
            return
        }

        val records = targetItems.map { item ->
            ScanHistoryItem(
                id = item.id,
                content = item.rawValue,
                format = item.format.codeFormat,
                categoryLabel = item.format.displayName,
                createdAtEpochMs = item.timestampEpochMs,
                formattedTime = item.formattedTime,
                fieldCount = item.fieldCount,
                parsingSummary = item.parsingSummary,
                detailedFormat = item.format,
                source = HistorySource.CONTINUOUS,
                sessionId = item.sessionId,
            )
        }

        viewModelScope.launch {
            val savedCount = repository.addHistoryRecords(records)
            _scannerState.update { state ->
                state.copy(
                    continuousSession = state.continuousSession.copy(
                        savedToHistoryCount = savedCount,
                    )
                )
            }
            val limit = appSettings.value.historyMaxRecords
            if (limit > 0 && records.size > limit) {
                showToast(
                    "$savedCount item terbaru disimpan (batas riwayat $limit item)",
                    ToastTone.SUCCESS,
                )
            } else {
                showToast("$savedCount hasil disimpan ke riwayat", ToastTone.SUCCESS)
            }
        }
    }

    fun buildContinuousExportSession(): ContinuousSessionState {
        val session = _scannerState.value.continuousSession
        val filtered = if (session.selectedIds.isNotEmpty()) {
            session.items.filter { it.id in session.selectedIds }
        } else {
            session.items
        }
        return session.copy(items = filtered)
    }

    fun exportContinuousTxt(context: Context) {
        val exportSession = buildContinuousExportSession()
        if (exportSession.items.isEmpty()) {
            showToast("Tidak ada hasil untuk diekspor", ToastTone.WARNING)
            return
        }
        val text = LocalFileExportService.formatContinuousResultsTxt(exportSession)
        val fileName = "FelScan_Continuous_${timeProviderMs()}.txt"
        viewModelScope.launch {
            LocalFileExportService.saveTextToDownloads(context, text, fileName, "text/plain").fold(
                onSuccess = { saved ->
                    showToast("TXT tersimpan: ${saved.displayLocation}", ToastTone.SUCCESS)
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal mengekspor TXT", ToastTone.WARNING)
                },
            )
        }
    }

    fun exportContinuousCsv(context: Context) {
        val exportSession = buildContinuousExportSession()
        if (exportSession.items.isEmpty()) {
            showToast("Tidak ada hasil untuk diekspor", ToastTone.WARNING)
            return
        }
        val csv = LocalFileExportService.formatContinuousResultsCsv(exportSession)
        val fileName = "FelScan_Continuous_${timeProviderMs()}.csv"
        viewModelScope.launch {
            LocalFileExportService.saveTextToDownloads(context, csv, fileName, "text/csv").fold(
                onSuccess = { saved ->
                    showToast("CSV tersimpan: ${saved.displayLocation}", ToastTone.SUCCESS)
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal mengekspor CSV", ToastTone.WARNING)
                },
            )
        }
    }

    fun shareContinuousExport(context: Context, asCsv: Boolean) {
        val exportSession = buildContinuousExportSession()
        if (exportSession.items.isEmpty()) {
            showToast("Tidak ada hasil untuk dibagikan", ToastTone.WARNING)
            return
        }
        val content = if (asCsv) {
            LocalFileExportService.formatContinuousResultsCsv(exportSession)
        } else {
            LocalFileExportService.formatContinuousResultsTxt(exportSession)
        }
        val ext = if (asCsv) "csv" else "txt"
        val mime = if (asCsv) "text/csv" else "text/plain"
        runCatching {
            LocalFileExportService.shareFileBytes(
                context = context,
                bytes = content.toByteArray(Charsets.UTF_8),
                fileName = "FelScan_Continuous_${timeProviderMs()}.$ext",
                mimeType = mime,
                title = "Bagikan Hasil Continuous Scan (${ext.uppercase()})",
            )
        }.onFailure { err ->
            showToast(err.message ?: "Gagal membagikan file $ext", ToastTone.WARNING)
        }
    }

    fun dismissContinuousSummary() {
        duplicateTracker.resetSession()
        nextContinuousSequence = 1
        _scannerState.update {
            it.copy(
                scanMode = ScanMode.SINGLE,
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                isReadingPaused = false,
                continuousSession = ContinuousSessionState(),
                error = null,
            )
        }
    }

    // --- Phase 3: Advanced Multi QR & Barcode Batch Scanner ---

    fun openBatchScannerLanding(entryMode: BatchScanEntryMode? = null) {
        val savedPolicy = appSettings.value.batchDuplicatePolicy
        _scannerState.update { state ->
            state.copy(
                scanMode = ScanMode.BATCH,
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isReadingPaused = false,
                currentResult = null,
                error = null,
                batchScanner = BatchScannerSessionState(
                    isOpen = true,
                    entryMode = entryMode,
                    duplicatePolicy = savedPolicy,
                    status = BatchProcessingStatus.IDLE,
                ),
            )
        }
        if (entryMode == BatchScanEntryMode.CAMERA) {
            startBatchCameraSession()
        }
    }

    fun selectBatchEntryMode(entryMode: BatchScanEntryMode) {
        when (entryMode) {
            BatchScanEntryMode.CAMERA -> startBatchCameraSession()
            BatchScanEntryMode.IMAGE -> {
                batchProcessingJob?.cancel()
                _scannerState.update { state ->
                    val existingPolicy = state.batchScanner.duplicatePolicy
                    state.copy(
                        scanMode = ScanMode.BATCH,
                        isScanningActive = false,
                        isCameraBound = false,
                        isCameraBusy = false,
                        isTorchEnabled = false,
                        hasFlashUnit = false,
                        isReadingPaused = false,
                        error = null,
                        batchScanner = state.batchScanner.copy(
                            isOpen = true,
                            entryMode = BatchScanEntryMode.IMAGE,
                            duplicatePolicy = existingPolicy,
                            status = BatchProcessingStatus.IDLE,
                            isShowingResults = false,
                            liveOverlayBoxes = emptyList(),
                            liveFrameMeta = null,
                        ),
                    )
                }
            }
        }
    }

    fun closeBatchScanner() {
        batchProcessingJob?.cancel()
        batchProcessingJob = null
        batchCameraEngine.resetSession()
        nextBatchSequence = 1
        _scannerState.update {
            it.copy(
                scanMode = ScanMode.SINGLE,
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                isReadingPaused = false,
                error = null,
                batchScanner = BatchScannerSessionState(
                    duplicatePolicy = appSettings.value.batchDuplicatePolicy,
                ),
            )
        }
    }

    fun setBatchDuplicatePolicy(policy: BatchDuplicatePolicy) {
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(duplicatePolicy = policy)
            )
        }
        val currentSettings = appSettings.value
        if (currentSettings.batchDuplicatePolicy != policy) {
            viewModelScope.launch {
                repository.updateAppSettings(currentSettings.copy(batchDuplicatePolicy = policy))
            }
        }
    }

    fun startBatchCameraSession() {
        val current = _scannerState.value
        if (current.permissionStatus != CameraPermissionStatus.GRANTED) {
            _scannerState.update {
                it.copy(
                    scanMode = ScanMode.BATCH,
                    isScanningActive = false,
                    isCameraBound = false,
                    isCameraBusy = false,
                    error = ScannerError.PermissionDenied,
                    batchScanner = it.batchScanner.copy(
                        isOpen = true,
                        entryMode = BatchScanEntryMode.CAMERA,
                    ),
                )
            }
            return
        }

        batchProcessingJob?.cancel()
        batchCameraEngine.resetSession()
        nextBatchSequence = 1
        val now = timeProviderMs()
        val batchId = "bs_${ScanTimestampFormatter.newId().take(8)}"
        val policy = current.batchScanner.duplicatePolicy

        _scannerState.update {
            it.copy(
                scanMode = ScanMode.BATCH,
                isScanningActive = true,
                isCameraBusy = !it.isCameraBound,
                isReadingPaused = false,
                currentResult = null,
                error = null,
                batchScanner = BatchScannerSessionState(
                    isOpen = true,
                    batchId = batchId,
                    entryMode = BatchScanEntryMode.CAMERA,
                    status = BatchProcessingStatus.CAMERA_SCANNING,
                    duplicatePolicy = policy,
                    startedAtEpochMs = now,
                    formattedStartTime = ScanTimestampFormatter.format(now),
                    isShowingResults = false,
                ),
            )
        }
    }

    fun pauseBatchCameraSession() {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.BATCH ||
            current.batchScanner.status != BatchProcessingStatus.CAMERA_SCANNING
        ) {
            return
        }
        _scannerState.update {
            it.copy(
                isReadingPaused = true,
                batchScanner = it.batchScanner.copy(
                    status = BatchProcessingStatus.CAMERA_PAUSED,
                    liveOverlayBoxes = emptyList(),
                ),
            )
        }
    }

    fun resumeBatchCameraSession() {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.BATCH ||
            current.batchScanner.status != BatchProcessingStatus.CAMERA_PAUSED
        ) {
            return
        }
        if (current.permissionStatus != CameraPermissionStatus.GRANTED) {
            _scannerState.update { it.copy(error = ScannerError.PermissionDenied) }
            return
        }
        batchCameraEngine.resetFramePresence()
        _scannerState.update {
            it.copy(
                isScanningActive = true,
                isCameraBusy = !it.isCameraBound,
                isReadingPaused = false,
                error = null,
                batchScanner = it.batchScanner.copy(
                    status = BatchProcessingStatus.CAMERA_SCANNING,
                    isShowingResults = false,
                ),
            )
        }
    }

    fun finishBatchCameraSession() {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.BATCH) {
            stopScanning()
            return
        }
        val batch = current.batchScanner
        val now = timeProviderMs()
        _scannerState.update {
            it.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
                isReadingPaused = true,
                batchScanner = batch.copy(
                    status = BatchProcessingStatus.COMPLETED,
                    finishedAtEpochMs = now,
                    formattedFinishTime = ScanTimestampFormatter.format(now),
                    liveOverlayBoxes = emptyList(),
                    liveFrameMeta = null,
                    isShowingResults = true,
                ),
            )
        }
        if (batch.items.isEmpty()) {
            showToast("Sesi Batch kamera selesai. Belum ada kode terbaca.", ToastTone.INFO)
        }
    }

    fun onBatchFrameDetected(
        detections: List<RawCameraBarcodeDetection>,
        frameMeta: CameraFrameMeta,
    ) {
        val current = _scannerState.value
        if (current.scanMode != ScanMode.BATCH) return
        val batch = current.batchScanner
        if (batch.status != BatchProcessingStatus.CAMERA_SCANNING) return
        if (current.isReadingPaused || batch.inspectedItem != null) return

        val activeBatchId = batch.batchId ?: "bs_${ScanTimestampFormatter.newId().take(8)}"
        val now = timeProviderMs()
        val result = batchCameraEngine.processFrame(
            batchId = activeBatchId,
            detections = detections,
            duplicatePolicy = batch.duplicatePolicy,
            nextSequenceStart = nextBatchSequence,
            nowMs = now,
        )

        nextBatchSequence += result.acceptedItems.size
        result.acceptedItems.forEach { item ->
            smartParserHook.onRawScanCaptured(item.toScanResult())
        }

        _scannerState.update { state ->
            state.copy(
                error = null,
                batchScanner = state.batchScanner.copy(
                    batchId = activeBatchId,
                    items = state.batchScanner.items + result.acceptedItems,
                    duplicatesRemovedCount = state.batchScanner.duplicatesRemovedCount + result.duplicatesSkipped,
                    liveOverlayBoxes = result.overlayBoxes,
                    liveFrameMeta = frameMeta,
                ),
            )
        }
    }

    fun addSelectedBatchImages(images: List<SelectedBatchImage>) {
        if (images.isEmpty()) return
        _scannerState.update { state ->
            val existingUris = state.batchScanner.selectedImages.mapTo(HashSet()) { it.uri.toString() }
            val uniqueNew = images.filter { existingUris.add(it.uri.toString()) }
            val combined = (state.batchScanner.selectedImages + uniqueNew).take(Constants.BATCH_MAX_MULTI_IMAGES)
            if (uniqueNew.size + state.batchScanner.selectedImages.size > Constants.BATCH_MAX_MULTI_IMAGES) {
                showToast("Maksimal ${Constants.BATCH_MAX_MULTI_IMAGES} gambar per batch", ToastTone.INFO)
            }
            state.copy(
                scanMode = ScanMode.BATCH,
                batchScanner = state.batchScanner.copy(
                    isOpen = true,
                    entryMode = BatchScanEntryMode.IMAGE,
                    selectedImages = combined,
                    status = BatchProcessingStatus.IDLE,
                ),
            )
        }
    }

    fun removeSelectedBatchImage(id: String) {
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(
                    selectedImages = state.batchScanner.selectedImages.filterNot { it.id == id },
                )
            )
        }
    }

    fun clearSelectedBatchImages() {
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(
                    selectedImages = emptyList(),
                )
            )
        }
    }

    fun startBatchImageProcessing(
        context: Context,
        decoder: suspend (Uri) -> ImageMultiScanOutcome = { uri ->
            batchImageDecoder.scanMultipleFromUri(context.applicationContext, uri)
        },
    ) {
        val current = _scannerState.value.batchScanner
        if (current.status == BatchProcessingStatus.PROCESSING_IMAGES) return
        if (current.selectedImages.isEmpty()) {
            showToast("Pilih minimal 1 gambar terlebih dahulu", ToastTone.WARNING)
            return
        }

        batchProcessingJob?.cancel()
        val imagesToProcess = current.selectedImages
        val duplicatePolicy = current.duplicatePolicy
        val startedAt = timeProviderMs()
        val batchId = "bi_${ScanTimestampFormatter.newId().take(8)}"

        _scannerState.update { state ->
            state.copy(
                scanMode = ScanMode.BATCH,
                error = null,
                batchScanner = state.batchScanner.copy(
                    isOpen = true,
                    batchId = batchId,
                    entryMode = BatchScanEntryMode.IMAGE,
                    status = BatchProcessingStatus.PROCESSING_IMAGES,
                    startedAtEpochMs = startedAt,
                    formattedStartTime = ScanTimestampFormatter.format(startedAt),
                    finishedAtEpochMs = null,
                    formattedFinishTime = null,
                    processedImagesCount = 0,
                    totalImagesToProcess = imagesToProcess.size,
                    currentProcessingImageName = imagesToProcess.firstOrNull()?.displayName,
                    failedImagesCount = 0,
                    failedImageNames = emptyList(),
                    duplicatesRemovedCount = 0,
                    items = emptyList(),
                    selectedIds = emptySet(),
                    expandedIds = emptySet(),
                    savedToHistoryCount = 0,
                    isShowingResults = false,
                ),
            )
        }

        batchProcessingJob = viewModelScope.launch {
            try {
                val summary = withContext(processingDispatcher) {
                    BatchScanProcessor.processImagesSequentially(
                        batchId = batchId,
                        images = imagesToProcess,
                        duplicatePolicy = duplicatePolicy,
                        existingItems = emptyList(),
                        startSequenceNumber = 1,
                        timeProviderMs = timeProviderMs,
                        decoder = decoder,
                        onProgress = { progress ->
                            _scannerState.update { state ->
                                state.copy(
                                    batchScanner = state.batchScanner.copy(
                                        processedImagesCount = progress.processedImagesCount,
                                        totalImagesToProcess = progress.totalImages,
                                        currentProcessingImageName = progress.currentImageName,
                                        items = progress.accumulatedItems,
                                        failedImagesCount = progress.failedImagesCount,
                                        failedImageNames = progress.failedImageNames,
                                        duplicatesRemovedCount = progress.duplicatesRemovedCount,
                                    )
                                )
                            }
                        },
                    )
                }

                summary.items.forEach { smartParserHook.onRawScanCaptured(it.toScanResult()) }
                val finishedAt = timeProviderMs()
                nextBatchSequence = summary.items.size + 1

                _scannerState.update { state ->
                    state.copy(
                        batchScanner = state.batchScanner.copy(
                            status = BatchProcessingStatus.COMPLETED,
                            finishedAtEpochMs = finishedAt,
                            formattedFinishTime = ScanTimestampFormatter.format(finishedAt),
                            processedImagesCount = summary.processedImagesCount,
                            totalImagesToProcess = imagesToProcess.size,
                            currentProcessingImageName = null,
                            items = summary.items,
                            failedImagesCount = summary.failedImagesCount,
                            failedImageNames = summary.failedImageNames,
                            duplicatesRemovedCount = summary.duplicatesRemovedCount,
                            isShowingResults = true,
                        )
                    )
                }

                if (summary.items.isEmpty()) {
                    showToast(
                        "Tidak ada QR atau barcode yang terbaca pada ${summary.processedImagesCount} gambar",
                        ToastTone.WARNING,
                    )
                } else {
                    showToast(
                        "Batch selesai: ${summary.items.size} kode dari ${summary.processedImagesCount} gambar",
                        ToastTone.SUCCESS,
                    )
                }
            } catch (_: CancellationException) {
                val finishedAt = timeProviderMs()
                val partialItems = _scannerState.value.batchScanner.items
                nextBatchSequence = partialItems.size + 1
                _scannerState.update { state ->
                    state.copy(
                        batchScanner = state.batchScanner.copy(
                            status = BatchProcessingStatus.CANCELLED,
                            finishedAtEpochMs = finishedAt,
                            formattedFinishTime = ScanTimestampFormatter.format(finishedAt),
                            currentProcessingImageName = null,
                            isShowingResults = partialItems.isNotEmpty(),
                        )
                    )
                }
            }
        }
    }

    fun cancelBatchImageProcessing() {
        val current = _scannerState.value.batchScanner
        if (current.status != BatchProcessingStatus.PROCESSING_IMAGES) return
        batchProcessingJob?.cancel()
        batchProcessingJob = null
        val partial = current.items
        val now = timeProviderMs()
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(
                    status = BatchProcessingStatus.CANCELLED,
                    finishedAtEpochMs = now,
                    formattedFinishTime = ScanTimestampFormatter.format(now),
                    currentProcessingImageName = null,
                    isShowingResults = partial.isNotEmpty(),
                )
            )
        }
        showToast(
            "Pemindaian gambar dibatalkan (${partial.size} hasil terbaca)",
            ToastTone.INFO,
        )
    }

    fun showBatchResults() {
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(isShowingResults = true)
            )
        }
    }

    fun hideBatchResults() {
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(isShowingResults = false)
            )
        }
    }

    fun toggleBatchItemSelection(id: String) {
        _scannerState.update { state ->
            val current = state.batchScanner.selectedIds
            val next = if (id in current) current - id else current + id
            state.copy(
                batchScanner = state.batchScanner.copy(selectedIds = next)
            )
        }
    }

    fun selectAllBatchItems() {
        _scannerState.update { state ->
            val allIds = state.batchScanner.items.map { it.id }.toSet()
            state.copy(
                batchScanner = state.batchScanner.copy(selectedIds = allIds)
            )
        }
    }

    fun deselectAllBatchItems() {
        _scannerState.update { state ->
            state.copy(
                batchScanner = state.batchScanner.copy(selectedIds = emptySet())
            )
        }
    }

    fun toggleBatchItemExpanded(id: String) {
        _scannerState.update { state ->
            val expanded = state.batchScanner.expandedIds
            val next = if (id in expanded) expanded - id else expanded + id
            state.copy(
                batchScanner = state.batchScanner.copy(expandedIds = next)
            )
        }
    }

    fun deleteSelectedBatchItems() {
        val selected = _scannerState.value.batchScanner.selectedIds
        if (selected.isEmpty()) return
        _scannerState.update { state ->
            val remaining = BatchScanProcessor.renumberItems(
                state.batchScanner.items.filterNot { it.id in selected }
            )
            batchCameraEngine.seedExistingKeys(remaining)
            nextBatchSequence = remaining.size + 1
            state.copy(
                batchScanner = state.batchScanner.copy(
                    items = remaining,
                    selectedIds = emptySet(),
                    expandedIds = state.batchScanner.expandedIds - selected,
                )
            )
        }
        showToast("${selected.size} item dihapus dari hasil batch", ToastTone.INFO)
    }

    fun removeDuplicatesFromCurrentBatch() {
        val batch = _scannerState.value.batchScanner
        if (batch.items.isEmpty()) return
        val (clean, removedCount) = BatchScanProcessor.deduplicateBatchItems(batch.items)
        if (removedCount == 0) {
            showToast("Tidak ada duplikat ditemukan", ToastTone.INFO)
            return
        }
        batchCameraEngine.seedExistingKeys(clean)
        nextBatchSequence = clean.size + 1
        _scannerState.update { state ->
            val validIds = clean.mapTo(HashSet()) { it.id }
            state.copy(
                batchScanner = state.batchScanner.copy(
                    items = clean,
                    duplicatesRemovedCount = state.batchScanner.duplicatesRemovedCount + removedCount,
                    selectedIds = state.batchScanner.selectedIds.intersect(validIds),
                    expandedIds = state.batchScanner.expandedIds.intersect(validIds),
                )
            )
        }
        showToast("$removedCount item duplikat dihapus", ToastTone.SUCCESS)
    }

    fun inspectBatchItem(item: BatchDetectedItem) {
        _scannerState.update { state ->
            state.copy(
                isReadingPaused = true,
                batchScanner = state.batchScanner.copy(inspectedItem = item),
            )
        }
    }

    fun closeInspectedBatchItem() {
        _scannerState.update { state ->
            val keepPaused = state.batchScanner.status != BatchProcessingStatus.CAMERA_SCANNING
            state.copy(
                isReadingPaused = keepPaused,
                batchScanner = state.batchScanner.copy(inspectedItem = null),
            )
        }
    }

    fun targetBatchExportItems(): List<BatchDetectedItem> {
        val batch = _scannerState.value.batchScanner
        return if (batch.selectedIds.isNotEmpty()) {
            batch.items.filter { it.id in batch.selectedIds }
        } else {
            batch.items
        }
    }

    fun saveBatchResultsToHistory() {
        val targetItems = targetBatchExportItems()
        if (targetItems.isEmpty()) {
            showToast("Belum ada hasil batch untuk disimpan ke riwayat", ToastTone.WARNING)
            return
        }

        val records = targetItems.map { item ->
            val summarySuffix = item.sourceImageName?.let { " • Batch ($it)" } ?: " • Batch (${item.sourceType.label})"
            ScanHistoryItem(
                id = item.id,
                content = item.rawValue,
                format = item.format.codeFormat,
                categoryLabel = item.format.displayName,
                createdAtEpochMs = item.timestampEpochMs,
                formattedTime = item.formattedTime,
                fieldCount = item.fieldCount,
                parsingSummary = item.parsingSummary + summarySuffix,
                detailedFormat = item.format,
                source = if (item.sourceType == BatchSourceType.CAMERA) HistorySource.BATCH_CAMERA else HistorySource.BATCH_IMAGE,
                sessionId = item.batchId,
            )
        }

        viewModelScope.launch {
            val savedCount = repository.addHistoryRecords(records)
            _scannerState.update { state ->
                state.copy(
                    batchScanner = state.batchScanner.copy(savedToHistoryCount = savedCount)
                )
            }
            val limit = appSettings.value.historyMaxRecords
            if (limit > 0 && records.size > limit) {
                showToast(
                    "$savedCount item terbaru disimpan (batas riwayat $limit item)",
                    ToastTone.SUCCESS,
                )
            } else {
                showToast("$savedCount hasil batch disimpan ke riwayat", ToastTone.SUCCESS)
            }
        }
    }

    fun formatBatchExportContent(format: BatchExportFormat): String {
        val batch = _scannerState.value.batchScanner
        val targetItems = targetBatchExportItems()
        return when (format) {
            BatchExportFormat.TXT -> LocalFileExportService.formatBatchResultsTxt(batch, targetItems)
            BatchExportFormat.CSV -> LocalFileExportService.formatBatchResultsCsv(targetItems)
            BatchExportFormat.JSON -> LocalFileExportService.formatBatchResultsJson(
                session = batch,
                items = targetItems,
                exportTimestampEpochMs = timeProviderMs(),
            )
        }
    }

    fun buildBatchExportFileName(format: BatchExportFormat): String =
        "FelScan_Batch_${timeProviderMs()}.${format.extension}"

    fun exportBatchToDownloads(context: Context, format: BatchExportFormat) {
        val content = formatBatchExportContent(format)
        if (content.isBlank()) {
            showToast("Tidak ada hasil batch untuk diekspor", ToastTone.WARNING)
            return
        }
        val fileName = buildBatchExportFileName(format)
        viewModelScope.launch {
            LocalFileExportService.saveTextToDownloads(context, content, fileName, format.mimeType).fold(
                onSuccess = { saved ->
                    showToast("${format.label} tersimpan: ${saved.displayLocation}", ToastTone.SUCCESS)
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal mengekspor ${format.label}", ToastTone.WARNING)
                },
            )
        }
    }

    fun exportBatchToSafUri(context: Context, uri: Uri, format: BatchExportFormat) {
        val content = formatBatchExportContent(format)
        if (content.isBlank()) {
            showToast("Tidak ada hasil batch untuk diekspor", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            LocalFileExportService.writeTextToUri(context, uri, content).fold(
                onSuccess = {
                    showToast("File ${format.label} berhasil disimpan ke lokasi pilihan", ToastTone.SUCCESS)
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal menyimpan file ${format.label}", ToastTone.WARNING)
                },
            )
        }
    }

    fun shareBatchExport(context: Context, format: BatchExportFormat) {
        val content = formatBatchExportContent(format)
        if (content.isBlank()) {
            showToast("Tidak ada hasil batch untuk dibagikan", ToastTone.WARNING)
            return
        }
        val fileName = buildBatchExportFileName(format)
        runCatching {
            LocalFileExportService.shareFileBytes(
                context = context,
                bytes = content.toByteArray(Charsets.UTF_8),
                fileName = fileName,
                mimeType = format.mimeType,
                title = "Bagikan Hasil Batch Scan (${format.label})",
            )
        }.onFailure { err ->
            showToast(err.message ?: "Gagal membagikan file ${format.label}", ToastTone.WARNING)
        }
    }

    fun onGalleryScanStarted() {
        _scannerState.update {
            it.copy(
                isDecodingImage = true,
                error = null,
            )
        }
    }

    fun onGalleryScanCancelled() {
        _scannerState.update { it.copy(isDecodingImage = false) }
        showToast(ScannerError.ScanCancelled.userMessage, ToastTone.INFO)
    }

    fun onGalleryScanOutcome(outcome: ImageScanOutcome) {
        _scannerState.update { it.copy(isDecodingImage = false) }
        when (outcome) {
            is ImageScanOutcome.Success -> {
                onCodeDetected(outcome.result)
            }
            is ImageScanOutcome.Failure -> {
                _scannerState.update { it.copy(error = outcome.error) }
                showToast(outcome.error.userMessage, ToastTone.WARNING)
            }
        }
    }

    fun clearScannerError() {
        _scannerState.update { it.copy(error = null) }
    }

    fun scanNext() {
        lastCapturedKey = null
        lastCapturedAtMs = 0L
        val current = _scannerState.value
        _scannerState.update {
            it.copy(
                currentResult = null,
                isReadingPaused = false,
                error = null,
            )
        }
        if (!current.isScanningActive && current.permissionStatus == CameraPermissionStatus.GRANTED) {
            startScanning()
        }
    }

    fun backToScanner() {
        lastCapturedKey = null
        lastCapturedAtMs = 0L
        _scannerState.update {
            it.copy(
                currentResult = null,
                isReadingPaused = false,
                error = null,
            )
        }
    }

    // --- Phase 4: Advanced History Management ---

    fun onHistorySearchChange(query: String) {
        _historyQuery.update {
            it.copy(
                searchQuery = query,
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
                referenceNowEpochMs = timeProviderMs(),
            )
        }
    }

    fun onHistoryTypeFilterChange(type: HistoryTypeFilter) {
        _historyQuery.update {
            it.copy(
                typeFilter = type,
                specificFormat = null,
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun onHistorySpecificFormatChange(format: DetectedBarcodeFormat?) {
        _historyQuery.update {
            it.copy(
                specificFormat = format,
                typeFilter = when {
                    format == null -> HistoryTypeFilter.ALL
                    format.codeFormat == com.example.model.CodeFormat.QR_CODE -> HistoryTypeFilter.QR_ONLY
                    else -> HistoryTypeFilter.BARCODE_ONLY
                },
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun onHistorySourceFilterChange(source: HistorySourceFilter) {
        _historyQuery.update {
            it.copy(
                sourceFilter = source,
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun onHistoryDateRangeChange(range: HistoryDateRangeFilter) {
        _historyQuery.update {
            it.copy(
                dateRange = range,
                referenceNowEpochMs = timeProviderMs(),
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun onToggleHistoryFavoritesOnly() {
        _historyQuery.update {
            it.copy(
                favoritesOnly = !it.favoritesOnly,
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun onHistoryFolderFilterChange(folderFilter: HistoryFolderFilter) {
        _historyQuery.update {
            it.copy(
                folderFilter = folderFilter,
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun onHistorySortOrderChange(sortOrder: HistorySortOrder) {
        _historyQuery.update {
            it.copy(
                sortOrder = sortOrder,
                loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
            )
        }
    }

    fun resetHistoryFilters() {
        _historyQuery.value = HistoryQuery(referenceNowEpochMs = timeProviderMs())
    }

    fun loadMoreHistory() {
        _historyQuery.update {
            it.copy(loadedLimit = it.loadedLimit + Constants.DEFAULT_HISTORY_PAGE_SIZE)
        }
    }

    fun toggleHistoryFavorite(id: String) {
        viewModelScope.launch {
            val currentFav = repository.getHistoryItemById(id)?.isFavorite
                ?: historyPaged.value.items.firstOrNull { it.id == id }?.isFavorite
                ?: historyItems.value.firstOrNull { it.id == id }?.isFavorite
                ?: false
            repository.setItemFavorite(id, !currentFav)
            showToast(
                if (!currentFav) "Ditambahkan ke favorit" else "Dihapus dari favorit",
                ToastTone.INFO,
            )
        }
    }

    fun updateHistoryNotes(id: String, notes: String) {
        viewModelScope.launch {
            repository.updateItemNotes(id, notes.trim())
            showToast("Catatan riwayat disimpan", ToastTone.SUCCESS)
        }
    }

    fun moveHistoryItemToFolder(id: String, folderId: String?) {
        viewModelScope.launch {
            repository.moveItemsToFolder(listOf(id), folderId)
            val folderName = folderId?.let { fId ->
                historyFolders.value.firstOrNull { it.id == fId }?.name
            } ?: "Tanpa Folder"
            showToast("Dipindahkan ke $folderName", ToastTone.SUCCESS)
        }
    }

    fun enterHistorySelectionMode(initialId: String? = null) {
        _isHistorySelectionMode.value = true
        if (initialId != null) {
            _selectedHistoryIds.value = setOf(initialId)
        }
    }

    fun toggleHistorySelection(id: String) {
        _selectedHistoryIds.update { current ->
            val next = if (id in current) current - id else current + id
            if (next.isEmpty() && _isHistorySelectionMode.value) {
                current - id
            } else {
                next
            }
        }
    }

    fun selectAllVisibleHistory() {
        val visibleIds = historyPaged.value.items.map { it.id }.toSet()
        if (visibleIds.isEmpty()) return
        _isHistorySelectionMode.value = true
        _selectedHistoryIds.update { current ->
            if (current.containsAll(visibleIds)) emptySet() else visibleIds
        }
    }

    fun clearHistorySelection() {
        _isHistorySelectionMode.value = false
        _selectedHistoryIds.value = emptySet()
    }

    fun bulkMoveSelectedHistoryToFolder(folderId: String?) {
        val ids = _selectedHistoryIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveItemsToFolder(ids, folderId)
            clearHistorySelection()
            val folderName = folderId?.let { fId ->
                historyFolders.value.firstOrNull { it.id == fId }?.name
            } ?: "Tanpa Folder"
            showToast("${ids.size} item dipindahkan ke $folderName", ToastTone.SUCCESS)
        }
    }

    fun bulkSetSelectedHistoryFavorite(isFavorite: Boolean) {
        val ids = _selectedHistoryIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setItemsFavorite(ids, isFavorite)
            clearHistorySelection()
            showToast(
                if (isFavorite) "${ids.size} item ditandai favorit" else "${ids.size} item dihapus dari favorit",
                ToastTone.SUCCESS,
            )
        }
    }

    fun requestDeleteSelectedHistory() {
        val ids = _selectedHistoryIds.value.toList()
        if (ids.isEmpty()) return
        _confirmDialog.value = ConfirmDialogState(
            title = "Hapus ${ids.size} Item Terpilih?",
            message = "Item riwayat yang dipilih akan dihapus permanen dari penyimpanan lokal.",
            confirmLabel = "Hapus (${ids.size})",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    repository.deleteHistoryRecords(ids)
                    clearHistorySelection()
                    showToast("${ids.size} item riwayat dihapus", ToastTone.INFO)
                }
            },
        )
    }

    fun createHistoryFolder(name: String, colorArgb: Int = 0xFF174D3D.toInt()) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            showToast("Nama folder tidak boleh kosong", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            val folder = repository.createFolder(
                name = clean,
                colorArgb = colorArgb,
                id = "fld_${timeProviderMs()}_${(100..999).random()}",
                createdAtEpochMs = timeProviderMs(),
            )
            _historyQuery.update {
                it.copy(
                    folderFilter = HistoryFolderFilter.Folder(folder.id),
                    loadedLimit = Constants.DEFAULT_HISTORY_PAGE_SIZE,
                )
            }
            showToast("Folder \"${folder.name}\" dibuat", ToastTone.SUCCESS)
        }
    }

    fun createFolderAndMoveItem(
        itemId: String,
        name: String,
        colorArgb: Int = 0xFF174D3D.toInt(),
    ) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            showToast("Nama folder tidak boleh kosong", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            val folder = repository.createFolder(
                name = clean,
                colorArgb = colorArgb,
                id = "fld_${timeProviderMs()}_${(100..999).random()}",
                createdAtEpochMs = timeProviderMs(),
            )
            repository.moveItemsToFolder(listOf(itemId), folder.id)
            showToast("Dipindahkan ke folder baru \"${folder.name}\"", ToastTone.SUCCESS)
        }
    }

    fun renameHistoryFolder(folderId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) {
            showToast("Nama folder tidak boleh kosong", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            repository.renameFolder(folderId, clean)
            showToast("Nama folder diperbarui", ToastTone.SUCCESS)
        }
    }

    fun deleteHistoryFolder(folderId: String, deleteContainedItems: Boolean) {
        viewModelScope.launch {
            repository.deleteFolder(folderId, deleteContainedItems)
            if (_historyQuery.value.folderFilter == HistoryFolderFilter.Folder(folderId)) {
                _historyQuery.update { it.copy(folderFilter = HistoryFolderFilter.All) }
            }
            showToast(
                if (deleteContainedItems) {
                    "Folder dan seluruh item di dalamnya dihapus"
                } else {
                    "Folder dihapus, item dipindahkan ke Tanpa Folder"
                },
                ToastTone.INFO,
            )
        }
    }

    fun runManualRetentionCleanup() {
        viewModelScope.launch {
            val currentSettings = appSettings.value
            val removed = repository.applyRetentionPolicy(
                settings = currentSettings,
                nowEpochMs = timeProviderMs(),
                keepFavoritesOnAgeCleanup = true,
            )
            if (removed > 0) {
                showToast("$removed riwayat lama berhasil dibersihkan", ToastTone.SUCCESS)
            } else {
                showToast("Tidak ada riwayat lama yang perlu dibersihkan", ToastTone.INFO)
            }
        }
    }

    // --- Backup & Restore ---

    fun buildHistoryExportFileName(format: HistoryExportFormat): String =
        "FelScan_History_${timeProviderMs()}.${format.extension}"

    fun exportHistoryToSafUri(context: Context, uri: Uri, format: HistoryExportFormat) {
        viewModelScope.launch {
            val (items, folders) = withContext(ioDispatcher) {
                repository.getAllHistoryAndFoldersForExport()
            }
            if (items.isEmpty() && folders.isEmpty()) {
                showToast("Belum ada riwayat untuk diekspor", ToastTone.WARNING)
                return@launch
            }
            val content = when (format) {
                HistoryExportFormat.JSON -> HistoryBackupService.exportHistoryJson(items, folders, timeProviderMs())
                HistoryExportFormat.CSV -> HistoryBackupService.exportHistoryCsv(items, folders)
                HistoryExportFormat.TXT -> HistoryBackupService.exportHistoryTxt(items, folders)
            }
            LocalFileExportService.writeTextToUri(context, uri, content).fold(
                onSuccess = {
                    showToast("${format.label} berhasil disimpan (${items.size} item)", ToastTone.SUCCESS)
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal menyimpan ${format.label}", ToastTone.WARNING)
                },
            )
        }
    }

    fun prepareBackupRestoreFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val rawOutcome = LocalFileExportService.readTextFromUri(context, uri)
            rawOutcome.fold(
                onSuccess = { raw -> prepareBackupRestoreFromJson(raw) },
                onFailure = { err ->
                    showToast(err.message ?: "File backup tidak dapat dibaca", ToastTone.WARNING)
                },
            )
        }
    }

    suspend fun prepareBackupRestoreFromJson(rawJson: String) {
        when (val previewOutcome = repository.previewBackupJson(rawJson)) {
            is HistoryBackupParseOutcome.Valid -> {
                _backupPreviewState.value = previewOutcome.preview
            }
            is HistoryBackupParseOutcome.Invalid -> {
                showToast(previewOutcome.reason, ToastTone.WARNING)
            }
        }
    }

    fun confirmRestoreBackup(strategy: BackupConflictStrategy) {
        val preview = _backupPreviewState.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            val result = withContext(ioDispatcher) {
                repository.restoreBackupJson(preview.payloadJson, strategy)
            }
            _isLoading.value = false
            _backupPreviewState.value = null
            result.fold(
                onSuccess = { summary ->
                    showToast(
                        "Restore selesai: ${summary.restoredItems} baru, ${summary.overwrittenItems + summary.mergedItems} diperbarui, ${summary.skippedItems} dilewati",
                        ToastTone.SUCCESS,
                    )
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal memulihkan backup", ToastTone.WARNING)
                },
            )
        }
    }

    fun dismissBackupPreview() {
        _backupPreviewState.value = null
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            repository.deleteHistoryRecord(id)
            _selectedHistoryIds.update { it - id }
            showToast("Item riwayat dihapus", ToastTone.INFO)
        }
    }

    fun requestClearHistory() {
        if (storageStats.value.totalRecords == 0 && historyItems.value.isEmpty()) return
        _confirmDialog.value = ConfirmDialogState(
            title = "Hapus Semua Riwayat?",
            message = "Seluruh riwayat scan yang tersimpan di perangkat akan dihapus.",
            confirmLabel = "Hapus Semua",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    repository.clearHistory()
                    clearHistorySelection()
                    showToast("Seluruh riwayat dihapus", ToastTone.INFO)
                }
            },
        )
    }

    fun toggleTheme() {
        viewModelScope.launch {
            val next = repository.toggleThemeMode(themeMode.value)
            showToast("Mode ${next.label} diaktifkan", ToastTone.INFO)
        }
    }

    fun selectThemePreset(preset: LiquidGlassThemePreset) {
        val current = appSettings.value
        val nextAppearance = if (preset.defaultDark) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT
        val nextThemeMode = if (preset.defaultDark) ThemeMode.DARK else ThemeMode.LIGHT
        val updated = current.copy(
            themeMode = nextThemeMode,
            themeCustomization = current.themeCustomization.copy(
                preset = preset,
                appearanceMode = nextAppearance,
                customPrimaryColorArgb = null,
                customAccentColorArgb = null,
                customBackgroundColorArgb = null,
            ),
        )
        updateSettings(updated)
    }

    fun updateThemeCustomization(customization: ThemeCustomizationSettings) {
        val current = appSettings.value
        val syncedMode = if (customization.isDark) ThemeMode.DARK else ThemeMode.LIGHT
        updateSettings(
            current.copy(
                themeMode = syncedMode,
                themeCustomization = customization,
            )
        )
    }

    fun resetThemeToDefault() {
        viewModelScope.launch {
            repository.resetThemeToDefault()
            showToast("Tema dikembalikan ke bawaan", ToastTone.SUCCESS)
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        val old = appSettings.value
        val syncedMode = if (newSettings.themeCustomization.isDark) {
            ThemeMode.DARK
        } else {
            ThemeMode.LIGHT
        }
        val normalized = if (newSettings.themeMode != old.themeMode &&
            newSettings.themeCustomization == old.themeCustomization
        ) {
            val tc = newSettings.themeCustomization
            val nextAppearance = if (newSettings.themeMode == ThemeMode.DARK) {
                ThemeAppearanceMode.DARK
            } else {
                ThemeAppearanceMode.LIGHT
            }
            val nextPreset = when {
                tc.preset == LiquidGlassThemePreset.LIGHT_GLASS && newSettings.themeMode == ThemeMode.DARK ->
                    LiquidGlassThemePreset.DARK_GLASS
                tc.preset == LiquidGlassThemePreset.DARK_GLASS && newSettings.themeMode == ThemeMode.LIGHT ->
                    LiquidGlassThemePreset.LIGHT_GLASS
                else -> tc.preset
            }
            newSettings.copy(
                themeCustomization = tc.copy(preset = nextPreset, appearanceMode = nextAppearance)
            )
        } else {
            newSettings.copy(themeMode = syncedMode)
        }

        viewModelScope.launch {
            repository.updateAppSettings(normalized)
            if (old.defaultPngResolution != normalized.defaultPngResolution ||
                old.defaultQrColorArgb != normalized.defaultQrColorArgb ||
                old.defaultBarcodeColorArgb != normalized.defaultBarcodeColorArgb
            ) {
                applySettingsDefaults(normalized)
                if (_generatorPreviewBitmap.value != null && _generatorState.value.inputData.isNotEmpty()) {
                    generateSingleCode()
                }
            }
        }
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun requestResetPreferences() {
        _confirmDialog.value = ConfirmDialogState(
            title = "Reset Pengaturan & Data Lokal?",
            message = "Tema, preferensi scanner/generator, folder, dan seluruh riwayat scan akan dikembalikan ke awal.",
            confirmLabel = "Reset",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    _isLoading.value = true
                    repository.resetLocalPreferences()
                    applySettingsDefaults(AppSettings())
                    clearHistorySelection()
                    resetHistoryFilters()
                    _generatorPreviewBitmap.value = null
                    _generatorState.value = GeneratorUiState()
                    _batchState.value = BatchUiState()
                    _isLoading.value = false
                    _isSettingsOpen.value = false
                    showToast("Pengaturan dan data lokal berhasil direset", ToastTone.SUCCESS)
                }
            },
        )
    }

    fun dismissConfirmDialog() {
        _confirmDialog.value = null
    }

    // --- Single Generator ---

    fun onGeneratorFormatChange(format: DetectedBarcodeFormat) {
        val settings = appSettings.value
        val nextColor = if (format == DetectedBarcodeFormat.QR_CODE) {
            settings.defaultQrColorArgb
        } else {
            settings.defaultBarcodeColorArgb
        }
        _generatorState.update {
            it.copy(
                config = it.config.copy(format = format, codeColorArgb = nextColor),
                validationError = null,
            )
        }
        _generatorPreviewBitmap.value = null
    }

    fun onGeneratorInputChange(value: String) {
        _generatorState.update { it.copy(inputData = value, validationError = null) }
    }

    fun onGeneratorResolutionChange(resolutionPx: Int) {
        _generatorState.update { it.copy(config = it.config.copy(resolutionPx = resolutionPx)) }
        if (_generatorPreviewBitmap.value != null && _generatorState.value.inputData.isNotEmpty()) {
            generateSingleCode()
        }
    }

    fun onGeneratorMarginChange(marginModules: Int) {
        _generatorState.update { it.copy(config = it.config.copy(marginModules = marginModules)) }
        if (_generatorPreviewBitmap.value != null && _generatorState.value.inputData.isNotEmpty()) {
            generateSingleCode()
        }
    }

    fun onGeneratorCodeColorChange(colorArgb: Int) {
        _generatorState.update { it.copy(config = it.config.copy(codeColorArgb = colorArgb)) }
        if (_generatorPreviewBitmap.value != null && _generatorState.value.inputData.isNotEmpty()) {
            generateSingleCode()
        }
    }

    fun onGeneratorBackgroundColorChange(colorArgb: Int) {
        _generatorState.update { it.copy(config = it.config.copy(backgroundColorArgb = colorArgb)) }
        if (_generatorPreviewBitmap.value != null && _generatorState.value.inputData.isNotEmpty()) {
            generateSingleCode()
        }
    }

    fun onGeneratorErrorCorrectionChange(level: QrErrorCorrection) {
        _generatorState.update { it.copy(config = it.config.copy(qrErrorCorrection = level)) }
        if (_generatorPreviewBitmap.value != null && _generatorState.value.inputData.isNotEmpty()) {
            generateSingleCode()
        }
    }

    fun generateSingleCode() {
        val current = _generatorState.value
        when (val validation = BarcodeGeneratorService.validate(current.inputData, current.config.format)) {
            is BarcodeValidationResult.Invalid -> {
                _generatorState.update { it.copy(validationError = validation.reason) }
                _generatorPreviewBitmap.value = null
                showToast(validation.reason, ToastTone.WARNING)
                return
            }
            BarcodeValidationResult.Valid -> Unit
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                BarcodeGeneratorService.generateBitmap(current.inputData, current.config)
            }
            when (result) {
                is BarcodeGenerationResult.Success -> {
                    _generatorPreviewBitmap.value = result.bitmap
                    _generatorState.update { it.copy(validationError = null) }
                    showToast("${current.config.format.displayName} berhasil dibuat", ToastTone.SUCCESS)
                }
                is BarcodeGenerationResult.Failure -> {
                    _generatorPreviewBitmap.value = null
                    _generatorState.update { it.copy(validationError = result.reason) }
                    showToast(result.reason, ToastTone.WARNING)
                }
            }
        }
    }

    fun downloadSinglePng(context: Context) {
        val current = _generatorState.value
        if (current.inputData.isEmpty()) {
            showToast("Masukkan data terlebih dahulu", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            val pngResult = withContext(Dispatchers.Default) {
                BarcodeGeneratorService.encodePngBytes(current.inputData, current.config)
            }
            pngResult.fold(
                onSuccess = { bytes ->
                    val prefix = current.config.format.name.lowercase()
                    val fileName = "FelScan_${prefix}_${timeProviderMs()}.png"
                    LocalFileExportService.savePngToDownloads(context, bytes, fileName).fold(
                        onSuccess = { saved ->
                            showToast("PNG tersimpan: ${saved.displayLocation}", ToastTone.SUCCESS)
                        },
                        onFailure = { err ->
                            showToast(err.message ?: "Gagal menyimpan PNG", ToastTone.WARNING)
                        },
                    )
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal membuat PNG", ToastTone.WARNING)
                },
            )
        }
    }

    fun shareSinglePng(context: Context) {
        val current = _generatorState.value
        if (current.inputData.isEmpty()) {
            showToast("Masukkan data terlebih dahulu", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            val pngResult = withContext(Dispatchers.Default) {
                BarcodeGeneratorService.encodePngBytes(current.inputData, current.config)
            }
            pngResult.fold(
                onSuccess = { bytes ->
                    val prefix = current.config.format.name.lowercase()
                    val fileName = "FelScan_${prefix}_${timeProviderMs()}.png"
                    runCatching {
                        LocalFileExportService.shareFileBytes(
                            context = context,
                            bytes = bytes,
                            fileName = fileName,
                            mimeType = "image/png",
                            title = "Bagikan ${current.config.format.displayName}",
                        )
                    }.onFailure { err ->
                        showToast(err.message ?: "Gagal membagikan gambar PNG", ToastTone.WARNING)
                    }
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal membuat PNG", ToastTone.WARNING)
                },
            )
        }
    }

    fun resetGenerator() {
        val settings = appSettings.value
        _generatorPreviewBitmap.value = null
        _generatorState.value = GeneratorUiState(
            inputData = "",
            config = GeneratorConfig(
                resolutionPx = settings.defaultPngResolution,
                codeColorArgb = settings.defaultQrColorArgb,
            ),
            validationError = null,
        )
        showToast("Generator direset", ToastTone.INFO)
    }

    // --- Batch Generator ---

    fun onBatchFormatChange(format: DetectedBarcodeFormat) {
        val settings = appSettings.value
        val nextColor = if (format == DetectedBarcodeFormat.QR_CODE) {
            settings.defaultQrColorArgb
        } else {
            settings.defaultBarcodeColorArgb
        }
        _batchState.update { state ->
            state.copy(
                config = state.config.copy(format = format, codeColorArgb = nextColor),
                stagedItems = state.stagedItems.map { entry ->
                    entry.copy(
                        format = format,
                        isValid = null,
                        errorReason = null,
                        outputFileName = null,
                        isGenerated = false,
                    )
                },
                hasProcessed = false,
            )
        }
    }

    fun onBatchMultilineInputChange(value: String) {
        _batchState.update { it.copy(multilineInput = value) }
    }

    fun onBatchResolutionChange(resolutionPx: Int) {
        _batchState.update { it.copy(config = it.config.copy(resolutionPx = resolutionPx)) }
    }

    fun onBatchMarginChange(marginModules: Int) {
        _batchState.update { it.copy(config = it.config.copy(marginModules = marginModules)) }
    }

    fun onBatchCodeColorChange(colorArgb: Int) {
        _batchState.update { it.copy(config = it.config.copy(codeColorArgb = colorArgb)) }
    }

    fun onBatchBackgroundColorChange(colorArgb: Int) {
        _batchState.update { it.copy(config = it.config.copy(backgroundColorArgb = colorArgb)) }
    }

    fun onBatchErrorCorrectionChange(level: QrErrorCorrection) {
        _batchState.update { it.copy(config = it.config.copy(qrErrorCorrection = level)) }
    }

    fun addBatchLines() {
        val current = _batchState.value
        val lines = current.multilineInput
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()

        if (lines.isEmpty()) {
            showToast("Masukkan minimal 1 baris data terlebih dahulu", ToastTone.WARNING)
            return
        }

        val timestamp = timeProviderMs()
        val newEntries = lines.mapIndexed { index, text ->
            BatchEntry(
                id = "${timestamp}_${current.stagedItems.size + index}",
                payload = text,
                format = current.config.format,
            )
        }

        _batchState.update {
            it.copy(
                multilineInput = "",
                stagedItems = it.stagedItems + newEntries,
                hasProcessed = false,
            )
        }
        showToast("${newEntries.size} data ditambahkan ke batch", ToastTone.SUCCESS)
    }

    fun addImportedBatchLines(lines: List<String>) {
        val clean = lines.filter { it.isNotEmpty() }
        if (clean.isEmpty()) {
            showToast("Tidak ada data valid untuk diimpor", ToastTone.WARNING)
            return
        }
        val current = _batchState.value
        val timestamp = timeProviderMs()
        val newEntries = clean.mapIndexed { index, text ->
            BatchEntry(
                id = "imp_${timestamp}_${current.stagedItems.size + index}",
                payload = text,
                format = current.config.format,
            )
        }
        _batchState.update {
            it.copy(
                stagedItems = it.stagedItems + newEntries,
                hasProcessed = false,
            )
        }
        showToast("${newEntries.size} item berhasil diimpor ke daftar batch", ToastTone.SUCCESS)
    }

    fun addSingleBatchEntry(payload: String) {
        if (payload.isEmpty()) {
            showToast("Data tidak boleh kosong", ToastTone.WARNING)
            return
        }
        val current = _batchState.value
        val newEntry = BatchEntry(
            id = "man_${timeProviderMs()}_${current.stagedItems.size}",
            payload = payload,
            format = current.config.format,
        )
        _batchState.update {
            it.copy(
                stagedItems = it.stagedItems + newEntry,
                hasProcessed = false,
            )
        }
        showToast("1 baris ditambahkan ke tabel batch", ToastTone.SUCCESS)
    }

    fun editBatchEntry(id: String, newPayload: String) {
        _batchState.update { state ->
            val updatedList = state.stagedItems.map { entry ->
                if (entry.id == id) {
                    entry.copy(
                        payload = newPayload,
                        isValid = null,
                        errorReason = null,
                        outputFileName = null,
                        isGenerated = false,
                    )
                } else {
                    entry
                }
            }
            val finalList = if (state.hasProcessed) {
                BatchProcessor.processBatchEntries(updatedList)
            } else {
                updatedList
            }
            state.copy(stagedItems = finalList)
        }
        showToast("Data batch diperbarui", ToastTone.INFO)
    }

    fun removeBatchEntry(id: String) {
        _batchState.update { state ->
            val remaining = state.stagedItems.filterNot { it.id == id }
            state.copy(
                stagedItems = remaining,
                hasProcessed = if (remaining.isEmpty()) false else state.hasProcessed,
            )
        }
    }

    fun requestClearBatchEntries() {
        if (_batchState.value.stagedItems.isEmpty()) return
        _confirmDialog.value = ConfirmDialogState(
            title = "Kosongkan Daftar Batch?",
            message = "Semua data pada tabel batch saat ini akan dihapus.",
            confirmLabel = "Kosongkan",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                _batchState.update {
                    it.copy(
                        stagedItems = emptyList(),
                        hasProcessed = false,
                        isZipInProgress = false,
                        zipProgress = 0f,
                    )
                }
                showToast("Daftar batch dikosongkan", ToastTone.INFO)
            },
        )
    }

    fun generateBatchCodes() {
        val current = _batchState.value
        if (current.stagedItems.isEmpty()) {
            showToast("Tambahkan data terlebih dahulu", ToastTone.WARNING)
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val processed = withContext(Dispatchers.Default) {
                BatchProcessor.processBatchEntries(current.stagedItems)
            }
            _batchState.update {
                it.copy(
                    stagedItems = processed,
                    hasProcessed = true,
                )
            }
            _isLoading.value = false
            val ok = processed.count { it.isValid == true }
            val fail = processed.count { it.isValid == false }
            val tone = if (ok > 0) ToastTone.SUCCESS else ToastTone.WARNING
            showToast("Batch selesai: $ok berhasil, $fail gagal", tone)
        }
    }

    fun downloadBatchSinglePng(context: Context, entry: BatchEntry) {
        val current = _batchState.value
        val itemConfig = current.config.copy(format = entry.format)
        viewModelScope.launch {
            val pngResult = withContext(Dispatchers.Default) {
                BarcodeGeneratorService.encodePngBytes(entry.payload, itemConfig)
            }
            pngResult.fold(
                onSuccess = { bytes ->
                    val fileName = entry.outputFileName ?: "FelScan_${entry.id}.png"
                    LocalFileExportService.savePngToDownloads(context, bytes, fileName).fold(
                        onSuccess = { saved ->
                            showToast("Tersimpan: ${saved.displayLocation}", ToastTone.SUCCESS)
                        },
                        onFailure = { err ->
                            showToast(err.message ?: "Gagal menyimpan PNG", ToastTone.WARNING)
                        },
                    )
                },
                onFailure = { err ->
                    showToast(err.message ?: "Item gagal dibuat", ToastTone.WARNING)
                },
            )
        }
    }

    fun downloadBatchZip(context: Context) {
        val current = _batchState.value
        if (current.isZipInProgress || current.stagedItems.isEmpty()) return

        viewModelScope.launch {
            _batchState.update { it.copy(isZipInProgress = true, zipProgress = 0f) }
            val zipOutcome = withContext(Dispatchers.Default) {
                BatchProcessor.buildBatchZipBytes(
                    entries = current.stagedItems,
                    baseConfig = current.config,
                    epochMs = timeProviderMs(),
                    onProgress = { done, total ->
                        val fraction = if (total > 0) done.toFloat() / total.toFloat() else 0f
                        _batchState.update { it.copy(zipProgress = fraction) }
                    },
                )
            }
            zipOutcome.fold(
                onSuccess = { zipResult ->
                    LocalFileExportService.saveZipToDownloads(
                        context = context,
                        zipBytes = zipResult.zipBytes,
                        fileName = zipResult.zipFileName,
                    ).fold(
                        onSuccess = { saved ->
                            showToast(
                                "ZIP (${zipResult.includedCount} PNG) tersimpan: ${saved.displayLocation}",
                                ToastTone.SUCCESS,
                            )
                        },
                        onFailure = { err ->
                            showToast(err.message ?: "Gagal menyimpan arsip ZIP", ToastTone.WARNING)
                        },
                    )
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal membuat arsip ZIP", ToastTone.WARNING)
                },
            )
            _batchState.update { it.copy(isZipInProgress = false, zipProgress = 0f) }
        }
    }

    fun shareBatchZip(context: Context) {
        val current = _batchState.value
        if (current.isZipInProgress || current.stagedItems.isEmpty()) return

        viewModelScope.launch {
            _batchState.update { it.copy(isZipInProgress = true, zipProgress = 0f) }
            val zipOutcome = withContext(Dispatchers.Default) {
                BatchProcessor.buildBatchZipBytes(
                    entries = current.stagedItems,
                    baseConfig = current.config,
                    epochMs = timeProviderMs(),
                    onProgress = { done, total ->
                        val fraction = if (total > 0) done.toFloat() / total.toFloat() else 0f
                        _batchState.update { it.copy(zipProgress = fraction) }
                    },
                )
            }
            zipOutcome.fold(
                onSuccess = { zipResult ->
                    runCatching {
                        LocalFileExportService.shareFileBytes(
                            context = context,
                            bytes = zipResult.zipBytes,
                            fileName = zipResult.zipFileName,
                            mimeType = "application/zip",
                            title = "Bagikan Batch ZIP FelScan",
                        )
                    }.onFailure { err ->
                        showToast(err.message ?: "Gagal membagikan ZIP", ToastTone.WARNING)
                    }
                },
                onFailure = { err ->
                    showToast(err.message ?: "Gagal membuat ZIP", ToastTone.WARNING)
                },
            )
            _batchState.update { it.copy(isZipInProgress = false, zipProgress = 0f) }
        }
    }

    fun showToast(text: String, tone: ToastTone = ToastTone.INFO) {
        toastJob?.cancel()
        _toastMessage.value = ToastMessage(text = text, tone = tone)
        toastJob = viewModelScope.launch {
            delay(Constants.TOAST_DURATION_MS)
            _toastMessage.value = null
        }
    }
}

class FelScanViewModelFactory(
    private val repository: FelScanRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FelScanViewModel::class.java)) {
            return FelScanViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
