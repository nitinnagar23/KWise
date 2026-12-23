package com.example.data.repository

import android.content.Context
import com.example.data.AppDatabase
import com.example.model.AppSettings
import com.example.model.BillAuditLog
import com.example.model.BillData
import com.example.model.BillItem
import com.example.model.Customer
import com.example.model.EstimateDraft
import com.example.model.PaymentEntry
import com.example.model.PaymentStatus
import com.example.model.Permission
import com.example.model.Product
import com.example.model.PurchaseEntry
import com.example.model.PurchaseInvoice
import com.example.model.PurchaseInvoiceItem
import com.example.model.Role
import com.example.model.RoleChangeLog
import com.example.model.SaleEntry
import com.example.model.SupplierKhataSummary
import com.example.model.SupplierLedgerEntry
import com.example.model.SupplierPayment
import com.example.model.SyncStatus
import com.example.model.User
import com.example.model.can
import com.example.model.canEditCustomerBasic
import com.example.model.requirePermission
import androidx.room.withTransaction
import com.example.util.CurrencyUtils
import com.example.util.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import java.util.UUID

data class SaleItemRequest(
    val productId: String,
    val bags: Int,
    val looseKg: BigDecimal,
    val customBagPrice: BigDecimal? = null,
    val customLoosePricePerKg: BigDecimal? = null,
    val lineDiscountAmount: BigDecimal = BigDecimal.ZERO
)

data class PurchaseInvoiceItemRequest(
    val productId: String,
    val bags: Int = 0,
    val looseKg: BigDecimal = BigDecimal.ZERO,
    val customBagPrice: BigDecimal? = null,
    val customPricePerKg: BigDecimal? = null
)

sealed class ShopDeleteOutcome {
    data class Success(val auditLogsSkippedDueToRules: Boolean = false) : ShopDeleteOutcome()
    data class Error(val message: String) : ShopDeleteOutcome()
}

