package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardCodecTest {
    private val sample = listOf(
        Card(
            id = "c1", name = "Лента", number = "4600000000008", format = "auto", note = "семейная",
            color = "#1f56c9", fav = true, createdAt = 1000L, updatedAt = 2000L,
        ),
        Card(
            id = "c2", name = "Магнит", number = "123456", format = "QR", note = "",
            color = "#e03a3a", fav = false, createdAt = 1500L, updatedAt = 1500L,
        ),
    )

    @Test fun storageRoundTrip() {
        val json = CardCodec.encodeStorage(sample)
        val decoded = CardCodec.decodeStorage(json) as StorageDecodeResult.Ok
        assertEquals(sample, decoded.cards)
        assertEquals(0, decoded.invalidCount)
        assertTrue(json.contains("\"id\":\"c1\""))
        assertEquals(2, decoded.cards.size)
    }

    @Test fun backupRoundTripAndWebCompatibility() {
        val exported = CardCodec.encodeBackup(sample, "2026-12-25T12:00:00.000Z")
        // Служебных полей в резервной копии нет — как в веб-версии
        assertFalse(exported.contains("\"id\""))
        assertFalse(exported.contains("createdAt"))
        assertTrue(exported.contains("\"app\": \"bonus-cards\""))
        assertTrue(exported.contains("\"exportedAt\": \"2026-12-25T12:00:00.000Z\""))
        assertTrue(exported.contains("\"cards\""))

        val parsed = CardCodec.parseImport(exported) as ImportParseResult.Ok
        assertEquals(0, parsed.skipped)
        assertEquals(2, parsed.candidates.size)
        assertEquals("Лента", parsed.candidates[0].name)
        assertEquals("4600000000008", parsed.candidates[0].number)
        assertTrue(parsed.candidates[0].fav)

        val merged = CardCodec.mergeImported(emptyList(), parsed.candidates, now = 5000L) { "gen" }
        assertEquals(2, merged.added)
        assertEquals(0, merged.skipped)
        assertEquals("Лента", merged.cards[0].name)
        assertEquals("#1f56c9", merged.cards[0].color)
        assertEquals("#e03a3a", merged.cards[1].color)
        assertEquals("QR", merged.cards[1].format)
        assertTrue(merged.cards[0].fav)
        assertTrue(merged.cards.all { it.id.startsWith("gen") && it.createdAt == 5000L })
    }

    @Test fun parsesWebBackupWithUnknownFieldsAndPlainArray() {
        val web = """
            {
              "app": "bonus-cards",
              "version": 1,
              "exportedAt": "2026-12-25T10:00:00.000Z",
              "cards": [
                {"name": " Пятёрочка ", "number": "4600 0000 0000 8", "format": "EAN13", "note": "  моя  ", "color": "#2e9e4f", "fav": true},
                {"name": "Киоск", "number": "999", "format": "unknown", "color": "bad"},
                {"name": "", "number": "123"},
                "not an object",
                {"name": "Только имя"}
              ]
            }
        """.trimIndent()
        val parsed = CardCodec.parseImport(web) as ImportParseResult.Ok
        assertEquals(2, parsed.candidates.size)
        assertEquals(3, parsed.skipped)
        val merged = CardCodec.mergeImported(emptyList(), parsed.candidates, 100L) { "id" }
        assertEquals(2, merged.added)
        val first = merged.cards[0]
        assertEquals("Пятёрочка", first.name)
        assertEquals("4600 0000 0000 8", first.number)
        assertEquals("EAN13", first.format)
        assertEquals("моя", first.note)
        assertTrue(first.fav)
        val second = merged.cards[1]
        assertEquals("auto", second.format)
        assertEquals(DEFAULT_COLOR, second.color)
        assertFalse(second.fav)

        val plain = CardCodec.parseImport("""[{"name":"Ашан","number":"42"}]""") as ImportParseResult.Ok
        assertEquals(1, plain.candidates.size)
    }

    @Test fun importDeduplicatesAndReports() {
        val existing = listOf(sample[0].copy(name = "лента"))
        val parsed = CardCodec.parseImport(
            """
            [
              {"name":"ЛЕНТА","number":"4600000000008"},
              {"name":"Лента","number":"4600000000008","note":"другой номер?"},
              {"name":"Лента","number":"111"},
              {"name":"Магнит","number":"123456"}
            ]
            """.trimIndent(),
        ) as ImportParseResult.Ok
        val merged = CardCodec.mergeImported(existing, parsed.candidates, now = 1L) { "new" }
        assertEquals(2, merged.added)
        assertEquals(2, merged.skipped)
        assertEquals(3, merged.cards.size)
        assertEquals("Импорт: добавлено: 2, пропущено: 2", CardCodec.importMessage(merged.added, merged.skipped))
        assertEquals("В файле не оказалось карт", CardCodec.importMessage(0, 0))
        assertEquals("Импорт: пропущено: 3", CardCodec.importMessage(0, 3))
    }

    @Test fun importErrors() {
        assertEquals("Файл пустой", (CardCodec.parseImport("  ") as ImportParseResult.Error).message)
        assertEquals("Файл повреждён: это не резервная копия", (CardCodec.parseImport("{oops") as ImportParseResult.Error).message)
        assertEquals("В файле нет списка карт", (CardCodec.parseImport("{\"foo\":1}") as ImportParseResult.Error).message)
        assertEquals("В файле нет списка карт", (CardCodec.parseImport("42") as ImportParseResult.Error).message)
    }

    @Test fun emptyAndCorruptedStorageAreDifferent() {
        // Пустое, но корректное хранилище
        val emptyObject = CardCodec.decodeStorage("{\"cards\": []}") as StorageDecodeResult.Ok
        assertTrue(emptyObject.cards.isEmpty())
        assertEquals(0, emptyObject.invalidCount)
        val emptyArray = CardCodec.decodeStorage("[]") as StorageDecodeResult.Ok
        assertTrue(emptyArray.cards.isEmpty())
        assertEquals(0, emptyArray.invalidCount)

        // Повреждённое хранилище — не пустой список
        assertTrue(CardCodec.decodeStorage("not json") is StorageDecodeResult.Corrupt)
        assertTrue(CardCodec.decodeStorage("") is StorageDecodeResult.Corrupt)
        assertTrue(CardCodec.decodeStorage("{}") is StorageDecodeResult.Corrupt)
        assertTrue(CardCodec.decodeStorage("{\"cards\": 42}") is StorageDecodeResult.Corrupt)
        assertTrue(CardCodec.decodeStorage("42") is StorageDecodeResult.Corrupt)
    }

    @Test fun invalidCardsAreCountedNotSilentlyDropped() {
        val json = """
            {
              "app": "bonus-cards",
              "version": 1,
              "cards": [
                {"id": "ok1", "name": "Лента", "number": "4600000000008"},
                {"id": "bad1", "name": "", "number": "123"},
                {"id": "bad2", "name": "Магнит"},
                "not an object",
                {"name": "Без id", "number": "777"},
                {"id": "ok2", "name": "Озон", "number": "123456", "format": "QR"}
              ]
            }
        """.trimIndent()
        val decoded = CardCodec.decodeStorage(json) as StorageDecodeResult.Ok
        assertEquals(listOf("Лента", "Озон"), decoded.cards.map { it.name })
        assertEquals(4, decoded.invalidCount)

        // То же и для простого массива (формат веб-версии)
        val webArray = """[{"id":"ok","name":"Ашан","number":"42"},{"id":"","name":"","number":""}]"""
        val webDecoded = CardCodec.decodeStorage(webArray) as StorageDecodeResult.Ok
        assertEquals(1, webDecoded.cards.size)
        assertEquals(1, webDecoded.invalidCount)
    }

    @Test fun createAndUpdateNormaliseDraft() {
        val draft = CardDraft(
            name = "  Моя   карта ", number = " 4600 0000 0000 ", format = "EAN13",
            note = "  заметка   с пробелами ", color = "not-a-color", fav = true,
        )
        val created = CardCodec.createCard(draft, now = 777L, id = "abc")
        assertEquals("Моя карта", created.name)
        assertEquals("4600 0000 0000", created.number)
        assertEquals("EAN13", created.format)
        assertEquals("заметка с пробелами", created.note)
        assertEquals(DEFAULT_COLOR, created.color)
        assertTrue(created.fav)
        assertEquals(777L, created.createdAt)

        val updated = CardCodec.updateCard(created, draft.copy(name = "Новое имя", note = "новая"), now = 888L)
        assertEquals(created.id, updated.id)
        assertEquals("Новое имя", updated.name)
        assertEquals("новая", updated.note)
        assertEquals(created.color, updated.color)
        assertEquals(created.fav, updated.fav)
        assertEquals(888L, updated.updatedAt)
        assertEquals(777L, updated.createdAt)
    }

    @Test fun draftValidationOrder() {
        val nameError = validateDraft("   ", "123", "auto")
        assertTrue(nameError is DraftValidation.Error)
        assertEquals(FormField.NAME, (nameError as DraftValidation.Error).field)
        assertEquals("Укажите название магазина", nameError.message)

        val numberError = validateDraft("Лента", "", "auto")
        assertTrue(numberError is DraftValidation.Error)
        assertEquals(FormField.NUMBER, (numberError as DraftValidation.Error).field)
        assertEquals("Введите номер карты", numberError.message)

        val ok = validateDraft("Лента", "4600000000008", "auto")
        assertTrue(ok is DraftValidation.Ok)
        assertEquals("EAN13", (ok as DraftValidation.Ok).resolved?.format)
    }

    @Test fun findDuplicateByNumberInCodec() {
        val a = Card(id = "a", name = "Лента", number = "4600000000008")
        val b = Card(id = "b", name = "Магнит", number = "1234 5678 90123")
        val c = Card(id = "c", name = "Копия", number = "4600 000 000 008")
        assertEquals("a", CardCodec.findDuplicateByNumber(listOf(a, c), "4600 000 000 008")?.id)
        assertNull(CardCodec.findDuplicateByNumber(listOf(a), "4600000000008", excludeId = a.id))
        assertEquals("c", CardCodec.findDuplicateByNumber(listOf(a, c), "4600000000008", excludeId = a.id)?.id)
        assertEquals("b", CardCodec.findDuplicateByNumber(listOf(a, b), "1234567890123")?.id)
        assertNull(CardCodec.findDuplicateByNumber(listOf(a, b), "4600000000009"))
    }
}
