package com.example.ui.components.parser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.service.parser.CopyDelimiter
import com.example.service.parser.ParserDelimiter
import com.example.service.parser.SmartParser
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGlassTokens

@Composable
fun SmartParserSection(
    rawText: String,
    onCopyText: (text: String, label: String) -> Unit,
    onShareText: (text: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    var selectedDelimiter by remember(rawText) { mutableStateOf(ParserDelimiter.AUTO) }
    var copyDelimiter by remember { mutableStateOf(CopyDelimiter.NEWLINE) }
    var showDelimiterOptions by remember { mutableStateOf(false) }

    val parseResult = remember(rawText, selectedDelimiter) {
        SmartParser.parse(rawText, selectedDelimiter)
    }

    val triggerCopy: (String, String) -> Unit = { text, label ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onCopyText(text, label)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. FULL DATA SECTION
        LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "FULL DATA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                StatusBadge(label = "${rawText.length} karakter")
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.inputFill)
                    .border(
                        width = 1.dp,
                        color = glass.dividerColor,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(14.dp)
                    .testTag("smart_parser_full_data"),
            ) {
                SelectionContainer {
                    Text(
                        text = rawText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { triggerCopy(rawText, "Full Data") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("scan_result_copy_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Salin Full",
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                OutlinedButton(
                    onClick = { onShareText(rawText, "Bagikan Data FelScan") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("smart_parser_share_full_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Bagikan",
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }

        // 2. PARSED DATA SECTION
        LiquidGlassCard(elevated = true, contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PARSED DATA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (parseResult.detectedDelimiter != null) {
                            "Pemisah: ${parseResult.activeDelimiter.label}"
                        } else {
                            "Teks tunggal tanpa pemisah"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StatusBadge(
                        label = "${parseResult.fields.size} Field",
                        highlight = parseResult.isStructured,
                    )
                    IconButton(
                        onClick = { showDelimiterOptions = !showDelimiterOptions },
                        modifier = Modifier.testTag("parser_options_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Atur pemisah parser",
                            tint = if (showDelimiterOptions) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showDelimiterOptions) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "Deteksi / Pilih Pemisah:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        items(ParserDelimiter.entries) { delimiter ->
                            FilterChip(
                                selected = selectedDelimiter == delimiter,
                                onClick = { selectedDelimiter = delimiter },
                                label = { Text(delimiter.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("parser_delim_${delimiter.name.lowercase()}"),
                            )
                        }
                    }

                    if (parseResult.isStructured) {
                        Text(
                            text = "Pemisah Output Saat Salin:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 6.dp),
                        ) {
                            items(CopyDelimiter.entries) { delim ->
                                FilterChip(
                                    selected = copyDelimiter == delim,
                                    onClick = { copyDelimiter = delim },
                                    label = { Text(delim.label) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (!parseResult.isStructured) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.inputFill)
                        .border(1.dp, glass.dividerColor, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = "Tidak ditemukan pemisah (|, koma, titik koma, tab, atau baris baru). Gunakan tombol opsi di kanan atas untuk memilih pemisah manual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.inputFill)
                        .border(1.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                        .testTag("smart_parser_fields_list"),
                ) {
                    parseResult.fields.forEachIndexed { idx, field ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = if (field.hasPrefix && field.label != null) {
                                        "${field.label} • Field ${field.index}"
                                    } else {
                                        "Field ${field.index}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = field.value,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            IconButton(
                                onClick = {
                                    triggerCopy(
                                        field.value,
                                        field.label?.let { "Field $it" } ?: "Field ${field.index}",
                                    )
                                },
                                modifier = Modifier.testTag("copy_field_${field.index}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin Field ${field.index}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (idx < parseResult.fields.lastIndex) {
                            HorizontalDivider(
                                color = glass.dividerColor,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            triggerCopy(
                                parseResult.formatAllValues(copyDelimiter),
                                "Semua Value",
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_parser_copy_values"),
                    ) {
                        Text("Salin Value")
                    }

                    OutlinedButton(
                        onClick = {
                            triggerCopy(
                                parseResult.formatAllFields(withPrefix = true, outputDelimiter = copyDelimiter),
                                "Semua Field + Prefix",
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_parser_copy_with_prefix"),
                    ) {
                        Text("Salin + Prefix")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            triggerCopy(
                                parseResult.formatAllFields(withPrefix = false, outputDelimiter = copyDelimiter),
                                "Tanpa Prefix",
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_parser_copy_without_prefix"),
                    ) {
                        Text("Salin Tanpa Prefix")
                    }

                    TextButton(
                        onClick = {
                            val summary = buildString {
                                appendLine("FelScan • Hasil (${parseResult.fields.size} Field)")
                                appendLine("Full Data: $rawText")
                                appendLine("---")
                                parseResult.fields.forEach { f ->
                                    if (f.hasPrefix && f.label != null) {
                                        appendLine("${f.label}: ${f.value}")
                                    } else {
                                        appendLine("Field ${f.index}: ${f.value}")
                                    }
                                }
                            }.trim()
                            onShareText(summary, "Bagikan Hasil FelScan")
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_parser_share_all"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Bagikan Semua",
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
