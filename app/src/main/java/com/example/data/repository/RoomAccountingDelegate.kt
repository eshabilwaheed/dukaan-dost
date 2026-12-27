package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountTransactionEntity
import com.example.data.local.DukaanDatabase
import com.example.data.local.FinancialAccountEntity
import com.example.data.local.OtherIncomeEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.SupplierPaymentEntity
import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.util.CashflowCalculator
import com.example.util.InventoryCosting
import com.example.util.YearlyHisaabCalculator
import kotlinx.coroutines.CancellationException
import java.util.UUID

/**
 * Atomic Room transaction delegate for Yearly Hisaab accounting entries
 * (pending purchase receiving, supplier payments, sales returns, other income,
 * and account equity/transfer/opening/adjustment transactions).
 */
internal class RoomAccountingDelegate(
    private val database: DukaanDatabase,
    private val applyAccountDelta: suspend (PaymentMethod, Double) -> Unit
) {
    private val productDao = database.productDao()
    private val customerDao = database.customerDao()
    private val supplierDao = database.supplierDao()
    private val supplierPaymentDao = database.supplierPaymentDao()
    private val saleDao = database.saleDao()
    private val salesReturnDao = database.salesReturnDao()
    private val purchaseDao = database.purchaseDao()
    private val otherIncomeDao = database.otherIncomeDao()
    private val accountTransactionDao = database.accountTransactionDao()
    private val accountDao = database.accountDao()

    suspend fun receivePendingPurchase(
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
        if (receivedAtMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid received date."))
        }

        return try {
            database.withTransaction {
                val purchase = purchaseDao.getById(purchaseId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Purchase order not found."))
                if (purchase.receivedAtMillis != null) {
                    return@withTransaction Result.failure(IllegalArgumentException("This purchase has already been received."))
                }
                val product = productDao.getById(productId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Please select a valid product."))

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
                purchaseDao.update(purchase.copy(receivedAtMillis = receivedAtMillis))
                Result.success("Purchase ${purchase.poNumber} received.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to receive purchase. No stock was changed.", e)
            )
        }
    }

    suspend fun recordSupplierPayment(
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
        if (paymentDateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid payment date."))
        }

        return try {
            database.withTransaction {
                val existing = supplierDao.getById(supplierId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Supplier not found."))
                if (existing.payablePkr <= 0.0) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("This supplier has no payable balance.")
                    )
                }
                val remainingRaw = existing.payablePkr - amountPkr
                if (remainingRaw < -0.0001) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Payment cannot exceed the payable balance.")
                    )
                }
                val newPayable = if (remainingRaw < 0.005) 0.0 else remainingRaw
                val dateLabel = CashflowCalculator.formatDateLabel(paymentDateMillis)

                supplierPaymentDao.insert(
                    SupplierPaymentEntity(
                        id = UUID.randomUUID().toString(),
                        supplierId = existing.id,
                        supplierName = existing.name,
                        amountPkr = amountPkr,
                        method = paymentMethod,
                        dateLabel = dateLabel,
                        note = note.trim(),
                        timestampMillis = paymentDateMillis
                    )
                )
                supplierDao.update(existing.copy(payablePkr = newPayable))
                applyAccountDelta(paymentMethod, -amountPkr)
                Result.success("Payment sent to ${existing.name}.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to record supplier payment. No balances were changed.", e)
            )
        }
    }

    suspend fun recordSalesReturn(
        saleId: String,
        quantity: Int,
        refundAmountPkr: Double,
        refundMethod: PaymentMethod,
        restockInventory: Boolean,
        reason: String,
        returnDateMillis: Long
    ): Result<String> {
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("Quantity must be at least 1."))
        }
        if (!refundAmountPkr.isFinite() || refundAmountPkr < 0.0) {
            return Result.failure(IllegalArgumentException("Refund amount cannot be negative."))
        }
        if (returnDateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid return date."))
        }

        return try {
            database.withTransaction {
                val sale = saleDao.getById(saleId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Sale record not found."))
                val alreadyReturned = salesReturnDao.getReturnedQtyForSale(saleId)
                val remainingQty = sale.quantity - alreadyReturned
                if (quantity > remainingQty) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Only $remainingQty item(s) remain returnable for this sale.")
                    )
                }
                if (refundAmountPkr > sale.totalPkr + 0.0001) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Refund cannot exceed the original sale total.")
                    )
                }
                val customer = if (sale.customerId.isNotBlank()) customerDao.getById(sale.customerId) else null
                if (refundMethod == PaymentMethod.KHATA && customer == null) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException("Customer credit refund requires a linked customer.")
                    )
                }

                // Never guess historical cost for legacy sales where unitCostPricePkr is NULL
                val restoredCostPkr = if (restockInventory && sale.unitCostPricePkr != null) {
                    sale.unitCostPricePkr * quantity
                } else {
                    null
                }

                salesReturnDao.insert(
                    SalesReturnEntity(
                        id = UUID.randomUUID().toString(),
                        saleId = sale.id,
                        invoiceNo = sale.invoiceNo,
                        productId = sale.productId,
                        productName = sale.productName,
                        quantity = quantity,
                        refundAmountPkr = refundAmountPkr,
                        costRestoredPkr = restoredCostPkr,
                        refundMethod = refundMethod,
                        restockInventory = restockInventory,
                        reason = reason.trim(),
                        timestampMillis = returnDateMillis
                    )
                )

                if (restockInventory && sale.productId.isNotBlank()) {
                    val product = productDao.getById(sale.productId)
                    if (product != null) {
                        val updatedCost = if (sale.unitCostPricePkr != null) {
                            InventoryCosting.calculateWeightedAverageCost(
                                existingQty = product.stockQty,
                                existingUnitCostPkr = product.costPricePkr,
                                addedQty = quantity,
                                purchaseUnitCostPkr = sale.unitCostPricePkr
                            )
                        } else {
                            product.costPricePkr
                        }
                        productDao.update(
                            product.copy(
                                stockQty = product.stockQty + quantity,
                                costPricePkr = updatedCost
                            )
                        )
                    }
                }

                if (refundMethod == PaymentMethod.KHATA && customer != null) {
                    customerDao.update(
                        customer.copy(
                            khataBalancePkr = (customer.khataBalancePkr - refundAmountPkr).coerceAtLeast(0.0)
                        )
                    )
                } else if (refundAmountPkr > 0.0) {
                    applyAccountDelta(refundMethod, -refundAmountPkr)
                }

                Result.success("Sales return saved for ${sale.invoiceNo}.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to record sales return. No balances or stock were changed.", e)
            )
        }
    }

    suspend fun recordOtherIncome(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        dateMillis: Long
    ): Result<String> {
        val cleanDesc = description.trim()
        if (cleanDesc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a short income description."))
        }
        if (!amountPkr.isFinite() || amountPkr <= 0.0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        }
        if (paymentMethod == PaymentMethod.KHATA) {
            return Result.failure(IllegalArgumentException("Select a valid cash, bank, or wallet account."))
        }
        if (dateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid date."))
        }

        return try {
            database.withTransaction {
                otherIncomeDao.insert(
                    OtherIncomeEntity(
                        id = UUID.randomUUID().toString(),
                        category = category.trim().ifEmpty { "Other" },
                        description = cleanDesc,
                        amountPkr = amountPkr,
                        method = paymentMethod,
                        dateLabel = CashflowCalculator.formatDateLabel(dateMillis),
                        timestampMillis = dateMillis
                    )
                )
                applyAccountDelta(paymentMethod, amountPkr)
                Result.success("Other income saved.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to save income. No balances were changed.", e)
            )
        }
    }

    suspend fun recordAccountTransaction(
        entryType: AccountTransactionType,
        amountPkr: Double,
        fromAccountId: String?,
        toAccountId: String?,
        description: String,
        note: String,
        dateMillis: Long
    ): Result<String> {
        if (!amountPkr.isFinite() || amountPkr <= 0.0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        }
        if (dateMillis <= 0L) {
            return Result.failure(IllegalArgumentException("Select a valid date."))
        }
        val cleanFrom = fromAccountId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTo = toAccountId?.trim()?.takeIf { it.isNotEmpty() }

        when (entryType) {
            AccountTransactionType.OPENING_BALANCE,
            AccountTransactionType.OWNER_INVESTMENT -> {
                if (cleanTo == null) {
                    return Result.failure(IllegalArgumentException("Select a destination account."))
                }
            }
            AccountTransactionType.OWNER_WITHDRAWAL -> {
                if (cleanFrom == null) {
                    return Result.failure(IllegalArgumentException("Select a source account."))
                }
            }
            AccountTransactionType.ACCOUNT_TRANSFER -> {
                if (cleanFrom == null || cleanTo == null) {
                    return Result.failure(IllegalArgumentException("Select both source and destination accounts."))
                }
                if (cleanFrom == cleanTo) {
                    return Result.failure(IllegalArgumentException("Source and destination accounts must be different."))
                }
            }
            AccountTransactionType.ADJUSTMENT -> {
                if ((cleanFrom == null) == (cleanTo == null)) {
                    return Result.failure(IllegalArgumentException("Select one account to increase or decrease."))
                }
            }
        }

        val normalizedFrom = when (entryType) {
            AccountTransactionType.OPENING_BALANCE,
            AccountTransactionType.OWNER_INVESTMENT -> null
            else -> cleanFrom
        }
        val normalizedTo = when (entryType) {
            AccountTransactionType.OWNER_WITHDRAWAL -> null
            else -> cleanTo
        }
        val effectiveDesc = description.trim().ifEmpty {
            when (entryType) {
                AccountTransactionType.OPENING_BALANCE -> "Opening Balance"
                AccountTransactionType.OWNER_INVESTMENT -> "Owner Investment"
                AccountTransactionType.OWNER_WITHDRAWAL -> "Owner Withdrawal"
                AccountTransactionType.ACCOUNT_TRANSFER -> "Account Transfer"
                AccountTransactionType.ADJUSTMENT -> "Balance Adjustment"
            }
        }

        return try {
            database.withTransaction {
                accountTransactionDao.insert(
                    AccountTransactionEntity(
                        id = UUID.randomUUID().toString(),
                        entryType = entryType,
                        amountPkr = amountPkr,
                        fromAccountId = normalizedFrom,
                        toAccountId = normalizedTo,
                        description = effectiveDesc,
                        note = note.trim(),
                        timestampMillis = dateMillis
                    )
                )
                if (normalizedFrom != null) applyAccountIdDelta(normalizedFrom, -amountPkr)
                if (normalizedTo != null) applyAccountIdDelta(normalizedTo, amountPkr)
                Result.success("Account entry saved.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Unable to save account entry. No balances were changed.", e)
            )
        }
    }

    private suspend fun applyAccountIdDelta(accountId: String, delta: Double) {
        val existing = accountDao.getById(accountId)
        val updated = if (existing != null) {
            existing.copy(balancePkr = existing.balancePkr + delta)
        } else {
            val method = methodForAccountId(accountId)
            val template = method?.let { LocalSeedRepository.accountTemplateFor(it) }
            FinancialAccountEntity(
                id = accountId,
                name = template?.name ?: YearlyHisaabCalculator.accountDisplayName(accountId),
                accountType = template?.accountType ?: "Account",
                balancePkr = delta,
                detail = template?.detail ?: accountId
            )
        }
        accountDao.upsert(updated)
    }

    companion object {
        fun methodForAccountId(accountId: String): PaymentMethod? = when (accountId) {
            "acc_cash" -> PaymentMethod.CASH
            "acc_bank" -> PaymentMethod.BANK
            "acc_jazz" -> PaymentMethod.JAZZCASH
            "acc_easy" -> PaymentMethod.EASYPAISA
            else -> null
        }
    }
}
