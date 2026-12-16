package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.model.Customer
import com.example.model.PaymentStatus
import com.example.model.SaleEntry
import com.example.reports.ReportExportBuilders
import com.example.reports.ReportExportEngine
import com.example.reports.ReportShopHeaderInfo
import com.example.reports.ReportsDataEngine
import com.example.reports.StandardReportPeriod
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReportExportPdfRobolectricTest {

    private val shopHeader = ReportShopHeaderInfo(
        shopName = "Nitin Pashu Aahar",
        villageOrAddress = "Rampur Mandi",
        phone = "9876543210"
    )

    private fun dateMillis(day: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, day, 11, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun exportCsv_writesUtf8Bom_hindiText_plainNumbers_andReturnsFileProviderContentUri() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val range = ReportsDataEngine.resolveDateRange(
            period = StandardReportPeriod.CUSTOM,
            customFromMillis = dateMillis(1),
            customToMillis = dateMillis(9)
        )

        val hindiCustomer = Customer(
            id = "c_hi",
            name = "रामेश्वर यादव",
            fatherName = "श्री कृष्ण",
            village = "रामपुर",
            phone = "9876543210"
        )
        val manySales = (1..220).map { i ->
            val paid = if (i % 3 == 0) BigDecimal.ZERO else BigDecimal("1450")
            val udhari = BigDecimal("1450").subtract(paid)
            SaleEntry(
                id = "s_$i",
                date = dateMillis((i % 9) + 1),
                customerId = "c_hi",
                productId = "p1",
                quantityKg = BigDecimal("50"),
                pricePerKgAtSale = BigDecimal("29"),
                costPerKgAtSale = BigDecimal("25"),
                totalSalePrice = BigDecimal("1450"),
                paidAmount = paid,
                udhariAmount = udhari,
                paymentStatus = if (udhari == BigDecimal.ZERO) PaymentStatus.PAID else PaymentStatus.UNPAID,
                soldByUserId = "u_admin",
                billNumber = (1000 + i).toString(),
                paymentMode = if (i % 2 == 0) "UPI" else "CASH"
            )
        }
        val bigSalesReport = ReportsDataEngine.buildSalesReport(manySales, mapOf("c_hi" to hindiCustomer), range)

        // 1. Real CSV export via ReportExportEngine + FileProvider
        val csvSpec = ReportExportBuilders.buildSalesReportCsv(bigSalesReport)
        val csvRes = ReportExportEngine.exportCsv(context, csvSpec)
        assertTrue("CSV export should succeed: ${csvRes.exceptionOrNull()}", csvRes.isSuccess)
        val exported = csvRes.getOrThrow()
        assertTrue("CSV file must exist", exported.localFile.exists())
        assertTrue("FileProvider URI must use content:// scheme", exported.shareUri.scheme == "content")
        assertTrue(
            "FileProvider authority must match app fileprovider",
            exported.shareUri.authority == "${context.packageName}.fileprovider"
        )

        val bytes = exported.localFile.readBytes()
        assertEquals("UTF-8 BOM byte 0", 0xEF.toByte(), bytes[0])
        assertEquals("UTF-8 BOM byte 1", 0xBB.toByte(), bytes[1])
        assertEquals("UTF-8 BOM byte 2", 0xBF.toByte(), bytes[2])
        val text = String(bytes, StandardCharsets.UTF_8)
        assertTrue("Hindi name preserved in CSV", text.contains("रामेश्वर यादव"))
        assertTrue("Plain summable numbers without rupee sign", text.contains(",1450"))
        assertFalse("No rupee symbols in CSV", text.contains("₹"))

        // 2. Multi-page A4 PDF pagination planner verification for 0 rows and 220 rows (§5 & §10)
        val zeroRowPages = ReportExportEngine.planPdfPages(
            rowHeightsPt = emptyList(),
            hasPartyBlock = true,
            hasSummaryBoxes = true,
            totalRowHeightPt = 28f,
            hasFinalAmountBox = true
        )
        assertEquals(1, zeroRowPages.size)
        assertTrue(zeroRowPages[0].includeTotalRow)
        assertTrue(zeroRowPages[0].includeFinalBox)

        val bigPdfSpec = ReportExportBuilders.buildSalesReportPdf(bigSalesReport, shopHeader)
        assertEquals(220, bigPdfSpec.rows.size)
        assertTrue(bigPdfSpec.fileName.matches(Regex("^[A-Za-z0-9_-]+\\.pdf$")))

        val multiPages = ReportExportEngine.planPdfPages(
            rowHeightsPt = List(220) { 28f },
            hasPartyBlock = true,
            hasSummaryBoxes = true,
            totalRowHeightPt = 30f,
            hasFinalAmountBox = true
        )
        assertTrue("220 rows must paginate across multiple A4 pages, got ${multiPages.size}", multiPages.size >= 8)
        // Every row 0..219 appears exactly once in exact order (never dropped, duplicated, or split)
        assertEquals((0 until 220).toList(), multiPages.flatMap { it.rowIndices })
        // Total row and Final Amount Box appear ONLY on the last page (§5)
        assertTrue(multiPages.dropLast(1).none { it.includeTotalRow || it.includeFinalBox })
        assertTrue(multiPages.last().includeTotalRow)
        assertTrue(multiPages.last().includeFinalBox)
    }
}
