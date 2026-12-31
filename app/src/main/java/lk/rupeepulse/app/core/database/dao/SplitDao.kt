package lk.rupeepulse.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import lk.rupeepulse.app.core.database.entity.SplitEntryEntity
import lk.rupeepulse.app.core.database.model.PersonOwed
import lk.rupeepulse.app.core.database.model.ReimbursedShare

@Dao
interface SplitDao {
    @Query(
        """
        SELECT personName AS personName, SUM(owedAmountCents) AS totalCents
        FROM split_entries
        WHERE isSettled = 0
        GROUP BY personName
        ORDER BY totalCents DESC, personName ASC
        """,
    )
    fun observeOwedByPerson(): Flow<List<PersonOwed>>

    @Query(
        """
        SELECT COALESCE(SUM(owedAmountCents), 0)
        FROM split_entries
        WHERE isSettled = 0
        """,
    )
    fun observeTotalUnsettledCents(): Flow<Long>

    @Query("SELECT * FROM split_entries ORDER BY personName ASC")
    fun observeAll(): Flow<List<SplitEntryEntity>>

    @Query(
        """
        SELECT transactionId AS transactionId, SUM(owedAmountCents) AS reimbursedCents
        FROM split_entries
        WHERE isSettled = 1
        GROUP BY transactionId
        """,
    )
    fun observeReimbursedShares(): Flow<List<ReimbursedShare>>

    @Query(
        """
        SELECT COALESCE(SUM(s.owedAmountCents), 0)
        FROM split_entries AS s
        INNER JOIN transactions AS t ON t.id = s.transactionId
        WHERE s.isSettled = 1
          AND t.timestamp >= :startInclusive
          AND t.timestamp < :endExclusive
        """,
    )
    fun observeReimbursedExpenseCents(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(s.owedAmountCents), 0)
        FROM split_entries AS s
        INNER JOIN transactions AS credit ON credit.id = s.settledTransactionId
        WHERE s.isSettled = 1
          AND credit.timestamp >= :startInclusive
          AND credit.timestamp < :endExclusive
        """,
    )
    fun observeReimbursementIncomeCents(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<Long>

    @Query("SELECT * FROM split_entries")
    suspend fun getAll(): List<SplitEntryEntity>

    @Query("DELETE FROM split_entries")
    suspend fun deleteAll()

    @Query("SELECT * FROM split_entries WHERE transactionId = :transactionId ORDER BY id ASC")
    suspend fun forTransaction(transactionId: Long): List<SplitEntryEntity>

    @Query("SELECT * FROM split_entries WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<SplitEntryEntity>

    @Insert
    suspend fun insert(entry: SplitEntryEntity): Long

    @Query("DELETE FROM split_entries WHERE transactionId = :transactionId")
    suspend fun deleteForTransaction(transactionId: Long)

    @Query(
        """
        UPDATE split_entries
        SET isSettled = 1, settledTransactionId = :creditId, settledAt = :settledAt
        WHERE id IN (:ids) AND isSettled = 0
        """,
    )
    suspend fun markSettled(
        ids: List<Long>,
        creditId: Long,
        settledAt: Long,
    )
}
