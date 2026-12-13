package lk.rupeepulse.app.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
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
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.LedgerEditor
import lk.rupeepulse.app.core.domain.ManualEntry
import lk.rupeepulse.app.core.domain.appendExpression
import lk.rupeepulse.app.core.domain.evaluateAmountCents
import lk.rupeepulse.app.core.theme.BalanceAmountStyle
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.ui.components.AnimatedRupeeText
import lk.rupeepulse.app.ui.format.lkr
import javax.inject.Inject

data class QuickEntrySeed(
    val categoryId: Long?,
    val accountId: Long?,
    val type: TransactionType,
)

data class QuickLedger(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
)

@HiltViewModel
class QuickCalculatorViewModel
    @Inject
    constructor(
        private val editor: LedgerEditor,
        accountDao: AccountDao,
        categoryDao: CategoryDao,
        private val clock: AppClock,
    ) : ViewModel() {
        val ledger: StateFlow<QuickLedger> =
            combine(accountDao.observeActiveAccounts(), categoryDao.observeAll()) { accounts, categories ->
                QuickLedger(accounts, categories)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), QuickLedger())

        fun save(
            entry: ManualEntry,
            onDone: () -> Unit,
        ) {
            viewModelScope.launch {
                editor.recordManual(entry.copy(timestamp = clock.now()))
                onDone()
            }
        }

        private companion object {
            const val STOP_MS = 5_000L
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongMethod")
@Composable
fun QuickCalculatorSheet(
    onDismiss: () -> Unit,
    seed: QuickEntrySeed,
    viewModel: QuickCalculatorViewModel = hiltViewModel(),
) {
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    var expression by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var showNote by rememberSaveable { mutableStateOf(false) }
    var transfer by rememberSaveable { mutableStateOf(seed.type == TransactionType.TRANSFER) }
    var accountId by rememberSaveable { mutableStateOf(seed.accountId) }
    var counterId by rememberSaveable { mutableStateOf<Long?>(null) }
    val category = ledger.categories.find { it.id == seed.categoryId }
    val fromId = accountId ?: ledger.accounts.firstOrNull()?.id
    val toId = counterId ?: ledger.accounts.firstOrNull { it.id != fromId }?.id
    val cents = evaluateAmountCents(expression)
    val type = if (transfer) TransactionType.TRANSFER else seed.type
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ElevatedContainer,
    ) {
        CalculatorForm(
            form =
                CalculatorFormState(
                    expression = expression,
                    cents = cents,
                    saveLabel = saveCaption(transfer, category?.name),
                    saveColor = if (type == TransactionType.CREDIT) IncomeGreen else ExpenseRed,
                    enabled = canSave(cents, fromId, transfer, toId),
                    bar =
                        CalculatorBarState(
                            accounts = ledger.accounts,
                            fromId = fromId,
                            toId = toId,
                            transfer = transfer,
                            note = note,
                            showNote = showNote,
                        ),
                ),
            actions =
                CalculatorFormActions(
                    onKey = { key -> expression = appendExpression(expression, key) },
                    onSave = {
                        val amount = cents ?: return@CalculatorFormActions
                        val account = fromId ?: return@CalculatorFormActions
                        viewModel.save(
                            ManualEntry(
                                type = type,
                                amountCents = amount,
                                merchant = if (transfer) "Transfer" else category?.name ?: "Cash",
                                accountId = account,
                                counterAccountId = if (transfer) toId else null,
                                categoryId = if (transfer) null else category?.id,
                                note = note,
                                timestamp = 0L,
                            ),
                            onDismiss,
                        )
                    },
                    bar =
                        CalculatorBarActions(
                            onAccount = { accountId = it },
                            onCounter = { counterId = it },
                            onTransfer = { transfer = it },
                            onShowNote = { showNote = true },
                            onNote = { note = it },
                        ),
                ),
        )
    }
}

private fun saveCaption(
    transfer: Boolean,
    categoryName: String?,
): String = if (transfer) "Save transfer" else "Save to ${categoryName ?: "Ledger"}"

private fun canSave(
    cents: Long?,
    fromId: Long?,
    transfer: Boolean,
    toId: Long?,
): Boolean {
    val amountReady = cents != null && cents > 0L
    val accountReady = fromId != null
    val targetReady = !transfer || toId != null
    val distinct = toId != fromId
    return amountReady && accountReady && targetReady && distinct
}

