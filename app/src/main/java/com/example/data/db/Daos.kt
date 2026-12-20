package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans ORDER BY id DESC")
    fun observeAllPlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans ORDER BY id DESC")
    suspend fun getAllPlansOnce(): List<PlanEntity>

    @Query("SELECT * FROM plans WHERE isConfirmed = 1 AND isCompleted = 0 ORDER BY id DESC LIMIT 1")
    fun observeActivePlan(): Flow<PlanEntity?>

    @Query("SELECT * FROM plans WHERE isConfirmed = 1 AND isCompleted = 0 ORDER BY id DESC LIMIT 1")
    suspend fun getActivePlanOnce(): PlanEntity?

    @Query("SELECT * FROM plans WHERE isConfirmed = 0 ORDER BY id DESC LIMIT 1")
    suspend fun getDraftPlanOnce(): PlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: PlanEntity): Long

    @Update
    suspend fun updatePlan(plan: PlanEntity)

    @Query("DELETE FROM plans WHERE isConfirmed = 0")
    suspend fun deleteDraftPlans()

    @Query("DELETE FROM plans")
    suspend fun deleteAllPlans()
}

@Dao
interface PlanTaskDao {
    @Query("SELECT * FROM plan_tasks WHERE planId = :planId ORDER BY startMinuteOfDay ASC, sortOrder ASC, id ASC")
    fun observeTasksForPlan(planId: Long): Flow<List<PlanTaskEntity>>

    @Query("SELECT * FROM plan_tasks WHERE planId = :planId ORDER BY startMinuteOfDay ASC, sortOrder ASC, id ASC")
    suspend fun getTasksForPlanOnce(planId: Long): List<PlanTaskEntity>

    @Query("SELECT * FROM plan_tasks")
    suspend fun getAllTasksOnce(): List<PlanTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: PlanTaskEntity): Long

    @Update
    suspend fun updateTask(task: PlanTaskEntity)

    @Query("DELETE FROM plan_tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM plan_tasks WHERE planId = :planId")
    suspend fun deleteTasksForPlan(planId: Long)

    @Query("DELETE FROM plan_tasks")
    suspend fun deleteAllTasks()
}

@Dao
interface AppLockRuleDao {
    @Query("SELECT * FROM app_lock_rules WHERE planId = :planId ORDER BY startMinuteOfDay ASC")
    fun observeRulesForPlan(planId: Long): Flow<List<AppLockRuleEntity>>

    @Query("SELECT * FROM app_lock_rules WHERE planId = :planId OR isTestRule = 1 ORDER BY startMinuteOfDay ASC")
    suspend fun getRulesForPlanAndTestsOnce(planId: Long): List<AppLockRuleEntity>

    @Query("SELECT * FROM app_lock_rules WHERE isTestRule = 1")
    suspend fun getTestRulesOnce(): List<AppLockRuleEntity>

    @Query("SELECT * FROM app_lock_rules")
    suspend fun getAllRulesOnce(): List<AppLockRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: AppLockRuleEntity): Long

    @Query("DELETE FROM app_lock_rules WHERE taskId = :taskId")
    suspend fun deleteRulesForTask(taskId: Long)

    @Query("DELETE FROM app_lock_rules WHERE id = :ruleId")
    suspend fun deleteRuleById(ruleId: Long)

    @Query("DELETE FROM app_lock_rules WHERE isTestRule = 1")
    suspend fun deleteTestRules()

    @Query("DELETE FROM app_lock_rules")
    suspend fun deleteAllRules()
}

@Dao
interface TaskDayLogDao {
    @Query("SELECT * FROM task_day_logs WHERE planId = :planId AND epochDay = :epochDay")
    fun observeLogsForDay(planId: Long, epochDay: Long): Flow<List<TaskDayLogEntity>>

    @Query("SELECT * FROM task_day_logs WHERE planId = :planId")
    fun observeLogsForPlan(planId: Long): Flow<List<TaskDayLogEntity>>

    @Query("SELECT * FROM task_day_logs WHERE planId = :planId AND epochDay = :epochDay")
    suspend fun getLogsForDayOnce(planId: Long, epochDay: Long): List<TaskDayLogEntity>

    @Query("SELECT * FROM task_day_logs")
    suspend fun getAllLogsOnce(): List<TaskDayLogEntity>

    @Query("SELECT * FROM task_day_logs WHERE planId = :planId AND taskId = :taskId AND epochDay = :epochDay LIMIT 1")
    suspend fun getLogOnce(planId: Long, taskId: Long, epochDay: Long): TaskDayLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: TaskDayLogEntity)

    @Query("DELETE FROM task_day_logs")
    suspend fun deleteAllLogs()
}

@Dao
interface SelfControlDao {
    @Query("SELECT * FROM self_control_days ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<SelfControlDayEntity>>

    @Query("SELECT * FROM self_control_days ORDER BY epochDay DESC")
    suspend fun getAllOnce(): List<SelfControlDayEntity>

    @Query("SELECT * FROM self_control_days WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getByDayOnce(epochDay: Long): SelfControlDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SelfControlDayEntity)

    @Query("DELETE FROM self_control_days")
    suspend fun deleteAll()
}

@Dao
interface GeneralTaskDao {
    @Query("SELECT * FROM general_tasks ORDER BY isDone ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<GeneralTaskEntity>>

    @Query("SELECT * FROM general_tasks")
    suspend fun getAllOnce(): List<GeneralTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: GeneralTaskEntity): Long

    @Update
    suspend fun update(task: GeneralTaskEntity)

    @Delete
    suspend fun delete(task: GeneralTaskEntity)

    @Query("DELETE FROM general_tasks")
    suspend fun deleteAll()
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries ORDER BY epochDay DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries")
    suspend fun getAllOnce(): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: JournalEntryEntity): Long

    @Update
    suspend fun update(entry: JournalEntryEntity)

    @Delete
    suspend fun delete(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAll()
}

@Dao
interface QuoteDao {
    @Query("SELECT * FROM motivational_quotes ORDER BY id ASC")
    fun observeAll(): Flow<List<MotivationalQuoteEntity>>

    @Query("SELECT * FROM motivational_quotes ORDER BY id ASC")
    suspend fun getAllOnce(): List<MotivationalQuoteEntity>

    @Query("SELECT COUNT(*) FROM motivational_quotes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(quote: MotivationalQuoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(quotes: List<MotivationalQuoteEntity>)

    @Update
    suspend fun update(quote: MotivationalQuoteEntity)

    @Delete
    suspend fun delete(quote: MotivationalQuoteEntity)

    @Query("DELETE FROM motivational_quotes")
    suspend fun deleteAll()
}

@Dao
interface BadgeDao {
    @Query("SELECT * FROM badges ORDER BY id ASC")
    fun observeAll(): Flow<List<BadgeEntity>>

    @Query("SELECT * FROM badges")
    suspend fun getAllOnce(): List<BadgeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(badge: BadgeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(badges: List<BadgeEntity>)

    @Query("DELETE FROM badges")
    suspend fun deleteAll()
}

@Dao
interface EventMetricDao {
    @Query("SELECT * FROM event_metrics WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<EventMetricEntity>>

    @Query("SELECT * FROM event_metrics WHERE epochDay >= :fromDay")
    fun observeSince(fromDay: Long): Flow<List<EventMetricEntity>>

    @Query("SELECT * FROM event_metrics WHERE epochDay = :epochDay")
    suspend fun getForDayOnce(epochDay: Long): List<EventMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(metric: EventMetricEntity)

    @Query("DELETE FROM event_metrics")
    suspend fun deleteAll()
}
