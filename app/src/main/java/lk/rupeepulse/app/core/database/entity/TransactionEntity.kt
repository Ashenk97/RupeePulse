package lk.rupeepulse.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["smsHash"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["linkedTransferId"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val categoryId: Long?,
    val type: TransactionType,
    /** Amount in cents (paisa). Never a floating-point type. */
    val amountCents: Long,
    val originalCurrency: String,
    val originalAmountCents: Long?,
    val merchantRaw: String,
    val merchantClean: String,
    val note: String?,
    val reportedBalanceCents: Long?,
    val smsHash: String?,
    val source: TransactionSource,
    val timestamp: Long,
    /** Original SMS text when the row came from a bank message. */
    val rawBody: String? = null,
    /** The other account for a manual transfer. */
    val counterAccountId: Long? = null,
    /** Relative path under the app files directory, such as `receipts/….jpg`. */
    val receiptImagePath: String? = null,
    /** The opposite leg of an inter-account transfer. */
    val linkedTransferId: Long? = null,
    /** Comma-separated tags such as `#trip,#work`. */
    val tagsCsv: String? = null,
    /** When true, the debit stays on the ledger but is left out of budget totals. */
    val excludedFromBudget: Boolean = false,
)
