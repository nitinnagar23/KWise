package com.example.reports

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified A4 PDF & UTF-8-with-BOM CSV export engine for KhataWise Reports (Guidelines §5, §6, §7, §9.1).
 *
 * - A4 portrait (595 x 842 pt), 40 pt margins, white paper, B&W-printer first.
 * - Uses Android StaticLayout + TextPaint so Hindi / Devanagari text shapes cleanly without tofu boxes.
 * - Multi-page PDF pagination with repeated table header on every page, never splitting rows across pages,
 *   summary boxes on page 1 only, boxed final amount on last page only, and "Page X of Y" footer.
 * - Writes to app-private filesDir/reports (covered by FileProvider) AND copies to MediaStore Downloads
 *   on Android 10+ (API 29+) so no runtime storage permissions are needed.
 * - Shares/opens strictly via FileProvider URI with ClipData + FLAG_GRANT_READ_URI_PERMISSION.
 */

data class ReportShopHeaderInfo(
    val shopName: String,
    val villageOrAddress: String,
    val phone: String
)

data class PdfPartyBlock(
    val label: String,       // e.g. "CUSTOMER" or "SUPPLIER"
    val name: String,
    val subtitleLine: String // e.g. "S/o Guardian Name · Village · 0000000000"
)

data class PdfSummaryBox(
    val label: String,
    val value: String,
    val helper: String = ""
)

enum class PdfColumnAlign { LEFT, RIGHT }

data class PdfColumnSpec(
    val title: String,
    val weight: Float,
    val align: PdfColumnAlign = PdfColumnAlign.LEFT,
    val boldValues: Boolean = false
)

data class PdfFinalAmountBox(
    val label: String, // e.g. "Balance due" or "You owe"
    val amount: String
)

data class ReportPdfSpec(
    val fileName: String,
    val shop: ReportShopHeaderInfo,
    val reportTitle: String,
    val periodText: String,
    val partyBlock: PdfPartyBlock? = null,
    val summaryBoxes: List<PdfSummaryBox> = emptyList(),
    val columns: List<PdfColumnSpec>,
    val rows: List<List<String>>,
    val totalRow: List<String>? = null,
    val finalAmountBox: PdfFinalAmountBox? = null,
    val generatedDateMillis: Long = System.currentTimeMillis(),
    val rowFontSizePt: Float = 11.5f
)

data class ReportCsvSpec(
    val fileName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val totalRow: List<String>? = null
)

data class ExportedReportFile(
    val fileName: String,
    val mimeType: String,
    val localFile: File,
    val shareUri: Uri,
    val savedToDownloads: Boolean
)

object ReportExportEngine {
    private const val TAG = "KhataWiseReportExport"

    // Guidelines §5 Page & Color tokens
    const val PAGE_WIDTH_PT = 595
    const val PAGE_HEIGHT_PT = 842
    private const val MARGIN_PT = 40f
    private const val CONTENT_WIDTH_PT = PAGE_WIDTH_PT - 2f * MARGIN_PT // 515 pt
    private const val FOOTER_HEIGHT_PT = 34f
    private const val MAX_BODY_BOTTOM_PT = PAGE_HEIGHT_PT - MARGIN_PT - FOOTER_HEIGHT_PT

    private const val COLOR_INK: Int = 0xFF141F1A.toInt()
    private const val COLOR_SECONDARY: Int = 0xFF4D5B54.toInt()
    private const val COLOR_LINE: Int = 0xFFCFC8BA.toInt()
    private const val COLOR_PRIMARY_GREEN: Int = 0xFF0A5C44.toInt()
    private const val COLOR_BOX_BG: Int = 0xFFFAFAF8.toInt()

