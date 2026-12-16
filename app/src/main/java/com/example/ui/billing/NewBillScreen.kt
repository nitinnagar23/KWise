package com.example.ui.billing

import androidx.compose.runtime.Composable
import com.example.data.repository.CattleFeedRepository
import com.example.model.User
import java.math.BigDecimal

/**
 * Represents one item row in the New Sale Bill cart.
 * Backward-compatible fields (`bagsCount`, `looseKgStr`, `customBagRateStr`, `customLooseRateStr`)
 * are preserved for existing ViewModel unit tests while supporting Guidelines v1.0 units,
 * per-line overrides, discounts, and Today's Rates snapshots.
 */
data class BillCartLine(
    val id: String = java.util.UUID.randomUUID().toString(),
    val productId: String,
    val bagsCount: Int = 1,
    val looseKgStr: String = "",
    val customBagRateStr: String = "",
    val customLooseRateStr: String = "",
    val unitType: BillUnitType = BillUnitType.BAG,
    val unitQtyStr: String = "",
    val unitPriceOverrideStr: String = "",
    val discountMode: ItemDiscountMode = ItemDiscountMode.RUPEE,
    val discountValueStr: String = "",
    val snapshotUnitRate: BigDecimal? = null,
    val soldDespiteZeroStock: Boolean = false,
    val exactAmountPaise: BigDecimal? = null
)

@Composable
fun NewBillScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: () -> Unit,
    initialCartLines: List<BillCartLine>? = null,
    onInitialCartConsumed: () -> Unit = {},
    initialCustomerId: String? = null,
    onInitialCustomerConsumed: () -> Unit = {},
    onBillSavedSuccess: () -> Unit = {}
) {
    BillingScreen(
        repository = repository,
        currentUser = currentUser,
        onBack = onBack,
        initialCartLines = initialCartLines,
        onInitialCartConsumed = onInitialCartConsumed,
        initialCustomerId = initialCustomerId,
        onInitialCustomerConsumed = onInitialCustomerConsumed,
        onBillSavedSuccess = onBillSavedSuccess
    )
}
