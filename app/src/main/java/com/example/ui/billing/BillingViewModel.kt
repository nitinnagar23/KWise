package com.example.ui.billing

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import com.example.model.BillData
import com.example.model.Customer
import com.example.model.Permission
import com.example.model.Product
import com.example.model.Role
import com.example.model.can
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.CurrencyUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal
import java.math.RoundingMode

class BillingViewModel : ViewModel() {
    private val _selectedCustomer = MutableStateFlow<Customer?>(null)
    val selectedCustomer: StateFlow<Customer?> = _selectedCustomer.asStateFlow()

    private val _isWalkInCashCustomer = MutableStateFlow(false)
    val isWalkInCashCustomer: StateFlow<Boolean> = _isWalkInCashCustomer.asStateFlow()

    private val _customerSearchQuery = MutableStateFlow("")
    val customerSearchQuery: StateFlow<String> = _customerSearchQuery.asStateFlow()

    private val _paidAmountStr = MutableStateFlow("")
    val paidAmountStr: StateFlow<String> = _paidAmountStr.asStateFlow()

    private val _selectedPayMode = MutableStateFlow("CUSTOM") // FULL, HALF, UDHARI, CUSTOM
    val selectedPayMode: StateFlow<String> = _selectedPayMode.asStateFlow()

    private val _promiseDateMillis = MutableStateFlow<Long?>(null)
    val promiseDateMillis: StateFlow<Long?> = _promiseDateMillis.asStateFlow()

    private val _customBillDateMillis = MutableStateFlow<Long?>(null)
    val customBillDateMillis: StateFlow<Long?> = _customBillDateMillis.asStateFlow()

    private val _customBillNumber = MutableStateFlow<String?>(null)
    val customBillNumber: StateFlow<String?> = _customBillNumber.asStateFlow()

    // Review & Pay state (Guidelines v1.0 §7)
    private val _shippingStr = MutableStateFlow("")
    val shippingStr: StateFlow<String> = _shippingStr.asStateFlow()

    private val _billDiscountMode = MutableStateFlow(ItemDiscountMode.RUPEE)
    val billDiscountMode: StateFlow<ItemDiscountMode> = _billDiscountMode.asStateFlow()

    private val _billDiscountStr = MutableStateFlow("")
    val billDiscountStr: StateFlow<String> = _billDiscountStr.asStateFlow()

    private val _paymentType = MutableStateFlow(BillPaymentType.CASH)
    val paymentType: StateFlow<BillPaymentType> = _paymentType.asStateFlow()

    private val _selectedPayer = MutableStateFlow<Customer?>(null)
    val selectedPayer: StateFlow<Customer?> = _selectedPayer.asStateFlow()

    private val _payerAmountStr = MutableStateFlow("")
    val payerAmountStr: StateFlow<String> = _payerAmountStr.asStateFlow()

    private val _payerRestMode = MutableStateFlow(PayerRestPaymentMode.CASH)
    val payerRestMode: StateFlow<PayerRestPaymentMode> = _payerRestMode.asStateFlow()

    private val _privateNotes = MutableStateFlow("")
    val privateNotes: StateFlow<String> = _privateNotes.asStateFlow()

    private val _notePhotoUri = MutableStateFlow<String?>(null)
    val notePhotoUri: StateFlow<String?> = _notePhotoUri.asStateFlow()

    private val _generatedBill = MutableStateFlow<BillData?>(null)
    val generatedBill: StateFlow<BillData?> = _generatedBill.asStateFlow()

    private val _lastSavedSaleIds = MutableStateFlow<List<String>>(emptyList())
    val lastSavedSaleIds: StateFlow<List<String>> = _lastSavedSaleIds.asStateFlow()

    private val _lastSavedCustomerId = MutableStateFlow<String?>(null)
    val lastSavedCustomerId: StateFlow<String?> = _lastSavedCustomerId.asStateFlow()

    val cartLines = mutableStateListOf<BillCartLine>()

