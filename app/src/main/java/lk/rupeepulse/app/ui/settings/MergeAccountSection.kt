@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.domain.AccountMaintenanceUseCase
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import javax.inject.Inject

@HiltViewModel
class AccountMergeViewModel
    @Inject
    constructor(
        accountDao: AccountDao,
        private val maintenance: AccountMaintenanceUseCase,
    ) : ViewModel() {
        val accounts: StateFlow<List<AccountEntity>> =
            accountDao
                .observeAllAccounts()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        fun merge(
            sourceId: Long,
            targetId: Long,
            onDone: (String) -> Unit,
        ) {
            viewModelScope.launch {
                val message =
                    try {
                        maintenance.mergeAccounts(sourceId, targetId)
                        "Accounts merged"
                    } catch (error: IllegalArgumentException) {
                        error.message ?: "Couldn't merge those accounts"
                    }
                onDone(message)
            }
        }
    }

@Composable
fun MergeAccountSection(viewModel: AccountMergeViewModel = hiltViewModel()) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    var sourceId by remember { mutableStateOf<Long?>(null) }
    var targetId by remember { mutableStateOf<Long?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    if (accounts.size < 2) {
        Text(
            text = "Nothing to merge. Each bank account or card is stored once.",
            color = SecondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    Text(
        text = "Use this only when the same bank account or card was saved twice.",
        color = SecondaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
    Text("Duplicate", color = SecondaryText, style = MaterialTheme.typography.labelMedium)
    AccountChips(
        accounts.filter { it.bankCode != DatabaseSeeder.CASH_WALLET_BANK },
        sourceId,
    ) { sourceId = it }
    Text("Keep", color = SecondaryText, style = MaterialTheme.typography.labelMedium)
    AccountChips(accounts, targetId) { targetId = it }
    notice?.let { Text(it, color = IncomeGreen, style = MaterialTheme.typography.labelMedium) }
    Button(
        onClick = { confirm = true },
        enabled = sourceId != null && targetId != null && sourceId != targetId,
        colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = OledBlack),
    ) { Text("Merge Duplicate Account") }
    if (confirm && sourceId != null && targetId != null) {
        MergeConfirmDialog(
            onDismiss = { confirm = false },
            onConfirm = {
                val source = sourceId ?: return@MergeConfirmDialog
                val target = targetId ?: return@MergeConfirmDialog
                confirm = false
                viewModel.merge(source, target) { message ->
                    notice = message
                    sourceId = null
                }
            },
        )
    }
}

@Composable
private fun MergeConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text("Merge these accounts?", color = PrimaryText) },
        text = {
            Text(
                "This cannot be undone. The duplicate account is deleted.",
                color = SecondaryText,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = OledBlack),
            ) { Text("Merge") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
    )
}

@Composable
private fun AccountChips(
    accounts: List<AccountEntity>,
    selected: Long?,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        accounts.forEach { account ->
            FilterChip(
                selected = account.id == selected,
                onClick = { onSelect(account.id) },
                label = { Text(account.displayName) },
            )
        }
    }
}
