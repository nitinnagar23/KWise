package com.example.callerpopup

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.annotation.RequiresApi

/**
 * Android 10+ CallScreeningService for KhataWise Caller Popup (Guidelines §2.2).
 *
 * Rules strictly enforced:
 * - Always responds immediately with an empty CallResponse (never blocks, silences, or rejects any call).
 * - Hands off immediately to application-scoped [CallerPopupTriggerCoordinator] so Android
 *   unbinding this service milliseconds after respondToCall() never cancels lookup or kills the popup.
 * - Unknown, personal, or private/hidden numbers do nothing.
 * - Never writes phone numbers to logs or sends anything over the network.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class KhataWiseCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        // ALWAYS reply immediately with an empty CallResponse — KhataWise never alters call handling (§2.2)
        try {
            respondToCall(callDetails, CallResponse.Builder().build())
        } catch (_: Throwable) {}

        val direction = when (callDetails.callDirection) {
            Call.Details.DIRECTION_INCOMING -> CallDirection.INCOMING
            Call.Details.DIRECTION_OUTGOING -> CallDirection.OUTGOING
            else -> return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart
        if (rawNumber.isNullOrBlank()) {
            // Private or hidden number -> do nothing (§2.3, §7)
            return
        }

        CallerPopupTriggerCoordinator.onCallDetected(
            context = applicationContext,
            rawPhoneNumber = rawNumber,
            direction = direction
        )
    }
}