    fun selectCustomer(customer: Customer?) {
        _selectedCustomer.value = customer
        if (customer != null) {
            _isWalkInCashCustomer.value = false
            if (_selectedPayer.value?.id == customer.id) {
                _selectedPayer.value = null
            }
        }
    }

    fun selectPayer(payer: Customer?) {
        if (payer != null && payer.id == _selectedCustomer.value?.id) return
        _selectedPayer.value = payer
    }

    fun setPayerAmountStr(value: String) {
        _payerAmountStr.value = value
    }

    fun setPayerRestMode(mode: PayerRestPaymentMode) {
        _payerRestMode.value = mode
    }

    fun clearPayerState() {
        _selectedPayer.value = null
        _payerAmountStr.value = ""
        _payerRestMode.value = PayerRestPaymentMode.CASH
    }

    fun toggleWalkInCash(isWalkIn: Boolean) {
        _isWalkInCashCustomer.value = isWalkIn
        if (isWalkIn) {
            _selectedCustomer.value = null
            _selectedPayMode.value = "FULL"
            clearPayerState()
            if (_paymentType.value == BillPaymentType.UNPAID || _paymentType.value == BillPaymentType.PAYER) {
                _paymentType.value = BillPaymentType.CASH
            }
        }
    }

    fun setCustomerSearchQuery(query: String) {
        _customerSearchQuery.value = query
    }

    fun setPayMode(mode: String, grandTotal: BigDecimal) {
        _selectedPayMode.value = mode
        when (mode) {
            "FULL" -> _paidAmountStr.value = grandTotal.setScale(0, RoundingMode.HALF_UP).toPlainString()
            "HALF" -> {
                val half = grandTotal.divide(BigDecimal("2"), 0, RoundingMode.HALF_UP)
                _paidAmountStr.value = half.toPlainString()
            }
            "UDHARI" -> _paidAmountStr.value = "0"
        }
    }

    fun setCustomPaidAmount(amountStr: String) {
        _selectedPayMode.value = "CUSTOM"
        _paidAmountStr.value = amountStr
    }

    fun setPromiseDate(millis: Long?) {
        _promiseDateMillis.value = millis
    }

    fun setCustomBillDateMillis(millis: Long?) {
        _customBillDateMillis.value = millis
    }

    fun setCustomBillNumber(number: String?) {
        _customBillNumber.value = number?.trim()?.takeIf { it.isNotBlank() }
    }

    fun setShippingStr(value: String) {
        _shippingStr.value = value
    }

    fun setBillDiscountMode(mode: ItemDiscountMode) {
        _billDiscountMode.value = mode
    }

    fun setBillDiscountStr(value: String) {
        _billDiscountStr.value = value
    }

    fun setPaymentType(type: BillPaymentType, billAmount: BigDecimal) {
        val previous = _paymentType.value
        _paymentType.value = type
        when (type) {
            BillPaymentType.UNPAID -> {
                if (previous == BillPaymentType.PAYER) clearPayerState()
                _selectedPayMode.value = "UDHARI"
                _paidAmountStr.value = "0"
            }
            BillPaymentType.CASH, BillPaymentType.ONLINE -> {
                if (previous == BillPaymentType.PAYER) clearPayerState()
                if (_paidAmountStr.value.isBlank() || _paidAmountStr.value == "0") {
                    _selectedPayMode.value = "FULL"
                    _paidAmountStr.value = billAmount.setScale(0, RoundingMode.HALF_UP).toPlainString()
                }
            }
            BillPaymentType.PAYER -> {
                _selectedPayMode.value = "PAYER"
                _paidAmountStr.value = "0"
                if (previous != BillPaymentType.PAYER || _payerAmountStr.value.isBlank()) {
                    _payerAmountStr.value = if (billAmount > BigDecimal.ZERO) {
                        billAmount.setScale(0, RoundingMode.HALF_UP).toPlainString()
                    } else ""
                }
            }
        }
    }

    fun setPrivateNotes(notes: String) {
        _privateNotes.value = notes
    }

    fun setNotePhotoUri(uri: String?) {
        _notePhotoUri.value = uri
    }

