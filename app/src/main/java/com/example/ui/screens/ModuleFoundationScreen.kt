package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Customer
import com.example.data.model.CustomerPayment
import com.example.data.model.ExpenseEntry
import com.example.data.model.FinancialAccount
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SaleRecord
import com.example.data.model.Supplier
import com.example.ui.components.AccountTransactionsTable
import com.example.ui.components.AllocationProgressBar
import com.example.ui.components.DataTableCard
import com.example.ui.components.OtherIncomeTable
import com.example.ui.components.SalesReturnsHistoryTable
import com.example.ui.components.SearchFilterBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.SupplierPaymentHistoryTable
import com.example.ui.components.TableColumn
import com.example.ui.components.TonePill
import com.example.ui.navigation.DukaanDestination
import com.example.ui.theme.DukaanTheme
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter
import com.example.viewmodel.ActiveModalForm
import com.example.viewmodel.DeleteTarget
import com.example.viewmodel.DukaanUiState

@Composable
private fun localizedExpenseCategory(raw: String): String = when (raw.lowercase()) {
    "utilities" -> stringResource(R.string.exp_cat_utilities)
    "rent" -> stringResource(R.string.exp_cat_rent)
    "salaries" -> stringResource(R.string.exp_cat_salaries)
    "delivery" -> stringResource(R.string.exp_cat_delivery)
    "packaging" -> stringResource(R.string.exp_cat_packaging)
    "maintenance" -> stringResource(R.string.exp_cat_maintenance)
    else -> raw
}

@Composable
private fun resolveEmptyMessage(
    totalCount: Int,
    query: String,
    filter: String,
    noRecordsText: String
): String = when {
    totalCount == 0 -> noRecordsText
    query.isNotBlank() -> stringResource(R.string.empty_search_generic, query)
    filter != "All" -> stringResource(R.string.empty_filter_generic)
    else -> noRecordsText
}

