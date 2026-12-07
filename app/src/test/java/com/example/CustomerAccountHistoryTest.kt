package com.example

import com.example.model.Customer
import com.example.model.GroupedSaleBill
import com.example.model.PaymentEntry
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.SaleEntry
import com.example.ui.ledger.CustomerBillDisplayStatus
import com.example.ui.ledger.buildCustomerAccountHistory
import com.example.ui.ledger.formatCustomerBillPaymentCaption
import com.example.ui.ledger.formatCustomerBillProductSummary
import com.example.ui.ledger.groupItemsByMonthHeader
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale

class CustomerAccountHistoryTest {

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(year, monthZeroBased, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun makeSale(
        id: String,
        billNumber: String,
        date: Long,
        total: String,
        paid: String,
        udhari: String,
        status: PaymentStatus,
        mode: String = "CASH"
    ): SaleEntry = SaleEntry(
        id = id,
        customerId = "c_rahul",
        productId = "p1",
        quantityKg = BigDecimal("50"),
        pricePerKgAtSale = BigDecimal("30"),
        costPerKgAtSale = BigDecimal("25"),
        totalSalePrice = BigDecimal(total),
        paidAmount = BigDecimal(paid),
        udhariAmount = BigDecimal(udhari),
        paymentStatus = status,
        soldByUserId = "u1",
        billNumber = billNumber,
        paymentMode = mode,
        date = date
    )

    @Test
    fun rahulWorkedExample_fifoBillsAndRepaymentsMatchMockups() {
        val rahul = Customer(
            id = "c_rahul",
            name = "Rahul",
            fatherName = "Ramesh",
            village = "Gohra",
            phone = "9999454545",
            creditLimit = BigDecimal("10000"),
            totalUdhari = BigDecimal("515")
        )

        val octBill = GroupedSaleBill(
            primarySale = makeSale(
                id = "s_0951",
                billNumber = "0951",
                date = dateMillis(2026, Calendar.OCTOBER, 24, 18, 40),
                total = "1260",
                paid = "1260",
                udhari = "0",
                status = PaymentStatus.PAID
            ),
            items = listOf(
                makeSale(
                    id = "s_0951",
                    billNumber = "0951",
                    date = dateMillis(2026, Calendar.OCTOBER, 24, 18, 40),
                    total = "1260",
                    paid = "1260",
                    udhari = "0",
                    status = PaymentStatus.PAID
                )
            ),
            billNumber = "0951"
        )

        val novClearedSale1 = makeSale(
            id = "s_0987_a",
            billNumber = "0987",
            date = dateMillis(2026, Calendar.NOVEMBER, 2, 11, 5),
            total = "840",
            paid = "140",
            udhari = "700",
            status = PaymentStatus.PARTIAL
        )
        val novClearedBill = GroupedSaleBill(
            primarySale = novClearedSale1,
            items = listOf(novClearedSale1),
            billNumber = "0987"
        )

        val novOpenSale1 = makeSale(
            id = "s_1002_a",
            billNumber = "1002",
            date = dateMillis(2026, Calendar.NOVEMBER, 19, 16, 26),
            total = "1515",
            paid = "1000",
            udhari = "515",
            status = PaymentStatus.PARTIAL
        )
        val novOpenBill = GroupedSaleBill(
            primarySale = novOpenSale1,
            items = listOf(novOpenSale1),
            billNumber = "1002"
        )

        val payments = listOf(
            PaymentEntry(
                id = "pay_1",
                customerId = "c_rahul",
                amount = BigDecimal("500"),
                paymentMode = "CASH",
                note = "[Cash] Paid at shop",
                collectedByUserId = "u1",
                date = dateMillis(2026, Calendar.NOVEMBER, 8, 11, 20)
            ),
            PaymentEntry(
                id = "pay_2",
                customerId = "c_rahul",
                amount = BigDecimal("200"),
                paymentMode = "UPI",
                note = "[UPI] Paid at shop",
                collectedByUserId = "u1",
                date = dateMillis(2026, Calendar.NOVEMBER, 12, 17, 10)
            )
        )

        val snapshot = buildCustomerAccountHistory(
            customer = rahul,
            groupedBills = listOf(novOpenBill, novClearedBill, octBill),
            payments = payments,
            billNoMap = emptyMap(),
            isCustomerOverdue = false,
            locale = Locale.US
        )

        // Summary strip: Billed ₹3,615 | Received ₹3,100 | Due ₹515
        assertEquals(0, BigDecimal("3615").compareTo(snapshot.billsSummary.totalBilled))
        assertEquals(0, BigDecimal("3100").compareTo(snapshot.billsSummary.totalReceived))
        assertEquals(0, BigDecimal("515").compareTo(snapshot.billsSummary.totalDue))
        assertEquals(3, snapshot.billsSummary.allCount)
        assertEquals(1, snapshot.billsSummary.udhariCount)
        assertEquals(2, snapshot.billsSummary.paidCount)

        // Bill #1002 (newest): Udhari ₹515, Paid ₹1,000 · Cash
        val bill1002 = snapshot.billsDesc[0]
        assertEquals("1002", bill1002.shortBillNo)
        assertEquals(CustomerBillDisplayStatus.UDHARI, bill1002.displayStatus)
        assertEquals(0, BigDecimal("515").compareTo(bill1002.remainingDue))
        assertEquals("Paid ₹1,000 · Cash", formatCustomerBillPaymentCaption(bill1002))

        // Bill #0987: Cleared later (Paid ₹140 · ₹700 collected later)
        val bill0987 = snapshot.billsDesc[1]
        assertEquals("0987", bill0987.shortBillNo)
        assertEquals(CustomerBillDisplayStatus.CLEARED_LATER, bill0987.displayStatus)
        assertEquals(0, BigDecimal("700").compareTo(bill0987.collectedLater))
        assertEquals(0, BigDecimal.ZERO.compareTo(bill0987.remainingDue))
        assertEquals("Paid ₹140 · ₹700 collected later", formatCustomerBillPaymentCaption(bill0987))

        // Bill #0951: Paid upfront
        val bill0951 = snapshot.billsDesc[2]
        assertEquals("0951", bill0951.shortBillNo)
        assertEquals(CustomerBillDisplayStatus.PAID_UPFRONT, bill0951.displayStatus)
        assertEquals("Paid ₹1,260 · Cash", formatCustomerBillPaymentCaption(bill0951))

        // Month grouping for bills: November 2026 (2 bills), October 2026 (1 bill)
        val billSections = groupItemsByMonthHeader(snapshot.billsDesc) { it.monthHeader }
        assertEquals(listOf("November 2026", "October 2026"), billSections.map { it.monthHeader })
        assertEquals(2, billSections[0].items.size)
        assertEquals(1, billSections[1].items.size)

        // Repayments: ₹700 total across 2 payments, both applied to Bill #0987
        assertEquals(0, BigDecimal("700").compareTo(snapshot.totalRepaymentsReceived))
        assertEquals(2, snapshot.repaymentsDesc.size)
        assertEquals("UPI", snapshot.repaymentsDesc[0].modeLabel)
        assertEquals("Applied to Bill #0987", snapshot.repaymentsDesc[0].appliedToLabel)
        assertEquals("Cash", snapshot.repaymentsDesc[1].modeLabel)
        assertEquals("Applied to Bill #0987", snapshot.repaymentsDesc[1].appliedToLabel)
    }

    @Test
    fun overdueFlagAndProductSummaryPlurals_behaveCorrectly() {
        val sale1 = makeSale(
            id = "s1",
            billNumber = "1002",
            date = dateMillis(2026, Calendar.NOVEMBER, 19, 16, 26),
            total = "1000",
            paid = "500",
            udhari = "500",
            status = PaymentStatus.PARTIAL
        )
        val sale2 = sale1.copy(id = "s2", totalSalePrice = BigDecimal("515"), paidAmount = BigDecimal("500"), udhariAmount = BigDecimal("15"))
        val twoItemBill = GroupedSaleBill(primarySale = sale1, items = listOf(sale1, sale2), billNumber = "1002")
        val threeItemBill = GroupedSaleBill(primarySale = sale1, items = listOf(sale1, sale2, sale2.copy(id = "s3")), billNumber = "0987")
        val oneItemBill = GroupedSaleBill(primarySale = sale1, items = listOf(sale1), billNumber = "0951")

        val prod = Product(
            id = "p1",
            feedName = "Binola Khal / Cottonseed (50kg)",
            averagePurchaseCostPerKg = BigDecimal("30"),
            sellingPricePerKg = BigDecimal("35"),
            currentStockKg = BigDecimal("500")
        )
        assertEquals("Binola Khal / Cottonseed (50kg) + 1 item", formatCustomerBillProductSummary(twoItemBill, prod))
        assertEquals("Binola Khal / Cottonseed (50kg) + 2 items", formatCustomerBillProductSummary(threeItemBill, prod))
        assertEquals("Binola Khal / Cottonseed (50kg)", formatCustomerBillProductSummary(oneItemBill, prod))

        val customer = Customer(id = "c_rahul", name = "Rahul", totalUdhari = BigDecimal("515"))
        val overdueSnapshot = buildCustomerAccountHistory(
            customer = customer,
            groupedBills = listOf(twoItemBill),
            payments = emptyList(),
            billNoMap = emptyMap(),
            isCustomerOverdue = true,
            locale = Locale.US
        )
        assertEquals(CustomerBillDisplayStatus.OVERDUE, overdueSnapshot.billsDesc.first().displayStatus)
    }
}
