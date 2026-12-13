package lk.rupeepulse.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.model.AccountBalance

@Dao
interface AccountDao {
    @Query(
        """
        SELECT * FROM accounts
        WHERE isArchived = 0
        ORDER BY displayName COLLATE NOCASE ASC
        """,
    )
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query(
        """
        SELECT * FROM accounts
        ORDER BY isArchived ASC, displayName COLLATE NOCASE ASC
        """,
    )
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts")
    suspend fun getAll(): List<AccountEntity>

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Query(
        """
        SELECT id AS accountId,
               displayName,
               bankCode,
               accountSuffix,
               accountType,
               currency,
               balanceCents,
               creditLimitCents
        FROM accounts
        WHERE isArchived = 0
        ORDER BY displayName COLLATE NOCASE ASC
        """,
    )
    fun observeAccountBalances(): Flow<List<AccountBalance>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Query(
        """
        SELECT * FROM accounts
        WHERE bankCode = :bankCode AND accountSuffix = :accountSuffix
        LIMIT 1
        """,
    )
    suspend fun findByBankAndSuffix(
        bankCode: String,
        accountSuffix: String,
    ): AccountEntity?

    @Query(
        """
        UPDATE accounts
        SET balanceCents = :balanceCents, lastSyncedAt = :syncedAt
        WHERE id = :accountId
        """,
    )
    suspend fun updateBalance(
        accountId: Long,
        balanceCents: Long,
        syncedAt: Long,
    )

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(
        id: Long,
        archived: Boolean,
    )

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
