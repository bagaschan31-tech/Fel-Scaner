package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FelScanRepository
import com.example.model.AppSettings
import com.example.model.BatchEntry
import com.example.model.CameraPermissionStatus
import com.example.model.ConfirmDialogState
import com.example.model.DetectedBarcodeFormat
import com.example.model.HistoryCapacity
import com.example.model.ScanHistoryItem
import com.example.model.ScanResult
import com.example.model.ScannerError
import com.example.model.ScannerUiState
import com.example.model.ThemeMode
import com.example.model.ToastMessage
import com.example.model.ToastTone
import com.example.service.batch.BatchProcessor
import com.example.service.export.LocalFileExportService
import com.example.service.generator.BarcodeGenerationResult
import com.example.service.generator.BarcodeGeneratorService
import com.example.service.generator.BarcodeValidationResult
import com.example.service.generator.GeneratorConfig
import com.example.service.generator.QrErrorCorrection
import com.example.service.parser.SmartParser
import com.example.service.scanner.ImageScanOutcome
import com.example.service.scanner.NoOpSmartParserHook
import com.example.service.scanner.SmartParserHook
import com.example.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

class FelScanViewModel(
    private val repository: FelScanRepository,
    private val smartParserHook: SmartParserHook = NoOpSmartParserHook(),
    private val timeProviderMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    val appSettings: StateFlow<AppSettings> = repository.appSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    val themeMode: StateFlow<ThemeMode> = appSettings
        .map { it.themeMode }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeMode.LIGHT,
        )

    val historyItems: StateFlow<List<ScanHistoryItem>> = repository.historyItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val historyCapacity: StateFlow<HistoryCapacity> = historyItems
        .map { HistoryCapacity(count = it.size, max = Constants.MAX_HISTORY_ITEMS) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryCapacity(count = 0, max = Constants.MAX_HISTORY_ITEMS),
        )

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
    private var lastCapturedKey: String? = null
    private var lastCapturedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            val saved = repository.appSettings.first()
            applySettingsDefaults(saved)
        }
    }

    private fun applySettingsDefaults(settings: AppSettings) {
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
            startScanning()
        } else {
            _scannerState.update {
                it.copy(
                    isScanningActive = false,
                    isCameraBound = false,
                    error = ScannerError.PermissionDenied,
                )
            }
            showToast(ScannerError.PermissionDenied.userMessage, ToastTone.WARNING)
        }
    }

    fun startScanning() {
        val current = _scannerState.value
        if (current.isScanningActive || current.isCameraBusy) {
            return
        }
        if (current.permissionStatus != CameraPermissionStatus.GRANTED) {
            _scannerState.update { it.copy(error = ScannerError.PermissionDenied) }
            return
        }
        _scannerState.update {
            it.copy(
                isScanningActive = true,
                isCameraBusy = true,
                isReadingPaused = false,
                currentResult = null,
                error = null,
            )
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
        _scannerState.update {
            it.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                hasFlashUnit = false,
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
        _scannerState.update {
            it.copy(
                isScanningActive = false,
                isCameraBound = false,
                isCameraBusy = false,
                isTorchEnabled = false,
                error = error,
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
                )
            )
        }

        showToast("${result.format.displayName} berhasil terbaca", ToastTone.SUCCESS)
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

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            repository.deleteHistoryRecord(id)
            showToast("Item riwayat dihapus", ToastTone.INFO)
        }
    }

    fun requestClearHistory() {
        if (historyItems.value.isEmpty()) return
        _confirmDialog.value = ConfirmDialogState(
            title = "Hapus Semua Riwayat?",
            message = "Seluruh riwayat scan yang tersimpan di perangkat akan dihapus.",
            confirmLabel = "Hapus Semua",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    repository.clearHistory()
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

    fun updateSettings(newSettings: AppSettings) {
        val old = appSettings.value
        viewModelScope.launch {
            repository.updateAppSettings(newSettings)
            if (old.defaultPngResolution != newSettings.defaultPngResolution ||
                old.defaultQrColorArgb != newSettings.defaultQrColorArgb ||
                old.defaultBarcodeColorArgb != newSettings.defaultBarcodeColorArgb
            ) {
                applySettingsDefaults(newSettings)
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
            message = "Tema, preferensi scanner/generator, dan seluruh riwayat scan akan dikembalikan ke awal.",
            confirmLabel = "Reset",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    _isLoading.value = true
                    repository.resetLocalPreferences()
                    applySettingsDefaults(AppSettings())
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
