package com.example.service.scanner

import com.example.model.DetectedBarcodeFormat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.zxing.BarcodeFormat
import com.google.zxing.DecodeHintType

object BarcodeFormatMapper {

    val supportedZxingFormats: List<BarcodeFormat> = listOf(
        BarcodeFormat.QR_CODE,
        BarcodeFormat.EAN_13,
        BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E,
        BarcodeFormat.CODE_128,
        BarcodeFormat.CODE_39,
        BarcodeFormat.CODE_93,
        BarcodeFormat.ITF,
        BarcodeFormat.CODABAR,
        BarcodeFormat.PDF_417,
        BarcodeFormat.DATA_MATRIX,
        BarcodeFormat.AZTEC,
    )

    fun createMlKitOptions(): BarcodeScannerOptions =
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_CODABAR,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_AZTEC,
            )
            .build()

    fun createZxingHints(): Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to supportedZxingFormats,
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    fun fromMlKitFormat(format: Int): DetectedBarcodeFormat = when (format) {
        Barcode.FORMAT_QR_CODE -> DetectedBarcodeFormat.QR_CODE
        Barcode.FORMAT_EAN_13 -> DetectedBarcodeFormat.EAN_13
        Barcode.FORMAT_EAN_8 -> DetectedBarcodeFormat.EAN_8
        Barcode.FORMAT_UPC_A -> DetectedBarcodeFormat.UPC_A
        Barcode.FORMAT_UPC_E -> DetectedBarcodeFormat.UPC_E
        Barcode.FORMAT_CODE_128 -> DetectedBarcodeFormat.CODE_128
        Barcode.FORMAT_CODE_39 -> DetectedBarcodeFormat.CODE_39
        Barcode.FORMAT_CODE_93 -> DetectedBarcodeFormat.CODE_93
        Barcode.FORMAT_ITF -> DetectedBarcodeFormat.ITF
        Barcode.FORMAT_CODABAR -> DetectedBarcodeFormat.CODABAR
        Barcode.FORMAT_PDF417 -> DetectedBarcodeFormat.PDF417
        Barcode.FORMAT_DATA_MATRIX -> DetectedBarcodeFormat.DATA_MATRIX
        Barcode.FORMAT_AZTEC -> DetectedBarcodeFormat.AZTEC
        else -> DetectedBarcodeFormat.UNKNOWN
    }

    fun fromZxingFormat(format: BarcodeFormat): DetectedBarcodeFormat = when (format) {
        BarcodeFormat.QR_CODE -> DetectedBarcodeFormat.QR_CODE
        BarcodeFormat.EAN_13 -> DetectedBarcodeFormat.EAN_13
        BarcodeFormat.EAN_8 -> DetectedBarcodeFormat.EAN_8
        BarcodeFormat.UPC_A -> DetectedBarcodeFormat.UPC_A
        BarcodeFormat.UPC_E -> DetectedBarcodeFormat.UPC_E
        BarcodeFormat.CODE_128 -> DetectedBarcodeFormat.CODE_128
        BarcodeFormat.CODE_39 -> DetectedBarcodeFormat.CODE_39
        BarcodeFormat.CODE_93 -> DetectedBarcodeFormat.CODE_93
        BarcodeFormat.ITF -> DetectedBarcodeFormat.ITF
        BarcodeFormat.CODABAR -> DetectedBarcodeFormat.CODABAR
        BarcodeFormat.PDF_417 -> DetectedBarcodeFormat.PDF417
        BarcodeFormat.DATA_MATRIX -> DetectedBarcodeFormat.DATA_MATRIX
        BarcodeFormat.AZTEC -> DetectedBarcodeFormat.AZTEC
        else -> DetectedBarcodeFormat.UNKNOWN
    }

    /**
     * Preserves exact raw string characters, delimiters, and leading zeros.
     * Never converts numeric payloads into integers.
     */
    fun extractRawString(rawValue: String?, rawBytes: ByteArray?): String? {
        if (!rawValue.isNullOrEmpty()) return rawValue
        if (rawBytes != null && rawBytes.isNotEmpty()) {
            return String(rawBytes, Charsets.UTF_8)
        }
        return null
    }
}
