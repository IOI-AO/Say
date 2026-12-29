package com.example

import com.example.ai.PlaceholderAiRepository
import com.example.data.local.DailyTaskEntity
import com.example.data.local.FocusPrayerPolicy
import com.example.data.local.GymLogEntity
import com.example.data.local.TaskCompletionState
import com.example.data.local.TaskTier
import com.example.data.local.WalkMode
import com.example.domain.AnalyticsCalculator
import com.example.domain.ExerciseNormalizer
import com.example.domain.ScheduleCompiler
import com.example.domain.StarterProfile
import com.example.domain.WalkMetricsCalculator
import com.example.focus.FocusStateHolder
import com.example.focus.LockMode
import com.example.prayer.AsyutPrayerCalculator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SayCoreUnitTest {

    @Test
    fun `reward gating stays locked if any tier 1 item is incomplete`() {
        val tasks = listOf(
            DailyTaskEntity(id = 1, dateIso = "2026-12-19", title = "T1 A", tier = TaskTier.CRITICAL.name, completionState = TaskCompletionState.COMPLETED.name, isCompleted = true),
            DailyTaskEntity(id = 2, dateIso = "2026-12-19", title = "T1 B", tier = TaskTier.CRITICAL.name, completionState = TaskCompletionState.PENDING.name, isCompleted = false),
            DailyTaskEntity(id = 3, dateIso = "2026-12-19", title = "T2 A", tier = TaskTier.IMPORTANT.name, completionState = TaskCompletionState.COMPLETED.name, isCompleted = true)
        )
        val result = AnalyticsCalculator.computeDayMetrics(tasks)
        assertFalse(result.rewardUnlocked)
        assertEquals(0.5f, result.criticalCompletionRate, 0.01f)
    }

    @Test
    fun `weighted productivity score excludes exempt items on tier 2 and tier 3`() {
        val tasks = listOf(
            // Tier 1 (weight 3) completed = 3/3
            DailyTaskEntity(id = 1, dateIso = "2026-12-19", title = "T1", tier = TaskTier.CRITICAL.name, completionState = TaskCompletionState.COMPLETED.name, isCompleted = true),
            // Tier 2 (weight 2) exempt -> excluded from denominator & failure metrics
            DailyTaskEntity(id = 2, dateIso = "2026-12-19", title = "T2", tier = TaskTier.IMPORTANT.name, completionState = TaskCompletionState.EXEMPT.name),
            // Tier 3 (weight 1) completed = 1/1
            DailyTaskEntity(id = 3, dateIso = "2026-12-19", title = "T3", tier = TaskTier.OPTIONAL.name, completionState = TaskCompletionState.COMPLETED.name, isCompleted = true)
        )
        val result = AnalyticsCalculator.computeDayMetrics(tasks)
        assertTrue(result.rewardUnlocked)
        assertEquals(1, result.totalExempt)
        assertEquals(0, result.totalMissed)
        assertEquals(100, result.weightedProductivityPercent)
    }

    @Test
    fun `exercise normalizer groups english and arabic aliases`() {
        val m1 = ExerciseNormalizer.normalize("DB Bench")
        val m2 = ExerciseNormalizer.normalize("بنش دمبل")
        assertEquals("bench_press_db", m1.canonicalId)
        assertEquals("bench_press_db", m2.canonicalId)
        assertTrue(m1.confidence >= 0.8f)

        val unknown = ExerciseNormalizer.normalize("Bulgarian Split Isometric")
        assertTrue(unknown.confidence < 0.7f)
    }

    @Test
    fun `schedule compiler detects low sleep conflict and builds starter templates`() {
        val starter = ScheduleCompiler.buildFromStarter(StarterProfile.REMOTE_PRO)
        assertEquals(7, starter.dayConfigs.size)
        assertTrue(starter.templateTasks.isNotEmpty())

        val raw = ScheduleCompiler.compileFromRawText("Deep focus 180m\nStudy 240m\nWorkout 60m", targetSleepHours = 5.0f)
        assertTrue(raw.warnings.any { it.severity == "WARNING" && it.message.contains("Sleep") })
        assertTrue(raw.warnings.any { it.severity == "WARNING" && it.message.contains("6 hours") })
    }

    @Test
    fun `prayer lock preserves paused focus session and resumes cleanly`() {
        FocusStateHolder.startSession(LockMode.STUDY_FOCUS, "Deep Focus", 90, dndActivated = false)
        FocusStateHolder.startSession(
            LockMode.DHUHR_PRAYER,
            "Dhuhr Prayer",
            15,
            dndActivated = false,
            conflictPolicy = FocusPrayerPolicy.PAUSE_FOCUS
        )
        assertEquals(LockMode.DHUHR_PRAYER, FocusStateHolder.state.value.mode)
        assertEquals("Deep Focus", FocusStateHolder.state.value.pausedFocusSubject)

        val resumed = FocusStateHolder.stopOrResumeAfterPrayer()
        assertTrue(resumed)
        assertEquals(LockMode.STUDY_FOCUS, FocusStateHolder.state.value.mode)
        FocusStateHolder.stopSession()
    }

    @Test
    fun `multi-city prayer calculator detects cairo and london summer dst shifts`() {
        assertFalse(AsyutPrayerCalculator.calculate("2026-01-15", "cairo").isDstActive)
        assertTrue(AsyutPrayerCalculator.calculate("2026-07-15", "cairo").isDstActive)
        assertFalse(AsyutPrayerCalculator.calculate("2026-01-15", "london").isDstActive)
        assertTrue(AsyutPrayerCalculator.calculate("2026-07-15", "london").isDstActive)
        assertFalse(AsyutPrayerCalculator.calculate("2026-07-15", "riyadh").isDstActive)
    }

    @Test
    fun `placeholder ai repository reports canonical mapping and placeholder flag`() = runTest {
        val repo = PlaceholderAiRepository()
        val logs = listOf(
            GymLogEntity(id = 1, dateIso = "2026-12-17", exerciseName = "DB Bench", exerciseCanonicalId = "bench_press_db", muscleGroup = "Chest", weightKg = 20f, sets = 3, reps = 10, timestampMs = 1000L),
            GymLogEntity(id = 2, dateIso = "2026-12-19", exerciseName = "Dumbbell Bench Press", exerciseCanonicalId = "bench_press_db", muscleGroup = "Chest", weightKg = 22.5f, sets = 3, reps = 10, timestampMs = 2000L)
        )
        val result = repo.analyzeGymProgress("DB Bench", logs).getOrThrow()
        assertTrue(result.isPlaceholder)
        assertTrue(result.text.contains("+2.5 كجم"))
        assertTrue(result.text.contains("بنْش دمبل") || result.text.contains("bench_press_db") || result.text.contains("تطور"))
    }

    @Test
    fun `asyut is default first supported prayer city and returns arabic labels`() {
        val defaultCity = com.example.prayer.SupportedPrayerCities.all.first()
        assertEquals("asyut", defaultCity.id)
        assertEquals("أسيوط", defaultCity.nameAr)

        val schedule = AsyutPrayerCalculator.calculate(dateIso = "2026-12-20")
        assertTrue(schedule.cityLabel.contains("أسيوط"))
        assertTrue(schedule.sourceLabel.contains("تلقائي"))
    }

    @Test
    fun `smart arabic ai coach handles daily plan, prayer, walk-run, and empty schedule compiler`() = runTest {
        val repo = PlaceholderAiRepository()
        val prayer = AsyutPrayerCalculator.calculate("2026-12-20", "asyut")
        val snapshot = com.example.ai.UserAnalyticsSnapshot(
            todayWeightedPercent = 50,
            criticalCompleted = 1,
            criticalTotal = 2,
            exemptCountToday = 0,
            weeklyProductivityPercent = 72,
            previousWeekProductivityPercent = 65,
            totalFocusMinutesThisWeek = 180,
            gymLogs = emptyList(),
            recentReflections = emptyList(),
            sleepDurationLabel = "7 س 0 د",
            hydrationLabel = "1500 / 2500 مل",
            stepsLabel = "4000 / 8000",
            todayTasks = listOf(
                DailyTaskEntity(id = 1, dateIso = "2026-12-20", title = "مذاكرة", tier = TaskTier.CRITICAL.name, completionState = TaskCompletionState.PENDING.name, isCompleted = false)
            ),
            prayerSchedule = prayer,
            hydrationMl = 1500,
            hydrationTargetMl = 2500,
            steps = 4000,
            stepsTarget = 8000
        )

        val planReply = repo.askCompanion("أبدأ بإيه دلوقتي؟", snapshot).getOrThrow()
        assertTrue(planReply.text.contains("مذاكرة"))

        val prayerReply = repo.askCompanion("إمتى الأذان الجاي؟", snapshot).getOrThrow()
        assertTrue(prayerReply.text.contains("أسيوط"))

        val healthReply = repo.askCompanion("تحليل النوم والمياه والخطوات", snapshot).getOrThrow()
        assertTrue(healthReply.text.contains("1000") || healthReply.text.contains("4000"))

        val emptyCompile = ScheduleCompiler.compileFromRawText("")
        assertTrue(emptyCompile.templateTasks.isEmpty())
        assertTrue(emptyCompile.warnings.any { it.severity == "WARNING" })
    }

    @Test
    fun `walk metrics calculator computes stride, track laps, pace, calories, and elapsed formatting`() {
        val walkDist = WalkMetricsCalculator.distanceFromStepsKm(1000, WalkMode.WALK)
        assertEquals(0.76f, walkDist, 0.01f)

        val runDist = WalkMetricsCalculator.distanceFromStepsKm(1000, WalkMode.RUN)
        assertEquals(1.15f, runDist, 0.01f)

        val lapDist = WalkMetricsCalculator.distanceFromLapsKm(5, 400)
        assertEquals(2.0f, lapDist, 0.001f)

        val combined = WalkMetricsCalculator.computeDistanceKm(steps = 1000, laps = 5, lapLengthMeters = 400, mode = WalkMode.WALK)
        assertEquals(2.0f, combined, 0.001f)

        val pace = WalkMetricsCalculator.computePaceSecPerKm(durationSeconds = 600, distanceKm = 2.0f)
        assertEquals(300, pace)
        assertEquals("5:00", WalkMetricsCalculator.formatPace(pace))
        assertEquals("--:--", WalkMetricsCalculator.formatPace(0))

        val caloriesRun = WalkMetricsCalculator.computeCaloriesKcal(distanceKm = 5.0f, durationSeconds = 1800, mode = WalkMode.RUN)
        assertTrue(caloriesRun > 300)

        assertEquals("05:09", WalkMetricsCalculator.formatElapsed(309))
        assertEquals("1:02:05", WalkMetricsCalculator.formatElapsed(3725))
    }

    @Test
    fun `app update manager compares ci release tags and version codes accurately`() {
        assertEquals(6, com.example.update.AppUpdateManager.estimateVersionCodeFromTag("v2.0.5"))
        assertTrue(com.example.update.AppUpdateManager.isRemoteNewer("v2.0.5", installedVersionName = "2.0.3", installedVersionCode = 4))
        assertFalse(com.example.update.AppUpdateManager.isRemoteNewer("v2.0.3", installedVersionName = "2.0.3", installedVersionCode = 4))
        assertFalse(com.example.update.AppUpdateManager.isRemoteNewer("v2.0.2", installedVersionName = "2.0.3", installedVersionCode = 4))
        assertTrue(com.example.update.AppUpdateManager.isRemoteNewer("v2.0.10", installedVersionName = "2.0.9", installedVersionCode = 10))
    }

    @Test
    fun `prayer times format in 12 hour arabic notation`() {
        assertEquals("12:15 ص", com.example.util.DateUtils.formatTime12h(0, 15))
        assertEquals("5:12 ص", com.example.util.DateUtils.formatTime12h("05:12"))
        assertEquals("12:04 م", com.example.util.DateUtils.formatTime12h("12:04"))
        assertEquals("3:18 م", com.example.util.DateUtils.formatTime12h("15:18"))

        val schedule = AsyutPrayerCalculator.calculate("2026-12-20", "asyut")
        val fajr = schedule.prayers.first { it.nameEn == "Fajr" }
        val isha = schedule.prayers.first { it.nameEn == "Isha" }
        assertTrue(fajr.time12.endsWith(" ص"))
        assertTrue(isha.time12.endsWith(" م"))
    }

    @Test
    fun `study plan parser extracts ordered days and details`() {
        val raw = """
            اليوم 1: مراجعة الدرس الأول | قراءة وحل
            يوم 2 - حل أسئلة الفصل
            3) ملخص عام
            - اختبار قصير
            مراجعة نهائية
        """.trimIndent()
        val parsed = com.example.domain.StudyPlanParser.parseLinesToDays(raw)
        assertEquals(5, parsed.size)
        assertEquals(1, parsed[0].dayNumber)
        assertEquals("مراجعة الدرس الأول", parsed[0].title)
        assertEquals("قراءة وحل", parsed[0].details)
        assertEquals(2, parsed[1].dayNumber)
        assertEquals("حل أسئلة الفصل", parsed[1].title)
        assertEquals(3, parsed[2].dayNumber)
        assertEquals(4, parsed[3].dayNumber)
        assertEquals(5, parsed[4].dayNumber)
    }

    @Test
    fun `ai companion parses single task, multi-day plan, and replies with 12h prayers`() = runTest {
        val repo = PlaceholderAiRepository()
        val prayer = AsyutPrayerCalculator.calculate("2026-12-20", "asyut")
        val snapshot = com.example.ai.UserAnalyticsSnapshot(
            todayWeightedPercent = 50,
            criticalCompleted = 0,
            criticalTotal = 0,
            exemptCountToday = 0,
            weeklyProductivityPercent = 60,
            previousWeekProductivityPercent = 55,
            totalFocusMinutesThisWeek = 60,
            gymLogs = emptyList(),
            recentReflections = emptyList(),
            sleepDurationLabel = "7 س 0 د",
            hydrationLabel = "1000 / 2500 مل",
            stepsLabel = "2000 / 8000",
            todayTasks = emptyList(),
            prayerSchedule = prayer
        )

        val addTaskReply = repo.askCompanion("ضيف مهمة قراءة فصل 30 دقيقة في الضروري", snapshot).getOrThrow()
        val taskAction = addTaskReply.action as com.example.ai.AiAction.AddDailyTask
        assertEquals(TaskTier.CRITICAL, taskAction.tier)
        assertEquals(30, taskAction.targetMinutes)
        assertTrue(taskAction.title.contains("قراءة فصل"))

        val planPrompt = """
            ضيف خطة مراجعة الأسبوع
            اليوم 1: مراجعة الفصل الأول
            اليوم 2: مراجعة الفصل الثاني
            اليوم 3: حل امتحان شامل
        """.trimIndent()
        val addPlanReply = repo.askCompanion(planPrompt, snapshot).getOrThrow()
        val planAction = addPlanReply.action as com.example.ai.AiAction.AddMultiDayPlan
        assertEquals(3, planAction.days.size)

        val prayerReply = repo.askCompanion("مواقيت الصلاة النهارده", snapshot).getOrThrow()
        assertTrue(prayerReply.text.contains("ص") && prayerReply.text.contains("م"))
    }
}
