package lk.rupeepulse.app.core.domain

import java.util.Locale

/** Bank SMS that moves cash out of an account and into the user's hand. */
fun isAtmWithdrawal(merchantRaw: String): Boolean {
    val text = merchantRaw.uppercase(Locale.US)
    return "CASH WITHDRAWAL" in text || "ATM" in text || "CDM" in text
}
