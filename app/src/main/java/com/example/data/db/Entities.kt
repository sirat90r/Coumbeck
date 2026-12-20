package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lengthDays: Int, // 7, 21, 41, 90
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val rewardText: String,
    val isConfirmed: Boolean,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "plan_tasks",
    indices = [Index(value = ["planId"])]
)
data class PlanTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val name: String,
    val category: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "app_lock_rules",
    indices = [Index(value = ["planId"]), Index(value = ["taskId"])]
)
data class AppLockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val taskId: Long,
    val taskName: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val packagesCsv: String,
    val isTestRule: Boolean = false,
    val testExpiresAtMillis: Long = 0L
)

object TaskDayStatus {
    const val PENDING = 0
    const val DONE = 1
    const val MISSED = 2
}

@Entity(
    tableName = "task_day_logs",
    indices = [
        Index(value = ["planId", "epochDay"]),
        Index(value = ["planId", "taskId", "epochDay"], unique = true)
    ]
)
data class TaskDayLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val taskId: Long,
    val epochDay: Long,
    val status: Int,
    val completedAtMillis: Long? = null
)

@Entity(tableName = "self_control_days")
data class SelfControlDayEntity(
    @PrimaryKey val epochDay: Long,
    val pressedAtMillis: Long,
    val kept: Boolean = true
)

@Entity(tableName = "general_tasks")
data class GeneralTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false,
    val dueMinuteOfDay: Int? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)

@Entity(
    tableName = "journal_entries",
    indices = [Index(value = ["epochDay"])]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val title: String,
    val content: String,
    val isWeeklyReview: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "motivational_quotes")
data class MotivationalQuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val textBn: String,
    val textEn: String,
    val isCustom: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "badges")
data class BadgeEntity(
    @PrimaryKey val id: String,
    val unlockedAtMillis: Long? = null
)

object EventMetricType {
    const val BLOCK_EVENT = 1
    const val MEDIA_PAUSE = 2
    const val LOCKED_APP_TIME_MS = 3
}

@Entity(
    tableName = "event_metrics",
    indices = [Index(value = ["epochDay", "type"])]
)
data class EventMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val type: Int,
    val packageName: String,
    val valueLong: Long = 1L,
    val timestampMillis: Long = System.currentTimeMillis()
)
