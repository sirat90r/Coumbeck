package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.ComebackApp
import com.example.MainActivity
import com.example.core.PermissionManager
import com.example.data.db.TaskDayStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class ScheduledEventCandidate(
    val triggerAtMillis: Long,
    val description: String,
    val isFajrAlarm: Boolean = false
)

object ChainedAlarmScheduler {

    private const val REQUEST_CODE_CHAINED = 5001

    suspend fun scheduleNextChainedAlarm(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext as ComebackApp
        val repo = app.repo
        val prefsRepo = app.prefsRepo
        val prefs = prefsRepo.getSnapshot()

        val nowMs = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val nowDt = LocalDateTime.now(zone)
        val today = nowDt.toLocalDate()
        val candidates = mutableListOf<ScheduledEventCandidate>()

        // 1. Active plan tasks (today & tomorrow)
        val activePlan = repo.db.planDao().getActivePlanOnce()
        if (activePlan != null) {
            val tasks = repo.db.planTaskDao().getTasksForPlanOnce(activePlan.id)
            val logsToday = repo.db.taskDayLogDao().getLogsForDayOnce(activePlan.id, today.toEpochDay())
                .associateBy { it.taskId }

            for (dayOffset in 0L..1L) {
                val date = today.plusDays(dayOffset)
                val epochDay = date.toEpochDay()
                if (epochDay !in activePlan.startDateEpochDay..activePlan.endDateEpochDay) continue

                for (task in tasks) {
                    val isDone = dayOffset == 0L && logsToday[task.id]?.status == TaskDayStatus.DONE
                    if (isDone) continue

                    val startDt = date.atTime(task.startMinuteOfDay / 60, task.startMinuteOfDay % 60)
                    val startMs = startDt.atZone(zone).toInstant().toEpochMilli()
                    if (startMs > nowMs + 1000L) {
                        candidates.add(ScheduledEventCandidate(startMs, "কাজ শুরু: ${task.name}"))
                    }

                    val warnMin = (task.endMinuteOfDay - 5).coerceAtLeast(task.startMinuteOfDay)
                    if (warnMin > task.startMinuteOfDay) {
                        val warnDt = date.atTime(warnMin / 60, warnMin % 60)
                        val warnMs = warnDt.atZone(zone).toInstant().toEpochMilli()
                        if (warnMs > nowMs + 1000L) {
                            candidates.add(ScheduledEventCandidate(warnMs, "৫ মি. বাকি: ${task.name}"))
                        }
                    }

                    val endDt = date.atTime(task.endMinuteOfDay / 60, task.endMinuteOfDay % 60)
                    val endMs = endDt.atZone(zone).toInstant().toEpochMilli()
                    if (endMs > nowMs + 1000L) {
                        candidates.add(ScheduledEventCandidate(endMs, "কাজ শেষ: ${task.name}"))
                    }
                }
            }

            // App lock rules (today & tomorrow)
            val rules = repo.db.appLockRuleDao().getRulesForPlanAndTestsOnce(activePlan.id)
            for (dayOffset in 0L..1L) {
                val date = today.plusDays(dayOffset)
                val epochDay = date.toEpochDay()
                if (epochDay !in activePlan.startDateEpochDay..activePlan.endDateEpochDay) continue
                for (rule in rules.filter { !it.isTestRule }) {
                    val sMs = date.atTime(rule.startMinuteOfDay / 60, rule.startMinuteOfDay % 60)
                        .atZone(zone).toInstant().toEpochMilli()
                    if (sMs > nowMs + 1000L) {
                        candidates.add(ScheduledEventCandidate(sMs, "লক শুরু: ${rule.taskName}"))
                    }
                    val eMs = date.atTime(rule.endMinuteOfDay / 60, rule.endMinuteOfDay % 60)
                        .atZone(zone).toInstant().toEpochMilli()
                    if (eMs > nowMs + 1000L) {
                        candidates.add(ScheduledEventCandidate(eMs, "লক শেষ: ${rule.taskName}"))
                    }
                }
            }
        }

        // 2. Active Test Task / Test Lock
        if (prefs.testTaskId > 0L) {
            if (prefs.testTaskStartMillis > nowMs + 1000L) {
                candidates.add(ScheduledEventCandidate(prefs.testTaskStartMillis, "সিস্টেম টেস্ট শুরু"))
            }
            if (prefs.testTaskEndMillis > nowMs + 1000L) {
                candidates.add(ScheduledEventCandidate(prefs.testTaskEndMillis, "সিস্টেম টেস্ট শেষ"))
            }
        }

        // 3. Vibration Cycle Next Phase (5 min pause or 1 min stop)
        if (prefs.activeVibrationPhase != "IDLE" && prefs.activeVibrationNextPhaseMillis > nowMs + 1000L) {
            candidates.add(
                ScheduledEventCandidate(
                    prefs.activeVibrationNextPhaseMillis,
                    "ভাইব্রেশন চক্র: ${prefs.activeVibrationTaskName}"
                )
            )
        }

        // 4. Fajr Repeat Next Phase
        if (prefs.activeFajrAlarmActive && prefs.activeFajrNextRepeatMillis > nowMs + 1000L) {
            candidates.add(
                ScheduledEventCandidate(
                    prefs.activeFajrNextRepeatMillis,
                    "ফজর অ্যালার্ম পুনরায়",
                    isFajrAlarm = true
                )
            )
        }

        // 5. Manual Prayer Times (today & tomorrow, no internet, no location)
        for (dayOffset in 0L..1L) {
            val date = today.plusDays(dayOffset)
            for (cfg in prefs.manualPrayers) {
                val pMs = date.atTime(cfg.localTime).atZone(zone).toInstant().toEpochMilli()
                val isFajrWake = cfg.key == "fajr" && prefs.fajrAlarmEnabled
                if ((cfg.notifyAtTime || isFajrWake) && pMs > nowMs + 1000L) {
                    candidates.add(
                        ScheduledEventCandidate(pMs, "নামাজ: ${cfg.key}", isFajrAlarm = isFajrWake)
                    )
                }
                val remAmount = cfg.remindBeforeMinutes
                if (cfg.remindBeforeEnabled && remAmount != null && remAmount > 0) {
                    val preMs = pMs - remAmount * 60_000L
                    if (preMs > nowMs + 1000L) {
                        candidates.add(
                            ScheduledEventCandidate(preMs, "$remAmount মি. পর ${cfg.key}")
                        )
                    }
                }
            }
        }

        // 6. Self-control reminders (window start & 23:30)
        for (dayOffset in 0L..1L) {
            val date = today.plusDays(dayOffset)
            val scStartMs = date.atTime(
                prefs.selfControlWindowStartMinute / 60,
                prefs.selfControlWindowStartMinute % 60
            ).atZone(zone).toInstant().toEpochMilli()
            if (scStartMs > nowMs + 1000L) {
                candidates.add(ScheduledEventCandidate(scStartMs, "আত্মসংযম সময় শুরু"))
            }
            val scLateMs = date.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
            if (scLateMs > nowMs + 1000L) {
                candidates.add(ScheduledEventCandidate(scLateMs, "রাত ১১:৩০ রিমাইন্ডার"))
            }
        }

        // 7. Midnight rollover (next midnight + 5 sec)
        val nextMidnightMs = today.plusDays(1).atTime(0, 0, 5).atZone(zone).toInstant().toEpochMilli()
        candidates.add(ScheduledEventCandidate(nextMidnightMs, "মধ্যরাত হিসাব"))

        // 8. Friday 19:00 weekly review
        var fridayProbe = today
        while (fridayProbe.dayOfWeek != DayOfWeek.FRIDAY) {
            fridayProbe = fridayProbe.plusDays(1)
        }
        val fridayMs = fridayProbe.atTime(LocalTime.of(19, 0)).atZone(zone).toInstant().toEpochMilli()
        if (fridayMs > nowMs + 1000L) {
            candidates.add(ScheduledEventCandidate(fridayMs, "সাপ্তাহিক রিভিউ"))
        } else {
            val nextFriMs = fridayProbe.plusWeeks(1).atTime(LocalTime.of(19, 0))
                .atZone(zone).toInstant().toEpochMilli()
            candidates.add(ScheduledEventCandidate(nextFriMs, "সাপ্তাহিক রিভিউ"))
        }

        val next = candidates.minByOrNull { it.triggerAtMillis } ?: return@withContext

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmEventReceiver::class.java).apply {
            action = AlarmEventReceiver.ACTION_CHAINED_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_CHAINED,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (next.isFajrAlarm) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(next.triggerAtMillis, showIntent), pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (PermissionManager.isExactAlarmGranted(context)) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAtMillis, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAtMillis, pi)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAtMillis, pi)
            }
            prefsRepo.setNextAlarmInfo(next.triggerAtMillis, next.description)
            app.logger.log("Alarm", "Scheduled next: ${next.description} at ${next.triggerAtMillis}")
        } catch (t: Throwable) {
            app.logger.log("Alarm", "Schedule failed: ${t.message}")
        }
    }
}
