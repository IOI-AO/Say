package com.example.data.repository

import com.example.data.local.AiMessageEntity
import com.example.data.local.CalendarEventEntity
import com.example.data.local.DailyReflectionEntity
import com.example.data.local.DailyTaskEntity
import com.example.data.local.DayConfigEntity
import com.example.data.local.FailureReason
import com.example.data.local.FocusSessionEntity
import com.example.data.local.GymLogEntity
import com.example.data.local.SayDao
import com.example.data.local.ScheduleTemplateEntity
import com.example.data.local.SleepLogEntity
import com.example.data.local.StudyPlanEntity
import com.example.data.local.StudyPlanItemEntity
import com.example.data.local.SymptomFlag
import com.example.data.local.TaskCompletionState
import com.example.data.local.TaskTier
import com.example.data.local.TemplateStatus
import com.example.data.local.WalkSessionEntity
import com.example.data.local.WeeklyTemplateTaskEntity
import com.example.domain.AnalyticsCalculator
import com.example.domain.CompiledScheduleBlueprint
import com.example.domain.ExerciseNormalizer
import com.example.domain.PlanDayDraft
import com.example.domain.ScheduleCompiler
import com.example.domain.StarterProfile
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.json.JSONArray
import org.json.JSONObject

enum class DayStatusColor {
    COMPLETE,   // Green: 100% Critical Core
    MODERATE,   // Yellow: Partial progress
    MISSED,     // Red: 0% on past day with tasks
    EMPTY       // No tasks / future
}

data class DailyOverviewStats(
    val dateIso: String,
    val criticalDone: Int,
    val criticalTotal: Int,
    val totalDone: Int,
    val totalTasks: Int,
    val exemptCount: Int,
    val productivityPercent: Int, // Appendix B weighted productivity score
    val rewardUnlocked: Boolean,
    val statusColor: DayStatusColor
)

class SayRepository(private val dao: SayDao) {

    fun observeActiveTemplate(): Flow<ScheduleTemplateEntity?> = dao.observeActiveTemplate()
    fun observeTasksForDate(dateIso: String): Flow<List<DailyTaskEntity>> = dao.observeTasksForDate(dateIso)
    fun observeAllEvents(): Flow<List<CalendarEventEntity>> = dao.observeAllEvents()
    fun observeAllGymLogs(): Flow<List<GymLogEntity>> = dao.observeAllGymLogs()
    fun observeSleepLog(dateIso: String): Flow<SleepLogEntity?> = dao.observeSleepLog(dateIso)
    fun observeRecentSleepLogs(): Flow<List<SleepLogEntity>> = dao.observeRecentSleepLogs()
    fun observeAllReflections(): Flow<List<DailyReflectionEntity>> = dao.observeAllReflections()
    fun observeReflectionForDate(dateIso: String): Flow<DailyReflectionEntity?> = dao.observeReflectionForDate(dateIso)
    fun observeAllTemplateTasks(): Flow<List<WeeklyTemplateTaskEntity>> = dao.observeAllTemplateTasks()
    fun observeAllDayConfigs(): Flow<List<DayConfigEntity>> = dao.observeAllDayConfigs()
    fun observeRecentFocusSessions(): Flow<List<FocusSessionEntity>> = dao.observeRecentFocusSessions()
    fun observeAiMessages(): Flow<List<AiMessageEntity>> = dao.observeAiMessages()
    fun observeAllWalkSessions(): Flow<List<WalkSessionEntity>> = dao.observeAllWalkSessions()
    fun observeAllStudyPlans(): Flow<List<StudyPlanEntity>> = dao.observeAllStudyPlans()
    fun observeAllStudyPlanItems(): Flow<List<StudyPlanItemEntity>> = dao.observeAllStudyPlanItems()
    fun observeStudyPlanItemsForDate(dateIso: String): Flow<List<StudyPlanItemEntity>> =
        dao.observeStudyPlanItemsForDate(dateIso)

