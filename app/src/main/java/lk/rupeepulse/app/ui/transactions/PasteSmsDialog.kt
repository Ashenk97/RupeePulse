package lk.rupeepulse.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.domain.PastePreview
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.paste.PasteSmsViewModel

@Composable
fun PasteSmsDialog(
    onDismiss: () -> Unit,
    viewModel: PasteSmsViewModel = hiltViewModel(),
) {
    var text by rememberSaveable { mutableStateOf("") }
    var previews by remember { mutableStateOf(emptyList<PastePreview>()) }
    val saved by viewModel.result.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text("Paste Bank SMS", color = PrimaryText) },
        text = {
            Column(
                modifier =
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Paste one or more alerts. Preview them before they hit the ledger.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        previews = emptyList()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Bank SMS") },
                    minLines = 4,
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                )
                previews.forEach { preview ->
                    val line =
                        if (preview.ignoredReason != null) {
                            preview.ignoredReason
                        } else {
                            val money = preview.amountCents?.let { lkr(it) } ?: ""
                            listOfNotNull(preview.merchant, money, preview.currency?.takeIf { it != "LKR" })
                                .joinToString(" · ")
                        }
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (preview.ignoredReason != null) ExpenseRed else PrimaryText,
                    )
                }
                saved?.let { summary ->
                    Text(
                        text =
                            "Added ${summary.addedCount} · Duplicates ${summary.duplicateCount} · " +
                                "Ignored ${summary.ignoredCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IncomeGreen,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (previews.isEmpty()) {
                        previews = viewModel.preview(text)
                    } else {
                        viewModel.paste(text)
                    }
                },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text(if (previews.isEmpty()) "Preview" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = SecondaryText)
            }
        },
    )
}
