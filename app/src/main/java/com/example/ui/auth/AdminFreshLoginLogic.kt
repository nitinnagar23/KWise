package com.example.ui.auth

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure domain models and logic for the Fresh Admin Login flow:
 * - Classifying whether an authenticated Admin Google ID already has a registered shop in Firestore
 * - Formatting read-only shop details for preview & confirmation before opening
 * - Managing deterministic screen transitions for both registered and unregistered Admin IDs
 */
data class RegisteredShopInfo(
    val shopId: String,
    val shopName: String,
    val ownerName: String,
    val accountEmail: String,
    val shopPhone: String,
    val shopAddress: String,
    val shopGstin: String,
    val shopUpiId: String,
    val watchThreshold: Double = 2000.0,
    val criticalThreshold: Double = 5000.0,
    val updatedAtMillis: Long = 0L
)

data class ReadOnlyShopInfoRow(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    val value: String,
    val isMissing: Boolean
)

sealed class AdminShopLookupOutcome {
    data class Found(val shops: List<RegisteredShopInfo>) : AdminShopLookupOutcome()
    data object NotRegistered : AdminShopLookupOutcome()
    data class Error(val message: String) : AdminShopLookupOutcome()
}

sealed class AdminFreshLoginStep {
    data object Checking : AdminFreshLoginStep()
    data class ShopFoundOptions(val shops: List<RegisteredShopInfo>) : AdminFreshLoginStep()
    data class ReadOnlyShopConfirmation(
        val selectedShop: RegisteredShopInfo,
        val allShops: List<RegisteredShopInfo>
    ) : AdminFreshLoginStep()
    data object NoShopRegistered : AdminFreshLoginStep()
    data class LookupFailed(val message: String) : AdminFreshLoginStep()
}

object AdminFreshLoginLogic {

    private val PLACEHOLDER_SHOP_NAMES = setOf(
        "",
        "khatawise store",
        "pashu aahar store"
    )

    fun isPlaceholderShopName(name: String?): Boolean {
        val normalized = name?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return normalized in PLACEHOLDER_SHOP_NAMES
    }

    /**
     * Parses a Firestore `users/{adminUid}` document map into a [RegisteredShopInfo]
     * if it represents a genuinely registered shop.
     *
     * Returns `null` when the document is absent or contains only auto-generated default
     * placeholder values without any shop profile metadata or existing cloud records.
     */
    fun parseRegisteredShopFromMap(
        adminUid: String,
        data: Map<String, Any?>?,
        accountEmail: String,
        accountDisplayName: String,
        hasExistingBusinessData: Boolean = false
    ): RegisteredShopInfo? {
        if (adminUid.isBlank() || data == null) return null

        val rawShopName = readNonBlankString(data, "shopName")
            .ifBlank { readNonBlankString(data, "storeName") }
        val shopAddress = readNonBlankString(data, "shopAddress")
        val shopPhone = readNonBlankString(data, "shopPhone")
            .ifBlank { readNonBlankString(data, "phone") }
        val shopGstin = readNonBlankString(data, "shopGstin")
        val shopUpiId = readNonBlankString(data, "shopUpiId")
        val ownerName = readNonBlankString(data, "ownerName")
            .ifBlank { accountDisplayName.trim() }
            .ifBlank { accountEmail.substringBefore("@").trim() }
            .ifBlank { "Store Admin" }
        val resolvedEmail = readNonBlankString(data, "email")
            .ifBlank { accountEmail.trim() }
        val watchThreshold = readPositiveDouble(data, "watchThreshold", 2000.0)
        val criticalThreshold = readPositiveDouble(data, "criticalThreshold", 5000.0)
        val updatedAtMillis = readLong(data, "updatedAt") ?: 0L

        val hasCustomName = !isPlaceholderShopName(rawShopName)
        val hasProfileMetadata = shopAddress.isNotBlank() ||
            shopPhone.isNotBlank() ||
            shopGstin.isNotBlank() ||
            shopUpiId.isNotBlank()

        if (!hasCustomName && !hasProfileMetadata && !hasExistingBusinessData) {
            return null
        }

        val displayShopName = rawShopName.ifBlank { "KhataWise Store" }

        return RegisteredShopInfo(
            shopId = adminUid,
            shopName = displayShopName,
            ownerName = ownerName,
            accountEmail = resolvedEmail,
            shopPhone = shopPhone,
            shopAddress = shopAddress,
            shopGstin = shopGstin,
            shopUpiId = shopUpiId,
            watchThreshold = watchThreshold,
            criticalThreshold = criticalThreshold,
            updatedAtMillis = updatedAtMillis
        )
    }

