package lk.rupeepulse.app.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import lk.rupeepulse.app.core.database.model.AccountType

@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["bankCode", "accountSuffix"], unique = true),
    ],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankCode: String,
    val displayName: String,
    val accountSuffix: String,
    val accountType: AccountType,
    val currency: String = "LKR",
    /** Balance in cents (paisa). Never a floating-point type. */
    val balanceCents: Long,
    val creditLimitCents: Long? = null,
    val lastSyncedAt: Long? = null,
    val isArchived: Boolean = false,
    /** Statement close day for a credit card. Only 1–28 is used. */
    val statementDayOfMonth: Int? = null,
    /** Payment due day for a credit card. Only 1–28 is used. */
    val dueDayOfMonth: Int? = null,
)
