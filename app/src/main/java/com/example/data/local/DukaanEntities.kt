package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.AccountTransaction
import com.example.data.model.AccountTransactionType
import com.example.data.model.Customer
import com.example.data.model.CustomerPayment
import com.example.data.model.ExpenseEntry
import com.example.data.model.FinancialAccount
import com.example.data.model.OtherIncome
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SaleRecord
import com.example.data.model.SalesReturn
import com.example.data.model.Supplier
import com.example.data.model.SupplierPayment
import com.example.data.model.TimeRange

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val sku: String,
    val name: String,
    val category: String,
    val unit: String,
    val costPricePkr: Double,
    val salePricePkr: Double,
    val stockQty: Int,
    val reorderLevel: Int,
    val createdAt: Long = System.currentTimeMillis()
)

fun ProductEntity.toDomain(): Product = Product(
    id = id,
    sku = sku,
    name = name,
    category = category,
    unit = unit,
    costPricePkr = costPricePkr,
    salePricePkr = salePricePkr,
    stockQty = stockQty,
    reorderLevel = reorderLevel
)

fun Product.toEntity(createdAt: Long = System.currentTimeMillis()): ProductEntity = ProductEntity(
    id = id,
    sku = sku,
    name = name,
    category = category,
    unit = unit,
    costPricePkr = costPricePkr,
    salePricePkr = salePricePkr,
    stockQty = stockQty,
    reorderLevel = reorderLevel,
    createdAt = createdAt
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val city: String,
    val totalPurchasesPkr: Double,
    val khataBalancePkr: Double,
    val lastVisit: String,
    val createdAt: Long = System.currentTimeMillis()
)

fun CustomerEntity.toDomain(): Customer = Customer(
    id = id,
    name = name,
    phone = phone,
    city = city,
    totalPurchasesPkr = totalPurchasesPkr,
    khataBalancePkr = khataBalancePkr,
    lastVisit = lastVisit
)

fun Customer.toEntity(createdAt: Long = System.currentTimeMillis()): CustomerEntity = CustomerEntity(
    id = id,
    name = name,
    phone = phone,
    city = city,
    totalPurchasesPkr = totalPurchasesPkr,
    khataBalancePkr = khataBalancePkr,
    lastVisit = lastVisit,
    createdAt = createdAt
)

@Entity(
    tableName = "customer_payments",
    indices = [Index(value = ["customerId"])]
)
data class CustomerPaymentEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    val customerName: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val dateLabel: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun CustomerPaymentEntity.toDomain(): CustomerPayment = CustomerPayment(
    id = id,
    customerId = customerId,
    customerName = customerName,
    amountPkr = amountPkr,
    method = method,
    dateLabel = dateLabel,
    note = note,
    timestampMillis = timestampMillis
)

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val phone: String,
    val city: String,
    val totalOrders: Int,
    val payablePkr: Double,
    val createdAt: Long = System.currentTimeMillis()
)

fun SupplierEntity.toDomain(): Supplier = Supplier(
    id = id,
    name = name,
    category = category,
    phone = phone,
    city = city,
    totalOrders = totalOrders,
    payablePkr = payablePkr
)

fun Supplier.toEntity(createdAt: Long = System.currentTimeMillis()): SupplierEntity = SupplierEntity(
    id = id,
    name = name,
    category = category,
    phone = phone,
    city = city,
    totalOrders = totalOrders,
    payablePkr = payablePkr,
    createdAt = createdAt
)

