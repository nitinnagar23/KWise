package com.example.ui.billing

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/**
 * Lightweight local persistence for bill-level v2.0 metadata (shipping, bill discount & percent,
 * GST, payment method, due date, private notes, and exact per-line unit/rate/discount snapshots).
 * Ensures the unified Finished Bill Preview (Screen 2) shows identical breakdown whether opened
 * immediately after saving or later from All Bills / Ledger, without breaking Room migrations.
 */
data class StoredBillLineMeta(
    val saleId: String,
    val productId: String,
    val unitType: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val lineDiscount: BigDecimal,
    val lineTotal: BigDecimal
)

data class StoredBillExtraMeta(
    val billNumber: String,
    val customerId: String,
    val billDateMillis: Long,
    val itemsSubtotal: BigDecimal,
    val shippingRupees: BigDecimal = BigDecimal.ZERO,
    val billDiscountRupees: BigDecimal = BigDecimal.ZERO,
    val billDiscountPercent: BigDecimal? = null,
    val gstTaxRupees: BigDecimal = BigDecimal.ZERO,
    val gstInclusive: Boolean = false,
    val paymentMethod: String = "CASH",
    val dueDateMillis: Long? = null,
    val privateNotes: String = "",
    val notePhotoUri: String? = null,
    val isWalkInCash: Boolean = false,
    val roundOffRupees: BigDecimal = BigDecimal.ZERO,
    val lines: List<StoredBillLineMeta> = emptyList()
)

object BillExtraMetaStore {
    private const val PREFS_NAME = "kw_bill_extra_meta_v2"

    private fun keyFor(billNumber: String, customerId: String): String =
        "bill_${billNumber.trim()}_${customerId.trim()}"

    private fun saleKeyFor(saleId: String): String = "sale_${saleId.trim()}"

    fun save(context: Context, meta: StoredBillExtraMeta) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val json = JSONObject().apply {
                put("billNumber", meta.billNumber)
                put("customerId", meta.customerId)
                put("billDateMillis", meta.billDateMillis)
                put("itemsSubtotal", meta.itemsSubtotal.toPlainString())
                put("shippingRupees", meta.shippingRupees.toPlainString())
                put("billDiscountRupees", meta.billDiscountRupees.toPlainString())
                if (meta.billDiscountPercent != null) {
                    put("billDiscountPercent", meta.billDiscountPercent.toPlainString())
                }
                put("gstTaxRupees", meta.gstTaxRupees.toPlainString())
                put("gstInclusive", meta.gstInclusive)
                put("paymentMethod", meta.paymentMethod)
                if (meta.dueDateMillis != null) {
                    put("dueDateMillis", meta.dueDateMillis)
                }
                put("privateNotes", meta.privateNotes)
                if (!meta.notePhotoUri.isNullOrBlank()) {
                    put("notePhotoUri", meta.notePhotoUri)
                }
                put("isWalkInCash", meta.isWalkInCash)
                put("roundOffRupees", meta.roundOffRupees.toPlainString())
                val arr = JSONArray()
                meta.lines.forEach { l ->
                    arr.put(
                        JSONObject().apply {
                            put("saleId", l.saleId)
                            put("productId", l.productId)
                            put("unitType", l.unitType)
                            put("quantity", l.quantity.toPlainString())
                            put("unitPrice", l.unitPrice.toPlainString())
                            put("lineDiscount", l.lineDiscount.toPlainString())
                            put("lineTotal", l.lineTotal.toPlainString())
                        }
                    )
                }
                put("lines", arr)
            }.toString()

            val primarySaleId = meta.lines.firstOrNull { it.saleId.isNotBlank() }?.saleId?.trim()
            val storageKey = if (!primarySaleId.isNullOrBlank()) {
                "bill_sale_$primarySaleId"
            } else {
                keyFor(meta.billNumber, meta.customerId)
            }
            val fallbackKey = keyFor(meta.billNumber, meta.customerId)
            val editor = prefs.edit()
                .putString(storageKey, json)
                .putString(fallbackKey, json)
            meta.lines.forEach { line ->
                if (line.saleId.isNotBlank()) {
                    editor.putString(saleKeyFor(line.saleId), storageKey)
                }
            }
            editor.apply()
        } catch (_: Throwable) {
            // Non-fatal metadata cache
        }
    }

    fun load(context: Context, billNumber: String, customerId: String, anySaleId: String? = null): StoredBillExtraMeta? {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val bySale = anySaleId?.takeIf { it.isNotBlank() }?.let { sid ->
                prefs.getString(saleKeyFor(sid), null)?.let { mappedKey ->
                    prefs.getString(mappedKey, null)
                }
            }
            val raw = bySale ?: prefs.getString(keyFor(billNumber, customerId), null) ?: return null

            val obj = JSONObject(raw)
            val linesArr = obj.optJSONArray("lines")
            val parsedLines = mutableListOf<StoredBillLineMeta>()
            if (linesArr != null) {
                for (i in 0 until linesArr.length()) {
                    val lObj = linesArr.optJSONObject(i) ?: continue
                    parsedLines.add(
                        StoredBillLineMeta(
                            saleId = lObj.optString("saleId"),
                            productId = lObj.optString("productId"),
                            unitType = lObj.optString("unitType", BillUnitType.BAG.name),
                            quantity = lObj.optString("quantity", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            unitPrice = lObj.optString("unitPrice", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            lineDiscount = lObj.optString("lineDiscount", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            lineTotal = lObj.optString("lineTotal", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        )
                    )
                }
            }

            StoredBillExtraMeta(
                billNumber = obj.optString("billNumber", billNumber),
                customerId = obj.optString("customerId", customerId),
                billDateMillis = obj.optLong("billDateMillis", 0L),
                itemsSubtotal = obj.optString("itemsSubtotal", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                shippingRupees = obj.optString("shippingRupees", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                billDiscountRupees = obj.optString("billDiscountRupees", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                billDiscountPercent = obj.optString("billDiscountPercent", "").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                gstTaxRupees = obj.optString("gstTaxRupees", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                gstInclusive = obj.optBoolean("gstInclusive", false),
                paymentMethod = obj.optString("paymentMethod", "CASH"),
                dueDateMillis = if (obj.has("dueDateMillis") && !obj.isNull("dueDateMillis")) obj.optLong("dueDateMillis") else null,
                privateNotes = obj.optString("privateNotes", ""),
                notePhotoUri = obj.optString("notePhotoUri", "").takeIf { it.isNotBlank() },
                isWalkInCash = obj.optBoolean("isWalkInCash", false),
                roundOffRupees = obj.optString("roundOffRupees", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                lines = parsedLines
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun remove(context: Context, billNumber: String, customerId: String, saleIds: List<String> = emptyList()) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit().remove(keyFor(billNumber, customerId))
            saleIds.forEach { sid ->
                prefs.getString(saleKeyFor(sid), null)?.let { mappedKey ->
                    editor.remove(mappedKey)
                }
                editor.remove(saleKeyFor(sid))
            }
            editor.apply()
        } catch (_: Throwable) {}
    }
}
