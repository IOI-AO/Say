package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
        WalkSessionEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class SayDatabase : RoomDatabase() {
    abstract fun sayDao(): SayDao

    companion object {
        @Volatile
        private var INSTANCE: SayDatabase? = null

        fun getInstance(context: Context): SayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SayDatabase::class.java,
                    "say_life_os.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
