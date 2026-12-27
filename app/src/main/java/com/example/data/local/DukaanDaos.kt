package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY createdAt DESC, name ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ProductEntity)

    @Update
    suspend fun update(entity: ProductEntity)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY createdAt DESC, name ASC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CustomerEntity)

    @Update
    suspend fun update(entity: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomerPaymentDao {
    @Query("SELECT * FROM customer_payments ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT * FROM customer_payments WHERE customerId = :customerId ORDER BY timestampMillis DESC, id DESC")
    fun observeByCustomer(customerId: String): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT * FROM customer_payments WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC, id DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<CustomerPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CustomerPaymentEntity)
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY createdAt DESC, name ASC")
    fun observeAll(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SupplierEntity)

    @Update
    suspend fun update(entity: SupplierEntity)

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SupplierPaymentDao {
    @Query("SELECT * FROM supplier_payments ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<SupplierPaymentEntity>>

    @Query("SELECT * FROM supplier_payments WHERE supplierId = :supplierId ORDER BY timestampMillis DESC, id DESC")
    fun observeBySupplier(supplierId: String): Flow<List<SupplierPaymentEntity>>

    @Query("SELECT * FROM supplier_payments WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC, id DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<SupplierPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SupplierPaymentEntity)
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SaleEntity?

    @Query("SELECT MAX(invoiceNumber) FROM sales")
    suspend fun getMaxInvoiceNumber(): Int?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SaleEntity)
}

@Dao
interface SalesReturnDao {
    @Query("SELECT * FROM sales_returns ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<SalesReturnEntity>>

    @Query("SELECT * FROM sales_returns WHERE saleId = :saleId ORDER BY timestampMillis DESC, id DESC")
    fun observeBySale(saleId: String): Flow<List<SalesReturnEntity>>

    @Query("SELECT * FROM sales_returns WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC, id DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<SalesReturnEntity>>

    @Query("SELECT COALESCE(SUM(quantity), 0) FROM sales_returns WHERE saleId = :saleId")
    suspend fun getReturnedQtyForSale(saleId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SalesReturnEntity)
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PurchaseEntity?

    @Query("SELECT poNumber FROM purchases")
    suspend fun getAllPoNumbers(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: PurchaseEntity)

    @Update
    suspend fun update(entity: PurchaseEntity)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ExpenseEntity)
}

@Dao
interface OtherIncomeDao {
    @Query("SELECT * FROM other_income ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<OtherIncomeEntity>>

    @Query("SELECT * FROM other_income WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC, id DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<OtherIncomeEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: OtherIncomeEntity)
}

@Dao
interface AccountTransactionDao {
    @Query("SELECT * FROM account_transactions ORDER BY timestampMillis DESC, id DESC")
    fun observeAll(): Flow<List<AccountTransactionEntity>>

    @Query("SELECT * FROM account_transactions WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis ORDER BY timestampMillis DESC, id DESC")
    fun observeInRange(startMillis: Long, endMillis: Long): Flow<List<AccountTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountTransactionEntity)
}

@Dao
interface FinancialAccountDao {
    @Query("SELECT * FROM financial_accounts ORDER BY name ASC")
    fun observeAll(): Flow<List<FinancialAccountEntity>>

    @Query("SELECT * FROM financial_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FinancialAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FinancialAccountEntity)
}
