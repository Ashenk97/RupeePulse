package lk.rupeepulse.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity

@Dao
@Suppress("TooManyFunctions")
interface RecurringItemDao {
    @Query(
        """
        SELECT * FROM recurring_items
        WHERE isActive = 1
        ORDER BY nextDueTimestamp ASC
        """,
    )
    fun observeUpcoming(): Flow<List<RecurringItemEntity>>

    @Query("SELECT * FROM recurring_items ORDER BY isActive DESC, nextDueTimestamp ASC")
    fun observeAll(): Flow<List<RecurringItemEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN billingCycleDays > 0 THEN expectedAmountCents * 30 / billingCycleDays
                ELSE 0
            END
        ), 0)
        FROM recurring_items
        WHERE isActive = 1
        """,
    )
    fun observeMonthlyCommitmentCents(): Flow<Long>

    @Query(
        """
        SELECT * FROM recurring_items
        WHERE merchantKeyword = :keyword COLLATE NOCASE
        LIMIT 1
        """,
    )
    suspend fun findByKeyword(keyword: String): RecurringItemEntity?

    @Query(
        """
        SELECT * FROM recurring_items
        WHERE isActive = 1
          AND nextDueTimestamp > :now
          AND nextDueTimestamp <= :until
        ORDER BY nextDueTimestamp ASC
        """,
    )
    suspend fun dueBetween(
        now: Long,
        until: Long,
    ): List<RecurringItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RecurringItemEntity): Long

    @Update
    suspend fun update(item: RecurringItemEntity)

    @Query("UPDATE recurring_items SET accountId = :targetId WHERE accountId = :sourceId")
    suspend fun reassignAccount(
        sourceId: Long,
        targetId: Long,
    )

    @Query("DELETE FROM recurring_items WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: Long)

    @Query("SELECT * FROM recurring_items")
    suspend fun getAll(): List<RecurringItemEntity>

    @Query("DELETE FROM recurring_items")
    suspend fun deleteAll()

    @Query(
        """
        UPDATE recurring_items
        SET remainingInstallments = :remaining,
            isActive = CASE WHEN :remaining = 0 THEN 0 ELSE isActive END
        WHERE id = :id
        """,
    )
    suspend fun setRemainingInstallments(
        id: Long,
        remaining: Int?,
    )

    @Query("UPDATE recurring_items SET isActive = :active WHERE id = :id")
    suspend fun setActive(
        id: Long,
        active: Boolean,
    )

    @Query("UPDATE recurring_items SET reminderLeadDays = :days WHERE id = :id")
    suspend fun setReminderLeadDays(
        id: Long,
        days: Int,
    )

    @Query("UPDATE recurring_items SET trialEndsAt = :trialEndsAt WHERE id = :id")
    suspend fun setTrialEndsAt(
        id: Long,
        trialEndsAt: Long?,
    )
}
