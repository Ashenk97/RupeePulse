@file:OptIn(ExperimentalMaterial3Api::class)

package lk.rupeepulse.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary

@Composable
fun TransactionFilterBottomSheet(
    state: TransactionsUiState,
    onDismiss: () -> Unit,
    onKind: (TxKind) -> Unit,
    onScope: (AccountScope) -> Unit,
    onTag: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ElevatedContainer,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Filters", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            AccountFilterChips(state = state, onScope = onScope)
            TypeFilterChips(kind = state.kind, onKind = onKind)
            TagFilterChips(tags = state.tags, selected = state.selectedTag, onTag = onTag)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountFilterChips(
    state: TransactionsUiState,
    onScope: (AccountScope) -> Unit,
) {
    Text("Account", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.accounts.forEach { option ->
            FilterChip(
                selected = option.isSelected(state),
                onClick = { onScope(option.toScope()) },
                label = { Text(option.label) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeFilterChips(
    kind: TxKind,
    onKind: (TxKind) -> Unit,
) {
    Text("Type", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TxKind.entries.forEach { entry ->
            FilterChip(
                selected = kind == entry,
                onClick = { onKind(entry) },
                label = { Text(entry.label()) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagFilterChips(
    tags: List<String>,
    selected: String?,
    onTag: (String) -> Unit,
) {
    if (tags.isEmpty()) return
    Text("#Tags", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { tag ->
            FilterChip(
                selected = selected == tag,
                onClick = { onTag(tag) },
                label = { Text(tag) },
            )
        }
    }
}

private fun AccountOption.isSelected(state: TransactionsUiState): Boolean =
    when {
        liquidOnly -> state.accountLabel.contains("Liquid", ignoreCase = true)
        id != null -> state.accountId == id
        else -> state.accountId == null && !state.accountLabel.contains("Liquid", ignoreCase = true)
    }

private fun AccountOption.toScope(): AccountScope =
    when {
        liquidOnly -> AccountScope.Liquid
        id != null -> AccountScope.Account(id)
        else -> AccountScope.All
    }

private fun TxKind.label(): String =
    when (this) {
        TxKind.ALL -> "All"
        TxKind.EXPENSES -> "Expense"
        TxKind.INCOME -> "Income"
        TxKind.TRANSFERS -> "Transfer"
    }
