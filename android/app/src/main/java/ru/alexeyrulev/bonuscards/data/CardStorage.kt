package ru.alexeyrulev.bonuscards.data

import android.content.Context
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.CardCodec
import java.io.File

/** Локальное хранилище: один JSON-файл во внутренней памяти приложения. */
class CardStorage(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "cards.json"))

    fun load(): List<Card> = try {
        if (!file.exists()) emptyList() else CardCodec.decodeStorage(file.readText(Charsets.UTF_8))
    } catch (e: Exception) {
        emptyList()
    }

    fun save(cards: List<Card>): Boolean {
        return try {
            val text = CardCodec.encodeStorage(cards)
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            // На Linux/Android rename поверх существующего файла атомарен; если прошивка не даёт
            // перезаписать — удаляем старый файл и пробуем ещё раз, в крайнем случае пишем напрямую.
            if (!tmp.renameTo(file)) {
                if (file.exists()) file.delete()
                if (!tmp.renameTo(file)) {
                    file.writeText(text, Charsets.UTF_8)
                    tmp.delete()
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
