package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.SaleRecord
import com.example.data.model.TimeRange
import com.example.ui.components.AllocationProgressBar
import com.example.ui.components.CashflowBarChartCard
import com.example.ui.components.DataTableCard
import com.example.ui.components.MetricCard
import com.example.ui.components.MetricTone
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TableColumn
import com.example.ui.navigation.DukaanDestination
import com.example.ui.theme.DukaanTheme
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter
import com.example.viewmodel.ActiveModalForm
import com.example.viewmodel.DukaanUiState
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: DukaanUiState,
    onSelectTimeRange: (TimeRange) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenForm: (ActiveModalForm) -> Unit,
    onNavigate: (DukaanDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = DukaanTheme.extendedColors
    val snap = uiState.snapshot
    val profile = uiState.businessProfile
    val currency = profile.currencyCode
    val ltrCurrency = LocaleHelper.ltr(currency)
    val metrics = uiState.metrics
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val marginPercent = remember(metrics.revenuePkr, metrics.netProfitPkr) {
        if (metrics.revenuePkr > 0) (metrics.netProfitPkr / metrics.revenuePkr) * 100.0 else 0.0
    }

    val methodLabels = mapOf(
        PaymentMethod.CASH to stringResource(R.string.method_cash),
        PaymentMethod.JAZZCASH to stringResource(R.string.method_jazzcash),
        PaymentMethod.EASYPAISA to stringResource(R.string.method_easypaisa),
        PaymentMethod.BANK to stringResource(R.string.method_bank),
        PaymentMethod.KHATA to stringResource(R.string.method_khata)
    )

    val walkInLabel = stringResource(R.string.walk_in_customer)
    val filteredSales = remember(snap.sales, uiState.searchQuery, methodLabels, walkInLabel) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) snap.sales.take(6)
        else snap.sales.filter {
            val displayCustomer = if (it.customerId.isBlank() && it.customerName == "Walk-in") {
                walkInLabel
            } else {
                it.customerName
            }
            it.invoiceNo.lowercase().contains(q) ||
                it.customerName.lowercase().contains(q) ||
                displayCustomer.lowercase().contains(q) ||
                it.productName.lowercase().contains(q) ||
                it.method.label.lowercase().contains(q) ||
                methodLabels[it.method].orEmpty().lowercase().contains(q)
        }
    }

    val stockAlerts = remember(snap.products) {
        snap.products.filter {
            it.stockStatus == PaymentStatus.OUT_OF_STOCK || it.stockStatus == PaymentStatus.LOW_STOCK
        }.sortedBy { it.stockQty }
    }

    val chartPoints = remember(snap.cashflowByRange, uiState.selectedTimeRange) {
        snap.cashflowByRange[uiState.selectedTimeRange].orEmpty()
    }

    val colInvoice = stringResource(R.string.col_invoice)
    val colCustomer = stringResource(R.string.col_customer)
    val colItem = stringResource(R.string.col_item)
    val colMethod = stringResource(R.string.col_method)
    val colStatus = stringResource(R.string.col_status)
    val colAmount = stringResource(R.string.col_amount)
    val rangeLabel = stringResource(uiState.selectedTimeRange.labelRes)
    val businessTypeLabel = stringResource(profile.businessType.labelRes)

    val salesColumns = remember(currency, colInvoice, colCustomer, colItem, colMethod, colStatus, colAmount, walkInLabel) {
        listOf(
            TableColumn<SaleRecord>(colInvoice, width = 94.dp) { sale ->
                Column {
                    Text(
                        text = LocaleHelper.ltr(sale.invoiceNo),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = LocaleHelper.ltr(sale.dateLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            TableColumn(colCustomer, width = 148.dp) { sale ->
                val customerText = if (sale.customerId.isBlank() && sale.customerName == "Walk-in") {
                    walkInLabel
                } else {
                    sale.customerName
                }
                Text(
                    text = customerText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            TableColumn(colItem, width = 188.dp) { sale ->
                Text(
                    text = "${LocaleHelper.ltr("${sale.quantity}×")} ${sale.productName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            TableColumn(colMethod, width = 96.dp) { sale ->
                Text(
                    text = stringResource(sale.method.labelRes),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            TableColumn(colStatus, width = 104.dp) { sale ->
                StatusBadge(status = sale.status)
            },
            TableColumn(colAmount, width = 114.dp, alignEnd = true) { sale ->
                Text(
                    text = PkrFormatter.format(sale.totalPkr, currencyCode = currency),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 900.dp
        val isMedium = maxWidth >= 560.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1280.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = if (isMedium) 24.dp else 16.dp,
                end = if (isMedium) 24.dp else 16.dp,
                top = 18.dp,
                bottom = 28.dp + bottomInset
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Greeting & Quick Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        val firstName = profile.ownerName.trim().substringBefore(" ")
                        val greeting = if (firstName.isNotBlank()) {
                            stringResource(R.string.dashboard_greeting_named, firstName)
                        } else {
                            stringResource(R.string.dashboard_greeting_plain)
                        }
                        val businessLine = buildString {
                            append(profile.businessName.ifBlank { stringResource(R.string.my_business_fallback) })
                            append("  •  ")
                            append(businessTypeLabel)
                            if (profile.address.isNotBlank()) {
                                append("  •  ")
                                append(profile.address)
                            }
                            append("  •  ")
                            append(ltrCurrency)
                        }
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = businessLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.mutedText,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionPill(
                            label = stringResource(R.string.action_quick_sale),
                            icon = Icons.Outlined.PointOfSale,
                            primary = true,
                            testTag = "quick_new_sale",
                            onClick = { onOpenForm(ActiveModalForm.NEW_SALE) }
                        )
                        QuickActionPill(
                            label = stringResource(R.string.action_add_expense),
                            icon = Icons.Outlined.ReceiptLong,
                            testTag = "quick_log_expense",
                            onClick = { onOpenForm(ActiveModalForm.LOG_EXPENSE) }
                        )
                        QuickActionPill(
                            label = stringResource(R.string.action_add_product),
                            icon = Icons.Outlined.AddBox,
                            testTag = "quick_add_product",
                            onClick = { onOpenForm(ActiveModalForm.ADD_PRODUCT) }
                        )
                        QuickActionPill(
                            label = stringResource(R.string.action_customers),
                            icon = Icons.Outlined.People,
                            testTag = "quick_view_customers",
                            onClick = { onNavigate(DukaanDestination.CUSTOMERS) }
                        )
                    }
                }
            }

            // KPI Cards Grid
            item {
                val alertCount = metrics.lowStockCount + metrics.outOfStockCount
                val cards: List<@Composable (Modifier) -> Unit> = listOf(
                    { mod ->
                        MetricCard(
                            title = stringResource(R.string.dashboard_revenue_title, rangeLabel),
                            value = PkrFormatter.formatCompact(metrics.revenuePkr, currencyCode = currency),
                            subtitle = if (metrics.ordersCount == 0) {
                                stringResource(R.string.dashboard_no_revenue_yet)
                            } else {
                                stringResource(R.string.dashboard_invoices_count, metrics.ordersCount)
                            },
                            icon = Icons.Outlined.Payments,
                            badgeText = null,
                            tone = MetricTone.HERO_DARK,
                            testTag = "kpi_revenue_card",
                            modifier = mod,
                            onClick = { onNavigate(DukaanDestination.SALES) }
                        )
                    },
                    { mod ->
                        MetricCard(
                            title = stringResource(R.string.dashboard_profit_title),
                            value = PkrFormatter.formatCompact(metrics.netProfitPkr, currencyCode = currency),
                            subtitle = stringResource(
                                R.string.dashboard_expenses_inline,
                                PkrFormatter.formatCompact(metrics.expensesPkr, currencyCode = currency)
                            ),
                            icon = Icons.Outlined.TrendingUp,
                            badgeText = if (metrics.revenuePkr > 0.0) {
                                stringResource(
                                    R.string.dashboard_margin_badge,
                                    LocaleHelper.ltr(String.format(Locale.US, "%.1f", marginPercent))
                                )
                            } else {
                                null
                            },
                            badgePositive = metrics.netProfitPkr >= 0,
                            tone = MetricTone.TEAL,
                            testTag = "kpi_profit_card",
                            modifier = mod,
                            onClick = { onNavigate(DukaanDestination.REPORTS) }
                        )
                    },
                    { mod ->
                        MetricCard(
                            title = stringResource(R.string.dashboard_cash_title),
                            value = PkrFormatter.formatCompact(metrics.totalCashBalancePkr, currencyCode = currency),
                            subtitle = stringResource(R.string.dashboard_accounts_count, snap.accounts.size),
                            icon = Icons.Outlined.AccountBalanceWallet,
                            tone = MetricTone.GOLD,
                            testTag = "kpi_cash_card",
                            modifier = mod,
                            onClick = { onNavigate(DukaanDestination.FINANCIALS) }
                        )
                    },
                    { mod ->
                        MetricCard(
                            title = stringResource(R.string.dashboard_credit_title),
                            value = PkrFormatter.formatCompact(metrics.khataReceivablePkr, currencyCode = currency),
                            subtitle = stringResource(
                                R.string.dashboard_credit_accounts,
                                snap.customers.count { it.khataBalancePkr > 0 }
                            ),
                            icon = Icons.Outlined.People,
                            badgeText = when {
                                snap.products.isEmpty() -> null
                                alertCount > 0 -> stringResource(R.string.dashboard_stock_alerts_badge, alertCount)
                                else -> stringResource(R.string.dashboard_stock_healthy)
                            },
                            badgePositive = alertCount == 0,
                            tone = MetricTone.INFO,
                            testTag = "kpi_khata_card",
                            modifier = mod,
                            onClick = { onNavigate(DukaanDestination.CUSTOMERS) }
                        )
                    }
                )

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        cards.forEach { card -> card(Modifier.weight(1f)) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            cards[0](Modifier.weight(1f))
                            cards[1](Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            cards[2](Modifier.weight(1f))
                            cards[3](Modifier.weight(1f))
                        }
                    }
                }
            }

            // Chart + Supporting Panels
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        CashflowBarChartCard(
                            title = stringResource(R.string.dashboard_cashflow_title),
                            subtitle = stringResource(R.string.dashboard_cashflow_subtitle, ltrCurrency),
                            points = chartPoints,
                            selectedRange = uiState.selectedTimeRange,
                            onRangeSelected = onSelectTimeRange,
                            currencyCode = currency,
                            modifier = Modifier.weight(1.65f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AccountsBreakdownCard(
                                accounts = snap.accounts,
                                totalBalance = metrics.totalCashBalancePkr,
                                currencyCode = currency,
                                onViewAll = { onNavigate(DukaanDestination.FINANCIALS) }
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CashflowBarChartCard(
                            title = stringResource(R.string.dashboard_cashflow_title),
                            subtitle = stringResource(R.string.dashboard_cashflow_subtitle, ltrCurrency),
                            points = chartPoints,
                            selectedRange = uiState.selectedTimeRange,
                            onRangeSelected = onSelectTimeRange,
                            currencyCode = currency
                        )
                        AccountsBreakdownCard(
                            accounts = snap.accounts,
                            totalBalance = metrics.totalCashBalancePkr,
                            currencyCode = currency,
                            onViewAll = { onNavigate(DukaanDestination.FINANCIALS) }
                        )
                    }
                }
            }

            // Low Stock Alerts Section
            if (stockAlerts.isNotEmpty()) {
                item {
                    LowStockAlertsCard(
                        alerts = stockAlerts,
                        onOpenInventory = { onNavigate(DukaanDestination.INVENTORY) }
                    )
                }
            }

            // Live Search + Recent Sales Table
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.dashboard_recent_title),
                        subtitle = stringResource(R.string.dashboard_recent_subtitle),
                        actionLabel = stringResource(R.string.action_all_sales),
                        actionTestTag = "view_all_sales_button",
                        onActionClick = { onNavigate(DukaanDestination.SALES) }
                    )

                    SearchFilterBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchChange,
                        placeholder = stringResource(R.string.dashboard_search_placeholder)
                    )

                    DataTableCard(
                        title = stringResource(R.string.dashboard_sales_ledger_title),
                        subtitle = stringResource(
                            R.string.dashboard_sales_ledger_subtitle,
                            filteredSales.size,
                            PkrFormatter.formatCompact(metrics.inventoryValuePkr, currencyCode = currency)
                        ),
                        rows = filteredSales,
                        columns = salesColumns,
                        emptyMessage = if (uiState.searchQuery.isNotBlank()) {
                            stringResource(R.string.dashboard_sales_empty, uiState.searchQuery)
                        } else {
                            stringResource(R.string.empty_sales)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    primary: Boolean = false
) {
    val ext = DukaanTheme.extendedColors
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (primary) null else BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AccountsBreakdownCard(
    accounts: List<com.example.data.model.FinancialAccount>,
    totalBalance: Double,
    currencyCode: String,
    onViewAll: () -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val barColors = listOf(
        MaterialTheme.colorScheme.primary,
        ext.info,
        ext.warning,
        ext.tealSeries
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = stringResource(R.string.dashboard_wallets_title),
                subtitle = stringResource(
                    R.string.dashboard_wallets_total,
                    PkrFormatter.format(totalBalance, currencyCode = currencyCode)
                ),
                actionLabel = stringResource(R.string.action_details),
                actionTestTag = "accounts_details_button",
                onActionClick = onViewAll
            )
            if (accounts.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_accounts),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                accounts.forEachIndexed { idx, acc ->
                    val localizedName = when (acc.id) {
                        "acc_cash" -> stringResource(R.string.method_cash)
                        "acc_bank" -> stringResource(R.string.method_bank)
                        "acc_jazz" -> stringResource(R.string.method_jazzcash)
                        "acc_easy" -> stringResource(R.string.method_easypaisa)
                        else -> acc.name
                    }
                    val share = if (totalBalance > 0) (acc.balancePkr / totalBalance).toFloat() else 0f
                    AllocationProgressBar(
                        label = localizedName,
                        valueText = PkrFormatter.formatCompact(acc.balancePkr, currencyCode = currencyCode),
                        progress = share,
                        color = barColors[idx % barColors.size]
                    )
                }
            }
        }
    }
}

@Composable
private fun LowStockAlertsCard(
    alerts: List<Product>,
    onOpenInventory: () -> Unit
) {
    val ext = DukaanTheme.extendedColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.warningContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = stringResource(R.string.dashboard_reorder_warning_cd),
                            tint = ext.warning,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.dashboard_reorder_title, alerts.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dashboard_reorder_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                }
                androidx.compose.material3.TextButton(
                    onClick = onOpenInventory,
                    modifier = Modifier.testTag("alerts_open_inventory_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_inventory),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            alerts.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider(color = ext.subtleBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.dashboard_reorder_item_meta,
                                LocaleHelper.ltr(item.sku),
                                item.stockQty,
                                item.unit,
                                item.reorderLevel
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                    StatusBadge(status = item.stockStatus)
                }
            }
        }
    }
}
