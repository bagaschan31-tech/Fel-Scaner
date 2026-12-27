package com.example.service.generator

import android.graphics.Bitmap
import com.example.model.DetectedBarcodeFormat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream

enum class QrErrorCorrection(
    val label: String,
    val zxingLevel: ErrorCorrectionLevel,
) {
    L("L (7%)", ErrorCorrectionLevel.L),
    M("M (15%)", ErrorCorrectionLevel.M),
    Q("Q (25%)", ErrorCorrectionLevel.Q),
    H("H (30%)", ErrorCorrectionLevel.H),
}

data class GeneratorConfig(
    val format: DetectedBarcodeFormat = DetectedBarcodeFormat.QR_CODE,
    val resolutionPx: Int = 1024,
    val codeColorArgb: Int = 0xFF0F172A.toInt(),
    val backgroundColorArgb: Int = 0xFFFFFFFF.toInt(),
    val marginModules: Int = 4,
    val qrErrorCorrection: QrErrorCorrection = QrErrorCorrection.M,
)

sealed interface BarcodeValidationResult {
    data object Valid : BarcodeValidationResult
    data class Invalid(val reason: String) : BarcodeValidationResult
}

sealed interface BarcodeGenerationResult {
    data class Success(
        val bitmap: Bitmap,
        val payload: String,
        val format: DetectedBarcodeFormat,
    ) : BarcodeGenerationResult

    data class Failure(val reason: String) : BarcodeGenerationResult
}

object BarcodeGeneratorService {

    val generatableFormats: List<DetectedBarcodeFormat> =
        DetectedBarcodeFormat.entries.filter { it.isSupported }

    val resolutionOptions: List<Int> = listOf(512, 1024, 1536, 2048)

    val marginOptions: List<Int> = listOf(2, 4, 6, 8)

    val codeColorPresets: List<Pair<String, Int>> = listOf(
        "Hitam" to 0xFF0F172A.toInt(),
        "Biru Tua" to 0xFF1E3A8A.toInt(),
        "Biru" to 0xFF2563EB.toInt(),
        "Indigo" to 0xFF4338CA.toInt(),
        "Zamrud" to 0xFF065F46.toInt(),
    )

    val backgroundColorPresets: List<Pair<String, Int>> = listOf(
        "Putih" to 0xFFFFFFFF.toInt(),
        "Abu Es" to 0xFFF1F5F9.toInt(),
        "Biru Muda" to 0xFFEFF6FF.toInt(),
        "Krem" to 0xFFFFFBEB.toInt(),
    )

    fun toZxingFormat(format: DetectedBarcodeFormat): BarcodeFormat? = when (format) {
        DetectedBarcodeFormat.QR_CODE -> BarcodeFormat.QR_CODE
        DetectedBarcodeFormat.EAN_13 -> BarcodeFormat.EAN_13
        DetectedBarcodeFormat.EAN_8 -> BarcodeFormat.EAN_8
        DetectedBarcodeFormat.UPC_A -> BarcodeFormat.UPC_A
        DetectedBarcodeFormat.UPC_E -> BarcodeFormat.UPC_E
        DetectedBarcodeFormat.CODE_128 -> BarcodeFormat.CODE_128
        DetectedBarcodeFormat.CODE_39 -> BarcodeFormat.CODE_39
        DetectedBarcodeFormat.CODE_93 -> BarcodeFormat.CODE_93
        DetectedBarcodeFormat.ITF -> BarcodeFormat.ITF
        DetectedBarcodeFormat.CODABAR -> BarcodeFormat.CODABAR
        DetectedBarcodeFormat.PDF417 -> BarcodeFormat.PDF_417
        DetectedBarcodeFormat.DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
        DetectedBarcodeFormat.AZTEC -> BarcodeFormat.AZTEC
        DetectedBarcodeFormat.UNKNOWN -> null
    }

