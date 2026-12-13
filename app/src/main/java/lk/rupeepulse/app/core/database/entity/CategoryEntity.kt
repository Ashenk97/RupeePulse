package lk.rupeepulse.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorHex: String,
    /** Monthly budget in cents. Zero means no budget is set. */
    val monthlyBudgetCents: Long,
    val isIncomeCategory: Boolean,
)
