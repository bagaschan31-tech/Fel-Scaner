package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FelScanDarkColorScheme = darkColorScheme(
    primary = DarkEmeraldAccent,
    onPrimary = Color(0xFF06261C),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = SoftWhiteInk,
    secondary = DarkNavySurfaceVariant,
    onSecondary = SoftWhiteInk,
    secondaryContainer = Color(0xFF1A4059),
    onSecondaryContainer = SoftWhiteInk,
    tertiary = EmeraldAccent,
    onTertiary = Color(0xFF06261C),
    background = DarkNavyCanvas,
    onBackground = SoftWhiteInk,
    surface = DarkNavySurface,
    onSurface = SoftWhiteInk,
    surfaceVariant = DarkNavySurfaceVariant,
    onSurfaceVariant = DarkSecondaryInk,
    outline = DarkGlassOutline,
    outlineVariant = DarkGlassOutline.copy(alpha = 0.55f),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

private val FelScanLightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = CrispWhite,
    primaryContainer = SoftGreen,
    onPrimaryContainer = PrimaryGreen,
    secondary = DeepNavy,
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFFE6EDF2),
    onSecondaryContainer = DeepNavy,
    tertiary = EmeraldAccent,
    onTertiary = CrispWhite,
    background = MistBackground,
    onBackground = DeepNavy,
    surface = CrispWhite,
    onSurface = DeepNavy,
    surfaceVariant = SoftGreen,
    onSurfaceVariant = SecondaryText,
    outline = SoftBorderTint,
    outlineVariant = SoftBorderTint.copy(alpha = 0.7f),
    error = RoseGlassError,
    onError = CrispWhite,
)

val FelScanShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun FelScanTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val targetScheme = if (darkTheme) FelScanDarkColorScheme else FelScanLightColorScheme
    val targetGlass = if (darkTheme) DarkGlassTokens else LightGlassTokens

    val animDuration = 260
    val primary by animateColorAsState(targetScheme.primary, tween(animDuration), label = "primary")
    val background by animateColorAsState(targetScheme.background, tween(animDuration), label = "background")
    val surface by animateColorAsState(targetScheme.surface, tween(animDuration), label = "surface")
    val onBackground by animateColorAsState(targetScheme.onBackground, tween(animDuration), label = "onBackground")
    val onSurface by animateColorAsState(targetScheme.onSurface, tween(animDuration), label = "onSurface")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        background = background,
        surface = surface,
        onBackground = onBackground,
        onSurface = onSurface,
    )

    CompositionLocalProvider(LocalGlassTokens provides targetGlass) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = FelScanTypography,
            shapes = FelScanShapes,
            content = content,
        )
    }
}
