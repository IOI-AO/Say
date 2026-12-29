package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.FocusShieldDialog
import com.example.ui.components.OnboardingCompilerDialog
import com.example.ui.screens.CalendarAndInsightsScreen
import com.example.ui.screens.CoachAndScheduleScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FocusAndPrayerScreen
import com.example.ui.screens.GymScreen
import com.example.ui.screens.WalkRunScreen
import com.example.domain.WalkMetricsCalculator
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayCrimson
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayTheme
import com.example.ui.viewmodel.SayViewModel
import com.example.update.AppUpdateManager

private const val ROUTE_WALK_RUN = "walk"

private enum class SayDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("today", "اليوم", Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle),
    FOCUS("focus", "التركيز", Icons.Filled.Timer, Icons.Outlined.Timer),
    GYM("gym", "التمارين", Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter),
    CALENDAR("calendar", "التقويم", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    COACH("coach", "المساعد", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SayAppRoot(
    viewModel: SayViewModel = viewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val focusState by viewModel.focusState.collectAsStateWithLifecycle()
    val recentFocus by viewModel.recentFocusSessions.collectAsStateWithLifecycle()
    val allGymLogs by viewModel.allGymLogs.collectAsStateWithLifecycle()
    val selectedGymEx by viewModel.selectedGymExercise.collectAsStateWithLifecycle()
    val gymAiInsight by viewModel.gymAiInsight.collectAsStateWithLifecycle()
    val gymAiLoading by viewModel.gymAiLoading.collectAsStateWithLifecycle()
    val calendarMonth by viewModel.calendarMonth.collectAsStateWithLifecycle()
    val monthStats by viewModel.monthStats.collectAsStateWithLifecycle()
    val last14Stats by viewModel.last14DaysStats.collectAsStateWithLifecycle()
    val allEvents by viewModel.allEvents.collectAsStateWithLifecycle()
    val recentSleep by viewModel.recentSleepLogs.collectAsStateWithLifecycle()
    val allReflections by viewModel.allReflections.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatLoading by viewModel.chatLoading.collectAsStateWithLifecycle()
    val dayConfigs by viewModel.dayConfigs.collectAsStateWithLifecycle()
    val templateTasks by viewModel.allTemplateTasks.collectAsStateWithLifecycle()
    val activeTemplate by viewModel.activeTemplate.collectAsStateWithLifecycle()
    val showOnboarding by viewModel.showOnboardingSheet.collectAsStateWithLifecycle()
    val compilerPreview by viewModel.compilerPreview.collectAsStateWithLifecycle()
    val walkState by viewModel.walkState.collectAsStateWithLifecycle()
    val walkSessions by viewModel.allWalkSessions.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val studyPlans by viewModel.allStudyPlans.collectAsStateWithLifecycle()
    val studyPlanItems by viewModel.allStudyPlanItems.collectAsStateWithLifecycle()

    var calendarInitialTab by remember { mutableIntStateOf(0) }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: SayDestination.TODAY.route
    val isOnWalkScreen = currentRoute == ROUTE_WALK_RUN
    val openWalkScreen: () -> Unit = {
        if (!isOnWalkScreen) {
            navController.navigate(ROUTE_WALK_RUN) { launchSingleTop = true }
        }
    }
    val openScheduleBuilder: () -> Unit = {
        navController.navigate(SayDestination.COACH.route) {
            popUpTo(SayDestination.TODAY.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openPlansTab: () -> Unit = {
        calendarInitialTab = 1
        navController.navigate(SayDestination.CALENDAR.route) {
            popUpTo(SayDestination.TODAY.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Automatically refresh Asyut prayer times whenever the app returns to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.autoRefreshPrayersIfNeeded()
                viewModel.onResumeCheckPendingInstall(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    SayTheme(darkTheme = settings.darkMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                        navigationIcon = {
                            if (isOnWalkScreen) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.size(48.dp).testTag("walk_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                                }
                            }
                        },
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (isOnWalkScreen) Icons.AutoMirrored.Filled.DirectionsRun else Icons.Default.NightsStay,
                                    contentDescription = null,
                                    tint = if (isOnWalkScreen) SayEmerald else SayAmberGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (isOnWalkScreen) "المشي والجري" else "سَعْي",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            if (!isOnWalkScreen) {
                                if (walkState.isActive) {
                                    Surface(
                                        onClick = openWalkScreen,
                                        shape = RoundedCornerShape(14.dp),
                                        color = SayEmerald.copy(alpha = 0.2f),
                                        modifier = Modifier.padding(end = 6.dp).testTag("top_bar_walk_live_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.DirectionsRun,
                                                contentDescription = "Open active walk workout",
                                                tint = SayEmerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                WalkMetricsCalculator.formatElapsed(walkState.elapsedSeconds),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SayEmerald,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else {
                                    IconButton(
                                        onClick = openWalkScreen,
                                        modifier = Modifier.size(48.dp).testTag("top_bar_walk_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.DirectionsRun,
                                            contentDescription = "صفحة المشي والجري",
                                            tint = SayEmerald
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Text("أسيوط", style = MaterialTheme.typography.labelSmall, color = SayAmberGold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            SayDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentRoute != dest.route) {
                                            navController.navigate(dest.route) {
                                                popUpTo(SayDestination.TODAY.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = { Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            SayDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentRoute != dest.route) {
                                            navController.navigate(dest.route) {
                                                popUpTo(SayDestination.TODAY.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = { Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        NavHost(
                            navController = navController,
                            startDestination = SayDestination.TODAY.route,
                            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)
                        ) {
                            composable(SayDestination.TODAY.route) {
                                DashboardScreen(
                                    state = dashboardState,
                                    rewardOptions = settings.rewardOptions,
                                    hydrationTargetMl = settings.hydrationTargetMl,
                                    stepsTarget = settings.stepsTarget,
                                    onShiftDate = viewModel::shiftSelectedDate,
                                    onCycleVerse = viewModel::cycleVerse,
                                    onToggleTask = viewModel::toggleTask,
                                    onMarkMissed = viewModel::markTaskMissed,
                                    onMarkExempt = viewModel::markTaskExempt,
                                    onAddTask = viewModel::addTask,
                                    onDeleteTask = viewModel::deleteTask,
                                    onStartStudyFocus = { subj, mins -> viewModel.startStudyFocus(context, subj, mins) },
                                    onAddHydration = viewModel::addHydration,
                                    onUpdateSteps = viewModel::updateSteps,
                                    onSaveSleepRoutine = viewModel::saveSleepAndNightRoutine,
                                    onSaveReflection = viewModel::saveDailyReflection,
                                    onStartDhuhrLock = { viewModel.startDhuhrLockdown(context) },
                                    onOpenOnboarding = viewModel::openOnboarding,
                                    onAddRewardOption = viewModel::addRewardOption,
                                    onRemoveRewardOption = viewModel::removeRewardOption,
                                    onOpenWalkRun = openWalkScreen,
                                    onOpenScheduleBuilder = openScheduleBuilder,
                                    onTogglePlanItem = viewModel::toggleStudyPlanItem,
                                    onOpenPlans = openPlansTab
                                )
                            }
                            composable(SayDestination.FOCUS.route) {
                                FocusAndPrayerScreen(
                                    settings = settings,
                                    prayerSchedule = dashboardState.prayerSchedule,
                                    recentSessions = recentFocus,
                                    onStartStudyFocus = { subj, mins -> viewModel.startStudyFocus(context, subj, mins) },
                                    onStartDhuhrLock = { viewModel.startDhuhrLockdown(context) },
                                    onToggleBlockedPkg = viewModel::toggleBlockedPackage,
                                    onSyncPrayers = { viewModel.syncPrayerTimes() },
                                    onSelectCity = { cityId -> viewModel.selectCity(context, cityId) },
                                    onUpdateLockMinutes = viewModel::setPrayerLockMinutes,
                                    onUpdateConflictPolicy = viewModel::setFocusPrayerPolicy,
                                    onPickAdhanUri = viewModel::setAdhanAudio,
                                    onPreviewAdhan = viewModel::previewAdhan,
                                    onStopAdhan = viewModel::stopAdhan
                                )
                            }
                            composable(SayDestination.GYM.route) {
                                GymScreen(
                                    isWorkoutDay = dashboardState.isWorkoutDay,
                                    allLogs = allGymLogs,
                                    selectedExercise = selectedGymEx,
                                    aiInsight = gymAiInsight,
                                    aiLoading = gymAiLoading,
                                    onSelectExercise = viewModel::selectGymExercise,
                                    onLogSet = viewModel::logGymSet,
                                    onDeleteLog = viewModel::deleteGymLog,
                                    onAnalyzeAi = { viewModel.analyzeGymExercise() },
                                    onOpenWalkRun = openWalkScreen
                                )
                            }
                            composable(ROUTE_WALK_RUN) {
                                WalkRunScreen(
                                    walkState = walkState,
                                    sessions = walkSessions,
                                    onSelectMode = viewModel::selectWalkMode,
                                    onSelectLapLength = viewModel::selectTrackLapLength,
                                    onSelectGoal = viewModel::selectWalkGoal,
                                    onStart = viewModel::startWalkSession,
                                    onPauseOrResume = viewModel::pauseOrResumeWalk,
                                    onIncrementLap = viewModel::incrementWalkLap,
                                    onAddSteps = viewModel::addWalkSteps,
                                    onUpdateSymptom = viewModel::updateWalkSymptom,
                                    onFinishAndSave = viewModel::finishAndSaveWalkSession,
                                    onDiscard = viewModel::discardWalkSession,
                                    onDeleteSession = viewModel::deleteWalkSession,
                                    onDismissSavedBanner = viewModel::clearWalkSavedBanner
                                )
                            }
                            composable(SayDestination.CALENDAR.route) {
                                CalendarAndInsightsScreen(
                                    selectedDateIso = dashboardState.selectedDateIso,
                                    calendarYear = calendarMonth.first,
                                    calendarMonthZeroBased = calendarMonth.second,
                                    monthStats = monthStats,
                                    last14DaysStats = last14Stats,
                                    allEvents = allEvents,
                                    recentSleepLogs = recentSleep,
                                    allReflections = allReflections,
                                    onSelectDate = { date ->
                                        viewModel.selectDate(date)
                                        navController.navigate(SayDestination.TODAY.route) {
                                            popUpTo(SayDestination.TODAY.route) { inclusive = true }
                                        }
                                    },
                                    onChangeMonth = viewModel::changeCalendarMonth,
                                    onAddEvent = viewModel::addCalendarEvent,
                                    onDeleteEvent = viewModel::deleteCalendarEvent,
                                    onTogglePinPlaybook = viewModel::togglePlaybookPinned,
                                    studyPlans = studyPlans,
                                    studyPlanItems = studyPlanItems,
                                    initialTab = calendarInitialTab,
                                    onConsumeInitialTab = { calendarInitialTab = 0 },
                                    onCreateStudyPlan = viewModel::createStudyPlan,
                                    onAddStudyPlanDay = viewModel::addStudyPlanDay,
                                    onToggleStudyPlanItem = viewModel::toggleStudyPlanItem,
                                    onDeleteStudyPlanItem = viewModel::deleteStudyPlanItem,
                                    onDeleteStudyPlan = viewModel::deleteStudyPlan
                                )
                            }
                            composable(SayDestination.COACH.route) {
                                CoachAndScheduleScreen(
                                    chatMessages = chatMessages,
                                    chatLoading = chatLoading,
                                    settings = settings,
                                    activeTemplate = activeTemplate,
                                    dayConfigs = dayConfigs,
                                    templateTasks = templateTasks,
                                    onAskCompanion = viewModel::askAiCompanion,
                                    onClearAiHistory = viewModel::clearAiHistory,
                                    onOpenOnboarding = viewModel::openOnboarding,
                                    onToggleDarkMode = viewModel::setDarkMode,
                                    onToggleNotifications = { enabled -> viewModel.setNotificationsEnabled(context, enabled) },
                                    onUpdateDayConfig = viewModel::updateDayConfig,
                                    onAddTemplateTask = viewModel::addTemplateTask,
                                    onSyncTemplateToToday = viewModel::syncTemplateToToday,
                                    onDeleteTemplateTask = viewModel::deleteTemplateTask,
                                    onResetWeeklyTemplate = viewModel::resetWeeklyTemplates,
                                    onExportData = { viewModel.shareExportedJson(context) },
                                    onWipeAllData = { viewModel.wipeAllLocalData(context) },
                                    updateState = updateState,
                                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                    onStartUpdate = { viewModel.downloadAndInstallUpdate(context) }
                                )
                            }
                        }
                    }
                }
            }

            if (showOnboarding) {
                OnboardingCompilerDialog(
                    preview = compilerPreview,
                    onSelectStarter = viewModel::previewStarterProfile,
                    onCompileRawText = viewModel::previewImportedText,
                    onPublishBlueprint = viewModel::publishPreviewBlueprint,
                    onDismiss = viewModel::dismissOnboarding
                )
            }

            FocusShieldDialog(
                state = focusState,
                onStopSession = { viewModel.stopFocusOrLock(context) },
                onStopAdhan = viewModel::stopAdhan
            )

            val pendingRelease = updateState.availableUpdate
            if (updateState.showDialog && pendingRelease != null) {
                AlertDialog(
                    onDismissRequest = { if (!updateState.isDownloading) viewModel.dismissUpdateDialog() },
                    title = { Text("تحديث جديد متاح (${pendingRelease.tagName})") },
                    text = {
                        androidx.compose.foundation.layout.Column(
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                pendingRelease.releaseNotes.ifBlank {
                                    "فيه نسخة أحدث من تطبيق سَعْي جاهزة للتثبيت فوق النسخة الحالية من غير ما تمسح التطبيق."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            updateState.statusMessage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = SayEmerald)
                            }
                            updateState.errorMessage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = SayCrimson)
                            }
                            if (updateState.isDownloading) {
                                LinearProgressIndicator(
                                    progress = { updateState.downloadProgress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "${(updateState.downloadProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SayAmberGold
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (updateState.needsInstallPermission) {
                                    AppUpdateManager.openInstallPermissionSettings(context)
                                } else {
                                    viewModel.downloadAndInstallUpdate(context)
                                }
                            },
                            enabled = !updateState.isDownloading,
                            modifier = Modifier.testTag("dialog_update_now_button")
                        ) {
                            Text(
                                when {
                                    updateState.isDownloading -> "جاري التحميل..."
                                    updateState.needsInstallPermission -> "السماح بالتثبيت"
                                    updateState.downloadedApkFile != null -> "تثبيت التحديث"
                                    else -> "تحديث الآن"
                                }
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                if (updateState.errorMessage != null) {
                                    AppUpdateManager.openReleasesInBrowser(context, pendingRelease.htmlUrl)
                                }
                                viewModel.dismissUpdateDialog()
                            },
                            enabled = !updateState.isDownloading
                        ) {
                            Text(if (updateState.errorMessage != null) "فتح في المتصفح" else "لاحقاً")
                        }
                    }
                )
            }
        }
    }
    }
}
