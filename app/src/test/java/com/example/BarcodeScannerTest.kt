package com.example

import com.example.model.DetectedBarcodeFormat
import com.example.service.scanner.BarcodeFormatMapper
import com.example.service.scanner.ImageBarcodeScanner
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BarcodeScannerTest {

    private val imageScanner = ImageBarcodeScanner()

    private fun renderZxingPixels(
        contents: String,
        format: BarcodeFormat,
        width: Int = 360,
        height: Int = 360,
    ): IntArray {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 4,
        )
        val matrix = MultiFormatWriter().encode(contents, format, width, height, hints)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] = if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        return pixels
    }

    @Test
    fun `decode standard QR code preserves exact text`() {
        val payload = "https://felscan.app/scan"
        val pixels = renderZxingPixels(payload, BarcodeFormat.QR_CODE, 360, 360)
        val decoded = imageScanner.decodeRgbPixelsWithZxing(pixels, 360, 360)
        assertNotNull(decoded)
        assertEquals(payload, decoded!!.first)
        assertEquals(DetectedBarcodeFormat.QR_CODE, decoded.second)
    }

    @Test
    fun `decode long QR with delimiters preserves intact raw string without splitting`() {
        val payload = "FELSCAN|00042|INV-2026/0099;NAME=Demo Item;NOTE=Line1\nLine2&Status=OK"
        val pixels = renderZxingPixels(payload, BarcodeFormat.QR_CODE, 420, 420)
        val decoded = imageScanner.decodeRgbPixelsWithZxing(pixels, 420, 420)
        assertNotNull(decoded)
        assertEquals(payload, decoded!!.first)
        assertEquals(DetectedBarcodeFormat.QR_CODE, decoded.second)
    }

    @Test
    fun `decode QR and barcodes with leading zeros preserves leading zeros`() {
        val cases = listOf(
            Triple("0000123456789", BarcodeFormat.QR_CODE, DetectedBarcodeFormat.QR_CODE),
            Triple("8992761123451", BarcodeFormat.EAN_13, DetectedBarcodeFormat.EAN_13),
            Triple("01234565", BarcodeFormat.EAN_8, DetectedBarcodeFormat.EAN_8),
            Triple("012345678905", BarcodeFormat.UPC_A, DetectedBarcodeFormat.UPC_A),
            Triple("0099123-FEL", BarcodeFormat.CODE_128, DetectedBarcodeFormat.CODE_128),
            Triple("007-ABC", BarcodeFormat.CODE_39, DetectedBarcodeFormat.CODE_39),
            Triple("0012345678", BarcodeFormat.ITF, DetectedBarcodeFormat.ITF),
        )

        cases.forEach { (payload, zxingFormat, expectedFormat) ->
            val w = if (zxingFormat == BarcodeFormat.QR_CODE) 360 else 480
            val h = if (zxingFormat == BarcodeFormat.QR_CODE) 360 else 180
            val pixels = renderZxingPixels(payload, zxingFormat, w, h)
            val decoded = imageScanner.decodeRgbPixelsWithZxing(pixels, w, h)
            assertNotNull("Expected decode success for $expectedFormat", decoded)
            assertEquals("Leading zeros/raw value must match for $expectedFormat", payload, decoded!!.first)
            assertEquals(expectedFormat, decoded.second)
        }
    }

    @Test
    fun `format mapper covers all 13 supported ML Kit formats`() {
        val mappings = mapOf(
            Barcode.FORMAT_QR_CODE to DetectedBarcodeFormat.QR_CODE,
            Barcode.FORMAT_EAN_13 to DetectedBarcodeFormat.EAN_13,
            Barcode.FORMAT_EAN_8 to DetectedBarcodeFormat.EAN_8,
            Barcode.FORMAT_UPC_A to DetectedBarcodeFormat.UPC_A,
            Barcode.FORMAT_UPC_E to DetectedBarcodeFormat.UPC_E,
            Barcode.FORMAT_CODE_128 to DetectedBarcodeFormat.CODE_128,
            Barcode.FORMAT_CODE_39 to DetectedBarcodeFormat.CODE_39,
            Barcode.FORMAT_CODE_93 to DetectedBarcodeFormat.CODE_93,
            Barcode.FORMAT_ITF to DetectedBarcodeFormat.ITF,
            Barcode.FORMAT_CODABAR to DetectedBarcodeFormat.CODABAR,
            Barcode.FORMAT_PDF417 to DetectedBarcodeFormat.PDF417,
            Barcode.FORMAT_DATA_MATRIX to DetectedBarcodeFormat.DATA_MATRIX,
            Barcode.FORMAT_AZTEC to DetectedBarcodeFormat.AZTEC,
        )

        assertEquals(13, mappings.size)
        mappings.forEach { (mlKitConst, expected) ->
            assertEquals(expected, BarcodeFormatMapper.fromMlKitFormat(mlKitConst))
        }
    }
}
