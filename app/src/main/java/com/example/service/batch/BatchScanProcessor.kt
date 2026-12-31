package com.example.service.batch

import android.net.Uri
import com.example.model.BatchDetectedItem
import com.example.model.BatchDuplicatePolicy
import com.example.model.BatchSourceType
import com.example.model.LiveCameraDetectionBox
import com.example.model.RawCameraBarcodeDetection
import com.example.model.RawImageBarcodeDetection
import com.example.model.SelectedBatchImage
import com.example.service.parser.SmartParser
import com.example.service.scanner.ImageMultiScanOutcome
import com.example.service.scanner.ScanTimestampFormatter
import com.example.util.Constants
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

data class CameraBatchProcessResult(
    val acceptedItems: List<BatchDetectedItem>,
    val duplicatesSkipped: Int,
    val overlayBoxes: List<LiveCameraDetectionBox>,
)

data class ImageBatchProcessSummary(
    val items: List<BatchDetectedItem>,
    val processedImagesCount: Int,
    val failedImagesCount: Int,
    val failedImageNames: List<String>,
    val duplicatesRemovedCount: Int,
)

data class ImageBatchProgress(
    val processedImagesCount: Int,
    val totalImages: Int,
    val currentImageName: String?,
    val accumulatedItems: List<BatchDetectedItem>,
    val failedImagesCount: Int,
    val failedImageNames: List<String>,
    val duplicatesRemovedCount: Int,
)

/**
 * Pure Kotlin engine for sorting, deduplicating, and sequentially decoding multi-code batches.
 */
object BatchScanProcessor {

    private const val ROW_TOLERANCE_MIN_PX = 28f

    /**
     * Orders detections top-to-bottom in horizontal bands, then left-to-right within each band.
     * Any detections without bounding boxes are placed deterministically at the end in original order.
     */
    fun sortDetectionsReadingOrder(
        detections: List<RawImageBarcodeDetection>,
    ): List<RawImageBarcodeDetection> {
        if (detections.size <= 1) return detections

        val withBox = mutableListOf<RawImageBarcodeDetection>()
        val withoutBox = mutableListOf<RawImageBarcodeDetection>()
        for (item in detections) {
            if (item.boundingBox != null) {
                withBox.add(item)
            } else {
                withoutBox.add(item)
            }
        }

        if (withBox.isEmpty()) return withoutBox

        val avgHeight = withBox.mapNotNull { it.boundingBox?.height }.average().toFloat()
        val rowTolerance = maxOf(ROW_TOLERANCE_MIN_PX, avgHeight * 0.45f)

        val sortedByY = withBox.sortedBy { it.boundingBox!!.centerY }
        val rows = mutableListOf<MutableList<RawImageBarcodeDetection>>()
        val rowAnchorsY = mutableListOf<Float>()

        for (item in sortedByY) {
            val centerY = item.boundingBox!!.centerY
            val existingRowIndex = rowAnchorsY.indexOfFirst { anchorY ->
                abs(centerY - anchorY) <= rowTolerance
            }
            if (existingRowIndex >= 0) {
                rows[existingRowIndex].add(item)
            } else {
                rowAnchorsY.add(centerY)
                rows.add(mutableListOf(item))
            }
        }

        val ordered = mutableListOf<RawImageBarcodeDetection>()
        for (row in rows) {
            row.sortBy { it.boundingBox!!.left }
            ordered.addAll(row)
        }
        ordered.addAll(withoutBox)
        return ordered
    }

    /**
     * Removes duplicate `(format, rawValue)` entries while preserving first-seen order and renumbering #1..N.
     */
    fun deduplicateBatchItems(
        items: List<BatchDetectedItem>,
    ): Pair<List<BatchDetectedItem>, Int> {
        val seen = HashSet<String>(items.size)
        val clean = mutableListOf<BatchDetectedItem>()
        var removedCount = 0

        for (item in items) {
            val key = "${item.format.name}:${item.rawValue}"
            if (seen.add(key)) {
                clean.add(item.copy(sequenceNumber = clean.size + 1))
            } else {
                removedCount++
            }
        }
        return clean to removedCount
    }

    fun renumberItems(items: List<BatchDetectedItem>): List<BatchDetectedItem> =
        items.mapIndexed { index, item -> item.copy(sequenceNumber = index + 1) }