    fun observeDateRangeStats(dates: List<String>): Flow<Map<String, DailyOverviewStats>> {
        val today = DateUtils.todayIso()
        return dao.observeTasksForDates(dates).combine(dao.observeAllDayConfigs()) { tasks, _ ->
            val grouped = tasks.groupBy { it.dateIso }
            dates.associateWith { date ->
                val dayTasks = grouped[date].orEmpty()
                val metrics = AnalyticsCalculator.computeDayMetrics(dayTasks)
                val status = when {
                    metrics.totalTasks == 0 -> DayStatusColor.EMPTY
                    metrics.rewardUnlocked -> DayStatusColor.COMPLETE
                    metrics.totalCompleted > 0 || metrics.totalExempt > 0 -> DayStatusColor.MODERATE
                    date < today -> DayStatusColor.MISSED
                    else -> DayStatusColor.EMPTY
                }
                DailyOverviewStats(
                    dateIso = date,
                    criticalDone = metrics.criticalCompleted,
                    criticalTotal = metrics.criticalTotal,
                    totalDone = metrics.totalCompleted,
                    totalTasks = metrics.totalTasks,
                    exemptCount = metrics.totalExempt,
                    productivityPercent = metrics.weightedProductivityPercent,
                    rewardUnlocked = metrics.rewardUnlocked,
                    statusColor = status
                )
            }
        }
    }

    suspend fun ensureInitializedAndMaterializeDate(dateIso: String) {
        if (dao.countDayConfigs() == 0) {
            // Clean slate: initialize only bare Arabic day configurations with NO pre-made tasks
            val bareDays = listOf(
                DayConfigEntity(6, "السبت", "السبت", false, false, "07:00"),
                DayConfigEntity(7, "الأحد", "الأحد", false, false, "07:00"),
                DayConfigEntity(1, "الإثنين", "الإثنين", false, false, "07:00"),
                DayConfigEntity(2, "الثلاثاء", "الثلاثاء", false, false, "07:00"),
                DayConfigEntity(3, "الأربعاء", "الأربعاء", false, false, "07:00"),
                DayConfigEntity(4, "الخميس", "الخميس", false, false, "07:00"),
                DayConfigEntity(5, "الجمعة", "الجمعة", false, false, "07:00")
            )
            dao.insertDayConfigs(bareDays)
        }
        val existingCount = dao.countTasksForDate(dateIso)
        if (existingCount == 0) {
            materializeDateFromTemplate(dateIso)
        }
    }

    private suspend fun materializeDateFromTemplate(dateIso: String) {
        val isoDow = DateUtils.isoDayOfWeek(dateIso)
        val templates = dao.getTemplateTasksForDay(isoDow)
        val utcNow = DateUtils.utcNowIso()
        val tzId = DateUtils.activeTimezoneId()
        val materialized = templates.map { tpl ->
            DailyTaskEntity(
                dateIso = dateIso,
                timezoneId = tzId,
                updatedAtUtc = utcNow,
                title = tpl.title,
                subtitle = tpl.subtitle,
                tier = tpl.tier,
                isCompleted = false,
                completionState = TaskCompletionState.PENDING.name,
                isMandatoryCore = tpl.tier == TaskTier.CRITICAL.name,
                subjectTag = tpl.subjectTag,
                targetMinutes = tpl.targetMinutes,
                sortOrder = tpl.sortOrder
            )
        }
        if (materialized.isNotEmpty()) {
            dao.insertTasks(materialized)
        }
        val events = dao.getEventsForDateOnce(dateIso)
        for (ev in events) {
            if (dao.getTaskByLinkedEventId(ev.id) == null) {
                dao.insertTask(
                    DailyTaskEntity(
                        dateIso = dateIso,
                        timezoneId = tzId,
                        updatedAtUtc = utcNow,
                        title = ev.title,
                        subtitle = "${ev.category} • ${ev.timeLabel}",
                        tier = TaskTier.IMPORTANT.name,
                        isMandatoryCore = false,
                        subjectTag = "EVENT",
                        linkedEventId = ev.id,
                        sortOrder = 500
                    )
                )
            }
        }
    }

