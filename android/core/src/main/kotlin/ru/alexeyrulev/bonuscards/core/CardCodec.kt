package ru.alexeyrulev.bonuscards.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

data class ImportedCard(
    val name: String,
    val number: String,
    val format: String?,
    val note: String?,
    val color: String?,
    val fav: Boolean,
)

sealed interface ImportParseResult {
    data class Ok(val candidates: List<ImportedCard>, val skipped: Int) : ImportParseResult
    data class Error(val message: String) : ImportParseResult
}

data class MergeImportResult(val cards: List<Card>, val added: Int, val skipped: Int)

/**
 * Результат чтения хранилища. Пустое хранилище — это [Ok] с пустым списком,
 * а нечитаемый файл или JSON без списка карт — [Corrupt]. Отдельные невалидные
 * карты не теряются молча: они считаются в [Ok.invalidCount].
 */
sealed interface StorageDecodeResult {
    data class Ok(val cards: List<Card>, val invalidCount: Int = 0) : StorageDecodeResult
    data class Corrupt(val raw: String? = null) : StorageDecodeResult
}

/**
 * Хранение, экспорт и импорт карт.
 * Формат экспорта полностью совместим с веб-версией (bonus-cards JSON, version 1),
 * поэтому резервные копии переносятся между сайтом и приложением в обе стороны.
 */
object CardCodec {
    private val prettyJson = Json { prettyPrint = true }

    private fun backupObject(cards: List<Card>, exportedAt: String): JsonObject = buildJsonObject {
        put("app", APP_ID)
        put("version", SCHEMA_VERSION)
        put("exportedAt", exportedAt)
        put("cards", buildJsonArray {
            cards.forEach { add(cardToJson(it, includeMeta = false)) }
        })
    }

    /** Внутренний файл хранилища приложения (с id и датами). */
    fun encodeStorage(cards: List<Card>): String {
        val obj = buildJsonObject {
            put("app", APP_ID)
            put("version", SCHEMA_VERSION)
            put("cards", buildJsonArray {
                cards.forEach { add(cardToJson(it, includeMeta = true)) }
            })
        }
        return obj.toString()
    }

