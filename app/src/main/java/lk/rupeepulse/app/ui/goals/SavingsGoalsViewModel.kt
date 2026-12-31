package lk.rupeepulse.app.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.SavingsGoalDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.SavingsGoalEntity
import lk.rupeepulse.app.core.domain.goalRingFraction
import lk.rupeepulse.app.core.domain.requiredMonthlyCents
import lk.rupeepulse.app.core.time.AppClock
import java.time.Instant
import javax.inject.Inject

data class SavingsGoalUi(
    val id: Long,
    val title: String,
    val iconName: String,
    val colorHex: String,
    val targetAmountCents: Long,
    val savedAmountCents: Long,
    val monthlyCents: Long?,
    val progress: Float,
    val targetDateMillis: Long?,
    val linkedAccountId: Long?,
)

data class SavingsGoalsUiState(
    val goals: List<SavingsGoalUi> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
)

@HiltViewModel
class SavingsGoalsViewModel
    @Inject
    constructor(
        private val savingsGoalDao: SavingsGoalDao,
        private val accountDao: AccountDao,
        private val clock: AppClock,
    ) : ViewModel() {
        val ui: StateFlow<SavingsGoalsUiState> =
            combine(
                savingsGoalDao.observeAll(),
                accountDao.observeActiveAccounts(),
            ) { goals, accounts ->
                val today = Instant.ofEpochMilli(clock.now()).atZone(clock.zone()).toLocalDate()
                SavingsGoalsUiState(
                    goals =
                        goals.map { goal ->
                            SavingsGoalUi(
                                id = goal.id,
                                title = goal.title,
                                iconName = goal.iconName,
                                colorHex = goal.colorHex,
                                targetAmountCents = goal.targetAmountCents,
                                savedAmountCents = goal.savedAmountCents,
                                monthlyCents =
                                    requiredMonthlyCents(
                                        savedAmountCents = goal.savedAmountCents,
                                        targetAmountCents = goal.targetAmountCents,
                                        targetDateMillis = goal.targetDateMillis,
                                        today = today,
                                        zone = clock.zone(),
                                    ),
                                progress = goalRingFraction(goal.savedAmountCents, goal.targetAmountCents),
                                targetDateMillis = goal.targetDateMillis,
                                linkedAccountId = goal.linkedAccountId,
                            )
                        },
                    accounts = accounts,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavingsGoalsUiState())

        fun create(
            title: String,
            targetAmountCents: Long,
            monthsAhead: Int?,
            linkedAccountId: Long?,
        ) {
            val name = title.trim()
            if (name.isEmpty() || targetAmountCents <= 0L) return
            viewModelScope.launch {
                val today = Instant.ofEpochMilli(clock.now()).atZone(clock.zone()).toLocalDate()
                val targetDate =
                    monthsAhead?.let { months ->
                        today
                            .plusMonths(months.toLong())
                            .atStartOfDay(clock.zone())
                            .toInstant()
                            .toEpochMilli()
                    }
                savingsGoalDao.insert(
                    SavingsGoalEntity(
                        title = name,
                        iconName = "savings",
                        colorHex = "#38BDF8",
                        targetAmountCents = targetAmountCents,
                        savedAmountCents = 0L,
                        targetDateMillis = targetDate,
                        linkedAccountId = linkedAccountId,
                    ),
                )
            }
        }

        fun addFunds(
            id: Long,
            amountCents: Long,
        ) {
            if (amountCents <= 0L) return
            viewModelScope.launch { savingsGoalDao.contribute(id, amountCents) }
        }

        fun update(
            id: Long,
            title: String,
            targetAmountCents: Long,
            monthsChoice: Int,
            linkedAccountId: Long?,
        ) {
            val name = title.trim()
            if (name.isEmpty() || targetAmountCents <= 0L) return
            viewModelScope.launch {
                val current = savingsGoalDao.getById(id) ?: return@launch
                val targetDate =
                    when (monthsChoice) {
                        KEEP_TARGET_DATE -> current.targetDateMillis
                        CLEAR_TARGET_DATE -> null
                        else -> monthsFromNow(monthsChoice)
                    }
                savingsGoalDao.updateDetails(id, name, targetAmountCents, targetDate, linkedAccountId)
            }
        }

        fun monthsFromNow(months: Int): Long {
            val today = Instant.ofEpochMilli(clock.now()).atZone(clock.zone()).toLocalDate()
            return today
                .plusMonths(months.toLong())
                .atStartOfDay(clock.zone())
                .toInstant()
                .toEpochMilli()
        }

        fun delete(id: Long) {
            viewModelScope.launch { savingsGoalDao.deleteById(id) }
        }

        private companion object {
            const val KEEP_TARGET_DATE = -1
            const val CLEAR_TARGET_DATE = 0
        }
    }
