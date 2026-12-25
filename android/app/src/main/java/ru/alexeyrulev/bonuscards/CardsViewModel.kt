package ru.alexeyrulev.bonuscards

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.CardCodec
import ru.alexeyrulev.bonuscards.core.CardDraft
import ru.alexeyrulev.bonuscards.core.CardFilter
import ru.alexeyrulev.bonuscards.core.ImportParseResult
import ru.alexeyrulev.bonuscards.core.cardMatches
import ru.alexeyrulev.bonuscards.core.sortCardsForDisplay
import ru.alexeyrulev.bonuscards.data.CardStorage
import java.time.Instant

data class ImportOutcome(val saved: Boolean, val message: String)

class CardsViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = CardStorage(app)

    var cards: List<Card> by mutableStateOf(emptyList())
        private set

    var query: String by mutableStateOf("")
    var filter: CardFilter by mutableStateOf(CardFilter.ALL)

    private var loaded = false

    init {
        load()
    }

    fun load() {
        if (loaded) return
        loaded = true
        cards = storage.load()
        normalizeFilter()
    }

    val favoritesCount: Int get() = cards.count { it.fav }

    /** С учётом правила веб-версии: если избранных нет, «Прочие» превращаются в «Все». */
    val effectiveFilter: CardFilter
        get() = if (filter == CardFilter.OTHER && favoritesCount == 0) CardFilter.ALL else filter

    fun visibleCards(): List<Card> {
        val activeFilter = effectiveFilter
        return sortCardsForDisplay(cards.filter { cardMatches(it, query, activeFilter) })
    }

    fun addCard(draft: CardDraft): Boolean {
        val now = System.currentTimeMillis()
        val card = CardCodec.createCard(draft, now, CardCodec.generateCardId(now))
        val next = cards + card
        if (!storage.save(next)) return false
        cards = next
        return true
    }

    fun updateCard(id: String, draft: CardDraft): Boolean {
        val existing = cards.firstOrNull { it.id == id } ?: return false
        val updated = CardCodec.updateCard(existing, draft, System.currentTimeMillis())
        val next = cards.map { if (it.id == id) updated else it }
        if (!storage.save(next)) return false
        cards = next
        return true
    }

    fun deleteCard(id: String): Boolean {
        val next = cards.filterNot { it.id == id }
        if (next.size == cards.size) return true
        if (!storage.save(next)) return false
        cards = next
        normalizeFilter()
        return true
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
        val next = cards + card
        if (!storage.save(next)) return false
        cards = next
        return true
    }

    fun toggleFav(id: String): Boolean {
        val next = cards.map { if (it.id == id) it.copy(fav = !it.fav) else it }
        if (!storage.save(next)) return false
        cards = next
        normalizeFilter()
        return true
    }

    /** null — экспортировать нечего. */
    fun exportJson(): String? {
        if (cards.isEmpty()) return null
        return CardCodec.encodeBackup(cards, Instant.now().toString())
    }

    fun importBackup(text: String): ImportOutcome {
        return when (val parsed = CardCodec.parseImport(text)) {
            is ImportParseResult.Error -> ImportOutcome(saved = false, message = parsed.message)
            is ImportParseResult.Ok -> {
                val now = System.currentTimeMillis()
                val merged = CardCodec.mergeImported(cards, parsed.candidates, now) {
                    CardCodec.generateCardId(now)
                }
                if (merged.added > 0) {
                    if (!storage.save(merged.cards)) {
                        return ImportOutcome(saved = false, message = "Не удалось сохранить: проверьте свободное место")
                    }
                    cards = merged.cards
                    normalizeFilter()
                }
                val totalSkipped = parsed.skipped + merged.skipped
                ImportOutcome(
                    saved = merged.added > 0,
                    message = CardCodec.importMessage(merged.added, totalSkipped),
                )
            }
        }
    }

    private fun normalizeFilter() {
        if (filter == CardFilter.OTHER && cards.none { it.fav }) filter = CardFilter.ALL
    }
}
