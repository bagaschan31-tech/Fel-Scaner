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
import androidx.lifecycle.LifecycleOwner
import com.example.model.DetectedBarcodeFormat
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
    private val barcodeScanner: BarcodeScanner =
        BarcodeScanning.getClient(BarcodeFormatMapper.createMlKitOptions())

    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null

    private val isStartingOrActive = AtomicBoolean(false)
    @Volatile
    private var isReadingPaused: Boolean = false

    fun setReadingPaused(paused: Boolean) {
        isReadingPaused = paused
    }

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onCodeDetected: (ScanResult) -> Unit,
        onCameraReady: (hasFlashUnit: Boolean) -> Unit,
        onError: (ScannerError) -> Unit,
    ) {
        if (!isStartingOrActive.compareAndSet(false, true)) {
            return
        }

        val mainExecutor = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)

        providerFuture.addListener(
            {
                try {
                    val provider = providerFuture.get()
                    cameraProvider = provider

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
                    isReadingPaused = false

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
        onUnsupportedFormat: () -> Unit,
    ) {
        if (isReadingPaused) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees,
        )

        barcodeScanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                if (isReadingPaused || barcodes.isEmpty()) return@addOnSuccessListener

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
            .addOnCompleteListener {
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
        runCatching { barcodeScanner.close() }
        runCatching { analysisExecutor.shutdown() }
    }
}
