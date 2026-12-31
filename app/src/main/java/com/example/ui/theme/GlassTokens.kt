package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val backdropTop: Color,
    val backdropBottom: Color,
    val ambientOrbPrimary: Color,
    val ambientOrbSecondary: Color,
    val cardFill: Color,
    val cardFillElevated: Color,
    val cardSpecularTop: Color,
    val cardSpecularBottom: Color,
    val navBarFill: Color,
    val navActivePill: Color,
    val pillBackground: Color,
    val inputFill: Color,
    val shadowColor: Color,
    val dividerColor: Color,
    val cornerRadiusDp: Dp = 22.dp,
    val blurRadiusDp: Dp = 12.dp,
    val glassAlpha: Float = 0.78f,
)

@Immutable
data class MotionConfig(
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
) {
    val isMotionReduced: Boolean get() = !animationsEnabled || reducedMotion
    fun duration(defaultMs: Int): Int = if (isMotionReduced) 0 else defaultMs
}

val LightGlassTokens = GlassTokens(
    isDark = false,
    backdropTop = Color(0xFFF5F8F6),
    backdropBottom = Color(0xFFECF3EF),
    ambientOrbPrimary = Color(0xFF174D3D).copy(alpha = 0.09f),
    ambientOrbSecondary = Color(0xFF102B3F).copy(alpha = 0.06f),
    cardFill = Color.White.copy(alpha = 0.78f),
    cardFillElevated = Color.White.copy(alpha = 0.92f),
    cardSpecularTop = Color.White.copy(alpha = 0.96f),
    cardSpecularBottom = Color(0xFF174D3D).copy(alpha = 0.14f),
    navBarFill = Color.White.copy(alpha = 0.86f),
    navActivePill = Color(0xFFEAF2EE).copy(alpha = 0.98f),
    pillBackground = Color(0xFFEAF2EE).copy(alpha = 0.85f),
    inputFill = Color(0xFFFFFFFF).copy(alpha = 0.90f),
    shadowColor = Color(0xFF102B3F).copy(alpha = 0.08f),
    dividerColor = Color(0xFFD6E2DC).copy(alpha = 0.70f),
    cornerRadiusDp = 22.dp,
    blurRadiusDp = 12.dp,
    glassAlpha = 0.78f,
)

val DarkGlassTokens = GlassTokens(
    isDark = true,
    backdropTop = Color(0xFF102B3F),
    backdropBottom = Color(0xFF0A1D2B),
    ambientOrbPrimary = Color(0xFF174D3D).copy(alpha = 0.34f),
    ambientOrbSecondary = Color(0xFF34D399).copy(alpha = 0.10f),
    cardFill = Color(0xFF15354B).copy(alpha = 0.74f),
    cardFillElevated = Color(0xFF1A4059).copy(alpha = 0.88f),
    cardSpecularTop = Color.White.copy(alpha = 0.20f),
    cardSpecularBottom = Color(0xFF34D399).copy(alpha = 0.14f),
    navBarFill = Color(0xFF122E42).copy(alpha = 0.88f),
    navActivePill = Color(0xFF174D3D).copy(alpha = 0.88f),
    pillBackground = Color(0xFF1A4059).copy(alpha = 0.78f),
    inputFill = Color(0xFF0D2333).copy(alpha = 0.75f),
    shadowColor = Color.Black.copy(alpha = 0.36f),
    dividerColor = Color(0xFF2D5570).copy(alpha = 0.65f),
    cornerRadiusDp = 22.dp,
    blurRadiusDp = 12.dp,
    glassAlpha = 0.74f,
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }
val LocalMotionConfig = staticCompositionLocalOf { MotionConfig() }
