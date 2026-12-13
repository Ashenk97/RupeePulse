package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

data class ManualEntry(
    val type: TransactionType,
    val amountCents: Long,
    val merchant: String,
    val accountId: Long,
    val counterAccountId: Long?,
    val categoryId: Long?,
    val note: String?,
    val timestamp: Long,
    val receiptImagePath: String? = null,
)

data class TransactionEdits(
    val id: Long,
    val merchantClean: String,
    val note: String?,
    val accountId: Long,
    val counterAccountId: Long?,
    val categoryId: Long?,
    val learnRule: Boolean,
    val tagsCsv: String? = null,
)

@Singleton
class LedgerEditor
    @Inject
    constructor(
        private val transactionRunner: TransactionRunner,
        private val transactionDao: TransactionDao,
        private val accountDao: AccountDao,
        private val ingestion: TransactionIngestionRepository,
    ) {
        suspend fun recordManual(entry: ManualEntry): Long =
            transactionRunner.inTransaction {
                require(entry.amountCents > 0) { "Amount must be positive" }
                if (entry.type == TransactionType.TRANSFER) {
                    require(entry.counterAccountId != null && entry.counterAccountId != entry.accountId) {
                        "A transfer needs two different accounts"
                    }
                }
                val merchant =
                    entry.merchant.trim().ifEmpty {
                        if (entry.type == TransactionType.TRANSFER) "Transfer" else "Cash"
                    }
                val id =
                    transactionDao.insert(
                        TransactionEntity(
                            accountId = entry.accountId,
                            categoryId = entry.categoryId,
                            type = entry.type,
                            amountCents = entry.amountCents,
                            originalCurrency = "LKR",
                            originalAmountCents = entry.amountCents,
                            merchantRaw = merchant,
                            merchantClean = merchant,
                            note = entry.note?.trim()?.ifEmpty { null },
                            reportedBalanceCents = null,
                            smsHash = null,
                            source = TransactionSource.MANUAL,
                            timestamp = entry.timestamp,
                            counterAccountId =
                                if (entry.type ==
                                    TransactionType.TRANSFER
                                ) {
                                    entry.counterAccountId
                                } else {
                                    null
                                },
                            receiptImagePath = entry.receiptImagePath,
                        ),
                    )
                applyManualEffect(
                    entry.type,
                    entry.amountCents,
                    entry.accountId,
                    entry.counterAccountId,
                    entry.timestamp,
                )
                id
            }

        suspend fun deleteForUndo(id: Long): TransactionEntity? =
            transactionRunner.inTransaction {
                val existing = transactionDao.getById(id) ?: return@inTransaction null
                if (adjustsBalance(existing)) {
                    applyManualEffect(
                        type = existing.type,
                        amountCents = existing.amountCents,
                        accountId = existing.accountId,
                        counterAccountId = existing.counterAccountId,
                        timestamp = existing.timestamp,
                        reverse = true,
                    )
                }
                transactionDao.deleteById(id)
                existing
            }

        suspend fun restore(entity: TransactionEntity) {
            transactionRunner.inTransaction {
                transactionDao.insert(entity)
                if (adjustsBalance(entity)) {
                    applyManualEffect(
                        type = entity.type,
                        amountCents = entity.amountCents,
                        accountId = entity.accountId,
                        counterAccountId = entity.counterAccountId,
                        timestamp = entity.timestamp,
                    )
                }
            }
        }

        suspend fun saveDetails(edits: TransactionEdits) {
            val merchant = edits.merchantClean.trim()
            require(merchant.isNotEmpty()) { "Merchant name is blank" }
            val existing =
                transactionRunner.inTransaction {
                    val current = transactionDao.getById(edits.id) ?: return@inTransaction null
                    val accountsMoved =
                        current.accountId != edits.accountId ||
                            current.counterAccountId != edits.counterAccountId
                    if (adjustsBalance(current) && accountsMoved) {
                        applyManualEffect(
                            type = current.type,
                            amountCents = current.amountCents,
                            accountId = current.accountId,
                            counterAccountId = current.counterAccountId,
                            timestamp = current.timestamp,
                            reverse = true,
                        )
                        applyManualEffect(
                            type = current.type,
                            amountCents = current.amountCents,
                            accountId = edits.accountId,
                            counterAccountId = edits.counterAccountId,
                            timestamp = current.timestamp,
                        )
                    }
                    transactionDao.updateDetails(
                        id = edits.id,
                        merchantClean = merchant,
                        note = edits.note?.trim()?.ifEmpty { null },
                        accountId = edits.accountId,
                        categoryId = edits.categoryId,
                        counterAccountId = edits.counterAccountId,
                    )
                    transactionDao.updateTags(edits.id, normalizeTags(edits.tagsCsv))
                    current
                }
            if (edits.learnRule && edits.categoryId != null && existing != null) {
                val keywordSource = existing.merchantRaw.ifBlank { merchant }
                ingestion.learnMerchantRule(keywordSource, merchant, edits.categoryId)
            }
        }

        private suspend fun applyManualEffect(
            type: TransactionType,
            amountCents: Long,
            accountId: Long,
            counterAccountId: Long?,
            timestamp: Long,
            reverse: Boolean = false,
        ) {
            val sign = if (reverse) -1 else 1
            when (type) {
                TransactionType.DEBIT -> shift(accountId, -amountCents * sign, timestamp)
                TransactionType.CREDIT -> shift(accountId, amountCents * sign, timestamp)
                TransactionType.TRANSFER -> {
                    shift(accountId, -amountCents * sign, timestamp)
                    if (counterAccountId != null) {
                        shift(counterAccountId, amountCents * sign, timestamp)
                    }
                }
            }
        }

        private suspend fun shift(
            accountId: Long,
            delta: Long,
            timestamp: Long,
        ) {
            val account = accountDao.getById(accountId) ?: return
            accountDao.updateBalance(accountId, account.balanceCents + delta, timestamp)
        }

        private fun adjustsBalance(entity: TransactionEntity): Boolean =
            entity.source == TransactionSource.MANUAL && entity.reportedBalanceCents == null
    }
