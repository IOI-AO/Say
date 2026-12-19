package com.example.domain

import com.example.data.local.DayConfigEntity
import com.example.data.local.TaskTier
import com.example.data.local.WeeklyTemplateTaskEntity

enum class StarterProfile(val id: String, val titleEn: String, val titleAr: String, val summary: String) {
    STUDENT(
        "STUDENT",
        "Student Blueprint",
        "خطة طالب",
        "Study focus blocks (90m), class prep, workout days & evening review."
    ),
    REMOTE_PRO(
        "REMOTE_PRO",
        "Remote Professional",
        "عمل عن بُعد",
        "Deep work sprints, hydration & steps targets, posture/break recovery."
    ),
    SHIFT_WORKER(
        "SHIFT_WORKER",
        "Shift Worker",
        "نظام ورديات",
        "Flexible sleep anchors, health checklist, compact priority blocks."
    )
}

data class ScheduleConflictWarning(
    val severity: String, // INFO | WARNING
    val message: String
)

data class CompiledScheduleBlueprint(
    val profileType: String,
    val title: String,
    val dayConfigs: List<DayConfigEntity>,
    val templateTasks: List<WeeklyTemplateTaskEntity>,
    val warnings: List<ScheduleConflictWarning>
)

object ScheduleCompiler {