    /**
     * Sequentially decodes a list of images without loading multiple bitmaps into memory at once.
     * Supports coroutine cancellation and continues cleanly even when individual images fail or are empty.
     */
    suspend fun processImagesSequentially(
        batchId: String,
        images: List<SelectedBatchImage>,
        duplicatePolicy: BatchDuplicatePolicy,
        existingItems: List<BatchDetectedItem> = emptyList(),
        startSequenceNumber: Int = existingItems.size + 1,
        timeProviderMs: () -> Long = { System.currentTimeMillis() },
        decoder: suspend (Uri) -> ImageMultiScanOutcome,
        onProgress: (ImageBatchProgress) -> Unit = {},
    ): ImageBatchProcessSummary {
        val accumulated = existingItems.toMutableList()
        val seenKeys = existingItems.mapTo(HashSet()) { "${it.format.name}:${it.rawValue}" }
        var nextSeq = startSequenceNumber
        var processedCount = 0
        var failedCount = 0
        val failedNames = mutableListOf<String>()
        var duplicatesRemoved = 0

        for (image in images) {
            coroutineContext.ensureActive()
            onProgress(
                ImageBatchProgress(
                    processedImagesCount = processedCount,
                    totalImages = images.size,
                    currentImageName = image.displayName,
                    accumulatedItems = accumulated.toList(),
                    failedImagesCount = failedCount,
                    failedImageNames = failedNames.toList(),
                    duplicatesRemovedCount = duplicatesRemoved,
                )
            )

            val outcome = runCatching { decoder(image.uri) }.getOrElse {
                ImageMultiScanOutcome.Failure(com.example.model.ScannerError.InvalidImage)
            }
            coroutineContext.ensureActive()

            when (outcome) {
                is ImageMultiScanOutcome.Failure -> {
                    failedCount++
                    failedNames.add(image.displayName)
                }

                is ImageMultiScanOutcome.Success -> {
                    val ordered = sortDetectionsReadingOrder(outcome.detections)
                    if (ordered.isEmpty()) {
                        failedCount++
                        failedNames.add(image.displayName)
                    } else {
                        for (detection in ordered) {
                            if (!detection.format.isSupported || detection.rawValue.isEmpty()) continue
                            val key = "${detection.format.name}:${detection.rawValue}"
                            if (duplicatePolicy == BatchDuplicatePolicy.REMOVE_DUPLICATES &&
                                !seenKeys.add(key)
                            ) {
                                duplicatesRemoved++
                                continue
                            }

                            seenKeys.add(key)
                            val now = timeProviderMs()
                            val parsed = SmartParser.parse(detection.rawValue)
                            accumulated.add(
                                BatchDetectedItem(
                                    id = "b_${ScanTimestampFormatter.newId()}",
                                    batchId = batchId,
                                    sequenceNumber = nextSeq++,
                                    rawValue = detection.rawValue,
                                    format = detection.format,
                                    sourceType = BatchSourceType.IMAGE,
                                    sourceImageName = image.displayName,
                                    sourceImageUriString = image.uri.toString(),
                                    boundingBox = detection.boundingBox,
                                    timestampEpochMs = now,
                                    formattedTime = ScanTimestampFormatter.format(now),
                                    fieldCount = parsed.fields.size,
                                    parsingSummary = parsed.summaryLabel,
                                    statusLabel = "Terbaca",
                                )
                            )
                        }
                    }
                }
            }

            processedCount++
            onProgress(
                ImageBatchProgress(
                    processedImagesCount = processedCount,
                    totalImages = images.size,
                    currentImageName = image.displayName,
                    accumulatedItems = accumulated.toList(),
                    failedImagesCount = failedCount,
                    failedImageNames = failedNames.toList(),
                    duplicatesRemovedCount = duplicatesRemoved,
                )
            )
        }

        return ImageBatchProcessSummary(
            items = accumulated.toList(),
            processedImagesCount = processedCount,
            failedImagesCount = failedCount,
            failedImageNames = failedNames.toList(),
            duplicatesRemovedCount = duplicatesRemoved,
        )
    }
}

/**
 * Stateful frame-by-frame deduplication and overlay state tracker for Camera Batch mode.
 * Processes all codes in a frame simultaneously while suppressing 30fps static-frame spam.
 */
class BatchCameraDedupEngine {

    private val sessionSeenKeys = HashSet<String>()
    private val lastAcceptedAtByKey = HashMap<String, Long>()
    private val lastAbsentSinceByKey = HashMap<String, Long>()
    private var previousFrameKeys: Set<String> = emptySet()

    fun resetSession() {
        sessionSeenKeys.clear()
        lastAcceptedAtByKey.clear()
        lastAbsentSinceByKey.clear()
        previousFrameKeys = emptySet()
    }

