package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerFormatTest {
    @Test fun qrWithDigitsStaysQr() {
        val zxing = mapScannedCode("QR_CODE", "123456")
        assertEquals("QR", zxing.format)
        assertEquals("123456", zxing.value)
        assertNull(zxing.warning)

        val web = mapScannedCode("qr_code", "4600000000008")
        assertEquals("QR", web.format)
        assertEquals("4600000000008", web.value)
    }

    @Test fun linearFormatsAreMapped() {
        assertEquals("EAN13", mapScannedCode("EAN_13", "4600000000008").format)
        assertEquals("EAN13", mapScannedCode("ean_13", "4600000000008").format)
        assertEquals("EAN8", mapScannedCode("ean_8", "96385074").format)
        assertEquals("UPC", mapScannedCode("UPC_A", "036000291452").format)
        assertEquals("UPC", mapScannedCode("upc_a", "036000291452").format)
        assertEquals("CODE128", mapScannedCode("CODE_128", "AB-123456").format)
        assertEquals("CODE128", mapScannedCode("code_128", "AB-123456").format)
        assertEquals("CODE39", mapScannedCode("CODE_39", "ABC-123").format)
        assertEquals("CODE39", mapScannedCode("code_39", "abc-123").format)
    }

    @Test fun upcEIsNormalizedToSixDigits() {
        // ZXing отдаёт 8 цифр: система 0 + 6 цифр + контрольная
        val fromZxing = mapScannedCode("UPC_E", "01234565")
        assertEquals("UPC", fromZxing.format)
        assertEquals("123456", fromZxing.value)
        assertNull(fromZxing.warning)

        // BarcodeDetector может вернуть сразу 6 цифр
        val six = mapScannedCode("upc_e", "123456")
        assertEquals("UPC", six.format)
        assertEquals("123456", six.value)

        // Система нумерации 1 в приложении не кодируется — предупреждаем
        val ns1 = mapScannedCode("UPC_E", "11234565")
        assertEquals("auto", ns1.format)
        assertTrue(ns1.warning!!.contains("нумерации 1"))
    }

    @Test fun itfIsMappedOnlyWhenItLooksLikeItf14() {
        val itf14 = mapScannedCode("ITF", "12345678901234")
        assertEquals("ITF14", itf14.format)
        assertNull(itf14.warning)

        val other = mapScannedCode("itf", "123456789012")
        assertEquals("auto", other.format)
        assertTrue(other.warning!!.contains("ITF-14"))
    }

    @Test fun unsupportedFormatsWarnInsteadOfSilentSubstitution() {
        val code93 = mapScannedCode("CODE_93", "ABC123")
        assertEquals("auto", code93.format)
        assertEquals("ABC123", code93.value)
        assertTrue(code93.warning!!.contains("Code 93"))

        val codabar = mapScannedCode("codabar", "A12345B")
        assertEquals("auto", codabar.format)
        assertEquals("A12345B", codabar.value)
        assertTrue(codabar.warning!!.contains("Codabar"))

        // Формат не передан — остаётся авторежим без ложного предупреждения
        val unknown = mapScannedCode(null, "12345")
        assertEquals("auto", unknown.format)
        assertNull(unknown.warning)
    }

    @Test fun gs1PrefixIsStrippedAndToastExplainsWarning() {
        val mapped = mapScannedCode("code_128", "]C1AB-123")
        assertEquals("AB-123", mapped.value)
        assertEquals("CODE128", mapped.format)
        assertEquals("Код отсканирован: AB-123", scannedCodeToast(mapped))

        val warned = mapScannedCode("code_93", "XYZ")
        assertEquals("Код отсканирован, но формат Code 93 не поддерживается — выберите формат вручную", scannedCodeToast(warned))
    }
}
