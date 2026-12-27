package com.example.util

import com.example.data.model.AccountTransaction
import com.example.data.model.AccountTransactionType
import com.example.data.model.CustomerPayment
import com.example.data.model.ExpenseEntry
import com.example.data.model.FinancialAccount
import com.example.data.model.OtherIncome
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.PurchaseOrder
import com.example.data.model.SaleRecord
import com.example.data.model.SalesReturn
import com.example.data.model.ShopSnapshot
import com.example.data.model.SupplierPayment
import com.example.data.repository.LocalSeedRepository
import java.util.Calendar

sealed class HisaabPeriod {
    abstract fun boundsMillis(): Pair<Long, Long>
    abstract val displayYear: Int

    data class Year(val year: Int) : HisaabPeriod() {
        override val displayYear: Int get() = year
        override fun boundsMillis(): Pair<Long, Long> {
            val cal = Calendar.getInstance()
            cal.clear()
            cal.set(year, Calendar.JANUARY, 1, 0, 0, 0)
            val start = cal.timeInMillis
            cal.set(year + 1, Calendar.JANUARY, 1, 0, 0, 0)
            return start to cal.timeInMillis
        }
    }

    data class Month(val year: Int, val monthZeroIndexed: Int) : HisaabPeriod() {
        override val displayYear: Int get() = year
        override fun boundsMillis(): Pair<Long, Long> {
            val cal = Calendar.getInstance()
            cal.clear()
            cal.set(year, monthZeroIndexed, 1, 0, 0, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            return start to cal.timeInMillis
        }
    }

    data class Custom(val startMillis: Long, val endMillisExclusive: Long) : HisaabPeriod() {
        override val displayYear: Int
            get() = Calendar.getInstance().apply { timeInMillis = startMillis }.get(Calendar.YEAR)
        override fun boundsMillis(): Pair<Long, Long> = startMillis to endMillisExclusive
    }
}

enum class LedgerEntryType {
    SALE,
    SALES_RETURN,
    CUSTOMER_PAYMENT,
    PURCHASE,
    SUPPLIER_PAYMENT,
    EXPENSE,
    OTHER_INCOME,
    OPENING_BALANCE,
    OWNER_INVESTMENT,
    OWNER_WITHDRAWAL,
    ACCOUNT_TRANSFER,
    ADJUSTMENT
}

data class ProfitAndLossSummary(
    val grossSalesPkr: Double = 0.0,
    val salesDiscountsPkr: Double = 0.0,
    val salesReturnsPkr: Double = 0.0,
    val netSalesRevenuePkr: Double = 0.0,
    val salesCogsPkr: Double = 0.0,
    val restoredCogsPkr: Double = 0.0,
    val costOfGoodsSoldPkr: Double = 0.0,
    val unknownCostSalesCount: Int = 0,
    val grossProfitPkr: Double = 0.0,
    val operatingExpensesPkr: Double = 0.0,
    val operatingProfitPkr: Double = 0.0,
    val otherIncomePkr: Double = 0.0,
    val nonOperatingExpensesPkr: Double = 0.0,
    val netProfitPkr: Double = 0.0
)

data class MonthlyHisaabRow(
    val monthZeroIndexed: Int,
    val netRevenuePkr: Double,
    val cogsPkr: Double,
    val grossProfitPkr: Double,
    val operatingExpensesPkr: Double,
    val otherIncomePkr: Double,
    val nonOperatingExpensesPkr: Double,
    val netProfitPkr: Double,
    val unknownCostSalesCount: Int
)

data class LedgerEntry(
    val id: String,
    val timestampMillis: Long,
    val dateLabel: String,
    val type: LedgerEntryType,
    val title: String,
    val partyOrAccount: String,
    val paymentMethod: PaymentMethod?,
    val amountPkr: Double,
    val isNonCashCredit: Boolean,
    val cashDeltaPkr: Double,
    val reference: String,
    val note: String
)

data class AccountReconciliationRow(
    val accountId: String,
    val accountName: String,
    val openingBalancePkr: Double,
    val totalInflowsPkr: Double,
    val totalOutflowsPkr: Double,
    val closingBalancePkr: Double,
    val currentRecordedBalancePkr: Double,
    val allTimeComputedBalancePkr: Double,
    val variancePkr: Double
)

data class YearlyHisaabReport(
    val period: HisaabPeriod,
    val startMillis: Long,
    val endMillisExclusive: Long,
    val pnl: ProfitAndLossSummary,
    val monthlyRows: List<MonthlyHisaabRow>,
    val ledger: List<LedgerEntry>,
    val accountReconciliation: List<AccountReconciliationRow>,
    val inventoryValuePkr: Double,
    val customerReceivablesPkr: Double,
    val supplierPayablesPkr: Double,
    val totalOwnerInvestmentsPkr: Double,
    val totalOwnerWithdrawalsPkr: Double,
    val totalCustomerPaymentsPkr: Double,
    val totalSupplierPaymentsPkr: Double
)

/**
 * Pure accounting engine for Yearly Hisaab.
 *
 * Strictly prevents double-counting:
 * - Customer payments settle receivables; they are NOT counted as sales revenue.
 * - Supplier payments settle payables; they are NOT counted as expenses.
 * - Opening balances, owner investments/withdrawals, and account transfers affect
 *   account balances only; they are NOT counted as revenue or expenses.
 * - Legacy sales with NULL unitCostPricePkr are NEVER guessed; they are excluded
 *   from COGS and surfaced via [ProfitAndLossSummary.unknownCostSalesCount].
 */
object YearlyHisaabCalculator {

