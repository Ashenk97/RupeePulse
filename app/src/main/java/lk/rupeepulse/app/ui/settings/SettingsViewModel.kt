package lk.rupeepulse.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.ExchangeRateStore
import lk.rupeepulse.app.core.domain.FxDefaults
import lk.rupeepulse.app.core.domain.IngestionOutcome
import lk.rupeepulse.app.core.domain.TransactionIngestionRepository
import lk.rupeepulse.app.core.security.BackupExportManager
import lk.rupeepulse.app.core.security.BackupFormatException
import lk.rupeepulse.app.core.security.DEFAULT_LOCK_GRACE_MINUTES
import lk.rupeepulse.app.core.security.DatabaseKeyManager
import lk.rupeepulse.app.core.security.KeystoreBacking
import lk.rupeepulse.app.core.security.PrivacyPreferences
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.debug.BankSmsPreset
import java.math.BigDecimal
import javax.inject.Inject

data class SettingsAccount(
    val id: Long,
    val displayName: String,
    val type: AccountType,
    val balanceCents: Long,
    val creditLimitCents: Long?,
    val archived: Boolean,
    val statementDayOfMonth: Int? = null,
    val dueDayOfMonth: Int? = null,
)

data class SettingsRule(
    val id: Long,
    val keyword: String,
    val cleanName: String,
    val categoryName: String,
    val learned: Boolean,
)

data class SettingsCategory(
    val id: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val income: Boolean,
)