    fun stepFromLookupOutcome(outcome: AdminShopLookupOutcome): AdminFreshLoginStep {
        return when (outcome) {
            is AdminShopLookupOutcome.Found -> {
                if (outcome.shops.isNotEmpty()) {
                    AdminFreshLoginStep.ShopFoundOptions(outcome.shops)
                } else {
                    AdminFreshLoginStep.NoShopRegistered
                }
            }
            AdminShopLookupOutcome.NotRegistered -> AdminFreshLoginStep.NoShopRegistered
            is AdminShopLookupOutcome.Error -> AdminFreshLoginStep.LookupFailed(outcome.message)
        }
    }

    fun selectShopForReadOnlyReview(
        currentStep: AdminFreshLoginStep,
        shop: RegisteredShopInfo
    ): AdminFreshLoginStep {
        val shops = when (currentStep) {
            is AdminFreshLoginStep.ShopFoundOptions -> currentStep.shops
            is AdminFreshLoginStep.ReadOnlyShopConfirmation -> currentStep.allShops
            else -> listOf(shop)
        }
        return AdminFreshLoginStep.ReadOnlyShopConfirmation(
            selectedShop = shop,
            allShops = shops
        )
    }

    fun navigateBack(currentStep: AdminFreshLoginStep): AdminFreshLoginStep? {
        return when (currentStep) {
            is AdminFreshLoginStep.ReadOnlyShopConfirmation ->
                AdminFreshLoginStep.ShopFoundOptions(currentStep.allShops)
            else -> null
        }
    }

    /**
     * Builds the ordered read-only field rows shown before confirming and opening an existing shop.
     */
    fun buildReadOnlyShopInfoRows(
        shop: RegisteredShopInfo,
        notSetLabel: String = "Not set",
        formattedLastUpdated: String? = null
    ): List<ReadOnlyShopInfoRow> {
        fun row(
            key: String,
            labelEn: String,
            labelHi: String,
            rawValue: String
        ): ReadOnlyShopInfoRow {
            val trimmed = rawValue.trim()
            return ReadOnlyShopInfoRow(
                key = key,
                labelEn = labelEn,
                labelHi = labelHi,
                value = trimmed.ifBlank { notSetLabel },
                isMissing = trimmed.isBlank()
            )
        }

        val lastUpdatedDisplay = formattedLastUpdated
            ?: formatLastUpdatedMillis(shop.updatedAtMillis)

        return listOf(
            row("shop_name", "Shop name", "दुकान का नाम", shop.shopName),
            row("owner_name", "Owner name", "मालिक का नाम", shop.ownerName),
            row("admin_email", "Admin ID", "एडमिन आईडी", shop.accountEmail),
            row("shop_phone", "Mobile number", "मोबाइल नंबर", shop.shopPhone),
            row("shop_address", "Village / Address", "गाँव / पता", shop.shopAddress),
            row("shop_gstin", "GSTIN", "जीएसटीआईएन", shop.shopGstin),
            row("shop_upi", "UPI ID", "यूपीआई आईडी", shop.shopUpiId),
            row("last_updated", "Last synced", "अंतिम अपडेट", lastUpdatedDisplay)
        )
    }

    fun formatLastUpdatedMillis(updatedAtMillis: Long): String {
        if (updatedAtMillis <= 0L) return ""
        val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return formatter.format(Date(updatedAtMillis))
    }

    fun buildShopSubtitle(shop: RegisteredShopInfo): String {
        val parts = listOf(shop.shopAddress.trim(), shop.shopPhone.trim())
            .filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) {
            parts.joinToString(" · ")
        } else if (shop.ownerName.isNotBlank()) {
            shop.ownerName.trim()
        } else {
            shop.accountEmail.trim()
        }
    }

    private fun readNonBlankString(data: Map<String, Any?>, key: String): String {
        val raw = data[key] as? String ?: return ""
        return raw.trim()
    }

    private fun readPositiveDouble(data: Map<String, Any?>, key: String, fallback: Double): Double {
        val raw = data[key] ?: return fallback
        val parsed = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
        return if (parsed != null && parsed > 0.0) parsed else fallback
    }

    private fun readLong(data: Map<String, Any?>, key: String): Long? {
        val raw = data[key] ?: return null
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull()
            else -> null
        }
    }
}
