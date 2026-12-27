package com.example.service.scanner

import com.example.model.ScanResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Extension hook for Phase 3 Smart Parser.
 * In Phase 2, raw scan payloads are passed through intact without delimiter splitting.
 */
interface SmartParserHook {
    fun onRawScanCaptured(result: ScanResult)
}

class NoOpSmartParserHook : SmartParserHook {
    override fun onRawScanCaptured(result: ScanResult) {
        // Phase 3 Smart Parser will inspect and parse result.rawValue here.
    }
}

object ScanTimestampFormatter {
    fun format(epochMs: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
        return formatter.format(Date(epochMs))
    }

    fun newId(): String = UUID.randomUUID().toString()
}
