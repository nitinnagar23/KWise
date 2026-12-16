package com.example.model

import java.math.BigDecimal

data class BillItem(
    val feedName: String,
    val bags: Int,
    val looseKg: BigDecimal,
    val totalKg: BigDecimal,
    val pricePerKg: BigDecimal,
    val itemTotal: BigDecimal,
    val unitLabel: String = "",
    val unitPrice: BigDecimal? = null,
    val lineDiscount: BigDecimal = BigDecimal.ZERO,
    val quantityDisplay: String = "",
    val adjustmentAmount: BigDecimal = BigDecimal.ZERO
)

data class BillData(
    val billNumber: String,
    val date: Long,
    val customerName: String,
    val customerPhone: String,
    val customerVillage: String,
    val items: List<BillItem>,
    val subtotal: BigDecimal,
    val paidAmount: BigDecimal,
    val udhariAmount: BigDecimal,
    val previousUdhari: BigDecimal,
    val newTotalUdhari: BigDecimal,
    val staffName: String,
    val itemsSubtotal: BigDecimal = subtotal,
    val shippingCharge: BigDecimal = BigDecimal.ZERO,
    val billDiscountAmount: BigDecimal = BigDecimal.ZERO,
    val billDiscountPercent: BigDecimal? = null,
    val gstTaxAmount: BigDecimal = BigDecimal.ZERO,
    val gstInclusive: Boolean = false,
    val paymentMode: String = "CASH",
    val dueDateMillis: Long? = null,
    val customerFatherName: String = "",
    val isWalkInCash: Boolean = false,
    val roundOffAmount: BigDecimal = BigDecimal.ZERO,
    val payerCustomerId: String = "",
    val payerName: String = "",
    val payerAmount: BigDecimal = BigDecimal.ZERO
)
