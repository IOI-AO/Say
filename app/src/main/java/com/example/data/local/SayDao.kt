package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SayDao {

    // Schedule Templates (Onboarding vs Active Lock lifecycle)
    @Query("SELECT * FROM schedule_templates ORDER BY id DESC LIMIT 1")
    fun observeActiveTemplate(): Flow<ScheduleTemplateEntity?>

    @Query("SELECT * FROM schedule_templates ORDER BY id DESC LIMIT 1")
    suspend fun getLatestTemplate(): ScheduleTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: ScheduleTemplateEntity): Long

    @Query("UPDATE schedule_templates SET status = :status WHERE id = :id")
    suspend fun updateTemplateStatus(id: Long, status: String)

    // Daily Tasks
    @Query("SELECT * FROM daily_tasks WHERE dateIso = :dateIso ORDER BY sortOrder ASC, id ASC")
    fun observeTasksForDate(dateIso: String): Flow<List<DailyTaskEntity>>

    @Query("SELECT * FROM daily_tasks WHERE dateIso IN (:dates)")
    fun observeTasksForDates(dates: List<String>): Flow<List<DailyTaskEntity>>

    @Query("SELECT COUNT(*) FROM daily_tasks WHERE dateIso = :dateIso")
    suspend fun countTasksForDate(dateIso: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: DailyTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<DailyTaskEntity>)

    @Update
    suspend fun updateTask(task: DailyTaskEntity)

    @Query("DELETE FROM daily_tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM daily_tasks WHERE linkedEventId = :eventId")
    suspend fun deleteTasksByLinkedEventId(eventId: Long)

    @Query("DELETE FROM daily_tasks WHERE dateIso = :dateIso AND isCompleted = 0 AND linkedEventId IS NULL AND completionState = 'PENDING'")
    suspend fun deletePendingUncompletedTasksForDate(dateIso: String)

    @Query("SELECT * FROM daily_tasks WHERE linkedEventId = :eventId LIMIT 1")
    suspend fun getTaskByLinkedEventId(eventId: Long): DailyTaskEntity?

    // Calendar Events
    @Query("SELECT * FROM calendar_events ORDER BY dateIso ASC, id ASC")
    fun observeAllEvents(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE dateIso = :dateIso ORDER BY id ASC")
    suspend fun getEventsForDateOnce(dateIso: String): List<CalendarEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CalendarEventEntity): Long

    @Update
    suspend fun updateEvent(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteEventById(id: Long)

    // Gym / Workout Logs
    @Query("SELECT * FROM gym_logs ORDER BY dateIso DESC, timestampMs DESC")
    fun observeAllGymLogs(): Flow<List<GymLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGymLog(log: GymLogEntity): Long

    @Query("DELETE FROM gym_logs WHERE id = :id")
    suspend fun deleteGymLogById(id: Long)

    // Sleep, Hydration, Steps & Routine Metrics (HealthMetric)
    @Query("SELECT * FROM sleep_logs WHERE dateIso = :dateIso LIMIT 1")
    fun observeSleepLog(dateIso: String): Flow<SleepLogEntity?>

    @Query("SELECT * FROM sleep_logs WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getSleepLogOnce(dateIso: String): SleepLogEntity?

    @Query("SELECT * FROM sleep_logs ORDER BY dateIso DESC LIMIT 14")
    fun observeRecentSleepLogs(): Flow<List<SleepLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepLog(log: SleepLogEntity)

    // Daily Reflections (Playbook / Adjustments Archive)
    @Query("SELECT * FROM daily_reflections ORDER BY dateIso DESC")
    fun observeAllReflections(): Flow<List<DailyReflectionEntity>>

    @Query("SELECT * FROM daily_reflections WHERE dateIso = :dateIso LIMIT 1")
    fun observeReflectionForDate(dateIso: String): Flow<DailyReflectionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReflection(reflection: DailyReflectionEntity)

    @Query("UPDATE daily_reflections SET pinnedToPlaybook = :pinned WHERE dateIso = :dateIso")
    suspend fun setPlaybookPinned(dateIso: String, pinned: Boolean)

    // Weekly Template Engine
    @Query("SELECT * FROM weekly_template_tasks ORDER BY dayOfWeek ASC, sortOrder ASC, id ASC")
    fun observeAllTemplateTasks(): Flow<List<WeeklyTemplateTaskEntity>>

    @Query("SELECT * FROM weekly_template_tasks WHERE dayOfWeek = :dayOfWeek ORDER BY sortOrder ASC, id ASC")
    suspend fun getTemplateTasksForDay(dayOfWeek: Int): List<WeeklyTemplateTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateTasks(tasks: List<WeeklyTemplateTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateTask(task: WeeklyTemplateTaskEntity): Long

    @Query("DELETE FROM weekly_template_tasks WHERE id = :id")
    suspend fun deleteTemplateTaskById(id: Long)

    @Query("DELETE FROM weekly_template_tasks")
    suspend fun clearTemplateTasks()

    // Day Configs
    @Query("SELECT * FROM day_configs ORDER BY dayOfWeek ASC")
    fun observeAllDayConfigs(): Flow<List<DayConfigEntity>>

    @Query("SELECT COUNT(*) FROM day_configs")
    suspend fun countDayConfigs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayConfig(config: DayConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDayConfigs(configs: List<DayConfigEntity>)

    // Focus Sessions
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMs DESC LIMIT 30")
    fun observeRecentFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    // Persisted AI Companion Thread
    @Query("SELECT * FROM ai_messages WHERE threadId = :threadId ORDER BY createdAtMs ASC, id ASC")
    fun observeAiMessages(threadId: String = "default"): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiMessage(message: AiMessageEntity): Long

    @Query("DELETE FROM ai_messages WHERE threadId = :threadId")
    suspend fun clearAiMessages(threadId: String = "default")

    // Export & Data Wipe helpers
    @Query("SELECT * FROM daily_tasks ORDER BY dateIso DESC, sortOrder ASC")
    suspend fun getAllTasksOnce(): List<DailyTaskEntity>

    @Query("SELECT * FROM gym_logs ORDER BY dateIso DESC")
    suspend fun getAllGymLogsOnce(): List<GymLogEntity>

    @Query("SELECT * FROM daily_reflections ORDER BY dateIso DESC")
    suspend fun getAllReflectionsOnce(): List<DailyReflectionEntity>

    @Query("DELETE FROM daily_tasks")
    suspend fun wipeAllTasks()

    @Query("DELETE FROM calendar_events")
    suspend fun wipeAllEvents()

    @Query("DELETE FROM gym_logs")
    suspend fun wipeAllGymLogs()

    @Query("DELETE FROM sleep_logs")
    suspend fun wipeAllHealthMetrics()

    @Query("DELETE FROM daily_reflections")
    suspend fun wipeAllReflections()

    @Query("DELETE FROM focus_sessions")
    suspend fun wipeAllFocusSessions()

    @Query("DELETE FROM schedule_templates")
    suspend fun wipeAllTemplates()

    @Query("DELETE FROM day_configs")
    suspend fun wipeAllDayConfigs()

    // Walk & Run Sessions
    @Query("SELECT * FROM walk_sessions ORDER BY startedAtMs DESC")
    fun observeAllWalkSessions(): Flow<List<WalkSessionEntity>>

    @Query("SELECT * FROM walk_sessions ORDER BY startedAtMs DESC")
    suspend fun getAllWalkSessionsOnce(): List<WalkSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalkSession(session: WalkSessionEntity): Long

    @Query("DELETE FROM walk_sessions WHERE id = :id")
    suspend fun deleteWalkSessionById(id: Long)

    @Query("DELETE FROM walk_sessions")
    suspend fun wipeAllWalkSessions()

    // Multi-Day Study / Revision Plans
    @Query("SELECT * FROM study_plans ORDER BY createdAtMs DESC, id DESC")
    fun observeAllStudyPlans(): Flow<List<StudyPlanEntity>>

    @Query("SELECT * FROM study_plan_items ORDER BY planId ASC, dayNumber ASC, id ASC")
    fun observeAllStudyPlanItems(): Flow<List<StudyPlanItemEntity>>

    @Query("SELECT * FROM study_plan_items WHERE dateIso = :dateIso ORDER BY planId ASC, dayNumber ASC, id ASC")
    fun observeStudyPlanItemsForDate(dateIso: String): Flow<List<StudyPlanItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyPlan(plan: StudyPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyPlanItems(items: List<StudyPlanItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyPlanItem(item: StudyPlanItemEntity): Long

    @Update
    suspend fun updateStudyPlanItem(item: StudyPlanItemEntity)

    @Query("DELETE FROM study_plan_items WHERE id = :itemId")
    suspend fun deleteStudyPlanItemById(itemId: Long)

    @Query("DELETE FROM study_plan_items WHERE planId = :planId")
    suspend fun deleteStudyPlanItemsByPlanId(planId: Long)

    @Query("DELETE FROM study_plans WHERE id = :planId")
    suspend fun deleteStudyPlanById(planId: Long)

    @Query("DELETE FROM study_plan_items")
    suspend fun wipeAllStudyPlanItems()

    @Query("DELETE FROM study_plans")
    suspend fun wipeAllStudyPlans()
}
