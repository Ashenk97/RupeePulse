package lk.rupeepulse.app.core.domain

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.model.ParsedTransaction
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.ui.widget.RupeePulseWidget
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

sealed interface IngestionOutcome {
    data class Recorded(
        val transactionId: Long,
        val accountId: Long,
        val accountCreated: Boolean,
        val amountCents: Long,
        val merchantClean: String,
        val payday: Boolean = false,
    ) : IngestionOutcome

    data class Duplicate(
        val smsHash: String,
    ) : IngestionOutcome

    data class Ignored(
        val reason: String,
    ) : IngestionOutcome
}

/** Runs a block inside one Room transaction that spans the ledger DAOs. */
interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}

class RoomTransactionRunner(
    private val database: RupeePulseDatabase,
) : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T = database.withTransaction(block)
}

@Singleton
class TransactionIngestionRepository
    @Inject
    constructor(
        private val transactionRunner: TransactionRunner,
        private val accountDao: AccountDao,
        private val categoryDao: CategoryDao,
        private val transactionDao: TransactionDao,
        private val merchantRuleDao: MerchantRuleDao,
        private val parser: SriLankanBankParser,
        private val currencyConverter: CurrencyConverter,
        private val merchantCategorizer: MerchantCategorizer,
        private val recurringDetector: RecurringDetector,
        private val paydayStore: PaydayPromptStore,
        @ApplicationContext private val context: Context,
    ) {
        suspend fun ingestSms(
            sender: String,
            body: String,
            timestamp: Long,
            source: TransactionSource = TransactionSource.SMS_AUTO,
        ): IngestionOutcome {
            val outcome =
                transactionRunner.inTransaction {
                    when (val parsed = parser.parse(sender, body, timestamp)) {
                        is ParseResult.Ignored -> IngestionOutcome.Ignored(parsed.reason)
                        is ParseResult.Success -> record(parsed.transaction, source)
                    }
                }
            if (outcome is IngestionOutcome.Recorded) {
                refreshRupeePulseWidget(context)
                if (outcome.payday) {
                    paydayStore.publish(outcome.transactionId, outcome.amountCents)
                }
            }
            return outcome
        }

        /**
         * Saves a user override and recategorizes ledger rows that are still on a
         * fallback category (or have none) when their merchant contains the keyword.
         */
        suspend fun learnMerchantRule(
            merchantRaw: String,
            cleanName: String,
            categoryId: Long,
        ) {
            transactionRunner.inTransaction {
                val keyword = MerchantCategorizer.normalize(merchantRaw)
                require(keyword.isNotEmpty()) { "Merchant keyword is blank" }
                val existing = merchantRuleDao.findByKeyword(keyword)
                merchantRuleDao.upsert(
                    MerchantRuleEntity(
                        id = existing?.id ?: 0,
                        keyword = keyword,
                        cleanName = cleanName,
                        categoryId = categoryId,
                        isUserOverride = true,
                    ),
                )
                val fallbackIds =
                    listOfNotNull(
                        categoryDao.findByName(MerchantCategorizer.OTHER)?.id,
                        categoryDao.findByName(MerchantCategorizer.SALARY)?.id,
                    )
                val candidates =
                    if (fallbackIds.isEmpty()) {
                        transactionDao.findWithoutCategory()
                    } else {
                        transactionDao.findUncategorized(fallbackIds)
                    }
                candidates.forEach { transaction ->
                    val matches =
                        listOf(transaction.merchantRaw, transaction.merchantClean).any { field ->
                            MerchantCategorizer.normalize(field).contains(keyword)
                        }
                    if (matches) {
                        transactionDao.updateCategorization(transaction.id, cleanName, categoryId)
                    }
                }
            }
        }

        private suspend fun record(
            parsed: ParsedTransaction,
            source: TransactionSource,
        ): IngestionOutcome {
            if (smsAlreadyRecorded(transactionDao, parsed, source)) {
                return IngestionOutcome.Duplicate(parsed.smsHash)
            }
            val converted =
                try {
                    currencyConverter.convert(parsed)
                } catch (error: IllegalArgumentException) {
                    return IngestionOutcome.Ignored(error.message ?: "Unknown currency")
                }
            val existing = findAccount(parsed.bankCode, parsed.accountSuffix)
            val accountId =
                existing?.id ?: accountDao.insert(
                    AccountEntity(
                        bankCode = parsed.bankCode,
                        displayName = smsAccountName(parsed.bankCode, parsed.accountSuffix),
                        accountSuffix = parsed.accountSuffix,
                        accountType = parsed.accountTypeHint,
                        currency = "LKR",
                        balanceCents = 0,
                    ),
                )
            val accountType = existing?.accountType ?: parsed.accountTypeHint
            val cardPayment = accountType == AccountType.CREDIT_CARD && parsed.type == TransactionType.CREDIT
            val atmCash = isCashWithdrawal(cardPayment, parsed)
            val storedType = if (cardPayment || atmCash) TransactionType.TRANSFER else parsed.type
            val nextBalance =
                reconciledBalance(
                    currentCents = existing?.balanceCents ?: 0L,
                    parsed = parsed,
                    lkrAmountCents = converted.amountCents,
                    accountType = accountType,
                )
            accountDao.updateBalance(accountId, nextBalance, parsed.timestamp)
            val walletId = if (atmCash) ensureCashWallet(converted.amountCents, parsed.timestamp) else null
            val match = resolveMatch(cardPayment, atmCash, parsed.merchantRaw, storedType)
            val transactionId =
                transactionDao.insert(
                    TransactionEntity(
                        accountId = accountId,
                        categoryId = match.categoryId,
                        type = storedType,
                        amountCents = converted.amountCents,
                        originalCurrency = converted.originalCurrency,
                        originalAmountCents = converted.originalAmountCents,
                        merchantRaw = parsed.merchantRaw,
                        merchantClean = match.cleanName,
                        note = null,
                        reportedBalanceCents = parsed.reportedBalanceCents,
                        smsHash = parsed.smsHash,
                        source = source,
                        timestamp = parsed.timestamp,
                        rawBody = parsed.rawBody,
                        counterAccountId = walletId,
                    ),
                )
            val paired =
                pairTransfer(
                    transactionId = transactionId,
                    accountId = accountId,
                    amountCents = converted.amountCents,
                    type = storedType,
                    timestamp = parsed.timestamp,
                )
            if (storedType == TransactionType.DEBIT && !paired) {
                recurringDetector.onDebit(
                    TransactionEntity(
                        id = transactionId,
                        accountId = accountId,
                        categoryId = match.categoryId,
                        type = storedType,
                        amountCents = converted.amountCents,
                        originalCurrency = converted.originalCurrency,
                        originalAmountCents = converted.originalAmountCents,
                        merchantRaw = parsed.merchantRaw,
                        merchantClean = match.cleanName,
                        note = null,
                        reportedBalanceCents = parsed.reportedBalanceCents,
                        smsHash = parsed.smsHash,
                        source = source,
                        timestamp = parsed.timestamp,
                        rawBody = parsed.rawBody,
                    ),
                )
            }
            return IngestionOutcome.Recorded(
                transactionId = transactionId,
                accountId = accountId,
                accountCreated = existing == null,
                amountCents = converted.amountCents,
                merchantClean = match.cleanName,
                payday =
                    !paired &&
                        PaydayRuleEngine.isPayday(
                            type = storedType,
                            amountCents = converted.amountCents,
                            merchantRaw = parsed.merchantRaw,
                            merchantClean = match.cleanName,
                        ),
            )
        }

        private suspend fun pairTransfer(
            transactionId: Long,
            accountId: Long,
            amountCents: Long,
            type: TransactionType,
            timestamp: Long,
        ): Boolean {
            val windowStart = timestamp - TRANSFER_PAIR_WINDOW_MS
            val windowEnd = timestamp + TRANSFER_PAIR_WINDOW_MS
            val opposite = oppositeLedgerType(type)
            val match =
                closestTransfer(
                    when {
                        opposite != null ->
                            transactionDao.findTransferCandidates(
                                accountId = accountId,
                                amountCents = amountCents,
                                oppositeType = opposite,
                                startInclusive = windowStart,
                                endInclusive = windowEnd,
                            )
                        else ->
                            transactionDao.findTransferCandidates(
                                accountId = accountId,
                                amountCents = amountCents,
                                oppositeType = TransactionType.DEBIT,
                                startInclusive = windowStart,
                                endInclusive = windowEnd,
                            )
                    },
                    timestamp,
                ) ?: if (type == TransactionType.DEBIT) {
                    closestTransfer(
                        transactionDao.findTransferCandidates(
                            accountId = accountId,
                            amountCents = amountCents,
                            oppositeType = TransactionType.TRANSFER,
                            startInclusive = windowStart,
                            endInclusive = windowEnd,
                        ),
                        timestamp,
                    )
                } else {
                    null
                }
            if (match != null) {
                transactionDao.linkAsTransfer(transactionId, match.id)
                transactionDao.linkAsTransfer(match.id, transactionId)
            }
            return match != null
        }

        private fun isCashWithdrawal(
            cardPayment: Boolean,
            parsed: ParsedTransaction,
        ): Boolean {
            if (cardPayment || parsed.type != TransactionType.DEBIT) return false
            return isAtmWithdrawal(parsed.merchantRaw)
        }

        private suspend fun resolveMatch(
            cardPayment: Boolean,
            atmCash: Boolean,
            merchantRaw: String,
            storedType: TransactionType,
        ): MerchantMatch {
            val transfers = categoryDao.findByName("Transfers")?.id
            return when {
                cardPayment -> MerchantMatch(CARD_SETTLEMENT, transfers)
                atmCash -> MerchantMatch(ATM_WITHDRAWAL, transfers)
                else -> merchantCategorizer.categorize(merchantRaw, storedType)
            }
        }

        private suspend fun ensureCashWallet(
            amountCents: Long,
            timestamp: Long,
        ): Long {
            val existing =
                accountDao.findByBankAndSuffix(
                    DatabaseSeeder.CASH_WALLET_BANK,
                    DatabaseSeeder.CASH_WALLET_SUFFIX,
                )
            if (existing != null) {
                accountDao.updateBalance(existing.id, existing.balanceCents + amountCents, timestamp)
                return existing.id
            }
            return accountDao.insert(
                AccountEntity(
                    bankCode = DatabaseSeeder.CASH_WALLET_BANK,
                    displayName = DatabaseSeeder.CASH_WALLET_NAME,
                    accountSuffix = DatabaseSeeder.CASH_WALLET_SUFFIX,
                    accountType = AccountType.WALLET,
                    currency = "LKR",
                    balanceCents = amountCents,
                    lastSyncedAt = timestamp,
                ),
            )
        }

        private suspend fun findAccount(
            bankCode: String,
            suffix: String,
        ): AccountEntity? {
            accountDao.findByBankAndSuffix(bankCode, suffix)?.let { return it }
            return accountDao.getAll().firstOrNull { account ->
                account.bankCode == bankCode && accountSuffixesMatch(account.accountSuffix, suffix)
            }
        }

        private fun reconciledBalance(
            currentCents: Long,
            parsed: ParsedTransaction,
            lkrAmountCents: Long,
            accountType: AccountType,
        ): Long {
            if (accountType != AccountType.CREDIT_CARD) {
                parsed.reportedBalanceCents?.let { return it }
            }
            val delta =
                when (parsed.type) {
                    TransactionType.CREDIT -> lkrAmountCents
                    TransactionType.DEBIT -> -lkrAmountCents
                    TransactionType.TRANSFER ->
                        if (isIncomingTransfer(
                                parsed.rawBody,
                            )
                        ) {
                            lkrAmountCents
                        } else {
                            -lkrAmountCents
                        }
                }
            return currentCents + delta
        }

        private fun isIncomingTransfer(rawBody: String): Boolean {
            val text = rawBody.lowercase(Locale.US)
            val incoming = "credited" in text || "received" in text
            val outgoing = "debited" in text || "paid" in text || "purchase" in text
            return incoming && !outgoing
        }

        private companion object {
            const val CARD_SETTLEMENT = "Card Settlement"
            const val ATM_WITHDRAWAL = "ATM Withdrawal"
        }
    }

/**
 * Unit tests set this to false. The Android unit-test classpath has no AppWidgetManager,
 * and a failed refresh must not roll back a ledger row that is already committed.
 */
internal var homeWidgetRefreshEnabled: Boolean = true

private fun smsAccountName(
    bankCode: String,
    suffix: String,
): String = if (suffix == "MAIN") "$bankCode unassigned" else "$bankCode **$suffix"

private suspend fun smsAlreadyRecorded(
    transactionDao: TransactionDao,
    parsed: ParsedTransaction,
    source: TransactionSource,
): Boolean {
    val hashed = transactionDao.existsByHash(parsed.smsHash)
    val existing = transactionDao.findByRawBody(parsed.rawBody)
    val pastedAgain = source == TransactionSource.PASTED && existing != null
    val crossedChannel = existing != null && existing.source != source
    return hashed || pastedAgain || crossedChannel
}

internal suspend fun refreshRupeePulseWidget(context: Context) {
    if (!homeWidgetRefreshEnabled) return
    try {
        RupeePulseWidget().updateAll(context)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w("RupeePulse", "Home widget refresh failed", error)
    }
}
