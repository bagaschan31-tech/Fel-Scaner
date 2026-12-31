package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.model.LiquidGlassThemePreset
import com.example.model.ThemeCustomizationSettings

data class ResolvedLiquidGlassTheme(
    val colorScheme: ColorScheme,
    val glassTokens: GlassTokens,
    val shapes: Shapes,
)

object LiquidGlassThemeEngine {

    val primaryColorSwatches: List<Pair<String, Int>> = listOf(
        "Emerald" to 0xFF174D3D.toInt(),
        "Teal" to 0xFF0F766E.toInt(),
        "Ocean" to 0xFF0D4E7A.toInt(),
        "Indigo" to 0xFF3730A3.toInt(),
        "Lavender" to 0xFF6D28D9.toInt(),
        "Rose" to 0xFFBE123C.toInt(),
    )

    val accentColorSwatches: List<Pair<String, Int>> = listOf(
        "Mint" to 0xFF10B981.toInt(),
        "Aqua" to 0xFF06B6D4.toInt(),
        "Sky" to 0xFF0EA5E9.toInt(),
        "Violet" to 0xFFA855F7.toInt(),
        "Coral" to 0xFFF43F5E.toInt(),
        "Amber" to 0xFFD97706.toInt(),
    )

    val backgroundColorSwatches: List<Pair<String, Int?>> = listOf(
        "Otomatis" to null,
        "Mist" to 0xFFF5F8F6.toInt(),
        "Ice Blue" to 0xFFEEF6FC.toInt(),
        "Soft Lilac" to 0xFFF3EFFC.toInt(),
        "Blush" to 0xFFFCF0F4.toInt(),
        "Deep Navy" to 0xFF102B3F.toInt(),
        "Obsidian" to 0xFF0F172A.toInt(),
    )

    private data class PresetSeed(
        val lightPrimary: Color,
        val lightSecondary: Color,
        val lightAccent: Color,
        val lightBgTop: Color,
        val lightBgBottom: Color,
        val lightSurface: Color,
        val lightSurfaceVariant: Color,
        val darkPrimary: Color,
        val darkPrimaryContainer: Color,
        val darkAccent: Color,
        val darkBgTop: Color,
        val darkBgBottom: Color,
        val darkSurface: Color,
        val darkSurfaceVariant: Color,
    )

