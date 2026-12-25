package ru.alexeyrulev.bonuscards.core

/** Найденный фрагмент текста для подсветки (в исходных символах строки). */
data class SmartSpan(val start: Int, val length: Int)

/**
 * Умный поиск: не зависит от раскладки клавиатуры, алфавита и похожих букв.
 *
 * Для любой строки строятся три нормализованных варианта:
 * 1) транслитерация кириллицы в латиницу («озон» → «ozon», «лента» → «lenta»);
 * 2) визуальные двойники латиницы/цифр заменяются на кириллицу
 *    («O3OH» → «озон», «Ozon» → «ozon»);
 * 3) ошибочная раскладка QWERTY → ЙЦУКЕН («jpjy» → «озон», «ktynf» → «lenta»).
 *
 * Совпадение находится, если совпал хотя бы один вариант запроса с вариантом текста.
 * Логика продублирована в `app.js` (веб-версия) — меняйте обе реализации вместе.
 */
object SmartSearch {
    private val LAYOUT_TO_CYRILLIC: Map<Char, Char> = mapOf(
        'q' to 'й', 'w' to 'ц', 'e' to 'у', 'r' to 'к', 't' to 'е', 'y' to 'н',
        'u' to 'г', 'i' to 'ш', 'o' to 'щ', 'p' to 'з', '[' to 'х', ']' to 'ъ',
        'a' to 'ф', 's' to 'ы', 'd' to 'в', 'f' to 'а', 'g' to 'п', 'h' to 'р',
        'j' to 'о', 'k' to 'л', 'l' to 'д', ';' to 'ж', '\'' to 'э',
        'z' to 'я', 'x' to 'ч', 'c' to 'с', 'v' to 'м', 'b' to 'и', 'n' to 'т',
        'm' to 'ь', ',' to 'б', '.' to 'ю',
    )

    private val VISUAL_TO_CYRILLIC: Map<Char, Char> = mapOf(
        'a' to 'а', 'b' to 'в', 'c' to 'с', 'e' to 'е', 'h' to 'н', 'k' to 'к',
        'm' to 'м', 'o' to 'о', 'p' to 'р', 't' to 'т', 'x' to 'х', 'y' to 'у',
        '0' to 'о', '3' to 'з',
    )

    private val CYRILLIC_TO_LATIN: Map<Char, String> = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e",
        'ё' to "e", 'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k",
        'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'щ' to "shch", 'ъ' to "", 'ы' to "y", 'ь' to "",
        'э' to "e", 'ю' to "yu", 'я' to "ya",
    )

    private val VOWEL_Y = Regex("([aeiou])y")

    /** Приводит латиницу к единому виду: распространённые варианты транслитерации. */
    private fun fold(latin: String): String =
        latin
            .replace("shch", "sch")
            .replace("kh", "h")
            .replace("ts", "c")
            .replace("ks", "x")
            .replace("zz", "cc")
            .replace(VOWEL_Y, "$1i")

    private fun transliterate(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (ch in s) {
            val mapped = CYRILLIC_TO_LATIN[ch]
            if (mapped != null) sb.append(mapped) else sb.append(ch)
        }
        return fold(sb.toString())
    }

    private fun base(raw: String): String = lowerRu(raw).replace('ё', 'е')

    private fun normalizeWith(raw: String, map: Map<Char, Char>?): String {
        val s = base(raw)
        if (map == null) return transliterate(s)
        val sb = StringBuilder(s.length + 8)
        for (ch in s) sb.append(map[ch] ?: ch)
        return transliterate(sb.toString())
    }

    /** Три варианта нормализации в порядке: транслит, визуальные двойники, раскладка. */
    private fun variants(raw: String): List<String> = listOf(
        normalizeWith(raw, null),
        normalizeWith(raw, VISUAL_TO_CYRILLIC),
        normalizeWith(raw, LAYOUT_TO_CYRILLIC),
    )

    /** Нормализованные варианты строки (без пустых и повторов). */
    fun keys(raw: String): List<String> = variants(raw).filter { it.isNotBlank() }.distinct()

    /** Точное совпадение названий с учётом раскладки, алфавита и похожих букв. */
    fun matchesExact(a: String, b: String): Boolean {
        val ka = keys(a)
        val kb = keys(b)
        if (ka.isEmpty() || kb.isEmpty()) return false
        val set = kb.toSet()
        return ka.any { it in set }
    }

    /** Содержится ли запрос в тексте (по словам — каждое слово должно найтись). */
    fun matches(text: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val qKeys = keys(trimmed)
        if (qKeys.isEmpty()) return true
        val tKeys = keys(text)
        if (qKeys.any { q -> tKeys.any { it.contains(q) } }) return true
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size <= 1) return false
        return tokens.all { token ->
            val tokenKeys = keys(token)
            tokenKeys.isEmpty() || tokenKeys.any { q -> tKeys.any { it.contains(q) } }
        }
    }

    /** Начинается ли текст с запроса (с учётом всех вариантов нормализации). */
    fun startsWith(text: String, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val qKeys = keys(trimmed)
        if (qKeys.isEmpty()) return true
        val tKeys = keys(text)
        return qKeys.any { q -> tKeys.any { it.startsWith(q) } }
    }

    /**
     * Фрагмент исходного текста, соответствующий запросу (для подсветки совпадения).
     * Возвращает null, если текст не подходит под запрос.
     */
    fun span(text: String, query: String): SmartSpan? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        val qKeys = keys(trimmed)
        if (qKeys.isEmpty()) return null
        val tVars = variants(text)
        val maps = listOf<Map<Char, Char>?>(null, VISUAL_TO_CYRILLIC, LAYOUT_TO_CYRILLIC)
        for (q in qKeys) {
            for (mode in tVars.indices) {
                if (!tVars[mode].contains(q)) continue
                // Ищем минимальный по длине отрезок исходного текста, который в этом режиме начинается с q
                for (start in text.indices) {
                    for (end in (start + 1)..text.length) {
                        val part = normalizeWith(text.substring(start, end), maps[mode])
                        if (part.startsWith(q)) return SmartSpan(start, end - start)
                    }
                }
                return SmartSpan(0, text.length)
            }
        }
        return null
    }
}
