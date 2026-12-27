package com.example.data.repository

import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.data.model.ShopSnapshot
import kotlinx.coroutines.flow.Flow

/**
 * Contract for Dukaan Dost business data operations.
 * Implemented by [RoomDukaanRepository] for permanent offline persistence and
 * [LocalSeedRepository] for isolated tests/previews/opt-in demo mode.
 */
interface DukaanRepository {
    val snapshot: Flow<ShopSnapshot>

    suspend fun recordQuickSale(
        productId: String,
        quantity: Int,
        customerId: String?,
        paymentMethod: PaymentMethod,
        discountPkr: Double = 0.0
    ): Result<String>

    suspend fun recordExpense(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        isOperating: Boolean = true,
        dateMillis: Long = System.currentTimeMillis()
    ): Result<String>

    suspend fun addProduct(
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ): Result<String>

    suspend fun updateProduct(
        id: String,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ): Result<String>

    suspend fun deleteProduct(id: String): Result<String>

    suspend fun addCustomer(
        name: String,
        phone: String,
        city: String,
        openingBalancePkr: Double
    ): Result<String>

    suspend fun updateCustomer(
        id: String,
        name: String,
        phone: String,
        city: String,
        khataBalancePkr: Double
    ): Result<String>

    suspend fun deleteCustomer(id: String): Result<String>

    suspend fun recordCustomerPayment(
        customerId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ): Result<String>

    suspend fun addSupplier(
        name: String,
        category: String,
        phone: String,
        city: String,
        payablePkr: Double
    ): Result<String>

    suspend fun updateSupplier(
        id: String,
        name: String,
        category: String,
        phone: String,
        city: String,
        payablePkr: Double
    ): Result<String>

    suspend fun deleteSupplier(id: String): Result<String>

    suspend fun recordStockPurchase(
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        supplierId: String? = null,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        purchaseDateMillis: Long = System.currentTimeMillis(),
        receivedAtMillis: Long? = purchaseDateMillis
    ): Result<String>

    suspend fun receivePendingPurchase(
        purchaseId: String,
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        receivedAtMillis: Long = System.currentTimeMillis()
    ): Result<String>

    suspend fun recordSupplierPayment(
        supplierId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ): Result<String>

    suspend fun recordSalesReturn(
        saleId: String,
        quantity: Int,
        refundAmountPkr: Double,
        refundMethod: PaymentMethod,
        restockInventory: Boolean,
        reason: String,
        returnDateMillis: Long = System.currentTimeMillis()
    ): Result<String>

    suspend fun recordOtherIncome(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        dateMillis: Long = System.currentTimeMillis()
    ): Result<String>

    suspend fun recordAccountTransaction(
        entryType: AccountTransactionType,
        amountPkr: Double,
        fromAccountId: String?,
        toAccountId: String?,
        description: String,
        note: String,
        dateMillis: Long = System.currentTimeMillis()
    ): Result<String>
}
