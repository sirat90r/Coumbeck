package com.example.data.repo

import com.example.core.DiagnosticLogger
import com.example.data.db.AppLockRuleEntity
import com.example.data.db.BadgeEntity
import com.example.data.db.ComebackDatabase
import com.example.data.db.EventMetricEntity
import com.example.data.db.EventMetricType
import com.example.data.db.GeneralTaskEntity
import com.example.data.db.JournalEntryEntity
import com.example.data.db.MotivationalQuoteEntity
import com.example.data.db.PlanEntity
import com.example.data.db.PlanTaskEntity
import com.example.data.db.SelfControlDayEntity
import com.example.data.db.TaskDayLogEntity
import com.example.data.db.TaskDayStatus
import com.example.data.prefs.UserPreferencesRepository
import com.example.service.LockSnapshotHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

class ComebackRepository(
    val db: ComebackDatabase,
    val prefsRepo: UserPreferencesRepository,
    val logger: DiagnosticLogger
) {
    private val planDao = db.planDao()
    private val taskDao = db.planTaskDao()
    private val lockDao = db.appLockRuleDao()
    private val logDao = db.taskDayLogDao()
    private val scDao = db.selfControlDao()
    private val generalDao = db.generalTaskDao()
    private val journalDao = db.journalDao()
    private val quoteDao = db.quoteDao()
    private val badgeDao = db.badgeDao()
    private val metricDao = db.eventMetricDao()

    fun observeActivePlan(): Flow<PlanEntity?> = planDao.observeActivePlan()
    fun observeAllPlans(): Flow<List<PlanEntity>> = planDao.observeAllPlans()
    fun observeTasksForPlan(planId: Long): Flow<List<PlanTaskEntity>> = taskDao.observeTasksForPlan(planId)
    fun observeRulesForPlan(planId: Long): Flow<List<AppLockRuleEntity>> = lockDao.observeRulesForPlan(planId)
    fun observeLogsForDay(planId: Long, epochDay: Long): Flow<List<TaskDayLogEntity>> =
        logDao.observeLogsForDay(planId, epochDay)
    fun observeLogsForPlan(planId: Long): Flow<List<TaskDayLogEntity>> = logDao.observeLogsForPlan(planId)
    fun observeSelfControlDays(): Flow<List<SelfControlDayEntity>> = scDao.observeAll()
    fun observeGeneralTasks(): Flow<List<GeneralTaskEntity>> = generalDao.observeAll()
    fun observeJournal(): Flow<List<JournalEntryEntity>> = journalDao.observeAll()
    fun observeQuotes(): Flow<List<MotivationalQuoteEntity>> = quoteDao.observeAll()
    fun observeBadges(): Flow<List<BadgeEntity>> = badgeDao.observeAll()
    fun observeMetricsSince(fromDay: Long): Flow<List<EventMetricEntity>> = metricDao.observeSince(fromDay)
    fun observeMetricsForDay(epochDay: Long): Flow<List<EventMetricEntity>> = metricDao.observeForDay(epochDay)

    suspend fun seedDefaultsIfEmpty() = withContext(Dispatchers.IO) {
        if (quoteDao.count() == 0) {
            val defaults = listOf(
                MotivationalQuoteEntity(
                    textBn = "আজকের ছোট একটি সঠিক সিদ্ধান্ত আগামীকালের বড় পরিবর্তনের ভিত্তি।",
                    textEn = "One small right choice today builds tomorrow's transformation."
                ),
                MotivationalQuoteEntity(
                    textBn = "মন যা চায় তা নয়, আপনার লক্ষ্য যা দাবি করে সেটাই বেছে নিন।",
                    textEn = "Choose what your goal demands, not what impulse craves."
                ),
                MotivationalQuoteEntity(
                    textBn = "নিয়মিত অল্প কাজ, অনিয়মিত বড় কাজের চেয়ে অনেক শক্তিশালী।",
                    textEn = "Consistent small steps beat irregular bursts of effort."
                ),
                MotivationalQuoteEntity(
                    textBn = "নিজেকে জয় করাই সবচেয়ে বড় বিজয়।",
                    textEn = "Conquering yourself is the greatest victory."
                ),
                MotivationalQuoteEntity(
                    textBn = "সময় চলে যায়, কিন্তু সময়ের সঠিক ব্যবহার থেকে যায়।",
                    textEn = "Time passes, but disciplined use of time stays with you."
                ),
                MotivationalQuoteEntity(
                    textBn = "আল্লাহ ধৈর্যশীল ও দৃঢ়প্রতিজ্ঞদের সাথে আছেন।",
                    textEn = "Patience and steadfastness always bring strength."
                ),
                MotivationalQuoteEntity(
                    textBn = "প্রতিটি ফজর নতুন করে শুরু করার আরেকটি সুযোগ।",
                    textEn = "Every dawn is a fresh chance to restart with discipline."
                )
            )
            quoteDao.insertAll(defaults)
        }
        val badgeIds = listOf("PLAN_7", "PLAN_21", "PLAN_41", "PLAN_90", "STREAK_7", "STREAK_30")
        badgeDao.insertAllIgnore(badgeIds.map { BadgeEntity(id = it, unlockedAtMillis = null) })
    }

    suspend fun refreshLockSnapshot() = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()
        val activePlan = planDao.getActivePlanOnce()
        val rules = if (activePlan != null) {
            lockDao.getRulesForPlanAndTestsOnce(activePlan.id)
        } else {
            lockDao.getTestRulesOnce()
        }
        LockSnapshotHolder.recompute(
            rules = rules,
            hasActivePlan = activePlan != null,
            planStartEpochDay = activePlan?.startDateEpochDay ?: 0L,
            planEndEpochDay = activePlan?.endDateEpochDay ?: 0L,
            testStartMillis = prefs.testTaskStartMillis,
            testEndMillis = prefs.testTaskEndMillis,
            language = prefs.language
        )
    }

    suspend fun createDraftPlan(lengthDays: Int, rewardText: String): Long = withContext(Dispatchers.IO) {
        planDao.deleteDraftPlans()
        val today = LocalDate.now().toEpochDay()
        planDao.insertPlan(
            PlanEntity(
                lengthDays = lengthDays,
                startDateEpochDay = today,
                endDateEpochDay = today + lengthDays - 1,
                rewardText = rewardText.trim(),
                isConfirmed = false
            )
        )
    }

    suspend fun getDraftPlan(): PlanEntity? = withContext(Dispatchers.IO) {
        planDao.getDraftPlanOnce()
    }

    suspend fun addDraftTaskWithLocks(
        planId: Long,
        name: String,
        category: String,
        startMinute: Int,
        endMinute: Int,
        locks: List<Triple<Int, Int, List<String>>>
    ) = withContext(Dispatchers.IO) {
        val plan = planDao.getAllPlansOnce().find { it.id == planId } ?: return@withContext
        if (plan.isConfirmed) return@withContext // Strictly immutable after confirmation!

        val taskId = taskDao.insertTask(
            PlanTaskEntity(
                planId = planId,
                name = name.trim(),
                category = category.trim(),
                startMinuteOfDay = startMinute,
                endMinuteOfDay = endMinute
            )
        )
        for ((lStart, lEnd, pkgs) in locks) {
            if (pkgs.isNotEmpty()) {
                lockDao.insertRule(
                    AppLockRuleEntity(
                        planId = planId,
                        taskId = taskId,
                        taskName = name.trim(),
                        startMinuteOfDay = lStart,
                        endMinuteOfDay = lEnd,
                        packagesCsv = pkgs.distinct().joinToString(",")
                    )
                )
            }
        }
    }

    suspend fun deleteDraftTask(planId: Long, taskId: Long) = withContext(Dispatchers.IO) {
        val plan = planDao.getAllPlansOnce().find { it.id == planId } ?: return@withContext
        if (plan.isConfirmed) return@withContext
        lockDao.deleteRulesForTask(taskId)
        taskDao.deleteTaskById(taskId)
    }

    suspend fun confirmPlan(planId: Long, startTomorrow: Boolean) = withContext(Dispatchers.IO) {
        val plan = planDao.getAllPlansOnce().find { it.id == planId } ?: return@withContext
        val startDay = LocalDate.now().toEpochDay() + if (startTomorrow) 1L else 0L
        val endDay = startDay + plan.lengthDays - 1L
        planDao.updatePlan(
            plan.copy(
                startDateEpochDay = startDay,
                endDateEpochDay = endDay,
                isConfirmed = true
            )
        )
        refreshLockSnapshot()
        logger.log("Plan", "Confirmed plan #$planId (${plan.lengthDays} days, startDay=$startDay)")
    }

    /**
     * Evaluates expired task windows for today and past plan days, marking unmarked tasks MISSED,
     * and checks if the active plan has reached completion.
     */
    suspend fun evaluatePlanAndCrossExpiredTasks() = withContext(Dispatchers.IO) {
        val plan = planDao.getActivePlanOnce() ?: return@withContext
        val tasks = taskDao.getTasksForPlanOnce(plan.id)
        if (tasks.isEmpty()) return@withContext

        val today = LocalDate.now().toEpochDay()
        val nowTime = LocalTime.now()
        val nowMinute = nowTime.hour * 60 + nowTime.minute

        val lastDayToCheck = minOf(today, plan.endDateEpochDay)
        if (lastDayToCheck >= plan.startDateEpochDay) {
            for (day in plan.startDateEpochDay..lastDayToCheck) {
                val existing = logDao.getLogsForDayOnce(plan.id, day).associateBy { it.taskId }
                for (task in tasks) {
                    val log = existing[task.id]
                    if (log == null || log.status == TaskDayStatus.PENDING) {
                        val expired = if (day < today) {
                            true
                        } else {
                            nowMinute >= task.endMinuteOfDay
                        }
                        if (expired) {
                            logDao.upsertLog(
                                TaskDayLogEntity(
                                    id = log?.id ?: 0,
                                    planId = plan.id,
                                    taskId = task.id,
                                    epochDay = day,
                                    status = TaskDayStatus.MISSED
                                )
                            )
                        }
                    }
                }
            }
        }

        // Check if plan ended
        if (today > plan.endDateEpochDay && !plan.isCompleted) {
            planDao.updatePlan(plan.copy(isCompleted = true))
            val completedDays = countCompletedDaysInPlan(plan, tasks)
            if (completedDays == plan.lengthDays) {
                val badgeId = when (plan.lengthDays) {
                    7 -> "PLAN_7"
                    21 -> "PLAN_21"
                    41 -> "PLAN_41"
                    90 -> "PLAN_90"
                    else -> null
                }
                if (badgeId != null) {
                    badgeDao.upsert(BadgeEntity(badgeId, System.currentTimeMillis()))
                }
            }
            logger.log("Plan", "Plan #${plan.id} finished: $completedDays/${plan.lengthDays} days")
        }

        // Clean up expired test rules
        val nowMs = System.currentTimeMillis()
        val testRules = lockDao.getTestRulesOnce()
        for (rule in testRules) {
            if (nowMs >= rule.testExpiresAtMillis) {
                lockDao.deleteRuleById(rule.id)
            }
        }

        refreshLockSnapshot()
    }

    suspend fun countCompletedDaysInPlan(plan: PlanEntity, tasks: List<PlanTaskEntity>): Int {
        if (tasks.isEmpty()) return 0
        var count = 0
        for (day in plan.startDateEpochDay..plan.endDateEpochDay) {
            val logs = logDao.getLogsForDayOnce(plan.id, day).associateBy { it.taskId }
            val allDone = tasks.all { logs[it.id]?.status == TaskDayStatus.DONE }
            if (allDone) count++
        }
        return count
    }

    /**
     * Ticks a task if currently inside its active window. Returns true if ticked.
     * Tick is final (no undo).
     */
    suspend fun tickTaskIfInWindow(taskId: Long): Boolean = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()
        if (taskId == prefs.testTaskId && taskId > 0L) {
            val now = System.currentTimeMillis()
            if (now in prefs.testTaskStartMillis..prefs.testTaskEndMillis) {
                prefsRepo.clearVibrationCycle()
                return@withContext true
            }
            return@withContext false
        }

        val plan = planDao.getActivePlanOnce() ?: return@withContext false
        val today = LocalDate.now().toEpochDay()
        if (today !in plan.startDateEpochDay..plan.endDateEpochDay) return@withContext false

        val task = taskDao.getTasksForPlanOnce(plan.id).find { it.id == taskId } ?: return@withContext false
        val nowTime = LocalTime.now()
        val nowMin = nowTime.hour * 60 + nowTime.minute
        if (nowMin !in task.startMinuteOfDay until task.endMinuteOfDay) return@withContext false

        val existing = logDao.getLogOnce(plan.id, taskId, today)
        if (existing?.status == TaskDayStatus.DONE || existing?.status == TaskDayStatus.MISSED) {
            return@withContext false
        }

        logDao.upsertLog(
            TaskDayLogEntity(
                id = existing?.id ?: 0,
                planId = plan.id,
                taskId = taskId,
                epochDay = today,
                status = TaskDayStatus.DONE,
                completedAtMillis = System.currentTimeMillis()
            )
        )
        if (prefs.activeVibrationTaskId == taskId) {
            prefsRepo.clearVibrationCycle()
        }
        logger.log("Task", "Ticked task #$taskId (${task.name})")
        true
    }

    suspend fun pressSelfControlToday(): Boolean = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()
        val nowTime = LocalTime.now()
        val nowMin = nowTime.hour * 60 + nowTime.minute
        if (nowMin < prefs.selfControlWindowStartMinute) return@withContext false

        val today = LocalDate.now().toEpochDay()
        val existing = scDao.getByDayOnce(today)
        if (existing != null) return@withContext false

        scDao.upsert(SelfControlDayEntity(epochDay = today, pressedAtMillis = System.currentTimeMillis(), kept = true))

        // Check streak badges
        val all = scDao.getAllOnce()
        val (curStreak, _) = computeSelfControlStreaks(all, today)
        if (curStreak >= 7) badgeDao.upsert(BadgeEntity("STREAK_7", System.currentTimeMillis()))
        if (curStreak >= 30) badgeDao.upsert(BadgeEntity("STREAK_30", System.currentTimeMillis()))

        logger.log("SelfControl", "Pressed for day $today; streak=$curStreak")
        true
    }

    fun computeSelfControlStreaks(days: List<SelfControlDayEntity>, todayEpochDay: Long): Pair<Int, Int> {
        val keptSet = days.filter { it.kept }.map { it.epochDay }.toHashSet()
        if (keptSet.isEmpty()) return 0 to 0

        // Current streak: count backwards from today if pressed today, or from yesterday if today not pressed yet
        var cur = 0
        var probe = if (todayEpochDay in keptSet) todayEpochDay else todayEpochDay - 1
        while (probe in keptSet) {
            cur++
            probe--
        }

        // Best streak across all kept days
        val sorted = keptSet.sorted()
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in sorted) {
            run = if (d == prev + 1L) run + 1 else 1
            if (run > best) best = run
            prev = d
        }
        return cur to best
    }

    // General tasks
    suspend fun addGeneralTask(title: String, dueMinute: Int?) = withContext(Dispatchers.IO) {
        generalDao.insert(GeneralTaskEntity(title = title.trim(), dueMinuteOfDay = dueMinute))
    }

    suspend fun toggleGeneralTask(task: GeneralTaskEntity) = withContext(Dispatchers.IO) {
        val nextDone = !task.isDone
        generalDao.update(
            task.copy(
                isDone = nextDone,
                completedAtMillis = if (nextDone) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun updateGeneralTask(task: GeneralTaskEntity) = withContext(Dispatchers.IO) {
        generalDao.update(task)
    }

    suspend fun deleteGeneralTask(task: GeneralTaskEntity) = withContext(Dispatchers.IO) {
        generalDao.delete(task)
    }

    // Journal & Weekly Review
    suspend fun saveJournalEntry(title: String, content: String, isWeeklyReview: Boolean) = withContext(Dispatchers.IO) {
        journalDao.insert(
            JournalEntryEntity(
                epochDay = LocalDate.now().toEpochDay(),
                title = title.trim(),
                content = content.trim(),
                isWeeklyReview = isWeeklyReview
            )
        )
    }

    suspend fun deleteJournalEntry(entry: JournalEntryEntity) = withContext(Dispatchers.IO) {
        journalDao.delete(entry)
    }

    // Quotes
    suspend fun addCustomQuote(text: String) = withContext(Dispatchers.IO) {
        quoteDao.insert(MotivationalQuoteEntity(textBn = text.trim(), textEn = text.trim(), isCustom = true))
    }

    suspend fun updateQuote(quote: MotivationalQuoteEntity, newText: String) = withContext(Dispatchers.IO) {
        quoteDao.update(quote.copy(textBn = newText.trim(), textEn = newText.trim()))
    }

    suspend fun deleteQuote(quote: MotivationalQuoteEntity) = withContext(Dispatchers.IO) {
        quoteDao.delete(quote)
    }

    // Metrics
    suspend fun recordMetric(type: Int, pkg: String, value: Long = 1L) = withContext(Dispatchers.IO) {
        metricDao.insert(
            EventMetricEntity(
                epochDay = LocalDate.now().toEpochDay(),
                type = type,
                packageName = pkg,
                valueLong = value
            )
        )
    }

    suspend fun wipeAllData() = withContext(Dispatchers.IO) {
        planDao.deleteAllPlans()
        taskDao.deleteAllTasks()
        lockDao.deleteAllRules()
        logDao.deleteAllLogs()
        scDao.deleteAll()
        generalDao.deleteAll()
        journalDao.deleteAll()
        quoteDao.deleteAll()
        badgeDao.deleteAll()
        metricDao.deleteAll()
        prefsRepo.wipeAllForPinReset()
        seedDefaultsIfEmpty()
        refreshLockSnapshot()
    }
}
