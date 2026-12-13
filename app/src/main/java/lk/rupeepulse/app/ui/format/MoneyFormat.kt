package lk.rupeepulse.app.ui.format

import java.util.Locale

const val HIDDEN_LKR: String = "LKR ••••••"

fun formatLkr(
    cents: Long,
    signed: Boolean = false,
    hidden: Boolean = false,
): String {
    if (hidden) return HIDDEN_LKR
    val negative = cents < 0
    val absolute = if (negative) -cents else cents
    val rupees = absolute / 100
    val fraction = (absolute % 100).toInt()
    val amount = String.format(Locale.US, "%,d.%02d", rupees, fraction)
    val sign =
        when {
            negative -> "\u2212 "
            signed && cents > 0 -> "+ "
            else -> ""
        }
    return "${sign}LKR $amount"
}
