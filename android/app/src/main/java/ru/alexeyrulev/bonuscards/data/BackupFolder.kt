package ru.alexeyrulev.bonuscards.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Автобэкап в выбранную пользователем папку через SAF (Storage Access Framework).
 * Папка выбирается один раз; копия сохраняется в файл `bonus-cards-backup-ГГГГ-ММ-ДД.json`.
 * При повторной записи в тот же день предыдущая версия сохраняется рядом в
 * `bonus-cards-backup-ГГГГ-ММ-ДД.prev.json`. Доступ только к выбранной папке,
 * без разрешений на хранилище и без интернета.
 */
object BackupFolder {
    private val DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE
    private val STAMP_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    fun backupFileName(date: LocalDate = LocalDate.now()): String =
        "bonus-cards-backup-${date.format(DATE_FORMAT)}.json"

    /** Предыдущая версия дневной копии (сохраняется перед перезаписью). */
    fun previousBackupFileName(date: LocalDate = LocalDate.now()): String =
        "bonus-cards-backup-${date.format(DATE_FORMAT)}.prev.json"

    fun currentStamp(now: LocalDateTime = LocalDateTime.now()): String = now.format(STAMP_FORMAT)

    fun folderLabel(treeUri: Uri): String {
        val docId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return "выбранная папка"
        }
        val tail = docId.substringAfterLast(':').ifBlank { docId }
        return tail.substringAfterLast('/').ifBlank { "выбранная папка" }
    }

    fun persistPermission(context: Context, treeUri: Uri): Boolean = try {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
        true
    } catch (_: Exception) {
        false
    }

    fun releasePermission(context: Context, treeUri: Uri) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(treeUri, flags)
        } catch (_: Exception) {
            // Разрешение уже не действует — ничего страшного.
        }
    }

    fun write(
        context: Context,
        treeUri: Uri,
        json: String,
        date: LocalDate = LocalDate.now(),
    ): Boolean {
        return try {
            val resolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val name = backupFileName(date)
            val prevName = previousBackupFileName(date)
            val found = mutableMapOf<String, Uri>()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val childName = cursor.getString(1)
                    if (childName == name || childName == prevName) {
                        found[childName] = DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            cursor.getString(0),
                        )
                    }
                }
            }
            val existing = found[name]
            if (existing != null) {
                // Перед перезаписью дневного файла сохраняем его предыдущую версию.
                // Если прочитать или записать копию не удалось — не трогаем хорошую копию.
                val previousBytes = try {
                    resolver.openInputStream(existing)?.use { it.readBytes() }
                } catch (_: Exception) {
                    null
                } ?: return false
                val prevTarget = found[prevName]
                    ?: DocumentsContract.createDocument(resolver, parentUri, "application/json", prevName)
                    ?: return false
                if (!writeBytes(resolver, prevTarget, previousBytes)) return false
            }
            val target = existing
                ?: DocumentsContract.createDocument(resolver, parentUri, "application/json", name)
                ?: return false
            writeBytes(resolver, target, json.toByteArray(Charsets.UTF_8))
        } catch (_: Exception) {
            false
        }
    }

    private fun writeBytes(resolver: ContentResolver, target: Uri, bytes: ByteArray): Boolean {
        val wrote = try {
            resolver.openOutputStream(target, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
        if (wrote) return true
        // Некоторые провайдеры не поддерживают "wt" — пишем в обычном режиме.
        return try {
            resolver.openOutputStream(target, "w")?.use { out ->
                out.write(bytes)
                out.flush()
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    /** Запись в фоне; [onDone] вызывается уже в главном потоке. Записи идут строго по очереди. */
    fun writeAsync(
        context: Context,
        treeUri: Uri,
        json: String,
        onDone: (Boolean, String) -> Unit,
    ) {
        val appContext = context.applicationContext
        val fileName = backupFileName()
        val main = Handler(Looper.getMainLooper())
        writeExecutor.execute {
            val ok = write(appContext, treeUri, json)
            main.post { onDone(ok, fileName) }
        }
    }

    private val writeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
}
