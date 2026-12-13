package lk.rupeepulse.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "split_entries",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["transactionId", "personName"], unique = true),
        Index(value = ["settledTransactionId"]),
    ],
)
data class SplitEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val personName: String,
    /** What this person owes you, in cents. Never a floating-point type. */
    val owedAmountCents: Long,
    val isSettled: Boolean = false,
    val settledTransactionId: Long? = null,
    val settledAt: Long? = null,
)