    private val trackedAccountOrder = listOf(
        "acc_cash" to "Cash",
        "acc_bank" to "Bank",
        "acc_jazz" to "JazzCash",
        "acc_easy" to "EasyPaisa"
    )

    fun buildReport(snapshot: ShopSnapshot, period: HisaabPeriod): YearlyHisaabReport {
        val (startMillis, endMillis) = period.boundsMillis()
        val pnl = calculateProfitAndLoss(
            sales = snapshot.sales.filter { it.timestampMillis in startMillis until endMillis },
            returns = snapshot.salesReturns.filter { it.timestampMillis in startMillis until endMillis },
            expenses = snapshot.expenses.filter { it.timestampMillis in startMillis until endMillis },
            otherIncome = snapshot.otherIncome.filter { it.timestampMillis in startMillis until endMillis }
        )

        val yearBounds = HisaabPeriod.Year(period.displayYear).boundsMillis()
        val yearSales = snapshot.sales.filter { it.timestampMillis in yearBounds.first until yearBounds.second }
        val yearReturns = snapshot.salesReturns.filter { it.timestampMillis in yearBounds.first until yearBounds.second }
        val yearExpenses = snapshot.expenses.filter { it.timestampMillis in yearBounds.first until yearBounds.second }
        val yearOtherIncome = snapshot.otherIncome.filter { it.timestampMillis in yearBounds.first until yearBounds.second }

        val cal = Calendar.getInstance()
        val monthlyRows = (0..11).map { monthIdx ->
            val mPnl = calculateProfitAndLoss(
                sales = yearSales.filter { cal.apply { timeInMillis = it.timestampMillis }.get(Calendar.MONTH) == monthIdx },
                returns = yearReturns.filter { cal.apply { timeInMillis = it.timestampMillis }.get(Calendar.MONTH) == monthIdx },
                expenses = yearExpenses.filter { cal.apply { timeInMillis = it.timestampMillis }.get(Calendar.MONTH) == monthIdx },
                otherIncome = yearOtherIncome.filter { cal.apply { timeInMillis = it.timestampMillis }.get(Calendar.MONTH) == monthIdx }
            )
            MonthlyHisaabRow(
                monthZeroIndexed = monthIdx,
                netRevenuePkr = mPnl.netSalesRevenuePkr,
                cogsPkr = mPnl.costOfGoodsSoldPkr,
                grossProfitPkr = mPnl.grossProfitPkr,
                operatingExpensesPkr = mPnl.operatingExpensesPkr,
                otherIncomePkr = mPnl.otherIncomePkr,
                nonOperatingExpensesPkr = mPnl.nonOperatingExpensesPkr,
                netProfitPkr = mPnl.netProfitPkr,
                unknownCostSalesCount = mPnl.unknownCostSalesCount
            )
        }

        val ledger = buildLedger(snapshot, startMillis, endMillis)
        val reconciliation = buildAccountReconciliation(snapshot, startMillis, endMillis)

        val periodAccountTx = snapshot.accountTransactions.filter { it.timestampMillis in startMillis until endMillis }
        val totalInvestments = periodAccountTx
            .filter { it.entryType == AccountTransactionType.OWNER_INVESTMENT }
            .sumOf { it.amountPkr }
        val totalWithdrawals = periodAccountTx
            .filter { it.entryType == AccountTransactionType.OWNER_WITHDRAWAL }
            .sumOf { it.amountPkr }
        val totalCustPayments = snapshot.customerPayments
            .filter { it.timestampMillis in startMillis until endMillis }
            .sumOf { it.amountPkr }
        val totalSupPayments = snapshot.supplierPayments
            .filter { it.timestampMillis in startMillis until endMillis }
            .sumOf { it.amountPkr }

        return YearlyHisaabReport(
            period = period,
            startMillis = startMillis,
            endMillisExclusive = endMillis,
            pnl = pnl,
            monthlyRows = monthlyRows,
            ledger = ledger,
            accountReconciliation = reconciliation,
            inventoryValuePkr = snapshot.products.sumOf { it.inventoryValuePkr },
            customerReceivablesPkr = snapshot.customers.sumOf { it.khataBalancePkr },
            supplierPayablesPkr = snapshot.suppliers.sumOf { it.payablePkr },
            totalOwnerInvestmentsPkr = totalInvestments,
            totalOwnerWithdrawalsPkr = totalWithdrawals,
            totalCustomerPaymentsPkr = totalCustPayments,
            totalSupplierPaymentsPkr = totalSupPayments
        )
    }

