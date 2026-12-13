@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package lk.rupeepulse.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.service.EditCategoryRoute
import lk.rupeepulse.app.service.EditCategoryScreen
import lk.rupeepulse.app.service.LedgerDetailRoute
import lk.rupeepulse.app.service.TransactionDeepLink
import lk.rupeepulse.app.ui.accounts.AddAccountScreen
import lk.rupeepulse.app.ui.budgets.BudgetsScreen
import lk.rupeepulse.app.ui.components.ClipboardImportBanner
import lk.rupeepulse.app.ui.dashboard.DashboardScreen
import lk.rupeepulse.app.ui.entry.QuickEntryScreen
import lk.rupeepulse.app.ui.paste.PasteSmsScreen
import lk.rupeepulse.app.ui.settings.SettingsScreen
import lk.rupeepulse.app.ui.subscriptions.SubscriptionsScreen
import lk.rupeepulse.app.ui.transactions.ManualTransactionSheet
import lk.rupeepulse.app.ui.transactions.PasteSmsDialog
import lk.rupeepulse.app.ui.transactions.QuickCalculatorSheet
import lk.rupeepulse.app.ui.transactions.QuickEntrySeed
import lk.rupeepulse.app.ui.transactions.TransactionDetailSheet
import lk.rupeepulse.app.ui.transactions.TransactionsScreen
import lk.rupeepulse.app.ui.widget.WidgetOpen

@Composable
fun RupeePulseNavHost(
    navController: NavHostController,
    onToggleHideBalances: () -> Unit,
    widgetOpen: WidgetOpen?,
    widgetTicket: Int,
) {
    val backStack by navController.currentBackStackEntryAsState()
    var detailId by remember { mutableStateOf<Long?>(null) }
    var manualType by remember { mutableStateOf<TransactionType?>(null) }
    var pasteOpen by remember { mutableStateOf(false) }
    var quickOpen by remember { mutableStateOf(false) }
    LaunchedEffect(widgetTicket) {
        when (widgetOpen) {
            WidgetOpen.Expense -> {
                pasteOpen = false
                quickOpen = false
                manualType = TransactionType.DEBIT
            }
            WidgetOpen.Paste -> {
                manualType = null
                quickOpen = false
                pasteOpen = true
            }
            WidgetOpen.QuickCalculator -> {
                pasteOpen = false
                manualType = null
                quickOpen = true
            }
            null -> Unit
        }
    }
    val selected = backStack?.destination.selectedTab()
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = OledBlack,
            topBar = {
                if (selected != null) {
                    TopAppBar(
                        title = {
                            Text(
                                text = selected.label,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        colors =
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = OledBlack,
                                titleContentColor = PrimaryText,
                            ),
                    )
                }
            },
            bottomBar = {
                if (selected != null) {
                    RupeePulseBottomBar(
                        selected = selected,
                        onSelect = { destination ->
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = DashboardRoute,
                modifier =
                    Modifier
                        .padding(innerPadding)
                        .fillMaxSize(),
            ) {
                composable<DashboardRoute> {
                    DashboardScreen(
                        onAddAccount = { navController.navigate(AddAccountRoute) },
                        onAddExpense = { manualType = TransactionType.DEBIT },
                        onPasteSms = { pasteOpen = true },
                        onTransfer = { manualType = TransactionType.TRANSFER },
                        onTransaction = { id -> detailId = id },
                        onToggleHideBalances = onToggleHideBalances,
                    )
                }
                composable<TransactionsRoute> {
                    TransactionsScreen(
                        onOpenTransaction = { id -> detailId = id },
                        onAdd = { manualType = TransactionType.DEBIT },
                        onPaste = { pasteOpen = true },
                    )
                }
                composable<BudgetsRoute> {
                    BudgetsScreen(onOpenSubscriptions = { navController.navigate(SubscriptionsRoute) })
                }
                composable<SettingsRoute> {
                    SettingsScreen(onOpenSubscriptions = { navController.navigate(SubscriptionsRoute) })
                }
                composable<SubscriptionsRoute> {
                    SubscriptionsScreen(onBack = { navController.goBack() })
                }
                composable<PasteSmsRoute> {
                    PasteSmsScreen(onBack = { navController.goBack() })
                }
                composable<AddAccountRoute> {
                    AddAccountScreen(onBack = { navController.goBack() })
                }
                composable<AddExpenseRoute> {
                    QuickEntryScreen(
                        title = "Add Expense",
                        message = "Cash you spent outside a bank SMS belongs here, separate from automatic debits.",
                        onBack = { navController.goBack() },
                    )
                }
                composable<TransferRoute> {
                    QuickEntryScreen(
                        title = "Transfer",
                        message =
                            "A transfer moves money between your own accounts " +
                                "and stays out of income and expense.",
                        onBack = { navController.goBack() },
                    )
                }
                composable<LedgerDetailRoute>(
                    deepLinks =
                        listOf(
                            navDeepLink<LedgerDetailRoute>(basePath = TransactionDeepLink.DETAIL_PATH),
                        ),
                ) { entry ->
                    val route = entry.toRoute<LedgerDetailRoute>()
                    LaunchedEffect(route.transactionId) {
                        detailId = route.transactionId
                        navController.popBackStack()
                    }
                }
                composable<EditCategoryRoute>(
                    deepLinks =
                        listOf(
                            navDeepLink<EditCategoryRoute>(basePath = TransactionDeepLink.BASE_PATH),
                        ),
                ) {
                    EditCategoryScreen(onBack = { navController.goBack() })
                }
            }
            val openId = detailId
            if (openId != null) {
                TransactionDetailSheet(transactionId = openId, onDismiss = { detailId = null })
            }
            val entryType = manualType
            if (entryType != null) {
                ManualTransactionSheet(initialType = entryType, onDismiss = { manualType = null })
            }
            if (pasteOpen) {
                PasteSmsDialog(onDismiss = { pasteOpen = false })
            }
            if (quickOpen) {
                QuickCalculatorSheet(
                    onDismiss = { quickOpen = false },
                    seed =
                        QuickEntrySeed(
                            categoryId = null,
                            accountId = null,
                            type = TransactionType.DEBIT,
                        ),
                )
            }
        }
        ClipboardImportBanner(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 96.dp),
        )
    }
}

@Composable
private fun RupeePulseBottomBar(
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
) {
    NavigationBar(
        containerColor = OledBlack,
        tonalElevation = 0.dp,
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val active = destination == selected
            NavigationBarItem(
                selected = active,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = destination.label,
                    )
                },
                label = { Text(destination.label) },
                alwaysShowLabel = true,
                colors =
                    NavigationBarItemDefaults.colors(
                        selectedIconColor = OledBlack,
                        selectedTextColor = IncomeGreen,
                        indicatorColor = IncomeGreen,
                        unselectedIconColor = SecondaryText,
                        unselectedTextColor = SecondaryText,
                    ),
            )
        }
    }
}

private fun NavDestination?.selectedTab(): TopLevelDestination? =
    when {
        this == null -> null
        hasRoute<DashboardRoute>() -> TopLevelDestination.Dashboard
        hasRoute<TransactionsRoute>() -> TopLevelDestination.Transactions
        hasRoute<BudgetsRoute>() -> TopLevelDestination.Budgets
        hasRoute<SettingsRoute>() -> TopLevelDestination.Settings
        else -> null
    }

private fun NavHostController.goBack() {
    if (!popBackStack()) {
        navigate(DashboardRoute) {
            popUpTo(graph.id) { inclusive = true }
        }
    }
}
