package lk.rupeepulse.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recurring_items",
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
        Index(value = ["merchantKeyword"], unique = true),
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["nextDueTimestamp"]),
    ],
)
data class RecurringItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val merchantClean: String,
    /** Uppercase match key, same shape as a learned merchant keyword. */
    val merchantKeyword: String,
    val accountId: Long,
    val categoryId: Long?,
    /** Typical charge in cents. Never a floating-point type. */
    val expectedAmountCents: Long,
    val billingCycleDays: Int = 30,
    val lastPaidTimestamp: Long,
    val nextDueTimestamp: Long,
    val isAutoDetected: Boolean,
    val isActive: Boolean,
    /** Remaining 0% card installments. Null means the bill continues. */
    val remainingInstallments: Int? = null,
    /** Days before the due date when the reminder should fire. */
    val reminderLeadDays: Int = 2,
    /** Free-trial end. Null means the bill is already paid on its cycle. */
    val trialEndsAt: Long? = null,
)
