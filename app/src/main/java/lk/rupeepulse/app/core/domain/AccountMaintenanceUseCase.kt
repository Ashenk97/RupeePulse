package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountMaintenanceUseCase
    @Inject
    constructor(
        private val transactionRunner: TransactionRunner,
        private val accountDao: AccountDao,
        private val transactionDao: TransactionDao,
        private val recurringItemDao: RecurringItemDao,
    ) {
        suspend fun mergeAccounts(
            sourceId: Long,
            targetId: Long,
        ) {
            require(sourceId != targetId) { "Choose two different accounts" }
            transactionRunner.inTransaction {
                val source = accountDao.getById(sourceId) ?: error("Source account is missing")
                val target = accountDao.getById(targetId) ?: error("Target account is missing")
                require(source.bankCode != DatabaseSeeder.CASH_WALLET_BANK) {
                    "Cash Wallet cannot be merged away"
                }
                require(source.currency == target.currency) { "Accounts use different currencies" }
                transactionDao.reassignAccount(sourceId, targetId)
                transactionDao.reassignCounterAccount(sourceId, targetId)
                recurringItemDao.reassignAccount(sourceId, targetId)
                val synced = target.lastSyncedAt ?: source.lastSyncedAt ?: 0L
                val mergedBalance =
                    when {
                        target.lastSyncedAt != null -> target.balanceCents
                        source.lastSyncedAt != null -> source.balanceCents
                        else -> target.balanceCents + source.balanceCents
                    }
                accountDao.updateBalance(targetId, mergedBalance, synced)
                accountDao.deleteById(sourceId)
            }
        }

        suspend fun deleteAccount(accountId: Long) {
            transactionRunner.inTransaction {
                val account = accountDao.getById(accountId) ?: error("Account is missing")
                require(account.bankCode != DatabaseSeeder.CASH_WALLET_BANK) {
                    "Cash Wallet cannot be deleted"
                }
                transactionDao.clearCounterAccount(accountId)
                transactionDao.deleteByAccountId(accountId)
                recurringItemDao.deleteByAccountId(accountId)
                accountDao.deleteById(accountId)
            }
        }
    }
