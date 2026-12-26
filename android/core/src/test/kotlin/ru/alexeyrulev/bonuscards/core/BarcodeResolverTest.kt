package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeResolverTest {
    private fun ok(raw: String, format: String = "auto"): ResolveResult.Ok {
        val result = BarcodeResolver.resolve(raw, format)
        assertTrue("Ожидался успех для '$raw' / $format, получено $result", result is ResolveResult.Ok)
        return result as ResolveResult.Ok
    }

    private fun err(raw: String, format: String): ResolveResult.Error {
        val result = BarcodeResolver.resolve(raw, format)
        assertTrue("Ожидалась ошибка для '$raw' / $format, получено $result", result is ResolveResult.Error)
        return result as ResolveResult.Error
    }

    @Test fun ean13Checksum() {
        assertEquals(8, BarcodeResolver.eanCheck("460000000000"))
        assertTrue(BarcodeResolver.eanValid("4600000000008"))
        assertEquals(4, BarcodeResolver.eanCheck("9638507"))
        assertTrue(BarcodeResolver.eanValid("96385074"))
        assertEquals(2, BarcodeResolver.eanCheck("03600029145"))
        assertTrue(BarcodeResolver.eanValid("036000291452"))
    }

    @Test fun autoRecognisesFormats() {
        assertEquals("EAN13", ok("4600000000008").format)
        assertEquals("UPC", ok("036000291452").format)
        assertEquals("EAN8", ok("96385074").format)
        val itf = ok("1234567890123", "ITF14")
        assertEquals("ITF14", itf.format)
        assertEquals(14, itf.value.length)
        assertTrue(itf.warning != null)
        assertEquals("ITF14", ok(itf.value, "auto").format)
    }

    @Test fun selectedFormatsAddCheckDigit() {
        val ean13 = ok("460000000000", "EAN13")
        assertEquals("EAN13", ean13.format)
        assertEquals("4600000000008", ean13.value)
        assertEquals("Контрольная цифра добавлена автоматически", ean13.warning)

        val ean8 = ok("9638507", "EAN8")
        assertEquals("96385074", ean8.value)
        assertTrue(ean8.warning != null)

        val upc = ok("03600029145", "UPC")
        assertEquals("036000291452", upc.value)
        assertTrue(upc.warning != null)

        val upcE = ok("123456", "UPC")
        assertEquals("UPC", upcE.format)
        assertEquals("123456", upcE.value)
        assertEquals(null, upcE.warning)
        assertEquals("UPC-E", formatDisplayName("UPC", upcE.value))
        assertEquals("UPC-A", formatDisplayName("UPC", "036000291452"))
        assertEquals("UPC-E", formatDisplayName("UPC", "012345"))
    }

    @Test fun sixDigitUpcEIsEncodedAsUpceNotUpcA() {
        // 6 цифр в формате UPC — это UPC-E; в JsBarcode/ZXing для них формат UPCE/UPC_E
        val resolved = ok("123456", "UPC")
        assertEquals("UPC", resolved.format)
        assertEquals("123456", resolved.value)
        val encoded = BarcodeEncoder.encode(resolved, 800, 200) as EncodeResult.Ok
        assertEquals("UPC-E", encoded.barcode.shownFormat)
    }

    @Test fun autoFallsBackToCode128() {
        val bad13 = ok("4600000000000")
        assertEquals("CODE128", bad13.format)
        assertTrue(bad13.warning!!.contains("EAN-13"))

        assertEquals("CODE128", ok("123456").format)
        assertEquals("CODE128", ok("AB-123").format)

        val long = ok("1".repeat(33))
        assertEquals("CODE128", long.format)
        assertTrue(long.warning!!.contains("QR"))
    }

    @Test fun urlAndCyrillicBecomeQr() {
        assertEquals("QR", ok("https://example.com/card/123").format)
        assertEquals("QR", BarcodeResolver.resolve("карта магазина", "auto").let { (it as ResolveResult.Ok).format })
        val qr = ok("карта магазина", "QR")
        assertEquals("QR", qr.format)
        assertEquals("карта магазина", qr.value)
    }

    @Test fun code39AndCode128Validation() {
        val code39 = ok("abc-123", "CODE39")
        assertEquals("CODE39", code39.format)
        assertEquals("ABC-123", code39.value)
        assertEquals("ABC", ok("abc", "CODE39").value)
        err("Привет", "CODE39")
        err("   ", "CODE39")

        assertEquals("CODE128", ok("Hello-123", "CODE128").format)
        err("Привет", "CODE128")
        err("", "auto")
    }

    @Test fun invalidNumbersForSelectedFormats() {
        err("123", "EAN13")
        err("4600000000000", "EAN13")
        err("123456", "EAN8")
        err("123456789", "EAN8")
        err("12345", "UPC")
        err("12345678901234", "ITF14") // неверная контрольная
        err("", "QR")
    }

    @Test fun cleanNumberRemovesInvisibleCharacters() {
        assertEquals("4600 0000 0008", cleanNumber("\u200B4600\u00A00000\u2060  0008\uFEFF"))
        assertEquals("4600000000008", ok("4600 0000 0000 8").value)
    }
}
