package ru.alexeyrulev.bonuscards.data

import android.content.Context
import ru.alexeyrulev.bonuscards.core.Card
import ru.alexeyrulev.bonuscards.core.CardCodec
import ru.alexeyrulev.bonuscards.core.StorageDecodeResult
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Результат загрузки хранилища: карты, признак повреждения и копия исходных данных. */
data class StorageLoadResult(
    val cards: List<Card> = emptyList(),
    val corrupt: Boolean = false,
    val invalidCount: Int = 0,
    val backupName: String? = null,
)

/** Локальное хранилище: один JSON-файл во внутренней памяти приложения. */
class CardStorage(private val file: File) {
    constructor(context: Context) : this(File(context.filesDir, "cards.json"))

    fun load(): StorageLoadResult {
        val bak = File(file.parentFile, file.name + ".bak")
        // Если при прошлой записи процесс прервался между переносами файлов — читаем .bak.
        val source = if (!file.exists() && bak.exists()) bak else file
        if (!source.exists()) return StorageLoadResult()
        val text = try {
            source.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            return StorageLoadResult(corrupt = true)
        }
        return when (val decoded = CardCodec.decodeStorage(text)) {
            is StorageDecodeResult.Ok -> {
                if (decoded.invalidCount > 0) {
                    val backupName = preserveCopy(source, "invalid")
                    StorageLoadResult(
                        cards = decoded.cards,
                        invalidCount = decoded.invalidCount,
                        backupName = backupName,
                    )
                } else {
                    StorageLoadResult(cards = decoded.cards)
                }
            }
            is StorageDecodeResult.Corrupt -> StorageLoadResult(
                cards = emptyList(),
                corrupt = true,
                backupName = preserveCopy(source, "corrupt"),
            )
        }
    }

    fun save(cards: List<Card>): Boolean {
        return try {
            val text = CardCodec.encodeStorage(cards)
            val dir = file.parentFile
            dir?.mkdirs()
            val tmp = File(dir, file.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            val ok = replaceFile(tmp, file)
            if (!ok) tmp.delete()
            ok
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Замена файла без удаления старого до успешной записи нового.
     * Сначала пробуем атомарный rename поверх существующего файла; если файловая система
     * этого не позволяет — убираем старый файл в .bak, ставим новый и возвращаем .bak при ошибке.
     */
    private fun replaceFile(tmp: File, target: File): Boolean {
        try {
            Files.move(
                tmp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
            return true
        } catch (_: AtomicMoveNotSupportedException) {
            // Попробуем обычный перенос с заменой ниже.
        } catch (_: Exception) {
            // Переходим к запасным способам.
        }
        try {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            return true
        } catch (_: Exception) {
            // Переходим к запасному варианту без удаления старого файла.
        }

        val dir = target.parentFile
        val bak = File(dir, target.name + ".bak")
        if (target.exists()) {
            try {
                Files.move(target.toPath(), bak.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                return false
            }
            if (tmp.renameTo(target)) {
                try {
                    Files.deleteIfExists(bak.toPath())
                } catch (_: Exception) {
                    // Старая копия останется рядом — не страшно.
                }
                return true
            }
            try {
                Files.move(bak.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                // Не удалось вернуть старый файл — он остался в .bak и будет прочитан при загрузке.
            }
            return false
        }
        if (tmp.renameTo(target)) return true
        return try {
            tmp.copyTo(target, overwrite = false)
            tmp.delete()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Сохраняет точную копию исходного файла рядом, чтобы невалидные данные не пропали. */
    private fun preserveCopy(source: File, kind: String): String? {
        val dir = source.parentFile ?: return null
        return try {
            val stamp = LocalDateTime.now().format(COPY_STAMP)
            var target = File(dir, "${file.nameWithoutExtension}.$kind-$stamp.json")
            var index = 1
            while (target.exists()) {
                target = File(dir, "${file.nameWithoutExtension}.$kind-$stamp-${index++}.json")
            }
            source.copyTo(target, overwrite = false)
            target.name
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        val COPY_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    }
}
