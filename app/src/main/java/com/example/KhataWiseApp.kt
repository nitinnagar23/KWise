package com.example

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.AppDatabase
import com.example.data.repository.CattleFeedRepository
import com.example.reminder.PromiseReminderReceiver
import com.example.sync.SyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

class KhataWiseApp : Application(), Application.ActivityLifecycleCallbacks {
    lateinit var repository: CattleFeedRepository
        private set

    val firestoreSyncEngine: com.example.sync.FirestoreSyncEngine by lazy {
        com.example.sync.FirestoreSyncEngine(this)
    }

    private var startedActivityCount = 0
    private var isConfigChangeInFlight = false
    private var lastBackgroundedAtMs = 0L

    companion object {
        lateinit var instance: KhataWiseApp
            private set

        // App Opening Lock runtime state (always starts locked on cold launch)
        private val _isAppUnlocked = MutableStateFlow(false)
        val isAppUnlocked = _isAppUnlocked.asStateFlow()

        fun setAppUnlocked(unlocked: Boolean) {
            _isAppUnlocked.value = unlocked
        }

        // Sensitive Areas (Reports, Suppliers/Purchases, Cashbook) runtime lock state
        private val _isSensitiveUnlocked = MutableStateFlow(false)
        val isSensitiveUnlocked = _isSensitiveUnlocked.asStateFlow()

        // Backward-compatible alias for Purchases unlock state
        val isPurchasesUnlocked = _isSensitiveUnlocked.asStateFlow()

        fun setSensitiveUnlocked(unlocked: Boolean) {
            _isSensitiveUnlocked.value = unlocked
        }

        fun setPurchasesUnlocked(unlocked: Boolean) {
            _isSensitiveUnlocked.value = unlocked
        }

        fun lockAllSessions() {
            _isAppUnlocked.value = false
            _isSensitiveUnlocked.value = false
        }

        fun reschedulePeriodicSync(context: android.content.Context) {
            try {
                val appContext = context.applicationContext
                val workManager = WorkManager.getInstance(appContext)
                val extraPrefs = com.example.ui.settings.SettingsExtraPrefsStore(appContext)
                if (!extraPrefs.autoSync) {
                    workManager.cancelUniqueWork("khatawise_periodic_sync")
                    return
                }
                val networkType = if (extraPrefs.syncWifiOnly) {
                    NetworkType.UNMETERED
                } else {
                    NetworkType.CONNECTED
                }
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .build()
                val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()
                workManager.enqueueUniquePeriodicWork(
                    "khatawise_periodic_sync",
                    ExistingPeriodicWorkPolicy.UPDATE,
                    syncRequest
                )
            } catch (_: Exception) {
                // WorkManager fallback
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            com.example.ui.settings.SettingsExtraPrefsStore.syncDisplayState(this)
        } catch (_: Throwable) {}
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
            val appCheck = com.google.firebase.appcheck.FirebaseAppCheck.getInstance()
            if (com.example.BuildConfig.DEBUG) {
                val debugFactoryClass = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                val debugFactory = debugFactoryClass.getMethod("getInstance").invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                appCheck.installAppCheckProviderFactory(debugFactory)
            } else {
                appCheck.installAppCheckProviderFactory(
                    com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory.getInstance()
                )
            }
        } catch (t: Throwable) {
            android.util.Log.e("KhataWiseApp", "Firebase App Check initialization failed", t)
        }
        AppDatabase.getInstance(this)
        repository = CattleFeedRepository(this)
        try {
            // S-8: Purge any stale cached PDF/CSV/JSON exports older than 1 hour on app launch
            com.example.util.BackupExportUtil.purgeStaleExports(this)
        } catch (_: Throwable) {}
        try {
            // Initialize FirestoreSyncEngine so AuthStateListener and realtime listeners attach immediately
            firestoreSyncEngine
        } catch (_: Throwable) {}
        try {
            com.example.callerpopup.CallerPhoneIndexStore.getInstance(this).rebuildFromDatabaseAsync()
        } catch (_: Throwable) {}

        registerActivityLifecycleCallbacks(this)
        createNotificationChannels()
        schedulePeriodicSync()
    }

    override fun onActivityStarted(activity: Activity) {
        if (isConfigChangeInFlight) {
            isConfigChangeInFlight = false
            return
        }
        val wasInBackground = startedActivityCount == 0
        startedActivityCount++
        if (wasInBackground && lastBackgroundedAtMs > 0L) {
            try {
                val cfg = com.example.security.AppSecurityPreferences.getInstance(this).currentConfig
                if (com.example.security.AppSecurityLogic.shouldLockAppOnResume(
                        config = cfg,
                        lastBackgroundedAtMs = lastBackgroundedAtMs,
                        nowMs = SystemClock.elapsedRealtime()
                    )
                ) {
                    _isAppUnlocked.value = false
                }
            } catch (_: Throwable) {}
            lastBackgroundedAtMs = 0L
        }
    }

    override fun onActivityStopped(activity: Activity) {
        if (activity.isChangingConfigurations) {
            // Ignore activity stops caused by screen rotation / configuration change
            isConfigChangeInFlight = true
            return
        }
        startedActivityCount--
        if (startedActivityCount <= 0) {
            startedActivityCount = 0
            lastBackgroundedAtMs = SystemClock.elapsedRealtime()
            // App went to background: immediately lock sensitive areas (Reports, Suppliers, Cashbook)
            _isSensitiveUnlocked.value = false
            try {
                val cfg = com.example.security.AppSecurityPreferences.getInstance(this).currentConfig
                if (cfg.appLockEnabled &&
                    (cfg.appLockPinHash.isNotBlank() || cfg.appLockBiometricEnabled) &&
                    cfg.appLockTimeout == com.example.security.AppLockTimeout.IMMEDIATE
                ) {
                    _isAppUnlocked.value = false
                }
            } catch (_: Throwable) {}
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                PromiseReminderReceiver.CHANNEL_ID,
                PromiseReminderReceiver.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Customer payment promise reminders"
                enableVibration(true)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun schedulePeriodicSync() {
        reschedulePeriodicSync(this)
    }
}
