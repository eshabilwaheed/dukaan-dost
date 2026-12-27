package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DukaanDatabase
import com.example.data.local.SaleEntity
import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TimeRange
import com.example.data.repository.RoomDukaanRepository
import com.example.util.AppLanguage
import com.example.util.HisaabExporter
import com.example.util.HisaabPeriod
import com.example.util.LedgerEntryType
import com.example.util.MessageLocalizer
import com.example.util.YearlyHisaabCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YearlyHisaabCompleteTest {

    private fun openDb(context: Context, name: String): DukaanDatabase {
        val dbFile = context.getDatabasePath(name)
        return Room.databaseBuilder(context, DukaanDatabase::class.java, dbFile.absolutePath)
            .addMigrations(
                DukaanDatabase.MIGRATION_1_2,
                DukaanDatabase.MIGRATION_2_3,
                DukaanDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()
    }

    private fun freshDb(context: Context, name: String): DukaanDatabase {
        val dbFile = context.getDatabasePath(name)
        if (dbFile.exists()) dbFile.delete()
        return openDb(context, name)
    }

    private fun dateMillis(year: Int, monthZeroIndexed: Int, day: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroIndexed, day, hour, 0, 0)
        return cal.timeInMillis
    }

    private fun createV3Database(context: Context, dbFile: File) {
        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `sku` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `unit` TEXT NOT NULL, `costPricePkr` REAL NOT NULL, `salePricePkr` REAL NOT NULL, `stockQty` INTEGER NOT NULL, `reorderLevel` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `city` TEXT NOT NULL, `totalPurchasesPkr` REAL NOT NULL, `khataBalancePkr` REAL NOT NULL, `lastVisit` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `customer_payments` (`id` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `note` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_customerId` ON `customer_payments` (`customerId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `suppliers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `phone` TEXT NOT NULL, `city` TEXT NOT NULL, `totalOrders` INTEGER NOT NULL, `payablePkr` REAL NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `supplier_payments` (`id` TEXT NOT NULL, `supplierId` TEXT NOT NULL, `supplierName` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `note` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_supplierId` ON `supplier_payments` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_timestampMillis` ON `supplier_payments` (`timestampMillis`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `sales` (`id` TEXT NOT NULL, `invoiceNo` TEXT NOT NULL, `invoiceNumber` INTEGER NOT NULL, `dateLabel` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `totalPkr` REAL NOT NULL, `method` TEXT NOT NULL, `status` TEXT NOT NULL, `bucket` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `productId` TEXT NOT NULL DEFAULT '', `unitCostPricePkr` REAL, `unitSalePricePkr` REAL, `discountPkr` REAL NOT NULL DEFAULT 0.0, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_productId` ON `sales` (`productId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `sales_returns` (`id` TEXT NOT NULL, `saleId` TEXT NOT NULL, `invoiceNo` TEXT NOT NULL, `productId` TEXT NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `refundAmountPkr` REAL NOT NULL, `costRestoredPkr` REAL, `refundMethod` TEXT NOT NULL, `restockInventory` INTEGER NOT NULL, `reason` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_saleId` ON `sales_returns` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_productId` ON `sales_returns` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_timestampMillis` ON `sales_returns` (`timestampMillis`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `purchases` (`id` TEXT NOT NULL, `poNumber` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `supplierName` TEXT NOT NULL, `itemsSummary` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `status` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `supplierId` TEXT NOT NULL DEFAULT '', `receivedAtMillis` INTEGER, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_supplierId` ON `purchases` (`supplierId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `bucket` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `isOperating` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `other_income` (`id` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_timestampMillis` ON `other_income` (`timestampMillis`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `account_transactions` (`id` TEXT NOT NULL, `entryType` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `fromAccountId` TEXT, `toAccountId` TEXT, `description` TEXT NOT NULL, `note` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_timestampMillis` ON `account_transactions` (`timestampMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_fromAccountId` ON `account_transactions` (`fromAccountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_toAccountId` ON `account_transactions` (`toAccountId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `financial_accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `accountType` TEXT NOT NULL, `balancePkr` REAL NOT NULL, `detail` TEXT NOT NULL, PRIMARY KEY(`id`))")

                db.execSQL(
                    "INSERT INTO purchases (`id`, `poNumber`, `dateLabel`, `supplierName`, `itemsSummary`, `amountPkr`, `status`, `timestampMillis`, `supplierId`, `receivedAtMillis`) VALUES ('po_v3', 'PO-301', '10 Jan', 'Lahore Traders', '5x Sugar', 2500.0, 'PAID', 1736500000000, 'sup1', 1736500000000)"
                )
                db.execSQL(
                    "INSERT INTO suppliers VALUES ('sup1', 'Lahore Traders', 'Grocery', '0300-1112233', 'Lahore', 1, 0.0, 1736400000000)"
                )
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
    fun `migration 3 to 4 preserves v3 purchases and defaults paymentMethod to CASH`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_3_to_4.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        createV3Database(context, dbFile)

        val migrated = openDb(context, dbName)
        val repo = RoomDukaanRepository(migrated)
        val snap = repo.snapshot.first()

        assertEquals(1, snap.purchases.size)
        val po = snap.purchases.single()
        assertEquals("PO-301", po.poNumber)
        assertEquals("Lahore Traders", po.supplierName)
        assertEquals(2500.0, po.amountPkr, 0.001)
        assertEquals(PaymentMethod.CASH, po.paymentMethod)
        assertEquals(1736500000000L, po.receivedAtMillis)
        migrated.close()
    }

    @Test
    fun `pending purchase receive updates stock and weighted average cost once only`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = freshDb(context, "test_receive_pending_po.db")
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addProduct("Cooking Oil", "OIL-1", "Grocery", "Ltr", 100.0, 150.0, 10, 2).isSuccess)
        val prod = repo.snapshot.first().products.single()

        val poDate = dateMillis(2025, Calendar.FEBRUARY, 5)
        val recvDate = dateMillis(2025, Calendar.FEBRUARY, 7)

        // Pending purchase: receivedAtMillis = null
        val poRes = repo.recordStockPurchase(
            productId = prod.id,
            quantity = 10,
            unitCostPricePkr = 140.0,
            supplierId = null,
            paymentMethod = PaymentMethod.BANK,
            purchaseDateMillis = poDate,
            receivedAtMillis = null
        )
        assertTrue(poRes.isSuccess)
        val snapPending = repo.snapshot.first()
        val po = snapPending.purchases.single()
        assertNull(po.receivedAtMillis)
        assertEquals(10, snapPending.products.single().stockQty)
        assertEquals(100.0, snapPending.products.single().costPricePkr, 0.001)
        assertEquals(PaymentMethod.BANK, po.paymentMethod)

        // Receive pending PO -> qty 20, avg cost = (10*100 + 10*140)/20 = 120.0
        assertTrue(repo.receivePendingPurchase(po.id, prod.id, 10, 140.0, recvDate).isSuccess)
        val snapReceived = repo.snapshot.first()
        assertEquals(20, snapReceived.products.single().stockQty)
        assertEquals(120.0, snapReceived.products.single().costPricePkr, 0.001)
        assertEquals(recvDate, snapReceived.purchases.single().receivedAtMillis)

        // Double receiving must fail
        val dupRes = repo.receivePendingPurchase(po.id, prod.id, 10, 140.0, recvDate)
        assertTrue(dupRes.isFailure)
        assertEquals(20, repo.snapshot.first().products.single().stockQty)
        db.close()
    }

    @Test
    fun `supplier payment validates inputs and rolls back atomically on DB failure`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = freshDb(context, "test_supplier_payment_atomic.db")
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addSupplier("Karachi Mills", "Flour", "0321-0001122", "Karachi", 5000.0).isSuccess)
        val supplier = repo.snapshot.first().suppliers.single()

        // Invalid payments rejected
        assertTrue(repo.recordSupplierPayment(supplier.id, 0.0, PaymentMethod.CASH, dateMillis(2025, 2, 1), "").isFailure)
        assertTrue(repo.recordSupplierPayment(supplier.id, -50.0, PaymentMethod.CASH, dateMillis(2025, 2, 1), "").isFailure)
        assertTrue(repo.recordSupplierPayment(supplier.id, 1000.0, PaymentMethod.KHATA, dateMillis(2025, 2, 1), "").isFailure)
        assertTrue(repo.recordSupplierPayment(supplier.id, 6000.0, PaymentMethod.CASH, dateMillis(2025, 2, 1), "").isFailure)

        // Seed opening balance cleanly before injecting failure trigger
        assertTrue(
            repo.recordAccountTransaction(
                entryType = AccountTransactionType.OPENING_BALANCE,
                amountPkr = 10000.0,
                fromAccountId = null,
                toAccountId = "acc_cash",
                description = "Opening",
                note = "",
                dateMillis = dateMillis(2025, 0, 1)
            ).isSuccess
        )
        // Inject failure trigger on financial_accounts INSERT (Room @Insert(REPLACE) triggers INSERT)
        // to prove atomic rollback across supplier_payments + suppliers + financial_accounts
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fail_acc_update
            BEFORE INSERT ON financial_accounts
            BEGIN
                SELECT RAISE(ABORT, 'simulated failure');
            END;
            """.trimIndent()
        )

        val failRes = repo.recordSupplierPayment(supplier.id, 2000.0, PaymentMethod.CASH, dateMillis(2025, 2, 1), "Part")
        assertTrue(failRes.isFailure)
        val afterFail = repo.snapshot.first()
        assertEquals(0, afterFail.supplierPayments.size)
        assertEquals(5000.0, afterFail.suppliers.single().payablePkr, 0.001)
        assertEquals(10000.0, afterFail.accounts.single { it.id == "acc_cash" }.balancePkr, 0.001)

        // Drop trigger and confirm real payment succeeds
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_acc_update")
        val okRes = repo.recordSupplierPayment(supplier.id, 2000.0, PaymentMethod.CASH, dateMillis(2025, 2, 2), "Cleared part")
        assertTrue(okRes.isSuccess)
        val afterOk = repo.snapshot.first()
        assertEquals(1, afterOk.supplierPayments.size)
        assertEquals(3000.0, afterOk.suppliers.single().payablePkr, 0.001)
        assertEquals(8000.0, afterOk.accounts.single { it.id == "acc_cash" }.balancePkr, 0.001)
        db.close()
    }

    @Test
    fun `sales return enforces limits restores tracked cost and keeps legacy cost NULL`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = freshDb(context, "test_sales_return_rules.db")
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addProduct("Basmati Rice", "RICE-1", "Grain", "kg", 200.0, 300.0, 10, 2).isSuccess)
        val prod = repo.snapshot.first().products.single()

        // Sale of 4 units @ 300 with 100 discount = 1100 total, cost snapshot = 200
        assertTrue(repo.recordQuickSale(prod.id, 4, null, PaymentMethod.CASH, discountPkr = 100.0).isSuccess)
        val sale = repo.snapshot.first().sales.single()
        assertEquals(6, repo.snapshot.first().products.single().stockQty)

        // Returning more than sold fails
        assertTrue(repo.recordSalesReturn(sale.id, 5, 1100.0, PaymentMethod.CASH, true, "", dateMillis(2025, 3, 2)).isFailure)
        // Refund exceeding total fails
        assertTrue(repo.recordSalesReturn(sale.id, 1, 1200.0, PaymentMethod.CASH, true, "", dateMillis(2025, 3, 2)).isFailure)

        // Return 2 units restocked -> costRestoredPkr = 400
        assertTrue(repo.recordSalesReturn(sale.id, 2, 550.0, PaymentMethod.CASH, true, "Damaged pack", dateMillis(2025, 3, 2)).isSuccess)
        val afterReturn = repo.snapshot.first()
        assertEquals(8, afterReturn.products.single().stockQty)
        assertEquals(400.0, afterReturn.salesReturns.single().costRestoredPkr!!, 0.001)

        // Returning 3 more fails (only 2 remain returnable)
        assertTrue(repo.recordSalesReturn(sale.id, 3, 300.0, PaymentMethod.CASH, true, "", dateMillis(2025, 3, 3)).isFailure)

        // Legacy sale with NULL unitCostPricePkr
        db.saleDao().insert(
            SaleEntity(
                id = "legacy_s1",
                invoiceNo = "INV-900",
                invoiceNumber = 900,
                dateLabel = "01 Jan",
                customerId = "",
                customerName = "Walk-in",
                productName = "Legacy Item",
                quantity = 2,
                totalPkr = 500.0,
                method = PaymentMethod.CASH,
                status = PaymentStatus.PAID,
                bucket = TimeRange.MONTH,
                timestampMillis = dateMillis(2025, 0, 5),
                productId = "",
                unitCostPricePkr = null,
                unitSalePricePkr = null,
                discountPkr = 0.0
            )
        )
        assertTrue(repo.recordSalesReturn("legacy_s1", 1, 250.0, PaymentMethod.CASH, true, "Old return", dateMillis(2025, 0, 6)).isSuccess)
        val legacyRet = repo.snapshot.first().salesReturns.single { it.saleId == "legacy_s1" }
        assertNull(legacyRet.costRestoredPkr)
        db.close()
    }

    @Test
    fun `yearly hisaab calculator prevents double counting and reconciles all accounts across restart`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_yearly_hisaab_math.db"
        val db = freshDb(context, dbName)
        val repo = RoomDukaanRepository(db)

        val jan1 = dateMillis(2025, Calendar.JANUARY, 1)
        val jan5 = dateMillis(2025, Calendar.JANUARY, 5)
        val feb10 = dateMillis(2025, Calendar.FEBRUARY, 10)
        val mar15 = dateMillis(2025, Calendar.MARCH, 15)

        // 1. Opening balances & owner equity (must NOT enter P&L)
        assertTrue(repo.recordAccountTransaction(AccountTransactionType.OPENING_BALANCE, 50000.0, null, "acc_cash", "Opening Cash", "", jan1).isSuccess)
        assertTrue(repo.recordAccountTransaction(AccountTransactionType.OWNER_INVESTMENT, 20000.0, null, "acc_bank", "Capital added", "", jan1).isSuccess)
        assertTrue(repo.recordAccountTransaction(AccountTransactionType.OWNER_WITHDRAWAL, 5000.0, "acc_bank", null, "Owner draw", "", mar15).isSuccess)
        // Same-account transfer rejected
        assertTrue(repo.recordAccountTransaction(AccountTransactionType.ACCOUNT_TRANSFER, 1000.0, "acc_cash", "acc_cash", "Bad", "", jan5).isFailure)
        // Valid transfer Cash -> JazzCash (must NOT enter P&L)
        assertTrue(repo.recordAccountTransaction(AccountTransactionType.ACCOUNT_TRANSFER, 4000.0, "acc_cash", "acc_jazz", "Top up wallet", "", jan5).isSuccess)

        // 2. Setup product, customer, supplier
        assertTrue(repo.addProduct("Tea Pack", "TEA-1", "Grocery", "pack", 100.0, 200.0, 0, 2).isSuccess)
        val prod = repo.snapshot.first().products.single()
        assertTrue(repo.addCustomer("Bilal", "0300-2223334", "Lahore", 0.0).isSuccess)
        val cust = repo.snapshot.first().customers.single()
        assertTrue(repo.addSupplier("Tea Co", "Beverage", "0300-4445556", "Karachi", 0.0).isSuccess)
        val sup = repo.snapshot.first().suppliers.single()

        // 3. Stock purchases: 10 units @ 100 via BANK (1000) + 10 units @ 100 on CREDIT (1000 payable)
        assertTrue(repo.recordStockPurchase(prod.id, 10, 100.0, sup.id, PaymentMethod.BANK, jan5, jan5).isSuccess)
        assertTrue(repo.recordStockPurchase(prod.id, 10, 100.0, sup.id, PaymentMethod.KHATA, jan5, jan5).isSuccess)

        // 4. Sales: insert deterministic timestamps for 2025 P&L check
        // Cash sale: 5 @ 200 = 1000, discount 100 -> total 900, cost 500
        db.saleDao().insert(
            SaleEntity(
                id = "s_cash",
                invoiceNo = "INV-1",
                invoiceNumber = 1,
                dateLabel = "10 Feb",
                customerId = "",
                customerName = "Walk-in",
                productName = "Tea Pack",
                quantity = 5,
                totalPkr = 900.0,
                method = PaymentMethod.CASH,
                status = PaymentStatus.PAID,
                bucket = TimeRange.MONTH,
                timestampMillis = feb10,
                productId = prod.id,
                unitCostPricePkr = 100.0,
                unitSalePricePkr = 200.0,
                discountPkr = 100.0
            )
        )
        // Update cash account as repo would
        db.accountDao().upsert(db.accountDao().getById("acc_cash")!!.let { it.copy(balancePkr = it.balancePkr + 900.0) })

        // Credit sale: 3 @ 200 = 600, cost 300
        db.saleDao().insert(
            SaleEntity(
                id = "s_khata",
                invoiceNo = "INV-2",
                invoiceNumber = 2,
                dateLabel = "10 Feb",
                customerId = cust.id,
                customerName = "Bilal",
                productName = "Tea Pack",
                quantity = 3,
                totalPkr = 600.0,
                method = PaymentMethod.KHATA,
                status = PaymentStatus.CREDIT,
                bucket = TimeRange.MONTH,
                timestampMillis = feb10,
                productId = prod.id,
                unitCostPricePkr = 100.0,
                unitSalePricePkr = 200.0,
                discountPkr = 0.0
            )
        )
        db.customerDao().update(db.customerDao().getById(cust.id)!!.copy(khataBalancePkr = 600.0, totalPurchasesPkr = 600.0))

        // Legacy unknown-cost sale: 1 item total 300
        db.saleDao().insert(
            SaleEntity(
                id = "s_legacy",
                invoiceNo = "INV-3",
                invoiceNumber = 3,
                dateLabel = "15 Mar",
                customerId = "",
                customerName = "Walk-in",
                productName = "Old Item",
                quantity = 1,
                totalPkr = 300.0,
                method = PaymentMethod.CASH,
                status = PaymentStatus.PAID,
                bucket = TimeRange.MONTH,
                timestampMillis = mar15,
                productId = "",
                unitCostPricePkr = null,
                unitSalePricePkr = null,
                discountPkr = 0.0
            )
        )
        db.accountDao().upsert(db.accountDao().getById("acc_cash")!!.let { it.copy(balancePkr = it.balancePkr + 300.0) })

        // 5. Sales return: 1 pack from s_cash, cash refund 180, restocked (cost restored 100)
        assertTrue(repo.recordSalesReturn("s_cash", 1, 180.0, PaymentMethod.CASH, true, "Changed mind", mar15).isSuccess)

        // 6. Customer payment (600) -> MUST NOT double count as revenue!
        assertTrue(repo.recordCustomerPayment(cust.id, 600.0, PaymentMethod.EASYPAISA, mar15, "Settled").isSuccess)

        // 7. Supplier payment (1000) -> MUST NOT double count as expense!
        assertTrue(repo.recordSupplierPayment(sup.id, 1000.0, PaymentMethod.BANK, mar15, "Settled").isSuccess)

        // 8. Operating expense (250 Cash) & Non-operating expense (150 Bank) & Other income (400 JazzCash)
        assertTrue(repo.recordExpense("Rent", "Shop light", 250.0, PaymentMethod.CASH, isOperating = true, dateMillis = feb10).isSuccess)
        assertTrue(repo.recordExpense("Other", "Bank fee", 150.0, PaymentMethod.BANK, isOperating = false, dateMillis = mar15).isSuccess)
        assertTrue(repo.recordOtherIncome("Commission", "Mobile load bonus", 400.0, PaymentMethod.JAZZCASH, mar15).isSuccess)

        // Simulate full app restart
        db.close()
        val reopened = openDb(context, dbName)
        val restored = RoomDukaanRepository(reopened).snapshot.first()

        val report = YearlyHisaabCalculator.buildReport(restored, HisaabPeriod.Year(2025))
        val pnl = report.pnl

        // Gross Sales = (5*200) + (3*200) + 300 = 1900
        assertEquals(1900.0, pnl.grossSalesPkr, 0.001)
        assertEquals(100.0, pnl.salesDiscountsPkr, 0.001)
        assertEquals(180.0, pnl.salesReturnsPkr, 0.001)
        assertEquals(1620.0, pnl.netSalesRevenuePkr, 0.001)
        // Sales COGS = 500 + 300 = 800 (legacy NULL excluded), Restored = 100 -> Net COGS = 700
        assertEquals(700.0, pnl.costOfGoodsSoldPkr, 0.001)
        assertEquals(1, pnl.unknownCostSalesCount)
        // Gross Profit = 1620 - 700 = 920
        assertEquals(920.0, pnl.grossProfitPkr, 0.001)
        assertEquals(250.0, pnl.operatingExpensesPkr, 0.001)
        assertEquals(670.0, pnl.operatingProfitPkr, 0.001)
        assertEquals(400.0, pnl.otherIncomePkr, 0.001)
        assertEquals(150.0, pnl.nonOperatingExpensesPkr, 0.001)
        // Net Profit = 670 + 400 - 150 = 920
        assertEquals(920.0, pnl.netProfitPkr, 0.001)

        // Non-revenue / non-expense tracking
        assertEquals(600.0, report.totalCustomerPaymentsPkr, 0.001)
        assertEquals(1000.0, report.totalSupplierPaymentsPkr, 0.001)
        assertEquals(20000.0, report.totalOwnerInvestmentsPkr, 0.001)
        assertEquals(5000.0, report.totalOwnerWithdrawalsPkr, 0.001)

        // Monthly array has all 12 months
        assertEquals(12, report.monthlyRows.size)
        assertEquals(0.0, report.monthlyRows[Calendar.JANUARY].netProfitPkr, 0.001)
        assertEquals(1, report.monthlyRows[Calendar.MARCH].unknownCostSalesCount)

        // Ledger has all entry types and is sorted newest-first
        assertTrue(report.ledger.any { it.type == LedgerEntryType.OWNER_INVESTMENT })
        assertTrue(report.ledger.any { it.type == LedgerEntryType.ACCOUNT_TRANSFER })
        assertTrue(report.ledger.any { it.type == LedgerEntryType.SALES_RETURN })
        assertTrue(report.ledger.any { it.type == LedgerEntryType.SUPPLIER_PAYMENT })
        assertTrue(report.ledger.any { it.type == LedgerEntryType.OTHER_INCOME })
        for (i in 0 until report.ledger.size - 1) {
            assertTrue(report.ledger[i].timestampMillis >= report.ledger[i + 1].timestampMillis)
        }

        // Exact account reconciliation (ZERO variance on EVERY account including Bank!)
        assertEquals(4, report.accountReconciliation.size)
        report.accountReconciliation.forEach { acc ->
            assertEquals("Variance should be 0 for ${acc.accountName}", 0.0, acc.variancePkr, 0.001)
            assertEquals(acc.currentRecordedBalancePkr, acc.closingBalancePkr, 0.001)
        }
        val bankRow = report.accountReconciliation.single { it.accountId == "acc_bank" }
        // Bank: +20000 invest -5000 draw -1000 bank purchase -1000 supplier pay -150 non-op exp = 12850
        assertEquals(12850.0, bankRow.closingBalancePkr, 0.001)
        val cashRow = report.accountReconciliation.single { it.accountId == "acc_cash" }
        // Cash: +50000 open -4000 transfer +900 sale +300 legacy -180 refund -250 exp = 46770
        assertEquals(46770.0, cashRow.closingBalancePkr, 0.001)
        val jazzRow = report.accountReconciliation.single { it.accountId == "acc_jazz" }
        // JazzCash: +4000 transfer +400 other income = 4400
        assertEquals(4400.0, jazzRow.closingBalancePkr, 0.001)
        val easyRow = report.accountReconciliation.single { it.accountId == "acc_easy" }
        // EasyPaisa: +600 customer payment = 600
        assertEquals(600.0, easyRow.closingBalancePkr, 0.001)

        // Export verification: valid multi-sheet .xlsx ZIP
        val xlsxOut = ByteArrayOutputStream()
        HisaabExporter.writeXlsxToStream(report, "Rehman & Sons", "2025", "PKR", xlsxOut)
        val zipEntries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxOut.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        assertTrue(zipEntries.containsKey("[Content_Types].xml"))
        assertTrue(zipEntries.containsKey("xl/workbook.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet3.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet4.xml"))
        assertTrue(zipEntries["xl/workbook.xml"]!!.contains("Profit &amp; Loss"))
        assertTrue(zipEntries["xl/worksheets/sheet1.xml"]!!.contains("920.00"))
        assertTrue(zipEntries["xl/worksheets/sheet3.xml"]!!.contains("12850.00"))
        // Verify workbook XML parses strictly as well-formed XML
        DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(ByteArrayInputStream(zipEntries["xl/workbook.xml"]!!.toByteArray(Charsets.UTF_8)))

        // Native Android PdfDocument has no JVM/Robolectric Skia backing in headless unit tests
        try {
            val pdfOut = ByteArrayOutputStream()
            HisaabExporter.writePdfToStream(report, "Rehman & Sons", "2025", "PKR", pdfOut)
            val pdfBytes = pdfOut.toByteArray()
            assertTrue("Expected non-empty PDF stream", pdfBytes.isNotEmpty())
        } catch (e: IllegalStateException) {
            if (e.message?.contains("document is closed") != true) throw e
        }
        reopened.close()
    }

    @Test
    fun `english and urdu strings and new message localizations match`() {
        val enKeys = parseStringKeys(File("src/main/res/values/strings.xml"))
        val urKeys = parseStringKeys(File("src/main/res/values-ur/strings.xml"))
        val missingInUr = enKeys.keys - urKeys.keys
        assertTrue("Missing Urdu keys: $missingInUr", missingInUr.isEmpty())

        val placeholderRegex = Regex("%\\d+\\$[sd]")
        enKeys.forEach { (key, enVal) ->
            val urVal = urKeys[key] ?: return@forEach
            val enPh = placeholderRegex.findAll(enVal).map { it.value }.toSet()
            val urPh = placeholderRegex.findAll(urVal).map { it.value }.toSet()
            assertEquals("Placeholder mismatch for $key", enPh, urPh)
        }

        // Verify new accounting messages localize to Urdu
        val urContext = com.example.util.LocaleHelper.createLocalizedContext(
            ApplicationProvider.getApplicationContext(),
            AppLanguage.URDU
        )
        assertTrue(
            MessageLocalizer.localize(urContext, "Payment sent to Tea Traders.").contains("Tea Traders")
        )
        assertTrue(
            MessageLocalizer.localize(urContext, "Purchase PO-55 received.").contains("PO-55")
        )
        assertTrue(
            MessageLocalizer.localize(urContext, "Sales return saved for INV-1.").contains("INV-1")
        )
        assertTrue(
            MessageLocalizer.localize(urContext, "Source and destination accounts must be different.") !=
                "Source and destination accounts must be different."
        )
    }

    private fun parseStringKeys(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = mutableMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            val name = node.attributes.getNamedItem("name").nodeValue
            map[name] = node.textContent
        }
        return map
    }
}
