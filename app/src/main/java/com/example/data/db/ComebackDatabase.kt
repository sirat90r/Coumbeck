package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlanEntity::class,
        PlanTaskEntity::class,
        AppLockRuleEntity::class,
        TaskDayLogEntity::class,
        SelfControlDayEntity::class,
        GeneralTaskEntity::class,
        JournalEntryEntity::class,
        MotivationalQuoteEntity::class,
        BadgeEntity::class,
        EventMetricEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ComebackDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao
    abstract fun planTaskDao(): PlanTaskDao
    abstract fun appLockRuleDao(): AppLockRuleDao
    abstract fun taskDayLogDao(): TaskDayLogDao
    abstract fun selfControlDao(): SelfControlDao
    abstract fun generalTaskDao(): GeneralTaskDao
    abstract fun journalDao(): JournalDao
    abstract fun quoteDao(): QuoteDao
    abstract fun badgeDao(): BadgeDao
    abstract fun eventMetricDao(): EventMetricDao

    companion object {
        @Volatile
        private var INSTANCE: ComebackDatabase? = null

        fun getInstance(context: Context): ComebackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ComebackDatabase::class.java,
                    "comeback.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
