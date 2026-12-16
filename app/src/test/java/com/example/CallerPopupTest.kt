package com.example

import com.example.callerpopup.CallDirection
import com.example.callerpopup.CallerIndexEntry
import com.example.callerpopup.CallerPopupConfig
import com.example.callerpopup.CallerPopupDeduplicator
import com.example.callerpopup.CallerPopupLogic
import com.example.callerpopup.CallerPopupPayload
import com.example.model.Customer
import com.example.model.TaggedMobileNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallerPopupTest {

    @Test
    fun normalizePhoneToLast10Digits_matchesAllIndianFormatsAndRejectsShortOrHidden() {
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("9876543210"))
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("+919876543210"))
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("919876543210"))
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("09876543210"))
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("+91 98765-43210"))
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("0 98765 43210"))
        assertEquals("9876543210", CallerPopupLogic.normalizePhoneToLast10Digits("0091 98765 43210"))

        // Numbers shorter than 10 digits or blank/hidden must not match (§2.1)
        assertNull(CallerPopupLogic.normalizePhoneToLast10Digits(null))
        assertNull(CallerPopupLogic.normalizePhoneToLast10Digits(""))
        assertNull(CallerPopupLogic.normalizePhoneToLast10Digits("   "))
        assertNull(CallerPopupLogic.normalizePhoneToLast10Digits("123456789"))
        assertNull(CallerPopupLogic.normalizePhoneToLast10Digits("0000123456"))
    }

    @Test
    fun buildPhoneIndex_excludesDeletedAndPicksMostRecentlyBilledOnDuplicate() {
        val rahul = Customer(
            id = "c1",
            name = "Rahul",
            fatherName = "Ramesh",
            phone = "+91 98765 43210",
            phonesJson = Customer.serializeCustomerMeta(
                phones = listOf(
                    TaggedMobileNumber("+91 98765 43210", "Self"),
                    TaggedMobileNumber("098111-22233", "Father")
                )
            ),
            village = "Gohra",
            updatedAt = 1000L
        )
        val duplicateOlderBill = Customer(
            id = "c2",
            name = "Ramu",
            fatherName = "Suresh",
            phone = "9876543210",
            village = "Aaghapur",
            updatedAt = 2000L
        )
        val deletedCustomer = Customer(
            id = "c3",
            name = "Deleted Person",
            phone = "9999988888",
            village = "Gohra",
            isDeleted = true
        )

        val index = CallerPopupLogic.buildPhoneIndex(
            customers = listOf(rahul, duplicateOlderBill, deletedCustomer),
            lastBilledByCustomerId = mapOf(
                "c1" to 5000L, // Rahul billed more recently than Ramu
                "c2" to 3000L
            )
        )

        // Shared number resolves to Rahul (most recently billed)
        val shared = index["9876543210"]
        assertNotNull(shared)
        assertEquals("c1", shared!!.customerId)
        assertEquals("Rahul", shared.name)
        assertEquals("Ramesh", shared.fatherName)
        assertEquals("Gohra", shared.village)

        // Secondary tagged number also indexed
        val secondary = index["9811122233"]
        assertNotNull(secondary)
        assertEquals("c1", secondary!!.customerId)

        // Deleted customer excluded immediately (§7)
        assertNull(index["9999988888"])
    }

    @Test
    fun findDuplicateNumbers_warnsOnOtherCustomerAndIgnoresSelfWhenEditing() {
        val existing = listOf(
            Customer(id = "c1", name = "Rahul", phone = "+91 98765 43210", village = "Gohra"),
            Customer(id = "c2", name = "Sumit", phone = "9812345678", village = "Aaghapur")
        )

        // Adding a new customer with Rahul's number triggers warning
        val matchesNew = CallerPopupLogic.findDuplicateNumbers(
            enteredNumbers = listOf("09876543210"),
            existingCustomers = existing,
            excludeCustomerId = null
        )
        assertEquals(1, matchesNew.size)
        assertEquals("c1", matchesNew.first().existingCustomer.id)

        // Editing Rahul's own record does not self-warn
        val matchesSelf = CallerPopupLogic.findDuplicateNumbers(
            enteredNumbers = listOf("9876543210"),
            existingCustomers = existing,
            excludeCustomerId = "c1"
        )
        assertTrue(matchesSelf.isEmpty())
    }

    @Test
    fun shouldShowPopup_enforcesMasterDirectionLockScreenAndMatchRules() {
        val entry = CallerIndexEntry("c1", "Rahul", "Ramesh", "Gohra")
        val defaultConfig = CallerPopupConfig()

        assertTrue(CallerPopupLogic.shouldShowPopup(defaultConfig, CallDirection.INCOMING, false, entry))
        assertTrue(CallerPopupLogic.shouldShowPopup(defaultConfig, CallDirection.OUTGOING, false, entry))
        assertTrue(CallerPopupLogic.shouldShowPopup(defaultConfig, CallDirection.INCOMING, true, entry))

        // Unknown / private number -> never show
        assertFalse(CallerPopupLogic.shouldShowPopup(defaultConfig, CallDirection.INCOMING, false, null))

        // Master Off -> never show
        val masterOff = defaultConfig.copy(enabled = false)
        assertFalse(CallerPopupLogic.shouldShowPopup(masterOff, CallDirection.INCOMING, false, entry))
        assertFalse(CallerPopupLogic.shouldShowPopup(masterOff, CallDirection.OUTGOING, false, entry))

        // Incoming Off -> incoming hidden, outgoing shown
        val incomingOff = defaultConfig.copy(showIncoming = false)
        assertFalse(CallerPopupLogic.shouldShowPopup(incomingOff, CallDirection.INCOMING, false, entry))
        assertTrue(CallerPopupLogic.shouldShowPopup(incomingOff, CallDirection.OUTGOING, false, entry))

        // Outgoing Off -> outgoing hidden, incoming shown
        val outgoingOff = defaultConfig.copy(showOutgoing = false)
        assertTrue(CallerPopupLogic.shouldShowPopup(outgoingOff, CallDirection.INCOMING, false, entry))
        assertFalse(CallerPopupLogic.shouldShowPopup(outgoingOff, CallDirection.OUTGOING, false, entry))

        // Lock screen Off -> hidden when locked, shown when unlocked
        val lockOff = defaultConfig.copy(showOnLockScreen = false)
        assertFalse(CallerPopupLogic.shouldShowPopup(lockOff, CallDirection.INCOMING, true, entry))
        assertTrue(CallerPopupLogic.shouldShowPopup(lockOff, CallDirection.INCOMING, false, entry))
    }

    @Test
    fun wordingAndSublineFormatting_respectAllGuidelinesSection4Rules() {
        val defaultConfig = CallerPopupConfig()
        val full = CallerPopupLogic.formatSubline("Ramesh", "Gohra", defaultConfig)
        assertEquals("S/o Ramesh", full.fatherSegment)
        assertEquals("Gohra", full.villageSegment)
        assertEquals("S/o Ramesh · Gohra", full.joined())

        // Empty prefix shows father's name alone
        val emptyPrefix = CallerPopupLogic.formatSubline("Ramesh", "Gohra", defaultConfig.copy(fatherPrefix = ""))
        assertEquals("Ramesh", emptyPrefix.fatherSegment)
        assertEquals("Ramesh · Gohra", emptyPrefix.joined())

        // Hindi prefix supported
        val hindiPrefix = CallerPopupLogic.formatSubline("रमेश", "गोहरा", defaultConfig.copy(fatherPrefix = "पुत्र"))
        assertEquals("पुत्र रमेश", hindiPrefix.fatherSegment)
        assertTrue(CallerPopupLogic.containsDevanagari(hindiPrefix.joined()))

        // Father toggle off -> village only
        val fatherOff = CallerPopupLogic.formatSubline("Ramesh", "Gohra", defaultConfig.copy(showFatherName = false))
        assertEquals("", fatherOff.fatherSegment)
        assertEquals("Gohra", fatherOff.villageSegment)
        assertEquals("Gohra", fatherOff.joined())

        // Both off -> empty (card shows name only)
        val bothOff = CallerPopupLogic.formatSubline(
            "Ramesh",
            "Gohra",
            defaultConfig.copy(showFatherName = false, showVillage = false)
        )
        assertFalse(bothOff.hasAnyContent)

        // Empty label hides the tag; length limits enforced
        assertNull(CallerPopupLogic.formatDirectionTag(CallDirection.INCOMING, defaultConfig.copy(incomingLabel = "   ")))
        assertEquals("Outgoing", CallerPopupLogic.formatDirectionTag(CallDirection.OUTGOING, defaultConfig))
        assertEquals("123456", CallerPopupLogic.clampFatherPrefix("1234567890"))
        assertEquals("123456789012", CallerPopupLogic.clampDirectionLabel("1234567890123456"))
    }

    @Test
    fun talkBackAnnouncement_andOemAndSetupRules_matchGuidelines() {
        val defaultConfig = CallerPopupConfig()
        val incomingPayload = CallerPopupPayload("Rahul", "Ramesh", "Gohra", CallDirection.INCOMING)
        val outgoingPayload = CallerPopupPayload("Rahul", "Ramesh", "Gohra", CallDirection.OUTGOING)

        assertEquals(
            "Customer calling: Rahul, son of Ramesh, Gohra.",
            CallerPopupLogic.buildTalkBackAnnouncement(incomingPayload, defaultConfig)
        )
        assertEquals(
            "Customer being called: Rahul, son of Ramesh, Gohra.",
            CallerPopupLogic.buildTalkBackAnnouncement(outgoingPayload, defaultConfig)
        )

        // Restricted OEMs show Steps 4 & 5; others hide them (§5)
        assertTrue(CallerPopupLogic.isRestrictedOemBrand("Xiaomi", "Redmi"))
        assertTrue(CallerPopupLogic.isRestrictedOemBrand("vivo", "iQOO"))
        assertTrue(CallerPopupLogic.isRestrictedOemBrand("OPPO", "oppo"))
        assertTrue(CallerPopupLogic.isRestrictedOemBrand("realme", "realme"))
        assertFalse(CallerPopupLogic.isRestrictedOemBrand("Google", "Pixel"))
        assertFalse(CallerPopupLogic.isRestrictedOemBrand("samsung", "samsung"))

        // Setup Test popup enabled ONLY when Steps 1 & 2 are Done (§5)
        assertTrue(CallerPopupLogic.canEnableTestPopup(hasCallScreeningRole = true, hasOverlayPermission = true))
        assertFalse(CallerPopupLogic.canEnableTestPopup(hasCallScreeningRole = true, hasOverlayPermission = false))
        assertFalse(CallerPopupLogic.canEnableTestPopup(hasCallScreeningRole = false, hasOverlayPermission = true))

        // Quiet permission-lost banner (§7)
        val activeSetupDone = CallerPopupConfig(enabled = true, hasCompletedInitialSetup = true)
        assertTrue(CallerPopupLogic.shouldShowPermissionLostBanner(activeSetupDone, isAndroid10Plus = true, hasOverlayPermission = false))
        assertFalse(CallerPopupLogic.shouldShowPermissionLostBanner(activeSetupDone, isAndroid10Plus = true, hasOverlayPermission = true))
        assertFalse(CallerPopupLogic.shouldShowPermissionLostBanner(activeSetupDone.copy(enabled = false), isAndroid10Plus = true, hasOverlayPermission = false))
        assertFalse(CallerPopupLogic.shouldShowPermissionLostBanner(activeSetupDone, isAndroid10Plus = false, hasOverlayPermission = false))

        assertEquals("R", CallerPopupLogic.avatarInitial("rahul"))
        assertEquals("र", CallerPopupLogic.avatarInitial("राहुल"))
    }

    @Test
    fun callerPopupDeduplicator_preventsDuplicateTriggersAndResetsOnCallEnd() {
        val dedup = CallerPopupDeduplicator(windowMs = 6_000L)

        // First trigger from CallScreeningService succeeds
        assertTrue(dedup.shouldTrigger("9876543210", CallDirection.INCOMING, nowMs = 10_000L))

        // Immediate duplicate from PHONE_STATE BroadcastReceiver for the same call is suppressed
        assertFalse(dedup.shouldTrigger("9876543210", CallDirection.INCOMING, nowMs = 10_350L))
        assertFalse(dedup.shouldTrigger("9876543210", CallDirection.INCOMING, nowMs = 15_999L))

        // Different caller or different direction is allowed immediately
        assertTrue(dedup.shouldTrigger("9811122233", CallDirection.INCOMING, nowMs = 11_000L))
        assertTrue(dedup.shouldTrigger("9811122233", CallDirection.OUTGOING, nowMs = 11_100L))

        // Same caller after dedup window expires is allowed
        assertTrue(dedup.shouldTrigger("9811122233", CallDirection.OUTGOING, nowMs = 17_200L))

        // Call ends (IDLE) -> immediate redial from same number is allowed again
        dedup.reset()
        assertTrue(dedup.shouldTrigger("9811122233", CallDirection.OUTGOING, nowMs = 17_500L))
    }

    @Test
    fun customPositionMath_clampsAndMapsScreenSafeYOffsetsAccurately() {
        assertEquals(0, CallerPopupLogic.clampCustomPositionPercent(-20))
        assertEquals(100, CallerPopupLogic.clampCustomPositionPercent(145))
        assertEquals(42, CallerPopupLogic.clampCustomPositionPercent(42))

        val screenH = 2400
        val statusBar = 96
        val navBar = 144
        val cardH = 300
        val topMargin = 42
        val bottomMargin = 72
        val expectedMinY = statusBar + topMargin // 138
        val expectedMaxY = screenH - navBar - cardH - bottomMargin // 1884

        // 0% -> strictly below status bar + topMargin
        val yTop = CallerPopupLogic.computeCustomYOffsetPx(
            screenHeightPx = screenH,
            statusBarHeightPx = statusBar,
            navBarHeightPx = navBar,
            estimatedCardHeightPx = cardH,
            topMarginPx = topMargin,
            bottomMarginPx = bottomMargin,
            customPositionPercent = 0
        )
        assertEquals(expectedMinY, yTop)

        // 100% -> strictly above navBar + cardH + bottomMargin
        val yBottom = CallerPopupLogic.computeCustomYOffsetPx(
            screenHeightPx = screenH,
            statusBarHeightPx = statusBar,
            navBarHeightPx = navBar,
            estimatedCardHeightPx = cardH,
            topMarginPx = topMargin,
            bottomMarginPx = bottomMargin,
            customPositionPercent = 100
        )
        assertEquals(expectedMaxY, yBottom)

        // Midpoint & round-trip drag conversion
        val yMid = CallerPopupLogic.computeCustomYOffsetPx(
            screenHeightPx = screenH,
            statusBarHeightPx = statusBar,
            navBarHeightPx = navBar,
            estimatedCardHeightPx = cardH,
            topMarginPx = topMargin,
            bottomMarginPx = bottomMargin,
            customPositionPercent = 50
        )
        assertEquals(50, CallerPopupLogic.computePercentFromYOffsetPx(
            yPx = yMid,
            screenHeightPx = screenH,
            statusBarHeightPx = statusBar,
            navBarHeightPx = navBar,
            estimatedCardHeightPx = cardH,
            topMarginPx = topMargin,
            bottomMarginPx = bottomMargin
        ))
        // Dragging beyond screen bounds clamps safely to 0..100
        assertEquals(0, CallerPopupLogic.computePercentFromYOffsetPx(
            yPx = -500,
            screenHeightPx = screenH,
            statusBarHeightPx = statusBar,
            navBarHeightPx = navBar,
            estimatedCardHeightPx = cardH,
            topMarginPx = topMargin,
            bottomMarginPx = bottomMargin
        ))
        assertEquals(100, CallerPopupLogic.computePercentFromYOffsetPx(
            yPx = 9999,
            screenHeightPx = screenH,
            statusBarHeightPx = statusBar,
            navBarHeightPx = navBar,
            estimatedCardHeightPx = cardH,
            topMarginPx = topMargin,
            bottomMarginPx = bottomMargin
        ))
    }
}