class CattleFeedRepository(private val context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val userDao = db.userDao()
    private val customerDao = db.customerDao()
    private val productDao = db.productDao()
    private val saleDao = db.saleDao()
    private val paymentDao = db.paymentDao()
    private val purchaseDao = db.purchaseDao()
    private val purchaseInvoiceDao = db.purchaseInvoiceDao()
    private val supplierPaymentDao = db.supplierPaymentDao()
    private val settingsDao = db.settingsDao()
    private val roleChangeLogDao = db.roleChangeLogDao()
    private val billAuditLogDao = db.billAuditLogDao()
    private val estimateDraftDao = db.estimateDraftDao()

    val allUsers: Flow<List<User>> = userDao.getAllUsers().catch { emit(emptyList()) }
    val allCustomers: Flow<List<Customer>> = customerDao.getAllCustomers().catch { emit(emptyList()) }
    val customersWithUdhari: Flow<List<Customer>> = customerDao.getCustomersWithUdhari().catch { emit(emptyList()) }
    val allProducts: Flow<List<Product>> = productDao.getAllProducts().catch { emit(emptyList()) }
    val allSales: Flow<List<SaleEntry>> = saleDao.getAllSales().catch { emit(emptyList()) }
    val allPayments: Flow<List<PaymentEntry>> = paymentDao.getAllPayments().catch { emit(emptyList()) }
    val allPurchases: Flow<List<PurchaseEntry>> = purchaseDao.getAllPurchases().catch { emit(emptyList()) }
    val allPurchaseInvoices: Flow<List<PurchaseInvoice>> = purchaseInvoiceDao.getAllInvoices().catch { emit(emptyList()) }
    val allSupplierPayments: Flow<List<SupplierPayment>> = supplierPaymentDao.getAllPayments().catch { emit(emptyList()) }
    val settingsFlow: Flow<AppSettings?> = settingsDao.observeSettings().catch { emit(AppSettings()) }
    suspend fun getSettingsOnce(): AppSettings? = withContext(Dispatchers.IO) {
        runCatching { settingsDao.getSettings() }.getOrNull()
    }
    val allBillAuditLogs: Flow<List<BillAuditLog>> = billAuditLogDao.getAllAuditLogs().catch { emit(emptyList()) }
    val allEstimateDrafts: Flow<List<EstimateDraft>> = estimateDraftDao.getAllDrafts().catch { emit(emptyList()) }

    suspend fun saveEstimateDraft(draft: EstimateDraft) = withContext(Dispatchers.IO) {
        estimateDraftDao.insertDraft(draft.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteEstimateDraft(draftId: String) = withContext(Dispatchers.IO) {
        estimateDraftDao.deleteDraft(draftId)
    }

    suspend fun getCustomerById(customerId: String): Customer? = withContext(Dispatchers.IO) {
        customerDao.getCustomerById(customerId)
    }

    suspend fun getOrCreateWalkInCustomer(createdByUserId: String = ""): Customer = withContext(Dispatchers.IO) {
        val walkInId = "walk_in_customer"
        val existing = customerDao.getCustomerById(walkInId)
        if (existing != null) {
            if (!existing.isDeleted) return@withContext existing
            val restored = existing.copy(
                isDeleted = false,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING
            )
            customerDao.insertCustomer(restored)
            return@withContext restored
        }
        val walkIn = Customer(
            id = walkInId,
            name = "Walk-in Customer",
            phone = "",
            village = "Walk-in",
            creditLimit = BigDecimal.ZERO,
            createdByUserId = createdByUserId
        )
        customerDao.insertCustomer(walkIn)
        walkIn
    }

    val supplierSummaries: Flow<List<SupplierKhataSummary>> = combine(
        allPurchaseInvoices,
        allSupplierPayments
    ) { invoices, payments ->
        val supplierMap = mutableMapOf<String, SupplierKhataSummary>()

        for (inv in invoices) {
            if (inv.isDeleted) continue
            val name = inv.wholesalerName.trim()
            if (name.isBlank()) continue
            val key = name.lowercase(Locale.ROOT)
            val current = supplierMap[key] ?: SupplierKhataSummary(
                wholesalerName = name,
                wholesalerPhone = inv.wholesalerPhone
            )
            val phone = if (current.wholesalerPhone.isBlank() && inv.wholesalerPhone.isNotBlank()) inv.wholesalerPhone else current.wholesalerPhone
            val totalPurchases = current.totalPurchases.add(inv.totalInvoiceCost)
            val totalPaid = current.totalPaid.add(inv.paidAmount)
            val lastDate = maxOf(current.lastTransactionDate, inv.date)
            supplierMap[key] = current.copy(
                wholesalerPhone = phone,
                totalPurchases = totalPurchases,
                totalPaid = totalPaid,
                invoiceCount = current.invoiceCount + 1,
                lastTransactionDate = lastDate
            )
        }

        for (pay in payments) {
            if (pay.isDeleted) continue
            val name = pay.wholesalerName.trim()
            if (name.isBlank()) continue
            val key = name.lowercase(Locale.ROOT)
            val current = supplierMap[key] ?: SupplierKhataSummary(wholesalerName = name)
            val totalPaid = current.totalPaid.add(pay.amount)
            val lastDate = maxOf(current.lastTransactionDate, pay.date)
            supplierMap[key] = current.copy(
                totalPaid = totalPaid,
                lastTransactionDate = lastDate
            )
        }

        supplierMap.values.map { summary ->
            val balance = summary.totalPurchases.subtract(summary.totalPaid)
            summary.copy(balancePayable = balance)
        }.sortedByDescending { it.balancePayable }
    }

    private val sessionPrefs = context.applicationContext.getSharedPreferences(
        "khatawise_session_prefs",
        Context.MODE_PRIVATE
    )

    private val _cachedActiveUser = kotlinx.coroutines.flow.MutableStateFlow<User?>(null)

    val activeUserFlow: Flow<User?> = combine(
        settingsDao.observeSettings().catch { emit(null) }.flatMapLatest { settings ->
            val uid = when {
                settings != null -> settings.activeUserId?.takeIf { it.isNotBlank() }
                else -> sessionPrefs.getString("active_user_id", null)?.takeIf { it.isNotBlank() }
            }
            if (uid != null) {
                userDao.observeUserById(uid).catch { emit(null) }
            } else {
                flowOf(null)
            }
        },
        _cachedActiveUser
    ) { dbUser, cached ->
        val candidate = dbUser ?: cached
        if (candidate != null && !candidate.isDeleted && candidate.isActive) candidate else null
    }.catch {
        val c = _cachedActiveUser.value
        emit(if (c != null && !c.isDeleted && c.isActive) c else null)
    }

    suspend fun getActiveUser(): User? = withContext(Dispatchers.IO) {
        try {
            val settings = settingsDao.getSettings()
            val settingsUid = settings?.activeUserId?.takeIf { it.isNotBlank() }
            val fallbackUid = if (settings == null) {
                sessionPrefs.getString("active_user_id", null)?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            val uid = settingsUid ?: fallbackUid
            if (uid == null) {
                _cachedActiveUser.value = null
                sessionPrefs.edit().remove("active_user_id").apply()
                return@withContext null
            }
            val u = userDao.getUserById(uid)
            if (u == null || u.isDeleted || !u.isActive) {
                _cachedActiveUser.value = null
                sessionPrefs.edit().remove("active_user_id").apply()
                return@withContext null
            }
            _cachedActiveUser.value = u
            if (settingsUid != u.id) {
                runCatching {
                    settingsDao.ensureDefaultSettings()
                    settingsDao.updateActiveUserId(u.id)
                }
            }
            if (sessionPrefs.getString("active_user_id", null) != u.id) {
                sessionPrefs.edit().putString("active_user_id", u.id).apply()
            }
            u
        } catch (_: Throwable) {
            val c = _cachedActiveUser.value
            if (c != null && !c.isDeleted && c.isActive) c else null
        }
    }

    suspend fun setActiveUser(userId: String) = withContext(Dispatchers.IO) {
        try {
            sessionPrefs.edit().putString("active_user_id", userId).apply()
            settingsDao.ensureDefaultSettings()
            settingsDao.updateActiveUserId(userId)
            val u = userDao.getUserById(userId)
            if (u != null) {
                _cachedActiveUser.value = u
            }
        } catch (_: Throwable) {}
    }

    suspend fun clearActiveUserSession() = withContext(Dispatchers.IO) {
        _cachedActiveUser.value = null
        sessionPrefs.edit().remove("active_user_id").commit()
        try {
            com.example.PashuAaharApp.instance.firestoreSyncEngine.stopAndResetSyncState()
            settingsDao.ensureDefaultSettings()
            settingsDao.updateActiveUserId(null)
        } catch (_: Throwable) {}
    }

    suspend fun resetLocalShopProfileForNewRegistration() = withContext(Dispatchers.IO) {
        wipeLocalShopDataInternal(clearSecurityPrefs = true, signOutGoogle = false)
    }

    suspend fun setupInitialAdmin(name: String, pin: String): User = withContext(Dispatchers.IO) {
        val user = User(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            role = Role.ADMINISTRATOR,
            pinHash = if (pin.isNotEmpty()) SecurityUtils.hashPin(pin) else "",
            isActive = true,
            syncStatus = SyncStatus.PENDING
        )
        userDao.insertUser(user)
        setActiveUser(user.id)
        user
    }

    private fun triggerAutoSync() {
        try {
            val extraPrefs = com.example.ui.settings.SettingsExtraPrefsStore(context.applicationContext)
            if (!shouldRunAutoSync(
                    autoSync = extraPrefs.autoSync,
                    wifiOnly = extraPrefs.syncWifiOnly,
                    isWifiConnected = isWifiOrUnmeteredConnected(context.applicationContext)
                )
            ) {
                return
            }
            com.example.PashuAaharApp.instance.firestoreSyncEngine.triggerSync()
        } catch (_: Exception) {}
    }

    suspend fun insertUser(user: User): User = withContext(Dispatchers.IO) {
        val existingById = userDao.getUserById(user.id)
        val existingByEmail = if (user.email.isNotBlank()) userDao.getUserByEmail(user.email)?.takeIf { !it.isDeleted } else null

        val target = existingById ?: existingByEmail
        val finalUser = if (target != null) {
            if (target.id != user.id) {
                userDao.softDeleteUser(target.id)
            }
            target.copy(
                id = user.id,
                name = user.name,
                role = user.role,
                email = if (user.email.isNotBlank()) user.email else target.email,
                phone = if (user.phone.isNotBlank()) user.phone else target.phone,
                deviceInfo = if (user.deviceInfo.isNotBlank()) user.deviceInfo else target.deviceInfo,
                lastActiveAt = maxOf(user.lastActiveAt, target.lastActiveAt),
                pinHash = if (user.pinHash.isNotBlank()) user.pinHash else target.pinHash,
                isActive = user.isActive,
                isDeleted = user.isDeleted,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING
            )
        } else {
            user.copy(isActive = true, isDeleted = false)
        }
        userDao.insertUser(finalUser)
        triggerAutoSync()
        finalUser
    }

    suspend fun getActiveUsersList(): List<User> = withContext(Dispatchers.IO) {
        userDao.getActiveUsers()
    }

    suspend fun getUserById(userId: String): User? = withContext(Dispatchers.IO) {
        userDao.getUserById(userId)
    }

    private suspend fun resolveEffectiveRoleOrFailClosed(
        explicitRole: Role? = null,
        explicitUser: User? = null,
        lookupUserId: String? = null
    ): Role? {
        if (explicitRole != null) return explicitRole
        if (explicitUser != null) return explicitUser.role
        if (!lookupUserId.isNullOrBlank()) {
            userDao.getUserById(lookupUserId)?.let { return it.role }
        }
        getActiveUser()?.let { return it.role }
        return if (userDao.getActiveUsers().isEmpty()) Role.ADMINISTRATOR else null
    }

    private suspend fun resolveActorRole(explicitRole: Role? = null, explicitUser: User? = null): Role? {
        return resolveEffectiveRoleOrFailClosed(explicitRole = explicitRole, explicitUser = explicitUser)
    }

    private suspend fun enforceActiveUserPermission(
        permission: Permission,
        explicitUser: User? = null,
        explicitRole: Role? = null
    ) {
        val role = resolveEffectiveRoleOrFailClosed(explicitRole = explicitRole, explicitUser = explicitUser)
        requirePermission(role, permission)
    }

    suspend fun addStaffMember(name: String, role: Role, currentAdmin: User): User = withContext(Dispatchers.IO) {
        requirePermission(currentAdmin.role, Permission.MANAGE_STAFF)
        val newUserId = UUID.randomUUID().toString()
        val user = User(
            id = newUserId,
            name = name.trim(),
            role = role,
            pinHash = "",
            isActive = true,
            syncStatus = SyncStatus.PENDING
        )
        userDao.insertUser(user)

        roleChangeLogDao.insertLog(
            RoleChangeLog(
                targetUserId = user.id,
                targetUserName = user.name,
                oldRole = null,
                newRole = role,
                changedByUserId = currentAdmin.id,
                changedByUserName = currentAdmin.name
            )
        )

        triggerAutoSync()
        user
    }

    private suspend fun countActiveAdministrators(): Int {
        return userDao.getActiveUsers().count { it.role == Role.ADMINISTRATOR }
    }

    suspend fun changeStaffRole(targetUser: User, newRole: Role, adminUser: User) = withContext(Dispatchers.IO) {
        requirePermission(adminUser.role, Permission.MANAGE_STAFF)
        if (targetUser.role == Role.ADMINISTRATOR && newRole != Role.ADMINISTRATOR) {
            if (targetUser.id == adminUser.id) {
                throw IllegalStateException("You cannot demote your own Admin account")
            }
            if (targetUser.isActive && countActiveAdministrators() <= 1) {
                throw IllegalStateException("Cannot demote the last active Admin account")
            }
        }
        val oldRole = targetUser.role
        val updated = targetUser.copy(
            role = newRole,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        userDao.updateUser(updated)
        roleChangeLogDao.insertLog(
            RoleChangeLog(
                targetUserId = targetUser.id,
                targetUserName = targetUser.name,
                oldRole = oldRole,
                newRole = newRole,
                changedByUserId = adminUser.id,
                changedByUserName = adminUser.name
            )
        )
        triggerAutoSync()
    }

    suspend fun toggleUserActiveStatus(user: User, actor: User? = null) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.MANAGE_STAFF, actor)
        val currentActor = actor ?: getActiveUser()
        if (user.isActive) {
            if (currentActor != null && currentActor.id == user.id) {
                throw IllegalStateException("You cannot deactivate your own account")
            }
            if (user.role == Role.ADMINISTRATOR && countActiveAdministrators() <= 1) {
                throw IllegalStateException("Cannot deactivate the last active Admin account")
            }
        }
        val updated = user.copy(
            isActive = !user.isActive,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        userDao.updateUser(updated)
        triggerAutoSync()
    }

    private suspend fun canonicalizeVillageName(rawVillage: String): String {
        val normalized = rawVillage.trim().replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return ""
        val existingVillages = try {
            customerDao.getDistinctSavedVillages()
        } catch (_: Throwable) {
            emptyList()
        }
        val matched = existingVillages
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .firstOrNull { it.equals(normalized, ignoreCase = true) }
        return matched ?: normalized
    }

    suspend fun saveCustomer(
        customer: Customer,
        actor: User? = null,
        actorRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        val currentActor = actor ?: getActiveUser()
        val role = resolveEffectiveRoleOrFailClosed(explicitRole = actorRole, explicitUser = currentActor)
        val existing = customerDao.getCustomerById(customer.id)
        if (existing == null) {
            requirePermission(role, Permission.ADD_CUSTOMER)
            if (customer.creditLimit.compareTo(BigDecimal.ZERO) > 0 && !can(role, Permission.EDIT_CREDIT_LIMIT)) {
                throw SecurityException("Only Admin can set customer credit limit")
            }
        } else {
            if (existing.creditLimit.compareTo(customer.creditLimit) != 0 && !can(role, Permission.EDIT_CREDIT_LIMIT)) {
                throw SecurityException("Only Admin can modify customer credit limit")
            }
            if (!can(role, Permission.EDIT_CUSTOMER_FULL)) {
                if (currentActor == null || !canEditCustomerBasic(currentActor, existing)) {
                    throw SecurityException("Staff can only edit customers they created")
                }
                if (existing.totalUdhari.compareTo(customer.totalUdhari) != 0 || existing.promiseDate != customer.promiseDate) {
                    throw SecurityException("Staff can only edit customer name, phone, and village")
                }
            }
        }
        val canonicalVillage = canonicalizeVillageName(customer.village)
        customerDao.insertCustomer(
            customer.copy(
                village = canonicalVillage,
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (existing != null && existing.creditLimit.compareTo(customer.creditLimit) != 0) {
            val actorUser = currentActor ?: User(id = "admin", name = "Admin", role = role ?: Role.ADMINISTRATOR, pinHash = "")
            billAuditLogDao.insertAuditLog(
                BillAuditLog(
                    saleId = customer.id,
                    customerId = customer.id,
                    customerName = customer.name,
                    productName = "Credit limit",
                    actionType = "CUSTOMER_EDIT",
                    previousSummary = CurrencyUtils.formatInr(existing.creditLimit),
                    newSummary = CurrencyUtils.formatInr(customer.creditLimit),
                    reason = "Credit limit ${CurrencyUtils.formatInr(existing.creditLimit)} → ${CurrencyUtils.formatInr(customer.creditLimit)}",
                    performedByUserId = actorUser.id,
                    performedByUserName = actorUser.name
                )
            )
        }
        try {
            com.example.callerpopup.CallerPhoneIndexStore.getInstance(com.example.PashuAaharApp.instance)
                .rebuildFromDatabaseAsync()
        } catch (_: Throwable) {}
        triggerAutoSync()
    }

    suspend fun updateCustomerDetails(
        customerId: String,
        name: String,
        phone: String,
        village: String,
        creditLimit: BigDecimal? = null,
        actor: User? = null
    ) = withContext(Dispatchers.IO) {
        val existing = customerDao.getCustomerById(customerId)
            ?: throw IllegalArgumentException("Customer not found")
        val currentActor = actor ?: getActiveUser()
        val effectiveRole = resolveEffectiveRoleOrFailClosed(explicitUser = currentActor)
        if (!can(effectiveRole, Permission.EDIT_CUSTOMER_FULL) &&
            (currentActor == null || !canEditCustomerBasic(currentActor, existing))
        ) {
            throw SecurityException("Not allowed to edit this customer")
        }
        if (creditLimit != null && creditLimit.compareTo(existing.creditLimit) != 0 &&
            !can(effectiveRole, Permission.EDIT_CREDIT_LIMIT)
        ) {
            throw SecurityException("Only Admin can modify customer credit limit")
        }
        val canonicalVillage = canonicalizeVillageName(village)
        val updated = existing.copy(
            name = name.trim(),
            phone = phone.trim(),
            village = canonicalVillage,
            creditLimit = if (creditLimit != null && can(effectiveRole, Permission.EDIT_CREDIT_LIMIT)) {
                creditLimit
            } else {
                existing.creditLimit
            },
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        customerDao.insertCustomer(updated)
        try {
            com.example.callerpopup.CallerPhoneIndexStore.getInstance(com.example.PashuAaharApp.instance)
                .rebuildFromDatabaseAsync()
        } catch (_: Throwable) {}
        triggerAutoSync()
    }

    suspend fun deleteCustomer(customerId: String, actor: User? = null) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.EDIT_CUSTOMER_FULL, actor)
        val payerBills = saleDao.getSalesListByPayer(customerId).filter {
            !it.isDeleted && it.billStatus != "CANCELLED" && it.payerAmount > BigDecimal.ZERO
        }
        if (payerBills.isNotEmpty()) {
            val currentDue = recalculateCustomerUdhari(customerId, markPending = false)
            if (currentDue > BigDecimal.ZERO) {
                throw IllegalStateException("Cannot delete this customer while their payer due (${CurrencyUtils.formatInr(currentDue)}) is unpaid.")
            }
        }
        customerDao.softDeleteCustomer(customerId)
        runCatching {
            com.example.reminder.ReminderScheduler.cancelReminder(context.applicationContext, customerId)
        }
        try {
            // Guidelines §7: remove deleted customer's number from the index immediately
            com.example.callerpopup.CallerPhoneIndexStore.getInstance(com.example.PashuAaharApp.instance)
                .rebuildFromDatabaseNow()
        } catch (_: Throwable) {}
        triggerAutoSync()
    }

    suspend fun saveProduct(product: Product, actor: User? = null, performedByRole: Role? = null) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.EDIT_INVENTORY, actor, performedByRole)
        if (product.kgPerBag <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Bag weight (kgPerBag) must be greater than zero")
        }
        productDao.insertProduct(product.copy(syncStatus = SyncStatus.PENDING, updatedAt = System.currentTimeMillis()))
        triggerAutoSync()
    }

    suspend fun deleteProduct(productId: String, actor: User? = null, performedByRole: Role? = null) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.EDIT_INVENTORY, actor, performedByRole)
        productDao.softDeleteProduct(productId)
        triggerAutoSync()
    }

    /**
     * Records a Mixed-Unit Sale:
     * - Supports customized whole-bag rate (e.g. ₹1960/40kg) and custom loose per-kg rate (e.g. ₹50/kg)
     * - Validates and decrements Product stock atomically
     * - Stores snapshot of pricePerKgAtSale and costPerKgAtSale
     * - Recalculates Customer totalUdhari (preserving advance credit on overpayment)
     * - Generates shared BillData with sequential billNumber
     */
    suspend fun recordSale(
        customerId: String,
        productId: String,
        bags: Int,
        looseKg: BigDecimal,
        customPricePerKg: BigDecimal? = null,
        customBagPrice: BigDecimal? = null,
        customLoosePricePerKg: BigDecimal? = null,
        paidAmount: BigDecimal,
        soldByUserId: String,
        paymentMode: String = "CASH",
        customDateMillis: Long? = null
    ): Pair<SaleEntry, BillData> = withContext(Dispatchers.IO) {
        val result = recordMultiItemSale(
            customerId = customerId,
            items = listOf(
                SaleItemRequest(
                    productId = productId,
                    bags = bags,
                    looseKg = looseKg,
                    customBagPrice = customBagPrice,
                    customLoosePricePerKg = customLoosePricePerKg ?: customPricePerKg
                )
            ),
            paidAmount = paidAmount,
            soldByUserId = soldByUserId,
            paymentMode = paymentMode,
            customDateMillis = customDateMillis
        )
        Pair(result.first.first(), result.second)
    }

    /**
     * Records a multi-item sale in a single atomic transaction:
     * - Validates positive quantities/rates and checks aggregate per-product stock
     * - Assigns sequential billNumber from AppSettings
     * - Generates SaleEntry for each item and deducts stock
     * - Allocates paidAmount across items (preserving any overpayment as customer advance credit)
     * - Updates customer udhari balance once
     * - Returns all created sales and consolidated BillData
     */
    suspend fun recordMultiItemSale(
        customerId: String,
        items: List<SaleItemRequest>,
        paidAmount: BigDecimal,
        soldByUserId: String,
        performedByRole: Role? = null,
        paymentMode: String = "CASH",
        customDateMillis: Long? = null,
        customBillNumber: String? = null,
        shippingCharge: BigDecimal = BigDecimal.ZERO,
        billDiscountAmount: BigDecimal = BigDecimal.ZERO,
        billDiscountPercent: BigDecimal? = null,
        gstTaxAmount: BigDecimal = BigDecimal.ZERO,
        pricesIncludeGst: Boolean = false,
        dueDateMillis: Long? = null,
        isWalkInCash: Boolean = false,
        allowZeroStock: Boolean = false,
        payerCustomerId: String = "",
        payerAmount: BigDecimal = BigDecimal.ZERO
    ): Pair<List<SaleEntry>, BillData> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) {
            throw IllegalArgumentException("At least one item is required to record a sale")
        }
        if (paidAmount < BigDecimal.ZERO) {
            throw IllegalArgumentException("Paid amount cannot be negative")
        }
        if (payerAmount < BigDecimal.ZERO) {
            throw IllegalArgumentException("Payer amount cannot be negative")
        }
        val cleanPayerId = payerCustomerId.trim()
        val hasPayer = cleanPayerId.isNotBlank() || payerAmount > BigDecimal.ZERO
        if (hasPayer) {
            if (isWalkInCash) {
                throw IllegalArgumentException("Walk-in Cash customer cannot use a payer")
            }
            if (cleanPayerId.isBlank()) {
                throw IllegalArgumentException("Please select a payer")
            }
            if (cleanPayerId == customerId) {
                throw IllegalArgumentException("A customer cannot be their own payer")
            }
            if (payerAmount <= BigDecimal.ZERO) {
                throw IllegalArgumentException("Payer amount must be greater than zero")
            }
        }

        val user = userDao.getUserById(soldByUserId) ?: getActiveUser()
        val effectiveRole = resolveEffectiveRoleOrFailClosed(explicitRole = performedByRole, explicitUser = user)
        requirePermission(effectiveRole, Permission.CREATE_BILL)

        val normalizedPaymentMode = paymentMode.trim().uppercase(Locale.ROOT).ifBlank { "CASH" }

        val result = db.withTransaction {
            val customer = customerDao.getCustomerById(customerId)
                ?: throw IllegalArgumentException("Customer not found")
            val payerCustomer = if (hasPayer) {
                customerDao.getCustomerById(cleanPayerId)
                    ?: throw IllegalArgumentException("Payer customer not found")
            } else null
            val now = customDateMillis ?: System.currentTimeMillis()

            // First pass: validate inputs and aggregate requested weight per product across all lines
            val requestedKgByProduct = mutableMapOf<String, BigDecimal>()
            val productCache = mutableMapOf<String, Product>()

            for (itemReq in items) {
                if (itemReq.bags < 0 || itemReq.looseKg < BigDecimal.ZERO) {
                    throw IllegalArgumentException("Sale quantities cannot be negative")
                }
                if (itemReq.customBagPrice != null && itemReq.customBagPrice < BigDecimal.ZERO) {
                    throw IllegalArgumentException("Custom bag price cannot be negative")
                }
                if (itemReq.customLoosePricePerKg != null && itemReq.customLoosePricePerKg < BigDecimal.ZERO) {
                    throw IllegalArgumentException("Custom loose price cannot be negative")
                }

                val product = productCache.getOrPut(itemReq.productId) {
                    productDao.getProductById(itemReq.productId)
                        ?: throw IllegalArgumentException("Product not found: ${itemReq.productId}")
                }

                val bagWeight = product.safeKgPerBag.multiply(BigDecimal(itemReq.bags))
                val totalQuantityKg = bagWeight.add(itemReq.looseKg)
                    .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                if (totalQuantityKg <= BigDecimal.ZERO) {
                    throw IllegalArgumentException("Sale quantity for ${product.feedName} must be greater than zero")
                }

                requestedKgByProduct[product.id] = (requestedKgByProduct[product.id] ?: BigDecimal.ZERO).add(totalQuantityKg)
            }

            // Enforce stock availability per product unless shopkeeper confirmed selling zero/low stock
            if (!allowZeroStock) {
                for ((prodId, totalRequestedKg) in requestedKgByProduct) {
                    val product = productCache.getValue(prodId)
                    if (totalRequestedKg > product.currentStockKg) {
                        throw IllegalArgumentException(
                            "Insufficient stock for ${product.feedName}: requested ${CurrencyUtils.formatWeightKg(totalRequestedKg)}, available ${CurrencyUtils.formatWeightKg(product.currentStockKg)}"
                        )
                    }
                }
            }

            // Allocate sequential bill number atomically, reconciled against all existing sales
            settingsDao.ensureDefaultSettings()
            val currentSettings = settingsDao.getSettings()
            val allExistingSales = saleDao.getAllSalesListIncludingDeleted()
            val nextDefaultInt = com.example.model.computeNextSequentialBillNumber(
                existingSales = allExistingSales,
                storedNextBillNumber = currentSettings?.nextBillNumber
            )
            val cleanedCustomBill = customBillNumber?.trim()?.removePrefix("#")?.takeIf { it.isNotBlank() }
            val billNumber = cleanedCustomBill ?: nextDefaultInt.toString()
            val parsedBillInt = billNumber.toIntOrNull()?.takeIf { it in 1..99_999_999 }
            val nextToPersist = when {
                parsedBillInt != null && parsedBillInt >= nextDefaultInt -> parsedBillInt + 1
                cleanedCustomBill == null -> nextDefaultInt + 1
                else -> nextDefaultInt
            }
            if (nextToPersist > (currentSettings?.nextBillNumber ?: 1001)) {
                settingsDao.updateNextBillNumber(nextToPersist)
            }

            val runningStockByProduct = productCache.mapValues { it.value.currentStockKg }.toMutableMap()
            var calculatedSubtotal = BigDecimal.ZERO
            val createdSales = mutableListOf<SaleEntry>()
            val billItems = mutableListOf<BillItem>()

            for (itemReq in items) {
                val product = productCache.getValue(itemReq.productId)

                if (effectiveRole != null && !can(effectiveRole, Permission.OVERRIDE_BILL_RATE)) {
                    val hasCustomBagRate = itemReq.customBagPrice != null &&
                        itemReq.customBagPrice.compareTo(product.bagSellingPrice) != 0
                    val hasCustomLooseRate = itemReq.customLoosePricePerKg != null &&
                        itemReq.customLoosePricePerKg.compareTo(product.effectiveLooseRatePerKg) != 0
                    if (hasCustomBagRate || hasCustomLooseRate) {
                        throw SecurityException("Staff cannot override listed billing rates")
                    }
                }

                val bagWeight = product.safeKgPerBag.multiply(BigDecimal(itemReq.bags))
                val totalQuantityKg = bagWeight.add(itemReq.looseKg)
                    .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)

                val effectiveBagRate = itemReq.customBagPrice ?: product.bagSellingPrice
                val effectiveLooseRate = itemReq.customLoosePricePerKg ?: product.effectiveLooseRatePerKg

                val bagTotal = if (itemReq.bags > 0) effectiveBagRate.multiply(BigDecimal(itemReq.bags)) else BigDecimal.ZERO
                val looseTotal = if (itemReq.looseKg > BigDecimal.ZERO) effectiveLooseRate.multiply(itemReq.looseKg) else BigDecimal.ZERO
                val grossLinePrice = bagTotal.add(looseTotal)
                val clampedLineDiscount = itemReq.lineDiscountAmount.max(BigDecimal.ZERO).min(grossLinePrice)
                val itemSalePrice = grossLinePrice.subtract(clampedLineDiscount)
                    .max(BigDecimal.ZERO)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

                calculatedSubtotal = calculatedSubtotal.add(itemSalePrice)

                val effectivePricePerKg = if (totalQuantityKg > BigDecimal.ZERO) {
                    itemSalePrice.divide(totalQuantityKg, CurrencyUtils.MONEY_SCALE, RoundingMode.HALF_UP)
                } else effectiveLooseRate

                val costPerKg = product.averagePurchaseCostPerKg.setScale(4, RoundingMode.HALF_UP)

                val sale = SaleEntry(
                    id = UUID.randomUUID().toString(),
                    date = now,
                    customerId = customerId,
                    productId = itemReq.productId,
                    quantityKg = totalQuantityKg,
                    pricePerKgAtSale = effectivePricePerKg,
                    costPerKgAtSale = costPerKg,
                    totalSalePrice = itemSalePrice,
                    paidAmount = BigDecimal.ZERO,
                    udhariAmount = itemSalePrice,
                    paymentStatus = PaymentStatus.UNPAID,
                    soldByUserId = soldByUserId,
                    billNumber = billNumber,
                    paymentMode = normalizedPaymentMode,
                    syncStatus = SyncStatus.PENDING
                )
                createdSales.add(sale)

                // Deduct stock from running balance so duplicate product lines accumulate accurately
                val priorStock = runningStockByProduct[product.id] ?: product.currentStockKg
                val newStock = priorStock.subtract(totalQuantityKg).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                runningStockByProduct[product.id] = newStock
                productDao.updateProductStock(product.id, newStock.toPlainString())

                val displayUnitPrice = if (itemReq.bags > 0 && itemReq.looseKg <= BigDecimal.ZERO) {
                    effectiveBagRate.setScale(0, RoundingMode.HALF_UP)
                } else {
                    effectiveLooseRate.setScale(0, RoundingMode.HALF_UP)
                }

                billItems.add(
                    BillItem(
                        feedName = product.feedName.trim(),
                        bags = itemReq.bags,
                        looseKg = itemReq.looseKg,
                        totalKg = totalQuantityKg,
                        pricePerKg = effectivePricePerKg,
                        itemTotal = itemSalePrice,
                        unitPrice = displayUnitPrice,
                        lineDiscount = clampedLineDiscount.setScale(0, RoundingMode.HALF_UP)
                    )
                )
            }

            // Apply bill-level adjustments (shipping + exclusive GST - bill discount) across lines so excess discount is never dropped
            val gstToAddToTotal = if (pricesIncludeGst) BigDecimal.ZERO else gstTaxAmount.max(BigDecimal.ZERO)
            val netBillAdjustment = shippingCharge.max(BigDecimal.ZERO)
                .add(gstToAddToTotal)
                .subtract(billDiscountAmount.max(BigDecimal.ZERO))
            val adjustedBillTotal = calculatedSubtotal.add(netBillAdjustment)
                .max(BigDecimal.ZERO)
                .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            if (createdSales.isNotEmpty() && netBillAdjustment.compareTo(BigDecimal.ZERO) != 0) {
                if (netBillAdjustment > BigDecimal.ZERO) {
                    val lastIdx = createdSales.lastIndex
                    val lastSale = createdSales[lastIdx]
                    val adjustedLastTotal = lastSale.totalSalePrice.add(netBillAdjustment)
                        .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                    createdSales[lastIdx] = lastSale.copy(
                        totalSalePrice = adjustedLastTotal,
                        udhariAmount = adjustedLastTotal
                    )
                } else {
                    var remainingReduction = netBillAdjustment.negate()
                        .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                    for (idx in createdSales.lastIndex downTo 0) {
                        if (remainingReduction <= BigDecimal.ZERO) break
                        val sale = createdSales[idx]
                        val deduct = remainingReduction.min(sale.totalSalePrice)
                        val adjustedLineTotal = sale.totalSalePrice.subtract(deduct)
                            .max(BigDecimal.ZERO)
                            .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                        createdSales[idx] = sale.copy(
                            totalSalePrice = adjustedLineTotal,
                            udhariAmount = adjustedLineTotal
                        )
                        remainingReduction = remainingReduction.subtract(deduct).max(BigDecimal.ZERO)
                    }
                }
            }

            // Allocate payer amount first, then customer paid amount across line items (capped to bill total so rounding never creates phantom advance)
            val normalizedPayer = if (hasPayer) {
                payerAmount.min(adjustedBillTotal).max(BigDecimal.ZERO)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            } else {
                BigDecimal.ZERO.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            }
            val maxCustomerPayable = adjustedBillTotal.subtract(normalizedPayer).max(BigDecimal.ZERO)
            val normalizedPaid = paidAmount.max(BigDecimal.ZERO).min(maxCustomerPayable)
                .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            val overallUdhari = adjustedBillTotal
                .subtract(normalizedPayer)
                .subtract(normalizedPaid)
                .max(BigDecimal.ZERO)
                .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

            var remainingPayerToAllocate = normalizedPayer
            var remainingPaidToAllocate = normalizedPaid
            val finalSales = createdSales.map { s ->
                val payerForThis = if (!hasPayer) {
                    BigDecimal.ZERO.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                } else {
                    remainingPayerToAllocate.min(s.totalSalePrice)
                        .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                }
                remainingPayerToAllocate = remainingPayerToAllocate.subtract(payerForThis).max(BigDecimal.ZERO)

                val remainingAfterPayer = s.totalSalePrice.subtract(payerForThis).max(BigDecimal.ZERO)
                val paidForThis = remainingPaidToAllocate.min(remainingAfterPayer)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                remainingPaidToAllocate = remainingPaidToAllocate.subtract(paidForThis).max(BigDecimal.ZERO)

                val udhariForThis = s.totalSalePrice
                    .subtract(payerForThis)
                    .subtract(paidForThis)
                    .max(BigDecimal.ZERO)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                val coveredByPaidOrPayer = paidForThis.add(payerForThis)
                val status = when {
                    coveredByPaidOrPayer >= s.totalSalePrice -> PaymentStatus.PAID
                    coveredByPaidOrPayer > BigDecimal.ZERO -> PaymentStatus.PARTIAL
                    else -> PaymentStatus.UNPAID
                }
                s.copy(
                    paidAmount = paidForThis,
                    payerCustomerId = if (hasPayer) cleanPayerId else "",
                    payerAmount = payerForThis,
                    udhariAmount = udhariForThis,
                    paymentStatus = status
                )
            }

            for (sale in finalSales) {
                saleDao.insertSale(sale)
            }

            val newTotalUdhari = recalculateCustomerUdhariInternal(customerId)
            if (hasPayer && cleanPayerId.isNotBlank()) {
                recalculateCustomerUdhariInternal(cleanPayerId)
            }

            val billData = BillData(
                billNumber = billNumber,
                date = now,
                customerName = if (isWalkInCash) "Walk-in Cash" else customer.name,
                customerPhone = if (isWalkInCash) "" else customer.phone,
                customerVillage = if (isWalkInCash) "" else customer.village,
                items = billItems,
                subtotal = adjustedBillTotal,
                paidAmount = normalizedPaid,
                udhariAmount = overallUdhari,
                previousUdhari = if (isWalkInCash) BigDecimal.ZERO else customer.totalUdhari,
                newTotalUdhari = if (isWalkInCash) BigDecimal.ZERO else newTotalUdhari,
                staffName = user?.name ?: "Staff",
                itemsSubtotal = calculatedSubtotal.setScale(0, RoundingMode.HALF_UP),
                shippingCharge = shippingCharge.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP),
                billDiscountAmount = billDiscountAmount.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP),
                billDiscountPercent = billDiscountPercent,
                gstTaxAmount = gstTaxAmount.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP),
                gstInclusive = pricesIncludeGst,
                paymentMode = normalizedPaymentMode,
                dueDateMillis = dueDateMillis,
                customerFatherName = if (isWalkInCash) "" else customer.fatherName,
                isWalkInCash = isWalkInCash,
                payerCustomerId = if (hasPayer) cleanPayerId else "",
                payerName = payerCustomer?.name ?: "",
                payerAmount = normalizedPayer
            )

            Pair(finalSales, billData)
        }

        triggerAutoSync()
        result
    }

    suspend fun updateDailyRate(
        productId: String,
        bagPrice: BigDecimal?,
        looseRatePerKg: BigDecimal,
        actor: User? = null,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.EDIT_DAILY_RATES, actor, performedByRole)
        val product = productDao.getProductById(productId) ?: return@withContext
        val oldBagPrice = product.bagSellingPrice
        val oldLoosePrice = product.effectiveLooseRatePerKg
        val sellingPricePerKg = if (bagPrice != null && product.safeKgPerBag > BigDecimal.ONE && !product.isLooseOnly) {
            bagPrice.divide(product.safeKgPerBag, 4, RoundingMode.HALF_UP)
        } else {
            looseRatePerKg
        }
        productDao.updateDailyRates(productId, sellingPricePerKg, looseRatePerKg)

        val actorUser = actor ?: getActiveUser() ?: User(id = "admin", name = "Admin", role = performedByRole ?: Role.ADMINISTRATOR, pinHash = "")
        val newBagPrice = bagPrice ?: sellingPricePerKg.multiply(product.safeKgPerBag)
        val prevStr = if (!product.isLooseOnly && product.safeKgPerBag > BigDecimal.ONE) {
            "bag ${CurrencyUtils.formatInr(oldBagPrice)}"
        } else {
            "${CurrencyUtils.formatInr(oldLoosePrice)}/kg"
        }
        val newStr = if (!product.isLooseOnly && product.safeKgPerBag > BigDecimal.ONE) {
            CurrencyUtils.formatInr(newBagPrice)
        } else {
            "${CurrencyUtils.formatInr(looseRatePerKg)}/kg"
        }
        if (prevStr != "bag $newStr" && prevStr != newStr) {
            billAuditLogDao.insertAuditLog(
                BillAuditLog(
                    saleId = product.id,
                    customerId = "",
                    customerName = product.feedName,
                    productName = product.feedName,
                    actionType = "RATE",
                    previousSummary = prevStr,
                    newSummary = newStr,
                    reason = "${product.feedName} $prevStr → $newStr",
                    performedByUserId = actorUser.id,
                    performedByUserName = actorUser.name
                )
            )
        }
        triggerAutoSync()
    }

    /**
     * Records a Standalone Udhari Repayment
     */
    suspend fun recordPayment(
        customerId: String,
        amount: BigDecimal,
        note: String,
        collectedByUserId: String,
        actorRole: Role? = null,
        performedByRole: Role? = null,
        paymentMode: String = "CASH",
        customDateMillis: Long? = null
    ): PaymentEntry = withContext(Dispatchers.IO) {
        if (amount <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Payment amount must be greater than zero")
        }
        val collector = userDao.getUserById(collectedByUserId) ?: getActiveUser()
        val effectiveRole = resolveEffectiveRoleOrFailClosed(
            explicitRole = actorRole ?: performedByRole,
            explicitUser = collector
        )
        requirePermission(effectiveRole, Permission.ACCESS_COLLECTIONS)
        val customer = customerDao.getCustomerById(customerId)
        if (customer == null || customer.isDeleted) {
            throw IllegalArgumentException("Customer not found")
        }
        val resolvedMode = resolvePaymentMode(paymentMode, note)
        val payment = PaymentEntry(
            id = UUID.randomUUID().toString(),
            date = customDateMillis ?: System.currentTimeMillis(),
            customerId = customerId,
            amount = amount.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING),
            note = note.trim(),
            collectedByUserId = collectedByUserId,
            paymentMode = resolvedMode,
            syncStatus = SyncStatus.PENDING
        )
        db.withTransaction {
            paymentDao.insertPayment(payment)
            recalculateCustomerUdhariInternal(customerId)
        }
        triggerAutoSync()
        payment
    }

    /**
     * Records Purchase & Updates Moving Average Cost (at 4-decimal precision)
     * newAvgCost = ((currentStockKg * currentAvgCost) + totalCost) / (currentStockKg + newKg)
     */
    suspend fun recordPurchase(
        wholesalerName: String,
        productId: String,
        quantityKg: BigDecimal,
        totalPurchaseCost: BigDecimal,
        paymentStatus: String,
        recordedByUserId: String
    ): PurchaseEntry = withContext(Dispatchers.IO) {
        if (quantityKg <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Purchase quantity must be greater than zero")
        }
        if (totalPurchaseCost <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Total purchase cost must be greater than zero")
        }
        val recorder = userDao.getUserById(recordedByUserId) ?: getActiveUser()
        val effectiveRole = resolveEffectiveRoleOrFailClosed(explicitUser = recorder)
        requirePermission(effectiveRole, Permission.EDIT_SUPPLIERS)
        val product = productDao.getProductById(productId)
            ?: throw IllegalArgumentException("Product not found")

        val currentStock = product.currentStockKg.max(BigDecimal.ZERO)
        val currentAvgCost = product.averagePurchaseCostPerKg
        val newKg = quantityKg.setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
        val totalCost = totalPurchaseCost.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

        val unitPurchasePrice = if (newKg > BigDecimal.ZERO) {
            totalCost.divide(newKg, 4, RoundingMode.HALF_UP)
        } else BigDecimal.ZERO

        val currentValuation = currentStock.multiply(currentAvgCost)
        val newValuation = totalCost
        val totalWeight = currentStock.add(newKg)

        val newAvgCost = if (totalWeight > BigDecimal.ZERO) {
            currentValuation.add(newValuation).divide(totalWeight, 4, RoundingMode.HALF_UP)
        } else {
            unitPurchasePrice.setScale(4, RoundingMode.HALF_UP)
        }

        val newStock = product.currentStockKg.add(newKg).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)

        // Update product stock and average cost
        productDao.updateProductStockAndAvgCost(
            productId = productId,
            stockKg = newStock.toPlainString(),
            avgCost = newAvgCost.toPlainString()
        )

        val purchase = PurchaseEntry(
            id = UUID.randomUUID().toString(),
            date = System.currentTimeMillis(),
            wholesalerName = wholesalerName.trim(),
            productId = productId,
            quantityKg = newKg,
            totalPurchaseCost = totalCost,
            paymentStatus = paymentStatus,
            recordedByUserId = recordedByUserId,
            syncStatus = SyncStatus.PENDING
        )
        purchaseDao.insertPurchase(purchase)
        triggerAutoSync()
        purchase
    }

    private suspend fun recalculateCustomerUdhariInternal(customerId: String): BigDecimal =
        recalculateCustomerUdhari(customerId, markPending = true)

    /**
     * Recalculation of customer Udhari:
     * Opening balance + sum of own active bills' (totalSalePrice - paidAmount - payerAmount)
     * + sum of other customers' active bills where this customer is the payer (payerAmount)
     * minus standalone payments.
     * Negative values represent customer advance credit.
     */
    suspend fun recalculateCustomerUdhari(customerId: String, markPending: Boolean = true): BigDecimal = withContext(Dispatchers.IO) {
        val existingCustomer = customerDao.getCustomerById(customerId)
        val sales = saleDao.getSalesListByCustomer(customerId)
        var totalSaleUdhari = existingCustomer?.getOpeningUdhari() ?: BigDecimal.ZERO
        sales.forEach { s ->
            if (!s.isDeleted && s.billStatus != "CANCELLED") {
                val signedBalance = s.totalSalePrice.subtract(s.paidAmount).subtract(s.payerAmount)
                totalSaleUdhari = totalSaleUdhari.add(signedBalance)
            }
        }

        val payerSales = saleDao.getSalesListByPayer(customerId)
        payerSales.forEach { s ->
            if (!s.isDeleted && s.billStatus != "CANCELLED" && s.customerId != customerId && s.payerAmount > BigDecimal.ZERO) {
                totalSaleUdhari = totalSaleUdhari.add(s.payerAmount)
            }
        }

        val payments = paymentDao.getPaymentsListByCustomer(customerId)
        var totalStandalonePayments = BigDecimal.ZERO
        payments.forEach { p ->
            if (!p.isDeleted) {
                totalStandalonePayments = totalStandalonePayments.add(p.amount)
            }
        }

        val netUdhari = totalSaleUdhari.subtract(totalStandalonePayments)
            .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

        val status = if (markPending) {
            "PENDING"
        } else {
            existingCustomer?.syncStatus?.name ?: "SYNCED"
        }
        val preservedUpdatedAt = if (markPending) {
            System.currentTimeMillis()
        } else {
            existingCustomer?.updatedAt ?: System.currentTimeMillis()
        }
        val hasStalePromise = existingCustomer != null &&
            netUdhari.compareTo(BigDecimal.ZERO) <= 0 &&
            (existingCustomer.promiseDate != null || existingCustomer.getPromisedAmount() != null)
        if (hasStalePromise && existingCustomer != null) {
            val clearedMeta = Customer.serializeCustomerMeta(
                phones = existingCustomer.getTaggedPhones(),
                autoBlockAtLimit = existingCustomer.getAutoBlockAtLimit(),
                blockUdhariNow = existingCustomer.getBlockUdhariNow(),
                reminderChannel = existingCustomer.getReminderChannel(),
                notes = existingCustomer.getNotes(),
                promisedAmount = null,
                openingUdhari = existingCustomer.getOpeningUdhari(),
                payerPerCustomerLimit = existingCustomer.getPayerPerCustomerLimit(),
                payerTotalLimit = existingCustomer.getPayerTotalLimit(),
                payerMonthEndDay = existingCustomer.getPayerMonthEndDay()
            )
            customerDao.updateCustomer(
                existingCustomer.copy(
                    totalUdhari = netUdhari,
                    promiseDate = null,
                    phonesJson = clearedMeta,
                    updatedAt = preservedUpdatedAt,
                    syncStatus = if (markPending) SyncStatus.PENDING else existingCustomer.syncStatus
                )
            )
        } else {
            customerDao.updateCustomerUdhari(
                customerId = customerId,
                totalUdhari = netUdhari.toPlainString(),
                updatedAt = preservedUpdatedAt,
                syncStatus = status
            )
        }
        netUdhari
    }

    suspend fun updateSettings(
        watchThreshold: BigDecimal,
        criticalThreshold: BigDecimal,
        appsScriptUrl: String = "",
        actor: User? = null,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.MANAGE_SHOP_PROFILE, actor, performedByRole)
        settingsDao.ensureDefaultSettings()
        settingsDao.updateThresholdsAndScript(
            watchThreshold = watchThreshold,
            criticalThreshold = criticalThreshold,
            appsScriptUrl = appsScriptUrl.trim()
        )
    }

    suspend fun updateStoreProfile(
        shopName: String,
        shopAddress: String,
        shopPhone: String,
        shopGstin: String,
        shopUpiId: String,
        watchThreshold: BigDecimal,
        criticalThreshold: BigDecimal,
        actor: User? = null,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.MANAGE_SHOP_PROFILE, actor, performedByRole)
        settingsDao.ensureDefaultSettings()
        settingsDao.updateStoreProfileFields(
            shopName = shopName.trim().ifBlank { "KhataWise Store" },
            shopAddress = shopAddress.trim(),
            shopPhone = shopPhone.trim(),
            shopGstin = shopGstin.trim(),
            shopUpiId = shopUpiId.trim(),
            watchThreshold = watchThreshold,
            criticalThreshold = criticalThreshold
        )
        triggerAutoSync()
    }

    suspend fun saveUpiAccounts(
        accounts: List<com.example.upi.SavedUpiAccount>,
        actor: User? = null,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.MANAGE_SHOP_PROFILE, actor, performedByRole)
        settingsDao.ensureDefaultSettings()
        val json = com.example.upi.UpiQrLogic.serializeAccounts(accounts)
        val primaryUpi = accounts.firstOrNull()?.upiId.orEmpty()
        settingsDao.updateUpiAccountsFields(
            upiAccountsJson = json,
            primaryUpiId = primaryUpi
        )
        triggerAutoSync()
    }

    suspend fun savePairedStore(
        storeAdminUid: String,
        shopName: String,
        shopAddress: String,
        shopPhone: String
    ) = withContext(Dispatchers.IO) {
        settingsDao.ensureDefaultSettings()
        settingsDao.updatePairedStoreFields(
            storeAdminUid = storeAdminUid.trim(),
            shopName = shopName.trim().ifBlank { "KhataWise Store" },
            shopAddress = shopAddress.trim(),
            shopPhone = shopPhone.trim()
        )
        triggerAutoSync()
    }

    suspend fun updateThemeMode(themeMode: String) = withContext(Dispatchers.IO) {
        settingsDao.ensureDefaultSettings()
        settingsDao.updateThemeModeField(themeMode)
    }

    suspend fun updateLanguage(language: String) = withContext(Dispatchers.IO) {
        settingsDao.ensureDefaultSettings()
        settingsDao.updateLanguageField(language)
    }

    suspend fun updateLastSyncTime(timestamp: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        settingsDao.ensureDefaultSettings()
        settingsDao.updateLastSyncTime(timestamp)
    }

    suspend fun deleteUser(userId: String, actor: User? = null) = withContext(Dispatchers.IO) {
        enforceActiveUserPermission(Permission.MANAGE_STAFF, actor)
        val currentActor = actor ?: getActiveUser()
        if (currentActor != null && currentActor.id == userId) {
            throw IllegalStateException("You cannot delete your own account")
        }
        val target = userDao.getUserById(userId)
        if (target != null && !target.isDeleted && target.isActive &&
            target.role == Role.ADMINISTRATOR && countActiveAdministrators() <= 1
        ) {
            throw IllegalStateException("Cannot delete the last active Admin account")
        }
        userDao.softDeleteUser(userId)
        triggerAutoSync()
    }

    suspend fun getSalesBetween(start: Long, end: Long): List<SaleEntry> = withContext(Dispatchers.IO) {
        saleDao.getSalesBetween(start, end)
    }

    suspend fun getPaymentsBetween(start: Long, end: Long): List<PaymentEntry> = withContext(Dispatchers.IO) {
        paymentDao.getPaymentsBetween(start, end)
    }

    suspend fun getPurchasesBetween(start: Long, end: Long): List<PurchaseEntry> = withContext(Dispatchers.IO) {
        purchaseDao.getPurchasesBetween(start, end)
    }

    /**
     * Records a Multi-Item Purchase Invoice:
     * - Multi-item feed support (bags & loose kg)
     * - Optional Ladhan (loading), Utaar (unloading), and Gaadi Kiraya (freight)
     * - Pro-rata landing cost (with exact remainder conservation) & 4-decimal moving-average cost update
     * - Payment & Balance tracking for Wholesaler Ledger
     */
    suspend fun recordPurchaseInvoice(
        wholesalerName: String,
        wholesalerPhone: String = "",
        invoiceNumber: String = "",
        items: List<PurchaseInvoiceItemRequest>,
        ladhan: BigDecimal = BigDecimal.ZERO,
        utaar: BigDecimal = BigDecimal.ZERO,
        gaadiKiraya: BigDecimal = BigDecimal.ZERO,
        paidAmount: BigDecimal = BigDecimal.ZERO,
        notes: String = "",
        recordedByUserId: String,
        performedByRole: Role? = null,
        dateMillis: Long = System.currentTimeMillis()
    ): PurchaseInvoice = withContext(Dispatchers.IO) {
        if (items.isEmpty()) {
            throw IllegalArgumentException("At least one item is required for a purchase invoice")
        }
        if (ladhan < BigDecimal.ZERO || utaar < BigDecimal.ZERO || gaadiKiraya < BigDecimal.ZERO) {
            throw IllegalArgumentException("Handling charges cannot be negative")
        }
        if (paidAmount < BigDecimal.ZERO) {
            throw IllegalArgumentException("Paid amount cannot be negative")
        }

        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.ACCESS_SUPPLIERS)
        val now = dateMillis
        val invNum = if (invoiceNumber.isNotBlank()) invoiceNumber.trim() else "PUR-${now % 1000000}"

        val normLadhan = ladhan.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
        val normUtaar = utaar.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
        val normGaadiKiraya = gaadiKiraya.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
        val totalHandlingCharges = normLadhan.add(normUtaar).add(normGaadiKiraya)

        val invoice = db.withTransaction {
            var goodsSubtotal = BigDecimal.ZERO
            var totalInvoiceKg = BigDecimal.ZERO

            val calculatedItems = mutableListOf<PurchaseInvoiceItem>()

            for (itemReq in items) {
                if (itemReq.bags < 0 || itemReq.looseKg < BigDecimal.ZERO) {
                    throw IllegalArgumentException("Purchase quantities cannot be negative")
                }
                val product = productDao.getProductById(itemReq.productId)
                    ?: throw IllegalArgumentException("Product not found: ${itemReq.productId}")

                val bagKg = product.safeKgPerBag
                val bagWeight = bagKg.multiply(BigDecimal(itemReq.bags))
                val totalItemKg = bagWeight.add(itemReq.looseKg).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                if (totalItemKg <= BigDecimal.ZERO) {
                    throw IllegalArgumentException("Purchase quantity for ${product.feedName} must be greater than zero")
                }

                // Resolve purchase rates using averagePurchaseCostPerKg (never retail sellingPricePerKg)
                val defaultCostPerKg = product.averagePurchaseCostPerKg
                val defaultCostPerBag = if (!product.isLooseOnly && bagKg > BigDecimal.ONE) {
                    defaultCostPerKg.multiply(bagKg).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                } else null

                val ratePerBag: BigDecimal? = when {
                    itemReq.customBagPrice != null -> itemReq.customBagPrice
                    itemReq.customPricePerKg != null && !product.isLooseOnly && bagKg > BigDecimal.ONE ->
                        itemReq.customPricePerKg.multiply(bagKg).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                    else -> defaultCostPerBag
                }

                val ratePerKg: BigDecimal = when {
                    itemReq.customPricePerKg != null -> itemReq.customPricePerKg
                    itemReq.customBagPrice != null && !product.isLooseOnly && bagKg > BigDecimal.ONE ->
                        itemReq.customBagPrice.divide(bagKg, 4, RoundingMode.HALF_UP)
                    else -> defaultCostPerKg
                }

                if (ratePerKg <= BigDecimal.ZERO && (ratePerBag == null || ratePerBag <= BigDecimal.ZERO)) {
                    throw IllegalArgumentException("Purchase rate must be greater than zero for ${product.feedName}")
                }

                val itemCost = if (!product.isLooseOnly && bagKg > BigDecimal.ONE && ratePerBag != null) {
                    val bagCost = ratePerBag.multiply(BigDecimal(itemReq.bags))
                    val looseCost = ratePerKg.multiply(itemReq.looseKg)
                    bagCost.add(looseCost).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                } else {
                    ratePerKg.multiply(totalItemKg).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                }

                goodsSubtotal = goodsSubtotal.add(itemCost)
                totalInvoiceKg = totalInvoiceKg.add(totalItemKg)

                calculatedItems.add(
                    PurchaseInvoiceItem(
                        productId = product.id,
                        feedName = product.feedName,
                        bags = itemReq.bags,
                        looseKg = itemReq.looseKg,
                        totalKg = totalItemKg,
                        ratePerBag = ratePerBag,
                        ratePerKg = ratePerKg,
                        itemCost = itemCost
                    )
                )
            }

            val grandTotal = goodsSubtotal.add(totalHandlingCharges).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            val normPaid = paidAmount.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            val balance = grandTotal.subtract(normPaid).max(BigDecimal.ZERO).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

            val paymentStatus = when {
                normPaid >= grandTotal -> PaymentStatus.PAID
                normPaid > BigDecimal.ZERO -> PaymentStatus.PARTIAL
                else -> PaymentStatus.UNPAID
            }

            var allocatedHandlingSoFar = BigDecimal.ZERO

            // Update product stock and moving average costs (conserving exact handling remainder on last item)
            calculatedItems.forEachIndexed { index, item ->
                val product = productDao.getProductById(item.productId) ?: return@forEachIndexed

                val itemHandlingShare = if (totalInvoiceKg > BigDecimal.ZERO) {
                    if (index == calculatedItems.lastIndex) {
                        totalHandlingCharges.subtract(allocatedHandlingSoFar).max(BigDecimal.ZERO)
                            .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                    } else {
                        val share = totalHandlingCharges.multiply(item.totalKg)
                            .divide(totalInvoiceKg, CurrencyUtils.MONEY_SCALE, RoundingMode.HALF_UP)
                        allocatedHandlingSoFar = allocatedHandlingSoFar.add(share)
                        share
                    }
                } else BigDecimal.ZERO

                val itemLandedCost = item.itemCost.add(itemHandlingShare)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

                val currentStock = product.currentStockKg.max(BigDecimal.ZERO)
                val currentAvgCost = product.averagePurchaseCostPerKg
                val newKg = item.totalKg

                val unitLandedRate = if (newKg > BigDecimal.ZERO) {
                    itemLandedCost.divide(newKg, 4, RoundingMode.HALF_UP)
                } else BigDecimal.ZERO

                val currentValuation = currentStock.multiply(currentAvgCost)
                val newValuation = itemLandedCost
                val totalWeight = currentStock.add(newKg)

                val newAvgCost = if (totalWeight > BigDecimal.ZERO) {
                    currentValuation.add(newValuation).divide(totalWeight, 4, RoundingMode.HALF_UP)
                } else {
                    unitLandedRate.setScale(4, RoundingMode.HALF_UP)
                }

                val newStock = product.currentStockKg.add(newKg).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)

                productDao.updateProductStockAndAvgCost(
                    productId = product.id,
                    stockKg = newStock.toPlainString(),
                    avgCost = newAvgCost.toPlainString()
                )

                val purchaseEntry = PurchaseEntry(
                    id = UUID.randomUUID().toString(),
                    date = now,
                    wholesalerName = wholesalerName.trim(),
                    productId = product.id,
                    quantityKg = newKg,
                    totalPurchaseCost = itemLandedCost,
                    paymentStatus = paymentStatus.name,
                    recordedByUserId = recordedByUserId,
                    syncStatus = SyncStatus.PENDING
                )
                purchaseDao.insertPurchase(purchaseEntry)
            }

            val createdInvoice = PurchaseInvoice(
                id = UUID.randomUUID().toString(),
                invoiceNumber = invNum,
                date = now,
                wholesalerName = wholesalerName.trim(),
                wholesalerPhone = wholesalerPhone.trim(),
                itemsJson = PurchaseInvoice.serializeItems(calculatedItems),
                ladhan = normLadhan,
                utaar = normUtaar,
                gaadiKiraya = normGaadiKiraya,
                goodsSubtotal = goodsSubtotal,
                totalInvoiceCost = grandTotal,
                paidAmount = normPaid,
                balanceAmount = balance,
                paymentStatus = paymentStatus,
                notes = notes.trim(),
                recordedByUserId = recordedByUserId,
                syncStatus = SyncStatus.PENDING
            )

            purchaseInvoiceDao.insertInvoice(createdInvoice)
            createdInvoice
        }

        triggerAutoSync()
        invoice
    }

    suspend fun recordSupplierPayment(
        wholesalerName: String,
        amount: BigDecimal,
        paymentMode: String,
        note: String,
        recordedByUserId: String,
        performedByRole: Role? = null,
        dateMillis: Long = System.currentTimeMillis()
    ): SupplierPayment = withContext(Dispatchers.IO) {
        if (amount <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Supplier payment amount must be greater than zero")
        }
        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.ACCESS_SUPPLIERS)
        val payment = SupplierPayment(
            id = UUID.randomUUID().toString(),
            date = dateMillis,
            wholesalerName = wholesalerName.trim(),
            amount = amount.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING),
            paymentMode = paymentMode.trim(),
            note = note.trim(),
            recordedByUserId = recordedByUserId,
            syncStatus = SyncStatus.PENDING
        )
        supplierPaymentDao.insertPayment(payment)
        triggerAutoSync()
        payment
    }

    suspend fun renameSupplier(
        oldName: String,
        newName: String,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        val oldTrim = oldName.trim()
        val newTrim = newName.trim()
        if (oldTrim.isBlank() || newTrim.isBlank() || oldTrim.equals(newTrim, ignoreCase = false)) {
            return@withContext
        }
        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.ACCESS_SUPPLIERS)
        val now = System.currentTimeMillis()
        db.withTransaction {
            purchaseInvoiceDao.renameWholesaler(oldTrim, newTrim, now)
            supplierPaymentDao.renameWholesaler(oldTrim, newTrim, now)
            purchaseDao.renameWholesaler(oldTrim, newTrim, now)
        }
        triggerAutoSync()
    }

    suspend fun softDeletePurchaseInvoice(
        invoiceId: String,
        allowSoldStockOverride: Boolean = false,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.ACCESS_SUPPLIERS)

        db.withTransaction {
            val invoice = purchaseInvoiceDao.getInvoiceById(invoiceId) ?: return@withTransaction
            if (invoice.isDeleted) return@withTransaction
            val items = invoice.getItems()

            // First pass: verify each product has enough stock to reverse the purchase unless override confirmed
            if (!allowSoldStockOverride) {
                val requiredKgByProduct = mutableMapOf<String, BigDecimal>()
                for (item in items) {
                    if (item.totalKg > BigDecimal.ZERO) {
                        requiredKgByProduct[item.productId] =
                            (requiredKgByProduct[item.productId] ?: BigDecimal.ZERO).add(item.totalKg)
                    }
                }

                for ((prodId, requiredKg) in requiredKgByProduct) {
                    val product = productDao.getProductById(prodId) ?: continue
                    if (product.currentStockKg < requiredKg) {
                        throw IllegalStateException(
                            "Cannot delete invoice ${invoice.invoiceNumber}: current stock for ${product.feedName} (${CurrencyUtils.formatWeightKg(product.currentStockKg)}) is less than invoice quantity (${CurrencyUtils.formatWeightKg(requiredKg)})."
                        )
                    }
                }
            }

            val totalHandlingCharges = invoice.ladhan.add(invoice.utaar).add(invoice.gaadiKiraya)
            val totalInvoiceKg = items.fold(BigDecimal.ZERO) { acc, it -> acc.add(it.totalKg) }
            var allocatedHandlingSoFar = BigDecimal.ZERO

            items.forEachIndexed { index, item ->
                val product = productDao.getProductById(item.productId) ?: return@forEachIndexed
                val itemHandlingShare = if (totalInvoiceKg > BigDecimal.ZERO) {
                    if (index == items.lastIndex) {
                        totalHandlingCharges.subtract(allocatedHandlingSoFar).max(BigDecimal.ZERO)
                            .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
                    } else {
                        val share = totalHandlingCharges.multiply(item.totalKg)
                            .divide(totalInvoiceKg, CurrencyUtils.MONEY_SCALE, RoundingMode.HALF_UP)
                        allocatedHandlingSoFar = allocatedHandlingSoFar.add(share)
                        share
                    }
                } else BigDecimal.ZERO

                val itemLandedCost = item.itemCost.add(itemHandlingShare)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

                val currentStock = product.currentStockKg.max(BigDecimal.ZERO)
                val currentAvgCost = product.averagePurchaseCostPerKg
                val removedKg = item.totalKg
                val remainingStock = currentStock.subtract(removedKg).max(BigDecimal.ZERO)
                    .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)

                val rawPriorValuation = currentStock.multiply(currentAvgCost).subtract(itemLandedCost)
                val restoredAvgCost = if (remainingStock > BigDecimal.ZERO && rawPriorValuation > BigDecimal.ZERO) {
                    rawPriorValuation.divide(remainingStock, 4, RoundingMode.HALF_UP)
                } else {
                    currentAvgCost
                }

                productDao.updateProductStockAndAvgCost(
                    productId = product.id,
                    stockKg = remainingStock.toPlainString(),
                    avgCost = restoredAvgCost.toPlainString()
                )
            }

            val candidatePurchases = purchaseDao.getPurchasesForInvoiceWindow(invoice.wholesalerName, invoice.date)
                .toMutableList()
            for (item in items) {
                val matchIdx = candidatePurchases.indexOfFirst { pe ->
                    pe.productId == item.productId &&
                        pe.quantityKg.compareTo(item.totalKg) == 0 &&
                        kotlin.math.abs(pe.date - invoice.date) <= 2000L
                }
                if (matchIdx >= 0) {
                    val matched = candidatePurchases.removeAt(matchIdx)
                    purchaseDao.softDeletePurchase(matched.id)
                }
            }

            purchaseInvoiceDao.softDeleteInvoice(invoiceId)
        }

        triggerAutoSync()
    }

    suspend fun updateSupplierPayment(
        paymentId: String,
        amount: BigDecimal,
        paymentMode: String,
        note: String,
        dateMillis: Long,
        performedByRole: Role? = null
    ) = withContext(Dispatchers.IO) {
        if (amount <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Supplier payment amount must be greater than zero")
        }
        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.ACCESS_SUPPLIERS)
        val existing = supplierPaymentDao.getPaymentById(paymentId) ?: return@withContext
        val updated = existing.copy(
            amount = amount.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING),
            paymentMode = paymentMode.trim(),
            note = note.trim(),
            date = dateMillis,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        supplierPaymentDao.insertPayment(updated)
        triggerAutoSync()
    }

    suspend fun softDeleteSupplierPayment(paymentId: String, performedByRole: Role? = null) = withContext(Dispatchers.IO) {
        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.ACCESS_SUPPLIERS)
        supplierPaymentDao.softDeletePayment(paymentId)
        triggerAutoSync()
    }

    suspend fun getSupplierLedger(wholesalerName: String): List<SupplierLedgerEntry> = withContext(Dispatchers.IO) {
        val invoices = purchaseInvoiceDao.getInvoicesListForWholesaler(wholesalerName)
        val payments = supplierPaymentDao.getPaymentsListForWholesaler(wholesalerName)

        val entries = mutableListOf<SupplierLedgerEntry>()
        invoices.forEach { entries.add(SupplierLedgerEntry.InvoiceEntry(it)) }
        payments.forEach { entries.add(SupplierLedgerEntry.PaymentEntry(it)) }

        entries.sortedByDescending { it.date }
    }

    private suspend fun wipeLocalShopDataInternal(
        clearSecurityPrefs: Boolean,
        signOutGoogle: Boolean
    ) = withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        val appCtx = context.applicationContext

        // 1. Stop sync listeners and clear cached sync state FIRST so no incoming snapshot writes back during wipe
        try {
            com.example.PashuAaharApp.instance.firestoreSyncEngine.stopAndResetSyncState()
        } catch (e: Exception) {
            android.util.Log.w("KhataWiseRepo", "Failed to stop sync engine during wipe", e)
        }

        // 2. Cancel all scheduled promise reminder alarms BEFORE deleting customer rows
        try {
            val customerIds = customerDao.getAllCustomerIds()
            customerIds.forEach { customerId ->
                runCatching { com.example.reminder.ReminderScheduler.cancelReminder(appCtx, customerId) }
            }
        } catch (e: Exception) {
            android.util.Log.w("KhataWiseRepo", "Failed to cancel reminders during wipe", e)
        }

        // 3. Clear active user cache & session prefs synchronously
        _cachedActiveUser.value = null
        runCatching { sessionPrefs.edit().clear().commit() }

        // 4. Clear ALL shop-scoped SharedPreferences synchronously with commit() to prevent stale reads
        val shopScopedPrefs = listOf(
            "khatawise_sync_meta",
            "kw_bill_extra_meta_v2",
            "khatawise_collections_promise_prefs",
            "khatawise_inventory_meta_prefs",
            "khatawise_cashbook_manual_prefs",
            "khatawise_expense_categories_prefs",
            "khatawise_cashbook_prefs",
            "khatawise_upi_device_prefs",
            "khatawise_recent_searches",
            "kw_calculator_prefs_v1",
            "daily_rate_display_prefs",
            "khatawise_promise_reminders",
            "khatawise_reminder_prefs",
            "supplier_metadata_prefs",
            "khatawise_settings_extra_prefs"
        )
        shopScopedPrefs.forEach { name ->
            runCatching {
                appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
            }
        }
        runCatching { com.example.ui.inventory.InventoryMetaPrefs.clearAll(appCtx) }
        runCatching { com.example.ui.settings.SettingsExtraPrefsStore.syncDisplayState(appCtx) }
        runCatching { com.example.ui.onboarding.OnboardingPreferences.clearAll(appCtx) }
        if (clearSecurityPrefs) {
            runCatching { com.example.security.AppSecurityPreferences.getInstance(appCtx).clearAllForShopReset() }
        }

        // 5. Delete local cached/generated shop files (bills, statements, QR codes, backups, reports, templates)
        val cacheSubDirs = listOf("upi_qr", "bills", "statements", "images", "templates")
        cacheSubDirs.forEach { sub ->
            runCatching {
                val dir = java.io.File(appCtx.cacheDir, sub)
                if (dir.exists()) dir.deleteRecursively()
            }
        }
        val fileSubDirs = listOf("backups", "reports")
        fileSubDirs.forEach { sub ->
            runCatching {
                val dir = java.io.File(appCtx.filesDir, sub)
                if (dir.exists()) dir.deleteRecursively()
            }
        }

        // 6. Clear Room database tables and re-seed a clean default AppSettings row
        try {
            db.clearAllTables()
            settingsDao.insertSettings(AppSettings())
        } catch (e: Exception) {
            android.util.Log.e("KhataWiseRepo", "Failed to clear Room tables during wipe", e)
        }

        // 7. Clear caller popup overlay and phone index cache
        try {
            com.example.callerpopup.CallerPopupOverlayManager.dismiss()
            com.example.callerpopup.CallerPhoneIndexStore.getInstance(appCtx).clearAll()
        } catch (e: Exception) {
            android.util.Log.w("KhataWiseRepo", "Failed to clear caller popup cache during wipe", e)
        }

        // 8. Reset unlocked session flags and optionally sign out of Firebase Auth
        try {
            com.example.KhataWiseApp.lockAllSessions()
        } catch (_: Exception) {}
        if (signOutGoogle) {
            try {
                com.example.auth.GoogleAuthManager.quickSignOut()
            } catch (_: Exception) {}
        }
    }

    /**
     * Local-only sign out: clears all local shop data, caches, reminders, and signs out of Google.
     * Does NOT delete cloud shop data in Firestore.
     */
    suspend fun clearAllLocalDataAndSignOut() = withContext(Dispatchers.IO) {
        wipeLocalShopDataInternal(clearSecurityPrefs = false, signOutGoogle = true)
    }

    /**
     * Permanently deletes the shop's cloud backup in Firestore FIRST, then wipes all local data,
     * caches, reminders, security prefs, and signs out. Aborts without wiping local data if cloud deletion fails.
     */
    suspend fun deleteShopAndClearAllData(
        performedByRole: Role? = null
    ): ShopDeleteOutcome = withContext(Dispatchers.IO) {
        val actorRole = resolveActorRole(performedByRole)
        if (!can(actorRole, Permission.MANAGE_SHOP_PROFILE)) {
            return@withContext ShopDeleteOutcome.Error(
                "Only the shop Admin can permanently delete all shop data."
            )
        }
        val currentSettings = runCatching { settingsDao.getSettings() }.getOrNull()
        val authUid = com.example.auth.GoogleAuthManager.getUserId().orEmpty()
        val adminUid = currentSettings?.storeAdminUid?.takeIf { it.isNotBlank() } ?: authUid
        if (adminUid.isBlank() || authUid.isBlank()) {
            return@withContext ShopDeleteOutcome.Error(
                "Please sign in with your Admin Google account and connect to the internet to delete your shop."
            )
        }

        val cloudResult = com.example.PashuAaharApp.instance.firestoreSyncEngine.deleteShopCloudData(adminUid)
        when (cloudResult) {
            is com.example.sync.ShopCloudDeleteResult.Error -> {
                ShopDeleteOutcome.Error(cloudResult.message)
            }
            is com.example.sync.ShopCloudDeleteResult.Success -> {
                wipeLocalShopDataInternal(clearSecurityPrefs = true, signOutGoogle = true)
                ShopDeleteOutcome.Success(auditLogsSkippedDueToRules = cloudResult.auditLogsSkippedDueToRules)
            }
        }
    }

    suspend fun updateStaffMember(
        userId: String,
        newRole: Role,
        newPin: String? = null,
        performedByRole: Role? = null,
        performedByUserId: String? = null
    ) = withContext(Dispatchers.IO) {
        val actorRole = resolveActorRole(performedByRole)
        requirePermission(actorRole, Permission.MANAGE_STAFF)
        val user = userDao.getUserById(userId) ?: return@withContext
        val resolvedActorId = performedByUserId ?: activeUserFlow.firstOrNull()?.id.orEmpty()
        if (user.role == Role.ADMINISTRATOR && newRole != Role.ADMINISTRATOR) {
            if (resolvedActorId.isNotBlank() && resolvedActorId == userId) {
                throw IllegalStateException("You cannot demote your own Admin account")
            }
            if (user.isActive && countActiveAdministrators() <= 1) {
                throw IllegalStateException("Cannot demote the last active Admin account")
            }
        }
        val canResetPin = !newPin.isNullOrBlank() &&
            com.example.security.AppSecurityLogic.isValidFourDigitPin(newPin) &&
            (user.pinHash.isBlank() ||
                com.example.security.AppSecurityLogic.canResetUserPinWithoutOldPin(
                    actorRole = actorRole,
                    actorId = resolvedActorId,
                    targetUserId = userId,
                    targetRole = user.role
                ))
        if (!newPin.isNullOrBlank() && !canResetPin) {
            throw SecurityException("Only Admin can reset a Manager or Staff member's PIN without the old PIN.")
        }
        val updated = user.copy(
            role = newRole,
            pinHash = if (canResetPin) SecurityUtils.hashPin(newPin!!) else user.pinHash,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        userDao.updateUser(updated)
        if (canResetPin) {
            SecurityUtils.resetLockout(userId)
        }
        triggerAutoSync()
    }

    suspend fun updateAdminProfile(
        userId: String,
        name: String,
        actor: User? = null
    ) = withContext(Dispatchers.IO) {
        val currentActor = actor ?: getActiveUser()
        if (currentActor == null) {
            throw SecurityException("Authentication required to update profile")
        }
        if (currentActor.id != userId && !can(currentActor.role, Permission.MANAGE_STAFF)) {
            throw SecurityException("Not allowed to update another user's profile")
        }
        val user = userDao.getUserById(userId) ?: return@withContext
        val updated = user.copy(
            name = name.trim(),
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        userDao.updateUser(updated)
        triggerAutoSync()
    }

    /**
     * Validates and updates a user's 4-digit login PIN with strict old-PIN and role rules:
     * - Updating an existing PIN ALWAYS requires entering the current (last) PIN,
     *   EXCEPT when an ADMINISTRATOR resets a MANAGER or STAFF member's PIN.
     * - Managers and Staff can only update their own PIN if they know their old PIN.
     */
    suspend fun updateUserPinVerified(
        actorUser: User?,
        targetUserId: String,
        currentPinInput: String,
        newPin: String,
        confirmPin: String = newPin
    ): com.example.security.PinChangeValidationResult = withContext(Dispatchers.IO) {
        val targetUser = userDao.getUserById(targetUserId)
            ?: return@withContext com.example.security.PinChangeValidationResult.Error(
                com.example.security.PinValidationError.UNAUTHORIZED_RESET
            )
        val actor = actorUser ?: activeUserFlow.firstOrNull()
        val validation = withContext(Dispatchers.Default) {
            com.example.security.AppSecurityLogic.validateUserPinChange(
                actorRole = actor?.role,
                actorId = actor?.id.orEmpty(),
                targetUserId = targetUser.id,
                targetRole = targetUser.role,
                targetExistingPinHash = targetUser.pinHash,
                currentPinInput = currentPinInput,
                newPin = newPin,
                confirmPin = confirmPin,
                verifyPinFn = { plain, hash -> SecurityUtils.verifyPin(plain, hash) }
            )
        }
        if (validation is com.example.security.PinChangeValidationResult.Error) {
            return@withContext validation
        }
        val updated = targetUser.copy(
            pinHash = withContext(Dispatchers.Default) { SecurityUtils.hashPin(newPin) },
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        userDao.updateUser(updated)
        SecurityUtils.resetLockout(targetUserId)
        triggerAutoSync()
        com.example.security.PinChangeValidationResult.Valid
    }

    suspend fun updateUserPin(
        userId: String,
        newPin: String,
        actor: User? = null
    ) = withContext(Dispatchers.IO) {
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) return@withContext
        val user = userDao.getUserById(userId) ?: return@withContext
        val currentActor = actor ?: getActiveUser()
        val isAuthorized = currentActor != null && (
            com.example.security.AppSecurityLogic.canResetUserPinWithoutOldPin(
                actorRole = currentActor.role,
                actorId = currentActor.id,
                targetUserId = user.id,
                targetRole = user.role
            ) || (currentActor.id == user.id && user.pinHash.isBlank())
        )
        if (!isAuthorized) {
            throw SecurityException("PIN update requires current PIN verification or Admin authorization")
        }
        val updated = user.copy(
            pinHash = SecurityUtils.hashPin(newPin),
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING
        )
        userDao.updateUser(updated)
        SecurityUtils.resetLockout(userId)
        triggerAutoSync()
    }

    /**
     * Edits an existing Sale Bill:
     * - Rejects cancelled or deleted bills
     * - Adjusts Product stock by the difference in quantityKg (validating stock availability)
     * - Updates SaleEntry total, paid, udhari, and sets billStatus = "EDITED"
     * - Recalculates Customer Udhari (preserving any overpayment as advance credit)
     * - Records a BillAuditLog entry
     */
    suspend fun editSaleBill(
        saleId: String,
        newQuantityKg: BigDecimal,
        newPricePerKg: BigDecimal,
        newPaidAmount: BigDecimal,
        reason: String,
        performedBy: User
    ): SaleEntry? = withContext(Dispatchers.IO) {
        if (newQuantityKg <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Quantity must be greater than zero")
        }
        if (newPricePerKg < BigDecimal.ZERO) {
            throw IllegalArgumentException("Price per kg cannot be negative")
        }
        if (newPaidAmount < BigDecimal.ZERO) {
            throw IllegalArgumentException("Paid amount cannot be negative")
        }
        requirePermission(performedBy.role, Permission.EDIT_DELETE_BILL)
        val updatedSale = db.withTransaction {
            val existing = saleDao.getSaleById(saleId) ?: return@withTransaction null
            if (existing.isDeleted || existing.billStatus == "CANCELLED") {
                throw IllegalStateException("Cannot edit a cancelled or deleted bill")
            }

            val product = productDao.getProductById(existing.productId)
            val customer = customerDao.getCustomerById(existing.customerId)

            val normQty = newQuantityKg.setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
            val normPrice = newPricePerKg.setScale(4, RoundingMode.HALF_UP)
            val normTotal = normQty.multiply(normPrice).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            val normPaid = newPaidAmount.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            val normPayer = if (existing.payerCustomerId.isNotBlank() && existing.payerAmount > BigDecimal.ZERO) {
                val reduction = existing.totalSalePrice.subtract(normTotal).max(BigDecimal.ZERO)
                existing.payerAmount.subtract(reduction).min(normTotal).max(BigDecimal.ZERO)
                    .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            } else {
                BigDecimal.ZERO.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            }
            val normUdhari = normTotal.subtract(normPayer).subtract(normPaid).max(BigDecimal.ZERO)
                .setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

            val coveredAmount = normPaid.add(normPayer)
            val status = when {
                coveredAmount >= normTotal -> PaymentStatus.PAID
                coveredAmount > BigDecimal.ZERO -> PaymentStatus.PARTIAL
                else -> PaymentStatus.UNPAID
            }

            // Adjust stock: stock difference = oldActiveQty - newQty
            // Allow reducing a bill's quantity even if current stock is already negative from a zero-stock sale.
            if (product != null) {
                val stockDelta = existing.quantityKg.subtract(normQty)
                val updatedStock = product.currentStockKg.add(stockDelta).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                if (stockDelta < BigDecimal.ZERO && updatedStock < BigDecimal.ZERO) {
                    throw IllegalArgumentException(
                        "Insufficient stock for ${product.feedName}: available ${CurrencyUtils.formatWeightKg(product.currentStockKg)}"
                    )
                }
                productDao.updateProductStock(product.id, updatedStock.toPlainString())
            }

            val prevSummary = "${CurrencyUtils.formatWeight(existing.quantityKg)} kg @ ₹${existing.pricePerKgAtSale.stripTrailingZeros().toPlainString()}/kg • Total ${CurrencyUtils.formatInr(existing.totalSalePrice)} (Paid ${CurrencyUtils.formatInr(existing.paidAmount)})"
            val newSummary = "${CurrencyUtils.formatWeight(normQty)} kg @ ₹${normPrice.stripTrailingZeros().toPlainString()}/kg • Total ${CurrencyUtils.formatInr(normTotal)} (Paid ${CurrencyUtils.formatInr(normPaid)})"

            val edited = existing.copy(
                quantityKg = normQty,
                pricePerKgAtSale = normPrice,
                totalSalePrice = normTotal,
                paidAmount = normPaid,
                payerAmount = normPayer,
                udhariAmount = normUdhari,
                paymentStatus = status,
                billStatus = "EDITED",
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING
            )
            saleDao.insertSale(edited)
            recalculateCustomerUdhariInternal(existing.customerId)
            if (existing.payerCustomerId.isNotBlank()) {
                recalculateCustomerUdhariInternal(existing.payerCustomerId)
            }

            billAuditLogDao.insertAuditLog(
                BillAuditLog(
                    saleId = existing.id,
                    customerId = existing.customerId,
                    customerName = customer?.name ?: "Customer",
                    productName = product?.feedName ?: "Feed Item",
                    actionType = "EDIT",
                    previousSummary = prevSummary,
                    newSummary = newSummary,
                    reason = reason.trim().ifBlank { "Bill modified" },
                    performedByUserId = performedBy.id,
                    performedByUserName = performedBy.name
                )
            )
            edited
        }
        if (updatedSale != null) {
            triggerAutoSync()
        }
        updatedSale
    }

    /**
     * Records a partial or full Return of items on a Sale Bill:
     * - Rejects cancelled or deleted bills
     * - Restores returnedKg back to Product stock if putBackInStock is true
     * - Reduces effective quantityKg and totalSalePrice proportionally to exact stored totalSalePrice
     * - Recalculates Customer Udhari (preserving any overpayment on paid bills as advance credit)
     * - Records a BillAuditLog entry
     */
    suspend fun returnSaleItems(
        saleId: String,
        returnKg: BigDecimal,
        reason: String,
        performedBy: User,
        putBackInStock: Boolean = true,
        settlementSummary: String = "",
        cashRefunded: BigDecimal = BigDecimal.ZERO
    ): SaleEntry? = withContext(Dispatchers.IO) {
        requirePermission(performedBy.role, Permission.EDIT_DELETE_BILL)
        var didModify = false
        val updatedSale = db.withTransaction {
            val existing = saleDao.getSaleById(saleId) ?: return@withTransaction null
            if (existing.isDeleted || existing.billStatus == "CANCELLED") {
                throw IllegalStateException("Cannot return items on a cancelled or deleted bill")
            }
            val validReturnKg = returnKg.min(existing.quantityKg).max(BigDecimal.ZERO)
                .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
            if (validReturnKg <= BigDecimal.ZERO) return@withTransaction existing

            val product = productDao.getProductById(existing.productId)
            val customer = customerDao.getCustomerById(existing.customerId)

            val remainingKg = existing.quantityKg.subtract(validReturnKg).max(BigDecimal.ZERO)
                .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
            val newTotal = if (existing.quantityKg > BigDecimal.ZERO && remainingKg > BigDecimal.ZERO) {
                existing.totalSalePrice.multiply(remainingKg)
                    .divide(existing.quantityKg, CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            } else {
                BigDecimal.ZERO.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)
            }
            val returnAlloc = com.example.ui.billing.PayerLogic.computePayerReturnAllocation(
                oldTotal = existing.totalSalePrice,
                oldPayerAmount = existing.payerAmount,
                oldCustomerPaid = existing.paidAmount,
                oldCustomerUdhari = existing.udhariAmount,
                newTotal = newTotal,
                cashRefunded = cashRefunded
            )
            val newPayer = returnAlloc.newPayerAmount
            val newPaid = returnAlloc.newCustomerPaid
            val newUdhari = returnAlloc.newCustomerUdhari

            val coveredAmount = newPaid.add(newPayer)
            val paymentStatus = when {
                coveredAmount >= newTotal -> PaymentStatus.PAID
                coveredAmount > BigDecimal.ZERO -> PaymentStatus.PARTIAL
                else -> PaymentStatus.UNPAID
            }

            if (product != null && putBackInStock) {
                val restoredStock = product.currentStockKg.add(validReturnKg)
                    .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                productDao.updateProductStock(product.id, restoredStock.toPlainString())
            }

            val totalReturnedSoFar = existing.returnedKg.add(validReturnKg)
            val prevSummary = "${CurrencyUtils.formatWeight(existing.quantityKg)} kg • Total ${CurrencyUtils.formatInr(existing.totalSalePrice)}"
            val newSummary = if (settlementSummary.isNotBlank()) {
                "Returned ${CurrencyUtils.formatWeight(validReturnKg)} kg • $settlementSummary"
            } else {
                "Returned ${CurrencyUtils.formatWeight(validReturnKg)} kg • Net ${CurrencyUtils.formatWeight(remainingKg)} kg (${CurrencyUtils.formatInr(newTotal)})"
            }

            val returned = existing.copy(
                quantityKg = remainingKg,
                totalSalePrice = newTotal,
                paidAmount = newPaid,
                payerAmount = newPayer,
                udhariAmount = newUdhari,
                paymentStatus = paymentStatus,
                returnedKg = totalReturnedSoFar,
                billStatus = "RETURNED",
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING
            )
            saleDao.insertSale(returned)
            recalculateCustomerUdhariInternal(existing.customerId)
            if (existing.payerCustomerId.isNotBlank()) {
                recalculateCustomerUdhariInternal(existing.payerCustomerId)
            }

            billAuditLogDao.insertAuditLog(
                BillAuditLog(
                    saleId = existing.id,
                    customerId = existing.customerId,
                    customerName = customer?.name ?: "Customer",
                    productName = product?.feedName ?: "Feed Item",
                    actionType = "RETURN",
                    previousSummary = prevSummary,
                    newSummary = newSummary,
                    reason = reason.trim().ifBlank { "Customer returned stock" },
                    performedByUserId = performedBy.id,
                    performedByUserName = performedBy.name
                )
            )
            didModify = true
            returned
        }
        if (didModify) {
            triggerAutoSync()
        }
        updatedSale
    }

    /**
     * Adds a new line item (`SaleEntry` with the same `date`, `billNumber`, and `customerId` as `anchorSale`)
     * to an existing consolidated bill during an Edit Bill flow.
     */
    suspend fun addLineItemToExistingBill(
        anchorSale: SaleEntry,
        productId: String,
        quantityKg: BigDecimal,
        pricePerKg: BigDecimal,
        reason: String,
        performedBy: User
    ): SaleEntry? = withContext(Dispatchers.IO) {
        if (anchorSale.isDeleted || anchorSale.billStatus == "CANCELLED") {
            throw IllegalStateException("Cannot add items to a cancelled or deleted bill")
        }
        if (quantityKg <= BigDecimal.ZERO) {
            throw IllegalArgumentException("Quantity must be greater than zero")
        }
        if (pricePerKg < BigDecimal.ZERO) {
            throw IllegalArgumentException("Price per kg cannot be negative")
        }
        requirePermission(performedBy.role, Permission.EDIT_DELETE_BILL)
        val newSale = db.withTransaction {
            val product = productDao.getProductById(productId) ?: return@withTransaction null
            val customer = customerDao.getCustomerById(anchorSale.customerId)

            val normQty = quantityKg.setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
            val normPrice = pricePerKg.setScale(4, RoundingMode.HALF_UP)
            val normTotal = normQty.multiply(normPrice).setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING)

            if (normQty > product.currentStockKg) {
                throw IllegalArgumentException(
                    "Insufficient stock for ${product.feedName}: requested ${CurrencyUtils.formatWeightKg(normQty)}, available ${CurrencyUtils.formatWeightKg(product.currentStockKg)}"
                )
            }

            val updatedStock = product.currentStockKg.subtract(normQty).setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
            productDao.updateProductStock(product.id, updatedStock.toPlainString())

            val created = SaleEntry(
                id = UUID.randomUUID().toString(),
                date = anchorSale.date,
                customerId = anchorSale.customerId,
                productId = product.id,
                quantityKg = normQty,
                pricePerKgAtSale = normPrice,
                costPerKgAtSale = product.averagePurchaseCostPerKg,
                totalSalePrice = normTotal,
                paidAmount = BigDecimal.ZERO,
                udhariAmount = normTotal,
                paymentStatus = PaymentStatus.UNPAID,
                soldByUserId = anchorSale.soldByUserId,
                billStatus = "EDITED",
                billNumber = anchorSale.billNumber,
                paymentMode = anchorSale.paymentMode,
                syncStatus = SyncStatus.PENDING
            )
            saleDao.insertSale(created)
            recalculateCustomerUdhariInternal(anchorSale.customerId)

            billAuditLogDao.insertAuditLog(
                BillAuditLog(
                    saleId = anchorSale.id,
                    customerId = anchorSale.customerId,
                    customerName = customer?.name ?: "Customer",
                    productName = product.feedName,
                    actionType = "EDIT",
                    previousSummary = "0 kg",
                    newSummary = "${CurrencyUtils.formatWeight(normQty)} kg (${CurrencyUtils.formatInr(normTotal)})",
                    reason = reason.trim().ifBlank { "Added item to bill" },
                    performedByUserId = performedBy.id,
                    performedByUserName = performedBy.name
                )
            )
            created
        }
        if (newSale != null) {
            triggerAutoSync()
        }
        newSale
    }

    /**
     * Undoes a just-saved sale bill (used by the 5-second Undo snackbar in New Sale Bill):
     * soft-deletes the created sale lines, restores deducted stock, and recalculates customer udhari.
     */
    suspend fun undoRecentSaleBill(saleIds: List<String>, customerId: String): Boolean = withContext(Dispatchers.IO) {
        if (saleIds.isEmpty()) return@withContext false
        val undone = db.withTransaction {
            var anyUndone = false
            val affectedPayerIds = linkedSetOf<String>()
            val now = System.currentTimeMillis()
            for (saleId in saleIds) {
                val sale = saleDao.getSaleById(saleId) ?: continue
                if (sale.isDeleted) continue
                val product = productDao.getProductById(sale.productId)
                if (product != null && sale.quantityKg > BigDecimal.ZERO) {
                    val restored = product.currentStockKg.add(sale.quantityKg)
                        .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                    productDao.updateProductStock(product.id, restored.toPlainString())
                }
                if (sale.payerCustomerId.isNotBlank()) {
                    affectedPayerIds.add(sale.payerCustomerId)
                }
                saleDao.softDeleteSale(saleId, now)
                anyUndone = true
            }
            if (anyUndone) {
                recalculateCustomerUdhariInternal(customerId)
                for (payerId in affectedPayerIds) {
                    recalculateCustomerUdhariInternal(payerId)
                }
            }
            anyUndone
        }
        if (undone) {
            triggerAutoSync()
        }
        undone
    }

    /**
     * Cancels a Sale Bill completely:
     * - Restores remaining quantityKg back to Product stock
     * - Marks billStatus = "CANCELLED" and udhariAmount = 0
     * - Recalculates Customer Udhari
     * - Records a BillAuditLog entry
     */
    suspend fun cancelSaleBill(
        saleId: String,
        reason: String,
        performedBy: User
    ): SaleEntry? = withContext(Dispatchers.IO) {
        requirePermission(performedBy.role, Permission.EDIT_DELETE_BILL)
        var didModify = false
        val primaryUpdated = db.withTransaction {
            val existing = saleDao.getSaleById(saleId) ?: return@withTransaction null
            if (existing.isDeleted || existing.billStatus == "CANCELLED") return@withTransaction existing

            val customer = customerDao.getCustomerById(existing.customerId)
            val allCustomerSales = saleDao.getSalesListByCustomer(existing.customerId)
            // C-3: Match sibling sales by billNumber + soldByUserId + checkout window so cross-device bill numbers never collide
            val siblingSales = allCustomerSales.filter {
                !it.isDeleted && it.billStatus != "CANCELLED" && (
                    (existing.billNumber.isNotBlank() &&
                        it.billNumber == existing.billNumber &&
                        it.soldByUserId == existing.soldByUserId &&
                        kotlin.math.abs(it.date - existing.date) <= 60_000L) ||
                        (existing.billNumber.isBlank() && it.billNumber.isBlank() && kotlin.math.abs(it.date - existing.date) <= 2500L)
                    )
            }.ifEmpty { listOf(existing) }

            var updatedPrimary: SaleEntry? = null
            var totalPaidOnCancelledBill = BigDecimal.ZERO
            val affectedPayerIds = linkedSetOf<String>()
            for (itemSale in siblingSales) {
                val product = productDao.getProductById(itemSale.productId)
                if (product != null && itemSale.quantityKg > BigDecimal.ZERO) {
                    val restoredStock = product.currentStockKg.add(itemSale.quantityKg)
                        .setScale(CurrencyUtils.WEIGHT_SCALE, CurrencyUtils.ROUNDING)
                    productDao.updateProductStock(product.id, restoredStock.toPlainString())
                }

                totalPaidOnCancelledBill = totalPaidOnCancelledBill.add(itemSale.paidAmount)
                if (itemSale.payerCustomerId.isNotBlank()) {
                    affectedPayerIds.add(itemSale.payerCustomerId)
                }

                val prevSummary = "${CurrencyUtils.formatWeight(itemSale.quantityKg)} kg • Total ${CurrencyUtils.formatInr(itemSale.totalSalePrice)} (Paid ${CurrencyUtils.formatInr(itemSale.paidAmount)}, Udhari ${CurrencyUtils.formatInr(itemSale.udhariAmount)})"
                val newSummary = "CANCELLED • Stock Restored (+${CurrencyUtils.formatWeight(itemSale.quantityKg)} kg)"

                val updatedSale = itemSale.copy(
                    paidAmount = BigDecimal.ZERO,
                    payerAmount = BigDecimal.ZERO,
                    udhariAmount = BigDecimal.ZERO,
                    billStatus = "CANCELLED",
                    updatedAt = System.currentTimeMillis(),
                    syncStatus = SyncStatus.PENDING
                )
                saleDao.insertSale(updatedSale)
                if (itemSale.id == existing.id || updatedPrimary == null) {
                    updatedPrimary = updatedSale
                }

                billAuditLogDao.insertAuditLog(
                    BillAuditLog(
                        saleId = itemSale.id,
                        customerId = itemSale.customerId,
                        customerName = customer?.name ?: "Customer",
                        productName = product?.feedName ?: "Feed Item",
                        actionType = "CANCEL",
                        previousSummary = prevSummary,
                        newSummary = newSummary,
                        reason = reason.trim().ifBlank { "Bill cancelled" },
                        performedByUserId = performedBy.id,
                        performedByUserName = performedBy.name
                    )
                )
            }

            // C-2: Preserve any amount a registered customer already paid on the cancelled bill as ledger advance credit.
            // Never credit the shared walk-in ledger, as walk-in refunds are settled at the counter.
            val isWalkIn = existing.customerId.isBlank() ||
                existing.customerId.equals("walk_in_customer", ignoreCase = true)
            if (totalPaidOnCancelledBill > BigDecimal.ZERO && !isWalkIn) {
                val billLabel = existing.billNumber.ifBlank { existing.id.take(6) }
                paymentDao.insertPayment(
                    PaymentEntry(
                        id = UUID.randomUUID().toString(),
                        date = System.currentTimeMillis(),
                        customerId = existing.customerId,
                        amount = totalPaidOnCancelledBill.setScale(CurrencyUtils.MONEY_SCALE, CurrencyUtils.ROUNDING),
                        linkedSaleId = existing.id,
                        note = "Credit from cancelled Bill #$billLabel",
                        collectedByUserId = performedBy.id,
                        paymentMode = existing.paymentMode.ifBlank { "CASH" },
                        syncStatus = SyncStatus.PENDING
                    )
                )
            }

            recalculateCustomerUdhariInternal(existing.customerId)
            for (payerId in affectedPayerIds) {
                recalculateCustomerUdhariInternal(payerId)
            }
            didModify = true
            updatedPrimary
        }
        if (didModify) {
            triggerAutoSync()
        }
        primaryUpdated
    }

    suspend fun restoreFromBackupJson(
        jsonText: String,
        actor: User? = null,
        performedByRole: Role? = null
    ): Int = withContext(Dispatchers.IO) {
        val actorRole = resolveActorRole(performedByRole ?: actor?.role)
        requirePermission(actorRole, Permission.MANAGE_SHOP_PROFILE)
        val root = org.json.JSONObject(jsonText)
        val now = System.currentTimeMillis()
        var restoredCount = 0
        val affectedCustomerIds = linkedSetOf<String>()

        db.withTransaction {
            val custArr = root.optJSONArray("customers")
            if (custArr != null) {
                for (i in 0 until custArr.length()) {
                    val o = custArr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim().ifBlank { continue }
                    val name = o.optString("name").trim().ifBlank { continue }
                    val promiseRaw = o.optLong("promiseDate", 0L)
                    val customer = Customer(
                        id = id,
                        name = name,
                        fatherName = o.optString("fatherName", ""),
                        phone = o.optString("phone", ""),
                        phonesJson = o.optString("phonesJson", ""),
                        village = o.optString("village", ""),
                        totalUdhari = o.optString("totalUdhari", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        creditLimit = o.optString("creditLimit", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        promiseDate = promiseRaw.takeIf { it > 0L },
                        createdAt = o.optLong("createdAt", now),
                        updatedAt = now,
                        isDeleted = o.optBoolean("isDeleted", false),
                        syncStatus = SyncStatus.PENDING
                    )
                    customerDao.insertCustomer(customer)
                    affectedCustomerIds.add(id)
                    restoredCount++
                }
            }

            val prodArr = root.optJSONArray("products")
            if (prodArr != null) {
                for (i in 0 until prodArr.length()) {
                    val o = prodArr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim().ifBlank { continue }
                    val feedName = o.optString("feedName").trim().ifBlank { continue }
                    val product = Product(
                        id = id,
                        feedName = feedName,
                        baseUnit = o.optString("baseUnit", "kg").ifBlank { "kg" },
                        kgPerBag = (o.optString("kgPerBag", "50").toBigDecimalOrNull() ?: BigDecimal("50")).max(BigDecimal.ONE),
                        currentStockKg = (o.optString("stockKg", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        sellingPricePerKg = (o.optString("sellingPricePerKg", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        looseSellingPricePerKg = (o.optString("looseSellingPricePerKg", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        averagePurchaseCostPerKg = (o.optString("costPerKg", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        isLooseOnly = o.optBoolean("isLooseOnly", false),
                        createdAt = o.optLong("createdAt", now),
                        updatedAt = now,
                        isDeleted = o.optBoolean("isDeleted", false),
                        syncStatus = SyncStatus.PENDING
                    )
                    productDao.insertProduct(product)
                    restoredCount++
                }
            }

            val salesArr = root.optJSONArray("sales")
            if (salesArr != null) {
                for (i in 0 until salesArr.length()) {
                    val o = salesArr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim().ifBlank { continue }
                    val customerId = o.optString("customerId").trim().ifBlank { continue }
                    val productId = o.optString("productId").trim().ifBlank { continue }
                    val payStatus = runCatching {
                        PaymentStatus.valueOf(o.optString("paymentStatus", PaymentStatus.PAID.name))
                    }.getOrDefault(PaymentStatus.PAID)
                    val sale = SaleEntry(
                        id = id,
                        billNumber = o.optString("billNumber", ""),
                        date = o.optLong("date", now),
                        customerId = customerId,
                        productId = productId,
                        quantityKg = (o.optString("quantityKg", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        returnedKg = (o.optString("returnedKg", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        pricePerKgAtSale = (o.optString("pricePerKgAtSale", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        costPerKgAtSale = (o.optString("costPerKgAtSale", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        totalSalePrice = (o.optString("totalSalePrice", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        paidAmount = (o.optString("paidAmount", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        payerCustomerId = o.optString("payerCustomerId", ""),
                        payerAmount = (o.optString("payerAmount", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        udhariAmount = (o.optString("udhariAmount", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        paymentStatus = payStatus,
                        paymentMode = o.optString("paymentMode", "CASH").ifBlank { "CASH" },
                        billStatus = o.optString("billStatus", "COMPLETED").ifBlank { "COMPLETED" },
                        soldByUserId = o.optString("soldByUserId", actor?.id ?: "admin"),
                        createdAt = o.optLong("createdAt", now),
                        updatedAt = now,
                        isDeleted = o.optBoolean("isDeleted", false),
                        syncStatus = SyncStatus.PENDING
                    )
                    saleDao.insertSale(sale)
                    affectedCustomerIds.add(customerId)
                    if (sale.payerCustomerId.isNotBlank()) affectedCustomerIds.add(sale.payerCustomerId)
                    restoredCount++
                }
            }

            val paymentsArr = root.optJSONArray("payments")
            if (paymentsArr != null) {
                for (i in 0 until paymentsArr.length()) {
                    val o = paymentsArr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim().ifBlank { continue }
                    val customerId = o.optString("customerId").trim().ifBlank { continue }
                    val linkedSaleId = o.optString("linkedSaleId", "").takeIf { it.isNotBlank() }
                    val payment = PaymentEntry(
                        id = id,
                        date = o.optLong("date", now),
                        customerId = customerId,
                        amount = (o.optString("amount", "0").toBigDecimalOrNull() ?: BigDecimal.ZERO).max(BigDecimal.ZERO),
                        linkedSaleId = linkedSaleId,
                        note = o.optString("note", ""),
                        paymentMode = o.optString("paymentMode", "CASH").ifBlank { "CASH" },
                        collectedByUserId = o.optString("collectedByUserId", actor?.id ?: "admin"),
                        createdAt = o.optLong("createdAt", now),
                        updatedAt = now,
                        isDeleted = o.optBoolean("isDeleted", false),
                        syncStatus = SyncStatus.PENDING
                    )
                    paymentDao.insertPayment(payment)
                    affectedCustomerIds.add(customerId)
                    restoredCount++
                }
            }

            affectedCustomerIds.forEach { cid ->
                runCatching { recalculateCustomerUdhariInternal(cid) }
            }
        }

        if (restoredCount > 0) {
            triggerAutoSync()
        }
        restoredCount
    }

    companion object {
        private val UpiModeRegex = Regex("\\b(?:UPI|GPAY|PHONEPE|PAYTM)\\b", RegexOption.IGNORE_CASE)
        private val BankModeRegex = Regex("\\b(?:BANK|NEFT|RTGS|IMPS|CHEQUE)\\b", RegexOption.IGNORE_CASE)

        fun resolvePaymentMode(paymentMode: String, note: String): String {
            val normalizedExplicit = paymentMode.trim().uppercase(Locale.ROOT)
            if (normalizedExplicit.isNotBlank() && normalizedExplicit != "CASH") {
                return normalizedExplicit
            }
            return when {
                note.contains("[UPI]", ignoreCase = true) || UpiModeRegex.containsMatchIn(note) -> "UPI"
                note.contains("[BANK]", ignoreCase = true) || BankModeRegex.containsMatchIn(note) -> "BANK"
                else -> normalizedExplicit.ifBlank { "CASH" }
            }
        }
    }
}

fun shouldRunAutoSync(
    autoSync: Boolean,
    wifiOnly: Boolean,
    isWifiConnected: Boolean
): Boolean {
    if (!autoSync) return false
    if (wifiOnly && !isWifiConnected) return false
    return true
}

fun isWifiOrUnmeteredConnected(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    } catch (_: Exception) {
        false
    }
}

