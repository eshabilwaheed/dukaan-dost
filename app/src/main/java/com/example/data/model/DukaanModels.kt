package com.example.data.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.R

enum class TimeRange(val label: String, @StringRes val labelRes: Int) {
    TODAY("Today", R.string.range_today),
    WEEK("7 Days", R.string.range_week),
    MONTH("30 Days", R.string.range_month)
}

enum class PaymentMethod(val label: String, @StringRes val labelRes: Int) {
    CASH("Cash", R.string.method_cash),
    JAZZCASH("JazzCash", R.string.method_jazzcash),
    EASYPAISA("EasyPaisa", R.string.method_easypaisa),
    BANK("Bank", R.string.method_bank),
    KHATA("Khata", R.string.method_khata)
}

enum class PaymentStatus(val label: String, @StringRes val labelRes: Int) {
    PAID("Paid", R.string.status_paid),
    PARTIAL("Partial", R.string.status_partial),
    CREDIT("Credit", R.string.status_credit),
    PENDING("Pending", R.string.status_pending),
    RECEIVED("Received", R.string.status_received),
    IN_STOCK("In Stock", R.string.status_in_stock),
    LOW_STOCK("Low Stock", R.string.status_low_stock),
    OUT_OF_STOCK("Out of Stock", R.string.status_out_of_stock)
}

enum class AccountTransactionType {
    OPENING_BALANCE,
    OWNER_INVESTMENT,
    OWNER_WITHDRAWAL,
    ACCOUNT_TRANSFER,
    ADJUSTMENT
}

@Immutable
data class Product(
    val id: String,
    val sku: String,
    val name: String,
    val category: String,
    val unit: String,
    val costPricePkr: Double,
    val salePricePkr: Double,
    val stockQty: Int,
    val reorderLevel: Int
) {
    val stockStatus: PaymentStatus
        get() = when {
            stockQty <= 0 -> PaymentStatus.OUT_OF_STOCK
            stockQty <= reorderLevel -> PaymentStatus.LOW_STOCK
            else -> PaymentStatus.IN_STOCK
        }

    val inventoryValuePkr: Double
        get() = costPricePkr * stockQty.coerceAtLeast(0)
}

@Immutable
data class SaleRecord(
    val id: String,
    val invoiceNo: String,
    val dateLabel: String,
    val customerId: String,
    val customerName: String,
    val productName: String,
    val quantity: Int,
    val totalPkr: Double,
    val method: PaymentMethod,
    val status: PaymentStatus,
    val bucket: TimeRange,
    val timestampMillis: Long = System.currentTimeMillis(),
    val productId: String = "",
    val unitCostPricePkr: Double? = null,
    val unitSalePricePkr: Double? = null,
    val discountPkr: Double = 0.0
)

@Immutable
data class Customer(
    val id: String,
    val name: String,
    val phone: String,
    val city: String,
    val totalPurchasesPkr: Double,
    val khataBalancePkr: Double,
    val lastVisit: String
)

@Immutable
data class CustomerPayment(
    val id: String,
    val customerId: String,
    val customerName: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val dateLabel: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Immutable
data class Supplier(
    val id: String,
    val name: String,
    val category: String,
    val phone: String,
    val city: String,
    val totalOrders: Int,
    val payablePkr: Double
)

@Immutable
data class SupplierPayment(
    val id: String,
    val supplierId: String,
    val supplierName: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val dateLabel: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Immutable
data class PurchaseOrder(
    val id: String,
    val poNumber: String,
    val dateLabel: String,
    val supplierName: String,
    val itemsSummary: String,
    val amountPkr: Double,
    val status: PaymentStatus,
    val timestampMillis: Long = System.currentTimeMillis(),
    val supplierId: String = "",
    val receivedAtMillis: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH
)

@Immutable
data class SalesReturn(
    val id: String,
    val saleId: String,
    val invoiceNo: String,
    val productId: String,
    val productName: String,
    val quantity: Int,
    val refundAmountPkr: Double,
    val costRestoredPkr: Double? = null,
    val refundMethod: PaymentMethod,
    val restockInventory: Boolean,
    val reason: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Immutable
data class ExpenseEntry(
    val id: String,
    val dateLabel: String,
    val category: String,
    val description: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val bucket: TimeRange,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isOperating: Boolean = true
)

@Immutable
data class OtherIncome(
    val id: String,
    val category: String,
    val description: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val dateLabel: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Immutable
data class AccountTransaction(
    val id: String,
    val entryType: AccountTransactionType,
    val amountPkr: Double,
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val description: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Immutable
data class FinancialAccount(
    val id: String,
    val name: String,
    val accountType: String,
    val balancePkr: Double,
    val detail: String
)

@Immutable
data class ChartPoint(
    val label: String,
    val revenuePkr: Double,
    val expensePkr: Double
)

@Immutable
data class ShopSnapshot(
    val shopName: String = "",
    val location: String = "",
    val ownerName: String = "",
    val ownerRole: String = "Owner",
    val products: List<Product> = emptyList(),
    val sales: List<SaleRecord> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val purchases: List<PurchaseOrder> = emptyList(),
    val expenses: List<ExpenseEntry> = emptyList(),
    val accounts: List<FinancialAccount> = emptyList(),
    val customerPayments: List<CustomerPayment> = emptyList(),
    val supplierPayments: List<SupplierPayment> = emptyList(),
    val salesReturns: List<SalesReturn> = emptyList(),
    val otherIncome: List<OtherIncome> = emptyList(),
    val accountTransactions: List<AccountTransaction> = emptyList(),
    val cashflowByRange: Map<TimeRange, List<ChartPoint>> = emptyMap()
) {
    companion object {
        fun empty(): ShopSnapshot = ShopSnapshot()
    }
}

sealed class FormResult {
    data object Idle : FormResult()
    data class Success(val message: String) : FormResult()
    data class Error(val message: String) : FormResult()
}
