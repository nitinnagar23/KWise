package com.example.ui.estimate

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import com.example.model.Product
import com.example.ui.billing.BillCartLine
import com.example.ui.billing.BillUnitType
import com.example.ui.billing.defaultBillUnitOption
import com.example.ui.rates.RateCardDisplayConfig
import com.example.util.BudgetSplitMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal
import java.math.RoundingMode

enum class CalculatorTabMode {
    ITEMS,
    BUDGET
}

/**
 * Activity-scoped state holder for the Calculator tab (Guidelines v1.0 §2, §8, §11).
 *
 * Keeps the estimate alive when:
 * - Switching between Items and Budget modes (same items; quantities restored)
 * - Switching tabs or pressing Back from New Sale Bill
 * Clears the Calculator ONLY when:
 * - The converted sale bill is actually SAVED in New Sale Bill, OR
 * - The shopkeeper manually removes all items.
 */
class CalculatorViewModel : ViewModel() {

    private val _mode = MutableStateFlow(CalculatorTabMode.ITEMS)
    val mode: StateFlow<CalculatorTabMode> = _mode.asStateFlow()

    // Unified list of items shared across Items & Budget modes. Starts EMPTY (§0, §3).
    val lines = mutableStateListOf<CalculatorLineState>()

    // Budget mode state — Total budget starts EMPTY (§0).
    private val _budgetText = MutableStateFlow("")
    val budgetText: StateFlow<String> = _budgetText.asStateFlow()

    private val _splitMode = MutableStateFlow(BudgetSplitMode.EQUAL)
    val splitMode: StateFlow<BudgetSplitMode> = _splitMode.asStateFlow()

    private val _stepKg = MutableStateFlow(DefaultCalculatorRoundingStepKg)
    val stepKg: StateFlow<BigDecimal> = _stepKg.asStateFlow()

    private val _hasUsedLockBefore = MutableStateFlow(false)
    val hasUsedLockBefore: StateFlow<Boolean> = _hasUsedLockBefore.asStateFlow()

    private var prefsLoaded = false

    // Pending handoff payload when user taps "Convert to Sale" -> New Sale Bill
    private val _pendingConvertLines = MutableStateFlow<List<BillCartLine>?>(null)
    val pendingConvertLines: StateFlow<List<BillCartLine>?> = _pendingConvertLines.asStateFlow()

    private val _pendingConvertFromBudget = MutableStateFlow(false)
    val pendingConvertFromBudget: StateFlow<Boolean> = _pendingConvertFromBudget.asStateFlow()

