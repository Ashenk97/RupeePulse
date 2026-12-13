package lk.rupeepulse.app.debug

import java.util.Locale

/**
 * Debug presets that parse as real Sri Lankan bank alerts.
 * The amount changes with the clock so a second tap inside the five-minute
 * duplicate window still records a new ledger row.
 */
enum class BankSmsPreset(
    val label: String,
    val sender: String,
) {
    ComBankDebit("ComBank Debit", "COMBANK"),
    SampathCreditCard("Sampath Credit Card", "SAMPATH"),
    HnbSalaryCredit("HNB Salary Credit", "HNB"),
    ForeignUsdCard("Foreign USD Card Spend", "COMBANK"),
    ;

    fun body(now: Long): String {
        val nudge = (now % 400).toInt()
        return when (this) {
            ComBankDebit ->
                "Your A/C **4521 has been debited by LKR ${3_450 + nudge}.00 on 12/12/2026 for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
            SampathCreditCard ->
                "SampathCard **3390 used for LKR ${6_200 + nudge}.00 at CARGILLS FOOD CITY. Avail Bal: LKR 93,800.00"
            HnbSalaryCredit ->
                "HNB Alert: A/C **7723 Credited LKR ${185_000 + nudge}.00 at SALARY. Avl Bal LKR 216,400.25"
            ForeignUsdCard -> {
                val cents = 1_000 + (now % 900)
                val amount = String.format(Locale.US, "%d.%02d", cents / 100, cents % 100)
                "Purchase of USD $amount at CURSOR AI on Card **8812. Avl Bal LKR 142,000.00"
            }
        }
    }
}