    fun setGeneratedBill(bill: BillData?, saleIds: List<String> = emptyList(), customerId: String? = null) {
        _generatedBill.value = bill
        _lastSavedSaleIds.value = saleIds
        _lastSavedCustomerId.value = customerId
    }

    fun resetBillForNewEntry() {
        cartLines.clear()
        _paidAmountStr.value = ""
        _selectedPayMode.value = "CUSTOM"
        _shippingStr.value = ""
        _billDiscountStr.value = ""
        _billDiscountMode.value = ItemDiscountMode.RUPEE
        _privateNotes.value = ""
        _notePhotoUri.value = null
        _promiseDateMillis.value = null
        _customBillNumber.value = null
        _customBillDateMillis.value = null
        _generatedBill.value = null
        _lastSavedSaleIds.value = emptyList()
        _lastSavedCustomerId.value = null
        clearPayerState()
        if (_paymentType.value == BillPaymentType.PAYER) {
            _paymentType.value = BillPaymentType.CASH
        }
    }

    fun addOrIncrementProduct(
        prod: Product,
        rateConfig: RateCardDisplayConfig? = null,
        soldDespiteZeroStock: Boolean = false
    ) {
        val defaultUnit = if (rateConfig != null) {
            defaultBillUnitOption(prod, rateConfig)
        } else {
            defaultBillUnitOption(prod)
        }
        val existingIdx = cartLines.indexOfFirst { it.productId == prod.id }
        if (existingIdx >= 0) {
            val current = cartLines[existingIdx]
            val currentQty = resolveLineQuantity(current, prod)
            val nextQty = currentQty.add(BigDecimal.ONE)
            cartLines[existingIdx] = updateLineQuantity(current, prod, nextQty)
        } else {
            val qtyStr = "1"
            cartLines.add(
                BillCartLine(
                    productId = prod.id,
                    bagsCount = if (defaultUnit.unitType == BillUnitType.BAG) 1 else 0,
                    looseKgStr = if (defaultUnit.unitType == BillUnitType.BAG) "" else defaultUnit.kgPerUnit.stripTrailingZeros().toPlainString(),
                    unitType = defaultUnit.unitType,
                    unitQtyStr = qtyStr,
                    snapshotUnitRate = defaultUnit.ratePerUnit,
                    soldDespiteZeroStock = soldDespiteZeroStock
                )
            )
        }
    }

    fun decrementOrRemoveProduct(prod: Product) {
        val existingIdx = cartLines.indexOfFirst { it.productId == prod.id }
        if (existingIdx < 0) return
        val current = cartLines[existingIdx]
        val currentQty = resolveLineQuantity(current, prod)
        val nextQty = currentQty.subtract(BigDecimal.ONE)
        if (nextQty <= BigDecimal.ZERO) {
            cartLines.removeAt(existingIdx)
        } else {
            cartLines[existingIdx] = updateLineQuantity(current, prod, nextQty)
        }
    }

