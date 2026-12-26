package ru.alexeyrulev.bonuscards.core

/** Код, распознанный сканером, и формат карты, который нужно выбрать в форме. */
data class ScannedCode(
    val value: String,
    val format: String,
    val warning: String? = null,
)

/**
 * Приводит результат сканера к форматам приложения.
 * [rawFormat] — имя формата ZXing (EAN_13, QR_CODE, …) или BarcodeDetector (ean_13, qr_code, …).
 * Дублирует mapScannedCode в app.js: таблицы и тексты должны совпадать.
 */
fun mapScannedCode(rawFormat: String?, rawValue: String?): ScannedCode {
    val value = cleanScannedCode(rawValue)
    val token = (rawFormat ?: "").lowercase().filter { it.isLetterOrDigit() }
    fun result(format: String, warning: String? = null, normalized: String = value) =
        ScannedCode(normalized, format, warning)

    return when (token) {
        "qrcode", "qr" -> result("QR")
        "ean13" -> result("EAN13")
        "ean8" -> result("EAN8")
        "upca" -> result("UPC")
        "upce" -> when {
            value.length == 6 && value.all { it in '0'..'9' } -> result("UPC")
            // ZXing и BarcodeDetector отдают UPC-E как 0 + 6 цифр + контрольная.
            value.length == 8 && value.all { it in '0'..'9' } && value[0] == '0' ->
                result("UPC", normalized = value.substring(1, 7))
            value.length == 8 && value.all { it in '0'..'9' } && value[0] == '1' ->
                result("auto", "UPC-E с системой нумерации 1 не поддерживается — проверьте номер и формат")
            else -> result("UPC")
        }
        "code128" -> result("CODE128")
        "code39" -> result("CODE39")
        "itf", "itf14" -> if (value.length == 14 && value.all { it in '0'..'9' }) {
            result("ITF14")
        } else {
            result("auto", "штрихкод ITF не похож на ITF-14 — проверьте номер и формат")
        }
        "code93" -> result("auto", "формат Code 93 не поддерживается — выберите формат вручную")
        "codabar" -> result("auto", "формат Codabar не поддерживается — выберите формат вручную")
        "" -> result("auto")
        else -> result("auto", "формат $rawFormat не поддерживается — выберите формат вручную")
    }
}

/** Текст тоста после сканирования (как в веб-версии). */
fun scannedCodeToast(scanned: ScannedCode): String =
    if (scanned.warning != null) {
        "Код отсканирован, но ${scanned.warning}"
    } else {
        "Код отсканирован: ${scanned.value.take(40)}"
    }
