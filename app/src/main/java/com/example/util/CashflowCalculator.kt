package com.example.util

import com.example.data.model.ChartPoint
import com.example.data.model.ExpenseEntry
import com.example.data.model.SaleRecord
import com.example.data.model.TimeRange
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Computes dashboard cashflow series strictly from actual recorded sales and
 * expenses. Returns empty lists when no transactions exist in a time range.
 */
object CashflowCalculator {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun buildCashflowByRange(
        sales: List<SaleRecord>,
        expenses: List<ExpenseEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): Map<TimeRange, List<ChartPoint>> {
        return mapOf(
            TimeRange.TODAY to buildTodaySeries(sales, expenses, nowMillis),
            TimeRange.WEEK to buildWeekSeries(sales, expenses, nowMillis),
            TimeRange.MONTH to buildMonthSeries(sales, expenses, nowMillis)
        )
    }

    fun isInRange(timestampMillis: Long, range: TimeRange, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val startOfToday = startOfDay(nowMillis)
        return when (range) {
            TimeRange.TODAY -> timestampMillis >= startOfToday
            TimeRange.WEEK -> timestampMillis >= startOfToday - (6 * DAY_MS)
            TimeRange.MONTH -> timestampMillis >= startOfToday - (29 * DAY_MS)
        }
    }

    private fun buildTodaySeries(
        sales: List<SaleRecord>,
        expenses: List<ExpenseEntry>,
        nowMillis: Long
    ): List<ChartPoint> {
        val start = startOfDay(nowMillis)
        val todaySales = sales.filter { it.timestampMillis >= start }
        val todayExpenses = expenses.filter { it.timestampMillis >= start }
        if (todaySales.isEmpty() && todayExpenses.isEmpty()) return emptyList()

        val hourFormat = SimpleDateFormat("ha", Locale.US)
        val revenueByHour = mutableMapOf<Int, Double>()
        val expenseByHour = mutableMapOf<Int, Double>()
        val cal = Calendar.getInstance()

        todaySales.forEach {
            cal.timeInMillis = it.timestampMillis
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            revenueByHour[hour] = (revenueByHour[hour] ?: 0.0) + it.totalPkr
        }
        todayExpenses.forEach {
            cal.timeInMillis = it.timestampMillis
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            expenseByHour[hour] = (expenseByHour[hour] ?: 0.0) + it.amountPkr
        }

        val hours = (revenueByHour.keys + expenseByHour.keys).sorted()
        return hours.map { hour ->
            cal.timeInMillis = start
            cal.set(Calendar.HOUR_OF_DAY, hour)
            ChartPoint(
                label = hourFormat.format(Date(cal.timeInMillis)),
                revenuePkr = revenueByHour[hour] ?: 0.0,
                expensePkr = expenseByHour[hour] ?: 0.0
            )
        }
    }

    private fun buildWeekSeries(
        sales: List<SaleRecord>,
        expenses: List<ExpenseEntry>,
        nowMillis: Long
    ): List<ChartPoint> {
        val startOfToday = startOfDay(nowMillis)
        val weekStart = startOfToday - (6 * DAY_MS)
        val weekSales = sales.filter { it.timestampMillis >= weekStart }
        val weekExpenses = expenses.filter { it.timestampMillis >= weekStart }
        if (weekSales.isEmpty() && weekExpenses.isEmpty()) return emptyList()

        val dayFormat = SimpleDateFormat("EEE", Locale.US)
        return (6 downTo 0).map { daysAgo ->
            val dayStart = startOfToday - (daysAgo * DAY_MS)
            val dayEnd = dayStart + DAY_MS
            val rev = weekSales.filter { it.timestampMillis in dayStart until dayEnd }.sumOf { it.totalPkr }
            val exp = weekExpenses.filter { it.timestampMillis in dayStart until dayEnd }.sumOf { it.amountPkr }
            ChartPoint(
                label = dayFormat.format(Date(dayStart)),
                revenuePkr = rev,
                expensePkr = exp
            )
        }
    }

    private fun buildMonthSeries(
        sales: List<SaleRecord>,
        expenses: List<ExpenseEntry>,
        nowMillis: Long
    ): List<ChartPoint> {
        val startOfToday = startOfDay(nowMillis)
        val monthStart = startOfToday - (29 * DAY_MS)
        val monthSales = sales.filter { it.timestampMillis >= monthStart }
        val monthExpenses = expenses.filter { it.timestampMillis >= monthStart }
        if (monthSales.isEmpty() && monthExpenses.isEmpty()) return emptyList()

        // Group into 4 rolling weekly segments covering the last 30 days
        return (0 until 4).map { idx ->
            val segEnd = startOfToday + DAY_MS - ((3 - idx) * 7L * DAY_MS)
            val segStart = if (idx == 0) monthStart else segEnd - (7L * DAY_MS)
            val rev = monthSales.filter { it.timestampMillis in segStart until segEnd }.sumOf { it.totalPkr }
            val exp = monthExpenses.filter { it.timestampMillis in segStart until segEnd }.sumOf { it.amountPkr }
            ChartPoint(
                label = "W${idx + 1}",
                revenuePkr = rev,
                expensePkr = exp
            )
        }
    }

    fun formatTimestampShort(timestampMillis: Long): String {
        val startToday = startOfDay(System.currentTimeMillis())
        return if (timestampMillis >= startToday) {
            SimpleDateFormat("hh:mm a", Locale.US).format(Date(timestampMillis))
        } else {
            SimpleDateFormat("d MMM", Locale.US).format(Date(timestampMillis))
        }
    }

    fun formatDateLabel(timestampMillis: Long): String {
        return SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(timestampMillis))
    }

    private fun startOfDay(timeMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timeMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