@Composable
fun ModuleFoundationScreen(
    destination: DukaanDestination,
    uiState: DukaanUiState,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (String) -> Unit,
    onOpenForm: (ActiveModalForm) -> Unit,
    onEditProduct: (Product) -> Unit,
    onEditCustomer: (Customer) -> Unit,
    onRecordPayment: (Customer) -> Unit,
    onEditSupplier: (Supplier) -> Unit,
    onPaySupplier: (Supplier) -> Unit = {},
    onReturnSale: (SaleRecord) -> Unit = {},
    onReceivePurchase: (PurchaseOrder) -> Unit = {},
    onRequestDelete: (DeleteTarget) -> Unit,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToDashboard() }

    val ext = DukaanTheme.extendedColors
    val snap = uiState.snapshot
    val currency = uiState.businessProfile.currencyCode
    val query = uiState.searchQuery.trim().lowercase()
    val filter = uiState.activeFilter
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val rangeLabel = stringResource(uiState.selectedTimeRange.labelRes)

    val (primaryActionLabel, primaryForm) = when (destination) {
        DukaanDestination.PRODUCTS, DukaanDestination.INVENTORY ->
            stringResource(R.string.action_add_product) to ActiveModalForm.ADD_PRODUCT
        DukaanDestination.SALES ->
            stringResource(R.string.action_quick_sale) to ActiveModalForm.NEW_SALE
        DukaanDestination.PURCHASES ->
            stringResource(R.string.action_new_purchase) to ActiveModalForm.RECORD_PURCHASE
        DukaanDestination.CUSTOMERS ->
            stringResource(R.string.action_add_customer) to ActiveModalForm.ADD_CUSTOMER
        DukaanDestination.SUPPLIERS ->
            stringResource(R.string.action_add_supplier) to ActiveModalForm.ADD_SUPPLIER
        DukaanDestination.EXPENSES ->
            stringResource(R.string.action_add_expense) to ActiveModalForm.LOG_EXPENSE
        DukaanDestination.FINANCIALS ->
            stringResource(R.string.action_account_entry) to ActiveModalForm.RECORD_ACCOUNT_TX
        else -> null to null
    }

    val summaryStat = when (destination) {
        DukaanDestination.PRODUCTS ->
            stringResource(R.string.summary_products, snap.products.size)
        DukaanDestination.INVENTORY ->
            stringResource(R.string.summary_inventory, PkrFormatter.format(uiState.metrics.inventoryValuePkr, currencyCode = currency))
        DukaanDestination.SALES ->
            stringResource(
                R.string.summary_sales,
                snap.sales.size,
                PkrFormatter.format(snap.sales.sumOf { it.totalPkr }, currencyCode = currency)
            )
        DukaanDestination.CUSTOMERS ->
            stringResource(R.string.summary_customers, PkrFormatter.format(uiState.metrics.khataReceivablePkr, currencyCode = currency))
        DukaanDestination.PURCHASES ->
            stringResource(R.string.summary_purchases, PkrFormatter.format(snap.purchases.sumOf { it.amountPkr }, currencyCode = currency))
        DukaanDestination.SUPPLIERS ->
            stringResource(R.string.summary_suppliers, PkrFormatter.format(uiState.metrics.supplierPayablePkr, currencyCode = currency))
        DukaanDestination.EXPENSES ->
            stringResource(R.string.summary_expenses, PkrFormatter.format(snap.expenses.sumOf { it.amountPkr }, currencyCode = currency))
        DukaanDestination.FINANCIALS ->
            stringResource(R.string.summary_financials, PkrFormatter.format(uiState.metrics.totalCashBalancePkr, currencyCode = currency))
        DukaanDestination.REPORTS ->
            stringResource(
                R.string.summary_reports,
                rangeLabel,
                PkrFormatter.format(uiState.metrics.netProfitPkr, currencyCode = currency)
            )
        DukaanDestination.DASHBOARD, DukaanDestination.SETTINGS -> ""
    }

    val allLabel = stringResource(R.string.filter_all)
    val withBalanceLabel = stringResource(R.string.filter_with_balance)
    val inStockLabel = stringResource(PaymentStatus.IN_STOCK.labelRes)
    val lowStockLabel = stringResource(PaymentStatus.LOW_STOCK.labelRes)
    val outOfStockLabel = stringResource(PaymentStatus.OUT_OF_STOCK.labelRes)
    val paidLabel = stringResource(PaymentStatus.PAID.labelRes)
    val partialLabel = stringResource(PaymentStatus.PARTIAL.labelRes)
    val creditLabel = stringResource(PaymentStatus.CREDIT.labelRes)
    val pendingLabel = stringResource(PaymentStatus.PENDING.labelRes)
    val receivedLabel = stringResource(PaymentStatus.RECEIVED.labelRes)

    val (filterOptions, filterLabels) = when (destination) {
        DukaanDestination.PRODUCTS -> {
            val cats = snap.products.map { it.category }.distinct()
            if (cats.isEmpty()) emptyList<String>() to emptyMap()
            else (listOf("All") + cats) to mapOf("All" to allLabel)
        }
        DukaanDestination.INVENTORY -> {
            if (snap.products.isEmpty()) emptyList<String>() to emptyMap()
            else listOf("All", "In Stock", "Low Stock", "Out of Stock") to mapOf(
                "All" to allLabel,
                "In Stock" to inStockLabel,
                "Low Stock" to lowStockLabel,
                "Out of Stock" to outOfStockLabel
            )
        }
        DukaanDestination.SALES -> {
            if (snap.sales.isEmpty()) emptyList<String>() to emptyMap()
            else listOf("All", "Paid", "Partial", "Credit") to mapOf(
                "All" to allLabel,
                "Paid" to paidLabel,
                "Partial" to partialLabel,
                "Credit" to creditLabel
            )
        }
        DukaanDestination.CUSTOMERS -> {
            if (snap.customers.isEmpty()) emptyList<String>() to emptyMap()
            else listOf("All", "With Balance") to mapOf(
                "All" to allLabel,
                "With Balance" to withBalanceLabel
            )
        }
        DukaanDestination.PURCHASES -> {
            if (snap.purchases.isEmpty()) emptyList<String>() to emptyMap()
            else listOf("All", "Pending", "Received", "Paid") to mapOf(
                "All" to allLabel,
                "Pending" to pendingLabel,
                "Received" to receivedLabel,
                "Paid" to paidLabel
            )
        }
        DukaanDestination.SUPPLIERS -> {
            val cats = snap.suppliers.map { it.category }.distinct()
            if (cats.isEmpty()) emptyList<String>() to emptyMap()
            else (listOf("All") + cats) to mapOf("All" to allLabel)
        }
        DukaanDestination.EXPENSES -> {
            val distinctCats = snap.expenses.map { it.category }.distinct()
            if (distinctCats.isEmpty()) emptyList<String>() to emptyMap()
            else {
                val labels = mutableMapOf("All" to allLabel)
                distinctCats.forEach { cat -> labels[cat] = localizedExpenseCategory(cat) }
                (listOf("All") + distinctCats) to labels
            }
        }
        else -> emptyList<String>() to emptyMap()
    }

    val plannedCapabilities = destination.plannedCapabilitiesRes?.let { stringArrayResource(it).toList() }.orEmpty()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val horizontalPad = if (maxWidth >= 560.dp) 24.dp else 16.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1280.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = 18.dp,
                bottom = 28.dp + bottomInset
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Module Banner
            item {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = destination.selectedIcon,
                                        contentDescription = stringResource(destination.labelRes),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = stringResource(destination.labelRes),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        TonePill(
                                            text = stringResource(R.string.badge_foundation),
                                            background = ext.warningContainer,
                                            contentColor = ext.warning
                                        )
                                    }
                                    Text(
                                        text = stringResource(destination.subtitleRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = summaryStat,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (destination == DukaanDestination.FINANCIALS) {
                                    OutlinedButton(
                                        onClick = { onOpenForm(ActiveModalForm.RECORD_OTHER_INCOME) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("financials_other_income_button")
                                    ) {
                                        Text(stringResource(R.string.action_other_income))
                                    }
                                }
                                if (primaryActionLabel != null && primaryForm != null) {
                                    Button(
                                        onClick = { onOpenForm(primaryForm) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("module_primary_action")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(primaryActionLabel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Search & Filters (except Reports summary)
            if (destination != DukaanDestination.REPORTS) {
                item {
                    SearchFilterBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchChange,
                        placeholder = stringResource(
                            R.string.module_search_hint,
                            stringResource(destination.labelRes).lowercase()
                        ),
                        filters = filterOptions,
                        filterLabels = filterLabels,
                        selectedFilter = filter,
                        onFilterSelected = onFilterSelect
                    )
                }
            }

            // Module Table wired to persistent Room Repository
            item {
                when (destination) {
                    DukaanDestination.PRODUCTS -> ProductsTable(
                        products = snap.products,
                        query = query,
                        filter = filter,
                        currency = currency,
                        onEdit = onEditProduct,
                        onDelete = { onRequestDelete(DeleteTarget.ProductTarget(it.id, it.name)) }
                    )
                    DukaanDestination.INVENTORY -> InventoryTable(
                        products = snap.products,
                        query = query,
                        filter = filter,
                        currency = currency
                    )
                    DukaanDestination.SALES -> SalesTable(
                        sales = snap.sales,
                        query = query,
                        filter = filter,
                        currency = currency,
                        onReturnSale = onReturnSale
                    )
                    DukaanDestination.CUSTOMERS -> CustomersTable(
                        customers = snap.customers,
                        query = query,
                        filter = filter,
                        currency = currency,
                        onRecordPayment = onRecordPayment,
                        onEdit = onEditCustomer,
                        onDelete = { onRequestDelete(DeleteTarget.CustomerTarget(it.id, it.name)) }
                    )
                    DukaanDestination.PURCHASES -> PurchasesTable(
                        purchases = snap.purchases,
                        query = query,
                        filter = filter,
                        currency = currency,
                        onReceivePurchase = onReceivePurchase
                    )
                    DukaanDestination.SUPPLIERS -> SuppliersTable(
                        suppliers = snap.suppliers,
                        query = query,
                        filter = filter,
                        currency = currency,
                        onPaySupplier = onPaySupplier,
                        onEdit = onEditSupplier,
                        onDelete = { onRequestDelete(DeleteTarget.SupplierTarget(it.id, it.name)) }
                    )
                    DukaanDestination.EXPENSES -> ExpensesTable(
                        expenses = snap.expenses,
                        query = query,
                        filter = filter,
                        currency = currency
                    )
                    DukaanDestination.FINANCIALS -> FinancialsTable(
                        accounts = snap.accounts,
                        query = query,
                        currency = currency
                    )
                    DukaanDestination.REPORTS -> ReportsPreviewCard(uiState)
                    DukaanDestination.DASHBOARD, DukaanDestination.SETTINGS -> Spacer(Modifier)
                }
            }

            // Secondary Accounting History Tables wired to Room
            if (destination == DukaanDestination.CUSTOMERS) {
                item {
                    CustomerPaymentHistoryTable(
                        payments = snap.customerPayments,
                        query = query,
                        currency = currency
                    )
                }
            }
            if (destination == DukaanDestination.SUPPLIERS) {
                item {
                    SupplierPaymentHistoryTable(
                        payments = snap.supplierPayments,
                        query = query,
                        currency = currency
                    )
                }
            }
            if (destination == DukaanDestination.SALES) {
                item {
                    SalesReturnsHistoryTable(
                        returns = snap.salesReturns,
                        query = query,
                        currency = currency
                    )
                }
            }
            if (destination == DukaanDestination.FINANCIALS) {
                item {
                    OtherIncomeTable(
                        items = snap.otherIncome,
                        query = query,
                        currency = currency
                    )
                }
                item {
                    AccountTransactionsTable(
                        transactions = snap.accountTransactions,
                        query = query,
                        currency = currency
                    )
                }
            }

            // Planned Capabilities Roadmap Card
            if (plannedCapabilities.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.subtleBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.module_planned_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            plannedCapabilities.forEach { capability ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = ext.mutedText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = capability,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowActionsCell(
    editTag: String,
    deleteTag: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag(editTag)
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.action_edit),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag(deleteTag)
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.action_delete),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ProductsTable(
    products: List<Product>,
    query: String,
    filter: String,
    currency: String,
    onEdit: (Product) -> Unit,
    onDelete: (Product) -> Unit
) {
    val rows = products.filter { p ->
        val matchesQ = query.isEmpty() ||
            p.name.lowercase().contains(query) ||
            p.sku.lowercase().contains(query) ||
            p.category.lowercase().contains(query)
        val matchesF = filter == "All" || p.category == filter
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_products_title),
        subtitle = stringResource(R.string.table_products_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = products.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_products)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_sku), 88.dp) {
                Text(LocaleHelper.ltr(it.sku), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_product), 192.dp) {
                Text(it.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_category), 112.dp) {
                Text(it.category, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_unit), 76.dp) {
                Text(it.unit, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_purchase_price), 116.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.costPricePkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_sale_price), 116.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.salePricePkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            },
            TableColumn(stringResource(R.string.action_actions), 104.dp, alignEnd = true) { product ->
                RowActionsCell(
                    editTag = "edit_product_${product.id}",
                    deleteTag = "delete_product_${product.id}",
                    onEdit = { onEdit(product) },
                    onDelete = { onDelete(product) }
                )
            }
        )
    )
}

@Composable
private fun InventoryTable(products: List<Product>, query: String, filter: String, currency: String) {
    val rows = products.filter { p ->
        val matchesQ = query.isEmpty() || p.name.lowercase().contains(query) || p.sku.lowercase().contains(query)
        val matchesF = filter == "All" || p.stockStatus.label == filter
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_inventory_title),
        subtitle = stringResource(R.string.table_inventory_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = products.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_inventory)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_product), 200.dp) {
                Text(it.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_quantity), 98.dp) {
                Text("${LocaleHelper.ltr(it.stockQty.toString())} ${it.unit}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_reorder_level), 102.dp) {
                Text(LocaleHelper.ltr(it.reorderLevel.toString()), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_status), 118.dp) { StatusBadge(it.stockStatus) },
            TableColumn(stringResource(R.string.col_value), 118.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.inventoryValuePkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        )
    )
}

