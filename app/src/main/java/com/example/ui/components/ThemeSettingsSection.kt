package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LiquidGlassThemePreset
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemeCustomizationSettings
import com.example.ui.theme.LiquidGlassThemeEngine
import com.example.ui.theme.LocalGlassTokens
import kotlin.math.roundToInt

@Composable
fun ThemeCustomizationSection(
    customization: ThemeCustomizationSettings,
    onSelectPreset: (LiquidGlassThemePreset) -> Unit,
    onUpdateCustomization: (ThemeCustomizationSettings) -> Unit,
    onResetTheme: () -> Unit,
) {
    val glass = LocalGlassTokens.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Live Preview Card
        LiquidGlassCard(elevated = true, contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "PRATINJAU TEMA LANGSUNG",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                StatusBadge(label = customization.preset.displayName, highlight = true)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape((customization.cornerRadiusDp * 0.85f).dp))
                    .background(
                        Brush.linearGradient(
                            listOf(glass.backdropTop, glass.backdropBottom)
                        )
                    )
                    .border(1.dp, glass.cardSpecularBottom, RoundedCornerShape((customization.cornerRadiusDp * 0.85f).dp))
                    .padding(12.dp)
                    .testTag("theme_live_preview_card"),
            ) {
                LiquidGlassCard(
                    shape = RoundedCornerShape((customization.cornerRadiusDp * 0.75f).dp),
                    contentPadding = 12.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "FelScan Liquid Glass",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Transparansi ${(customization.glassAlpha * 100).roundToInt()}% • Radius ${customization.cornerRadiusDp.roundToInt()}dp",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Text("Aktif", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // 2. Appearance + 6 Built-In Presets
        LiquidGlassCard(contentPadding = 16.dp) {
            Text(
                text = "TEMA & TAMPILAN LIQUID GLASS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        val nextAppearance = if (customization.isDark) {
                            ThemeAppearanceMode.LIGHT
                        } else {
                            ThemeAppearanceMode.DARK
                        }
                        onUpdateCustomization(
                            customization.copy(appearanceMode = nextAppearance)
                        )
                    }
                    .testTag("settings_theme_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (customization.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Mode ${customization.appearanceMode.label}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Sesuaikan tampilan terang atau gelap untuk tema aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = customization.isDark,
                    onCheckedChange = { isDark ->
                        val nextAppearance = if (isDark) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT
                        val nextPreset = when {
                            isDark && customization.preset == LiquidGlassThemePreset.LIGHT_GLASS ->
                                LiquidGlassThemePreset.DARK_GLASS
                            !isDark && customization.preset == LiquidGlassThemePreset.DARK_GLASS ->
                                LiquidGlassThemePreset.LIGHT_GLASS
                            else -> customization.preset
                        }
                        onUpdateCustomization(
                            customization.copy(
                                preset = nextPreset,
                                appearanceMode = nextAppearance,
                            )
                        )
                    },
                    modifier = Modifier.testTag("settings_theme_switch"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "6 Tema Bawaan Liquid Glass",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.testTag("theme_preset_list"),
            ) {
                items(LiquidGlassThemePreset.entries) { preset ->
                    val selected = customization.preset == preset
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .width(142.dp)
                            .heightIn(min = 72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPreset(preset) }
                            .testTag("theme_preset_${preset.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.previewPrimaryArgb))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.previewAccentArgb))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.previewBackgroundArgb))
                                        .border(0.75.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                                if (selected) {
                                    Spacer(Modifier.weight(1f))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Terpilih",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 3. Color, Transparency, Blur, Corner Radius & Text Scale Customization
        LiquidGlassCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "KUSTOMISASI WARNA & EFEK KACA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Warna Utama (Primary)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ThemeSwatchRow(
                swatches = LiquidGlassThemeEngine.primaryColorSwatches.map { it.first to it.second as Int? },
                selectedArgb = customization.customPrimaryColorArgb,
                onSelect = { argb ->
                    onUpdateCustomization(customization.copy(customPrimaryColorArgb = argb))
                },
                tagPrefix = "theme_primary",
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text("Warna Aksen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ThemeSwatchRow(
                swatches = LiquidGlassThemeEngine.accentColorSwatches.map { it.first to it.second as Int? },
                selectedArgb = customization.customAccentColorArgb,
                onSelect = { argb ->
                    onUpdateCustomization(customization.copy(customAccentColorArgb = argb))
                },
                tagPrefix = "theme_accent",
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text("Warna Latar Belakang", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ThemeSwatchRow(
                swatches = LiquidGlassThemeEngine.backgroundColorSwatches,
                selectedArgb = customization.customBackgroundColorArgb,
                onSelect = { argb ->
                    onUpdateCustomization(customization.copy(customBackgroundColorArgb = argb))
                },
                tagPrefix = "theme_bg",
            )

            Spacer(modifier = Modifier.height(12.dp))
            LabeledThemeSlider(
                label = "Transparansi Kaca",
                valueText = "${(customization.glassAlpha * 100).roundToInt()}%",
                value = customization.glassAlpha,
                range = 0.40f..0.95f,
                testTag = "theme_alpha_slider",
                onValueChange = {
                    onUpdateCustomization(customization.copy(glassAlpha = it))
                },
            )

            LabeledThemeSlider(
                label = "Intensitas Blur Latar",
                valueText = "${(customization.blurIntensity * 100).roundToInt()}%",
                value = customization.blurIntensity,
                range = 0f..1f,
                testTag = "theme_blur_slider",
                onValueChange = {
                    onUpdateCustomization(customization.copy(blurIntensity = it))
                },
            )

            LabeledThemeSlider(
                label = "Kelengkungan Sudut (Radius)",
                valueText = "${customization.cornerRadiusDp.roundToInt()} dp",
                value = customization.cornerRadiusDp,
                range = 12f..32f,
                testTag = "theme_radius_slider",
                onValueChange = {
                    onUpdateCustomization(customization.copy(cornerRadiusDp = it))
                },
            )

            LabeledThemeSlider(
                label = "Skala Teks",
                valueText = "${(customization.textScale * 100).roundToInt()}%",
                value = customization.textScale,
                range = 0.85f..1.25f,
                testTag = "theme_text_scale_slider",
                onValueChange = {
                    onUpdateCustomization(customization.copy(textScale = it))
                },
            )
        }

        // 4. Animation & Reduced Motion + Reset Theme
        LiquidGlassCard(contentPadding = 16.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Animation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "ANIMASI & AKSESIBILITAS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Transisi Tema & Kartu Halus", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Animasi perpindahan warna dan navigasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = customization.animationsEnabled,
                    onCheckedChange = {
                        onUpdateCustomization(customization.copy(animationsEnabled = it))
                    },
                    modifier = Modifier.testTag("settings_animations_switch"),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kurangi Gerakan (Reduced Motion)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Matikan animasi pegas sesuai preferensi aksesibilitas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = customization.reducedMotion,
                    onCheckedChange = {
                        onUpdateCustomization(customization.copy(reducedMotion = it))
                    },
                    modifier = Modifier.testTag("settings_reduced_motion_switch"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onResetTheme,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_reset_theme_button"),
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Reset Tema ke Bawaan", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun ThemeSwatchRow(
    swatches: List<Pair<String, Int?>>,
    selectedArgb: Int?,
    onSelect: (Int?) -> Unit,
    tagPrefix: String,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 6.dp),
    ) {
        items(swatches) { (name, argb) ->
            val selected = selectedArgb == argb
            if (argb == null) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(null) }
                        .testTag("${tagPrefix}_auto"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(name, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                val color = Color(argb)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            shape = CircleShape,
                        )
                        .clickable { onSelect(argb) }
                        .testTag("${tagPrefix}_${name.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "$name dipilih",
                            tint = if (color.luminance() > 0.55f) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledThemeSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatusBadge(label = valueText)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.testTag(testTag),
        )
    }
}
