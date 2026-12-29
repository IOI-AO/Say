package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ScheduleTemplateEntity::class,
        DailyTaskEntity::class,
        CalendarEventEntity::class,
        GymLogEntity::class,
        SleepLogEntity::class,
        DailyReflectionEntity::class,
        WeeklyTemplateTaskEntity::class,
        DayConfigEntity::class,
        FocusSessionEntity::class,
        AiMessageEntity::class,
        WalkSessionEntity::class,
        StudyPlanEntity::class,
        StudyPlanItemEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class SayDatabase : RoomDatabase() {
    abstract fun sayDao(): SayDao

    companion object {
        @Volatile
        private var INSTANCE: SayDatabase? = null

        // Non-destructive migration so updating keeps all existing user tasks, gym logs & walk sessions
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `startDateIso` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_plan_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `planId` INTEGER NOT NULL,
                        `dayNumber` INTEGER NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SayDatabase::class.java,
                    "say_life_os.db"
                )
                    .addMigrations(MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
