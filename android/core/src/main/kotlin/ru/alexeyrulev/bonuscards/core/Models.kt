package ru.alexeyrulev.bonuscards.core

import java.util.Locale
import kotlin.math.abs

const val APP_ID = "bonus-cards"
const val SCHEMA_VERSION = 1
const val MAX_NAME_LENGTH = 40
const val MAX_NUMBER_LENGTH = 64
const val MAX_NOTE_LENGTH = 80

data class CardColor(val name: String, val value: String)

val CARD_COLORS: List<CardColor> = listOf(
    CardColor("Фиолетовый", "#6d5efc"),
    CardColor("Синий", "#2563eb"),
    CardColor("Зелёный", "#16a34a"),
    CardColor("Красный", "#dc2626"),
    CardColor("Оранжевый", "#ea580c"),
    CardColor("Розовый", "#db2777"),
    CardColor("Бирюзовый", "#0d9488"),
    CardColor("Графит", "#334155"),
    CardColor("Золотой", "#b45309"),
)

val DEFAULT_COLOR: String = CARD_COLORS.first().value

/** Форматы, которые хранятся в карте. Совпадают с форматами веб-версии. */
val CARD_FORMATS: List<String> = listOf("auto", "CODE128", "EAN13", "EAN8", "UPC", "CODE39", "ITF14", "QR")

val FORMAT_NAMES: Map<String, String> = mapOf(
    "CODE128" to "Code 128",
    "EAN13" to "EAN-13",
    "EAN8" to "EAN-8",
    "UPC" to "UPC-A",
    "UPC-E" to "UPC-E",
    "CODE39" to "Code 39",
    "ITF14" to "ITF-14",
    "QR" to "QR-код",
)

val FORMAT_HINTS: Map<String, String> = mapOf(
    "CODE128" to "Подойдёт любой номер: цифры, латинские буквы, знаки.",
    "EAN13" to "Нужны 13 цифр с верной контрольной или ровно 12 — контрольная добавится сама.",
    "EAN8" to "Нужны 8 цифр с верной контрольной или ровно 7 — контрольная добавится сама.",
    "UPC" to "Нужны 12 цифр с верной контрольной, ровно 11 или 6 для сокращённого UPC-E.",
    "CODE39" to "Цифры, заглавные латинские буквы и знаки - . $ / + %.",
    "ITF14" to "Нужны 14 цифр с верной контрольной или ровно 13 — контрольная добавится сама.",
    "QR" to "Подойдёт любой текст или ссылка. Если в штрихкоде магазина зашит URL — вставьте его сюда.",
)

val FORMAT_OPTIONS: List<String> = CARD_FORMATS

fun formatOptionLabel(format: String): String = when (format) {
    "auto" -> "Авто (определить по номеру)"
    "CODE128" -> "Code 128 — универсальный"
    "EAN13" -> "EAN-13"
    "EAN8" -> "EAN-8"
    "UPC" -> "UPC-A (или UPC-E)"
    "CODE39" -> "Code 39"
    "ITF14" -> "ITF-14"
    "QR" -> "QR-код"
    else -> format
}

/** Отображаемое имя формата с учётом сокращённого UPC-E (6 цифр). */
fun formatDisplayName(format: String, value: String = ""): String = when {
    format == "UPC" && value.length == 6 -> "UPC-E"
    else -> FORMAT_NAMES[format] ?: format
}

