package lk.rupeepulse.app.core.database.model

enum class AccountType {
    SAVINGS,
    CURRENT,
    CREDIT_CARD,
    WALLET,
}

enum class TransactionType {
    DEBIT,
    CREDIT,
    TRANSFER,
}

enum class TransactionSource {
    SMS_AUTO,
    MANUAL,
    PASTED,
}