    private fun seedFor(preset: LiquidGlassThemePreset): PresetSeed = when (preset) {
        LiquidGlassThemePreset.LIGHT_GLASS -> PresetSeed(
            lightPrimary = PrimaryGreen,
            lightSecondary = DeepNavy,
            lightAccent = EmeraldAccent,
            lightBgTop = MistBackground,
            lightBgBottom = Color(0xFFECF3EF),
            lightSurface = CrispWhite,
            lightSurfaceVariant = SoftGreen,
            darkPrimary = DarkEmeraldAccent,
            darkPrimaryContainer = DarkEmeraldContainer,
            darkAccent = EmeraldAccent,
            darkBgTop = DarkNavyCanvas,
            darkBgBottom = DarkNavyDeep,
            darkSurface = DarkNavySurface,
            darkSurfaceVariant = DarkNavySurfaceVariant,
        )
        LiquidGlassThemePreset.DARK_GLASS -> PresetSeed(
            lightPrimary = PrimaryGreen,
            lightSecondary = DeepNavy,
            lightAccent = EmeraldAccent,
            lightBgTop = MistBackground,
            lightBgBottom = Color(0xFFECF3EF),
            lightSurface = CrispWhite,
            lightSurfaceVariant = SoftGreen,
            darkPrimary = DarkEmeraldAccent,
            darkPrimaryContainer = DarkEmeraldContainer,
            darkAccent = EmeraldAccent,
            darkBgTop = DarkNavyCanvas,
            darkBgBottom = DarkNavyDeep,
            darkSurface = DarkNavySurface,
            darkSurfaceVariant = DarkNavySurfaceVariant,
        )
        LiquidGlassThemePreset.EMERALD_GLASS -> PresetSeed(
            lightPrimary = Color(0xFF0F5C44),
            lightSecondary = Color(0xFF064E3B),
            lightAccent = Color(0xFF059669),
            lightBgTop = Color(0xFFEAF5F0),
            lightBgBottom = Color(0xFFD9EFE5),
            lightSurface = Color(0xFFFFFFFF),
            lightSurfaceVariant = Color(0xFFDFF2E9),
            darkPrimary = Color(0xFF2DD4BF),
            darkPrimaryContainer = Color(0xFF0F5C44),
            darkAccent = Color(0xFF10B981),
            darkBgTop = Color(0xFF0B2922),
            darkBgBottom = Color(0xFF071A15),
            darkSurface = Color(0xFF11382F),
            darkSurfaceVariant = Color(0xFF164A3E),
        )
        LiquidGlassThemePreset.OCEAN_GLASS -> PresetSeed(
            lightPrimary = Color(0xFF0D4E7A),
            lightSecondary = Color(0xFF0C4A6E),
            lightAccent = Color(0xFF0284C7),
            lightBgTop = Color(0xFFEEF6FC),
            lightBgBottom = Color(0xFFE0EFFA),
            lightSurface = Color(0xFFFFFFFF),
            lightSurfaceVariant = Color(0xFFE3F1FA),
            darkPrimary = Color(0xFF38BDF8),
            darkPrimaryContainer = Color(0xFF0D4E7A),
            darkAccent = Color(0xFF06B6D4),
            darkBgTop = Color(0xFF0B1F33),
            darkBgBottom = Color(0xFF071422),
            darkSurface = Color(0xFF122D47),
            darkSurfaceVariant = Color(0xFF193C5C),
        )
        LiquidGlassThemePreset.LAVENDER_GLASS -> PresetSeed(
            lightPrimary = Color(0xFF5B3BA3),
            lightSecondary = Color(0xFF4C1D95),
            lightAccent = Color(0xFF9333EA),
            lightBgTop = Color(0xFFF3EFFC),
            lightBgBottom = Color(0xFFE8E0FA),
            lightSurface = Color(0xFFFFFFFF),
            lightSurfaceVariant = Color(0xFFEDE7FA),
            darkPrimary = Color(0xFFC084FC),
            darkPrimaryContainer = Color(0xFF4C1D95),
            darkAccent = Color(0xFFA855F7),
            darkBgTop = Color(0xFF1C1530),
            darkBgBottom = Color(0xFF120D21),
            darkSurface = Color(0xFF281E45),
            darkSurfaceVariant = Color(0xFF342759),
        )
        LiquidGlassThemePreset.ROSE_GLASS -> PresetSeed(
            lightPrimary = Color(0xFF9F2852),
            lightSecondary = Color(0xFF881337),
            lightAccent = Color(0xFFE11D48),
            lightBgTop = Color(0xFFFCF0F4),
            lightBgBottom = Color(0xFFF7E2E9),
            lightSurface = Color(0xFFFFFFFF),
            lightSurfaceVariant = Color(0xFFFAE6ED),
            darkPrimary = Color(0xFFFB7185),
            darkPrimaryContainer = Color(0xFF881337),
            darkAccent = Color(0xFFF43F5E),
            darkBgTop = Color(0xFF2D1420),
            darkBgBottom = Color(0xFF1E0C15),
            darkSurface = Color(0xFF3D1C2B),
            darkSurfaceVariant = Color(0xFF4E2538),
        )
    }

