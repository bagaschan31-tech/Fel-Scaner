package com.example.service.parser

enum class ParserDelimiter(
    val label: String,
    val symbol: Char?,
) {
    AUTO("Otomatis", null),
    PIPE("Pipe (|)", '|'),
    COMMA("Koma (,)", ','),
    SEMICOLON("Titik Koma (;)", ';'),
    TAB("Tab", '\t'),
    NEWLINE("Baris Baru", '\n'),
    NONE("Tanpa Pemisah", null),
}

enum class CopyDelimiter(
    val label: String,
    val separator: String,
) {
    NEWLINE("Baris Baru", "\n"),
    PIPE("Pipe (|)", "|"),
    COMMA("Koma (,)", ","),
    SEMICOLON("Titik Koma (;)", ";"),
    TAB("Tab", "\t"),
}

data class ParsedField(
    val index: Int,
    val label: String?,
    val value: String,
    val hasPrefix: Boolean,
    val rawSegment: String,
)

data class SmartParseResult(
    val rawText: String,
    val detectedDelimiter: ParserDelimiter?,
    val activeDelimiter: ParserDelimiter,
    val fields: List<ParsedField>,
    val isStructured: Boolean,
    val summaryLabel: String,
) {
    fun formatAllValues(outputDelimiter: CopyDelimiter): String {
        if (!isStructured) return rawText
        return fields.joinToString(outputDelimiter.separator) { it.value }
    }

    fun formatAllFields(
        withPrefix: Boolean,
        outputDelimiter: CopyDelimiter,
    ): String {
        if (!isStructured) return rawText
        return fields.joinToString(outputDelimiter.separator) { field ->
            if (withPrefix && field.hasPrefix && field.label != null) {
                "${field.label}:${field.value}"
            } else {
                field.value
            }
        }
    }
}

object SmartParser {

    private val candidateDelimiters = listOf(
        ParserDelimiter.PIPE,
        ParserDelimiter.SEMICOLON,
        ParserDelimiter.COMMA,
        ParserDelimiter.TAB,
        ParserDelimiter.NEWLINE,
    )

    fun parse(
        rawText: String,
        manualDelimiter: ParserDelimiter = ParserDelimiter.AUTO,
    ): SmartParseResult {
        if (rawText.isEmpty()) {
            return SmartParseResult(
                rawText = rawText,
                detectedDelimiter = null,
                activeDelimiter = manualDelimiter,
                fields = emptyList(),
                isStructured = false,
                summaryLabel = "Data kosong",
            )
        }

        val detected = detectDelimiter(rawText)
        val effectiveDelimiter = when (manualDelimiter) {
            ParserDelimiter.AUTO -> detected
            ParserDelimiter.NONE -> null
            else -> manualDelimiter
        }

        if (effectiveDelimiter == null || effectiveDelimiter.symbol == null) {
            return SmartParseResult(
                rawText = rawText,
                detectedDelimiter = detected,
                activeDelimiter = if (manualDelimiter == ParserDelimiter.NONE) {
                    ParserDelimiter.NONE
                } else {
                    ParserDelimiter.AUTO
                },
                fields = emptyList(),
                isStructured = false,
                summaryLabel = "Raw teks • Tanpa delimiter",
            )
        }

        val segments = splitRespectingQuotes(rawText, effectiveDelimiter.symbol)
        if (segments.size <= 1) {
            return SmartParseResult(
                rawText = rawText,
                detectedDelimiter = detected,
                activeDelimiter = effectiveDelimiter,
                fields = emptyList(),
                isStructured = false,
                summaryLabel = "Raw teks • Tanpa pemisahan",
            )
        }

        val fields = segments.mapIndexed { idx, segment ->
            val colonIdx = segment.indexOf(':')
            val isUrlLike = colonIdx > 0 && segment.substring(colonIdx).startsWith("://")
            if (colonIdx > 0 && !isUrlLike) {
                val label = segment.substring(0, colonIdx)
                val value = segment.substring(colonIdx + 1)
                ParsedField(
                    index = idx + 1,
                    label = label,
                    value = value,
                    hasPrefix = true,
                    rawSegment = segment,
                )
            } else {
                ParsedField(
                    index = idx + 1,
                    label = null,
                    value = segment,
                    hasPrefix = false,
                    rawSegment = segment,
                )
            }
        }

        return SmartParseResult(
            rawText = rawText,
            detectedDelimiter = detected,
            activeDelimiter = effectiveDelimiter,
            fields = fields,
            isStructured = true,
            summaryLabel = "${effectiveDelimiter.label} • ${fields.size} field",
        )
    }

    fun detectDelimiter(rawText: String): ParserDelimiter? {
        if (rawText.isEmpty()) return null
        val counts = candidateDelimiters.associateWith { candidate ->
            countDelimiterOutsideQuotes(rawText, candidate.symbol!!)
        }
        return candidateDelimiters
            .filter { (counts[it] ?: 0) > 0 }
            .maxByOrNull { counts[it] ?: 0 }
    }

    private fun countDelimiterOutsideQuotes(text: String, delimiter: Char): Int {
        var inQuotes = false
        var count = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                    i += 2
                    continue
                }
                inQuotes = !inQuotes
            } else if (!inQuotes && ch == delimiter) {
                count++
            }
            i++
        }
        return count
    }

    /**
     * Splits text on [delimiter] outside double quotes, preserving order, leading zeros,
     * and every original character (handles "" escaped quotes cleanly).
     */
    fun splitRespectingQuotes(text: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var hadOuterQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        current.append('"')
                        i += 2
                        continue
                    } else {
                        if (!inQuotes && current.isEmpty()) {
                            hadOuterQuotes = true
                        }
                        inQuotes = !inQuotes
                    }
                }
                !inQuotes && ch == delimiter -> {
                    val segment = current.toString()
                    result.add(
                        if (delimiter == '\n' && segment.endsWith('\r')) {
                            segment.dropLast(1)
                        } else {
                            segment
                        }
                    )
                    current.clear()
                    hadOuterQuotes = false
                }
                else -> {
                    current.append(ch)
                }
            }
            i++
        }

        val lastSegment = current.toString()
        val finalSegment = if (delimiter == '\n' && lastSegment.endsWith('\r')) {
            lastSegment.dropLast(1)
        } else {
            lastSegment
        }
        if (finalSegment.isNotEmpty() || !hadOuterQuotes || result.isNotEmpty()) {
            result.add(finalSegment)
        }
        return result
    }
}
