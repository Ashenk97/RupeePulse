package lk.rupeepulse.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "savings_goals",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedAccountId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["linkedAccountId"]),
    ],
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val iconName: String,
    val colorHex: String,
    /** Target in cents. Never a floating-point type. */
    val targetAmountCents: Long,
    /** Amount already set aside, in cents. */
    val savedAmountCents: Long,
    val targetDateMillis: Long?,
    val linkedAccountId: Long?,
)