    fun buildFromStarter(profile: StarterProfile): CompiledScheduleBlueprint {
        val configs = when (profile) {
            StarterProfile.STUDENT -> listOf(
                DayConfigEntity(6, "Saturday — Deep Study + Workout", "السبت — تركيز + تمرين", false, true, "09:00", "Afternoon class/lab"),
                DayConfigEntity(7, "Sunday — Core Execution", "الأحد — تنفيذ أساسي", false, false, "09:00"),
                DayConfigEntity(1, "Monday — Study + Workout", "الإثنين — مذاكرة + تمرين", false, true, "08:00"),
                DayConfigEntity(2, "Tuesday — Focus + Prep Night", "الثلاثاء — تركيز + تجهيز", false, false, "08:00"),
                DayConfigEntity(3, "Wednesday — Commitment + Workout", "الأربعاء — دوام + تمرين", true, true, "06:00"),
                DayConfigEntity(4, "Thursday — Commitment + Review", "الخميس — دوام + مراجعة", true, false, "06:00"),
                DayConfigEntity(5, "Friday — Rest & Weekly Reset", "الجمعة — راحة ومراجعة أسبوعية", false, false, "09:30")
            )
            StarterProfile.REMOTE_PRO -> listOf(
                DayConfigEntity(6, "Saturday — Strategy & Reset", "السبت — تخطيط ومراجعة", false, true, "08:30"),
                DayConfigEntity(7, "Sunday — Deep Work Sprint", "الأحد — عمل عميق", true, false, "07:30"),
                DayConfigEntity(1, "Monday — Deep Work + Workout", "الإثنين — عمل عميق + تمرين", true, true, "07:30"),
                DayConfigEntity(2, "Tuesday — Maker Day", "الثلاثاء — إنجاز رئيسي", true, false, "07:30"),
                DayConfigEntity(3, "Wednesday — Midweek Sync + Workout", "الأربعاء — متابعة + تمرين", true, true, "07:30"),
                DayConfigEntity(4, "Thursday — Ship & Wrap", "الخميس — تسليم وإغلاق", true, false, "07:30"),
                DayConfigEntity(5, "Friday — Recovery & Family", "الجمعة — راحة وعائلة", false, false, "09:00")
            )
            StarterProfile.SHIFT_WORKER -> listOf(
                DayConfigEntity(6, "Saturday — Active Recovery", "السبت — استشفاء نشط", false, true, "09:00"),
                DayConfigEntity(7, "Sunday — Shift Block A", "الأحد — وردية عمل", true, false, "06:30"),
                DayConfigEntity(1, "Monday — Shift Block A", "الإثنين — وردية عمل", true, false, "06:30"),
                DayConfigEntity(2, "Tuesday — Off + Workout", "الثلاثاء — إجازة + تمرين", false, true, "08:30"),
                DayConfigEntity(3, "Wednesday — Shift Block B", "الأربعاء — وردية عمل", true, false, "13:00"),
                DayConfigEntity(4, "Thursday — Shift Block B", "الخميس — وردية عمل", true, false, "13:00"),
                DayConfigEntity(5, "Friday — Full Reset", "الجمعة — راحة وتجديد", false, true, "09:30")
            )
        }

        val tasks = mutableListOf<WeeklyTemplateTaskEntity>()
        for (cfg in configs) {
            val dow = cfg.dayOfWeek
            val focusTitle = when (profile) {
                StarterProfile.STUDENT -> "Primary Study Block (90–120m)"
                StarterProfile.REMOTE_PRO -> "Deep Work Block (90m)"
                StarterProfile.SHIFT_WORKER -> "Priority Skill / Admin Block (45m)"
            }
            val secondaryTitle = when (profile) {
                StarterProfile.STUDENT -> "Practice & Error Review (60m)"
                StarterProfile.REMOTE_PRO -> "Deliverables & Async Follow-ups"
                StarterProfile.SHIFT_WORKER -> "Energy & Sleep Anchor Reset"
            }

            // Tier 1: Critical (Binary, locked)
            tasks += listOf(
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = "Daily Prayers / Mindfulness", subtitle = "On-time prayers & Dhuhr/midday lock window", subjectTag = "PRAYER", sortOrder = 1),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = focusTitle, subtitle = "Focus Timer + Distraction Blocker active", subjectTag = "FOCUS", targetMinutes = if (profile == StarterProfile.SHIFT_WORKER) 45 else 90, sortOrder = 2),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = "Hydration & Medication Check", subtitle = "Meet daily fluid & supplement schedule", subjectTag = "HEALTH", sortOrder = 3),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = "Evening 4-Point Reflection", subtitle = "Log root cause & next adjustment", subjectTag = "WRAPUP", sortOrder = 4)
            )

            // Tier 2: Important (Tri-state)
            tasks += WeeklyTemplateTaskEntity(
                dayOfWeek = dow,
                tier = TaskTier.IMPORTANT.name,
                title = secondaryTitle,
                subtitle = "High-value progression task",
                subjectTag = "FOCUS",
                targetMinutes = 60,
                sortOrder = 10
            )
            if (cfg.isWorkoutDay) {
                tasks += WeeklyTemplateTaskEntity(
                    dayOfWeek = dow,
                    tier = TaskTier.IMPORTANT.name,
                    title = "Workout & Safety Check-In",
                    subtitle = "Log sets/loads + symptom check",
                    subjectTag = "WORKOUT",
                    sortOrder = 11
                )
            }
            if (cfg.isCommitmentDay) {
                tasks += WeeklyTemplateTaskEntity(
                    dayOfWeek = dow,
                    tier = TaskTier.IMPORTANT.name,
                    title = "Core Commitment Window",
                    subtitle = "Wake target: ${cfg.targetWakeTime24}",
                    subjectTag = "ROUTINE",
                    sortOrder = 12
                )
            }

            // Tier 3: Optional
            tasks += listOf(
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.OPTIONAL.name, title = "Extra Reading / Adhkar", subtitle = "Capacity-based stretch habit", subjectTag = "ROUTINE", sortOrder = 20),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.OPTIONAL.name, title = "Workspace Reset (10m)", subtitle = "Prepare desk for tomorrow", subjectTag = "GENERAL", sortOrder = 21)
            )
        }

        return CompiledScheduleBlueprint(
            profileType = profile.id,
            title = profile.titleEn,
            dayConfigs = configs,
            templateTasks = tasks,
            warnings = validate(configs, tasks)
        )
    }

    /**
     * FR-1.1 / FR-1.2: Deterministic parser for pasted free-form schedule text.
     * Assigns lines to Tier 1/2/3 using keywords and validates total focus load & sleep window.
     */
    fun compileFromRawText(rawText: String, targetSleepHours: Float = 7.5f): CompiledScheduleBlueprint {
        val base = buildFromStarter(StarterProfile.REMOTE_PRO)
        val lines = rawText.lines().map { it.trim() }.filter { it.length >= 3 }
        if (lines.isEmpty()) {
            return base.copy(
                profileType = "CUSTOM",
                title = "Custom Schedule",
                warnings = listOf(ScheduleConflictWarning("WARNING", "No lines detected in pasted text — loaded default blueprint preview."))
            )
        }

        val parsedTasks = mutableListOf<WeeklyTemplateTaskEntity>()
        lines.take(18).forEachIndexed { idx, line ->
            val lower = line.lowercase()
            val tier = when {
                "prayer" in lower || "صلاة" in lower || "med" in lower || "iron" in lower || "must" in lower || "ضروري" in lower || "critical" in lower -> TaskTier.CRITICAL
                "optional" in lower || "bonus" in lower || "إضافي" in lower || "extra" in lower || "stretch" in lower -> TaskTier.OPTIONAL
                else -> TaskTier.IMPORTANT
            }
            val duration = Regex("(\\d{2,3})\\s*(m|min|دقيقة)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val subjectTag = when {
                "gym" in lower || "workout" in lower || "تمرين" in lower || "جيم" in lower -> "WORKOUT"
                "pray" in lower || "صلاة" in lower -> "PRAYER"
                "sleep" in lower || "water" in lower || "iron" in lower || "دواء" in lower -> "HEALTH"
                duration >= 30 || "study" in lower || "work" in lower || "مذاكرة" in lower -> "FOCUS"
                else -> "ROUTINE"
            }
            for (dow in 1..7) {
                parsedTasks += WeeklyTemplateTaskEntity(
                    dayOfWeek = dow,
                    tier = tier.name,
                    title = line.take(60),
                    subtitle = "Imported via Schedule Compiler",
                    subjectTag = subjectTag,
                    targetMinutes = duration,
                    sortOrder = idx + 1
                )
            }
        }

        val warnings = validate(base.dayConfigs, parsedTasks, targetSleepHours).toMutableList()
        if (parsedTasks.none { it.dayOfWeek == 1 && it.tier == TaskTier.CRITICAL.name }) {
            warnings += ScheduleConflictWarning("WARNING", "No Tier 1 (Critical) items detected — Tier 4 rewards need at least one Tier 1 anchor.")
        }

        return CompiledScheduleBlueprint(
            profileType = "CUSTOM",
            title = "Imported Custom Blueprint",
            dayConfigs = base.dayConfigs,
            templateTasks = parsedTasks,
            warnings = warnings
        )
    }

    fun validate(
        configs: List<DayConfigEntity>,
        tasks: List<WeeklyTemplateTaskEntity>,
        targetSleepHours: Float = 7.5f
    ): List<ScheduleConflictWarning> {
        val warnings = mutableListOf<ScheduleConflictWarning>()
        if (targetSleepHours < 6.0f) {
            warnings += ScheduleConflictWarning("WARNING", "Sleep window below 6h detected — recovery buffer recommended.")
        }
        val day1Tasks = tasks.filter { it.dayOfWeek == 1 }
        val totalFocusMins = day1Tasks.sumOf { it.targetMinutes }
        if (totalFocusMins > 360) {
            warnings += ScheduleConflictWarning("WARNING", "Daily focus blocks exceed 6 hours (${totalFocusMins}m) — risk of fatigue.")
        }
        val criticalCount = day1Tasks.count { it.tier == TaskTier.CRITICAL.name }
        if (criticalCount > 8) {
            warnings += ScheduleConflictWarning("WARNING", "Tier 1 has $criticalCount locked items — keep baseline lean (4–7) for sustainability.")
        }
        val consecutiveWorkout = configs.count { it.isWorkoutDay } >= 6
        if (consecutiveWorkout) {
            warnings += ScheduleConflictWarning("INFO", "Consider adding at least 1–2 recovery days between workouts.")
        }
        if (warnings.isEmpty()) {
            warnings += ScheduleConflictWarning("INFO", "No schedule conflicts detected. Ready to publish & lock cycle.")
        }
        return warnings
    }
}
