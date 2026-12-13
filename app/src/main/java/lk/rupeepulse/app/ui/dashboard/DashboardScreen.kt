@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.AccountScopeHolder
import lk.rupeepulse.app.core.domain.PaydayRuleEngine
import lk.rupeepulse.app.core.theme.BalanceAmountStyle
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.RupeePulseTheme
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue
import lk.rupeepulse.app.service.NotificationAccessHelper
import lk.rupeepulse.app.ui.components.AccountScopeMenu
import lk.rupeepulse.app.ui.components.AnimatedRupeeText
import lk.rupeepulse.app.ui.components.BankCardDeck
import lk.rupeepulse.app.ui.components.CashflowPulseChart
import lk.rupeepulse.app.ui.components.EmptyAccountsIllustration
import lk.rupeepulse.app.ui.components.EmptyTransactionsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.components.RadialCategoryHub
import lk.rupeepulse.app.ui.components.RadialHubModel
import lk.rupeepulse.app.ui.components.TimeframeSelectorBar
import lk.rupeepulse.app.ui.format.LocalHideBalances
import lk.rupeepulse.app.ui.format.categoryIcon
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.goals.SavingsGoalsSection
import lk.rupeepulse.app.ui.settings.BatteryOptimizationBanner
import lk.rupeepulse.app.ui.transactions.QuickCalculatorSheet
import lk.rupeepulse.app.ui.transactions.QuickEntrySeed

@Suppress("MatchingDeclarationName")
internal data class DashboardHubActions(
    val onScope: (AccountScope) -> Unit,
    val onCategory: (Long, Boolean) -> Unit,
)

internal val LocalDashboardHub =
    staticCompositionLocalOf {
        DashboardHubActions(onScope = {}, onCategory = { _, _ -> })
    }