    fun loadPreferencesIfNeeded(context: Context) {
        if (prefsLoaded) return
        prefsLoaded = true
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedStep = prefs.getString(KEY_ROUNDING_STEP_KG, null)?.toBigDecimalOrNull()
            if (savedStep != null && savedStep > BigDecimal.ZERO) {
                _stepKg.value = savedStep
            }
            _hasUsedLockBefore.value = prefs.getBoolean(KEY_LOCK_USED_ONCE, false)
        } catch (_: Throwable) {}
    }

    fun setMode(newMode: CalculatorTabMode) {
        _mode.value = newMode
    }

    fun setBudgetText(value: String) {
        _budgetText.value = value
    }

    fun setSplitMode(newSplitMode: BudgetSplitMode) {
        _splitMode.value = newSplitMode
    }

    fun setRoundingStep(context: Context, newStepKg: BigDecimal) {
        _stepKg.value = newStepKg
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ROUNDING_STEP_KG, newStepKg.toPlainString())
                .apply()
        } catch (_: Throwable) {}
    }

    fun markLockUsed(context: Context): Boolean {
        val wasFirstTime = !_hasUsedLockBefore.value
        if (wasFirstTime) {
            _hasUsedLockBefore.value = true
            try {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_LOCK_USED_ONCE, true)
                    .apply()
            } catch (_: Throwable) {}
        }
        return wasFirstTime
    }

    fun addOrIncrementProduct(
        product: Product,
        rateConfig: RateCardDisplayConfig,
        forceNewLine: Boolean = false
    ) {
        val defaultUnit = defaultBillUnitOption(product, rateConfig)
        val existingIdx = if (forceNewLine) -1 else lines.indexOfFirst { it.productId == product.id }
        if (existingIdx >= 0) {
            val current = lines[existingIdx]
            val currentQty = (current.unitQtyStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
            val nextQty = currentQty.add(BigDecimal.ONE)
            lines[existingIdx] = current.copy(unitQtyStr = nextQty.stripTrailingZeros().toPlainString())
        } else {
            lines.add(
                CalculatorLineState(
                    productId = product.id,
                    unitType = defaultUnit.unitType,
                    unitQtyStr = "1",
                    snapshotUnitRate = defaultUnit.ratePerUnit
                )
            )
        }
    }

    fun decrementOrRemoveProduct(product: Product) {
        val existingIdx = lines.indexOfFirst { it.productId == product.id }
        if (existingIdx < 0) return
        val current = lines[existingIdx]
        val currentQty = (current.unitQtyStr.toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO)
        val nextQty = currentQty.subtract(BigDecimal.ONE)
        if (nextQty <= BigDecimal.ZERO) {
            lines.removeAt(existingIdx)
        } else {
            lines[existingIdx] = current.copy(unitQtyStr = nextQty.stripTrailingZeros().toPlainString())
        }
    }

    private var editSeqCounter: Long = 0L

    fun updateLineById(lineId: String, transform: (CalculatorLineState) -> CalculatorLineState) {
        val idx = lines.indexOfFirst { it.id == lineId }
        if (idx >= 0) {
            lines[idx] = transform(lines[idx])
        }
    }

    fun updateAmountInput(lineId: String, newValue: String, pricedLineIds: Set<String>) {
        editSeqCounter += 1L
        val next = applyBudgetSmartEdit(
            lines = lines.toList(),
            lineId = lineId,
            newValue = newValue,
            isWeightMode = false,
            editSeq = editSeqCounter,
            pricedLineIds = pricedLineIds
        )
        replaceLinesInPlace(next)
    }

    fun updateWeightInput(lineId: String, newValue: String, pricedLineIds: Set<String>) {
        editSeqCounter += 1L
        val next = applyBudgetSmartEdit(
            lines = lines.toList(),
            lineId = lineId,
            newValue = newValue,
            isWeightMode = true,
            editSeq = editSeqCounter,
            pricedLineIds = pricedLineIds
        )
        replaceLinesInPlace(next)
    }

    fun enforceLockLimit(pricedLineIds: Set<String>) {
        val next = enforceBudgetLockLimit(lines.toList(), pricedLineIds)
        replaceLinesInPlace(next)
    }

    private fun replaceLinesInPlace(next: List<CalculatorLineState>) {
        if (next.size == lines.size) {
            for (i in next.indices) {
                if (lines[i] != next[i]) {
                    lines[i] = next[i]
                }
            }
        } else {
            lines.clear()
            lines.addAll(next)
        }
    }

    fun removeLineById(lineId: String): Pair<Int, CalculatorLineState>? {
        val idx = lines.indexOfFirst { it.id == lineId }
        if (idx < 0) return null
        val removed = lines.removeAt(idx)
        return idx to removed
    }

    fun restoreLine(index: Int, line: CalculatorLineState) {
        val safeIdx = index.coerceIn(0, lines.size)
        lines.add(safeIdx, line)
    }

    fun prepareConvertToSale(billLines: List<BillCartLine>, fromBudget: Boolean) {
        _pendingConvertLines.value = billLines
        _pendingConvertFromBudget.value = fromBudget
    }

    fun consumePendingConvertLines(): Pair<List<BillCartLine>, Boolean>? {
        val payload = _pendingConvertLines.value ?: return null
        val fromBudget = _pendingConvertFromBudget.value
        _pendingConvertLines.value = null
        _pendingConvertFromBudget.value = false
        return payload to fromBudget
    }

    /**
     * Called ONLY after a converted sale bill is actually saved (§8).
     */
    fun clearAfterConvertedSaleSaved() {
        lines.clear()
        _budgetText.value = ""
        _splitMode.value = BudgetSplitMode.EQUAL
        _pendingConvertLines.value = null
        _pendingConvertFromBudget.value = false
    }

    /**
     * Clears all in-memory calculator state when logging out, resetting a shop, or switching accounts.
     */
    fun resetForNewSession() {
        _mode.value = CalculatorTabMode.ITEMS
        lines.clear()
        _budgetText.value = ""
        _splitMode.value = BudgetSplitMode.EQUAL
        _stepKg.value = DefaultCalculatorRoundingStepKg
        _hasUsedLockBefore.value = false
        prefsLoaded = false
        editSeqCounter = 0L
        _pendingConvertLines.value = null
        _pendingConvertFromBudget.value = false
    }

    companion object {
        private const val PREFS_NAME = "kw_calculator_prefs_v1"
        private const val KEY_ROUNDING_STEP_KG = "rounding_step_kg"
        private const val KEY_LOCK_USED_ONCE = "lock_used_once"
    }
}
