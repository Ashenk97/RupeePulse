@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import lk.rupeepulse.app.core.theme.AccentIndigo
import lk.rupeepulse.app.core.theme.BalanceAmountStyle
import lk.rupeepulse.app.core.theme.ExpenseRose
import lk.rupeepulse.app.core.theme.IncomeTeal
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.ObsidianBg
import lk.rupeepulse.app.core.theme.PrimaryMint
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.RupeePulseTheme
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.core.theme.TransferSky
import lk.rupeepulse.app.service.NotificationAccessHelper
import lk.rupeepulse.app.ui.components.AccountScopeMenu
import lk.rupeepulse.app.ui.components.AnimatedRupeeText
import lk.rupeepulse.app.ui.components.BankCardDeck
import lk.rupeepulse.app.ui.components.EmptyAccountsIllustration
import lk.rupeepulse.app.ui.components.EmptyTransactionsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.components.fintechCard
import lk.rupeepulse.app.ui.format.LocalHideBalances
import lk.rupeepulse.app.ui.format.categoryIcon
import lk.rupeepulse.app.ui.format.lkr

internal data class DashboardHubActions(
    val onScope: (AccountScope) -> Unit,
    val onCategory: (Long, Boolean) -> Unit,
)

internal val LocalDashboardHub =
    staticCompositionLocalOf {
        DashboardHubActions(onScope = {}, onCategory = { _, _ -> })
    }

data class DashboardNavActions(
    val onAddAccount: () -> Unit,
    val onPasteSms: () -> Unit,
    val onTransaction: (Long) -> Unit,
    val onSeeAll: () -> Unit,
    val onToggleHideBalances: () -> Unit,
)

@Composable
fun DashboardScreen(
    nav: DashboardNavActions,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var payingCardId by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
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
    DashboardContent(
        state = state,
        nav = nav,
        onGrantAccess = {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            context.startActivity(NotificationAccessHelper.settingsIntent())
        },
        onDismissPermission = viewModel::dismissPermissionCard,
        onLogCardPayment = { payingCardId = it },
    )
    val payingCard = state.accounts.find { it.id == payingCardId }
    if (payingCard != null) {
        CardPaymentDialog(
            sources = state.accounts.filter { it.accountType != AccountType.CREDIT_CARD },
            onDismiss = { payingCardId = null },
            onSave = { sourceId, cents ->
                viewModel.logCardPayment(payingCard.id, sourceId, cents)
                payingCardId = null
            },
        )
    }
}

@Composable
internal fun DashboardContent(
    state: DashboardUiState,
    nav: DashboardNavActions,
    onGrantAccess: () -> Unit,
    onDismissPermission: () -> Unit,
    onLogCardPayment: (Long) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        DashboardHeader(state, nav)
        if (state.showPermissionCard) {
            PermissionCard(
                onDismiss = onDismissPermission,
                onGrantAccess = onGrantAccess,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        HeroBalanceCard(
            hero =
                HeroBalanceUi(
                    liquidCents = state.liquidCents,
                    creditUtilizedCents = state.creditUtilizedCents,
                    incomeCents = state.incomeCents,
                    expenseCents = state.expenseCents,
                    showCredit = state.accounts.any { it.accountType == AccountType.CREDIT_CARD },
                ),
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        if (state.accounts.isEmpty()) {
            OledEmptyState(
                illustration = { EmptyAccountsIllustration() },
                title = "No accounts yet",
                subtitle = "Add a bank card or a cash wallet to start the ledger.",
                actionLabel = "Add account",
                onAction = nav.onAddAccount,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        } else {
            BankCardDeck(
                accounts = state.accounts,
                onAddAccount = nav.onAddAccount,
                onLogCardPayment = onLogCardPayment,
            )
        }
        RecentBlock(
            transactions = state.recent,
            onTransaction = nav.onTransaction,
            onSeeAll = nav.onSeeAll,
            onPasteSms = nav.onPasteSms,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

@Composable
private fun DashboardHeader(
    state: DashboardUiState,
    nav: DashboardNavActions,
) {
    val hidden = LocalHideBalances.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountScopeMenu(
            label = "${state.scopeLabel} ▾",
            choices = state.scopeChoices,
            onSelect = AccountScopeHolder::select,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = nav.onToggleHideBalances) {
            Icon(
                imageVector = if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (hidden) "Show balances" else "Hide balances",
                tint = TextPrimary,
            )
        }
        IconButton(onClick = nav.onPasteSms) {
            Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste SMS", tint = PrimaryMint)
        }
    }
}

@Composable
private fun PermissionCard(
    onDismiss: () -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .fintechCard(20.dp)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "SMS capture is off",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = TextSecondary)
            }
        }
        Text(
            "RupeePulse can log bank alerts while the screen is off.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Button(
            onClick = onGrantAccess,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryMint, contentColor = ObsidianBg),
        ) { Text("Grant SMS Notification Access") }
    }
}