@Composable
fun DashboardScreen(
    onAddAccount: () -> Unit,
    onAddExpense: () -> Unit,
    onPasteSms: () -> Unit,
    onTransfer: () -> Unit,
    onTransaction: (Long) -> Unit,
    onToggleHideBalances: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var payingCardId by remember { mutableStateOf<Long?>(null) }
    var quickSeed by remember { mutableStateOf<QuickEntrySeed?>(null) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val notificationPermission =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { }
    DisposableEffect(lifecycleOwner, context) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.onHostResume(NotificationAccessHelper.isAccessGranted(context))
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DashboardLayers(
        state = state,
        clicks =
            DashboardClicks(
                onAddAccount = onAddAccount,
                onAddExpense = onAddExpense,
                onPasteSms = onPasteSms,
                onTransfer = onTransfer,
                onTransaction = onTransaction,
                onToggleHideBalances = onToggleHideBalances,
                onGrantAccess = {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    context.startActivity(NotificationAccessHelper.settingsIntent())
                },
                onLogCardPayment = { payingCardId = it },
                onQuickSeed = { quickSeed = it },
                onPayingCard = { payingCardId = it },
            ),
        viewModel = viewModel,
        quickSeed = quickSeed,
        payingCardId = payingCardId,
    )
}

private data class DashboardClicks(
    val onAddAccount: () -> Unit,
    val onAddExpense: () -> Unit,
    val onPasteSms: () -> Unit,
    val onTransfer: () -> Unit,
    val onTransaction: (Long) -> Unit,
    val onToggleHideBalances: () -> Unit,
    val onGrantAccess: () -> Unit,
    val onLogCardPayment: (Long) -> Unit,
    val onQuickSeed: (QuickEntrySeed?) -> Unit,
    val onPayingCard: (Long?) -> Unit,
)

@Composable
private fun DashboardLayers(
    state: DashboardUiState,
    clicks: DashboardClicks,
    viewModel: DashboardViewModel,
    quickSeed: QuickEntrySeed?,
    payingCardId: Long?,
) {
    CompositionLocalProvider(
        LocalDashboardHub provides
            DashboardHubActions(
                onScope = AccountScopeHolder::select,
                onCategory = { categoryId, income ->
                    val scoped = AccountScopeHolder.current.value
                    clicks.onQuickSeed(
                        QuickEntrySeed(
                            categoryId = categoryId,
                            accountId = (scoped as? AccountScope.Account)?.id,
                            type = if (income) TransactionType.CREDIT else TransactionType.DEBIT,
                        ),
                    )
                },
            ),
    ) {
        DashboardContent(
            state = state,
            onDismissPermission = viewModel::dismissPermissionCard,
            onGrantAccess = clicks.onGrantAccess,
            onAddAccount = clicks.onAddAccount,
            onAddExpense = clicks.onAddExpense,
            onPasteSms = clicks.onPasteSms,
            onTransfer = clicks.onTransfer,
            onTransaction = clicks.onTransaction,
            onToggleHideBalances = clicks.onToggleHideBalances,
            onLogCardPayment = clicks.onLogCardPayment,
            onDismissPayday = viewModel::dismissPayday,
            goals = { SavingsGoalsSection(Modifier.padding(horizontal = 20.dp)) },
        )
    }
    quickSeed?.let { seed ->
        QuickCalculatorSheet(onDismiss = { clicks.onQuickSeed(null) }, seed = seed)
    }
    val payingCard = state.accounts.find { it.id == payingCardId }
    if (payingCard != null) {
        CardPaymentDialog(
            sources = state.accounts.filter { it.accountType != AccountType.CREDIT_CARD },
            onDismiss = { clicks.onPayingCard(null) },
            onSave = { fromId, cents ->
                viewModel.logCardPayment(payingCard.id, fromId, cents)
                clicks.onPayingCard(null)
            },
        )
    }
}

@Composable
internal fun DashboardContent(
    state: DashboardUiState,
    onDismissPermission: () -> Unit,
    onGrantAccess: () -> Unit,
    onAddAccount: () -> Unit,
    onAddExpense: () -> Unit,
    onPasteSms: () -> Unit,
    onTransfer: () -> Unit,
    onTransaction: (Long) -> Unit,
    onToggleHideBalances: () -> Unit = {},
    onLogCardPayment: (Long) -> Unit = {},
    onDismissPayday: () -> Unit = {},
    goals: @Composable () -> Unit = {},
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!LocalInspectionMode.current) {
            BatteryOptimizationBanner(modifier = Modifier.padding(horizontal = 20.dp))
        }
        if (state.showPermissionCard) {
            PermissionCard(
                onDismiss = onDismissPermission,
                onGrantAccess = onGrantAccess,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        if (state.paydayAmountCents != null) {
            PaydayBanner(
                amountCents = state.paydayAmountCents,
                onDismiss = onDismissPayday,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        val hub = LocalDashboardHub.current
        AccountScopeMenu(
            label = state.scopeLabel,
            choices = state.scopeChoices,
            onSelect = hub.onScope,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        TimeframeSelectorBar(modifier = Modifier.padding(horizontal = 20.dp))
        if (state.cycleLabel.isNotEmpty()) {
            Text(
                text = "Salary cycle ${state.cycleLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = SecondaryText,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        RadialCategoryHub(
            model =
                RadialHubModel(
                    accountLabel = state.scopeLabel,
                    balanceCents = state.hubBalanceCents,
                    choices = state.scopeChoices,
                    categories = state.categoryMonths,
                    onScope = hub.onScope,
                ),
            onCategory = hub.onCategory,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        HeroBalanceCard(
            liquidCents = state.liquidCents,
            creditUtilizedCents = state.creditUtilizedCents,
            incomeCents = state.incomeCents,
            expenseCents = state.expenseCents,
            owedToMeCents = state.owedToMeCents,
            pulse = state.pulse,
            onToggleHideBalances = onToggleHideBalances,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        if (state.accounts.isEmpty()) {
            OledEmptyState(
                illustration = { EmptyAccountsIllustration() },
                title = "No accounts yet",
                subtitle = "Add a bank card or a cash wallet to start the ledger.",
                actionLabel = "Add account",
                onAction = onAddAccount,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        BankCardDeck(
            accounts = state.accounts,
            onAddAccount = onAddAccount,
            onLogCardPayment = onLogCardPayment,
        )
        QuickActions(
            onAddExpense = onAddExpense,
            onPasteSms = onPasteSms,
            onTransfer = onTransfer,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        goals()
        RecentTransactions(
            transactions = state.recent,
            onTransaction = onTransaction,
            onPasteSms = onPasteSms,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

@Composable
private fun PaydayBanner(
    amountCents: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ElevatedContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, IncomeGreen),
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 8.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = PaydayRuleEngine.bannerText(lkr(amountCents)),
                style = MaterialTheme.typography.bodyLarge,
                color = PrimaryText,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss payday", tint = SecondaryText)
            }
        }
    }
}

@Composable
private fun PermissionCard(
    onDismiss: () -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ElevatedContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, IncomeGreen),
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 8.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SMS capture is off",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss",
                        tint = SecondaryText,
                    )
                }
            }
            Text(
                text = "RupeePulse can log bank alerts while the screen is off.",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onGrantAccess,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = IncomeGreen,
                        contentColor = OledBlack,
                    ),
            ) {
                Text("Grant SMS Notification Access")
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    liquidCents: Long,
    creditUtilizedCents: Long,
    incomeCents: Long,
    expenseCents: Long,
    owedToMeCents: Long,
    pulse: List<Long>,
    onToggleHideBalances: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hidden = LocalHideBalances.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ElevatedContainer,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Net balance",
                    style = MaterialTheme.typography.labelLarge,
                    color = SecondaryText,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleHideBalances) {
                    Icon(
                        imageVector = if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (hidden) "Show balances" else "Hide balances",
                        tint = PrimaryText,
                    )
                }
            }
            AnimatedRupeeText(
                text = lkr(liquidCents),
                style = BalanceAmountStyle,
                color = PrimaryText,
            )
            CashflowPulseChart(points = pulse)
            Text(
                text = "Credit Utilized  ${lkr(creditUtilizedCents)}",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashflowPill(
                    label = "Income",
                    cents = incomeCents,
                    color = IncomeGreen,
                    positive = true,
                )
                CashflowPill(
                    label = "Expense",
                    cents = expenseCents,
                    color = ExpenseRed,
                    positive = false,
                )
            }
            Surface(
                color = TransferBlue.copy(alpha = 0.12f),
                shape = RoundedCornerShape(999.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = "Owed to Me",
                        style = MaterialTheme.typography.labelMedium,
                        color = TransferBlue,
                    )
                    Text(
                        text = lkr(owedToMeCents),
                        style = MoneyAmountStyle,
                        color = TransferBlue,
                    )
                }
            }
        }
    }
}

