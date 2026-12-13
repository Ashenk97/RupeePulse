package lk.rupeepulse.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.domain.SplitManager
import lk.rupeepulse.app.core.domain.SplitOutcome
import lk.rupeepulse.app.core.domain.SplitShare
import lk.rupeepulse.app.core.domain.equalSplitAmounts
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.domain.planSplit
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue
import lk.rupeepulse.app.ui.format.lkr
import javax.inject.Inject

private data class FriendDraft(
    val name: String,
    val amountText: String,
)

@HiltViewModel
class SplitExpenseViewModel
    @Inject
    constructor(
        private val splitManager: SplitManager,
    ) : ViewModel() {
        private val message = MutableStateFlow<String?>(null)
        val notice: StateFlow<String?> = message

        fun save(
            transactionId: Long,
            shares: List<SplitShare>,
            onDone: () -> Unit,
        ) {
            viewModelScope.launch {
                when (val outcome = splitManager.replaceSplit(transactionId, shares)) {
                    is SplitOutcome.Saved -> onDone()
                    is SplitOutcome.Rejected -> message.value = outcome.reason
                    is SplitOutcome.Settled -> Unit
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitExpenseSheet(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    viewModel: SplitExpenseViewModel = hiltViewModel(),
) {
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var people by remember(transaction.id) { mutableIntStateOf(2) }
    val drafts = remember(transaction.id) { mutableStateListOf(FriendDraft("", "")) }
    val fields = sheetFieldColors()

    fun applyEqual(count: Int) {
        val amounts = equalSplitAmounts(transaction.amountCents, count) ?: return
        while (drafts.size < amounts.size) drafts.add(FriendDraft("", ""))
        while (drafts.size > amounts.size) drafts.removeAt(drafts.lastIndex)
        amounts.forEachIndexed { index, cents ->
            drafts[index] = drafts[index].copy(amountText = centsToPlain(cents))
        }
    }
    LaunchedEffect(transaction.id) { applyEqual(people) }
    val parsed =
        drafts.map { draft ->
            val cents = parseAmountCents(draft.amountText)
            if (cents == null) null else SplitShare(draft.name, cents)
        }
    val plan =
        if (parsed.all { it != null }) {
            planSplit(transaction.amountCents, parsed.filterNotNull())
        } else {
            null
        }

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
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Split bill", style = MaterialTheme.typography.titleLarge, color = PrimaryText)
            Text(
                text = lkr(transaction.amountCents),
                style = MaterialTheme.typography.titleMedium,
                color = SecondaryText,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Split Equally",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    if (people > 2) {
                        people -= 1
                        applyEqual(people)
                    }
                }) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Fewer people", tint = PrimaryText)
                }
                Text("$people people", color = PrimaryText, style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = {
                    if (people < 10) {
                        people += 1
                        applyEqual(people)
                    }
                }) {
                    Icon(Icons.Outlined.Add, contentDescription = "More people", tint = PrimaryText)
                }
            }
            Text(
                text = "Including you. Edit a field to set a custom share.",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
            drafts.forEachIndexed { index, draft ->
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { drafts[index] = draft.copy(name = it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Friend ${index + 1}") },
                    singleLine = true,
                    colors = fields,
                    shape = RoundedCornerShape(16.dp),
                )
                OutlinedTextField(
                    value = draft.amountText,
                    onValueChange = { drafts[index] = drafts[index].copy(amountText = it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Owed LKR") },
                    singleLine = true,
                    colors = fields,
                    shape = RoundedCornerShape(16.dp),
                )
            }
            Surface(
                color = TransferBlue.copy(alpha = 0.12f),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    text = "Owed to Me  ${plan?.let {
                        lkr(
                            it.shares.sumOf { share ->
                                share.owedAmountCents
                            },
                        )
                    } ?: "—"}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = TransferBlue,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Hairline),
            ) {
                Text(
                    text = "Your share  ${plan?.let { lkr(it.yourShareCents) } ?: "—"}",
                    modifier = Modifier.padding(16.dp),
                    color = PrimaryText,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            notice?.let { message ->
                Text(message, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = {
                    val shares = plan?.shares ?: return@Button
                    viewModel.save(transaction.id, shares, onDismiss)
                },
                enabled = plan != null,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Save split")
            }
        }
    }
}

private fun centsToPlain(cents: Long): String {
    val rupees = cents / 100
    val fraction = (cents % 100).toString().padStart(2, '0')
    return "$rupees.$fraction"
}
