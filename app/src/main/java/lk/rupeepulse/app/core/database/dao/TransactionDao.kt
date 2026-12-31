package lk.rupeepulse.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.CategorySpendSummary
import lk.rupeepulse.app.core.database.model.MonthlyCashflow
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import lk.rupeepulse.app.core.database.model.TransactionType

@Dao
interface TransactionDao {
    @Query(
        """
        SELECT * FROM transactions
        ORDER BY timestamp DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE timestamp >= :startInclusive
        ORDER BY timestamp ASC
        """,
    )
    fun observeSince(startInclusive: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN type = 'CREDIT' THEN amountCents ELSE 0 END), 0) AS incomeCents,
            COALESCE(SUM(CASE WHEN type = 'DEBIT' THEN amountCents ELSE 0 END), 0) AS expenseCents
        FROM transactions
        WHERE timestamp >= :startInclusive AND timestamp < :endExclusive
        """,
    )
    fun observeMonthlyTotals(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<MonthlyCashflow>

    @Query(
        """
        SELECT
            t.categoryId AS categoryId,
            c.name AS categoryName,
            c.colorHex AS colorHex,
            c.iconName AS iconName,
            COALESCE(SUM(t.amountCents), 0) AS totalCents
        FROM transactions AS t
        LEFT JOIN categories AS c ON c.id = t.categoryId
        WHERE t.type = 'DEBIT'
          AND t.timestamp >= :startInclusive
          AND t.timestamp < :endExclusive
        GROUP BY t.categoryId, c.name, c.colorHex, c.iconName
        ORDER BY totalCents DESC
        """,
    )
    fun observeCategorySpend(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<CategorySpendSummary>>

    @Query(
        """
        SELECT id AS transactionId, timestamp, amountCents, merchantClean, categoryId
        FROM transactions
        WHERE type = 'DEBIT'
          AND excludedFromBudget = 0
          AND timestamp >= :startInclusive
          AND timestamp < :endExclusive
        """,
    )
    fun observeMonthlyDebits(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<MonthlyDebit>>

    @Query(
        """
        SELECT COALESCE(SUM(
            CASE
                WHEN type = 'DEBIT' THEN amountCents
                WHEN type = 'CREDIT' OR type = 'TRANSFER' THEN -amountCents
                ELSE 0
            END
        ), 0)
        FROM transactions
        WHERE accountId = :accountId
          AND timestamp >= :startInclusive
          AND timestamp < :endExclusive
        """,
    )
    fun observeNetSpendCents(
        accountId: Long,
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<Long>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query(
        """
        SELECT * FROM transactions
        WHERE type = 'DEBIT' AND merchantClean = :merchantClean COLLATE NOCASE
        ORDER BY timestamp ASC
        """,
    )
    suspend fun debitsForMerchant(merchantClean: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE smsHash = :smsHash LIMIT 1")
    suspend fun findBySmsHash(smsHash: String): TransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE smsHash = :smsHash)")
    suspend fun existsByHash(smsHash: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE rawBody = :rawBody)")
    suspend fun existsByRawBody(rawBody: String): Boolean

    @Query("SELECT * FROM transactions WHERE rawBody = :rawBody LIMIT 1")
    suspend fun findByRawBody(rawBody: String): TransactionEntity?

    @Query(
        """
        SELECT reportedBalanceCents FROM transactions
        WHERE accountId = :accountId AND reportedBalanceCents IS NOT NULL
        ORDER BY timestamp DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun latestReportedBalance(accountId: Long): Long?

    @Query(
        """
        SELECT * FROM transactions
        WHERE categoryId IS NULL OR categoryId IN (:fallbackCategoryIds)
        """,
    )
    suspend fun findUncategorized(fallbackCategoryIds: List<Long>): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE categoryId IS NULL")
    suspend fun findWithoutCategory(): List<TransactionEntity>

    @Query(
        """
        UPDATE transactions
        SET merchantClean = :cleanName, categoryId = :categoryId
        WHERE id = :id
        """,
    )
    suspend fun updateCategorization(
        id: Long,
        cleanName: String,
        categoryId: Long,
    )

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id")
    suspend fun updateCategory(
        id: Long,
        categoryId: Long,
    )

    @Query(
        """
        UPDATE transactions
        SET merchantClean = :merchantClean,
            note = :note,
            accountId = :accountId,
            categoryId = :categoryId,
            counterAccountId = :counterAccountId
        WHERE id = :id
        """,
    )
    suspend fun updateDetails(
        id: Long,
        merchantClean: String,
        note: String?,
        accountId: Long,
        categoryId: Long?,
        counterAccountId: Long?,
    )

    @Query("UPDATE transactions SET receiptImagePath = :path WHERE id = :id")
    suspend fun updateReceiptPath(
        id: Long,
        path: String?,
    )

    @Query("UPDATE transactions SET tagsCsv = :tagsCsv WHERE id = :id")
    suspend fun updateTags(
        id: Long,
        tagsCsv: String?,
    )

    @Query("UPDATE transactions SET excludedFromBudget = :excluded WHERE id = :id")
    suspend fun setExcludedFromBudget(
        id: Long,
        excluded: Boolean,
    )

    @Query(
        """
        SELECT * FROM transactions
        WHERE accountId != :accountId
          AND amountCents = :amountCents
          AND type = :oppositeType
          AND linkedTransferId IS NULL
          AND timestamp >= :startInclusive
          AND timestamp <= :endInclusive
        """,
    )
    suspend fun findTransferCandidates(
        accountId: Long,
        amountCents: Long,
        oppositeType: TransactionType,
        startInclusive: Long,
        endInclusive: Long,
    ): List<TransactionEntity>

    @Query(
        """
        UPDATE transactions
        SET type = 'TRANSFER', linkedTransferId = :linkedId
        WHERE id = :id
        """,
    )
    suspend fun linkAsTransfer(
        id: Long,
        linkedId: Long,
    )

    @Query("UPDATE transactions SET accountId = :targetId WHERE accountId = :sourceId")
    suspend fun reassignAccount(
        sourceId: Long,
        targetId: Long,
    )

    @Query("UPDATE transactions SET counterAccountId = :targetId WHERE counterAccountId = :sourceId")
    suspend fun reassignCounterAccount(
        sourceId: Long,
        targetId: Long,
    )

    @Query("UPDATE transactions SET counterAccountId = NULL WHERE counterAccountId = :accountId")
    suspend fun clearCounterAccount(accountId: Long)

    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long
}