    suspend fun applyBlueprint(blueprint: CompiledScheduleBlueprint, rebuildToday: Boolean = true) {
        val latest = dao.getLatestTemplate()
        if (latest != null) {
            dao.updateTemplateStatus(latest.id, TemplateStatus.ARCHIVED.name)
        }
        val nextVersion = (latest?.version ?: 0) + 1
        val lockedUntil = DateUtils.shiftDate(DateUtils.todayIso(), 6)
        dao.insertTemplate(
            ScheduleTemplateEntity(
                title = blueprint.title,
                profileType = blueprint.profileType,
                version = nextVersion,
                status = TemplateStatus.ACTIVE.name,
                createdAtUtc = DateUtils.utcNowIso(),
                lockedUntilIso = lockedUntil
            )
        )
        dao.clearTemplateTasks()
        dao.insertDayConfigs(blueprint.dayConfigs)
        dao.insertTemplateTasks(blueprint.templateTasks)

        if (rebuildToday) {
            val today = DateUtils.todayIso()
            dao.deletePendingUncompletedTasksForDate(today)
            val remaining = dao.countTasksForDate(today)
            if (remaining == 0) {
                materializeDateFromTemplate(today)
            } else {
                // Append newly published template slots cleanly
                val isoDow = DateUtils.isoDayOfWeek(today)
                val templates = dao.getTemplateTasksForDay(isoDow)
                val existingTitles = dao.getAllTasksOnce().filter { it.dateIso == today }.map { it.title }.toSet()
                val toAdd = templates.filter { it.title !in existingTitles }.map { tpl ->
                    DailyTaskEntity(
                        dateIso = today,
                        timezoneId = DateUtils.activeTimezoneId(),
                        updatedAtUtc = DateUtils.utcNowIso(),
                        title = tpl.title,
                        subtitle = tpl.subtitle,
                        tier = tpl.tier,
                        isMandatoryCore = tpl.tier == TaskTier.CRITICAL.name,
                        subjectTag = tpl.subjectTag,
                        targetMinutes = tpl.targetMinutes,
                        sortOrder = tpl.sortOrder
                    )
                }
                if (toAdd.isNotEmpty()) dao.insertTasks(toAdd)
            }
        }
    }

    suspend fun setTaskState(
        task: DailyTaskEntity,
        newState: TaskCompletionState,
        reasonCode: String = "",
        reasonNote: String = ""
    ) {
        // Tier 1 strict rule: Binary state machine (no EXEMPT / fatigue / skip states)
        val coerced = if (task.tier == TaskTier.CRITICAL.name && newState == TaskCompletionState.EXEMPT) {
            TaskCompletionState.MISSED
        } else {
            newState
        }
        dao.updateTask(
            task.copy(
                completionState = coerced.name,
                isCompleted = coerced == TaskCompletionState.COMPLETED,
                reasonCode = if (coerced == TaskCompletionState.MISSED) reasonCode else "",
                reasonNote = if (coerced == TaskCompletionState.MISSED) reasonNote.trim() else "",
                updatedAtUtc = DateUtils.utcNowIso()
            )
        )
    }

    suspend fun toggleTaskCompletion(task: DailyTaskEntity) {
        val next = if (task.effectiveState == TaskCompletionState.COMPLETED) {
            TaskCompletionState.PENDING
        } else {
            TaskCompletionState.COMPLETED
        }
        setTaskState(task, next)
    }

    suspend fun addCustomTask(
        dateIso: String,
        title: String,
        subtitle: String,
        tier: TaskTier,
        subjectTag: String = "GENERAL",
        targetMinutes: Int = 0
    ) {
        dao.insertTask(
            DailyTaskEntity(
                dateIso = dateIso,
                timezoneId = DateUtils.activeTimezoneId(),
                updatedAtUtc = DateUtils.utcNowIso(),
                title = title.trim(),
                subtitle = subtitle.trim(),
                tier = tier.name,
                isMandatoryCore = tier == TaskTier.CRITICAL,
                subjectTag = subjectTag,
                targetMinutes = targetMinutes,
                sortOrder = 900
            )
        )
    }

