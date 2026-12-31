package com.example.model

enum class LiquidGlassThemePreset(
    val displayName: String,
    val subtitle: String,
    val defaultDark: Boolean,
    val previewPrimaryArgb: Int,
    val previewAccentArgb: Int,
    val previewBackgroundArgb: Int,
) {
    LIGHT_GLASS(
        displayName = "Light Glass",
        subtitle = "Putih kabut & emerald bersih",
        defaultDark = false,
        previewPrimaryArgb = 0xFF174D3D.toInt(),
        previewAccentArgb = 0xFF10B981.toInt(),
        previewBackgroundArgb = 0xFFF5F8F6.toInt(),
    ),
    DARK_GLASS(
        displayName = "Dark Glass",
        subtitle = "Navy gelap & emerald bercahaya",
        defaultDark = true,
        previewPrimaryArgb = 0xFF34D399.toInt(),
        previewAccentArgb = 0xFF10B981.toInt(),
        previewBackgroundArgb = 0xFF102B3F.toInt(),
    ),
    EMERALD_GLASS(
        displayName = "Emerald Glass",
        subtitle = "Hijau giok & kaca segar",
        defaultDark = false,
        previewPrimaryArgb = 0xFF0F5C44.toInt(),
        previewAccentArgb = 0xFF059669.toInt(),
        previewBackgroundArgb = 0xFFEAF5F0.toInt(),
    ),
    OCEAN_GLASS(
        displayName = "Ocean Glass",
        subtitle = "Biru samudra & kaca jernih",
        defaultDark = false,
        previewPrimaryArgb = 0xFF0D4E7A.toInt(),
        previewAccentArgb = 0xFF0284C7.toInt(),
        previewBackgroundArgb = 0xFFEEF6FC.toInt(),
    ),
    LAVENDER_GLASS(
        displayName = "Lavender Glass",
        subtitle = "Ungu lembut & prisma modern",
        defaultDark = false,
        previewPrimaryArgb = 0xFF5B3BA3.toInt(),
        previewAccentArgb = 0xFF9333EA.toInt(),
        previewBackgroundArgb = 0xFFF3EFFC.toInt(),
    ),
    ROSE_GLASS(
        displayName = "Rose Glass",
        subtitle = "Mawar elegan & kaca hangat",
        defaultDark = false,
        previewPrimaryArgb = 0xFF9F2852.toInt(),
        previewAccentArgb = 0xFFE11D48.toInt(),
        previewBackgroundArgb = 0xFFFCF0F4.toInt(),
    ),
}

enum class ThemeAppearanceMode(val label: String) {
    LIGHT("Terang"),
    DARK("Gelap"),
}

data class ThemeCustomizationSettings(
    val preset: LiquidGlassThemePreset = LiquidGlassThemePreset.LIGHT_GLASS,
    val appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.LIGHT,
    val customPrimaryColorArgb: Int? = null,
    val customAccentColorArgb: Int? = null,
    val customBackgroundColorArgb: Int? = null,
    val glassAlpha: Float = 0.78f,
    val blurIntensity: Float = 0.55f,
    val cornerRadiusDp: Float = 22f,
    val textScale: Float = 1.0f,
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
) {
    val isDark: Boolean get() = appearanceMode == ThemeAppearanceMode.DARK
}
