package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.CreditCycle
import lk.rupeepulse.app.core.domain.UtilizationTone
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue
import lk.rupeepulse.app.core.theme.UtilizationAmber
import lk.rupeepulse.app.ui.dashboard.AccountCardUi
import lk.rupeepulse.app.ui.format.lkr

private val SampathAmber = Color(0xFFFF8A3D)
private val BocGold = Color(0xFFD4AF37)
private val FrimiCyan = Color(0xFF22D3EE)

@Composable
fun BankCardDeck(
    accounts: List<AccountCardUi>,
    onAddAccount: () -> Unit,
    onLogCardPayment: (Long) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(accounts, key = { it.id }) { account ->
            BankCard(account = account, onLogCardPayment = onLogCardPayment)
        }
        item(key = "add-account") {
            Surface(
                modifier =
                    Modifier
                        .width(240.dp)
                        .height(210.dp)
                        .clickable(onClick = onAddAccount),
                color = SurfaceCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Hairline),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = IncomeGreen)
                    Spacer(Modifier.height(8.dp))
                    Text("+ Add Account", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
                }
            }
        }
    }
}

@Composable
private fun BankCard(
    account: AccountCardUi,
    onLogCardPayment: (Long) -> Unit,
) {
    val glow = bankGlow(account.bankCode)
    Surface(
        modifier =
            Modifier
                .width(240.dp)
                .height(210.dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(listOf(glow.copy(alpha = 0.85f), Color.Transparent)),
                        size = Size(size.width, 10.dp.toPx()),
                    )
                },
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    account.bankCode,
                    style = MaterialTheme.typography.labelLarge,
                    color = glow,
                    modifier = Modifier.weight(1f),
                )
                Text(account.syncedLabel, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
            }
            Text(maskedPan(account.maskedSuffix), style = MaterialTheme.typography.titleMedium, color = PrimaryText)
            AnimatedRupeeText(text = lkr(account.balanceCents), style = MoneyAmountStyle, color = PrimaryText)
            if (account.accountType == AccountType.CREDIT_CARD) {
                UtilizationArc(account.cycle)
                TextButton(onClick = { onLogCardPayment(account.id) }) {
                    Text("Log payment", color = IncomeGreen)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun UtilizationArc(cycle: CreditCycle?) {
    val percent = cycle?.utilizationPercent
    val fraction = ((percent ?: 0).coerceIn(0, 100)) / 100f
    val color =
        when (cycle?.tone) {
            UtilizationTone.EMERALD -> IncomeGreen
            UtilizationTone.AMBER -> UtilizationAmber
            UtilizationTone.CORAL -> ExpenseRed
            null -> SecondaryText
        }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(modifier = Modifier.size(52.dp)) {
            val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = Hairline,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                style = stroke,
            )
            drawArc(
                color = color,
                startAngle = 150f,
                sweepAngle = 240f * fraction,
                useCenter = false,
                topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                style = stroke,
            )
        }
        Column {
            Text(
                text = if (percent == null) "Set a credit limit" else "$percent% utilized",
                style = MaterialTheme.typography.labelMedium,
                color = color,
            )
            val closes = cycle?.daysUntilStatement
            if (closes != null) {
                val due = cycle.daysUntilDue?.let { " · Due ${it}d" } ?: ""
                Text(
                    text = "Closes ${closes}d$due",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                )
            }
        }
    }
}

internal fun bankGlow(bankCode: String): Color =
    when (bankCode.uppercase()) {
        "COMBANK" -> TransferBlue
        "SAMPATH" -> SampathAmber
        "HNB" -> IncomeGreen
        "BOC" -> BocGold
        "FRIMI" -> FrimiCyan
        else -> Hairline
    }

internal fun maskedPan(suffix: String): String {
    val digits = suffix.filter { it.isDigit() }
    val tail = if (digits.isNotEmpty()) digits.takeLast(4) else suffix.takeLast(4)
    return "•••• $tail"
}
