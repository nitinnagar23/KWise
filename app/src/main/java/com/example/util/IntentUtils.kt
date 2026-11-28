package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Safely launches an external Activity intent (dialer, WhatsApp, share chooser, PDF viewer)
 * without crashing the app with ActivityNotFoundException on devices missing a matching handler.
 */
fun safeStartActivity(
    context: Context,
    intent: Intent,
    fallbackMessage: String = "No app found to open this action"
): Boolean {
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
        false
    } catch (_: SecurityException) {
        Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
        false
    } catch (_: Exception) {
        Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
        false
    }
}
