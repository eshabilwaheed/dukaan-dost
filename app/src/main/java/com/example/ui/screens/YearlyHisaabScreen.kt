package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DataTableCard
import com.example.ui.components.TableColumn
import com.example.ui.components.TonePill
import com.example.ui.theme.DukaanTheme
import com.example.util.CashflowCalculator
import com.example.util.HisaabExporter
import com.example.util.HisaabPeriod
import com.example.util.LedgerEntryType
import com.example.util.LocaleHelper
import com.example.util.MonthlyHisaabRow
import com.example.util.PkrFormatter
import com.example.viewmodel.DukaanUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MonthShortLabels = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearlyHisaabScreen(
    uiState: DukaanUiState,
    onSelectPeriod: (HisaabPeriod) -> Unit,
    onNotify: (String) -> Unit,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToDashboard() }

    val ext = DukaanTheme.extendedColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report = uiState.hisaabReport
    val period = uiState.hisaabPeriod
    val currency = uiState.businessProfile.currencyCode
    val businessName = uiState.businessProfile.businessName.ifBlank { stringResource(R.string.app_name) }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    val periodLabel = when (period) {
        is HisaabPeriod.Year -> period.year.toString()
        is HisaabPeriod.Month -> "${MonthShortLabels[period.monthZeroIndexed]} ${period.year}"
        is HisaabPeriod.Custom -> "${CashflowCalculator.formatDateLabel(period.startMillis)} – ${CashflowCalculator.formatDateLabel(period.endMillisExclusive - 1L)}"
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        HisaabExporter.writePdfToStream(report, businessName, periodLabel, currency, out)
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            onNotify(context.getString(if (ok) R.string.yh_export_success else R.string.yh_export_failed))
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        HisaabExporter.writeXlsxToStream(report, businessName, periodLabel, currency, out)
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            onNotify(context.getString(if (ok) R.string.yh_export_success else R.string.yh_export_failed))
        }
    }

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
            contentPadding = PaddingValues(start = horizontalPad, end = horizontalPad, top = 18.dp, bottom = 28.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Export Actions
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.subtleBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Assessment,
                                    contentDescription = stringResource(R.string.yh_title),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(stringResource(R.string.yh_title), style = MaterialTheme.typography.headlineSmall)
                                    Text(stringResource(R.string.yh_subtitle), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                                }
                            }
                        }

                        // Year & Export Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onSelectPeriod(HisaabPeriod.Year(period.displayYear - 1)) },
                                    modifier = Modifier.testTag("yh_prev_year")
                                ) {
                                    Icon(Icons.Outlined.ChevronLeft, contentDescription = null)
                                }
                                Text(
                                    text = LocaleHelper.ltr(periodLabel),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                IconButton(
                                    onClick = { onSelectPeriod(HisaabPeriod.Year(period.displayYear + 1)) },
                                    modifier = Modifier.testTag("yh_next_year")
                                ) {
                                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { pdfLauncher.launch("DukaanDost_Hisaab_${period.displayYear}.pdf") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("yh_export_pdf")
                                ) {
                                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" ${stringResource(R.string.yh_export_pdf)}")
                                }
                                OutlinedButton(
                                    onClick = { xlsxLauncher.launch("DukaanDost_Hisaab_${period.displayYear}.xlsx") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("yh_export_excel")
                                ) {
                                    Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" ${stringResource(R.string.yh_export_excel)}")
                                }
                            }
                        }

                        // Month & Custom Range Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = period is HisaabPeriod.Year,
                                onClick = { onSelectPeriod(HisaabPeriod.Year(period.displayYear)) },
                                label = { Text(stringResource(R.string.yh_all_months)) }
                            )
                            FilterChip(
                                selected = period is HisaabPeriod.Custom,
                                onClick = { showDateRangePicker = true },
                                leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(stringResource(R.string.yh_pick_range)) }
                            )
                            MonthShortLabels.forEachIndexed { idx, label ->
                                val isSel = period is HisaabPeriod.Month && period.monthZeroIndexed == idx
                                FilterChip(
                                    selected = isSel,
                                    onClick = { onSelectPeriod(HisaabPeriod.Month(period.displayYear, idx)) },
                                    label = { Text(LocaleHelper.ltr(label)) }
                                )
                            }
                        }
                    }
                }
            }

            // Section Tabs
            item {
                val tabs = listOf(
                    R.string.yh_tab_pnl,
                    R.string.yh_tab_monthly,
                    R.string.yh_tab_accounts,
                    R.string.yh_tab_ledger
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, resId ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(stringResource(resId)) },
                            modifier = Modifier.testTag("yh_tab_$idx")
                        )
                    }
                }
            }

            // Unknown legacy cost warning banner
            if (report.pnl.unknownCostSalesCount > 0) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.warningContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = ext.warning, modifier = Modifier.size(20.dp))
                            Text(
                                text = stringResource(R.string.yh_unknown_cost_warning, report.pnl.unknownCostSalesCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.warning
                            )
                        }
                    }
                }
            }

            // Active Tab Content
            item {
                when (selectedTab) {
                    0 -> PnlSummarySection(report, currency)
                    1 -> MonthlyComparisonSection(report.monthlyRows, period.displayYear, currency)
                    2 -> AccountsReconciliationSection(report, currency)
                    else -> YearlyLedgerSection(report, currency)
                }
            }
        }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = report.startMillis,
            initialSelectedEndDateMillis = (report.endMillisExclusive - 1L).coerceAtLeast(report.startMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = rangeState.selectedStartDateMillis
                    val e = rangeState.selectedEndDateMillis
                    if (s != null && e != null && e >= s) {
                        onSelectPeriod(HisaabPeriod.Custom(s, e + 86_400_000L))
                    }
                    showDateRangePicker = false
                }) {
                    Text(stringResource(R.string.yh_custom_range_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PnlSummarySection(report: com.example.util.YearlyHisaabReport, currency: String) {
    val ext = DukaanTheme.extendedColors
    val pnl = report.pnl

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.yh_tab_pnl), style = MaterialTheme.typography.titleMedium)
                PnlLine(stringResource(R.string.yh_gross_sales), pnl.grossSalesPkr, currency)
                PnlLine(stringResource(R.string.yh_sales_discounts), -pnl.salesDiscountsPkr, currency)
                PnlLine(stringResource(R.string.yh_sales_returns), -pnl.salesReturnsPkr, currency)
                HorizontalDivider(color = ext.subtleBorder)
                PnlLine(stringResource(R.string.yh_net_revenue), pnl.netSalesRevenuePkr, currency, bold = true)
                PnlLine(stringResource(R.string.yh_cogs), -pnl.costOfGoodsSoldPkr, currency)
                PnlLine(stringResource(R.string.yh_gross_profit), pnl.grossProfitPkr, currency, bold = true)
                PnlLine(stringResource(R.string.yh_operating_expenses), -pnl.operatingExpensesPkr, currency)
                PnlLine(stringResource(R.string.yh_operating_profit), pnl.operatingProfitPkr, currency, bold = true)
                PnlLine(stringResource(R.string.yh_other_income), pnl.otherIncomePkr, currency)
                PnlLine(stringResource(R.string.yh_non_operating_expenses), -pnl.nonOperatingExpensesPkr, currency)
                HorizontalDivider(color = ext.subtleBorder)
                PnlLine(
                    label = stringResource(R.string.yh_net_profit),
                    amount = pnl.netProfitPkr,
                    currency = currency,
                    bold = true,
                    valueColor = if (pnl.netProfitPkr >= 0.0) ext.positive else ext.negative
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.yh_cashflow_notes_title), style = MaterialTheme.typography.titleMedium)
                PnlLine(stringResource(R.string.yh_inventory_on_hand), report.inventoryValuePkr, currency)
                PnlLine(stringResource(R.string.yh_receivables), report.customerReceivablesPkr, currency)
                PnlLine(stringResource(R.string.yh_payables), report.supplierPayablesPkr, currency)
                PnlLine(stringResource(R.string.yh_customer_payments_note), report.totalCustomerPaymentsPkr, currency)
                PnlLine(stringResource(R.string.yh_supplier_payments_note), report.totalSupplierPaymentsPkr, currency)
                PnlLine(stringResource(R.string.yh_owner_investments), report.totalOwnerInvestmentsPkr, currency)
                PnlLine(stringResource(R.string.yh_owner_withdrawals), report.totalOwnerWithdrawalsPkr, currency)
            }
        }
    }
}

