package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.HighContrastDarkColorScheme
import com.example.ui.theme.KwSurface
import com.example.ui.theme.KwThemeState
import com.example.ui.theme.forBilingualText
import com.example.ui.theme.kw
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @After
    fun resetTheme() {
        KwThemeState.isDark = false
    }

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun kwWhiteMapsToDarkCardSurfaceInDarkMode() {
        KwThemeState.isDark = false
        assertEquals(Color(0xFFFFFFFF), kw(0xFFFFFFFF))
        assertEquals(Color.White, KwSurface)

        KwThemeState.isDark = true
        assertEquals(Color(0xFF141A17), kw(0xFFFFFFFF))
        assertEquals(Color(0xFF141A17), KwSurface)
    }

    @Test
    fun kwPastelSemanticTintsPreserveHueInDarkMode() {
        KwThemeState.isDark = true

        // Green tint (0xFFDDF3E8) should remain green-dominant in dark mode
        val greenTint = kw(0xFFDDF3E8)
        assertTrue("Green tint should stay green-dominant in dark mode", greenTint.green > greenTint.red && greenTint.green > greenTint.blue)
        assertNotEquals("Green tint must not collapse to neutral gray", Color(0xFF1C2420), greenTint)

        // Red tint (0xFFFEE2E2) should remain red-dominant in dark mode
        val redTint = kw(0xFFFEE2E2)
        assertTrue("Red tint should stay red-dominant in dark mode", redTint.red > redTint.green && redTint.red > redTint.blue)
        assertNotEquals("Red tint must not collapse to neutral gray", Color(0xFF1C2420), redTint)

        // Blue tint (0xFFE0F2FE) should remain blue-dominant in dark mode
        val blueTint = kw(0xFFE0F2FE)
        assertTrue("Blue tint should stay blue-dominant in dark mode", blueTint.blue > blueTint.red)
        assertNotEquals("Blue tint must not collapse to neutral gray", Color(0xFF1C2420), blueTint)

        // Purple tint (0xFFEDE9FE) should remain blue/red-dominant over green in dark mode
        val purpleTint = kw(0xFFEDE9FE)
        assertTrue("Purple tint should stay purple-dominant in dark mode", purpleTint.blue > purpleTint.green && purpleTint.red > purpleTint.green)
        assertNotEquals("Purple tint must not collapse to neutral gray", Color(0xFF1C2420), purpleTint)
    }

    @Test
    fun darkColorSchemeSeparatesCardAndInputSurfaces() {
        assertNotEquals(
            "Dark input container should be visually distinct from dark card surface",
            HighContrastDarkColorScheme.surfaceVariant,
            HighContrastDarkColorScheme.surfaceContainerLowest
        )
    }

    @Test
    fun khataWiseV2PaletteTokensAndContrastMatchGuidelines() {
        fun lin(c: Float): Double =
            if (c <= 0.03928f) c / 12.92 else Math.pow(((c + 0.055) / 1.055), 2.4)
        fun relLum(c: Color): Double =
            0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
        fun contrast(fg: Color, bg: Color): Double {
            val l1 = maxOf(relLum(fg), relLum(bg))
            val l2 = minOf(relLum(fg), relLum(bg))
            return (l1 + 0.05) / (l2 + 0.05)
        }

        // Warm Alabaster (Light)
        KwThemeState.isDark = false
        assertEquals(Color(0xFFF7F4EE), com.example.ui.theme.KwBg)
        assertEquals(Color(0xFFFFFFFF), com.example.ui.theme.KwCard)
        assertEquals(Color(0xFFF0EDE6), com.example.ui.theme.KwRaised)
        assertEquals(Color(0xFFE3DDD1), com.example.ui.theme.KwBorder)
        assertEquals(Color(0xFF141F1A), com.example.ui.theme.KwText)
        assertEquals(Color(0xFF4D5B54), com.example.ui.theme.KwTextSecondary)
        assertEquals(Color(0xFF66716B), com.example.ui.theme.KwTextMuted)
        assertEquals(Color(0xFF0A5C44), com.example.ui.theme.KwPrimary)
        assertEquals(Color(0xFFFFFFFF), com.example.ui.theme.KwOnPrimary)
        assertEquals(Color(0xFF8A5F10), com.example.ui.theme.KwGoldText)
        assertEquals(Color(0xFF9A6B16), com.example.ui.theme.KwGoldLine)
        assertEquals(Color(0xFF126F51), com.example.ui.theme.KwClear)
        assertEquals(Color(0xFFB85014), com.example.ui.theme.KwUdhari)
        assertEquals(Color(0xFFB0163A), com.example.ui.theme.KwOverdue)

        assertTrue("Light Text on Canvas >= 12:1", contrast(com.example.ui.theme.KwText, com.example.ui.theme.KwBg) >= 12.0)
        assertTrue("Light Secondary on Raised >= 5.5:1", contrast(com.example.ui.theme.KwTextSecondary, com.example.ui.theme.KwRaised) >= 5.5)
        assertTrue("Light Muted on Card >= 4.5:1", contrast(com.example.ui.theme.KwTextMuted, com.example.ui.theme.KwCard) >= 4.5)
        assertTrue("Light OnPrimary on Primary >= 7.5:1", contrast(com.example.ui.theme.KwOnPrimary, com.example.ui.theme.KwPrimary) >= 7.5)
        assertTrue("Light GoldText on Card >= 4.5:1", contrast(com.example.ui.theme.KwGoldText, com.example.ui.theme.KwCard) >= 4.5)
        assertTrue("Light Clear on Card >= 4.5:1", contrast(com.example.ui.theme.KwClear, com.example.ui.theme.KwCard) >= 4.5)
        assertTrue("Light Udhari on Card >= 4.5:1", contrast(com.example.ui.theme.KwUdhari, com.example.ui.theme.KwCard) >= 4.5)
        assertTrue("Light Overdue on Card >= 4.5:1", contrast(com.example.ui.theme.KwOverdue, com.example.ui.theme.KwCard) >= 4.5)

        // Obsidian Pine (Dark)
        KwThemeState.isDark = true
        assertEquals(Color(0xFF0C100E), com.example.ui.theme.KwBg)
        assertEquals(Color(0xFF141A17), com.example.ui.theme.KwCard)
        assertEquals(Color(0xFF1C2420), com.example.ui.theme.KwRaised)
        assertEquals(Color(0xFF26312C), com.example.ui.theme.KwBorder)
        assertEquals(Color(0xFFF4F1EA), com.example.ui.theme.KwText)
        assertEquals(Color(0xFFA7B2AC), com.example.ui.theme.KwTextSecondary)
        assertEquals(Color(0xFF7E8B84), com.example.ui.theme.KwTextMuted)
        assertEquals(Color(0xFF24B486), com.example.ui.theme.KwPrimary)
        assertEquals(Color(0xFF04281D), com.example.ui.theme.KwOnPrimary)
        assertEquals(Color(0xFFD9B675), com.example.ui.theme.KwGoldText)
        assertEquals(Color(0xFF52C99A), com.example.ui.theme.KwClear)
        assertEquals(Color(0xFFE68A47), com.example.ui.theme.KwUdhari)
        assertEquals(Color(0xFFEC6478), com.example.ui.theme.KwOverdue)

        assertTrue("Dark Text on Canvas >= 15:1", contrast(com.example.ui.theme.KwText, com.example.ui.theme.KwBg) >= 15.0)
        assertTrue("Dark Secondary on Raised >= 6.5:1", contrast(com.example.ui.theme.KwTextSecondary, com.example.ui.theme.KwRaised) >= 6.5)
        assertTrue("Dark Muted on Card >= 4.5:1", contrast(com.example.ui.theme.KwTextMuted, com.example.ui.theme.KwCard) >= 4.5)
        assertTrue("Dark OnPrimary on Primary >= 5.5:1", contrast(com.example.ui.theme.KwOnPrimary, com.example.ui.theme.KwPrimary) >= 5.5)
        assertTrue("Dark GoldText on Card >= 8.0:1", contrast(com.example.ui.theme.KwGoldText, com.example.ui.theme.KwCard) >= 8.0)
        assertTrue("Dark Clear on Card >= 8.0:1", contrast(com.example.ui.theme.KwClear, com.example.ui.theme.KwCard) >= 8.0)
        assertTrue("Dark Udhari on Card >= 6.0:1", contrast(com.example.ui.theme.KwUdhari, com.example.ui.theme.KwCard) >= 6.0)
        assertTrue("Dark Overdue on Card >= 5.0:1", contrast(com.example.ui.theme.KwOverdue, com.example.ui.theme.KwCard) >= 5.0)
    }

    @Test
    fun formatWeightDoesNotProduceDuplicateKgUnit() {
        val raw = com.example.util.CurrencyUtils.formatWeight(java.math.BigDecimal("50.00"))
        assertEquals("50", raw)
        assertEquals("50 kg", "${com.example.util.CurrencyUtils.formatWeight(java.math.BigDecimal("50.00"))} kg")
        assertEquals("50 kg", com.example.util.CurrencyUtils.formatWeightKg(java.math.BigDecimal("50.00")))
    }

    @Test
    fun budgetSplitApplyLeftoverDoesNotExceedBudget() {
        val initial = com.example.util.splitBudget(
            budget = java.math.BigDecimal("500"),
            items = listOf(
                com.example.util.BudgetSplitItemInput(
                    productId = "p1",
                    productName = "Wheat Bran",
                    ratePerKg = java.math.BigDecimal("33"),
                    availableStockKg = java.math.BigDecimal("500")
                ),
                com.example.util.BudgetSplitItemInput(
                    productId = "p2",
                    productName = "Chana Churi",
                    ratePerKg = java.math.BigDecimal("37"),
                    availableStockKg = java.math.BigDecimal("500")
                )
            ),
            mode = com.example.util.BudgetSplitMode.EQUAL
        )
        val afterLeftover = com.example.util.applyLeftoverToRow(initial, "p1")
        assertTrue(
            "Total actual amount (${afterLeftover.totalActualAmount}) must not exceed budget (${afterLeftover.budget})",
            afterLeftover.totalActualAmount <= afterLeftover.budget
        )
        assertFalse(afterLeftover.isOverBudget)
    }

    @Test
    fun shopAnalyticsTreatsScaledZeroUdhariAsSettled() {
        val customer = com.example.model.Customer(
            id = "c1",
            name = "Customer A",
            totalUdhari = java.math.BigDecimal("0.00")
        )
        val oldSale = com.example.model.SaleEntry(
            id = "s1",
            customerId = "c1",
            productId = "p1",
            quantityKg = java.math.BigDecimal("50"),
            pricePerKgAtSale = java.math.BigDecimal("20"),
            costPerKgAtSale = java.math.BigDecimal("18"),
            totalSalePrice = java.math.BigDecimal("1000"),
            paidAmount = java.math.BigDecimal("0"),
            udhariAmount = java.math.BigDecimal("1000"),
            paymentStatus = com.example.model.PaymentStatus.UNPAID,
            soldByUserId = "u1",
            date = 1_000_000L
        )
        val insights = com.example.util.ShopAnalytics.computeCustomerInsights(
            customers = listOf(customer),
            sales = listOf(oldSale),
            payments = emptyList(),
            nowMillis = 90L * 24L * 3600L * 1000L
        )
        assertEquals(0, insights.first().overdueDays)
        assertFalse(insights.first().isOverdue)
    }

    @Test
    fun groupSalesIntoBillsPreservesSequentialBillNumber() {
        val s1 = com.example.model.SaleEntry(
            id = "s1",
            billNumber = "1005",
            customerId = "c1",
            productId = "p1",
            quantityKg = java.math.BigDecimal("50"),
            pricePerKgAtSale = java.math.BigDecimal("24"),
            costPerKgAtSale = java.math.BigDecimal("20"),
            totalSalePrice = java.math.BigDecimal("1200"),
            paidAmount = java.math.BigDecimal("1200"),
            udhariAmount = java.math.BigDecimal.ZERO,
            paymentStatus = com.example.model.PaymentStatus.PAID,
            soldByUserId = "u1",
            date = 10_000L
        )
        val grouped = com.example.model.groupSalesIntoBills(listOf(s1))
        assertEquals(1, grouped.size)
        assertEquals("1005", grouped.first().billNumber)
    }

    @Test
    fun verifyPinRejectsEmptyHashAndUses120kIterations() {
        assertFalse(com.example.util.SecurityUtils.verifyPin("1234", ""))
        assertFalse(com.example.util.SecurityUtils.verifyPin("1234", "   "))
        val hash = com.example.util.SecurityUtils.hashPin("4321")
        assertTrue(hash.startsWith("PBKDF2$120000$"))
        assertTrue(com.example.util.SecurityUtils.verifyPin("4321", hash))
        assertFalse(com.example.util.SecurityUtils.verifyPin("0000", hash))
    }

    @Test
    fun pinLockoutTracksAttemptsPerUserIndependently() {
        val hash = com.example.util.SecurityUtils.hashPin("1234")
        com.example.util.SecurityUtils.resetLockout("user_a")
        com.example.util.SecurityUtils.resetLockout("user_b")

        repeat(5) {
            com.example.util.SecurityUtils.verifyPinWithLockout(
                pin = "0000",
                storedHash = hash,
                userId = "user_a"
            )
        }
        assertTrue(com.example.util.SecurityUtils.isPinLockedOut("user_a"))
        assertFalse(com.example.util.SecurityUtils.isPinLockedOut("user_b"))
        assertTrue(
            com.example.util.SecurityUtils.verifyPinWithLockout(
                pin = "1234",
                storedHash = hash,
                userId = "user_b"
            ).isSuccess
        )
        com.example.util.SecurityUtils.resetLockout("user_a")
        com.example.util.SecurityUtils.resetLockout("user_b")
    }

    @Test
    fun budgetSplitAmountModeAutoFillsSingleUnlockedRow() {
        val res = com.example.util.splitBudget(
            budget = java.math.BigDecimal("500"),
            items = listOf(
                com.example.util.BudgetSplitItemInput(
                    productId = "p1",
                    productName = "Locked Item",
                    ratePerKg = java.math.BigDecimal("50"),
                    requestedAmount = java.math.BigDecimal("200"),
                    isLocked = true
                ),
                com.example.util.BudgetSplitItemInput(
                    productId = "p2",
                    productName = "Single Unlocked Item",
                    ratePerKg = java.math.BigDecimal("30"),
                    requestedAmount = java.math.BigDecimal.ZERO,
                    isLocked = false
                )
            ),
            mode = com.example.util.BudgetSplitMode.AMOUNT
        )
        assertEquals(0, res.rows[1].targetAmount.compareTo(java.math.BigDecimal("300.00")))
        assertEquals(0, res.rows[1].allocatedKg.compareTo(java.math.BigDecimal("10.000")))
    }

    @Test
    fun budgetSplitApplyLeftoverMatchesAllocatedKgTimesRate() {
        val initial = com.example.util.splitBudget(
            budget = java.math.BigDecimal("500"),
            items = listOf(
                com.example.util.BudgetSplitItemInput(
                    productId = "p1",
                    productName = "Chana",
                    ratePerKg = java.math.BigDecimal("80.00"),
                    availableStockKg = java.math.BigDecimal("500")
                ),
                com.example.util.BudgetSplitItemInput(
                    productId = "p2",
                    productName = "Wheat",
                    ratePerKg = java.math.BigDecimal("35.00"),
                    availableStockKg = java.math.BigDecimal("500")
                ),
                com.example.util.BudgetSplitItemInput(
                    productId = "p3",
                    productName = "Mustard",
                    ratePerKg = java.math.BigDecimal("60.00"),
                    availableStockKg = java.math.BigDecimal("500")
                )
            ),
            mode = com.example.util.BudgetSplitMode.EQUAL
        )
        val after = com.example.util.applyLeftoverToRow(initial, "p1")
        val p1 = after.rows.first { it.productId == "p1" }
        val expectedActual = p1.allocatedKg.multiply(p1.ratePerKg).setScale(2, java.math.RoundingMode.HALF_UP)
        assertEquals(expectedActual, p1.actualAmount)
        assertEquals(
            after.budget.subtract(after.totalActualAmount).setScale(2, java.math.RoundingMode.HALF_UP),
            after.leftoverRupees
        )
    }

    @Test
    fun pinLockoutCannotBeBypassedByJumpingWallClockForwardOrBackward() {
        val hash = com.example.util.SecurityUtils.hashPin("1234")
        val userId = "clock_tamper_user"
        com.example.util.SecurityUtils.resetLockout(userId)

        val baseWallMs = 1_700_000_000_000L
        val baseElapsedMs = 50_000L

        repeat(5) {
            com.example.util.SecurityUtils.verifyPinWithLockout(
                pin = "0000",
                storedHash = hash,
                userId = userId,
                nowMs = baseWallMs,
                elapsedRealtimeMs = baseElapsedMs
            )
        }

        // Advancing wall clock by 10 minutes while monotonic elapsedRealtime only advanced 10 seconds
        // must keep the user locked out!
        assertTrue(
            com.example.util.SecurityUtils.isLockedOut(
                nowMs = baseWallMs + 10 * 60 * 1000L,
                userId = userId,
                elapsedRealtimeMs = baseElapsedMs + 10_000L
            )
        )

        // Rolling wall clock backwards by 1 hour also keeps the user locked out
        assertTrue(
            com.example.util.SecurityUtils.isLockedOut(
                nowMs = baseWallMs - 60 * 60 * 1000L,
                userId = userId,
                elapsedRealtimeMs = baseElapsedMs + 15_000L
            )
        )

        com.example.util.SecurityUtils.resetLockout(userId)
    }

    @Test
    fun multiCandidatePinCheckCountsOnlyOneFailurePerEnteredPin() {
        val lockoutKey = "multi_candidate_lockout"
        com.example.util.SecurityUtils.resetLockout(lockoutKey)

        val candidateHashes = listOf(
            com.example.util.SecurityUtils.hashPin("1111"),
            com.example.util.SecurityUtils.hashPin("2222"),
            com.example.util.SecurityUtils.hashPin("3333")
        )

        // Two wrong entries across 3 candidates must only record 2 failed attempts (not 6!),
        // so the 3rd candidate's valid PIN ("3333") must still succeed on the 3rd try.
        repeat(2) {
            val matched = candidateHashes.any { com.example.util.SecurityUtils.verifyPin("9999", it) }
            assertFalse(matched)
            val res = com.example.util.SecurityUtils.recordFailedPinAttempt(userId = lockoutKey)
            assertFalse("Should not be locked out after ${it + 1} wrong tries", res.isLockedOut)
        }
        assertEquals(2, com.example.util.SecurityUtils.getFailedAttempts(lockoutKey))
        assertFalse(com.example.util.SecurityUtils.isPinLockedOut(lockoutKey))

        // Now entering the 3rd candidate's correct PIN succeeds
        val thirdCandidateMatched = candidateHashes.any { com.example.util.SecurityUtils.verifyPin("3333", it) }
        assertTrue(thirdCandidateMatched)
        com.example.util.SecurityUtils.resetLockout(lockoutKey)
    }

    @Test
    fun devicePinUnlockLockout_preventsUserSwitchingBypass() {
        val deviceLockoutKey = "device_pin_unlock"
        val userAKey = "staff_user_a"
        val userBKey = "staff_user_b"
        com.example.util.SecurityUtils.resetLockout(deviceLockoutKey)
        com.example.util.SecurityUtils.resetLockout(userAKey)
        com.example.util.SecurityUtils.resetLockout(userBKey)

        // 3 wrong attempts with user A selected
        repeat(3) {
            val dRes = com.example.util.SecurityUtils.recordFailedPinAttempt(userId = deviceLockoutKey)
            com.example.util.SecurityUtils.recordFailedPinAttempt(userId = userAKey)
            assertFalse(dRes.isLockedOut)
        }

        // Switch selected user to user B and make 2 more wrong attempts -> total 5 on device -> locked out!
        val fourthDeviceRes = com.example.util.SecurityUtils.recordFailedPinAttempt(userId = deviceLockoutKey)
        com.example.util.SecurityUtils.recordFailedPinAttempt(userId = userBKey)
        assertFalse(fourthDeviceRes.isLockedOut)

        val fifthDeviceRes = com.example.util.SecurityUtils.recordFailedPinAttempt(userId = deviceLockoutKey)
        com.example.util.SecurityUtils.recordFailedPinAttempt(userId = userBKey)
        assertTrue("5th failed attempt across switched users must lock the device", fifthDeviceRes.isLockedOut)
        assertTrue(fifthDeviceRes.remainingLockoutSeconds > 0L)
        assertTrue(com.example.util.SecurityUtils.isPinLockedOut(deviceLockoutKey))

        com.example.util.SecurityUtils.resetLockout(deviceLockoutKey)
        com.example.util.SecurityUtils.resetLockout(userAKey)
        com.example.util.SecurityUtils.resetLockout(userBKey)
    }

    @Test
    fun shopAnalyticsCountsConsolidatedBillsInsteadOfLineItems() {
        val customer = com.example.model.Customer(
            id = "c_multi_item",
            name = "Multi Item Buyer",
            totalUdhari = java.math.BigDecimal("100.00")
        )
        // One bill (#1010) containing 5 different line items
        val lineItemsOnSameBill = (1..5).map { idx ->
            com.example.model.SaleEntry(
                id = "sale_item_$idx",
                billNumber = "1010",
                customerId = "c_multi_item",
                productId = "p_$idx",
                quantityKg = java.math.BigDecimal("10"),
                pricePerKgAtSale = java.math.BigDecimal("20"),
                costPerKgAtSale = java.math.BigDecimal("15"),
                totalSalePrice = java.math.BigDecimal("200"),
                paidAmount = if (idx == 1) java.math.BigDecimal("900") else java.math.BigDecimal.ZERO,
                udhariAmount = if (idx == 1) java.math.BigDecimal("100") else java.math.BigDecimal.ZERO,
                paymentStatus = com.example.model.PaymentStatus.PARTIAL,
                soldByUserId = "u1",
                date = 50_000L
            )
        }
        val insights = com.example.util.ShopAnalytics.computeCustomerInsights(
            customers = listOf(customer),
            sales = lineItemsOnSameBill,
            payments = emptyList(),
            nowMillis = 100_000L
        )
        val insight = insights.first()
        // 5 line items on the same bill #1010 must count as 1 consolidated order, not 5 orders
        assertEquals(1, insight.orderCount)
        assertEquals(0, insight.totalPurchased.compareTo(java.math.BigDecimal("1000")))
        assertEquals(0, insight.totalPaid.compareTo(java.math.BigDecimal("900")))
    }

    @Test
    fun verifyPinRejectsLegacySha256AndRequiresPbkdf2() {
        val pin = "4829"
        val pbkdf2Hash = com.example.util.SecurityUtils.hashPin(pin)
        assertTrue(pbkdf2Hash.startsWith("PBKDF2$"))
        assertTrue(com.example.util.SecurityUtils.verifyPin(pin, pbkdf2Hash))
        assertFalse(com.example.util.SecurityUtils.verifyPin("0000", pbkdf2Hash))

        // Unsalted SHA-256 hex of "4829" must be rejected now that legacy SHA-256 support is removed
        val sha256Hex = java.security.MessageDigest.getInstance("SHA-256")
            .digest(pin.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertFalse("Legacy unsalted SHA-256 hex hash must be rejected", com.example.util.SecurityUtils.verifyPin(pin, sha256Hex))
    }

    @Test
    fun csvCellSanitizationNeutralizesFormulaPayloadsAndEscapesQuotes() {
        assertEquals("'=SUM(A1:A2)", com.example.util.BackupExportUtil.sanitizeCsvCell("=SUM(A1:A2)"))
        assertEquals("'+12345", com.example.util.BackupExportUtil.sanitizeCsvCell("+12345"))
        assertEquals("'-cmd|' /C calc'!A0", com.example.util.BackupExportUtil.sanitizeCsvCell("-cmd|' /C calc'!A0"))
        assertEquals("'@IMPORTXML()", com.example.util.BackupExportUtil.sanitizeCsvCell("@IMPORTXML()"))
        assertEquals("Customer \"\"Quote\"\"", com.example.util.BackupExportUtil.sanitizeCsvCell("Customer \"Quote\""))
    }

    @Test
    fun customerNegativeOpeningUdhariPreservesAdvanceBalance() {
        val rawMeta = com.example.model.Customer.serializeCustomerMeta(
            phones = listOf(com.example.model.TaggedMobileNumber("9000000001", "Self")),
            notes = "Paid advance",
            openingUdhari = java.math.BigDecimal("-500.00")
        )
        val customer = com.example.model.Customer(
            id = "c_adv",
            name = "Advance Customer",
            phonesJson = rawMeta
        )
        assertEquals(0, customer.getOpeningUdhari().compareTo(java.math.BigDecimal("-500.00")))
        assertEquals("Paid advance", customer.getNotes())
    }

    @Test
    fun shopAnalyticsTreatsZeroCreditLimitAsNoLimit() {
        val customerNoLimit = com.example.model.Customer(
            id = "c_nolimit",
            name = "Zero Limit Default Customer",
            creditLimit = java.math.BigDecimal.ZERO,
            totalUdhari = java.math.BigDecimal("2500.00")
        )
        val customerWithLimit = com.example.model.Customer(
            id = "c_limit",
            name = "Capped Customer",
            creditLimit = java.math.BigDecimal("2000.00"),
            totalUdhari = java.math.BigDecimal("2500.00")
        )
        val insights = com.example.util.ShopAnalytics.computeCustomerInsights(
            customers = listOf(customerNoLimit, customerWithLimit),
            sales = emptyList(),
            payments = emptyList(),
            nowMillis = 100_000L
        )
        val noLimitInsight = insights.first { it.customer.id == "c_nolimit" }
        val withLimitInsight = insights.first { it.customer.id == "c_limit" }
        assertFalse("creditLimit == 0 must mean no limit is configured", noLimitInsight.isOverCreditLimit)
        assertTrue("creditLimit > 0 and exceeded by totalUdhari must flag isOverCreditLimit", withLimitInsight.isOverCreditLimit)
    }

    @Test
    fun subLockoutFailedPinAttemptsDecayAfterFifteenMinutes() {
        val userId = "decay_test_user"
        com.example.util.SecurityUtils.resetLockout(userId)
        val t0 = 1_700_000_000_000L

        // 4 wrong attempts at t0 (1 short of the 5-attempt lockout threshold)
        repeat(4) {
            val res = com.example.util.SecurityUtils.recordFailedPinAttempt(userId = userId, nowMs = t0, elapsedRealtimeMs = 10_000L)
            assertFalse(res.isLockedOut)
        }
        assertEquals(4, com.example.util.SecurityUtils.getFailedAttempts(userId))

        // 16 minutes later, a single typo must decay the stale 4-attempt counter and count as attempt #1 (not lock out!)
        val t16MinLater = t0 + 16 * 60 * 1000L
        val resAfterDecay = com.example.util.SecurityUtils.recordFailedPinAttempt(
            userId = userId,
            nowMs = t16MinLater,
            elapsedRealtimeMs = 10_000L + 16 * 60 * 1000L
        )
        assertFalse("Attempt after 15-minute decay window must not trigger lockout", resAfterDecay.isLockedOut)
        assertEquals(1, com.example.util.SecurityUtils.getFailedAttempts(userId))
        com.example.util.SecurityUtils.resetLockout(userId)
    }

    @Test
    fun groupSalesIntoBillsSeparatesCollidingBillNumbersFromDifferentDevices() {
        val s1 = com.example.model.SaleEntry(
            id = "s1",
            billNumber = "1001",
            customerId = "c1",
            productId = "p1",
            quantityKg = java.math.BigDecimal("10"),
            pricePerKgAtSale = java.math.BigDecimal("30"),
            costPerKgAtSale = java.math.BigDecimal("25"),
            totalSalePrice = java.math.BigDecimal("300"),
            paidAmount = java.math.BigDecimal("300"),
            udhariAmount = java.math.BigDecimal.ZERO,
            paymentStatus = com.example.model.PaymentStatus.PAID,
            soldByUserId = "device_a",
            date = 100_000L
        )
        val s2 = s1.copy(
            id = "s2",
            soldByUserId = "device_b",
            date = 500_000L
        )
        val grouped = com.example.model.groupSalesIntoBills(listOf(s1, s2))
        assertEquals("Sales with colliding billNumber from different sellers/timestamps must not merge into one bill", 2, grouped.size)
    }

    @Test
    fun khataWiseComponentGuidelinesV21HelpersAndTokens() {
        // Surface tokens (§19) in Light & Dark modes
        KwThemeState.isDark = false
        assertEquals(Color(0xFFFFFFFF), com.example.ui.theme.KwSelected)
        assertEquals(Color(0xFFD6CFC1), com.example.ui.theme.KwBorderStrong)
        assertEquals(com.example.ui.theme.KwTextMuted, com.example.ui.components.kwAmountColorForState(com.example.ui.components.KwMoneyState.CLEAR))
        assertEquals(com.example.ui.theme.KwText, com.example.ui.components.kwAmountColorForState(com.example.ui.components.KwMoneyState.HAS_UDHARI))
        assertEquals(com.example.ui.theme.KwOverdue, com.example.ui.components.kwAmountColorForState(com.example.ui.components.KwMoneyState.OVERDUE))

        KwThemeState.isDark = true
        assertEquals(Color(0xFF28332E), com.example.ui.theme.KwSelected)
        assertEquals(Color(0xFF33413A), com.example.ui.theme.KwBorderStrong)
        assertEquals(com.example.ui.theme.KwTextMuted, com.example.ui.components.kwAmountColorForState(com.example.ui.components.KwMoneyState.CLEAR))
        assertEquals(com.example.ui.theme.KwText, com.example.ui.components.kwAmountColorForState(com.example.ui.components.KwMoneyState.HAS_UDHARI))
        assertEquals(com.example.ui.theme.KwOverdue, com.example.ui.components.kwAmountColorForState(com.example.ui.components.KwMoneyState.OVERDUE))

        // Layout & radius constants (§2 & §19)
        assertEquals(20, com.example.ui.theme.KwTokens.SCREEN_PADDING_DP)
        assertEquals(14, com.example.ui.theme.KwTokens.RADIUS_CONTROL_DP)
        assertEquals(18, com.example.ui.theme.KwTokens.RADIUS_CARD_DP)
        assertEquals(24, com.example.ui.theme.KwTokens.RADIUS_SHEET_DP)
        assertEquals(48, com.example.ui.theme.KwTokens.BUTTON_HEIGHT_DP)
        assertEquals(52, com.example.ui.theme.KwTokens.INPUT_HEIGHT_DP)
        assertEquals(44, com.example.ui.theme.KwTokens.STEPPER_BTN_DP)
        assertEquals(72, com.example.ui.theme.KwTokens.LIST_ROW_MIN_HEIGHT_DP)

        // Customer Line 2 puts S/o FatherName first, then village (§10)
        assertEquals(
            "S/o Guardian A · Village A",
            com.example.ui.components.formatCustomerSubLine("Guardian A", "Village A", "9000000001")
        )
        assertEquals(
            "S/o Guardian A · Village A",
            com.example.ui.components.formatCustomerSubLine("S/o Guardian A", "Village A")
        )
        assertEquals(
            "Village A · 9000000001",
            com.example.ui.components.formatCustomerSubLine("", "Village A", "9000000001")
        )

        // Hindi & English typography equality (§3): Devanagari gets 1.05x size & 1.5x line-height
        assertTrue(com.example.ui.theme.containsDevanagari("बोरी"))
        assertFalse(com.example.ui.theme.containsDevanagari("Bags"))
        val baseStyle = androidx.compose.ui.text.TextStyle(
            fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp),
            lineHeight = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp)
        )
        val hindiStyle = baseStyle.forBilingualText("बोरी")
        assertEquals(14f * 1.05f, hindiStyle.fontSize.value, 0.01f)
        assertEquals(14f * 1.05f * 1.5f, hindiStyle.lineHeight.value, 0.05f)
        val englishStyle = baseStyle.forBilingualText("Bags")
        assertEquals(14f, englishStyle.fontSize.value, 0.01f)
    }

    @Test
    fun testLedgerCustomerFormattingAndFiltering() {
        // Title-case normalization for Latin names while preserving Devanagari and intentional acronyms
        assertEquals("Sample Name", com.example.ui.components.normalizeDisplayName("sample name"))
        assertEquals("Guardian A", com.example.ui.components.normalizeDisplayName("  guardian   a "))
        assertEquals("सैंपल नाम", com.example.ui.components.normalizeDisplayName("सैंपल नाम"))
        assertEquals("ABC Agro", com.example.ui.components.normalizeDisplayName("ABC agro"))

        // Relation prefixes (S/o, W/o, D/o, C/o) format & form round-trip
        assertEquals("S/o Guardian A", com.example.ui.components.formatRelationName("guardian a"))
        assertEquals("W/o Guardian B", com.example.ui.components.formatRelationName("w/o guardian b"))
        assertEquals("D/o Guardian C", com.example.ui.components.formatRelationName("D/o guardian c"))
        assertEquals("C/o Sample Store", com.example.ui.components.formatRelationName("c/o sample store"))
        assertEquals("W/o Guardian B · Village A", com.example.ui.components.formatCustomerSubLine("w/o guardian b", "village a"))

        assertEquals("S/o" to "Guardian A", com.example.ui.components.splitRelationPrefix("Guardian A"))
        assertEquals("W/o" to "Guardian B", com.example.ui.components.splitRelationPrefix("W/o Guardian B"))
        assertEquals("Guardian A", com.example.ui.components.encodeRelationName("S/o", "guardian a"))
        assertEquals("W/o Guardian B", com.example.ui.components.encodeRelationName("W/o", "guardian b"))
        assertEquals("D/o Guardian C", com.example.ui.components.encodeRelationName("D/o", "guardian c"))
        assertEquals("C/o Guardian D", com.example.ui.components.encodeRelationName("C/o", "guardian d"))
        assertEquals("", com.example.ui.components.encodeRelationName("W/o", "   "))

        // Deterministic pastel avatar tints distinguish same-initial adjacent customers (Customer A vs Customer B)
        val custALight = com.example.ui.components.customerAvatarColors("Customer A", isDarkTheme = false)
        val custBLight = com.example.ui.components.customerAvatarColors("Customer B", isDarkTheme = false)
        assertEquals(custALight, com.example.ui.components.customerAvatarColors("customer a ", isDarkTheme = false))
        assertNotEquals(custALight, custBLight)
        assertNotEquals(
            com.example.ui.components.customerAvatarColors("Customer A", isDarkTheme = true),
            com.example.ui.components.customerAvatarColors("Customer B", isDarkTheme = true)
        )

        // Compact ledger status badge labels (English + Hindi)
        assertEquals("Settled", com.example.ui.ledger.formatCompactLedgerBadge(true, null, false, false, false))
        assertEquals("चुकता", com.example.ui.ledger.formatCompactLedgerBadge(true, null, false, false, true))
        assertEquals("Overdue 10d", com.example.ui.ledger.formatCompactLedgerBadge(false, 10, false, false, false))
        assertEquals("Due today", com.example.ui.ledger.formatCompactLedgerBadge(false, 0, false, false, false))
        assertEquals("Due 3d", com.example.ui.ledger.formatCompactLedgerBadge(false, -3, false, false, false))
        assertEquals("Over limit", com.example.ui.ledger.formatCompactLedgerBadge(false, null, true, false, false))
        assertEquals("Overdue", com.example.ui.ledger.formatCompactLedgerBadge(false, null, false, true, false))
        assertEquals("Due", com.example.ui.ledger.formatCompactLedgerBadge(false, null, false, false, false))

        // Overdue filter logic matches summary pill criteria
        val todayStart = com.example.util.ShopAnalytics.getStartOfTodayMillis(System.currentTimeMillis())
        val twoDaysAgo = todayStart - 2L * 24L * 60L * 60L * 1000L
        val tomorrow = todayStart + 2L * 24L * 60L * 60L * 1000L
        val criticalThreshold = java.math.BigDecimal("5000")

        val settledWithPastPromise = com.example.model.Customer(
            name = "Customer A",
            totalUdhari = java.math.BigDecimal.ZERO,
            promiseDate = twoDaysAgo
        )
        val overduePromiseCust = com.example.model.Customer(
            name = "Customer B",
            totalUdhari = java.math.BigDecimal("600"),
            promiseDate = twoDaysAgo
        )
        val regularDueCust = com.example.model.Customer(
            name = "Customer C",
            totalUdhari = java.math.BigDecimal("600"),
            promiseDate = tomorrow
        )
        val overLimitCust = com.example.model.Customer(
            name = "Customer D",
            totalUdhari = java.math.BigDecimal("2500"),
            creditLimit = java.math.BigDecimal("2000")
        )
        val criticalCust = com.example.model.Customer(
            name = "Customer E",
            totalUdhari = java.math.BigDecimal("5500")
        )

        assertFalse(com.example.ui.ledger.isCustomerOverdueForLedger(settledWithPastPromise, criticalThreshold, todayStart))
        assertTrue(com.example.ui.ledger.isCustomerOverdueForLedger(overduePromiseCust, criticalThreshold, todayStart))
        assertFalse(com.example.ui.ledger.isCustomerOverdueForLedger(regularDueCust, criticalThreshold, todayStart))
        assertTrue(com.example.ui.ledger.isCustomerOverdueForLedger(overLimitCust, criticalThreshold, todayStart))
        assertTrue(com.example.ui.ledger.isCustomerOverdueForLedger(criticalCust, criticalThreshold, todayStart))
    }

    @Test
    fun testCollectionsUnifiedSummaryAndUpcomingSections() {
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 15, 14, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfToday = com.example.util.ShopAnalytics.getStartOfTodayMillis(now)
        val endOfToday = com.example.util.ShopAnalytics.getEndOfDayMillis(startOfToday)
        val yesterday = com.example.util.ShopAnalytics.addCalendarDays(startOfToday, -2)
        val in3Days = com.example.util.ShopAnalytics.addCalendarDays(startOfToday, 3)
        val in30Days = com.example.util.ShopAnalytics.addCalendarDays(startOfToday, 30)
        val earlierThisMonth = com.example.util.ShopAnalytics.addCalendarDays(startOfToday, -5)
        val lastMonth = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 20, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val overdueCust = com.example.model.Customer(
            id = "c1",
            name = "Customer B",
            totalUdhari = java.math.BigDecimal("600"),
            promiseDate = yesterday
        )
        val todayCust = com.example.model.Customer(
            id = "c2",
            name = "Customer C",
            totalUdhari = java.math.BigDecimal("400"),
            promiseDate = startOfToday + 3600_000L
        )
        val dueSoonCust = com.example.model.Customer(
            id = "c3",
            name = "Customer D",
            totalUdhari = java.math.BigDecimal("1000"),
            promiseDate = in3Days
        )
        val dueFarFutureCust = com.example.model.Customer(
            id = "c4",
            name = "Customer E",
            totalUdhari = java.math.BigDecimal("2500"),
            promiseDate = in30Days
        )
        val noDateCust = com.example.model.Customer(
            id = "c5",
            name = "Customer A",
            totalUdhari = java.math.BigDecimal("900"),
            promiseDate = null
        )
        val settledCust = com.example.model.Customer(
            id = "c6",
            name = "Customer F",
            totalUdhari = java.math.BigDecimal.ZERO,
            promiseDate = null
        )
        val deletedCust = com.example.model.Customer(
            id = "c7",
            name = "Deleted",
            totalUdhari = java.math.BigDecimal("5000"),
            promiseDate = yesterday,
            isDeleted = true
        )

        val customers = listOf(overdueCust, todayCust, dueSoonCust, dueFarFutureCust, noDateCust, settledCust, deletedCust)
        val buckets = com.example.ui.collections.partitionCollectionsCustomers(customers, startOfToday, endOfToday)

        // Overdue & Today buckets
        assertEquals(listOf("c1"), buckets.overdue.map { it.id })
        assertEquals(0, java.math.BigDecimal("600").compareTo(buckets.overdueTotal))
        assertEquals(listOf("c2"), buckets.today.map { it.id })
        assertEquals(0, java.math.BigDecimal("400").compareTo(buckets.todayTotal))

        // Due later includes ALL future dates (3 days AND 30 days ahead), sorted chronologically
        assertEquals(listOf("c3", "c4"), buckets.dueLater.map { it.id })
        assertEquals(0, java.math.BigDecimal("3500").compareTo(buckets.dueLaterTotal))

        // No-date customers are kept strictly separate from dated dueLater total & trigger amber dot
        assertEquals(listOf("c5"), buckets.noDate.map { it.id })
        assertEquals(0, java.math.BigDecimal("900").compareTo(buckets.noDateTotal))
        assertTrue(buckets.hasNoDateCustomers)

        // Overview summary combines Total udhari, Overdue, Received today, and Received this month
        val payments = listOf(
            com.example.model.PaymentEntry(id = "p1", customerId = "c1", amount = java.math.BigDecimal("300"), date = now, collectedByUserId = "u1"),
            com.example.model.PaymentEntry(id = "p2", customerId = "c2", amount = java.math.BigDecimal("700"), date = earlierThisMonth, collectedByUserId = "u1"),
            com.example.model.PaymentEntry(id = "p3", customerId = "c3", amount = java.math.BigDecimal("500"), date = lastMonth, collectedByUserId = "u1"),
            com.example.model.PaymentEntry(id = "p4", customerId = "c1", amount = java.math.BigDecimal("999"), date = now, collectedByUserId = "u1", isDeleted = true)
        )
        val overview = com.example.ui.collections.computeCollectionsOverviewMetrics(customers, payments, now, buckets)
        assertEquals(0, java.math.BigDecimal("5400").compareTo(overview.totalUdhari))
        assertEquals(5, overview.dueAccountsCount)
        assertEquals(0, java.math.BigDecimal("600").compareTo(overview.overdueTotal))
        assertEquals(1, overview.overdueCount)
        assertEquals(0, java.math.BigDecimal("300").compareTo(overview.receivedTodayTotal))
        assertEquals(1, overview.receivedTodayCount)
        assertEquals(0, java.math.BigDecimal("1000").compareTo(overview.receivedMonthTotal))
        assertEquals(2, overview.receivedMonthCount)

        // Remind all only shows when the active tab actually has remindable customers (no-date alone does NOT trigger Remind all)
        assertTrue(com.example.ui.collections.shouldShowRemindAll(com.example.ui.collections.CollectionsTab.OVERDUE, buckets))
        assertTrue(com.example.ui.collections.shouldShowRemindAll(com.example.ui.collections.CollectionsTab.TODAY, buckets))
        assertTrue(com.example.ui.collections.shouldShowRemindAll(com.example.ui.collections.CollectionsTab.UPCOMING, buckets))

        val onlyNoDateBuckets = com.example.ui.collections.partitionCollectionsCustomers(listOf(noDateCust), startOfToday, endOfToday)
        assertFalse(com.example.ui.collections.shouldShowRemindAll(com.example.ui.collections.CollectionsTab.OVERDUE, onlyNoDateBuckets))
        assertFalse(com.example.ui.collections.shouldShowRemindAll(com.example.ui.collections.CollectionsTab.TODAY, onlyNoDateBuckets))
        assertFalse(com.example.ui.collections.shouldShowRemindAll(com.example.ui.collections.CollectionsTab.UPCOMING, onlyNoDateBuckets))
        assertTrue(onlyNoDateBuckets.hasNoDateCustomers)

        // Udhari since formatting
        val dec4 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 4, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals("Udhari since 4 Dec", com.example.ui.collections.formatUdhariSinceLabel(dec4, isHindi = false))
        assertEquals("4 Dec से उधारी", com.example.ui.collections.formatUdhariSinceLabel(dec4, isHindi = true))

        // Decluttered 3-line customer card builder skips missing lines and normalizes prefixes/casing
        val fullLines = com.example.ui.ledger.buildCustomerCardTextLines(
            com.example.model.Customer(name = "sample buyer", fatherName = "w/o guardian a", village = "village a")
        )
        assertEquals("Sample Buyer", fullLines.fullName)
        assertEquals("W/o Guardian A", fullLines.relationLine)
        assertEquals("Village A", fullLines.addressLine)

        val nameOnlyLines = com.example.ui.ledger.buildCustomerCardTextLines(
            com.example.model.Customer(name = "second buyer", fatherName = "", village = "")
        )
        assertEquals("Second Buyer", nameOnlyLines.fullName)
        assertEquals("", nameOnlyLines.relationLine)
        assertEquals("", nameOnlyLines.addressLine)

        // Screen-reader labels for the 3 distinct status icons
        assertEquals("Overdue", com.example.ui.ledger.customerStatusIconLabel(com.example.ui.components.KwMoneyState.OVERDUE, false))
        assertEquals("Due", com.example.ui.ledger.customerStatusIconLabel(com.example.ui.components.KwMoneyState.HAS_UDHARI, false))
        assertEquals("Clear", com.example.ui.ledger.customerStatusIconLabel(com.example.ui.components.KwMoneyState.CLEAR, false))
        assertEquals("बकाया", com.example.ui.ledger.customerStatusIconLabel(com.example.ui.components.KwMoneyState.OVERDUE, true))
        assertEquals("उधारी बाकी", com.example.ui.ledger.customerStatusIconLabel(com.example.ui.components.KwMoneyState.HAS_UDHARI, true))
        assertEquals("चुकता", com.example.ui.ledger.customerStatusIconLabel(com.example.ui.components.KwMoneyState.CLEAR, true))
    }

    @Test
    fun testContactsDirectorySharedForLedger() {
        val c1 = com.example.model.Customer(
            id = "c1",
            name = "party a",
            fatherName = "w/o guardian a",
            village = "village a",
            phone = "+91 90000 00001",
            totalUdhari = java.math.BigDecimal("1200")
        )
        val c2 = com.example.model.Customer(
            id = "c2",
            name = "alpha one",
            fatherName = "guardian b",
            village = "village b",
            phone = "9000000002"
        )
        val deleted = com.example.model.Customer(
            id = "c3",
            name = "deleted user",
            village = "village a",
            isDeleted = true
        )
        val list = listOf(c1, c2, deleted)

        // Subline formats relation & village without any money clutter
        assertEquals(
            "W/o Guardian A · Village A",
            com.example.ui.ledger.formatContactDirectorySubLine(c1)
        )

        // Village chips exclude deleted customers
        val chips = com.example.ui.ledger.buildContactsVillageChips(list)
        assertEquals(2, chips.first().count) // All · 2
        assertNull(chips.first().key)
        assertEquals(setOf("village a", "village b"), chips.drop(1).map { it.key }.toSet())

        // Filter searches by phone digits & village chip
        assertEquals(
            listOf("c1"),
            com.example.ui.ledger.filterContactsDirectory(list, "9000000001", null).map { it.id }
        )
        assertEquals(
            listOf("c2"),
            com.example.ui.ledger.filterContactsDirectory(list, "", "village b").map { it.id }
        )

        // Alpha grouping (A-Z) and recently billed sort
        val alphaSections = com.example.ui.ledger.buildContactsSections(
            filteredCustomers = listOf(c1, c2),
            sortOption = com.example.ui.ledger.ContactsSortOption.NAME_AZ
        )
        assertEquals(listOf("A", "P"), alphaSections.map { it.headerTitle })
        assertTrue(com.example.ui.ledger.ContactsSortOption.NAME_AZ.showsAlphaRail)

        val sales = listOf(
            com.example.model.SaleEntry(
                id = "s1",
                customerId = "c2",
                productId = "p1",
                quantityKg = java.math.BigDecimal("10"),
                pricePerKgAtSale = java.math.BigDecimal("20"),
                costPerKgAtSale = java.math.BigDecimal("18"),
                totalSalePrice = java.math.BigDecimal("200"),
                paidAmount = java.math.BigDecimal("200"),
                udhariAmount = java.math.BigDecimal.ZERO,
                paymentStatus = com.example.model.PaymentStatus.PAID,
                soldByUserId = "u1",
                date = 2000L
            ),
            com.example.model.SaleEntry(
                id = "s2",
                customerId = "c1",
                productId = "p1",
                quantityKg = java.math.BigDecimal("10"),
                pricePerKgAtSale = java.math.BigDecimal("20"),
                costPerKgAtSale = java.math.BigDecimal("18"),
                totalSalePrice = java.math.BigDecimal("200"),
                paidAmount = java.math.BigDecimal("200"),
                udhariAmount = java.math.BigDecimal.ZERO,
                paymentStatus = com.example.model.PaymentStatus.PAID,
                soldByUserId = "u1",
                date = 5000L
            )
        )
        val lastBilled = com.example.ui.ledger.buildCustomerLastBilledMap(sales)
        val recentBilledSections = com.example.ui.ledger.buildContactsSections(
            filteredCustomers = listOf(c1, c2),
            sortOption = com.example.ui.ledger.ContactsSortOption.RECENTLY_BILLED,
            lastBilledByCustomerId = lastBilled
        )
        assertEquals(listOf("c1", "c2"), recentBilledSections.single().customers.map { it.id })
    }
}


