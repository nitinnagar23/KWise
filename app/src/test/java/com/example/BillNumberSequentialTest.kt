package com.example

import com.example.model.Customer
import com.example.model.PaymentStatus
import com.example.model.SaleEntry
import com.example.model.buildConsolidatedBillNoMap
import com.example.model.computeNextSequentialBillNumber
import com.example.model.groupSalesIntoBills
import com.example.reports.ReportDateRange
import com.example.reports.ReportsDataEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class BillNumberSequentialTest {

    private fun makeSale(
        id: String,
        customerId: String = "c1",
        date: Long,
        billNumber: String = "",
        total: String = "500",
        isDeleted: Boolean = false
    ): SaleEntry {
        val amt = BigDecimal(total)
        return SaleEntry(
            id = id,
            date = date,
            customerId = customerId,
            productId = "p1",
            quantityKg = BigDecimal("25"),
            pricePerKgAtSale = BigDecimal("20"),
            costPerKgAtSale = BigDecimal("18"),
            totalSalePrice = amt,
            paidAmount = amt,
            udhariAmount = BigDecimal.ZERO,
            paymentStatus = PaymentStatus.PAID,
            soldByUserId = "u1",
            billNumber = billNumber,
            isDeleted = isDeleted
        )
    }

    @Test
    fun freshStore_startsAt1001_andAdvancesMonotonicallyAcrossDays() {
        val day1 = 1_700_000_000_000L
        val day2 = day1 + 86_400_000L
        val sales = mutableListOf<SaleEntry>()
        var counter: Int? = null

        // Day 1: 3 bills -> 1001, 1002, 1003
        for (i in 1..3) {
            val next = computeNextSequentialBillNumber(sales, counter)
            assertEquals(1000 + i, next)
            sales.add(makeSale(id = "d1_$i", date = day1 + i * 60_000L, billNumber = next.toString()))
            counter = next + 1
        }

        // Day 2: must continue at 1004, never reset to 1001
        val day2First = computeNextSequentialBillNumber(sales, counter)
        assertEquals(1004, day2First)
        sales.add(makeSale(id = "d2_1", date = day2 + 60_000L, billNumber = day2First.toString()))

        val day2Second = computeNextSequentialBillNumber(sales, day2First + 1)
        assertEquals(1005, day2Second)
    }

    @Test
    fun staleSettingsCounter1001_reconcilesAgainstSyncedOrExistingSales() {
        val day1 = 1_700_000_000_000L
        val sales = listOf(
            makeSale(id = "s1", date = day1, billNumber = "1001"),
            makeSale(id = "s2", date = day1 + 60_000L, billNumber = "1047")
        )

        // Simulates a freshly paired device or reset AppSettings where nextBillNumber is still 1001
        val next = computeNextSequentialBillNumber(sales, storedNextBillNumber = 1001)
        assertEquals(1048, next)
    }

    @Test
    fun softDeletedBillNumber_isNeverReused() {
        val day1 = 1_700_000_000_000L
        val sales = listOf(
            makeSale(id = "s1", date = day1, billNumber = "1001"),
            makeSale(id = "s2", date = day1 + 60_000L, billNumber = "1005", isDeleted = true)
        )

        val next = computeNextSequentialBillNumber(sales, storedNextBillNumber = 1001)
        assertEquals(1006, next)
    }

    @Test
    fun priorCollidingDays_advanceStrictlyPastBothMaxNumberAndDistinctBillCount() {
        val day1 = 1_700_000_000_000L
        val day2 = day1 + 86_400_000L
        // Two different days previously generated colliding #1001..#1003 (6 distinct bills total)
        val sales = listOf(
            makeSale(id = "d1_1", date = day1 + 10_000L, billNumber = "1001"),
            makeSale(id = "d1_2", date = day1 + 20_000L, billNumber = "1002"),
            makeSale(id = "d1_3", date = day1 + 30_000L, billNumber = "1003"),
            makeSale(id = "d2_1", date = day2 + 10_000L, billNumber = "1001"),
            makeSale(id = "d2_2", date = day2 + 20_000L, billNumber = "1002"),
            makeSale(id = "d2_3", date = day2 + 30_000L, billNumber = "1003")
        )

        val next = computeNextSequentialBillNumber(sales, storedNextBillNumber = 1004)
        assertEquals(1007, next)
    }

    @Test
    fun legacyBlankBillNumbers_doNotResetTo1001InTodayFilterOrDateFilteredReports() {
        val day1 = 1_700_000_000_000L
        val day2 = day1 + 86_400_000L
        val customer = Customer(id = "c1", name = "Customer A", village = "Village A")

        val allSales = listOf(
            makeSale(id = "d1_1", customerId = "c1", date = day1 + 10_000L, billNumber = ""),
            makeSale(id = "d1_2", customerId = "c1", date = day1 + 20_000L, billNumber = ""),
            makeSale(id = "d2_1", customerId = "c1", date = day2 + 10_000L, billNumber = ""),
            makeSale(id = "d2_2", customerId = "c1", date = day2 + 20_000L, billNumber = "")
        )

        // Next allocated bill must be 1005 (past all 4 legacy blank bills)
        assertEquals(1005, computeNextSequentialBillNumber(allSales, storedNextBillNumber = 1001))

        // Global map assigns 1001, 1002 on Day 1 and 1003, 1004 on Day 2
        val globalMap = buildConsolidatedBillNoMap(allSales)
        assertEquals("1001", globalMap["d1_1"])
        assertEquals("1002", globalMap["d1_2"])
        assertEquals("1003", globalMap["d2_1"])
        assertEquals("1004", globalMap["d2_2"])

        // HomeScreen's Today's Sales pattern (group globally, then filter to today) preserves 1003 & 1004
        val todayBills = groupSalesIntoBills(allSales, descending = true).filter { it.date >= day2 }
        assertEquals(listOf("1004", "1003"), todayBills.map { it.billNumber })

        // ReportsDataEngine Sales Report filtered strictly to Day 2 must show #1003 and #1004, NOT #1001/#1002
        val day2Range = ReportDateRange(
            fromStartMillis = day2,
            toEndMillis = day2 + 86_399_999L,
            displayText = "Day 2",
            fileTag = "day2"
        )
        val report = ReportsDataEngine.buildSalesReport(
            allSales = allSales,
            customersById = mapOf("c1" to customer),
            range = day2Range
        )
        assertEquals(2, report.rows.size)
        assertEquals(listOf("1004", "1003"), report.rows.map { it.billNumber })

        // Customer Statement filtered strictly to Day 2 must also reference #1003 and #1004
        val statement = ReportsDataEngine.buildCustomerStatement(
            customer = customer,
            allSales = allSales,
            allPayments = emptyList(),
            range = day2Range
        )
        assertTrue(statement.rows.any { it.details.contains("#1003") })
        assertTrue(statement.rows.any { it.details.contains("#1004") })
        assertTrue(statement.rows.none { it.details.contains("#1001") })
    }
}
