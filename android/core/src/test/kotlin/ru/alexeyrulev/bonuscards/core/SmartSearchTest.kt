package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSearchTest {
    @Test fun ozonInAnyAlphabetLayoutAndLookalikes() {
        listOf("озон", "Озон", "ozon", "Ozon", "OZON", "o3oh", "O3OH", "jpjy").forEach { q ->
            assertTrue("Озон / $q", SmartSearch.matches("Озон", q))
            assertTrue("Ozon / $q", SmartSearch.matches("Ozon", q))
            assertTrue("exact Ozon / $q", SmartSearch.matchesExact("Ozon", q))
        }
        assertFalse(SmartSearch.matches("Лента", "ozon"))
        assertFalse(SmartSearch.matches("Ozon", "магнит"))
    }

    @Test fun transliterationAndWrongLayout() {
        assertTrue(SmartSearch.matches("Лента", "lenta"))
        assertTrue(SmartSearch.matches("Лента", "ktynf"))
        assertTrue(SmartSearch.matches("Пятёрочка", "pyaterochka"))
        assertTrue(SmartSearch.matches("Магнит", "magnit"))
        assertTrue(SmartSearch.matches("Дикси", "dixi"))
        assertTrue(SmartSearch.matches("Лукойл", "lukoil"))
        assertTrue(SmartSearch.matches("Яндекс Маркет", "yandex market"))
        assertTrue(SmartSearch.matches("Додо Пицца", "dodo pizza"))
        // смешанный набор: кириллица + латиница
        assertTrue(SmartSearch.matches("Лента", "лeнта"))
        // слова запроса в любом порядке
        assertTrue(SmartSearch.matches("Яндекс Маркет", "маркет yandex"))
    }

    @Test fun spansMapBackToOriginalText() {
        var span = SmartSearch.span("Озон", "ozon")
        assertNotNull(span)
        assertEquals(SmartSpan(0, 4), span)

        span = SmartSearch.span("Лента", "le")
        assertEquals(SmartSpan(0, 2), span) // «Ле»

        span = SmartSearch.span("Пятёрочка", "pyat")
        assertEquals(SmartSpan(0, 3), span) // «Пят»

        span = SmartSearch.span("Пятёрочка", "ятероч")
        assertEquals(SmartSpan(1, 6), span)
        assertNull(SmartSearch.span("Лента", "ozon"))
    }

    @Test fun cardMatchesUsesSmartSearch() {
        val ozon = Card(id = "1", name = "Озон", number = "1234567890123", note = "")
        listOf("озон", "ozon", "Ozon", "o3oh", "jpjy").forEach { q ->
            assertTrue(q, cardMatches(ozon, q, CardFilter.ALL))
        }

        val lenta = Card(id = "2", name = "Лента", number = "4600000000008", note = "продукты")
        assertTrue(cardMatches(lenta, "lenta", CardFilter.ALL))
        assertTrue(cardMatches(lenta, "ktynf", CardFilter.ALL))
        assertTrue(cardMatches(lenta, "продукты", CardFilter.ALL))
        assertTrue(cardMatches(lenta, "4600 0000", CardFilter.ALL))
        assertFalse(cardMatches(lenta, "ozon", CardFilter.ALL))

        val magnit = Card(id = "3", name = "Магнит", number = "1", note = "")
        assertTrue(cardMatches(magnit, "magnit", CardFilter.ALL))
        assertFalse(cardMatches(magnit, "magnit", CardFilter.FAV))
    }

    @Test fun storePresetsSmartFilterAndHighlight() {
        listOf("озон", "ozon", "Ozon", "o3oh", "jpjy").forEach { q ->
            assertEquals("query=$q", "Ozon", StorePresets.filter(q).firstOrNull()?.name)
        }
        assertEquals("Лента", StorePresets.filter("lenta").firstOrNull()?.name)
        assertEquals("Лента", StorePresets.filter("ktynf").firstOrNull()?.name)
        assertEquals("Пятёрочка", StorePresets.filter("pyaterochka").firstOrNull()?.name)

        assertEquals("Ozon", StorePresets.findByName("озон")?.name)
        assertEquals("Ozon", StorePresets.findByName("jpjy")?.name)
        assertEquals("Ozon", StorePresets.findByName("o3oh")?.name)
        assertEquals("Лента", StorePresets.findByName("ktynf")?.name)

        assertEquals(SmartSpan(0, 4), StorePresets.matchSpan("Озон", "ozon"))
        assertEquals(SmartSpan(0, 2), StorePresets.matchSpan("Лента", "le"))
        assertEquals(SmartSpan(0, 3), StorePresets.matchSpan("Пятёрочка", "pyat"))
        assertEquals(0, StorePresets.matchIndex("Лента", "lenta"))
        assertNull(StorePresets.matchSpan("Лента", "ozon"))
    }
}
