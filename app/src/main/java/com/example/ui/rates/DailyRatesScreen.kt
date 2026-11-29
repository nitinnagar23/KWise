package com.example.ui.rates

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CattleFeedRepository
import com.example.model.Permission
import com.example.model.Product
import com.example.model.User
import com.example.model.can
import com.example.ui.components.KwDeleteConfirmSheet
import com.example.ui.components.KwFilterChip
import com.example.ui.components.KwPrimaryButton
import com.example.ui.components.KwSwitch
import com.example.ui.components.KwSwitchRow
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatDarkCard
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.FlatTextSecondary
import com.example.ui.theme.KwBorder
import com.example.ui.theme.KwBorderStrong
import com.example.ui.theme.KwCard
import com.example.ui.theme.KwGoldPillBg
import com.example.ui.theme.KwGoldPillBorder
import com.example.ui.theme.KwGoldText
import com.example.ui.theme.KwOverdue
import com.example.ui.theme.KwPrimary
import com.example.ui.theme.KwRaised
import com.example.ui.theme.KwText
import com.example.ui.theme.KwTextMuted
import com.example.ui.theme.KwTextSecondary
import com.example.ui.theme.KwUdhari
import com.example.ui.theme.KwUdhariPillBg
import com.example.ui.theme.KwUdhariPillBorder
import com.example.ui.theme.TabularNumsFeature
import com.example.ui.theme.forBilingualText
import com.example.util.CurrencyUtils
import com.example.util.ShopAnalytics
import com.example.util.safeStartActivity
import com.example.util.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class CommodityFilter {
    ALL,
    LOOSE_ONLY,
    BAGGED,
    OUT_OF_STOCK
}

data class RateCardDisplayConfig(
    val show1Kg: Boolean = true,
    val show5Kg: Boolean = true,
    val showBag: Boolean = true,
    val custom5KgPrice: BigDecimal? = null,
    val prev1KgPrice: BigDecimal? = null,
    val prev5KgPrice: BigDecimal? = null,
    val prevBagPrice: BigDecimal? = null,
    val prevPriceDayStart: Long = 0L
)

private enum class QuickTileField {
    ONE_KG,
    FIVE_KG,
    BAG
}

private data class QuickTileEditTarget(
    val product: Product,
    val config: RateCardDisplayConfig,
    val field: QuickTileField
)

private object RateDisplayPrefs {
    private const val PREFS_NAME = "daily_rate_display_prefs"

    fun load(context: Context, product: Product): RateCardDisplayConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasSaved = prefs.contains("${product.id}_show1Kg")
        val defaultBag = !product.isLooseOnly && product.kgPerBag > BigDecimal.ONE
        val default5Kg = !product.feedName.contains("Wheat Bran", ignoreCase = true) &&
            !product.feedName.contains("Choker", ignoreCase = true)

        val prev1Kg = prefs.getString("${product.id}_prev1Kg", null)?.toBigDecimalOrNull()
        val prev5Kg = prefs.getString("${product.id}_prev5Kg", null)?.toBigDecimalOrNull()
        val prevBag = prefs.getString("${product.id}_prevBag", null)?.toBigDecimalOrNull()
        val prevDay = prefs.getLong("${product.id}_prevDay", 0L)

        if (!hasSaved) {
            return RateCardDisplayConfig(
                show1Kg = true,
                show5Kg = default5Kg,
                showBag = defaultBag,
                custom5KgPrice = null,
                prev1KgPrice = prev1Kg,
                prev5KgPrice = prev5Kg,
                prevBagPrice = prevBag,
                prevPriceDayStart = prevDay
            )
        }
        val show1Kg = prefs.getBoolean("${product.id}_show1Kg", true)
        val show5Kg = prefs.getBoolean("${product.id}_show5Kg", default5Kg)
        val showBag = prefs.getBoolean("${product.id}_showBag", defaultBag)
        val custom5KgStr = prefs.getString("${product.id}_custom5Kg", null)
        val custom5Kg = custom5KgStr?.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

        val anyEnabled = show1Kg || show5Kg || showBag
        return RateCardDisplayConfig(
            show1Kg = if (anyEnabled) show1Kg else true,
            show5Kg = show5Kg,
            showBag = showBag,
            custom5KgPrice = custom5Kg,
            prev1KgPrice = prev1Kg,
            prev5KgPrice = prev5Kg,
            prevBagPrice = prevBag,
            prevPriceDayStart = prevDay
        )
    }

    fun save(context: Context, productId: String, config: RateCardDisplayConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("${productId}_show1Kg", config.show1Kg)
            .putBoolean("${productId}_show5Kg", config.show5Kg)
            .putBoolean("${productId}_showBag", config.showBag)
            .putString("${productId}_custom5Kg", config.custom5KgPrice?.toPlainString() ?: "")
            .putString("${productId}_prev1Kg", config.prev1KgPrice?.toPlainString() ?: "")
            .putString("${productId}_prev5Kg", config.prev5KgPrice?.toPlainString() ?: "")
            .putString("${productId}_prevBag", config.prevBagPrice?.toPlainString() ?: "")
            .putLong("${productId}_prevDay", config.prevPriceDayStart)
            .apply()
    }
}

