package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.CattleFeedRepository
import com.example.data.repository.SaleItemRequest
import com.example.data.repository.shouldRunAutoSync
import com.example.model.BillData
import com.example.model.BillItem
import com.example.model.Customer
import com.example.model.Product
import com.example.model.Role
import com.example.model.User
import com.example.reminder.ReminderScheduler
import com.example.ui.billing.computeBillSummary
import com.example.ui.inventory.InventoryItemMeta
import com.example.ui.inventory.InventoryMetaPrefs
import com.example.ui.inventory.InventoryStockStatus
import com.example.ui.inventory.computeStockStatus
import com.example.ui.inventory.createPurchaseInvoicesFromReorder
import com.example.ui.inventory.formatProductStockShort
import com.example.ui.inventory.isProductLowStock
import com.example.ui.settings.SettingsExtraPrefsStore
import com.example.ui.settings.dailyNotificationId
import com.example.ui.settings.renderReminderMessageFromTemplate
import com.example.util.BackupExportUtil
import com.example.util.BillGenerator
import com.example.util.BillLayoutConfig
import com.example.util.CurrencyUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.util.Calendar
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AuditFixesRegressionTest {

    @After
    fun resetCurrencyFormatDefault() {
        CurrencyUtils.useIndianNumberFormat = true
    }

    @Test
    fun computeBillSummary_inclusiveVsExclusiveGst_doesNotOverchargeInclusive() {
        val subtotal = BigDecimal("1050")

        val exclusive = computeBillSummary(
            itemsSubtotal = subtotal,
            gstEnabled = true,
            gstRatePercent = BigDecimal("5"),
            pricesIncludeGst = false,
            receivedInput = BigDecimal.ZERO,
            isWalkInCash = false
        )
        assertFalse(exclusive.gstInclusive)
        // 1050 * 5 / 100 = 52.50 -> rounded HALF_UP to 53; billAmount = 1103
        assertEquals(0, BigDecimal("53").compareTo(exclusive.gstTaxRupees))
        assertEquals(0, BigDecimal("1103").compareTo(exclusive.billAmount))

        val inclusive = computeBillSummary(
            itemsSubtotal = subtotal,
            gstEnabled = true,
            gstRatePercent = BigDecimal("5"),
            pricesIncludeGst = true,
            receivedInput = BigDecimal.ZERO,
            isWalkInCash = false
        )
        assertTrue(inclusive.gstInclusive)
        // 1050 * 5 / 105 = 50 included GST; total payable stays 1050
        assertEquals(0, BigDecimal("50").compareTo(inclusive.gstTaxRupees))
        assertEquals(0, BigDecimal("1050").compareTo(inclusive.billAmount))
    }

    @Test
    fun recordMultiItemSale_pricesIncludeGst_doesNotInflateStoredSaleOrUdhari() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CattleFeedRepository(context)
        val admin = User(
            id = "admin-${UUID.randomUUID()}",
            name = "Owner",
            role = Role.ADMINISTRATOR,
            pinHash = "",
            isActive = true
        )
        repo.insertUser(admin)
        repo.setActiveUser(admin.id)

        val prodId = "prod-${UUID.randomUUID()}"
        val custId = "cust-${UUID.randomUUID()}"
        repo.saveProduct(
            Product(
                id = prodId,
                feedName = "Binola Khal",
                kgPerBag = BigDecimal("50"),
                currentStockKg = BigDecimal("500"),
                averagePurchaseCostPerKg = BigDecimal("18"),
                sellingPricePerKg = BigDecimal("21"), // 1050 per bag
                looseSellingPricePerKg = BigDecimal("22"),
                isLooseOnly = false
            ),
            actor = admin,
            performedByRole = Role.ADMINISTRATOR
        )
        repo.saveCustomer(
            Customer(
                id = custId,
                name = "Ramesh Dairy",
                phone = "9876543210",
                village = "Jaipur"
            )
        )

        val (sales, billData) = repo.recordMultiItemSale(
            customerId = custId,
            items = listOf(SaleItemRequest(productId = prodId, bags = 1, looseKg = BigDecimal.ZERO)),
            paidAmount = BigDecimal.ZERO,
            soldByUserId = admin.id,
            performedByRole = Role.ADMINISTRATOR,
            gstTaxAmount = BigDecimal("50.00"),
            pricesIncludeGst = true
        )

        assertTrue(billData.gstInclusive)
        assertEquals(0, BigDecimal("1050.00").compareTo(billData.subtotal))
        assertEquals(0, BigDecimal("1050.00").compareTo(sales.first().totalSalePrice))
        assertEquals(0, BigDecimal("1050.00").compareTo(sales.first().udhariAmount))
    }

    @Test
    fun currencyFormattingAndTextScaleModes_reflectPreferences() {
        CurrencyUtils.useIndianNumberFormat = true
        assertEquals("₹1,23,456", CurrencyUtils.formatInr(BigDecimal("123456")))
        assertEquals("1,00,000", CurrencyUtils.formatNumber(BigDecimal("100000")))

        CurrencyUtils.useIndianNumberFormat = false
        assertEquals("₹123,456", CurrencyUtils.formatInr(BigDecimal("123456")))
        assertEquals("100,000", CurrencyUtils.formatNumber(BigDecimal("100000")))

        assertEquals(0.90f, SettingsExtraPrefsStore.fontScaleForMode("Small"), 0.001f)
        assertEquals(1.00f, SettingsExtraPrefsStore.fontScaleForMode("Normal"), 0.001f)
        assertEquals(1.12f, SettingsExtraPrefsStore.fontScaleForMode("Large"), 0.001f)
    }

    @Test
    fun billGenerator_honorsBillLayoutConfigPrefixGstSplitAndToggles() {
        val bill = BillData(
            billNumber = "1042",
            date = System.currentTimeMillis(),
            customerName = "Suresh Yadav",
            customerPhone = "9876543210",
            customerVillage = "Alwar",
            items = listOf(
                BillItem(
                    feedName = "Mustard Khal",
                    bags = 2,
                    looseKg = BigDecimal.ZERO,
                    totalKg = BigDecimal("100"),
                    pricePerKg = BigDecimal("21"),
                    itemTotal = BigDecimal("2100")
                )
            ),
            subtotal = BigDecimal("2100"),
            paidAmount = BigDecimal("1000"),
            udhariAmount = BigDecimal("1100"),
            previousUdhari = BigDecimal("500"),
            newTotalUdhari = BigDecimal("1600"),
            staffName = "Owner",
            itemsSubtotal = BigDecimal("2100"),
            gstTaxAmount = BigDecimal("100"),
            gstInclusive = true
        )

        val fullText = BillGenerator.generateWhatsAppText(
            bill = bill,
            shopName = "Shree Ram Pashu Aahar",
            shopUpiId = "ram@upi",
            shopGstin = "08ABCDE1234F1Z5",
            layoutConfig = BillLayoutConfig(
                billPrefix = "INV-",
                showGstin = true,
                showCustomerDetails = true,
                showGstSplit = true,
                showPayNowQr = true,
                showSignatureFooter = true
            )
        )
        assertTrue(fullText.contains("INV-1042"))
        assertTrue(fullText.contains("GSTIN: 08ABCDE1234F1Z5"))
        assertTrue(fullText.contains("Incl. GST"))
        assertTrue(fullText.contains("CGST"))
        assertTrue(fullText.contains("SGST"))
        assertTrue(fullText.contains("ram@upi"))
        assertTrue(fullText.contains("Suresh Yadav"))

        val minimalText = BillGenerator.generateWhatsAppText(
            bill = bill,
            shopName = "Shree Ram Pashu Aahar",
            shopUpiId = "ram@upi",
            shopGstin = "08ABCDE1234F1Z5",
            layoutConfig = BillLayoutConfig(
                billPrefix = "#",
                showGstin = false,
                showCustomerDetails = false,
                showGstSplit = false,
                showPayNowQr = false,
                showSignatureFooter = false
            )
        )
        assertTrue(minimalText.contains("#1042"))
        assertFalse(minimalText.contains("GSTIN:"))
        assertFalse(minimalText.contains("Suresh Yadav"))
        assertFalse(minimalText.contains("CGST"))
        assertFalse(minimalText.contains("ram@upi"))
    }

    @Test
    fun autoSyncGating_andReminderTimeAndQuietHours_behaveCorrectly() {
        assertFalse(shouldRunAutoSync(autoSync = false, wifiOnly = false, isWifiConnected = true))
        assertFalse(shouldRunAutoSync(autoSync = true, wifiOnly = true, isWifiConnected = false))
        assertTrue(shouldRunAutoSync(autoSync = true, wifiOnly = true, isWifiConnected = true))
        assertTrue(shouldRunAutoSync(autoSync = true, wifiOnly = false, isWifiConnected = false))

        assertEquals(8, ReminderScheduler.parseReminderAlertHour("8 AM"))
        assertEquals(10, ReminderScheduler.parseReminderAlertHour("10 AM"))
        assertEquals(18, ReminderScheduler.parseReminderAlertHour("6 PM"))

        assertTrue(ReminderScheduler.isInQuietHours(21))
        assertTrue(ReminderScheduler.isInQuietHours(23))
        assertTrue(ReminderScheduler.isInQuietHours(0))
        assertTrue(ReminderScheduler.isInQuietHours(7))
        assertFalse(ReminderScheduler.isInQuietHours(8))
        assertFalse(ReminderScheduler.isInQuietHours(14))
        assertFalse(ReminderScheduler.isInQuietHours(20))
    }

    @Test
    fun looseOnlyLowStockDetection_dailyNotificationIds_andBlankUpiTemplate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val looseProduct = Product(
            id = "loose-1",
            feedName = "Chokar Loose",
            kgPerBag = BigDecimal.ONE,
            currentStockKg = BigDecimal("20"),
            isLooseOnly = true
        )
        // Default reorderLooseKg is 50kg, so 20kg loose item must be LOW (not falsely IN_STOCK)
        assertEquals(InventoryStockStatus.LOW, computeStockStatus(looseProduct, InventoryItemMeta()))
        assertTrue(isProductLowStock(context, looseProduct))
        assertEquals("20 kg", formatProductStockShort(looseProduct, isHindi = false))

        val day1 = Calendar.getInstance().apply { set(2026, Calendar.MAY, 10, 10, 0) }.timeInMillis
        val day2 = Calendar.getInstance().apply { set(2026, Calendar.MAY, 11, 10, 0) }.timeInMillis
        assertNotEquals(
            dailyNotificationId("collections_due_today", day1),
            dailyNotificationId("collections_due_today", day2)
        )

        val extraPrefs = SettingsExtraPrefsStore(context)
        val renderedWithoutUpi = renderReminderMessageFromTemplate(
            extraPrefs = extraPrefs,
            templateId = "overdue_notice",
            isHindi = false,
            customerName = "Ramesh",
            amountFormatted = "₹1,200",
            promiseDateFormatted = "10 May",
            balanceFormatted = "₹1,200",
            shopName = "Shree Ram Store",
            shopUpi = ""
        )
        assertFalse(renderedWithoutUpi.contains("{upi}"))
        assertFalse(renderedWithoutUpi.contains("UPI:"))
    }

    @Test
    fun hiddenFromBilling_reorderPurchaseBills_andBackupRestoreRoundtrip() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = CattleFeedRepository(context)
        val admin = User(
            id = "admin-${UUID.randomUUID()}",
            name = "Admin",
            role = Role.ADMINISTRATOR,
            pinHash = "",
            isActive = true
        )
        repo.insertUser(admin)
        repo.setActiveUser(admin.id)

        // 1. Hide from billing persistence + cleanup
        InventoryMetaPrefs.setHiddenFromBilling(context, "prod-hide-1", true)
        assertTrue(InventoryMetaPrefs.isHiddenFromBilling(context, "prod-hide-1"))
        assertTrue("prod-hide-1" in InventoryMetaPrefs.hiddenFromBillingFlow.value)
        InventoryMetaPrefs.clearAll(context)
        assertFalse(InventoryMetaPrefs.isHiddenFromBilling(context, "prod-hide-1"))
        assertTrue(InventoryMetaPrefs.hiddenFromBillingFlow.value.isEmpty())

        // 2. Reorder list creates real supplier-grouped PurchaseInvoice records in Room
        val p1 = Product(
            id = "p-reord-1-${UUID.randomUUID()}",
            feedName = "Mustard Khal",
            kgPerBag = BigDecimal("50"),
            currentStockKg = BigDecimal("50"),
            averagePurchaseCostPerKg = BigDecimal("20"),
            sellingPricePerKg = BigDecimal("24"),
            isLooseOnly = false
        )
        val p2 = Product(
            id = "p-reord-2-${UUID.randomUUID()}",
            feedName = "Chokar Loose",
            kgPerBag = BigDecimal.ONE,
            currentStockKg = BigDecimal("10"),
            averagePurchaseCostPerKg = BigDecimal("15"),
            sellingPricePerKg = BigDecimal("18"),
            isLooseOnly = true
        )
        repo.saveProduct(p1, actor = admin, performedByRole = Role.ADMINISTRATOR)
        repo.saveProduct(p2, actor = admin, performedByRole = Role.ADMINISTRATOR)

        val createdInvoices = createPurchaseInvoicesFromReorder(
            repository = repo,
            selectedPairs = listOf(p1 to 10, p2 to 60),
            metaMap = mapOf(
                p1.id to InventoryItemMeta(supplierName = "Gupta Oil Mills"),
                p2.id to InventoryItemMeta(supplierName = "Sharma Traders")
            ),
            recordedByUserId = admin.id,
            performedByRole = Role.ADMINISTRATOR
        )
        assertEquals(2, createdInvoices.size)
        val allInvoices = repo.allPurchaseInvoices.first()
        assertTrue(allInvoices.any { it.wholesalerName == "Gupta Oil Mills" })
        assertTrue(allInvoices.any { it.wholesalerName == "Sharma Traders" })

        // 3. Local backup snapshot creation + JSON restore roundtrip
        val customers = repo.allCustomers.first()
        val products = repo.allProducts.first()
        val sales = repo.allSales.first()
        val payments = repo.allPayments.first()
        val snapshotFile = BackupExportUtil.saveLocalBackupSnapshot(
            context = context,
            shopName = "Test Feed Store",
            customers = customers,
            products = products,
            sales = sales,
            payments = payments
        )
        assertTrue(snapshotFile.exists())
        assertTrue(BackupExportUtil.listLocalBackupSnapshots(context).any { it.name == snapshotFile.name })
        val restored = repo.restoreFromBackupJson(
            jsonText = snapshotFile.readText(),
            actor = admin,
            performedByRole = Role.ADMINISTRATOR
        )
        assertTrue(restored >= 2)
    }
}