    fun validate(payload: String, format: DetectedBarcodeFormat): BarcodeValidationResult {
        if (payload.isEmpty()) {
            return BarcodeValidationResult.Invalid("Data tidak boleh kosong.")
        }

        val zxingFormat = toZxingFormat(format)
            ?: return BarcodeValidationResult.Invalid("Format kode tidak didukung.")

        when (format) {
            DetectedBarcodeFormat.EAN_13 -> {
                if (!payload.all { it.isDigit() }) {
                    return BarcodeValidationResult.Invalid("EAN-13 hanya boleh berisi angka 0–9.")
                }
                if (payload.length != 13) {
                    return BarcodeValidationResult.Invalid("EAN-13 harus terdiri dari tepat 13 digit.")
                }
                val expected = computeEan13CheckDigit(payload)
                val actual = payload.last().digitToInt()
                if (expected != actual) {
                    return BarcodeValidationResult.Invalid(
                        "Checksum EAN-13 tidak valid (digit terakhir seharusnya $expected)."
                    )
                }
            }

            DetectedBarcodeFormat.EAN_8 -> {
                if (!payload.all { it.isDigit() }) {
                    return BarcodeValidationResult.Invalid("EAN-8 hanya boleh berisi angka 0–9.")
                }
                if (payload.length != 8) {
                    return BarcodeValidationResult.Invalid("EAN-8 harus terdiri dari tepat 8 digit.")
                }
                val expected = computeUpcEan8CheckDigit(payload)
                val actual = payload.last().digitToInt()
                if (expected != actual) {
                    return BarcodeValidationResult.Invalid(
                        "Checksum EAN-8 tidak valid (digit terakhir seharusnya $expected)."
                    )
                }
            }

            DetectedBarcodeFormat.UPC_A -> {
                if (!payload.all { it.isDigit() }) {
                    return BarcodeValidationResult.Invalid("UPC-A hanya boleh berisi angka 0–9.")
                }
                if (payload.length != 12) {
                    return BarcodeValidationResult.Invalid("UPC-A harus terdiri dari tepat 12 digit.")
                }
                val expected = computeUpcEan8CheckDigit(payload)
                val actual = payload.last().digitToInt()
                if (expected != actual) {
                    return BarcodeValidationResult.Invalid(
                        "Checksum UPC-A tidak valid (digit terakhir seharusnya $expected)."
                    )
                }
            }

            DetectedBarcodeFormat.UPC_E -> {
                if (!payload.all { it.isDigit() }) {
                    return BarcodeValidationResult.Invalid("UPC-E hanya boleh berisi angka 0–9.")
                }
                if (payload.length != 8 || (payload.first() != '0' && payload.first() != '1')) {
                    return BarcodeValidationResult.Invalid(
                        "UPC-E harus 8 digit dan diawali angka 0 atau 1."
                    )
                }
            }

            DetectedBarcodeFormat.ITF -> {
                if (!payload.all { it.isDigit() }) {
                    return BarcodeValidationResult.Invalid("ITF hanya boleh berisi angka 0–9.")
                }
                if (payload.length % 2 != 0) {
                    return BarcodeValidationResult.Invalid("ITF harus memiliki jumlah digit genap.")
                }
            }

            DetectedBarcodeFormat.CODE_39 -> {
                val allowed = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. $/+%"
                if (payload.any { it !in allowed }) {
                    return BarcodeValidationResult.Invalid(
                        "Code 39 hanya mendukung huruf kapital A-Z, angka 0-9, spasi, dan -.$/+%"
                    )
                }
            }

            DetectedBarcodeFormat.CODE_128 -> {
                if (payload.any { it.code > 127 }) {
                    return BarcodeValidationResult.Invalid("Code 128 hanya mendukung karakter ASCII standar.")
                }
            }

            DetectedBarcodeFormat.CODABAR -> {
                val bodyAllowed = "0123456789-$:/.+ABCDabcd"
                if (payload.any { it !in bodyAllowed }) {
                    return BarcodeValidationResult.Invalid(
                        "Codabar hanya mendukung angka 0-9 dan simbol -$:/.+ serta huruf awal/akhir A-D."
                    )
                }
            }

            else -> Unit
        }

        // Verify actual ZXing encoding succeeds before returning Valid
        return try {
            MultiFormatWriter().encode(payload, zxingFormat, 120, 120, null)
            BarcodeValidationResult.Valid
        } catch (ex: Exception) {
            BarcodeValidationResult.Invalid(
                ex.message?.takeIf { it.isNotBlank() }
                    ?: "Data tidak memenuhi spesifikasi format ${format.displayName}."
            )
        }
    }

