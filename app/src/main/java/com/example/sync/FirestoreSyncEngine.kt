package com.example.sync

import android.content.Context
import android.util.Log
import com.example.PashuAaharApp
import com.example.R
import com.example.data.AppDatabase
import com.example.model.Customer
import com.example.model.PaymentEntry
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.Role
import com.example.model.SaleEntry
import com.example.model.SyncStatus
import com.example.model.User
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.example.ui.auth.AdminFreshLoginLogic
import com.example.ui.auth.AdminShopLookupOutcome
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.Date

fun DocumentSnapshot.safeString(field: String, default: String = ""): String {
    return try {
        when (val raw = get(field)) {
            null -> default
            is String -> raw
            is Number -> raw.toString()
            is Boolean -> raw.toString()
            else -> raw.toString()
        }
    } catch (_: Throwable) {
        default
    }
}

fun DocumentSnapshot.safeNullableString(field: String): String? {
    return try {
        when (val raw = get(field)) {
            null -> null
            is String -> raw
            is Number -> raw.toString()
            is Boolean -> raw.toString()
            else -> raw.toString()
        }
    } catch (_: Throwable) {
        null
    }
}

fun DocumentSnapshot.safeLong(field: String, default: Long? = null): Long? {
    return try {
        when (val raw = get(field)) {
            null -> default
            is Number -> raw.toLong()
            is Timestamp -> raw.toDate().time
            is Date -> raw.time
            is String -> raw.trim().toLongOrNull() ?: default
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
}

fun DocumentSnapshot.safeDouble(field: String, default: Double = 0.0): Double {
    return try {
        when (val raw = get(field)) {
            null -> default
            is Number -> {
                val d = raw.toDouble()
                if (d.isNaN() || d.isInfinite()) default else d
            }
            is String -> {
                val d = raw.trim().toDoubleOrNull() ?: default
                if (d.isNaN() || d.isInfinite()) default else d
            }
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
}

fun DocumentSnapshot.safeBoolean(field: String, default: Boolean = false): Boolean {
    return try {
        when (val raw = get(field)) {
            null -> default
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> raw.trim().equals("true", ignoreCase = true) || raw.trim() == "1"
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
}

sealed class FirestoreSyncState {
    object Idle : FirestoreSyncState()
    object Syncing : FirestoreSyncState()
    data class Success(val count: Int, val timestamp: Long = System.currentTimeMillis()) : FirestoreSyncState()
    data class Error(val message: String) : FirestoreSyncState()
    object Unauthenticated : FirestoreSyncState()
}

sealed class ShopCloudDeleteResult {
    data class Success(
        val deletedCount: Int,
        val auditLogsSkippedDueToRules: Boolean = false
    ) : ShopCloudDeleteResult()

    data class Error(val message: String) : ShopCloudDeleteResult()
}

class FirestoreSyncEngine(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e ->
            Log.e(TAG, "Unhandled exception in FirestoreSyncEngine scope", e)
        }
    )
) {
    private val db: FirebaseFirestore?
        get() = try {
            val dbId = context.getString(R.string.firestore_database_id).trim()
            if (dbId.isBlank() || dbId == "(default)") {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(dbId)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseApp not initialized yet: ${e.message}")
            null
        }

    private val localDb by lazy { AppDatabase.getInstance(context) }
    private val auth: FirebaseAuth?
        get() = try {
            Firebase.auth
        } catch (e: Throwable) {
            null
        }

    private val _syncState = MutableStateFlow<FirestoreSyncState>(FirestoreSyncState.Idle)
    val syncState: StateFlow<FirestoreSyncState> = _syncState.asStateFlow()

    private var profileListener: ListenerRegistration? = null
    private var customerListener: ListenerRegistration? = null
    private var productListener: ListenerRegistration? = null
    private var transactionListener: ListenerRegistration? = null
    private var staffListener: ListenerRegistration? = null
    private val syncMutex = kotlinx.coroutines.sync.Mutex()
    private var activeListenerUserId: String? = null
    @Volatile
    private var pendingSyncRequested: Boolean = false
    @Volatile
    private var lastFullPullStoreUid: String? = null
    @Volatile
    private var lastFullPullEpochMs: Long = 0L
    @Volatile
    private var isReconnectingListeners: Boolean = false
    @Volatile
    private var isDeletingShop: Boolean = false

    companion object {
        private const val TAG = "KhataWiseFirestoreSync"
        private const val INCREMENTAL_PULL_WINDOW_MS = 5 * 60 * 1000L
        private const val RECENT_TX_WINDOW_MS = 90L * 24L * 60L * 60L * 1000L // 90 days window for realtime listener (P-6)
    }

    private fun scheduleListenerReconnect(userId: String) {
        if (userId.isBlank() || isReconnectingListeners || isDeletingShop) return
        isReconnectingListeners = true
        scope.launch {
            try {
                kotlinx.coroutines.delay(5_000L)
                if (!isDeletingShop && auth?.currentUser != null && activeListenerUserId == userId) {
                    activeListenerUserId = null
                    startRealtimeListeners(userId)
                }
            } catch (_: Throwable) {
            } finally {
                isReconnectingListeners = false
            }
        }
    }

    init {
        try {
            auth?.addAuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                if (user != null) {
                    scope.launch {
                        try {
                            if (isDeletingShop) {
                                return@launch
                            }
                            val currentSettings = localDb.settingsDao().getSettings()
                            // Do NOT auto-start sync or push a placeholder shop doc during fresh login
                            // before the admin has chosen an existing shop or registered a new shop.
                            if (currentSettings?.activeUserId.isNullOrBlank()) {
                                return@launch
                            }
                            val storeOwnerId = if (!currentSettings?.storeAdminUid.isNullOrBlank()) {
                                currentSettings!!.storeAdminUid
                            } else {
                                user.uid
                            }
                            startRealtimeListeners(storeOwnerId)
                            syncNow()
                        } catch (e: Throwable) {
                            Log.w(TAG, "Auth state listener sync error: ${e.message}", e)
                        }
                    }
                } else {
                    stopAndResetSyncState()
                    _syncState.value = FirestoreSyncState.Unauthenticated
                }
            }
        } catch (_: Throwable) {}
    }

    fun startRealtimeListeners(userId: String) {
        if (userId.isBlank() || isDeletingShop) return
        if (activeListenerUserId == userId && profileListener != null) return
        stopRealtimeListeners()
        activeListenerUserId = userId
        val firestore = db ?: return

        try {
            // 1. Realtime listener for Store Profile
            profileListener = firestore.collection("users").document(userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Profile listener error: ${error.message}")
                        scheduleListenerReconnect(userId)
                        return@addSnapshotListener
                    }
                    if (isDeletingShop || activeListenerUserId != userId) return@addSnapshotListener
                    if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    scope.launch {
                        if (isDeletingShop || activeListenerUserId != userId) return@launch
                        try {
                            val shopName = snapshot.safeString("shopName").ifBlank { snapshot.safeString("storeName") }
                            val shopAddress = snapshot.safeString("shopAddress")
                            val shopPhone = snapshot.safeString("shopPhone").ifBlank { snapshot.safeString("phone") }
                            val shopGstin = snapshot.safeString("shopGstin")
                            val shopUpiId = snapshot.safeString("shopUpiId")
                            val upiAccountsJson = snapshot.safeString("upiAccountsJson")
                            val watch = snapshot.safeDouble("watchThreshold", 2000.0)
                            val critical = snapshot.safeDouble("criticalThreshold", 5000.0)
                            val remoteNextBill = snapshot.safeLong("nextBillNumber")?.toInt()

                            val hasAddress = snapshot.contains("shopAddress")
                            val hasPhone = snapshot.contains("shopPhone") || snapshot.contains("phone")
                            val hasGstin = snapshot.contains("shopGstin")
                            val hasUpiId = snapshot.contains("shopUpiId")
                            val hasUpiAccounts = snapshot.contains("upiAccountsJson")

                            localDb.settingsDao().ensureDefaultSettings()
                            val current = localDb.settingsDao().getSettings()
                            if (current != null) {
                                val resolvedUpiId = if (hasUpiId) shopUpiId else current.shopUpiId
                                localDb.settingsDao().updateStoreProfileFields(
                                    shopName = if (shopName.isNotBlank()) shopName else current.shopName,
                                    shopAddress = if (hasAddress) shopAddress else current.shopAddress,
                                    shopPhone = if (hasPhone) shopPhone else current.shopPhone,
                                    shopGstin = if (hasGstin) shopGstin else current.shopGstin,
                                    shopUpiId = resolvedUpiId,
                                    watchThreshold = if (watch > 0) BigDecimal.valueOf(watch) else current.watchThreshold,
                                    criticalThreshold = if (critical > 0) BigDecimal.valueOf(critical) else current.criticalThreshold
                                )
                                if (hasUpiAccounts && upiAccountsJson != current.upiAccountsJson) {
                                    localDb.settingsDao().updateUpiAccountsFields(
                                        upiAccountsJson = upiAccountsJson,
                                        primaryUpiId = resolvedUpiId
                                    )
                                }
                                if (remoteNextBill != null && remoteNextBill > current.nextBillNumber) {
                                    localDb.settingsDao().updateNextBillNumber(remoteNextBill)
                                }
                            }
                        } catch (e: Throwable) {
                            Log.w(TAG, "Error applying store profile update", e)
                        }
                    }
                }

            // 2. Realtime listener for Remote Customers
            customerListener = firestore.collection("users").document(userId).collection("customers")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.w(TAG, "Customer listener error: ${error.message}")
                        scheduleListenerReconnect(userId)
                        return@addSnapshotListener
                    }
                    if (isDeletingShop || activeListenerUserId != userId) return@addSnapshotListener
                    if (snapshots == null || snapshots.isEmpty) return@addSnapshotListener
                    scope.launch {
                        if (isDeletingShop || activeListenerUserId != userId) return@launch
                        try {
                            for (change in snapshots.documentChanges) {
                                val doc = change.document
                                try {
                                    val id = doc.id
                                    // F-5: Handle hard-deleted remote documents when local record is SYNCED
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        val existing = localDb.customerDao().getCustomerById(id)
                                        if (existing != null && existing.syncStatus == SyncStatus.SYNCED) {
                                            localDb.customerDao().updateCustomer(
                                                existing.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED)
                                            )
                                        }
                                        continue
                                    }
                                    val name = doc.safeString("name")
                                    if (name.isBlank()) continue
                                    val fatherName = doc.safeString("fatherName")
                                    val phone = doc.safeString("phone")
                                    val phonesJson = doc.safeString("phonesJson")
                                    val village = doc.safeString("village")
                                    val totalUdhariNum = if (doc.contains("totalUdhari")) {
                                        doc.safeDouble("totalUdhari", 0.0)
                                    } else {
                                        doc.safeDouble("currentBalance", 0.0)
                                    }
                                    // C-8: Default missing creditLimit to 0.0 ("no limit") instead of 10000.0
                                    val creditLimitNum = doc.safeDouble("creditLimit", 0.0)
                                    val promiseDate = doc.safeLong("promiseDate")
                                    val createdBy = doc.safeString("createdByUserId")
                                    val createdAt = doc.safeLong("createdAt") ?: System.currentTimeMillis()
                                    val isDeleted = doc.safeBoolean("isDeleted", false)
                                    val updatedAt = doc.safeLong("updatedAt") ?: System.currentTimeMillis()

                                    val existing = localDb.customerDao().getCustomerById(id)
                                    if (existing == null) {
                                        val newCustomer = Customer(
                                            id = id,
                                            name = name,
                                            fatherName = fatherName,
                                            phone = phone,
                                            phonesJson = phonesJson,
                                            village = village,
                                            totalUdhari = BigDecimal.valueOf(totalUdhariNum),
                                            creditLimit = BigDecimal.valueOf(creditLimitNum),
                                            promiseDate = if (promiseDate != null && promiseDate > 0) promiseDate else null,
                                            createdByUserId = createdBy,
                                            createdAt = createdAt,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                        localDb.customerDao().insertCustomer(newCustomer)
                                    } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                        val updated = existing.copy(
                                            name = name,
                                            fatherName = if (doc.contains("fatherName")) fatherName else existing.fatherName,
                                            phone = phone,
                                            phonesJson = if (doc.contains("phonesJson")) phonesJson else existing.phonesJson,
                                            village = village,
                                            totalUdhari = BigDecimal.valueOf(totalUdhariNum),
                                            creditLimit = BigDecimal.valueOf(creditLimitNum),
                                            promiseDate = if (doc.contains("promiseDate")) {
                                                if (promiseDate != null && promiseDate > 0L) promiseDate else null
                                            } else {
                                                existing.promiseDate
                                            },
                                            createdByUserId = if (createdBy.isNotBlank()) createdBy else existing.createdByUserId,
                                            createdAt = createdAt,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                        localDb.customerDao().updateCustomer(updated)
                                    }
                                } catch (docErr: Throwable) {
                                    Log.w(TAG, "Skipping malformed customer doc ${doc.id}: ${docErr.message}")
                                }
                            }
                        } catch (e: Throwable) {
                            Log.w(TAG, "Customer listener error", e)
                        }
                    }
                }

            // 3. Realtime listener for Remote Inventory / Products
            productListener = firestore.collection("users").document(userId).collection("inventory")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.w(TAG, "Product listener error: ${error.message}")
                        scheduleListenerReconnect(userId)
                        return@addSnapshotListener
                    }
                    if (isDeletingShop || activeListenerUserId != userId) return@addSnapshotListener
                    if (snapshots == null || snapshots.isEmpty) return@addSnapshotListener
                    scope.launch {
                        if (isDeletingShop || activeListenerUserId != userId) return@launch
                        try {
                            for (change in snapshots.documentChanges) {
                                val doc = change.document
                                try {
                                    val id = doc.id
                                    // F-5: Handle hard-deleted remote documents when local record is SYNCED
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        val existing = localDb.productDao().getProductById(id)
                                        if (existing != null && existing.syncStatus == SyncStatus.SYNCED) {
                                            localDb.productDao().updateProduct(
                                                existing.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED)
                                            )
                                        }
                                        continue
                                    }
                                    val feedName = doc.safeString("name").ifBlank { doc.safeString("feedName") }
                                    if (feedName.isBlank()) continue
                                    val baseUnit = doc.safeString("baseUnit", "kg").ifBlank { "kg" }
                                    val isLooseOnly = doc.safeBoolean("isLooseOnly", false)
                                    val rawKgPerBagNum = doc.safeDouble("kgPerBag", if (isLooseOnly) 1.0 else 50.0)
                                    val safeKgPerBagNum = if (rawKgPerBagNum > 0.0) rawKgPerBagNum else if (isLooseOnly) 1.0 else 50.0
                                    val currentStockKgNum = if (doc.contains("currentStockKg")) {
                                        doc.safeDouble("currentStockKg", 0.0)
                                    } else {
                                        doc.safeDouble("stockBags", 0.0) * safeKgPerBagNum + doc.safeDouble("stockLooseKg", 0.0)
                                    }
                                    val sellingPrice = if (doc.contains("sellingPricePerKg")) {
                                        doc.safeDouble("sellingPricePerKg", 0.0)
                                    } else {
                                        doc.safeDouble("salePricePerKg", 0.0)
                                    }
                                    val loosePrice = doc.safeDouble("looseSellingPricePerKg", 0.0)
                                    val avgCost = doc.safeDouble("averagePurchaseCostPerKg", 0.0)
                                    val isDeleted = doc.safeBoolean("isDeleted", false)
                                    val createdAt = doc.safeLong("createdAt") ?: System.currentTimeMillis()
                                    val updatedAt = doc.safeLong("updatedAt") ?: System.currentTimeMillis()

                                    val existing = localDb.productDao().getProductById(id)
                                    if (existing == null) {
                                        val newProd = Product(
                                            id = id,
                                            feedName = feedName,
                                            baseUnit = baseUnit,
                                            kgPerBag = BigDecimal.valueOf(safeKgPerBagNum),
                                            currentStockKg = BigDecimal.valueOf(currentStockKgNum),
                                            averagePurchaseCostPerKg = BigDecimal.valueOf(avgCost),
                                            sellingPricePerKg = BigDecimal.valueOf(sellingPrice),
                                            looseSellingPricePerKg = BigDecimal.valueOf(loosePrice),
                                            isLooseOnly = isLooseOnly,
                                            createdAt = createdAt,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                        localDb.productDao().insertProduct(newProd)
                                    } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                        val updated = existing.copy(
                                            feedName = feedName,
                                            baseUnit = baseUnit,
                                            kgPerBag = BigDecimal.valueOf(safeKgPerBagNum),
                                            currentStockKg = BigDecimal.valueOf(currentStockKgNum),
                                            averagePurchaseCostPerKg = BigDecimal.valueOf(avgCost),
                                            sellingPricePerKg = BigDecimal.valueOf(sellingPrice),
                                            looseSellingPricePerKg = BigDecimal.valueOf(loosePrice),
                                            isLooseOnly = isLooseOnly,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                        localDb.productDao().updateProduct(updated)
                                    }
                                } catch (docErr: Throwable) {
                                    Log.w(TAG, "Skipping malformed inventory doc ${doc.id}: ${docErr.message}")
                                }
                            }
                        } catch (e: Throwable) {
                            Log.w(TAG, "Product listener error", e)
                        }
                    }
                }

            // 4. Realtime listener for Remote Transactions (Sales and Payments, windowed to recent 90 days for P-6)
            val txCutoffMs = System.currentTimeMillis() - RECENT_TX_WINDOW_MS
            transactionListener = firestore.collection("users").document(userId).collection("transactions")
                .whereGreaterThanOrEqualTo("date", txCutoffMs)
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.w(TAG, "Transaction listener error: ${error.message}")
                        scheduleListenerReconnect(userId)
                        return@addSnapshotListener
                    }
                    if (isDeletingShop || activeListenerUserId != userId) return@addSnapshotListener
                    if (snapshots == null || snapshots.isEmpty) return@addSnapshotListener
                    scope.launch {
                        if (isDeletingShop || activeListenerUserId != userId) return@launch
                        try {
                            val affectedCustomerIds = mutableSetOf<String>()
                            for (change in snapshots.documentChanges) {
                                val doc = change.document
                                try {
                                    val id = doc.id
                                    val type = doc.safeString("type")
                                    val customerId = doc.safeString("customerId")
                                    // F-5: Handle hard-deleted remote transactions when local record is SYNCED
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        if (type == "SALE_CREDIT") {
                                            val existingSale = localDb.saleDao().getSaleByIdIncludingDeleted(id)
                                            if (existingSale != null && existingSale.syncStatus == SyncStatus.SYNCED && !existingSale.isDeleted) {
                                                localDb.saleDao().insertSale(
                                                    existingSale.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED)
                                                )
                                                if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                                if (existingSale.payerCustomerId.isNotBlank()) {
                                                    affectedCustomerIds.add(existingSale.payerCustomerId)
                                                }
                                            }
                                        } else if (type == "PAYMENT_RECEIVED") {
                                            val existingPay = localDb.paymentDao().getPaymentById(id)
                                            if (existingPay != null && existingPay.syncStatus == SyncStatus.SYNCED && !existingPay.isDeleted) {
                                                localDb.paymentDao().insertPayment(
                                                    existingPay.copy(isDeleted = true, syncStatus = SyncStatus.SYNCED)
                                                )
                                                if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                            }
                                        }
                                        continue
                                    }
                                    val date = doc.safeLong("date") ?: (doc.safeLong("timestamp") ?: System.currentTimeMillis())
                                    val isDeleted = doc.safeBoolean("isDeleted", false)
                                    val createdAt = doc.safeLong("createdAt") ?: date
                                    val updatedAt = doc.safeLong("updatedAt") ?: date

                                    if (type == "SALE_CREDIT") {
                                        val productId = doc.safeString("productId")
                                        val quantityKg = BigDecimal.valueOf(doc.safeDouble("quantityKg", 0.0))
                                        val pricePerKgAtSale = BigDecimal.valueOf(doc.safeDouble("pricePerKgAtSale", 0.0))
                                        val costPerKgAtSale = BigDecimal.valueOf(doc.safeDouble("costPerKgAtSale", 0.0))
                                        val totalSalePrice = BigDecimal.valueOf(
                                            if (doc.contains("totalSalePrice")) doc.safeDouble("totalSalePrice", 0.0)
                                            else doc.safeDouble("amount", 0.0)
                                        )
                                        val paidAmount = BigDecimal.valueOf(doc.safeDouble("paidAmount", 0.0))
                                        val udhariAmount = BigDecimal.valueOf(doc.safeDouble("udhariAmount", 0.0))
                                        val paymentStatus = try {
                                            PaymentStatus.valueOf(doc.safeString("paymentStatus", "UNPAID"))
                                        } catch (_: Throwable) {
                                            PaymentStatus.UNPAID
                                        }
                                        val soldByUserId = doc.safeString("soldByUserId")
                                        val returnedKg = BigDecimal.valueOf(doc.safeDouble("returnedKg", 0.0))
                                        val billStatus = doc.safeString("billStatus", "ACTIVE").ifBlank { "ACTIVE" }
                                        val billNumber = doc.safeString("billNumber")
                                        val paymentMode = doc.safeString("paymentMode", "CASH").ifBlank { "CASH" }
                                        val payerCustomerId = doc.safeString("payerCustomerId")
                                        val payerAmount = BigDecimal.valueOf(doc.safeDouble("payerAmount", 0.0))

                                        // F-2: Check including soft-deleted sales so locally deleted sales are never resurrected
                                        val existing = localDb.saleDao().getSaleByIdIncludingDeleted(id)
                                        if (existing == null) {
                                            localDb.saleDao().insertSale(
                                                SaleEntry(
                                                    id = id,
                                                    date = date,
                                                    customerId = customerId,
                                                    productId = productId,
                                                    quantityKg = quantityKg,
                                                    pricePerKgAtSale = pricePerKgAtSale,
                                                    costPerKgAtSale = costPerKgAtSale,
                                                    totalSalePrice = totalSalePrice,
                                                    paidAmount = paidAmount,
                                                    udhariAmount = udhariAmount,
                                                    paymentStatus = paymentStatus,
                                                    soldByUserId = soldByUserId,
                                                    returnedKg = returnedKg,
                                                    billStatus = billStatus,
                                                    billNumber = billNumber,
                                                    paymentMode = paymentMode,
                                                    payerCustomerId = payerCustomerId,
                                                    payerAmount = payerAmount,
                                                    createdAt = createdAt,
                                                    updatedAt = updatedAt,
                                                    isDeleted = isDeleted,
                                                    syncStatus = SyncStatus.SYNCED
                                                )
                                            )
                                            if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                            if (payerCustomerId.isNotBlank()) affectedCustomerIds.add(payerCustomerId)
                                        } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                            localDb.saleDao().insertSale(
                                                existing.copy(
                                                    date = date,
                                                    customerId = customerId,
                                                    productId = productId,
                                                    quantityKg = quantityKg,
                                                    pricePerKgAtSale = pricePerKgAtSale,
                                                    costPerKgAtSale = costPerKgAtSale,
                                                    totalSalePrice = totalSalePrice,
                                                    paidAmount = paidAmount,
                                                    udhariAmount = udhariAmount,
                                                    paymentStatus = paymentStatus,
                                                    soldByUserId = soldByUserId,
                                                    returnedKg = returnedKg,
                                                    billStatus = billStatus,
                                                    billNumber = billNumber.ifBlank { existing.billNumber },
                                                    paymentMode = paymentMode,
                                                    payerCustomerId = payerCustomerId,
                                                    payerAmount = payerAmount,
                                                    updatedAt = updatedAt,
                                                    isDeleted = isDeleted,
                                                    syncStatus = SyncStatus.SYNCED
                                                )
                                            )
                                            if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                            if (payerCustomerId.isNotBlank()) affectedCustomerIds.add(payerCustomerId)
                                            if (existing.payerCustomerId.isNotBlank()) affectedCustomerIds.add(existing.payerCustomerId)
                                        }
                                    } else if (type == "PAYMENT_RECEIVED") {
                                        val amount = BigDecimal.valueOf(doc.safeDouble("amount", 0.0))
                                        val linkedSaleId = doc.safeNullableString("linkedSaleId")
                                        val note = doc.safeString("note").ifBlank { doc.safeString("description") }
                                        val collectedByUserId = doc.safeString("collectedByUserId")
                                        val paymentMode = doc.safeString("paymentMode", "CASH").ifBlank { "CASH" }

                                        val existing = localDb.paymentDao().getPaymentById(id)
                                        if (existing == null) {
                                            localDb.paymentDao().insertPayment(
                                                PaymentEntry(
                                                    id = id,
                                                    date = date,
                                                    customerId = customerId,
                                                    amount = amount,
                                                    linkedSaleId = linkedSaleId,
                                                    note = note,
                                                    collectedByUserId = collectedByUserId,
                                                    paymentMode = paymentMode,
                                                    createdAt = createdAt,
                                                    updatedAt = updatedAt,
                                                    isDeleted = isDeleted,
                                                    syncStatus = SyncStatus.SYNCED
                                                )
                                            )
                                            if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                        } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                            localDb.paymentDao().insertPayment(
                                                existing.copy(
                                                    date = date,
                                                    customerId = customerId,
                                                    amount = amount,
                                                    linkedSaleId = linkedSaleId,
                                                    note = note,
                                                    collectedByUserId = collectedByUserId,
                                                    paymentMode = paymentMode,
                                                    updatedAt = updatedAt,
                                                    isDeleted = isDeleted,
                                                    syncStatus = SyncStatus.SYNCED
                                                )
                                            )
                                            if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                        }
                                    }
                                } catch (docErr: Throwable) {
                                    Log.w(TAG, "Skipping malformed transaction doc ${doc.id}: ${docErr.message}")
                                }
                            }
                            for (cid in affectedCustomerIds) {
                                try {
                                    PashuAaharApp.instance.repository.recalculateCustomerUdhari(cid, markPending = false)
                                } catch (_: Throwable) {}
                            }
                            reconcileNextBillNumberFromLocalSales()
                        } catch (e: Throwable) {
                            Log.w(TAG, "Transaction listener error", e)
                        }
                    }
                }

            // 5. Realtime listener for Remote Staff Roster & Roles
            staffListener = firestore.collection("users").document(userId).collection("staff")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.w(TAG, "Staff listener error: ${error.message}")
                        scheduleListenerReconnect(userId)
                        return@addSnapshotListener
                    }
                    if (isDeletingShop || activeListenerUserId != userId) return@addSnapshotListener
                    if (snapshots == null) return@addSnapshotListener
                    scope.launch {
                        if (isDeletingShop || activeListenerUserId != userId) return@launch
                        try {
                            val currentSettings = localDb.settingsDao().getSettings()
                            val activeUserId = currentSettings?.activeUserId
                            val pairedStoreAdminUid = currentSettings?.storeAdminUid?.trim().orEmpty()
                            val storeAdminUid = pairedStoreAdminUid.ifBlank { userId }
                            val activeUser = if (activeUserId != null) localDb.userDao().getUserById(activeUserId) else null

                            val isStaffDevice = pairedStoreAdminUid.isNotEmpty() &&
                                activeUserId != null &&
                                activeUserId != pairedStoreAdminUid &&
                                activeUser?.role != Role.ADMINISTRATOR

                            if (isStaffDevice && !snapshots.metadata.isFromCache) {
                                val activeStaffDoc = snapshots.documents.firstOrNull {
                                    (it.safeString("staffUid") == activeUserId || it.id == activeUserId)
                                }
                                val isStillWaitingInitialApproval = activeStaffDoc != null &&
                                    activeStaffDoc.safeBoolean("isActive", true) &&
                                    !activeStaffDoc.safeBoolean("isApproved", false) &&
                                    activeStaffDoc.safeString("status", "PENDING") == "PENDING"
                                val isApprovedAndActive = activeStaffDoc != null &&
                                    activeStaffDoc.safeBoolean("isActive", true) &&
                                    (activeStaffDoc.safeBoolean("isApproved", false) ||
                                        activeStaffDoc.safeString("status", "PENDING") == "APPROVED")
                                // F-8: Do not wipe unsynced local data or sign out while waiting for initial approval
                                if (!isApprovedAndActive && !isStillWaitingInitialApproval) {
                                    val hasUnsyncedWork = localDb.saleDao().getUnsyncedSales().isNotEmpty() ||
                                        localDb.paymentDao().getUnsyncedPayments().isNotEmpty()
                                    if (hasUnsyncedWork) {
                                        Log.w(TAG, "Active staff $activeUserId was revoked, locking session while preserving unsynced local records.")
                                        localDb.settingsDao().updateActiveUserId(null)
                                    } else {
                                        Log.w(TAG, "Active staff $activeUserId was revoked or removed by Admin. Signing out.")
                                        PashuAaharApp.instance.repository.clearAllLocalDataAndSignOut()
                                    }
                                    return@launch
                                }
                            }

                            val remoteStaffIds = mutableSetOf<String>()
                            for (doc in snapshots.documents) {
                                try {
                                    val staffUid = doc.safeString("staffUid").ifBlank { doc.id }
                                    remoteStaffIds.add(staffUid)
                                    val isOwnerDoc = staffUid == storeAdminUid
                                    val existing = localDb.userDao().getUserById(staffUid)
                                    val isApproved = isOwnerDoc ||
                                        doc.safeBoolean("isApproved", false) ||
                                        doc.safeString("status", "PENDING") == "APPROVED"
                                    if (!isApproved) continue

                                    val name = doc.safeString("name", "Staff").ifBlank { "Staff" }
                                    val email = doc.safeString("email").ifBlank { doc.safeString("claimedByEmail") }
                                    val phone = doc.safeString("phone")
                                    val deviceInfo = doc.safeString("deviceInfo")
                                    val lastActiveAt = doc.safeLong("lastActiveAt") ?: System.currentTimeMillis()
                                    val parsedRole = try {
                                        Role.valueOf(doc.safeString("role", "STAFF"))
                                    } catch (_: Throwable) {
                                        Role.STAFF
                                    }
                                    val role = if (isOwnerDoc) Role.ADMINISTRATOR else parsedRole
                                    val isActive = if (isOwnerDoc) true else doc.safeBoolean("isActive", true)
                                    val updatedAt = doc.safeLong("updatedAt") ?: System.currentTimeMillis()

                                    if (existing == null) {
                                        localDb.userDao().insertUser(
                                            User(
                                                id = staffUid,
                                                name = name,
                                                role = role,
                                                email = email,
                                                phone = phone,
                                                deviceInfo = deviceInfo,
                                                lastActiveAt = lastActiveAt,
                                                pinHash = "",
                                                isActive = isActive,
                                                isDeleted = !isActive,
                                                createdAt = updatedAt,
                                                updatedAt = updatedAt,
                                                syncStatus = SyncStatus.SYNCED
                                            )
                                        )
                                    } else {
                                        val effectiveRole = if (existing.role == Role.ADMINISTRATOR && isOwnerDoc) {
                                            Role.ADMINISTRATOR
                                        } else {
                                            role
                                        }
                                        localDb.userDao().updateUser(
                                            existing.copy(
                                                name = name,
                                                role = effectiveRole,
                                                email = if (email.isNotBlank()) email else existing.email,
                                                phone = if (phone.isNotBlank()) phone else existing.phone,
                                                deviceInfo = if (deviceInfo.isNotBlank()) deviceInfo else existing.deviceInfo,
                                                lastActiveAt = maxOf(lastActiveAt, existing.lastActiveAt),
                                                isActive = isActive,
                                                isDeleted = !isActive,
                                                updatedAt = maxOf(updatedAt, existing.updatedAt),
                                                syncStatus = SyncStatus.SYNCED
                                            )
                                        )
                                    }
                                } catch (docErr: Throwable) {
                                    Log.w(TAG, "Skipping malformed staff doc ${doc.id}: ${docErr.message}")
                                }
                            }
                            if (!snapshots.metadata.isFromCache) {
                                val localUsers = localDb.userDao().getActiveUsers()
                                for (localUser in localUsers) {
                                    if (localUser.id != storeAdminUid &&
                                        localUser.id != "admin" &&
                                        localUser.role != Role.ADMINISTRATOR &&
                                        localUser.syncStatus == SyncStatus.SYNCED &&
                                        localUser.id !in remoteStaffIds
                                    ) {
                                        localDb.userDao().updateUser(
                                            localUser.copy(isActive = false, isDeleted = true, syncStatus = SyncStatus.SYNCED)
                                        )
                                    }
                                }
                            }
                        } catch (e: Throwable) {
                            Log.w(TAG, "Staff listener error", e)
                        }
                    }
                }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to start realtime listeners", e)
        }
    }

    fun stopRealtimeListeners() {
        activeListenerUserId = null
        try { profileListener?.remove() } catch (_: Throwable) {}
        profileListener = null
        try { customerListener?.remove() } catch (_: Throwable) {}
        customerListener = null
        try { productListener?.remove() } catch (_: Throwable) {}
        productListener = null
        try { transactionListener?.remove() } catch (_: Throwable) {}
        transactionListener = null
        try { staffListener?.remove() } catch (_: Throwable) {}
        staffListener = null
    }

    fun stopAndResetSyncState() {
        stopRealtimeListeners()
        lastFullPullStoreUid = null
        lastFullPullEpochMs = 0L
        pendingSyncRequested = false
        isReconnectingListeners = false
        _syncState.value = FirestoreSyncState.Idle
    }

    fun triggerSync() {
        if (isDeletingShop) return
        scope.launch {
            try {
                syncNow()
            } catch (e: Throwable) {
                Log.w(TAG, "Triggered sync error: ${e.message}")
            }
        }
    }

    /**
     * Comprehensive synchronization:
     * 1. First downloads remote store profile, staff, customers, inventory, and transactions so local DB is never overwritten with blanks.
     * 2. Then uploads local unsynced records to Firestore with SetOptions.merge().
     * 3. Re-runs the push phase if [pendingSyncRequested] was set while sync was in flight (P-2).
     */
    suspend fun syncNow(): FirestoreSyncState = withContext(Dispatchers.IO) {
        if (isDeletingShop) {
            return@withContext FirestoreSyncState.Idle
        }
        if (!syncMutex.tryLock()) {
            // P-2: Queue follow-up push so local writes during an active sync are never dropped
            if (!isDeletingShop) {
                pendingSyncRequested = true
            }
            return@withContext _syncState.value
        }
        try {
            if (isDeletingShop) {
                return@withContext FirestoreSyncState.Idle
            }
            val user = auth?.currentUser
            if (user == null) {
                _syncState.value = FirestoreSyncState.Unauthenticated
                return@withContext FirestoreSyncState.Unauthenticated
            }

            val firestore = db ?: run {
                val err = FirestoreSyncState.Error("Firestore not ready")
                _syncState.value = err
                return@withContext err
            }

            _syncState.value = FirestoreSyncState.Syncing
            localDb.settingsDao().ensureDefaultSettings()
            val currentSettings = localDb.settingsDao().getSettings()
            val storeUid = if (!currentSettings?.storeAdminUid.isNullOrBlank()) {
                currentSettings!!.storeAdminUid
            } else {
                user.uid
            }
            val isStoreOwner = storeUid == user.uid

            // Ensure realtime listeners are attached for this storeUid
            startRealtimeListeners(storeUid)

            var syncedCount = 0
            var lastPushError: String? = null
            var pullHadErrors = false

            val activeUserId = currentSettings?.activeUserId.orEmpty()
            val activeUser = if (activeUserId.isNotBlank()) localDb.userDao().getUserById(activeUserId) else null
            val canAccessSuppliers = isStoreOwner ||
                activeUser?.role == Role.ADMINISTRATOR ||
                activeUser?.role == Role.MANAGER

            // P-1: Only perform a full collection re-download when first syncing this store or after 5 minutes;
            // otherwise pull incrementally using updatedAt >= incrementalSinceMs since realtime listeners are already active.
            val nowBeforePull = System.currentTimeMillis()
            val useIncrementalPull = lastFullPullStoreUid == storeUid &&
                lastFullPullEpochMs > 0L &&
                activeListenerUserId == storeUid &&
                (nowBeforePull - lastFullPullEpochMs) < INCREMENTAL_PULL_WINDOW_MS
            val incrementalSinceMs = (lastFullPullEpochMs - 60_000L).coerceAtLeast(0L)

            // -------------------------------------------------------------
            // PHASE 1: Pull Remote Data First (Crucial for Fresh Login & Cross-Device Sync)
            // -------------------------------------------------------------
            val userDoc = try {
                if (!useIncrementalPull) {
                    firestore.collection("users").document(storeUid).get().await()
                } else null
            } catch (e: Throwable) {
                Log.w(TAG, "Error pulling user profile doc", e)
                pullHadErrors = true
                null
            }

            if (userDoc != null && userDoc.exists()) {
                val remoteShopName = userDoc.safeString("shopName").ifBlank { userDoc.safeString("storeName") }
                val remoteAddress = userDoc.safeString("shopAddress")
                val remotePhone = userDoc.safeString("shopPhone").ifBlank { userDoc.safeString("phone") }
                val remoteGstin = userDoc.safeString("shopGstin")
                val remoteUpiId = userDoc.safeString("shopUpiId")
                val remoteUpiAccountsJson = userDoc.safeString("upiAccountsJson")
                val remoteWatch = userDoc.safeDouble("watchThreshold", 2000.0)
                val remoteCritical = userDoc.safeDouble("criticalThreshold", 5000.0)
                val remoteNextBill = userDoc.safeLong("nextBillNumber")?.toInt()
                val remoteUpdatedAt = userDoc.safeLong("updatedAt") ?: 0L

                val hasAddress = userDoc.contains("shopAddress")
                val hasPhone = userDoc.contains("shopPhone") || userDoc.contains("phone")
                val hasGstin = userDoc.contains("shopGstin")
                val hasUpiId = userDoc.contains("shopUpiId")
                val hasUpiAccounts = userDoc.contains("upiAccountsJson")

                val latestSettings = localDb.settingsDao().getSettings()
                if (latestSettings != null) {
                    val preferRemote = !isStoreOwner || remoteUpdatedAt > latestSettings.lastSyncTime
                    val resolvedUpiId = if (hasUpiId && (preferRemote || (remoteUpiId.isNotBlank() && latestSettings.shopUpiId.isBlank())))
                        remoteUpiId else latestSettings.shopUpiId
                    localDb.settingsDao().updateStoreProfileFields(
                        shopName = if (remoteShopName.isNotBlank() && (preferRemote || latestSettings.shopName.isBlank() || latestSettings.shopName == "KhataWise Store"))
                            remoteShopName else latestSettings.shopName,
                        shopAddress = if (hasAddress && (preferRemote || (remoteAddress.isNotBlank() && latestSettings.shopAddress.isBlank())))
                            remoteAddress else latestSettings.shopAddress,
                        shopPhone = if (hasPhone && (preferRemote || (remotePhone.isNotBlank() && latestSettings.shopPhone.isBlank())))
                            remotePhone else latestSettings.shopPhone,
                        shopGstin = if (hasGstin && (preferRemote || (remoteGstin.isNotBlank() && latestSettings.shopGstin.isBlank())))
                            remoteGstin else latestSettings.shopGstin,
                        shopUpiId = resolvedUpiId,
                        watchThreshold = if (remoteWatch > 0) BigDecimal.valueOf(remoteWatch) else latestSettings.watchThreshold,
                        criticalThreshold = if (remoteCritical > 0) BigDecimal.valueOf(remoteCritical) else latestSettings.criticalThreshold
                    )
                    if (hasUpiAccounts && (preferRemote || (remoteUpiAccountsJson.isNotBlank() && latestSettings.upiAccountsJson.isBlank()))) {
                        localDb.settingsDao().updateUpiAccountsFields(
                            upiAccountsJson = remoteUpiAccountsJson,
                            primaryUpiId = resolvedUpiId
                        )
                    }
                    if (remoteNextBill != null && remoteNextBill > latestSettings.nextBillNumber) {
                        localDb.settingsDao().updateNextBillNumber(remoteNextBill)
                    }
                }
            }

            // Pull Staff (only approved staff documents)
            try {
                val staffDocs = firestore.collection("users").document(storeUid).collection("staff").get().await()
                val isStaffDevice = activeUserId.isNotBlank() &&
                    activeUserId != storeUid &&
                    activeUserId != "admin" &&
                    activeUser?.role != Role.ADMINISTRATOR
                if (isStaffDevice && !staffDocs.metadata.isFromCache) {
                    val activeStaffDoc = staffDocs.documents.firstOrNull {
                        (it.safeString("staffUid") == activeUserId || it.id == activeUserId)
                    }
                    val isStillWaitingInitialApproval = activeStaffDoc != null &&
                        activeStaffDoc.safeBoolean("isActive", true) &&
                        !activeStaffDoc.safeBoolean("isApproved", false) &&
                        activeStaffDoc.safeString("status", "PENDING") == "PENDING"
                    val isApprovedAndActive = activeStaffDoc != null &&
                        activeStaffDoc.safeBoolean("isActive", true) &&
                        (activeStaffDoc.safeBoolean("isApproved", false) ||
                            activeStaffDoc.safeString("status", "PENDING") == "APPROVED")
                    // F-8: Preserve unsynced local data and do not wipe while waiting for initial approval
                    if (!isApprovedAndActive && !isStillWaitingInitialApproval) {
                        val hasUnsyncedWork = localDb.saleDao().getUnsyncedSales().isNotEmpty() ||
                            localDb.paymentDao().getUnsyncedPayments().isNotEmpty()
                        if (hasUnsyncedWork) {
                            localDb.settingsDao().updateActiveUserId(null)
                        } else {
                            PashuAaharApp.instance.repository.clearAllLocalDataAndSignOut()
                        }
                        return@withContext FirestoreSyncState.Unauthenticated
                    }
                }
                for (doc in staffDocs.documents) {
                    try {
                        val staffUid = doc.safeString("staffUid").ifBlank { doc.id }
                        val isOwnerDoc = staffUid == storeUid
                        val existing = localDb.userDao().getUserById(staffUid)
                        val isApproved = isOwnerDoc ||
                            doc.safeBoolean("isApproved", false) ||
                            doc.safeString("status", "PENDING") == "APPROVED"
                        if (!isApproved) continue

                        val name = doc.safeString("name", "Staff").ifBlank { "Staff" }
                        val email = doc.safeString("email").ifBlank { doc.safeString("claimedByEmail") }
                        val phone = doc.safeString("phone")
                        val deviceInfo = doc.safeString("deviceInfo")
                        val lastActiveAt = doc.safeLong("lastActiveAt") ?: System.currentTimeMillis()
                        val parsedRole = try {
                            Role.valueOf(doc.safeString("role", "STAFF"))
                        } catch (_: Throwable) {
                            Role.STAFF
                        }
                        val role = if (isOwnerDoc) Role.ADMINISTRATOR else parsedRole
                        val isActive = if (isOwnerDoc) true else doc.safeBoolean("isActive", true)
                        val updatedAt = doc.safeLong("updatedAt") ?: System.currentTimeMillis()

                        if (existing == null) {
                            localDb.userDao().insertUser(
                                User(
                                    id = staffUid,
                                    name = name,
                                    role = role,
                                    email = email,
                                    phone = phone,
                                    deviceInfo = deviceInfo,
                                    lastActiveAt = lastActiveAt,
                                    pinHash = "",
                                    isActive = isActive,
                                    isDeleted = !isActive,
                                    createdAt = updatedAt,
                                    updatedAt = updatedAt,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                            syncedCount++
                        } else if (existing.syncStatus == SyncStatus.SYNCED) {
                            val effectiveRole = if (existing.role == Role.ADMINISTRATOR && isOwnerDoc) {
                                Role.ADMINISTRATOR
                            } else {
                                role
                            }
                            localDb.userDao().updateUser(
                                existing.copy(
                                    name = name,
                                    role = effectiveRole,
                                    email = if (email.isNotBlank()) email else existing.email,
                                    phone = if (phone.isNotBlank()) phone else existing.phone,
                                    deviceInfo = if (deviceInfo.isNotBlank()) deviceInfo else existing.deviceInfo,
                                    lastActiveAt = maxOf(lastActiveAt, existing.lastActiveAt),
                                    isActive = isActive,
                                    isDeleted = !isActive,
                                    updatedAt = maxOf(updatedAt, existing.updatedAt),
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                        }
                    } catch (docErr: Throwable) {
                        Log.w(TAG, "Skipping staff doc ${doc.id}: ${docErr.message}")
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Error pulling remote staff", e)
                pullHadErrors = true
            }

            // Pull Customers
            try {
                val custCol = firestore.collection("users").document(storeUid).collection("customers")
                val customerDocs = if (useIncrementalPull) {
                    custCol.whereGreaterThanOrEqualTo("updatedAt", incrementalSinceMs).get().await()
                } else {
                    custCol.get().await()
                }
                for (doc in customerDocs.documents) {
                    try {
                        val name = doc.safeString("name")
                        if (name.isBlank()) continue
                        val id = doc.id
                        val fatherName = doc.safeString("fatherName")
                        val phone = doc.safeString("phone")
                        val phonesJson = doc.safeString("phonesJson")
                        val village = doc.safeString("village")
                        val totalUdhariNum = if (doc.contains("totalUdhari")) {
                            doc.safeDouble("totalUdhari", 0.0)
                        } else {
                            doc.safeDouble("currentBalance", 0.0)
                        }
                        // C-8: Default missing creditLimit to 0.0 ("no limit") instead of 10000.0
                        val creditLimitNum = doc.safeDouble("creditLimit", 0.0)
                        val promiseDate = doc.safeLong("promiseDate")
                        val createdBy = doc.safeString("createdByUserId")
                        val createdAt = doc.safeLong("createdAt") ?: System.currentTimeMillis()
                        val isDeleted = doc.safeBoolean("isDeleted", false)
                        val updatedAt = doc.safeLong("updatedAt") ?: System.currentTimeMillis()

                        val existing = localDb.customerDao().getCustomerById(id)
                        if (existing == null) {
                            localDb.customerDao().insertCustomer(
                                Customer(
                                    id = id,
                                    name = name,
                                    fatherName = fatherName,
                                    phone = phone,
                                    phonesJson = phonesJson,
                                    village = village,
                                    totalUdhari = BigDecimal.valueOf(totalUdhariNum),
                                    creditLimit = BigDecimal.valueOf(creditLimitNum),
                                    promiseDate = if (promiseDate != null && promiseDate > 0) promiseDate else null,
                                    createdByUserId = createdBy,
                                    createdAt = createdAt,
                                    updatedAt = updatedAt,
                                    isDeleted = isDeleted,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                            syncedCount++
                        } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                            localDb.customerDao().updateCustomer(
                                existing.copy(
                                    name = name,
                                    fatherName = if (doc.contains("fatherName")) fatherName else existing.fatherName,
                                    phone = phone,
                                    phonesJson = if (doc.contains("phonesJson")) phonesJson else existing.phonesJson,
                                    village = village,
                                    totalUdhari = BigDecimal.valueOf(totalUdhariNum),
                                    creditLimit = BigDecimal.valueOf(creditLimitNum),
                                    promiseDate = if (doc.contains("promiseDate")) {
                                        if (promiseDate != null && promiseDate > 0L) promiseDate else null
                                    } else {
                                        existing.promiseDate
                                    },
                                    createdByUserId = if (createdBy.isNotBlank()) createdBy else existing.createdByUserId,
                                    createdAt = createdAt,
                                    updatedAt = updatedAt,
                                    isDeleted = isDeleted,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                            syncedCount++
                        }
                    } catch (docErr: Throwable) {
                        Log.w(TAG, "Skipping customer doc ${doc.id}: ${docErr.message}")
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Error pulling remote customers", e)
                pullHadErrors = true
            }

            // Pull Inventory / Products
            try {
                val invCol = firestore.collection("users").document(storeUid).collection("inventory")
                val productDocs = if (useIncrementalPull) {
                    invCol.whereGreaterThanOrEqualTo("updatedAt", incrementalSinceMs).get().await()
                } else {
                    invCol.get().await()
                }
                for (doc in productDocs.documents) {
                    try {
                        val feedName = doc.safeString("name").ifBlank { doc.safeString("feedName") }
                        if (feedName.isBlank()) continue
                        val id = doc.id
                        val baseUnit = doc.safeString("baseUnit", "kg").ifBlank { "kg" }
                        val isLooseOnly = doc.safeBoolean("isLooseOnly", false)
                        val rawKgPerBagNum = doc.safeDouble("kgPerBag", if (isLooseOnly) 1.0 else 50.0)
                        val safeKgPerBagNum = if (rawKgPerBagNum > 0.0) rawKgPerBagNum else if (isLooseOnly) 1.0 else 50.0
                        val currentStockKgNum = if (doc.contains("currentStockKg")) {
                            doc.safeDouble("currentStockKg", 0.0)
                        } else {
                            doc.safeDouble("stockBags", 0.0) * safeKgPerBagNum + doc.safeDouble("stockLooseKg", 0.0)
                        }
                        val sellingPrice = if (doc.contains("sellingPricePerKg")) {
                            doc.safeDouble("sellingPricePerKg", 0.0)
                        } else {
                            doc.safeDouble("salePricePerKg", 0.0)
                        }
                        val loosePrice = doc.safeDouble("looseSellingPricePerKg", 0.0)
                        val avgCost = doc.safeDouble("averagePurchaseCostPerKg", 0.0)
                        val isDeleted = doc.safeBoolean("isDeleted", false)
                        val createdAt = doc.safeLong("createdAt") ?: System.currentTimeMillis()
                        val updatedAt = doc.safeLong("updatedAt") ?: System.currentTimeMillis()

                        val existing = localDb.productDao().getProductById(id)
                        if (existing == null) {
                            localDb.productDao().insertProduct(
                                Product(
                                    id = id,
                                    feedName = feedName,
                                    baseUnit = baseUnit,
                                    kgPerBag = BigDecimal.valueOf(safeKgPerBagNum),
                                    currentStockKg = BigDecimal.valueOf(currentStockKgNum),
                                    averagePurchaseCostPerKg = BigDecimal.valueOf(avgCost),
                                    sellingPricePerKg = BigDecimal.valueOf(sellingPrice),
                                    looseSellingPricePerKg = BigDecimal.valueOf(loosePrice),
                                    isLooseOnly = isLooseOnly,
                                    createdAt = createdAt,
                                    updatedAt = updatedAt,
                                    isDeleted = isDeleted,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                            syncedCount++
                        } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                            localDb.productDao().updateProduct(
                                existing.copy(
                                    feedName = feedName,
                                    baseUnit = baseUnit,
                                    kgPerBag = BigDecimal.valueOf(safeKgPerBagNum),
                                    currentStockKg = BigDecimal.valueOf(currentStockKgNum),
                                    averagePurchaseCostPerKg = BigDecimal.valueOf(avgCost),
                                    sellingPricePerKg = BigDecimal.valueOf(sellingPrice),
                                    looseSellingPricePerKg = BigDecimal.valueOf(loosePrice),
                                    isLooseOnly = isLooseOnly,
                                    updatedAt = updatedAt,
                                    isDeleted = isDeleted,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                            syncedCount++
                        }
                    } catch (docErr: Throwable) {
                        Log.w(TAG, "Skipping inventory doc ${doc.id}: ${docErr.message}")
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Error pulling remote inventory", e)
                pullHadErrors = true
            }

            // Pull Transactions (Sales & Payments)
            try {
                val txCol = firestore.collection("users").document(storeUid).collection("transactions")
                val txDocs = if (useIncrementalPull) {
                    txCol.whereGreaterThanOrEqualTo("updatedAt", incrementalSinceMs).get().await()
                } else {
                    txCol.get().await()
                }
                val affectedCustomerIds = mutableSetOf<String>()
                for (doc in txDocs.documents) {
                    try {
                        val id = doc.id
                        val type = doc.safeString("type")
                        val customerId = doc.safeString("customerId")
                        val date = doc.safeLong("date") ?: (doc.safeLong("timestamp") ?: System.currentTimeMillis())
                        val isDeleted = doc.safeBoolean("isDeleted", false)
                        val createdAt = doc.safeLong("createdAt") ?: date
                        val updatedAt = doc.safeLong("updatedAt") ?: date

                        if (type == "SALE_CREDIT") {
                            val productId = doc.safeString("productId")
                            val quantityKg = BigDecimal.valueOf(doc.safeDouble("quantityKg", 0.0))
                            val pricePerKgAtSale = BigDecimal.valueOf(doc.safeDouble("pricePerKgAtSale", 0.0))
                            val costPerKgAtSale = BigDecimal.valueOf(doc.safeDouble("costPerKgAtSale", 0.0))
                            val totalSalePrice = BigDecimal.valueOf(
                                if (doc.contains("totalSalePrice")) doc.safeDouble("totalSalePrice", 0.0)
                                else doc.safeDouble("amount", 0.0)
                            )
                            val paidAmount = BigDecimal.valueOf(doc.safeDouble("paidAmount", 0.0))
                            val udhariAmount = BigDecimal.valueOf(doc.safeDouble("udhariAmount", 0.0))
                            val paymentStatus = try {
                                PaymentStatus.valueOf(doc.safeString("paymentStatus", "UNPAID"))
                            } catch (_: Throwable) {
                                PaymentStatus.UNPAID
                            }
                            val soldByUserId = doc.safeString("soldByUserId")
                            val returnedKg = BigDecimal.valueOf(doc.safeDouble("returnedKg", 0.0))
                            val billStatus = doc.safeString("billStatus", "ACTIVE").ifBlank { "ACTIVE" }
                            val billNumber = doc.safeString("billNumber")
                            val paymentMode = doc.safeString("paymentMode", "CASH").ifBlank { "CASH" }
                            val payerCustomerId = doc.safeString("payerCustomerId")
                            val payerAmount = BigDecimal.valueOf(doc.safeDouble("payerAmount", 0.0))

                            // F-2: Query including soft-deleted sales so locally deleted sales are never resurrected
                            val existing = localDb.saleDao().getSaleByIdIncludingDeleted(id)
                            if (existing == null) {
                                localDb.saleDao().insertSale(
                                    SaleEntry(
                                        id = id,
                                        date = date,
                                        customerId = customerId,
                                        productId = productId,
                                        quantityKg = quantityKg,
                                        pricePerKgAtSale = pricePerKgAtSale,
                                        costPerKgAtSale = costPerKgAtSale,
                                        totalSalePrice = totalSalePrice,
                                        paidAmount = paidAmount,
                                        udhariAmount = udhariAmount,
                                        paymentStatus = paymentStatus,
                                        soldByUserId = soldByUserId,
                                        returnedKg = returnedKg,
                                        billStatus = billStatus,
                                        billNumber = billNumber,
                                        paymentMode = paymentMode,
                                        payerCustomerId = payerCustomerId,
                                        payerAmount = payerAmount,
                                        createdAt = createdAt,
                                        updatedAt = updatedAt,
                                        isDeleted = isDeleted,
                                        syncStatus = SyncStatus.SYNCED
                                    )
                                )
                                syncedCount++
                                if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                if (payerCustomerId.isNotBlank()) affectedCustomerIds.add(payerCustomerId)
                            } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                localDb.saleDao().insertSale(
                                    existing.copy(
                                        date = date,
                                        customerId = customerId,
                                        productId = productId,
                                        quantityKg = quantityKg,
                                        pricePerKgAtSale = pricePerKgAtSale,
                                        costPerKgAtSale = costPerKgAtSale,
                                        totalSalePrice = totalSalePrice,
                                        paidAmount = paidAmount,
                                        udhariAmount = udhariAmount,
                                        paymentStatus = paymentStatus,
                                        soldByUserId = soldByUserId,
                                        returnedKg = returnedKg,
                                        billStatus = billStatus,
                                        billNumber = billNumber.ifBlank { existing.billNumber },
                                        paymentMode = paymentMode,
                                        payerCustomerId = payerCustomerId,
                                        payerAmount = payerAmount,
                                        updatedAt = updatedAt,
                                        isDeleted = isDeleted,
                                        syncStatus = SyncStatus.SYNCED
                                    )
                                )
                                syncedCount++
                                if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                                if (payerCustomerId.isNotBlank()) affectedCustomerIds.add(payerCustomerId)
                                if (existing.payerCustomerId.isNotBlank()) affectedCustomerIds.add(existing.payerCustomerId)
                            }
                        } else if (type == "PAYMENT_RECEIVED") {
                            val amount = BigDecimal.valueOf(doc.safeDouble("amount", 0.0))
                            val linkedSaleId = doc.safeNullableString("linkedSaleId")
                            val note = doc.safeString("note").ifBlank { doc.safeString("description") }
                            val collectedByUserId = doc.safeString("collectedByUserId")
                            val paymentMode = doc.safeString("paymentMode", "CASH").ifBlank { "CASH" }

                            val existing = localDb.paymentDao().getPaymentById(id)
                            if (existing == null) {
                                localDb.paymentDao().insertPayment(
                                    PaymentEntry(
                                        id = id,
                                        date = date,
                                        customerId = customerId,
                                        amount = amount,
                                        linkedSaleId = linkedSaleId,
                                        note = note,
                                        collectedByUserId = collectedByUserId,
                                        paymentMode = paymentMode,
                                        createdAt = createdAt,
                                        updatedAt = updatedAt,
                                        isDeleted = isDeleted,
                                        syncStatus = SyncStatus.SYNCED
                                    )
                                )
                                syncedCount++
                                if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                            } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                localDb.paymentDao().insertPayment(
                                    existing.copy(
                                        date = date,
                                        customerId = customerId,
                                        amount = amount,
                                        linkedSaleId = linkedSaleId,
                                        note = note,
                                        collectedByUserId = collectedByUserId,
                                        paymentMode = paymentMode,
                                        updatedAt = updatedAt,
                                        isDeleted = isDeleted,
                                        syncStatus = SyncStatus.SYNCED
                                    )
                                )
                                syncedCount++
                                if (customerId.isNotBlank()) affectedCustomerIds.add(customerId)
                            }
                        }
                    } catch (docErr: Throwable) {
                        Log.w(TAG, "Skipping tx doc ${doc.id}: ${docErr.message}")
                    }
                }
                for (cid in affectedCustomerIds) {
                    try {
                        PashuAaharApp.instance.repository.recalculateCustomerUdhari(cid, markPending = false)
                    } catch (_: Throwable) {}
                }
                reconcileNextBillNumberFromLocalSales()
            } catch (e: Throwable) {
                Log.w(TAG, "Error pulling remote transactions", e)
                pullHadErrors = true
            }

            // 1f. Pull Remote Supplier Invoices & Payments (F-13: Admin/Manager only)
            if (canAccessSuppliers) {
                try {
                    val supCol = firestore.collection("users").document(storeUid).collection("suppliers")
                    val remoteSuppliers = if (useIncrementalPull) {
                        supCol.whereGreaterThanOrEqualTo("updatedAt", incrementalSinceMs).get().await()
                    } else {
                        supCol.get().await()
                    }
                    for (doc in remoteSuppliers.documents) {
                        try {
                            val type = doc.safeString("type")
                            val recordId = doc.safeString("recordId").ifBlank { doc.id.removePrefix("inv_").removePrefix("sp_") }
                            val wholesalerName = doc.safeString("wholesalerName").ifBlank { doc.safeString("name") }
                            if (wholesalerName.isBlank()) continue
                            val date = doc.safeLong("date") ?: System.currentTimeMillis()
                            val isDeleted = doc.safeBoolean("isDeleted", false)
                            val createdAt = doc.safeLong("createdAt") ?: date
                            val updatedAt = doc.safeLong("updatedAt") ?: date

                            if (type == "PURCHASE_INVOICE") {
                                val invoiceNumber = doc.safeString("invoiceNumber")
                                val wholesalerPhone = doc.safeString("wholesalerPhone")
                                val itemsJson = doc.safeString("itemsJson", "[]").ifBlank { "[]" }
                                val ladhan = BigDecimal.valueOf(doc.safeDouble("ladhan", 0.0))
                                val utaar = BigDecimal.valueOf(doc.safeDouble("utaar", 0.0))
                                val gaadiKiraya = BigDecimal.valueOf(doc.safeDouble("gaadiKiraya", 0.0))
                                val goodsSubtotal = BigDecimal.valueOf(doc.safeDouble("goodsSubtotal", 0.0))
                                val totalInvoiceCost = BigDecimal.valueOf(doc.safeDouble("totalInvoiceCost", 0.0))
                                val paidAmount = BigDecimal.valueOf(doc.safeDouble("paidAmount", 0.0))
                                val balanceAmount = BigDecimal.valueOf(doc.safeDouble("balanceAmount", 0.0))
                                val paymentStatus = try {
                                    PaymentStatus.valueOf(doc.safeString("paymentStatus", "PAID"))
                                } catch (_: Throwable) {
                                    PaymentStatus.PAID
                                }
                                val notes = doc.safeString("notes")
                                val recordedByUserId = doc.safeString("recordedByUserId")

                                val existing = localDb.purchaseInvoiceDao().getInvoiceByIdIncludingDeleted(recordId)
                                if (existing == null) {
                                    localDb.purchaseInvoiceDao().insertInvoice(
                                        com.example.model.PurchaseInvoice(
                                            id = recordId,
                                            invoiceNumber = invoiceNumber,
                                            date = date,
                                            wholesalerName = wholesalerName,
                                            wholesalerPhone = wholesalerPhone,
                                            itemsJson = itemsJson,
                                            ladhan = ladhan,
                                            utaar = utaar,
                                            gaadiKiraya = gaadiKiraya,
                                            goodsSubtotal = goodsSubtotal,
                                            totalInvoiceCost = totalInvoiceCost,
                                            paidAmount = paidAmount,
                                            balanceAmount = balanceAmount,
                                            paymentStatus = paymentStatus,
                                            notes = notes,
                                            recordedByUserId = recordedByUserId,
                                            createdAt = createdAt,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                    )
                                    syncedCount++
                                } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                    localDb.purchaseInvoiceDao().insertInvoice(
                                        existing.copy(
                                            invoiceNumber = invoiceNumber,
                                            date = date,
                                            wholesalerName = wholesalerName,
                                            wholesalerPhone = wholesalerPhone,
                                            itemsJson = itemsJson,
                                            ladhan = ladhan,
                                            utaar = utaar,
                                            gaadiKiraya = gaadiKiraya,
                                            goodsSubtotal = goodsSubtotal,
                                            totalInvoiceCost = totalInvoiceCost,
                                            paidAmount = paidAmount,
                                            balanceAmount = balanceAmount,
                                            paymentStatus = paymentStatus,
                                            notes = notes,
                                            recordedByUserId = recordedByUserId,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                    )
                                    syncedCount++
                                }
                            } else if (type == "SUPPLIER_PAYMENT") {
                                val amount = BigDecimal.valueOf(doc.safeDouble("amount", 0.0))
                                val paymentMode = doc.safeString("paymentMode", "CASH").ifBlank { "CASH" }
                                val note = doc.safeString("note")
                                val recordedByUserId = doc.safeString("recordedByUserId")

                                val existing = localDb.supplierPaymentDao().getPaymentById(recordId)
                                if (existing == null) {
                                    localDb.supplierPaymentDao().insertPayment(
                                        com.example.model.SupplierPayment(
                                            id = recordId,
                                            date = date,
                                            wholesalerName = wholesalerName,
                                            amount = amount,
                                            paymentMode = paymentMode,
                                            note = note,
                                            recordedByUserId = recordedByUserId,
                                            createdAt = createdAt,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                    )
                                    syncedCount++
                                } else if (updatedAt > existing.updatedAt && existing.syncStatus == SyncStatus.SYNCED) {
                                    localDb.supplierPaymentDao().insertPayment(
                                        existing.copy(
                                            date = date,
                                            wholesalerName = wholesalerName,
                                            amount = amount,
                                            paymentMode = paymentMode,
                                            note = note,
                                            recordedByUserId = recordedByUserId,
                                            updatedAt = updatedAt,
                                            isDeleted = isDeleted,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                    )
                                    syncedCount++
                                }
                            }
                        } catch (docErr: Throwable) {
                            Log.w(TAG, "Skipping supplier doc ${doc.id}: ${docErr.message}")
                        }
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Skipping or error pulling remote suppliers: ${e.message}")
                    pullHadErrors = true
                }
            }

            // 1g. Pull Remote Audit Logs (F-10)
            try {
                val auditCol = firestore.collection("users").document(storeUid).collection("audit_logs")
                val remoteLogs = if (useIncrementalPull) {
                    auditCol.whereGreaterThanOrEqualTo("timestamp", incrementalSinceMs).get().await()
                } else {
                    auditCol.get().await()
                }
                for (doc in remoteLogs.documents) {
                    try {
                        val id = doc.id
                        val saleId = doc.safeString("saleId")
                        val actionType = doc.safeString("actionType")
                        if (saleId.isBlank() || actionType.isBlank()) continue
                        localDb.billAuditLogDao().insertAuditLog(
                            com.example.model.BillAuditLog(
                                id = id,
                                saleId = saleId,
                                customerId = doc.safeString("customerId"),
                                customerName = doc.safeString("customerName"),
                                productName = doc.safeString("productName"),
                                actionType = actionType,
                                previousSummary = doc.safeString("previousSummary"),
                                newSummary = doc.safeString("newSummary"),
                                reason = doc.safeString("reason"),
                                performedByUserId = doc.safeString("performedByUserId"),
                                performedByUserName = doc.safeString("performedByUserName"),
                                timestamp = doc.safeLong("timestamp") ?: System.currentTimeMillis()
                            )
                        )
                    } catch (_: Throwable) {}
                }
            } catch (_: Throwable) {
                pullHadErrors = true
            }

            if (!useIncrementalPull && !pullHadErrors) {
                lastFullPullStoreUid = storeUid
                lastFullPullEpochMs = nowBeforePull
            }

            // -------------------------------------------------------------
            // PHASE 2: Push Local Unsynced Records to Cloud (loops if pendingSyncRequested was set while syncing, P-2)
            // -------------------------------------------------------------
            if (isDeletingShop) {
                return@withContext FirestoreSyncState.Idle
            }
            var pushPasses = 0
            do {
                if (isDeletingShop) {
                    return@withContext FirestoreSyncState.Idle
                }
                pendingSyncRequested = false
                pushPasses++

                // 1. Sync User / Store profile (Owner only, and only when a local user/shop session is active)
                if (isStoreOwner && pushPasses == 1 && activeUserId.isNotBlank()) {
                    try {
                        val refreshedSettings = localDb.settingsDao().getSettings()
                        val storeData = hashMapOf<String, Any>(
                            "storeName" to (refreshedSettings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store"),
                            "shopName" to (refreshedSettings?.shopName?.ifBlank { "KhataWise Store" } ?: "KhataWise Store"),
                            "shopAddress" to (refreshedSettings?.shopAddress ?: ""),
                            "shopPhone" to (refreshedSettings?.shopPhone ?: ""),
                            "shopGstin" to (refreshedSettings?.shopGstin ?: ""),
                            "shopUpiId" to (refreshedSettings?.shopUpiId ?: ""),
                            "upiAccountsJson" to (refreshedSettings?.upiAccountsJson ?: ""),
                            "watchThreshold" to (refreshedSettings?.watchThreshold?.toDouble() ?: 2000.0),
                            "criticalThreshold" to (refreshedSettings?.criticalThreshold?.toDouble() ?: 5000.0),
                            "nextBillNumber" to (refreshedSettings?.nextBillNumber ?: 1001),
                            "ownerName" to (user.displayName ?: "Store Owner"),
                            "phone" to (user.phoneNumber ?: (refreshedSettings?.shopPhone ?: "")),
                            "updatedAt" to System.currentTimeMillis(),
                            "lastSyncedAt" to FieldValue.serverTimestamp()
                        )
                        firestore.collection("users").document(storeUid).set(storeData, SetOptions.merge()).await()
                    } catch (e: Throwable) {
                        Log.w(TAG, "Error pushing store profile", e)
                        lastPushError = e.localizedMessage
                    }
                }

                // 2. Sync Unsynced Customers
                val unsyncedCustomers = localDb.customerDao().getUnsyncedCustomers()
                for (c in unsyncedCustomers) {
                    try {
                        val customerDoc = hashMapOf<String, Any>(
                            "id" to c.id,
                            "name" to c.name,
                            "fatherName" to c.fatherName,
                            "phone" to c.phone,
                            "phonesJson" to c.phonesJson,
                            "village" to c.village,
                            "currentBalance" to c.totalUdhari.toDouble(),
                            "totalUdhari" to c.totalUdhari.toDouble(),
                            "creditLimit" to c.creditLimit.toDouble(),
                            "promiseDate" to (c.promiseDate ?: 0L),
                            "createdByUserId" to c.createdByUserId,
                            "createdAt" to c.createdAt,
                            "updatedAt" to c.updatedAt,
                            "isDeleted" to c.isDeleted
                        )
                        firestore.collection("users").document(storeUid).collection("customers")
                            .document(c.id)
                            .set(customerDoc, SetOptions.merge())
                            .await()
                        val latestCust = localDb.customerDao().getCustomerById(c.id)
                        if (latestCust == null || latestCust.updatedAt == c.updatedAt) {
                            localDb.customerDao().updateCustomer(c.copy(syncStatus = SyncStatus.SYNCED))
                        }
                        syncedCount++
                    } catch (e: Throwable) {
                        Log.w(TAG, "Error pushing customer ${c.id}", e)
                        lastPushError = e.localizedMessage
                    }
                }

                // 3. Sync Unsynced Sales
                val unsyncedSales = localDb.saleDao().getUnsyncedSales()
                for (s in unsyncedSales) {
                    try {
                        val txDoc = hashMapOf<String, Any>(
                            "id" to s.id,
                            "customerId" to s.customerId,
                            "productId" to s.productId,
                            "type" to "SALE_CREDIT",
                            "amount" to s.totalSalePrice.toDouble(),
                            "quantityKg" to s.quantityKg.toDouble(),
                            "pricePerKgAtSale" to s.pricePerKgAtSale.toDouble(),
                            "costPerKgAtSale" to s.costPerKgAtSale.toDouble(),
                            "totalSalePrice" to s.totalSalePrice.toDouble(),
                            "paidAmount" to s.paidAmount.toDouble(),
                            "udhariAmount" to s.udhariAmount.toDouble(),
                            "paymentStatus" to s.paymentStatus.name,
                            "soldByUserId" to s.soldByUserId,
                            "returnedKg" to s.returnedKg.toDouble(),
                            "billStatus" to s.billStatus,
                            "billNumber" to s.billNumber,
                            "paymentMode" to s.paymentMode,
                            "payerCustomerId" to s.payerCustomerId,
                            "payerAmount" to s.payerAmount.toDouble(),
                            "date" to s.date,
                            "timestamp" to s.date,
                            "createdAt" to s.createdAt,
                            "updatedAt" to s.updatedAt,
                            "isDeleted" to s.isDeleted,
                            "description" to "Sale ${s.quantityKg}kg (${s.billStatus})"
                        )
                        firestore.collection("users").document(storeUid).collection("transactions")
                            .document(s.id)
                            .set(txDoc, SetOptions.merge())
                            .await()
                        val latestSale = localDb.saleDao().getSaleByIdIncludingDeleted(s.id)
                        if (latestSale == null || latestSale.updatedAt == s.updatedAt) {
                            localDb.saleDao().insertSale(s.copy(syncStatus = SyncStatus.SYNCED))
                        }
                        syncedCount++
                    } catch (e: Throwable) {
                        Log.w(TAG, "Error pushing sale ${s.id}", e)
                        lastPushError = e.localizedMessage
                    }
                }

                // 4. Sync Unsynced Payments
                val unsyncedPayments = localDb.paymentDao().getUnsyncedPayments()
                for (p in unsyncedPayments) {
                    try {
                        val txDoc = hashMapOf<String, Any>(
                            "id" to p.id,
                            "customerId" to p.customerId,
                            "type" to "PAYMENT_RECEIVED",
                            "amount" to p.amount.toDouble(),
                            "linkedSaleId" to (p.linkedSaleId ?: ""),
                            "note" to p.note,
                            "collectedByUserId" to p.collectedByUserId,
                            "paymentMode" to p.paymentMode,
                            "date" to p.date,
                            "timestamp" to p.date,
                            "createdAt" to p.createdAt,
                            "updatedAt" to p.updatedAt,
                            "isDeleted" to p.isDeleted,
                            "description" to if (p.note.isNotBlank()) p.note else "Payment received"
                        )
                        firestore.collection("users").document(storeUid).collection("transactions")
                            .document(p.id)
                            .set(txDoc, SetOptions.merge())
                            .await()
                        val latestPay = localDb.paymentDao().getPaymentById(p.id)
                        if (latestPay == null || latestPay.updatedAt == p.updatedAt) {
                            localDb.paymentDao().insertPayment(p.copy(syncStatus = SyncStatus.SYNCED))
                        }
                        syncedCount++
                    } catch (e: Throwable) {
                        Log.w(TAG, "Error pushing payment ${p.id}", e)
                        lastPushError = e.localizedMessage
                    }
                }

                // 4b. Sync Unsynced Purchase Invoices & Supplier Payments (F-13: Admin/Manager only)
                if (canAccessSuppliers) {
                    val unsyncedInvoices = localDb.purchaseInvoiceDao().getUnsyncedInvoices()
                    for (inv in unsyncedInvoices) {
                        try {
                            val safeName = inv.wholesalerName.trim().ifBlank { "Supplier" }.take(100)
                            val invDoc = hashMapOf<String, Any>(
                                "recordId" to inv.id,
                                "type" to "PURCHASE_INVOICE",
                                "name" to safeName,
                                "wholesalerName" to safeName,
                                "wholesalerPhone" to inv.wholesalerPhone,
                                "invoiceNumber" to inv.invoiceNumber,
                                "date" to inv.date,
                                "itemsJson" to inv.itemsJson,
                                "ladhan" to inv.ladhan.toDouble(),
                                "utaar" to inv.utaar.toDouble(),
                                "gaadiKiraya" to inv.gaadiKiraya.toDouble(),
                                "goodsSubtotal" to inv.goodsSubtotal.toDouble(),
                                "totalInvoiceCost" to inv.totalInvoiceCost.toDouble(),
                                "paidAmount" to inv.paidAmount.toDouble(),
                                "balanceAmount" to inv.balanceAmount.toDouble(),
                                "balance" to inv.balanceAmount.toDouble(),
                                "paymentStatus" to inv.paymentStatus.name,
                                "notes" to inv.notes,
                                "recordedByUserId" to inv.recordedByUserId,
                                "createdAt" to inv.createdAt,
                                "updatedAt" to inv.updatedAt,
                                "isDeleted" to inv.isDeleted
                            )
                            firestore.collection("users").document(storeUid).collection("suppliers")
                                .document("inv_${inv.id}")
                                .set(invDoc, SetOptions.merge())
                                .await()
                            val latestInv = localDb.purchaseInvoiceDao().getInvoiceByIdIncludingDeleted(inv.id)
                            if (latestInv == null || latestInv.updatedAt == inv.updatedAt) {
                                localDb.purchaseInvoiceDao().insertInvoice(inv.copy(syncStatus = SyncStatus.SYNCED))
                            }
                            syncedCount++
                        } catch (e: Throwable) {
                            Log.w(TAG, "Skipping/error pushing purchase invoice ${inv.id}: ${e.message}")
                            lastPushError = e.localizedMessage
                        }
                    }

                    val unsyncedSupplierPayments = localDb.supplierPaymentDao().getUnsyncedPayments()
                    for (sp in unsyncedSupplierPayments) {
                        try {
                            val safeName = sp.wholesalerName.trim().ifBlank { "Supplier" }.take(100)
                            val spDoc = hashMapOf<String, Any>(
                                "recordId" to sp.id,
                                "type" to "SUPPLIER_PAYMENT",
                                "name" to safeName,
                                "wholesalerName" to safeName,
                                "date" to sp.date,
                                "amount" to sp.amount.toDouble(),
                                "paymentMode" to sp.paymentMode,
                                "note" to sp.note,
                                "recordedByUserId" to sp.recordedByUserId,
                                "createdAt" to sp.createdAt,
                                "updatedAt" to sp.updatedAt,
                                "isDeleted" to sp.isDeleted
                            )
                            firestore.collection("users").document(storeUid).collection("suppliers")
                                .document("sp_${sp.id}")
                                .set(spDoc, SetOptions.merge())
                                .await()
                            val latestSp = localDb.supplierPaymentDao().getPaymentById(sp.id)
                            if (latestSp == null || latestSp.updatedAt == sp.updatedAt) {
                                localDb.supplierPaymentDao().insertPayment(sp.copy(syncStatus = SyncStatus.SYNCED))
                            }
                            syncedCount++
                        } catch (e: Throwable) {
                            Log.w(TAG, "Skipping/error pushing supplier payment ${sp.id}: ${e.message}")
                            lastPushError = e.localizedMessage
                        }
                    }
                }

                // 5. Sync Unsynced Products / Inventory
                val unsyncedProducts = localDb.productDao().getUnsyncedProducts()
                for (p in unsyncedProducts) {
                    try {
                        val bagCount = if (p.kgPerBag > BigDecimal.ZERO) {
                            p.currentStockKg.divide(p.kgPerBag, java.math.RoundingMode.DOWN).toInt()
                        } else {
                            0
                        }
                        val looseKg = if (p.kgPerBag > BigDecimal.ZERO) {
                            p.currentStockKg.remainder(p.kgPerBag).toDouble()
                        } else {
                            p.currentStockKg.toDouble()
                        }
                        val inventoryDoc = hashMapOf<String, Any>(
                            "id" to p.id,
                            "name" to p.feedName,
                            "feedName" to p.feedName,
                            "baseUnit" to p.baseUnit,
                            "kgPerBag" to p.kgPerBag.toDouble(),
                            "currentStockKg" to p.currentStockKg.toDouble(),
                            "stockBags" to bagCount,
                            "stockLooseKg" to looseKg,
                            "sellingPricePerKg" to p.sellingPricePerKg.toDouble(),
                            "salePricePerKg" to p.sellingPricePerKg.toDouble(),
                            "looseSellingPricePerKg" to p.looseSellingPricePerKg.toDouble(),
                            "averagePurchaseCostPerKg" to p.averagePurchaseCostPerKg.toDouble(),
                            "isLooseOnly" to p.isLooseOnly,
                            "createdAt" to p.createdAt,
                            "updatedAt" to p.updatedAt,
                            "isDeleted" to p.isDeleted
                        )
                        firestore.collection("users").document(storeUid).collection("inventory")
                            .document(p.id)
                            .set(inventoryDoc, SetOptions.merge())
                            .await()
                        val latestProd = localDb.productDao().getProductById(p.id)
                        if (latestProd == null || latestProd.updatedAt == p.updatedAt) {
                            localDb.productDao().insertProduct(p.copy(syncStatus = SyncStatus.SYNCED))
                        }
                        syncedCount++
                    } catch (e: Throwable) {
                        Log.w(TAG, "Error pushing product ${p.id}", e)
                        lastPushError = e.localizedMessage
                    }
                }

                // 6. Sync Unsynced Users / Staff (Owner only)
                if (isStoreOwner) {
                    val unsyncedUsers = localDb.userDao().getUnsyncedUsers()
                    for (u in unsyncedUsers) {
                        try {
                            if (u.isDeleted || !u.isActive) {
                                try {
                                    firestore.collection("users").document(storeUid).collection("staff")
                                        .document(u.id)
                                        .delete()
                                        .await()
                                } catch (_: Throwable) {}
                            } else {
                                val staffDoc = hashMapOf<String, Any>(
                                    "staffUid" to u.id,
                                    "name" to u.name,
                                    "role" to u.role.name,
                                    "email" to u.email,
                                    "phone" to u.phone,
                                    "deviceInfo" to u.deviceInfo,
                                    "lastActiveAt" to u.lastActiveAt,
                                    "isActive" to u.isActive,
                                    "isApproved" to true,
                                    "status" to "APPROVED",
                                    "updatedAt" to u.updatedAt
                                )
                                firestore.collection("users").document(storeUid).collection("staff")
                                    .document(u.id)
                                    .set(staffDoc, SetOptions.merge())
                                    .await()
                            }
                            val latestUser = localDb.userDao().getUserById(u.id)
                            if (latestUser == null || latestUser.updatedAt == u.updatedAt) {
                                localDb.userDao().updateUser(u.copy(syncStatus = SyncStatus.SYNCED))
                            }
                            syncedCount++
                        } catch (e: Throwable) {
                            Log.w(TAG, "Error pushing staff ${u.id}", e)
                            lastPushError = e.localizedMessage
                        }
                    }
                }

                // 7. Sync Recent Audit Logs (F-10) with dedicated retry watermark
                if (pushPasses == 1) {
                    try {
                        val syncMetaPrefs = context.getSharedPreferences("khatawise_sync_meta", Context.MODE_PRIVATE)
                        val auditWatermarkKey = "last_audit_log_sync_ms_$storeUid"
                        val lastAuditSync = syncMetaPrefs.getLong(auditWatermarkKey, 0L)
                        val recentLogs = localDb.billAuditLogDao().getRecentAuditLogsList()
                            .filter { it.timestamp >= (lastAuditSync - 60_000L).coerceAtLeast(0L) }
                        var auditPushFailed = false
                        var maxPushedTs = lastAuditSync
                        for (log in recentLogs) {
                            try {
                                val logDoc = hashMapOf<String, Any>(
                                    "id" to log.id,
                                    "saleId" to log.saleId,
                                    "customerId" to log.customerId,
                                    "customerName" to log.customerName,
                                    "productName" to log.productName,
                                    "actionType" to log.actionType,
                                    "previousSummary" to log.previousSummary,
                                    "newSummary" to log.newSummary,
                                    "reason" to log.reason,
                                    "performedByUserId" to log.performedByUserId,
                                    "performedByUserName" to log.performedByUserName,
                                    "timestamp" to log.timestamp
                                )
                                firestore.collection("users").document(storeUid).collection("audit_logs")
                                    .document(log.id)
                                    .set(logDoc, SetOptions.merge())
                                    .await()
                                if (log.timestamp > maxPushedTs) maxPushedTs = log.timestamp
                            } catch (e: Throwable) {
                                Log.w(TAG, "Error pushing audit log ${log.id}", e)
                                auditPushFailed = true
                            }
                        }
                        if (!auditPushFailed && maxPushedTs > lastAuditSync) {
                            syncMetaPrefs.edit().putLong(auditWatermarkKey, maxPushedTs).apply()
                        }
                    } catch (_: Throwable) {}
                }
            } while (pendingSyncRequested && pushPasses < 3)

            if (lastPushError != null) {
                val err = FirestoreSyncState.Error(lastPushError ?: "Sync failed")
                _syncState.value = err
                return@withContext err
            }

            localDb.settingsDao().ensureDefaultSettings()
            localDb.settingsDao().updateLastSyncTime(System.currentTimeMillis())

            if (syncedCount > 0) {
                try {
                    com.example.callerpopup.CallerPhoneIndexStore.getInstance(context).rebuildFromDatabaseAsync()
                } catch (_: Throwable) {}
            }

            val success = FirestoreSyncState.Success(syncedCount)
            _syncState.value = success
            success
        } catch (e: Throwable) {
            Log.e(TAG, "Firestore sync error", e)
            val err = FirestoreSyncState.Error(e.localizedMessage ?: "Sync failed")
            _syncState.value = err
            err
        } finally {
            syncMutex.unlock()
        }
    }

    /**
     * Checks Firestore for any shop registered under the signed-in Admin ID (`users/{adminUid}`).
     * Uses Source.SERVER first so fresh logins always see authoritative cloud registration state,
     * falling back to cached data if temporarily offline.
     */
    suspend fun lookupRegisteredShopsForAdmin(
        adminUid: String,
        accountEmail: String,
        accountDisplayName: String
    ): AdminShopLookupOutcome = withContext(Dispatchers.IO) {
        if (adminUid.isBlank()) {
            return@withContext AdminShopLookupOutcome.NotRegistered
        }
        val firestore = db ?: return@withContext AdminShopLookupOutcome.Error(
            "Cloud sync service is not ready on this device."
        )

        try {
            val userDocRef = firestore.collection("users").document(adminUid)
            val snapshot = try {
                userDocRef.get(Source.SERVER).await()
            } catch (serverErr: Throwable) {
                Log.w(TAG, "Server lookup failed, checking default cache: ${serverErr.message}")
                try {
                    val fallback = userDocRef.get(Source.DEFAULT).await()
                    if (!fallback.exists()) {
                        return@withContext AdminShopLookupOutcome.Error(
                            serverErr.localizedMessage ?: "Unable to reach cloud server. Please check your internet connection."
                        )
                    }
                    fallback
                } catch (_: Throwable) {
                    return@withContext AdminShopLookupOutcome.Error(
                        serverErr.localizedMessage ?: "Unable to reach cloud server. Please check your internet connection."
                    )
                }
            }

            if (!snapshot.exists()) {
                return@withContext AdminShopLookupOutcome.NotRegistered
            }

            val rawData = snapshot.data?.toMutableMap() ?: mutableMapOf()
            if (!rawData.containsKey("updatedAt") || (rawData["updatedAt"] as? Number)?.toLong() == 0L) {
                val tsMillis = snapshot.safeLong("lastSyncedAt") ?: 0L
                if (tsMillis > 0L) {
                    rawData["updatedAt"] = tsMillis
                }
            }

            var parsed = AdminFreshLoginLogic.parseRegisteredShopFromMap(
                adminUid = adminUid,
                data = rawData,
                accountEmail = accountEmail,
                accountDisplayName = accountDisplayName,
                hasExistingBusinessData = false
            )

            // If the profile doc only has a default placeholder name and blank metadata,
            // verify whether any real business data exists under this adminUid before treating it as unregistered.
            if (parsed == null) {
                val hasBusinessData = runCatching {
                    val hasCustomers = !userDocRef.collection("customers").limit(1).get().await().isEmpty
                    val hasInventory = hasCustomers || !userDocRef.collection("inventory").limit(1).get().await().isEmpty
                    hasInventory || !userDocRef.collection("transactions").limit(1).get().await().isEmpty
                }.getOrDefault(false)

                if (hasBusinessData) {
                    parsed = AdminFreshLoginLogic.parseRegisteredShopFromMap(
                        adminUid = adminUid,
                        data = rawData,
                        accountEmail = accountEmail,
                        accountDisplayName = accountDisplayName,
                        hasExistingBusinessData = true
                    )
                }
            }

            if (parsed != null) {
                AdminShopLookupOutcome.Found(listOf(parsed))
            } else {
                AdminShopLookupOutcome.NotRegistered
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Error looking up registered shops for admin $adminUid", e)
            AdminShopLookupOutcome.Error(
                e.localizedMessage ?: "Unable to check registered shops right now."
            )
        }
    }

    /**
     * Permanently deletes the Admin's shop data from Firestore (all subcollections, active pairings,
     * and the root `users/{adminUid}` document) while pausing realtime listeners and sync.
     */
    suspend fun deleteShopCloudData(adminUid: String): ShopCloudDeleteResult = withContext(Dispatchers.IO) {
        if (adminUid.isBlank()) {
            return@withContext ShopCloudDeleteResult.Error("Missing Admin ID for shop deletion.")
        }
        val currentUser = auth?.currentUser
            ?: return@withContext ShopCloudDeleteResult.Error(
                "Please sign in with your Admin Google account and connect to the internet to delete your shop."
            )
        if (currentUser.uid != adminUid) {
            return@withContext ShopCloudDeleteResult.Error(
                "Only the shop owner's Google account can permanently delete this shop."
            )
        }
        val firestore = db ?: return@withContext ShopCloudDeleteResult.Error(
            "Cloud sync service is not ready on this device."
        )

        isDeletingShop = true
        stopAndResetSyncState()
        try {
            syncMutex.withLock {
                val userDocRef = firestore.collection("users").document(adminUid)
                var totalDeleted = 0
                var auditLogsSkipped = false

                suspend fun deleteRefsInBatches(refs: List<com.google.firebase.firestore.DocumentReference>): Int {
                    var deleted = 0
                    for (chunk in refs.chunked(400)) {
                        val batch = firestore.batch()
                        chunk.forEach { batch.delete(it) }
                        batch.commit().await()
                        deleted += chunk.size
                    }
                    return deleted
                }

                // 1. Delete all mutable business subcollections first
                val subcollections = listOf(
                    "customers",
                    "transactions",
                    "inventory",
                    "bills",
                    "suppliers",
                    "staff"
                )
                for (name in subcollections) {
                    val colRef = userDocRef.collection(name)
                    while (true) {
                        val snap = colRef.limit(400).get(Source.SERVER).await()
                        if (snap.isEmpty) break
                        totalDeleted += deleteRefsInBatches(snap.documents.map { it.reference })
                    }
                }

                // 2. Delete all pairing codes issued for this shop
                while (true) {
                    val pairingSnap = firestore.collection("pairings")
                        .whereEqualTo("adminUid", adminUid)
                        .limit(400)
                        .get(Source.SERVER)
                        .await()
                    if (pairingSnap.isEmpty) break
                    totalDeleted += deleteRefsInBatches(pairingSnap.documents.map { it.reference })
                }

                // 3. Delete audit_logs (gracefully note if older deployed rules still deny delete)
                try {
                    val auditRef = userDocRef.collection("audit_logs")
                    while (true) {
                        val auditSnap = auditRef.limit(400).get(Source.SERVER).await()
                        if (auditSnap.isEmpty) break
                        totalDeleted += deleteRefsInBatches(auditSnap.documents.map { it.reference })
                    }
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        Log.w(TAG, "audit_logs delete denied by deployed Firestore rules; deploy updated firestore.rules to purge audit history.")
                        auditLogsSkipped = true
                    } else {
                        throw e
                    }
                }

                // 4. Delete the root shop profile document so fresh login shows "No shop registered"
                userDocRef.delete().await()
                totalDeleted += 1

                ShopCloudDeleteResult.Success(
                    deletedCount = totalDeleted,
                    auditLogsSkippedDueToRules = auditLogsSkipped
                )
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to delete shop cloud data for $adminUid", e)
            val message = when (e) {
                is FirebaseFirestoreException -> when (e.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Permission denied while deleting cloud shop data. Make sure you are signed in as the shop Admin."
                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        "No internet connection. Shop data was not deleted—please connect and try again."
                    else -> e.localizedMessage ?: "Cloud deletion failed."
                }
                else -> e.localizedMessage ?: "Unable to delete shop data from the cloud. Please check your internet connection."
            }
            ShopCloudDeleteResult.Error(message)
        } finally {
            isDeletingShop = false
        }
    }

    /**
     * Immediately persists a newly registered shop profile to Firestore with a fresh `updatedAt`
     * timestamp so subsequent sync pulls never overwrite it with older cloud metadata.
     * When [replaceExisting] is true, replaces the document cleanly instead of merging stale shop fields.
     */
    suspend fun pushRegisteredShopProfileNow(
        adminUid: String,
        shopName: String,
        ownerName: String,
        accountEmail: String,
        shopPhone: String,
        shopAddress: String,
        shopGstin: String,
        shopUpiId: String,
        watchThreshold: Double,
        criticalThreshold: Double,
        replaceExisting: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val firestore = db ?: return@withContext
        if (adminUid.isBlank()) return@withContext
        val now = System.currentTimeMillis()
        try {
            val storeData = hashMapOf<String, Any>(
                "storeName" to shopName.trim().ifBlank { "KhataWise Store" },
                "shopName" to shopName.trim().ifBlank { "KhataWise Store" },
                "ownerName" to ownerName.trim().ifBlank { "Store Owner" },
                "email" to accountEmail.trim(),
                "shopAddress" to shopAddress.trim(),
                "shopPhone" to shopPhone.trim(),
                "phone" to shopPhone.trim(),
                "shopGstin" to shopGstin.trim(),
                "shopUpiId" to shopUpiId.trim(),
                "watchThreshold" to watchThreshold,
                "criticalThreshold" to criticalThreshold,
                "updatedAt" to now,
                "lastSyncedAt" to FieldValue.serverTimestamp()
            )
            if (replaceExisting) {
                storeData["upiAccountsJson"] = ""
                storeData["nextBillNumber"] = 1001
                lastFullPullStoreUid = null
                lastFullPullEpochMs = 0L
                firestore.collection("users").document(adminUid)
                    .set(storeData)
                    .await()
            } else {
                firestore.collection("users").document(adminUid)
                    .set(storeData, SetOptions.merge())
                    .await()
            }
            localDb.settingsDao().ensureDefaultSettings()
            localDb.settingsDao().updateLastSyncTime(now)
        } catch (e: Throwable) {
            Log.w(TAG, "Error pushing newly registered shop profile", e)
        }
    }

    private suspend fun reconcileNextBillNumberFromLocalSales() {
        try {
            localDb.settingsDao().ensureDefaultSettings()
            val current = localDb.settingsDao().getSettings()
            val allSales = localDb.saleDao().getAllSalesListIncludingDeleted()
            val reconciled = com.example.model.computeNextSequentialBillNumber(
                existingSales = allSales,
                storedNextBillNumber = current?.nextBillNumber
            )
            if (reconciled > (current?.nextBillNumber ?: 1001)) {
                localDb.settingsDao().updateNextBillNumber(reconciled)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Error reconciling nextBillNumber from synced sales", e)
        }
    }
}
