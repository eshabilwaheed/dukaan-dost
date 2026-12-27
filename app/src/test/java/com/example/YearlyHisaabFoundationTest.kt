package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AccountTransactionEntity
import com.example.data.local.DukaanDatabase
import com.example.data.local.ExpenseEntity
import com.example.data.local.OtherIncomeEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.SupplierPaymentEntity
import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TimeRange
import com.example.data.repository.LocalSeedRepository
import com.example.data.repository.RoomDukaanRepository
import com.example.util.InventoryCosting
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YearlyHisaabFoundationTest {

    private fun openDb(context: Context, name: String): DukaanDatabase {
        val dbFile = context.getDatabasePath(name)
        return Room.databaseBuilder(context, DukaanDatabase::class.java, dbFile.absolutePath)
            .addMigrations(DukaanDatabase.MIGRATION_1_2, DukaanDatabase.MIGRATION_2_3, DukaanDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
    }

    private fun createV2Database(context: Context, dbFile: java.io.File) {
        val callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `sku` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `unit` TEXT NOT NULL, `costPricePkr` REAL NOT NULL, `salePricePkr` REAL NOT NULL, `stockQty` INTEGER NOT NULL, `reorderLevel` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `city` TEXT NOT NULL, `totalPurchasesPkr` REAL NOT NULL, `khataBalancePkr` REAL NOT NULL, `lastVisit` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `customer_payments` (`id` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `note` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_customerId` ON `customer_payments` (`customerId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `suppliers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `phone` TEXT NOT NULL, `city` TEXT NOT NULL, `totalOrders` INTEGER NOT NULL, `payablePkr` REAL NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `sales` (`id` TEXT NOT NULL, `invoiceNo` TEXT NOT NULL, `invoiceNumber` INTEGER NOT NULL, `dateLabel` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `totalPkr` REAL NOT NULL, `method` TEXT NOT NULL, `status` TEXT NOT NULL, `bucket` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `purchases` (`id` TEXT NOT NULL, `poNumber` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `supplierName` TEXT NOT NULL, `itemsSummary` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `status` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `bucket` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `financial_accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `accountType` TEXT NOT NULL, `balancePkr` REAL NOT NULL, `detail` TEXT NOT NULL, PRIMARY KEY(`id`))")

                db.execSQL("INSERT INTO products VALUES ('p1', 'SKU-1', 'Notebook', 'Stationery', 'pcs', 120.0, 200.0, 15, 3, 1700000001000)")
                db.execSQL("INSERT INTO customers VALUES ('c1', 'Ayesha Siddiqui', '0300-5551234', 'Lahore', 400.0, 150.0, 'Yesterday', 1700000002000)")
                db.execSQL("INSERT INTO customer_payments VALUES ('cp1', 'c1', 'Ayesha Siddiqui', 250.0, 'CASH', '01 Jan', 'Part paid', 1700000003000)")
                db.execSQL("INSERT INTO suppliers VALUES ('sup1', 'Metro Wholesale', 'General', '0321-7778899', 'Karachi', 2, 1200.0, 1700000004000)")
                db.execSQL("INSERT INTO sales VALUES ('s1', 'INV-1001', 1001, '01 Jan', 'c1', 'Ayesha Siddiqui', 'Notebook', 2, 400.0, 'CASH', 'PAID', 'TODAY', 1700000005000)")
                db.execSQL("INSERT INTO purchases VALUES ('po1', 'PO-101', '02 Jan', 'Metro Wholesale', '10x Notebook', 1200.0, 'CREDIT', 1700000006000)")
                db.execSQL("INSERT INTO expenses VALUES ('e1', '03 Jan', 'Rent', 'Shop rent', 5000.0, 'BANK', 'TODAY', 1700000007000)")
                db.execSQL("INSERT INTO financial_accounts VALUES ('acc_cash', 'Cash Drawer', 'Cash', 650.0, 'Main counter')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(callback)
                .build()
        )
        helper.writableDatabase.close()
        helper.close()
    }

    @Test
    fun `migration 2 to 3 preserves all v2 records and keeps legacy snapshots unknown`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_2_to_3_preserve.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        createV2Database(context, dbFile)

        val migratedDb = openDb(context, dbName)
        val repo = RoomDukaanRepository(migratedDb)
        val snap = repo.snapshot.first()

        // All 8 v2 tables preserved
        assertEquals(1, snap.products.size)
        assertEquals("Notebook", snap.products.single().name)
        assertEquals(1, snap.customers.size)
        assertEquals("Ayesha Siddiqui", snap.customers.single().name)
        assertEquals(1, snap.customerPayments.size)
        assertEquals(250.0, snap.customerPayments.single().amountPkr, 0.001)
        assertEquals(1, snap.suppliers.size)
        assertEquals("Metro Wholesale", snap.suppliers.single().name)
        assertEquals(1, snap.accounts.size)
        assertEquals(650.0, snap.accounts.single().balancePkr, 0.001)

        // Legacy sale retains NULL historical cost/sale prices and defaults
        val legacySale = snap.sales.single()
        assertEquals("s1", legacySale.id)
        assertEquals("", legacySale.productId)
        assertNull(legacySale.unitCostPricePkr)
        assertNull(legacySale.unitSalePricePkr)
        assertEquals(0.0, legacySale.discountPkr, 0.001)
        assertEquals(400.0, legacySale.totalPkr, 0.001)

        // Legacy purchase preserves timestampMillis and leaves supplierId empty / receivedAtMillis NULL
        val legacyPurchase = snap.purchases.single()
        assertEquals("po1", legacyPurchase.id)
        assertEquals(1700000006000L, legacyPurchase.timestampMillis)
        assertEquals("", legacyPurchase.supplierId)
        assertNull(legacyPurchase.receivedAtMillis)

        // Legacy expense defaults isOperating = true
        val legacyExpense = snap.expenses.single()
        assertEquals("e1", legacyExpense.id)
        assertTrue(legacyExpense.isOperating)

        // New tables start cleanly empty
        assertTrue(snap.supplierPayments.isEmpty())
        assertTrue(snap.salesReturns.isEmpty())
        assertTrue(snap.otherIncome.isEmpty())
        assertTrue(snap.accountTransactions.isEmpty())

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun `new sale snapshots productId cost sale price and discount immutably across price edits`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_sale_cost_snapshot.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db1 = openDb(context, dbName)
        val repo1 = RoomDukaanRepository(db1)

        assertTrue(
            repo1.addProduct(
                name = "Electric Kettle",
                sku = "EL-100",
                category = "Electronics",
                unit = "pcs",
                costPricePkr = 1800.0,
                salePricePkr = 2500.0,
                stockQty = 10,
                reorderLevel = 2
            ).isSuccess
        )
        val product = repo1.snapshot.first().products.single()

        // Invalid discounts rejected without creating sales or changing stock
        assertTrue(repo1.recordQuickSale(product.id, 2, null, PaymentMethod.CASH, -10.0).isFailure)
        assertTrue(repo1.recordQuickSale(product.id, 2, null, PaymentMethod.CASH, Double.NaN).isFailure)
        assertTrue(repo1.recordQuickSale(product.id, 2, null, PaymentMethod.CASH, 5000.01).isFailure)
        assertTrue(repo1.snapshot.first().sales.isEmpty())
        assertEquals(10, repo1.snapshot.first().products.single().stockQty)

        // Valid discounted sale: 2 * 2500 = 5000, discount 300 => total 4700
        val saleResult = repo1.recordQuickSale(
            productId = product.id,
            quantity = 2,
            customerId = null,
            paymentMethod = PaymentMethod.CASH,
            discountPkr = 300.0
        )
        assertTrue(saleResult.isSuccess)

        // Now edit product cost and sale prices significantly
        assertTrue(
            repo1.updateProduct(
                id = product.id,
                name = "Electric Kettle",
                sku = "EL-100",
                category = "Electronics",
                unit = "pcs",
                costPricePkr = 2200.0,
                salePricePkr = 3100.0,
                stockQty = 8,
                reorderLevel = 2
            ).isSuccess
        )

        // Reopen database to verify restart durability
        db1.close()
        val db2 = openDb(context, dbName)
        val repo2 = RoomDukaanRepository(db2)
        val snap = repo2.snapshot.first()

        val savedProduct = snap.products.single()
        assertEquals(2200.0, savedProduct.costPricePkr, 0.001)
        assertEquals(3100.0, savedProduct.salePricePkr, 0.001)

        val savedSale = snap.sales.single()
        assertEquals(product.id, savedSale.productId)
        assertEquals(1800.0, savedSale.unitCostPricePkr!!, 0.001)
        assertEquals(2500.0, savedSale.unitSalePricePkr!!, 0.001)
        assertEquals(300.0, savedSale.discountPkr, 0.001)
        assertEquals(4700.0, savedSale.totalPkr, 0.001)

        db2.close()
        dbFile.delete()
    }

    @Test
    fun `new accounting tables and extended purchase and expense fields persist across restart`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_new_accounting_tables_restart.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db1 = openDb(context, dbName)
        db1.supplierPaymentDao().insert(
            SupplierPaymentEntity(
                id = "sp1",
                supplierId = "sup1",
                supplierName = "Metro Wholesale",
                amountPkr = 1200.0,
                method = PaymentMethod.BANK,
                dateLabel = "10 Jan",
                note = "Bill cleared",
                timestampMillis = 1_736_000_000_000L
            )
        )
        db1.salesReturnDao().insert(
            SalesReturnEntity(
                id = "sr1",
                saleId = "s1",
                invoiceNo = "INV-1001",
                productId = "p1",
                productName = "Notebook",
                quantity = 1,
                refundAmountPkr = 200.0,
                costRestoredPkr = null,
                refundMethod = PaymentMethod.CASH,
                restockInventory = false,
                reason = "Damaged cover",
                timestampMillis = 1_736_100_000_000L
            )
        )
        db1.otherIncomeDao().insert(
            OtherIncomeEntity(
                id = "oi1",
                category = "Scrap",
                description = "Cardboard boxes sold",
                amountPkr = 450.0,
                method = PaymentMethod.CASH,
                dateLabel = "11 Jan",
                timestampMillis = 1_736_200_000_000L
            )
        )
        db1.accountTransactionDao().insert(
            AccountTransactionEntity(
                id = "at1",
                entryType = AccountTransactionType.ACCOUNT_TRANSFER,
                amountPkr = 3000.0,
                fromAccountId = "acc_cash",
                toAccountId = "acc_bank",
                description = "Cash deposit",
                note = "Evening bank drop",
                timestampMillis = 1_736_300_000_000L
            )
        )
        db1.purchaseDao().insert(
            PurchaseEntity(
                id = "po_new",
                poNumber = "PO-202",
                dateLabel = "12 Jan",
                supplierName = "Metro Wholesale",
                itemsSummary = "5x Kettle",
                amountPkr = 9000.0,
                status = PaymentStatus.PAID,
                timestampMillis = 1_736_400_000_000L,
                supplierId = "sup1",
                receivedAtMillis = 1_736_450_000_000L
            )
        )
        db1.expenseDao().insert(
            ExpenseEntity(
                id = "ex_non_op",
                dateLabel = "12 Jan",
                category = "Penalty",
                description = "Late fee",
                amountPkr = 500.0,
                method = PaymentMethod.CASH,
                bucket = TimeRange.TODAY,
                timestampMillis = 1_736_500_000_000L,
                isOperating = false
            )
        )

        db1.close()

        val db2 = openDb(context, dbName)
        val snap = RoomDukaanRepository(db2).snapshot.first()

        val sp = snap.supplierPayments.single()
        assertEquals("sup1", sp.supplierId)
        assertEquals(1200.0, sp.amountPkr, 0.001)
        assertEquals(PaymentMethod.BANK, sp.method)

        val sr = snap.salesReturns.single()
        assertEquals("s1", sr.saleId)
        assertNull(sr.costRestoredPkr)
        assertFalse(sr.restockInventory)
        assertEquals(200.0, sr.refundAmountPkr, 0.001)

        val oi = snap.otherIncome.single()
        assertEquals("Scrap", oi.category)
        assertEquals(450.0, oi.amountPkr, 0.001)

        val at = snap.accountTransactions.single()
        assertEquals(AccountTransactionType.ACCOUNT_TRANSFER, at.entryType)
        assertEquals("acc_cash", at.fromAccountId)
        assertEquals("acc_bank", at.toAccountId)
        assertEquals(3000.0, at.amountPkr, 0.001)

        val po = snap.purchases.single()
        assertEquals("sup1", po.supplierId)
        assertEquals(1_736_400_000_000L, po.timestampMillis)
        assertEquals(1_736_450_000_000L, po.receivedAtMillis)

        val ex = snap.expenses.single()
        assertFalse(ex.isOperating)

        db2.close()
        dbFile.delete()
    }

    @Test
    fun `date range DAO queries return only records within start inclusive and end exclusive`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_date_range_queries.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db = openDb(context, dbName)
        val start = 2000L
        val end = 5000L

        db.supplierPaymentDao().insert(
            SupplierPaymentEntity("sp_before", "sup1", "A", 100.0, PaymentMethod.CASH, "d", "", 1999L)
        )
        db.supplierPaymentDao().insert(
            SupplierPaymentEntity("sp_start", "sup1", "A", 200.0, PaymentMethod.CASH, "d", "", 2000L)
        )
        db.supplierPaymentDao().insert(
            SupplierPaymentEntity("sp_end", "sup1", "A", 300.0, PaymentMethod.CASH, "d", "", 5000L)
        )
        assertEquals(listOf("sp_start"), db.supplierPaymentDao().observeInRange(start, end).first().map { it.id })

        db.salesReturnDao().insert(
            SalesReturnEntity("sr_in", "s1", "INV-1", "p1", "Item", 1, 50.0, null, PaymentMethod.CASH, false, "", 4999L)
        )
        db.salesReturnDao().insert(
            SalesReturnEntity("sr_out", "s1", "INV-1", "p1", "Item", 1, 50.0, null, PaymentMethod.CASH, false, "", 5000L)
        )
        assertEquals(listOf("sr_in"), db.salesReturnDao().observeInRange(start, end).first().map { it.id })

        db.otherIncomeDao().insert(
            OtherIncomeEntity("oi_in", "Misc", "Bonus", 300.0, PaymentMethod.BANK, "d", 3000L)
        )
        db.otherIncomeDao().insert(
            OtherIncomeEntity("oi_out", "Misc", "Old", 300.0, PaymentMethod.BANK, "d", 1000L)
        )
        assertEquals(listOf("oi_in"), db.otherIncomeDao().observeInRange(start, end).first().map { it.id })

        db.accountTransactionDao().insert(
            AccountTransactionEntity("at_in", AccountTransactionType.OWNER_INVESTMENT, 5000.0, null, "acc_cash", "Capital", "", 2500L)
        )
        db.accountTransactionDao().insert(
            AccountTransactionEntity("at_out", AccountTransactionType.OWNER_WITHDRAWAL, 1000.0, "acc_cash", null, "Draw", "", 6000L)
        )
        assertEquals(listOf("at_in"), db.accountTransactionDao().observeInRange(start, end).first().map { it.id })

        db.close()
        dbFile.delete()
    }

    @Test
    fun `fresh v3 database starts cleanly empty across all 12 tables`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_fresh_v3_empty.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db = openDb(context, dbName)
        val snap = RoomDukaanRepository(db).snapshot.first()

        assertTrue(snap.products.isEmpty())
        assertTrue(snap.customers.isEmpty())
        assertTrue(snap.customerPayments.isEmpty())
        assertTrue(snap.suppliers.isEmpty())
        assertTrue(snap.supplierPayments.isEmpty())
        assertTrue(snap.sales.isEmpty())
        assertTrue(snap.salesReturns.isEmpty())
        assertTrue(snap.purchases.isEmpty())
        assertTrue(snap.expenses.isEmpty())
        assertTrue(snap.otherIncome.isEmpty())
        assertTrue(snap.accountTransactions.isEmpty())
        assertTrue(snap.accounts.isEmpty())

        db.close()
        dbFile.delete()
    }

    @Test
    fun `weighted average costing updates across purchases and snapshots accurately on each sale across restart`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_weighted_average_costing.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db1 = openDb(context, dbName)
        val repo1 = RoomDukaanRepository(db1)

        // Opening stock: 10 pcs @ 100.00 = 1,000.00
        assertTrue(
            repo1.addProduct("USB Cable", "USB-01", "Electronics", "pcs", 100.0, 250.0, 10, 2).isSuccess
        )
        assertTrue(repo1.addSupplier("Tech Distributors", "Electronics", "0300-2223344", "Lahore", 0.0).isSuccess)
        val product = repo1.snapshot.first().products.single()
        val supplier = repo1.snapshot.first().suppliers.single()

        // Purchase 1 (credit, received): +10 pcs @ 140.00 => avg = (1000 + 1400) / 20 = 120.00
        val po1Date = 1_737_000_000_000L
        val po1Recv = 1_737_000_500_000L
        assertTrue(
            repo1.recordStockPurchase(
                productId = product.id,
                quantity = 10,
                unitCostPricePkr = 140.0,
                supplierId = supplier.id,
                paymentMethod = PaymentMethod.KHATA,
                purchaseDateMillis = po1Date,
                receivedAtMillis = po1Recv
            ).isSuccess
        )
        assertEquals(20, repo1.snapshot.first().products.single().stockQty)
        assertEquals(120.0, repo1.snapshot.first().products.single().costPricePkr, 0.0001)
        assertEquals(1400.0, repo1.snapshot.first().suppliers.single().payablePkr, 0.0001)
        assertEquals(1, repo1.snapshot.first().suppliers.single().totalOrders)

        // Unreceived PO must NOT alter stock or weighted-average cost
        val poPendingDate = 1_737_050_000_000L
        assertTrue(
            repo1.recordStockPurchase(
                productId = product.id,
                quantity = 10,
                unitCostPricePkr = 500.0,
                supplierId = supplier.id,
                paymentMethod = PaymentMethod.KHATA,
                purchaseDateMillis = poPendingDate,
                receivedAtMillis = null
            ).isSuccess
        )
        assertEquals(20, repo1.snapshot.first().products.single().stockQty)
        assertEquals(120.0, repo1.snapshot.first().products.single().costPricePkr, 0.0001)

        // Sale 1: 5 pcs => snapshots weighted-average cost 120.00; remaining 15 pcs @ 120.00
        assertTrue(repo1.recordQuickSale(product.id, 5, null, PaymentMethod.CASH, discountPkr = 50.0).isSuccess)

        // Purchase 2 (cash, received): +5 pcs @ 160.00 => avg = (15*120 + 5*160) / 20 = 130.00
        val po2Date = 1_737_100_000_000L
        assertTrue(
            repo1.recordStockPurchase(
                productId = product.id,
                quantity = 5,
                unitCostPricePkr = 160.0,
                supplierId = null,
                paymentMethod = PaymentMethod.CASH,
                purchaseDateMillis = po2Date,
                receivedAtMillis = po2Date
            ).isSuccess
        )
        assertEquals(20, repo1.snapshot.first().products.single().stockQty)
        assertEquals(130.0, repo1.snapshot.first().products.single().costPricePkr, 0.0001)

        // Sale 2: 4 pcs => snapshots weighted-average cost 130.00
        assertTrue(repo1.recordQuickSale(product.id, 4, null, PaymentMethod.CASH, discountPkr = 0.0).isSuccess)

        // Zero-stock replenishment helper check: when stock is 0, cost resets to new purchase cost
        assertEquals(
            200.0,
            InventoryCosting.calculateWeightedAverageCost(0, 130.0, 8, 200.0),
            0.0001
        )
        // Fractional average precision check: (1*100 + 2*110)/3 = 106.6667
        assertEquals(
            106.6667,
            InventoryCosting.calculateWeightedAverageCost(1, 100.0, 2, 110.0),
            0.0001
        )

        // Reopen database to verify restart durability
        db1.close()
        val db2 = openDb(context, dbName)
        val snap = RoomDukaanRepository(db2).snapshot.first()

        assertEquals(16, snap.products.single().stockQty)
        assertEquals(130.0, snap.products.single().costPricePkr, 0.0001)

        val sale1 = snap.sales.first { it.quantity == 5 }
        val sale2 = snap.sales.first { it.quantity == 4 }
        assertEquals(product.id, sale1.productId)
        assertEquals(120.0, sale1.unitCostPricePkr!!, 0.0001)
        assertEquals(250.0, sale1.unitSalePricePkr!!, 0.0001)
        assertEquals(50.0, sale1.discountPkr, 0.0001)
        assertEquals(1200.0, sale1.totalPkr, 0.0001)

        assertEquals(product.id, sale2.productId)
        assertEquals(130.0, sale2.unitCostPricePkr!!, 0.0001)
        assertEquals(250.0, sale2.unitSalePricePkr!!, 0.0001)
        assertEquals(0.0, sale2.discountPkr, 0.0001)
        assertEquals(1000.0, sale2.totalPkr, 0.0001)

        // Purchase timestamps and supplier linkage preserved
        val po1 = snap.purchases.first { it.timestampMillis == po1Date }
        assertEquals(supplier.id, po1.supplierId)
        assertEquals(po1Recv, po1.receivedAtMillis)
        val poPending = snap.purchases.first { it.timestampMillis == poPendingDate }
        assertEquals(supplier.id, poPending.supplierId)
        assertNull(poPending.receivedAtMillis)

        // Cash account = 1200 (sale1) + 1000 (sale2) - 800 (cash purchase2) = 1400
        assertEquals(1400.0, snap.accounts.single { it.id == "acc_cash" }.balancePkr, 0.0001)

        db2.close()
        dbFile.delete()
    }

    @Test
    fun `deleting product keeps historical sales intact and readable after restart`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_delete_product_keeps_sales.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db1 = openDb(context, dbName)
        val repo1 = RoomDukaanRepository(db1)

        assertTrue(
            repo1.addProduct("Ceramic Mug", "MUG-1", "General", "pcs", 150.0, 300.0, 5, 1).isSuccess
        )
        val product = repo1.snapshot.first().products.single()
        assertTrue(repo1.recordQuickSale(product.id, 2, null, PaymentMethod.CASH, discountPkr = 25.0).isSuccess)
        assertTrue(repo1.deleteProduct(product.id).isSuccess)

        db1.close()
        val db2 = openDb(context, dbName)
        val snap = RoomDukaanRepository(db2).snapshot.first()

        assertTrue(snap.products.isEmpty())
        val historicalSale = snap.sales.single()
        assertEquals(product.id, historicalSale.productId)
        assertEquals("Ceramic Mug", historicalSale.productName)
        assertEquals(150.0, historicalSale.unitCostPricePkr!!, 0.0001)
        assertEquals(300.0, historicalSale.unitSalePricePkr!!, 0.0001)
        assertEquals(25.0, historicalSale.discountPkr, 0.0001)
        assertEquals(575.0, historicalSale.totalPkr, 0.0001)

        db2.close()
        dbFile.delete()
    }

    @Test
    fun `stock purchase rolls back atomically on database error and validates inputs`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_purchase_rollback.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db = openDb(context, dbName)
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addProduct("Wall Clock", "CLK-1", "General", "pcs", 500.0, 900.0, 4, 1).isSuccess)
        val product = repo.snapshot.first().products.single()

        // Invalid inputs rejected
        assertTrue(repo.recordStockPurchase(product.id, 0, 600.0).isFailure)
        assertTrue(repo.recordStockPurchase(product.id, 2, -10.0).isFailure)
        assertTrue(repo.recordStockPurchase(product.id, 2, 600.0, supplierId = null, paymentMethod = PaymentMethod.KHATA).isFailure)
        assertTrue(repo.recordStockPurchase(product.id, 2, 600.0, purchaseDateMillis = 0L).isFailure)

        // Simulate SQLite abort on account insert inside the transaction
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fail_purchase_account_insert
            BEFORE INSERT ON financial_accounts
            BEGIN
                SELECT RAISE(ABORT, 'simulated purchase account failure');
            END;
            """.trimIndent()
        )

        val result = repo.recordStockPurchase(
            productId = product.id,
            quantity = 4,
            unitCostPricePkr = 700.0,
            supplierId = null,
            paymentMethod = PaymentMethod.CASH,
            purchaseDateMillis = 1_737_200_000_000L
        )
        assertTrue(result.isFailure)
        assertEquals(
            "Unable to record purchase. No balances or stock were changed.",
            result.exceptionOrNull()?.message
        )

        val snap = repo.snapshot.first()
        assertTrue(snap.purchases.isEmpty())
        assertEquals(4, snap.products.single().stockQty)
        assertEquals(500.0, snap.products.single().costPricePkr, 0.0001)
        assertTrue(snap.accounts.isEmpty())

        db.close()
        dbFile.delete()
    }

    @Test
    fun `in memory repository computes weighted average purchase cost consistently`(): Unit = runBlocking {
        val repo = LocalSeedRepository()
        assertTrue(repo.addProduct("Pen Box", "PEN-1", "Stationery", "box", 100.0, 200.0, 10, 2).isSuccess)
        val product = repo.snapshot.first().products.single()

        assertTrue(
            repo.recordStockPurchase(
                productId = product.id,
                quantity = 10,
                unitCostPricePkr = 160.0,
                supplierId = null,
                paymentMethod = PaymentMethod.CASH,
                purchaseDateMillis = 1_737_300_000_000L
            ).isSuccess
        )
        assertEquals(20, repo.snapshot.first().products.single().stockQty)
        assertEquals(130.0, repo.snapshot.first().products.single().costPricePkr, 0.0001)

        assertTrue(repo.recordQuickSale(product.id, 3, null, PaymentMethod.CASH, discountPkr = 10.0).isSuccess)
        val sale = repo.snapshot.first().sales.single()
        assertEquals(130.0, sale.unitCostPricePkr!!, 0.0001)
        assertEquals(200.0, sale.unitSalePricePkr!!, 0.0001)
        assertEquals(10.0, sale.discountPkr, 0.0001)
        assertEquals(590.0, sale.totalPkr, 0.0001)
    }
}
