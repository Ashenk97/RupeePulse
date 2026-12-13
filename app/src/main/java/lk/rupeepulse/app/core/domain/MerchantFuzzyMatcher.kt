package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import java.util.Locale

/** 820 means a normalized similarity of 0.82. */
const val MERCHANT_SIMILARITY_FLOOR = 820

fun normalizeMerchant(raw: String): String {
    var value = raw.uppercase(Locale.US)
    value = value.replace(DATE_TOKEN, " ")
    value = value.replace(BRANCH_TOKEN, " ")
    value = value.replace(HASH_TOKEN, " ")
    value = value.replace(CARD_MASK, " ")
    var stripping = true
    while (stripping) {
        stripping = false
        val trimmed = value.trim()
        for (prefix in POS_PREFIXES) {
            if (trimmed.startsWith(prefix)) {
                value = trimmed.removePrefix(prefix)
                stripping = true
                break
            }
        }
    }
    value = value.replace(NON_NAME, " ").replace(SPACES, " ").trim()
    val tokens = value.split(' ').filter { it.isNotEmpty() }
    return stripSuffixes(tokens).joinToString(" ")
}

fun matchMerchant(
    raw: String,
    rules: List<MerchantRuleEntity>,
): MerchantRuleEntity? {
    val normalized = normalizeMerchant(raw)
    if (normalized.isEmpty()) return null
    return exactRule(rules, normalized) ?: fuzzyRule(rules, normalized)
}

private fun exactRule(
    rules: List<MerchantRuleEntity>,
    normalized: String,
): MerchantRuleEntity? =
    rules
        .mapNotNull { rule ->
            val keyword = normalizeMerchant(rule.keyword)
            if (keyword.isNotEmpty() && normalized.contains(keyword)) rule to keyword else null
        }.maxWithOrNull(
            compareBy<Pair<MerchantRuleEntity, String>> { it.first.isUserOverride }
                .thenBy { it.second.length },
        )?.first

private fun fuzzyRule(
    rules: List<MerchantRuleEntity>,
    normalized: String,
): MerchantRuleEntity? =
    rules
        .mapNotNull { rule ->
            val keyword = normalizeMerchant(rule.keyword)
            if (keyword.length < MIN_FUZZY_KEYWORD) return@mapNotNull null
            val score = similarityMilli(normalized, keyword)
            if (score < MERCHANT_SIMILARITY_FLOOR) null else rule to score
        }.maxWithOrNull(
            compareBy<Pair<MerchantRuleEntity, Int>> { it.second }
                .thenBy { it.first.isUserOverride },
        )?.first

private fun similarityMilli(
    left: String,
    right: String,
): Int {
    if (left.isEmpty() || right.isEmpty()) return 0
    val longest = maxOf(left.length, right.length)
    val edit = ((longest - levenshtein(left, right)) * SIMILARITY_SCALE) / longest
    return maxOf(edit, tokenDiceMilli(left, right))
}

private fun tokenDiceMilli(
    left: String,
    right: String,
): Int {
    val a = left.split(' ').filter { it.isNotEmpty() }.toSet()
    val b = right.split(' ').filter { it.isNotEmpty() }.toSet()
    if (a.isEmpty() || b.isEmpty()) return 0
    val shared = a.intersect(b).size
    return (DICE_WEIGHT * shared * SIMILARITY_SCALE) / (a.size + b.size)
}

private fun levenshtein(
    left: String,
    right: String,
): Int =
    when {
        left == right -> 0
        left.isEmpty() || right.isEmpty() -> maxOf(left.length, right.length)
        else -> levenshteinRows(left, right)
    }

private fun levenshteinRows(
    left: String,
    right: String,
): Int {
    var previous = IntArray(right.length + 1) { it }
    var current = IntArray(right.length + 1)
    for (i in left.indices) {
        current[0] = i + 1
        for (j in right.indices) {
            val cost = if (left[i] == right[j]) 0 else 1
            current[j + 1] =
                minOf(
                    current[j] + 1,
                    previous[j + 1] + 1,
                    previous[j] + cost,
                )
        }
        val swap = previous
        previous = current
        current = swap
    }
    return previous[right.length]
}

private fun stripSuffixes(tokens: List<String>): List<String> {
    val kept = tokens.toMutableList()
    while (kept.size > 1 && isSuffixNoise(kept.last())) {
        kept.removeAt(kept.lastIndex)
    }
    return kept
}

private fun isSuffixNoise(token: String): Boolean =
    token in CITY_SUFFIXES ||
        (
            token != KEPT_DIGIT &&
                token.all { it.isDigit() } &&
                token.length <= MAX_BRANCH_DIGITS
        )

private const val MIN_FUZZY_KEYWORD = 4
private const val MAX_BRANCH_DIGITS = 4
private const val DICE_WEIGHT = 2
private const val SIMILARITY_SCALE = 1000
private const val KEPT_DIGIT = "7"

private val POS_PREFIXES =
    listOf(
        "POS PURCHASE ",
        "LANKAQR ",
        "CEFT ",
        "VISHWA ",
        "QR PAYMENT ",
        "POS ",
    )

private val CITY_SUFFIXES =
    setOf(
        "COLOMBO",
        "KANDY",
        "KURUNEGALA",
        "GALLE",
        "NEGOMBO",
        "JAFFNA",
        "MATARA",
        "GAMPAHA",
        "KALUTARA",
        "ANURADHAPURA",
        "RATNAPURA",
        "BADULLA",
        "NUWARA",
        "ELIYA",
        "NUWARAELIYA",
        "BATTICALOA",
        "TRINCOMALEE",
        "PUTTALAM",
        "MATALE",
        "KEGALLE",
        "HAMBANTOTA",
        "CHILAW",
        "MORATUWA",
        "DEHIWALA",
        "MAHARAGAMA",
    )

private val DATE_TOKEN = Regex("""\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b""")
private val BRANCH_TOKEN = Regex("""\b(?:BR|BRANCH|OUTLET)\s*#?\d+\b""")
private val HASH_TOKEN = Regex("""#\d+\b""")
private val CARD_MASK = Regex("""[*#X]{2,}\d*""")
private val NON_NAME = Regex("""[^A-Z0-9& ]""")
private val SPACES = Regex("""\s+""")