data class SettingsUiState(
    val accounts: List<SettingsAccount> = emptyList(),
    val categories: List<SettingsCategory> = emptyList(),
    val rules: List<SettingsRule> = emptyList(),
    val biometricEnabled: Boolean = false,
    val hideBalances: Boolean = false,
    val frostedDaylight: Boolean = false,
    val lockGraceMinutes: Int = DEFAULT_LOCK_GRACE_MINUTES,
    val rates: Map<String, String> = emptyMap(),
    val notice: String? = null,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val accountDao: AccountDao,
        private val categoryDao: CategoryDao,
        private val merchantRuleDao: MerchantRuleDao,
        private val privacy: PrivacyPreferences,
        private val rates: ExchangeRateStore,
        private val backup: BackupExportManager,
        private val keys: DatabaseKeyManager,
        private val ingestion: TransactionIngestionRepository,
        private val clock: AppClock,
    ) : ViewModel() {
        private val rateText = MutableStateFlow<Map<String, String>>(emptyMap())
        private val notice = MutableStateFlow<String?>(null)

        val uiState: StateFlow<SettingsUiState> =
            combine(
                combine(
                    accountDao.observeAllAccounts(),
                    merchantRuleDao.observeAll(),
                    categoryDao.observeAll(),
                ) { accounts, rules, categories ->
                    LedgerLists(accounts, rules, categories)
                },
                combine(
                    privacy.biometricLockEnabled,
                    privacy.hideBalances,
                    privacy.lockGraceMinutes,
                    privacy.frostedDaylight,
                ) { biometric, hidden, grace, daylight ->
                    PrivacyBits(biometric, hidden, grace, daylight)
                },
                rateText,
                notice,
            ) { lists, privacyBits, fx, message ->
                val names = lists.categories.associate { it.id to it.name }
                SettingsUiState(
                    categories =
                        lists.categories.map { category ->
                            SettingsCategory(
                                id = category.id,
                                name = category.name,
                                iconName = category.iconName,
                                colorHex = category.colorHex,
                                income = category.isIncomeCategory,
                            )
                        },
                    accounts =
                        lists.accounts.map { account ->
                            SettingsAccount(
                                id = account.id,
                                displayName = account.displayName,
                                type = account.accountType,
                                balanceCents = account.balanceCents,
                                creditLimitCents = account.creditLimitCents,
                                archived = account.isArchived,
                                statementDayOfMonth = account.statementDayOfMonth,
                                dueDayOfMonth = account.dueDayOfMonth,
                            )
                        },
                    rules =
                        lists.rules.map { rule ->
                            SettingsRule(
                                id = rule.id,
                                keyword = rule.keyword,
                                cleanName = rule.cleanName,
                                categoryName = names[rule.categoryId] ?: "Category",
                                learned = rule.isUserOverride,
                            )
                        },
                    biometricEnabled = privacyBits.biometric,
                    hideBalances = privacyBits.hidden,
                    frostedDaylight = privacyBits.daylight,
                    lockGraceMinutes = privacyBits.graceMinutes,
                    rates = fx,
                    notice = message,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

        init {
            viewModelScope.launch {
                rateText.value =
                    FxDefaults.rates.keys.associateWith { code ->
                        rates.lkrPerUnit(code).toPlainString()
                    }
            }
        }

        fun keystoreBacking(): KeystoreBacking = keys.keystoreBacking()

        fun setBiometricLock(enabled: Boolean) {
            viewModelScope.launch { privacy.setBiometricLockEnabled(enabled) }
        }

        fun setHideBalances(hidden: Boolean) {
            viewModelScope.launch { privacy.setHideBalances(hidden) }
        }

        fun setFrostedDaylight(enabled: Boolean) {
            viewModelScope.launch { privacy.setFrostedDaylight(enabled) }
        }

        fun setLockGraceMinutes(minutes: Int) {
            viewModelScope.launch { privacy.setLockGraceMinutes(minutes) }
        }

        fun saveAccount(
            id: Long,
            displayName: String,
            balanceCents: Long,
            creditLimitCents: Long?,
            archived: Boolean,
            statementDay: Int?,
            dueDay: Int?,
        ) {
            val name = displayName.trim()
            if (name.isEmpty()) return
            viewModelScope.launch {
                val current = accountDao.getById(id) ?: return@launch
                accountDao.update(
                    current.copy(
                        displayName = name,
                        balanceCents = balanceCents,
                        creditLimitCents =
                            if (current.accountType == AccountType.CREDIT_CARD) {
                                creditLimitCents
                            } else {
                                null
                            },
                        statementDayOfMonth =
                            if (current.accountType == AccountType.CREDIT_CARD) {
                                statementDay?.takeIf { it in 1..28 }
                            } else {
                                null
                            },
                        dueDayOfMonth =
                            if (current.accountType == AccountType.CREDIT_CARD) {
                                dueDay?.takeIf { it in 1..28 }
                            } else {
                                null
                            },
                        isArchived = archived,
                    ),
                )
            }
        }

        fun saveCategory(draft: CategoryDraft) {
            val name = draft.name.trim()
            if (name.isEmpty()) return
            viewModelScope.launch {
                val existing = draft.id?.let { id -> categoryDao.getAll().find { it.id == id } }
                if (existing == null) {
                    categoryDao.insert(
                        CategoryEntity(
                            name = name,
                            iconName = draft.iconName,
                            colorHex = draft.colorHex,
                            monthlyBudgetCents = 0,
                            isIncomeCategory = draft.income,
                        ),
                    )
                } else {
                    categoryDao.update(
                        existing.copy(
                            name = name,
                            iconName = draft.iconName,
                            colorHex = draft.colorHex,
                            isIncomeCategory = draft.income,
                        ),
                    )
                }
            }
        }

        fun deleteRule(id: Long) {
            viewModelScope.launch { merchantRuleDao.deleteById(id) }
        }

        fun saveRate(
            currency: String,
            text: String,
        ) {
            val parsed = text.trim().toBigDecimalOrNull()
            if (parsed == null || parsed.signum() <= 0) {
                notice.value = "Enter a positive rate for $currency"
                return
            }
            viewModelScope.launch {
                rates.updateRate(currency, parsed)
                rateText.value = rateText.value + (currency to parsed.toPlainString())
                notice.value = "$currency rate saved"
            }
        }

        suspend fun exportAllCsv(): String = backup.exportCsv()

        suspend fun exportBackup(): String = backup.exportBackup()

        suspend fun restore(raw: String) {
            try {
                backup.restore(raw)
                notice.value = "Backup restored"
            } catch (error: BackupFormatException) {
                notice.value = error.message
            }
        }

        fun clearNotice() {
            notice.value = null
        }

        fun simulateBankSms(preset: BankSmsPreset) {
            viewModelScope.launch {
                val now = clock.now()
                notice.value =
                    when (val outcome = ingestion.ingestSms(preset.sender, preset.body(now), now)) {
                        is IngestionOutcome.Recorded -> "${preset.label}: logged ${outcome.merchantClean}"
                        is IngestionOutcome.Duplicate -> "${preset.label}: already in the ledger"
                        is IngestionOutcome.Ignored -> "${preset.label}: ${outcome.reason}"
                    }
            }
        }
    }

private data class LedgerLists(
    val accounts: List<AccountEntity>,
    val rules: List<MerchantRuleEntity>,
    val categories: List<CategoryEntity>,
)

private data class PrivacyBits(
    val biometric: Boolean,
    val hidden: Boolean,
    val graceMinutes: Int,
    val daylight: Boolean,
)

private fun String.toBigDecimalOrNull(): BigDecimal? =
    try {
        BigDecimal(this)
    } catch (_: NumberFormatException) {
        null
    }
