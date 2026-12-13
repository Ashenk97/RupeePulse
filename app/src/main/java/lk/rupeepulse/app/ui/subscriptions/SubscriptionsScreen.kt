package lk.rupeepulse.app.ui.subscriptions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.domain.dueInLabel
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.ui.components.EmptySubscriptionsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.format.lkr
import javax.inject.Inject

data class RenewalUi(
    val id: Long,
    val merchant: String,
    val amountCents: Long,
    val dueLabel: String,
    val cycleLabel: String,
    val overdue: Boolean,
    val installmentsLeft: Int? = null,
)

data class SubscriptionsUiState(
    val monthlyCents: Long = 0,
    val renewals: List<RenewalUi> = emptyList(),
)

@HiltViewModel
class SubscriptionsViewModel
    @Inject
    constructor(
        recurringItemDao: RecurringItemDao,
        clock: AppClock,
    ) : ViewModel() {
        private val recurringDao = recurringItemDao

        fun setRemaining(
            id: Long,
            raw: String,
        ) {
            val remaining = raw.trim().toIntOrNull()
            viewModelScope.launch { recurringDao.setRemainingInstallments(id, remaining) }
        }

        val uiState: StateFlow<SubscriptionsUiState> =
            combine(
                recurringItemDao.observeUpcoming(),
                recurringItemDao.observeMonthlyCommitmentCents(),
            ) { items, monthly ->
                val now = clock.now()
                SubscriptionsUiState(
                    monthlyCents = monthly,
                    renewals =
                        items.map { item ->
                            val label = dueInLabel(now, item.nextDueTimestamp)
                            RenewalUi(
                                id = item.id,
                                merchant = item.merchantClean,
                                amountCents = item.expectedAmountCents,
                                dueLabel = label,
                                cycleLabel =
                                    if (item.billingCycleDays ==
                                        7
                                    ) {
                                        "Weekly"
                                    } else {
                                        "Every ${item.billingCycleDays} days"
                                    },
                                overdue = label == "Overdue",
                                installmentsLeft = item.remainingInstallments,
                            )
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionsUiState())
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    onBack: () -> Unit,
    viewModel: SubscriptionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = OledBlack,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Subscriptions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = PrimaryText)
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = OledBlack,
                        titleContentColor = PrimaryText,
                    ),
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Hairline),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Monthly Fixed Bills", style = MaterialTheme.typography.titleMedium, color = SecondaryText)
                    Text(lkr(state.monthlyCents), style = MoneyAmountStyle, color = PrimaryText)
                }
            }
            if (state.renewals.isEmpty()) {
                OledEmptyState(
                    illustration = { EmptySubscriptionsIllustration() },
                    title = "No recurring bills yet",
                    subtitle = "A merchant that repeats about every month or week will show up here.",
                )
            }
            state.renewals.forEach { renewal ->
                RenewalCard(renewal, onRemaining = { viewModel.setRemaining(renewal.id, it) })
            }
        }
    }
}

@Composable
internal fun RenewalCard(
    renewal: RenewalUi,
    onRemaining: (String) -> Unit = {},
) {
    val badge = if (renewal.overdue) ExpenseRed else TransferBlue
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = ElevatedContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(renewal.merchant, style = MaterialTheme.typography.titleMedium, color = PrimaryText)
                    Text(renewal.cycleLabel, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
                    renewal.installmentsLeft?.let { left ->
                        Text(
                            "$left installments left",
                            style = MaterialTheme.typography.labelMedium,
                            color = SecondaryText,
                        )
                    }
                }
                Text(lkr(renewal.amountCents), style = MoneyAmountStyle, color = PrimaryText)
            }
            var draft by remember(renewal.id) { mutableStateOf(renewal.installmentsLeft?.toString().orEmpty()) }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.filter(Char::isDigit) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Installments left") },
                singleLine = true,
            )
            TextButton(onClick = { onRemaining(draft) }) { Text("Save installments", color = PrimaryText) }
            Surface(color = badge.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                Text(
                    text = renewal.dueLabel,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = badge,
                )
            }
        }
    }
}
