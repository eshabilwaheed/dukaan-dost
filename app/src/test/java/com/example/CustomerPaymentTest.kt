package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DukaanDatabase
import com.example.data.model.PaymentMethod
import com.example.data.repository.LocalSeedRepository
import com.example.data.repository.RoomDukaanRepository
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import com.example.util.MessageLocalizer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerPaymentTest {

    private fun openDb(context: Context, name: String): DukaanDatabase {
        val dbFile = context.getDatabasePath(name)
        return Room.databaseBuilder(context, DukaanDatabase::class.java, dbFile.absolutePath)
            .addMigrations(DukaanDatabase.MIGRATION_1_2, DukaanDatabase.MIGRATION_2_3, DukaanDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun `successful partial and full payments update history customer balance and account balance across restart`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_customer_payment_success.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db1 = openDb(context, dbName)
        val repo1 = RoomDukaanRepository(db1)

        assertTrue(repo1.addCustomer("Aslam Khan", "0300-1112233", "Lahore", 5000.0).isSuccess)
        val customer = repo1.snapshot.first().customers.single()

        val firstDate = 1_735_000_000_000L
        val secondDate = 1_735_100_000_000L

        // Partial payment via Cash
        val res1 = repo1.recordCustomerPayment(
            customerId = customer.id,
            amountPkr = 2000.0,
            paymentMethod = PaymentMethod.CASH,
            paymentDateMillis = firstDate,
            note = "First installment"
        )
        assertTrue(res1.isSuccess)
        assertEquals("Payment received from Aslam Khan.", res1.getOrNull())

        // Remaining balance settled via JazzCash
        val res2 = repo1.recordCustomerPayment(
            customerId = customer.id,
            amountPkr = 3000.0,
            paymentMethod = PaymentMethod.JAZZCASH,
            paymentDateMillis = secondDate,
            note = ""
        )
        assertTrue(res2.isSuccess)

        // Simulate full app restart by closing and reopening the Room database file
        db1.close()
        val db2 = openDb(context, dbName)
        val repo2 = RoomDukaanRepository(db2)
        val restored = repo2.snapshot.first()

        val restoredCustomer = restored.customers.single()
        assertEquals(0.0, restoredCustomer.khataBalancePkr, 0.001)

        val cashAccount = restored.accounts.first { it.id == "acc_cash" }
        val jazzAccount = restored.accounts.first { it.id == "acc_jazz" }
        assertEquals(2000.0, cashAccount.balancePkr, 0.001)
        assertEquals(3000.0, jazzAccount.balancePkr, 0.001)

        assertEquals(2, restored.customerPayments.size)
        val latest = restored.customerPayments.first()
        assertEquals(3000.0, latest.amountPkr, 0.001)
        assertEquals(PaymentMethod.JAZZCASH, latest.method)
        assertEquals(secondDate, latest.timestampMillis)
        assertEquals("", latest.note)

        val earlier = restored.customerPayments.last()
        assertEquals(2000.0, earlier.amountPkr, 0.001)
        assertEquals(PaymentMethod.CASH, earlier.method)
        assertEquals("First installment", earlier.note)

        db2.close()
        dbFile.delete()
    }

    @Test
    fun `invalid amounts zero negative nan invalid account and invalid date are rejected without changing data`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_customer_payment_invalid.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db = openDb(context, dbName)
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addCustomer("Tariq Mahmood", "", "Multan", 1500.0).isSuccess)
        val customer = repo.snapshot.first().customers.single()
        val validDate = 1_735_000_000_000L

        assertTrue(repo.recordCustomerPayment(customer.id, 0.0, PaymentMethod.CASH, validDate, "").isFailure)
        assertTrue(repo.recordCustomerPayment(customer.id, -250.0, PaymentMethod.CASH, validDate, "").isFailure)
        assertTrue(repo.recordCustomerPayment(customer.id, Double.NaN, PaymentMethod.CASH, validDate, "").isFailure)
        assertTrue(repo.recordCustomerPayment(customer.id, Double.POSITIVE_INFINITY, PaymentMethod.CASH, validDate, "").isFailure)
        assertTrue(repo.recordCustomerPayment(customer.id, 500.0, PaymentMethod.KHATA, validDate, "").isFailure)
        assertTrue(repo.recordCustomerPayment(customer.id, 500.0, PaymentMethod.CASH, 0L, "").isFailure)
        assertTrue(repo.recordCustomerPayment("missing-id", 500.0, PaymentMethod.CASH, validDate, "").isFailure)

        val snap = repo.snapshot.first()
        assertEquals(1500.0, snap.customers.single().khataBalancePkr, 0.001)
        assertTrue(snap.customerPayments.isEmpty())
        assertTrue(snap.accounts.isEmpty())

        db.close()
        dbFile.delete()
    }

    @Test
    fun `overpayment and payment against zero balance are rejected cleanly`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_customer_payment_overpay.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db = openDb(context, dbName)
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addCustomer("Bilal", "", "Karachi", 1000.0).isSuccess)
        assertTrue(repo.addCustomer("Salman", "", "Karachi", 0.0).isSuccess)
        val customers = repo.snapshot.first().customers
        val bilal = customers.first { it.name == "Bilal" }
        val salman = customers.first { it.name == "Salman" }
        val date = 1_735_000_000_000L

        val over1 = repo.recordCustomerPayment(bilal.id, 1000.01, PaymentMethod.CASH, date, "")
        assertTrue(over1.isFailure)
        assertEquals("Payment cannot exceed the outstanding balance.", over1.exceptionOrNull()?.message)

        val over2 = repo.recordCustomerPayment(bilal.id, 2500.0, PaymentMethod.BANK, date, "")
        assertTrue(over2.isFailure)

        val zeroBal = repo.recordCustomerPayment(salman.id, 100.0, PaymentMethod.CASH, date, "")
        assertTrue(zeroBal.isFailure)
        assertEquals("This customer has no outstanding balance.", zeroBal.exceptionOrNull()?.message)

        val snap = repo.snapshot.first()
        assertEquals(1000.0, snap.customers.first { it.id == bilal.id }.khataBalancePkr, 0.001)
        assertEquals(0.0, snap.customers.first { it.id == salman.id }.khataBalancePkr, 0.001)
        assertTrue(snap.customerPayments.isEmpty())
        assertTrue(snap.accounts.isEmpty())

        db.close()
        dbFile.delete()
    }

    @Test
    fun `database transaction failure rolls back payment history and customer balance atomically`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_customer_payment_rollback.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        val db = openDb(context, dbName)
        val repo = RoomDukaanRepository(db)

        assertTrue(repo.addCustomer("Imran Traders", "0321-0009999", "Faisalabad", 4000.0).isSuccess)
        val customer = repo.snapshot.first().customers.single()

        // Force the final write in the transaction (account upsert) to fail inside SQLite
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fail_account_insert
            BEFORE INSERT ON financial_accounts
            BEGIN
                SELECT RAISE(ABORT, 'simulated account write failure');
            END;
            """.trimIndent()
        )

        val result = repo.recordCustomerPayment(
            customerId = customer.id,
            amountPkr = 1500.0,
            paymentMethod = PaymentMethod.CASH,
            paymentDateMillis = 1_735_000_000_000L,
            note = "Should roll back"
        )
        assertTrue(result.isFailure)
        assertEquals(
            "Unable to record payment. No balances were changed.",
            result.exceptionOrNull()?.message
        )

        // All 3 writes must be rolled back: no payment row, balance unchanged, no account row
        val snap = repo.snapshot.first()
        assertEquals(4000.0, snap.customers.single().khataBalancePkr, 0.001)
        assertTrue(snap.customerPayments.isEmpty())
        assertTrue(snap.accounts.isEmpty())

        db.close()
        dbFile.delete()
    }

    @Test
    fun `migration 1 to 2 preserves existing v1 customer data and adds customer_payments table`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_1_to_2.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()

        // Create a version-1 SQLite schema matching the original DukaanDatabase v1
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `sku` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `unit` TEXT NOT NULL, `costPricePkr` REAL NOT NULL, `salePricePkr` REAL NOT NULL, `stockQty` INTEGER NOT NULL, `reorderLevel` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `city` TEXT NOT NULL, `totalPurchasesPkr` REAL NOT NULL, `khataBalancePkr` REAL NOT NULL, `lastVisit` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `suppliers` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `phone` TEXT NOT NULL, `city` TEXT NOT NULL, `totalOrders` INTEGER NOT NULL, `payablePkr` REAL NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `sales` (`id` TEXT NOT NULL, `invoiceNo` TEXT NOT NULL, `invoiceNumber` INTEGER NOT NULL, `dateLabel` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `totalPkr` REAL NOT NULL, `method` TEXT NOT NULL, `status` TEXT NOT NULL, `bucket` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `purchases` (`id` TEXT NOT NULL, `poNumber` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `supplierName` TEXT NOT NULL, `itemsSummary` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `status` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` TEXT NOT NULL, `dateLabel` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `amountPkr` REAL NOT NULL, `method` TEXT NOT NULL, `bucket` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `financial_accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `accountType` TEXT NOT NULL, `balancePkr` REAL NOT NULL, `detail` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("INSERT INTO customers VALUES ('c1', 'Old Customer', '0300-1234567', 'Lahore', 5000.0, 2500.0, 'Yesterday', 1000)")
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

        // Reopen with Room v2 and MIGRATION_1_2
        val migratedDb = openDb(context, dbName)
        val repo = RoomDukaanRepository(migratedDb)
        val snap = repo.snapshot.first()

        assertEquals(1, snap.customers.size)
        assertEquals("Old Customer", snap.customers.single().name)
        assertEquals(2500.0, snap.customers.single().khataBalancePkr, 0.001)
        assertTrue(snap.customerPayments.isEmpty())

        assertTrue(
            repo.recordCustomerPayment("c1", 500.0, PaymentMethod.BANK, 1_735_000_000_000L, "After upgrade").isSuccess
        )
        val after = repo.snapshot.first()
        assertEquals(2000.0, after.customers.single().khataBalancePkr, 0.001)
        assertEquals(1, after.customerPayments.size)
        assertEquals(500.0, after.accounts.single().balancePkr, 0.001)

        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun `urdu localization and in-memory repository support customer payments`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val urContext = LocaleHelper.createLocalizedContext(context, AppLanguage.URDU)

        val urSuccess = MessageLocalizer.localize(urContext, "Payment received from Aslam.")
        assertTrue(urSuccess.contains("Aslam"))
        assertTrue(urSuccess != "Payment received from Aslam.")

        val urOverpay = MessageLocalizer.localize(urContext, "Payment cannot exceed the outstanding balance.")
        assertEquals(urContext.getString(R.string.msg_payment_exceeds_balance), urOverpay)

        val inMemory = LocalSeedRepository()
        assertTrue(inMemory.addCustomer("Nadia", "", "Islamabad", 1000.0).isSuccess)
        val c = inMemory.snapshot.first().customers.single()
        assertTrue(inMemory.recordCustomerPayment(c.id, 400.0, PaymentMethod.EASYPAISA, 1_735_000_000_000L, "note").isSuccess)
        val snap = inMemory.snapshot.first()
        assertEquals(600.0, snap.customers.single().khataBalancePkr, 0.001)
        assertEquals(400.0, snap.accounts.single().balancePkr, 0.001)
        assertEquals(1, snap.customerPayments.size)
    }
}