    suspend fun deleteTaskIfAllowed(task: DailyTaskEntity) {
        dao.deleteTaskById(task.id)
    }

    suspend fun addCalendarEvent(
        dateIso: String,
        title: String,
        timeLabel: String,
        category: String,
        notes: String
    ) {
        val utcNow = DateUtils.utcNowIso()
        val id = dao.insertEvent(
            CalendarEventEntity(
                dateIso = dateIso,
                title = title.trim(),
                timeLabel = timeLabel.trim(),
                startsAtUtc = utcNow,
                category = category,
                notes = notes.trim()
            )
        )
        dao.insertTask(
            DailyTaskEntity(
                dateIso = dateIso,
                timezoneId = DateUtils.activeTimezoneId(),
                updatedAtUtc = utcNow,
                title = title.trim(),
                subtitle = "$category • ${timeLabel.trim()}",
                tier = TaskTier.IMPORTANT.name,
                isMandatoryCore = false,
                subjectTag = "EVENT",
                linkedEventId = id,
                sortOrder = 500
            )
        )
    }

    suspend fun deleteCalendarEventPreserveHistory(eventId: Long) {
        val linked = dao.getTaskByLinkedEventId(eventId)
        // Appendix B: Preserve TaskLog history if already completed
        if (linked != null && !linked.isCompleted) {
            dao.deleteTasksByLinkedEventId(eventId)
        }
        dao.deleteEventById(eventId)
    }

    suspend fun addGymLog(
        dateIso: String,
        exerciseName: String,
        muscleGroup: String,
        weightKg: Float,
        sets: Int,
        reps: Int,
        symptomFlag: SymptomFlag,
        notes: String
    ) {
        val canonical = ExerciseNormalizer.normalize(exerciseName, muscleGroup)
        dao.insertGymLog(
            GymLogEntity(
                dateIso = dateIso,
                exerciseName = exerciseName.trim(),
                exerciseCanonicalId = canonical.canonicalId,
                muscleGroup = canonical.muscleGroup,
                weightKg = weightKg,
                sets = sets,
                reps = reps,
                feltDizzy = symptomFlag == SymptomFlag.DIZZINESS,
                symptomFlag = symptomFlag.name,
                notes = notes.trim()
            )
        )
    }

    suspend fun deleteGymLog(id: Long) {
        dao.deleteGymLogById(id)
    }

    suspend fun saveWalkSessionAndSyncSteps(session: WalkSessionEntity, defaultStepsTarget: Int) {
        dao.insertWalkSession(session)
        if (session.steps > 0) {
            val current = dao.getSleepLogOnce(session.dateIso) ?: SleepLogEntity(
                dateIso = session.dateIso,
                stepsTarget = defaultStepsTarget
            )
            dao.upsertSleepLog(
                current.copy(
                    steps = (current.steps + session.steps).coerceAtLeast(0),
                    stepsTarget = defaultStepsTarget
                )
            )
        }
    }

    suspend fun deleteWalkSession(id: Long) {
        dao.deleteWalkSessionById(id)
    }

    suspend fun saveSleepAndRoutine(log: SleepLogEntity) {
        dao.upsertSleepLog(log)
    }

    suspend fun addHydrationMl(dateIso: String, deltaMl: Int, defaultTargetMl: Int) {
        val current = dao.getSleepLogOnce(dateIso) ?: SleepLogEntity(
            dateIso = dateIso,
            hydrationTargetMl = defaultTargetMl
        )
        val updated = current.copy(
            hydrationMl = (current.hydrationMl + deltaMl).coerceIn(0, 10000),
            hydrationTargetMl = defaultTargetMl
        )
        dao.upsertSleepLog(updated)
    }

    suspend fun updateSteps(dateIso: String, steps: Int, defaultTarget: Int) {
        val current = dao.getSleepLogOnce(dateIso) ?: SleepLogEntity(
            dateIso = dateIso,
            stepsTarget = defaultTarget
        )
        dao.upsertSleepLog(current.copy(steps = steps.coerceAtLeast(0), stepsTarget = defaultTarget))
    }

