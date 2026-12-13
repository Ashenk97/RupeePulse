package lk.rupeepulse.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import javax.inject.Inject

data class SeededCategory(
    val name: String,
    val colorHex: String,
    val isIncome: Boolean,
)

data class ShellUiState(
    val isDatabaseReady: Boolean = false,
    val categories: List<SeededCategory> = emptyList(),
    val merchantRuleCount: Int = 0,
)

@HiltViewModel
class ShellViewModel
    @Inject
    constructor(
        categoryDao: CategoryDao,
        merchantRuleDao: MerchantRuleDao,
    ) : ViewModel() {
        val uiState: StateFlow<ShellUiState> =
            combine(
                categoryDao.observeAll(),
                merchantRuleDao.observeAll(),
            ) { categories, rules ->
                ShellUiState(
                    isDatabaseReady = true,
                    categories =
                        categories.map { category ->
                            SeededCategory(
                                name = category.name,
                                colorHex = category.colorHex,
                                isIncome = category.isIncomeCategory,
                            )
                        },
                    merchantRuleCount = rules.size,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ShellUiState(),
            )
    }
