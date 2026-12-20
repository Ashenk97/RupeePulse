package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.CreditCycle
import lk.rupeepulse.app.core.domain.UtilizationTone
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.ExpenseRose
import lk.rupeepulse.app.core.theme.MidnightCanvas
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.NavyBorderRim
import lk.rupeepulse.app.core.theme.NavyTrackMuted
import lk.rupeepulse.app.core.theme.TextMuted
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.core.theme.UtilizationAmber
import lk.rupeepulse.app.ui.dashboard.AccountCardUi
import lk.rupeepulse.app.ui.format.lkr

private data class BankSatin(
    val start: Color,
    val end: Color,
    val highlight: Color,
)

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
            Box(
                modifier =
                    Modifier
                        .width(CardWidth)
                        .height(CardHeight)
                        .fintechCard(CardRadius)
                        .clickable(onClick = onAddAccount),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = AquaCyan)
                    Spacer(Modifier.height(8.dp))
                    Text("+ Add Account", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
    val satin = bankSatin(account.bankCode)
    val shape = RoundedCornerShape(CardRadius)
    Box(
        modifier =
            Modifier
                .width(CardWidth)
                .height(CardHeight)
                .clip(shape)
                .drawBehind {
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors = listOf(satin.start, satin.end),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                    )
                    drawSatinArcs(satin.highlight)
                }.border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(NavyBorderRim, NavyTrackMuted)),
                    shape = shape,
                ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BankBadge(code = account.bankCode, highlight = satin.highlight)
                Spacer(Modifier.weight(1f))
                Text(account.syncedLabel, style = MaterialTheme.typography.labelMedium, color = TextMuted)
            }
            Text(maskedPan(account.maskedSuffix), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            AnimatedRupeeText(text = lkr(account.balanceCents), style = MoneyAmountStyle, color = TextPrimary)
            if (account.accountType == AccountType.CREDIT_CARD) {
                Spacer(Modifier.weight(1f))
                UtilizationBar(account.cycle)
                TextButton(
                    onClick = { onLogCardPayment(account.id) },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("Log payment", color = satin.highlight, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BankBadge(
    code: String,
    highlight: Color,
) {
    Text(
        text = code,
        style = MaterialTheme.typography.labelLarge,
        color = highlight,
        modifier =
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(highlight.copy(alpha = BADGE_ALPHA))
                .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun UtilizationBar(cycle: CreditCycle?) {
    val percent = cycle?.utilizationPercent
    val fraction = ((percent ?: 0).coerceIn(0, 100)) / 100f
    val color =
        when (cycle?.tone) {
            UtilizationTone.EMERALD -> AquaCyan
            UtilizationTone.AMBER -> UtilizationAmber
            UtilizationTone.CORAL -> ExpenseRose
            null -> TextMuted
        }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
            color = color,
            trackColor = MidnightCanvas.copy(alpha = TRACK_ALPHA),
            drawStopIndicator = {},
        )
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
                color = TextSecondary,
            )
        }
    }
}

private fun DrawScope.drawSatinArcs(highlight: Color) {
    val glow = highlight.copy(alpha = ARC_ALPHA)
    drawArc(
        color = glow,
        startAngle = ARC_START_A,
        sweepAngle = ARC_SWEEP_A,
        useCenter = false,
        topLeft = Offset(size.width * ARC_X_A, -size.height * ARC_Y_A),
        size = Size(size.width * ARC_SIZE_A, size.height * ARC_SIZE_A),
        style = Stroke(width = ARC_STROKE_A.dp.toPx()),
    )
    drawArc(
        color = glow.copy(alpha = ARC_ALPHA * ARC_FADE),
        startAngle = ARC_START_B,
        sweepAngle = ARC_SWEEP_B,
        useCenter = false,
        topLeft = Offset(-size.width * ARC_X_B, size.height * ARC_Y_B),
        size = Size(size.width * ARC_SIZE_BX, size.height * ARC_SIZE_BY),
        style = Stroke(width = ARC_STROKE_B.dp.toPx()),
    )
}

internal fun bankGlow(bankCode: String): Color = bankSatin(bankCode).highlight

private fun bankSatin(bankCode: String): BankSatin =
    when (bankCode.uppercase()) {
        "COMBANK" -> BankSatin(ComBankStart, ComBankEnd, ComBankHighlight)
        "SAMPATH" -> BankSatin(SampathStart, SampathEnd, SampathHighlight)
        "HNB" -> BankSatin(HnbStart, HnbEnd, HnbHighlight)
        "BOC" -> BankSatin(BocStart, BocEnd, BocHighlight)
        "FRIMI", "NTB" -> BankSatin(FrimiStart, FrimiEnd, FrimiHighlight)
        "CASH" -> BankSatin(CashStart, CashEnd, CashHighlight)
        else -> BankSatin(FallbackStart, FallbackEnd, FallbackHighlight)
    }

internal fun maskedPan(suffix: String): String {
    val digits = suffix.filter { it.isDigit() }
    val tail = if (digits.isNotEmpty()) digits.takeLast(4) else suffix.takeLast(4)
    return "•••• $tail"
}

private val CardWidth = 210.dp
private val CardHeight = 132.dp
private val CardRadius = 22.dp
private const val BADGE_ALPHA = 0.16f
private const val TRACK_ALPHA = 0.45f
private const val ARC_ALPHA = 0.18f
private const val ARC_FADE = 0.55f
private const val ARC_START_A = -20f
private const val ARC_SWEEP_A = 110f
private const val ARC_X_A = 0.35f
private const val ARC_Y_A = 0.25f
private const val ARC_SIZE_A = 0.9f
private const val ARC_STROKE_A = 18
private const val ARC_START_B = 120f
private const val ARC_SWEEP_B = 80f
private const val ARC_X_B = 0.2f
private const val ARC_Y_B = 0.35f
private const val ARC_SIZE_BX = 0.7f
private const val ARC_SIZE_BY = 0.8f
private const val ARC_STROKE_B = 12

private val ComBankStart = Color(0xFF0B1C2C)
private val ComBankEnd = Color(0xFF10283E)
private val ComBankHighlight = Color(0xFF22D3EE)
private val SampathStart = Color(0xFF0A2438)
private val SampathEnd = Color(0xFF163A58)
private val SampathHighlight = Color(0xFF3B82F6)
private val HnbStart = Color(0xFF08202C)
private val HnbEnd = Color(0xFF0E3A44)
private val HnbHighlight = Color(0xFF2DD4BF)
private val BocStart = Color(0xFF0C2236)
private val BocEnd = Color(0xFF1A3A5C)
private val BocHighlight = Color(0xFF06B6D4)
private val FrimiStart = Color(0xFF0D1E3A)
private val FrimiEnd = Color(0xFF1E3A5F)
private val FrimiHighlight = Color(0xFF60A5FA)
private val CashStart = Color(0xFF0B1C2C)
private val CashEnd = Color(0xFF13293D)
private val CashHighlight = Color(0xFF22D3EE)
private val FallbackStart = Color(0xFF0D1E2E)
private val FallbackEnd = Color(0xFF13293D)
private val FallbackHighlight = Color(0xFF22D3EE)