    fun resetFramePresence() {
        previousFrameKeys = emptySet()
        lastAbsentSinceByKey.clear()
    }

    fun seedExistingKeys(items: List<BatchDetectedItem>) {
        sessionSeenKeys.clear()
        items.forEach { sessionSeenKeys.add("${it.format.name}:${it.rawValue}") }
    }

    fun processFrame(
        batchId: String,
        detections: List<RawCameraBarcodeDetection>,
        duplicatePolicy: BatchDuplicatePolicy,
        nextSequenceStart: Int,
        nowMs: Long,
        cooldownMs: Long = Constants.BATCH_CAMERA_COOLDOWN_MS,
        rearmMs: Long = Constants.BATCH_CAMERA_REARM_MS,
    ): CameraBatchProcessResult {
        val currentKeys = HashSet<String>(detections.size)
        detections.forEach { det ->
            if (det.format.isSupported && det.rawValue.isNotEmpty()) {
                currentKeys.add("${det.format.name}:${det.rawValue}")
            }
        }

        // Track keys that exited the camera frame so intentional re-scans can re-arm cleanly
        for (prevKey in previousFrameKeys) {
            if (prevKey !in currentKeys && prevKey !in lastAbsentSinceByKey) {
                lastAbsentSinceByKey[prevKey] = nowMs
            }
        }
        for (key in currentKeys) {
            lastAbsentSinceByKey.remove(key)
        }

        val accepted = mutableListOf<BatchDetectedItem>()
        val overlays = mutableListOf<LiveCameraDetectionBox>()
        val handledInThisFrame = HashSet<String>()
        var skipped = 0
        var seq = nextSequenceStart

        for (det in detections) {
            if (!det.format.isSupported || det.rawValue.isEmpty()) continue
            val key = "${det.format.name}:${det.rawValue}"

            val isAccepted = if (!handledInThisFrame.add(key)) {
                false
            } else {
                shouldAcceptInFrame(
                    key = key,
                    duplicatePolicy = duplicatePolicy,
                    nowMs = nowMs,
                    cooldownMs = cooldownMs,
                    rearmMs = rearmMs,
                )
            }

            if (isAccepted) {
                sessionSeenKeys.add(key)
                lastAcceptedAtByKey[key] = nowMs
                val parsed = SmartParser.parse(det.rawValue)
                accepted.add(
                    BatchDetectedItem(
                        id = "bc_${ScanTimestampFormatter.newId()}",
                        batchId = batchId,
                        sequenceNumber = seq++,
                        rawValue = det.rawValue,
                        format = det.format,
                        sourceType = BatchSourceType.CAMERA,
                        sourceImageName = null,
                        boundingBox = det.boundingBox,
                        timestampEpochMs = nowMs,
                        formattedTime = ScanTimestampFormatter.format(nowMs),
                        fieldCount = parsed.fields.size,
                        parsingSummary = parsed.summaryLabel,
                        statusLabel = "Terbaca",
                    )
                )
            } else if (duplicatePolicy == BatchDuplicatePolicy.REMOVE_DUPLICATES &&
                key in sessionSeenKeys &&
                key !in previousFrameKeys
            ) {
                skipped++
            }

            if (det.boundingBox != null) {
                overlays.add(
                    LiveCameraDetectionBox(
                        key = key,
                        rawValue = det.rawValue,
                        format = det.format,
                        boundingBox = det.boundingBox,
                        isNew = isAccepted,
                        detectedAtMs = nowMs,
                    )
                )
            }
        }

        previousFrameKeys = currentKeys
        return CameraBatchProcessResult(
            acceptedItems = accepted,
            duplicatesSkipped = skipped,
            overlayBoxes = overlays,
        )
    }

    private fun shouldAcceptInFrame(
        key: String,
        duplicatePolicy: BatchDuplicatePolicy,
        nowMs: Long,
        cooldownMs: Long,
        rearmMs: Long,
    ): Boolean {
        if (duplicatePolicy == BatchDuplicatePolicy.REMOVE_DUPLICATES) {
            return key !in sessionSeenKeys
        }

        val lastAccepted = lastAcceptedAtByKey[key] ?: return true
        val elapsed = nowMs - lastAccepted
        val wasInPreviousFrame = key in previousFrameKeys
        if (wasInPreviousFrame) {
            return elapsed >= cooldownMs
        }

        val absentSince = lastAbsentSinceByKey[key]
        val wasAbsentLongEnough = absentSince != null && (nowMs - absentSince) >= rearmMs
        return elapsed >= cooldownMs || wasAbsentLongEnough
    }
}
