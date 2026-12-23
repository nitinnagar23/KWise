package com.example.security

import android.content.Context
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent private storage for KhataWise App Lock & Sensitive Information security settings.
 * All PINs are stored exclusively as salted PBKDF2-HMAC-SHA256 hashes (never plaintext).
 */
class AppSecurityPreferences private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val legacyPrefs = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(loadConfigWithMigration())
    val configFlow: StateFlow<AppSecurityConfig> = _configFlow.asStateFlow()

    val currentConfig: AppSecurityConfig
        get() = _configFlow.value

    private fun loadConfigWithMigration(): AppSecurityConfig {
        if (!prefs.getBoolean(KEY_MIGRATED_V2, false)) {
            migrateFromLegacyIfNeeded()
        }
        return readConfig()
    }

    private fun migrateFromLegacyIfNeeded() {
        val legacyHash = legacyPrefs.getString("app_lock_pin_hash", "") ?: ""
        val legacyPlain = legacyPrefs.getString("app_lock_pin", "") ?: ""
        val resolvedAppHash = when {
            legacyHash.startsWith("PBKDF2$", ignoreCase = true) -> legacyHash
            AppSecurityLogic.isValidFourDigitPin(legacyPlain) -> SecurityUtils.hashPin(legacyPlain)
            else -> ""
        }
        // Scrub any legacy plaintext PIN immediately
        if (legacyPlain.isNotBlank()) {
            legacyPrefs.edit().remove("app_lock_pin").apply()
        }

        val legacyLockEnabled = legacyPrefs.getBoolean("lock_app_enabled", false) && resolvedAppHash.isNotBlank()
        val legacyFingerprint = legacyPrefs.getBoolean("unlock_fingerprint", false)
        val legacyTimeout = AppLockTimeout.fromStorageKey(legacyPrefs.getString("auto_lock_after", "Right away"))
        val legacyAdminDeletes = legacyPrefs.getBoolean("admin_pin_deletes_returns", true)
        val legacyBlockScreenshots = legacyPrefs.getBoolean("block_screenshots", false)

        prefs.edit()
            .putBoolean(KEY_MIGRATED_V2, true)
            .putBoolean(KEY_APP_LOCK_ENABLED, legacyLockEnabled)
            .putString(KEY_APP_LOCK_PIN_HASH, resolvedAppHash)
            .putBoolean(KEY_APP_LOCK_BIOMETRIC, legacyFingerprint)
            .putString(KEY_APP_LOCK_TIMEOUT, legacyTimeout.storageKey)
            .putBoolean(KEY_SENSITIVE_LOCK_ENABLED, false)
            .putString(KEY_SENSITIVE_PIN_HASH, "")
            .putBoolean(KEY_SENSITIVE_BIOMETRIC, false)
            .putBoolean(KEY_LOCK_REPORTS, true)
            .putBoolean(KEY_LOCK_SUPPLIERS, true)
            .putBoolean(KEY_LOCK_CASHBOOK, false)
            .putBoolean(KEY_LOCK_STAFF_DEVICES, true)
            .putBoolean(KEY_LOCK_RESET_SHOP_DATA, true)
            .putBoolean(KEY_ADMIN_PIN_DELETES_RETURNS, legacyAdminDeletes)
            .putBoolean(KEY_BLOCK_SCREENSHOTS, legacyBlockScreenshots)
            .apply()
    }

    private fun readConfig(): AppSecurityConfig {
        return AppSecurityConfig(
            appLockEnabled = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false),
            appLockPinHash = prefs.getString(KEY_APP_LOCK_PIN_HASH, "") ?: "",
            appLockBiometricEnabled = prefs.getBoolean(KEY_APP_LOCK_BIOMETRIC, false),
            appLockTimeout = AppLockTimeout.fromStorageKey(prefs.getString(KEY_APP_LOCK_TIMEOUT, AppLockTimeout.IMMEDIATE.storageKey)),
            sensitiveLockEnabled = prefs.getBoolean(KEY_SENSITIVE_LOCK_ENABLED, false),
            sensitivePinHash = prefs.getString(KEY_SENSITIVE_PIN_HASH, "") ?: "",
            sensitiveBiometricEnabled = prefs.getBoolean(KEY_SENSITIVE_BIOMETRIC, false),
            lockReports = prefs.getBoolean(KEY_LOCK_REPORTS, true),
            lockSuppliers = prefs.getBoolean(KEY_LOCK_SUPPLIERS, true),
            lockCashbook = prefs.getBoolean(KEY_LOCK_CASHBOOK, false),
            lockStaffAndDevices = prefs.getBoolean(KEY_LOCK_STAFF_DEVICES, true),
            lockResetShopData = prefs.getBoolean(KEY_LOCK_RESET_SHOP_DATA, true),
            adminPinForDeletesReturns = prefs.getBoolean(KEY_ADMIN_PIN_DELETES_RETURNS, true),
            blockScreenshots = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false)
        )
    }

    private fun refresh() {
        _configFlow.value = readConfig()
    }

    /**
     * Sets or updates the App Opening PIN.
     * Automatically requires verifying the current App Opening PIN if one is already set,
     * and prevents matching the Sensitive / Reports PIN.
     */
    fun setOrUpdateAppPin(
        currentPinInput: String,
        newPin: String,
        confirmPin: String,
        autoEnableAppLock: Boolean = true
    ): PinChangeValidationResult {
        val cleanCurrent = SecurityUtils.normalizePinDigits(currentPinInput)
        val cleanNew = SecurityUtils.normalizePinDigits(newPin)
        val cleanConfirm = SecurityUtils.normalizePinDigits(confirmPin)
        val cfg = currentConfig
        val validation = AppSecurityLogic.validateAppPinChange(
            currentPinInput = cleanCurrent,
            newPin = cleanNew,
            confirmPin = cleanConfirm,
            existingAppPinHash = cfg.appLockPinHash,
            existingSensitivePinHash = cfg.sensitivePinHash,
            verifyPinFn = { plain, hash -> SecurityUtils.verifyPin(plain, hash) }
        )
        if (validation is PinChangeValidationResult.Error) return validation

        val newHash = SecurityUtils.hashPin(cleanNew)
        val editor = prefs.edit().putString(KEY_APP_LOCK_PIN_HASH, newHash)
        if (autoEnableAppLock) {
            editor.putBoolean(KEY_APP_LOCK_ENABLED, true)
        }
        editor.commit()

        // Keep legacy prefs mirrored for compatibility (hash only, never plaintext)
        legacyPrefs.edit()
            .remove("app_lock_pin")
            .putString("app_lock_pin_hash", newHash)
            .putBoolean("lock_app_enabled", if (autoEnableAppLock) true else cfg.appLockEnabled)
            .apply()

        SecurityUtils.resetLockout(APP_LOCK_LOCKOUT_KEY, appContext)
        refresh()
        return PinChangeValidationResult.Valid
    }

    /**
     * Sets or updates the Reports & Sensitive Information PIN.
     * Automatically requires verifying the current Sensitive PIN if one is already set,
     * and prevents matching the App Opening PIN.
     */
    fun setOrUpdateSensitivePin(
        currentPinInput: String,
        newPin: String,
        confirmPin: String,
        autoEnableSensitiveLock: Boolean = true
    ): PinChangeValidationResult {
        val cleanCurrent = SecurityUtils.normalizePinDigits(currentPinInput)
        val cleanNew = SecurityUtils.normalizePinDigits(newPin)
        val cleanConfirm = SecurityUtils.normalizePinDigits(confirmPin)
        val cfg = currentConfig
        val validation = AppSecurityLogic.validateSensitivePinChange(
            currentPinInput = cleanCurrent,
            newPin = cleanNew,
            confirmPin = cleanConfirm,
            existingSensitivePinHash = cfg.sensitivePinHash,
            existingAppPinHash = cfg.appLockPinHash,
            verifyPinFn = { plain, hash -> SecurityUtils.verifyPin(plain, hash) }
        )
        if (validation is PinChangeValidationResult.Error) return validation

        val newHash = SecurityUtils.hashPin(cleanNew)
        val editor = prefs.edit().putString(KEY_SENSITIVE_PIN_HASH, newHash)
        if (autoEnableSensitiveLock) {
            editor.putBoolean(KEY_SENSITIVE_LOCK_ENABLED, true)
        }
        editor.commit()

        legacyPrefs.edit()
            .putBoolean("ask_pin_reports_cashbook", if (autoEnableSensitiveLock) true else cfg.sensitiveLockEnabled)
            .apply()

        SecurityUtils.resetLockout(SENSITIVE_LOCK_LOCKOUT_KEY, appContext)
        refresh()
        return PinChangeValidationResult.Valid
    }

    fun verifyAppPinWithLockout(pinInput: String): com.example.util.PinVerifyResult {
        val hash = currentConfig.appLockPinHash
        if (hash.isBlank()) {
            return com.example.util.PinVerifyResult.Failed(0)
        }
        return SecurityUtils.verifyPinWithLockout(
            pin = pinInput,
            storedHash = hash,
            userId = APP_LOCK_LOCKOUT_KEY,
            context = appContext
        )
    }

    fun verifySensitivePinWithLockout(pinInput: String): com.example.util.PinVerifyResult {
        val hash = currentConfig.sensitivePinHash
        if (hash.isBlank()) {
            return com.example.util.PinVerifyResult.Failed(0)
        }
        return SecurityUtils.verifyPinWithLockout(
            pin = pinInput,
            storedHash = hash,
            userId = SENSITIVE_LOCK_LOCKOUT_KEY,
            context = appContext
        )
    }

    fun verifyCurrentAppPin(pinInput: String): Boolean {
        val hash = currentConfig.appLockPinHash
        if (hash.isBlank()) return true
        return SecurityUtils.verifyPin(pinInput, hash)
    }

    fun verifyCurrentSensitivePin(pinInput: String): Boolean {
        val hash = currentConfig.sensitivePinHash
        if (hash.isBlank()) return true
        return SecurityUtils.verifyPin(pinInput, hash)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
        legacyPrefs.edit().putBoolean("lock_app_enabled", enabled).apply()
        refresh()
    }

    fun setAppLockBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK_BIOMETRIC, enabled).apply()
        legacyPrefs.edit().putBoolean("unlock_fingerprint", enabled).apply()
        refresh()
    }

    fun setAppLockTimeout(timeout: AppLockTimeout) {
        prefs.edit().putString(KEY_APP_LOCK_TIMEOUT, timeout.storageKey).apply()
        legacyPrefs.edit().putString("auto_lock_after", timeout.storageKey).apply()
        refresh()
    }

    fun setSensitiveLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SENSITIVE_LOCK_ENABLED, enabled).apply()
        legacyPrefs.edit().putBoolean("ask_pin_reports_cashbook", enabled).apply()
        refresh()
    }

    fun setSensitiveBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SENSITIVE_BIOMETRIC, enabled).apply()
        refresh()
    }

    fun setLockReports(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_REPORTS, enabled).apply()
        refresh()
    }

    fun setLockSuppliers(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_SUPPLIERS, enabled).apply()
        refresh()
    }

    fun setLockCashbook(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_CASHBOOK, enabled).apply()
        refresh()
    }

    fun setLockStaffAndDevices(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_STAFF_DEVICES, enabled).apply()
        refresh()
    }

    fun setLockResetShopData(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_RESET_SHOP_DATA, enabled).apply()
        refresh()
    }

    fun setAdminPinForDeletesReturns(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ADMIN_PIN_DELETES_RETURNS, enabled).apply()
        legacyPrefs.edit().putBoolean("admin_pin_deletes_returns", enabled).apply()
        refresh()
    }

    fun setBlockScreenshots(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, enabled).apply()
        legacyPrefs.edit().putBoolean("block_screenshots", enabled).apply()
        refresh()
    }

    /**
     * Clears all app lock and sensitive-area security preferences when the shop is permanently deleted
     * or wiped for a fresh shop registration. Marks migration complete so legacy keys are never re-imported.
     */
    fun clearAllForShopReset() {
        prefs.edit().clear().putBoolean(KEY_MIGRATED_V2, true).commit()
        legacyPrefs.edit().clear().commit()
        refresh()
    }

    companion object {
        private const val PREFS_NAME = "khatawise_app_security_prefs"
        private const val LEGACY_PREFS_NAME = "khatawise_settings_extra_prefs"

        const val APP_LOCK_LOCKOUT_KEY = "khatawise_app_opening_pin"
        const val SENSITIVE_LOCK_LOCKOUT_KEY = "khatawise_sensitive_reports_pin"

        private const val KEY_MIGRATED_V2 = "migrated_v2"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_APP_LOCK_PIN_HASH = "app_lock_pin_hash"
        private const val KEY_APP_LOCK_BIOMETRIC = "app_lock_biometric"
        private const val KEY_APP_LOCK_TIMEOUT = "app_lock_timeout"
        private const val KEY_SENSITIVE_LOCK_ENABLED = "sensitive_lock_enabled"
        private const val KEY_SENSITIVE_PIN_HASH = "sensitive_pin_hash"
        private const val KEY_SENSITIVE_BIOMETRIC = "sensitive_biometric"
        private const val KEY_LOCK_REPORTS = "lock_reports"
        private const val KEY_LOCK_SUPPLIERS = "lock_suppliers"
        private const val KEY_LOCK_CASHBOOK = "lock_cashbook"
        private const val KEY_LOCK_STAFF_DEVICES = "lock_staff_devices"
        private const val KEY_LOCK_RESET_SHOP_DATA = "lock_reset_shop_data"
        private const val KEY_ADMIN_PIN_DELETES_RETURNS = "admin_pin_deletes_returns"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"

        @Volatile
        private var INSTANCE: AppSecurityPreferences? = null

        fun getInstance(context: Context): AppSecurityPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppSecurityPreferences(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
