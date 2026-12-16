package com.example

import com.example.ui.auth.AdminFreshLoginLogic
import com.example.ui.auth.AdminFreshLoginStep
import com.example.ui.auth.AdminShopLookupOutcome
import com.example.ui.auth.RegisteredShopInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminFreshLoginTest {

    @Test
    fun parseRegisteredShop_returnsShopWhenRealProfileExists() {
        val data = mapOf<String, Any?>(
            "shopName" to "Nagar Pashu Aahar",
            "ownerName" to "Nitin Nagar",
            "email" to "nitin@example.com",
            "shopPhone" to "+91 9876543210",
            "shopAddress" to "Gohra, Bulandshahr",
            "shopGstin" to "09ABCDE1234F1Z5",
            "shopUpiId" to "nitin@upi",
            "watchThreshold" to 2500.0,
            "criticalThreshold" to 6000.0,
            "updatedAt" to 1765000000000L
        )

        val shop = AdminFreshLoginLogic.parseRegisteredShopFromMap(
            adminUid = "admin-uid-1",
            data = data,
            accountEmail = "nitin@example.com",
            accountDisplayName = "Nitin"
        )

        assertNotNull(shop)
        assertEquals("admin-uid-1", shop!!.shopId)
        assertEquals("Nagar Pashu Aahar", shop.shopName)
        assertEquals("Nitin Nagar", shop.ownerName)
        assertEquals("+91 9876543210", shop.shopPhone)
        assertEquals("Gohra, Bulandshahr", shop.shopAddress)
        assertEquals("09ABCDE1234F1Z5", shop.shopGstin)
        assertEquals("nitin@upi", shop.shopUpiId)
        assertEquals(2500.0, shop.watchThreshold, 0.001)
        assertEquals(6000.0, shop.criticalThreshold, 0.001)
        assertEquals(1765000000000L, shop.updatedAtMillis)
    }

    @Test
    fun parseRegisteredShop_returnsNullWhenDocMissingOrBlankPlaceholderOnly() {
        assertNull(
            AdminFreshLoginLogic.parseRegisteredShopFromMap(
                adminUid = "admin-uid-2",
                data = null,
                accountEmail = "newadmin@example.com",
                accountDisplayName = "New Admin"
            )
        )

        val placeholderOnly = mapOf<String, Any?>(
            "shopName" to "KhataWise Store",
            "storeName" to "KhataWise Store",
            "shopAddress" to "",
            "shopPhone" to "",
            "shopGstin" to "",
            "shopUpiId" to ""
        )
        assertNull(
            AdminFreshLoginLogic.parseRegisteredShopFromMap(
                adminUid = "admin-uid-2",
                data = placeholderOnly,
                accountEmail = "newadmin@example.com",
                accountDisplayName = "New Admin",
                hasExistingBusinessData = false
            )
        )
    }

    @Test
    fun parseRegisteredShop_preservesDefaultNamedShopIfMetadataOrBusinessDataExists() {
        val placeholderWithPhone = mapOf<String, Any?>(
            "shopName" to "KhataWise Store",
            "shopPhone" to "+91 9999988888"
        )
        val withPhone = AdminFreshLoginLogic.parseRegisteredShopFromMap(
            adminUid = "admin-uid-3",
            data = placeholderWithPhone,
            accountEmail = "legacy@example.com",
            accountDisplayName = "Legacy Owner",
            hasExistingBusinessData = false
        )
        assertNotNull(withPhone)
        assertEquals("KhataWise Store", withPhone!!.shopName)
        assertEquals("+91 9999988888", withPhone.shopPhone)

        val placeholderWithCloudRecords = mapOf<String, Any?>(
            "shopName" to "Pashu Aahar Store"
        )
        val withRecords = AdminFreshLoginLogic.parseRegisteredShopFromMap(
            adminUid = "admin-uid-4",
            data = placeholderWithCloudRecords,
            accountEmail = "legacy2@example.com",
            accountDisplayName = "Legacy Two",
            hasExistingBusinessData = true
        )
        assertNotNull(withRecords)
        assertEquals("Pashu Aahar Store", withRecords!!.shopName)
    }

    @Test
    fun buildReadOnlyShopInfoRows_showsAllFieldsAndMarksMissingOptionalFields() {
        val shop = RegisteredShopInfo(
            shopId = "uid-10",
            shopName = "Shree Balaji Feed Store",
            ownerName = "Rahul Sharma",
            accountEmail = "rahul@example.com",
            shopPhone = "+91 9811122233",
            shopAddress = "Gohra",
            shopGstin = "",
            shopUpiId = "rahul@okaxis",
            updatedAtMillis = 0L
        )

        val rows = AdminFreshLoginLogic.buildReadOnlyShopInfoRows(
            shop = shop,
            notSetLabel = "Not set",
            formattedLastUpdated = ""
        )

        assertEquals(8, rows.size)
        val byKey = rows.associateBy { it.key }
        assertEquals("Shree Balaji Feed Store", byKey["shop_name"]?.value)
        assertFalse(byKey["shop_name"]!!.isMissing)
        assertEquals("Rahul Sharma", byKey["owner_name"]?.value)
        assertEquals("rahul@example.com", byKey["admin_email"]?.value)
        assertEquals("+91 9811122233", byKey["shop_phone"]?.value)
        assertEquals("Gohra", byKey["shop_address"]?.value)
        assertEquals("Not set", byKey["shop_gstin"]?.value)
        assertTrue(byKey["shop_gstin"]!!.isMissing)
        assertEquals("rahul@okaxis", byKey["shop_upi"]?.value)
        assertFalse(byKey["shop_upi"]!!.isMissing)
        assertEquals("Not set", byKey["last_updated"]?.value)
        assertTrue(byKey["last_updated"]!!.isMissing)
    }

    @Test
    fun stateTransitions_handleShopFoundReadOnlyReviewBackAndNoShopRegistered() {
        val sampleShop = RegisteredShopInfo(
            shopId = "uid-1",
            shopName = "Kisan Feed Center",
            ownerName = "Amit",
            accountEmail = "amit@example.com",
            shopPhone = "+91 9000011111",
            shopAddress = "Aaghapur",
            shopGstin = "",
            shopUpiId = ""
        )

        // Registered shop found -> ShopFoundOptions -> select shop -> ReadOnlyShopConfirmation -> Back -> ShopFoundOptions
        val foundStep = AdminFreshLoginLogic.stepFromLookupOutcome(
            AdminShopLookupOutcome.Found(listOf(sampleShop))
        )
        assertTrue(foundStep is AdminFreshLoginStep.ShopFoundOptions)

        val reviewStep = AdminFreshLoginLogic.selectShopForReadOnlyReview(foundStep, sampleShop)
        assertTrue(reviewStep is AdminFreshLoginStep.ReadOnlyShopConfirmation)
        assertEquals(
            sampleShop,
            (reviewStep as AdminFreshLoginStep.ReadOnlyShopConfirmation).selectedShop
        )

        val backStep = AdminFreshLoginLogic.navigateBack(reviewStep)
        assertTrue(backStep is AdminFreshLoginStep.ShopFoundOptions)

        // No shop registered -> NoShopRegistered
        val emptyStep = AdminFreshLoginLogic.stepFromLookupOutcome(AdminShopLookupOutcome.NotRegistered)
        assertEquals(AdminFreshLoginStep.NoShopRegistered, emptyStep)
        assertNull(AdminFreshLoginLogic.navigateBack(emptyStep))

        // Empty Found list -> NoShopRegistered safely
        val emptyListStep = AdminFreshLoginLogic.stepFromLookupOutcome(
            AdminShopLookupOutcome.Found(emptyList())
        )
        assertEquals(AdminFreshLoginStep.NoShopRegistered, emptyListStep)

        // Error outcome -> LookupFailed
        val errorStep = AdminFreshLoginLogic.stepFromLookupOutcome(
            AdminShopLookupOutcome.Error("Offline")
        )
        assertTrue(errorStep is AdminFreshLoginStep.LookupFailed)
        assertEquals("Offline", (errorStep as AdminFreshLoginStep.LookupFailed).message)
    }

    @Test
    fun isPlaceholderShopName_matchesEmptyAndDefaultsCaseInsensitively() {
        assertTrue(AdminFreshLoginLogic.isPlaceholderShopName(null))
        assertTrue(AdminFreshLoginLogic.isPlaceholderShopName(""))
        assertTrue(AdminFreshLoginLogic.isPlaceholderShopName("   "))
        assertTrue(AdminFreshLoginLogic.isPlaceholderShopName("KhataWise Store"))
        assertTrue(AdminFreshLoginLogic.isPlaceholderShopName("  khatawise store  "))
        assertTrue(AdminFreshLoginLogic.isPlaceholderShopName("Pashu Aahar Store"))
        assertFalse(AdminFreshLoginLogic.isPlaceholderShopName("Gohra Feed Mart"))
    }
}
