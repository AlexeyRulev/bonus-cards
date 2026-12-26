package ru.alexeyrulev.bonuscards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream

sealed interface UriReadResult {
    data class Ok(val text: String) : UriReadResult
    data object TooLarge : UriReadResult
    data object Error : UriReadResult
}

internal fun readTextFromUri(context: Context, uri: Uri, maxBytes: Int): UriReadResult {
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return UriReadResult.TooLarge
                out.write(buffer, 0, read)
            }
            UriReadResult.Ok(out.toByteArray().toString(Charsets.UTF_8).trimStart('\uFEFF'))
        } ?: UriReadResult.Error
    } catch (_: Exception) {
        UriReadResult.Error
    }
}

internal fun writeTextToUri(context: Context, uri: Uri, text: String): Boolean {
    return try {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: return false
        stream.use {
            it.write(text.toByteArray(Charsets.UTF_8))
            it.flush()
        }
        true
    } catch (_: Exception) {
        false
    }
}

/**
 * Текст, пришедший в приложение из системного меню «Поделиться»: либо готовый JSON
 * в EXTRA_TEXT, либо файл .json в EXTRA_STREAM. Возвращает null, если это не «Поделиться».
 */
fun extractSharedText(context: Context, intent: Intent?): String? {
    if (intent?.action != Intent.ACTION_SEND) return null
    val direct = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
    if (!direct.isNullOrBlank()) return direct
    val stream: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        @Suppress("DEPRECATION")
        intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
    }
    if (stream != null) {
        val result = readTextFromUri(context, stream, 2 * 1024 * 1024)
        if (result is UriReadResult.Ok && result.text.isNotBlank()) return result.text
    }
    return null
}

/** Открывает системное меню «Поделиться» с текстом (офлайн, без своих сетевых запросов). */
fun shareText(context: Context, subject: String, text: String): Boolean {
    return try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, subject))
        true
    } catch (_: Exception) {
        false
    }
}

/** Копирует текст в системный буфер обмена (без разрешений). */
fun copyToClipboard(context: Context, label: String, text: String): Boolean {
    return try {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    } catch (_: Exception) {
        false
    }
}