    fun generateBitmap(
        payload: String,
        config: GeneratorConfig,
    ): BarcodeGenerationResult {
        when (val validation = validate(payload, config.format)) {
            is BarcodeValidationResult.Invalid -> {
                return BarcodeGenerationResult.Failure(validation.reason)
            }
            BarcodeValidationResult.Valid -> Unit
        }

        val zxingFormat = toZxingFormat(config.format)
            ?: return BarcodeGenerationResult.Failure("Format tidak didukung.")

        val isSquare2D = config.format == DetectedBarcodeFormat.QR_CODE ||
            config.format == DetectedBarcodeFormat.DATA_MATRIX ||
            config.format == DetectedBarcodeFormat.AZTEC

        val targetWidth = config.resolutionPx.coerceIn(256, 2048)
        val targetHeight = if (isSquare2D) targetWidth else (targetWidth * 0.45f).toInt().coerceAtLeast(220)
        val safeMargin = config.marginModules.coerceAtLeast(2)

        val hints = buildMap<EncodeHintType, Any> {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
            put(EncodeHintType.MARGIN, safeMargin)
            if (config.format == DetectedBarcodeFormat.QR_CODE) {
                put(EncodeHintType.ERROR_CORRECTION, config.qrErrorCorrection.zxingLevel)
            }
        }

        return try {
            val bitMatrix = MultiFormatWriter().encode(
                payload,
                zxingFormat,
                targetWidth,
                targetHeight,
                hints,
            )
            val bitmap = bitMatrixToBitmap(
                matrix = bitMatrix,
                codeColor = config.codeColorArgb,
                bgColor = config.backgroundColorArgb,
            )
            BarcodeGenerationResult.Success(
                bitmap = bitmap,
                payload = payload,
                format = config.format,
            )
        } catch (ex: Exception) {
            BarcodeGenerationResult.Failure(
                "Gagal membuat ${config.format.displayName}: ${ex.message ?: "format tidak cocok"}"
            )
        }
    }

    fun encodePngBytes(
        payload: String,
        config: GeneratorConfig,
    ): Result<ByteArray> {
        return when (val result = generateBitmap(payload, config)) {
            is BarcodeGenerationResult.Success -> {
                val stream = ByteArrayOutputStream()
                result.bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                result.bitmap.recycle()
                Result.success(stream.toByteArray())
            }
            is BarcodeGenerationResult.Failure -> {
                Result.failure(IllegalArgumentException(result.reason))
            }
        }
    }

    private fun bitMatrixToBitmap(
        matrix: BitMatrix,
        codeColor: Int,
        bgColor: Int,
    ): Bitmap {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) codeColor else bgColor
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun computeEan13CheckDigit(digits13or12: String): Int {
        var sum = 0
        for (i in 0 until 12) {
            val d = digits13or12[i].digitToInt()
            sum += if (i % 2 == 0) d else d * 3
        }
        return (10 - (sum % 10)) % 10
    }

    fun computeUpcEan8CheckDigit(digits: String): Int {
        val len = digits.length - 1
        var sum = 0
        for (i in 0 until len) {
            val d = digits[i].digitToInt()
            sum += if (i % 2 == 0) d * 3 else d
        }
        return (10 - (sum % 10)) % 10
    }
}
