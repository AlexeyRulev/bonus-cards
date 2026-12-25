package ru.alexeyrulev.bonuscards.core

import java.util.Locale

sealed interface ResolveResult {
    data class Ok(val format: String, val value: String, val warning: String? = null) : ResolveResult
    data class Error(val message: String) : ResolveResult
}

/** Определение формата и подготовка значения штрихкода. Порт resolveCode из app.js. */
object BarcodeResolver {
    private val CODE39_ALLOWED = Regex("""^[0-9A-Z\-.\s$/\+%]+$""")
    private val URL_ONLY = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)

    private fun isAsciiDigits(s: String): Boolean = s.isNotEmpty() && s.all { it in '0'..'9' }

    private fun isPrintableAscii(s: String): Boolean = s.isNotEmpty() && s.all { it.code in 0x20..0x7E }

    /** Контрольная цифра EAN/UPC для последовательности без последней цифры. */
    fun eanCheck(digits: String): Int {
        var sum = 0
        for (i in digits.indices) {
            val d = digits[i] - '0'
            // справа налево веса 3,1,3,1…; для чётной длины (12 у EAN-13/UPC) вес 3 у нечётных индексов
            val weight3 = if (digits.length % 2 == 0) (i % 2 == 1) else (i % 2 == 0)
            sum += d * (if (weight3) 3 else 1)
        }
        return (10 - (sum % 10)) % 10
    }

    fun eanValid(code: String): Boolean =
        isAsciiDigits(code) && (code.last() - '0') == eanCheck(code.dropLast(1))

    fun itf14Check(digits: String): Int {
        var sum = 0
        for (i in 0 until 13) {
            val d = (digits.getOrNull(i) ?: '0') - '0'
            sum += d * (if (i % 2 == 1) 1 else 3)
        }
        return (10 - (sum % 10)) % 10
    }

    fun resolve(raw: String?, selected: String): ResolveResult {
        val number = cleanNumber(raw)
        if (number.isEmpty()) return ResolveResult.Error("Введите номер карты")
        if (selected == "QR") return ResolveResult.Ok("QR", number)

        val digits = number.replace(Regex("""\s+"""), "")
        val isDigits = isAsciiDigits(digits)
        val enc = if (isDigits) digits else number
        val len = enc.length

        when (selected) {
            "CODE39" -> {
                val up = enc.uppercase(Locale.ROOT)
                return if (CODE39_ALLOWED.matches(up) && up.any { !it.isWhitespace() }) {
                    ResolveResult.Ok("CODE39", up)
                } else {
                    ResolveResult.Error("Для Code 39 подходят цифры, заглавные латинские буквы и знаки - . $ / + %")
                }
            }
            "CODE128" -> {
                return if (isPrintableAscii(enc)) {
                    ResolveResult.Ok("CODE128", enc)
                } else {
                    ResolveResult.Error("Для Code 128 подходят цифры, латинские буквы и обычные знаки")
                }
            }
            "EAN13" -> {
                if (isDigits && len == 12) {
                    return ResolveResult.Ok("EAN13", enc + eanCheck(enc), "Контрольная цифра добавлена автоматически")
                }
                if (len == 13 && eanValid(enc)) return ResolveResult.Ok("EAN13", enc)
                return ResolveResult.Error("Номер не подходит для EAN-13: нужно 13 цифр (12 + контрольная) или ровно 12")
            }
            "EAN8" -> {
                if (isDigits && len == 7) {
                    return ResolveResult.Ok("EAN8", enc + eanCheck(enc), "Контрольная цифра добавлена автоматически")
                }
                if (len == 8 && eanValid(enc)) return ResolveResult.Ok("EAN8", enc)
                return ResolveResult.Error("Номер не подходит для EAN-8: нужно 8 цифр (7 + контрольная) или ровно 7")
            }
            "UPC" -> {
                if (isDigits && len == 11) {
                    return ResolveResult.Ok("UPC", enc + eanCheck(enc), "Контрольная цифра добавлена автоматически")
                }
                if (len == 12 && eanValid(enc)) return ResolveResult.Ok("UPC", enc)
                if (isDigits && len == 6) return ResolveResult.Ok("UPC", enc) // сокращённый UPC-E
                return ResolveResult.Error("Номер не подходит для UPC-A: нужно 12 цифр (11 + контрольная), ровно 11 или 6 для UPC-E")
            }
            "ITF14" -> {
                if (isDigits && len == 13) {
                    return ResolveResult.Ok("ITF14", enc + itf14Check(enc), "Контрольная цифра добавлена автоматически")
                }
                if (isDigits && len == 14 && (enc[13] - '0') == itf14Check(enc.substring(0, 13))) {
                    return ResolveResult.Ok("ITF14", enc)
                }
                return ResolveResult.Error("Номер не подходит для ITF-14: нужно 14 цифр (13 + контрольная) или ровно 13")
            }
        }

        // ---------- Авто ----------
        if (isDigits) {
            if (len == 13 && eanValid(enc)) return ResolveResult.Ok("EAN13", enc)
            if (len == 13) {
                return ResolveResult.Ok(
                    "CODE128", enc,
                    "Контрольная цифра EAN-13 не сходится — использован универсальный Code 128",
                )
            }
            if (len == 12 && eanValid(enc)) return ResolveResult.Ok("UPC", enc)
            if (len == 8 && eanValid(enc)) return ResolveResult.Ok("EAN8", enc)
            if (len == 14 && (enc[13] - '0') == itf14Check(enc.substring(0, 13))) return ResolveResult.Ok("ITF14", enc)
            if (len <= 32) return ResolveResult.Ok("CODE128", enc)
            return ResolveResult.Ok(
                "CODE128", enc,
                "Длинный номер будет мелким на экране — выберите формат QR-код",
            )
        }
        if (URL_ONLY.matches(number) || number.length > 32) return ResolveResult.Ok("QR", number)
        if (isPrintableAscii(number)) return ResolveResult.Ok("CODE128", number)
        return ResolveResult.Ok("QR", number)
    }

    /**
     * Код для показа карты: если сохранённый формат не подходит (например, после импорта),
     * пробуем универсальный Code 128 для печатных ASCII-символов, как это делает сайт.
     */
    fun resolveForDisplay(card: Card): ResolveResult {
        val primary = resolve(card.number, card.format)
        if (primary is ResolveResult.Ok) return primary
        val number = cleanNumber(card.number)
        return if (isPrintableAscii(number)) ResolveResult.Ok("CODE128", number) else primary
    }
}