    fun calculateProfitAndLoss(
        sales: List<SaleRecord>,
        returns: List<SalesReturn>,
        expenses: List<ExpenseEntry>,
        otherIncome: List<OtherIncome>
    ): ProfitAndLossSummary {
        var grossSales = 0.0
        var discounts = 0.0
        var salesCogs = 0.0
        var unknownCostCount = 0

        for (sale in sales) {
            val unitSale = sale.unitSalePricePkr
            grossSales += if (unitSale != null) unitSale * sale.quantity else sale.totalPkr + sale.discountPkr
            discounts += sale.discountPkr
            val unitCost = sale.unitCostPricePkr
            if (unitCost != null) {
                salesCogs += unitCost * sale.quantity
            } else {
                unknownCostCount++
            }
        }

        val returnsTotal = returns.sumOf { it.refundAmountPkr }
        val restoredCogs = returns
            .filter { it.restockInventory && it.costRestoredPkr != null }
            .sumOf { it.costRestoredPkr ?: 0.0 }

        val netRevenue = grossSales - discounts - returnsTotal
        val cogs = (salesCogs - restoredCogs).coerceAtLeast(0.0)
        val grossProfit = netRevenue - cogs
        val operatingExpenses = expenses.filter { it.isOperating }.sumOf { it.amountPkr }
        val nonOperatingExpenses = expenses.filterNot { it.isOperating }.sumOf { it.amountPkr }
        val operatingProfit = grossProfit - operatingExpenses
        val otherIncomeTotal = otherIncome.sumOf { it.amountPkr }
        val netProfit = operatingProfit + otherIncomeTotal - nonOperatingExpenses

        return ProfitAndLossSummary(
            grossSalesPkr = grossSales,
            salesDiscountsPkr = discounts,
            salesReturnsPkr = returnsTotal,
            netSalesRevenuePkr = netRevenue,
            salesCogsPkr = salesCogs,
            restoredCogsPkr = restoredCogs,
            costOfGoodsSoldPkr = cogs,
            unknownCostSalesCount = unknownCostCount,
            grossProfitPkr = grossProfit,
            operatingExpensesPkr = operatingExpenses,
            operatingProfitPkr = operatingProfit,
            otherIncomePkr = otherIncomeTotal,
            nonOperatingExpensesPkr = nonOperatingExpenses,
            netProfitPkr = netProfit
        )
    }

