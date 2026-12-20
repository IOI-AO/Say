package com.example.domain

import com.example.data.local.DayConfigEntity
import com.example.data.local.TaskTier
import com.example.data.local.WeeklyTemplateTaskEntity

enum class StarterProfile(val id: String, val titleEn: String, val titleAr: String, val summary: String) {
    STUDENT(
        "STUDENT",
        "Student Blueprint",
        "خطة طالب",
        "جلسات مذاكرة مركزة، تجهيز الدراسة، أيام تمرين، ومراجعة مسائية."
    ),
    REMOTE_PRO(
        "REMOTE_PRO",
        "Remote Professional",
        "عمل عن بُعد",
        "فترات عمل عميق، أهداف مياه وخطوات، واستراحات منظمة."
    ),
    SHIFT_WORKER(
        "SHIFT_WORKER",
        "Shift Worker",
        "نظام ورديات",
        "مواعيد نوم مرنة، متابعة صحية، ومهام أولوية قصيرة."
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

    private fun bareArabicDays(
        workoutDays: Set<Int> = emptySet(),
        commitmentDays: Set<Int> = emptySet(),
        defaultWake: String = "07:00"
    ): List<DayConfigEntity> = listOf(
        DayConfigEntity(6, "السبت", "السبت", 6 in commitmentDays, 6 in workoutDays, defaultWake),
        DayConfigEntity(7, "الأحد", "الأحد", 7 in commitmentDays, 7 in workoutDays, defaultWake),
        DayConfigEntity(1, "الإثنين", "الإثنين", 1 in commitmentDays, 1 in workoutDays, defaultWake),
        DayConfigEntity(2, "الثلاثاء", "الثلاثاء", 2 in commitmentDays, 2 in workoutDays, defaultWake),
        DayConfigEntity(3, "الأربعاء", "الأربعاء", 3 in commitmentDays, 3 in workoutDays, defaultWake),
        DayConfigEntity(4, "الخميس", "الخميس", 4 in commitmentDays, 4 in workoutDays, defaultWake),
        DayConfigEntity(5, "الجمعة", "الجمعة", 5 in commitmentDays, 5 in workoutDays, defaultWake)
    )

    fun buildFromStarter(profile: StarterProfile): CompiledScheduleBlueprint {
        val configs = when (profile) {
            StarterProfile.STUDENT -> bareArabicDays(
                workoutDays = setOf(6, 1, 3),
                commitmentDays = setOf(3, 4),
                defaultWake = "07:00"
            )
            StarterProfile.REMOTE_PRO -> bareArabicDays(
                workoutDays = setOf(6, 1, 3),
                commitmentDays = setOf(7, 1, 2, 3, 4),
                defaultWake = "07:30"
            )
            StarterProfile.SHIFT_WORKER -> bareArabicDays(
                workoutDays = setOf(6, 2, 5),
                commitmentDays = setOf(7, 1, 3, 4),
                defaultWake = "08:00"
            )
        }

        val tasks = mutableListOf<WeeklyTemplateTaskEntity>()
        for (cfg in configs) {
            val dow = cfg.dayOfWeek
            val focusTitle = when (profile) {
                StarterProfile.STUDENT -> "جلسة مذاكرة رئيسية (90 دقيقة)"
                StarterProfile.REMOTE_PRO -> "جلسة عمل عميق (90 دقيقة)"
                StarterProfile.SHIFT_WORKER -> "جلسة إنجاز أولوية (45 دقيقة)"
            }
            val secondaryTitle = when (profile) {
                StarterProfile.STUDENT -> "مراجعة وحل أخطاء (60 دقيقة)"
                StarterProfile.REMOTE_PRO -> "تسليمات ومتابعات اليوم"
                StarterProfile.SHIFT_WORKER -> "تنظيم النوم والطاقة"
            }

            tasks += listOf(
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = "الصلوات في وقتها", subtitle = "تذكير تلقائي بمواقيت أسيوط", subjectTag = "PRAYER", sortOrder = 1),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = focusTitle, subtitle = "مع مؤقت التركيز وحجب المشتتات", subjectTag = "FOCUS", targetMinutes = if (profile == StarterProfile.SHIFT_WORKER) 45 else 90, sortOrder = 2),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = "متابعة المياه والروتين الصحي", subtitle = "تحقيق هدف المياه اليومي", subjectTag = "HEALTH", sortOrder = 3),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.CRITICAL.name, title = "المراجعة المسائية (4 نقاط)", subtitle = "تسجيل السبب وتعديل الغد", subjectTag = "WRAPUP", sortOrder = 4)
            )
            tasks += WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.IMPORTANT.name, title = secondaryTitle, subtitle = "مهمة تقدم عالية القيمة", subjectTag = "FOCUS", targetMinutes = 60, sortOrder = 10)
            if (cfg.isWorkoutDay) {
                tasks += WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.IMPORTANT.name, title = "تمرين أو مشي على التراك", subtitle = "سجّل الأوزان أو لفات التراك", subjectTag = "WORKOUT", sortOrder = 11)
            }
            tasks += listOf(
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.OPTIONAL.name, title = "قراءة أو أذكار إضافية", subtitle = "حسب الطاقة المتاحة", subjectTag = "ROUTINE", sortOrder = 20),
                WeeklyTemplateTaskEntity(dayOfWeek = dow, tier = TaskTier.OPTIONAL.name, title = "ترتيب المكتب (10 دقائق)", subtitle = "تجهيز سريع للغد", subjectTag = "GENERAL", sortOrder = 21)
            )
        }

        return CompiledScheduleBlueprint(
            profileType = profile.id,
            title = profile.titleAr,
            dayConfigs = configs,
            templateTasks = tasks,
            warnings = validate(configs, tasks)
        )
    }

    fun compileFromRawText(rawText: String, targetSleepHours: Float = 7.5f): CompiledScheduleBlueprint {
        val baseDays = bareArabicDays()
        val lines = rawText.lines().map { it.trim() }.filter { it.length >= 2 }
        if (lines.isEmpty()) {
            return CompiledScheduleBlueprint(
                profileType = "CUSTOM",
                title = "جدول مخصص",
                dayConfigs = baseDays,
                templateTasks = emptyList(),
                warnings = listOf(ScheduleConflictWarning("WARNING", "اكتب مهمة واحدة على الأقل في كل سطر علشان نقدر نبني جدولك."))
            )
        }

        val parsedTasks = mutableListOf<WeeklyTemplateTaskEntity>()
        lines.take(20).forEachIndexed { idx, line ->
            val lower = line.lowercase()
            val tier = when {
                "prayer" in lower || "صلاة" in lower || "صلاه" in lower || "ضروري" in lower || "اساسي" in lower || "أساسي" in lower || "مهم جداً" in lower || "دواء" in lower || "حديد" in lower || "must" in lower || "critical" in lower -> TaskTier.CRITICAL
                "optional" in lower || "bonus" in lower || "إضافي" in lower || "اضافي" in lower || "اختياري" in lower || "extra" in lower -> TaskTier.OPTIONAL
                else -> TaskTier.IMPORTANT
            }
            val duration = Regex("(\\d{2,3})\\s*(m|min|د|دقيقة|دقايق)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val subjectTag = when {
                "gym" in lower || "workout" in lower || "تمرين" in lower || "جيم" in lower || "مشي" in lower || "جري" in lower || "تراك" in lower -> "WORKOUT"
                "pray" in lower || "صلاة" in lower || "صلاه" in lower || "قرآن" in lower || "اذكار" in lower || "أذكار" in lower -> "PRAYER"
                "sleep" in lower || "water" in lower || "مياه" in lower || "مية" in lower || "دواء" in lower || "حديد" in lower -> "HEALTH"
                duration >= 20 || "study" in lower || "work" in lower || "مذاكرة" in lower || "مذاكره" in lower || "شغل" in lower || "انجليزي" in lower || "رياضة" in lower -> "FOCUS"
                else -> "ROUTINE"
            }
            for (dow in 1..7) {
                parsedTasks += WeeklyTemplateTaskEntity(
                    dayOfWeek = dow,
                    tier = tier.name,
                    title = line.take(70),
                    subtitle = if (duration > 0) "المدة المقترحة: $duration دقيقة" else "مهمة من جدولك المخصص",
                    subjectTag = subjectTag,
                    targetMinutes = duration,
                    sortOrder = idx + 1
                )
            }
        }

        val warnings = validate(baseDays, parsedTasks, targetSleepHours).toMutableList()
        if (parsedTasks.none { it.dayOfWeek == 1 && it.tier == TaskTier.CRITICAL.name }) {
            warnings += ScheduleConflictWarning("INFO", "مفيش مهام مصنفة كـ (ضروري) — اكتب كلمة \"ضروري\" جنب أي مهمة أساسية علشان تتحكم في قفل المكافأة.")
        }

        return CompiledScheduleBlueprint(
            profileType = "CUSTOM",
            title = "جدولي المخصص",
            dayConfigs = baseDays,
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
            warnings += ScheduleConflictWarning("WARNING", "مدة النوم أقل من 6 ساعات — يُنصح بترك مساحة كافية للاستشفاء والتركيز (Sleep < 6 hours).")
        }
        val day1Tasks = tasks.filter { it.dayOfWeek == 1 }
        val totalFocusMins = day1Tasks.sumOf { it.targetMinutes }
        if (totalFocusMins > 360) {
            warnings += ScheduleConflictWarning("WARNING", "إجمالي جلسات التركيز يتجاوز 6 ساعات (${totalFocusMins} دقيقة) — خطر إرهاق ذهني.")
        }
        val criticalCount = day1Tasks.count { it.tier == TaskTier.CRITICAL.name }
        if (criticalCount > 8) {
            warnings += ScheduleConflictWarning("WARNING", "المهام الضرورية وصلت لـ $criticalCount مهمة — الأفضل تكون من 3 إلى 7 مهام للاستمرارية.")
        }
        val consecutiveWorkout = configs.count { it.isWorkoutDay } >= 6
        if (consecutiveWorkout) {
            warnings += ScheduleConflictWarning("INFO", "حاول تضيف يوم أو يومين راحة بين أيام التمرين للاستشفاء.")
        }
        if (warnings.isEmpty()) {
            warnings += ScheduleConflictWarning("INFO", "جدولك متوازن وجاهز! مفيش أي تعارضات ظاهرة.")
        }
        return warnings
    }
}
