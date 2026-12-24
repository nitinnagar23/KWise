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
            customerName = "Customer A",
            customerPhone = "9000000001",
            customerVillage = "Village A",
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

        val text = BillGenerator.generateWhatsAppText(bill, "Sample Shop")
        assertTrue(text.contains("SAMPLE SHOP"))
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
            Customer(id = "c1", name = "Gamma", fatherName = "Guardian T", village = "Village A", phone = "9000000001"),
            Customer(id = "c2", name = "Alpha", fatherName = "Guardian M", village = "Village B", phone = "9000003344"),
            Customer(id = "c3", name = "Beta", fatherName = "Guardian S", village = "Village A", phone = "9000000003")
        )
        val chips = buildVillageChipCounts(customers)
        assertEquals("All · 3", chips.first().label)
        assertEquals("Village A · 2", chips[1].label)

        // Default A-Z sort
        val allSorted = filterBillCustomers(customers, null, "")
        assertEquals(listOf("Alpha", "Beta", "Gamma"), allSorted.map { it.name })

        // Father's name search + village chip filter
        val byFather = filterBillCustomers(customers, "Village A", "Guardian T")
        assertEquals(listOf("Gamma"), byFather.map { it.name })

        // Phone search
        val byPhone = filterBillCustomers(customers, null, "3344")
        assertEquals(listOf("Alpha"), byPhone.map { it.name })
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

        val cust = Customer(id = "c1", name = "Customer A", totalUdhari = BigDecimal("1000"), creditLimit = BigDecimal("2000"))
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
        val clearWithLimit = Customer(id = "c1", name = "Customer A", totalUdhari = BigDecimal.ZERO, creditLimit = BigDecimal("10000"))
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
        val clearNoLimit = Customer(id = "c2", name = "Customer B", totalUdhari = BigDecimal.ZERO, creditLimit = BigDecimal.ZERO)
        val noLimitGuard = com.example.ui.billing.evaluateCreditGuard(
            customer = clearNoLimit,
            isWalkInCash = false,
            isOverdue = false,
            balanceDue = BigDecimal("150"),
            newUdhariTotal = BigDecimal("150")
        )
        assertEquals(null, noLimitGuard)

        // Overdue customer -> WARNING
        val overdueCust = Customer(id = "c3", name = "Customer C", totalUdhari = BigDecimal("3078"), creditLimit = BigDecimal("10000"))
        val warnGuard = com.example.ui.billing.evaluateCreditGuard(
            customer = overdueCust,
            isWalkInCash = false,
            isOverdue = true,
            balanceDue = BigDecimal("1320"),
            newUdhariTotal = BigDecimal("4398")
        )
        assertNotNull(warnGuard)
        assertEquals(com.example.ui.billing.CreditGuardLevel.WARNING, warnGuard!!.level)
        assertTrue(warnGuard.message.contains("Customer C"))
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
            customerName = "Customer A",
            customerFatherName = "Guardian A",
            customerPhone = "9000000001",
            customerVillage = "Village A",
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

    @Test
    fun upiQrLogic_deserializesEscapedJsonValuesSafely() {
        val accounts = listOf(
            com.example.upi.SavedUpiAccount(
                id = "acc_1",
                label = """Counter "upiId":"dummy@bank", Main""",
                upiId = "shop@bank",
                payeeName = """Sample "Feed" Store""",
                createdAt = 1_700_000_000_000L
            )
        )
        val serialized = com.example.upi.UpiQrLogic.serializeAccounts(accounts)
        val parsed = com.example.upi.UpiQrLogic.deserializeAccounts(serialized)
        assertEquals(1, parsed.size)
        assertEquals("shop@bank", parsed.first().upiId)
        assertEquals("""Counter "upiId":"dummy@bank", Main""", parsed.first().label)
        assertEquals("""Sample "Feed" Store""", parsed.first().payeeName)
        assertEquals(1_700_000_000_000L, parsed.first().createdAt)
    }

    @Test
    fun currencyUtils_formatInrHandlesNaNAndInfinityWithoutCrash() {
        assertEquals("₹0", com.example.util.CurrencyUtils.formatInr(Double.NaN))
        assertEquals("₹0", com.example.util.CurrencyUtils.formatInr(Double.POSITIVE_INFINITY))
        assertEquals("₹0", com.example.util.CurrencyUtils.formatInr(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun reportExportBuilders_isNilRatedFeedProductIdentifiesNilRatedVsTaxable() {
        val looseItem = Product(id = "p0", feedName = "Loose Churi", isLooseOnly = true)
        val bran = Product(id = "p1", feedName = "Wheat Bran Choker", isLooseOnly = false)
        val makka = Product(id = "p2", feedName = "Makka Dalia", isLooseOnly = false)
        val khal = Product(id = "p3", feedName = "Mustard Khal", isLooseOnly = false)
        val mineral = Product(id = "p4", feedName = "Mineral Mixture Supplement", isLooseOnly = false)
        assertTrue(com.example.reports.ReportExportBuilders.isNilRatedFeedProduct(looseItem))
        assertTrue(com.example.reports.ReportExportBuilders.isNilRatedFeedProduct(bran))
        assertTrue(com.example.reports.ReportExportBuilders.isNilRatedFeedProduct(makka))
        assertFalse(com.example.reports.ReportExportBuilders.isNilRatedFeedProduct(khal))
        assertFalse(com.example.reports.ReportExportBuilders.isNilRatedFeedProduct(mineral))
    }

    @Test
    fun reportsDataEngine_cashbookExcludesSyntheticCancelledBillCreditWhileCustomerStatementRetainsIt() {
        val now = 1_750_000_000_000L
        val range = com.example.reports.ReportDateRange(
            fromStartMillis = now - 60_000L,
            toEndMillis = now + 60_000L,
            displayText = "Today",
            fileTag = "Today"
        )
        val customer = Customer(id = "c1", name = "Customer A", phone = "9000000001", village = "Village A")
        val realPayment = com.example.model.PaymentEntry(
            id = "pay_real",
            date = now,
            customerId = "c1",
            amount = BigDecimal("500.00"),
            note = "Cash repayment",
            collectedByUserId = "admin",
            paymentMode = "CASH"
        )
        val syntheticCancelCredit = com.example.model.PaymentEntry(
            id = "pay_cancel_credit",
            date = now,
            customerId = "c1",
            amount = BigDecimal("1200.00"),
            linkedSaleId = "sale_1",
            note = "Credit from cancelled Bill #1005",
            collectedByUserId = "admin",
            paymentMode = "CASH"
        )

        val cashbookRows = com.example.reports.ReportsDataEngine.extractCanonicalCashbookRows(
            allSales = emptyList(),
            allPayments = listOf(realPayment, syntheticCancelCredit),
            allInvoices = emptyList(),
            allSupplierPayments = emptyList(),
            manualEntries = emptyList(),
            customersById = mapOf(customer.id to customer),
            range = range
        )
        assertEquals(1, cashbookRows.size)
        assertEquals("pay_pay_real", cashbookRows.first().id)
        assertEquals(0, BigDecimal("500.00").compareTo(cashbookRows.first().moneyIn))

        val statement = com.example.reports.ReportsDataEngine.buildCustomerStatement(
            customer = customer,
            allSales = emptyList(),
            allPayments = listOf(realPayment, syntheticCancelCredit),
            range = range,
            customersById = mapOf(customer.id to customer)
        )
        // Customer statement must retain both the cash repayment and the cancelled-bill credit (₹500 + ₹1,200 = ₹1,700)
        assertEquals(0, BigDecimal("1700.00").compareTo(statement.totalPayments))
    }

    @Test
    fun appVersionLogic_supportsZeroMajorBetaProgressionAndMonotonicBuildCodes() {
        val v010 = com.example.util.AppVersionLogic.parse("0.1.0")
        assertTrue(v010.isBeta)
        assertEquals("0.1.0", v010.fullName)
        assertEquals(1_000_000, v010.toAndroidVersionCode(0))
        assertEquals(1_000_012, v010.toAndroidVersionCode(12))

        val v020 = v010.bump(com.example.util.AppVersionLogic.BumpType.MINOR)
        assertEquals("0.2.0", v020.fullName)
        assertTrue(v020.isBeta)
        assertEquals(2_000_000, v020.toAndroidVersionCode(0))

        val v021 = v020.bump(com.example.util.AppVersionLogic.BumpType.PATCH)
        assertEquals("0.2.1", v021.fullName)
        assertTrue(v021.isBeta)
        assertEquals(2_010_005, v021.toAndroidVersionCode(5))

        val v100 = v021.bump(com.example.util.AppVersionLogic.BumpType.MAJOR)
        assertEquals("1.0.0", v100.fullName)
        assertFalse(v100.isBeta)
        assertEquals(100_000_006, v100.toAndroidVersionCode(6))

        // Strictly monotonic ordering and guaranteed upgrade over legacy versionCode = 2
        assertTrue(v010.toAndroidVersionCode(0) > 2)
        assertTrue(v010.toAndroidVersionCode(12) > v010.toAndroidVersionCode(0))
        assertTrue(v020.toAndroidVersionCode(0) > v010.toAndroidVersionCode(9999))
        assertTrue(v021.toAndroidVersionCode(0) > v020.toAndroidVersionCode(9999))
        assertTrue(v100.toAndroidVersionCode(0) > v021.toAndroidVersionCode(9999))

        // Active BuildConfig reflects zero-major beta starting at 0.1.0
        assertEquals("0.1.0", BuildConfig.VERSION_NAME)
        assertEquals(1_000_000, BuildConfig.VERSION_CODE)
        assertEquals(
            "KhataWise · v0.1.0 (Beta) · Build 1000000",
            com.example.util.AppVersionLogic.formatDisplayLabel(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
        )
    }

    @Test
    fun inventoryModels_formatRelativeDateLabelHandlesYearRollover() {
        val jan1 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JANUARY, 1, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec31 = java.util.Calendar.getInstance().apply {
            set(2025, java.util.Calendar.DECEMBER, 31, 18, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec30 = java.util.Calendar.getInstance().apply {
            set(2025, java.util.Calendar.DECEMBER, 30, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("Today", com.example.ui.inventory.formatRelativeDateLabel(jan1, jan1))
        assertEquals("Yesterday", com.example.ui.inventory.formatRelativeDateLabel(dec31, jan1))
        assertEquals("30 Dec", com.example.ui.inventory.formatRelativeDateLabel(dec30, jan1))
    }

    @Test
    fun shopAnalytics_reorderSuggestionsHandlesZeroKgPerBagAndCalendarHelpers() {
        val malformedBagProduct = Product(
            id = "bad-bag-prod",
            feedName = "Misconfigured Khal",
            kgPerBag = BigDecimal.ZERO,
            currentStockKg = BigDecimal("20"),
            sellingPricePerKg = BigDecimal("30"),
            isLooseOnly = false
        )
        val suggestions = com.example.util.ShopAnalytics.computeReorderSuggestions(
            products = listOf(malformedBagProduct),
            sales = emptyList()
        )
        assertEquals(1, suggestions.size)
        assertTrue(suggestions.first().suggestedOrderKg >= BigDecimal("100"))
        assertEquals(0, suggestions.first().suggestedBags)

        val jan1 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JANUARY, 1, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec31 = com.example.util.ShopAnalytics.addCalendarDays(jan1, -1, hourOfDay = 12)
        val jan8 = com.example.util.ShopAnalytics.addCalendarDays(jan1, 7, hourOfDay = 12)
        assertEquals(1, com.example.util.ShopAnalytics.calendarDaysBetween(dec31, jan1))
        assertEquals(7, com.example.util.ShopAnalytics.calendarDaysBetween(jan1, jan8))
    }

    @Test
    fun appSecurityLogic_shouldLockAppOnResumeFailsClosedOnClockRollback() {
        val baseConfig = com.example.security.AppSecurityConfig(
            appLockEnabled = true,
            appLockPinHash = "hashed_pin",
            appLockTimeout = com.example.security.AppLockTimeout.FIVE_MINUTES
        )
        // Normal elapsed time below timeout -> stays unlocked
        assertFalse(
            com.example.security.AppSecurityLogic.shouldLockAppOnResume(
                config = baseConfig,
                lastBackgroundedAtMs = 100_000L,
                nowMs = 120_000L
            )
        )
        // Clock rolled backwards (nowMs < lastBackgroundedAtMs) -> must fail closed and re-lock
        assertTrue(
            com.example.security.AppSecurityLogic.shouldLockAppOnResume(
                config = baseConfig,
                lastBackgroundedAtMs = 100_000L,
                nowMs = 50_000L
            )
        )
        assertTrue(
            com.example.security.AppSecurityLogic.shouldLockAppOnResume(
                config = baseConfig.copy(appLockTimeout = com.example.security.AppLockTimeout.ONE_MINUTE),
                lastBackgroundedAtMs = 100_000L,
                nowMs = 99_999L
            )
        )
        // NEVER timeout still remains unlocked even on clock rollback
        assertFalse(
            com.example.security.AppSecurityLogic.shouldLockAppOnResume(
                config = baseConfig.copy(appLockTimeout = com.example.security.AppLockTimeout.NEVER),
                lastBackgroundedAtMs = 100_000L,
                nowMs = 50_000L
            )
        )
    }

    @Test
    fun customerAccountHistory_openingAdvanceCreditSettlesCreditBillsFifo() {
        val customer = Customer(
            id = "c_adv",
            name = "Customer A",
            phone = "9000000002",
            village = "Village A",
            phonesJson = """{"openingUdhari":"-500"}""",
            totalUdhari = BigDecimal("700")
        )
        val bill1Sale = com.example.model.SaleEntry(
            id = "s_adv_1",
            customerId = "c_adv",
            productId = "p1",
            quantityKg = BigDecimal("10"),
            pricePerKgAtSale = BigDecimal("40"),
            costPerKgAtSale = BigDecimal("35"),
            totalSalePrice = BigDecimal("400"),
            paidAmount = BigDecimal.ZERO,
            udhariAmount = BigDecimal("400"),
            paymentStatus = com.example.model.PaymentStatus.UNPAID,
            soldByUserId = "u1",
            billNumber = "1001",
            date = 1_750_000_000_000L
        )
        val bill2Sale = com.example.model.SaleEntry(
            id = "s_adv_2",
            customerId = "c_adv",
            productId = "p1",
            quantityKg = BigDecimal("20"),
            pricePerKgAtSale = BigDecimal("40"),
            costPerKgAtSale = BigDecimal("35"),
            totalSalePrice = BigDecimal("800"),
            paidAmount = BigDecimal.ZERO,
            udhariAmount = BigDecimal("800"),
            paymentStatus = com.example.model.PaymentStatus.UNPAID,
            soldByUserId = "u1",
            billNumber = "1002",
            date = 1_750_086_400_000L
        )
        val groupedBills = listOf(
            com.example.model.GroupedSaleBill(primarySale = bill1Sale, items = listOf(bill1Sale), billNumber = "1001"),
            com.example.model.GroupedSaleBill(primarySale = bill2Sale, items = listOf(bill2Sale), billNumber = "1002")
        )

        val snapshot = com.example.ui.ledger.buildCustomerAccountHistory(
            customer = customer,
            groupedBills = groupedBills,
            payments = emptyList(),
            billNoMap = mapOf("s_adv_1" to "1001", "s_adv_2" to "1002"),
            isCustomerOverdue = false
        )

        val bill1 = snapshot.billsDesc.first { it.shortBillNo == "1001" }
        val bill2 = snapshot.billsDesc.first { it.shortBillNo == "1002" }
        // Opening ₹500 advance fully clears ₹400 bill #1001 and applies ₹100 to ₹800 bill #1002 -> ₹700 due
        assertEquals(0, BigDecimal.ZERO.compareTo(bill1.remainingDue))
        assertEquals(com.example.ui.ledger.CustomerBillDisplayStatus.CLEARED_LATER, bill1.displayStatus)
        assertEquals(0, BigDecimal("700").compareTo(bill2.remainingDue))
        assertEquals(0, BigDecimal("700").compareTo(snapshot.billsSummary.totalDue))
    }

    @Test
    fun billGenerator_formatsNegativeBalancesAsAdvanceCreditForCustomerAndSupplier() {
        val advanceBill = BillData(
            billNumber = "INV/2026/01",
            date = 1_700_000_000_000L,
            customerName = "Customer A",
            customerFatherName = "",
            customerPhone = "9000000001",
            customerVillage = "Village A",
            items = listOf(
                BillItem(
                    feedName = "Makka",
                    bags = 1,
                    looseKg = BigDecimal.ZERO,
                    totalKg = BigDecimal("50"),
                    pricePerKg = BigDecimal("25"),
                    itemTotal = BigDecimal("1250"),
                    unitPrice = BigDecimal("1250")
                )
            ),
            itemsSubtotal = BigDecimal("1250"),
            subtotal = BigDecimal("1250"),
            paidAmount = BigDecimal("1500"),
            udhariAmount = BigDecimal.ZERO,
            previousUdhari = BigDecimal.ZERO,
            newTotalUdhari = BigDecimal("-250"),
            paymentMode = "CASH",
            staffName = "Owner"
        )
        val waText = BillGenerator.generateWhatsAppText(advanceBill, "KhataWise")
        assertTrue(waText.contains("Advance credit:"))
        assertTrue(waText.contains("₹250"))
        assertFalse(waText.contains("-₹250"))
        assertFalse(waText.contains("New udhari total"))

        val supplierAdvance = com.example.model.SupplierKhataSummary(
            wholesalerName = "Supplier A",
            wholesalerPhone = "9000000004",
            totalPurchases = BigDecimal("10000"),
            totalPaid = BigDecimal("11500"),
            balancePayable = BigDecimal("-1500")
        )
        val supplierText = BillGenerator.generateSupplierKhataWhatsAppText(supplierAdvance, emptyList())
        assertTrue(supplierText.contains("ADVANCE PAID"))
        assertTrue(supplierText.contains("₹1,500"))
        assertFalse(supplierText.contains("ALL DUES CLEARED"))
    }

    @Test
    fun reportsDataEngine_paymentModeDetectionHandlesBankOnlineChequeNotes() {
        assertEquals("UPI", com.example.reports.ReportsDataEngine.normalizeModeLabel("ONLINE"))
        assertEquals("UPI", com.example.reports.ReportsDataEngine.normalizeModeLabel(null, "Paid via [UPI]"))
        assertEquals("Bank", com.example.reports.ReportsDataEngine.normalizeModeLabel(null, "[BANK] NEFT transfer"))
        assertEquals("Cheque", com.example.reports.ReportsDataEngine.normalizeModeLabel(null, "Cheque #12345"))
        assertEquals("Cash", com.example.reports.ReportsDataEngine.normalizeModeLabel(null, "Paid in counter cash"))

        assertTrue(com.example.reports.ReportsDataEngine.isUpiOrBankMode("ONLINE"))
        assertTrue(com.example.reports.ReportsDataEngine.isUpiOrBankMode(null, "[BANK] RTGS"))
        assertFalse(com.example.reports.ReportsDataEngine.isUpiOrBankMode(null, "Cheque #99"))
        assertTrue(com.example.reports.ReportsDataEngine.isNonPhysicalCashMode(null, "Cheque #99"))
        assertFalse(com.example.reports.ReportsDataEngine.isNonPhysicalCashMode("CASH", "Counter cash"))

        val now = 1_750_000_000_000L
        val range = com.example.reports.ReportDateRange(
            fromStartMillis = now - 60_000L,
            toEndMillis = now + 60_000L,
            displayText = "Today",
            fileTag = "Today"
        )
        val bankInvoice = com.example.model.PurchaseInvoice(
            id = "inv_bank_1",
            invoiceNumber = "PUR-88",
            date = now,
            wholesalerName = "Supplier A",
            totalInvoiceCost = BigDecimal("5000"),
            paidAmount = BigDecimal("5000"),
            balanceAmount = BigDecimal.ZERO,
            notes = "[BANK] NEFT #5541"
        )
        val rows = com.example.reports.ReportsDataEngine.extractCanonicalCashbookRows(
            allSales = emptyList(),
            allPayments = emptyList(),
            allInvoices = listOf(bankInvoice),
            allSupplierPayments = emptyList(),
            manualEntries = emptyList(),
            customersById = emptyMap(),
            range = range
        )
        assertEquals(1, rows.size)
        assertEquals("Bank", rows.first().modeLabel)
    }
}



