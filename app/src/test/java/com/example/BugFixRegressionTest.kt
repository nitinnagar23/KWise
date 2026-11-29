package com.example

import com.example.data.repository.CattleFeedRepository
import com.example.model.BillData
import com.example.model.BillItem
import com.example.model.Customer
import com.example.model.Product
import com.example.model.Role
import com.example.ui.billing.BillCartLine
import com.example.ui.billing.BillUnitType
import com.example.ui.billing.BillingViewModel
import com.example.ui.billing.ItemDiscountMode
import com.example.ui.billing.buildBillUnitOptions
import com.example.ui.billing.buildVillageChipCounts
import com.example.ui.billing.canProceedToSaveBill
import com.example.ui.billing.computeBillSummary
import com.example.ui.billing.computeLineBreakdown
import com.example.ui.billing.filterBillCustomers
import com.example.ui.billing.formatCreditGuardMessage
import com.example.ui.billing.hasLineRateChangedSinceAdded
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.BillGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class BugFixRegressionTest {

    @Test
    fun resolvePaymentMode_detectsUpiAndBankFromUnifiedDialogNotes() {
        assertEquals("UPI", CattleFeedRepository.resolvePaymentMode("CASH", "UPI"))
        assertEquals("UPI", CattleFeedRepository.resolvePaymentMode("CASH", "UPI · paid via GPay"))
        assertEquals("UPI", CattleFeedRepository.resolvePaymentMode("CASH", "UPI collection"))
        assertEquals("UPI", CattleFeedRepository.resolvePaymentMode("CASH", "[UPI] PhonePe ref 123"))
        assertEquals("UPI", CattleFeedRepository.resolvePaymentMode("CASH", "PhonePe received"))
        assertEquals("BANK", CattleFeedRepository.resolvePaymentMode("CASH", "NEFT transfer"))
        assertEquals("BANK", CattleFeedRepository.resolvePaymentMode("CASH", "[BANK] cheque"))
        assertEquals("CASH", CattleFeedRepository.resolvePaymentMode("CASH", "Cash collected at counter"))
        assertEquals("UPI", CattleFeedRepository.resolvePaymentMode("upi", "counter"))
    }

    @Test
    fun billingViewModel_clampsNegativeLooseKgAndNegativeCustomRates() {
        val vm = BillingViewModel()
        val product = Product(
            id = "p1",
            feedName = "Mustard Khal",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("30"),
            looseSellingPricePerKg = BigDecimal("32"),
            isLooseOnly = false
        )
        vm.cartLines.add(
            BillCartLine(
                productId = "p1",
                bagsCount = 2,
                looseKgStr = "-10",
                customBagRateStr = "-500",
                customLooseRateStr = "-20"
            )
        )

        val calculated = vm.calculateCartLines(listOf(product), Role.ADMINISTRATOR)
        assertEquals(1, calculated.size)
        val (totalKg, lineTotal) = calculated.first().third
        // Negative looseKg must clamp to 0 so 2 bags * 50kg = 100kg, never 90kg
        assertEquals(0, BigDecimal("100").compareTo(totalKg))
        // Negative custom bag rate must clamp to 0, never producing a negative bill total
        assertEquals(0, BigDecimal.ZERO.compareTo(lineTotal))
    }

    @Test
    fun billingViewModel_blocksStaffRateOverrides() {
        val vm = BillingViewModel()
        val product = Product(
            id = "p1",
            feedName = "Mustard Khal",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("30"),
            looseSellingPricePerKg = BigDecimal("32"),
            isLooseOnly = false
        )
        vm.cartLines.add(
            BillCartLine(
                productId = "p1",
                bagsCount = 1,
                looseKgStr = "",
                customBagRateStr = "100"
            )
        )

        val calculated = vm.calculateCartLines(listOf(product), Role.STAFF)
        val (_, lineTotal) = calculated.first().third
        // Staff cannot override listed bag price (50kg * ₹30 = ₹1500)
        assertEquals(0, BigDecimal("1500").compareTo(lineTotal))
    }

    @Test
    fun billGenerator_usesConfiguredShopNameInWhatsAppReceipt() {
        val bill = BillData(
            billNumber = "1042",
            date = 1_700_000_000_000L,
            customerName = "Ramesh",
            customerPhone = "9876543210",
            customerVillage = "Gohra",
            items = listOf(
                BillItem(
                    feedName = "Chokar",
                    bags = 1,
                    looseKg = BigDecimal.ZERO,
                    totalKg = BigDecimal("50"),
                    pricePerKg = BigDecimal("28"),
                    itemTotal = BigDecimal("1400")
                )
            ),
            subtotal = BigDecimal("1400"),
            paidAmount = BigDecimal("1000"),
            udhariAmount = BigDecimal("400"),
            previousUdhari = BigDecimal("500"),
            newTotalUdhari = BigDecimal("900"),
            staffName = "Admin"
        )

        val text = BillGenerator.generateWhatsAppText(bill, "Shree Ram Pashu Aahar")
        assertTrue(text.contains("SHREE RAM PASHU AAHAR"))
        val fallback = BillGenerator.generateWhatsAppText(bill, "   ")
        assertTrue(fallback.contains("KHATAWISE"))
    }

    @Test
    fun newSaleBill_unitOptionsRespectTodaysRatesConfiguration() {
        val prod = Product(
            id = "p1",
            feedName = "Wheat Bran (Choker)",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("30"),
            looseSellingPricePerKg = BigDecimal("34"),
            isLooseOnly = false
        )
        val configNo5Kg = RateCardDisplayConfig(show1Kg = true, show5Kg = false, showBag = true)
        val options = buildBillUnitOptions(prod, configNo5Kg)
        assertEquals(listOf(BillUnitType.ONE_KG, BillUnitType.BAG), options.map { it.unitType })
        assertEquals(0, BigDecimal("1500").compareTo(options.last().ratePerUnit))
    }

    @Test
    fun newSaleBill_lineBreakdownComputesRupeeAndPercentDiscounts() {
        val prod = Product(
            id = "p2",
            feedName = "Kapila Gold",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("40"),
            isLooseOnly = false
        )
        val bagOption = buildBillUnitOptions(prod).first { it.unitType == BillUnitType.BAG }

        val rupeeBreakdown = computeLineBreakdown(
            unitOption = bagOption,
            quantity = BigDecimal("2"),
            discountMode = ItemDiscountMode.RUPEE,
            discountValue = BigDecimal("150")
        )
        assertEquals(0, BigDecimal("4000").compareTo(rupeeBreakdown.grossAmount))
        assertEquals(0, BigDecimal("150").compareTo(rupeeBreakdown.discountRupees))
        assertEquals(0, BigDecimal("3850").compareTo(rupeeBreakdown.lineTotal))

        val pctBreakdown = computeLineBreakdown(
            unitOption = bagOption,
            quantity = BigDecimal("1"),
            discountMode = ItemDiscountMode.PERCENT,
            discountValue = BigDecimal("5")
        )
        assertEquals(0, BigDecimal("100").compareTo(pctBreakdown.discountRupees))
        assertEquals(0, BigDecimal("1900").compareTo(pctBreakdown.lineTotal))
    }

    @Test
    fun newSaleBill_billSummaryHandlesShippingDiscountGstAndCreditLimitBlock() {
        val summary = computeBillSummary(
            itemsSubtotal = BigDecimal("2000"),
            shippingRupees = BigDecimal("100"),
            billDiscountMode = ItemDiscountMode.RUPEE,
            billDiscountValue = BigDecimal("100"),
            gstEnabled = true,
            gstRatePercent = BigDecimal("5"),
            receivedInput = BigDecimal("500"),
            isWalkInCash = false,
            customerCurrentUdhari = BigDecimal("4000"),
            customerCreditLimit = BigDecimal("5000"),
            autoBlockAtLimit = true
        )
        // (2000 + 100 - 100) = 2000 + 5% GST (100) = 2100
        assertEquals(0, BigDecimal("2100").compareTo(summary.billAmount))
        assertEquals(0, BigDecimal("100").compareTo(summary.gstTaxRupees))
        // 2100 - 500 = 1600 due; 4000 + 1600 = 5600 > 5000 limit
        assertEquals(0, BigDecimal("1600").compareTo(summary.balanceDue))
        assertEquals(0, BigDecimal("5600").compareTo(summary.newUdhariTotal))
        assertTrue(summary.isOverCreditLimit)
        assertTrue(summary.isHardBlockedByLimit)
        // Must pay 500 + 600 = 1100 to stay at 5000 limit
        assertEquals(0, BigDecimal("1100").compareTo(summary.amountNeededToStayUnderLimit))

        // Walk-in cash always has 0 balance due
        val walkIn = computeBillSummary(
            itemsSubtotal = BigDecimal("1500"),
            isWalkInCash = true
        )
        assertEquals(0, BigDecimal.ZERO.compareTo(walkIn.balanceDue))
        assertEquals(0, BigDecimal("1500").compareTo(walkIn.effectiveReceived))
    }

    @Test
    fun newSaleBill_villageChipsAndFourFieldCustomerFilterSortAToZ() {
        val customers = listOf(
            Customer(id = "c1", name = "Ramu", fatherName = "Tikam Nagar", village = "Gohra", phone = "9811001122"),
            Customer(id = "c2", name = "Ajay", fatherName = "Mohan", village = "Kheri", phone = "9822003344"),
            Customer(id = "c3", name = "Babu", fatherName = "Sohan", village = "Gohra", phone = "9833005566")
        )
        val chips = buildVillageChipCounts(customers)
        assertEquals("All · 3", chips.first().label)
        assertEquals("Gohra · 2", chips[1].label)

        // Default A-Z sort
        val allSorted = filterBillCustomers(customers, null, "")
        assertEquals(listOf("Ajay", "Babu", "Ramu"), allSorted.map { it.name })

        // Father's name search + village chip filter
        val byFather = filterBillCustomers(customers, "Gohra", "Tikam")
        assertEquals(listOf("Ramu"), byFather.map { it.name })

        // Phone search
        val byPhone = filterBillCustomers(customers, null, "3344")
        assertEquals(listOf("Ajay"), byPhone.map { it.name })
    }

    @Test
    fun newSaleBill_detectsPriceChangeAndSaveEnablementRules() {
        val prod = Product(
            id = "p1",
            feedName = "Bajra",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("35")
        )
        val cfg = RateCardDisplayConfig(show1Kg = true, show5Kg = true, showBag = true)
        val line = BillCartLine(
            productId = "p1",
            unitType = BillUnitType.BAG,
            unitQtyStr = "1",
            snapshotUnitRate = BigDecimal("1600")
        )
        // Live bag rate is 50 * 35 = 1750 != 1600
        assertTrue(hasLineRateChangedSinceAdded(line, prod, cfg))

        val cust = Customer(id = "c1", name = "Ramu", totalUdhari = BigDecimal("1000"), creditLimit = BigDecimal("2000"))
        assertNotNull(formatCreditGuardMessage(cust, isOverdue = true, newUdhariTotal = BigDecimal("1500"), isReviewStep = true))

        assertFalse(canProceedToSaveBill(0, true, null, false, false, false, false))
        assertFalse(canProceedToSaveBill(1, false, null, false, false, false, false))
        assertFalse(canProceedToSaveBill(1, false, cust, true, false, false, false))
        assertFalse(canProceedToSaveBill(1, false, cust, false, true, false, false))
        assertTrue(canProceedToSaveBill(1, false, cust, false, false, false, false))
        // Guidelines v2.0 §10: Received > bill keeps Save enabled with terracotta warning until corrected
        assertTrue(canProceedToSaveBill(1, false, cust, false, false, true, false))
    }

    @Test
    fun newSaleBillV2_workedExampleShippingAndPercentDiscountMatchesGuidelinesSection5() {
        // Section 5 worked example: Items ₹140, Shipping ₹20, Discount 6% of ₹160 = ₹9.60 -> ₹10, Bill amount ₹150
        val summary = computeBillSummary(
            itemsSubtotal = BigDecimal("140"),
            shippingRupees = BigDecimal("20"),
            billDiscountMode = ItemDiscountMode.PERCENT,
            billDiscountValue = BigDecimal("6"),
            gstEnabled = false,
            receivedInput = BigDecimal.ZERO,
            isWalkInCash = false,
            customerCurrentUdhari = BigDecimal.ZERO,
            customerCreditLimit = BigDecimal("10000"),
            autoBlockAtLimit = false
        )
        assertEquals(0, BigDecimal("10").compareTo(summary.billDiscountRupees))
        assertEquals(0, BigDecimal("6").compareTo(summary.billDiscountPercentApplied))
        assertEquals(0, BigDecimal("150").compareTo(summary.billAmount))
        assertEquals(0, BigDecimal("150").compareTo(summary.balanceDue))
    }

    @Test
    fun newSaleBillV2_creditGuardIsQuietForClearUnderHalfLimitAndHiddenWhenClearNoLimitOrZeroDue() {
        val clearWithLimit = Customer(id = "c1", name = "Ramu", totalUdhari = BigDecimal.ZERO, creditLimit = BigDecimal("10000"))
        val quietGuard = com.example.ui.billing.evaluateCreditGuard(
            customer = clearWithLimit,
            isWalkInCash = false,
            isOverdue = false,
            balanceDue = BigDecimal("150"),
            newUdhariTotal = BigDecimal("150")
        )
        assertNotNull(quietGuard)
        assertEquals(com.example.ui.billing.CreditGuardLevel.QUIET_INFO, quietGuard!!.level)

        // Zero balance due -> no credit guard
        val zeroDueGuard = com.example.ui.billing.evaluateCreditGuard(
            customer = clearWithLimit,
            isWalkInCash = false,
            isOverdue = false,
            balanceDue = BigDecimal.ZERO,
            newUdhariTotal = BigDecimal.ZERO
        )
        assertEquals(null, zeroDueGuard)

        // Clear customer with NO limit -> no credit guard (fixes Bug #8!)
        val clearNoLimit = Customer(id = "c2", name = "Rahul", totalUdhari = BigDecimal.ZERO, creditLimit = BigDecimal.ZERO)
        val noLimitGuard = com.example.ui.billing.evaluateCreditGuard(
            customer = clearNoLimit,
            isWalkInCash = false,
            isOverdue = false,
            balanceDue = BigDecimal("150"),
            newUdhariTotal = BigDecimal("150")
        )
        assertEquals(null, noLimitGuard)

        // Overdue customer -> WARNING
        val overdueCust = Customer(id = "c3", name = "Yogesh Nagar", totalUdhari = BigDecimal("3078"), creditLimit = BigDecimal("10000"))
        val warnGuard = com.example.ui.billing.evaluateCreditGuard(
            customer = overdueCust,
            isWalkInCash = false,
            isOverdue = true,
            balanceDue = BigDecimal("1320"),
            newUdhariTotal = BigDecimal("4398")
        )
        assertNotNull(warnGuard)
        assertEquals(com.example.ui.billing.CreditGuardLevel.WARNING, warnGuard!!.level)
        assertTrue(warnGuard.message.contains("Yogesh Nagar"))
    }

    @Test
    fun newSaleBillV2_dataConsistencyFixesPluralsNamesRatesAndExactLineReconciliation() {
        // Bug #7: plurals
        assertEquals("1 item", com.example.ui.billing.formatCountPlural(1, "item", "items"))
        assertEquals("2 items", com.example.ui.billing.formatCountPlural(2, "item", "items"))

        // Bug #3: never duplicate (50 kg) onto product name
        assertEquals(
            "Binola Khal / Cottonseed (50kg)",
            com.example.ui.billing.cleanDisplayProductName("Binola Khal / Cottonseed (50kg)")
        )

        // Bug #4: whole-rupee uniform rate format (no .00)
        assertEquals(
            "5 kg × ₹28 per kg",
            com.example.ui.billing.formatUniformRateLine(BillUnitType.ONE_KG, BigDecimal("5"), BigDecimal("28"))
        )
        assertEquals(
            "1 bag × ₹1,390",
            com.example.ui.billing.formatUniformRateLine(BillUnitType.BAG, BigDecimal("1"), BigDecimal("1390"))
        )

        // Bug #2: Chana Chilka reconciliation never hides a ₹60 mismatch between ₹1,390 rate and ₹1,450 total
        val chana = Product(id = "p_chana", feedName = "Chana Chilka", kgPerBag = BigDecimal("50"), sellingPricePerKg = BigDecimal("27.80"))
        val saleWithShippingFoldedIn = com.example.model.SaleEntry(
            id = "s1",
            customerId = "c1",
            productId = "p_chana",
            quantityKg = BigDecimal("50"),
            pricePerKgAtSale = BigDecimal("27.80"),
            costPerKgAtSale = BigDecimal("24"),
            totalSalePrice = BigDecimal("1450"),
            paidAmount = BigDecimal.ZERO,
            udhariAmount = BigDecimal("1450"),
            paymentStatus = com.example.model.PaymentStatus.UNPAID,
            soldByUserId = "u1"
        )
        val reconciled = com.example.ui.billing.reconcileSaleLineForPreview(
            sale = saleWithShippingFoldedIn,
            product = chana,
            metaLine = null,
            billLevelAdjustmentOnThisLine = BigDecimal("60")
        )
        assertEquals("1 bag × ₹1,390", reconciled.rateLineText)
        assertEquals(0, BigDecimal("1390").compareTo(reconciled.lineTotalRupees))
        assertEquals(0, BigDecimal.ZERO.compareTo(reconciled.adjustmentRupees))

        // Shared WhatsApp text shows shipping, discount with %, whole rupees, payment method, and excludes private notes
        val bill = BillData(
            billNumber = "1005",
            date = 1_700_000_000_000L,
            customerName = "Ramu",
            customerFatherName = "Kajal",
            customerPhone = "9811001122",
            customerVillage = "Gohra",
            items = listOf(
                BillItem(
                    feedName = "Makka",
                    bags = 0,
                    looseKg = BigDecimal("5"),
                    totalKg = BigDecimal("5"),
                    pricePerKg = BigDecimal("28"),
                    itemTotal = BigDecimal("140"),
                    unitPrice = BigDecimal("28")
                )
            ),
            itemsSubtotal = BigDecimal("140"),
            shippingCharge = BigDecimal("20"),
            billDiscountAmount = BigDecimal("10"),
            billDiscountPercent = BigDecimal("6"),
            subtotal = BigDecimal("150"),
            paidAmount = BigDecimal.ZERO,
            udhariAmount = BigDecimal("150"),
            previousUdhari = BigDecimal.ZERO,
            newTotalUdhari = BigDecimal("150"),
            paymentMode = "UDHARI",
            staffName = "Owner"
        )
        val wa = BillGenerator.generateWhatsAppText(bill, "KhataWise")
        assertTrue(wa.contains("5 kg × ₹28 per kg"))
        assertTrue(wa.contains("+ Shipping: ₹20"))
        assertTrue(wa.contains("− Discount (6%): ₹10"))
        assertTrue(wa.contains("Received · Unpaid"))
        assertFalse(wa.contains("₹28.00"))
    }
}