@Composable
private fun SalesTable(
    sales: List<SaleRecord>,
    query: String,
    filter: String,
    currency: String,
    onReturnSale: (SaleRecord) -> Unit
) {
    val rows = sales.filter { s ->
        val matchesQ = query.isEmpty() || s.invoiceNo.lowercase().contains(query) ||
            s.customerName.lowercase().contains(query) || s.productName.lowercase().contains(query)
        val matchesF = filter == "All" || s.status.label == filter
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_sales_title),
        subtitle = stringResource(R.string.table_sales_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = sales.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_sales)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_invoice), 96.dp) {
                Text(LocaleHelper.ltr(it.invoiceNo), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_customer), 150.dp) {
                val displayCustomer = if (it.customerId.isBlank() && it.customerName == "Walk-in") {
                    stringResource(R.string.walk_in_customer)
                } else {
                    it.customerName
                }
                Text(displayCustomer, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_item), 188.dp) {
                Text("${LocaleHelper.ltr("${it.quantity}×")} ${it.productName}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_method), 96.dp) {
                Text(stringResource(it.method.labelRes), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_status), 104.dp) { StatusBadge(it.status) },
            TableColumn(stringResource(R.string.col_amount), 114.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.totalPkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            },
            TableColumn(stringResource(R.string.action_actions), 64.dp, alignEnd = true) { sale ->
                IconButton(
                    onClick = { onReturnSale(sale) },
                    modifier = Modifier.testTag("return_sale_${sale.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay,
                        contentDescription = stringResource(R.string.action_return_sale),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )
    )
}

@Composable
private fun CustomersTable(
    customers: List<Customer>,
    query: String,
    filter: String,
    currency: String,
    onRecordPayment: (Customer) -> Unit,
    onEdit: (Customer) -> Unit,
    onDelete: (Customer) -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val rows = customers.filter { c ->
        val matchesQ = query.isEmpty() ||
            c.name.lowercase().contains(query) ||
            c.phone.lowercase().contains(query) ||
            c.city.lowercase().contains(query)
        val matchesF = filter == "All" || (filter == "With Balance" && c.khataBalancePkr > 0)
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_customers_title),
        subtitle = stringResource(R.string.table_customers_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = customers.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_customers)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_customer), 160.dp) {
                Text(it.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_phone), 132.dp) {
                Text(LocaleHelper.ltr(it.phone.ifBlank { "—" }), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_location), 112.dp) {
                Text(it.city.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_lifetime), 116.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.totalPurchasesPkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_balance_due), 124.dp, alignEnd = true) {
                Text(
                    text = PkrFormatter.format(it.khataBalancePkr, currencyCode = currency),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (it.khataBalancePkr > 0) ext.warning else ext.positive
                )
            },
            TableColumn(stringResource(R.string.action_actions), 152.dp, alignEnd = true) { customer ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onRecordPayment(customer) },
                        enabled = customer.khataBalancePkr > 0.0,
                        modifier = Modifier.testTag("record_payment_${customer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = stringResource(R.string.action_record_payment),
                            tint = if (customer.khataBalancePkr > 0.0) {
                                ext.positive
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    RowActionsCell(
                        editTag = "edit_customer_${customer.id}",
                        deleteTag = "delete_customer_${customer.id}",
                        onEdit = { onEdit(customer) },
                        onDelete = { onDelete(customer) }
                    )
                }
            }
        )
    )
}

