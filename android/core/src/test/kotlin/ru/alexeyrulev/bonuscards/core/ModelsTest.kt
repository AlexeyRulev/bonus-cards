package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelsTest {
    @Test fun pluralsAndCounters() {
        assertEquals("1 карта", cardsCountText(1))
        assertEquals("2 карты", cardsCountText(2))
        assertEquals("5 карт", cardsCountText(5))
        assertEquals("11 карт", cardsCountText(11))
        assertEquals("21 карта", cardsCountText(21))
        assertEquals("22 карты", cardsCountText(22))
        assertEquals("25 карт", cardsCountText(25))
        assertEquals("Офлайн-карман для всех карт", subtitleText(0, 0))
        assertEquals("3 карты · 1 в избранном", subtitleText(3, 1))
        assertEquals("★ Избранное", favoritesFilterLabel(0))
        assertEquals("★ Избранное · 2", favoritesFilterLabel(2))
        assertEquals(
            "Карт пока нет — добавьте первую, и она заработает без интернета.",
            menuStatsText(0, 0),
        )
        assertEquals(
            "В кармане: 2 карты, 1 в избранном. Всё хранится только на этом устройстве.",
            menuStatsText(2, 1),
        )
    }

    @Test fun numberFormatting() {
        assertEquals("4 600000 000008", formatNumberDots("4600000000008"))
        assertEquals("4 600000 000008", formatNumberDots("4600 0000 0000 8"))
        assertEquals("036000 291452", formatNumberDots("036000291452"))
        assertEquals("1234 5678", formatNumberDots("12345678"))
        assertEquals("AB-123", formatNumberDots("AB-123"))
    }

    @Test fun searchAndFilter() {
        val card = Card(id = "1", name = "Пятёрочка", number = "4600000000008", note = "семейная", fav = true)
        assertTrue(cardMatches(card, "", CardFilter.ALL))
        assertTrue(cardMatches(card, "", CardFilter.FAV))
        assertFalse(cardMatches(card, "", CardFilter.OTHER))
        assertTrue(cardMatches(card, "пятерочка", CardFilter.ALL)) // ё = е
        assertTrue(cardMatches(card, "семей", CardFilter.ALL))
        assertTrue(cardMatches(card, "4600 0000", CardFilter.ALL))
        assertTrue(cardMatches(card, "4600000000008", CardFilter.ALL))
        assertTrue(cardMatches(card, "пят 4600", CardFilter.ALL))
        assertFalse(cardMatches(card, "магнит", CardFilter.ALL))
        assertFalse(cardMatches(card, "460", CardFilter.OTHER))
    }

    @Test fun duplicateNumberWarning() {
        val lenta = Card(id = "1", name = "Лента", number = "4600000000008")
        val ozon = Card(id = "2", name = "Озон", number = "1234567890123")
        val cards = listOf(lenta, ozon)

        // Номер с пробелами/дефисами и в другом регистре — тоже дубликат.
        assertEquals(lenta.id, findDuplicateByNumber(cards, "4600 000 000 008")?.id)
        assertEquals(lenta.id, findDuplicateByNumber(cards, "4600-000-000-008")?.id)
        assertEquals(ozon.id, findDuplicateByNumber(cards, "1234 5678 90123")?.id)
        assertNull(findDuplicateByNumber(cards, "9999999999999"))
        assertNull(findDuplicateByNumber(cards, ""))

        // При редактировании сама карта не считается дубликатом.
        assertNull(findDuplicateByNumber(cards, "4600 000 000 008", excludeId = lenta.id))
        assertEquals(ozon.id, findDuplicateByNumber(cards, "1234 5678 90123", excludeId = lenta.id)?.id)

        // Для QR-кода с буквами регистр не важно.
        val url = Card(id = "3", name = "Сайт", number = "https://Example.com/Card")
        assertEquals(url.id, findDuplicateByNumber(listOf(url), "https://example.com/card")?.id)

        val warning = duplicateNumberWarning(lenta)
        assertTrue(warning.contains("Лента"))
        assertTrue(warning.contains("номером"))
    }

    @Test fun sortingFavoritesFirstThenAlphabetically() {
        val cards = listOf(
            Card(id = "1", name = "Магнит", number = "1"),
            Card(id = "2", name = "Ашан", number = "2"),
            Card(id = "3", name = "Пятёрочка", number = "3", fav = true),
            Card(id = "4", name = "Лента", number = "4"),
        )
        val sorted = sortCardsForDisplay(cards).map { it.name }
        assertEquals(listOf("Пятёрочка", "Ашан", "Лента", "Магнит"), sorted)
    }

    @Test fun storePresets() {
        assertEquals(39, StorePresets.all.size)
        assertEquals(39, StorePresets.all.map { StorePresets.alphaKey(it.name) }.toSet().size)

        val lenta = StorePresets.findByName("лента")
        assertNotNull(lenta)
        assertEquals("Лента", lenta!!.name)
        assertEquals("#1f56c9", lenta.color)
        assertEquals("auto", lenta.format)

        val yandex = StorePresets.findByName("Яндекс Лавка")!!
        assertEquals("QR", yandex.format)

        val filtered = StorePresets.filter("ле").map { it.name }
        assertTrue(filtered.containsAll(listOf("Лента", "Леруа Мерлен")))
        assertTrue(StorePresets.filter("лента").first().name == "Лента")
        assertTrue(StorePresets.filter("вкус").any { it.name == "ВкусВилл" })
        assertTrue(StorePresets.filter("нет такого").isEmpty())
        assertEquals(39, StorePresets.filter("").size)

        // сортировка по алфавиту: сначала кириллица, «ё» приравнено к «е»
        val names = StorePresets.all.joinToString { it.name }
        assertTrue(names, StorePresets.all.first().name.startsWith("А"))
        val idxE = StorePresets.all.indexOfFirst { it.name == "Лента" }
        val idxYo = StorePresets.all.indexOfFirst { it.name == "Пятёрочка" }
        assertTrue(names, idxE in 0 until idxYo)

        assertEquals(1, StorePresets.matchIndex("Пятёрочка", "ятероч"))
        assertEquals(0, StorePresets.matchIndex("Лента", "ле"))
        assertNull(StorePresets.matchIndex("Лента", "магнит"))
    }

    @Test fun presetsStayInSyncWithWebsitePresetsJs() {
        val file = File("../../presets.js")
        if (!file.exists()) return // запуск вне монорепозитория — пропускаем
        val text = file.readText(Charsets.UTF_8)
        val regex = Regex("""\{\s*name:\s*'([^']+)',\s*color:\s*'(#[0-9a-fA-F]{6})',\s*format:\s*'([^']+)'\s*}""")
        val web = regex.findAll(text).map { m ->
            StorePreset(m.groupValues[1], m.groupValues[2].lowercase(), m.groupValues[3])
        }.toList()
        assertEquals(39, web.size)
        val app = StorePresets.all.map { it.copy(color = it.color.lowercase()) }.toSet()
        assertEquals(web.toSet(), app)
    }
}
