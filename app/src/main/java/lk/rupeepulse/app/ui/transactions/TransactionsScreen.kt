package lk.rupeepulse.app.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.ui.components.BentoSegmentedPillRow
import lk.rupeepulse.app.ui.components.EmptySearchIllustration
import lk.rupeepulse.app.ui.components.EmptyTransactionsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.dashboard.TransactionRow
import lk.rupeepulse.app.ui.format.lkr

private data class LedgerToolbarModel(
    val query: String,
    val monthLabel: String,
    val filtersActive: Boolean,
    val kind: TxKind,
    val onQuery: (String) -> Unit,
    val onFilter: () -> Unit,
    val onKind: (TxKind) -> Unit,
    val onStep: (Int) -> Unit,
)

private data class LedgerActions(
    val onPaste: () -> Unit,
    val onOpenTransaction: (Long) -> Unit,
    val onDelete: (Long) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UnusedParameter")
fun TransactionsScreen(
    onOpenTransaction: (Long) -> Unit,
    onAdd: () -> Unit,
    onPaste: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var shownUndo by remember { mutableIntStateOf(0) }
    var filterOpen by remember { mutableStateOf(false) }
    ObserveUndo(state.undoToken, shownUndo, snackbarHostState, viewModel::undo) { shownUndo = it }
    TransactionsBody(
        state = state,
        snackbarHostState = snackbarHostState,
        actions =
            LedgerActions(
                onPaste = onPaste,
                onOpenTransaction = onOpenTransaction,
                onDelete = viewModel::delete,
            ),
        toolbar =
            LedgerToolbarModel(
                query = state.query,
                monthLabel = state.monthLabel,
                filtersActive = state.hasActiveFilters(),
                kind = state.kind,
                onQuery = viewModel::setQuery,
                onFilter = { filterOpen = true },
                onKind = viewModel::setKind,
                onStep = viewModel::shiftMonth,
            ),
    )
    if (filterOpen) {
        TransactionFilterBottomSheet(
            state = state,
            onDismiss = { filterOpen = false },
            onKind = viewModel::setKind,
            onScope = viewModel::selectScope,
            onTag = viewModel::setTag,
        )
    }
}

@Composable
private fun ObserveUndo(
    undoToken: Int,
    shownUndo: Int,
    host: SnackbarHostState,
    onUndo: () -> Unit,
    onShown: (Int) -> Unit,
) {
    LaunchedEffect(undoToken) {
        if (undoToken != 0 && undoToken != shownUndo) {
            onShown(undoToken)
            val result = host.showSnackbar("Removed from the ledger", actionLabel = "Undo")
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }
}

@Composable
private fun TransactionsBody(
    state: TransactionsUiState,
    snackbarHostState: SnackbarHostState,
    actions: LedgerActions,
    toolbar: LedgerToolbarModel,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
            LedgerToolbar(toolbar)
            if (state.showFilteredTotal) {
                Text(
                    text = "Filtered total ${lkr(state.filteredTotalCents)}",
                    color = SecondaryText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
            if (state.empty) {
                LedgerEmpty(query = state.query, onPaste = actions.onPaste)
            }
            LedgerList(state = state, actions = actions)
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun LedgerEmpty(
    query: String,
    onPaste: () -> Unit,
) {
    val searching = query.isNotBlank()
    OledEmptyState(
        illustration = { if (searching) EmptySearchIllustration() else EmptyTransactionsIllustration() },
        title = if (searching) "No matches" else "No transactions yet",
        subtitle =
            if (searching) {
                "Try a merchant, a month, or an amount such as over 10k."
            } else {
                "Bank SMS will land here as soon as a debit or credit arrives."
            },
        actionLabel = if (searching) null else "Paste SMS",
        onAction = if (searching) null else onPaste,
        modifier = Modifier.padding(horizontal = 20.dp),
    )
}

@Composable
private fun LedgerList(
    state: TransactionsUiState,
    actions: LedgerActions,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.lines, key = { it.key }) { line ->
            when (line) {
                is LedgerLine.Header -> DateHeader(line.title, line.netSpendCents)
                is LedgerLine.Item -> {
                    key(line.row.id) {
                        SwipeRow(line.row.id, actions.onDelete) {
                            TransactionRow(
                                transaction = line.row,
                                onClick = { actions.onOpenTransaction(line.row.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerToolbar(model: LedgerToolbarModel) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = model.query,
                onValueChange = model.onQuery,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search, or try pickme last month") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(16.dp),
            )
            Box {
                IconButton(onClick = model.onFilter) {
                    Icon(Icons.Outlined.FilterList, contentDescription = "Filter", tint = AquaCyan)
                }
                if (model.filtersActive) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(8.dp)
                                .background(AquaCyan, CircleShape),
                    )
                }
            }
        }
        BentoSegmentedPillRow(
            options = KIND_LABELS,
            selectedIndex = KIND_ORDER.indexOf(model.kind).coerceAtLeast(0),
            onSelect = { model.onKind(KIND_ORDER[it]) },
        )
        MonthStepper(label = model.monthLabel, onStep = model.onStep)
    }
}

@Composable
private fun MonthStepper(
    label: String,
    onStep: (Int) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(SurfaceCard, PillShape)
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onStep(-1) }) {
            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous", tint = PrimaryText)
        }
        Text(
            text = label.ifBlank { "This month" },
            style = MaterialTheme.typography.labelLarge,
            color = PrimaryText,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onStep(1) }) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next", tint = PrimaryText)
        }
    }
}

@Composable
private fun SwipeRow(
    id: Long,
    onDelete: (Long) -> Unit,
    content: @Composable () -> Unit,
) {
    val dismissState =
        rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    onDelete(id)
                    true
                } else {
                    false
                }
            },
        )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(ExpenseRed, RoundedCornerShape(16.dp))
                        .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = OledBlack)
            }
        },
    ) { content() }
}

@Composable
private fun DateHeader(
    title: String,
    netSpendCents: Long,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = PrimaryText,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = lkr(-netSpendCents, signed = true),
            style = MoneyAmountStyle,
            color =
                when {
                    netSpendCents > 0 -> ExpenseRed
                    netSpendCents < 0 -> IncomeGreen
                    else -> SecondaryText
                },
        )
    }
}

private fun TransactionsUiState.hasActiveFilters(): Boolean =
    kind != TxKind.ALL ||
        accountId != null ||
        accountLabel.contains("Liquid", ignoreCase = true) ||
        selectedTag != null

private val PillShape = RoundedCornerShape(percent = 50)
private val KIND_ORDER = listOf(TxKind.ALL, TxKind.EXPENSES, TxKind.INCOME, TxKind.TRANSFERS)
private val KIND_LABELS = listOf("All", "Costs", "Inflow", "Transfer")
