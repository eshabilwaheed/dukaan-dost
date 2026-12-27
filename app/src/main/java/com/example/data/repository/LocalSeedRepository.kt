package com.example.data.repository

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
import com.example.data.model.ShopSnapshot
import com.example.data.model.Supplier
import com.example.data.model.SupplierPayment
import com.example.data.model.TimeRange
import com.example.util.CashflowCalculator
import com.example.util.InventoryCosting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * In-memory implementation starting with a CLEAN EMPTY business state by default.
 *
 * No sample products, customers, suppliers, sales, expenses, or fabricated account
 * balances are ever loaded automatically. Pass an explicit snapshot (for example
 * from [com.example.data.demo.DemoSeedData]) only for isolated tests or an opt-in
 * demonstration session.
 */
class LocalSeedRepository(
    initialSnapshot: ShopSnapshot = ShopSnapshot.empty()
) : DukaanRepository {

    private var invoiceCounter = initialSnapshot.sales
        .mapNotNull { it.invoiceNo.substringAfterLast("-").toIntOrNull() }
        .maxOrNull()
        ?.plus(1)
        ?: 1001

    private val _snapshot = MutableStateFlow(recalculateCharts(initialSnapshot))
    override val snapshot: StateFlow<ShopSnapshot> = _snapshot.asStateFlow()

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
        val current = _snapshot.value
        val product = current.products.find { it.id == productId }
            ?: return Result.failure(IllegalArgumentException("Please select a valid product."))
        if (product.stockQty < quantity) {
            return Result.failure(
                IllegalArgumentException("Only ${product.stockQty} ${product.unit} left in stock.")
            )
        }
        val customer = if (!customerId.isNullOrBlank()) current.customers.find { it.id == customerId } else null
        if (paymentMethod == PaymentMethod.KHATA && customer == null) {
            return Result.failure(IllegalArgumentException("Please select a customer for credit (Udhaar) sales."))
        }

        val grossTotalPkr = product.salePricePkr * quantity
        if (discountPkr > grossTotalPkr + 0.0001) {
            return Result.failure(IllegalArgumentException("Discount cannot exceed the sale subtotal."))
        }
        val totalPkr = (grossTotalPkr - discountPkr).coerceAtLeast(0.0)
        val status = if (paymentMethod == PaymentMethod.KHATA) PaymentStatus.CREDIT else PaymentStatus.PAID
        val invoiceNo = "INV-${invoiceCounter++}"
        val now = System.currentTimeMillis()

        val newSale = SaleRecord(
            id = UUID.randomUUID().toString(),
            invoiceNo = invoiceNo,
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
            unitCostPricePkr = product.costPricePkr,
            unitSalePricePkr = product.salePricePkr,
            discountPkr = discountPkr
        )

        _snapshot.update { state ->
            val updatedProducts = state.products.map {
                if (it.id == productId) it.copy(stockQty = it.stockQty - quantity) else it
            }
            val updatedCustomers = if (customer != null) {
                state.customers.map {
                    if (it.id == customer.id) {
                        it.copy(
                            totalPurchasesPkr = it.totalPurchasesPkr + totalPkr,
                            khataBalancePkr = if (paymentMethod == PaymentMethod.KHATA) {
                                it.khataBalancePkr + totalPkr
                            } else {
                                it.khataBalancePkr
                            },
                            lastVisit = "Today"
                        )
                    } else it
                }
            } else state.customers

            val updatedAccounts = if (paymentMethod != PaymentMethod.KHATA) {
                applyAccountDelta(state.accounts, paymentMethod, totalPkr)
            } else state.accounts

            recalculateCharts(
                state.copy(
                    products = updatedProducts,
                    customers = updatedCustomers,
                    accounts = updatedAccounts,
                    sales = listOf(newSale) + state.sales
                )
            )
        }
        return Result.success("Sale $invoiceNo saved.")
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

        val newEntry = ExpenseEntry(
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

        _snapshot.update { state ->
            val updatedAccounts = applyAccountDelta(state.accounts, effectiveMethod, -amountPkr)
            recalculateCharts(
                state.copy(
                    expenses = listOf(newEntry) + state.expenses,
                    accounts = updatedAccounts
                )
            )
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
        val validation = validateProduct(name, sku, costPricePkr, salePricePkr, stockQty, reorderLevel)
        if (validation != null) return Result.failure(IllegalArgumentException(validation))

        val product = Product(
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
        _snapshot.update { it.copy(products = listOf(product) + it.products) }
        return Result.success("${product.name} added.")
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
        val validation = validateProduct(name, sku, costPricePkr, salePricePkr, stockQty, reorderLevel)
        if (validation != null) return Result.failure(IllegalArgumentException(validation))

        _snapshot.update { state ->
            state.copy(
                products = state.products.map {
                    if (it.id == id) {
                        it.copy(
                            name = name.trim(),
                            sku = sku.trim().uppercase(),
                            category = category.trim().ifEmpty { "General" },
                            unit = unit.trim().ifEmpty { "pcs" },
                            costPricePkr = costPricePkr,
                            salePricePkr = salePricePkr,
                            stockQty = stockQty,
                            reorderLevel = reorderLevel
                        )
                    } else it
                }
            )
        }
        return Result.success("${name.trim()} updated.")
    }

    override suspend fun deleteProduct(id: String): Result<String> {
        _snapshot.update { state -> state.copy(products = state.products.filterNot { it.id == id }) }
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

        val customer = Customer(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            phone = phone.trim(),
            city = city.trim(),
            totalPurchasesPkr = 0.0,
            khataBalancePkr = openingBalancePkr,
            lastVisit = "—"
        )
        _snapshot.update { it.copy(customers = listOf(customer) + it.customers) }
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

        _snapshot.update { state ->
            state.copy(
                customers = state.customers.map {
                    if (it.id == id) {
                        it.copy(
                            name = cleanName,
                            phone = phone.trim(),
                            city = city.trim(),
                            khataBalancePkr = khataBalancePkr
                        )
                    } else it
                }
            )
        }
        return Result.success("$cleanName updated.")
    }

    override suspend fun deleteCustomer(id: String): Result<String> {
        _snapshot.update { state -> state.copy(customers = state.customers.filterNot { it.id == id }) }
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
        val current = _snapshot.value
        val existing = current.customers.find { it.id == customerId }
            ?: return Result.failure(IllegalArgumentException("Customer not found."))
        if (existing.khataBalancePkr <= 0.0) {
            return Result.failure(IllegalArgumentException("This customer has no outstanding balance."))
        }
        val remainingRaw = existing.khataBalancePkr - amountPkr
        if (remainingRaw < -0.0001) {
            return Result.failure(IllegalArgumentException("Payment cannot exceed the outstanding balance."))
        }
        val newBalance = if (remainingRaw < 0.005) 0.0 else remainingRaw
        val dateLabel = CashflowCalculator.formatDateLabel(paymentDateMillis)
        val payment = CustomerPayment(
            id = UUID.randomUUID().toString(),
            customerId = existing.id,
            customerName = existing.name,
            amountPkr = amountPkr,
            method = paymentMethod,
            dateLabel = dateLabel,
            note = note.trim(),
            timestampMillis = paymentDateMillis
        )
        _snapshot.update { state ->
            state.copy(
                customers = state.customers.map {
                    if (it.id == existing.id) it.copy(khataBalancePkr = newBalance, lastVisit = dateLabel) else it
                },
                accounts = applyAccountDelta(state.accounts, paymentMethod, amountPkr),
                customerPayments = listOf(payment) + state.customerPayments
            )
        }
        return Result.success("Payment received from ${existing.name}.")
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

        val supplier = Supplier(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            category = category.trim().ifEmpty { "General" },
            phone = phone.trim(),
            city = city.trim(),
            totalOrders = 0,
            payablePkr = payablePkr
        )
        _snapshot.update { it.copy(suppliers = listOf(supplier) + it.suppliers) }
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

        _snapshot.update { state ->
            state.copy(
                suppliers = state.suppliers.map {
                    if (it.id == id) {
                        it.copy(
                            name = cleanName,
                            category = category.trim().ifEmpty { "General" },
                            phone = phone.trim(),
                            city = city.trim(),
                            payablePkr = payablePkr
                        )
                    } else it
                }
            )
        }
        return Result.success("$cleanName updated.")
    }

    override suspend fun deleteSupplier(id: String): Result<String> {
        _snapshot.update { state -> state.copy(suppliers = state.suppliers.filterNot { it.id == id }) }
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
        val current = _snapshot.value
        val product = current.products.find { it.id == productId }
            ?: return Result.failure(IllegalArgumentException("Please select a valid product."))
        val supplier = if (!supplierId.isNullOrBlank()) {
            current.suppliers.find { it.id == supplierId }
                ?: return Result.failure(IllegalArgumentException("Supplier not found."))
        } else {
            null
        }
        if (paymentMethod == PaymentMethod.KHATA && supplier == null) {
            return Result.failure(IllegalArgumentException("Please select a supplier for credit purchases."))
        }

        val amountPkr = quantity * unitCostPricePkr
        val nextPoNum = (current.purchases
            .mapNotNull { it.poNumber.substringAfterLast("-").toIntOrNull() }
            .maxOrNull() ?: 100) + 1
        val poNumber = "PO-$nextPoNum"
        val status = if (paymentMethod == PaymentMethod.KHATA) PaymentStatus.CREDIT else PaymentStatus.PAID

        val newPurchase = PurchaseOrder(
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

        _snapshot.update { state ->
            val updatedProducts = if (receivedAtMillis != null) {
                state.products.map {
                    if (it.id == product.id) {
                        val newAvgCost = InventoryCosting.calculateWeightedAverageCost(
                            existingQty = it.stockQty,
                            existingUnitCostPkr = it.costPricePkr,
                            addedQty = quantity,
                            purchaseUnitCostPkr = unitCostPricePkr
                        )
                        it.copy(stockQty = it.stockQty + quantity, costPricePkr = newAvgCost)
                    } else it
                }
            } else {
                state.products
            }
            val updatedSuppliers = if (supplier != null) {
                state.suppliers.map {
                    if (it.id == supplier.id) {
                        it.copy(
                            totalOrders = it.totalOrders + 1,
                            payablePkr = if (paymentMethod == PaymentMethod.KHATA) {
                                it.payablePkr + amountPkr
                            } else {
                                it.payablePkr
                            }
                        )
                    } else it
                }
            } else {
                state.suppliers
            }
            val updatedAccounts = if (paymentMethod != PaymentMethod.KHATA) {
                applyAccountDelta(state.accounts, paymentMethod, -amountPkr)
            } else {
                state.accounts
            }

            state.copy(
                products = updatedProducts,
                suppliers = updatedSuppliers,
                accounts = updatedAccounts,
                purchases = listOf(newPurchase) + state.purchases
            )
        }
        return Result.success("Purchase $poNumber saved.")
    }

    override suspend fun receivePendingPurchase(
        purchaseId: String,
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        receivedAtMillis: Long
    ): Result<String> {
        if (quantity <= 0) return Result.failure(IllegalArgumentException("Quantity must be at least 1."))
        if (!unitCostPricePkr.isFinite() || unitCostPricePkr < 0.0) {
            return Result.failure(IllegalArgumentException("Purchase unit cost cannot be negative."))
        }
        val current = _snapshot.value
        val po = current.purchases.find { it.id == purchaseId }
            ?: return Result.failure(IllegalArgumentException("Purchase order not found."))
        if (po.receivedAtMillis != null) {
            return Result.failure(IllegalArgumentException("This purchase has already been received."))
        }
        val product = current.products.find { it.id == productId }
            ?: return Result.failure(IllegalArgumentException("Please select a valid product."))
        val newAvg = InventoryCosting.calculateWeightedAverageCost(product.stockQty, product.costPricePkr, quantity, unitCostPricePkr)
        _snapshot.update { state ->
            state.copy(
                products = state.products.map { if (it.id == product.id) it.copy(stockQty = it.stockQty + quantity, costPricePkr = newAvg) else it },
                purchases = state.purchases.map { if (it.id == po.id) it.copy(receivedAtMillis = receivedAtMillis) else it }
            )
        }
        return Result.success("Purchase ${po.poNumber} received.")
    }

    override suspend fun recordSupplierPayment(
        supplierId: String,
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
        val existing = _snapshot.value.suppliers.find { it.id == supplierId }
            ?: return Result.failure(IllegalArgumentException("Supplier not found."))
        if (existing.payablePkr <= 0.0) {
            return Result.failure(IllegalArgumentException("This supplier has no payable balance."))
        }
        val remainingRaw = existing.payablePkr - amountPkr
        if (remainingRaw < -0.0001) {
            return Result.failure(IllegalArgumentException("Payment cannot exceed the payable balance."))
        }
        val newPayable = if (remainingRaw < 0.005) 0.0 else remainingRaw
        val entry = SupplierPayment(
            id = UUID.randomUUID().toString(),
            supplierId = existing.id,
            supplierName = existing.name,
            amountPkr = amountPkr,
            method = paymentMethod,
            dateLabel = CashflowCalculator.formatDateLabel(paymentDateMillis),
            note = note.trim(),
            timestampMillis = paymentDateMillis
        )
        _snapshot.update { state ->
            state.copy(
                suppliers = state.suppliers.map { if (it.id == existing.id) it.copy(payablePkr = newPayable) else it },
                accounts = applyAccountDelta(state.accounts, paymentMethod, -amountPkr),
                supplierPayments = listOf(entry) + state.supplierPayments
            )
        }
        return Result.success("Payment sent to ${existing.name}.")
    }

    override suspend fun recordSalesReturn(
        saleId: String,
        quantity: Int,
        refundAmountPkr: Double,
        refundMethod: PaymentMethod,
        restockInventory: Boolean,
        reason: String,
        returnDateMillis: Long
    ): Result<String> {
        val current = _snapshot.value
        val sale = current.sales.find { it.id == saleId }
            ?: return Result.failure(IllegalArgumentException("Sale record not found."))
        val remainingQty = sale.quantity - current.salesReturns.filter { it.saleId == saleId }.sumOf { it.quantity }
        if (quantity <= 0) return Result.failure(IllegalArgumentException("Quantity must be at least 1."))
        if (quantity > remainingQty) {
            return Result.failure(IllegalArgumentException("Only $remainingQty item(s) remain returnable for this sale."))
        }
        if (!refundAmountPkr.isFinite() || refundAmountPkr < 0.0) {
            return Result.failure(IllegalArgumentException("Refund amount cannot be negative."))
        }
        if (refundAmountPkr > sale.totalPkr + 0.0001) {
            return Result.failure(IllegalArgumentException("Refund cannot exceed the original sale total."))
        }
        val restoredCost = if (restockInventory && sale.unitCostPricePkr != null) sale.unitCostPricePkr * quantity else null
        val entry = SalesReturn(
            id = UUID.randomUUID().toString(),
            saleId = sale.id,
            invoiceNo = sale.invoiceNo,
            productId = sale.productId,
            productName = sale.productName,
            quantity = quantity,
            refundAmountPkr = refundAmountPkr,
            costRestoredPkr = restoredCost,
            refundMethod = refundMethod,
            restockInventory = restockInventory,
            reason = reason.trim(),
            timestampMillis = returnDateMillis
        )
        _snapshot.update { state ->
            val updatedProducts = if (restockInventory && sale.productId.isNotBlank()) {
                state.products.map {
                    if (it.id == sale.productId) {
                        val nextCost = if (sale.unitCostPricePkr != null) {
                            InventoryCosting.calculateWeightedAverageCost(it.stockQty, it.costPricePkr, quantity, sale.unitCostPricePkr)
                        } else it.costPricePkr
                        it.copy(stockQty = it.stockQty + quantity, costPricePkr = nextCost)
                    } else it
                }
            } else state.products
            val updatedCustomers = if (refundMethod == PaymentMethod.KHATA && sale.customerId.isNotBlank()) {
                state.customers.map {
                    if (it.id == sale.customerId) it.copy(khataBalancePkr = (it.khataBalancePkr - refundAmountPkr).coerceAtLeast(0.0)) else it
                }
            } else state.customers
            val updatedAccounts = if (refundMethod != PaymentMethod.KHATA && refundAmountPkr > 0.0) {
                applyAccountDelta(state.accounts, refundMethod, -refundAmountPkr)
            } else state.accounts
            state.copy(
                products = updatedProducts,
                customers = updatedCustomers,
                accounts = updatedAccounts,
                salesReturns = listOf(entry) + state.salesReturns
            )
        }
        return Result.success("Sales return saved for ${sale.invoiceNo}.")
    }

    override suspend fun recordOtherIncome(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        dateMillis: Long
    ): Result<String> {
        val cleanDesc = description.trim()
        if (cleanDesc.isEmpty()) return Result.failure(IllegalArgumentException("Enter a short income description."))
        if (!amountPkr.isFinite() || amountPkr <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        if (paymentMethod == PaymentMethod.KHATA) return Result.failure(IllegalArgumentException("Select a valid cash, bank, or wallet account."))
        val entry = OtherIncome(
            id = UUID.randomUUID().toString(),
            category = category.trim().ifEmpty { "Other" },
            description = cleanDesc,
            amountPkr = amountPkr,
            method = paymentMethod,
            dateLabel = CashflowCalculator.formatDateLabel(dateMillis),
            timestampMillis = dateMillis
        )
        _snapshot.update { state ->
            state.copy(
                otherIncome = listOf(entry) + state.otherIncome,
                accounts = applyAccountDelta(state.accounts, paymentMethod, amountPkr)
            )
        }
        return Result.success("Other income saved.")
    }

    override suspend fun recordAccountTransaction(
        entryType: AccountTransactionType,
        amountPkr: Double,
        fromAccountId: String?,
        toAccountId: String?,
        description: String,
        note: String,
        dateMillis: Long
    ): Result<String> {
        if (!amountPkr.isFinite() || amountPkr <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        val cleanFrom = fromAccountId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTo = toAccountId?.trim()?.takeIf { it.isNotEmpty() }
        val entry = AccountTransaction(
            id = UUID.randomUUID().toString(),
            entryType = entryType,
            amountPkr = amountPkr,
            fromAccountId = cleanFrom,
            toAccountId = cleanTo,
            description = description.trim().ifEmpty { entryType.name },
            note = note.trim(),
            timestampMillis = dateMillis
        )
        _snapshot.update { state ->
            var accs = state.accounts
            if (cleanFrom != null) {
                val m = RoomAccountingDelegate.methodForAccountId(cleanFrom)
                if (m != null) accs = applyAccountDelta(accs, m, -amountPkr)
            }
            if (cleanTo != null) {
                val m = RoomAccountingDelegate.methodForAccountId(cleanTo)
                if (m != null) accs = applyAccountDelta(accs, m, amountPkr)
            }
            state.copy(accounts = accs, accountTransactions = listOf(entry) + state.accountTransactions)
        }
        return Result.success("Account entry saved.")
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

    private fun applyAccountDelta(
        accounts: List<FinancialAccount>,
        method: PaymentMethod,
        delta: Double
    ): List<FinancialAccount> {
        val template = accountTemplateFor(method) ?: return accounts
        val existing = accounts.find { it.id == template.id }
        return if (existing != null) {
            accounts.map { if (it.id == template.id) it.copy(balancePkr = it.balancePkr + delta) else it }
        } else {
            accounts + template.copy(balancePkr = delta)
        }
    }

    private fun recalculateCharts(snapshot: ShopSnapshot): ShopSnapshot {
        val charts = CashflowCalculator.buildCashflowByRange(snapshot.sales, snapshot.expenses)
        return snapshot.copy(cashflowByRange = charts)
    }

    internal companion object {
        fun accountTemplateFor(method: PaymentMethod): FinancialAccount? = when (method) {
            PaymentMethod.CASH -> FinancialAccount("acc_cash", "Cash", "Till Balance", 0.0, "Cash")
            PaymentMethod.BANK -> FinancialAccount("acc_bank", "Bank", "Bank Account", 0.0, "Bank")
            PaymentMethod.JAZZCASH -> FinancialAccount("acc_jazz", "JazzCash", "Mobile Wallet", 0.0, "Wallet")
            PaymentMethod.EASYPAISA -> FinancialAccount("acc_easy", "EasyPaisa", "Mobile Wallet", 0.0, "Wallet")
            PaymentMethod.KHATA -> null
        }
    }
}
