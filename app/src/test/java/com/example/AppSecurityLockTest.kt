package com.example

import com.example.model.Role
import com.example.security.AppLockTimeout
import com.example.security.AppSecurityConfig
import com.example.security.AppSecurityLogic
import com.example.security.PinChangeValidationResult
import com.example.security.PinValidationError
import com.example.security.SensitiveArea
import com.example.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSecurityLockTest {

    private val verifyWithPbkdf2: (String, String) -> Boolean = { plain, hash ->
        SecurityUtils.verifyPin(plain, hash)
    }

    @Test
    fun appOpeningPin_and_sensitivePin_cannotBeTheSame() {
        val appPinHash = SecurityUtils.hashPin("1357")

        // Setting Sensitive/Reports PIN to match App Opening PIN must fail
        val sameSensitiveResult = AppSecurityLogic.validateSensitivePinChange(
            currentPinInput = "",
            newPin = "1357",
            confirmPin = "1357",
            existingSensitivePinHash = "",
            existingAppPinHash = appPinHash,
            verifyPinFn = verifyWithPbkdf2
        )
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.SAME_AS_OTHER_PIN),
            sameSensitiveResult
        )

        // Setting a distinct Sensitive/Reports PIN succeeds
        val distinctSensitiveResult = AppSecurityLogic.validateSensitivePinChange(
            currentPinInput = "",
            newPin = "2468",
            confirmPin = "2468",
            existingSensitivePinHash = "",
            existingAppPinHash = appPinHash,
            verifyPinFn = verifyWithPbkdf2
        )
        assertEquals(PinChangeValidationResult.Valid, distinctSensitiveResult)

        // Updating App Opening PIN to match existing Sensitive PIN must fail
        val sensitivePinHash = SecurityUtils.hashPin("2468")
        val appMatchesSensitiveResult = AppSecurityLogic.validateAppPinChange(
            currentPinInput = "1357",
            newPin = "2468",
            confirmPin = "2468",
            existingAppPinHash = appPinHash,
            existingSensitivePinHash = sensitivePinHash,
            verifyPinFn = verifyWithPbkdf2
        )
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.SAME_AS_OTHER_PIN),
            appMatchesSensitiveResult
        )
    }

    @Test
    fun updatingExistingAppOrSensitivePin_requiresLastPinFirst() {
        val existingAppHash = SecurityUtils.hashPin("1122")
        val existingSensitiveHash = SecurityUtils.hashPin("3344")

        // Missing current App PIN
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_REQUIRED),
            AppSecurityLogic.validateAppPinChange(
                currentPinInput = "",
                newPin = "5566",
                confirmPin = "5566",
                existingAppPinHash = existingAppHash,
                existingSensitivePinHash = existingSensitiveHash,
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Wrong current App PIN
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_INCORRECT),
            AppSecurityLogic.validateAppPinChange(
                currentPinInput = "9999",
                newPin = "5566",
                confirmPin = "5566",
                existingAppPinHash = existingAppHash,
                existingSensitivePinHash = existingSensitiveHash,
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Correct current App PIN + distinct new PIN -> Valid
        assertEquals(
            PinChangeValidationResult.Valid,
            AppSecurityLogic.validateAppPinChange(
                currentPinInput = "1122",
                newPin = "5566",
                confirmPin = "5566",
                existingAppPinHash = existingAppHash,
                existingSensitivePinHash = existingSensitiveHash,
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Wrong current Sensitive PIN -> Rejected
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_INCORRECT),
            AppSecurityLogic.validateSensitivePinChange(
                currentPinInput = "0000",
                newPin = "7788",
                confirmPin = "7788",
                existingSensitivePinHash = existingSensitiveHash,
                existingAppPinHash = existingAppHash,
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Correct current Sensitive PIN -> Valid
        assertEquals(
            PinChangeValidationResult.Valid,
            AppSecurityLogic.validateSensitivePinChange(
                currentPinInput = "3344",
                newPin = "7788",
                confirmPin = "7788",
                existingSensitivePinHash = existingSensitiveHash,
                existingAppPinHash = existingAppHash,
                verifyPinFn = verifyWithPbkdf2
            )
        )
    }

    @Test
    fun onlyAdminCanResetManagerOrStaffWithoutOldPin_andSelfUpdateAlwaysRequiresOldPin() {
        val managerPinHash = SecurityUtils.hashPin("4321")
        val staffPinHash = SecurityUtils.hashPin("5678")
        val adminPinHash = SecurityUtils.hashPin("9012")

        // Admin CAN reset Manager without old PIN
        assertTrue(
            AppSecurityLogic.canResetUserPinWithoutOldPin(
                actorRole = Role.ADMINISTRATOR,
                actorId = "admin-1",
                targetUserId = "mgr-1",
                targetRole = Role.MANAGER
            )
        )
        assertEquals(
            PinChangeValidationResult.Valid,
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.ADMINISTRATOR,
                actorId = "admin-1",
                targetUserId = "mgr-1",
                targetRole = Role.MANAGER,
                targetExistingPinHash = managerPinHash,
                currentPinInput = "",
                newPin = "8888",
                confirmPin = "8888",
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Admin CAN reset Staff without old PIN
        assertEquals(
            PinChangeValidationResult.Valid,
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.ADMINISTRATOR,
                actorId = "admin-1",
                targetUserId = "staff-1",
                targetRole = Role.STAFF,
                targetExistingPinHash = staffPinHash,
                currentPinInput = "",
                newPin = "7777",
                confirmPin = "7777",
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Admin changing OWN PIN MUST provide old PIN
        assertFalse(
            AppSecurityLogic.canResetUserPinWithoutOldPin(
                actorRole = Role.ADMINISTRATOR,
                actorId = "admin-1",
                targetUserId = "admin-1",
                targetRole = Role.ADMINISTRATOR
            )
        )
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_REQUIRED),
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.ADMINISTRATOR,
                actorId = "admin-1",
                targetUserId = "admin-1",
                targetRole = Role.ADMINISTRATOR,
                targetExistingPinHash = adminPinHash,
                currentPinInput = "",
                newPin = "1111",
                confirmPin = "1111",
                verifyPinFn = verifyWithPbkdf2
            )
        )
        assertEquals(
            PinChangeValidationResult.Valid,
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.ADMINISTRATOR,
                actorId = "admin-1",
                targetUserId = "admin-1",
                targetRole = Role.ADMINISTRATOR,
                targetExistingPinHash = adminPinHash,
                currentPinInput = "9012",
                newPin = "1111",
                confirmPin = "1111",
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Manager CANNOT reset Staff PIN without Admin role
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.UNAUTHORIZED_RESET),
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.MANAGER,
                actorId = "mgr-1",
                targetUserId = "staff-1",
                targetRole = Role.STAFF,
                targetExistingPinHash = staffPinHash,
                currentPinInput = "",
                newPin = "2222",
                confirmPin = "2222",
                verifyPinFn = verifyWithPbkdf2
            )
        )

        // Manager & Staff CAN update their own PIN ONLY if they know the old PIN
        assertEquals(
            PinChangeValidationResult.Error(PinValidationError.CURRENT_PIN_INCORRECT),
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.MANAGER,
                actorId = "mgr-1",
                targetUserId = "mgr-1",
                targetRole = Role.MANAGER,
                targetExistingPinHash = managerPinHash,
                currentPinInput = "0000",
                newPin = "6543",
                confirmPin = "6543",
                verifyPinFn = verifyWithPbkdf2
            )
        )
        assertEquals(
            PinChangeValidationResult.Valid,
            AppSecurityLogic.validateUserPinChange(
                actorRole = Role.STAFF,
                actorId = "staff-1",
                targetUserId = "staff-1",
                targetRole = Role.STAFF,
                targetExistingPinHash = staffPinHash,
                currentPinInput = "5678",
                newPin = "6543",
                confirmPin = "6543",
                verifyPinFn = verifyWithPbkdf2
            )
        )
    }

    @Test
    fun appLockAndSensitiveAreaLockRules_enforceTimeoutsAndFeatureToggles() {
        val appHash = SecurityUtils.hashPin("1234")
        val sensitiveHash = SecurityUtils.hashPin("5678")

        val cfg = AppSecurityConfig(
            appLockEnabled = true,
            appLockPinHash = appHash,
            appLockBiometricEnabled = false,
            appLockTimeout = AppLockTimeout.ONE_MINUTE,
            sensitiveLockEnabled = true,
            sensitivePinHash = sensitiveHash,
            sensitiveBiometricEnabled = false,
            lockReports = true,
            lockSuppliers = true,
            lockCashbook = false,
            blockScreenshots = true
        )

        // App Opening Lock enforces when locked, clears when unlocked
        assertTrue(AppSecurityLogic.shouldRequireAppUnlock(cfg, isAppUnlocked = false))
        assertFalse(AppSecurityLogic.shouldRequireAppUnlock(cfg, isAppUnlocked = true))

        // Background resume timeout check (1 minute)
        val bgAt = 1_000_000L
        assertFalse(AppSecurityLogic.shouldLockAppOnResume(cfg, bgAt, bgAt + 30_000L))
        assertTrue(AppSecurityLogic.shouldLockAppOnResume(cfg, bgAt, bgAt + 60_000L))

        // Immediate timeout locks even after 1ms
        val immediateCfg = cfg.copy(appLockTimeout = AppLockTimeout.IMMEDIATE)
        assertTrue(AppSecurityLogic.shouldLockAppOnResume(immediateCfg, bgAt, bgAt + 1L))

        // Sensitive Areas lock Reports & Suppliers, leave Cashbook open when disabled
        assertTrue(AppSecurityLogic.shouldRequireSensitiveUnlock(cfg, SensitiveArea.REPORTS, isSensitiveUnlocked = false))
        assertTrue(AppSecurityLogic.shouldRequireSensitiveUnlock(cfg, SensitiveArea.SUPPLIERS, isSensitiveUnlocked = false))
        assertFalse(AppSecurityLogic.shouldRequireSensitiveUnlock(cfg, SensitiveArea.CASHBOOK, isSensitiveUnlocked = false))
        assertFalse(AppSecurityLogic.shouldRequireSensitiveUnlock(cfg, SensitiveArea.REPORTS, isSensitiveUnlocked = true))
    }

    @Test
    fun securityUtils_verifiesValidPinAndNeverThrowsOnMalformedHashes() {
        val hashed = SecurityUtils.hashPin("4826")
        assertTrue(hashed.startsWith("PBKDF2$") || hashed.startsWith("PBKDF2SHA1$"))
        assertTrue(SecurityUtils.verifyPin("4826", hashed))
        assertFalse(SecurityUtils.verifyPin("0000", hashed))
        assertFalse(SecurityUtils.verifyPin("", hashed))

        // Corrupt / truncated / non-base64 stored hashes must cleanly return false without crashing
        assertFalse(SecurityUtils.verifyPin("4826", ""))
        assertFalse(SecurityUtils.verifyPin("4826", "PBKDF2\$"))
        assertFalse(SecurityUtils.verifyPin("4826", "PBKDF2\$not_an_int\$salt\$hash"))
        assertFalse(SecurityUtils.verifyPin("4826", "PBKDF2\$12000\$***invalid_base64***\$***"))
        assertFalse(SecurityUtils.verifyPin("4826", "PBKDF2SHA1\$12000\$@@@\$@@@"))
        assertFalse(SecurityUtils.verifyPin("4826", "legacy_plaintext_hash_mismatch"))
    }

    @Test
    fun securityUtils_normalizesUnicodeDigitsAndVerifiesWithoutOverflow() {
        assertEquals("4826", SecurityUtils.normalizePinDigits("४८२६"))
        assertEquals("1357", SecurityUtils.normalizePinDigits(" 1-3 5.7 "))

        val hash = SecurityUtils.hashPin("4826")
        assertTrue(SecurityUtils.verifyPin("४८२६", hash))
        assertTrue(SecurityUtils.verifyPin("4826", SecurityUtils.hashPin("४८२६")))

        SecurityUtils.resetLockout(userId = "unit-named-arg-test")
        val namedRes = SecurityUtils.verifyPinWithLockout(
            pin = "4826",
            storedHash = hash,
            userId = "unit-named-arg-test",
            context = null
        )
        assertTrue(namedRes.isSuccess)
    }

    @Test
    fun adminDevices_includeStaffRolesDevicesAndResetShopDataInSensitivePin() {
        val sensitiveHash = SecurityUtils.hashPin("7410")
        val cfg = AppSecurityConfig(
            sensitiveLockEnabled = true,
            sensitivePinHash = sensitiveHash,
            lockReports = true,
            lockSuppliers = true,
            lockCashbook = false,
            lockStaffAndDevices = true,
            lockResetShopData = true
        )

        // Admin devices require Sensitive PIN for Staff/Roles/Devices and Reset All Shop Data
        assertTrue(
            AppSecurityLogic.shouldRequireSensitiveUnlock(
                config = cfg,
                area = SensitiveArea.STAFF_DEVICES,
                isSensitiveUnlocked = false,
                actorRole = Role.ADMINISTRATOR
            )
        )
        assertTrue(
            AppSecurityLogic.shouldRequireSensitiveUnlock(
                config = cfg,
                area = SensitiveArea.RESET_SHOP_DATA,
                isSensitiveUnlocked = false,
                actorRole = Role.ADMINISTRATOR
            )
        )

        // Non-Admin roles do not trigger Admin-only gates
        assertFalse(
            AppSecurityLogic.shouldRequireSensitiveUnlock(
                config = cfg,
                area = SensitiveArea.STAFF_DEVICES,
                isSensitiveUnlocked = false,
                actorRole = Role.MANAGER
            )
        )
        assertFalse(
            AppSecurityLogic.shouldRequireSensitiveUnlock(
                config = cfg,
                area = SensitiveArea.RESET_SHOP_DATA,
                isSensitiveUnlocked = false,
                actorRole = Role.STAFF
            )
        )

        // Individual toggles disable protection cleanly when turned off
        val unlockedConfig = cfg.copy(lockStaffAndDevices = false, lockResetShopData = false)
        assertFalse(
            AppSecurityLogic.shouldRequireSensitiveUnlock(
                config = unlockedConfig,
                area = SensitiveArea.STAFF_DEVICES,
                isSensitiveUnlocked = false,
                actorRole = Role.ADMINISTRATOR
            )
        )
        assertFalse(
            AppSecurityLogic.shouldRequireSensitiveUnlock(
                config = unlockedConfig,
                area = SensitiveArea.RESET_SHOP_DATA,
                isSensitiveUnlocked = false,
                actorRole = Role.ADMINISTRATOR
            )
        )
    }
}