    fun decodeStorage(text: String): StorageDecodeResult {
        val root = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            return StorageDecodeResult.Corrupt(text)
        }
        val array: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> root["cards"] as? JsonArray ?: return StorageDecodeResult.Corrupt(text)
            else -> return StorageDecodeResult.Corrupt(text)
        }
        val now = System.currentTimeMillis()
        val cards = mutableListOf<Card>()
        var invalidCount = 0
        array.forEach { element ->
            val obj = element as? JsonObject
            if (obj == null) {
                invalidCount++
                return@forEach
            }
            val id = obj.stringValue("id")?.takeIf { it.isNotEmpty() }
            val name = (obj.stringValue("name") ?: "").trim()
            val number = cleanNumber(obj.stringValue("number"))
            if (id == null || name.isEmpty() || number.isEmpty()) {
                invalidCount++
                return@forEach
            }
            cards += normalizeStoredCard(
                Card(
                    id = id,
                    name = name,
                    number = number,
                    format = obj.stringValue("format") ?: "auto",
                    note = obj.stringValue("note") ?: "",
                    color = obj.stringValue("color") ?: "",
                    fav = obj.boolValue("fav"),
                    createdAt = obj.longValue("createdAt"),
                    updatedAt = obj.longValue("updatedAt"),
                ),
                now = now,
            )
        }
        return StorageDecodeResult.Ok(cards, invalidCount)
    }

    /** Экспорт: поля и порядок как в веб-версии, без служебных id/дат. */
    fun encodeBackup(cards: List<Card>, exportedAt: String): String =
        prettyJson.encodeToString(JsonElement.serializer(), backupObject(cards, exportedAt))

    /** Та же резервная копия, но без отступов — компактнее для QR-переноса. */
    fun encodeBackupCompact(cards: List<Card>, exportedAt: String): String =
        backupObject(cards, exportedAt).toString()

    /** Разбор файла резервной копии: поддерживает и {cards:[…]}, и простой массив. */
    fun parseImport(text: String): ImportParseResult {
        if (text.isBlank()) return ImportParseResult.Error("Файл пустой")
        val root = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            return ImportParseResult.Error("Файл повреждён: это не резервная копия")
        }
        val incoming: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> root["cards"] as? JsonArray
                ?: return ImportParseResult.Error("В файле нет списка карт")
            else -> return ImportParseResult.Error("В файле нет списка карт")
        }
        var skipped = 0
        val candidates = mutableListOf<ImportedCard>()
        incoming.forEach { element ->
            val obj = element as? JsonObject
            if (obj == null) {
                skipped++
                return@forEach
            }
            val name = (obj.stringValue("name") ?: "").trim().take(MAX_NAME_LENGTH)
            val number = cleanNumber(obj.stringValue("number")).take(MAX_NUMBER_LENGTH)
            if (name.isEmpty() || number.isEmpty()) {
                skipped++
                return@forEach
            }
            candidates += ImportedCard(
                name = name,
                number = number,
                format = obj.stringValue("format"),
                note = obj.stringValue("note"),
                color = obj.stringValue("color"),
                fav = obj.boolValue("fav"),
            )
        }
        return ImportParseResult.Ok(candidates, skipped)
    }

    /** Добавляет карты из резервной копии, пропуская дубликаты (название + номер). */
    fun mergeImported(
        existing: List<Card>,
        candidates: List<ImportedCard>,
        now: Long,
        idGen: () -> String = { generateCardId(now) },
    ): MergeImportResult {
        val keys = existing.mapTo(mutableSetOf()) { importKey(it.name, it.number) }
        val result = existing.toMutableList()
        var added = 0
        var skipped = 0
        candidates.forEach { incoming ->
            val key = importKey(incoming.name, incoming.number)
            if (!keys.add(key)) {
                skipped++
                return@forEach
            }
            val card = normalizeStoredCard(
                Card(
                    id = idGen(),
                    name = incoming.name,
                    number = incoming.number,
                    format = incoming.format ?: "auto",
                    note = incoming.note ?: "",
                    color = incoming.color ?: "",
                    fav = incoming.fav,
                    createdAt = now,
                    updatedAt = now,
                ),
                now = now,
            )
            result += card
            added++
        }
        return MergeImportResult(result, added, skipped)
    }

    fun importMessage(added: Int, skipped: Int): String {
        val parts = mutableListOf<String>()
        if (added > 0) parts += "добавлено: $added"
        if (skipped > 0) parts += "пропущено: $skipped"
        return if (parts.isNotEmpty()) "Импорт: " + parts.joinToString(", ") else "В файле не оказалось карт"
    }

    fun createCard(draft: CardDraft, now: Long, id: String): Card = normalizeStoredCard(
        Card(
            id = id,
            name = normalizeName(draft.name),
            number = cleanNumber(draft.number).take(MAX_NUMBER_LENGTH),
            format = normalizeFormat(draft.format),
            note = normalizeNote(draft.note),
            color = normalizeColor(draft.color),
            fav = draft.fav,
            createdAt = now,
            updatedAt = now,
        ),
        now = now,
    )

    /** Карта с тем же номером (для предупреждения о дубликате); сама редактируемая карта не считается. */
    fun findDuplicateByNumber(cards: List<Card>, number: String, excludeId: String? = null): Card? =
        ru.alexeyrulev.bonuscards.core.findDuplicateByNumber(cards, number, excludeId)

    /** Редактирование: цвет и избранное сохраняются как у исходной карты (форма их скрывает). */
    fun updateCard(existing: Card, draft: CardDraft, now: Long): Card = existing.copy(
        name = normalizeName(draft.name),
        number = cleanNumber(draft.number).take(MAX_NUMBER_LENGTH),
        format = normalizeFormat(draft.format),
        note = normalizeNote(draft.note),
        updatedAt = now,
    )

    fun generateCardId(now: Long = System.currentTimeMillis(), randomSuffix: String? = null): String {
        val suffix = randomSuffix ?: run {
            val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
            (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
        }
        return "c" + now.toString(36) + suffix
    }

    private fun importKey(name: String, number: String): String =
        lowerRu(name.trim()) + "|" + number.trim()

    private fun cardToJson(card: Card, includeMeta: Boolean): JsonObject = buildJsonObject {
        if (includeMeta) put("id", card.id)
        put("name", card.name)
        put("number", card.number)
        put("format", card.format)
        put("note", card.note)
        put("color", card.color)
        put("fav", card.fav)
        if (includeMeta) {
            put("createdAt", card.createdAt)
            put("updatedAt", card.updatedAt)
        }
    }

    private fun JsonObject.valueOrNull(key: String): JsonPrimitive? {
        val element = this[key] ?: return null
        if (element is JsonNull) return null
        return element as? JsonPrimitive
    }

    private fun JsonObject.stringValue(key: String): String? = valueOrNull(key)?.content

    private fun JsonObject.longValue(key: String): Long = stringValue(key)?.toLongOrNull() ?: 0L

    private fun JsonObject.boolValue(key: String): Boolean {
        val primitive = valueOrNull(key) ?: return false
        primitive.booleanOrNull?.let { return it }
        return primitive.content.equals("true", ignoreCase = true) || primitive.content == "1"
    }
}

enum class FormField { NAME, NUMBER }

sealed interface DraftValidation {
    data class Ok(val resolved: ResolveResult.Ok?) : DraftValidation
    data class Error(val field: FormField, val message: String, val resolved: ResolveResult.Error?) : DraftValidation
}

/** Проверка формы: порядок ошибок как в веб-версии — сначала название, потом номер. */
fun validateDraft(rawName: String, rawNumber: String, format: String): DraftValidation {
    val name = normalizeName(rawName)
    val resolved = BarcodeResolver.resolve(rawNumber, format)
    if (name.isEmpty()) {
        return DraftValidation.Error(
            FormField.NAME,
            "Укажите название магазина",
            resolved as? ResolveResult.Error,
        )
    }
    if (resolved is ResolveResult.Error) {
        return DraftValidation.Error(FormField.NUMBER, resolved.message, resolved)
    }
    return DraftValidation.Ok(resolved as ResolveResult.Ok)
}