@Composable
private fun CustomerPaymentHistoryTable(
    payments: List<CustomerPayment>,
    query: String,
    currency: String
) {
    val ext = DukaanTheme.extendedColors
    val rows = payments.filter { p ->
        query.isEmpty() ||
            p.customerName.lowercase().contains(query) ||
            p.note.lowercase().contains(query) ||
            p.dateLabel.lowercase().contains(query)
    }
    DataTableCard(
        title = stringResource(R.string.table_customer_payments_title),
        subtitle = stringResource(R.string.table_customer_payments_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = payments.size,
            query = query,
            filter = "All",
            noRecordsText = stringResource(R.string.empty_customer_payments)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 108.dp) {
                Text(LocaleHelper.ltr(it.dateLabel), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_customer), 156.dp) {
                Text(it.customerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_method), 104.dp) {
                Text(stringResource(it.method.labelRes), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_note), 180.dp) {
                Text(it.note.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_amount), 120.dp, alignEnd = true) {
                Text(
                    text = PkrFormatter.format(it.amountPkr, currencyCode = currency),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.positive
                )
            }
        )
    )
}

@Composable
private fun PurchasesTable(
    purchases: List<PurchaseOrder>,
    query: String,
    filter: String,
    currency: String,
    onReceivePurchase: (PurchaseOrder) -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val rows = purchases.filter { p ->
        val matchesQ = query.isEmpty() || p.poNumber.lowercase().contains(query) ||
            p.supplierName.lowercase().contains(query) || p.itemsSummary.lowercase().contains(query)
        val matchesF = filter == "All" || p.status.label == filter
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_purchases_title),
        subtitle = stringResource(R.string.table_purchases_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = purchases.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_purchases)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_po_no), 92.dp) {
                Text(LocaleHelper.ltr(it.poNumber), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_supplier), 160.dp) {
                Text(it.supplierName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_items), 164.dp) {
                Text(it.itemsSummary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_status), 104.dp) { StatusBadge(it.status) },
            TableColumn(stringResource(R.string.col_amount), 112.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.amountPkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            },
            TableColumn(stringResource(R.string.action_actions), 72.dp, alignEnd = true) { po ->
                if (po.receivedAtMillis == null) {
                    IconButton(
                        onClick = { onReceivePurchase(po) },
                        modifier = Modifier.testTag("receive_purchase_${po.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory,
                            contentDescription = stringResource(R.string.action_receive_stock),
                            tint = ext.positive,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Text(stringResource(PaymentStatus.RECEIVED.labelRes), style = MaterialTheme.typography.labelSmall, color = ext.positive)
                }
            }
        )
    )
}