@Composable
private fun PnlLine(
    label: String,
    amount: Double,
    currency: String,
    bold: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = PkrFormatter.format(amount, currencyCode = currency),
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MonthlyComparisonSection(rows: List<MonthlyHisaabRow>, year: Int, currency: String) {
    val ext = DukaanTheme.extendedColors
    val hasActivity = rows.any { it.netRevenuePkr != 0.0 || it.cogsPkr != 0.0 || it.operatingExpensesPkr != 0.0 || it.otherIncomePkr != 0.0 }
    val primaryColor = MaterialTheme.colorScheme.primary
    val positiveColor = ext.positive
    val negativeColor = ext.negative

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.subtleBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.yh_monthly_chart_title, year.toString()), style = MaterialTheme.typography.titleMedium)
                if (!hasActivity) {
                    Text(stringResource(R.string.yh_monthly_empty, year.toString()), style = MaterialTheme.typography.bodyMedium, color = ext.mutedText)
                } else {
                    // Always render numeric bar chart left-to-right even in Urdu RTL
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val maxVal = rows.maxOf { maxOf(it.netRevenuePkr, kotlin.math.abs(it.netProfitPkr), 1.0) }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            val groupWidth = size.width / 12f
                            val barWidth = (groupWidth * 0.34f).coerceAtLeast(4f)
                            rows.forEachIndexed { idx, row ->
                                val xBase = idx * groupWidth + (groupWidth - (barWidth * 2f + 2f)) / 2f
                                val revH = ((row.netRevenuePkr / maxVal).coerceIn(0.0, 1.0) * size.height * 0.9f).toFloat()
                                val netH = ((kotlin.math.abs(row.netProfitPkr) / maxVal).coerceIn(0.0, 1.0) * size.height * 0.9f).toFloat()
                                drawRoundRect(
                                    color = primaryColor,
                                    topLeft = Offset(xBase, size.height - revH),
                                    size = Size(barWidth, revH),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawRoundRect(
                                    color = if (row.netProfitPkr >= 0.0) positiveColor else negativeColor,
                                    topLeft = Offset(xBase + barWidth + 2f, size.height - netH),
                                    size = Size(barWidth, netH),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            MonthShortLabels.forEach { m ->
                                Text(m.take(1), style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            }
                        }
                    }
                }
            }
        }

        DataTableCard(
            title = stringResource(R.string.yh_tab_monthly),
            subtitle = LocaleHelper.ltr(year.toString()),
            rows = rows,
            emptyMessage = stringResource(R.string.yh_monthly_empty, year.toString()),
            columns = listOf(
                TableColumn(stringResource(R.string.yh_col_month), 72.dp) {
                    Text(LocaleHelper.ltr(MonthShortLabels[it.monthZeroIndexed]), fontWeight = FontWeight.SemiBold)
                },
                TableColumn(stringResource(R.string.yh_col_revenue), 112.dp, alignEnd = true) {
                    Text(PkrFormatter.format(it.netRevenuePkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall)
                },
                TableColumn(stringResource(R.string.yh_col_cogs), 108.dp, alignEnd = true) {
                    Text(PkrFormatter.format(it.cogsPkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall)
                },
                TableColumn(stringResource(R.string.yh_col_net), 116.dp, alignEnd = true) {
                    Text(
                        PkrFormatter.format(it.netProfitPkr, currencyCode = currency),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = if (it.netProfitPkr >= 0.0) ext.positive else ext.negative
                    )
                }
            )
        )
    }
}

