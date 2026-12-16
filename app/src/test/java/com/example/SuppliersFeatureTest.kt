package com.example

import android.os.Build
import com.example.model.Product
import com.example.model.PurchaseInvoice
import com.example.model.PurchaseInvoiceItem
import com.example.model.SupplierPayment
import com.example.purchases.OtherChargeDraft
import com.example.purchases.PurchasePaymentMode
import com.example.purchases.SuppliersLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SuppliersFeatureTest {

    private val baseDayMillis = 1_735_689_600_000L // 2025-01-01T00:00:00Z

    private fun makeInvoice(
        id: String,
        dateOffsetDays: Int,
        total: String,
        paid: String = "0",
        items: List<PurchaseInvoiceItem> = emptyList(),
        isDeleted: Boolean = false
    ): PurchaseInvoice {
        val totalBd = BigDecimal(total)
        val paidBd = BigDecimal(paid)
        return PurchaseInvoice(
            id = id,
            invoiceNumber = "PUR-$id",
            date = baseDayMillis + dateOffsetDays * SuppliersLogic.DAY_MS,
            wholesalerName = "Sharma Mill",
            itemsJson = PurchaseInvoice.serializeItems(items),
            goodsSubtotal = totalBd,
            totalInvoiceCost = totalBd,
            paidAmount = paidBd,
            balanceAmount = totalBd.subtract(paidBd).max(BigDecimal.ZERO),
            isDeleted = isDeleted
        )
    }

    private fun makePayment(
        id: String,
        dateOffsetDays: Int,
        amount: String,
        mode: String = "CASH",
        isDeleted: Boolean = false
    ): SupplierPayment {
        return SupplierPayment(
            id = id,
            date = baseDayMillis + dateOffsetDays * SuppliersLogic.DAY_MS,
            wholesalerName = "Sharma Mill",
            amount = BigDecimal(amount),
            paymentMode = mode,
            isDeleted = isDeleted
        )
    }

    @Test
    fun dueDateCalculation_respectsCashOnlyAndCreditPeriodDays() {
        val billDate = baseDayMillis
        assertEquals(billDate, SuppliersLogic.computeBillDueDateMillis(billDate, 0))
        assertEquals(billDate, SuppliersLogic.computeBillDueDateMillis(billDate, -5))
        assertEquals(billDate + 15 * SuppliersLogic.DAY_MS, SuppliersLogic.computeBillDueDateMillis(billDate, 15))
        assertEquals("Cash only", SuppliersLogic.formatCreditPeriodLabel(0))
        assertEquals("15 days credit", SuppliersLogic.formatCreditPeriodLabel(15))
        assertEquals("Jaipur · 15 days credit", SuppliersLogic.formatSupplierListMetaLine("Jaipur", 15))
        assertEquals("Cash only", SuppliersLogic.formatSupplierListMetaLine("   ", 0))
    }

    @Test
    fun oldestFirstSettlement_settlesOpeningBalanceThenEarliestBill_partPaidStaysOnTop() {
        val inv1 = makeInvoice(id = "1", dateOffsetDays = 0, total = "10000")
        val inv2 = makeInvoice(id = "2", dateOffsetDays = 5, total = "8000")
        val pay1 = makePayment(id = "p1", dateOffsetDays = 6, amount = "7000")

        // Opening balance 2,000 + inv1 10,000 + inv2 8,000 = 20,000; payment 7,000 settles 2,000 opening + 5,000 of inv1
        val unpaid = SuppliersLogic.computeUnpaidInvoiceBalances(
            openingBalance = BigDecimal("2000"),
            invoices = listOf(inv2, inv1), // deliberately unsorted
            payments = listOf(pay1)
        )

        assertEquals(2, unpaid.size)
        // Part-paid inv1 remains first with 5,000 left; inv2 has full 8,000 left
        assertEquals(listOf("1", "2"), unpaid.keys.toList())
        assertEquals(0, BigDecimal("5000").compareTo(unpaid["1"]))
        assertEquals(0, BigDecimal("8000").compareTo(unpaid["2"]))
    }

    @Test
    fun supplierDueInfo_handlesOverdue_dueToday_upcoming_clear_andAdvance() {
        val inv1 = makeInvoice(id = "1", dateOffsetDays = 0, total = "12000")
        // 15-day credit -> due on day 15. Check on day 19 -> overdue 4 days
        val overdueInfo = SuppliersLogic.computeSupplierDueInfo(
            wholesalerName = "Sharma Mill",
            openingBalance = BigDecimal.ZERO,
            invoices = listOf(inv1),
            payments = emptyList(),
            creditPeriodDays = 15,
            nowMillis = baseDayMillis + 19 * SuppliersLogic.DAY_MS
        )
        assertTrue(overdueInfo.isOverdue)
        assertEquals(4, overdueInfo.overdueDays)
        assertEquals("Overdue 4 days", overdueInfo.dueStatusLabel)
        assertEquals(0, BigDecimal("12000").compareTo(overdueInfo.amountOwed))

        // Check on exact day 15 -> Due today
        val todayInfo = SuppliersLogic.computeSupplierDueInfo(
            wholesalerName = "Sharma Mill",
            openingBalance = BigDecimal.ZERO,
            invoices = listOf(inv1),
            payments = emptyList(),
            creditPeriodDays = 15,
            nowMillis = baseDayMillis + 15 * SuppliersLogic.DAY_MS
        )
        assertFalse(todayInfo.isOverdue)
        assertEquals("Due today", todayInfo.dueStatusLabel)

        // Overpayment -> Advance
        val advanceInfo = SuppliersLogic.computeSupplierDueInfo(
            wholesalerName = "Sharma Mill",
            openingBalance = BigDecimal.ZERO,
            invoices = listOf(inv1),
            payments = listOf(makePayment("p1", 1, "15000")),
            creditPeriodDays = 15,
            nowMillis = baseDayMillis + 19 * SuppliersLogic.DAY_MS
        )
        assertFalse(advanceInfo.isOverdue)
        assertEquals(0, BigDecimal.ZERO.compareTo(advanceInfo.amountOwed))
        assertEquals(0, BigDecimal("3000").compareTo(advanceInfo.advanceAmount))
        assertTrue(advanceInfo.dueStatusLabel.startsWith("Advance"))

        // Exact payment -> Clear
        val clearInfo = SuppliersLogic.computeSupplierDueInfo(
            wholesalerName = "Sharma Mill",
            openingBalance = BigDecimal.ZERO,
            invoices = listOf(inv1),
            payments = listOf(makePayment("p2", 1, "12000")),
            creditPeriodDays = 15,
            nowMillis = baseDayMillis + 19 * SuppliersLogic.DAY_MS
        )
        assertEquals("Clear", clearInfo.dueStatusLabel)
        assertNull(clearInfo.nextDueMillis)
    }

    @Test
    fun sortDueSoonSuppliers_overdueFirstMostOverdueOnTop_cappedAt3_andExcludesClear() {
        val now = baseDayMillis + 20 * SuppliersLogic.DAY_MS
        val overdue5 = SuppliersLogic.computeSupplierDueInfo(
            "Overdue Five", BigDecimal.ZERO, listOf(makeInvoice("a", 0, "5000")), emptyList(), 15, now
        )
        val overdue10 = SuppliersLogic.computeSupplierDueInfo(
            "Overdue Ten", BigDecimal.ZERO, listOf(makeInvoice("b", 0, "3000")), emptyList(), 10, now
        )
        val dueIn2 = SuppliersLogic.computeSupplierDueInfo(
            "Soon Two", BigDecimal.ZERO, listOf(makeInvoice("c", 7, "9000")), emptyList(), 15, now
        )
        val dueIn8 = SuppliersLogic.computeSupplierDueInfo(
            "Soon Eight", BigDecimal.ZERO, listOf(makeInvoice("d", 13, "9000")), emptyList(), 15, now
        )
        val clear = SuppliersLogic.computeSupplierDueInfo(
            "All Clear", BigDecimal.ZERO, listOf(makeInvoice("e", 0, "4000", paid = "4000")), emptyList(), 15, now
        )

        val sorted = SuppliersLogic.sortDueSoonSuppliers(listOf(dueIn8, clear, overdue5, dueIn2, overdue10))
        assertEquals(3, sorted.size)
        assertEquals(listOf("Overdue Ten", "Overdue Five", "Soon Two"), sorted.map { it.wholesalerName })

        assertTrue(SuppliersLogic.sortDueSoonSuppliers(listOf(clear)).isEmpty())
    }

    @Test
    fun purchaseBillTotals_unpaidZeroesPaidNow_andClampsOverpaymentToBillTotal() {
        val unpaid = SuppliersLogic.computePurchaseBillTotals(
            itemsSubtotal = BigDecimal("10000"),
            loadCharge = BigDecimal("200"),
            unloadCharge = BigDecimal("150"),
            otherCharges = listOf(BigDecimal("500"), BigDecimal("150")),
            rawPaidNow = BigDecimal("5000"),
            paymentMode = PurchasePaymentMode.UNPAID
        )
        assertEquals(0, BigDecimal("1000").compareTo(unpaid.chargesTotal))
        assertEquals(0, BigDecimal("11000").compareTo(unpaid.billTotal))
        assertEquals(0, BigDecimal.ZERO.compareTo(unpaid.paidNow))
        assertEquals(0, BigDecimal("11000").compareTo(unpaid.addedToKhata))

        val clampedCash = SuppliersLogic.computePurchaseBillTotals(
            itemsSubtotal = BigDecimal("10000"),
            loadCharge = BigDecimal("200"),
            unloadCharge = BigDecimal.ZERO,
            otherCharges = emptyList(),
            rawPaidNow = BigDecimal("15000"),
            paymentMode = PurchasePaymentMode.CASH
        )
        assertEquals(0, BigDecimal("10200").compareTo(clampedCash.paidNow))
        assertEquals(0, BigDecimal.ZERO.compareTo(clampedCash.addedToKhata))

        val partialUpi = SuppliersLogic.computePurchaseBillTotals(
            itemsSubtotal = BigDecimal("10000"),
            loadCharge = BigDecimal.ZERO,
            unloadCharge = BigDecimal.ZERO,
            otherCharges = listOf(BigDecimal("500")),
            rawPaidNow = BigDecimal("4000"),
            paymentMode = PurchasePaymentMode.UPI
        )
        assertEquals(0, BigDecimal("4000").compareTo(partialUpi.paidNow))
        assertEquals(0, BigDecimal("6500").compareTo(partialUpi.addedToKhata))
    }

    @Test
    fun allocateOldestFirst_andAllocateChosenBills_enforceUnpaidCap() {
        val inv1 = makeInvoice("1", 0, "6000")
        val inv2 = makeInvoice("2", 5, "9000")
        val unpaid = listOf(inv2 to BigDecimal("9000"), inv1 to BigDecimal("6000"))

        val oldestAlloc = SuppliersLogic.allocateOldestFirst(unpaid, BigDecimal("8000"), 15)
        assertEquals(listOf("1", "2"), oldestAlloc.map { it.invoiceId })
        assertEquals(0, BigDecimal("6000").compareTo(oldestAlloc[0].allocatedAmount))
        assertEquals(0, BigDecimal.ZERO.compareTo(oldestAlloc[0].remainingAfter))
        assertEquals(0, BigDecimal("2000").compareTo(oldestAlloc[1].allocatedAmount))
        assertEquals(0, BigDecimal("7000").compareTo(oldestAlloc[1].remainingAfter))

        val chosenAlloc = SuppliersLogic.allocateChosenBills(
            unpaidBills = unpaid,
            chosenAmountsByInvoiceId = mapOf("1" to BigDecimal("99999"), "2" to BigDecimal("3500")),
            creditPeriodDays = 15
        )
        assertEquals(0, BigDecimal("6000").compareTo(chosenAlloc[0].allocatedAmount))
        assertEquals(0, BigDecimal("3500").compareTo(chosenAlloc[1].allocatedAmount))
        assertEquals(0, BigDecimal("5500").compareTo(chosenAlloc[1].remainingAfter))
    }

    @Test
    fun paySupplierOutcome_handlesPartial_fullClear_andAdvanceOverpayment() {
        val partial = SuppliersLogic.computePaySupplierOutcome(BigDecimal("10000"), BigDecimal("4000"))
        assertFalse(partial.isClear)
        assertFalse(partial.isAdvance)
        assertEquals(0, BigDecimal("6000").compareTo(partial.stillOwed))

        val full = SuppliersLogic.computePaySupplierOutcome(BigDecimal("10000"), BigDecimal("10000"))
        assertTrue(full.isClear)
        assertFalse(full.isAdvance)
        assertEquals(0, BigDecimal.ZERO.compareTo(full.stillOwed))

        val advance = SuppliersLogic.computePaySupplierOutcome(BigDecimal("10000"), BigDecimal("12500"))
        assertFalse(advance.isClear)
        assertTrue(advance.isAdvance)
        assertEquals(0, BigDecimal.ZERO.compareTo(advance.stillOwed))
        assertEquals(0, BigDecimal("2500").compareTo(advance.advanceAmount))
    }

    @Test
    fun gstinValidation_allowsBlank_validates15CharIndianFormatOnlyWhenEntered() {
        assertTrue(SuppliersLogic.validateGstin(""))
        assertTrue(SuppliersLogic.validateGstin("   "))
        assertTrue(SuppliersLogic.validateGstin("08AABCU9603R1ZM"))
        assertTrue(SuppliersLogic.validateGstin("27aapfu0939f1zv"))
        assertFalse(SuppliersLogic.validateGstin("08AABCU9603R1Z")) // 14 chars
        assertFalse(SuppliersLogic.validateGstin("INVALIDGSTIN123"))
        assertFalse(SuppliersLogic.validateGstin("08AABCU9603R1ZM9")) // 16 chars
    }

    @Test
    fun supplierDeletionGuard_blocksWhenBillsOrBalanceExist() {
        val hasBills = SuppliersLogic.canDeleteSupplier(invoiceCount = 1, balanceSigned = BigDecimal.ZERO)
        assertFalse(hasBills.canDelete)
        assertNotNull(hasBills.reason)

        val hasOwed = SuppliersLogic.canDeleteSupplier(invoiceCount = 0, balanceSigned = BigDecimal("500"))
        assertFalse(hasOwed.canDelete)

        val hasAdvance = SuppliersLogic.canDeleteSupplier(invoiceCount = 0, balanceSigned = BigDecimal("-500"))
        assertFalse(hasAdvance.canDelete)

        val clean = SuppliersLogic.canDeleteSupplier(invoiceCount = 0, balanceSigned = BigDecimal.ZERO)
        assertTrue(clean.canDelete)
        assertNull(clean.reason)
    }

    @Test
    fun itemPicker_matchesEnglishAndHindi_andPrioritizesSupplierItemsFirst() {
        val p1 = Product(id = "1", feedName = "Chokar", kgPerBag = BigDecimal("50"))
        val p2 = Product(id = "2", feedName = "बाजरा दाना", kgPerBag = BigDecimal("50"))
        val p3 = Product(id = "3", feedName = "Mustard Khal", kgPerBag = BigDecimal("50"))
        val p4 = Product(id = "4", feedName = "Deleted Feed", isDeleted = true)

        val defaultOrder = SuppliersLogic.filterAndSortItemsForPicker(
            products = listOf(p1, p2, p3, p4),
            suppliedItemNames = listOf("Mustard Khal"),
            query = ""
        )
        assertEquals(3, defaultOrder.size)
        assertEquals("Mustard Khal", defaultOrder.first().feedName)

        // English transliteration query matches Hindi item
        val bajraMatches = SuppliersLogic.filterAndSortItemsForPicker(
            products = listOf(p1, p2, p3),
            suppliedItemNames = emptyList(),
            query = "bajra"
        )
        assertEquals(listOf("बाजरा दाना"), bajraMatches.map { it.feedName })

        // Hindi query matches English item
        val sarsonMatches = SuppliersLogic.filterAndSortItemsForPicker(
            products = listOf(p1, p2, p3),
            suppliedItemNames = emptyList(),
            query = "सरसों"
        )
        assertEquals(listOf("Mustard Khal"), sarsonMatches.map { it.feedName })

        // Duplicate name warning (case-insensitive & trimmed)
        assertTrue(SuppliersLogic.hasDuplicateProductName(listOf(p1, p2, p3, p4), "  chokar "))
        assertFalse(SuppliersLogic.hasDuplicateProductName(listOf(p1, p2, p3, p4), "Deleted Feed"))
    }

    @Test
    fun soldStockConflict_quickPayAmounts_plurals_andEnglishOnlyChargeNote() {
        val item = PurchaseInvoiceItem(
            productId = "p1",
            feedName = "Mustard Khal",
            bags = 10,
            totalKg = BigDecimal("500"),
            ratePerKg = BigDecimal("32"),
            itemCost = BigDecimal("16000")
        )
        val inv = makeInvoice(id = "inv1", dateOffsetDays = 0, total = "16000", items = listOf(item))
        val fullStock = mapOf("p1" to Product(id = "p1", feedName = "Mustard Khal", currentStockKg = BigDecimal("500")))
        val soldSome = mapOf("p1" to Product(id = "p1", feedName = "Mustard Khal", currentStockKg = BigDecimal("350")))

        assertFalse(SuppliersLogic.hasSoldStockConflict(inv, fullStock))
        assertTrue(SuppliersLogic.hasSoldStockConflict(inv, soldSome))

        val quickAmounts = SuppliersLogic.buildQuickPayAmounts(
            owedAmount = BigDecimal("25000"),
            recentPaymentAmounts = listOf(BigDecimal("10000"), BigDecimal("10000"), BigDecimal("7500"))
        )
        assertEquals(3, quickAmounts.size)
        assertTrue(quickAmounts[0].first.startsWith("Full"))
        assertEquals(0, BigDecimal("25000").compareTo(quickAmounts[0].second))
        assertEquals(0, BigDecimal("10000").compareTo(quickAmounts[1].second))
        assertEquals(0, BigDecimal("7500").compareTo(quickAmounts[2].second))

        assertEquals("1 bill", SuppliersLogic.formatCountPlural(1, "bill", "bills"))
        assertEquals("3 bills", SuppliersLogic.formatCountPlural(3, "bill", "bills"))
        assertEquals("1 supplier", SuppliersLogic.formatCountPlural(1, "supplier", "suppliers"))
        assertEquals("0 suppliers", SuppliersLogic.formatCountPlural(0, "supplier", "suppliers"))

        val note = SuppliersLogic.buildPurchaseChargesNote(
            paymentMode = PurchasePaymentMode.UPI,
            otherCharges = listOf(OtherChargeDraft("c1", "Transport", "450"))
        )
        assertTrue(note.contains("Paid via UPI"))
        assertTrue(note.contains("Other charges: Transport"))
        assertFalse(note.contains("Ladhan", ignoreCase = true))
        assertFalse(note.contains("Ladaan", ignoreCase = true))
        assertFalse(note.contains("Utaar", ignoreCase = true))
        assertFalse(note.contains("Kiraya", ignoreCase = true))
    }
}