private data class CalculatorFormState(
    val expression: String,
    val cents: Long?,
    val saveLabel: String,
    val saveColor: androidx.compose.ui.graphics.Color,
    val enabled: Boolean,
    val bar: CalculatorBarState,
)

private data class CalculatorFormActions(
    val onKey: (String) -> Unit,
    val onSave: () -> Unit,
    val bar: CalculatorBarActions,
)

@Composable
private fun CalculatorForm(
    form: CalculatorFormState,
    actions: CalculatorFormActions,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SheetInset)
                .padding(bottom = SheetInset),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        Text(
            text = form.expression.ifBlank { "0" },
            style = MaterialTheme.typography.titleMedium,
            color = SecondaryText,
        )
        AnimatedRupeeText(
            text = lkr(form.cents ?: 0L),
            style = BalanceAmountStyle,
            color = PrimaryText,
        )
        CalculatorBar(state = form.bar, actions = actions.bar)
        ExpressionKeypad(onKey = actions.onKey)
        Button(
            onClick = actions.onSave,
            enabled = form.enabled,
            modifier = Modifier.fillMaxWidth(),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = form.saveColor,
                    contentColor = OledBlack,
                    disabledContainerColor = Hairline,
                    disabledContentColor = SecondaryText,
                ),
            shape = RoundedCornerShape(PillRadius),
        ) {
            Text(form.saveLabel)
        }
    }
}

private data class CalculatorBarState(
    val accounts: List<AccountEntity>,
    val fromId: Long?,
    val toId: Long?,
    val transfer: Boolean,
    val note: String,
    val showNote: Boolean,
)

private data class CalculatorBarActions(
    val onAccount: (Long) -> Unit,
    val onCounter: (Long) -> Unit,
    val onTransfer: (Boolean) -> Unit,
    val onShowNote: () -> Unit,
    val onNote: (String) -> Unit,
)

@Composable
private fun CalculatorBar(
    state: CalculatorBarState,
    actions: CalculatorBarActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(RowGap), verticalAlignment = Alignment.CenterVertically) {
            AccountPill(
                label = state.accounts.find { it.id == state.fromId }?.displayName ?: "Account",
                accounts = state.accounts,
                onSelect = actions.onAccount,
            )
            FilterChip(
                selected = state.transfer,
                onClick = { actions.onTransfer(!state.transfer) },
                label = { Text("Transfer") },
            )
            FilterChip(
                selected = state.note.isNotBlank(),
                onClick = actions.onShowNote,
                label = { Text(state.note.ifBlank { "Note" }) },
            )
        }
        if (state.transfer) {
            AccountPill(
                label = "To ${state.accounts.find { it.id == state.toId }?.displayName ?: "account"}",
                accounts = state.accounts,
                onSelect = actions.onCounter,
            )
        }
        if (state.showNote) {
            OutlinedTextField(
                value = state.note,
                onValueChange = actions.onNote,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Note") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(FieldRadius),
            )
        }
    }
}

@Composable
private fun AccountPill(
    label: String,
    accounts: List<AccountEntity>,
    onSelect: (Long) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(label, color = PrimaryText)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = { Text(account.displayName) },
                    onClick = {
                        onSelect(account.id)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
fun ExpressionKeypad(onKey: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
        KEY_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(RowGap)) {
                row.forEach { key ->
                    Surface(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(KeyHeight)
                                .clickable { onKey(key.token) },
                        color = SurfaceCard,
                        shape = RoundedCornerShape(KeyRadius),
                        border = BorderStroke(1.dp, Hairline),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(KeyHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (key.token == "⌫") {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = "Delete",
                                    tint = PrimaryText,
                                )
                            } else {
                                Text(
                                    text = key.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PrimaryText,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class KeyCap(
    val label: String,
    val token: String,
)

private val KEY_ROWS =
    listOf(
        listOf(KeyCap("7", "7"), KeyCap("8", "8"), KeyCap("9", "9"), KeyCap("÷", "/")),
        listOf(KeyCap("4", "4"), KeyCap("5", "5"), KeyCap("6", "6"), KeyCap("×", "*")),
        listOf(KeyCap("1", "1"), KeyCap("2", "2"), KeyCap("3", "3"), KeyCap("−", "-")),
        listOf(KeyCap("0", "0"), KeyCap(".", "."), KeyCap("⌫", "⌫"), KeyCap("+", "+")),
    )

private val SheetInset = 20.dp
private val RowGap = 8.dp
private val KeyHeight = 52.dp
private val KeyRadius = 14.dp
private val FieldRadius = 16.dp
private val PillRadius = 50.dp
