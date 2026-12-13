package lk.rupeepulse.app.ui.security

import android.content.Context
import android.net.Uri

fun writeTextFile(
    context: Context,
    uri: Uri,
    text: String,
) {
    context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(text.toByteArray(Charsets.UTF_8))
    }
}

fun readBytes(
    context: Context,
    uri: Uri,
): ByteArray =
    context.contentResolver
        .openInputStream(uri)
        ?.use { stream -> stream.readBytes() }
        ?: ByteArray(0)

fun readTextFile(
    context: Context,
    uri: Uri,
): String =
    context.contentResolver
        .openInputStream(uri)
        ?.use { stream ->
            stream.readBytes().toString(Charsets.UTF_8)
        }.orEmpty()