@Composable
private fun AccountsReconciliationSection(report: com.example.util.YearlyHisaabReport, currency: String) {
    val ext = DukaanTheme.extendedColors
    DataTableCard(
        title = stringResource(R.string.yh_tab_accounts),
        subtitle = "${report.accountReconciliation.size}",
        rows = report.accountReconciliation,
        emptyMessage = stringResource(R.string.yh_accounts_empty),
        columns = listOf(
            TableColumn(stringResource(R.string.col_account), 110.dp) {
                Text(it.accountName, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.yh_opening_bal), 106.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.openingBalancePkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.yh_inflows), 104.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.totalInflowsPkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall, color = ext.positive)
            },
            TableColumn(stringResource(R.string.yh_outflows), 104.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.totalOutflowsPkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall, color = ext.negative)
            },
            TableColumn(stringResource(R.string.yh_closing_bal), 110.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.closingBalancePkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
            },
            TableColumn(stringResource(R.string.yh_recorded_bal), 110.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.currentRecordedBalancePkr, currencyCode = currency), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.yh_variance), 96.dp, alignEnd = true) {
                Text(
                    PkrFormatter.format(it.variancePkr, currencyCode = currency),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (kotlin.math.abs(it.variancePkr) < 0.01) ext.positive else ext.warning
                )
            }
        )
    )
}