@Composable
private fun SuppliersTable(
    suppliers: List<Supplier>,
    query: String,
    filter: String,
    currency: String,
    onPaySupplier: (Supplier) -> Unit,
    onEdit: (Supplier) -> Unit,
    onDelete: (Supplier) -> Unit
) {
    val ext = DukaanTheme.extendedColors
    val rows = suppliers.filter { s ->
        val matchesQ = query.isEmpty() ||
            s.name.lowercase().contains(query) ||
            s.category.lowercase().contains(query) ||
            s.phone.lowercase().contains(query) ||
            s.city.lowercase().contains(query)
        val matchesF = filter == "All" || s.category == filter
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_suppliers_title),
        subtitle = stringResource(R.string.table_suppliers_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = suppliers.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_suppliers)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_supplier), 172.dp) {
                Text(it.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_category), 118.dp) {
                Text(it.category, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_phone), 124.dp) {
                Text(LocaleHelper.ltr(it.phone.ifBlank { "—" }), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_location), 104.dp) {
                Text(it.city.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_payable), 120.dp, alignEnd = true) {
                Text(
                    text = PkrFormatter.format(it.payablePkr, currencyCode = currency),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (it.payablePkr > 0) ext.negative else ext.positive
                )
            },
            TableColumn(stringResource(R.string.action_actions), 152.dp, alignEnd = true) { supplier ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onPaySupplier(supplier) },
                        enabled = supplier.payablePkr > 0.0,
                        modifier = Modifier.testTag("pay_supplier_${supplier.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = stringResource(R.string.action_pay_supplier),
                            tint = if (supplier.payablePkr > 0.0) ext.positive else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    RowActionsCell(
                        editTag = "edit_supplier_${supplier.id}",
                        deleteTag = "delete_supplier_${supplier.id}",
                        onEdit = { onEdit(supplier) },
                        onDelete = { onDelete(supplier) }
                    )
                }
            }
        )
    )
}

