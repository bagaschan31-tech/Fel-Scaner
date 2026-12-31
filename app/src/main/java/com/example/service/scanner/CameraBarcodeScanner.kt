package com.example.service.scanner

import android.content.Context
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.model.BoundingBoxRect
import com.example.model.CameraFrameMeta
import com.example.model.DetectedBarcodeFormat
import com.example.model.RawCameraBarcodeDetection
import com.example.model.ScanMode
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ScannerError
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native Android camera barcode scanner powered by CameraX and bundled ML Kit.
 */
class CameraBarcodeScanner(
    private val context: Context,
) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    @Volatile
    private var isScannerInitialized = false
    private val barcodeScanner: BarcodeScanner by lazy {
        isScannerInitialized = true
        BarcodeScanning.getClient(BarcodeFormatMapper.createMlKitOptions())
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null

    private val isStartingOrActive = AtomicBoolean(false)
    private val isProcessingFrame = AtomicBoolean(false)
    @Volatile
    private var isReadingPaused: Boolean = false
    @Volatile
    private var scanMode: ScanMode = ScanMode.SINGLE

    fun setReadingPaused(paused: Boolean) {
        isReadingPaused = paused
    }

    fun setContinuousMode(enabled: Boolean) {
        scanMode = if (enabled) ScanMode.CONTINUOUS else ScanMode.SINGLE
    }

    fun setScanMode(mode: ScanMode) {
        scanMode = mode
    }

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onCodeDetected: (ScanResult) -> Unit,
        onCameraReady: (hasFlashUnit: Boolean) -> Unit,
        onError: (ScannerError) -> Unit,
        onFrameBatchDetected: (List<RawCameraBarcodeDetection>, CameraFrameMeta) -> Unit = { _, _ -> },
    ) {
        if (!isStartingOrActive.compareAndSet(false, true)) {
            return
        }

        val mainExecutor = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)

        providerFuture.addListener(
            {
                try {
                    if (!isStartingOrActive.get() ||
                        lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED
                    ) {
                        isStartingOrActive.set(false)
                        return@addListener
                    }

                    val provider = providerFuture.get()
                    cameraProvider = provider

                    if (!isStartingOrActive.get()) {
                        return@addListener
                    }

                    val selector = CameraSelector.DEFAULT_BACK_CAMERA
                    if (!provider.hasCamera(selector)) {
                        isStartingOrActive.set(false)
                        onError(ScannerError.CameraUnavailable)
                        return@addListener
                    }

                    val preview = Preview.Builder()
                        .build()
                        .also { it.surfaceProvider = previewView.surfaceProvider }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        analyzeFrame(
                            imageProxy = imageProxy,
                            onCodeDetected = onCodeDetected,
                            onFrameBatchDetected = onFrameBatchDetected,
                            onUnsupportedFormat = { onError(ScannerError.UnsupportedFormat) },
                        )
                    }

                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageAnalysis,
                    )
                    activeCamera = camera

                    val hasFlash = camera.cameraInfo.hasFlashUnit()
                    onCameraReady(hasFlash)
                } catch (securityEx: SecurityException) {
                    isStartingOrActive.set(false)
                    onError(ScannerError.PermissionDenied)
                } catch (ex: Exception) {
                    isStartingOrActive.set(false)
                    onError(ScannerError.CameraActivationFailed)
                }
            },
            mainExecutor,
        )
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyzeFrame(
        imageProxy: ImageProxy,
        onCodeDetected: (ScanResult) -> Unit,
        onFrameBatchDetected: (List<RawCameraBarcodeDetection>, CameraFrameMeta) -> Unit,
        onUnsupportedFormat: () -> Unit,
    ) {
        if (isReadingPaused || !isProcessingFrame.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessingFrame.set(false)
            imageProxy.close()
            return
        }

        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val uprightWidth = if (rotationDegrees % 180 != 0) imageProxy.height else imageProxy.width
        val uprightHeight = if (rotationDegrees % 180 != 0) imageProxy.width else imageProxy.height
        val frameMeta = CameraFrameMeta(
            uprightWidth = uprightWidth,
            uprightHeight = uprightHeight,
            rotationDegrees = rotationDegrees,
        )

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            rotationDegrees,
        )

        barcodeScanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                if (isReadingPaused) return@addOnSuccessListener

                when (scanMode) {
                    ScanMode.BATCH -> {
                        val now = System.currentTimeMillis()
                        val detections = buildList {
                            for (barcode in barcodes) {
                                val raw = BarcodeFormatMapper.extractRawString(
                                    rawValue = barcode.rawValue,
                                    rawBytes = barcode.rawBytes,
                                ) ?: continue
                                val format = BarcodeFormatMapper.fromMlKitFormat(barcode.format)
                                if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) {
                                    continue
                                }
                                val rect = barcode.boundingBox?.let { box ->
                                    BoundingBoxRect(
                                        left = box.left.toFloat(),
                                        top = box.top.toFloat(),
                                        right = box.right.toFloat(),
                                        bottom = box.bottom.toFloat(),
                                    )
                                }
                                add(
                                    RawCameraBarcodeDetection(
                                        rawValue = raw,
                                        format = format,
                                        boundingBox = rect,
                                        timestampEpochMs = now,
                                    )
                                )
                            }
                        }
                        onFrameBatchDetected(detections, frameMeta)
                    }

                    ScanMode.CONTINUOUS -> {
                        if (barcodes.isEmpty()) return@addOnSuccessListener
                        for (barcode in barcodes) {
                            val raw = BarcodeFormatMapper.extractRawString(
                                rawValue = barcode.rawValue,
                                rawBytes = barcode.rawBytes,
                            ) ?: continue
                            val format = BarcodeFormatMapper.fromMlKitFormat(barcode.format)
                            if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) {
                                continue
                            }
                            val now = System.currentTimeMillis()
                            onCodeDetected(
                                ScanResult(
                                    id = ScanTimestampFormatter.newId(),
                                    rawValue = raw,
                                    format = format,
                                    source = ScanSource.CAMERA,
                                    timestampEpochMs = now,
                                    formattedTime = ScanTimestampFormatter.format(now),
                                )
                            )
                        }
                    }

                    ScanMode.SINGLE -> {
                        if (barcodes.isEmpty()) return@addOnSuccessListener
                        val barcode = barcodes.firstOrNull() ?: return@addOnSuccessListener
                        val raw = BarcodeFormatMapper.extractRawString(
                            rawValue = barcode.rawValue,
                            rawBytes = barcode.rawBytes,
                        ) ?: return@addOnSuccessListener

                        val format = BarcodeFormatMapper.fromMlKitFormat(barcode.format)
                        if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) {
                            onUnsupportedFormat()
                            return@addOnSuccessListener
                        }

                        isReadingPaused = true
                        val now = System.currentTimeMillis()
                        onCodeDetected(
                            ScanResult(
                                id = ScanTimestampFormatter.newId(),
                                rawValue = raw,
                                format = format,
                                source = ScanSource.CAMERA,
                                timestampEpochMs = now,
                                formattedTime = ScanTimestampFormatter.format(now),
                            )
                        )
                    }
                }
            }
            .addOnCompleteListener {
                isProcessingFrame.set(false)
                imageProxy.close()
            }
    }

    fun focusAtCenter(previewView: PreviewView) {
        val camera = activeCamera ?: return
        val point = previewView.meteringPointFactory.createPoint(
            previewView.width / 2f,
            previewView.height / 2f,
        )
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        runCatching { camera.cameraControl.startFocusAndMetering(action) }
    }

    fun setTorchEnabled(enabled: Boolean): Result<Boolean> {
        val camera = activeCamera ?: return Result.failure(IllegalStateException("Camera inactive"))
        if (!camera.cameraInfo.hasFlashUnit()) {
            return Result.failure(UnsupportedOperationException(ScannerError.TorchUnavailable.userMessage))
        }
        return runCatching {
            camera.cameraControl.enableTorch(enabled)
            enabled
        }
    }

    fun stopCamera() {
        runCatching {
            activeCamera?.cameraControl?.enableTorch(false)
        }
        runCatching {
            cameraProvider?.unbindAll()
        }
        activeCamera = null
        isReadingPaused = false
        isStartingOrActive.set(false)
    }

    fun release() {
        stopCamera()
        if (isScannerInitialized) {
            runCatching { barcodeScanner.close() }
        }
        runCatching { analysisExecutor.shutdown() }
    }
}
