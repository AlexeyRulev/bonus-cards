package ru.alexeyrulev.bonuscards.core

import java.util.Locale

/** Оформление приложения: тёмная, светлая или как в системе. */
enum class ThemeMode { DARK, LIGHT, SYSTEM }

fun parseThemeMode(raw: String?): ThemeMode = when (raw?.trim()?.lowercase(Locale.ROOT)) {
    "light" -> ThemeMode.LIGHT
    "system" -> ThemeMode.SYSTEM
    else -> ThemeMode.DARK
}

fun themeModeKey(mode: ThemeMode): String = when (mode) {
    ThemeMode.DARK -> "dark"
    ThemeMode.LIGHT -> "light"
    ThemeMode.SYSTEM -> "system"
}

fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.DARK -> "Тёмная"
    ThemeMode.LIGHT -> "Светлая"
    ThemeMode.SYSTEM -> "Как в системе"
}

/** Итоговая тема с учётом системной настройки. */
fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> systemDark
}

/** Сортировка списка карт. */
enum class CardSort { ALPHA, RECENT, FREQUENT }

fun parseCardSort(raw: String?): CardSort = when (raw?.trim()?.lowercase(Locale.ROOT)) {
    "recent" -> CardSort.RECENT
    "frequent" -> CardSort.FREQUENT
    else -> CardSort.ALPHA
}

fun cardSortKey(sort: CardSort): String = when (sort) {
    CardSort.ALPHA -> "alpha"
    CardSort.RECENT -> "recent"
    CardSort.FREQUENT -> "frequent"
}

fun cardSortLabel(sort: CardSort): String = when (sort) {
    CardSort.ALPHA -> "По названию"
    CardSort.RECENT -> "Недавние"
    CardSort.FREQUENT -> "Частые"
}
