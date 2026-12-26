package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrTransferTest {
    private val small = listOf(
        Card(
            id = "c1", name = "Лента", number = "4600000000008", format = "auto", note = "семейная",
            color = "#1f56c9", fav = true, createdAt = 1000L, updatedAt = 2000L,
        ),
        Card(
            id = "c2", name = "Магнит", number = "7005 0019 8751 8899", format = "CODE128",
            note = "основная", color = "#e03a3a", fav = false, createdAt = 1500L, updatedAt = 1500L,
        ),
    )

    private fun bigCards(count: Int): List<Card> = (1..count).map { index ->
        Card(
            id = "c$index",
            name = "Магазин №$index",
            number = (7000000000000L + index * 137L).toString(),
            format = if (index % 2 == 0) "EAN13" else "CODE128",
            note = "моя карта, заметка $index",
            color = "#6d5efc",
            fav = index % 3 == 0,
            createdAt = 1000L + index,
            updatedAt = 2000L + index,
        )
    }

    @Test fun singleFrameRoundTrip() {
        val frames = QrTransfer.encodeFrames(small, exportedAt = "2026-12-26T10:00:00Z")
        assertEquals(1, frames.size)
        assertTrue(frames[0].startsWith("BCQ1:0:1:"))
        val collector = QrTransferCollector()
        val result = collector.accept(frames[0])
        assertTrue(result is TransferScanResult.Complete)
        val json = (result as TransferScanResult.Complete).json
        assertTrue(json.contains("\"name\":\"Лента\""))
        assertFalse(json.contains("\"id\""))
        val parsed = CardCodec.parseImport(json) as ImportParseResult.Ok
        assertEquals(2, parsed.candidates.size)
        assertEquals("Лента", parsed.candidates[0].name)
        assertEquals("4600000000008", parsed.candidates[0].number)
        assertTrue(parsed.candidates[0].fav)
        assertEquals("#e03a3a", parsed.candidates[1].color)

        // Слияние с существующей картой пропускает дубль как обычный импорт.
        val merged = CardCodec.mergeImported(small.take(1), parsed.candidates, now = 5000L) { "new" }
        assertEquals(1, merged.added)
        assertEquals(1, merged.skipped)
        assertEquals(2, merged.cards.size)
        assertEquals("Импорт: добавлено: 1, пропущено: 1", CardCodec.importMessage(merged.added, merged.skipped))
    }

    @Test fun multiFrameCollectsInAnyOrderAndIgnoresDuplicates() {
        val cards = bigCards(20)
        val exportedAt = "2026-12-26T10:00:00Z"
        val frames = QrTransfer.encodeFrames(cards, exportedAt = exportedAt, chunkSize = 180)
        assertTrue("Ожидалось несколько кадров, а получилось ${frames.size}", frames.size > 1)
        val alphanumeric = Regex("^[0-9A-Z $%*+\\-./:]+$")
        frames.forEach { frame ->
            assertTrue("Символы вне алфавитного QR-режима: $frame", alphanumeric.matches(frame))
            assertTrue(frame.length <= 180 + 24)
        }

        val collector = QrTransferCollector()
        // Первый кадр — прогресс, повтор того же кадра не меняет счётчик.
        val first = collector.accept(frames.first())
        assertTrue(first is TransferScanResult.Progress)
        assertEquals(1, collector.receivedCount)
        assertEquals(frames.size, collector.totalCount)
        assertTrue(collector.accept(frames.first()) is TransferScanResult.Progress)

        // Остальные кадры в обратном порядке (кроме последнего).
        var last: TransferScanResult? = null
        frames.drop(1).reversed().forEach { frame ->
            val result = collector.accept(frame)
            assertTrue(result !is TransferScanResult.Invalid)
            last = result
        }
        assertTrue(last is TransferScanResult.Complete)
        val json = (last as TransferScanResult.Complete).json
        assertEquals(CardCodec.encodeBackupCompact(cards, exportedAt), json)
        assertEquals(cards.size, (CardCodec.parseImport(json) as ImportParseResult.Ok).candidates.size)
        assertEquals(0, collector.receivedCount)
    }

    @Test fun defaultChunkFramesFitQrAndEncode() {
        val cards = bigCards(15)
        val frames = QrTransfer.encodeFrames(cards, exportedAt = "2026-12-26T10:00:00Z")
        assertTrue(frames.isNotEmpty())
        frames.forEach { frame ->
            assertTrue(frame.length <= QrTransfer.DEFAULT_CHUNK_SIZE + 24)
            // Каждый кадр реально кодируется в QR-код ZXing (как на экране отправителя).
            val encoded = BarcodeEncoder.encode(ResolveResult.Ok("QR", frame), 1000, 1000)
            assertTrue("Кадр не кодируется: ${frame.take(40)}…", encoded is EncodeResult.Ok)
        }
    }

    @Test fun emptyCardsGiveNoFrames() {
        assertTrue(QrTransfer.encodeFrames(emptyList()).isEmpty())
    }

    @Test fun notTransferAndMalformedFrames() {
        val collector = QrTransferCollector()
        assertEquals(TransferScanResult.NotTransfer, collector.accept("4600000000008"))
        assertEquals(TransferScanResult.NotTransfer, collector.accept("https://example.com/card"))
        assertEquals(TransferScanResult.NotTransfer, collector.accept("BCQ0:0:1:00000000:ABC"))
        assertEquals(0, collector.receivedCount)
        assertTrue(collector.accept("BCQ1:bad") is TransferScanResult.Invalid)
        assertTrue(collector.accept("BCQ1:0:1:XYZ:ABC") is TransferScanResult.Invalid)
        assertTrue(collector.accept("BCQ1:1:1:00000000:ABC") is TransferScanResult.Invalid)
        assertTrue(collector.accept("BCQ1:0:0:00000000:ABC") is TransferScanResult.Invalid)
        assertTrue(collector.accept("BCQ1:0:1:00000000:") is TransferScanResult.Invalid)
        val parsed = QrTransfer.parseFrame("BCQ1:2:5:0A1B2C3D:ABC:DEF")
        assertEquals(2, parsed?.index)
        assertEquals(5, parsed?.total)
        assertEquals("ABC:DEF", parsed?.chunk)
        assertNull(QrTransfer.parseFrame("BCQ1:5:5:0A1B2C3D:ABC"))
    }

    @Test fun corruptedChunkIsDetected() {
        val frames = QrTransfer.encodeFrames(small, exportedAt = "2026-12-26T10:00:00Z")
        val frame = frames[0]
        val replaced = if (frame.endsWith("A")) "B" else "A"
        val corrupted = frame.dropLast(1) + replaced
        assertTrue(corrupted != frame)
        val result = QrTransferCollector().accept(corrupted)
        assertTrue(result is TransferScanResult.Invalid)
    }

    @Test fun newTransferRestartsPartialCollection() {
        val firstCards = bigCards(8)
        val secondCards = bigCards(8).map { it.copy(name = "Новый ${it.name}") }
        val firstFrames = QrTransfer.encodeFrames(firstCards, exportedAt = "a", chunkSize = 160)
        val secondFrames = QrTransfer.encodeFrames(secondCards, exportedAt = "b", chunkSize = 160)
        assertTrue(firstFrames.size > 1)
        assertTrue(secondFrames.size > 1)

        val collector = QrTransferCollector()
        collector.accept(firstFrames[0])
        assertEquals(1, collector.receivedCount)
        val restarted = collector.accept(secondFrames[0])
        assertTrue(restarted is TransferScanResult.Progress)
        assertEquals(1, collector.receivedCount)
        assertEquals(secondFrames.size, collector.totalCount)

        var complete: TransferScanResult? = null
        secondFrames.drop(1).forEach { complete = collector.accept(it) }
        assertTrue(complete is TransferScanResult.Complete)
        val parsed = CardCodec.parseImport((complete as TransferScanResult.Complete).json) as ImportParseResult.Ok
        assertTrue(parsed.candidates.all { it.name.startsWith("Новый ") })
    }

    @Test fun base45RoundTrip() {
        for (length in 0..200) {
            val bytes = ByteArray(length) { index -> ((index * 73 + length * 19) and 0xFF).toByte() }
            val encoded = QrTransfer.Base45.encode(bytes)
            assertTrue(encoded.all { it in "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ \$%*+-./:" })
            assertTrue(QrTransfer.Base45.decode(encoded).contentEquals(bytes))
        }
        // Известный пример из RFC 9285: "AB" -> "BB8".
        assertEquals("BB8", QrTransfer.Base45.encode("AB".toByteArray(Charsets.US_ASCII)))
        assertEquals("AB", String(QrTransfer.Base45.decode("BB8"), Charsets.US_ASCII))
    }
}
