package lk.rupeepulse.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.domain.CreditCycle
import lk.rupeepulse.app.core.domain.UtilizationTone
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.UtilizationAmber
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.transactions.sheetFieldColors

@Composable
fun CreditCardDetailCard(
    bankCode: String,
    maskedSuffix: String,
    balanceCents: Long,
    cycle: CreditCycle?,
    onLogPayment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = cycle?.tone
    val barColor =
        when (tone) {
            UtilizationTone.EMERALD -> IncomeGreen
            UtilizationTone.AMBER -> UtilizationAmber
            UtilizationTone.CORAL -> ExpenseRed
            null -> SecondaryText
        }
    Surface(
        modifier = modifier.width(240.dp),
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(bankCode, style = MaterialTheme.typography.labelLarge, color = IncomeGreen)
            Text(maskedSuffix, style = MaterialTheme.typography.titleMedium, color = PrimaryText)
            Text(lkr(balanceCents), style = MoneyAmountStyle, color = PrimaryText)
            val percent = cycle?.utilizationPercent
            LinearProgressIndicator(
                progress = { ((percent ?: 0).coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = barColor,
                trackColor = Hairline,
            )
            Text(
                text = if (percent == null) "Set a credit limit" else "$percent% utilized",
                style = MaterialTheme.typography.labelMedium,
                color = barColor,
            )
            if (cycle?.daysUntilStatement != null) {
                Text(
                    text = "Unbilled ${lkr(cycle.unbilledCents)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                )
                Text(
                    text = "Statement ${lkr(cycle.statementBalanceCents)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                )
                Text(
                    text =
                        countdownLabel("Closes", cycle.daysUntilStatement) +
                            (cycle.daysUntilDue?.let { " · ${countdownLabel("Due", it)}" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryText,
                )
            } else {
                Text(
                    text = "Set the statement day in Settings",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                )
            }
            Button(
                onClick = onLogPayment,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Log Card Payment")
            }
        }
    }
}

@Composable
fun CardPaymentDialog(
    sources: List<AccountCardUi>,
    onDismiss: () -> Unit,
    onSave: (fromAccountId: Long, amountCents: Long) -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf("") }
    var fromId by rememberSaveable { mutableStateOf(sources.firstOrNull()?.id) }
    val cents = parseAmountCents(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text("Log Card Payment", color = PrimaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sources.isEmpty()) {
                    Text(
                        "Add a cash account to pay this card from.",
                        color = SecondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text("Pay from", color = SecondaryText, style = MaterialTheme.typography.labelLarge)
                    sources.forEach { source ->
                        FilterChip(
                            selected = source.id == fromId,
                            onClick = { fromId = source.id },
                            label = { Text("${source.bankCode} ${source.maskedSuffix}") },
                        )
                    }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount") },
                        singleLine = true,
                        colors = sheetFieldColors(),
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val payer = fromId
                    if (payer != null && cents != null) onSave(payer, cents)
                },
                enabled = fromId != null && cents != null && cents > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
    )
}

private fun countdownLabel(
    prefix: String,
    days: Int,
): String =
    when (days) {
        0 -> "$prefix today"
        1 -> "$prefix in 1 day"
        else -> "$prefix in $days days"
    }
