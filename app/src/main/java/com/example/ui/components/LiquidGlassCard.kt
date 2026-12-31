package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CodeFormat
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionConfig

fun Modifier.subtlePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val motion = LocalMotionConfig.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !motion.isMotionReduced) pressedScale else 1f,
        animationSpec = if (motion.isMotionReduced) {
            snap()
        } else {
            spring(stiffness = 550f, dampingRatio = 0.72f)
        },
        label = "press_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun FelScanBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val glass = LocalGlassTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val cornerRadius = size * 0.28f
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = glass.shadowColor,
                spotColor = glass.shadowColor,
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(secondary, primary),
                )
            )
            .border(
                width = 0.9.dp,
                color = Color.White.copy(alpha = 0.35f),
                shape = RoundedCornerShape(cornerRadius),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.56f)) {
            val w = this.size.width
            val h = this.size.height
            val arm = w * 0.28f
            val strokePx = (w * 0.11f).coerceAtLeast(2f)
            val bracketColor = Color.White

            drawLine(bracketColor, Offset(0f, arm), Offset(0f, 0f), strokePx, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, 0f), Offset(arm, 0f), strokePx, StrokeCap.Round)

            drawLine(bracketColor, Offset(w - arm, 0f), Offset(w, 0f), strokePx, StrokeCap.Round)
            drawLine(bracketColor, Offset(w, 0f), Offset(w, arm), strokePx, StrokeCap.Round)

            drawLine(bracketColor, Offset(0f, h - arm), Offset(0f, h), strokePx, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, h), Offset(arm, h), strokePx, StrokeCap.Round)

            drawLine(bracketColor, Offset(w - arm, h), Offset(w, h), strokePx, StrokeCap.Round)
            drawLine(bracketColor, Offset(w, h - arm), Offset(w, h), strokePx, StrokeCap.Round)

            val dotSize = w * 0.20f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(w * 0.24f, h * 0.22f),
                size = Size(dotSize, dotSize),
                cornerRadius = CornerRadius(dotSize * 0.25f),
                style = Stroke(width = strokePx * 0.7f),
            )

            drawLine(
                color = tertiary,
                start = Offset(-w * 0.08f, h * 0.54f),
                end = Offset(w * 1.08f, h * 0.54f),
                strokeWidth = strokePx * 0.95f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(glass.backdropTop, glass.backdropBottom)
                )
            ),
    ) {
        // Soft ambient orb layer with RenderEffect blur on API 31+ (safe fallback on older APIs)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glass.blurRadiusDp > 0.dp) Modifier.blur(glass.blurRadiusDp) else Modifier)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glass.ambientOrbPrimary, Color.Transparent),
                            center = Offset(size.width * 0.14f, size.height * 0.10f),
                            radius = size.width * 0.72f,
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.14f, size.height * 0.10f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glass.ambientOrbSecondary, Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.62f),
                            radius = size.width * 0.66f,
                        ),
                        radius = size.width * 0.66f,
                        center = Offset(size.width * 0.88f, size.height * 0.62f),
                    )
                },
        )
        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    elevated: Boolean = false,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassTokens.current
    val resolvedShape = shape ?: RoundedCornerShape(glass.cornerRadiusDp)
    val fill = if (elevated) glass.cardFillElevated else glass.cardFill
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.cardSpecularTop, glass.cardSpecularBottom),
    )

    Column(
        modifier = modifier
            .shadow(
                elevation = if (elevated) 12.dp else 6.dp,
                shape = resolvedShape,
                ambientColor = glass.shadowColor,
                spotColor = glass.shadowColor,
            )
            .clip(resolvedShape)
            .background(fill)
            .border(width = 1.dp, brush = borderBrush, shape = resolvedShape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun StatusBadge(
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val containerColor = if (highlight) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val contentColor = if (highlight) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(
            width = 0.75.dp,
            color = if (highlight) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            },
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun FormatSegmentedSelector(
    selectedFormat: CodeFormat,
    onSelectFormat: (CodeFormat) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "format",
) {
    val glass = LocalGlassTokens.current
    val motion = LocalMotionConfig.current
    val outerCorner = (glass.cornerRadiusDp - 6.dp).coerceAtLeast(10.dp)
    val innerCorner = (outerCorner - 3.dp).coerceAtLeast(8.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(outerCorner))
            .background(glass.pillBackground)
            .border(
                width = 1.dp,
                color = glass.cardSpecularTop.copy(alpha = 0.6f),
                shape = RoundedCornerShape(outerCorner),
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CodeFormat.entries.forEach { format ->
            val selected = format == selectedFormat
            val interaction = remember { MutableInteractionSource() }
            val bgColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                animationSpec = if (motion.isMotionReduced) snap() else spring(),
                label = "format_pill_bg",
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = if (motion.isMotionReduced) snap() else spring(),
                label = "format_pill_fg",
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .subtlePressScale(interaction)
                    .clip(RoundedCornerShape(innerCorner))
                    .background(bgColor)
                    .clickable(interactionSource = interaction, indication = null) {
                        onSelectFormat(format)
                    }
                    .testTag("${testTagPrefix}_${format.name.lowercase()}")
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (format == CodeFormat.QR_CODE) {
                        Icons.Rounded.QrCode2
                    } else {
                        Icons.Rounded.ViewWeek
                    },
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = format.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}
