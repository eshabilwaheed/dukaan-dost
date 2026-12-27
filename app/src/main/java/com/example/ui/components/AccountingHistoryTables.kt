package com.example.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AccountTransaction
import com.example.data.model.AccountTransactionType
import com.example.data.model.OtherIncome
import com.example.data.model.SalesReturn
import com.example.data.model.SupplierPayment
import com.example.ui.theme.DukaanTheme
import com.example.util.CashflowCalculator
import com.example.util.LocaleHelper
import com.example.util.PkrFormatter
import com.example.util.YearlyHisaabCalculator

@Composable
fun SupplierPaymentHistoryTable(
    payments: List<SupplierPayment>,
    query: String,
    currency: String
) {
    val ext = DukaanTheme.extendedColors
    val rows = payments.filter { p ->
        query.isEmpty() || p.supplierName.lowercase().contains(query) || p.note.lowercase().contains(query)
    }
    DataTableCard(
        title = stringResource(R.string.table_supplier_payments_title),
        subtitle = stringResource(R.string.table_supplier_payments_count, rows.size),
        rows = rows,
        emptyMessage = stringResource(R.string.empty_supplier_payments),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 104.dp) {
                Text(LocaleHelper.ltr(it.dateLabel), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_supplier), 160.dp) {
                Text(it.supplierName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_method), 104.dp) {
                Text(stringResource(it.method.labelRes), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_note), 160.dp) {
                Text(it.note.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_amount), 116.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.amountPkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = ext.negative)
            }
        )
    )
}

@Composable
fun SalesReturnsHistoryTable(
    returns: List<SalesReturn>,
    query: String,
    currency: String
) {
    val ext = DukaanTheme.extendedColors
    val rows = returns.filter { r ->
        query.isEmpty() || r.invoiceNo.lowercase().contains(query) || r.productName.lowercase().contains(query) || r.reason.lowercase().contains(query)
    }
    DataTableCard(
        title = stringResource(R.string.table_sales_returns_title),
        subtitle = stringResource(R.string.table_sales_returns_count, rows.size),
        rows = rows,
        emptyMessage = stringResource(R.string.empty_sales_returns),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 102.dp) {
                Text(LocaleHelper.ltr(CashflowCalculator.formatDateLabel(it.timestampMillis)), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_invoice), 92.dp) {
                Text(LocaleHelper.ltr(it.invoiceNo), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_item), 160.dp) {
                Text("${LocaleHelper.ltr("${it.quantity}×")} ${it.productName}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_method), 98.dp) {
                Text(stringResource(it.refundMethod.labelRes), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_amount), 112.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.refundAmountPkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = ext.warning)
            }
        )
    )
}

@Composable
fun OtherIncomeTable(
    items: List<OtherIncome>,
    query: String,
    currency: String
) {
    val ext = DukaanTheme.extendedColors
    val rows = items.filter { o ->
        query.isEmpty() || o.description.lowercase().contains(query) || o.category.lowercase().contains(query)
    }
    DataTableCard(
        title = stringResource(R.string.table_other_income_title),
        subtitle = stringResource(R.string.table_other_income_count, rows.size),
        rows = rows,
        emptyMessage = stringResource(R.string.empty_other_income),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 102.dp) {
                Text(LocaleHelper.ltr(oDate(it)), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_category), 112.dp) {
                Text(it.category, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_description), 176.dp) {
                Text(it.description, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_method), 98.dp) {
                Text(stringResource(it.method.labelRes), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_amount), 112.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.amountPkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = ext.positive)
            }
        )
    )
}

private fun oDate(item: OtherIncome): String = item.dateLabel.ifBlank { CashflowCalculator.formatDateLabel(item.timestampMillis) }

@Composable
fun AccountTransactionsTable(
    transactions: List<AccountTransaction>,
    query: String,
    currency: String
) {
    val rows = transactions.filter { t ->
        query.isEmpty() || t.description.lowercase().contains(query) || t.note.lowercase().contains(query)
    }
    DataTableCard(
        title = stringResource(R.string.table_account_tx_title),
        subtitle = stringResource(R.string.table_account_tx_count, rows.size),
        rows = rows,
        emptyMessage = stringResource(R.string.empty_account_tx),
        columns = listOf(
            TableColumn(stringResource(R.string.col_date), 102.dp) {
                Text(LocaleHelper.ltr(CashflowCalculator.formatDateLabel(it.timestampMillis)), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_type), 120.dp) {
                val res = when (it.entryType) {
                    AccountTransactionType.OPENING_BALANCE -> R.string.ledger_type_opening_balance
                    AccountTransactionType.OWNER_INVESTMENT -> R.string.ledger_type_owner_investment
                    AccountTransactionType.OWNER_WITHDRAWAL -> R.string.ledger_type_owner_withdrawal
                    AccountTransactionType.ACCOUNT_TRANSFER -> R.string.ledger_type_account_transfer
                    AccountTransactionType.ADJUSTMENT -> R.string.ledger_type_adjustment
                }
                Text(stringResource(res), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            },
            TableColumn(stringResource(R.string.col_description), 160.dp) {
                Text(it.description, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            TableColumn(stringResource(R.string.col_reference), 130.dp) {
                val route = listOfNotNull(
                    it.fromAccountId?.let(YearlyHisaabCalculator::accountDisplayName),
                    it.toAccountId?.let(YearlyHisaabCalculator::accountDisplayName)
                ).joinToString(" → ")
                Text(LocaleHelper.ltr(route), style = MaterialTheme.typography.bodySmall)
            },
            TableColumn(stringResource(R.string.col_amount), 112.dp, alignEnd = true) {
                Text(PkrFormatter.format(it.amountPkr, currencyCode = currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
        )
    )
}
