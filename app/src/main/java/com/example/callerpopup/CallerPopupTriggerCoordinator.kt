package com.example.callerpopup

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Pure, unit-testable deduplicator preventing double-popup flashes when both
 * CallScreeningService and PHONE_STATE BroadcastReceiver fire for the same call.
 */
class CallerPopupDeduplicator(
    private val windowMs: Long = DEFAULT_DEDUP_WINDOW_MS
) {
    private var lastNormalizedNumber: String? = null
    private var lastDirection: CallDirection? = null
    private var lastTriggeredAtMs: Long = 0L

    @Synchronized
    fun shouldTrigger(
        normalizedNumber: String,
        direction: CallDirection,
        nowMs: Long
    ): Boolean {
        if (normalizedNumber.isBlank()) return false
        val withinWindow = lastTriggeredAtMs > 0L && (nowMs - lastTriggeredAtMs) in 0L until windowMs
        if (withinWindow && lastNormalizedNumber == normalizedNumber && lastDirection == direction) {
            return false
        }
        lastNormalizedNumber = normalizedNumber
        lastDirection = direction
        lastTriggeredAtMs = nowMs
        return true
    }

    @Synchronized
    fun reset() {
        lastNormalizedNumber = null
        lastDirection = null
        lastTriggeredAtMs = 0L
    }

    companion object {
        const val DEFAULT_DEDUP_WINDOW_MS = 6_000L
    }
}

/**
 * Application-scoped coordinator for KhataWise Caller Popup triggers.
 *
 * Lives independently of ephemeral CallScreeningService / BroadcastReceiver lifecycles so
 * Android unbinding CallScreeningService immediately after respondToCall() never cancels
 * the lookup or dismisses the active overlay.
 */
object CallerPopupTriggerCoordinator {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deduplicator = CallerPopupDeduplicator()

    fun onCallDetected(
        context: Context,
        rawPhoneNumber: String?,
        direction: CallDirection,
        onComplete: (() -> Unit)? = null
    ) {
        val normalized = CallerPopupLogic.normalizePhoneToLast10Digits(rawPhoneNumber)
        if (normalized == null) {
            onComplete?.invoke()
            return
        }
        val appContext = context.applicationContext

        if (!CallerPopupPermissionsHelper.hasOverlayPermission(appContext)) {
            onComplete?.invoke()
            return
        }
        val config = CallerPopupPreferences.getInstance(appContext).getConfig()
        if (!config.enabled ||
            (direction == CallDirection.INCOMING && !config.showIncoming) ||
            (direction == CallDirection.OUTGOING && !config.showOutgoing)
        ) {
            onComplete?.invoke()
            return
        }

        val nowMs = System.currentTimeMillis()
        if (!deduplicator.shouldTrigger(normalized, direction, nowMs)) {
            onComplete?.invoke()
            return
        }

        appScope.launch {
            try {
                val latestConfig = CallerPopupPreferences.getInstance(appContext).getConfig()
                if (!latestConfig.enabled) return@launch

                val isPhoneLocked = CallerPopupPermissionsHelper.isDeviceLocked(appContext)
                val indexStore = CallerPhoneIndexStore.getInstance(appContext)
                val matched = indexStore.lookupOrRebuildFromDb(rawPhoneNumber)

                if (!CallerPopupLogic.shouldShowPopup(latestConfig, direction, isPhoneLocked, matched)) {
                    return@launch
                }

                val entry = matched ?: return@launch
                val payload = CallerPopupPayload(
                    name = entry.name,
                    fatherName = entry.fatherName,
                    village = entry.village,
                    direction = direction
                )
                val isDark = CallerPopupOverlayManager.resolveAppDarkThemeSuspend(appContext)
                CallerPopupOverlayManager.showCallPopup(
                    context = appContext,
                    payload = payload,
                    config = latestConfig,
                    isDarkTheme = isDark
                )
            } catch (_: Throwable) {
                // Fail silently without logging numbers or interrupting calls
            } finally {
                onComplete?.invoke()
            }
        }
    }

    fun onCallEnded() {
        deduplicator.reset()
        CallerPopupOverlayManager.dismiss()
    }
}