    fun resolveLineQuantity(line: BillCartLine, prod: Product): BigDecimal {
        if (line.unitQtyStr.isNotBlank()) {
            return (line.unitQtyStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        }
        return when (line.unitType) {
            BillUnitType.BAG -> if (prod.isLooseOnly) {
                (line.looseKgStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
            } else {
                BigDecimal(line.bagsCount.coerceAtLeast(0))
            }
            BillUnitType.FIVE_KG -> {
                val kg = (line.looseKgStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
                if (kg > BigDecimal.ZERO) kg.divide(BigDecimal("5"), 2, RoundingMode.HALF_UP) else BigDecimal.ONE
            }
            BillUnitType.ONE_KG -> (line.looseKgStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        }
    }

    fun updateLineQuantity(line: BillCartLine, prod: Product, newQty: BigDecimal): BillCartLine {
        val safeQty = newQty.max(BigDecimal.ZERO)
        val qtyStr = safeQty.stripTrailingZeros().toPlainString()
        return when (line.unitType) {
            BillUnitType.BAG -> {
                val intBags = safeQty.setScale(0, RoundingMode.HALF_UP).toInt().coerceAtLeast(0)
                line.copy(
                    unitQtyStr = intBags.toString(),
                    bagsCount = intBags,
                    looseKgStr = ""
                )
            }
            BillUnitType.FIVE_KG -> {
                val totalKg = safeQty.multiply(BigDecimal("5")).stripTrailingZeros().toPlainString()
                line.copy(
                    unitQtyStr = qtyStr,
                    bagsCount = 0,
                    looseKgStr = totalKg,
                    exactAmountPaise = null
                )
            }
            BillUnitType.ONE_KG -> {
                line.copy(
                    unitQtyStr = qtyStr,
                    bagsCount = 0,
                    looseKgStr = qtyStr,
                    exactAmountPaise = null
                )
            }
        }
    }

    /**
     * Guidelines v1.0 full line breakdown (respects Today's Rates tiles, per-bill price overrides, and item discounts).
     */
    fun calculateDetailedCartLines(
        activeProducts: List<Product>,
        actorRole: Role?,
        rateConfigProvider: (Product) -> RateCardDisplayConfig
    ): List<Triple<BillCartLine, Product, LineCalculationBreakdown>> {
        val allowOverride = can(actorRole, Permission.OVERRIDE_BILL_RATE)
        return cartLines.mapNotNull { line ->
            val prod = activeProducts.find { it.id == line.productId } ?: return@mapNotNull null
            val config = rateConfigProvider(prod)
            val options = buildBillUnitOptions(prod, config)
            val unitOption = options.firstOrNull { it.unitType == line.unitType } ?: options.first()
            val qty = resolveLineQuantity(line, prod)
            val overridePrice = if (allowOverride) {
                line.unitPriceOverrideStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO)
            } else {
                // Allow setting a price when product's base rate is ₹0 (Guidelines §5: "Set price")
                if (unitOption.ratePerUnit <= BigDecimal.ZERO) {
                    line.unitPriceOverrideStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO)
                } else null
            }
            val discountVal = line.discountValueStr.toBigDecimalOrNull()?.max(BigDecimal.ZERO) ?: BigDecimal.ZERO
            val breakdown = computeLineBreakdown(
                unitOption = unitOption,
                quantity = qty,
                overrideUnitPrice = overridePrice,
                discountMode = line.discountMode,
                discountValue = discountVal
            )
            Triple(line, prod, breakdown)
        }
    }

    /**
     * Backward-compatible calculation API kept for BugFixRegressionTest.
     */
    fun calculateCartLines(
        activeProducts: List<Product>,
        actorRole: Role?
    ): List<Triple<BillCartLine, Product, Pair<BigDecimal, BigDecimal>>> {
        val allowOverride = can(actorRole, Permission.OVERRIDE_BILL_RATE)
        return cartLines.mapNotNull { line ->
            val prod = activeProducts.find { it.id == line.productId } ?: return@mapNotNull null
            val effectiveBags = if (prod.isLooseOnly) 0 else line.bagsCount.coerceAtLeast(0)
            val looseKg = (line.looseKgStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
            val totalKg = prod.safeKgPerBag.multiply(BigDecimal(effectiveBags)).add(looseKg)

            val bagRate = if (allowOverride) {
                (line.customBagRateStr.toBigDecimalOrNull() ?: prod.bagSellingPrice).max(BigDecimal.ZERO)
            } else {
                prod.bagSellingPrice
            }
            val looseRate = if (allowOverride) {
                (line.customLooseRateStr.toBigDecimalOrNull() ?: prod.effectiveLooseRatePerKg).max(BigDecimal.ZERO)
            } else {
                prod.effectiveLooseRatePerKg
            }

            val bagSub = if (effectiveBags > 0) bagRate.multiply(BigDecimal(effectiveBags)) else BigDecimal.ZERO
            val looseSub = if (looseKg > BigDecimal.ZERO) looseRate.multiply(looseKg) else BigDecimal.ZERO
            val lineTotal = bagSub.add(looseSub).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            Triple(line, prod, Pair(totalKg, lineTotal))
        }
    }
}