    private fun reportsDir(context: Context): File {
        val dir = File(context.filesDir, "reports")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Builds UTF-8 CSV content WITH a leading Byte-Order Mark (\uFEFF) so Hindi names open cleanly in Excel,
     * and sanitizes formula-injection prefixes on text cells while keeping numeric values Excel-summable.
     */
    fun buildCsvContentWithBom(spec: ReportCsvSpec): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(spec.headers.joinToString(",") { escapeCsvCell(it) })
        spec.rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsvCell(it) })
        }
        spec.totalRow?.let { tot ->
            sb.appendLine(tot.joinToString(",") { escapeCsvCell(it) })
        }
        return sb.toString()
    }

    private fun escapeCsvCell(raw: String): String {
        val trimmed = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        // Allow negative plain numbers like -150.00 to stay numeric in Excel; neutralize formula prefixes on text
        val isPlainNumber = trimmed.matches(Regex("^-?\\d+(\\.\\d+)?$"))
        val safe = if (!isPlainNumber && trimmed.isNotEmpty() &&
            (trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") || trimmed.startsWith("@"))
        ) {
            "'$trimmed"
        } else {
            trimmed
        }
        return if (safe.contains(',') || safe.contains('"')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    /**
     * Generates and saves a CSV report on a background thread.
     */
    suspend fun exportCsv(
        context: Context,
        spec: ReportCsvSpec
    ): Result<ExportedReportFile> = withContext(Dispatchers.IO) {
        runCatching {
            Log.d(TAG, "exportCsv start: fileName=${spec.fileName}, rows=${spec.rows.size}")
            val csvText = buildCsvContentWithBom(spec)
            val bytes = csvText.toByteArray(StandardCharsets.UTF_8)
            val localFile = File(reportsDir(context), spec.fileName)
            FileOutputStream(localFile).use { fos ->
                fos.write(bytes)
                fos.flush()
            }
            if (!localFile.exists() || localFile.length() == 0L) {
                throw IllegalStateException("Generated CSV file is empty")
            }
            val savedToDownloads = copyToPublicDownloads(context, spec.fileName, "text/csv", bytes)
            val uri = getShareUri(context, localFile)
            Log.d(TAG, "exportCsv success: file=${localFile.absolutePath}, size=${localFile.length()}, downloads=$savedToDownloads, uri=$uri")
            ExportedReportFile(
                fileName = spec.fileName,
                mimeType = "text/csv",
                localFile = localFile,
                shareUri = uri,
                savedToDownloads = savedToDownloads
            )
        }.onFailure { err ->
            Log.e(TAG, "exportCsv failed for ${spec.fileName}: ${err.message}", err)
        }
    }

    /**
     * Generates and saves an A4 multi-page PDF report on a background thread.
     */
    suspend fun exportPdf(
        context: Context,
        spec: ReportPdfSpec
    ): Result<ExportedReportFile> = withContext(Dispatchers.IO) {
        runCatching {
            Log.d(TAG, "exportPdf start: fileName=${spec.fileName}, rows=${spec.rows.size}")
            val localFile = File(reportsDir(context), spec.fileName)
            renderPdfToFile(spec, localFile)
            if (!localFile.exists() || localFile.length() == 0L) {
                throw IllegalStateException("Generated PDF file is empty")
            }
            val bytes = localFile.readBytes()
            val savedToDownloads = copyToPublicDownloads(context, spec.fileName, "application/pdf", bytes)
            val uri = getShareUri(context, localFile)
            Log.d(TAG, "exportPdf success: file=${localFile.absolutePath}, size=${localFile.length()}, downloads=$savedToDownloads, uri=$uri")
            ExportedReportFile(
                fileName = spec.fileName,
                mimeType = "application/pdf",
                localFile = localFile,
                shareUri = uri,
                savedToDownloads = savedToDownloads
            )
        }.onFailure { err ->
            Log.e(TAG, "exportPdf failed for ${spec.fileName}: ${err.message}", err)
        }
    }

    private fun getShareUri(context: Context, file: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        Log.d(TAG, "Resolving FileProvider URI: authority=$authority, file=${file.absolutePath}")
        return FileProvider.getUriForFile(context, authority, file)
    }

    private fun copyToPublicDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/KhataWise")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(itemUri)?.use { os ->
                os.write(bytes)
                os.flush()
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "MediaStore Downloads copy skipped (local FileProvider copy still available): ${t.message}")
            false
        }
    }

    fun openExportedFile(context: Context, exported: ExportedReportFile): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(exported.shareUri, exported.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = ClipData.newRawUri(exported.fileName, exported.shareUri)
            }
            val chooser = Intent.createChooser(intent, "Open ${exported.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        } catch (t: Throwable) {
            Log.e(TAG, "openExportedFile failed: ${t.message}", t)
            false
        }
    }

    fun shareExportedFile(context: Context, exported: ExportedReportFile, subject: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = exported.mimeType
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, exported.shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = ClipData.newRawUri(exported.fileName, exported.shareUri)
            }
            val chooser = Intent.createChooser(intent, "Share $subject").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        } catch (t: Throwable) {
            Log.e(TAG, "shareExportedFile failed: ${t.message}", t)
            false
        }
    }

    // ========================================================================
    // Multi-Page A4 PDF Renderer (§5)
    // ========================================================================

    data class PdfPagePlan(
        val pageIndex: Int, // 0-based
        val rowIndices: List<Int>,
        val includeTotalRow: Boolean,
        val includeFinalBox: Boolean
    )

    private data class MeasuredRow(
        val cells: List<String>,
        val heightPt: Float,
        val isTotal: Boolean = false
    )

    fun planPdfPages(
        rowHeightsPt: List<Float>,
        hasPartyBlock: Boolean,
        hasSummaryBoxes: Boolean,
        totalRowHeightPt: Float?,
        hasFinalAmountBox: Boolean
    ): List<PdfPagePlan> {
        val headerHeightPt = 58f
        val partyBlockHeightPt = if (hasPartyBlock) 56f else 0f
        val summaryBoxesHeightPt = if (hasSummaryBoxes) 68f else 0f
        val tableHeaderHeightPt = 26f
        val finalBoxHeightPt = if (hasFinalAmountBox) 62f else 0f

        val page1StartY = MARGIN_PT + headerHeightPt + partyBlockHeightPt + summaryBoxesHeightPt + tableHeaderHeightPt
        val contPageStartY = MARGIN_PT + headerHeightPt + tableHeaderHeightPt

        val pagePlans = mutableListOf<PdfPagePlan>()
        var rowCursor = 0
        var pageIdx = 0

        if (rowHeightsPt.isEmpty()) {
            pagePlans.add(
                PdfPagePlan(
                    pageIndex = 0,
                    rowIndices = emptyList(),
                    includeTotalRow = totalRowHeightPt != null,
                    includeFinalBox = hasFinalAmountBox
                )
            )
            return pagePlans
        }

        while (rowCursor < rowHeightsPt.size) {
            var y = if (pageIdx == 0) page1StartY else contPageStartY
            val pageRowIndices = mutableListOf<Int>()
            while (rowCursor < rowHeightsPt.size) {
                val nextH = rowHeightsPt[rowCursor]
                if (y + nextH <= MAX_BODY_BOTTOM_PT || pageRowIndices.isEmpty()) {
                    pageRowIndices.add(rowCursor)
                    y += nextH
                    rowCursor++
                } else {
                    break
                }
            }
            val isLastDataPage = rowCursor >= rowHeightsPt.size
            if (isLastDataPage) {
                val neededExtra = (totalRowHeightPt ?: 0f) + (if (hasFinalAmountBox) finalBoxHeightPt + 12f else 0f)
                if (y + neededExtra <= MAX_BODY_BOTTOM_PT) {
                    pagePlans.add(
                        PdfPagePlan(
                            pageIndex = pageIdx,
                            rowIndices = pageRowIndices,
                            includeTotalRow = totalRowHeightPt != null,
                            includeFinalBox = hasFinalAmountBox
                        )
                    )
                } else {
                    pagePlans.add(
                        PdfPagePlan(
                            pageIndex = pageIdx,
                            rowIndices = pageRowIndices,
                            includeTotalRow = false,
                            includeFinalBox = false
                        )
                    )
                    pageIdx++
                    pagePlans.add(
                        PdfPagePlan(
                            pageIndex = pageIdx,
                            rowIndices = emptyList(),
                            includeTotalRow = totalRowHeightPt != null,
                            includeFinalBox = hasFinalAmountBox
                        )
                    )
                }
            } else {
                pagePlans.add(
                    PdfPagePlan(
                        pageIndex = pageIdx,
                        rowIndices = pageRowIndices,
                        includeTotalRow = false,
                        includeFinalBox = false
                    )
                )
            }
            pageIdx++
        }
        return pagePlans
    }

    fun renderPdfToFile(spec: ReportPdfSpec, outFile: File): Int {
        val regularTypeface = Typeface.create("sans-serif", Typeface.NORMAL)
        val boldTypeface = Typeface.create("sans-serif", Typeface.BOLD)

        val shopNamePaint = makeTextPaint(20f, boldTypeface, COLOR_INK)
        val headerMetaPaint = makeTextPaint(12f, regularTypeface, COLOR_SECONDARY)
        val reportTitlePaint = makeTextPaint(14f, boldTypeface, COLOR_PRIMARY_GREEN)
        val partyLabelPaint = makeTextPaint(9.5f, boldTypeface, COLOR_SECONDARY)
        val partyNamePaint = makeTextPaint(16f, boldTypeface, COLOR_INK)
        val boxLabelPaint = makeTextPaint(10f, boldTypeface, COLOR_SECONDARY)
        val boxValuePaint = makeTextPaint(17f, boldTypeface, COLOR_INK)
        val boxHelperPaint = makeTextPaint(10f, regularTypeface, COLOR_SECONDARY)
        val tableHeaderPaint = makeTextPaint(10.5f, boldTypeface, COLOR_SECONDARY)
        val cellRegularPaint = makeTextPaint(spec.rowFontSizePt, regularTypeface, COLOR_INK)
        val cellBoldPaint = makeTextPaint(spec.rowFontSizePt, boldTypeface, COLOR_INK)
        val finalLabelPaint = makeTextPaint(11f, boldTypeface, COLOR_SECONDARY)
        val finalAmountPaint = makeTextPaint(20f, boldTypeface, COLOR_INK)
        val footerPaint = makeTextPaint(10f, regularTypeface, COLOR_SECONDARY)

        val greenRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_PRIMARY_GREEN
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val darkRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val totalRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val lightRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LINE
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val boxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BOX_BG
            style = Paint.Style.FILL
        }
        val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LINE
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val finalBoxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }

        val totalWeight = spec.columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
        val colWidths = spec.columns.map { (it.weight / totalWeight) * CONTENT_WIDTH_PT }

        fun measureRow(cells: List<String>, isTotal: Boolean): MeasuredRow {
            var maxH = 16f
            spec.columns.forEachIndexed { idx, col ->
                val text = cells.getOrNull(idx).orEmpty()
                val availW = (colWidths[idx] - 8f).coerceAtLeast(24f).toInt()
                val paint = if (isTotal || col.boldValues) cellBoldPaint else cellRegularPaint
                val layout = buildStaticLayout(text, paint, availW, col.align)
                maxH = maxOf(maxH, layout.height.toFloat())
            }
            return MeasuredRow(cells = cells, heightPt = maxH + 12f, isTotal = isTotal)
        }

        val measuredDataRows = spec.rows.map { measureRow(it, isTotal = false) }
        val measuredTotalRow = spec.totalRow?.let { measureRow(it, isTotal = true) }

        val partyBlockHeightPt = if (spec.partyBlock != null) 56f else 0f
        val summaryBoxesHeightPt = if (spec.summaryBoxes.isNotEmpty()) 68f else 0f
        val tableHeaderHeightPt = 26f

        val pagePlans = planPdfPages(
            rowHeightsPt = measuredDataRows.map { it.heightPt },
            hasPartyBlock = spec.partyBlock != null,
            hasSummaryBoxes = spec.summaryBoxes.isNotEmpty(),
            totalRowHeightPt = measuredTotalRow?.heightPt,
            hasFinalAmountBox = spec.finalAmountBox != null
        )

        val totalPages = pagePlans.size.coerceAtLeast(1)
        val generatedStr = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(spec.generatedDateMillis))

        val doc = PdfDocument()
        try {
            pagePlans.forEach { plan ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, plan.pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var y = MARGIN_PT

                // 1. Header (every page)
                val shopTitle = spec.shop.shopName.trim().ifBlank { "KhataWise Store" }
                val shopSub = listOf(spec.shop.villageOrAddress.trim(), spec.shop.phone.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")

                val leftHeaderW = (CONTENT_WIDTH_PT * 0.58f).toInt()
                val rightHeaderW = (CONTENT_WIDTH_PT * 0.40f).toInt()
                val rightHeaderX = MARGIN_PT + CONTENT_WIDTH_PT - rightHeaderW

                drawStaticText(canvas, shopTitle, shopNamePaint, MARGIN_PT, y, leftHeaderW, PdfColumnAlign.LEFT)
                if (shopSub.isNotBlank()) {
                    drawStaticText(canvas, shopSub, headerMetaPaint, MARGIN_PT, y + 25f, leftHeaderW, PdfColumnAlign.LEFT)
                }

                drawStaticText(canvas, spec.reportTitle, reportTitlePaint, rightHeaderX, y + 3f, rightHeaderW, PdfColumnAlign.RIGHT)
                drawStaticText(canvas, spec.periodText, headerMetaPaint, rightHeaderX, y + 23f, rightHeaderW, PdfColumnAlign.RIGHT)

                y += 46f
                canvas.drawLine(MARGIN_PT, y, MARGIN_PT + CONTENT_WIDTH_PT, y, greenRulePaint)
                y += 12f

                // 2. Page 1 Only: Party Block + Summary Boxes
                if (plan.pageIndex == 0) {
                    spec.partyBlock?.let { party ->
                        drawStaticText(canvas, party.label.uppercase(Locale.ENGLISH), partyLabelPaint, MARGIN_PT, y, CONTENT_WIDTH_PT.toInt(), PdfColumnAlign.LEFT)
                        drawStaticText(canvas, party.name, partyNamePaint, MARGIN_PT, y + 13f, CONTENT_WIDTH_PT.toInt(), PdfColumnAlign.LEFT)
                        if (party.subtitleLine.isNotBlank()) {
                            drawStaticText(canvas, party.subtitleLine, headerMetaPaint, MARGIN_PT, y + 34f, CONTENT_WIDTH_PT.toInt(), PdfColumnAlign.LEFT)
                        }
                        y += partyBlockHeightPt
                    }

                    if (spec.summaryBoxes.isNotEmpty()) {
                        val gap = 10f
                        val count = spec.summaryBoxes.size
                        val boxW = (CONTENT_WIDTH_PT - gap * (count - 1)) / count
                        val boxH = 56f
                        spec.summaryBoxes.forEachIndexed { idx, box ->
                            val bx = MARGIN_PT + idx * (boxW + gap)
                            val rect = RectF(bx, y, bx + boxW, y + boxH)
                            canvas.drawRoundRect(rect, 8f, 8f, boxFillPaint)
                            canvas.drawRoundRect(rect, 8f, 8f, boxBorderPaint)
                            val innerW = (boxW - 20f).toInt().coerceAtLeast(40)
                            drawStaticText(canvas, box.label.uppercase(Locale.ENGLISH), boxLabelPaint, bx + 10f, y + 8f, innerW, PdfColumnAlign.LEFT)
                            drawStaticText(canvas, box.value, boxValuePaint, bx + 10f, y + 22f, innerW, PdfColumnAlign.LEFT)
                            if (box.helper.isNotBlank()) {
                                drawStaticText(canvas, box.helper, boxHelperPaint, bx + 10f, y + 41f, innerW, PdfColumnAlign.LEFT)
                            }
                        }
                        y += summaryBoxesHeightPt
                    }
                }

                // 3. Repeated Table Header Row
                var colX = MARGIN_PT
                spec.columns.forEachIndexed { idx, col ->
                    val w = colWidths[idx]
                    val availW = (w - 8f).toInt().coerceAtLeast(20)
                    val tx = if (col.align == PdfColumnAlign.RIGHT) colX + 4f else colX + 4f
                    drawStaticText(canvas, col.title.uppercase(Locale.ENGLISH), tableHeaderPaint, tx, y + 4f, availW, col.align)
                    colX += w
                }
                y += tableHeaderHeightPt - 4f
                canvas.drawLine(MARGIN_PT, y, MARGIN_PT + CONTENT_WIDTH_PT, y, darkRulePaint)
                y += 4f

                // 4. Table Rows
                val planRows = plan.rowIndices.map { measuredDataRows[it] }
                if (planRows.isEmpty() && plan.pageIndex == 0 && measuredDataRows.isEmpty()) {
                    drawStaticText(canvas, "No entries in this period.", headerMetaPaint, MARGIN_PT + 4f, y + 8f, CONTENT_WIDTH_PT.toInt(), PdfColumnAlign.LEFT)
                    y += 32f
                } else {
                    planRows.forEachIndexed { rIdx, row ->
                        var cx = MARGIN_PT
                        spec.columns.forEachIndexed { cIdx, col ->
                            val w = colWidths[cIdx]
                            val availW = (w - 8f).toInt().coerceAtLeast(20)
                            val paint = if (col.boldValues) cellBoldPaint else cellRegularPaint
                            val text = row.cells.getOrNull(cIdx).orEmpty()
                            drawStaticText(canvas, text, paint, cx + 4f, y + 5f, availW, col.align)
                            cx += w
                        }
                        y += row.heightPt
                        if (rIdx < planRows.lastIndex) {
                            canvas.drawLine(MARGIN_PT, y, MARGIN_PT + CONTENT_WIDTH_PT, y, lightRulePaint)
                        }
                    }
                }

                // 5. Total Row (2 pt dark rule above, bold text)
                if (plan.includeTotalRow && measuredTotalRow != null) {
                    canvas.drawLine(MARGIN_PT, y, MARGIN_PT + CONTENT_WIDTH_PT, y, totalRulePaint)
                    y += 3f
                    var cx = MARGIN_PT
                    spec.columns.forEachIndexed { cIdx, col ->
                        val w = colWidths[cIdx]
                        val availW = (w - 8f).toInt().coerceAtLeast(20)
                        val text = measuredTotalRow.cells.getOrNull(cIdx).orEmpty()
                        drawStaticText(canvas, text, cellBoldPaint, cx + 4f, y + 5f, availW, col.align)
                        cx += w
                    }
                    y += measuredTotalRow.heightPt
                }

                // 6. Boxed Final Amount (Last page only, for Statements)
                if (plan.includeFinalBox && spec.finalAmountBox != null) {
                    y += 12f
                    val boxW = 240f
                    val boxH = 54f
                    val bx = MARGIN_PT + CONTENT_WIDTH_PT - boxW
                    val rect = RectF(bx, y, bx + boxW, y + boxH)
                    canvas.drawRoundRect(rect, 8f, 8f, boxFillPaint)
                    canvas.drawRoundRect(rect, 8f, 8f, finalBoxBorderPaint)
                    val innerW = (boxW - 24f).toInt()
                    drawStaticText(canvas, spec.finalAmountBox.label.uppercase(Locale.ENGLISH), finalLabelPaint, bx + 12f, y + 8f, innerW, PdfColumnAlign.RIGHT)
                    drawStaticText(canvas, spec.finalAmountBox.amount, finalAmountPaint, bx + 12f, y + 23f, innerW, PdfColumnAlign.RIGHT)
                }

                // 7. Footer (every page)
                val footerRuleY = PAGE_HEIGHT_PT - MARGIN_PT - 22f
                canvas.drawLine(MARGIN_PT, footerRuleY, MARGIN_PT + CONTENT_WIDTH_PT, footerRuleY, lightRulePaint)
                drawStaticText(
                    canvas,
                    "Generated $generatedStr · KhataWise",
                    footerPaint,
                    MARGIN_PT,
                    footerRuleY + 7f,
                    (CONTENT_WIDTH_PT * 0.70f).toInt(),
                    PdfColumnAlign.LEFT
                )
                drawStaticText(
                    canvas,
                    "Page ${plan.pageIndex + 1} of $totalPages",
                    footerPaint,
                    MARGIN_PT + CONTENT_WIDTH_PT * 0.70f,
                    footerRuleY + 7f,
                    (CONTENT_WIDTH_PT * 0.30f).toInt(),
                    PdfColumnAlign.RIGHT
                )

                doc.finishPage(page)
            }

            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
                fos.flush()
            }
            return totalPages
        } finally {
            doc.close()
        }
    }

    private fun makeTextPaint(sizePt: Float, tf: Typeface, colorInt: Int): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePt
            typeface = tf
            color = colorInt
            fontFeatureSettings = "tnum"
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        widthPx: Int,
        align: PdfColumnAlign
    ): StaticLayout {
        val alignment = if (align == PdfColumnAlign.RIGHT) {
            Layout.Alignment.ALIGN_OPPOSITE
        } else {
            Layout.Alignment.ALIGN_NORMAL
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(16))
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(2f, 1f)
            .build()
    }

    private fun drawStaticText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        widthPx: Int,
        align: PdfColumnAlign
    ) {
        if (text.isEmpty()) return
        val layout = buildStaticLayout(text, paint, widthPx, align)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
