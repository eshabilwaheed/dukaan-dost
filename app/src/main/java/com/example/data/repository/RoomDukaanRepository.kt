package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountTransactionEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerPaymentEntity
import com.example.data.local.DukaanDatabase
import com.example.data.local.ExpenseEntity
import com.example.data.local.FinancialAccountEntity
import com.example.data.local.OtherIncomeEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.SupplierPaymentEntity
import com.example.data.local.toDomain
import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.ShopSnapshot
import com.example.data.model.TimeRange
import com.example.util.CashflowCalculator
import com.example.util.InventoryCosting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

/**
 * Permanent offline Room-backed repository for Dukaan Dost.
 *
 * Starts cleanly empty for new installations. Never seeds demonstration data,
 * and computes cashflow chart points strictly from saved sales and expenses.
 */
class RoomDukaanRepository(
    private val database: DukaanDatabase
) : DukaanRepository {

    private val productDao = database.productDao()
    private val customerDao = database.customerDao()
    private val customerPaymentDao = database.customerPaymentDao()
    private val supplierDao = database.supplierDao()
    private val supplierPaymentDao = database.supplierPaymentDao()
    private val saleDao = database.saleDao()
    private val salesReturnDao = database.salesReturnDao()
    private val purchaseDao = database.purchaseDao()
    private val expenseDao = database.expenseDao()
    private val otherIncomeDao = database.otherIncomeDao()
    private val accountTransactionDao = database.accountTransactionDao()
    private val accountDao = database.accountDao()
    private val accounting = RoomAccountingDelegate(database, ::applyAccountDelta)

    override val snapshot: Flow<ShopSnapshot> = combine(
        productDao.observeAll(),
        customerDao.observeAll(),
        supplierDao.observeAll(),
        saleDao.observeAll(),
        purchaseDao.observeAll(),
        expenseDao.observeAll(),
        accountDao.observeAll(),
        customerPaymentDao.observeAll(),
        supplierPaymentDao.observeAll(),
        salesReturnDao.observeAll(),
        otherIncomeDao.observeAll(),
        accountTransactionDao.observeAll()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val products = (values[0] as List<ProductEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val customers = (values[1] as List<CustomerEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val suppliers = (values[2] as List<SupplierEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val sales = (values[3] as List<SaleEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val purchases = (values[4] as List<com.example.data.local.PurchaseEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val expenses = (values[5] as List<ExpenseEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val accounts = (values[6] as List<FinancialAccountEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val customerPayments = (values[7] as List<CustomerPaymentEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val supplierPayments = (values[8] as List<SupplierPaymentEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val salesReturns = (values[9] as List<SalesReturnEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val otherIncome = (values[10] as List<OtherIncomeEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val accountTransactions = (values[11] as List<AccountTransactionEntity>).map { it.toDomain() }

        ShopSnapshot(
            products = products,
            sales = sales,
            customers = customers,
            suppliers = suppliers,
            purchases = purchases,
            expenses = expenses,
            accounts = accounts,
            customerPayments = customerPayments,
            supplierPayments = supplierPayments,
            salesReturns = salesReturns,
            otherIncome = otherIncome,
            accountTransactions = accountTransactions,
            cashflowByRange = CashflowCalculator.buildCashflowByRange(sales, expenses)
        )
    }

    override suspend fun recordQuickSale(
        productId: String,
        quantity: Int,
        customerId: String?,
        paymentMethod: PaymentMethod,
        discountPkr: Double
    ): Result<String> {
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("Quantity must be at least 1."))
        }
        if (!discountPkr.isFinite() || discountPkr < 0.0) {
            return Result.failure(IllegalArgumentException("Discount cannot be negative."))
        }
        return database.withTransaction {
            val product = productDao.getById(productId)
                ?: return@withTransaction Result.failure(IllegalArgumentException("Please select a valid product."))
            if (product.stockQty < quantity) {
                return@withTransaction Result.failure(
                    IllegalArgumentException("Only ${product.stockQty} ${product.unit} left in stock.")
                )
            }
            val customer = if (!customerId.isNullOrBlank()) customerDao.getById(customerId) else null
            if (paymentMethod == PaymentMethod.KHATA && customer == null) {
                return@withTransaction Result.failure(
                    IllegalArgumentException("Please select a customer for credit (Udhaar) sales.")
                )
            }

            val grossTotalPkr = product.salePricePkr * quantity
            if (discountPkr > grossTotalPkr + 0.0001) {
                return@withTransaction Result.failure(
                    IllegalArgumentException("Discount cannot exceed the sale subtotal.")
                )
            }

            val nextInvoiceNumber = (saleDao.getMaxInvoiceNumber() ?: 1000) + 1
            val invoiceNo = "INV-$nextInvoiceNumber"
            val totalPkr = (grossTotalPkr - discountPkr).coerceAtLeast(0.0)
            val status = if (paymentMethod == PaymentMethod.KHATA) PaymentStatus.CREDIT else PaymentStatus.PAID
            val now = System.currentTimeMillis()

            saleDao.insert(
                SaleEntity(
                    id = UUID.randomUUID().toString(),
                    invoiceNo = invoiceNo,
                    invoiceNumber = nextInvoiceNumber,
                    dateLabel = CashflowCalculator.formatTimestampShort(now),
                    customerId = customer?.id.orEmpty(),
                    customerName = customer?.name ?: "Walk-in",
                    productName = product.name,
                    quantity = quantity,
                    totalPkr = totalPkr,
                    method = paymentMethod,
                    status = status,
                    bucket = TimeRange.TODAY,
                    timestampMillis = now,
                    productId = product.id,
                    // Snapshot current weighted-average unit cost at time of sale
                    unitCostPricePkr = product.costPricePkr,
                    unitSalePricePkr = product.salePricePkr,
                    discountPkr = discountPkr
                )
            )

            productDao.update(product.copy(stockQty = product.stockQty - quantity))

            if (customer != null) {
                customerDao.update(
                    customer.copy(
                        totalPurchasesPkr = customer.totalPurchasesPkr + totalPkr,
                        khataBalancePkr = if (paymentMethod == PaymentMethod.KHATA) {
                            customer.khataBalancePkr + totalPkr
                        } else {
                            customer.khataBalancePkr
                        },
                        lastVisit = "Today"
                    )
                )
            }

            if (paymentMethod != PaymentMethod.KHATA) {
                applyAccountDelta(paymentMethod, totalPkr)
            }

            Result.success("Sale $invoiceNo saved.")
        }
    }

    override suspend fun recordExpense(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        isOperating: Boolean,
        dateMillis: Long
    ): Result<String> {
        val cleanDesc = description.trim()
        if (cleanDesc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a short expense description."))
        }
        if (!amountPkr.isFinite() || amountPkr <= 0.0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        }
        if (dateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid date."))
        }
        val effectiveMethod = if (paymentMethod == PaymentMethod.KHATA) PaymentMethod.CASH else paymentMethod

        database.withTransaction {
            expenseDao.insert(
                ExpenseEntity(
                    id = UUID.randomUUID().toString(),
                    dateLabel = CashflowCalculator.formatDateLabel(dateMillis),
                    category = category.trim().ifEmpty { "General" },
                    description = cleanDesc,
                    amountPkr = amountPkr,
                    method = effectiveMethod,
                    bucket = TimeRange.TODAY,
                    timestampMillis = dateMillis,
                    isOperating = isOperating
                )
            )
            applyAccountDelta(effectiveMethod, -amountPkr)
        }
        return Result.success("Expense logged.")
    }

    override suspend fun addProduct(
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ): Result<String> {
        val error = validateProduct(name, sku, costPricePkr, salePricePkr, stockQty, reorderLevel)
        if (error != null) return Result.failure(IllegalArgumentException(error))

        val entity = ProductEntity(
            id = UUID.randomUUID().toString(),
            sku = sku.trim().uppercase(),
            name = name.trim(),
            category = category.trim().ifEmpty { "General" },
            unit = unit.trim().ifEmpty { "pcs" },
            costPricePkr = costPricePkr,
            salePricePkr = salePricePkr,
            stockQty = stockQty,
            reorderLevel = reorderLevel
        )
        productDao.insert(entity)
        return Result.success("${entity.name} added.")
    }

    override suspend fun updateProduct(
        id: String,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ): Result<String> {
        val error = validateProduct(name, sku, costPricePkr, salePricePkr, stockQty, reorderLevel)
        if (error != null) return Result.failure(IllegalArgumentException(error))

        val existing = productDao.getById(id)
            ?: return Result.failure(IllegalArgumentException("Product not found."))
        productDao.update(
            existing.copy(
                name = name.trim(),
                sku = sku.trim().uppercase(),
                category = category.trim().ifEmpty { "General" },
                unit = unit.trim().ifEmpty { "pcs" },
                costPricePkr = costPricePkr,
                salePricePkr = salePricePkr,
                stockQty = stockQty,
                reorderLevel = reorderLevel
            )
        )
        return Result.success("${name.trim()} updated.")
    }

    override suspend fun deleteProduct(id: String): Result<String> {
        productDao.deleteById(id)
        return Result.success("Product deleted.")
    }

    override suspend fun addCustomer(
        name: String,
        phone: String,
        city: String,
        openingBalancePkr: Double
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Customer name is required."))
        if (openingBalancePkr < 0) return Result.failure(IllegalArgumentException("Balance cannot be negative."))

        customerDao.insert(
            CustomerEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                phone = phone.trim(),
                city = city.trim(),
                totalPurchasesPkr = 0.0,
                khataBalancePkr = openingBalancePkr,
                lastVisit = "—"
            )
        )
        return Result.success("$cleanName added.")
    }

    override suspend fun updateCustomer(
        id: String,
        name: String,
        phone: String,
        city: String,
        khataBalancePkr: Double
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Customer name is required."))
        if (khataBalancePkr < 0) return Result.failure(IllegalArgumentException("Balance cannot be negative."))

        val existing = customerDao.getById(id)
            ?: return Result.failure(IllegalArgumentException("Customer not found."))
        customerDao.update(
            existing.copy(
                name = cleanName,
                phone = phone.trim(),
                city = city.trim(),
                khataBalancePkr = khataBalancePkr
            )
        )
        return Result.success("$cleanName updated.")
    }

    override suspend fun deleteCustomer(id: String): Result<String> {
        customerDao.deleteById(id)
        return Result.success("Customer deleted.")
    }

    override suspend fun recordCustomerPayment(
        customerId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ): Result<String> {
        if (!amountPkr.isFinite() || amountPkr <= 0.0) {
            return Result.failure(IllegalArgumentException("Payment amount must be greater than zero."))
        }
        if (paymentMethod == PaymentMethod.KHATA) {
            return Result.failure(IllegalArgumentException("Select a valid cash, bank, or wallet account."))
        }
        if (paymentDateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid payment date."))
        }

        return try {
            database.withTransaction {
                val existing = customerDao.getById(customerId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Customer not found."))
                if (existing.khataBalancePkr <= 0.0) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("This customer has no outstanding balance.")
                    )
                }
                val remainingRaw = existing.khataBalancePkr - amountPkr
                if (remainingRaw < -0.0001) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Payment cannot exceed the outstanding balance.")
                    )
                }
                val newBalance = if (remainingRaw < 0.005) 0.0 else remainingRaw
                val dateLabel = CashflowCalculator.formatDateLabel(paymentDateMillis)

                customerPaymentDao.insert(
                    CustomerPaymentEntity(
                        id = UUID.randomUUID().toString(),
                        customerId = existing.id,
                        customerName = existing.name,
                        amountPkr = amountPkr,
                        method = paymentMethod,
                        dateLabel = dateLabel,
                        note = note.trim(),
                        timestampMillis = paymentDateMillis
                    )
                )

                customerDao.update(
                    existing.copy(
                        khataBalancePkr = newBalance,
                        lastVisit = dateLabel
                    )
                )

                applyAccountDelta(paymentMethod, amountPkr)

                Result.success("Payment received from ${existing.name}.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to record payment. No balances were changed.", e)
            )
        }
    }

    override suspend fun addSupplier(
        name: String,
        category: String,
        phone: String,
        city: String,
        payablePkr: Double
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Supplier name is required."))
        if (payablePkr < 0) return Result.failure(IllegalArgumentException("Payable balance cannot be negative."))

        supplierDao.insert(
            SupplierEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                category = category.trim().ifEmpty { "General" },
                phone = phone.trim(),
                city = city.trim(),
                totalOrders = 0,
                payablePkr = payablePkr
            )
        )
        return Result.success("$cleanName added.")
    }

    override suspend fun updateSupplier(
        id: String,
        name: String,
        category: String,
        phone: String,
        city: String,
        payablePkr: Double
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Supplier name is required."))
        if (payablePkr < 0) return Result.failure(IllegalArgumentException("Payable balance cannot be negative."))

        val existing = supplierDao.getById(id)
            ?: return Result.failure(IllegalArgumentException("Supplier not found."))
        supplierDao.update(
            existing.copy(
                name = cleanName,
                category = category.trim().ifEmpty { "General" },
                phone = phone.trim(),
                city = city.trim(),
                payablePkr = payablePkr
            )
        )
        return Result.success("$cleanName updated.")
    }

    override suspend fun deleteSupplier(id: String): Result<String> {
        supplierDao.deleteById(id)
        return Result.success("Supplier deleted.")
    }

    override suspend fun recordStockPurchase(
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        supplierId: String?,
        paymentMethod: PaymentMethod,
        purchaseDateMillis: Long,
        receivedAtMillis: Long?
    ): Result<String> {
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("Quantity must be at least 1."))
        }
        if (!unitCostPricePkr.isFinite() || unitCostPricePkr < 0.0) {
            return Result.failure(IllegalArgumentException("Purchase unit cost cannot be negative."))
        }
        if (purchaseDateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid purchase date."))
        }
        if (receivedAtMillis != null && receivedAtMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid received date."))
        }

        return try {
            database.withTransaction {
                val product = productDao.getById(productId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Please select a valid product."))
                val supplier = if (!supplierId.isNullOrBlank()) {
                    supplierDao.getById(supplierId)
                        ?: return@withTransaction Result.failure(IllegalArgumentException("Supplier not found."))
                } else {
                    null
                }
                if (paymentMethod == PaymentMethod.KHATA && supplier == null) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Please select a supplier for credit purchases.")
                    )
                }

                val amountPkr = quantity * unitCostPricePkr
                val nextPoNum = (purchaseDao.getAllPoNumbers()
                    .mapNotNull { it.substringAfterLast("-").toIntOrNull() }
                    .maxOrNull() ?: 100) + 1
                val poNumber = "PO-$nextPoNum"
                val status = if (paymentMethod == PaymentMethod.KHATA) PaymentStatus.CREDIT else PaymentStatus.PAID

                purchaseDao.insert(
                    PurchaseEntity(
                        id = UUID.randomUUID().toString(),
                        poNumber = poNumber,
                        dateLabel = CashflowCalculator.formatDateLabel(purchaseDateMillis),
                        supplierName = supplier?.name ?: "Direct Purchase",
                        itemsSummary = "$quantity ${product.unit} ${product.name}",
                        amountPkr = amountPkr,
                        status = status,
                        timestampMillis = purchaseDateMillis,
                        supplierId = supplier?.id.orEmpty(),
                        receivedAtMillis = receivedAtMillis,
                        paymentMethod = paymentMethod
                    )
                )

                // Update stock and moving weighted-average unit cost only once goods are received.
                if (receivedAtMillis != null) {
                    val newAvgCost = InventoryCosting.calculateWeightedAverageCost(
                        existingQty = product.stockQty,
                        existingUnitCostPkr = product.costPricePkr,
                        addedQty = quantity,
                        purchaseUnitCostPkr = unitCostPricePkr
                    )
                    productDao.update(
                        product.copy(
                            stockQty = product.stockQty + quantity,
                            costPricePkr = newAvgCost
                        )
                    )
                }

                if (supplier != null) {
                    supplierDao.update(
                        supplier.copy(
                            totalOrders = supplier.totalOrders + 1,
                            payablePkr = if (paymentMethod == PaymentMethod.KHATA) {
                                supplier.payablePkr + amountPkr
                            } else {
                                supplier.payablePkr
                            }
                        )
                    )
                }

                if (paymentMethod != PaymentMethod.KHATA) {
                    applyAccountDelta(paymentMethod, -amountPkr)
                }

                Result.success("Purchase $poNumber saved.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to record purchase. No balances or stock were changed.", e)
            )
        }
    }

    override suspend fun receivePendingPurchase(
        purchaseId: String,
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        receivedAtMillis: Long
    ): Result<String> = accounting.receivePendingPurchase(
        purchaseId, productId, quantity, unitCostPricePkr, receivedAtMillis
    )

    override suspend fun recordSupplierPayment(
        supplierId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ): Result<String> = accounting.recordSupplierPayment(
        supplierId, amountPkr, paymentMethod, paymentDateMillis, note
    )

    override suspend fun recordSalesReturn(
        saleId: String,
        quantity: Int,
        refundAmountPkr: Double,
        refundMethod: PaymentMethod,
        restockInventory: Boolean,
        reason: String,
        returnDateMillis: Long
    ): Result<String> = accounting.recordSalesReturn(
        saleId, quantity, refundAmountPkr, refundMethod, restockInventory, reason, returnDateMillis
    )

    override suspend fun recordOtherIncome(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        dateMillis: Long
    ): Result<String> = accounting.recordOtherIncome(
        category, description, amountPkr, paymentMethod, dateMillis
    )

    override suspend fun recordAccountTransaction(
        entryType: AccountTransactionType,
        amountPkr: Double,
        fromAccountId: String?,
        toAccountId: String?,
        description: String,
        note: String,
        dateMillis: Long
    ): Result<String> = accounting.recordAccountTransaction(
        entryType, amountPkr, fromAccountId, toAccountId, description, note, dateMillis
    )

    private suspend fun applyAccountDelta(method: PaymentMethod, delta: Double) {
        val template = LocalSeedRepository.accountTemplateFor(method) ?: return
        val existing = accountDao.getById(template.id)
        val updated = if (existing != null) {
            existing.copy(balancePkr = existing.balancePkr + delta)
        } else {
            FinancialAccountEntity(
                id = template.id,
                name = template.name,
                accountType = template.accountType,
                balancePkr = delta,
                detail = template.detail
            )
        }
        accountDao.upsert(updated)
    }

    private fun validateProduct(
        name: String,
        sku: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ): String? {
        if (name.trim().isEmpty()) return "Product name is required."
        if (sku.trim().isEmpty()) return "SKU code is required."
        if (costPricePkr < 0 || salePricePkr <= 0) return "Enter valid cost and sale prices."
        if (stockQty < 0 || reorderLevel < 0) return "Stock quantities cannot be negative."
        return null
    }
}
