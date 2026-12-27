package com.example.service.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.model.DetectedBarcodeFormat
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ScannerError
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

sealed interface ImageScanOutcome {
    data class Success(val result: ScanResult) : ImageScanOutcome
    data class Failure(val error: ScannerError) : ImageScanOutcome
}

/**
 * Fully offline gallery image scanner.
 * Primary: ML Kit InputImage.fromFilePath; Fallback: ZXing MultiFormatReader over decoded Bitmap.
 */
class ImageBarcodeScanner {

    suspend fun scanFromUri(context: Context, uri: Uri): ImageScanOutcome =
        withContext(Dispatchers.IO) {
            val bitmap = decodeScaledBitmap(context, uri)
                ?: return@withContext ImageScanOutcome.Failure(ScannerError.InvalidImage)

            // Try ML Kit first on device
            val mlKitOutcome = scanWithMlKit(context, uri)
            if (mlKitOutcome is ImageScanOutcome.Success) {
                bitmap.recycle()
                return@withContext mlKitOutcome
            }

            // Fallback to pure-Java ZXing MultiFormatReader
            val zxingResult = decodeBitmapWithZxing(bitmap)
            bitmap.recycle()

            if (zxingResult != null) {
                val (raw, format) = zxingResult
                if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) {
                    return@withContext ImageScanOutcome.Failure(ScannerError.UnsupportedFormat)
                }
                val now = System.currentTimeMillis()
                return@withContext ImageScanOutcome.Success(
                    ScanResult(
                        id = ScanTimestampFormatter.newId(),
                        rawValue = raw,
                        format = format,
                        source = ScanSource.GALLERY,
                        timestampEpochMs = now,
                        formattedTime = ScanTimestampFormatter.format(now),
                    )
                )
            }

            if (mlKitOutcome is ImageScanOutcome.Failure &&
                mlKitOutcome.error is ScannerError.UnsupportedFormat
            ) {
                return@withContext mlKitOutcome
            }

            ImageScanOutcome.Failure(ScannerError.CodeNotFound)
        }

    private suspend fun scanWithMlKit(context: Context, uri: Uri): ImageScanOutcome =
        suspendCancellableCoroutine { continuation ->
            val scanner = BarcodeScanning.getClient(BarcodeFormatMapper.createMlKitOptions())
            val inputImage = try {
                InputImage.fromFilePath(context, uri)
            } catch (ex: Exception) {
                scanner.close()
                continuation.resume(ImageScanOutcome.Failure(ScannerError.InvalidImage))
                return@suspendCancellableCoroutine
            }

            scanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val barcode = barcodes.firstOrNull()
                    if (barcode == null) {
                        continuation.resume(ImageScanOutcome.Failure(ScannerError.CodeNotFound))
                        return@addOnSuccessListener
                    }
                    val raw = BarcodeFormatMapper.extractRawString(
                        rawValue = barcode.rawValue,
                        rawBytes = barcode.rawBytes,
                    )
                    if (raw == null) {
                        continuation.resume(ImageScanOutcome.Failure(ScannerError.CodeNotFound))
                        return@addOnSuccessListener
                    }
                    val format = BarcodeFormatMapper.fromMlKitFormat(barcode.format)
                    if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) {
                        continuation.resume(ImageScanOutcome.Failure(ScannerError.UnsupportedFormat))
                        return@addOnSuccessListener
                    }
                    val now = System.currentTimeMillis()
                    continuation.resume(
                        ImageScanOutcome.Success(
                            ScanResult(
                                id = ScanTimestampFormatter.newId(),
                                rawValue = raw,
                                format = format,
                                source = ScanSource.GALLERY,
                                timestampEpochMs = now,
                                formattedTime = ScanTimestampFormatter.format(now),
                            )
                        )
                    )
                }
                .addOnFailureListener {
                    continuation.resume(ImageScanOutcome.Failure(ScannerError.CodeNotFound))
                }
                .addOnCompleteListener {
                    scanner.close()
                }
        }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int = 1600): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return null
            }

            var sampleSize = 1
            val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (largest / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }

    fun decodeBitmapWithZxing(bitmap: Bitmap): Pair<String, DetectedBarcodeFormat>? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return decodeRgbPixelsWithZxing(pixels, width, height)
    }

    fun decodeRgbPixelsWithZxing(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): Pair<String, DetectedBarcodeFormat>? {
        val source = RGBLuminanceSource(width, height, pixels)
        val reader = MultiFormatReader().apply {
            setHints(BarcodeFormatMapper.createZxingHints())
        }

        val candidates = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(GlobalHistogramBinarizer(source)),
        )

        for (binaryBitmap in candidates) {
            try {
                val decoded = reader.decodeWithState(binaryBitmap)
                val raw = decoded.text
                if (!raw.isNullOrEmpty()) {
                    val format = BarcodeFormatMapper.fromZxingFormat(decoded.barcodeFormat)
                    return raw to format
                }
            } catch (_: NotFoundException) {
                // Try next binarizer
            } catch (_: Exception) {
                // Ignore and fall through
            } finally {
                reader.reset()
            }
        }
        return null
    }
}
