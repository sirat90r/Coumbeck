package com.example

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.CrashHandler
import com.example.core.DiagnosticLogger
import com.example.core.NotificationHelper
import com.example.data.db.ComebackDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.ComebackRepository
import com.example.worker.DailyAlarmSafetyWorker
import com.example.worker.PermissionCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ComebackApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val logger by lazy { DiagnosticLogger(this) }
    val database by lazy { ComebackDatabase.getInstance(this) }
    val prefsRepo by lazy { UserPreferencesRepository(this) }
    val repo by lazy { ComebackRepository(database, prefsRepo, logger) }

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this, logger)
        // Perform all startup I/O, channels, DB seeding, and WorkManager scheduling off the main thread
        appScope.launch {
            try {
                NotificationHelper.createChannels(this@ComebackApp)
            } catch (t: Throwable) {
                logger.log("Startup", "createChannels error: ${t.message}")
            }
            try {
                repo.seedDefaultsIfEmpty()
            } catch (t: Throwable) {
                logger.log("Startup", "seedDefaults error: ${t.message}")
            }
            try {
                repo.refreshLockSnapshot()
            } catch (t: Throwable) {
                logger.log("Startup", "refreshLockSnapshot error: ${t.message}")
            }
            try {
                schedulePeriodicWorkers()
            } catch (t: Throwable) {
                logger.log("Startup", "WorkManager schedule error: ${t.message}")
            }
        }
    }

    private fun schedulePeriodicWorkers() {
        val wm = WorkManager.getInstance(this)

        val permReq = PeriodicWorkRequestBuilder<PermissionCheckWorker>(15, TimeUnit.MINUTES).build()
        wm.enqueueUniquePeriodicWork(
            "comeback_perm_check",
            ExistingPeriodicWorkPolicy.KEEP,
            permReq
        )

        val safetyReq = PeriodicWorkRequestBuilder<DailyAlarmSafetyWorker>(12, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(
            "comeback_alarm_safety",
            ExistingPeriodicWorkPolicy.KEEP,
            safetyReq
        )
        wm.cancelUniqueWork("comeback_prayer_sync")
    }
}
