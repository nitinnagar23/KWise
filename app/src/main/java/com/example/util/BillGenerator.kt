package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.BillData
import com.example.model.PurchaseInvoice
import com.example.model.SupplierKhataSummary
import com.example.model.SupplierLedgerEntry
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BillGenerator {
    private fun formatDateTime(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))

    private fun formatShortDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

    fun generatePurchaseInvoiceWhatsAppText(invoice: PurchaseInvoice): String {
        val dateStr = formatDateTime(invoice.date)
        val sb = StringBuilder()
        sb.appendLine("📦 *KHATAWISE - PURCHASE INVOICE / खरीद बिल* 📦")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("📄 *Invoice No:* ${if (invoice.invoiceNumber.isNotBlank()) invoice.invoiceNumber else "N/A"}")
        sb.appendLine("📅 *Date:* $dateStr")
        sb.appendLine("🏭 *Wholesaler/Supplier:* ${invoice.wholesalerName}")
        if (invoice.wholesalerPhone.isNotBlank()) {
            sb.appendLine("📞 *Phone:* ${invoice.wholesalerPhone}")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("*ITEMS RECEIVED (आवक माल):*")
        val items = invoice.getItems()
        items.forEachIndexed { index, item ->
            val qtyDesc = if (item.bags > 0 && item.looseKg > BigDecimal.ZERO) {
                "${item.bags} bags + ${item.looseKg} kg (${item.totalKg} kg)"
            } else if (item.bags > 0) {
                "${item.bags} bags (${item.totalKg} kg)"
            } else {
                "${item.totalKg} kg"
            }
            val rateDesc = if (item.ratePerBag != null && item.bags > 0) {
                "${CurrencyUtils.formatInr(item.ratePerBag)}/bag"
            } else {
                "${CurrencyUtils.formatInr(item.ratePerKg, true)}/kg"
            }
            sb.appendLine("${index + 1}. *${item.feedName}*")
            sb.appendLine("   $qtyDesc @ $rateDesc = *${CurrencyUtils.formatInr(item.itemCost)}*")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("💰 *Goods Subtotal:* ${CurrencyUtils.formatInr(invoice.goodsSubtotal)}")

        val hasExtraCharges = invoice.ladhan > BigDecimal.ZERO || invoice.utaar > BigDecimal.ZERO || invoice.gaadiKiraya > BigDecimal.ZERO
        if (hasExtraCharges) {
            sb.appendLine("🚚 *CHARGES & HANDLING:*")
            if (invoice.ladhan > BigDecimal.ZERO) {
                sb.appendLine("   • Ladhan (लदान): ${CurrencyUtils.formatInr(invoice.ladhan)}")
            }
            if (invoice.utaar > BigDecimal.ZERO) {
                sb.appendLine("   • Utaar (उतराई): ${CurrencyUtils.formatInr(invoice.utaar)}")
            }
            if (invoice.gaadiKiraya > BigDecimal.ZERO) {
                sb.appendLine("   • Gaadi Kiraya (गाड़ी भाड़ा): ${CurrencyUtils.formatInr(invoice.gaadiKiraya)}")
            }
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("🏷️ *GRAND TOTAL:* *${CurrencyUtils.formatInr(invoice.totalInvoiceCost)}*")
        sb.appendLine("💵 *Paid Amount:* ${CurrencyUtils.formatInr(invoice.paidAmount)}")
        if (invoice.balanceAmount > BigDecimal.ZERO) {
            sb.appendLine("⚠️ *Pending Balance (देना बाकी):* *${CurrencyUtils.formatInr(invoice.balanceAmount)}*")
        } else {
            sb.appendLine("✅ *Payment Status:* FULLY PAID (पूर्ण चुकता)")
        }
        if (invoice.notes.isNotBlank()) {
            sb.appendLine("📝 *Note:* ${invoice.notes}")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("Verified Purchase Inward Record 🙏")
        return sb.toString()
    }

    fun sharePurchaseInvoice(context: Context, invoice: PurchaseInvoice) {
        val text = generatePurchaseInvoiceWhatsAppText(invoice)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Purchase Invoice - ${invoice.wholesalerName}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Purchase Invoice via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStartActivity(context, chooser, "No app found to share invoice")
    }

    fun generateSupplierKhataWhatsAppText(
        summary: SupplierKhataSummary,
        entries: List<SupplierLedgerEntry>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("📑 *SUPPLIER KHATA STATEMENT / हिसाब-किताब* 📑")
        sb.appendLine("🌾 *KhataWise Store*")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("🏭 *Wholesaler:* ${summary.wholesalerName}")
        if (summary.wholesalerPhone.isNotBlank()) {
            sb.appendLine("📞 *Phone:* ${summary.wholesalerPhone}")
        }
        sb.appendLine("📊 *Total Purchases (कुल खरीद):* ${CurrencyUtils.formatInr(summary.totalPurchases)}")
        sb.appendLine("💵 *Total Paid (कुल चुकाया):* ${CurrencyUtils.formatInr(summary.totalPaid)}")
        if (summary.balancePayable > BigDecimal.ZERO) {
            sb.appendLine("⚠️ *NET BALANCE PAYABLE (देना शेष):* *${CurrencyUtils.formatInr(summary.balancePayable)}*")
        } else {
            sb.appendLine("✅ *STATUS:* ALL DUES CLEARED (खाता चुकता)")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("*RECENT TRANSACTIONS / लेन-देन:*")

        val recentEntries = entries.take(10)
        if (recentEntries.isEmpty()) {
            sb.appendLine("No transaction history.")
        } else {
            recentEntries.forEach { entry ->
                when (entry) {
                    is SupplierLedgerEntry.InvoiceEntry -> {
                        val inv = entry.invoice
                        val dStr = formatShortDate(inv.date)
                        val invNum = if (inv.invoiceNumber.isNotBlank()) " #${inv.invoiceNumber}" else ""
                        sb.appendLine("📥 [$dStr] Invoice$invNum: +${CurrencyUtils.formatInr(inv.totalInvoiceCost)} (Paid: ${CurrencyUtils.formatInr(inv.paidAmount)})")
                    }
                    is SupplierLedgerEntry.PaymentEntry -> {
                        val pay = entry.payment
                        val dStr = formatShortDate(pay.date)
                        val modeStr = if (pay.paymentMode.isNotBlank()) " [${pay.paymentMode}]" else ""
                        val noteStr = if (pay.note.isNotBlank()) " - ${pay.note}" else ""
                        sb.appendLine("📤 [$dStr] Payment: -${CurrencyUtils.formatInr(pay.amount)}$modeStr$noteStr")
                    }
                }
            }
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("Statement generated on ${formatDateTime(System.currentTimeMillis())}")
        return sb.toString()
    }

    fun shareSupplierKhata(
        context: Context,
        summary: SupplierKhataSummary,
        entries: List<SupplierLedgerEntry>
    ) {
        val text = generateSupplierKhataWhatsAppText(summary, entries)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Supplier Khata - ${summary.wholesalerName}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Supplier Khata via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStartActivity(context, chooser, "No app found to share statement")
    }

    private fun formatBillItemRateLine(item: com.example.model.BillItem): String {
        val qtyStr = if (item.bags > 0 && item.looseKg.signum() == 0) {
            val bagWord = if (item.bags == 1) "1 bag" else "${item.bags} bags"
            val perBag = item.unitPrice ?: if (item.bags > 0) {
                item.itemTotal.add(item.lineDiscount).divide(BigDecimal(item.bags), 0, java.math.RoundingMode.HALF_UP)
            } else item.itemTotal
            "$bagWord × ${CurrencyUtils.formatInr(perBag, false)}"
        } else {
            val kgStr = CurrencyUtils.formatWeight(item.totalKg)
            val perKg = item.unitPrice ?: if (item.totalKg > BigDecimal.ZERO) {
                item.itemTotal.add(item.lineDiscount).divide(item.totalKg, 0, java.math.RoundingMode.HALF_UP)
            } else item.pricePerKg
            "$kgStr kg × ${CurrencyUtils.formatInr(perKg, false)} per kg"
        }
        return qtyStr
    }

    private fun formatBillPaymentMethod(bill: BillData): String {
        if (bill.paidAmount <= BigDecimal.ZERO) return "Unpaid"
        return when (bill.paymentMode.trim().uppercase(Locale.ROOT)) {
            "UPI", "ONLINE", "BANK" -> "Online"
            "UDHARI", "UNPAID" -> "Unpaid"
            else -> "Cash"
        }
    }

    fun generateWhatsAppText(bill: BillData, shopName: String = "KhataWise"): String {
        val dateStr = formatDateTime(bill.date)
        val displayShop = shopName.trim().ifBlank { "KhataWise" }.uppercase(Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine("🌾 *$displayShop* 🌾")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("📄 *Bill:* #${bill.billNumber}")
        sb.appendLine("📅 *Date:* $dateStr")
        sb.appendLine("👤 *Customer:* ${bill.customerName}")
        if (bill.customerFatherName.isNotBlank()) {
            val father = if (bill.customerFatherName.startsWith("S/o", ignoreCase = true)) {
                bill.customerFatherName
            } else "S/o ${bill.customerFatherName}"
            val loc = listOf(father, bill.customerVillage).filter { it.isNotBlank() }.joinToString(" · ")
            if (loc.isNotBlank()) sb.appendLine("📍 $loc")
        } else if (bill.customerVillage.isNotBlank()) {
            sb.appendLine("📍 *Village:* ${bill.customerVillage}")
        }
        if (bill.customerPhone.isNotBlank()) {
            sb.appendLine("📞 *Phone:* ${bill.customerPhone}")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("*ITEMS:*")
        bill.items.forEachIndexed { index, item ->
            sb.appendLine("${index + 1}. *${item.feedName.trim()}*")
            sb.appendLine("   ${formatBillItemRateLine(item)} = *${CurrencyUtils.formatInr(item.itemTotal, false)}*")
            if (item.lineDiscount.signum() > 0) {
                sb.appendLine("   Item discount: −${CurrencyUtils.formatInr(item.lineDiscount, false)}")
            }
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        val hasBreakdown = bill.shippingCharge.signum() > 0 ||
            bill.billDiscountAmount.signum() > 0 ||
            bill.gstTaxAmount.signum() > 0 ||
            bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0
        if (hasBreakdown) {
            sb.appendLine("Items: ${CurrencyUtils.formatInr(bill.itemsSubtotal, false)}")
            if (bill.shippingCharge.signum() > 0) {
                sb.appendLine("+ Shipping: ${CurrencyUtils.formatInr(bill.shippingCharge, false)}")
            }
            if (bill.billDiscountAmount.signum() > 0) {
                val pctTag = bill.billDiscountPercent?.let { " (${it.stripTrailingZeros().toPlainString()}%)" } ?: ""
                sb.appendLine("− Discount$pctTag: ${CurrencyUtils.formatInr(bill.billDiscountAmount, false)}")
            }
            if (bill.gstTaxAmount.signum() > 0) {
                sb.appendLine("+ GST: ${CurrencyUtils.formatInr(bill.gstTaxAmount, false)}")
            }
            if (bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0) {
                val sign = if (bill.roundOffAmount > BigDecimal.ZERO) "+ " else "− "
                sb.appendLine("Round off: $sign${CurrencyUtils.formatInr(bill.roundOffAmount.abs(), true)}")
            }
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        }
        sb.appendLine("💰 *Bill amount:* *${CurrencyUtils.formatInr(bill.subtotal, false)}*")
        val methodLabel = formatBillPaymentMethod(bill)
        sb.appendLine("💵 *Received · $methodLabel:* ${CurrencyUtils.formatInr(bill.paidAmount, false)}")
        if (bill.udhariAmount.signum() > 0) {
            val dueTag = bill.dueDateMillis?.let {
                " (Due ${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(it))})"
            } ?: ""
            sb.appendLine("📌 *Udhari due:* ${CurrencyUtils.formatInr(bill.udhariAmount, false)}$dueTag")
        }
        if (!bill.isWalkInCash) {
            sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
            sb.appendLine("📊 *New udhari total:* *${CurrencyUtils.formatInr(bill.newTotalUdhari, false)}*")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("Billed by: ${bill.staffName}")
        sb.appendLine("Thank you for your business! 🙏")
        return sb.toString()
    }

    fun shareTextBill(context: Context, bill: BillData, shopName: String = "KhataWise") {
        val displayShop = shopName.trim().ifBlank { "KhataWise" }
        val text = generateWhatsAppText(bill, displayShop)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$displayShop Bill #${bill.billNumber}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Bill via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStartActivity(context, chooser, "No app found to share bill")
    }

    /**
     * Renders a high-resolution, crisp receipt bitmap matching Guidelines v2.0 §6, §8, §9
     * (whole-rupee formatting, shipping & discount breakdown, payment method, terracotta udhari,
     * and private notes excluded) and shares it via FileProvider.
     */
    fun sharePictureBill(context: Context, bill: BillData, shopName: String = "KhataWise") {
        val displayShop = shopName.trim().ifBlank { "KhataWise" }
        val bitmap = renderBillBitmap(bill, displayShop)
        val imageUri = saveBitmapToCache(context, bitmap, "receipt_${bill.billNumber}.png")

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, "$displayShop Bill #${bill.billNumber} for ${bill.customerName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Picture Bill")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStartActivity(context, chooser, "No app found to share receipt image")
    }

    private fun renderBillBitmap(bill: BillData, shopName: String = "KhataWise"): Bitmap {
        val width = 720
        val hasBreakdown = bill.shippingCharge.signum() > 0 ||
            bill.billDiscountAmount.signum() > 0 ||
            bill.gstTaxAmount.signum() > 0 ||
            bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0
        val extraLines = (if (hasBreakdown) 1 else 0) +
            (if (bill.shippingCharge.signum() > 0) 1 else 0) +
            (if (bill.billDiscountAmount.signum() > 0) 1 else 0) +
            (if (bill.gstTaxAmount.signum() > 0) 1 else 0) +
            (if (bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0) 1 else 0) +
            (if (bill.udhariAmount.signum() > 0) 1 else 0) +
            (if (!bill.isWalkInCash) 2 else 0)
        val baseHeight = 560 + (extraLines * 36)
        val itemsHeight = bill.items.size * 76
        val height = baseHeight + itemsHeight

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm Alabaster canvas + white card
        canvas.drawColor(Color.parseColor("#F7F4EE"))

        val cardPaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
        }
        val cardRect = RectF(24f, 24f, (width - 24).toFloat(), (height - 24).toFloat())
        canvas.drawRoundRect(cardRect, 20f, 20f, cardPaint)

        // Header Banner (Forest Jade)
        val headerPaint = Paint().apply {
            color = Color.parseColor("#0A5C44")
            isAntiAlias = true
        }
        val headerRect = RectF(24f, 24f, (width - 24).toFloat(), 144f)
        canvas.drawRoundRect(headerRect, 20f, 20f, headerPaint)
        canvas.drawRect(24f, 124f, (width - 24).toFloat(), 144f, headerPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val headerShopTitle = shopName.trim().ifBlank { "KhataWise" }.uppercase(Locale.getDefault()).take(26)
        canvas.drawText(headerShopTitle, (width / 2).toFloat(), 84f, titlePaint)

        val subTitlePaint = Paint().apply {
            color = Color.parseColor("#D9B675")
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SALE BILL RECEIPT", (width / 2).toFloat(), 116f, subTitlePaint)

        val textPaint = Paint().apply {
            color = Color.parseColor("#141F1A")
            textSize = 22f
            isAntiAlias = true
        }
        val secondaryPaint = Paint().apply {
            color = Color.parseColor("#4D5B54")
            textSize = 18f
            isAntiAlias = true
        }
        val boldPaint = Paint().apply {
            color = Color.parseColor("#141F1A")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rightPaint = Paint().apply {
            color = Color.parseColor("#4D5B54")
            textSize = 20f
            isAntiAlias = true
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint().apply {
            color = Color.parseColor("#141F1A")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        var y = 186f
        canvas.drawText("Bill #${bill.billNumber}", 48f, y, boldPaint)
        val dateStr = SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault()).format(Date(bill.date))
        canvas.drawText(dateStr, (width - 48).toFloat(), y, rightPaint)

        y += 36f
        canvas.drawText(bill.customerName, 48f, y, boldPaint)
        val subLoc = listOfNotNull(
            bill.customerFatherName.takeIf { it.isNotBlank() }?.let {
                if (it.startsWith("S/o", ignoreCase = true)) it else "S/o $it"
            },
            bill.customerVillage.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
        if (subLoc.isNotBlank()) {
            canvas.drawText(subLoc, (width - 48).toFloat(), y, rightPaint)
        }

        y += 24f
        val linePaint = Paint().apply {
            color = Color.parseColor("#E3DDD1")
            strokeWidth = 2f
        }
        canvas.drawLine(48f, y, (width - 48).toFloat(), y, linePaint)

        y += 30f
        val thPaint = Paint().apply {
            color = Color.parseColor("#4D5B54")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("ITEMS", 48f, y, thPaint)
        val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("AMOUNT", (width - 48).toFloat(), y, thRight)

        y += 14f
        canvas.drawLine(48f, y, (width - 48).toFloat(), y, linePaint)

        // Items
        bill.items.forEach { item ->
            y += 36f
            canvas.drawText(item.feedName.trim().take(36), 48f, y, boldPaint)
            canvas.drawText(CurrencyUtils.formatInr(item.itemTotal, false), (width - 48).toFloat(), y, rightBoldPaint)

            y += 24f
            canvas.drawText(formatBillItemRateLine(item), 48f, y, secondaryPaint)
            if (item.lineDiscount.signum() > 0) {
                canvas.drawText("−${CurrencyUtils.formatInr(item.lineDiscount, false)} off", (width - 48).toFloat(), y, rightPaint)
            }
        }

        y += 22f
        canvas.drawLine(48f, y, (width - 48).toFloat(), y, linePaint)

        // Breakdown (only non-zero rows shown)
        if (hasBreakdown) {
            y += 32f
            canvas.drawText("Items", 48f, y, secondaryPaint)
            canvas.drawText(CurrencyUtils.formatInr(bill.itemsSubtotal, false), (width - 48).toFloat(), y, rightBoldPaint)

            if (bill.shippingCharge.signum() > 0) {
                y += 30f
                canvas.drawText("+ Shipping", 48f, y, secondaryPaint)
                canvas.drawText(CurrencyUtils.formatInr(bill.shippingCharge, false), (width - 48).toFloat(), y, rightBoldPaint)
            }
            if (bill.billDiscountAmount.signum() > 0) {
                y += 30f
                val pctTag = bill.billDiscountPercent?.let { " (${it.stripTrailingZeros().toPlainString()}%)" } ?: ""
                canvas.drawText("− Discount$pctTag", 48f, y, secondaryPaint)
                canvas.drawText("−${CurrencyUtils.formatInr(bill.billDiscountAmount, false)}", (width - 48).toFloat(), y, rightBoldPaint)
            }
            if (bill.gstTaxAmount.signum() > 0) {
                y += 30f
                canvas.drawText("+ GST", 48f, y, secondaryPaint)
                canvas.drawText(CurrencyUtils.formatInr(bill.gstTaxAmount, false), (width - 48).toFloat(), y, rightBoldPaint)
            }
            if (bill.roundOffAmount.compareTo(BigDecimal.ZERO) != 0) {
                y += 30f
                val sign = if (bill.roundOffAmount > BigDecimal.ZERO) "+ " else "− "
                canvas.drawText("Round off", 48f, y, secondaryPaint)
                canvas.drawText("$sign${CurrencyUtils.formatInr(bill.roundOffAmount.abs(), true)}", (width - 48).toFloat(), y, rightBoldPaint)
            }
            y += 18f
            canvas.drawLine(48f, y, (width - 48).toFloat(), y, linePaint)
        }

        // Bill Amount
        y += 38f
        val billAmtPaint = Paint(boldPaint).apply { textSize = 25f }
        val billAmtRight = Paint(rightBoldPaint).apply { textSize = 25f }
        canvas.drawText("Bill amount", 48f, y, billAmtPaint)
        canvas.drawText(CurrencyUtils.formatInr(bill.subtotal, false), (width - 48).toFloat(), y, billAmtRight)

        // Received · Method
        y += 34f
        val methodLabel = formatBillPaymentMethod(bill)
        val greenPaint = Paint().apply {
            color = Color.parseColor("#126F51")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val greenRightPaint = Paint(greenPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Received · $methodLabel", 48f, y, greenPaint)
        canvas.drawText(CurrencyUtils.formatInr(bill.paidAmount, false), (width - 48).toFloat(), y, greenRightPaint)

        // Udhari due (Terracotta label, Normal ink amount — never ruby!)
        if (bill.udhariAmount.signum() > 0) {
            y += 34f
            val terracottaPaint = Paint().apply {
                color = Color.parseColor("#B85014")
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val dueSuffix = bill.dueDateMillis?.let {
                " · Due ${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(it))}"
            } ?: ""
            canvas.drawText("Udhari due$dueSuffix", 48f, y, terracottaPaint)
            canvas.drawText(CurrencyUtils.formatInr(bill.udhariAmount, false), (width - 48).toFloat(), y, rightBoldPaint)
        }

        // New Udhari Total Box (for customer bills)
        if (!bill.isWalkInCash) {
            y += 34f
            val boxPaint = Paint().apply {
                color = Color.parseColor("#F0EDE6")
                isAntiAlias = true
            }
            val boxStroke = Paint().apply {
                color = Color.parseColor("#E3DDD1")
                style = Paint.Style.STROKE
                strokeWidth = 2f
                isAntiAlias = true
            }
            val boxRect = RectF(48f, y, (width - 48).toFloat(), y + 58f)
            canvas.drawRoundRect(boxRect, 12f, 12f, boxPaint)
            canvas.drawRoundRect(boxRect, 12f, 12f, boxStroke)

            canvas.drawText("New udhari total", 64f, y + 37f, boldPaint)
            canvas.drawText(CurrencyUtils.formatInr(bill.newTotalUdhari, false), (width - 64).toFloat(), y + 37f, rightBoldPaint)
            y += 66f
        }

        // Footer
        y += 42f
        val footerPaint = Paint().apply {
            color = Color.parseColor("#66716B")
            textSize = 18f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("Served by ${bill.staffName}  •  Thank you!", (width / 2).toFloat(), y, footerPaint)

        return bitmap
    }

    data class EstimateShareItem(
        val name: String,
        val detailLine: String,
        val weightDisplay: String,
        val amountDisplay: String
    )

    /**
     * Calculator Guidelines v1.0 §8 — Share an ESTIMATE (not a bill):
     * Labeled "Estimate" with date, items with weight and price, and total.
     * Contains NO bill number, customer, payment, or udhari.
     */
    fun generateEstimateText(
        shopName: String,
        dateMillis: Long,
        items: List<EstimateShareItem>,
        totalWeightDisplay: String,
        totalAmountDisplay: String
    ): String {
        val displayShop = shopName.trim().ifBlank { "KhataWise" }
        val dateStr = formatShortDate(dateMillis)
        val sb = StringBuilder()
        sb.appendLine("*$displayShop — Estimate*")
        sb.appendLine("Date: $dateStr")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        items.forEachIndexed { idx, item ->
            sb.appendLine("${idx + 1}. *${item.name.trim()}*")
            sb.appendLine("   ${item.detailLine} (${item.weightDisplay}) = *${item.amountDisplay}*")
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        sb.appendLine("Total weight: *$totalWeightDisplay*")
        sb.appendLine("Total estimate: *$totalAmountDisplay*")
        return sb.toString().trimEnd()
    }

    fun shareEstimateText(
        context: Context,
        shopName: String,
        dateMillis: Long,
        items: List<EstimateShareItem>,
        totalWeightDisplay: String,
        totalAmountDisplay: String
    ) {
        val text = generateEstimateText(
            shopName = shopName,
            dateMillis = dateMillis,
            items = items,
            totalWeightDisplay = totalWeightDisplay,
            totalAmountDisplay = totalAmountDisplay
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${shopName.ifBlank { "KhataWise" }} Estimate")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share estimate")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStartActivity(context, chooser, "No app found to share estimate")
    }

    fun shareEstimatePicture(
        context: Context,
        shopName: String,
        dateMillis: Long,
        items: List<EstimateShareItem>,
        totalWeightDisplay: String,
        totalAmountDisplay: String
    ) {
        val displayShop = shopName.trim().ifBlank { "KhataWise" }
        val bitmap = renderEstimateBitmap(
            shopName = displayShop,
            dateMillis = dateMillis,
            items = items,
            totalWeightDisplay = totalWeightDisplay,
            totalAmountDisplay = totalAmountDisplay
        )
        val imageUri = saveBitmapToCache(context, bitmap, "estimate_${dateMillis}.png")
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            putExtra(Intent.EXTRA_TEXT, "$displayShop Estimate · $totalAmountDisplay")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share estimate picture")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        safeStartActivity(context, chooser, "No app found to share estimate picture")
    }

    private fun renderEstimateBitmap(
        shopName: String,
        dateMillis: Long,
        items: List<EstimateShareItem>,
        totalWeightDisplay: String,
        totalAmountDisplay: String
    ): Bitmap {
        val width = 720
        val height = 390 + (items.size * 76)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(Color.parseColor("#F7F4EE"))
        val cardPaint = Paint().apply { color = Color.WHITE; isAntiAlias = true }
        canvas.drawRoundRect(RectF(24f, 24f, (width - 24).toFloat(), (height - 24).toFloat()), 20f, 20f, cardPaint)

        val headerPaint = Paint().apply { color = Color.parseColor("#0A5C44"); isAntiAlias = true }
        canvas.drawRoundRect(RectF(24f, 24f, (width - 24).toFloat(), 140f), 20f, 20f, headerPaint)
        canvas.drawRect(24f, 120f, (width - 24).toFloat(), 140f, headerPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(shopName.uppercase(Locale.getDefault()).take(26), (width / 2).toFloat(), 80f, titlePaint)

        val subPaint = Paint().apply {
            color = Color.parseColor("#D9B675")
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ESTIMATE", (width / 2).toFloat(), 114f, subPaint)

        val boldPaint = Paint().apply {
            color = Color.parseColor("#141F1A")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val secondaryPaint = Paint().apply {
            color = Color.parseColor("#4D5B54")
            textSize = 18f
            isAntiAlias = true
        }
        val rightPaint = Paint(secondaryPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply { color = Color.parseColor("#E3DDD1"); strokeWidth = 2f }

        var y = 182f
        canvas.drawText("Estimate", 48f, y, boldPaint)
        canvas.drawText(formatShortDate(dateMillis), (width - 48).toFloat(), y, rightPaint)

        y += 22f
        canvas.drawLine(48f, y, (width - 48).toFloat(), y, linePaint)

        items.forEach { item ->
            y += 38f
            canvas.drawText(item.name.trim().take(36), 48f, y, boldPaint)
            canvas.drawText(item.amountDisplay, (width - 48).toFloat(), y, rightBoldPaint)
            y += 24f
            canvas.drawText("${item.detailLine} · ${item.weightDisplay}", 48f, y, secondaryPaint)
        }

        y += 26f
        canvas.drawLine(48f, y, (width - 48).toFloat(), y, linePaint)

        y += 38f
        canvas.drawText("Total weight", 48f, y, secondaryPaint)
        canvas.drawText(totalWeightDisplay, (width - 48).toFloat(), y, rightBoldPaint)

        y += 38f
        val totalPaint = Paint(boldPaint).apply { textSize = 26f }
        val totalRightPaint = Paint(rightBoldPaint).apply { textSize = 26f }
        canvas.drawText("Total", 48f, y, totalPaint)
        canvas.drawText(totalAmountDisplay, (width - 48).toFloat(), y, totalRightPaint)

        return bitmap
    }

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): Uri {
        val cachePath = File(context.cacheDir, "images")
        cachePath.mkdirs()
        val file = File(cachePath, fileName)
        val fos = FileOutputStream(file)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        fos.flush()
        fos.close()
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }
}
