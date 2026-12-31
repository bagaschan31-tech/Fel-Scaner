package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.model.LiquidGlassThemePreset
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemeCustomizationSettings

@Composable
fun FelScanTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val fallbackCustomization = remember(darkTheme) {
        ThemeCustomizationSettings(
            preset = if (darkTheme) LiquidGlassThemePreset.DARK_GLASS else LiquidGlassThemePreset.LIGHT_GLASS,
            appearanceMode = if (darkTheme) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT,
        )
    }
    FelScanTheme(
        customization = fallbackCustomization,
        content = content,
    )
}

@Composable
fun FelScanTheme(
    customization: ThemeCustomizationSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemReducedMotion = remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
            scale == 0f
        }.getOrDefault(false)
    }

    val motionConfig = remember(customization.animationsEnabled, customization.reducedMotion, systemReducedMotion) {
        MotionConfig(
            animationsEnabled = customization.animationsEnabled,
            reducedMotion = customization.reducedMotion || systemReducedMotion,
        )
    }

    val resolved = remember(customization) {
        LiquidGlassThemeEngine.resolve(customization)
    }

    val animDuration = motionConfig.duration(260)
    val targetScheme = resolved.colorScheme
    val targetGlass = resolved.glassTokens

    val primary by animateColorAsState(targetScheme.primary, tween(animDuration), label = "primary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, tween(animDuration), label = "primaryContainer")
    val tertiary by animateColorAsState(targetScheme.tertiary, tween(animDuration), label = "tertiary")
    val background by animateColorAsState(targetScheme.background, tween(animDuration), label = "background")
    val surface by animateColorAsState(targetScheme.surface, tween(animDuration), label = "surface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, tween(animDuration), label = "surfaceVariant")
    val onBackground by animateColorAsState(targetScheme.onBackground, tween(animDuration), label = "onBackground")
    val onSurface by animateColorAsState(targetScheme.onSurface, tween(animDuration), label = "onSurface")

    val backdropTop by animateColorAsState(targetGlass.backdropTop, tween(animDuration), label = "backdropTop")
    val backdropBottom by animateColorAsState(targetGlass.backdropBottom, tween(animDuration), label = "backdropBottom")
    val cardFill by animateColorAsState(targetGlass.cardFill, tween(animDuration), label = "cardFill")
    val cardFillElevated by animateColorAsState(targetGlass.cardFillElevated, tween(animDuration), label = "cardFillElevated")
    val navBarFill by animateColorAsState(targetGlass.navBarFill, tween(animDuration), label = "navBarFill")
    val navActivePill by animateColorAsState(targetGlass.navActivePill, tween(animDuration), label = "navActivePill")
    val orbPrimary by animateColorAsState(targetGlass.ambientOrbPrimary, tween(animDuration), label = "orbPrimary")
    val orbSecondary by animateColorAsState(targetGlass.ambientOrbSecondary, tween(animDuration), label = "orbSecondary")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        primaryContainer = primaryContainer,
        tertiary = tertiary,
        background = background,
        surface = surface,
        surfaceVariant = surfaceVariant,
        onBackground = onBackground,
        onSurface = onSurface,
    )

    val animatedGlass = targetGlass.copy(
        backdropTop = backdropTop,
        backdropBottom = backdropBottom,
        cardFill = cardFill,
        cardFillElevated = cardFillElevated,
        navBarFill = navBarFill,
        navActivePill = navActivePill,
        ambientOrbPrimary = orbPrimary,
        ambientOrbSecondary = orbSecondary,
    )

    val typography = remember(customization.textScale) {
        scaledTypography(customization.textScale)
    }

    CompositionLocalProvider(
        LocalGlassTokens provides animatedGlass,
        LocalMotionConfig provides motionConfig,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = typography,
            shapes = resolved.shapes,
            content = content,
        )
    }
}
