package com.example.callerpopup

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Fallback BroadcastReceiver for incoming/outgoing calls and reliable call-end dismissal.
 *
 * Necessary alongside [KhataWiseCallScreeningService] because Android 10+ Telecom skips
 * CallScreeningService for callers already saved in the phone's Contacts app, and many
 * OEM dialers only broadcast PHONE_STATE for outgoing or contact-matched calls.
 *
 * Privacy guarantee: never logs phone numbers and never sends anything over the network.
 */
class CallerPopupCallReceiver : BroadcastReceiver() {

    private fun isActuallyRinging(ctx: Context): Boolean {
        val hasPerm = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return false
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return false
        @Suppress("DEPRECATION")
        return tm.callState == TelephonyManager.CALL_STATE_RINGING
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return

        try {
            when (action) {
                TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                    val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
                    when (state) {
                        TelephonyManager.EXTRA_STATE_RINGING -> {
                            if (!isActuallyRinging(ctx)) return
                            @Suppress("DEPRECATION")
                            val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                            if (!incomingNumber.isNullOrBlank()) {
                                val pendingResult = goAsync()
                                CallerPopupTriggerCoordinator.onCallDetected(
                                    context = ctx,
                                    rawPhoneNumber = incomingNumber,
                                    direction = CallDirection.INCOMING,
                                    onComplete = { runCatching { pendingResult.finish() } }
                                )
                            }
                        }
                        TelephonyManager.EXTRA_STATE_IDLE -> {
                            CallerPopupTriggerCoordinator.onCallEnded()
                        }
                    }
                }
                @Suppress("DEPRECATION")
                Intent.ACTION_NEW_OUTGOING_CALL -> {
                    @Suppress("DEPRECATION")
                    val outgoingNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
                    if (!outgoingNumber.isNullOrBlank()) {
                        val pendingResult = goAsync()
                        CallerPopupTriggerCoordinator.onCallDetected(
                            context = ctx,
                            rawPhoneNumber = outgoingNumber,
                            direction = CallDirection.OUTGOING,
                            onComplete = { runCatching { pendingResult.finish() } }
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            // Never crash or log phone numbers in BroadcastReceiver
        }
    }
}
