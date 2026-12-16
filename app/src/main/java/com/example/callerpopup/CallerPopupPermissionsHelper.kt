package com.example.callerpopup

import android.Manifest
import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

data class CallerPopupPermissionSnapshot(
    val isSupportedAndroidVersion: Boolean,
    val hasCallScreeningRole: Boolean,
    val hasOverlayPermission: Boolean,
    val hasPhoneStatePermission: Boolean,
    val isRestrictedOemDevice: Boolean,
    val hasCallLogPermission: Boolean = false
)

/**
 * Android 10+ permission checks and system settings launchers for Caller Popup (§2.2, §2.3, §5).
 */
object CallerPopupPermissionsHelper {

    fun isSupportedDevice(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun hasCallScreeningRole(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager != null && roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        } catch (_: Throwable) {
            false
        }
    }

    fun createCallScreeningRoleIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return try {
            Settings.canDrawOverlays(context)
        } catch (_: Throwable) {
            false
        }
    }

    fun createOverlaySettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun hasPhoneStatePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallLogPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isRestrictedOemDevice(): Boolean {
        return CallerPopupLogic.isRestrictedOemBrand(Build.MANUFACTURER, Build.BRAND)
    }

    fun isDeviceLocked(context: Context): Boolean {
        return try {
            val km = context.getSystemService(KeyguardManager::class.java)
            km?.isKeyguardLocked == true
        } catch (_: Throwable) {
            false
        }
    }

    fun snapshot(context: Context): CallerPopupPermissionSnapshot {
        return CallerPopupPermissionSnapshot(
            isSupportedAndroidVersion = isSupportedDevice(),
            hasCallScreeningRole = hasCallScreeningRole(context),
            hasOverlayPermission = hasOverlayPermission(context),
            hasPhoneStatePermission = hasPhoneStatePermission(context),
            isRestrictedOemDevice = isRestrictedOemDevice(),
            hasCallLogPermission = hasCallLogPermission(context)
        )
    }

    /**
     * Opens OEM "Display pop-up windows while running in background" settings on Xiaomi, Vivo, Oppo, Realme,
     * falling back safely to Android App Details settings.
     */
    fun openOemBackgroundPopupSettings(context: Context) {
        val pkg = context.packageName
        val candidates = listOf(
            // Xiaomi / MIUI / HyperOS Permissions Editor
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                putExtra("extra_pkgname", pkg)
            },
            Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", pkg)
            },
            // Vivo / iQOO Permission Manager
            Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity"
                )
                putExtra("packagename", pkg)
            },
            // Oppo / Realme ColorOS Floating Window / Permission
            Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.sysfloatwindow.FloatWindowListActivity"
                )
            }
        )
        launchFirstAvailableIntent(context, candidates)
    }

    /**
     * Opens OEM Autostart settings on Xiaomi, Vivo, Oppo, Realme,
     * falling back safely to Android App Details settings.
     */
    fun openOemAutostartSettings(context: Context) {
        val candidates = listOf(
            // Xiaomi / MIUI / HyperOS
            Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            },
            // Vivo / iQOO
            Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
                )
            },
            // Oppo / Realme
            Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.permission.startup.StartupAppListActivity"
                )
            }
        )
        launchFirstAvailableIntent(context, candidates)
    }

    fun openAppDetailsSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    private fun launchFirstAvailableIntent(context: Context, intents: List<Intent>) {
        val pm = context.packageManager
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return
                }
            } catch (_: Throwable) {}
        }
        openAppDetailsSettings(context)
    }
}
