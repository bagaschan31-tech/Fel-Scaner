package com.example.ui.components.scanner

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.model.BoundingBoxRect
import com.example.model.CameraFrameMeta
import com.example.model.LiveCameraDetectionBox
import com.example.ui.theme.EmeraldAccent

/**
 * Maps a bounding box from upright ML Kit image coordinates into a FILL_CENTER PreviewView viewport.
 * Returns null if frame metadata or viewport dimensions cannot guarantee an accurate projection.
 */
internal fun mapBoundingBoxToPreviewViewport(
    box: BoundingBoxRect,
    frameMeta: CameraFrameMeta?,
    viewWidth: Float,
    viewHeight: Float,
): BoundingBoxRect? {
    if (frameMeta == null ||
        frameMeta.uprightWidth <= 0 ||
        frameMeta.uprightHeight <= 0 ||
        viewWidth <= 0f ||
        viewHeight <= 0f
    ) {
        return null
    }

    val imgW = frameMeta.uprightWidth.toFloat()
    val imgH = frameMeta.uprightHeight.toFloat()
    val scale = maxOf(viewWidth / imgW, viewHeight / imgH)
    val offsetX = (viewWidth - imgW * scale) / 2f
    val offsetY = (viewHeight - imgH * scale) / 2f

    val mappedLeft = (box.left * scale + offsetX).coerceIn(0f, viewWidth)
    val mappedTop = (box.top * scale + offsetY).coerceIn(0f, viewHeight)
    val mappedRight = (box.right * scale + offsetX).coerceIn(0f, viewWidth)
    val mappedBottom = (box.bottom * scale + offsetY).coerceIn(0f, viewHeight)

    if ((mappedRight - mappedLeft) < 8f || (mappedBottom - mappedTop) < 8f) {
        return null
    }

    return BoundingBoxRect(
        left = mappedLeft,
        top = mappedTop,
        right = mappedRight,
        bottom = mappedBottom,
    )
}

@Composable
fun BatchCameraDetectionOverlay(
    boxes: List<LiveCameraDetectionBox>,
    frameMeta: CameraFrameMeta?,
    modifier: Modifier = Modifier,
) {
    if (boxes.isEmpty() || frameMeta == null || frameMeta.uprightWidth <= 0 || frameMeta.uprightHeight <= 0) {
        return
    }

    Canvas(modifier = modifier) {
        val strokeNew = 3.dp.toPx()
        val strokeExisting = 2.dp.toPx()
        val corner = 12.dp.toPx()

        for (item in boxes) {
            val mapped = mapBoundingBoxToPreviewViewport(
                box = item.boundingBox,
                frameMeta = frameMeta,
                viewWidth = size.width,
                viewHeight = size.height,
            ) ?: continue

            val borderColor = if (item.isNew) {
                EmeraldAccent
            } else {
                Color.White.copy(alpha = 0.85f)
            }
            val fillColor = if (item.isNew) {
                EmeraldAccent.copy(alpha = 0.18f)
            } else {
                Color.White.copy(alpha = 0.08f)
            }

            val topLeft = Offset(mapped.left, mapped.top)
            val boxSize = Size(mapped.width, mapped.height)
            drawRoundRect(
                color = fillColor,
                topLeft = topLeft,
                size = boxSize,
                cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                color = borderColor,
                topLeft = topLeft,
                size = boxSize,
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = if (item.isNew) strokeNew else strokeExisting),
            )
        }
    }
}
