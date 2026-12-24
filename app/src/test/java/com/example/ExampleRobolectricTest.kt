package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.Customer
import com.example.model.CustomerStatusChip
import com.example.model.EstimateDraft
import com.example.model.EstimateDraftLineItem
import com.example.model.Permission
import com.example.model.Role
import com.example.model.User
import com.example.model.can
import com.example.model.canEditCustomerBasic
import com.example.model.getCustomerStatusChip
import com.example.model.isCustomerCreditBlocked
import com.example.util.BudgetSplitItemInput
import com.example.util.BudgetSplitMode
import com.example.util.CurrencyUtils
import com.example.util.SecurityUtils
import com.example.util.applyLeftoverToRow
import com.example.util.splitBudget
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
class ExampleRobolectricTest {

    @Test
    fun `read string from context matches app name`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("KhataWise", appName)
    }

    @Test
    fun `test mixed unit calculations and CurrencyUtils formatting`() {
        val bagWeight = BigDecimal("50.00").multiply(BigDecimal(2))
        val looseKg = BigDecimal("12.50")
        val totalKg = bagWeight.add(looseKg).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)

        assertEquals("112.50", totalKg.toPlainString())

        val pricePerKg = BigDecimal("24.00")
        val totalCost = totalKg.multiply(pricePerKg).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
        assertEquals("2700.00", totalCost.toPlainString())

        val formatted = CurrencyUtils.formatInr(totalCost)
        assertTrue(formatted.contains("2,700"))
    }

    @Test
    fun `test Permission single source of truth across ADMINISTRATOR MANAGER and STAFF`() {
        // ADMINISTRATOR can do everything
        Permission.entries.forEach { perm ->
            assertTrue("Admin should have $perm", can(Role.ADMINISTRATOR, perm))
        }

        // MANAGER can create/override/edit/delete bills, edit daily rates, view/edit customers, access business modules
        assertTrue(can(Role.MANAGER, Permission.CREATE_BILL))
        assertTrue(can(Role.MANAGER, Permission.OVERRIDE_BILL_RATE))
        assertTrue(can(Role.MANAGER, Permission.EDIT_DELETE_BILL))
        assertTrue(can(Role.MANAGER, Permission.EDIT_DAILY_RATES))
        assertTrue(can(Role.MANAGER, Permission.VIEW_CUSTOMER_BALANCE))
        assertTrue(can(Role.MANAGER, Permission.VIEW_CUSTOMER_HISTORY))
        assertTrue(can(Role.MANAGER, Permission.ACCESS_INVENTORY))
        assertTrue(can(Role.MANAGER, Permission.ACCESS_SUPPLIERS))
        // MANAGER cannot edit credit limit or manage shop profile / staff
        assertFalse(can(Role.MANAGER, Permission.EDIT_CREDIT_LIMIT))
        assertFalse(can(Role.MANAGER, Permission.MANAGE_SHOP_PROFILE))
        assertFalse(can(Role.MANAGER, Permission.MANAGE_STAFF))

        // STAFF can only create bills, view today's sales & daily rates, view/add customers, and edit own customer basic info
        assertTrue(can(Role.STAFF, Permission.CREATE_BILL))
        assertTrue(can(Role.STAFF, Permission.VIEW_TODAY_SALES))
        assertTrue(can(Role.STAFF, Permission.VIEW_DAILY_RATES))
        assertTrue(can(Role.STAFF, Permission.VIEW_CUSTOMERS))
        assertTrue(can(Role.STAFF, Permission.ADD_CUSTOMER))
        assertTrue(can(Role.STAFF, Permission.EDIT_OWN_CUSTOMER_BASIC))
        assertFalse(can(Role.STAFF, Permission.OVERRIDE_BILL_RATE))
        assertFalse(can(Role.STAFF, Permission.EDIT_DELETE_BILL))
        assertFalse(can(Role.STAFF, Permission.EDIT_DAILY_RATES))
        assertFalse(can(Role.STAFF, Permission.VIEW_CUSTOMER_BALANCE))
        assertFalse(can(Role.STAFF, Permission.VIEW_CUSTOMER_HISTORY))
        assertFalse(can(Role.STAFF, Permission.EDIT_CREDIT_LIMIT))
        assertFalse(can(Role.STAFF, Permission.ACCESS_INVENTORY))

        val staffUser = User(id = "staff-1", name = "Staff A", role = Role.STAFF)
        val managerUser = User(id = "mgr-1", name = "Manager A", role = Role.MANAGER)
        val ownCustomer = Customer(id = "c1", name = "Customer A", phone = "9000000001", village = "G1", createdByUserId = "staff-1")
        val otherCustomer = Customer(id = "c2", name = "Customer B", phone = "9000000002", village = "G2", createdByUserId = "admin-1")

        assertTrue(canEditCustomerBasic(staffUser, ownCustomer))
        assertFalse(canEditCustomerBasic(staffUser, otherCustomer))
        assertTrue(canEditCustomerBasic(managerUser, otherCustomer))
    }

    @Test
    fun `test customer status chips and credit blocking`() {
        val clearCust = Customer(id = "1", name = "A", phone = "", village = "", totalUdhari = BigDecimal.ZERO)
        assertEquals(CustomerStatusChip.CLEAR, getCustomerStatusChip(clearCust))
        assertFalse(isCustomerCreditBlocked(clearCust))

        val udhariCust = Customer(
            id = "2",
            name = "B",
            phone = "",
            village = "",
            totalUdhari = BigDecimal("1500.00"),
            creditLimit = BigDecimal("5000.00")
        )
        assertEquals(CustomerStatusChip.HAS_UDHARI, getCustomerStatusChip(udhariCust))
        assertFalse(isCustomerCreditBlocked(udhariCust))

        val overLimitCust = Customer(
            id = "3",
            name = "C",
            phone = "",
            village = "",
            totalUdhari = BigDecimal("6000.00"),
            creditLimit = BigDecimal("5000.00")
        )
        assertEquals(CustomerStatusChip.OVER_LIMIT, getCustomerStatusChip(overLimitCust))
        assertTrue(isCustomerCreditBlocked(overLimitCust))
        assertTrue(isCustomerCreditBlocked(udhariCust, additionalUdhari = BigDecimal("4000.00")))
    }

    @Test
    fun `test splitBudget EQUAL RATIO AMOUNT and WEIGHT modes with locked rows and step rounding`() {
        val rows = listOf(
            BudgetSplitItemInput(
                productId = "p1",
                productName = "Chana",
                ratePerKg = BigDecimal("80.00"),
                availableStockKg = BigDecimal("50.00"),
                ratioWeight = BigDecimal("1")
            ),
            BudgetSplitItemInput(
                productId = "p2",
                productName = "Wheat",
                ratePerKg = BigDecimal("35.00"),
                availableStockKg = BigDecimal("100.00"),
                ratioWeight = BigDecimal("2")
            ),
            BudgetSplitItemInput(
                productId = "p3",
                productName = "Mustard",
                ratePerKg = BigDecimal("60.00"),
                availableStockKg = BigDecimal("2.00"), // low stock to trigger warning
                ratioWeight = BigDecimal("1")
            )
        )

        // 1. EQUAL split of ₹500 across 3 items with 0.050 kg step
        val equalRes = splitBudget(BigDecimal("500"), rows, BudgetSplitMode.EQUAL)
        assertEquals(3, equalRes.rows.size)
        assertTrue(equalRes.totalActualAmount <= BigDecimal("500.00"))
        assertTrue(equalRes.leftoverRupees >= BigDecimal.ZERO)
        assertEquals(BigDecimal("500.00"), equalRes.totalActualAmount.add(equalRes.leftoverRupees).setScale(2))
        // Mustard has 2.00 kg stock and ₹168 / 60 = 2.80 kg -> exceedsStock should be true!
        val mustardEqual = equalRes.rows.first { it.productId == "p3" }
        assertTrue(mustardEqual.exceedsStock)

        // 1b. Apply leftover to first row: actualAmount must equal allocatedKg * ratePerKg, and unspent remainder stays in leftoverRupees
        val absorbed = applyLeftoverToRow(equalRes, "p1")
        val p1Absorbed = absorbed.rows.first { it.productId == "p1" }
        assertEquals(
            p1Absorbed.allocatedKg.multiply(p1Absorbed.ratePerKg).setScale(2, java.math.RoundingMode.HALF_UP),
            p1Absorbed.actualAmount
        )
        assertEquals(BigDecimal("0.06"), absorbed.leftoverRupees)

        // 2. RATIO split 1 : 2 : 1 of ₹800
        val ratioRes = splitBudget(BigDecimal("800"), rows, BudgetSplitMode.RATIO)
        val r1 = ratioRes.rows[0]
        val r2 = ratioRes.rows[1]
        // r2 should get ~₹400 and r1 ~₹200
        assertEquals(0, r1.actualAmount.compareTo(BigDecimal("200.00")))
        assertTrue(r2.actualAmount >= BigDecimal("398.00"))

        // 3. Locked row rebalancing: lock p1 at 2.000 kg (₹160) out of ₹560 budget; p2 and p3 split remaining ₹400 equally
        val lockedRows = listOf(
            BudgetSplitItemInput(
                productId = "p1",
                productName = "Chana",
                ratePerKg = BigDecimal("80.00"),
                isLocked = true,
                requestedKg = BigDecimal("2.000"),
                requestedAmount = BigDecimal("160.00")
            ),
            BudgetSplitItemInput(
                productId = "p2",
                productName = "Wheat",
                ratePerKg = BigDecimal("35.00")
            ),
            BudgetSplitItemInput(
                productId = "p3",
                productName = "Mustard",
                ratePerKg = BigDecimal("60.00")
            )
        )
        val lockedRes = splitBudget(BigDecimal("560"), lockedRows, BudgetSplitMode.EQUAL)
        assertEquals(0, lockedRes.rows[0].allocatedKg.compareTo(BigDecimal("2.000")))
        assertEquals(0, lockedRes.rows[0].actualAmount.compareTo(BigDecimal("160.00")))
        assertTrue(lockedRes.rows[1].actualAmount <= BigDecimal("200.00"))
        assertTrue(lockedRes.rows[2].actualAmount <= BigDecimal("200.00"))
    }

    @Test
    fun `test EstimateDraft serialization and deserialization`() {
        val draft = EstimateDraft(
            id = "draft-1",
            title = "Customer A - ₹500 Mix",
            itemsJson = EstimateDraft.serializeItems(
                listOf(
                    EstimateDraftLineItem(
                        productId = "p1",
                        productName = "Chana",
                        bags = 0,
                        looseKg = "2.500",
                        customBagPrice = "",
                        customLoosePrice = "80.00"
                    )
                )
            ),
            totalWeightKg = BigDecimal("2.500"),
            totalAmount = BigDecimal("200.00")
        )
        val items = draft.parseItems()
        assertEquals(1, items.size)
        assertEquals("Chana", items[0].productName)
        assertEquals("2.500", items[0].looseKg)
        assertEquals("80.00", items[0].customLoosePrice)
    }

    @Test
    fun `test 8-digit pairing code generation and empty PIN rejection`() {
        val code = com.example.data.repository.PairingRepository.generateSecurePairingCode()
        assertEquals(8, code.length)
        assertTrue(code.all { it.isDigit() })
        assertFalse(SecurityUtils.verifyPin("1234", ""))
        assertFalse(SecurityUtils.verifyPin("", SecurityUtils.hashPin("1234")))
    }

    @Test
    fun `test PBKDF2 salted PIN hashing and 5-minute lockout after 5 wrong tries`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val userId = "lockout-test-user"
        SecurityUtils.resetLockout(context, userId)

        val pin = "1234"
        val hash = SecurityUtils.hashPin(pin)
        assertTrue(hash.startsWith("PBKDF2$"))
        assertFalse(SecurityUtils.verifyPin(pin, "not-a-pbkdf2-hash"))
        assertTrue(SecurityUtils.verifyPin("1234", hash))
        assertFalse(SecurityUtils.verifyPin("9999", hash))

        // 5 wrong attempts trigger 5-minute (300s) lockout
        repeat(5) {
            val res = SecurityUtils.verifyPinWithLockout(context, userId, "0000", hash)
            assertFalse(res.success)
        }
        val lockedStatus = SecurityUtils.getLockoutStatus(context, userId)
        assertTrue(lockedStatus.isLockedOut)
        assertTrue("Remaining lockout should be > 240s (5 min lockout)", lockedStatus.remainingLockoutSeconds > 240)

        SecurityUtils.resetLockout(context, userId)
        val okRes = SecurityUtils.verifyPinWithLockout(context, userId, "1234", hash)
        assertTrue(okRes.success)

        // Verify named-argument overload with non-null Context never recurses or fails on correct PIN
        val namedRes = SecurityUtils.verifyPinWithLockout(
            pin = "1234",
            storedHash = hash,
            userId = userId,
            context = context
        )
        assertTrue(namedRes.isSuccess)
    }

    @Test
    fun `test AppSecurityPreferences saves and verifies App Opening PIN and Sensitive PIN accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.security.AppSecurityPreferences.getInstance(context)

        // Clear persisted security prefs so we start cleanly
        context.getSharedPreferences("khatawise_app_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("khatawise_settings_extra_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        prefs.setAppLockEnabled(false)

        val setAppRes = prefs.setOrUpdateAppPin(
            currentPinInput = "",
            newPin = "2580",
            confirmPin = "2580",
            autoEnableAppLock = true
        )
        assertEquals(com.example.security.PinChangeValidationResult.Valid, setAppRes)
        assertTrue(prefs.currentConfig.appLockEnabled)
        assertTrue(prefs.currentConfig.appLockPinHash.isNotBlank())

        // Exact App Opening PIN must succeed (ASCII and Devanagari digits)
        assertTrue(prefs.verifyAppPinWithLockout("2580").isSuccess)
        assertTrue(prefs.verifyAppPinWithLockout("२५८०").isSuccess)
        // Wrong App Opening PIN must fail cleanly
        assertFalse(prefs.verifyAppPinWithLockout("9999").isSuccess)
        // Correct PIN immediately after a wrong attempt must still succeed and reset lockout
        assertTrue(prefs.verifyAppPinWithLockout("2580").isSuccess)

        // Set distinct Sensitive / Reports PIN
        val setSensitiveRes = prefs.setOrUpdateSensitivePin(
            currentPinInput = "",
            newPin = "7410",
            confirmPin = "7410",
            autoEnableSensitiveLock = true
        )
        assertEquals(com.example.security.PinChangeValidationResult.Valid, setSensitiveRes)
        assertTrue(prefs.currentConfig.sensitiveLockEnabled)
        assertTrue(prefs.currentConfig.sensitivePinHash.isNotBlank())

        // Exact Sensitive PIN must succeed; App Opening PIN must NOT unlock Sensitive PIN
        assertTrue(prefs.verifySensitivePinWithLockout("7410").isSuccess)
        assertFalse(prefs.verifySensitivePinWithLockout("2580").isSuccess)
        assertTrue(prefs.verifySensitivePinWithLockout("७४१०").isSuccess)

        // Admin-device Sensitive PIN toggles default to true and persist updates
        assertTrue(prefs.currentConfig.lockStaffAndDevices)
        assertTrue(prefs.currentConfig.lockResetShopData)
        prefs.setLockStaffAndDevices(false)
        prefs.setLockResetShopData(false)
        assertFalse(prefs.currentConfig.lockStaffAndDevices)
        assertFalse(prefs.currentConfig.lockResetShopData)
        prefs.setLockStaffAndDevices(true)
        prefs.setLockResetShopData(true)
        assertTrue(prefs.currentConfig.lockStaffAndDevices)
        assertTrue(prefs.currentConfig.lockResetShopData)

        // Custom Caller Popup position persists and clamps safely
        val callerPrefs = com.example.callerpopup.CallerPopupPreferences.getInstance(context)
        val savedCustom = callerPrefs.update {
            it.copy(
                position = com.example.callerpopup.CallerPopupPosition.CUSTOM,
                customPositionPercent = 64
            )
        }
        assertEquals(com.example.callerpopup.CallerPopupPosition.CUSTOM, savedCustom.position)
        assertEquals(64, savedCustom.customPositionPercent)
        val clampedHigh = callerPrefs.update { it.copy(customPositionPercent = 180) }
        assertEquals(100, clampedHigh.customPositionPercent)
    }

    @Test
    fun `test post-login activeUser persists after clearAllLocalDataAndSignOut and is never clobbered by store profile updates`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = context.repository

        // 1. Wipe local data (simulating fresh install or Sign Out & Clear Device Data)
        repo.clearAllLocalDataAndSignOut()
        assertNull(repo.getActiveUser())

        // 2. Insert a legacy user with a random UUID and same name, then sign in with a Firebase UID
        val legacyUser = User(id = "legacy-uuid-111", name = "Store Admin", role = Role.ADMINISTRATOR)
        repo.insertUser(legacyUser)

        val firebaseUid = "firebase-uid-999"
        val googleAdmin = User(
            id = firebaseUid,
            name = "Store Admin",
            email = "owner@khatawise.in",
            role = Role.ADMINISTRATOR
        )
        val savedUser = repo.insertUser(googleAdmin)
        assertEquals(firebaseUid, savedUser.id)

        repo.setActiveUser(savedUser.id)
        val activeAfterLogin = repo.getActiveUser()
        assertNotNull("Active user must be non-null immediately after login", activeAfterLogin)
        assertEquals(firebaseUid, activeAfterLogin?.id)

        // 3. Subsequent store profile, theme, language, and sync timestamp updates must never clobber activeUserId
        repo.updateStoreProfile(
            shopName = "Sample Shop",
            shopAddress = "Main Mandi Road",
            shopPhone = "9000000001",
            shopGstin = "",
            shopUpiId = "shop@bank",
            watchThreshold = BigDecimal("2000"),
            criticalThreshold = BigDecimal("5000"),
            actor = savedUser
        )
        repo.updateThemeMode("DARK")
        repo.updateLanguage("hi")
        repo.updateLastSyncTime(System.currentTimeMillis())

        val activeAfterProfileSync = repo.getActiveUser()
        assertNotNull("Active user must remain non-null after profile/sync updates", activeAfterProfileSync)
        assertEquals(firebaseUid, activeAfterProfileSync?.id)
    }

    @Test
    fun `test MainActivity launches without crash both logged out and logged in`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = app.repository

        // 1. Logged out startup -> renders SetupScreen / LoginScreen without crashing
        repo.clearAllLocalDataAndSignOut()
        org.robolectric.Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            assertNotNull(controller.get())
        }

        // 2. Logged in startup -> renders MainActivity Scaffold + HomeScreen without crashing
        val admin = repo.setupInitialAdmin("Owner A", "1234")
        assertEquals(Role.ADMINISTRATOR, admin.role)
        org.robolectric.Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            assertNotNull(controller.get())
        }
    }

    @Test
    fun `test local sale and payment mark Product stock and Customer udhari as PENDING for sync`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = app.repository
        val db = com.example.data.AppDatabase.getInstance(app)

        val admin = repo.setupInitialAdmin("Admin Sync Test", "1234")
        val prod = com.example.model.Product(
            id = "sync-prod-1",
            feedName = "Binola Khal",
            kgPerBag = BigDecimal("50.00"),
            currentStockKg = BigDecimal("500.00"),
            averagePurchaseCostPerKg = BigDecimal("30.00"),
            sellingPricePerKg = BigDecimal("35.00"),
            looseSellingPricePerKg = BigDecimal("36.00"),
            syncStatus = com.example.model.SyncStatus.SYNCED
        )
        db.productDao().insertProduct(prod)

        val cust = Customer(
            id = "sync-cust-1",
            name = "Customer A",
            phone = "9000000001",
            village = "Village A",
            totalUdhari = BigDecimal.ZERO,
            creditLimit = BigDecimal("10000.00"),
            syncStatus = com.example.model.SyncStatus.SYNCED
        )
        db.customerDao().insertCustomer(cust)

        // Record a credit sale -> both Product stock and Customer udhari must transition from SYNCED to PENDING
        repo.recordSale(
            customerId = cust.id,
            productId = prod.id,
            bags = 1,
            looseKg = BigDecimal.ZERO,
            paidAmount = BigDecimal("500.00"),
            soldByUserId = admin.id
        )

        val updatedProd = db.productDao().getProductById(prod.id)
        val updatedCust = db.customerDao().getCustomerById(cust.id)
        assertNotNull(updatedProd)
        assertNotNull(updatedCust)
        assertEquals(com.example.model.SyncStatus.PENDING, updatedProd?.syncStatus)
        assertEquals(com.example.model.SyncStatus.PENDING, updatedCust?.syncStatus)
        assertEquals(0, updatedCust?.totalUdhari?.compareTo(BigDecimal("1250.00")))

        // Mark customer SYNCED, then run recalculateCustomerUdhari with markPending = false (simulating remote pull)
        db.customerDao().updateCustomer(updatedCust!!.copy(syncStatus = com.example.model.SyncStatus.SYNCED))
        repo.recalculateCustomerUdhari(cust.id, markPending = false)
        val afterRemoteRecalc = db.customerDao().getCustomerById(cust.id)
        assertEquals(com.example.model.SyncStatus.SYNCED, afterRemoteRecalc?.syncStatus)
    }

    @Test
    fun `test RBAC blocks staff UPI overwrite, unauthorized profile edit, and last-admin lockout`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = app.repository
        repo.clearAllLocalDataAndSignOut()

        val admin = repo.setupInitialAdmin("Shop Owner", "1234")
        val staff = repo.addStaffMember("Counter Staff", Role.STAFF, admin)

        // 1. Staff cannot overwrite shop UPI accounts
        var staffUpiBlocked = false
        try {
            repo.saveUpiAccounts(
                accounts = listOf(com.example.upi.SavedUpiAccount(id = "u1", label = "Fake", upiId = "other@bank", payeeName = "Fake")),
                actor = staff
            )
        } catch (_: SecurityException) {
            staffUpiBlocked = true
        }
        assertTrue("Staff must be blocked from overwriting shop UPI accounts", staffUpiBlocked)

        // 2. Staff cannot edit Admin's profile name
        var staffProfileBlocked = false
        try {
            repo.updateAdminProfile(admin.id, "Hacked", actor = staff)
        } catch (_: SecurityException) {
            staffProfileBlocked = true
        }
        assertTrue("Staff must be blocked from editing Admin profile", staffProfileBlocked)

        // 3. Last active Admin cannot delete, deactivate, or demote themselves
        var selfDeleteBlocked = false
        try {
            repo.deleteUser(admin.id, actor = admin)
        } catch (_: IllegalStateException) {
            selfDeleteBlocked = true
        }
        assertTrue("Admin must be blocked from deleting self / last admin", selfDeleteBlocked)

        var selfDeactivateBlocked = false
        try {
            repo.toggleUserActiveStatus(admin, actor = admin)
        } catch (_: IllegalStateException) {
            selfDeactivateBlocked = true
        }
        assertTrue("Admin must be blocked from deactivating self / last admin", selfDeactivateBlocked)

        var selfDemoteBlocked = false
        try {
            repo.changeStaffRole(admin, Role.MANAGER, admin)
        } catch (_: IllegalStateException) {
            selfDemoteBlocked = true
        }
        assertTrue("Admin must be blocked from demoting self / last admin", selfDemoteBlocked)
    }

    @Test
    fun `test editSaleBill preserves 4-decimal bag price precision and allows reducing quantity on negative stock`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = app.repository
        val db = com.example.data.AppDatabase.getInstance(app)
        repo.clearAllLocalDataAndSignOut()

        val admin = repo.setupInitialAdmin("Owner Precision", "1234")
        val prod = com.example.model.Product(
            id = "prec-prod-1",
            feedName = "30kg Feed Bag",
            kgPerBag = BigDecimal("30.00"),
            currentStockKg = BigDecimal("-50.00"),
            averagePurchaseCostPerKg = BigDecimal("28.0000"),
            sellingPricePerKg = BigDecimal("33.3333"),
            looseSellingPricePerKg = BigDecimal("35.0000")
        )
        db.productDao().insertProduct(prod)

        val cust = Customer(id = "prec-cust-1", name = "Customer A", phone = "9000000001", village = "Village A")
        db.customerDao().insertCustomer(cust)

        val sale = com.example.model.SaleEntry(
            id = "prec-sale-1",
            customerId = cust.id,
            productId = prod.id,
            quantityKg = BigDecimal("60.00"),
            pricePerKgAtSale = BigDecimal("33.3333"),
            costPerKgAtSale = BigDecimal("28.0000"),
            totalSalePrice = BigDecimal("2000.00"),
            paidAmount = BigDecimal("500.00"),
            udhariAmount = BigDecimal("1500.00"),
            paymentStatus = com.example.model.PaymentStatus.PARTIAL,
            soldByUserId = admin.id
        )
        db.saleDao().insertSale(sale)

        // Reducing from 60kg -> 30kg on a -50kg stock product should succeed (restores +30kg -> -20kg)
        // and 30kg * 33.3333/kg must round to exact ₹1000.00 (NOT ₹999.90 from 2-decimal truncation!)
        val edited = repo.editSaleBill(
            saleId = sale.id,
            newQuantityKg = BigDecimal("30.00"),
            newPricePerKg = BigDecimal("33.3333"),
            newPaidAmount = BigDecimal("500.00"),
            reason = "Returned 1 bag",
            performedBy = admin
        )
        assertNotNull(edited)
        assertEquals(0, BigDecimal("1000.00").compareTo(edited!!.totalSalePrice))
        assertEquals(0, BigDecimal("33.3333").compareTo(edited.pricePerKgAtSale))
        val updatedProd = db.productDao().getProductById(prod.id)
        assertEquals(0, BigDecimal("-20.00").compareTo(updatedProd!!.currentStockKg))
    }

    @Test
    fun `test softDeletePurchaseInvoice preserves avg cost, cancelSaleBill skips walk-in credit, and recordPayment rejects deleted customer`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = app.repository
        val db = com.example.data.AppDatabase.getInstance(app)
        repo.clearAllLocalDataAndSignOut()

        val admin = repo.setupInitialAdmin("Owner Finance", "1234")
        val prod = com.example.model.Product(
            id = "fin-prod-1",
            feedName = "Mustard Khal",
            kgPerBag = BigDecimal("50.00"),
            currentStockKg = BigDecimal("150.00"),
            averagePurchaseCostPerKg = BigDecimal("30.0000"),
            sellingPricePerKg = BigDecimal("35.0000"),
            looseSellingPricePerKg = BigDecimal("36.0000")
        )
        db.productDao().insertProduct(prod)

        // 1. Purchase invoice whose landed cost exceeds currentStock * currentAvgCost (e.g. partial stock sold earlier)
        val invoice = com.example.model.PurchaseInvoice(
            id = "inv-cost-test",
            wholesalerName = "Mandi Trader",
            invoiceNumber = "INV-99",
            date = System.currentTimeMillis(),
            itemsJson = """[{"productId":"fin-prod-1","feedName":"Mustard Khal","bags":2,"looseKg":"0","totalKg":"100.00","ratePerKg":"50.00","itemCost":"5000.00"}]""",
            goodsSubtotal = BigDecimal("5000.00"),
            totalInvoiceCost = BigDecimal("5000.00"),
            paidAmount = BigDecimal("5000.00"),
            balanceAmount = BigDecimal.ZERO,
            recordedByUserId = admin.id
        )
        db.purchaseInvoiceDao().insertInvoice(invoice)
        repo.softDeletePurchaseInvoice(invoice.id, performedByRole = admin.role)

        // Stock drops 150 -> 50kg; prior valuation (150*30 - 5000 = -500) must NOT collapse avg cost to 0.0000
        val prodAfterDelete = db.productDao().getProductById(prod.id)!!
        assertEquals(0, BigDecimal("50.00").compareTo(prodAfterDelete.currentStockKg))
        assertEquals(0, BigDecimal("30.0000").compareTo(prodAfterDelete.averagePurchaseCostPerKg))

        // 2. Cancelling a paid walk-in bill must NOT insert a synthetic credit payment on walk_in_customer
        val walkInSale = com.example.model.SaleEntry(
            id = "walkin-sale-1",
            customerId = "walk_in_customer",
            productId = prod.id,
            quantityKg = BigDecimal("50.00"),
            pricePerKgAtSale = BigDecimal("35.00"),
            costPerKgAtSale = BigDecimal("30.00"),
            totalSalePrice = BigDecimal("1750.00"),
            paidAmount = BigDecimal("1750.00"),
            udhariAmount = BigDecimal.ZERO,
            paymentStatus = com.example.model.PaymentStatus.PAID,
            soldByUserId = admin.id,
            billNumber = "1050"
        )
        db.saleDao().insertSale(walkInSale)
        repo.cancelSaleBill(walkInSale.id, "Walk-in refund", admin)
        val walkInPayments = db.paymentDao().getPaymentsListByCustomer("walk_in_customer")
        assertTrue("Walk-in cancellation must not credit shared walk-in ledger", walkInPayments.isEmpty())

        // 3. recordPayment must reject missing/deleted customer
        var missingCustomerRejected = false
        try {
            repo.recordPayment(
                customerId = "non_existent_customer_id",
                amount = BigDecimal("100.00"),
                note = "Cash",
                collectedByUserId = admin.id
            )
        } catch (_: IllegalArgumentException) {
            missingCustomerRejected = true
        }
        assertTrue("recordPayment must reject non-existent customer", missingCustomerRejected)
    }

    @Test
    fun `test getInvoiceByIdIncludingDeleted sees soft-deleted invoice and addLineItemToExistingBill preserves 4-decimal bag rate`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<PashuAaharApp>()
        val repo = app.repository
        val db = com.example.data.AppDatabase.getInstance(app)
        repo.clearAllLocalDataAndSignOut()

        val admin = repo.setupInitialAdmin("Owner Sync", "1234")
        val invoice = com.example.model.PurchaseInvoice(
            id = "inv-sync-tombstone",
            wholesalerName = "Agro Suppliers",
            invoiceNumber = "INV-101",
            date = System.currentTimeMillis(),
            goodsSubtotal = BigDecimal("2500.00"),
            totalInvoiceCost = BigDecimal("2500.00"),
            paidAmount = BigDecimal("2500.00"),
            balanceAmount = BigDecimal.ZERO,
            recordedByUserId = admin.id
        )
        db.purchaseInvoiceDao().insertInvoice(invoice)
        db.purchaseInvoiceDao().softDeleteInvoice(invoice.id)

        // Active lookup hides soft-deleted rows, while sync lookup sees the tombstone so sync never resurrects it
        assertNull(db.purchaseInvoiceDao().getInvoiceById(invoice.id))
        val tombstone = db.purchaseInvoiceDao().getInvoiceByIdIncludingDeleted(invoice.id)
        assertNotNull(tombstone)
        assertTrue(tombstone!!.isDeleted)

        // addLineItemToExistingBill preserves 4-decimal per-kg rate (₹1,000 / 30 kg = 33.3333 -> ₹1,000.00, not ₹999.90)
        val customer = Customer(id = "cust-prec-1", name = "Customer A", phone = "9000000001", village = "Village A")
        db.customerDao().insertCustomer(customer)
        val prod = com.example.model.Product(
            id = "prod-prec-1",
            feedName = "30kg Feed Bag",
            kgPerBag = BigDecimal("30.00"),
            currentStockKg = BigDecimal("300.00"),
            averagePurchaseCostPerKg = BigDecimal("28.0000"),
            sellingPricePerKg = BigDecimal("33.3333"),
            looseSellingPricePerKg = BigDecimal("34.0000")
        )
        db.productDao().insertProduct(prod)
        val anchorSale = com.example.model.SaleEntry(
            id = "sale-anchor-1",
            customerId = customer.id,
            productId = prod.id,
            quantityKg = BigDecimal("30.00"),
            pricePerKgAtSale = BigDecimal("33.3333"),
            costPerKgAtSale = BigDecimal("28.0000"),
            totalSalePrice = BigDecimal("1000.00"),
            paidAmount = BigDecimal.ZERO,
            udhariAmount = BigDecimal("1000.00"),
            paymentStatus = com.example.model.PaymentStatus.UNPAID,
            soldByUserId = admin.id,
            billNumber = "1099"
        )
        db.saleDao().insertSale(anchorSale)

        val addedLine = repo.addLineItemToExistingBill(
            anchorSale = anchorSale,
            productId = prod.id,
            quantityKg = BigDecimal("30.00"),
            pricePerKg = BigDecimal("33.3333"),
            reason = "Added extra bag",
            performedBy = admin
        )
        assertNotNull(addedLine)
        assertEquals(0, BigDecimal("1000.00").compareTo(addedLine!!.totalSalePrice))
        assertEquals(0, BigDecimal("33.3333").compareTo(addedLine.pricePerKgAtSale))
    }

    @Test
    fun `test BillExtraMetaStore isolates colliding bills and SupplierMetadataStore handles malformed balance and signOut clears shop prefs`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Two walk-in bills with the same billNumber & customerId must not clobber each other when loaded by saleId
        val meta1 = com.example.ui.billing.StoredBillExtraMeta(
            billNumber = "1001",
            customerId = "",
            billDateMillis = 1_750_000_000_000L,
            itemsSubtotal = BigDecimal("500"),
            shippingRupees = BigDecimal("50"),
            lines = listOf(
                com.example.ui.billing.StoredBillLineMeta(
                    saleId = "sale_walkin_a",
                    productId = "p1",
                    unitType = "BAG",
                    quantity = BigDecimal.ONE,
                    unitPrice = BigDecimal("500"),
                    lineDiscount = BigDecimal.ZERO,
                    lineTotal = BigDecimal("500")
                )
            )
        )
        val meta2 = meta1.copy(
            shippingRupees = BigDecimal("120"),
            lines = listOf(meta1.lines.first().copy(saleId = "sale_walkin_b"))
        )
        com.example.ui.billing.BillExtraMetaStore.save(context, meta1)
        com.example.ui.billing.BillExtraMetaStore.save(context, meta2)

        val loaded1 = com.example.ui.billing.BillExtraMetaStore.load(context, "1001", "", "sale_walkin_a")
        val loaded2 = com.example.ui.billing.BillExtraMetaStore.load(context, "1001", "", "sale_walkin_b")
        assertNotNull(loaded1)
        assertNotNull(loaded2)
        assertEquals(0, BigDecimal("50").compareTo(loaded1!!.shippingRupees))
        assertEquals(0, BigDecimal("120").compareTo(loaded2!!.shippingRupees))

        // 2. SupplierMetadataStore.loadAll survives a malformed openingBalance string without wiping other profiles
        val supplierPrefs = context.getSharedPreferences("supplier_metadata_prefs", Context.MODE_PRIVATE)
        supplierPrefs.edit().putString(
            "profiles_json",
            """[{"firmName":"Supplier A","openingBalance":"500"},{"firmName":"Supplier B","openingBalance":""}]"""
        ).commit()
        val loadedSuppliers = com.example.ui.purchases.SupplierMetadataStore.loadAll(context)
        assertEquals(2, loadedSuppliers.size)
        assertEquals(0, BigDecimal("500").compareTo(loadedSuppliers["supplier a"]!!.openingBalance))
        assertEquals(0, BigDecimal.ZERO.compareTo(loadedSuppliers["supplier b"]!!.openingBalance))

        // 3. clearAllLocalDataAndSignOut clears supplier_metadata_prefs and khatawise_settings_extra_prefs
        val extraSettingsPrefs = context.getSharedPreferences("khatawise_settings_extra_prefs", Context.MODE_PRIVATE)
        extraSettingsPrefs.edit().putString("gst_rate", "5").commit()

        val repo = com.example.data.repository.CattleFeedRepository(context)
        repo.clearAllLocalDataAndSignOut()

        assertTrue(com.example.ui.purchases.SupplierMetadataStore.loadAll(context).isEmpty())
        assertNull(extraSettingsPrefs.getString("gst_rate", null))
    }
}




