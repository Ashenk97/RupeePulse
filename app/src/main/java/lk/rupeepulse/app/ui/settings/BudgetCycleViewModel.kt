package lk.rupeepulse.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.domain.DEFAULT_CYCLE_DAY
import lk.rupeepulse.app.core.security.SettingsPreferences
import javax.inject.Inject

@HiltViewModel
class BudgetCycleViewModel
    @Inject
    constructor(
        private val settings: SettingsPreferences,
    ) : ViewModel() {
        val startDay: StateFlow<Int> =
            settings.budgetCycleStartDay.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_MS),
                DEFAULT_CYCLE_DAY,
            )

        fun setDay(day: Int) {
            viewModelScope.launch { settings.setBudgetCycleStartDay(day) }
        }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }
