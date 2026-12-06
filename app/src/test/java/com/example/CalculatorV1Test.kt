package com.example

import com.example.model.Product
import com.example.ui.billing.BillUnitType
import com.example.ui.billing.computeBillSummary
import com.example.ui.estimate.CalculatorBudgetItemInput
import com.example.ui.estimate.CalculatorLineState
import com.example.ui.estimate.DefaultCalculatorRoundingStepKg
import com.example.ui.estimate.applyBudgetSmartEdit
import com.example.ui.estimate.budgetModeListHeaderText
import com.example.ui.estimate.calculateCalculatorBudgetSplit
import com.example.ui.estimate.convertCalculatorBudgetToBillLines
import com.example.ui.estimate.convertCalculatorItemsToBillLines
import com.example.ui.estimate.enforceBudgetLockLimit
import com.example.ui.estimate.formatBudgetInrPaise
import com.example.ui.estimate.formatCalculatorWeightKg
import com.example.ui.estimate.formatCleanDecimalInput
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.BillGenerator
import com.example.util.BudgetSplitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * Unit tests verifying every formula, edge case, lock rule, Convert-to-Sale round-off,
 * and Estimate share contract in KhataWise Calculator Guidelines v1.0.
 */
class CalculatorV1Test {

    @Test
    fun workedExample1_equalSplit500At100gMatchesGuidelineToThePaisa() {
        val result = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput(
                    lineId = "l1",
                    productId = "p1",
                    productName = "Binola Khal",
                    ratePerKg = BigDecimal("42")
                ),
                CalculatorBudgetItemInput(
                    lineId = "l2",
                    productId = "p2",
                    productName = "Amul Dan",
                    ratePerKg = BigDecimal("32")
                )
            ),
            mode = BudgetSplitMode.EQUAL,
            stepKg = DefaultCalculatorRoundingStepKg // 100 g = 0.100 kg
        )

        assertEquals(0, result.rows[0].allocatedKg.compareTo(BigDecimal("5.9")))
        assertEquals(BigDecimal("247.80"), result.rows[0].actualAmount)

        assertEquals(0, result.rows[1].allocatedKg.compareTo(BigDecimal("7.8")))
        assertEquals(BigDecimal("249.60"), result.rows[1].actualAmount)

        assertEquals(0, result.totalWeightKg.compareTo(BigDecimal("13.7")))
        assertEquals(BigDecimal("497.40"), result.totalUsedAmount)
        assertEquals(BigDecimal("2.60"), result.leftoverRupees)
        assertEquals("₹2.60 left, too small for another 100 g.", result.quietLeftoverNote)
        assertNull(result.warningMessage)
        assertTrue(result.canConvertToSale)
    }

    @Test
    fun workedExample2_ratio2To1At500MatchesGuidelineToThePaisa() {
        val result = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput(
                    lineId = "l1",
                    productId = "p1",
                    productName = "Binola Khal",
                    ratePerKg = BigDecimal("42"),
                    ratioInputStr = "2"
                ),
                CalculatorBudgetItemInput(
                    lineId = "l2",
                    productId = "p2",
                    productName = "Amul Dan",
                    ratePerKg = BigDecimal("32"),
                    ratioInputStr = "1"
                )
            ),
            mode = BudgetSplitMode.RATIO,
            stepKg = BigDecimal("0.100")
        )

        assertEquals(0, result.rows[0].allocatedKg.compareTo(BigDecimal("7.9")))
        assertEquals(BigDecimal("331.80"), result.rows[0].actualAmount)

        assertEquals(0, result.rows[1].allocatedKg.compareTo(BigDecimal("5.2")))
        assertEquals(BigDecimal("166.40"), result.rows[1].actualAmount)

        assertEquals(0, result.totalWeightKg.compareTo(BigDecimal("13.1")))
        assertEquals(BigDecimal("498.20"), result.totalUsedAmount)
        assertEquals(BigDecimal("1.80"), result.leftoverRupees)
        assertEquals("₹1.80 left, too small for another 100 g.", result.quietLeftoverNote)
        assertTrue(result.canConvertToSale)
    }

    @Test
    fun ratioMode_emptyCountsAsOne_andZeroShowsInlineError() {
        val emptyCountsAsOne = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("42"), ratioInputStr = "2"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("32"), ratioInputStr = "")
            ),
            mode = BudgetSplitMode.RATIO,
            stepKg = BigDecimal("0.100")
        )
        assertFalse(emptyCountsAsOne.hasAnyRatioError)
        assertEquals(0, emptyCountsAsOne.rows[0].allocatedKg.compareTo(BigDecimal("7.9")))
        assertEquals(0, emptyCountsAsOne.rows[1].allocatedKg.compareTo(BigDecimal("5.2")))

        val zeroRatio = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("42"), ratioInputStr = "0"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("32"), ratioInputStr = "1")
            ),
            mode = BudgetSplitMode.RATIO,
            stepKg = BigDecimal("0.100")
        )
        assertTrue(zeroRatio.hasAnyRatioError)
        assertEquals("Enter more than 0", zeroRatio.rows[0].ratioError)
        assertFalse(zeroRatio.canConvertToSale)
    }

    @Test
    fun lockWeight_freezesItemAcrossBudgetChangesAndWarnsWhenExceedingBudget() {
        // Locked Binola at 5.9 kg / ₹247.80; budget raised to ₹600 -> Amul gets ₹352.20
        val raised = calculateCalculatorBudgetSplit(
            budget = BigDecimal("600"),
            items = listOf(
                CalculatorBudgetItemInput(
                    lineId = "l1",
                    productId = "p1",
                    productName = "Binola",
                    ratePerKg = BigDecimal("42"),
                    isLocked = true,
                    lockedWeightKg = BigDecimal("5.900"),
                    lockedAmount = BigDecimal("247.80")
                ),
                CalculatorBudgetItemInput(
                    lineId = "l2",
                    productId = "p2",
                    productName = "Amul",
                    ratePerKg = BigDecimal("32")
                )
            ),
            mode = BudgetSplitMode.EQUAL,
            stepKg = BigDecimal("0.100")
        )
        assertEquals(0, raised.rows[0].allocatedKg.compareTo(BigDecimal("5.9")))
        assertEquals(BigDecimal("247.80"), raised.rows[0].actualAmount)
        // floor(352.20 / 32, 0.1) = floor(11.00625, 0.1) = 11.0 kg -> ₹352.00
        assertEquals(0, raised.rows[1].allocatedKg.compareTo(BigDecimal("11.0")))
        assertEquals(BigDecimal("352.00"), raised.rows[1].actualAmount)

        // Now lower budget to ₹200 (below locked ₹247.80)
        val lowered = calculateCalculatorBudgetSplit(
            budget = BigDecimal("200"),
            items = listOf(
                CalculatorBudgetItemInput(
                    lineId = "l1",
                    productId = "p1",
                    productName = "Binola",
                    ratePerKg = BigDecimal("42"),
                    isLocked = true,
                    lockedWeightKg = BigDecimal("5.900"),
                    lockedAmount = BigDecimal("247.80")
                ),
                CalculatorBudgetItemInput(
                    lineId = "l2",
                    productId = "p2",
                    productName = "Amul",
                    ratePerKg = BigDecimal("32")
                )
            ),
            mode = BudgetSplitMode.EQUAL,
            stepKg = BigDecimal("0.100")
        )
        assertTrue(lowered.lockedExceedsBudget)
        assertEquals(0, lowered.rows[1].allocatedKg.compareTo(BigDecimal.ZERO))
        assertEquals(BigDecimal("0.00"), lowered.rows[1].actualAmount)
        assertEquals("Locked items use ₹247.80, more than the ₹200 budget.", lowered.warningMessage)
        assertFalse(lowered.canConvertToSale)
    }

    @Test
    fun amountAndWeightModes_enforceExactInputsAndBudgetWarnings() {
        val amountUnder = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("40"), amountInputStr = "200"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("25"), amountInputStr = "100")
            ),
            mode = BudgetSplitMode.AMOUNT,
            stepKg = BigDecimal("0.100")
        )
        assertEquals(0, amountUnder.rows[0].allocatedKg.compareTo(BigDecimal("5")))
        assertEquals(0, amountUnder.rows[1].allocatedKg.compareTo(BigDecimal("4")))
        assertEquals(BigDecimal("200.00"), amountUnder.leftoverRupees)
        assertEquals("₹200.00 left.", amountUnder.quietLeftoverNote)

        val amountOver = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("40"), amountInputStr = "350"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("25"), amountInputStr = "200")
            ),
            mode = BudgetSplitMode.AMOUNT,
            stepKg = BigDecimal("0.100")
        )
        assertTrue(amountOver.amountModeExceedsBudget)
        assertEquals("More than the budget.", amountOver.warningMessage)
        assertFalse(amountOver.canConvertToSale)

        val weightOver = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("40"), weightInputStr = "10"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("32"), weightInputStr = "5")
            ),
            mode = BudgetSplitMode.WEIGHT,
            stepKg = BigDecimal("0.100")
        )
        assertTrue(weightOver.weightModeExceedsBudget)
        assertEquals("Weights cost ₹560, more than the ₹500 budget.", weightOver.warningMessage)
        assertFalse(weightOver.canConvertToSale)
    }

    @Test
    fun bagOnlyItemAndZeroPriceItemEdgeCases() {
        val res = calculateCalculatorBudgetSplit(
            budget = BigDecimal("5000"),
            items = listOf(
                CalculatorBudgetItemInput(
                    lineId = "l1",
                    productId = "p1",
                    productName = "Mustard Cake",
                    ratePerKg = BigDecimal("40"),
                    bagOnly = true,
                    bagKg = BigDecimal("50"),
                    bagRate = BigDecimal("2000")
                ),
                CalculatorBudgetItemInput(
                    lineId = "l2",
                    productId = "p2",
                    productName = "Unpriced Feed",
                    ratePerKg = BigDecimal.ZERO
                )
            ),
            mode = BudgetSplitMode.EQUAL,
            stepKg = BigDecimal("0.100")
        )
        // Unpriced item excluded -> entire ₹5000 goes to bag-only item -> floor(5000 / 2000) = 2 bags (100 kg, ₹4000)
        assertEquals(2, res.rows[0].allocatedBags)
        assertEquals(0, res.rows[0].allocatedKg.compareTo(BigDecimal("100")))
        assertEquals(BigDecimal("4000.00"), res.rows[0].actualAmount)

        assertTrue(res.rows[1].hasNoPrice)
        assertEquals(0, res.rows[1].allocatedKg.compareTo(BigDecimal.ZERO))
        assertEquals(BigDecimal("0.00"), res.rows[1].actualAmount)
    }

    @Test
    fun convertBudgetToBillLines_producesExactPaiseAndBillRoundOff() {
        val p1 = Product(
            id = "p1",
            feedName = "Binola Khal",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("40"),
            looseSellingPricePerKg = BigDecimal("42")
        )
        val p2 = Product(
            id = "p2",
            feedName = "Amul Dan",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("31"),
            looseSellingPricePerKg = BigDecimal("32")
        )
        val split = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola Khal", BigDecimal("42")),
                CalculatorBudgetItemInput("l2", "p2", "Amul Dan", BigDecimal("32"))
            ),
            mode = BudgetSplitMode.EQUAL,
            stepKg = BigDecimal("0.100")
        )
        val billLines = convertCalculatorBudgetToBillLines(split, listOf(p1, p2))
        assertEquals(2, billLines.size)
        assertEquals(BillUnitType.ONE_KG, billLines[0].unitType)
        assertEquals("5.9", billLines[0].unitQtyStr)
        assertEquals(BigDecimal("247.80"), billLines[0].exactAmountPaise)
        assertEquals("7.8", billLines[1].unitQtyStr)
        assertEquals(BigDecimal("249.60"), billLines[1].exactAmountPaise)

        val exactSubtotal = billLines.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.exactAmountPaise ?: BigDecimal.ZERO) }
        assertEquals(BigDecimal("497.40"), exactSubtotal)

        val summary = computeBillSummary(itemsSubtotal = exactSubtotal, isWalkInCash = true)
        assertEquals(BigDecimal("497"), summary.billAmount)
        assertEquals(BigDecimal("-0.40"), summary.roundOffRupees)

        // Whole-rupee bill has exact zero round-off
        val wholeSummary = computeBillSummary(itemsSubtotal = BigDecimal("2000"), isWalkInCash = true)
        assertEquals(BigDecimal.ZERO, wholeSummary.roundOffRupees)
    }

    @Test
    fun convertItemsToBillLines_preservesUnitQtyOverrideAndDiscount() {
        val p1 = Product(
            id = "p1",
            feedName = "Binola Khal",
            kgPerBag = BigDecimal("50"),
            sellingPricePerKg = BigDecimal("40"),
            looseSellingPricePerKg = BigDecimal("42")
        )
        val lines = listOf(
            CalculatorLineState(
                productId = "p1",
                unitType = BillUnitType.BAG,
                unitQtyStr = "2",
                unitPriceOverrideStr = "1950",
                discountValueStr = "50"
            )
        )
        val billLines = convertCalculatorItemsToBillLines(
            lines = lines,
            products = listOf(p1),
            rateConfigProvider = { RateCardDisplayConfig(showBag = true, show1Kg = true, show5Kg = false) }
        )
        assertEquals(1, billLines.size)
        assertEquals(BillUnitType.BAG, billLines[0].unitType)
        assertEquals(2, billLines[0].bagsCount)
        assertEquals("1950", billLines[0].unitPriceOverrideStr)
        assertEquals("50", billLines[0].discountValueStr)
    }

    @Test
    fun estimateShareText_containsEstimateLabelAndExcludesBillAndUdhari() {
        val text = BillGenerator.generateEstimateText(
            shopName = "Nagar Pashu Aahar",
            dateMillis = 1_760_000_000_000L,
            items = listOf(
                BillGenerator.EstimateShareItem(
                    name = "Binola Khal",
                    detailLine = "5.9 kg × ₹42/kg",
                    weightDisplay = "5.9 kg",
                    amountDisplay = "₹247.80"
                )
            ),
            totalWeightDisplay = "5.9 kg",
            totalAmountDisplay = "₹247.80"
        )
        assertTrue(text.contains("Estimate"))
        assertTrue(text.contains("Binola Khal"))
        assertTrue(text.contains("5.9 kg"))
        assertTrue(text.contains("₹247.80"))
        assertFalse(text.contains("Bill #"))
        assertFalse(text.contains("Udhari"))
        assertFalse(text.contains("Received"))
    }

    @Test
    fun helperFormatting_matchesCalculatorGuidelines() {
        assertEquals("Split equally · 1 item", budgetModeListHeaderText(BudgetSplitMode.EQUAL, 1))
        assertEquals("Split by ratio · 2 items", budgetModeListHeaderText(BudgetSplitMode.RATIO, 2))
        assertEquals("0 kg", formatCalculatorWeightKg(BigDecimal.ZERO))
        assertEquals("13.7 kg", formatCalculatorWeightKg(BigDecimal("13.700")))
        assertEquals("₹497.40", formatBudgetInrPaise(BigDecimal("497.4")))
        assertEquals("300", formatCleanDecimalInput(BigDecimal("300.00"), 2))
        assertEquals("166.67", formatCleanDecimalInput(BigDecimal("166.67"), 2))
        assertEquals("9", formatCleanDecimalInput(BigDecimal("9.000"), 3))
    }

    @Test
    fun amountMode_autoFillsOtherItemsAndSupportsTotalMinusOneLocks() {
        // 3 items, budget ₹1000: enter 1st item = ₹400 -> 2nd and 3rd auto-fill ₹300 each
        val step1 = calculateCalculatorBudgetSplit(
            budget = BigDecimal("1000"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("40"), amountInputStr = "400"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("30"), amountInputStr = ""),
                CalculatorBudgetItemInput("l3", "p3", "Chana", BigDecimal("50"), amountInputStr = "")
            ),
            mode = BudgetSplitMode.AMOUNT,
            stepKg = BigDecimal("0.100")
        )
        assertEquals(2, step1.maxLockableCount) // Total (3) - 1 = 2
        assertEquals(0, step1.lockedCount)
        assertFalse(step1.rows[0].isAutoFilled)
        assertTrue(step1.rows[1].isAutoFilled)
        assertTrue(step1.rows[2].isAutoFilled)
        assertEquals(BigDecimal("400.00"), step1.rows[0].targetAmount)
        assertEquals(BigDecimal("300.00"), step1.rows[1].targetAmount)
        assertEquals(BigDecimal("300.00"), step1.rows[2].targetAmount)
        assertEquals(0, step1.rows[0].allocatedKg.compareTo(BigDecimal("10")))
        assertEquals(0, step1.rows[1].allocatedKg.compareTo(BigDecimal("10")))
        assertEquals(0, step1.rows[2].allocatedKg.compareTo(BigDecimal("6")))
        assertTrue(step1.canConvertToSale)

        // Lock 2 of 3 items (Total - 1) and raise budget to ₹1200 -> 3rd item auto-fills remaining ₹550
        val step2 = calculateCalculatorBudgetSplit(
            budget = BigDecimal("1200"),
            items = listOf(
                CalculatorBudgetItemInput(
                    "l1", "p1", "Binola", BigDecimal("40"),
                    amountInputStr = "400",
                    isLocked = true,
                    lockedWeightKg = BigDecimal("10.000"),
                    lockedAmount = BigDecimal("400.00"),
                    lockedTargetAmount = BigDecimal("400.00")
                ),
                CalculatorBudgetItemInput(
                    "l2", "p2", "Amul", BigDecimal("30"),
                    amountInputStr = "250",
                    isLocked = true,
                    lockedWeightKg = BigDecimal("8.300"),
                    lockedAmount = BigDecimal("249.00"),
                    lockedTargetAmount = BigDecimal("250.00")
                ),
                CalculatorBudgetItemInput("l3", "p3", "Chana", BigDecimal("50"), amountInputStr = "")
            ),
            mode = BudgetSplitMode.AMOUNT,
            stepKg = BigDecimal("0.100")
        )
        assertEquals(2, step2.lockedCount)
        assertEquals(2, step2.maxLockableCount)
        assertEquals(BigDecimal("550.00"), step2.rows[2].targetAmount)
        assertEquals(0, step2.rows[2].allocatedKg.compareTo(BigDecimal("11")))
        assertEquals(BigDecimal("550.00"), step2.rows[2].actualAmount)
    }

    @Test
    fun weightMode_autoFillsOtherItemsAndSupportsTotalMinusOneLocks() {
        // Budget ₹500, 2 items: Binola ₹42/kg, Amul ₹32/kg. Enter 5 kg on Binola (₹210) -> Amul auto-fills ₹290 -> 9.0 kg (₹288)
        val res2 = calculateCalculatorBudgetSplit(
            budget = BigDecimal("500"),
            items = listOf(
                CalculatorBudgetItemInput("l1", "p1", "Binola", BigDecimal("42"), weightInputStr = "5"),
                CalculatorBudgetItemInput("l2", "p2", "Amul", BigDecimal("32"), weightInputStr = "")
            ),
            mode = BudgetSplitMode.WEIGHT,
            stepKg = BigDecimal("0.100")
        )
        assertEquals(1, res2.maxLockableCount) // Total (2) - 1 = 1
        assertFalse(res2.rows[0].isAutoFilled)
        assertTrue(res2.rows[1].isAutoFilled)
        assertEquals(0, res2.rows[0].allocatedKg.compareTo(BigDecimal("5")))
        assertEquals(BigDecimal("210.00"), res2.rows[0].actualAmount)
        assertEquals(0, res2.rows[1].allocatedKg.compareTo(BigDecimal("9.0")))
        assertEquals(BigDecimal("288.00"), res2.rows[1].actualAmount)
        assertEquals(BigDecimal("498.00"), res2.totalUsedAmount)
        assertEquals(BigDecimal("2.00"), res2.leftoverRupees)
        assertTrue(res2.canConvertToSale)

        // 3 items: lock 2 items (Total - 1) and change budget to ₹600 -> 3rd item auto-fills remaining budget
        val res3 = calculateCalculatorBudgetSplit(
            budget = BigDecimal("600"),
            items = listOf(
                CalculatorBudgetItemInput(
                    "l1", "p1", "Binola", BigDecimal("42"),
                    weightInputStr = "5",
                    isLocked = true,
                    lockedWeightKg = BigDecimal("5.000"),
                    lockedAmount = BigDecimal("210.00")
                ),
                CalculatorBudgetItemInput(
                    "l2", "p2", "Amul", BigDecimal("32"),
                    weightInputStr = "4",
                    isLocked = true,
                    lockedWeightKg = BigDecimal("4.000"),
                    lockedAmount = BigDecimal("128.00")
                ),
                CalculatorBudgetItemInput("l3", "p3", "Chana", BigDecimal("50"), weightInputStr = "")
            ),
            mode = BudgetSplitMode.WEIGHT,
            stepKg = BigDecimal("0.100")
        )
        // Remaining = 600 - 210 - 128 = 262 -> floor(262 / 50, 0.1) = 5.2 kg (₹260.00)
        assertEquals(2, res3.lockedCount)
        assertEquals(2, res3.maxLockableCount)
        assertTrue(res3.rows[2].isAutoFilled)
        assertEquals(0, res3.rows[2].allocatedKg.compareTo(BigDecimal("5.2")))
        assertEquals(BigDecimal("260.00"), res3.rows[2].actualAmount)
    }

    @Test
    fun smartEditRotationAndEnforceLockLimit_keepAtLeastOneAutoFillAndUnlocked() {
        val priced = setOf("l1", "l2", "l3")
        var lines = listOf(
            CalculatorLineState(id = "l1", productId = "p1"),
            CalculatorLineState(id = "l2", productId = "p2"),
            CalculatorLineState(id = "l3", productId = "p3")
        )
        // Type l1 = 400 -> l2 and l3 stay auto
        lines = applyBudgetSmartEdit(lines, "l1", "400", isWeightMode = false, editSeq = 1L, pricedLineIds = priced)
        assertEquals("400", lines[0].amountInputStr)
        assertEquals("", lines[1].amountInputStr)
        assertEquals("", lines[2].amountInputStr)

        // Type l2 = 250 -> l3 stays auto
        lines = applyBudgetSmartEdit(lines, "l2", "250", isWeightMode = false, editSeq = 2L, pricedLineIds = priced)
        assertEquals("400", lines[0].amountInputStr)
        assertEquals("250", lines[1].amountInputStr)
        assertEquals("", lines[2].amountInputStr)

        // Type l3 = 100 -> oldest other unlocked (l1) releases to auto!
        lines = applyBudgetSmartEdit(lines, "l3", "100", isWeightMode = false, editSeq = 3L, pricedLineIds = priced)
        assertEquals("", lines[0].amountInputStr)
        assertEquals("250", lines[1].amountInputStr)
        assertEquals("100", lines[2].amountInputStr)

        // Lock limit enforcement: if 2 remaining priced items are both locked, unlocks the excess lock
        val bothLocked = listOf(
            CalculatorLineState(id = "l1", productId = "p1", isLocked = true, lockedWeightKg = BigDecimal("5")),
            CalculatorLineState(id = "l2", productId = "p2", isLocked = true, lockedWeightKg = BigDecimal("4"))
        )
        val enforced = enforceBudgetLockLimit(bothLocked, setOf("l1", "l2"))
        assertTrue(enforced[0].isLocked)
        assertFalse(enforced[1].isLocked)
    }
}
