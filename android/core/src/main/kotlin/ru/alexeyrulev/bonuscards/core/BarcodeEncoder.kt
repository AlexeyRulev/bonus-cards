package ru.alexeyrulev.bonuscards.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

data class EncodedBarcode(val matrix: BitMatrix, val shownFormat: String)

sealed interface EncodeResult {
    data class Ok(val barcode: EncodedBarcode) : EncodeResult
    data class Error(val message: String) : EncodeResult
}

/** Кодирование штрихкода через ZXing (локально, без интернета и сервисов Google). */
object BarcodeEncoder {
    fun encode(resolved: ResolveResult, width: Int, height: Int): EncodeResult {
        val ok = when (resolved) {
            is ResolveResult.Ok -> resolved
            is ResolveResult.Error -> return EncodeResult.Error(resolved.message)
        }
        return try {
            val hints = mutableMapOf<EncodeHintType, Any>()
            val zxFormat: BarcodeFormat
            var value = ok.value
            val shownFormat: String

            when (ok.format) {
                "EAN13" -> {
                    zxFormat = BarcodeFormat.EAN_13
                    shownFormat = "EAN13"
                }
                "EAN8" -> {
                    zxFormat = BarcodeFormat.EAN_8
                    shownFormat = "EAN8"
                }
                "UPC" -> {
                    if (ok.value.length == 6) {
                        // UPC-E: ZXing принимает 7 цифр (система счисления 0 + 6 цифр) и сам считает контрольную
                        zxFormat = BarcodeFormat.UPC_E
                        value = "0" + ok.value
                        shownFormat = "UPC-E"
                    } else {
                        zxFormat = BarcodeFormat.UPC_A
                        shownFormat = "UPC"
                    }
                }
                "CODE128" -> {
                    zxFormat = BarcodeFormat.CODE_128
                    shownFormat = "CODE128"
                }
                "CODE39" -> {
                    zxFormat = BarcodeFormat.CODE_39
                    shownFormat = "CODE39"
                }
                "ITF14" -> {
                    zxFormat = BarcodeFormat.ITF
                    shownFormat = "ITF14"
                }
                "QR" -> {
                    zxFormat = BarcodeFormat.QR_CODE
                    shownFormat = "QR"
                    hints[EncodeHintType.MARGIN] = 4
                    hints[EncodeHintType.ERROR_CORRECTION] = "M"
                    hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
                }
                else -> return EncodeResult.Error("Не удалось построить штрихкод")
            }

            val isQr = zxFormat == BarcodeFormat.QR_CODE
            if (!isQr) hints[EncodeHintType.MARGIN] = 12
            val w = if (isQr) minOf(width, height) else width
            val h = if (isQr) w else height

            val matrix = MultiFormatWriter().encode(value, zxFormat, w, h, hints)
            EncodeResult.Ok(EncodedBarcode(matrix, shownFormat))
        } catch (e: Exception) {
            EncodeResult.Error("Не удалось построить штрихкод")
        }
    }
}