@Composable
private fun CashflowPill(
    label: String,
    cents: Long,
    color: Color,
    positive: Boolean,
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(999.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = color)
            Text(
                text = lkr(if (positive) cents else -cents, signed = true),
                style = MoneyAmountStyle,
                color = color,
            )
        }
    }
}

@Composable
private fun QuickActions(
    onAddExpense: () -> Unit,
    onPasteSms: () -> Unit,
    onTransfer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickActionTile("Add Expense", Icons.Outlined.Remove, onAddExpense, Modifier.weight(1f))
        QuickActionTile("Paste SMS", Icons.Outlined.ContentPaste, onPasteSms, Modifier.weight(1f))
        QuickActionTile("Transfer", Icons.Outlined.SwapHoriz, onTransfer, Modifier.weight(1f))
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .height(88.dp)
                .clickable(onClick = onClick),
        color = SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = PrimaryText,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun RecentTransactions(
    transactions: List<TransactionRowUi>,
    onTransaction: (Long) -> Unit,
    onPasteSms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Recent",
            style = MaterialTheme.typography.titleMedium,
            color = PrimaryText,
        )
        if (transactions.isEmpty()) {
            OledEmptyState(
                illustration = { EmptyTransactionsIllustration() },
                title = "No transactions yet",
                subtitle = "Bank SMS will land here as soon as a debit or credit arrives.",
                actionLabel = "Paste SMS",
                onAction = onPasteSms,
            )
        }
        transactions.forEach { transaction ->
            TransactionRow(transaction = transaction, onClick = { onTransaction(transaction.id) })
        }
    }
}

@Composable
fun TransactionRow(
    transaction: TransactionRowUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val amountColor =
        when (transaction.type) {
            TransactionType.CREDIT -> IncomeGreen
            TransactionType.DEBIT -> ExpenseRed
            TransactionType.TRANSFER -> TransferBlue
        }
    val signed =
        when (transaction.type) {
            TransactionType.CREDIT -> lkr(transaction.amountCents, signed = true)
            TransactionType.DEBIT -> lkr(-transaction.amountCents, signed = true)
            TransactionType.TRANSFER -> lkr(transaction.amountCents)
        }
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        color = SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .background(parseHex(transaction.categoryColorHex).copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(transaction.categoryIconName),
                    contentDescription = null,
                    tint = parseHex(transaction.categoryColorHex),
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.merchant,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = transaction.accountBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                )
            }
            Text(
                text = signed,
                style = MoneyAmountStyle,
                color = amountColor,
            )
        }
    }
}

private fun parseHex(hex: String): Color {
    val normalized = hex.removePrefix("#")
    val argb =
        when (normalized.length) {
            6 -> "FF$normalized"
            8 -> normalized
            else -> "FF9CA3AF"
        }
    return Color(argb.toLong(16))
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun DashboardPreview() {
    RupeePulseTheme {
        DashboardContent(
            state =
                DashboardUiState(
                    showPermissionCard = true,
                    liquidCents = 12_845_000,
                    creditUtilizedCents = 4_200_000,
                    incomeCents = 24_500_000,
                    expenseCents = 8_623_050,
                    accounts =
                        listOf(
                            AccountCardUi(1, "COMBANK", "**4521", 8_421_050, "Synced 5m ago"),
                        ),
                    recent =
                        listOf(
                            TransactionRowUi(
                                id = 1,
                                merchant = "Keells",
                                accountBadge = "COMBANK **4521",
                                amountCents = 345_000,
                                type = TransactionType.DEBIT,
                                categoryIconName = "shopping_cart",
                                categoryColorHex = "#00E676",
                            ),
                        ),
                ),
            onDismissPermission = {},
            onGrantAccess = {},
            onAddAccount = {},
            onAddExpense = {},
            onPasteSms = {},
            onTransfer = {},
            onTransaction = {},
        )
    }
}
