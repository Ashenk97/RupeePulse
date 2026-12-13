package lk.rupeepulse.app.ui.transactions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.ui.components.EmptySearchIllustration
import lk.rupeepulse.app.ui.components.EmptyTransactionsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.components.TimeframeSelectorBar
import lk.rupeepulse.app.ui.dashboard.TransactionRow
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.security.writeTextFile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onOpenTransaction: (Long) -> Unit,
    onAdd: () -> Unit,
    onPaste: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch { writeTextFile(context, uri, viewModel.exportFilteredCsv()) }
        }
    val snackbarHostState = remember { SnackbarHostState() }
    var shownUndo by remember { mutableIntStateOf(0) }
    var accountMenu by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.undoToken) {
        if (state.undoToken != 0 && state.undoToken != shownUndo) {
            shownUndo = state.undoToken
            val result =
                snackbarHostState.showSnackbar(
                    message = "Removed from the ledger",
                    actionLabel = "Undo",
                )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undo()
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                placeholder = { Text("Search, or try pickme last month") },
                singleLine = true,
                colors = sheetFieldColors(),
                shape = RoundedCornerShape(16.dp),
            )
            if (state.tags.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.tags) { tag ->
                        FilterChip(
                            selected = state.selectedTag == tag,
                            onClick = { viewModel.setTag(tag) },
                            label = { Text(tag) },
                        )
                    }
                }
            }
            if (state.selectedTag != null) {
                Text(
                    text = "${state.selectedTag} spend ${lkr(state.tagSpendCents)}",
                    color = SecondaryText,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (state.pills.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.pills) { pill ->
                        Surface(
                            color = ElevatedContainer,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = pill,
                                color = PrimaryText,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
            if (state.showFilteredTotal) {
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    color = SurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = "Filtered Total: ${lkr(state.filteredTotalCents)}",
                        color = PrimaryText,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(TxKind.entries.toList()) { kind ->
                    FilterChip(
                        selected = state.kind == kind,
                        onClick = { viewModel.setKind(kind) },
                        label = {
                            Text(
                                when (kind) {
                                    TxKind.ALL -> "All"
                                    TxKind.EXPENSES -> "Expenses"
                                    TxKind.INCOME -> "Income"
                                    TxKind.TRANSFERS -> "Transfers"
                                },
                            )
                        },
                    )
                }
            }
            TimeframeSelectorBar(modifier = Modifier.padding(horizontal = 20.dp))
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    TextButton(onClick = { accountMenu = 1 }) {
                        Text(state.accountLabel, color = PrimaryText)
                    }
                    DropdownMenu(expanded = accountMenu == 1, onDismissRequest = { accountMenu = 0 }) {
                        state.accounts.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    viewModel.selectScope(
                                        when {
                                            option.liquidOnly -> AccountScope.Liquid
                                            option.id != null -> AccountScope.Account(option.id)
                                            else -> AccountScope.All
                                        },
                                    )
                                    accountMenu = 0
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { exportCsv.launch("rupeepulse-transactions.csv") }) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = "Export CSV", tint = IncomeGreen)
                }
                IconButton(onClick = onPaste) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste Bank SMS", tint = IncomeGreen)
                }
                IconButton(onClick = onAdd) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add", tint = IncomeGreen)
                }
            }
            if (state.empty) {
                val searching = state.query.isNotBlank()
                OledEmptyState(
                    illustration = {
                        if (searching) EmptySearchIllustration() else EmptyTransactionsIllustration()
                    },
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
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.lines, key = { it.key }) { line ->
                    when (line) {
                        is LedgerLine.Header -> DateHeader(line.title, line.netSpendCents)
                        is LedgerLine.Item -> {
                            key(line.row.id) {
                                val dismissState =
                                    rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                                viewModel.delete(line.row.id)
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
                                ) {
                                    TransactionRow(transaction = line.row, onClick = { onOpenTransaction(line.row.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
        )
    }
}

@Composable
private fun DateHeader(
    title: String,
    netSpendCents: Long,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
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
