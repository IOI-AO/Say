package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TaskTier(val order: Int, val arabicTitle: String, val englishTitle: String, val weight: Float) {
    CRITICAL(1, "الضروري", "Critical", 3.0f),
    IMPORTANT(2, "المهم", "Important", 2.0f),
    OPTIONAL(3, "الإضافي", "Optional", 1.0f)
}

enum class TaskCompletionState(val arabicLabel: String, val englishLabel: String) {
    PENDING("قيد التنفيذ", "Pending"),
    COMPLETED("مكتمل", "Completed"),
    MISSED("فائت", "Missed"),
    EXEMPT("معفى / إرهاق", "Exempt / Fatigued")
}

enum class FailureReason(val arabicLabel: String, val englishLabel: String) {
    NONE("إنجاز مكتمل", "Completed Smoothly"),
    TIME_PRESSURE("ضغط الوقت", "Time Pressure"),
    FATIGUE("إرهاق بدني", "Fatigue"),
    DISTRACTION("تشتّت انتباه", "Distraction"),
    OVERSIZED_TASK("مهمة ضخمة غير مقسّمة", "Oversized Task"),
    SCHEDULE_CONFLICT("تعارض جدول", "Schedule Conflict"),
    OTHER("سبب آخر", "Other")
}

enum class TemplateStatus {
    DRAFT,
    ACTIVE,
    ARCHIVED
}

enum class SymptomFlag(val labelEn: String, val labelAr: String) {
    NONE("Clear / Normal", "طبيعي"),
    DIZZINESS("Dizziness (Stop Lifting)", "دوخة (توقف)"),
    PAIN("Joint/Muscle Pain", "ألم مفاصل/عضلات"),
    FATIGUE("High Fatigue", "إرهاق شديد")
}

enum class FocusPrayerPolicy(val label: String) {
    PAUSE_FOCUS("إيقاف مؤقت للتركيز وقت الصلاة"),
    CONTINUE_BACKGROUND("استكمال العد في الخلفية")
}

data class QuranicVerse(
    val arabic: String,
    val english: String,
    val reference: String
)

object CuratedVerses {
    val verses = listOf(
        QuranicVerse(
            arabic = "وَأَن لَّيْسَ لِلْإِنسَانِ إِلَّا مَا سَعَىٰ • وَأَنَّ سَعْيَهُ سَوْفَ يُرَىٰ",
            english = "And that there is not for man except that for which he strives — and his effort is going to be seen.",
            reference = "سورة النجم • 39–40"
        ),
        QuranicVerse(
            arabic = "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا",
            english = "Allah does not charge a soul except within its capacity.",
            reference = "سورة البقرة • 286"
        ),
        QuranicVerse(
            arabic = "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا • إِنَّ مَعَ الْعُسْرِ يُسْرًا",
            english = "For indeed, with hardship comes ease. Indeed, with hardship comes ease.",
            reference = "سورة الشرح • 5–6"
        ),
        QuranicVerse(
            arabic = "وَالَّذِينَ جَاهَدُوا فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا",
            english = "And those who strive for Us — We will surely guide them to Our ways.",
            reference = "سورة العنكبوت • 69"
        ),
        QuranicVerse(
            arabic = "إِنَّ اللَّهَ لَا يُغَيِّرُ مَا بِقَوْمٍ حَتَّىٰ يُغَيِّرُوا مَا بِأَنفُسِهِمْ",
            english = "Indeed, Allah will not change the condition of a people until they change what is in themselves.",
            reference = "سورة الرعد • 11"
        )
    )
}

@Entity(tableName = "schedule_templates")
data class ScheduleTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val profileType: String, // STUDENT, REMOTE_PRO, SHIFT_WORKER, CUSTOM
    val version: Int = 1,
    val status: String = TemplateStatus.ACTIVE.name, // DRAFT | ACTIVE | ARCHIVED
    val createdAtUtc: String,
    val lockedUntilIso: String = ""
)

