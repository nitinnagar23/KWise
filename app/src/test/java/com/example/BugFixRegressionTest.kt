package com.example

import com.example.data.repository.CattleFeedRepository
import com.example.model.BillData
import com.example.model.BillItem
import com.example.model.Product
import com.example.model.Role
import com.example.ui.billing.BillCartLine
import com.example.ui.billing.BillingViewModel
import com.example.util.BillGenerator
import org.junit.Assert.assertEquals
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
}