@Composable
private fun YearlyLedgerSection(report: com.example.util.YearlyHisaabReport, currency: String) {
    val ext = DukaanTheme.extendedColors
    DataTableCard(
        title = stringResource(R.string.yh_tab_ledger),
        subtitle = stringResource(R.string.yh_ledger_count, report.ledger.size),
        rows = report.ledger,
        emptyMessage = stringResource(R.string.yh_ledger_empty),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 98.dp) {
                Text(LocaleHelper.ltr(it.dateLabel), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_type), 118.dp) {
                TonePill(
                    text = stringResource(ledgerTypeLabelRes(it.type)),
                    background = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            },
            TableColumn(stringResource(R.string.col_description), 188.dp) {
                Text(it.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_reference), 130.dp) {
                Text(it.partyOrAccount, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_amount), 118.dp, alignEnd = true) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        PkrFormatter.format(it.amountPkr, currencyCode = currency),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            it.isNonCashCredit -> ext.warning
                            it.cashDeltaPkr > 0.0 -> ext.positive
                            it.cashDeltaPkr < 0.0 -> ext.negative
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (it.isNonCashCredit) {
                        Text(stringResource(R.string.yh_non_cash_credit), style = MaterialTheme.typography.labelSmall, color = ext.warning)
                    }
                }
            }
        )
    )
}

private fun ledgerTypeLabelRes(type: LedgerEntryType): Int = when (type) {
    LedgerEntryType.SALE -> R.string.ledger_type_sale
    LedgerEntryType.SALES_RETURN -> R.string.ledger_type_sales_return
    LedgerEntryType.CUSTOMER_PAYMENT -> R.string.ledger_type_customer_payment
    LedgerEntryType.PURCHASE -> R.string.ledger_type_purchase
    LedgerEntryType.SUPPLIER_PAYMENT -> R.string.ledger_type_supplier_payment
    LedgerEntryType.EXPENSE -> R.string.ledger_type_expense
    LedgerEntryType.OTHER_INCOME -> R.string.ledger_type_other_income
    LedgerEntryType.OPENING_BALANCE -> R.string.ledger_type_opening_balance
    LedgerEntryType.OWNER_INVESTMENT -> R.string.ledger_type_owner_investment
    LedgerEntryType.OWNER_WITHDRAWAL -> R.string.ledger_type_owner_withdrawal
    LedgerEntryType.ACCOUNT_TRANSFER -> R.string.ledger_type_account_transfer
    LedgerEntryType.ADJUSTMENT -> R.string.ledger_type_adjustment
}
