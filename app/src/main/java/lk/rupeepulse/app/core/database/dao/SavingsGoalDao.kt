package lk.rupeepulse.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import lk.rupeepulse.app.core.database.entity.SavingsGoalEntity

@Dao
interface SavingsGoalDao {
    @Query(
        """
        SELECT * FROM savings_goals
        ORDER BY targetDateMillis IS NULL, targetDateMillis ASC, id ASC
        """,
    )
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getById(id: Long): SavingsGoalEntity?

    @Query("SELECT * FROM savings_goals")
    suspend fun getAll(): List<SavingsGoalEntity>

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Query("UPDATE savings_goals SET savedAmountCents = :savedAmountCents WHERE id = :id")
    suspend fun updateSaved(
        id: Long,
        savedAmountCents: Long,
    )

    @Query(
        """
        UPDATE savings_goals
        SET title = :title,
            targetAmountCents = :targetAmountCents,
            targetDateMillis = :targetDateMillis,
            linkedAccountId = :linkedAccountId
        WHERE id = :id
        """,
    )
    suspend fun updateDetails(
        id: Long,
        title: String,
        targetAmountCents: Long,
        targetDateMillis: Long?,
        linkedAccountId: Long?,
    )

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Adds [amountCents] to the jar. A non-positive amount is ignored. */
    @Transaction
    suspend fun contribute(
        id: Long,
        amountCents: Long,
    ) {
        if (amountCents <= 0L) return
        val current = getById(id) ?: return
        val room = Long.MAX_VALUE - current.savedAmountCents
        if (room <= 0L) return
        updateSaved(id, current.savedAmountCents + amountCents.coerceAtMost(room))
    }
}
