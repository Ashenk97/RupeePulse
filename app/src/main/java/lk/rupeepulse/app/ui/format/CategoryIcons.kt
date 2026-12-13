@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.format

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector

@Suppress("MatchingDeclarationName")
data class CategoryIconOption(
    val name: String,
    val icon: ImageVector,
)

val categoryIconOptions: List<CategoryIconOption> =
    listOf(
        CategoryIconOption("restaurant", Icons.Outlined.Restaurant),
        CategoryIconOption("local_cafe", Icons.Outlined.LocalCafe),
        CategoryIconOption("shopping_cart", Icons.Outlined.ShoppingCart),
        CategoryIconOption("shopping_bag", Icons.Outlined.ShoppingBag),
        CategoryIconOption("directions_car", Icons.Outlined.DirectionsCar),
        CategoryIconOption("flight", Icons.Outlined.Flight),
        CategoryIconOption("receipt_long", Icons.Outlined.ReceiptLong),
        CategoryIconOption("home", Icons.Outlined.Home),
        CategoryIconOption("subscriptions", Icons.Outlined.Subscriptions),
        CategoryIconOption("favorite", Icons.Outlined.Favorite),
        CategoryIconOption("fitness_center", Icons.Outlined.FitnessCenter),
        CategoryIconOption("local_hospital", Icons.Outlined.LocalHospital),
        CategoryIconOption("payments", Icons.Outlined.Payments),
        CategoryIconOption("account_balance", Icons.Outlined.AccountBalance),
        CategoryIconOption("savings", Icons.Outlined.Savings),
        CategoryIconOption("swap_horiz", Icons.Outlined.SwapHoriz),
        CategoryIconOption("school", Icons.Outlined.School),
        CategoryIconOption("pets", Icons.Outlined.Pets),
        CategoryIconOption("movie", Icons.Outlined.Movie),
        CategoryIconOption("phone", Icons.Outlined.Phone),
        CategoryIconOption("category", Icons.Outlined.Category),
    )

fun categoryIcon(iconName: String): ImageVector =
    categoryIconOptions.find { it.name == iconName }?.icon ?: Icons.Outlined.Category
