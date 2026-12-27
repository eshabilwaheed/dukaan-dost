package com.example.ui.navigation

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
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
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class NavGroup(@StringRes val titleRes: Int) {
    OVERVIEW(R.string.group_overview),
    CATALOG(R.string.group_catalog),
    OPERATIONS(R.string.group_transactions),
    FINANCE(R.string.group_finance)
}

enum class DukaanDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    val group: NavGroup?,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isFoundationReady: Boolean,
    @ArrayRes val plannedCapabilitiesRes: Int? = null
) {
    DASHBOARD(
        route = "dashboard",
        labelRes = R.string.nav_dashboard,
        subtitleRes = R.string.subtitle_dashboard,
        group = NavGroup.OVERVIEW,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        isFoundationReady = true
    ),
    PRODUCTS(
        route = "products",
        labelRes = R.string.nav_products,
        subtitleRes = R.string.subtitle_products,
        group = NavGroup.CATALOG,
        selectedIcon = Icons.Filled.ShoppingBag,
        unselectedIcon = Icons.Outlined.ShoppingBag,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_products
    ),
    INVENTORY(
        route = "inventory",
        labelRes = R.string.nav_inventory,
        subtitleRes = R.string.subtitle_inventory,
        group = NavGroup.CATALOG,
        selectedIcon = Icons.Filled.Warehouse,
        unselectedIcon = Icons.Outlined.Warehouse,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_inventory
    ),
    SALES(
        route = "sales",
        labelRes = R.string.nav_sales,
        subtitleRes = R.string.subtitle_sales,
        group = NavGroup.OPERATIONS,
        selectedIcon = Icons.Filled.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_sales
    ),
    PURCHASES(
        route = "purchases",
        labelRes = R.string.nav_purchases,
        subtitleRes = R.string.subtitle_purchases,
        group = NavGroup.OPERATIONS,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_purchases
    ),
    CUSTOMERS(
        route = "customers",
        labelRes = R.string.nav_customers,
        subtitleRes = R.string.subtitle_customers,
        group = NavGroup.OPERATIONS,
        selectedIcon = Icons.Filled.People,
        unselectedIcon = Icons.Outlined.People,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_customers
    ),
    SUPPLIERS(
        route = "suppliers",
        labelRes = R.string.nav_suppliers,
        subtitleRes = R.string.subtitle_suppliers,
        group = NavGroup.OPERATIONS,
        selectedIcon = Icons.Filled.LocalShipping,
        unselectedIcon = Icons.Outlined.LocalShipping,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_suppliers
    ),
    EXPENSES(
        route = "expenses",
        labelRes = R.string.nav_expenses,
        subtitleRes = R.string.subtitle_expenses,
        group = NavGroup.FINANCE,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_expenses
    ),
    FINANCIALS(
        route = "financials",
        labelRes = R.string.nav_financials,
        subtitleRes = R.string.subtitle_financials,
        group = NavGroup.FINANCE,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        isFoundationReady = false,
        plannedCapabilitiesRes = R.array.planned_financials
    ),
    REPORTS(
        route = "reports",
        labelRes = R.string.nav_reports,
        subtitleRes = R.string.subtitle_reports,
        group = NavGroup.FINANCE,
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        isFoundationReady = true,
        plannedCapabilitiesRes = null
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        subtitleRes = R.string.subtitle_settings,
        group = null,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        isFoundationReady = true
    );

    companion object {
        val grouped: List<Pair<NavGroup, List<DukaanDestination>>> =
            NavGroup.entries.map { group -> group to entries.filter { it.group == group } }
    }
}
