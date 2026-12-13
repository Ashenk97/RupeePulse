package lk.rupeepulse.app.core.database.model

data class PersonOwed(
    val personName: String,
    val totalCents: Long,
)

data class ReimbursedShare(
    val transactionId: Long,
    val reimbursedCents: Long,
)