    private fun buildLedger(
        snapshot: ShopSnapshot,
        startMillis: Long,
        endMillis: Long
    ): List<LedgerEntry> {
        val entries = mutableListOf<LedgerEntry>()

        snapshot.sales.filter { it.timestampMillis in startMillis until endMillis }.forEach { s ->
            val isCredit = s.method == PaymentMethod.KHATA
            entries += LedgerEntry(
                id = "sale_${s.id}",
                timestampMillis = s.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(s.timestampMillis),
                type = LedgerEntryType.SALE,
                title = "${s.quantity}× ${s.productName}",
                partyOrAccount = s.customerName,
                paymentMethod = s.method,
                amountPkr = s.totalPkr,
                isNonCashCredit = isCredit,
                cashDeltaPkr = if (isCredit) 0.0 else s.totalPkr,
                reference = s.invoiceNo,
                note = if (s.discountPkr > 0.0) "Discount: ${s.discountPkr}" else ""
            )
        }

        snapshot.salesReturns.filter { it.timestampMillis in startMillis until endMillis }.forEach { r ->
            val isCredit = r.refundMethod == PaymentMethod.KHATA
            entries += LedgerEntry(
                id = "ret_${r.id}",
                timestampMillis = r.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(r.timestampMillis),
                type = LedgerEntryType.SALES_RETURN,
                title = "${r.quantity}× ${r.productName}",
                partyOrAccount = r.invoiceNo,
                paymentMethod = r.refundMethod,
                amountPkr = r.refundAmountPkr,
                isNonCashCredit = isCredit,
                cashDeltaPkr = if (isCredit) 0.0 else -r.refundAmountPkr,
                reference = r.invoiceNo,
                note = r.reason
            )
        }

        snapshot.customerPayments.filter { it.timestampMillis in startMillis until endMillis }.forEach { p ->
            entries += LedgerEntry(
                id = "cp_${p.id}",
                timestampMillis = p.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(p.timestampMillis),
                type = LedgerEntryType.CUSTOMER_PAYMENT,
                title = p.customerName,
                partyOrAccount = p.method.label,
                paymentMethod = p.method,
                amountPkr = p.amountPkr,
                isNonCashCredit = false,
                cashDeltaPkr = p.amountPkr,
                reference = "",
                note = p.note
            )
        }

        snapshot.purchases.filter { it.timestampMillis in startMillis until endMillis }.forEach { po ->
            val isCredit = po.status == PaymentStatus.CREDIT
            entries += LedgerEntry(
                id = "po_${po.id}",
                timestampMillis = po.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(po.timestampMillis),
                type = LedgerEntryType.PURCHASE,
                title = po.itemsSummary,
                partyOrAccount = po.supplierName,
                paymentMethod = if (isCredit) PaymentMethod.KHATA else po.paymentMethod,
                amountPkr = po.amountPkr,
                isNonCashCredit = isCredit,
                cashDeltaPkr = if (isCredit) 0.0 else -po.amountPkr,
                reference = po.poNumber,
                note = if (po.receivedAtMillis == null) "Pending" else ""
            )
        }

        snapshot.supplierPayments.filter { it.timestampMillis in startMillis until endMillis }.forEach { sp ->
            entries += LedgerEntry(
                id = "sp_${sp.id}",
                timestampMillis = sp.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(sp.timestampMillis),
                type = LedgerEntryType.SUPPLIER_PAYMENT,
                title = sp.supplierName,
                partyOrAccount = sp.method.label,
                paymentMethod = sp.method,
                amountPkr = sp.amountPkr,
                isNonCashCredit = false,
                cashDeltaPkr = -sp.amountPkr,
                reference = "",
                note = sp.note
            )
        }

        snapshot.expenses.filter { it.timestampMillis in startMillis until endMillis }.forEach { e ->
            entries += LedgerEntry(
                id = "ex_${e.id}",
                timestampMillis = e.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(e.timestampMillis),
                type = LedgerEntryType.EXPENSE,
                title = e.description,
                partyOrAccount = e.category,
                paymentMethod = e.method,
                amountPkr = e.amountPkr,
                isNonCashCredit = false,
                cashDeltaPkr = -e.amountPkr,
                reference = "",
                note = if (e.isOperating) "" else "Non-operating"
            )
        }

        snapshot.otherIncome.filter { it.timestampMillis in startMillis until endMillis }.forEach { oi ->
            entries += LedgerEntry(
                id = "oi_${oi.id}",
                timestampMillis = oi.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(oi.timestampMillis),
                type = LedgerEntryType.OTHER_INCOME,
                title = oi.description,
                partyOrAccount = oi.category,
                paymentMethod = oi.method,
                amountPkr = oi.amountPkr,
                isNonCashCredit = false,
                cashDeltaPkr = oi.amountPkr,
                reference = "",
                note = ""
            )
        }

        snapshot.accountTransactions.filter { it.timestampMillis in startMillis until endMillis }.forEach { at ->
            val lType = when (at.entryType) {
                AccountTransactionType.OPENING_BALANCE -> LedgerEntryType.OPENING_BALANCE
                AccountTransactionType.OWNER_INVESTMENT -> LedgerEntryType.OWNER_INVESTMENT
                AccountTransactionType.OWNER_WITHDRAWAL -> LedgerEntryType.OWNER_WITHDRAWAL
                AccountTransactionType.ACCOUNT_TRANSFER -> LedgerEntryType.ACCOUNT_TRANSFER
                AccountTransactionType.ADJUSTMENT -> LedgerEntryType.ADJUSTMENT
            }
            val cashDelta = when (at.entryType) {
                AccountTransactionType.OPENING_BALANCE,
                AccountTransactionType.OWNER_INVESTMENT -> at.amountPkr
                AccountTransactionType.OWNER_WITHDRAWAL -> -at.amountPkr
                AccountTransactionType.ACCOUNT_TRANSFER -> 0.0
                AccountTransactionType.ADJUSTMENT -> when {
                    at.toAccountId != null && at.fromAccountId == null -> at.amountPkr
                    at.fromAccountId != null && at.toAccountId == null -> -at.amountPkr
                    else -> 0.0
                }
            }
            val routeLabel = buildString {
                if (!at.fromAccountId.isNullOrBlank()) append(accountDisplayName(at.fromAccountId))
                if (!at.fromAccountId.isNullOrBlank() && !at.toAccountId.isNullOrBlank()) append(" → ")
                if (!at.toAccountId.isNullOrBlank()) append(accountDisplayName(at.toAccountId))
            }
            entries += LedgerEntry(
                id = "at_${at.id}",
                timestampMillis = at.timestampMillis,
                dateLabel = CashflowCalculator.formatDateLabel(at.timestampMillis),
                type = lType,
                title = at.description,
                partyOrAccount = routeLabel,
                paymentMethod = null,
                amountPkr = at.amountPkr,
                isNonCashCredit = false,
                cashDeltaPkr = cashDelta,
                reference = "",
                note = at.note
            )
        }

        return entries.sortedWith(compareByDescending<LedgerEntry> { it.timestampMillis }.thenByDescending { it.id })
    }

