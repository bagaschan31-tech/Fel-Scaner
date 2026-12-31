package com.example.service.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.model.BoundingBoxRect
import com.example.model.DetectedBarcodeFormat
import com.example.model.RawImageBarcodeDetection
import com.example.model.ScanResult
import com.example.model.ScanSource
import com.example.model.ScannerError
import com.example.util.Constants
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.Result
import com.google.zxing.ResultPoint
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

sealed interface ImageScanOutcome {
    data class Success(val result: ScanResult) : ImageScanOutcome
    data class Failure(val error: ScannerError) : ImageScanOutcome
}

sealed interface ImageMultiScanOutcome {
    data class Success(
        val detections: List<RawImageBarcodeDetection>,
        val imageWidth: Int,
        val imageHeight: Int,
    ) : ImageMultiScanOutcome

    data class Failure(val error: ScannerError) : ImageMultiScanOutcome
}

/**
 * Fully offline gallery image scanner for Single and Batch Multi-Code detection.
 * Primary: ML Kit InputImage; Fallback: ZXing MultiFormatReader / GenericMultipleBarcodeReader.
 */
class ImageBarcodeScanner(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun scanFromUri(context: Context, uri: Uri): ImageScanOutcome =
        withContext(ioDispatcher) {
            val bitmap = decodeScaledBitmap(context, uri)
                ?: return@withContext ImageScanOutcome.Failure(ScannerError.InvalidImage)

            try {
                // Try ML Kit first on device
                val mlKitOutcome = scanWithMlKit(context, uri)
                if (mlKitOutcome is ImageScanOutcome.Success) {
                    return@withContext mlKitOutcome
                }

                // Fallback to pure-Java ZXing MultiFormatReader
                val zxingResult = decodeBitmapWithZxing(bitmap)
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
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }

    suspend fun scanMultipleFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = Constants.BATCH_MAX_IMAGE_DIMENSION,
    ): ImageMultiScanOutcome = withContext(ioDispatcher) {
        val bitmap = decodeScaledBitmap(
            context = context,
            uri = uri,
            maxDimension = maxDimension,
        ) ?: return@withContext ImageMultiScanOutcome.Failure(ScannerError.InvalidImage)

        try {
            val mlKitDetections = scanMultipleWithMlKit(bitmap)
            if (mlKitDetections.isNotEmpty()) {
                return@withContext ImageMultiScanOutcome.Success(
                    detections = mlKitDetections,
                    imageWidth = bitmap.width,
                    imageHeight = bitmap.height,
                )
            }

            val zxingDetections = decodeBitmapMultipleWithZxing(bitmap)
            if (zxingDetections.isNotEmpty()) {
                return@withContext ImageMultiScanOutcome.Success(
                    detections = zxingDetections,
                    imageWidth = bitmap.width,
                    imageHeight = bitmap.height,
                )
            }

            ImageMultiScanOutcome.Failure(ScannerError.CodeNotFound)
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private suspend fun scanWithMlKit(context: Context, uri: Uri): ImageScanOutcome =
        suspendCancellableCoroutine { continuation ->
            val scanner = runCatching {
                BarcodeScanning.getClient(BarcodeFormatMapper.createMlKitOptions())
            }.getOrNull()

            if (scanner == null) {
                continuation.resume(ImageScanOutcome.Failure(ScannerError.CodeNotFound))
                return@suspendCancellableCoroutine
            }

            val inputImage = try {
                InputImage.fromFilePath(context, uri)
            } catch (_: Exception) {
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
                    runCatching { scanner.close() }
                }
        }

    private suspend fun scanMultipleWithMlKit(bitmap: Bitmap): List<RawImageBarcodeDetection> =
        suspendCancellableCoroutine { continuation ->
            val scanner = runCatching {
                BarcodeScanning.getClient(BarcodeFormatMapper.createMlKitOptions())
            }.getOrNull()

            if (scanner == null) {
                continuation.resume(emptyList())
                return@suspendCancellableCoroutine
            }

            val inputImage = try {
                InputImage.fromBitmap(bitmap, 0)
            } catch (_: Exception) {
                runCatching { scanner.close() }
                continuation.resume(emptyList())
                return@suspendCancellableCoroutine
            }

            scanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val detections = barcodes.mapNotNull { barcode ->
                        val raw = BarcodeFormatMapper.extractRawString(
                            rawValue = barcode.rawValue,
                            rawBytes = barcode.rawBytes,
                        ) ?: return@mapNotNull null
                        val format = BarcodeFormatMapper.fromMlKitFormat(barcode.format)
                        if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) {
                            return@mapNotNull null
                        }
                        val rect = barcode.boundingBox?.let { box ->
                            BoundingBoxRect(
                                left = box.left.toFloat(),
                                top = box.top.toFloat(),
                                right = box.right.toFloat(),
                                bottom = box.bottom.toFloat(),
                            )
                        }
                        RawImageBarcodeDetection(
                            rawValue = raw,
                            format = format,
                            boundingBox = rect,
                        )
                    }
                    continuation.resume(detections)
                }
                .addOnFailureListener {
                    continuation.resume(emptyList())
                }
                .addOnCompleteListener {
                    runCatching { scanner.close() }
                }
        }

    internal fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600,
    ): Bitmap? {
        return runCatching {
            val exifOrientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return null
            }

            var sampleSize = 1
            val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (largest / (sampleSize * 2) >= maxDimension) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            if (sampleSize > 1 && isUniformSolidBitmap(decoded)) {
                if (!decoded.isRecycled) decoded.recycle()
                decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(
                        stream,
                        null,
                        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
                    )
                } ?: return null
            }

            val transformed = applyExifTransform(decoded, exifOrientation)
            downsampleIfAboveMax(transformed, maxDimension)
        }.getOrNull()
    }

    private fun isUniformSolidBitmap(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return true
        val samples = listOf(
            bitmap.getPixel(0, 0),
            bitmap.getPixel(w - 1, 0),
            bitmap.getPixel(0, h - 1),
            bitmap.getPixel(w - 1, h - 1),
            bitmap.getPixel(w / 2, h / 2),
            bitmap.getPixel(w / 3, h / 3),
            bitmap.getPixel((w * 2) / 3, (h * 2) / 3),
        )
        val first = samples.first()
        return samples.all { it == first }
    }

    private fun downsampleIfAboveMax(source: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxDimension || maxDimension <= 0) return source
        val scale = maxDimension.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        if (!isUniformSolidBitmap(scaled) || isUniformSolidBitmap(source)) {
            if (scaled !== source && !source.isRecycled) {
                source.recycle()
            }
            return scaled
        }
        if (scaled !== source && !scaled.isRecycled) {
            scaled.recycle()
        }
        // Fallback pixel-accurate subsampling when Canvas scaling is unavailable (e.g. JVM shadows)
        val srcW = source.width
        val srcH = source.height
        val srcPixels = IntArray(srcW * srcH)
        source.getPixels(srcPixels, 0, srcW, 0, 0, srcW, srcH)
        val dstPixels = IntArray(targetW * targetH)
        for (y in 0 until targetH) {
            val srcY = ((y.toLong() * srcH) / targetH).toInt().coerceIn(0, srcH - 1)
            val srcRow = srcY * srcW
            val dstRow = y * targetW
            for (x in 0 until targetW) {
                val srcX = ((x.toLong() * srcW) / targetW).toInt().coerceIn(0, srcW - 1)
                dstPixels[dstRow + x] = srcPixels[srcRow + srcX]
            }
        }
        if (!source.isRecycled) {
            source.recycle()
        }
        return Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).apply {
            setPixels(dstPixels, 0, targetW, 0, 0, targetW, targetH)
        }
    }

    private fun applyExifTransform(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }
        val transformed = Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true,
        )
        if (transformed !== source && !source.isRecycled) {
            source.recycle()
        }
        return transformed
    }

    fun decodeBitmapWithZxing(bitmap: Bitmap): Pair<String, DetectedBarcodeFormat>? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return decodeRgbPixelsWithZxing(pixels, width, height)
    }

    fun decodeBitmapMultipleWithZxing(bitmap: Bitmap): List<RawImageBarcodeDetection> {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return emptyList()
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return decodeRgbPixelsMultipleWithZxing(pixels, width, height)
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

    fun decodeRgbPixelsMultipleWithZxing(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): List<RawImageBarcodeDetection> {
        val hints = BarcodeFormatMapper.createZxingHints()
        val oneDFormats = listOf(
            com.google.zxing.BarcodeFormat.CODE_128,
            com.google.zxing.BarcodeFormat.EAN_13,
            com.google.zxing.BarcodeFormat.EAN_8,
            com.google.zxing.BarcodeFormat.UPC_A,
            com.google.zxing.BarcodeFormat.UPC_E,
            com.google.zxing.BarcodeFormat.CODE_39,
            com.google.zxing.BarcodeFormat.CODE_93,
            com.google.zxing.BarcodeFormat.ITF,
            com.google.zxing.BarcodeFormat.CODABAR,
        )
        val oneDHints = hints.toMutableMap().apply {
            put(com.google.zxing.DecodeHintType.POSSIBLE_FORMATS, oneDFormats)
        }
        val baseReader = MultiFormatReader().apply { setHints(hints) }
        val oneDReader = MultiFormatReader().apply { setHints(oneDHints) }
        val multiReader = GenericMultipleBarcodeReader(baseReader)
        val qrMultiReader = QRCodeMultiReader()

        val collected = mutableListOf<RawImageBarcodeDetection>()

        fun is2DMatrixFormat(format: DetectedBarcodeFormat): Boolean = when (format) {
            DetectedBarcodeFormat.QR_CODE,
            DetectedBarcodeFormat.DATA_MATRIX,
            DetectedBarcodeFormat.AZTEC,
            DetectedBarcodeFormat.PDF417,
            -> true
            else -> false
        }

        fun belongsToSamePhysicalCode(
            a: RawImageBarcodeDetection,
            b: RawImageBarcodeDetection,
        ): Boolean {
            if (a.format != b.format || a.rawValue != b.rawValue) return false
            val boxA = a.boundingBox ?: return true
            val boxB = b.boundingBox ?: return true

            val centerAX = (boxA.left + boxA.right) * 0.5f
            val centerAY = (boxA.top + boxA.bottom) * 0.5f
            val centerBX = (boxB.left + boxB.right) * 0.5f
            val centerBY = (boxB.top + boxB.bottom) * 0.5f

            val xOverlaps = boxA.left <= boxB.right + 48f && boxB.left <= boxA.right + 48f
            val yOverlaps = boxA.top <= boxB.bottom + 48f && boxB.top <= boxA.bottom + 48f
            if (xOverlaps && yOverlaps) return true

            // 1D barcodes emit resultPoints on a single scan row y, which varies across crop tiles
            return if (!is2DMatrixFormat(a.format)) {
                xOverlaps && kotlin.math.abs(centerAY - centerBY) <= 280f
            } else {
                kotlin.math.abs(centerAX - centerBX) <= 64f &&
                    kotlin.math.abs(centerAY - centerBY) <= 64f
            }
        }

        fun addDetection(detection: RawImageBarcodeDetection, xOffset: Int = 0, yOffset: Int = 0) {
            val shiftedBox = detection.boundingBox?.let { box ->
                BoundingBoxRect(
                    left = box.left + xOffset,
                    top = box.top + yOffset,
                    right = box.right + xOffset,
                    bottom = box.bottom + yOffset,
                )
            }
            val shifted = detection.copy(boundingBox = shiftedBox)
            if (collected.none { existing -> belongsToSamePhysicalCode(existing, shifted) }) {
                collected.add(shifted)
            }
        }

        fun scanSubRegion(subSource: RGBLuminanceSource, xOff: Int, yOff: Int) {
            val candidates = listOf(
                BinaryBitmap(HybridBinarizer(subSource)),
                BinaryBitmap(GlobalHistogramBinarizer(subSource)),
            )
            for (binaryBitmap in candidates) {
                // 1. Multi-QR specialized reader
                runCatching { qrMultiReader.decodeMultiple(binaryBitmap, hints) }
                    .getOrNull()
                    ?.forEach { res ->
                        toRawDetection(res)?.let { addDetection(it, xOff, yOff) }
                    }

                // 2. Generic multiple reader (handles multiple QR + spaced 1D/2D)
                val multiResults: Array<Result>? = try {
                    multiReader.decodeMultiple(binaryBitmap, hints)
                } catch (_: NotFoundException) {
                    null
                } catch (_: Exception) {
                    null
                } finally {
                    baseReader.reset()
                }
                multiResults?.forEach { res ->
                    toRawDetection(res)?.let { addDetection(it, xOff, yOff) }
                }

                // 3. Direct single reader pass (ensures 1D/2D single code in sub-tile isn't skipped)
                try {
                    val single = baseReader.decodeWithState(binaryBitmap)
                    toRawDetection(single)?.let { addDetection(it, xOff, yOff) }
                } catch (_: NotFoundException) {
                    // Ignore
                } catch (_: Exception) {
                    // Ignore
                } finally {
                    baseReader.reset()
                }

                // 4. Dedicated 1D-only reader pass so co-located 2D QR never masks adjacent 1D barcodes
                try {
                    val single1D = oneDReader.decodeWithState(binaryBitmap)
                    toRawDetection(single1D)?.let { addDetection(it, xOff, yOff) }
                } catch (_: NotFoundException) {
                    // Ignore
                } catch (_: Exception) {
                    // Ignore
                } finally {
                    oneDReader.reset()
                }
            }
        }

        val fullSource = RGBLuminanceSource(width, height, pixels)
        scanSubRegion(fullSource, 0, 0)

        // Run overlapping halves, quadrants, and center crop for dense/mixed 2D + 1D layouts
        if (width >= 200 && height >= 200) {
            val halfW = (width * 0.56f).toInt().coerceAtLeast(1)
            val rightX = (width - halfW).coerceAtLeast(0)
            val exactHalfW = (width / 2).coerceAtLeast(1)
            val halfH = (height * 0.56f).toInt().coerceAtLeast(1)
            val bottomY = (height - halfH).coerceAtLeast(0)

            val regions = listOf(
                intArrayOf(0, 0, halfW, height),
                intArrayOf(rightX, 0, width - rightX, height),
                intArrayOf(exactHalfW, 0, width - exactHalfW, height),
                intArrayOf(0, 0, width, halfH),
                intArrayOf(0, bottomY, width, height - bottomY),
                intArrayOf(0, 0, halfW, halfH),
                intArrayOf(rightX, 0, width - rightX, halfH),
                intArrayOf(0, bottomY, halfW, height - bottomY),
                intArrayOf(rightX, bottomY, width - rightX, height - bottomY),
                intArrayOf(width / 4, height / 4, width / 2, height / 2),
            )
            for (r in regions) {
                val rx = r[0]
                val ry = r[1]
                val rw = r[2]
                val rh = r[3]
                if (rw >= 64 && rh >= 64 && fullSource.isCropSupported) {
                    val cropped = fullSource.crop(rx, ry, rw, rh) as RGBLuminanceSource
                    scanSubRegion(cropped, rx, ry)
                }
            }
        }

        return collected
    }

    private fun toRawDetection(result: Result): RawImageBarcodeDetection? {
        val raw = result.text
        if (raw.isNullOrEmpty()) return null
        val format = BarcodeFormatMapper.fromZxingFormat(result.barcodeFormat)
        if (format == DetectedBarcodeFormat.UNKNOWN || !format.isSupported) return null
        val box = boundingBoxFromPoints(result.resultPoints)
        return RawImageBarcodeDetection(
            rawValue = raw,
            format = format,
            boundingBox = box,
        )
    }

    private fun boundingBoxFromPoints(points: Array<ResultPoint>?): BoundingBoxRect? {
        if (points.isNullOrEmpty()) return null
        val valid = points.filterNotNull()
        if (valid.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in valid) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        if (minX > maxX || minY > maxY) return null
        return BoundingBoxRect(
            left = minX,
            top = minY,
            right = maxOf(maxX, minX + 1f),
            bottom = maxOf(maxY, minY + 1f),
        )
    }
}