    suspend fun saveReflection(reflection: DailyReflectionEntity) {
        dao.upsertReflection(reflection.copy(createdAtUtc = DateUtils.utcNowIso()))
    }

    suspend fun togglePlaybookPinned(dateIso: String, pinned: Boolean) {
        dao.setPlaybookPinned(dateIso, pinned)
    }

    suspend fun saveFocusSession(session: FocusSessionEntity) {
        dao.insertFocusSession(session)
    }

    suspend fun saveAiMessage(message: AiMessageEntity) {
        dao.insertAiMessage(message)
    }

    suspend fun clearAiThread() {
        dao.clearAiMessages()
    }

    suspend fun updateDayConfig(config: DayConfigEntity) {
        dao.upsertDayConfig(config)
    }

    suspend fun addTemplateTask(task: WeeklyTemplateTaskEntity) {
        dao.insertTemplateTask(task)
    }

    suspend fun addTemplateTaskForAllDays(tier: TaskTier, title: String, subtitle: String, targetMinutes: Int = 0) {
        val list = (1..7).map { dow ->
            WeeklyTemplateTaskEntity(
                dayOfWeek = dow,
                tier = tier.name,
                title = title.trim(),
                subtitle = subtitle.trim(),
                subjectTag = if (targetMinutes >= 15) "FOCUS" else "GENERAL",
                targetMinutes = targetMinutes,
                sortOrder = if (tier == TaskTier.CRITICAL) 10 else if (tier == TaskTier.IMPORTANT) 20 else 30
            )
        }
        dao.insertTemplateTasks(list)
    }

    suspend fun syncTemplateToDate(dateIso: String) {
        val isoDow = DateUtils.isoDayOfWeek(dateIso)
        val templates = dao.getTemplateTasksForDay(isoDow)
        val existingTitles = dao.getAllTasksOnce().filter { it.dateIso == dateIso }.map { it.title }.toSet()
        val toAdd = templates.filter { it.title !in existingTitles }.map { tpl ->
            DailyTaskEntity(
                dateIso = dateIso,
                timezoneId = DateUtils.activeTimezoneId(),
                updatedAtUtc = DateUtils.utcNowIso(),
                title = tpl.title,
                subtitle = tpl.subtitle,
                tier = tpl.tier,
                isMandatoryCore = tpl.tier == TaskTier.CRITICAL.name,
                subjectTag = tpl.subjectTag,
                targetMinutes = tpl.targetMinutes,
                sortOrder = tpl.sortOrder
            )
        }
        if (toAdd.isNotEmpty()) dao.insertTasks(toAdd)
    }

    suspend fun deleteTemplateTask(id: Long) {
        dao.deleteTemplateTaskById(id)
    }

    suspend fun clearAllSchedulesForFreshStart() {
        dao.clearTemplateTasks()
        dao.wipeAllTemplates()
        dao.deletePendingUncompletedTasksForDate(DateUtils.todayIso())
    }

    suspend fun resetDefaultWeeklyTemplate() {
        clearAllSchedulesForFreshStart()
    }

