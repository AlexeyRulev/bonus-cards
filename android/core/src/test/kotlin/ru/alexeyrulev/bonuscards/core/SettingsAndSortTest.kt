package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAndSortTest {
    @Test fun themeModeParsingAndResolution() {
        assertEquals(ThemeMode.DARK, parseThemeMode(null))
        assertEquals(ThemeMode.DARK, parseThemeMode(""))
        assertEquals(ThemeMode.DARK, parseThemeMode("dark"))
        assertEquals(ThemeMode.LIGHT, parseThemeMode("Light"))
        assertEquals(ThemeMode.SYSTEM, parseThemeMode(" system "))
        assertEquals(ThemeMode.DARK, parseThemeMode("unknown"))
        assertEquals("light", themeModeKey(ThemeMode.LIGHT))
        assertEquals(ThemeMode.LIGHT, parseThemeMode(themeModeKey(ThemeMode.LIGHT)))
        assertEquals(ThemeMode.SYSTEM, parseThemeMode(themeModeKey(ThemeMode.SYSTEM)))
        assertEquals("Тёмная", themeModeLabel(ThemeMode.DARK))

        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemDark = false))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = false))
    }

    @Test fun cardSortParsing() {
        assertEquals(CardSort.ALPHA, parseCardSort(null))
        assertEquals(CardSort.ALPHA, parseCardSort("alpha"))
        assertEquals(CardSort.RECENT, parseCardSort("recent"))
        assertEquals(CardSort.FREQUENT, parseCardSort("Frequent"))
        assertEquals(CardSort.ALPHA, parseCardSort("что-то"))
        for (sort in CardSort.values()) {
            assertEquals(sort, parseCardSort(cardSortKey(sort)))
            assertTrue(cardSortLabel(sort).isNotBlank())
        }
    }

    @Test fun recentSortPutsNewestFirstAndKeepsFavoritesOnTop() {
        val cards = listOf(
            Card(id = "old", name = "Ашан", number = "1", createdAt = 100L),
            Card(id = "new", name = "Магнит", number = "2", createdAt = 300L),
            Card(id = "mid", name = "Лента", number = "3", createdAt = 200L),
            Card(id = "fav", name = "Пятёрочка", number = "4", fav = true, createdAt = 50L),
        )
        assertEquals(
            listOf("Пятёрочка", "Магнит", "Лента", "Ашан"),
            sortCardsForDisplay(cards, CardSort.RECENT).map { it.name },
        )
    }

    @Test fun frequentSortUsesOpenCountsThenFavoritesThenName() {
        val cards = listOf(
            Card(id = "a", name = "Магнит", number = "1", createdAt = 1L),
            Card(id = "b", name = "Ашан", number = "2", createdAt = 2L),
            Card(id = "c", name = "Лента", number = "3", fav = true, createdAt = 3L),
            Card(id = "d", name = "Озон", number = "4", createdAt = 4L),
        )
        val counts = mapOf("a" to 5, "b" to 2, "c" to 2, "d" to 2)
        // «Магнит» чаще всех — наверху; при равной частоте избранная «Лента» выше «Ашана» и «Озона».
        assertEquals(
            listOf("Магнит", "Лента", "Ашан", "Озон"),
            sortCardsForDisplay(cards, CardSort.FREQUENT, counts).map { it.name },
        )
        // Без статистики все равны: избранная «Лента» выше, затем по названию.
        assertEquals(
            listOf("Лента", "Ашан", "Магнит", "Озон"),
            sortCardsForDisplay(cards, CardSort.FREQUENT, emptyMap()).map { it.name },
        )
    }

    @Test fun defaultSortIsAlphabeticalWithFavoritesFirst() {
        val cards = listOf(
            Card(id = "1", name = "Магнит", number = "1"),
            Card(id = "2", name = "Ашан", number = "2"),
            Card(id = "3", name = "Пятёрочка", number = "3", fav = true),
        )
        assertEquals(
            listOf("Пятёрочка", "Ашан", "Магнит"),
            sortCardsForDisplay(cards, CardSort.ALPHA, mapOf("1" to 99)).map { it.name },
        )
    }

    @Test fun cleanScannedCodeStripsGs1Prefix() {
        assertEquals("4600000000008", cleanScannedCode("]C14600000000008"))
        assertEquals("4600 0000 0000 8", cleanScannedCode("  4600\u00A00000 0000 8 "))
        assertEquals("https://example.com/card", cleanScannedCode("https://example.com/card"))
        assertEquals("", cleanScannedCode(null))
    }
}
