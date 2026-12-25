package ru.alexeyrulev.bonuscards.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeEncoderTest {
    private fun decode(encoded: EncodedBarcode): Pair<String, String> {
        val matrix = encoded.matrix
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val source = RGBLuminanceSource(w, h, pixels)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val reader = MultiFormatReader()
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(
                BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E,
                BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.ITF, BarcodeFormat.QR_CODE,
            ),
        )
        val result = reader.decode(bitmap, hints)
        return result.barcodeFormat.name to result.text
    }

    private fun encodeOk(raw: String, format: String): EncodedBarcode {
        val resolved = BarcodeResolver.resolve(raw, format)
        assertTrue(resolved is ResolveResult.Ok)
        val encoded = BarcodeEncoder.encode(resolved, 1000, 320)
        assertTrue("Не удалось закодировать '$raw' / $format: $encoded", encoded is EncodeResult.Ok)
        return (encoded as EncodeResult.Ok).barcode
    }

    @Test fun ean13RoundTrip() {
        val barcode = encodeOk("4600000000008", "EAN13")
        assertEquals("EAN13", barcode.shownFormat)
        val (format, text) = decode(barcode)
        assertEquals("EAN_13", format)
        assertEquals("4600000000008", text)
    }

    @Test fun ean13WithComputedCheckRoundTrip() {
        // В авторежиме 12 цифр распознаются как UPC (если сходится контрольная), иначе Code 128,
        // поэтому EAN-13 в авторежиме проверяем на готовом 13-значном номере.
        val barcode = encodeOk("4600000000008", "auto")
        assertEquals("EAN13", barcode.shownFormat)
        assertEquals("4600000000008", decode(barcode).second)

        // А в явном формате EAN-13 контрольная цифра добавляется к 12 цифрам
        val explicit = encodeOk("460000000000", "EAN13")
        assertEquals("EAN13", explicit.shownFormat)
        assertEquals("4600000000008", decode(explicit).second)
    }

    @Test fun ean8RoundTrip() {
        val (format, text) = decode(encodeOk("96385074", "EAN8"))
        assertEquals("EAN_8", format)
        assertEquals("96385074", text)
    }

    @Test fun upcARoundTrip() {
        val barcode = encodeOk("036000291452", "auto")
        assertEquals("UPC", barcode.shownFormat)
        val (format, text) = decode(barcode)
        assertEquals("UPC_A", format)
        assertEquals("036000291452", text)
    }

    @Test fun upcERoundTrip() {
        val barcode = encodeOk("123456", "UPC")
        assertEquals("UPC-E", barcode.shownFormat)
        val (format, text) = decode(barcode)
        assertEquals("UPC_E", format)
        assertTrue("UPC-E должен начинаться с 0 + 6 цифр: $text", text.startsWith("0123456"))
        assertEquals(8, text.length)
    }

    @Test fun code128RoundTrip() {
        val barcode = encodeOk("AB-123456", "CODE128")
        assertEquals("CODE128", barcode.shownFormat)
        val (format, text) = decode(barcode)
        assertEquals("CODE_128", format)
        assertEquals("AB-123456", text)
    }

    @Test fun code128LongNumberRoundTrip() {
        val value = "1234567890".repeat(4) // 40 цифр — больше 32, но Code 128 выбран явно
        val (format, text) = decode(encodeOk(value, "CODE128"))
        assertEquals("CODE_128", format)
        assertEquals(value, text)
    }

    @Test fun code39RoundTrip() {
        val (format, text) = decode(encodeOk("abc-123", "CODE39"))
        assertEquals("CODE_39", format)
        assertEquals("ABC-123", text)
    }

    @Test fun itf14RoundTrip() {
        val resolved = BarcodeResolver.resolve("1234567890123", "ITF14") as ResolveResult.Ok
        val (format, text) = decode(encodeOk("1234567890123", "ITF14"))
        assertEquals("ITF", format)
        assertEquals(resolved.value, text)
        assertEquals(14, text.length)
    }

    @Test fun qrRoundTrip() {
        val value = "https://example.com/card/123"
        val resolved = BarcodeResolver.resolve(value, "auto") as ResolveResult.Ok
        val encoded = BarcodeEncoder.encode(resolved, 600, 320) as EncodeResult.Ok
        assertEquals("QR", encoded.barcode.shownFormat)
        // QR всегда квадратный, даже если передан неквадратный размер
        assertEquals(encoded.barcode.matrix.width, encoded.barcode.matrix.height)
        val (format, text) = decode(encoded.barcode)
        assertEquals("QR_CODE", format)
        assertEquals(value, text)
    }

    @Test fun errorPassesThrough() {
        val encoded = BarcodeEncoder.encode(ResolveResult.Error("Введите номер карты"), 600, 200)
        assertEquals(EncodeResult.Error("Введите номер карты"), encoded)
    }
}
