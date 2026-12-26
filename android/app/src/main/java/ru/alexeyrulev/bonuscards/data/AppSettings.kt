package ru.alexeyrulev.bonuscards.data

import android.content.Context
import ru.alexeyrulev.bonuscards.core.CardSort
import ru.alexeyrulev.bonuscards.core.ThemeMode
import ru.alexeyrulev.bonuscards.core.cardSortKey
import ru.alexeyrulev.bonuscards.core.parseCardSort
import ru.alexeyrulev.bonuscards.core.parseThemeMode
import ru.alexeyrulev.bonuscards.core.themeModeKey

/**
 * Настройки приложения на устройстве: оформление, сортировка, папка автобэкапа
 * и счётчики открытия карт. Хранятся локально в SharedPreferences, без сети.
 */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("bonus_cards_prefs", Context.MODE_PRIVATE)
    private val openPrefix = "opens_"

    var themeMode: ThemeMode
        get() = parseThemeMode(prefs.getString("theme_mode", null))
        set(value) { prefs.edit().putString("theme_mode", themeModeKey(value)).apply() }

    var sort: CardSort
        get() = parseCardSort(prefs.getString("card_sort", null))
        set(value) { prefs.edit().putString("card_sort", cardSortKey(value)).apply() }

    var backupTreeUri: String?
        get() = prefs.getString("backup_tree_uri", null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove("backup_tree_uri") else putString("backup_tree_uri", value)
            }.apply()
        }

    var lastBackupAt: String?
        get() = prefs.getString("last_backup_at", null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove("last_backup_at") else putString("last_backup_at", value)
            }.apply()
        }

    /** Сколько раз открывали каждую карту (для сортировки «Частые»). */
    fun openCounts(): Map<String, Int> = prefs.all.entries
        .filter { (key, value) -> key.startsWith(openPrefix) && value is Int }
        .associate { (key, value) -> key.removePrefix(openPrefix) to (value as Int) }

    fun incrementOpen(cardId: String): Map<String, Int> {
        val key = openPrefix + cardId
        val next = (prefs.all[key] as? Int ?: 0) + 1
        prefs.edit().putInt(key, next).apply()
        return openCounts()
    }
}