fun loadProductRateDisplayConfig(context: Context, product: Product): RateCardDisplayConfig =
    RateDisplayPrefs.load(context, product)

@Composable
fun DailyRatesScreen(
    repository: CattleFeedRepository,
    currentUser: User?,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val allProducts by repository.allProducts.collectAsState(initial = emptyList())
    val products = remember(allProducts) { allProducts.filter { !it.isDeleted } }

    val canEditRates = can(currentUser?.role, Permission.EDIT_DAILY_RATES)

    var selectedFilter by remember { mutableStateOf(CommodityFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var prefsVersion by remember { mutableIntStateOf(0) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var isAddingNewRate by remember { mutableStateOf(false) }
    var quickTileEditTarget by remember { mutableStateOf<QuickTileEditTarget?>(null) }

    val startOfToday = remember { ShopAnalytics.getStartOfTodayMillis(System.currentTimeMillis()) }
    val todayDateStr = remember {
        SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
    }

    val filteredProducts = remember(products, selectedFilter, searchQuery, prefsVersion) {
        products.filter { prod ->
            val cfg = RateDisplayPrefs.load(context, prod)
            val matchesFilter = when (selectedFilter) {
                CommodityFilter.ALL -> true
                CommodityFilter.LOOSE_ONLY -> !cfg.showBag || prod.isLooseOnly || prod.kgPerBag <= BigDecimal.ONE
                CommodityFilter.BAGGED -> cfg.showBag && !prod.isLooseOnly && prod.kgPerBag > BigDecimal.ONE
                CommodityFilter.OUT_OF_STOCK -> prod.currentStockKg <= BigDecimal.ZERO
            }
            val matchesSearch = if (searchQuery.isBlank()) true else {
                prod.feedName.contains(searchQuery.trim(), ignoreCase = true)
            }
            matchesFilter && matchesSearch
        }
    }

    val savedRateMsg = tr("Rate saved", "भाव सेव हो गया")
    val undoLabel = tr("Undo", "वापस लें")
    val deletedItemMsg = tr("Item deleted", "आइटम हटा दिया गया")

    fun persistRateWithUndo(
        previousProduct: Product?,
        previousConfig: RateCardDisplayConfig?,
        updatedProduct: Product,
        newConfig: RateCardDisplayConfig
    ) {
        scope.launch {
            try {
                // Record previous prices when changed today (Guidelines v2.1 §12: muted old price -> arrow)
                val old1Kg = previousProduct?.effectiveLooseRatePerKg?.setScale(2, RoundingMode.HALF_UP)
                val new1Kg = updatedProduct.effectiveLooseRatePerKg.setScale(2, RoundingMode.HALF_UP)
                val old5Kg = previousConfig?.custom5KgPrice
                    ?: old1Kg?.multiply(BigDecimal(5))?.setScale(2, RoundingMode.HALF_UP)
                val new5Kg = newConfig.custom5KgPrice
                    ?: new1Kg.multiply(BigDecimal(5)).setScale(2, RoundingMode.HALF_UP)
                val oldBag = previousProduct?.bagSellingPrice?.setScale(2, RoundingMode.HALF_UP)
                val newBag = updatedProduct.bagSellingPrice.setScale(2, RoundingMode.HALF_UP)

                val configWithHistory = newConfig.copy(
                    prev1KgPrice = if (old1Kg != null && old1Kg.compareTo(new1Kg) != 0) old1Kg else newConfig.prev1KgPrice,
                    prev5KgPrice = if (old5Kg != null && old5Kg.compareTo(new5Kg) != 0) old5Kg else newConfig.prev5KgPrice,
                    prevBagPrice = if (oldBag != null && oldBag.compareTo(newBag) != 0) oldBag else newConfig.prevBagPrice,
                    prevPriceDayStart = startOfToday
                )

                RateDisplayPrefs.save(context, updatedProduct.id, configWithHistory)
                prefsVersion++

                if (can(currentUser?.role, Permission.EDIT_INVENTORY)) {
                    repository.saveProduct(
                        updatedProduct,
                        actor = currentUser,
                        performedByRole = currentUser?.role
                    )
                } else {
                    val existing = products.find { it.id == updatedProduct.id }
                    if (existing != null) {
                        repository.updateDailyRate(
                            productId = updatedProduct.id,
                            bagPrice = if (configWithHistory.showBag) updatedProduct.bagSellingPrice else null,
                            looseRatePerKg = updatedProduct.effectiveLooseRatePerKg,
                            actor = currentUser,
                            performedByRole = currentUser?.role
                        )
                    }
                }

                editingProduct = null
                isAddingNewRate = false
                quickTileEditTarget = null

                // Guidelines v2.1 §12 & §14: 5-second undo snackbar after saving a rate
                val dismissJob = launch {
                    delay(5_000L)
                    snackbarHostState.currentSnackbarData?.dismiss()
                }
                val result = snackbarHostState.showSnackbar(
                    message = savedRateMsg,
                    actionLabel = if (previousProduct != null) undoLabel else null,
                    duration = SnackbarDuration.Indefinite
                )
                dismissJob.cancel()
                if (result == SnackbarResult.ActionPerformed && previousProduct != null) {
                    if (previousConfig != null) {
                        RateDisplayPrefs.save(context, previousProduct.id, previousConfig)
                        prefsVersion++
                    }
                    if (can(currentUser?.role, Permission.EDIT_INVENTORY)) {
                        repository.saveProduct(
                            previousProduct,
                            actor = currentUser,
                            performedByRole = currentUser?.role
                        )
                    } else {
                        repository.updateDailyRate(
                            productId = previousProduct.id,
                            bagPrice = if (previousConfig?.showBag != false) previousProduct.bagSellingPrice else null,
                            looseRatePerKg = previousProduct.effectiveLooseRatePerKg,
                            actor = currentUser,
                            performedByRole = currentUser?.role
                        )
                    }
                }
            } catch (_: Throwable) {
                editingProduct = null
                isAddingNewRate = false
                quickTileEditTarget = null
            }
        }
    }

    if (editingProduct != null || isAddingNewRate) {
        val targetProduct = editingProduct
        val initialCfg = if (targetProduct != null) {
            RateDisplayPrefs.load(context, targetProduct)
        } else {
            RateCardDisplayConfig(show1Kg = true, show5Kg = true, showBag = true)
        }
        BackHandler {
            editingProduct = null
            isAddingNewRate = false
        }
        EditRateFullScreen(
            product = targetProduct,
            initialConfig = initialCfg,
            onBack = {
                editingProduct = null
                isAddingNewRate = false
            },
            onSave = { updatedProduct, displayConfig ->
                persistRateWithUndo(
                    previousProduct = targetProduct,
                    previousConfig = if (targetProduct != null) initialCfg else null,
                    updatedProduct = updatedProduct,
                    newConfig = displayConfig
                )
            },
            onDelete = if (targetProduct != null && can(currentUser?.role, Permission.EDIT_INVENTORY)) {
                {
                    scope.launch {
                        try {
                            repository.deleteProduct(
                                productId = targetProduct.id,
                                actor = currentUser,
                                performedByRole = currentUser?.role
                            )
                            editingProduct = null
                            isAddingNewRate = false
                            // Guidelines v2.1 §14: Delete uses confirmation sheet only — never combined with undo snackbar
                            snackbarHostState.showSnackbar(deletedItemMsg, duration = SnackbarDuration.Short)
                        } catch (_: Throwable) {
                            editingProduct = null
                            isAddingNewRate = false
                        }
                    }
                }
            } else null
        )
        return
    }

    fun sharePriceList() {
        val sb = StringBuilder()
        sb.appendLine("🏪 *TODAY'S RATES (आज के भाव)* 🏪")
        sb.appendLine("📅 *Date:* $todayDateStr")
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")
        products.forEachIndexed { index, product ->
            val cfg = RateDisplayPrefs.load(context, product)
            val looseRate = product.effectiveLooseRatePerKg.setScale(2, RoundingMode.HALF_UP)
            val per5Kg = cfg.custom5KgPrice ?: looseRate.multiply(BigDecimal(5)).setScale(2, RoundingMode.HALF_UP)
            val bagRate = product.bagSellingPrice

            sb.appendLine("${index + 1}. *${product.feedName}*")
            if (cfg.show1Kg) {
                sb.appendLine("   • *1 kg:* ${CurrencyUtils.formatInr(looseRate)}")
            }
            if (cfg.show5Kg) {
                sb.appendLine("   • *5 kg:* ${CurrencyUtils.formatInr(per5Kg)}")
            }
            if (cfg.showBag && !product.isLooseOnly && product.kgPerBag > BigDecimal.ONE) {
                sb.appendLine("   • *Bag (${product.kgPerBag.stripTrailingZeros().toPlainString()} kg):* ${CurrencyUtils.formatInr(bagRate)}")
            }
            sb.appendLine()
        }
        sb.appendLine("━━━━━━━━━━━━━━━━━━━━━")

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Today's Rates")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        safeStartActivity(
            context,
            Intent.createChooser(sendIntent, "Share Rate List via"),
            "No app found to share rate list"
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = FlatDarkBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Guidelines v2.1 §12: Add rate is a full-width primary button in a bottom bar, not floating over cards
            if (canEditRates) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FlatDarkBg)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = KwBorder, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        KwPrimaryButton(
                            text = tr("Add rate", "नया भाव"),
                            leadingIcon = Icons.Default.Add,
                            onClick = {
                                editingProduct = null
                                isAddingNewRate = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_commodity_fab")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FlatDarkBg)
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Header (§12): back button, "Today's rates", "N items · Tap a price to edit", share button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (onBack != null) {
                        Surface(
                            onClick = onBack,
                            shape = RoundedCornerShape(14.dp),
                            color = FlatDarkCard,
                            border = BorderStroke(1.dp, FlatDarkBorder),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr("Back", "वापस"),
                                    tint = FlatTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = tr("Today's rates", "आज के भाव"),
                            style = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = FlatTextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val subtitle = "${products.size} ${tr("items", "आइटम")} · ${tr("Tap a price to edit", "बदलने के लिए भाव पर टैप करें")}"
                        Text(
                            text = subtitle,
                            style = TextStyle(
                                fontSize = 13.sp,
                                color = FlatTextSecondary,
                                fontFeatureSettings = TabularNumsFeature
                            ).forBilingualText(subtitle)
                        )
                    }
                }

                Surface(
                    onClick = { sharePriceList() },
                    shape = RoundedCornerShape(14.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("share_rates_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = tr("Share rate list", "भाव सूची शेयर करें"),
                            tint = FlatTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Search Bar (§7 & §12): 52px height, 14px radius, "Search item name…"
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = tr("Search item name…", "सामान का नाम खोजें…"),
                        color = FlatTextMuted,
                        fontSize = 14.5.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = FlatTextSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = tr("Clear", "साफ़ करें"), tint = FlatTextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = KwRaised,
                    unfocusedContainerColor = KwRaised,
                    focusedBorderColor = KwPrimary,
                    unfocusedBorderColor = FlatDarkBorder,
                    focusedTextColor = FlatTextPrimary,
                    unfocusedTextColor = FlatTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("search_commodity_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filters (§8 & §12): All, Loose grain, Bagged, Out of stock (exception-based)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val filters = listOf(
                    CommodityFilter.ALL to tr("All", "सभी"),
                    CommodityFilter.LOOSE_ONLY to tr("Loose grain", "खुला अनाज"),
                    CommodityFilter.BAGGED to tr("Bagged", "बोरी बंद"),
                    CommodityFilter.OUT_OF_STOCK to tr("Out of stock", "स्टॉक ख़त्म")
                )
                filters.forEach { (filter, label) ->
                    KwFilterChip(
                        label = label,
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Rate Cards List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredProducts, key = { it.id }) { product ->
                    val displayConfig = remember(product, prefsVersion) {
                        RateDisplayPrefs.load(context, product)
                    }
                    RateItemCard(
                        product = product,
                        displayConfig = displayConfig,
                        startOfToday = startOfToday,
                        canEditRates = canEditRates,
                        onOpenFullEdit = { editingProduct = product },
                        onTapPriceTile = { field ->
                            if (canEditRates) {
                                quickTileEditTarget = QuickTileEditTarget(product, displayConfig, field)
                            }
                        }
                    )
                }
            }
        }
    }

    // Inline Quick Numeric Price Editor when tapping a price tile (§12: tap a price tile to edit with numeric keypad)
    quickTileEditTarget?.let { target ->
        QuickTilePriceDialog(
            target = target,
            onDismiss = { quickTileEditTarget = null },
            onOpenFullEdit = {
                quickTileEditTarget = null
                editingProduct = target.product
            },
            onSavePrice = { newVal ->
                val prod = target.product
                val cfg = target.config
                val now = System.currentTimeMillis()
                when (target.field) {
                    QuickTileField.ONE_KG -> {
                        val updatedProd = prod.copy(
                            looseSellingPricePerKg = newVal,
                            sellingPricePerKg = if (prod.isLooseOnly || !cfg.showBag) newVal else prod.sellingPricePerKg,
                            updatedAt = now
                        )
                        persistRateWithUndo(prod, cfg, updatedProd, cfg.copy(show1Kg = true))
                    }
                    QuickTileField.FIVE_KG -> {
                        val updatedProd = prod.copy(updatedAt = now)
                        persistRateWithUndo(
                            prod,
                            cfg,
                            updatedProd,
                            cfg.copy(show5Kg = true, custom5KgPrice = newVal.setScale(2, RoundingMode.HALF_UP))
                        )
                    }
                    QuickTileField.BAG -> {
                        val bagKg = if (prod.kgPerBag > BigDecimal.ONE) prod.kgPerBag else BigDecimal("50")
                        val perKg = newVal.divide(bagKg, 4, RoundingMode.HALF_UP)
                        val updatedProd = prod.copy(
                            kgPerBag = bagKg,
                            sellingPricePerKg = perKg,
                            isLooseOnly = false,
                            updatedAt = now
                        )
                        persistRateWithUndo(prod, cfg, updatedProd, cfg.copy(showBag = true))
                    }
                }
            }
        )
    }
}

@Composable
private fun RateItemCard(
    product: Product,
    displayConfig: RateCardDisplayConfig,
    startOfToday: Long,
    canEditRates: Boolean,
    onOpenFullEdit: () -> Unit,
    onTapPriceTile: (QuickTileField) -> Unit
) {
    val isOutOfStock = product.currentStockKg <= BigDecimal.ZERO
    val updatedToday = product.updatedAt >= startOfToday
    val showPrevPrices = displayConfig.prevPriceDayStart >= startOfToday

    val per1Kg = product.effectiveLooseRatePerKg.setScale(2, RoundingMode.HALF_UP)
    val per5Kg = displayConfig.custom5KgPrice
        ?: per1Kg.multiply(BigDecimal(5)).setScale(2, RoundingMode.HALF_UP)
    val bagKg = if (product.kgPerBag > BigDecimal.ONE) product.kgPerBag else BigDecimal("50")
    val bagPrice = product.bagSellingPrice.setScale(2, RoundingMode.HALF_UP)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = FlatDarkCard,
        border = BorderStroke(1.dp, FlatDarkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rate_card_${product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header (§12): Name wraps up to 2 lines (never single-line truncated);
            // Tags ONLY for exceptions ("Updated today" wheat gold, "Out of stock" terracotta) — NEVER tag "In stock"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (canEditRates) {
                            Modifier
                                .clickable(onClick = onOpenFullEdit)
                                .testTag("edit_rate_btn_${product.id}")
                        } else Modifier
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = product.feedName,
                    style = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 25.5.sp,
                        color = FlatTextPrimary
                    ).forBilingualText(product.feedName),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (updatedToday || isOutOfStock) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (updatedToday) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = KwGoldPillBg,
                                border = BorderStroke(1.dp, KwGoldPillBorder)
                            ) {
                                Text(
                                    text = tr("Updated today", "आज अपडेट"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KwGoldText,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (isOutOfStock) {
                            // Guidelines v2.1 §1 #3 & §12: Ruby is overdue money only; Out of stock uses terracotta + warning icon
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = KwUdhariPillBg,
                                border = BorderStroke(1.dp, KwUdhariPillBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = KwUdhari,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = tr("Out of stock", "स्टॉक ख़त्म"),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = KwUdhari
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Three equal price columns ALWAYS (§12): 1 kg | 5 kg | Bag · X kg
            // Unavailable rates render as dashed "—" tiles so columns align across every card.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RateUnitTile(
                    label = "1 kg",
                    priceText = if (displayConfig.show1Kg) CurrencyUtils.formatInr(per1Kg) else null,
                    previousPriceText = if (displayConfig.show1Kg && showPrevPrices && displayConfig.prev1KgPrice != null && displayConfig.prev1KgPrice.compareTo(per1Kg) != 0) {
                        "${CurrencyUtils.formatInr(displayConfig.prev1KgPrice)} →"
                    } else null,
                    enabled = canEditRates,
                    onClick = { onTapPriceTile(QuickTileField.ONE_KG) },
                    modifier = Modifier.weight(1f)
                )

                RateUnitTile(
                    label = "5 kg",
                    priceText = if (displayConfig.show5Kg) CurrencyUtils.formatInr(per5Kg) else null,
                    previousPriceText = if (displayConfig.show5Kg && showPrevPrices && displayConfig.prev5KgPrice != null && displayConfig.prev5KgPrice.compareTo(per5Kg) != 0) {
                        "${CurrencyUtils.formatInr(displayConfig.prev5KgPrice)} →"
                    } else null,
                    enabled = canEditRates,
                    onClick = { onTapPriceTile(QuickTileField.FIVE_KG) },
                    modifier = Modifier.weight(1f)
                )

                val bagAvailable = displayConfig.showBag && !product.isLooseOnly && product.kgPerBag > BigDecimal.ONE
                RateUnitTile(
                    label = if (bagAvailable) "Bag · ${bagKg.stripTrailingZeros().toPlainString()} kg" else tr("Bag", "बोरी"),
                    priceText = if (bagAvailable) CurrencyUtils.formatInr(bagPrice) else null,
                    previousPriceText = if (bagAvailable && showPrevPrices && displayConfig.prevBagPrice != null && displayConfig.prevBagPrice.compareTo(bagPrice) != 0) {
                        "${CurrencyUtils.formatInr(displayConfig.prevBagPrice)} →"
                    } else null,
                    enabled = canEditRates,
                    onClick = { onTapPriceTile(QuickTileField.BAG) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RateUnitTile(
    label: String,
    priceText: String?,
    previousPriceText: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dashColor = KwBorderStrong
    val isOffered = priceText != null

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isOffered) KwRaised else Color.Transparent)
            .then(
                if (isOffered) {
                    Modifier.border(1.dp, KwGoldPillBorder, RoundedCornerShape(12.dp))
                } else {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = dashColor,
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            ),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                    }
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontSize = 12.sp,
                color = if (isOffered) FlatTextSecondary else KwTextMuted,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TabularNumsFeature
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = priceText ?: "—",
            style = TextStyle(
                fontSize = 16.5.sp,
                color = if (isOffered) KwGoldText else KwTextMuted,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TabularNumsFeature
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!previousPriceText.isNullOrBlank()) {
            Text(
                text = previousPriceText,
                style = TextStyle(
                    fontSize = 11.sp,
                    color = KwTextMuted,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TabularNumsFeature
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickTilePriceDialog(
    target: QuickTileEditTarget,
    onDismiss: () -> Unit,
    onOpenFullEdit: () -> Unit,
    onSavePrice: (BigDecimal) -> Unit
) {
    val fieldTitle = when (target.field) {
        QuickTileField.ONE_KG -> "1 kg"
        QuickTileField.FIVE_KG -> "5 kg"
        QuickTileField.BAG -> {
            val bagKg = if (target.product.kgPerBag > BigDecimal.ONE) target.product.kgPerBag else BigDecimal("50")
            "Bag · ${bagKg.stripTrailingZeros().toPlainString()} kg"
        }
    }
    val initialVal = remember(target) {
        when (target.field) {
            QuickTileField.ONE_KG -> target.product.effectiveLooseRatePerKg.stripTrailingZeros().toPlainString()
            QuickTileField.FIVE_KG -> (target.config.custom5KgPrice
                ?: target.product.effectiveLooseRatePerKg.multiply(BigDecimal(5)))
                .stripTrailingZeros().toPlainString()
            QuickTileField.BAG -> target.product.bagSellingPrice.stripTrailingZeros().toPlainString()
        }
    }
    var priceInput by remember(target) { mutableStateOf(initialVal) }
    val parsed = priceInput.replace(",", "").trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KwCard,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = target.product.feedName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tr("Edit", "बदलें")} $fieldTitle ${tr("rate", "भाव")}",
                    fontSize = 13.sp,
                    color = KwTextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactRateInputBox(
                    prefix = "₹",
                    value = priceInput,
                    onValueChange = { next ->
                        val cleaned = next.replace(",", "")
                        if (cleaned.isEmpty() || cleaned.matches(Regex("^\\d*\\.?\\d*$"))) {
                            priceInput = cleaned
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = onOpenFullEdit,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = tr("Edit all rates & stock settings…", "सभी भाव और स्टॉक सेटिंग बदलें…"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KwPrimary
                    )
                }
            }
        },
        confirmButton = {
            KwPrimaryButton(
                text = tr("Save rate", "भाव सेव करें"),
                enabled = parsed != null,
                onClick = { if (parsed != null) onSavePrice(parsed) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "रद्द करें"), color = KwTextSecondary)
            }
        }
    )
}

@Composable
private fun EditRateFullScreen(
    product: Product?,
    initialConfig: RateCardDisplayConfig,
    onBack: () -> Unit,
    onSave: (Product, RateCardDisplayConfig) -> Unit,
    onDelete: (() -> Unit)?
) {
    val isNew = product == null
    val targetId = product?.id ?: UUID.randomUUID().toString()

    var itemName by remember(product) { mutableStateOf(product?.feedName ?: "") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteSheet by remember { mutableStateOf(false) }

    val initial1Kg = remember(product) {
        product?.effectiveLooseRatePerKg?.stripTrailingZeros()?.toPlainString() ?: "27"
    }
    val initial5Kg = remember(product, initialConfig) {
        val five = initialConfig.custom5KgPrice
            ?: product?.effectiveLooseRatePerKg?.multiply(BigDecimal(5))
            ?: BigDecimal("135")
        five.stripTrailingZeros().toPlainString()
    }
    val initialBagKg = remember(product) {
        val kg = product?.kgPerBag ?: BigDecimal("50")
        if (kg <= BigDecimal.ONE) "50" else kg.stripTrailingZeros().toPlainString()
    }
    val initialBagPrice = remember(product) {
        if (product != null && !product.isLooseOnly && product.kgPerBag > BigDecimal.ONE) {
            product.bagSellingPrice.stripTrailingZeros().toPlainString()
        } else {
            val l = product?.effectiveLooseRatePerKg ?: BigDecimal("27")
            l.multiply(BigDecimal("50")).stripTrailingZeros().toPlainString()
        }
    }

    var show1Kg by remember(initialConfig) { mutableStateOf(initialConfig.show1Kg) }
    var show5Kg by remember(initialConfig) { mutableStateOf(initialConfig.show5Kg) }
    var showBag by remember(initialConfig) { mutableStateOf(initialConfig.showBag) }

    var price1KgInput by remember(product) { mutableStateOf(initial1Kg) }
    var price5KgInput by remember(product) { mutableStateOf(initial5Kg) }
    var bagWeightInput by remember(product) { mutableStateOf(initialBagKg) }
    var bagPriceInput by remember(product) { mutableStateOf(initialBagPrice) }

    var isInStock by remember(product) {
        mutableStateOf(product == null || product.currentStockKg > BigDecimal.ZERO)
    }

    val enabledCount = (if (show1Kg) 1 else 0) + (if (show5Kg) 1 else 0) + (if (showBag) 1 else 0)

    Scaffold(
        containerColor = FlatDarkBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Guidelines v2.1 §4 & §12: Save rate primary button in bottom bar; Delete lives ONLY in header ⋯ overflow menu
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FlatDarkBg)
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = KwBorder, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    KwPrimaryButton(
                        text = tr("Save rate", "भाव सेव करें"),
                        strongHaptic = true,
                        onClick = {
                            val cleanName = itemName.trim().ifBlank { product?.feedName ?: "Cattle Feed" }
                            val parsed1Kg = price1KgInput.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                                ?: product?.effectiveLooseRatePerKg
                                ?: BigDecimal("27")
                            val parsed5Kg = price5KgInput.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                                ?: parsed1Kg.multiply(BigDecimal(5))
                            val parsedBagKg = bagWeightInput.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ONE }
                                ?: BigDecimal("50")
                            val parsedBagPrice = bagPriceInput.replace(",", "").trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                                ?: parsed1Kg.multiply(parsedBagKg)

                            val sellingPricePerKg = if (showBag && parsedBagKg > BigDecimal.ONE) {
                                parsedBagPrice.divide(parsedBagKg, 4, RoundingMode.HALF_UP)
                            } else {
                                parsed1Kg
                            }

                            val updatedStockKg = if (isInStock) {
                                val existingStock = product?.currentStockKg ?: BigDecimal.ZERO
                                if (existingStock > BigDecimal.ZERO) existingStock else parsedBagKg.multiply(BigDecimal("10"))
                            } else {
                                BigDecimal.ZERO
                            }

                            val savedProduct = (product ?: Product(id = targetId, feedName = cleanName)).copy(
                                feedName = cleanName,
                                kgPerBag = if (showBag) parsedBagKg else BigDecimal.ONE,
                                sellingPricePerKg = sellingPricePerKg,
                                looseSellingPricePerKg = parsed1Kg,
                                isLooseOnly = !showBag,
                                currentStockKg = updatedStockKg,
                                updatedAt = System.currentTimeMillis()
                            )

                            val default5Kg = parsed1Kg.multiply(BigDecimal(5)).setScale(2, RoundingMode.HALF_UP)
                            val custom5Kg = if (parsed5Kg.setScale(2, RoundingMode.HALF_UP).compareTo(default5Kg) != 0) {
                                parsed5Kg.setScale(2, RoundingMode.HALF_UP)
                            } else null

                            onSave(
                                savedProduct,
                                initialConfig.copy(
                                    show1Kg = show1Kg,
                                    show5Kg = show5Kg,
                                    showBag = showBag,
                                    custom5KgPrice = custom5Kg
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_rate_btn_$targetId")
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FlatDarkBg)
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Header (§12): Back button, "Edit rate", item name subtitle, and ⋯ overflow menu for Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(14.dp),
                        color = FlatDarkCard,
                        border = BorderStroke(1.dp, FlatDarkBorder),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Back", "वापस"),
                                tint = FlatTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNew) tr("Add rate", "नया भाव जोड़ें") else tr("Edit rate", "भाव बदलें"),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = FlatTextPrimary
                        )
                        Text(
                            text = itemName.ifBlank { tr("New item", "नया सामान") },
                            fontSize = 13.5.sp,
                            color = FlatTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (onDelete != null) {
                    Box {
                        Surface(
                            onClick = { showOverflowMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            color = FlatDarkCard,
                            border = BorderStroke(1.dp, FlatDarkBorder),
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("edit_rate_overflow_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = tr("More options", "अन्य विकल्प"),
                                    tint = FlatTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = KwCard
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tr("Delete item", "आइटम हटाएं"),
                                        color = KwOverdue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = KwOverdue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteSheet = true
                                },
                                modifier = Modifier.testTag("delete_rate_item_btn")
                            )
                        }
                    }
                }
            }

            // Item name labeled field
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Item name", "सामान का नाम"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FlatTextSecondary
                )
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FlatTextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = KwRaised,
                        unfocusedContainerColor = KwRaised,
                        focusedBorderColor = KwPrimary,
                        unfocusedBorderColor = FlatDarkBorder,
                        focusedTextColor = FlatTextPrimary,
                        unfocusedTextColor = FlatTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("edit_rate_item_name_input")
                )
            }

            // ONE card for "Rates shown to customers" with 3 rows (1 kg, 5 kg, Bag) — Guidelines v2.1 §12
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("Rates shown to customers", "ग्राहकों को दिखाए जाने वाले भाव"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FlatTextSecondary
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FlatDarkCard,
                    border = BorderStroke(1.dp, FlatDarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Row 1: 1 kg
                        val canToggle1Kg = !show1Kg || enabledCount > 1
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canToggle1Kg) { show1Kg = !show1Kg }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "1 kg",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (show1Kg) {
                                        CompactRateInputBox(
                                            prefix = "₹",
                                            value = price1KgInput,
                                            onValueChange = { next ->
                                                if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                    price1KgInput = next
                                                    val dec = next.toBigDecimalOrNull()
                                                    if (dec != null) {
                                                        price5KgInput = dec.multiply(BigDecimal(5)).stripTrailingZeros().toPlainString()
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .width(116.dp)
                                                .testTag("loose_rate_input_$targetId")
                                        )
                                    }
                                    KwSwitch(
                                        checked = show1Kg,
                                        enabled = canToggle1Kg,
                                        onCheckedChange = { if (it || enabledCount > 1) show1Kg = it },
                                        contentDescriptionText = "1 kg rate"
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = KwBorder, thickness = 1.dp)

                        // Row 2: 5 kg
                        val canToggle5Kg = !show5Kg || enabledCount > 1
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canToggle5Kg) { show5Kg = !show5Kg }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "5 kg",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (show5Kg) {
                                        CompactRateInputBox(
                                            prefix = "₹",
                                            value = price5KgInput,
                                            onValueChange = { next ->
                                                if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                    price5KgInput = next
                                                }
                                            },
                                            modifier = Modifier
                                                .width(116.dp)
                                                .testTag("five_kg_rate_input_$targetId")
                                        )
                                    }
                                    KwSwitch(
                                        checked = show5Kg,
                                        enabled = canToggle5Kg,
                                        onCheckedChange = { if (it || enabledCount > 1) show5Kg = it },
                                        contentDescriptionText = "5 kg rate"
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = KwBorder, thickness = 1.dp)

                        // Row 3: Bag (kg + ₹ price + switch)
                        val canToggleBag = !showBag || enabledCount > 1
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canToggleBag) { showBag = !showBag }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("Bag", "बोरी"),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FlatTextPrimary
                                )
                                KwSwitch(
                                    checked = showBag,
                                    enabled = canToggleBag,
                                    onCheckedChange = { if (it || enabledCount > 1) showBag = it },
                                    contentDescriptionText = "Bag rate"
                                )
                            }

                            if (showBag) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CompactRateInputBox(
                                        suffix = "kg",
                                        value = bagWeightInput,
                                        onValueChange = { next ->
                                            if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                bagWeightInput = next
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("bag_weight_input_$targetId")
                                    )

                                    CompactRateInputBox(
                                        prefix = "₹",
                                        value = bagPriceInput,
                                        onValueChange = { next ->
                                            val cleaned = next.replace(",", "")
                                            if (cleaned.isEmpty() || cleaned.matches(Regex("^\\d*\\.?\\d*$"))) {
                                                bagPriceInput = cleaned
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .testTag("bag_rate_input_$targetId")
                                    )
                                }
                            }
                        }
                    }
                }

                // Quiet helper line directly under the card (§12)
                Text(
                    text = tr(
                        "At least one rate must stay on.",
                        "कम से कम एक भाव चालू रहना चाहिए।"
                    ),
                    fontSize = 12.5.sp,
                    color = KwTextMuted,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
            }

            // In stock switch card (§9 & §12): whole row tappable, helper text about Out of stock tag
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FlatDarkCard,
                border = BorderStroke(1.dp, FlatDarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                KwSwitchRow(
                    title = tr("In stock", "स्टॉक में उपलब्ध"),
                    subtitle = tr(
                        "Customers see an Out of stock tag when off.",
                        "बंद करने पर ग्राहकों को स्टॉक ख़त्म टैग दिखेगा।"
                    ),
                    checked = isInStock,
                    onCheckedChange = { isInStock = it }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDeleteSheet && onDelete != null && product != null) {
        val dateStr = remember(product.updatedAt) {
            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(product.updatedAt))
        }
        val priceDetail = if (!product.isLooseOnly && product.kgPerBag > BigDecimal.ONE) {
            "${CurrencyUtils.formatInr(product.bagSellingPrice)} / bag · ${tr("Updated", "अपडेट")} $dateStr"
        } else {
            "${CurrencyUtils.formatInr(product.effectiveLooseRatePerKg)} / kg · ${tr("Updated", "अपडेट")} $dateStr"
        }
        KwDeleteConfirmSheet(
            title = tr("Delete item?", "आइटम हटाएं?"),
            targetName = product.feedName,
            detailLine = priceDetail,
            confirmLabel = tr("Delete item", "आइटम हटाएं"),
            onDismiss = { showDeleteSheet = false },
            onConfirmDelete = {
                showDeleteSheet = false
                onDelete()
            }
        )
    }
}

@Composable
private fun CompactRateInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    suffix: String? = null
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(KwRaised)
            .border(1.dp, KwBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (prefix != null) {
                Text(
                    text = prefix,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = KwText,
                    fontFeatureSettings = TabularNumsFeature
                ),
                cursorBrush = SolidColor(KwPrimary),
                modifier = Modifier.weight(1f, fill = false)
            )
            if (suffix != null) {
                Text(
                    text = suffix,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KwTextSecondary
                )
            }
        }
    }
}