@Entity(
    tableName = "supplier_payments",
    indices = [Index(value = ["supplierId"]), Index(value = ["timestampMillis"])]
)
data class SupplierPaymentEntity(
    @PrimaryKey val id: String,
    val supplierId: String,
    val supplierName: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val dateLabel: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun SupplierPaymentEntity.toDomain(): SupplierPayment = SupplierPayment(
    id = id,
    supplierId = supplierId,
    supplierName = supplierName,
    amountPkr = amountPkr,
    method = method,
    dateLabel = dateLabel,
    note = note,
    timestampMillis = timestampMillis
)

@Entity(
    tableName = "sales",
    indices = [Index(value = ["productId"])]
)
data class SaleEntity(
    @PrimaryKey val id: String,
    val invoiceNo: String,
    val invoiceNumber: Int,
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
    @ColumnInfo(defaultValue = "") val productId: String = "",
    val unitCostPricePkr: Double? = null,
    val unitSalePricePkr: Double? = null,
    @ColumnInfo(defaultValue = "0.0") val discountPkr: Double = 0.0
)

fun SaleEntity.toDomain(): SaleRecord = SaleRecord(
    id = id,
    invoiceNo = invoiceNo,
    dateLabel = dateLabel,
    customerId = customerId,
    customerName = customerName,
    productName = productName,
    quantity = quantity,
    totalPkr = totalPkr,
    method = method,
    status = status,
    bucket = bucket,
    timestampMillis = timestampMillis,
    productId = productId,
    unitCostPricePkr = unitCostPricePkr,
    unitSalePricePkr = unitSalePricePkr,
    discountPkr = discountPkr
)

@Entity(
    tableName = "sales_returns",
    indices = [
        Index(value = ["saleId"]),
        Index(value = ["productId"]),
        Index(value = ["timestampMillis"])
    ]
)
data class SalesReturnEntity(
    @PrimaryKey val id: String,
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

fun SalesReturnEntity.toDomain(): SalesReturn = SalesReturn(
    id = id,
    saleId = saleId,
    invoiceNo = invoiceNo,
    productId = productId,
    productName = productName,
    quantity = quantity,
    refundAmountPkr = refundAmountPkr,
    costRestoredPkr = costRestoredPkr,
    refundMethod = refundMethod,
    restockInventory = restockInventory,
    reason = reason,
    timestampMillis = timestampMillis
)

@Entity(
    tableName = "purchases",
    indices = [Index(value = ["supplierId"])]
)
data class PurchaseEntity(
    @PrimaryKey val id: String,
    val poNumber: String,
    val dateLabel: String,
    val supplierName: String,
    val itemsSummary: String,
    val amountPkr: Double,
    val status: PaymentStatus,
    val timestampMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "") val supplierId: String = "",
    val receivedAtMillis: Long? = null,
    @ColumnInfo(defaultValue = "CASH") val paymentMethod: PaymentMethod = PaymentMethod.CASH
)

fun PurchaseEntity.toDomain(): PurchaseOrder = PurchaseOrder(
    id = id,
    poNumber = poNumber,
    dateLabel = dateLabel,
    supplierName = supplierName,
    itemsSummary = itemsSummary,
    amountPkr = amountPkr,
    status = status,
    timestampMillis = timestampMillis,
    supplierId = supplierId,
    receivedAtMillis = receivedAtMillis,
    paymentMethod = paymentMethod
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val dateLabel: String,
    val category: String,
    val description: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val bucket: TimeRange,
    val timestampMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "1") val isOperating: Boolean = true
)

fun ExpenseEntity.toDomain(): ExpenseEntry = ExpenseEntry(
    id = id,
    dateLabel = dateLabel,
    category = category,
    description = description,
    amountPkr = amountPkr,
    method = method,
    bucket = bucket,
    timestampMillis = timestampMillis,
    isOperating = isOperating
)

@Entity(
    tableName = "other_income",
    indices = [Index(value = ["timestampMillis"])]
)
data class OtherIncomeEntity(
    @PrimaryKey val id: String,
    val category: String,
    val description: String,
    val amountPkr: Double,
    val method: PaymentMethod,
    val dateLabel: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun OtherIncomeEntity.toDomain(): OtherIncome = OtherIncome(
    id = id,
    category = category,
    description = description,
    amountPkr = amountPkr,
    method = method,
    dateLabel = dateLabel,
    timestampMillis = timestampMillis
)

@Entity(
    tableName = "account_transactions",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["fromAccountId"]),
        Index(value = ["toAccountId"])
    ]
)
data class AccountTransactionEntity(
    @PrimaryKey val id: String,
    val entryType: AccountTransactionType,
    val amountPkr: Double,
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val description: String,
    val note: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun AccountTransactionEntity.toDomain(): AccountTransaction = AccountTransaction(
    id = id,
    entryType = entryType,
    amountPkr = amountPkr,
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    description = description,
    note = note,
    timestampMillis = timestampMillis
)

@Entity(tableName = "financial_accounts")
data class FinancialAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val accountType: String,
    val balancePkr: Double,
    val detail: String
)

fun FinancialAccountEntity.toDomain(): FinancialAccount = FinancialAccount(
    id = id,
    name = name,
    accountType = accountType,
    balancePkr = balancePkr,
    detail = detail
)