data class Card(
    val id: String,
    val name: String,
    val number: String,
    val format: String = "auto",
    val note: String = "",
    val color: String = DEFAULT_COLOR,
    val fav: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class CardDraft(
    val name: String,
    val number: String,
    val format: String = "auto",
    val note: String = "",
    val color: String = DEFAULT_COLOR,
    val fav: Boolean = false,
)

enum class CardFilter { ALL, FAV, OTHER }

private val ZERO_WIDTH = Regex("[\\u200B-\\u200D\\uFEFF\\u2060]")
private val WHITESPACE = Regex("[\\s\\u00A0]+")
private val HEX_COLOR = Regex("^#[0-9a-fA-F]{6}$")

/** Убирает невидимые символы и лишние пробелы, как в веб-версии. */
fun cleanNumber(raw: String?): String =
    (raw ?: "")
        .replace(ZERO_WIDTH, "")
        .replace('\u00A0', ' ')
        .replace(WHITESPACE, " ")
        .trim()

private val GS1_PREFIX = Regex("^\\][A-Z]\\d")

/**
 * Номер/код, распознанный сканером: отрезает служебный GS1-префикс (например, `]C1`)
 * и лишние пробелы, как это делает сканер формы.
 */
fun cleanScannedCode(raw: String?): String = cleanNumber((raw ?: "").replace(GS1_PREFIX, ""))

fun normalizeFormat(raw: String?): String = if (raw != null && raw in CARD_FORMATS) raw else "auto"

fun normalizeColor(raw: String?): String = if (raw != null && HEX_COLOR.matches(raw)) raw else DEFAULT_COLOR

fun normalizeName(raw: String?): String =
    (raw ?: "").trim().replace(WHITESPACE, " ").take(MAX_NAME_LENGTH)

fun normalizeNote(raw: String?): String =
    (raw ?: "").trim().replace(WHITESPACE, " ").take(MAX_NOTE_LENGTH)

/** Нормализация карты при импорте/загрузке: пробелы в имени и заметке не схлопываются. */
fun normalizeStoredCard(card: Card, now: Long = System.currentTimeMillis()): Card = card.copy(
    name = card.name.trim().take(MAX_NAME_LENGTH),
    number = cleanNumber(card.number).take(MAX_NUMBER_LENGTH),
    format = normalizeFormat(card.format),
    note = card.note.trim().take(MAX_NOTE_LENGTH),
    color = normalizeColor(card.color),
    createdAt = if (card.createdAt != 0L) card.createdAt else now,
)

fun Card.toDraft(): CardDraft = CardDraft(
    name = name,
    number = number,
    format = format,
    note = note,
    color = color,
    fav = fav,
)

fun plural(n: Int, one: String, few: String, many: String): String {
    val absN = abs(n) % 100
    val n1 = absN % 10
    if (absN in 11..19) return many
    if (n1 in 2..4) return few
    if (n1 == 1) return one
    return many
}

fun cardsCountText(total: Int): String = "$total ${plural(total, "карта", "карты", "карт")}"

fun subtitleText(total: Int, favorites: Int): String =
    if (total == 0) "Офлайн-карман для всех карт"
    else "${cardsCountText(total)} · $favorites в избранном"

fun favoritesFilterLabel(count: Int): String =
    if (count > 0) "★ Избранное · $count" else "★ Избранное"

fun menuStatsText(total: Int, favorites: Int): String {
    if (total == 0) return "Карт пока нет — добавьте первую, и она заработает без интернета."
    val fav = if (favorites > 0) ", $favorites в избранном" else ""
    return "В кармане: ${cardsCountText(total)}$fav. Всё хранится только на этом устройстве."
}

fun exportEmptyMessage(): String = "Список карт пуст — экспортировать нечего"

/** Длинные последовательности цифр — группами, как на штрихкоде (как в веб-версии). */
fun formatNumberDots(s: String): String {
    val compact = s.replace(Regex("\\s+"), "")
    val digitsOnly = compact.isNotEmpty() && compact.all { it in '0'..'9' }
    if (digitsOnly) {
        if (compact.length == 13) return compact[0] + " " + compact.substring(1, 7) + " " + compact.substring(7)
        if (compact.length == 12) return compact.substring(0, 6) + " " + compact.substring(6)
        if (compact.length >= 8) return compact.chunked(4).joinToString(" ")
    }
    return s
}

/** Аналог toLowerCase() из JS: локаль не зависит от настроек телефона. */
fun lowerRu(s: String): String = s.lowercase(Locale.ROOT)

/**
 * Поиск по картам: название, номер, заметка. Логика перенесена из matchesFilter.
 * Текст (название и заметка) ищется ещё и через SmartSearch — без учёта раскладки,
 * алфавита и похожих букв (например, «ozon» и «jpjy» находят «Озон»).
 */
fun cardMatches(card: Card, query: String, filter: CardFilter): Boolean {
    if (filter == CardFilter.FAV && !card.fav) return false
    if (filter == CardFilter.OTHER && card.fav) return false
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return true
    val q = lowerRu(trimmed).replace('ё', 'е')
    val hay = lowerRu(card.name + " " + card.number + " " + card.note).replace('ё', 'е')
    val digitsQ = q.replace(Regex("[\\s\\-()]"), "")
    val digitsHay = lowerRu(card.number.replace(Regex("[\\s\\-()]"), ""))
    if (hay.contains(q)) return true
    if (digitsQ.isNotEmpty() && digitsHay.contains(digitsQ)) return true
    val text = card.name + " " + card.note
    if (SmartSearch.matches(text, trimmed)) return true
    return q.split(Regex("\\s+")).filter { it.isNotEmpty() }.all { word ->
        hay.contains(word) ||
            digitsHay.contains(word.replace(Regex("[\\s\\-()]"), "")) ||
            SmartSearch.matches(text, word)
    }
}

/**
 * Ищет карту с таким же номером (с точностью до пробелов и знаков-разделителей),
 * чтобы предупредить о дубликате. Саму карту ищет [CardCodec.findDuplicateByNumber].
 */
fun findDuplicateByNumber(cards: List<Card>, number: String, excludeId: String? = null): Card? {
    val key = numberKey(number)
    if (key.isEmpty()) return null
    return cards.firstOrNull { it.id != excludeId && numberKey(it.number) == key }
}

/** Сообщение-предупреждение о дубликате номера (с сохранением не мешает). */
fun duplicateNumberWarning(card: Card): String =
    "Карта с таким номером уже есть: «${card.name}». При желании измените номер или название."

private fun numberKey(number: String): String = cleanNumber(number).filter { it.isLetterOrDigit() }.lowercase(Locale.ROOT)

private val ruCollator: java.text.Collator = java.text.Collator.getInstance(Locale.forLanguageTag("ru")).apply {
    strength = java.text.Collator.PRIMARY
}

/**
 * Сортировка списка карт.
 * - [CardSort.ALPHA] — избранные сверху, затем по названию по-русски (как на сайте);
 * - [CardSort.RECENT] — избранные сверху, затем по дате добавления (новые выше);
 * - [CardSort.FREQUENT] — по частоте открытия (часто используемые наверху), при равенстве —
 *   избранные и по названию.
 */
fun sortCardsForDisplay(
    cards: List<Card>,
    sort: CardSort = CardSort.ALPHA,
    openCounts: Map<String, Int> = emptyMap(),
): List<Card> = when (sort) {
    CardSort.ALPHA -> cards.sortedWith { a, b ->
        if (a.fav != b.fav) return@sortedWith if (a.fav) -1 else 1
        compareCardNames(a, b)
    }
    CardSort.RECENT -> cards.sortedWith { a, b ->
        if (a.fav != b.fav) return@sortedWith if (a.fav) -1 else 1
        val byDate = b.createdAt.compareTo(a.createdAt)
        if (byDate != 0) byDate else compareCardNames(a, b)
    }
    CardSort.FREQUENT -> cards.sortedWith { a, b ->
        val countA = openCounts[a.id] ?: 0
        val countB = openCounts[b.id] ?: 0
        if (countA != countB) return@sortedWith countB.compareTo(countA)
        if (a.fav != b.fav) return@sortedWith if (a.fav) -1 else 1
        compareCardNames(a, b)
    }
}

private fun compareCardNames(a: Card, b: Card): Int {
    val an = lowerRu(a.name).replace('ё', 'е')
    val bn = lowerRu(b.name).replace('ё', 'е')
    // Как localeCompare('ru') в веб-версии: кириллица идёт раньше латиницы.
    val rankA = if (an.firstOrNull() in 'а'..'я' || an.firstOrNull() == 'ё') 0 else 1
    val rankB = if (bn.firstOrNull() in 'а'..'я' || bn.firstOrNull() == 'ё') 0 else 1
    if (rankA != rankB) return rankA.compareTo(rankB)
    val byName = ruCollator.compare(an, bn)
    return if (byName != 0) byName else a.name.compareTo(b.name)
}
