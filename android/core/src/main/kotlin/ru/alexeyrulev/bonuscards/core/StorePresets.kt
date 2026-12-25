package ru.alexeyrulev.bonuscards.core

import java.text.Collator
import java.util.Locale

data class StorePreset(val name: String, val color: String, val format: String = "auto")

/**
 * Шаблоны магазинов. Синхронно с presets.js веб-версии (39 записей).
 * При добавлении магазина в веб-версию добавьте его и сюда.
 */
object StorePresets {
    private val raw: List<StorePreset> = listOf(
        // Продукты
        StorePreset("Пятёрочка", "#2e9e4f"),
        StorePreset("Магнит", "#e03a3a"),
        StorePreset("Перекрёсток", "#1f9d55"),
        StorePreset("Лента", "#1f56c9"),
        StorePreset("Дикси", "#e85d04"),
        StorePreset("ВкусВилл", "#3bb24a"),
        StorePreset("Ашан", "#e02020"),
        StorePreset("SPAR", "#1d7a3a"),
        StorePreset("Верный", "#16a34a"),
        StorePreset("Красное & Белое", "#b91c1c"),
        StorePreset("Бристоль", "#0f766e"),
        StorePreset("Азбука Вкуса", "#0b3d2e"),
        StorePreset("Самокат", "#ff5a3c"),
        StorePreset("Яндекс Лавка", "#fc3f1d", "QR"),

        // Маркетплейсы и техника
        StorePreset("Wildberries", "#8a2be2"),
        StorePreset("Ozon", "#005bff"),
        StorePreset("Яндекс Маркет", "#fc3f1d"),
        StorePreset("М.Видео", "#e2001a"),
        StorePreset("Эльдорадо", "#ff7a00"),
        StorePreset("DNS", "#f4b400"),
        StorePreset("Ситилинк", "#e31e24"),

        // Строительство и дом
        StorePreset("Леруа Мерлен", "#007a33"),
        StorePreset("Петрович", "#e2001a"),
        StorePreset("Максидом", "#0080c8"),

        // Одежда и обувь
        StorePreset("Спортмастер", "#e30613"),
        StorePreset("Декатлон", "#0082c3"),
        StorePreset("Gloria Jeans", "#1d1d1b"),

        // Аптеки и здоровье
        StorePreset("Аптека Ру", "#00a651"),
        StorePreset("Ригла", "#00b3e6"),
        StorePreset("Здравсити", "#00a3ad"),
        StorePreset("Аптека 36.6", "#1e88e5"),

        // АЗС и транспорт
        StorePreset("Лукойл", "#e21a1a"),
        StorePreset("Газпромнефть", "#0056a3"),
        StorePreset("Татнефть", "#1f9d55"),

        // Развлечения и прочее
        StorePreset("М.Кино", "#8b2fc9"),
        StorePreset("Синема Парк", "#c8102e"),
        StorePreset("Додо Пицца", "#ff6900"),
        StorePreset("Читай-город", "#f97316"),
        StorePreset("Тануки", "#b91c1c"),
    )

    private val ruCollator: Collator = Collator.getInstance(Locale.forLanguageTag("ru")).apply {
        strength = Collator.PRIMARY
    }

    /** Уникальные шаблоны, отсортированные по алфавиту (как в веб-версии). */
    val all: List<StorePreset> = run {
        val seen = mutableSetOf<String>()
        val unique = mutableListOf<StorePreset>()
        raw.forEach { p ->
            val key = alphaKey(p.name)
            if (p.name.isNotBlank() && seen.add(key)) {
                unique += p.copy(color = normalizeColor(p.color), format = normalizeFormat(p.format))
            }
        }
        unique.sortedWith { a, b ->
            val keyA = alphaKey(a.name)
            val keyB = alphaKey(b.name)
            // Как в веб-версии (localeCompare с русской локалью): сначала кириллица, затем латиница.
            val rankA = scriptRank(keyA)
            val rankB = scriptRank(keyB)
            if (rankA != rankB) {
                rankA.compareTo(rankB)
            } else {
                val byName = ruCollator.compare(keyA, keyB)
                if (byName != 0) byName else a.name.compareTo(b.name)
            }
        }
    }

    /** 0 — название начинается с кириллицы, 1 — с латиницы или цифры. */
    internal fun scriptRank(key: String): Int {
        val first = key.firstOrNull() ?: return 1
        return if (first in 'а'..'я' || first == 'ё') 0 else 1
    }

    /** Сравнение по алфавиту: «ё» приравниваем к «е», ведущие знаки не учитываем. */
    fun alphaKey(s: String): String =
        lowerRu(s).replace('ё', 'е').replace(Regex("^[^0-9a-zа-я]+"), "").trim()

    private val LEADING_SIGNS = Regex("^[^0-9a-zа-я]+")

    fun findByName(name: String): StorePreset? {
        val key = alphaKey(name)
        if (key.isEmpty()) return null
        return all.firstOrNull { alphaKey(it.name) == key }
            ?: all.firstOrNull { SmartSearch.matchesExact(it.name, name) }
    }

    /**
     * Фильтр для поля магазина: сначала названия, начинающиеся с введённого текста,
     * затем остальные вхождения. Понимает латиницу, похожие буквы и неверную раскладку
     * («ozon», «o3oh», «jpjy» находят «Ozon»). Пустой запрос возвращает весь список.
     */
    fun filter(text: String): List<StorePreset> {
        if (alphaKey(text).isEmpty()) return all
        val starts = mutableListOf<StorePreset>()
        val contains = mutableListOf<StorePreset>()
        all.forEach { preset ->
            if (SmartSearch.startsWith(preset.name, text)) starts += preset
            else if (SmartSearch.matches(preset.name, text)) contains += preset
        }
        return starts + contains
    }

    /**
     * Найденная часть названия для подсветки (индекс и длина в исходной строке) или null.
     * Сначала прямое сравнение с учётом замены «ё» → «е» и отброшенных ведущих знаков,
     * затем умный поиск (латиница, двойники букв, раскладка).
     */
    fun matchSpan(name: String, text: String): SmartSpan? {
        val q = alphaKey(text)
        if (q.isEmpty()) return null
        val lowered = lowerRu(name).replace('ё', 'е')
        val stripped = lowered.replace(LEADING_SIGNS, "")
        val prefix = lowered.length - stripped.length
        val idx = stripped.indexOf(q)
        if (idx >= 0) return SmartSpan(idx + prefix, q.length)
        return SmartSearch.span(name, text)
    }

    /**
     * Индекс начала совпавшей части названия (для подсветки) или null.
     * Учитывает замену «ё» → «е» и отброшенные ведущие знаки.
     */
    fun matchIndex(name: String, text: String): Int? = matchSpan(name, text)?.start
}
