package ru.alexeyrulev.bonuscards.core

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

sealed interface TransferScanResult {
    /** Отсканирован не QR переноса (обычный штрихкод) — сканирование можно продолжать. */
    data object NotTransfer : TransferScanResult

    /** Принят очередной фрагмент переноса. */
    data class Progress(val received: Int, val total: Int) : TransferScanResult

    /** Все фрагменты собраны; [json] — резервная копия для CardCodec.parseImport. */
    data class Complete(val json: String) : TransferScanResult

    /** Кадр переноса повреждён или не расшифровался. */
    data class Invalid(val message: String) : TransferScanResult
}

/**
 * Перенос всех карт на другой телефон через QR-код — полностью офлайн, без интернета и серверов.
 *
 * Как устроено:
 * 1. Резервная копия карт (тот же JSON, что при экспорте) сжимается deflate и кодируется Base45 —
 *    только заглавные латинские буквы и цифры, поэтому QR-код использует компактный алфавитный режим.
 * 2. Строка режется на фрагменты (по умолчанию [DEFAULT_CHUNK_SIZE] символов), чтобы QR-код
 *    оставался не слишком плотным и надёжно считывался камерой другого телефона.
 * 3. Кадр выглядит так: `BCQ1:<номер>:<всего>:<CRC32>:<фрагмент>`.
 *    Если хватает одного кадра — QR-код статичный; если нет — экран сам чередует кадры,
 *    а приёмник собирает их в любом порядке (повторы не страшны).
 */
object QrTransfer {
    const val PREFIX = "BCQ1"
    const val DEFAULT_CHUNK_SIZE = 600
    const val MAX_JSON_BYTES = 1024 * 1024

    private val CRC_PATTERN = Regex("^[0-9A-F]{8}$")

    data class Frame(val index: Int, val total: Int, val crc: String, val chunk: String)

    /**
     * Готовит кадры для показа на экране-отправителе.
     * Пустой список карт — пустой список кадров.
     */
    fun encodeFrames(
        cards: List<Card>,
        exportedAt: String = Instant.now().toString(),
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
    ): List<String> {
        if (cards.isEmpty()) return emptyList()
        val json = CardCodec.encodeBackupCompact(cards, exportedAt)
        val payload = Base45.encode(deflate(json.toByteArray(Charsets.UTF_8)))
        val crc = crcHex(payload)
        val size = chunkSize.coerceAtLeast(64)
        val chunks = payload.chunked(size)
        val total = chunks.size
        return chunks.mapIndexed { index, chunk ->
            "$PREFIX:$index:$total:$crc:$chunk"
        }
    }

    internal fun parseFrame(raw: String): Frame? {
        val parts = raw.trim().split(':', limit = 5)
        if (parts.size != 5 || parts[0] != PREFIX) return null
        val index = parts[1].toIntOrNull() ?: return null
        val total = parts[2].toIntOrNull() ?: return null
        if (total !in 1..999 || index !in 0 until total) return null
        val crc = parts[3]
        if (!CRC_PATTERN.matches(crc)) return null
        val chunk = parts[4]
        if (chunk.isEmpty()) return null
        return Frame(index, total, crc, chunk)
    }

