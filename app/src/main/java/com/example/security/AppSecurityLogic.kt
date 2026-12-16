package com.example.security

import com.example.model.Role

enum class AppLockTimeout(val storageKey: String, val durationMs: Long) {
    IMMEDIATE("Right away", 0L),
    ONE_MINUTE("1 minute", 60_000L),
    FIVE_MINUTES("5 minutes", 5 * 60_000L),
    NEVER("Never", Long.MAX_VALUE);

    companion object {
        fun fromStorageKey(key: String?): AppLockTimeout {
            return entries.firstOrNull { it.storageKey.equals(key?.trim(), ignoreCase = true) }
                ?: IMMEDIATE
        }
    }
}

enum class SensitiveArea {
    REPORTS,
    SUPPLIERS,
    CASHBOOK,
    STAFF_DEVICES,
    RESET_SHOP_DATA
}

data class AppSecurityConfig(
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val appLockBiometricEnabled: Boolean = false,
    val appLockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
    val sensitiveLockEnabled: Boolean = false,
    val sensitivePinHash: String = "",
    val sensitiveBiometricEnabled: Boolean = false,
    val lockReports: Boolean = true,
    val lockSuppliers: Boolean = true,
    val lockCashbook: Boolean = false,
    val lockStaffAndDevices: Boolean = true,
    val lockResetShopData: Boolean = true,
    val adminPinForDeletesReturns: Boolean = true,
    val blockScreenshots: Boolean = false
)

enum class PinValidationError {
    INVALID_FORMAT,
    CURRENT_PIN_REQUIRED,
    CURRENT_PIN_INCORRECT,
    SAME_AS_OTHER_PIN,
    CONFIRMATION_MISMATCH,
    UNAUTHORIZED_RESET
}

sealed class PinChangeValidationResult {
    data object Valid : PinChangeValidationResult()
    data class Error(val reason: PinValidationError) : PinChangeValidationResult()
}

/**
 * Pure, unit-testable security rules for KhataWise App Lock, Sensitive Area Lock,
 * PIN distinctness, old-PIN verification, and Admin-only subordinate PIN reset.
 */
object AppSecurityLogic {

    fun isValidFourDigitPin(pin: String): Boolean {
        return pin.length == 4 && pin.all { it.isDigit() }
    }

