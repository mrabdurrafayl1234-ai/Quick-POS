package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object QuickPosRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_POS_TERMINAL = "pos_terminal"
    const val ROUTE_PRODUCTS = "products"
    const val ROUTE_CUSTOMERS = "customers"
    const val ROUTE_TRANSACTIONS = "transactions"
    const val ROUTE_PROFIT_LOSS = "profit_loss"
    const val ROUTE_EXPENSES = "expenses"
    const val ROUTE_PURCHASING = "purchasing"
    const val ROUTE_SETTINGS = "settings"
}

enum class QuickPosDestination(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD(
        QuickPosRoutes.ROUTE_DASHBOARD,
        "Dashboard",
        Icons.Filled.Dashboard,
        Icons.Outlined.Dashboard
    ),
    POS_TERMINAL(
        QuickPosRoutes.ROUTE_POS_TERMINAL,
        "POS Terminal",
        Icons.Filled.PointOfSale,
        Icons.Outlined.PointOfSale
    ),
    PRODUCTS(
        QuickPosRoutes.ROUTE_PRODUCTS,
        "Products",
        Icons.Filled.Inventory2,
        Icons.Outlined.Inventory2
    ),
    CUSTOMERS(
        QuickPosRoutes.ROUTE_CUSTOMERS,
        "Customers",
        Icons.Filled.People,
        Icons.Outlined.People
    ),
    TRANSACTIONS(
        QuickPosRoutes.ROUTE_TRANSACTIONS,
        "Transactions",
        Icons.Filled.ReceiptLong,
        Icons.Outlined.ReceiptLong
    ),
    PROFIT_LOSS(
        QuickPosRoutes.ROUTE_PROFIT_LOSS,
        "Profit & Loss",
        Icons.Filled.Assessment,
        Icons.Outlined.Assessment
    ),
    EXPENSES(
        QuickPosRoutes.ROUTE_EXPENSES,
        "Expenses",
        Icons.Filled.AccountBalanceWallet,
        Icons.Outlined.AccountBalanceWallet
    ),
    PURCHASING(
        QuickPosRoutes.ROUTE_PURCHASING,
        "Purchasing",
        Icons.Filled.LocalShipping,
        Icons.Outlined.LocalShipping
    ),
    SETTINGS(
        QuickPosRoutes.ROUTE_SETTINGS,
        "Settings",
        Icons.Filled.Settings,
        Icons.Outlined.Settings
    );

    companion object {
        fun fromRoute(route: String?): QuickPosDestination =
            entries.firstOrNull { it.route == route } ?: DASHBOARD
    }
}
