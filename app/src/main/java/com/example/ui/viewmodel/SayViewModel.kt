package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SayApplication
import com.example.ai.AiAction
import com.example.ai.AiInsightResponse
import com.example.ai.UserAnalyticsSnapshot
import com.example.data.local.AiMessageEntity
import com.example.data.local.CalendarEventEntity
import com.example.data.local.CuratedVerses
import com.example.data.local.DailyReflectionEntity
import com.example.data.local.DailyTaskEntity
import com.example.data.local.DayConfigEntity
import com.example.data.local.FailureReason
import com.example.data.local.FocusPrayerPolicy
import com.example.data.local.FocusSessionEntity
import com.example.data.local.GymLogEntity
import com.example.data.local.QuranicVerse
import com.example.data.local.SaySettingsState
import com.example.data.local.ScheduleTemplateEntity
import com.example.data.local.SleepLogEntity
import com.example.data.local.StudyPlanEntity
import com.example.data.local.StudyPlanItemEntity
import com.example.data.local.SymptomFlag
import com.example.data.local.TaskCompletionState
import com.example.data.local.TaskTier
import com.example.data.local.WalkGoalType
import com.example.data.local.WalkMode
import com.example.data.local.WalkSessionEntity
import com.example.data.local.WeeklyTemplateTaskEntity
import com.example.data.repository.DailyOverviewStats
import com.example.domain.AnalyticsCalculator
import com.example.domain.CompiledScheduleBlueprint
import com.example.domain.ScheduleCompiler
import com.example.domain.StarterProfile
import com.example.domain.StudyPlanParser
import com.example.domain.WalkMetricsCalculator
import com.example.focus.FocusBlockerService
import com.example.focus.FocusRuntimeState
import com.example.focus.FocusStateHolder
import com.example.focus.LockMode
import com.example.notifications.SayNotificationScheduler
import com.example.prayer.AsyutPrayerCalculator
import com.example.prayer.DailyPrayerSchedule
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateUiState
import com.example.util.DateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class TodayPlanItemUi(
    val item: StudyPlanItemEntity,
    val planTitle: String,
    val totalDays: Int
)

data class DashboardUiState(
    val selectedDateIso: String = DateUtils.todayIso(),
    val dayLabelEn: String = "",
    val dayLabelAr: String = "",
    val isWorkoutDay: Boolean = false,
    val isCommitmentDay: Boolean = false,
    val verse: QuranicVerse = CuratedVerses.verses.first(),
    val criticalTasks: List<DailyTaskEntity> = emptyList(),
    val importantTasks: List<DailyTaskEntity> = emptyList(),
    val optionalTasks: List<DailyTaskEntity> = emptyList(),
    val todayPlanItems: List<TodayPlanItemUi> = emptyList(),
    val criticalDone: Int = 0,
    val criticalTotal: Int = 0,
    val exemptCount: Int = 0,
    val weightedPercent: Int = 0,
    val isRewardUnlocked: Boolean = false,
    val remainingCriticalBlockers: List<String> = emptyList(),
    val sleepLog: SleepLogEntity? = null,
    val reflection: DailyReflectionEntity? = null,
    val prayerSchedule: DailyPrayerSchedule = AsyutPrayerCalculator.calculate(cityId = "asyut"),
    val activeTemplate: ScheduleTemplateEntity? = null
)

data class WalkSessionRuntimeState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val mode: WalkMode = WalkMode.WALK,
    val elapsedSeconds: Int = 0,
    val steps: Int = 0,
    val laps: Int = 0,
    val trackLapLengthMeters: Int = WalkMetricsCalculator.STANDARD_TRACK_LAP_METERS,
    val goalType: WalkGoalType = WalkGoalType.NONE,
    val goalValue: Float = 3f,
    val symptomFlag: SymptomFlag = SymptomFlag.NONE,
    val startedAtMs: Long = 0L,
    val savedBannerMessage: String? = null
) {
    val distanceKm: Float
        get() = WalkMetricsCalculator.computeDistanceKm(steps, laps, trackLapLengthMeters, mode)

    val paceSecPerKm: Int
        get() = WalkMetricsCalculator.computePaceSecPerKm(elapsedSeconds, distanceKm)

    val caloriesKcal: Int
        get() = WalkMetricsCalculator.computeCaloriesKcal(distanceKm, elapsedSeconds, mode)

    val goalProgress: Float
        get() = when (goalType) {
            WalkGoalType.NONE -> 0f
            WalkGoalType.DISTANCE_KM -> if (goalValue > 0f) (distanceKm / goalValue).coerceIn(0f, 1f) else 0f
            WalkGoalType.DURATION_MIN -> if (goalValue > 0f) ((elapsedSeconds / 60f) / goalValue).coerceIn(0f, 1f) else 0f
        }

    val isGoalReached: Boolean
        get() = goalType != WalkGoalType.NONE && goalProgress >= 1f
}

class SayViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SayApplication
    private val repo = app.repository
    private val prefs = app.preferences
    private val aiRepo = app.aiRepository

    private val _selectedDateIso = MutableStateFlow(DateUtils.todayIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    private val _verseOffset = MutableStateFlow(0)
    private val _prayerSchedule = MutableStateFlow(AsyutPrayerCalculator.calculate(cityId = "asyut"))
    private var lastSyncedPrayerDate: String = DateUtils.todayIso()

    private val _calendarMonth = MutableStateFlow(
        Calendar.getInstance(DateUtils.cairoTimeZone).let {
            it.get(Calendar.YEAR) to it.get(Calendar.MONTH)
        }
    )
    val calendarMonth: StateFlow<Pair<Int, Int>> = _calendarMonth.asStateFlow()

    private val _selectedGymExercise = MutableStateFlow<String?>(null)
    val selectedGymExercise: StateFlow<String?> = _selectedGymExercise.asStateFlow()

    private val _gymAiInsight = MutableStateFlow<AiInsightResponse?>(null)
    val gymAiInsight: StateFlow<AiInsightResponse?> = _gymAiInsight.asStateFlow()

    private val _gymAiLoading = MutableStateFlow(false)
    val gymAiLoading: StateFlow<Boolean> = _gymAiLoading.asStateFlow()

    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

    private val _compilerPreview = MutableStateFlow<CompiledScheduleBlueprint?>(null)
    val compilerPreview: StateFlow<CompiledScheduleBlueprint?> = _compilerPreview.asStateFlow()

    private val _showOnboardingSheet = MutableStateFlow(false)
    val showOnboardingSheet: StateFlow<Boolean> = _showOnboardingSheet.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    val settings: StateFlow<SaySettingsState> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SaySettingsState())

    val focusState: StateFlow<FocusRuntimeState> = FocusStateHolder.state

    val allGymLogs: StateFlow<List<GymLogEntity>> = repo.observeAllGymLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allWalkSessions: StateFlow<List<WalkSessionEntity>> = repo.observeAllWalkSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyPlans: StateFlow<List<StudyPlanEntity>> = repo.observeAllStudyPlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyPlanItems: StateFlow<List<StudyPlanItemEntity>> = repo.observeAllStudyPlanItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _walkState = MutableStateFlow(WalkSessionRuntimeState())
    val walkState: StateFlow<WalkSessionRuntimeState> = _walkState.asStateFlow()
    private var walkTimerJob: Job? = null

    val allEvents: StateFlow<List<CalendarEventEntity>> = repo.observeAllEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReflections: StateFlow<List<DailyReflectionEntity>> = repo.observeAllReflections()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSleepLogs: StateFlow<List<SleepLogEntity>> = repo.observeRecentSleepLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentFocusSessions: StateFlow<List<FocusSessionEntity>> = repo.observeRecentFocusSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dayConfigs: StateFlow<List<DayConfigEntity>> = repo.observeAllDayConfigs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTemplateTasks: StateFlow<List<WeeklyTemplateTaskEntity>> = repo.observeAllTemplateTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<AiMessageEntity>> = repo.observeAiMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTemplate: StateFlow<ScheduleTemplateEntity?> = repo.observeActiveTemplate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val monthStats: StateFlow<Map<String, DailyOverviewStats>> = _calendarMonth
        .flatMapLatest { (year, month) ->
            repo.observeDateRangeStats(DateUtils.monthDates(year, month))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val last14DaysStats: StateFlow<List<DailyOverviewStats>> =
        repo.observeDateRangeStats(DateUtils.lastNDates(14))
            .combine(_selectedDateIso) { map, _ ->
                DateUtils.lastNDates(14).mapNotNull { map[it] }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val dashboardState: StateFlow<DashboardUiState> = _selectedDateIso
        .flatMapLatest { dateIso ->
            combine(
                repo.observeTasksForDate(dateIso),
                repo.observeSleepLog(dateIso),
                repo.observeReflectionForDate(dateIso),
                combine(repo.observeAllDayConfigs(), repo.observeActiveTemplate()) { c, t -> c to t },
                combine(
                    _verseOffset,
                    _prayerSchedule,
                    combine(repo.observeAllStudyPlans(), repo.observeAllStudyPlanItems()) { p, i -> p to i }
                ) { v, p, plansPair -> Triple(v, p, plansPair) }
            ) { tasks, sleepLog, reflection, (configs, template), (verseOffset, prayer, plansPair) ->
                val (plans, allPlanItems) = plansPair
                val isoDow = DateUtils.isoDayOfWeek(dateIso)
                val config = configs.firstOrNull { it.dayOfWeek == isoDow }
                val critical = tasks.filter { it.tier == TaskTier.CRITICAL.name }
                val important = tasks.filter { it.tier == TaskTier.IMPORTANT.name }
                val optional = tasks.filter { it.tier == TaskTier.OPTIONAL.name }

                val planMap = plans.associateBy { it.id }
                val countByPlan = allPlanItems.groupingBy { it.planId }.eachCount()
                val todayPlanUi = allPlanItems
                    .filter { it.dateIso == dateIso }
                    .mapNotNull { item ->
                        val plan = planMap[item.planId] ?: return@mapNotNull null
                        TodayPlanItemUi(
                            item = item,
                            planTitle = plan.title,
                            totalDays = countByPlan[plan.id] ?: 1
                        )
                    }

                val metrics = AnalyticsCalculator.computeDayMetrics(tasks)
                val blockers = critical
                    .filter { it.effectiveState != TaskCompletionState.COMPLETED }
                    .map { it.title }
                val verseIdx = (DateUtils.dayIndexInYear(dateIso) + verseOffset) % CuratedVerses.verses.size

                DashboardUiState(
                    selectedDateIso = dateIso,
                    dayLabelEn = config?.labelEn ?: DateUtils.displayDateHeader(dateIso),
                    dayLabelAr = config?.labelAr ?: "",
                    isWorkoutDay = config?.isWorkoutDay ?: DateUtils.isGymDay(dateIso),
                    isCommitmentDay = config?.isCommitmentDay ?: DateUtils.isSchoolDay(dateIso),
                    verse = CuratedVerses.verses[verseIdx],
                    criticalTasks = critical,
                    importantTasks = important,
                    optionalTasks = optional,
                    todayPlanItems = todayPlanUi,
                    criticalDone = metrics.criticalCompleted,
                    criticalTotal = metrics.criticalTotal,
                    exemptCount = metrics.totalExempt,
                    weightedPercent = metrics.weightedProductivityPercent,
                    isRewardUnlocked = metrics.rewardUnlocked,
                    remainingCriticalBlockers = blockers,
                    sleepLog = sleepLog,
                    reflection = reflection,
                    prayerSchedule = prayer,
                    activeTemplate = template
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    init {
        selectDate(DateUtils.todayIso())
        viewModelScope.launch {
            val cfg = prefs.settingsFlow.first()
            syncPrayerTimesInternal(cfg.selectedCityId, cfg.notificationsEnabled)
            if (repo.observeAiMessages().first().isEmpty()) {
                repo.saveAiMessage(
                    AiMessageEntity(
                        isUser = false,
                        content = "أهلاً بيك في سَعْي! أنا مساعدك الذكي وبقدر أساعدك بطريقتين:\n• تحليل يومك، مواقيت أذان أسيوط (نظام 12 ساعة)، التركيز، المشي والجري، والتمارين.\n• تنفيذ أوامرك مباشرة: قولي مثلاً «ضيف مهمة ... في الضروري» أو ابعتلي خطة مراجعة متعددة الأيام (سطر لكل يوم) وأنا أضيفها فوراً في قسم الخطط!",
                        isPlaceholderNotice = true
                    )
                )
            }
        }
        // Automatic silent update check against GitHub Releases
        checkForUpdates(manual = false)
        // Automatic background refresh every 30 minutes & on midnight rollover while app is open
        viewModelScope.launch {
            while (true) {
                delay(30L * 60L * 1000L)
                val cfg = prefs.settingsFlow.first()
                syncPrayerTimesInternal(cfg.selectedCityId, cfg.notificationsEnabled)
            }
        }
    }

    private suspend fun syncPrayerTimesInternal(cityId: String, notificationsEnabled: Boolean) {
        val today = DateUtils.todayIso()
        _prayerSchedule.value = app.prayerRepository.getTodaySchedule(dateIso = today, cityId = cityId)
        lastSyncedPrayerDate = today
        SayNotificationScheduler.scheduleAll(app, notificationsEnabled, cityId)
    }

    // Onboarding & Controlled Rebuild Lifecycle
    fun openOnboarding() {
        _compilerPreview.value = null
        _showOnboardingSheet.value = true
    }

    fun dismissOnboarding() {
        _showOnboardingSheet.value = false
        viewModelScope.launch { prefs.setOnboardingCompleted(true) }
    }

    fun previewStarterProfile(profile: StarterProfile) {
        _compilerPreview.value = ScheduleCompiler.buildFromStarter(profile)
    }

    fun previewImportedText(rawText: String, sleepHours: Float) {
        _compilerPreview.value = ScheduleCompiler.compileFromRawText(rawText, sleepHours)
    }

    fun publishPreviewBlueprint() {
        val blueprint = _compilerPreview.value ?: return
        viewModelScope.launch {
            repo.applyBlueprint(blueprint, rebuildToday = true)
            prefs.setOnboardingCompleted(true)
            _compilerPreview.value = null
            _showOnboardingSheet.value = false
        }
    }

    fun selectDate(dateIso: String) {
        _selectedDateIso.value = dateIso
        viewModelScope.launch { repo.ensureInitializedAndMaterializeDate(dateIso) }
    }

    fun shiftSelectedDate(deltaDays: Int) = selectDate(DateUtils.shiftDate(_selectedDateIso.value, deltaDays))

    fun cycleVerse() = _verseOffset.update { it + 1 }

    fun syncPrayerTimes(cityIdOverride: String? = null) {
        viewModelScope.launch {
            val cfg = prefs.settingsFlow.first()
            val cityId = cityIdOverride ?: cfg.selectedCityId
            syncPrayerTimesInternal(cityId, cfg.notificationsEnabled)
        }
    }

    fun autoRefreshPrayersIfNeeded() {
        viewModelScope.launch {
            val cfg = prefs.settingsFlow.first()
            val today = DateUtils.todayIso()
            if (today != lastSyncedPrayerDate || _prayerSchedule.value.sourceLabel.contains("فلكي")) {
                syncPrayerTimesInternal(cfg.selectedCityId, cfg.notificationsEnabled)
            } else {
                // Keep synced silently even on resume so times stay fresh
                syncPrayerTimesInternal(cfg.selectedCityId, cfg.notificationsEnabled)
            }
        }
    }

    fun selectCity(context: Context, cityId: String) {
        viewModelScope.launch {
            prefs.setSelectedCityId(cityId)
            val enabled = prefs.settingsFlow.first().notificationsEnabled
            syncPrayerTimesInternal(cityId, enabled)
        }
    }

    // Task State Machine (Tier 1 Binary / Tier 2 & 3 Tri-State)
    fun toggleTask(task: DailyTaskEntity) {
        viewModelScope.launch { repo.toggleTaskCompletion(task) }
    }

    fun markTaskMissed(task: DailyTaskEntity, reason: FailureReason, note: String) {
        viewModelScope.launch {
            repo.setTaskState(task, TaskCompletionState.MISSED, reason.name, note)
        }
    }

    fun markTaskExempt(task: DailyTaskEntity) {
        viewModelScope.launch {
            repo.setTaskState(task, TaskCompletionState.EXEMPT)
        }
    }

    fun addTask(title: String, subtitle: String, tier: TaskTier) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repo.addCustomTask(_selectedDateIso.value, title, subtitle, tier)
        }
    }

    fun deleteTask(task: DailyTaskEntity) {
        viewModelScope.launch { repo.deleteTaskIfAllowed(task) }
    }

    // Health, Hydration & Steps
    fun addHydration(deltaMl: Int) {
        viewModelScope.launch {
            val target = prefs.settingsFlow.first().hydrationTargetMl
            repo.addHydrationMl(_selectedDateIso.value, deltaMl, target)
        }
    }

    fun updateSteps(steps: Int) {
        viewModelScope.launch {
            val target = prefs.settingsFlow.first().stepsTarget
            repo.updateSteps(_selectedDateIso.value, steps, target)
        }
    }

    fun saveSleepAndNightRoutine(
        bedTime24: String,
        wakeTime24: String,
        retainerCleaned: Boolean,
        medicationTaken: Boolean,
        prepDone: Boolean
    ) {
        val dateIso = _selectedDateIso.value
        val existing = dashboardState.value.sleepLog
        val duration = DateUtils.computeSleepDurationMinutes(bedTime24, wakeTime24)
        viewModelScope.launch {
            val cfg = prefs.settingsFlow.first()
            repo.saveSleepAndRoutine(
                SleepLogEntity(
                    dateIso = dateIso,
                    bedTime24 = bedTime24,
                    wakeTime24 = wakeTime24,
                    durationMinutes = duration,
                    targetDurationMinutes = existing?.targetDurationMinutes ?: 480,
                    targetWakeTime24 = existing?.targetWakeTime24 ?: "07:00",
                    hydrationMl = existing?.hydrationMl ?: 0,
                    hydrationTargetMl = cfg.hydrationTargetMl,
                    steps = existing?.steps ?: 0,
                    stepsTarget = cfg.stepsTarget,
                    retainerCleaned = retainerCleaned,
                    medicationTaken = medicationTaken,
                    prepChecklistDone = prepDone
                )
            )
        }
    }

    fun saveDailyReflection(
        completedSummary: String,
        missedSummary: String,
        failureReason: FailureReason,
        singleAdjustment: String
    ) {
        val dateIso = _selectedDateIso.value
        viewModelScope.launch {
            repo.saveReflection(
                DailyReflectionEntity(
                    dateIso = dateIso,
                    completedSummary = completedSummary.trim(),
                    missedSummary = missedSummary.trim(),
                    failureReason = failureReason.name,
                    singleAdjustment = singleAdjustment.trim(),
                    pinnedToPlaybook = singleAdjustment.isNotBlank()
                )
            )
        }
    }

    fun togglePlaybookPinned(dateIso: String, pinned: Boolean) {
        viewModelScope.launch { repo.togglePlaybookPinned(dateIso, pinned) }
    }

    // Calendar & One-Time Events
    fun changeCalendarMonth(deltaMonths: Int) {
        _calendarMonth.update { (year, month) ->
            val cal = Calendar.getInstance(DateUtils.cairoTimeZone).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, deltaMonths)
            }
            cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
        }
    }

    fun addCalendarEvent(dateIso: String, title: String, timeLabel: String, category: String, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repo.ensureInitializedAndMaterializeDate(dateIso)
            repo.addCalendarEvent(dateIso, title, timeLabel, category, notes)
        }
    }

    fun deleteCalendarEvent(eventId: Long) {
        viewModelScope.launch { repo.deleteCalendarEventPreserveHistory(eventId) }
    }

    // Workouts & Canonical Exercise Normalization
    fun logGymSet(
        exerciseName: String,
        muscleGroup: String,
        weightKg: Float,
        sets: Int,
        reps: Int,
        symptomFlag: SymptomFlag,
        notes: String
    ) {
        if (exerciseName.isBlank()) return
        viewModelScope.launch {
            repo.addGymLog(DateUtils.todayIso(), exerciseName, muscleGroup, weightKg, sets, reps, symptomFlag, notes)
            _selectedGymExercise.value = exerciseName.trim()
            analyzeGymExercise(exerciseName.trim())
        }
    }

    fun deleteGymLog(id: Long) {
        viewModelScope.launch { repo.deleteGymLog(id) }
    }

    fun selectGymExercise(name: String) {
        _selectedGymExercise.value = name
        analyzeGymExercise(name)
    }

    fun analyzeGymExercise(exerciseName: String? = _selectedGymExercise.value) {
        viewModelScope.launch {
            _gymAiLoading.value = true
            _gymAiInsight.value = aiRepo.analyzeGymProgress(exerciseName, allGymLogs.value).getOrNull()
            _gymAiLoading.value = false
        }
    }

    // Standalone Walk & Run Live Workout Tracker
    fun selectWalkMode(mode: WalkMode) {
        _walkState.update { it.copy(mode = mode, savedBannerMessage = null) }
    }

    fun selectTrackLapLength(meters: Int) {
        _walkState.update { it.copy(trackLapLengthMeters = meters.coerceAtLeast(50)) }
    }

    fun selectWalkGoal(goalType: WalkGoalType, goalValue: Float) {
        _walkState.update { it.copy(goalType = goalType, goalValue = goalValue.coerceAtLeast(0.5f)) }
    }

    fun clearWalkSavedBanner() {
        _walkState.update { it.copy(savedBannerMessage = null) }
    }

    fun startWalkSession() {
        val current = _walkState.value
        if (current.isActive && !current.isPaused) return
        val startMs = if (current.isActive) current.startedAtMs else System.currentTimeMillis()
        _walkState.update {
            it.copy(
                isActive = true,
                isPaused = false,
                elapsedSeconds = if (it.isActive) it.elapsedSeconds else 0,
                steps = if (it.isActive) it.steps else 0,
                laps = if (it.isActive) it.laps else 0,
                symptomFlag = if (it.isActive) it.symptomFlag else SymptomFlag.NONE,
                startedAtMs = startMs,
                savedBannerMessage = null
            )
        }
        startWalkTicker()
    }

    fun pauseOrResumeWalk() {
        val current = _walkState.value
        if (!current.isActive) return
        val nextPaused = !current.isPaused
        _walkState.update { it.copy(isPaused = nextPaused) }
        if (nextPaused) {
            walkTimerJob?.cancel()
            walkTimerJob = null
        } else {
            startWalkTicker()
        }
    }

    private fun startWalkTicker() {
        walkTimerJob?.cancel()
        walkTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val st = _walkState.value
                if (!st.isActive || st.isPaused) break
                _walkState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    fun incrementWalkLap() {
        _walkState.update { current ->
            val estimatedLapSteps = WalkMetricsCalculator.estimateStepsFromLap(
                current.trackLapLengthMeters,
                current.mode
            )
            // Keep lap step estimates helpful when hardware sensor isn't advancing
            val newSteps = if (current.steps < (current.laps + 1) * (estimatedLapSteps * 0.6f).toInt()) {
                current.steps + estimatedLapSteps
            } else {
                current.steps
            }
            current.copy(
                laps = current.laps + 1,
                steps = newSteps,
                savedBannerMessage = null
            )
        }
    }

    fun addWalkSteps(delta: Int) {
        if (delta <= 0) return
        _walkState.update { it.copy(steps = (it.steps + delta).coerceAtLeast(0), savedBannerMessage = null) }
    }

    fun updateWalkSymptom(flag: SymptomFlag) {
        _walkState.update { it.copy(symptomFlag = flag) }
    }

    fun finishAndSaveWalkSession(notes: String) {
        val st = _walkState.value
        walkTimerJob?.cancel()
        walkTimerJob = null
        if (!st.isActive && st.elapsedSeconds == 0 && st.steps == 0 && st.laps == 0) return

        val now = System.currentTimeMillis()
        val distanceKm = st.distanceKm
        val paceSec = st.paceSecPerKm
        val calories = st.caloriesKcal
        val modeLabel = st.mode.labelAr
        val formattedDist = WalkMetricsCalculator.formatDistanceKm(distanceKm)
        val session = WalkSessionEntity(
            dateIso = DateUtils.todayIso(),
            mode = st.mode.name,
            durationSeconds = st.elapsedSeconds.coerceAtLeast(1),
            steps = st.steps,
            distanceKm = distanceKm,
            laps = st.laps,
            trackLapLengthMeters = st.trackLapLengthMeters,
            avgPaceSecPerKm = paceSec,
            caloriesKcal = calories,
            symptomFlag = st.symptomFlag.name,
            notes = notes.trim(),
            startedAtMs = if (st.startedAtMs > 0L) st.startedAtMs else now,
            endedAtMs = now
        )
        viewModelScope.launch {
            val targetSteps = prefs.settingsFlow.first().stepsTarget
            repo.saveWalkSessionAndSyncSteps(session, targetSteps)
            _walkState.value = WalkSessionRuntimeState(
                mode = st.mode,
                trackLapLengthMeters = st.trackLapLengthMeters,
                goalType = st.goalType,
                goalValue = st.goalValue,
                savedBannerMessage = "تم حفظ تمرين الـ$modeLabel ($formattedDist كم • ${st.steps} خطوة) وإضافته لخطوات اليوم!"
            )
        }
    }

    fun discardWalkSession() {
        walkTimerJob?.cancel()
        walkTimerJob = null
        _walkState.update {
            WalkSessionRuntimeState(
                mode = it.mode,
                trackLapLengthMeters = it.trackLapLengthMeters,
                goalType = it.goalType,
                goalValue = it.goalValue
            )
        }
    }

    fun deleteWalkSession(id: Long) {
        viewModelScope.launch { repo.deleteWalkSession(id) }
    }

    // Built-in AI Analytics Companion (Persisted Thread)
    fun askAiCompanion(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            val dash = dashboardState.value
            val hash = "${dash.selectedDateIso}_${dash.weightedPercent}_${dash.criticalDone}".hashCode().toString()
            repo.saveAiMessage(AiMessageEntity(isUser = true, content = prompt.trim(), contextSnapshotHash = hash))
            _chatLoading.value = true

            val stats = last14DaysStats.value
            val cur = stats.takeLast(7)
            val prev = stats.dropLast(7)
            val curAvg = if (cur.isNotEmpty()) cur.map { it.productivityPercent }.average().toInt() else dash.weightedPercent
            val prevAvg = if (prev.isNotEmpty()) prev.map { it.productivityPercent }.average().toInt() else curAvg
            val sleepLabel = dash.sleepLog?.let { DateUtils.formatDurationHoursMins(it.durationMinutes) } ?: "غير مسجل"
            val cfg = settings.value
            val hydrationMl = dash.sleepLog?.hydrationMl ?: 0
            val steps = dash.sleepLog?.steps ?: 0
            val hydrationLabel = "$hydrationMl/${cfg.hydrationTargetMl} مل"
            val stepsLabel = "$steps/${cfg.stepsTarget} خطوة"
            val allTodayTasks = dash.criticalTasks + dash.importantTasks + dash.optionalTasks
            val daysWithTasks = cur.filter { it.totalTasks > 0 }
            val bestDay = daysWithTasks.maxByOrNull { it.productivityPercent }
                ?.let { "${DateUtils.displayDateHeader(it.dateIso)} (${it.productivityPercent}%)" }
            val weakestDay = daysWithTasks.minByOrNull { it.productivityPercent }
                ?.takeIf { daysWithTasks.size >= 2 }
                ?.let { "${DateUtils.displayDateHeader(it.dateIso)} (${it.productivityPercent}%)" }

            val snapshot = UserAnalyticsSnapshot(
                todayWeightedPercent = dash.weightedPercent,
                criticalCompleted = dash.criticalDone,
                criticalTotal = dash.criticalTotal,
                exemptCountToday = dash.exemptCount,
                weeklyProductivityPercent = curAvg,
                previousWeekProductivityPercent = prevAvg,
                totalFocusMinutesThisWeek = recentFocusSessions.value.sumOf { it.completedMinutes },
                gymLogs = allGymLogs.value,
                recentReflections = allReflections.value,
                sleepDurationLabel = sleepLabel,
                hydrationLabel = hydrationLabel,
                stepsLabel = stepsLabel,
                todayTasks = allTodayTasks,
                walkSessions = allWalkSessions.value,
                prayerSchedule = dash.prayerSchedule,
                sleepDurationMinutes = dash.sleepLog?.durationMinutes ?: 0,
                hydrationMl = hydrationMl,
                hydrationTargetMl = cfg.hydrationTargetMl,
                steps = steps,
                stepsTarget = cfg.stepsTarget,
                bestDaySummary = bestDay,
                weakestDaySummary = weakestDay
            )

            val res = aiRepo.askCompanion(prompt.trim(), snapshot)
            val reply = res.getOrElse {
                AiInsightResponse(text = "تعذر تحليل البيانات: ${it.localizedMessage ?: "خطأ غير معروف"}")
            }
            when (val action = reply.action) {
                is AiAction.AddDailyTask -> {
                    repo.addCustomTask(
                        dateIso = action.dateIso,
                        title = action.title,
                        subtitle = action.subtitle,
                        tier = action.tier,
                        subjectTag = if (action.targetMinutes >= 15) "FOCUS" else "GENERAL",
                        targetMinutes = action.targetMinutes
                    )
                }
                is AiAction.AddMultiDayPlan -> {
                    repo.createStudyPlan(
                        title = action.title,
                        startDateIso = action.startDateIso,
                        days = action.days
                    )
                }
                null -> Unit
            }
            repo.saveAiMessage(
                AiMessageEntity(
                    isUser = false,
                    content = reply.text,
                    isPlaceholderNotice = reply.isPlaceholder,
                    contextSnapshotHash = hash
                )
            )
            _chatLoading.value = false
        }
    }

    // Multi-Day Study & Revision Plans
    fun createStudyPlan(title: String, startDateIso: String, rawDaysText: String, notes: String = "") {
        val days = StudyPlanParser.parseLinesToDays(rawDaysText)
        if (title.isBlank() && days.isEmpty()) return
        viewModelScope.launch {
            repo.createStudyPlan(
                title = title.trim().ifBlank { "خطة مراجعة" },
                startDateIso = startDateIso.ifBlank { DateUtils.todayIso() },
                notes = notes.trim(),
                days = days
            )
        }
    }

    fun addStudyPlanDay(plan: StudyPlanEntity, dayNumber: Int, title: String, details: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            repo.addStudyPlanDayItem(plan, dayNumber, title, details)
        }
    }

    fun toggleStudyPlanItem(item: StudyPlanItemEntity) {
        viewModelScope.launch { repo.toggleStudyPlanItem(item) }
    }

    fun deleteStudyPlanItem(itemId: Long) {
        viewModelScope.launch { repo.deleteStudyPlanItem(itemId) }
    }

    fun deleteStudyPlan(planId: Long) {
        viewModelScope.launch { repo.deleteStudyPlan(planId) }
    }

    fun clearAiHistory() {
        viewModelScope.launch { repo.clearAiThread() }
    }

    // Focus & Prayer Lock
    fun startStudyFocus(context: Context, subject: String, minutes: Int) {
        FocusBlockerService.start(context, LockMode.STUDY_FOCUS, subject, minutes)
    }

    fun startDhuhrLockdown(context: Context) {
        val cfg = settings.value
        app.adhanPlayer.playAdhan(cfg.adhanAudioUri)
        FocusBlockerService.start(context, LockMode.DHUHR_PRAYER, "صلاة الظهر", cfg.prayerLockMinutes)
    }

    fun stopFocusOrLock(context: Context) {
        app.adhanPlayer.stop()
        FocusBlockerService.stop(context)
    }

    fun previewAdhan() = app.adhanPlayer.playAdhan(settings.value.adhanAudioUri)
    fun stopAdhan() = app.adhanPlayer.stop()

    // Settings, Rewards, Export & Wipe
    fun setDarkMode(enabled: Boolean) { viewModelScope.launch { prefs.setDarkMode(enabled) } }
    fun setPrayerLockMinutes(minutes: Int) { viewModelScope.launch { prefs.setPrayerLockMinutes(minutes) } }
    fun setFocusPrayerPolicy(policy: FocusPrayerPolicy) { viewModelScope.launch { prefs.setFocusPrayerPolicy(policy) } }
    fun setAdhanAudio(uri: String?, name: String) { viewModelScope.launch { prefs.setAdhanAudio(uri, name) } }
    fun addRewardOption(reward: String) { viewModelScope.launch { prefs.addRewardOption(reward) } }
    fun removeRewardOption(reward: String) { viewModelScope.launch { prefs.removeRewardOption(reward) } }
    fun toggleBlockedPackage(pkg: String) { viewModelScope.launch { prefs.toggleBlockedPackage(pkg) } }
    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotificationsEnabled(enabled)
            val cityId = prefs.settingsFlow.first().selectedCityId
            SayNotificationScheduler.scheduleAll(context, enabled, cityId)
        }
    }

    fun updateDayConfig(config: DayConfigEntity) { viewModelScope.launch { repo.updateDayConfig(config) } }
    fun addTemplateTask(dayOfWeek: Int, tier: TaskTier, title: String, subtitle: String, applyEveryDay: Boolean = false, targetMinutes: Int = 0) {
        if (title.isBlank()) return
        viewModelScope.launch {
            if (applyEveryDay) {
                repo.addTemplateTaskForAllDays(tier, title, subtitle, targetMinutes)
            } else {
                repo.addTemplateTask(
                    WeeklyTemplateTaskEntity(
                        dayOfWeek = dayOfWeek,
                        tier = tier.name,
                        title = title.trim(),
                        subtitle = subtitle.trim(),
                        subjectTag = if (targetMinutes >= 15) "FOCUS" else "GENERAL",
                        targetMinutes = targetMinutes,
                        sortOrder = if (tier == TaskTier.CRITICAL) 10 else if (tier == TaskTier.IMPORTANT) 20 else 30
                    )
                )
            }
            repo.syncTemplateToDate(_selectedDateIso.value)
        }
    }
    fun syncTemplateToToday() {
        viewModelScope.launch { repo.syncTemplateToDate(_selectedDateIso.value) }
    }
    fun deleteTemplateTask(id: Long) { viewModelScope.launch { repo.deleteTemplateTask(id) } }
    fun resetWeeklyTemplates() { viewModelScope.launch { repo.clearAllSchedulesForFreshStart() } }

    fun shareExportedJson(context: Context) {
        viewModelScope.launch {
            val json = repo.exportLocalDataJson()
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "نسخة احتياطية من تطبيق سَعْي")
                putExtra(Intent.EXTRA_TEXT, json)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "تصدير بيانات سَعْي (JSON)"))
        }
    }

    fun wipeAllLocalData(context: Context) {
        viewModelScope.launch {
            repo.wipeAllData()
            prefs.resetAllPreferences()
            selectDate(DateUtils.todayIso())
            syncPrayerTimesInternal("asyut", true)
        }
    }

    // In-App GitHub Releases Updater
    fun checkForUpdates(manual: Boolean = true) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        _updateState.update {
            it.copy(
                isChecking = true,
                errorMessage = null,
                statusMessage = if (manual) "جاري البحث عن تحديث جديد..." else it.statusMessage
            )
        }
        viewModelScope.launch {
            val result = AppUpdateManager.checkLatestRelease()
            result.onSuccess { release ->
                if (release != null) {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = release,
                            showDialog = true,
                            errorMessage = null,
                            statusMessage = "فيه تحديث جديد متاح: ${release.tagName}"
                        )
                    }
                } else {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = null,
                            errorMessage = null,
                            statusMessage = if (manual) "أنت على أحدث نسخة حالياً." else null
                        )
                    }
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isChecking = false,
                        errorMessage = if (manual) err.message else null,
                        statusMessage = null
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val current = _updateState.value
        val existingFile = current.downloadedApkFile
        if (existingFile != null && existingFile.exists()) {
            triggerApkInstallOrPermission(context, existingFile)
            return
        }
        val release = current.availableUpdate ?: return
        if (current.isDownloading) return

        _updateState.update {
            it.copy(
                isDownloading = true,
                downloadProgress = 0f,
                errorMessage = null,
                needsInstallPermission = false,
                statusMessage = "جاري تحميل التحديث ${release.tagName}..."
            )
        }
        viewModelScope.launch {
            val result = AppUpdateManager.downloadApk(context, release) { progress ->
                _updateState.update { it.copy(downloadProgress = progress) }
            }
            result.onSuccess { file ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        downloadedApkFile = file,
                        statusMessage = "تم تحميل التحديث — جاهز للتثبيت."
                    )
                }
                triggerApkInstallOrPermission(context, file)
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        errorMessage = err.message ?: "فشل تحميل التحديث.",
                        statusMessage = null
                    )
                }
            }
        }
    }

    private fun triggerApkInstallOrPermission(context: Context, apkFile: java.io.File) {
        if (!AppUpdateManager.canInstallPackages(context)) {
            _updateState.update {
                it.copy(
                    needsInstallPermission = true,
                    statusMessage = "اسمح بتثبيت التطبيقات من هذا المصدر عشان التحديث يبدأ."
                )
            }
            return
        }
        val launched = AppUpdateManager.launchApkInstaller(context, apkFile)
        _updateState.update {
            it.copy(
                needsInstallPermission = false,
                errorMessage = if (launched) null else "تعذر فتح مُثبّت النظام. افتح صفحة الإصدارات وحمّله يدوياً."
            )
        }
    }

    fun onResumeCheckPendingInstall(context: Context) {
        val current = _updateState.value
        val pendingFile = current.downloadedApkFile
        if (current.needsInstallPermission && pendingFile != null && pendingFile.exists() && AppUpdateManager.canInstallPackages(context)) {
            triggerApkInstallOrPermission(context, pendingFile)
        }
    }

    fun dismissUpdateDialog() {
        _updateState.update { it.copy(showDialog = false) }
    }
}
