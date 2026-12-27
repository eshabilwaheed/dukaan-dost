package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Local offline SQLite database for Dukaan Dost.
 *
 * Starts cleanly empty for new installations and never loads demonstration
 * records or uses destructive migration so real user data is preserved.
 */
@Database(
    entities = [
        ProductEntity::class,
        CustomerEntity::class,
        CustomerPaymentEntity::class,
        SupplierEntity::class,
        SupplierPaymentEntity::class,
        SaleEntity::class,
        SalesReturnEntity::class,
        PurchaseEntity::class,
        ExpenseEntity::class,
        OtherIncomeEntity::class,
        AccountTransactionEntity::class,
        FinancialAccountEntity::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(DukaanTypeConverters::class)
abstract class DukaanDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun customerPaymentDao(): CustomerPaymentDao
    abstract fun supplierDao(): SupplierDao
    abstract fun supplierPaymentDao(): SupplierPaymentDao
    abstract fun saleDao(): SaleDao
    abstract fun salesReturnDao(): SalesReturnDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun otherIncomeDao(): OtherIncomeDao
    abstract fun accountTransactionDao(): AccountTransactionDao
    abstract fun accountDao(): FinancialAccountDao

    companion object {
        const val DATABASE_NAME = "dukaan_dost.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_payments` (
                        `id` TEXT NOT NULL,
                        `customerId` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `amountPkr` REAL NOT NULL,
                        `method` TEXT NOT NULL,
                        `dateLabel` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_customer_payments_customerId` ON `customer_payments` (`customerId`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Historical cost/price snapshot columns on sales (NULL cost/unitSalePrice preserved for legacy rows)
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `productId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `unitCostPricePkr` REAL")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `unitSalePricePkr` REAL")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `discountPkr` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_productId` ON `sales` (`productId`)")

                // Supplier linkage & receiving timestamp on purchases
                db.execSQL("ALTER TABLE `purchases` ADD COLUMN `supplierId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchases` ADD COLUMN `receivedAtMillis` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_supplierId` ON `purchases` (`supplierId`)")

                // Operating vs non-operating expense classification
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `isOperating` INTEGER NOT NULL DEFAULT 1")

                // Supplier payments table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `supplier_payments` (
                        `id` TEXT NOT NULL,
                        `supplierId` TEXT NOT NULL,
                        `supplierName` TEXT NOT NULL,
                        `amountPkr` REAL NOT NULL,
                        `method` TEXT NOT NULL,
                        `dateLabel` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_supplierId` ON `supplier_payments` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_timestampMillis` ON `supplier_payments` (`timestampMillis`)")

                // Sales returns / refunds table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_returns` (
                        `id` TEXT NOT NULL,
                        `saleId` TEXT NOT NULL,
                        `invoiceNo` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `productName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `refundAmountPkr` REAL NOT NULL,
                        `costRestoredPkr` REAL,
                        `refundMethod` TEXT NOT NULL,
                        `restockInventory` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_saleId` ON `sales_returns` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_productId` ON `sales_returns` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_timestampMillis` ON `sales_returns` (`timestampMillis`)")

                // Non-operating / other income table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `other_income` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `amountPkr` REAL NOT NULL,
                        `method` TEXT NOT NULL,
                        `dateLabel` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_timestampMillis` ON `other_income` (`timestampMillis`)")

                // Account equity / transfers / opening balances / adjustments table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `account_transactions` (
                        `id` TEXT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `amountPkr` REAL NOT NULL,
                        `fromAccountId` TEXT,
                        `toAccountId` TEXT,
                        `description` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_timestampMillis` ON `account_transactions` (`timestampMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_fromAccountId` ON `account_transactions` (`fromAccountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_toAccountId` ON `account_transactions` (`toAccountId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Track exact payment account for non-credit purchases so account reconciliation matches 100%
                db.execSQL("ALTER TABLE `purchases` ADD COLUMN `paymentMethod` TEXT NOT NULL DEFAULT 'CASH'")
            }
        }

        @Volatile
        private var instance: DukaanDatabase? = null

        fun getInstance(context: Context): DukaanDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DukaanDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