    private data class AccountEvent(val accountId: String, val timestampMillis: Long, val deltaPkr: Double)

    private fun buildAccountReconciliation(
        snapshot: ShopSnapshot,
        startMillis: Long,
        endMillis: Long
    ): List<AccountReconciliationRow> {
        val events = mutableListOf<AccountEvent>()

        snapshot.sales.forEach { s ->
            val id = accountIdForMethod(s.method) ?: return@forEach
            events += AccountEvent(id, s.timestampMillis, s.totalPkr)
        }
        snapshot.salesReturns.forEach { r ->
            val id = accountIdForMethod(r.refundMethod) ?: return@forEach
            events += AccountEvent(id, r.timestampMillis, -r.refundAmountPkr)
        }
        snapshot.customerPayments.forEach { p ->
            val id = accountIdForMethod(p.method) ?: return@forEach
            events += AccountEvent(id, p.timestampMillis, p.amountPkr)
        }
        snapshot.purchases.forEach { po ->
            if (po.status == PaymentStatus.CREDIT) return@forEach
            val id = accountIdForMethod(po.paymentMethod) ?: return@forEach
            events += AccountEvent(id, po.timestampMillis, -po.amountPkr)
        }
        snapshot.supplierPayments.forEach { sp ->
            val id = accountIdForMethod(sp.method) ?: return@forEach
            events += AccountEvent(id, sp.timestampMillis, -sp.amountPkr)
        }
        snapshot.expenses.forEach { e ->
            val id = accountIdForMethod(e.method) ?: return@forEach
            events += AccountEvent(id, e.timestampMillis, -e.amountPkr)
        }
        snapshot.otherIncome.forEach { oi ->
            val id = accountIdForMethod(oi.method) ?: return@forEach
            events += AccountEvent(id, oi.timestampMillis, oi.amountPkr)
        }
        snapshot.accountTransactions.forEach { at ->
            if (!at.fromAccountId.isNullOrBlank()) {
                events += AccountEvent(at.fromAccountId, at.timestampMillis, -at.amountPkr)
            }
            if (!at.toAccountId.isNullOrBlank()) {
                events += AccountEvent(at.toAccountId, at.timestampMillis, at.amountPkr)
            }
        }

        val liveById = snapshot.accounts.associateBy { it.id }
        val knownIds = (trackedAccountOrder.map { it.first } + liveById.keys + events.map { it.accountId }).distinct()

        return knownIds.mapNotNull { id ->
            val accEvents = events.filter { it.accountId == id }
            val live = liveById[id]
            // Only show accounts that have either recorded balance or transaction history
            if (live == null && accEvents.isEmpty()) return@mapNotNull null

            val opening = accEvents.filter { it.timestampMillis < startMillis }.sumOf { it.deltaPkr }
            val inRange = accEvents.filter { it.timestampMillis in startMillis until endMillis }
            val inflows = inRange.filter { it.deltaPkr > 0.0 }.sumOf { it.deltaPkr }
            val outflows = inRange.filter { it.deltaPkr < 0.0 }.sumOf { -it.deltaPkr }
            val closing = opening + inflows - outflows
            val allTime = accEvents.sumOf { it.deltaPkr }
            val currentRecorded = live?.balancePkr ?: 0.0

            AccountReconciliationRow(
                accountId = id,
                accountName = live?.name ?: accountDisplayName(id),
                openingBalancePkr = opening,
                totalInflowsPkr = inflows,
                totalOutflowsPkr = outflows,
                closingBalancePkr = closing,
                currentRecordedBalancePkr = currentRecorded,
                allTimeComputedBalancePkr = allTime,
                variancePkr = currentRecorded - allTime
            )
        }
    }

    private fun accountIdForMethod(method: PaymentMethod): String? =
        LocalSeedRepository.accountTemplateFor(method)?.id

    fun accountDisplayName(accountId: String): String = when (accountId) {
        "acc_cash" -> "Cash"
        "acc_bank" -> "Bank"
        "acc_jazz" -> "JazzCash"
        "acc_easy" -> "EasyPaisa"
        else -> accountId
    }
}