@Composable
private fun ExpensesTable(expenses: List<ExpenseEntry>, query: String, filter: String, currency: String) {
    val ext = DukaanTheme.extendedColors
    val rows = expenses.filter { e ->
        val matchesQ = query.isEmpty() || e.description.lowercase().contains(query) || e.category.lowercase().contains(query)
        val matchesF = filter == "All" || e.category == filter
        matchesQ && matchesF
    }
    DataTableCard(
        title = stringResource(R.string.table_expenses_title),
        subtitle = stringResource(R.string.table_expenses_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = expenses.size,
            query = query,
            filter = filter,
            noRecordsText = stringResource(R.string.empty_expenses)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 90.dp) {
                Text(LocaleHelper.ltr(it.dateLabel), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_category), 124.dp) {
                Text(localizedExpenseCategory(it.category), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_description), 200.dp) {
                Text(it.description, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_paid_via), 104.dp) {
                Text(stringResource(it.method.labelRes), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_type), 96.dp) {
                TonePill(
                    text = stringResource(if (it.isOperating) R.string.expense_badge_op else R.string.expense_badge_non_op),
                    background = if (it.isOperating) MaterialTheme.colorScheme.secondaryContainer else ext.warningContainer,
                    contentColor = if (it.isOperating) MaterialTheme.colorScheme.onSecondaryContainer else ext.warning
                )
            },
            TableColumn(stringResource(R.string.col_amount), 116.dp, alignEnd = true) {
                Text(
                    text = PkrFormatter.format(it.amountPkr, currencyCode = currency),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.negative
                )
            }
        )
    )
}

