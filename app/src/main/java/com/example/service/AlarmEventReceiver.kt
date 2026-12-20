package com.example.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.ComebackApp
import com.example.core.AppStrings
import com.example.core.NotificationHelper
import com.example.core.PermissionManager
import com.example.data.db.TaskDayStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class AlarmEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        val app = context.applicationContext as ComebackApp

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_TICK_TASK -> {
                        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                        if (taskId > 0L) {
                            val ticked = app.repo.tickTaskIfInWindow(taskId)
                            if (ticked) {
                                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                                nm.cancel((NotificationHelper.NOTIF_ID_TASK_BASE + (taskId % 500)).toInt())
                                ComebackForegroundService.start(context, ComebackForegroundService.ACTION_STOP_ALERT)
                                postDailyProgressNotification(context, app)
                            }
                        }
                    }

                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> {
                        app.logger.log("Receiver", "System event: $action")
                        app.repo.evaluatePlanAndCrossExpiredTasks()
                        recoverOrStartServices(context, app)
                        ChainedAlarmScheduler.scheduleNextChainedAlarm(context)
                    }

                    ACTION_CHAINED_ALARM -> {
                        val nowMs = System.currentTimeMillis()
                        val prefs = app.prefsRepo.getSnapshot()
                        app.prefsRepo.setLastAlarmInfo(nowMs, prefs.nextAlarmDescription)
                        app.logger.log("Alarm", "Fired: ${prefs.nextAlarmDescription}")

                        handleDueEvents(context, app)
                        ChainedAlarmScheduler.scheduleNextChainedAlarm(context)
                    }
                }
            } catch (t: Throwable) {
                app.logger.log("Receiver", "Error handling $action: ${t.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun recoverOrStartServices(context: Context, app: ComebackApp) {
        app.repo.refreshLockSnapshot()
        val snap = LockSnapshotHolder.get()
        val prefs = app.prefsRepo.getSnapshot()
        val now = System.currentTimeMillis()

        val vibActive = prefs.activeVibrationPhase != "IDLE" && now < prefs.activeVibrationWindowEndMillis
        if (snap.hasAnyLockToday || vibActive || prefs.activeFajrAlarmActive) {
            ComebackForegroundService.start(context)
        }
    }

    private fun isMinuteDue(nowMin: Int, targetMin: Int): Boolean {
        val next = (targetMin + 1) % 1440
        return nowMin == targetMin || nowMin == next
    }

    private suspend fun handleDueEvents(context: Context, app: ComebackApp) {
        app.repo.evaluatePlanAndCrossExpiredTasks()
        val prefs = app.prefsRepo.getSnapshot()
        val nowMs = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowTime = LocalTime.now(zone)
        val nowMin = nowTime.hour * 60 + nowTime.minute
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val screenInteractive = pm.isInteractive
        val dedupPrefs = context.getSharedPreferences("comeback_alarm_dedup", Context.MODE_PRIVATE)
        val dayKey = today.toEpochDay()

        fun shouldFireOnce(eventKey: String): Boolean {
            val fullKey = "${dayKey}_$eventKey"
            if (dedupPrefs.getBoolean(fullKey, false)) return false
            dedupPrefs.edit().putBoolean(fullKey, true).apply()
            return true
        }

        // Check permission status
        val missing = PermissionManager.getMissingCriticalPermissions(context, prefs)
        if (missing.isNotEmpty() && nowMs - prefs.lastPermissionRevokedNoticeMillis > 15 * 60_000L) {
            NotificationHelper.postPermissionRevokedNotification(
                context,
                missing.take(2).joinToString(", ") { it.titleBn }
            )
            app.prefsRepo.setLastPermissionRevokedNoticeMillis(nowMs)
        }

        // 1. Test task check
        if (prefs.testTaskId > 0L) {
            if (nowMs in prefs.testTaskStartMillis..prefs.testTaskEndMillis) {
                if (prefs.activeVibrationTaskId != prefs.testTaskId && prefs.focusVibrationEnabled && !screenInteractive) {
                    app.prefsRepo.setVibrationCycleState(
                        prefs.testTaskId,
                        prefs.testTaskName,
                        prefs.testTaskEndMillis,
                        "VIBRATING",
                        nowMs + 60_000L
                    )
                    acquireBriefWakeLock(pm)
                    NotificationHelper.postTaskStartNotification(
                        context,
                        prefs.testTaskId,
                        prefs.testTaskName,
                        "২ মিনিট টেস্ট",
                        true
                    )
                    launchVibrationScreen(context, prefs.testTaskId, prefs.testTaskName)
                }
                ComebackForegroundService.start(context)
            } else if (nowMs >= prefs.testTaskEndMillis) {
                app.prefsRepo.clearTestTask()
                app.prefsRepo.clearVibrationCycle()
                app.repo.db.appLockRuleDao().deleteTestRules()
                app.repo.refreshLockSnapshot()
            }
        }

        // 2. Plan tasks due around this minute
        val plan = app.repo.db.planDao().getActivePlanOnce()
        if (plan != null && today.toEpochDay() in plan.startDateEpochDay..plan.endDateEpochDay) {
            val tasks = app.repo.db.planTaskDao().getTasksForPlanOnce(plan.id)
            val logs = app.repo.db.taskDayLogDao().getLogsForDayOnce(plan.id, today.toEpochDay())
                .associateBy { it.taskId }

            for (task in tasks) {
                val status = logs[task.id]?.status ?: TaskDayStatus.PENDING
                if (status != TaskDayStatus.PENDING) continue

                // Task start
                if (isMinuteDue(nowMin, task.startMinuteOfDay) && shouldFireOnce("task_start_${task.id}")) {
                    val endMs = today.atTime(task.endMinuteOfDay / 60, task.endMinuteOfDay % 60)
                        .atZone(zone).toInstant().toEpochMilli()
                    val windowTxt = "${AppStrings.formatMinute12h(task.startMinuteOfDay, prefs.language)} - ${
                        AppStrings.formatMinute12h(task.endMinuteOfDay, prefs.language)
                    }"
                    if (prefs.focusVibrationEnabled && prefs.activeVibrationTaskId != task.id) {
                        if (!screenInteractive) {
                            // Screen OFF -> start 1-minute vibration cycle and wake screen
                            app.prefsRepo.setVibrationCycleState(
                                task.id,
                                task.name,
                                endMs,
                                "VIBRATING",
                                nowMs + 60_000L
                            )
                            acquireBriefWakeLock(pm)
                            NotificationHelper.postTaskStartNotification(context, task.id, task.name, windowTxt, true)
                            launchVibrationScreen(context, task.id, task.name)
                            ComebackForegroundService.start(context)
                            app.logger.log("Vibration", "Started (screen off): ${task.name}")
                        } else {
                            // Screen ON -> do nothing now; schedule check 5 minutes later
                            app.prefsRepo.setVibrationCycleState(
                                task.id,
                                task.name,
                                endMs,
                                "PAUSED",
                                nowMs + 5 * 60_000L
                            )
                            ComebackForegroundService.start(context)
                            app.logger.log("Vibration", "Skipped at start (screen on): ${task.name}")
                        }
                    } else if (!prefs.focusVibrationEnabled) {
                        NotificationHelper.postTaskStartNotification(context, task.id, task.name, windowTxt, false)
                    }
                }

                // 5-min before end warning
                val warnMin = task.endMinuteOfDay - 5
                if (warnMin > task.startMinuteOfDay &&
                    isMinuteDue(nowMin, warnMin) &&
                    shouldFireOnce("task_warn_${task.id}")
                ) {
                    NotificationHelper.postSimpleNotification(
                        context,
                        NotificationHelper.NOTIF_ID_TASK_BASE + task.id.toInt() + 100,
                        NotificationHelper.CHANNEL_TASKS,
                        "কাজ শেষ হতে ৫ মিনিট বাকি",
                        "${task.name} শেষ হওয়ার আগে টিক দিন"
                    )
                }
            }
        }

        // 3. Manual per-prayer alerts (no internet, no location)
        for (cfg in prefs.manualPrayers) {
            val pName = AppStrings.prayerName(cfg.key, prefs.language)
            val channelId = NotificationHelper.prayerChannelForMode(cfg.soundMode)
            val isSilent = cfg.soundMode == "silent"

            val remMin = cfg.reminderMinuteOfDay()
            val remAmount = cfg.remindBeforeMinutes
            if (remMin != null && remAmount != null &&
                isMinuteDue(nowMin, remMin) &&
                shouldFireOnce("prayer_pre_${cfg.key}")
            ) {
                NotificationHelper.postSimpleNotification(
                    context = context,
                    id = NotificationHelper.NOTIF_ID_PRAYER + cfg.key.hashCode().and(0x3F),
                    channelId = channelId,
                    title = "$pName-এর সময় আসছে",
                    body = "${AppStrings.digits(remAmount, prefs.language)} মিনিট পর $pName",
                    silent = isSilent
                )
            }

            if (isMinuteDue(nowMin, cfg.normalizedTimeMinute) && shouldFireOnce("prayer_at_${cfg.key}")) {
                if (cfg.key == "fajr" && prefs.fajrAlarmEnabled) {
                    app.prefsRepo.setFajrAlarmState(true, 1, nowMs + 5 * 60_000L)
                    NotificationHelper.postFajrAlarmNotification(context)
                    ComebackForegroundService.start(context)
                } else if (cfg.notifyAtTime) {
                    NotificationHelper.postSimpleNotification(
                        context = context,
                        id = NotificationHelper.NOTIF_ID_PRAYER,
                        channelId = channelId,
                        title = "$pName-এর ওয়াক্ত শুরু হয়েছে",
                        body = "নামাজ আদায় করে নিন",
                        silent = isSilent
                    )
                }
            }
        }

        // Fajr repeat check
        if (prefs.activeFajrAlarmActive && nowMs >= prefs.activeFajrNextRepeatMillis) {
            if (prefs.activeFajrRepeatCount < prefs.fajrMaxRepeats) {
                app.prefsRepo.setFajrAlarmState(true, prefs.activeFajrRepeatCount + 1, nowMs + 5 * 60_000L)
                NotificationHelper.postFajrAlarmNotification(context)
                ComebackForegroundService.start(context)
            } else {
                app.prefsRepo.setFajrAlarmState(false, 0, 0L)
                NotificationHelper.cancelFajrNotification(context)
            }
        }

        // 4. Self-control reminders
        if (isMinuteDue(nowMin, prefs.selfControlWindowStartMinute) && shouldFireOnce("sc_start")) {
            NotificationHelper.postSimpleNotification(
                context,
                NotificationHelper.NOTIF_ID_SELF_CONTROL,
                NotificationHelper.CHANNEL_REVIEWS,
                "দৈনিক চেক-ইন সময় শুরু",
                "আজকের হিসাব সম্পন্ন করতে Comeback-এ প্রবেশ করুন"
            )
        } else if (isMinuteDue(nowMin, 23 * 60 + 30) && shouldFireOnce("sc_late")) {
            val doneToday = app.repo.db.selfControlDao().getByDayOnce(today.toEpochDay()) != null
            if (!doneToday) {
                NotificationHelper.postSimpleNotification(
                    context,
                    NotificationHelper.NOTIF_ID_SELF_CONTROL,
                    NotificationHelper.CHANNEL_REVIEWS,
                    "রাত ১২টার আগে চেক-ইন বাকি",
                    "ধারাবাহিকতা ধরে রাখতে আজকের চেক-ইন সম্পন্ন করুন"
                )
            }
        }

        // 5. Friday 19:00 weekly review
        if (today.dayOfWeek == DayOfWeek.FRIDAY &&
            isMinuteDue(nowMin, 19 * 60) &&
            shouldFireOnce("weekly_review")
        ) {
            NotificationHelper.postSimpleNotification(
                context,
                NotificationHelper.NOTIF_ID_REVIEW,
                NotificationHelper.CHANNEL_REVIEWS,
                "সাপ্তাহিক রিভিউ সময়",
                "এই সপ্তাহের অগ্রগতি দেখুন এবং জার্নালে অনুভূতি লিখুন"
            )
        }

        // 6. Start FGS if any app lock is active right now or scheduled for today
        app.repo.refreshLockSnapshot()
        val snap = LockSnapshotHolder.get()
        if (snap.blockedPackages.isNotEmpty() || snap.hasAnyLockToday) {
            ComebackForegroundService.start(context)
        }
    }

    private fun acquireBriefWakeLock(pm: PowerManager) {
        try {
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "Comeback:AlarmWake"
            )
            wl.acquire(10_000L)
        } catch (_: Throwable) {
        }
    }

    private fun launchVibrationScreen(context: Context, taskId: Long, taskName: String) {
        try {
            val intent = Intent(context, VibrationAlertActivity::class.java).apply {
                putExtra(VibrationAlertActivity.EXTRA_MODE, VibrationAlertActivity.MODE_VIBRATION)
                putExtra(VibrationAlertActivity.EXTRA_TITLE, taskName)
                putExtra(VibrationAlertActivity.EXTRA_TASK_ID, taskId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    private suspend fun postDailyProgressNotification(context: Context, app: ComebackApp) {
        val plan = app.repo.db.planDao().getActivePlanOnce() ?: return
        val today = LocalDate.now().toEpochDay()
        if (today !in plan.startDateEpochDay..plan.endDateEpochDay) return
        val tasks = app.repo.db.planTaskDao().getTasksForPlanOnce(plan.id)
        val logs = app.repo.db.taskDayLogDao().getLogsForDayOnce(plan.id, today)
        val doneCount = logs.count { it.status == TaskDayStatus.DONE }
        val dayNum = (today - plan.startDateEpochDay + 1).toInt()
        val msg = "আজ ${AppStrings.digits(doneCount)}/${AppStrings.digits(tasks.size)} কাজ সম্পন্ন, দিন ${
            AppStrings.digits(dayNum)
        }/${AppStrings.digits(plan.lengthDays)}"
        NotificationHelper.postSimpleNotification(
            context,
            NotificationHelper.NOTIF_ID_PROGRESS,
            NotificationHelper.CHANNEL_TASKS,
            "দৈনিক অগ্রগতি",
            msg,
            silent = true
        )
    }

    companion object {
        const val ACTION_CHAINED_ALARM = "com.example.action.CHAINED_ALARM"
        const val ACTION_TICK_TASK = "com.example.action.TICK_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
