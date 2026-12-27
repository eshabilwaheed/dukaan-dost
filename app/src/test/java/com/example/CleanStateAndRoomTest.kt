package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.demo.DemoSeedData
import com.example.data.local.DukaanDatabase
import com.example.data.model.BusinessType
import com.example.data.model.PaymentMethod
import com.example.data.model.TimeRange
import com.example.data.repository.LocalSeedRepository
import com.example.data.repository.RoomDukaanRepository
import com.example.util.BusinessCatalogDefaults
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CleanStateAndRoomTest {

    @Test
    fun `default in-memory repository starts cleanly empty without demo data`() = runBlocking {
        val repo = LocalSeedRepository()
        val snap = repo.snapshot.first()

        assertTrue(snap.products.isEmpty())
        assertTrue(snap.customers.isEmpty())
        assertTrue(snap.suppliers.isEmpty())
        assertTrue(snap.sales.isEmpty())
        assertTrue(snap.purchases.isEmpty())
        assertTrue(snap.expenses.isEmpty())
        assertTrue(snap.accounts.isEmpty())
        assertTrue(snap.cashflowByRange.values.all { it.isEmpty() })
    }

    @Test
    fun `demo seed data is isolated and only loads when explicitly passed`() = runBlocking {
        val demoRepo = LocalSeedRepository(initialSnapshot = DemoSeedData.createSnapshot())
        val demoSnap = demoRepo.snapshot.first()

        assertTrue(demoSnap.products.isNotEmpty())
        assertTrue(demoSnap.customers.isNotEmpty())
        assertFalse(demoSnap.sales.isEmpty())

        val realRepo = LocalSeedRepository()
        assertTrue(realRepo.snapshot.first().products.isEmpty())
    }

    @Test
    fun `room database starts empty and persists product customer supplier crud and real metrics across restart`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("test_dukaan_clean.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, DukaanDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val repo1 = RoomDukaanRepository(db1)

        // 1. Verify clean first-time state
        val emptySnap = repo1.snapshot.first()
        assertTrue(emptySnap.products.isEmpty())
        assertTrue(emptySnap.customers.isEmpty())
        assertTrue(emptySnap.suppliers.isEmpty())
        assertTrue(emptySnap.sales.isEmpty())
        assertTrue(emptySnap.purchases.isEmpty())
        assertTrue(emptySnap.expenses.isEmpty())
        assertTrue(emptySnap.accounts.isEmpty())
        assertTrue(emptySnap.cashflowByRange[TimeRange.TODAY].orEmpty().isEmpty())

        // 2. Add product, customer, and supplier
        assertTrue(repo1.addProduct("Cotton Shirt", "CLT-01", "Menswear", "pcs", 900.0, 1500.0, 10, 3).isSuccess)
        assertTrue(repo1.addCustomer("Test Buyer", "0300-0000123", "Lahore", 500.0).isSuccess)
        assertTrue(repo1.addSupplier("Test Vendor", "Fabrics", "042-0000123", "Faisalabad", 2000.0).isSuccess)

        val afterAdd = repo1.snapshot.first()
        val product = afterAdd.products.single()
        val customer = afterAdd.customers.single()
        val supplier = afterAdd.suppliers.single()

        // 3. Edit records
        assertTrue(
            repo1.updateProduct(product.id, "Cotton Shirt L", "CLT-01", "Menswear", "pcs", 950.0, 1600.0, 10, 3).isSuccess
        )
        assertTrue(repo1.updateCustomer(customer.id, "Test Buyer Updated", "0300-0000123", "Multan", 500.0).isSuccess)
        assertTrue(repo1.updateSupplier(supplier.id, "Test Vendor Co", "Apparel", "042-0000123", "Karachi", 1500.0).isSuccess)

        // 4. Record real walk-in cash sale (no customer required) + real Khata sale + real expense
        assertTrue(repo1.recordQuickSale(product.id, 2, null, PaymentMethod.CASH).isSuccess)
        assertTrue(repo1.recordQuickSale(product.id, 1, customer.id, PaymentMethod.KHATA).isSuccess)
        assertTrue(repo1.recordExpense("Utilities", "Shop electricity", 400.0, PaymentMethod.CASH).isSuccess)

        // 5. Simulate full app restart by closing and reopening the Room database file
        db1.close()
        val db2 = Room.databaseBuilder(context, DukaanDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val repo2 = RoomDukaanRepository(db2)
        val restored = repo2.snapshot.first()

        assertEquals(1, restored.products.size)
        assertEquals("Cotton Shirt L", restored.products.single().name)
        assertEquals(7, restored.products.single().stockQty) // 10 - 2 - 1

        assertEquals(1, restored.customers.size)
        assertEquals("Test Buyer Updated", restored.customers.single().name)
        assertEquals(2100.0, restored.customers.single().khataBalancePkr, 0.01) // 500 opening + 1600 khata sale

        assertEquals(1, restored.suppliers.size)
        assertEquals("Test Vendor Co", restored.suppliers.single().name)
        assertEquals(1500.0, restored.suppliers.single().payablePkr, 0.01)

        assertEquals(2, restored.sales.size)
        assertEquals(setOf("INV-1001", "INV-1002"), restored.sales.map { it.invoiceNo }.toSet())
        assertEquals(4800.0, restored.sales.sumOf { it.totalPkr }, 0.01)
        assertEquals(400.0, restored.expenses.sumOf { it.amountPkr }, 0.01)

        // Cash account = 3200 cash sale - 400 expense = 2800
        assertEquals(2800.0, restored.accounts.sumOf { it.balancePkr }, 0.01)
        assertTrue(restored.cashflowByRange[TimeRange.TODAY].orEmpty().any { it.revenuePkr == 4800.0 })

        // 6. Verify invoice counter does not repeat after restart
        assertTrue(repo2.recordQuickSale(product.id, 1, null, PaymentMethod.CASH).isSuccess)
        val afterThirdSale = repo2.snapshot.first()
        assertTrue(afterThirdSale.sales.any { it.invoiceNo == "INV-1003" })

        // 7. Delete product, customer, supplier
        assertTrue(repo2.deleteProduct(product.id).isSuccess)
        assertTrue(repo2.deleteCustomer(customer.id).isSuccess)
        assertTrue(repo2.deleteSupplier(supplier.id).isSuccess)
        val afterDelete = repo2.snapshot.first()
        assertTrue(afterDelete.products.isEmpty())
        assertTrue(afterDelete.customers.isEmpty())
        assertTrue(afterDelete.suppliers.isEmpty())

        db2.close()
        dbFile.delete()
    }

    @Test
    fun `credit sale without customer is rejected cleanly`() = runBlocking {
        val repo = LocalSeedRepository()
        repo.addProduct("USB Cable", "ELC-01", "Accessories", "pcs", 150.0, 300.0, 5, 2)
        val product = repo.snapshot.first().products.single()

        val result = repo.recordQuickSale(product.id, 1, null, PaymentMethod.KHATA)
        assertTrue(result.isFailure)
        assertTrue(repo.snapshot.first().sales.isEmpty())
    }

    @Test
    fun `all seven business types provide configurable categories and units`() {
        assertEquals(7, BusinessType.entries.size)
        BusinessType.entries.forEach { type ->
            assertTrue(BusinessCatalogDefaults.suggestedCategories(type).isNotEmpty())
            assertTrue(BusinessCatalogDefaults.suggestedUnits(type).isNotEmpty())
        }
    }
}