@Entity(tableName = "daily_tasks")
data class DailyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String, // date_local in active timezone
    val timezoneId: String = "Africa/Cairo",
    val updatedAtUtc: String = "",
    val title: String,
    val subtitle: String = "",
    val tier: String, // TaskTier.name
    val isCompleted: Boolean = false,
    val completionState: String = TaskCompletionState.PENDING.name, // PENDING | COMPLETED | MISSED | EXEMPT
    val reasonCode: String = "",
    val reasonNote: String = "",
    val isMandatoryCore: Boolean = false, // Locked template slot when active
    val subjectTag: String = "GENERAL", // FOCUS, PRAYER, HEALTH, ROUTINE, WORKOUT, WRAPUP, EVENT, GENERAL
    val linkedEventId: Long? = null,
    val targetMinutes: Int = 0,
    val sortOrder: Int = 0
) {
    val effectiveState: TaskCompletionState
        get() = TaskCompletionState.entries.firstOrNull { it.name == completionState }
            ?: if (isCompleted) TaskCompletionState.COMPLETED else TaskCompletionState.PENDING
}

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val title: String,
    val timeLabel: String,
    val startsAtUtc: String = "",
    val endsAtUtc: String = "",
    val category: String = "DEADLINE", // EXAM, MEDICAL, SPORTS, DEADLINE, GENERAL
    val notes: String = ""
)

@Entity(tableName = "gym_logs")
data class GymLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val exerciseName: String,
    val exerciseCanonicalId: String = "",
    val muscleGroup: String,
    val weightKg: Float,
    val sets: Int,
    val reps: Int,
    val feltDizzy: Boolean = false,
    val symptomFlag: String = SymptomFlag.NONE.name,
    val notes: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "sleep_logs")
data class SleepLogEntity(
    @PrimaryKey val dateIso: String,
    val bedTime24: String = "23:30",
    val wakeTime24: String = "07:00",
    val durationMinutes: Int = 450,
    val targetDurationMinutes: Int = 480,
    val targetWakeTime24: String = "07:00",
    val hydrationMl: Int = 0,
    val hydrationTargetMl: Int = 2500,
    val steps: Int = 0,
    val stepsTarget: Int = 8000,
    val retainerCleaned: Boolean = false,
    val medicationTaken: Boolean = false,
    val prepChecklistDone: Boolean = false
)

@Entity(tableName = "daily_reflections")
data class DailyReflectionEntity(
    @PrimaryKey val dateIso: String,
    val completedSummary: String,
    val missedSummary: String,
    val failureReason: String, // FailureReason.name
    val singleAdjustment: String,
    val pinnedToPlaybook: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val createdAtUtc: String = ""
)

@Entity(tableName = "weekly_template_tasks")
data class WeeklyTemplateTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dayOfWeek: Int, // 1=Mon .. 7=Sun
    val tier: String, // TaskTier.name
    val title: String,
    val subtitle: String,
    val subjectTag: String,
    val targetMinutes: Int = 0,
    val sortOrder: Int = 0
)

@Entity(tableName = "day_configs")
data class DayConfigEntity(
    @PrimaryKey val dayOfWeek: Int, // 1=Mon .. 7=Sun
    val labelEn: String,
    val labelAr: String,
    val isCommitmentDay: Boolean, // school/work/shift day
    val isWorkoutDay: Boolean,
    val targetWakeTime24: String,
    val scheduledBlockHint: String = ""
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val subject: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val blockedAttempts: Int,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val wasCompleted: Boolean
)

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val threadId: String = "default",
    val isUser: Boolean,
    val content: String,
    val isPlaceholderNotice: Boolean = false,
    val contextSnapshotHash: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class WalkMode(val labelAr: String, val labelEn: String, val strideMeters: Float) {
    WALK("مشي", "Walk", 0.76f),
    RUN("جري", "Run", 1.15f)
}

enum class WalkGoalType(val labelAr: String, val labelEn: String) {
    NONE("بدون هدف", "Open"),
    DISTANCE_KM("مسافة (كم)", "Distance (km)"),
    DURATION_MIN("وقت (دقيقة)", "Time (min)")
}

@Entity(tableName = "walk_sessions")
data class WalkSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val mode: String = WalkMode.WALK.name, // WALK | RUN
    val durationSeconds: Int,
    val steps: Int,
    val distanceKm: Float,
    val laps: Int = 0,
    val trackLapLengthMeters: Int = 400,
    val avgPaceSecPerKm: Int = 0,
    val caloriesKcal: Int = 0,
    val symptomFlag: String = SymptomFlag.NONE.name,
    val notes: String = "",
    val startedAtMs: Long,
    val endedAtMs: Long
) {
    val walkMode: WalkMode
        get() = WalkMode.entries.firstOrNull { it.name == mode } ?: WalkMode.WALK
}

@Entity(tableName = "study_plans")
data class StudyPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val startDateIso: String,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_plan_items")
data class StudyPlanItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planId: Long,
    val dayNumber: Int,
    val dateIso: String,
    val title: String,
    val details: String = "",
    val isCompleted: Boolean = false
)


