package com.example.callerpopup

import android.content.Context
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Fast on-device phone index for Caller Popup (Guidelines §2.1 & §2.2).
 *
 * - Keeps an in-memory map backed by a private JSON file in `context.filesDir`
 *   so `CallScreeningService` lookups finish in well under 100 ms even on cold start.
 * - Updated whenever a customer is added, edited, deleted, or billed.
 * - Strictly private: never logs phone numbers and never transmits over network.
 */
class CallerPhoneIndexStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val indexFile = File(appContext.filesDir, INDEX_FILE_NAME)
    private val memoryIndex = ConcurrentHashMap<String, CallerIndexEntry>()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var loadedFromDisk = false

    fun lookup(rawPhoneNumber: String?): CallerIndexEntry? {
        val key = CallerPopupLogic.normalizePhoneToLast10Digits(rawPhoneNumber) ?: return null
        ensureLoadedFromDisk()
        return memoryIndex[key]
    }

    /**
     * Fast-path index lookup with synchronous Room fallback when the on-disk index has not yet
     * been populated (e.g., cold start triggered directly by an incoming call).
     */
    suspend fun lookupOrRebuildFromDb(rawPhoneNumber: String?): CallerIndexEntry? {
        val key = CallerPopupLogic.normalizePhoneToLast10Digits(rawPhoneNumber) ?: return null
        ensureLoadedFromDisk()
        memoryIndex[key]?.let { return it }
        if (memoryIndex.isEmpty() || !indexFile.exists()) {
            rebuildFromDatabaseNow()
            return memoryIndex[key]
        }
        return null
    }

    fun rebuildFromDatabaseAsync() {
        ioScope.launch {
            rebuildFromDatabaseNow()
        }
    }

    suspend fun rebuildFromDatabaseNow() {
        try {
            val db = AppDatabase.getInstance(appContext)
            val customers = db.customerDao().getAllCustomers().first()
            val sales = db.saleDao().getAllSales().first()
            val lastBilledMap = HashMap<String, Long>()
            for (sale in sales) {
                if (sale.isDeleted || sale.billStatus.equals("CANCELLED", ignoreCase = true)) continue
                val prev = lastBilledMap[sale.customerId] ?: 0L
                if (sale.date > prev) {
                    lastBilledMap[sale.customerId] = sale.date
                }
            }

            val rebuilt = CallerPopupLogic.buildPhoneIndex(customers, lastBilledMap)
            memoryIndex.clear()
            memoryIndex.putAll(rebuilt)
            loadedFromDisk = true
            persistToDisk(rebuilt)
        } catch (_: Throwable) {
            // Never log phone numbers or crash callers on background rebuild errors
        }
    }

    fun clearAll() {
        memoryIndex.clear()
        loadedFromDisk = true
        try {
            if (indexFile.exists()) {
                indexFile.delete()
            }
        } catch (_: Throwable) {}
    }

    private fun ensureLoadedFromDisk() {
        if (loadedFromDisk) return
        synchronized(this) {
            if (loadedFromDisk) return
            try {
                if (indexFile.exists()) {
                    val rawJson = indexFile.readText(Charsets.UTF_8)
                    if (rawJson.isNotBlank()) {
                        val root = JSONObject(rawJson)
                        val keys = root.keys()
                        while (keys.hasNext()) {
                            val numberKey = keys.next()
                            val obj = root.optJSONObject(numberKey) ?: continue
                            val entry = CallerIndexEntry(
                                customerId = obj.optString("id", ""),
                                name = obj.optString("n", ""),
                                fatherName = obj.optString("f", ""),
                                village = obj.optString("v", ""),
                                lastBilledAt = obj.optLong("b", 0L),
                                updatedAt = obj.optLong("u", 0L)
                            )
                            if (entry.name.isNotBlank()) {
                                memoryIndex[numberKey] = entry
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Corrupt cache file will be refreshed on next DB rebuild
            } finally {
                loadedFromDisk = true
            }
        }
    }

    private fun persistToDisk(index: Map<String, CallerIndexEntry>) {
        synchronized(this) {
            try {
                val root = JSONObject()
                for ((numberKey, entry) in index) {
                    val obj = JSONObject()
                    obj.put("id", entry.customerId)
                    obj.put("n", entry.name)
                    obj.put("f", entry.fatherName)
                    obj.put("v", entry.village)
                    obj.put("b", entry.lastBilledAt)
                    obj.put("u", entry.updatedAt)
                    root.put(numberKey, obj)
                }
                val tempFile = File(appContext.filesDir, "$INDEX_FILE_NAME.tmp")
                tempFile.writeText(root.toString(), Charsets.UTF_8)
                if (!tempFile.renameTo(indexFile)) {
                    indexFile.writeText(root.toString(), Charsets.UTF_8)
                    tempFile.delete()
                }
            } catch (_: Throwable) {}
        }
    }

    companion object {
        private const val INDEX_FILE_NAME = "khatawise_caller_phone_index.json"

        @Volatile
        private var instance: CallerPhoneIndexStore? = null

        fun getInstance(context: Context): CallerPhoneIndexStore {
            return instance ?: synchronized(this) {
                instance ?: CallerPhoneIndexStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