    /**
     * Validates setting or updating the App Opening PIN.
     * - If an App Opening PIN is already configured, [currentPinInput] MUST be entered and match [existingAppPinHash].
     * - The new App Opening PIN MUST NOT match the configured Sensitive / Reports PIN ([existingSensitivePinHash]).
     */
    fun validateAppPinChange(
        currentPinInput: String,
        newPin: String,
        confirmPin: String,
        existingAppPinHash: String,
        existingSensitivePinHash: String,
        verifyPinFn: (plainPin: String, storedHash: String) -> Boolean
    ): PinChangeValidationResult {
        if (existingAppPinHash.isNotBlank()) {
            if (!isValidFourDigitPin(currentPinInput)) {
                return PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_REQUIRED)
            }
            if (!verifyPinFn(currentPinInput, existingAppPinHash)) {
                return PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_INCORRECT)
            }
        }
        if (!isValidFourDigitPin(newPin)) {
            return PinChangeValidationResult.Error(PinValidationError.INVALID_FORMAT)
        }
        if (newPin != confirmPin) {
            return PinChangeValidationResult.Error(PinValidationError.CONFIRMATION_MISMATCH)
        }
        if (existingSensitivePinHash.isNotBlank() && verifyPinFn(newPin, existingSensitivePinHash)) {
            return PinChangeValidationResult.Error(PinValidationError.SAME_AS_OTHER_PIN)
        }
        return PinChangeValidationResult.Valid
    }

    /**
     * Validates setting or updating the Reports & Sensitive Information PIN.
     * - If a Sensitive PIN is already configured, [currentPinInput] MUST be entered and match [existingSensitivePinHash].
     * - The new Sensitive PIN MUST NOT match the configured App Opening PIN ([existingAppPinHash]).
     */
    fun validateSensitivePinChange(
        currentPinInput: String,
        newPin: String,
        confirmPin: String,
        existingSensitivePinHash: String,
        existingAppPinHash: String,
        verifyPinFn: (plainPin: String, storedHash: String) -> Boolean
    ): PinChangeValidationResult {
        if (existingSensitivePinHash.isNotBlank()) {
            if (!isValidFourDigitPin(currentPinInput)) {
                return PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_REQUIRED)
            }
            if (!verifyPinFn(currentPinInput, existingSensitivePinHash)) {
                return PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_INCORRECT)
            }
        }
        if (!isValidFourDigitPin(newPin)) {
            return PinChangeValidationResult.Error(PinValidationError.INVALID_FORMAT)
        }
        if (newPin != confirmPin) {
            return PinChangeValidationResult.Error(PinValidationError.CONFIRMATION_MISMATCH)
        }
        if (existingAppPinHash.isNotBlank() && verifyPinFn(newPin, existingAppPinHash)) {
            return PinChangeValidationResult.Error(PinValidationError.SAME_AS_OTHER_PIN)
        }
        return PinChangeValidationResult.Valid
    }

    /**
     * Only an ADMINISTRATOR can reset a MANAGER or STAFF member's PIN without knowing their old PIN.
     * - Admin changing their OWN PIN still requires the old PIN.
     * - Manager or Staff can NEVER reset another user's PIN without the old PIN.
     */
    fun canResetUserPinWithoutOldPin(
        actorRole: Role?,
        actorId: String,
        targetUserId: String,
        targetRole: Role
    ): Boolean {
        if (actorRole != Role.ADMINISTRATOR) return false
        if (actorId.isBlank() || targetUserId.isBlank()) return false
        if (actorId == targetUserId) return false
        return targetRole == Role.MANAGER || targetRole == Role.STAFF
    }

    /**
     * Validates changing or resetting any user account PIN (Admin, Manager, or Staff).
     */
    fun validateUserPinChange(
        actorRole: Role?,
        actorId: String,
        targetUserId: String,
        targetRole: Role,
        targetExistingPinHash: String,
        currentPinInput: String,
        newPin: String,
        confirmPin: String,
        verifyPinFn: (plainPin: String, storedHash: String) -> Boolean
    ): PinChangeValidationResult {
        val isSelf = actorId.isNotBlank() && actorId == targetUserId
        val adminOverride = canResetUserPinWithoutOldPin(actorRole, actorId, targetUserId, targetRole)

        if (!isSelf && !adminOverride) {
            return PinChangeValidationResult.Error(PinValidationError.UNAUTHORIZED_RESET)
        }

        if (targetExistingPinHash.isNotBlank() && !adminOverride) {
            if (!isValidFourDigitPin(currentPinInput)) {
                return PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_REQUIRED)
            }
            if (!verifyPinFn(currentPinInput, targetExistingPinHash)) {
                return PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_INCORRECT)
            }
        }

        if (!isValidFourDigitPin(newPin)) {
            return PinChangeValidationResult.Error(PinValidationError.INVALID_FORMAT)
        }
        if (newPin != confirmPin) {
            return PinChangeValidationResult.Error(PinValidationError.CONFIRMATION_MISMATCH)
        }
        return PinChangeValidationResult.Valid
    }

    /**
     * Returns true when the full-screen App Opening Lock screen must be displayed.
     */
    fun shouldRequireAppUnlock(
        config: AppSecurityConfig,
        isAppUnlocked: Boolean
    ): Boolean {
        if (!config.appLockEnabled) return false
        if (config.appLockPinHash.isBlank() && !config.appLockBiometricEnabled) return false
        return !isAppUnlocked
    }

    /**
     * Returns true when returning from background should re-lock the App Opening Lock.
     */
    fun shouldLockAppOnResume(
        config: AppSecurityConfig,
        lastBackgroundedAtMs: Long,
        nowMs: Long
    ): Boolean {
        if (!config.appLockEnabled) return false
        if (config.appLockPinHash.isBlank() && !config.appLockBiometricEnabled) return false
        if (lastBackgroundedAtMs <= 0L) return false
        if (config.appLockTimeout == AppLockTimeout.NEVER) return false
        if (nowMs < lastBackgroundedAtMs) return true
        val elapsedMs = nowMs - lastBackgroundedAtMs
        return when (config.appLockTimeout) {
            AppLockTimeout.IMMEDIATE -> true
            AppLockTimeout.ONE_MINUTE -> elapsedMs >= AppLockTimeout.ONE_MINUTE.durationMs
            AppLockTimeout.FIVE_MINUTES -> elapsedMs >= AppLockTimeout.FIVE_MINUTES.durationMs
            AppLockTimeout.NEVER -> false
        }
    }

    /**
     * Returns true when a sensitive feature (Reports, Suppliers/Purchases, Cashbook,
     * or Admin-only Staff/Roles/Devices and Reset All Shop Data) must be gated behind
     * the Sensitive Information / Reports PIN.
     */
    fun shouldRequireSensitiveUnlock(
        config: AppSecurityConfig,
        area: SensitiveArea,
        isSensitiveUnlocked: Boolean,
        actorRole: Role? = Role.ADMINISTRATOR
    ): Boolean {
        if (!config.sensitiveLockEnabled) return false
        if (isSensitiveUnlocked) return false
        if (config.sensitivePinHash.isBlank() && !config.sensitiveBiometricEnabled) return false
        return when (area) {
            SensitiveArea.REPORTS -> config.lockReports
            SensitiveArea.SUPPLIERS -> config.lockSuppliers
            SensitiveArea.CASHBOOK -> config.lockCashbook
            SensitiveArea.STAFF_DEVICES -> actorRole == Role.ADMINISTRATOR && config.lockStaffAndDevices
            SensitiveArea.RESET_SHOP_DATA -> actorRole == Role.ADMINISTRATOR && config.lockResetShopData
        }
    }
}
