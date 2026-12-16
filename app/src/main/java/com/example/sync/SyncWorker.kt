package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

import com.example.PashuAaharApp

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val extraPrefs = com.example.ui.settings.SettingsExtraPrefsStore(applicationContext)
        if (!extraPrefs.autoSync) {
            return Result.success()
        }
        if (extraPrefs.syncWifiOnly && !com.example.data.repository.isWifiOrUnmeteredConnected(applicationContext)) {
            return Result.retry()
        }
        val firestoreEngine = PashuAaharApp.instance.firestoreSyncEngine
        return when (firestoreEngine.syncNow()) {
            is FirestoreSyncState.Success -> Result.success()
            is FirestoreSyncState.Unauthenticated -> Result.success()
            is FirestoreSyncState.Error -> Result.retry()
            else -> Result.success()
        }
    }
}
