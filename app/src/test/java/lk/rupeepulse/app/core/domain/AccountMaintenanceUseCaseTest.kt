package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AccountMaintenanceUseCaseTest {
    @Test
    fun `merge moves the ledger onto the kept account and adds the balances`() =
        runTest {
            val accounts = FakeAccountDao()
            val transactions = FakeTransactionDao()
            val recurring = FakeRecurringItemDao()
            val source = accounts.insert(account("Old", "1111", 100_00))
            val target = accounts.insert(account("Kept", "2222", 50_00))
            transactions.insert(debit(source))
            recurring.insert(bill(source))
            AccountMaintenanceUseCase(
                ImmediateTransactionRunner,
                accounts,
                transactions,
                recurring,
            ).mergeAccounts(source, target)

            assertEquals(listOf(target), accounts.rows.map { it.id })
            assertEquals(150_00, accounts.rows.single().balanceCents)
            assertEquals(target, transactions.rows.single().accountId)
            assertEquals(target, transactions.rows.single().counterAccountId)
            assertEquals(target, recurring.rows.single().accountId)
        }
}

private fun account(
    name: String,
    suffix: String,
    balanceCents: Long,
) = AccountEntity(
    bankCode = "COMBANK",
    displayName = name,
    accountSuffix = suffix,
    accountType = AccountType.SAVINGS,
    balanceCents = balanceCents,
)

private fun debit(accountId: Long) =
    TransactionEntity(
        accountId = accountId,
        categoryId = null,
        type = TransactionType.DEBIT,
        amountCents = 20_00,
        originalCurrency = "LKR",
        originalAmountCents = 20_00,
        merchantRaw = "KEELLS",
        merchantClean = "Keells",
        note = null,
        reportedBalanceCents = null,
        smsHash = null,
        source = TransactionSource.MANUAL,
        timestamp = 1L,
        counterAccountId = accountId,
    )

private fun bill(accountId: Long) =
    RecurringItemEntity(
        merchantClean = "Dialog",
        merchantKeyword = "DIALOG",
        accountId = accountId,
        categoryId = null,
        expectedAmountCents = 1_000,
        lastPaidTimestamp = 1L,
        nextDueTimestamp = 2L,
        isAutoDetected = true,
        isActive = true,
    )
