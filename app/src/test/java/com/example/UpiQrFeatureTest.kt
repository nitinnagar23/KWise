package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.upi.ActiveUpiResolution
import com.example.upi.SavedUpiAccount
import com.example.upi.UpiAmountValidation
import com.example.upi.UpiDevicePrefs
import com.example.upi.UpiQrLogic
import com.example.upi.UpiQrRenderer
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class UpiQrFeatureTest {

    private fun decodeQrBitmap(bitmap: Bitmap): String {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        return QRCodeReader().decode(binaryBitmap, hints).text
    }

    @Test
    fun linkFormat_for1450_and_0_50_exactSpecNoTnNoTr() {
        val link1450 = UpiQrLogic.buildUpiPaymentLink(
            upiId = "sharma@okaxis",
            payeeName = "Sharma Feeds",
            amount = BigDecimal("1450")
        )
        assertEquals(
            "upi://pay?pa=sharma@okaxis&pn=Sharma%20Feeds&am=1450.00&cu=INR",
            link1450
        )
        assertFalse(link1450.contains("&tn="))
        assertFalse(link1450.contains("&tr="))
        assertFalse(link1450.contains("+"))

        val linkPaise = UpiQrLogic.buildUpiPaymentLink(
            upiId = "sharma.dairy_1@ybl",
            payeeName = "Sharma Dairy",
            amount = BigDecimal("0.5")
        )
        assertEquals(
            "upi://pay?pa=sharma.dairy_1@ybl&pn=Sharma%20Dairy&am=0.50&cu=INR",
            linkPaise
        )
    }

    @Test
    fun payeeName_withSpaces_HindiLetters_and30CharCap() {
        val hindiName = "शर्मा पशु आहार भंडार"
        val link = UpiQrLogic.buildUpiPaymentLink(
            upiId = "sharma@okhdfcbank",
            payeeName = "  $hindiName  ",
            amount = BigDecimal("750")
        )
        assertTrue(link.startsWith("upi://pay?pa=sharma@okhdfcbank&pn="))
        assertTrue(link.endsWith("&am=750.00&cu=INR"))
        assertFalse(link.contains("+"))
        assertTrue(link.contains("%20"))

        val longName = "Shri Ganesh Pashu Aahar And Dairy Wholesale Center"
        val capped = UpiQrLogic.sanitizePayeeName(longName)
        assertTrue(capped.length <= UpiQrLogic.MAX_PAYEE_NAME_LENGTH)
    }

    @Test
    fun amountValidation_enforcesUpiRangeAndLimit() {
        assertEquals(UpiAmountValidation.EMPTY, UpiQrLogic.validateUpiAmount(null))
        assertEquals(UpiAmountValidation.EMPTY, UpiQrLogic.validateUpiAmount(BigDecimal.ZERO))
        assertEquals(UpiAmountValidation.EMPTY, UpiQrLogic.validateUpiAmount(BigDecimal("-10")))
        assertEquals(UpiAmountValidation.VALID, UpiQrLogic.validateUpiAmount(BigDecimal("0.50")))
        assertEquals(UpiAmountValidation.VALID, UpiQrLogic.validateUpiAmount(BigDecimal("100000")))
        assertEquals(UpiAmountValidation.VALID, UpiQrLogic.validateUpiAmount(BigDecimal("100000.00")))
        assertEquals(UpiAmountValidation.TOO_HIGH, UpiQrLogic.validateUpiAmount(BigDecimal("100000.01")))
        assertEquals(UpiAmountValidation.TOO_HIGH, UpiQrLogic.validateUpiAmount(BigDecimal("150000")))
        assertEquals("Amount is too high for UPI.", UpiQrLogic.AMOUNT_TOO_HIGH_ERROR)
    }

    @Test
    fun upiIdValidation_checksAllowedCharactersAndFormat() {
        assertTrue(UpiQrLogic.validateUpiId("sharma@okaxis"))
        assertTrue(UpiQrLogic.validateUpiId("shop.counter_1-a@sbi"))
        assertTrue(UpiQrLogic.validateUpiId("9876543210@ybl"))

        assertFalse(UpiQrLogic.validateUpiId(""))
        assertFalse(UpiQrLogic.validateUpiId("sharma"))
        assertFalse(UpiQrLogic.validateUpiId("@okaxis"))
        assertFalse(UpiQrLogic.validateUpiId("sharma@"))
        assertFalse(UpiQrLogic.validateUpiId("sharma @okaxis"))
        assertFalse(UpiQrLogic.validateUpiId("sharma@@okaxis"))
        assertFalse(UpiQrLogic.validateUpiId("a@b"))
    }

    @Test
    fun renderedGPayStyle1024Png_decodesBackToExactUpiLink_andHasWhiteQuietZone() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val linksToVerify = listOf(
            UpiQrLogic.buildUpiPaymentLink("sharma@okaxis", "Sharma Feeds", BigDecimal("1450")),
            UpiQrLogic.buildUpiPaymentLink("counter2@ybl", "Kisan Pashu Aahar", BigDecimal("0.50")),
            UpiQrLogic.buildUpiPaymentLink("shop@oksbi", "शर्मा पशु आहार", BigDecimal("99999.50"))
        )

        for (expectedLink in linksToVerify) {
            val bitmap = UpiQrRenderer.renderUpiQrPngBitmap(context, expectedLink, 1024)
            try {
                assertEquals(1024, bitmap.width)
                assertEquals(1024, bitmap.height)
                // Quiet zone corner pixels must be pure white (#FFFFFF)
                assertEquals(Color.WHITE, bitmap.getPixel(0, 0))
                assertEquals(Color.WHITE, bitmap.getPixel(1023, 0))
                assertEquals(Color.WHITE, bitmap.getPixel(0, 1023))
                assertEquals(Color.WHITE, bitmap.getPixel(1023, 1023))

                // Round-trip scan verification via ZXing QRCodeReader
                val decoded = decodeQrBitmap(bitmap)
                assertEquals(expectedLink, decoded)
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test
    fun shareQrImageOnly_savesExactFilename_noExtraText_andCleansOldCache() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val amount = BigDecimal("1450")
        val link = UpiQrLogic.buildUpiPaymentLink("sharma@okaxis", "Sharma Feeds", amount)

        // Seed a stale >24h file to verify cleanup
        val cacheDir = UpiDevicePrefs.getQrCacheDir(context)
        val staleFile = File(cacheDir, "UPI-QR_old.png").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(System.currentTimeMillis() - (25L * 60L * 60L * 1000L))
        }
        assertTrue(staleFile.exists())

        val pngFile = UpiQrRenderer.saveUpiQrPngToCache(context, link, amount)
        assertEquals("UPI-QR_1450.png", pngFile.name)
        assertTrue(pngFile.exists())
        assertTrue(pngFile.length() > 1000L)
        assertFalse("Stale file >24h should have been deleted", staleFile.exists())

        assertEquals("UPI-QR_0.50.png", UpiQrLogic.buildShareFileName(BigDecimal("0.5")))

        val shareIntent = UpiQrRenderer.buildImageOnlyShareIntent(context, pngFile)
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("image/png", shareIntent.type)
        assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertNotNull(shareIntent.clipData)
        @Suppress("DEPRECATION")
        val streamUri = shareIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        assertNotNull(streamUri)
        // Strict §6 image-only guarantee: zero text, zero subject, zero caption!
        assertNull(shareIntent.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(shareIntent.getStringExtra(Intent.EXTRA_SUBJECT))

        // Cleanup on app close
        UpiDevicePrefs.clearAllQrCacheFiles(context)
        assertFalse(pngFile.exists())
    }

    @Test
    fun multiUpiAccounts_perDeviceDefault_andDeleteDefaultRules() {
        val firstSave = UpiQrLogic.saveUpiAccount(
            accounts = emptyList(),
            currentDefaultId = null,
            editingId = null,
            label = "Shop UPI",
            upiId = "sharma@okaxis",
            payeeName = "Sharma Feeds",
            makeDefault = false, // First ID auto-becomes default even if false
            nowMillis = 1000L,
            newId = "upi_1"
        )
        assertEquals(1, firstSave.accounts.size)
        assertEquals("upi_1", firstSave.deviceDefaultId)

        val secondSave = UpiQrLogic.saveUpiAccount(
            accounts = firstSave.accounts,
            currentDefaultId = firstSave.deviceDefaultId,
            editingId = null,
            label = "Counter 2",
            upiId = "counter2@ybl",
            payeeName = "Sharma Counter 2",
            makeDefault = false,
            nowMillis = 2000L,
            newId = "upi_2"
        )
        assertEquals(2, secondSave.accounts.size)
        assertEquals("upi_1", secondSave.deviceDefaultId)

        // Duplicate warning check (case-insensitive)
        assertNotNull(UpiQrLogic.findDuplicateUpiAccount(secondSave.accounts, "SHARMA@OKAXIS"))
        assertNull(UpiQrLogic.findDuplicateUpiAccount(secondSave.accounts, "SHARMA@OKAXIS", excludeId = "upi_1"))

        // Two devices share the same synced list but have different local defaults (§5.3)
        val syncedJson = UpiQrLogic.serializeAccounts(secondSave.accounts)
        val restoredOnPhoneB = UpiQrLogic.deserializeAccounts(syncedJson)
        assertEquals(2, restoredOnPhoneB.size)

        val phoneAResolution = UpiQrLogic.resolveDeviceActiveUpiAccount(restoredOnPhoneB, "upi_1")
        val phoneBInitial = UpiQrLogic.resolveDeviceActiveUpiAccount(restoredOnPhoneB, null)
        val phoneBSelected = UpiQrLogic.resolveDeviceActiveUpiAccount(restoredOnPhoneB, "upi_2")

        assertEquals("upi_1", (phoneAResolution as ActiveUpiResolution.Ready).account.id)
        assertTrue(phoneBInitial is ActiveUpiResolution.NeedsDeviceDefaultSelection)
        assertEquals("upi_2", (phoneBSelected as ActiveUpiResolution.Ready).account.id)

        // Deleting default promotes replacement (or oldest remaining)
        val afterDeleteDefault = UpiQrLogic.deleteUpiAccount(
            accounts = secondSave.accounts,
            currentDefaultId = "upi_1",
            deleteId = "upi_1"
        )
        assertEquals(1, afterDeleteDefault.accounts.size)
        assertEquals("upi_2", afterDeleteDefault.deviceDefaultId)
    }

    @Test
    fun legacyShopUpiMigration_talkBackLabel_andPayerSplitCustomerOnlineShare() {
        val migrated = UpiQrLogic.resolveEffectiveAccounts(
            upiAccountsJson = "",
            legacyShopUpiId = "legacy@okicici",
            shopName = "Kisan Feeds"
        )
        assertEquals(1, migrated.size)
        assertEquals("legacy@okicici", migrated.first().upiId)
        assertEquals("Shop UPI", migrated.first().label)
        assertEquals("Kisan Feeds", migrated.first().payeeName)

        // TalkBack label & Indian currency grouping (§7)
        assertEquals(
            "UPI QR code for ₹1,450 to Shop UPI",
            UpiQrLogic.formatQrTalkBackLabel(BigDecimal("1450"), "Shop UPI")
        )
        assertEquals("₹1,00,000", UpiQrLogic.formatIndianAmountDisplay(BigDecimal("100000")))
        assertEquals("₹0.50", UpiQrLogic.formatIndianAmountDisplay(BigDecimal("0.5")))

        // Split bill with a Payer (§9 #12): bill total ₹2,000, payer covers ₹1,200, customer online share ₹800
        val billTotal = BigDecimal("2000")
        val payerShare = BigDecimal("1200")
        val customerOnlineShare = billTotal.subtract(payerShare).max(BigDecimal.ZERO)
        val splitQrLink = UpiQrLogic.buildUpiPaymentLink(
            upiId = "sharma@okaxis",
            payeeName = "Sharma Feeds",
            amount = customerOnlineShare
        )
        assertTrue(splitQrLink.contains("am=800.00"))
        assertFalse(splitQrLink.contains("am=2000.00"))
    }

    @Test
    fun openAmountHomeQr_linkFormat_roundTripDecode_filename_andTalkBackLabel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val openLink = UpiQrLogic.buildOpenAmountUpiPaymentLink(
            upiId = "sharma@okaxis",
            payeeName = "Sharma Feeds"
        )
        assertEquals("upi://pay?pa=sharma@okaxis&pn=Sharma%20Feeds&cu=INR", openLink)
        assertFalse(openLink.contains("&am="))
        assertFalse(openLink.contains("&tn="))
        assertFalse(openLink.contains("&tr="))

        // Round-trip scan verification via ZXing on 1024×1024 GPay-style PNG
        val bitmap = UpiQrRenderer.renderUpiQrPngBitmap(context, openLink, 1024)
        try {
            assertEquals(openLink, decodeQrBitmap(bitmap))
        } finally {
            bitmap.recycle()
        }

        // Open-amount share filename & TalkBack label
        assertEquals("UPI-QR.png", UpiQrLogic.buildShareFileName(null))
        assertEquals("UPI QR code to Shop UPI", UpiQrLogic.formatQrTalkBackLabel(null, "Shop UPI"))

        val savedFile = UpiQrRenderer.saveUpiQrPngToCache(context, openLink, null)
        assertEquals("UPI-QR.png", savedFile.name)
        assertTrue(savedFile.exists() && savedFile.length() > 1000L)
        UpiDevicePrefs.clearAllQrCacheFiles(context)
    }

    @Test
    fun setAmountKeypad_indianGrouping_andOptionalNoteEncoding() {
        // Indian grouping for live keypad display
        assertEquals("0", UpiQrLogic.formatAmountInputWithIndianGrouping(""))
        assertEquals("1,500", UpiQrLogic.formatAmountInputWithIndianGrouping("1500"))
        assertEquals("1,00,000", UpiQrLogic.formatAmountInputWithIndianGrouping("100000"))
        assertEquals("1,500.", UpiQrLogic.formatAmountInputWithIndianGrouping("1500."))
        assertEquals("1,500.5", UpiQrLogic.formatAmountInputWithIndianGrouping("1500.5"))
        assertEquals("1,500.50", UpiQrLogic.formatAmountInputWithIndianGrouping("1500.50"))

        // Keypad input state transitions
        var raw = ""
        raw = UpiQrLogic.applyKeypadKey(raw, "0")
        assertEquals("0", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, "1") // leading 0 replaced
        assertEquals("1", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, "5")
        raw = UpiQrLogic.applyKeypadKey(raw, "0")
        raw = UpiQrLogic.applyKeypadKey(raw, "0")
        assertEquals("1500", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, ".")
        assertEquals("1500.", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, ".") // duplicate dot ignored
        assertEquals("1500.", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, "2")
        raw = UpiQrLogic.applyKeypadKey(raw, "5")
        raw = UpiQrLogic.applyKeypadKey(raw, "9") // 3rd decimal ignored
        assertEquals("1500.25", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, "BACKSPACE")
        assertEquals("1500.2", raw)
        raw = UpiQrLogic.applyKeypadKey(raw, "CLEAR")
        assertEquals("", raw)

        // Optional note: omitted when null/blank, included with %20 when provided
        val linkWithoutNote = UpiQrLogic.buildUpiPaymentLink(
            upiId = "gurjar@upi",
            payeeName = "Gurjar",
            amount = BigDecimal("1500"),
            note = "   "
        )
        assertEquals("upi://pay?pa=gurjar@upi&pn=Gurjar&am=1500.00&cu=INR", linkWithoutNote)
        assertFalse(linkWithoutNote.contains("&tn="))

        val linkWithNote = UpiQrLogic.buildUpiPaymentLink(
            upiId = "gurjar@upi",
            payeeName = "Gurjar",
            amount = BigDecimal("1500"),
            note = "Business payment"
        )
        assertEquals(
            "upi://pay?pa=gurjar@upi&pn=Gurjar&am=1500.00&cu=INR&tn=Business%20payment",
            linkWithNote
        )
    }
}

