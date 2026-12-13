package lk.rupeepulse.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object TransactionsRoute

@Serializable
data object BudgetsRoute

@Serializable
data object SettingsRoute

@Serializable
data object AccountsSettingsRoute

@Serializable
data object CategoriesRulesRoute

@Serializable
data object SecuritySettingsRoute

@Serializable
data object BackupSettingsRoute

@Serializable
data object PasteSmsRoute

@Serializable
data object AddAccountRoute

@Serializable
data object AddExpenseRoute

@Serializable
data object TransferRoute

@Serializable
data object SubscriptionsRoute

enum class TopLevelDestination(
    val label: String,
    val icon: ImageVector,
    val route: Any,
) {
    Dashboard("Dashboard", Icons.Outlined.SpaceDashboard, DashboardRoute),
    Transactions("Transactions", Icons.Outlined.ReceiptLong, TransactionsRoute),
    Budgets("Budgets", Icons.Outlined.PieChart, BudgetsRoute),
    Settings("Settings", Icons.Outlined.Settings, SettingsRoute),
}
