package com.example.callerpopup

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only SharedPreferences store for Caller Popup settings.
 * Changes persist immediately (no Save button, per Guidelines §4).
 * Nothing is ever uploaded to any server or logged.
 */
class CallerPopupPreferences private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<CallerPopupConfig> = _configFlow.asStateFlow()

    fun getConfig(): CallerPopupConfig = _configFlow.value

    fun update(transform: (CallerPopupConfig) -> CallerPopupConfig): CallerPopupConfig {
        val updated = sanitize(transform(_configFlow.value))
        writeConfig(updated)
        _configFlow.value = updated
        return updated
    }

    private fun sanitize(config: CallerPopupConfig): CallerPopupConfig {
        return config.copy(
            customPositionPercent = CallerPopupLogic.clampCustomPositionPercent(config.customPositionPercent),
            fatherPrefix = CallerPopupLogic.clampFatherPrefix(config.fatherPrefix),
            incomingLabel = CallerPopupLogic.clampDirectionLabel(config.incomingLabel),
            outgoingLabel = CallerPopupLogic.clampDirectionLabel(config.outgoingLabel)
        )
    }

    private fun readConfig(): CallerPopupConfig {
        val position = runCatching {
            CallerPopupPosition.valueOf(
                prefs.getString(KEY_POSITION, CallerPopupPosition.TOP.name) ?: CallerPopupPosition.TOP.name
            )
        }.getOrDefault(CallerPopupPosition.TOP)

        val size = runCatching {
            CallerPopupSize.valueOf(
                prefs.getString(KEY_SIZE, CallerPopupSize.REGULAR.name) ?: CallerPopupSize.REGULAR.name
            )
        }.getOrDefault(CallerPopupSize.REGULAR)

        val fontSize = runCatching {
            CallerPopupFontSize.valueOf(
                prefs.getString(KEY_FONT_SIZE, CallerPopupFontSize.MEDIUM.name) ?: CallerPopupFontSize.MEDIUM.name
            )
        }.getOrDefault(CallerPopupFontSize.MEDIUM)

        return CallerPopupConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            showIncoming = prefs.getBoolean(KEY_SHOW_INCOMING, true),
            showOutgoing = prefs.getBoolean(KEY_SHOW_OUTGOING, true),
            showOnLockScreen = prefs.getBoolean(KEY_SHOW_ON_LOCK_SCREEN, true),
            position = position,
            customPositionPercent = CallerPopupLogic.clampCustomPositionPercent(
                prefs.getInt(KEY_CUSTOM_POSITION_PERCENT, CallerPopupConfig.DEFAULT_CUSTOM_POSITION_PERCENT)
            ),
            size = size,
            fontSize = fontSize,
            showFatherName = prefs.getBoolean(KEY_SHOW_FATHER_NAME, true),
            showVillage = prefs.getBoolean(KEY_SHOW_VILLAGE, true),
            fatherPrefix = prefs.getString(KEY_FATHER_PREFIX, CallerPopupConfig.DEFAULT_FATHER_PREFIX)
                ?: CallerPopupConfig.DEFAULT_FATHER_PREFIX,
            incomingLabel = prefs.getString(KEY_INCOMING_LABEL, CallerPopupConfig.DEFAULT_INCOMING_LABEL)
                ?: CallerPopupConfig.DEFAULT_INCOMING_LABEL,
            outgoingLabel = prefs.getString(KEY_OUTGOING_LABEL, CallerPopupConfig.DEFAULT_OUTGOING_LABEL)
                ?: CallerPopupConfig.DEFAULT_OUTGOING_LABEL,
            hasCompletedInitialSetup = prefs.getBoolean(KEY_SETUP_DONE, false),
            oemBgPopupOpened = prefs.getBoolean(KEY_OEM_BG_POPUP_OPENED, false),
            oemAutostartOpened = prefs.getBoolean(KEY_OEM_AUTOSTART_OPENED, false)
        )
    }

    private fun writeConfig(config: CallerPopupConfig) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putBoolean(KEY_SHOW_INCOMING, config.showIncoming)
            .putBoolean(KEY_SHOW_OUTGOING, config.showOutgoing)
            .putBoolean(KEY_SHOW_ON_LOCK_SCREEN, config.showOnLockScreen)
            .putString(KEY_POSITION, config.position.name)
            .putInt(KEY_CUSTOM_POSITION_PERCENT, CallerPopupLogic.clampCustomPositionPercent(config.customPositionPercent))
            .putString(KEY_SIZE, config.size.name)
            .putString(KEY_FONT_SIZE, config.fontSize.name)
            .putBoolean(KEY_SHOW_FATHER_NAME, config.showFatherName)
            .putBoolean(KEY_SHOW_VILLAGE, config.showVillage)
            .putString(KEY_FATHER_PREFIX, config.fatherPrefix)
            .putString(KEY_INCOMING_LABEL, config.incomingLabel)
            .putString(KEY_OUTGOING_LABEL, config.outgoingLabel)
            .putBoolean(KEY_SETUP_DONE, config.hasCompletedInitialSetup)
            .putBoolean(KEY_OEM_BG_POPUP_OPENED, config.oemBgPopupOpened)
            .putBoolean(KEY_OEM_AUTOSTART_OPENED, config.oemAutostartOpened)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "khatawise_caller_popup_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_SHOW_INCOMING = "show_incoming"
        private const val KEY_SHOW_OUTGOING = "show_outgoing"
        private const val KEY_SHOW_ON_LOCK_SCREEN = "show_on_lock_screen"
        private const val KEY_POSITION = "position"
        private const val KEY_CUSTOM_POSITION_PERCENT = "custom_position_percent"
        private const val KEY_SIZE = "size"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_SHOW_FATHER_NAME = "show_father_name"
        private const val KEY_SHOW_VILLAGE = "show_village"
        private const val KEY_FATHER_PREFIX = "father_prefix"
        private const val KEY_INCOMING_LABEL = "incoming_label"
        private const val KEY_OUTGOING_LABEL = "outgoing_label"
        private const val KEY_SETUP_DONE = "setup_done"
        private const val KEY_OEM_BG_POPUP_OPENED = "oem_bg_popup_opened"
        private const val KEY_OEM_AUTOSTART_OPENED = "oem_autostart_opened"

        @Volatile
        private var instance: CallerPopupPreferences? = null

        fun getInstance(context: Context): CallerPopupPreferences {
            return instance ?: synchronized(this) {
                instance ?: CallerPopupPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}
