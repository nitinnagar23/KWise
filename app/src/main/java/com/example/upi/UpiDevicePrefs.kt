package com.example.upi

import android.content.Context
import java.io.File

/**
 * Local-only per-device storage for the device's default UPI ID (§5.3)
 * and cache directory management for shared UPI QR PNG files (§6).
 *
 * CRITICAL: The default UPI account ID is stored strictly in local SharedPreferences
 * and is NEVER synced to Room or Firestore so two phones can use different defaults.
 */
object UpiDevicePrefs {
    private const val PREFS_NAME = "khatawise_upi_device_prefs"
    private const val KEY_DEFAULT_UPI_ID = "default_upi_account_id"
    const val QR_CACHE_SUBDIR = "upi_qr"
    const val CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun getDefaultUpiAccountId(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DEFAULT_UPI_ID, null)?.takeIf { it.isNotBlank() }
    }

    fun setDefaultUpiAccountId(context: Context, accountId: String?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (accountId.isNullOrBlank()) {
                remove(KEY_DEFAULT_UPI_ID)
            } else {
                putString(KEY_DEFAULT_UPI_ID, accountId.trim())
            }
        }.apply()
    }

    fun getQrCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, QR_CACHE_SUBDIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Deletes cached UPI QR PNGs older than [maxAgeMs] (default 24 hours).
     */
    fun cleanupOldQrCacheFiles(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMs: Long = CACHE_MAX_AGE_MS
    ) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, QR_CACHE_SUBDIR)
            if (!dir.exists() || !dir.isDirectory) return
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (nowMillis - file.lastModified()) > maxAgeMs) {
                    file.delete()
                }
            }
        }
    }

    /**
     * Clears all cached UPI QR PNGs (e.g., when app closes).
     */
    fun clearAllQrCacheFiles(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, QR_CACHE_SUBDIR)
            if (!dir.exists() || !dir.isDirectory) return
            dir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        }
    }
}