    suspend fun exportLocalDataJson(): String {
        val root = JSONObject()
        root.put("app", "Sa'y v6.0.0")
        root.put("exportedAtUtc", DateUtils.utcNowIso())
        root.put("timezone", DateUtils.activeTimezoneId())

        val tasksArr = JSONArray()
        dao.getAllTasksOnce().forEach { t ->
            tasksArr.put(
                JSONObject()
                    .put("date_local", t.dateIso)
                    .put("tier", t.tier)
                    .put("title", t.title)
                    .put("state", t.effectiveState.name)
                    .put("reason_code", t.reasonCode)
                    .put("reason_note", t.reasonNote)
                    .put("updated_at_utc", t.updatedAtUtc)
            )
        }
        root.put("tasks", tasksArr)

        val gymArr = JSONArray()
        dao.getAllGymLogsOnce().forEach { g ->
            gymArr.put(
                JSONObject()
                    .put("date_local", g.dateIso)
                    .put("raw_name", g.exerciseName)
                    .put("canonical_id", g.exerciseCanonicalId)
                    .put("weight_kg", g.weightKg)
                    .put("sets", g.sets)
                    .put("reps", g.reps)
                    .put("symptom_flag", g.symptomFlag)
            )
        }
        root.put("workouts", gymArr)

        val refArr = JSONArray()
        dao.getAllReflectionsOnce().forEach { r ->
            refArr.put(
                JSONObject()
                    .put("date_local", r.dateIso)
                    .put("root_cause", r.failureReason)
                    .put("next_adjustment", r.singleAdjustment)
                    .put("completed_summary", r.completedSummary)
                    .put("missed_summary", r.missedSummary)
            )
        }
        root.put("reflections", refArr)

        val walkArr = JSONArray()
        dao.getAllWalkSessionsOnce().forEach { w ->
            walkArr.put(
                JSONObject()
                    .put("date_local", w.dateIso)
                    .put("mode", w.mode)
                    .put("duration_sec", w.durationSeconds)
                    .put("steps", w.steps)
                    .put("distance_km", w.distanceKm)
                    .put("laps", w.laps)
                    .put("lap_length_m", w.trackLapLengthMeters)
                    .put("pace_sec_per_km", w.avgPaceSecPerKm)
                    .put("calories_kcal", w.caloriesKcal)
                    .put("symptom_flag", w.symptomFlag)
                    .put("notes", w.notes)
            )
        }
        root.put("walk_sessions", walkArr)
        return root.toString(2)
    }

    // Multi-Day Study / Revision Plans
    suspend fun createStudyPlan(
        title: String,
        startDateIso: String,
        notes: String = "",
        days: List<PlanDayDraft>
    ): Long {
        val cleanTitle = title.trim().ifBlank { "خطة مراجعة جديدة" }
        val planId = dao.insertStudyPlan(
            StudyPlanEntity(
                title = cleanTitle,
                startDateIso = startDateIso,
                notes = notes.trim()
            )
        )
        if (days.isNotEmpty()) {
            val entities = days.mapIndexed { idx, draft ->
                val dayNum = if (draft.dayNumber > 0) draft.dayNumber else idx + 1
                StudyPlanItemEntity(
                    planId = planId,
                    dayNumber = dayNum,
                    dateIso = DateUtils.shiftDate(startDateIso, dayNum - 1),
                    title = draft.title.trim(),
                    details = draft.details.trim(),
                    isCompleted = false
                )
            }
            dao.insertStudyPlanItems(entities)
        }
        return planId
    }

    suspend fun addStudyPlanDayItem(
        plan: StudyPlanEntity,
        dayNumber: Int,
        title: String,
        details: String = ""
    ) {
        val safeDay = dayNumber.coerceAtLeast(1)
        dao.insertStudyPlanItem(
            StudyPlanItemEntity(
                planId = plan.id,
                dayNumber = safeDay,
                dateIso = DateUtils.shiftDate(plan.startDateIso, safeDay - 1),
                title = title.trim(),
                details = details.trim(),
                isCompleted = false
            )
        )
    }

    suspend fun toggleStudyPlanItem(item: StudyPlanItemEntity) {
        dao.updateStudyPlanItem(item.copy(isCompleted = !item.isCompleted))
    }

    suspend fun deleteStudyPlanItem(itemId: Long) {
        dao.deleteStudyPlanItemById(itemId)
    }

    suspend fun deleteStudyPlan(planId: Long) {
        dao.deleteStudyPlanItemsByPlanId(planId)
        dao.deleteStudyPlanById(planId)
    }

    suspend fun wipeAllData() {
        dao.wipeAllTasks()
        dao.wipeAllEvents()
        dao.wipeAllGymLogs()
        dao.wipeAllHealthMetrics()
        dao.wipeAllReflections()
        dao.wipeAllFocusSessions()
        dao.wipeAllWalkSessions()
        dao.wipeAllStudyPlanItems()
        dao.wipeAllStudyPlans()
        dao.clearAiMessages()
        dao.clearTemplateTasks()
        dao.wipeAllTemplates()
        dao.wipeAllDayConfigs()
    }
}