    internal fun crcHex(text: String): String {
        val crc = CRC32()
        crc.update(text.toByteArray(Charsets.UTF_8))
        return crc.value.toString(16).uppercase(Locale.ROOT).padStart(8, '0')
    }

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        return try {
            deflater.setInput(data)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!deflater.finished()) {
                val written = deflater.deflate(buffer)
                if (written > 0) out.write(buffer, 0, written)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    internal fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater(true)
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!inflater.finished()) {
                val written = inflater.inflate(buffer)
                if (written == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        throw IllegalArgumentException("Incomplete data")
                    }
                    if (!inflater.finished()) throw IllegalArgumentException("Inflate stalled")
                } else {
                    out.write(buffer, 0, written)
                    if (out.size() > MAX_JSON_BYTES) throw IllegalArgumentException("Too large")
                }
            }
            out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    /** Base45 (RFC 9285): компактнее Base64 и остаётся в алфавитном наборе QR-кода. */
    internal object Base45 {
        private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ \$%*+-./:"
        private val DECODE = IntArray(128) { -1 }.also { table ->
            ALPHABET.forEachIndexed { index, char -> table[char.code] = index }
        }

        fun encode(bytes: ByteArray): String {
            val out = StringBuilder(bytes.size / 2 * 3 + 2)
            var i = 0
            while (i + 1 < bytes.size) {
                val value = ((bytes[i].toInt() and 0xFF) shl 8) or (bytes[i + 1].toInt() and 0xFF)
                out.append(ALPHABET[value % 45])
                out.append(ALPHABET[(value / 45) % 45])
                out.append(ALPHABET[value / 2025])
                i += 2
            }
            if (i < bytes.size) {
                val value = bytes[i].toInt() and 0xFF
                out.append(ALPHABET[value % 45])
                out.append(ALPHABET[value / 45])
            }
            return out.toString()
        }

        fun decode(text: String): ByteArray {
            require(text.length % 3 != 1) { "Bad Base45 length" }
            val out = ByteArrayOutputStream(text.length * 2 / 3 + 1)
            var i = 0
            while (i < text.length) {
                if (text.length - i >= 3) {
                    val value = decodeChar(text[i]) +
                        decodeChar(text[i + 1]) * 45 +
                        decodeChar(text[i + 2]) * 2025
                    require(value <= 0xFFFF) { "Bad Base45 value" }
                    out.write((value shr 8) and 0xFF)
                    out.write(value and 0xFF)
                    i += 3
                } else {
                    val value = decodeChar(text[i]) + decodeChar(text[i + 1]) * 45
                    require(value <= 0xFF) { "Bad Base45 value" }
                    out.write(value)
                    i += 2
                }
            }
            return out.toByteArray()
        }

        private fun decodeChar(char: Char): Int {
            require(char.code in DECODE.indices) { "Bad Base45 char" }
            val value = DECODE[char.code]
            require(value >= 0) { "Bad Base45 char" }
            return value
        }
    }
}

/**
 * Приёмник кадров переноса: сканирует QR-коды в любом порядке, повторные кадры игнорирует.
 * При завершении возвращает JSON резервной копии — его скармливают существующему импорту
 * (слияние без дублей по названию и номеру).
 */
class QrTransferCollector {
    private var total = 0
    private var crc = ""
    private val chunks = mutableMapOf<Int, String>()

    /** Сколько уникальных фрагментов уже получено. */
    val receivedCount: Int get() = chunks.size

    /** Сколько всего фрагментов в текущем переносе (0 — ещё не начинали). */
    val totalCount: Int get() = total

    fun reset() {
        total = 0
        crc = ""
        chunks.clear()
    }

    fun accept(raw: String): TransferScanResult {
        val text = raw.trim()
        if (!text.startsWith("${QrTransfer.PREFIX}:")) return TransferScanResult.NotTransfer
        val frame = QrTransfer.parseFrame(text)
            ?: return TransferScanResult.Invalid("Кадр переноса повреждён — попробуйте ещё раз")
        if (chunks.isNotEmpty() && (frame.total != total || frame.crc != crc)) {
            // Начался другой перенос (например, перезапустили экран на старом телефоне) — начинаем заново.
            chunks.clear()
        }
        total = frame.total
        crc = frame.crc
        chunks[frame.index] = frame.chunk
        if (chunks.size < total) {
            return TransferScanResult.Progress(chunks.size, total)
        }
        val payload = buildString {
            for (index in 0 until total) {
                val part = chunks[index] ?: return TransferScanResult.Progress(chunks.size, total)
                append(part)
            }
        }
        val expectedCrc = crc
        chunks.clear()
        total = 0
        crc = ""
        return try {
            if (QrTransfer.crcHex(payload) != expectedCrc) {
                return TransferScanResult.Invalid("QR-код повреждён — попробуйте ещё раз")
            }
            val compressed = QrTransfer.Base45.decode(payload)
            val json = String(QrTransfer.inflate(compressed), Charsets.UTF_8)
            TransferScanResult.Complete(json)
        } catch (_: Exception) {
            TransferScanResult.Invalid("QR-код повреждён — попробуйте ещё раз")
        }
    }
}
