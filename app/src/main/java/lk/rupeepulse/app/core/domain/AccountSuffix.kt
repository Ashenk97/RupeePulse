package lk.rupeepulse.app.core.domain

private const val LAST_FOUR: Int = 4
private const val MIN_SUFFIX_MATCH: Int = 2

/** Last four digits when the suffix is numeric, otherwise the trimmed token. */
fun normalizeAccountSuffix(raw: String): String {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    return when {
        digits.length >= LAST_FOUR -> digits.takeLast(LAST_FOUR)
        digits.isNotEmpty() -> digits
        else -> trimmed
    }
}

/**
 * Matches a user-entered last-four with a shorter live SMS suffix such as `91` vs `0091`.
 * Requires at least two digits so a single trailing digit cannot collide.
 */
fun accountSuffixesMatch(
    left: String,
    right: String,
): Boolean {
    val exact = left.equals(right, ignoreCase = true)
    val a = left.filter { it.isDigit() }
    val b = right.filter { it.isDigit() }
    val shorter = if (a.length <= b.length) a else b
    val longer = if (a.length <= b.length) b else a
    val suffixHit = shorter.length >= MIN_SUFFIX_MATCH && longer.endsWith(shorter)
    return exact || suffixHit
}
