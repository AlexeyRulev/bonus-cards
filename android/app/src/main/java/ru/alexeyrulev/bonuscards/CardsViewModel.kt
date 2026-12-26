package ru.alexeyrulev.bonuscards

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.CardCodec
import ru.alexeyrulev.bonuscards.core.CardDraft
import ru.alexeyrulev.bonuscards.core.CardFilter
import ru.alexeyrulev.bonuscards.core.CardSort
import ru.alexeyrulev.bonuscards.core.ImportParseResult
import ru.alexeyrulev.bonuscards.core.ThemeMode
import ru.alexeyrulev.bonuscards.core.cardMatches
import ru.alexeyrulev.bonuscards.core.sortCardsForDisplay
import ru.alexeyrulev.bonuscards.data.AppSettings
import ru.alexeyrulev.bonuscards.data.BackupFolder
import ru.alexeyrulev.bonuscards.data.CardStorage
import ru.alexeyrulev.bonuscards.data.StorageLoadResult
import java.time.Instant

data class ImportOutcome(val saved: Boolean, val message: String)

class CardsViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = CardStorage(app)
    private val settings = AppSettings(app)

    var cards: List<Card> by mutableStateOf(emptyList())
        private set

    var query: String by mutableStateOf("")
    var filter: CardFilter by mutableStateOf(CardFilter.ALL)

    var themeMode: ThemeMode by mutableStateOf(settings.themeMode)
        private set

    var sort: CardSort by mutableStateOf(settings.sort)
        private set

    private var openCounts: Map<String, Int> by mutableStateOf(settings.openCounts())

    /** Выбранная папка автобэкапа (SAF) или null, если автобэкап не включён. */
    var backupTreeUri: String? by mutableStateOf(settings.backupTreeUri)
        private set

    var backupLastSaved: String? by mutableStateOf(settings.lastBackupAt)
        private set

    /** Сообщение после импорта из системного меню «Поделиться» — показывается тостом. */
    var shareNotice: String? by mutableStateOf(null)

    /** Сообщение о проблеме с хранилищем при запуске (показывается на главном экране). */
    var storageNotice: String? by mutableStateOf(null)
        private set

    /** Хранилище повреждено: сохранение и автобэкап остановлены, чтобы не потерять данные. */
    var storageBlocked: Boolean by mutableStateOf(false)
        private set

    private var loaded = false

    init {
        load()
    }

    fun load() {
        if (loaded) return
        loaded = true
        val result = storage.load()
        cards = result.cards
        storageBlocked = result.corrupt
        storageNotice = storageNoticeText(result)
        normalizeFilter()
    }

    private fun storageNoticeText(result: StorageLoadResult): String? {
        if (result.corrupt) {
            val copy = if (result.backupName != null) {
                " Копия исходных данных сохранена: «${result.backupName}»."
            } else {
                " Копию исходных данных сохранить не удалось."
            }
            return "Не удалось прочитать карты: файл хранилища повреждён.$copy " +
                "Сохранение и автобэкап остановлены, чтобы не потерять данные."
        }
        if (result.invalidCount > 0) {
            val copy = if (result.backupName != null) {
                " Исходный файл сохранён в копии «${result.backupName}»."
            } else {
                ""
            }
            return "Не удалось прочитать часть карт (${result.invalidCount}).$copy"
        }
        return null
    }

    val favoritesCount: Int get() = cards.count { it.fav }

    val backupFolderName: String? get() = backupTreeUri?.let { raw ->
        runCatching { BackupFolder.folderLabel(Uri.parse(raw)) }.getOrNull()
    }

    /** С учётом правила веб-версии: если избранных нет, «Прочие» превращаются в «Все». */
    val effectiveFilter: CardFilter
        get() = if (filter == CardFilter.OTHER && favoritesCount == 0) CardFilter.ALL else filter

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        settings.themeMode = mode
    }

    fun updateSort(value: CardSort) {
        sort = value
        settings.sort = value
    }

    /** Отметить открытие карты для сортировки «Частые». */
    fun recordCardOpened(id: String) {
        if (cards.none { it.id == id }) return
        openCounts = settings.incrementOpen(id)
    }

    fun visibleCards(): List<Card> {
        val activeFilter = effectiveFilter
        return sortCardsForDisplay(
            cards = cards.filter { cardMatches(it, query, activeFilter) },
            sort = sort,
            openCounts = openCounts,
        )
    }

    /** Сохраняет список, обновляет состояние и при включённом автобэкапе обновляет копию в папке. */
    private fun commit(next: List<Card>): Boolean {
        if (storageBlocked) return false
        if (!storage.save(next)) return false
        cards = next
        normalizeFilter()
        autoBackupIfEnabled()
        return true
    }

    fun addCard(draft: CardDraft): Boolean {
        val now = System.currentTimeMillis()
        val card = CardCodec.createCard(draft, now, CardCodec.generateCardId(now))
        return commit(cards + card)
    }

    fun updateCard(id: String, draft: CardDraft): Boolean {
        val existing = cards.firstOrNull { it.id == id } ?: return false
        val updated = CardCodec.updateCard(existing, draft, System.currentTimeMillis())
        return commit(cards.map { if (it.id == id) updated else it })
    }

    fun deleteCard(id: String): Boolean {
        val next = cards.filterNot { it.id == id }
        if (next.size == cards.size) return true
        return commit(next)
    }

    /** Удаляет карту и возвращает её копию (всё на месте — можно предложить «Вернуть»). */
    fun deleteCardReturning(id: String): Card? {
        val removed = cards.firstOrNull { it.id == id } ?: return null
        return if (deleteCard(id)) removed else null
    }

    /** Карта с тем же номером среди сохранённых (сама редактируемая карта не считается). */
    fun findDuplicateByNumber(number: String, excludeId: String? = null): Card? =
        ru.alexeyrulev.bonuscards.core.findDuplicateByNumber(cards, number, excludeId)

    /** Возвращает удалённую карту (кнопка «Вернуть»). Если она уже есть — считаем успехом. */
    fun restoreCard(card: Card): Boolean {
        if (cards.any { it.id == card.id }) return true
        return commit(cards + card)
    }

    fun toggleFav(id: String): Boolean {
        val exists = cards.any { it.id == id }
        if (!exists) return false
        return commit(cards.map { if (it.id == id) it.copy(fav = !it.fav) else it })
    }

    /** null — экспортировать нечего. */
    fun exportJson(): String? {
        if (cards.isEmpty()) return null
        return CardCodec.encodeBackup(cards, Instant.now().toString())
    }

    fun importBackup(text: String): ImportOutcome {
        if (storageBlocked) {
            return ImportOutcome(
                saved = false,
                message = "Хранилище повреждено — импорт остановлен, чтобы не перезаписать данные",
            )
        }
        return when (val parsed = CardCodec.parseImport(text)) {
            is ImportParseResult.Error -> ImportOutcome(saved = false, message = parsed.message)
            is ImportParseResult.Ok -> {
                val now = System.currentTimeMillis()
                val merged = CardCodec.mergeImported(cards, parsed.candidates, now) {
                    CardCodec.generateCardId(now)
                }
                if (merged.added > 0) {
                    if (!commit(merged.cards)) {
                        return ImportOutcome(saved = false, message = "Не удалось сохранить: проверьте свободное место")
                    }
                }
                val totalSkipped = parsed.skipped + merged.skipped
                ImportOutcome(
                    saved = merged.added > 0,
                    message = CardCodec.importMessage(merged.added, totalSkipped),
                )
            }
        }
    }

    /** Импорт текста, пришедшего из системного меню «Поделиться»; результат покажется тостом. */
    fun importShared(text: String) {
        shareNotice = importBackup(text).message
    }

    // ---------- Автобэкап в выбранную папку (SAF) ----------

    fun setBackupFolder(uri: Uri) {
        BackupFolder.persistPermission(getApplication(), uri)
        val raw = uri.toString()
        backupTreeUri = raw
        settings.backupTreeUri = raw
    }

    fun clearBackupFolder() {
        val raw = backupTreeUri
        if (raw != null) {
            runCatching { BackupFolder.releasePermission(getApplication(), Uri.parse(raw)) }
        }
        backupTreeUri = null
        settings.backupTreeUri = null
        settings.lastBackupAt = null
        backupLastSaved = null
    }

    /** Ручное сохранение копии в выбранную папку; сообщение приходит в главном потоке. */
    fun saveBackupNow(onResult: (String) -> Unit) {
        if (storageBlocked) {
            onResult("Хранилище повреждено — автобэкап остановлен, чтобы не перезаписать данные")
            return
        }
        val raw = backupTreeUri
        if (raw == null) {
            onResult("Сначала выберите папку для автобэкапа")
            return
        }
        if (cards.isEmpty()) {
            onResult("Список карт пуст — сохранять нечего")
            return
        }
        val json = CardCodec.encodeBackup(cards, Instant.now().toString())
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        if (uri == null) {
            onResult("Не удалось сохранить копию: папка недоступна")
            return
        }
        BackupFolder.writeAsync(getApplication(), uri, json) { ok, fileName ->
            if (ok) {
                val stamp = BackupFolder.currentStamp()
                settings.lastBackupAt = stamp
                backupLastSaved = stamp
                onResult("Копия сохранена: $fileName")
            } else {
                onResult("Не удалось сохранить копию — проверьте доступ к папке")
            }
        }
    }

    private fun autoBackupIfEnabled() {
        if (storageBlocked) return
        val raw = backupTreeUri ?: return
        if (cards.isEmpty()) return
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return
        val json = CardCodec.encodeBackup(cards, Instant.now().toString())
        BackupFolder.writeAsync(getApplication(), uri, json) { ok, _ ->
            if (ok) {
                val stamp = BackupFolder.currentStamp()
                settings.lastBackupAt = stamp
                backupLastSaved = stamp
            }
        }
    }

    private fun normalizeFilter() {
        if (filter == CardFilter.OTHER && cards.none { it.fav }) filter = CardFilter.ALL
    }
}