private data class HeroBalanceUi(
    val liquidCents: Long,
    val creditUtilizedCents: Long,
    val incomeCents: Long,
    val expenseCents: Long,
    val showCredit: Boolean,
)

@Composable
private fun HeroBalanceCard(
    hero: HeroBalanceUi,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(PrimaryMint.copy(alpha = HERO_MINT_ALPHA), Color.Transparent),
                            center = Offset.Zero,
                            radius = size.minDimension * HERO_MINT_RADIUS,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            listOf(AccentIndigo.copy(alpha = HERO_INDIGO_ALPHA), Color.Transparent),
                            center = Offset(size.width, 0f),
                            radius = size.minDimension * HERO_INDIGO_RADIUS,
                        ),
                    )
                },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fintechCard(24.dp)
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Total liquid", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            AnimatedRupeeText(text = lkr(hero.liquidCents), style = BalanceAmountStyle, color = TextPrimary)
            Text(
                text = "In ${lkr(hero.incomeCents)}  ·  Out ${lkr(hero.expenseCents)}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            if (hero.showCredit) {
                Surface(color = ExpenseRose.copy(alpha = PILL_ALPHA), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = "Credit utilized ${lkr(hero.creditUtilizedCents)}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = ExpenseRose,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentBlock(
    transactions: List<TransactionRowUi>,
    onTransaction: (Long) -> Unit,
    onSeeAll: () -> Unit,
    onPasteSms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Recent activity",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSeeAll) { Text("See all ›", color = PrimaryMint) }
        }
        if (transactions.isEmpty()) {
            OledEmptyState(
                illustration = { EmptyTransactionsIllustration() },
                title = "No transactions yet",
                subtitle = "Bank SMS will land here as soon as a debit or credit arrives.",
                actionLabel = "Paste SMS",
                onAction = onPasteSms,
            )
        } else {
            transactions.take(HOME_RECENT).forEach { row ->
                TransactionRow(transaction = row, onClick = { onTransaction(row.id) })
            }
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
            TransactionType.CREDIT -> IncomeTeal
            TransactionType.DEBIT -> ExpenseRose
            TransactionType.TRANSFER -> TransferSky
        }
    val signed =
        when (transaction.type) {
            TransactionType.CREDIT -> lkr(transaction.amountCents, signed = true)
            TransactionType.DEBIT -> lkr(-transaction.amountCents, signed = true)
            TransactionType.TRANSFER -> lkr(transaction.amountCents)
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(RowHeight)
                .fintechCard(16.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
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
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.merchant,
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(transaction.accountBadge, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
        }
        Text(text = signed, style = MoneyAmountStyle, color = amountColor)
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

@Preview(showBackground = true, backgroundColor = 0xFF050608)
@Composable
@Suppress("UnusedPrivateMember")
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
                    accounts = listOf(AccountCardUi(1, "COMBANK", "**4521", 8_421_050, "Synced 5m ago")),
                    recent =
                        listOf(
                            TransactionRowUi(
                                id = 1,
                                merchant = "Keells",
                                accountBadge = "COMBANK **4521",
                                amountCents = 345_000,
                                type = TransactionType.DEBIT,
                                categoryIconName = "shopping_cart",
                                categoryColorHex = "#34D399",
                            ),
                        ),
                ),
            nav =
                DashboardNavActions(
                    onAddAccount = {},
                    onPasteSms = {},
                    onTransaction = {},
                    onSeeAll = {},
                    onToggleHideBalances = {},
                ),
            onGrantAccess = {},
            onDismissPermission = {},
            onLogCardPayment = {},
        )
    }
}

private val SectionGap = 20.dp
private val RowHeight = 64.dp
private const val HOME_RECENT = 5
private const val HERO_MINT_ALPHA = 0.14f
private const val HERO_INDIGO_ALPHA = 0.12f
private const val HERO_MINT_RADIUS = 0.95f
private const val HERO_INDIGO_RADIUS = 0.9f
private const val PILL_ALPHA = 0.14f
