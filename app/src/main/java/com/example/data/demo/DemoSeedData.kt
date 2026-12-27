package com.example.data.demo

import com.example.data.model.ChartPoint
import com.example.data.model.Customer
import com.example.data.model.ExpenseEntry
import com.example.data.model.FinancialAccount
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SaleRecord
import com.example.data.model.ShopSnapshot
import com.example.data.model.Supplier
import com.example.data.model.TimeRange

/**
 * Isolated optional demonstration dataset.
 *
 * IMPORTANT: This object is NEVER loaded automatically during normal app launch
 * or stored in the real Room database. It exists strictly for explicit, opt-in
 * preview/demo mode or isolated development testing.
 */
object DemoSeedData {
    fun createSnapshot(): ShopSnapshot {
        val now = System.currentTimeMillis()
        val products = listOf(
            Product("demo_p1", "DEMO-001", "Sample Item A", "General", "pcs", 800.0, 1000.0, 20, 5),
            Product("demo_p2", "DEMO-002", "Sample Item B", "Supplies", "box", 1200.0, 1500.0, 4, 8),
            Product("demo_p3", "DEMO-003", "Sample Item C", "Accessories", "set", 450.0, 650.0, 15, 5)
        )
        val customers = listOf(
            Customer("demo_c1", "Demo Customer 1", "0000-0000001", "City Center", 3000.0, 1000.0, "Today"),
            Customer("demo_c2", "Demo Customer 2", "0000-0000002", "Market Area", 1500.0, 0.0, "Yesterday")
        )
        val sales = listOf(
            SaleRecord("demo_s1", "DEMO-INV-1", "Today", "demo_c1", "Demo Customer 1", "Sample Item A", 1, 1000.0, PaymentMethod.KHATA, PaymentStatus.CREDIT, TimeRange.TODAY, now),
            SaleRecord("demo_s2", "DEMO-INV-2", "Yesterday", "demo_c2", "Demo Customer 2", "Sample Item B", 1, 1500.0, PaymentMethod.CASH, PaymentStatus.PAID, TimeRange.WEEK, now - 86_400_000L)
        )
        val suppliers = listOf(
            Supplier("demo_sup1", "Demo Supplier", "General", "0000-0000099", "Industrial Area", 1, 2000.0)
        )
        val purchases = listOf(
            PurchaseOrder("demo_po1", "DEMO-PO-1", "Today", "Demo Supplier", "Sample stock order", 5000.0, PaymentStatus.PENDING)
        )
        val expenses = listOf(
            ExpenseEntry("demo_e1", "Today", "Utilities", "Sample utility expense", 500.0, PaymentMethod.CASH, TimeRange.TODAY, now)
        )
        val accounts = listOf(
            FinancialAccount("acc_cash", "Cash in Drawer", "Till Balance", 1000.0, "Cash")
        )
        val charts = mapOf(
            TimeRange.TODAY to listOf(ChartPoint("Today", 1000.0, 500.0)),
            TimeRange.WEEK to listOf(ChartPoint("Yesterday", 1500.0, 0.0), ChartPoint("Today", 1000.0, 500.0)),
            TimeRange.MONTH to listOf(ChartPoint("This Month", 2500.0, 500.0))
        )
        return ShopSnapshot(
            shopName = "",
            location = "",
            ownerName = "",
            ownerRole = "Owner",
            products = products,
            sales = sales,
            customers = customers,
            suppliers = suppliers,
            purchases = purchases,
            expenses = expenses,
            accounts = accounts,
            cashflowByRange = charts
        )
    }
}