@Composable
private fun FinancialsTable(accounts: List<FinancialAccount>, query: String, currency: String) {
    val rows = accounts.filter { a ->
        query.isEmpty() || a.name.lowercase().contains(query) || a.accountType.lowercase().contains(query)
    }
    DataTableCard(
        title = stringResource(R.string.table_financials_title),
        subtitle = stringResource(R.string.table_financials_count, rows.size),
        rows = rows,
        emptyMessage = resolveEmptyMessage(
            totalCount = accounts.size,
            query = query,
            filter = "All",
            noRecordsText = stringResource(R.string.empty_accounts)
        ),
        columns = listOf(
            TableColumn(stringResource(R.string.col_account), 168.dp) {
                val displayName = when (it.id) {
                    "acc_cash" -> stringResource(R.string.method_cash)
                    "acc_bank" -> stringResource(R.string.method_bank)
                    "acc_jazz" -> stringResource(R.string.method_jazzcash)
                    "acc_easy" -> stringResource(R.string.method_easypaisa)
                    else -> it.name
                }
                Text(displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_type), 124.dp) {
                val displayType = when (it.accountType) {
                    "Till Balance" -> stringResource(R.string.account_type_till)
                    "Bank Account" -> stringResource(R.string.account_type_bank)
                    "Mobile Wallet" -> stringResource(R.string.account_type_wallet)
                    else -> it.accountType
                }
                Text(displayType, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_reference), 136.dp) {
                val displayRef = when (it.detail) {
                    "Cash" -> stringResource(R.string.account_ref_cash)
                    "Bank" -> stringResource(R.string.account_ref_bank)
                    "Wallet" -> stringResource(R.string.account_ref_wallet)
                    else -> LocaleHelper.ltr(it.detail)
                }
                Text(displayRef, style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_balance), 128.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.balancePkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        )
    )
}

@Composable
private fun ReportsPreviewCard(uiState: DukaanUiState) {
    val ext = DukaanTheme.extendedColors
    val currency = uiState.businessProfile.currencyCode
    val m = uiState.metrics
    val maxFlow = maxOf(m.revenuePkr, m.expensesPkr, m.inventoryValuePkr, m.totalCashBalancePkr, m.khataReceivablePkr, m.supplierPayablePkr, 1.0)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.reports_snapshot_title, stringResource(uiState.selectedTimeRange.labelRes)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            AllocationProgressBar(
                stringResource(R.string.reports_gross_revenue),
                PkrFormatter.format(m.revenuePkr, currencyCode = currency),
                (m.revenuePkr / maxFlow).toFloat(),
                MaterialTheme.colorScheme.primary
            )
            AllocationProgressBar(
                stringResource(R.string.reports_operating_expenses),
                PkrFormatter.format(m.expensesPkr, currencyCode = currency),
                (m.expensesPkr / maxFlow).toFloat(),
                ext.negative
            )
            AllocationProgressBar(
                stringResource(R.string.reports_net_cash),
                PkrFormatter.format(m.totalCashBalancePkr, currencyCode = currency),
                (m.totalCashBalancePkr / maxFlow).toFloat(),
                ext.tealSeries
            )
            AllocationProgressBar(
                stringResource(R.string.reports_inventory_value),
                PkrFormatter.format(m.inventoryValuePkr, currencyCode = currency),
                (m.inventoryValuePkr / maxFlow).toFloat(),
                ext.warning
            )
            AllocationProgressBar(
                stringResource(R.string.reports_receivables),
                PkrFormatter.format(m.khataReceivablePkr, currencyCode = currency),
                (m.khataReceivablePkr / maxFlow).toFloat(),
                ext.info
            )
            AllocationProgressBar(
                stringResource(R.string.reports_payables),
                PkrFormatter.format(m.supplierPayablePkr, currencyCode = currency),
                (m.supplierPayablePkr / maxFlow).toFloat(),
                ext.negative.copy(alpha = 0.75f)
            )
        }
    }
}
