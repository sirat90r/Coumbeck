package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ComebackApp
import com.example.core.NotificationHelper
import com.example.core.PermissionManager
import com.example.service.ChainedAlarmScheduler
import com.example.service.ComebackForegroundService
import com.example.service.LockSnapshotHolder

class PermissionCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ComebackApp
        val prefs = app.prefsRepo.getSnapshot()
        if (!prefs.isWizardCompleted) return Result.success()

        val missing = PermissionManager.getMissingCriticalPermissions(applicationContext, prefs)
        if (missing.isNotEmpty()) {
            val now = System.currentTimeMillis()
            if (now - prefs.lastPermissionRevokedNoticeMillis > 14 * 60_000L) {
                val names = missing.take(3).joinToString(", ") { it.titleBn }
                NotificationHelper.postPermissionRevokedNotification(applicationContext, names)
                app.prefsRepo.setLastPermissionRevokedNoticeMillis(now)
                app.logger.log("PermWorker", "Revoked permissions detected: $names")
            }
        }
        return Result.success()
    }
}

class DailyAlarmSafetyWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ComebackApp
        app.repo.evaluatePlanAndCrossExpiredTasks()
        ChainedAlarmScheduler.scheduleNextChainedAlarm(applicationContext)
        val snap = LockSnapshotHolder.get()
        if (snap.hasAnyLockToday) {
            ComebackForegroundService.start(applicationContext)
        }
        app.logger.log("SafetyWorker", "Daily alarm safety check completed")
        return Result.success()
    }
}

