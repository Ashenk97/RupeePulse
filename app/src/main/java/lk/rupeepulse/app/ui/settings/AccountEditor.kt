package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.ui.budgets.centsToInput

private val DAY_RANGE = 1..28

private class AccountForm(
    private val account: SettingsAccount,
) {
    var name by mutableStateOf(account.displayName)
    var balance by mutableStateOf(centsToInput(account.balanceCents))
    var limit by mutableStateOf(account.creditLimitCents?.let(::centsToInput).orEmpty())
    var statementDay by mutableStateOf(account.statementDayOfMonth?.toString().orEmpty())
    var dueDay by mutableStateOf(account.dueDayOfMonth?.toString().orEmpty())
    var archived by mutableStateOf(account.archived)

    val isCard: Boolean get() = account.type == AccountType.CREDIT_CARD

    private val balanceCents: Long? get() = parseAmountCents(balance)
    private val limitCents: Long? get() = if (limit.isBlank()) null else parseAmountCents(limit)

    private fun dayOrNull(text: String): Int? = text.toIntOrNull()?.takeIf { it in DAY_RANGE }

    private fun dayValid(text: String): Boolean = text.isBlank() || dayOrNull(text) != null

    private val daysValid: Boolean
        get() = !isCard || (dayValid(statementDay) && dayValid(dueDay))

    private val limitValid: Boolean
        get() = limit.isBlank() || limitCents != null

    val canSave: Boolean
        get() = name.isNotBlank() && balanceCents != null && limitValid && daysValid

    fun submit(onSave: (String, Long, Long?, Boolean, Int?, Int?) -> Unit) {
        val cents = balanceCents ?: return
        onSave(name, cents, limitCents, archived, dayOrNull(statementDay), dayOrNull(dueDay))
    }
}

@Composable
internal fun AccountEditor(
    account: SettingsAccount,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long?, Boolean, Int?, Int?) -> Unit,
) {
    val form = remember(account.id) { AccountForm(account) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text(account.displayName, color = PrimaryText) },
        text = { AccountFormFields(form) },
        confirmButton = {
            Button(
                onClick = { form.submit(onSave) },
                enabled = form.canSave,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
    )
}

@Composable
private fun AccountFormFields(form: AccountForm) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FormField(value = form.name, onValueChange = { form.name = it }, label = "Name")
        FormField(value = form.balance, onValueChange = { form.balance = it }, label = "Balance")
        if (form.isCard) {
            FormField(value = form.limit, onValueChange = { form.limit = it }, label = "Credit limit")
            FormField(
                value = form.statementDay,
                onValueChange = { form.statementDay = it },
                label = "Statement day (1–28)",
            )
            FormField(value = form.dueDay, onValueChange = { form.dueDay = it }, label = "Due day (1–28)")
        }
        ToggleRow(
            title = "Archived",
            detail = "Hidden from the dashboard",
            checked = form.archived,
            onChecked = { form.archived = it },
        )
    }
}