    fun resolve(settings: ThemeCustomizationSettings): ResolvedLiquidGlassTheme {
        val seed = seedFor(settings.preset)
        val isDark = settings.isDark
        val safeGlassAlpha = settings.glassAlpha.coerceIn(0.35f, 0.96f)
        val elevatedAlpha = (safeGlassAlpha + 0.14f).coerceAtMost(0.96f)
        val corner = settings.cornerRadiusDp.coerceIn(12f, 32f)
        val blur = (settings.blurIntensity.coerceIn(0f, 1f) * 24f).dp

        val customBg = settings.customBackgroundColorArgb?.let { Color(it) }
        val customPrimary = settings.customPrimaryColorArgb?.let { Color(it) }
        val customAccent = settings.customAccentColorArgb?.let { Color(it) }

        val effectiveDark = customBg?.let { it.luminance() < 0.35f } ?: isDark

        val primary = customPrimary ?: if (effectiveDark) seed.darkPrimary else seed.lightPrimary
        val accent = customAccent ?: if (effectiveDark) seed.darkAccent else seed.lightAccent
        val backdropTop = customBg ?: if (effectiveDark) seed.darkBgTop else seed.lightBgTop
        val backdropBottom = customBg?.let {
            if (effectiveDark) lerp(it, Color.Black, 0.32f) else lerp(it, primary, 0.06f)
        } ?: if (effectiveDark) seed.darkBgBottom else seed.lightBgBottom

        val baseSurface = if (effectiveDark) {
            customBg?.let { lerp(it, Color.White, 0.08f) } ?: seed.darkSurface
        } else {
            seed.lightSurface
        }

        val surfaceVariant = if (effectiveDark) {
            customBg?.let { lerp(it, primary, 0.18f) } ?: seed.darkSurfaceVariant
        } else {
            lerp(backdropTop, primary, 0.10f)
        }

        val onPrimary = contrastingOnColor(primary)
        val onBackground = if (effectiveDark) SoftWhiteInk else Color(0xFF102B3F)
        val onSurface = if (effectiveDark) SoftWhiteInk else Color(0xFF102B3F)
        val onSurfaceVariant = if (effectiveDark) Color(0xFFA7BCC0) else Color(0xFF5D706B)

        val primaryContainer = if (effectiveDark) {
            lerp(backdropTop, primary, 0.36f)
        } else {
            lerp(Color.White, primary, 0.12f)
        }
        val onPrimaryContainer = if (effectiveDark) SoftWhiteInk else primary

        val colorScheme = if (effectiveDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = surfaceVariant,
                onSecondary = SoftWhiteInk,
                secondaryContainer = lerp(baseSurface, accent, 0.20f),
                onSecondaryContainer = SoftWhiteInk,
                tertiary = accent,
                onTertiary = contrastingOnColor(accent),
                background = backdropTop,
                onBackground = onBackground,
                surface = baseSurface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = lerp(baseSurface, Color.White, 0.22f),
                outlineVariant = lerp(baseSurface, Color.White, 0.14f),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = seed.lightSecondary,
                onSecondary = CrispWhite,
                secondaryContainer = lerp(Color.White, seed.lightSecondary, 0.10f),
                onSecondaryContainer = seed.lightSecondary,
                tertiary = accent,
                onTertiary = contrastingOnColor(accent),
                background = backdropTop,
                onBackground = onBackground,
                surface = baseSurface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = lerp(backdropBottom, primary, 0.22f),
                outlineVariant = lerp(backdropBottom, primary, 0.12f),
                error = RoseGlassError,
                onError = CrispWhite,
            )
        }

        val glassTokens = GlassTokens(
            isDark = effectiveDark,
            backdropTop = backdropTop,
            backdropBottom = backdropBottom,
            ambientOrbPrimary = primary.copy(alpha = if (effectiveDark) 0.30f else 0.11f),
            ambientOrbSecondary = accent.copy(alpha = if (effectiveDark) 0.16f else 0.08f),
            cardFill = baseSurface.copy(alpha = safeGlassAlpha),
            cardFillElevated = baseSurface.copy(alpha = elevatedAlpha),
            cardSpecularTop = if (effectiveDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.96f),
            cardSpecularBottom = primary.copy(alpha = if (effectiveDark) 0.20f else 0.16f),
            navBarFill = baseSurface.copy(alpha = (safeGlassAlpha + 0.10f).coerceAtMost(0.95f)),
            navActivePill = primaryContainer.copy(alpha = 0.92f),
            pillBackground = surfaceVariant.copy(alpha = 0.85f),
            inputFill = (if (effectiveDark) backdropBottom else Color.White).copy(alpha = (safeGlassAlpha + 0.06f).coerceAtMost(0.94f)),
            shadowColor = (if (effectiveDark) Color.Black else primary).copy(alpha = if (effectiveDark) 0.36f else 0.10f),
            dividerColor = colorScheme.outline.copy(alpha = 0.55f),
            cornerRadiusDp = corner.dp,
            blurRadiusDp = blur,
            glassAlpha = safeGlassAlpha,
        )

        val shapes = Shapes(
            small = RoundedCornerShape((corner * 0.55f).dp),
            medium = RoundedCornerShape((corner * 0.85f).dp),
            large = RoundedCornerShape(corner.dp),
            extraLarge = RoundedCornerShape((corner + 6f).coerceAtMost(36f).dp),
        )

        return ResolvedLiquidGlassTheme(
            colorScheme = colorScheme,
            glassTokens = glassTokens,
            shapes = shapes,
        )
    }

    private fun contrastingOnColor(background: Color): Color {
        return if (background.luminance() > 0.42f) Color(0xFF0A1D2B) else Color.White
    }
}
