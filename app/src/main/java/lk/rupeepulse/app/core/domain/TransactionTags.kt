package lk.rupeepulse.app.core.domain

import java.util.Locale

fun normalizeTags(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val tags =
        raw
            .split(',', ' ', '\n')
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() && it != "#" }
            .map { token -> if (token.startsWith("#")) token else "#$token" }
            .distinct()
    return tags.joinToString(",").ifEmpty { null }
}

fun parseTags(csv: String?): List<String> =
    csv
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        .orEmpty()

fun hasTag(
    csv: String?,
    tag: String,
): Boolean = parseTags(csv).any { it.equals(tag, ignoreCase = true) }
