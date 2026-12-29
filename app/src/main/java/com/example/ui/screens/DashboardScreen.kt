package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.DailyTaskEntity
import com.example.data.local.FailureReason
import com.example.data.local.StudyPlanItemEntity
import com.example.data.local.TaskCompletionState
import com.example.data.local.TaskTier
import com.example.ui.components.CircularProgressRing
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayCrimson
import com.example.ui.theme.SayDeepNavy
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayOlivePrimary
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.TodayPlanItemUi
import com.example.util.DateUtils

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    rewardOptions: Set<String>,
    hydrationTargetMl: Int,
    stepsTarget: Int,
    onShiftDate: (Int) -> Unit,
    onCycleVerse: () -> Unit,
    onToggleTask: (DailyTaskEntity) -> Unit,
    onMarkMissed: (DailyTaskEntity, FailureReason, String) -> Unit,
    onMarkExempt: (DailyTaskEntity) -> Unit,
    onAddTask: (String, String, TaskTier) -> Unit,
    onDeleteTask: (DailyTaskEntity) -> Unit,
    onStartStudyFocus: (subject: String, minutes: Int) -> Unit,
    onAddHydration: (Int) -> Unit,
    onUpdateSteps: (Int) -> Unit,
    onSaveSleepRoutine: (bed: String, wake: String, retainer: Boolean, med: Boolean, prep: Boolean) -> Unit,
    onSaveReflection: (completed: String, missed: String, reason: FailureReason, adjustment: String) -> Unit,
    onStartDhuhrLock: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onAddRewardOption: (String) -> Unit,
    onRemoveRewardOption: (String) -> Unit,
    onOpenWalkRun: () -> Unit = {},
    onOpenScheduleBuilder: () -> Unit = {},
    onTogglePlanItem: (StudyPlanItemEntity) -> Unit = {},
    onOpenPlans: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var addTaskTier by remember { mutableStateOf<TaskTier?>(null) }
    var missedTargetTask by remember { mutableStateOf<DailyTaskEntity?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showWrapUpDialog by remember { mutableStateOf(false) }
    var showRewardEditor by remember { mutableStateOf(false) }

    val hasAnyTaskToday = state.criticalTasks.isNotEmpty() ||
        state.importantTasks.isNotEmpty() ||
        state.optionalTasks.isNotEmpty()

    var activityGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val stepPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> activityGranted = granted }

    DisposableEffect(activityGranted) {
        if (!activityGranted) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) return@DisposableEffect onDispose {}
        var baseline: Int? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val raw = event.values.firstOrNull()?.toInt() ?: return
                if (baseline == null) baseline = raw
                val delta = (raw - (baseline ?: raw)).coerceAtLeast(0)
                if (delta > 0) {
                    onUpdateSteps((state.sleepLog?.steps ?: 0) + delta)
                    baseline = raw
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. البانر التحفيزي المتجدد
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCycleVerse)
                    .testTag("motivational_verse_banner")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_crescent),
                        contentDescription = "بانر تحفيزي يومي",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xE60B1117), Color(0xB3121814), Color(0x660F172A))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(20.dp), color = SayAmberGold.copy(alpha = 0.2f)) {
                                Text(
                                    text = state.verse.reference,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SayAmberGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "عرض آية أخرى",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(text = state.verse.arabic, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "اضغط للتبديل بين الآيات والعبارات التحفيزية",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }

        // 2. ملخص اليوم ومواقيت الصلاة التلقائية
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = { onShiftDate(-1) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "اليوم السابق")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateUtils.displayDateHeader(state.selectedDateIso),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SayAmberGold
                                )
                                Text(
                                    text = state.dayLabelAr.ifBlank {
                                        DateUtils.arabicDayName(DateUtils.isoDayOfWeek(state.selectedDateIso))
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val cycleLabel = state.activeTemplate?.let { "جدولك • نسخة ${it.version}" } ?: "جدول حر (جاهز للبناء)"
                                Text(
                                    text = cycleLabel + if (state.exemptCount > 0) " • ${state.exemptCount} معفى" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onShiftDate(1) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "اليوم التالي")
                            }
                        }
                        CircularProgressRing(
                            progress = state.weightedPercent / 100f,
                            label = "${state.weightedPercent}%",
                            ringColor = if (state.isRewardUnlocked) SayEmerald else SayOlivePrimary
                        )
                    }

                    // شريط مواقيت الصلاة التلقائي (أسيوط افتراضياً)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "مواقيت ${state.prayerSchedule.cityLabel} (تحديث تلقائي)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.prayerSchedule.prayers) { prayer ->
                                val isDhuhr = prayer.nameEn == "Dhuhr"
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDhuhr) SayDeepNavy else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    border = if (isDhuhr) BorderStroke(1.dp, SayAmberGold.copy(alpha = 0.5f)) else null,
                                    modifier = if (isDhuhr) Modifier.clickable(onClick = onStartDhuhrLock) else Modifier
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = prayer.nameAr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDhuhr) SayAmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = prayer.time12,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // أزرار سريعة
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showSleepDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("night_routine_button")
                        ) {
                            Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("النوم والروتين", maxLines = 1, fontSize = 12.sp)
                        }
                        FilledTonalButton(
                            onClick = { showWrapUpDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("evening_wrapup_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مراجعة المساء", maxLines = 1, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onOpenOnboarding,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("الجدول", maxLines = 1, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 3. المياه والخطوات والمشي على التراك
        item {
            val hydrationMl = state.sleepLog?.hydrationMl ?: 0
            val steps = state.sleepLog?.steps ?: 0
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("المياه: $hydrationMl / $hydrationTargetMl مل", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAddHydration(250)
                                },
                                label = { Text("+250 مل") },
                                modifier = Modifier.testTag("hydration_add_250")
                            )
                            AssistChip(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAddHydration(500)
                                },
                                label = { Text("+500 مل") },
                                modifier = Modifier.testTag("hydration_add_500")
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (hydrationMl.toFloat() / hydrationTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF38BDF8)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DirectionsWalk, contentDescription = null, tint = SayOlivePrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("الخطوات: $steps / $stepsTarget", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = { onUpdateSteps(steps + 500) },
                                label = { Text("+500") }
                            )
                            if (!activityGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                AssistChip(
                                    onClick = { stepPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                                    label = { Text("تفعيل العداد") }
                                )
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenWalkRun,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_walk_run_from_today")
                    ) {
                        Icon(Icons.Default.DirectionsWalk, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ابدأ تمرين مشي / جري (التراك)", maxLines = 1)
                    }
                }
            }
        }

        // مهام خطط المراجعة اليوم (منفصلة عن المهام اليومية المتكررة)
        if (state.todayPlanItems.isNotEmpty()) {
            item {
                TodayRevisionPlansCard(
                    items = state.todayPlanItems,
                    onToggleItem = { item ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlanItem(item)
                    },
                    onOpenPlans = onOpenPlans
                )
            }
        }

        // رسالة ترحيبية عندما يكون الجدول فارغاً (بدون أي جداول جاهزة)
        if (!hasAnyTaskToday) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SayAmberGold.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, SayAmberGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().testTag("empty_schedule_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EditCalendar, contentDescription = null, tint = SayAmberGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("يومك فاضي وجاهز لجدولك!", style = MaterialTheme.typography.titleMedium, color = SayAmberGold)
                        }
                        Text(
                            text = "تم مسح كل الجداول الجاهزة عشان تبني نظامك بنفسك من الصفر. أضف أول مهمة لليوم أو اعمل خطة مراجعة متعددة الأيام.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { addTaskTier = TaskTier.CRITICAL },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("add_first_task_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("أضف أول مهمة", maxLines = 1, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onOpenPlans,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_plans_from_empty_button")
                            ) {
                                Text("خطط المراجعة", maxLines = 1, fontSize = 12.sp)
                            }
                        }
                        TextButton(
                            onClick = onOpenScheduleBuilder,
                            modifier = Modifier.align(Alignment.End).testTag("open_schedule_builder_button")
                        ) {
                            Text("بناء الجدول الأسبوعي المتكرر", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 4. المستوى 1: الضروري (مفتوح للإضافة والحذف لبناء جدولك بحرية)
        item {
            TierHeaderRow(
                tier = TaskTier.CRITICAL,
                badgeText = "${state.criticalDone}/${state.criticalTotal} أساسي",
                accentColor = SayOlivePrimary,
                canAdd = true,
                onAddClick = { addTaskTier = TaskTier.CRITICAL }
            )
        }
        items(state.criticalTasks, key = { it.id }) { task ->
            TaskItemCardV6(
                task = task,
                isTier1Binary = true,
                accentColor = SayOlivePrimary,
                onToggleComplete = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleTask(task)
                },
                onMarkMissed = { missedTargetTask = task },
                onMarkExempt = null,
                onDelete = { onDeleteTask(task) },
                onStartFocus = if (task.subjectTag == "FOCUS") {
                    { onStartStudyFocus(task.title.take(24), task.targetMinutes.coerceIn(25, 120)) }
                } else null
            )
        }

        // 5. المستوى 2: المهم
        item {
            TierHeaderRow(
                tier = TaskTier.IMPORTANT,
                badgeText = "${state.importantTasks.count { it.effectiveState == TaskCompletionState.COMPLETED }}/${state.importantTasks.size}",
                accentColor = SayAmberGold,
                canAdd = true,
                onAddClick = { addTaskTier = TaskTier.IMPORTANT }
            )
        }
        items(state.importantTasks, key = { it.id }) { task ->
            TaskItemCardV6(
                task = task,
                isTier1Binary = false,
                accentColor = SayAmberGold,
                onToggleComplete = { onToggleTask(task) },
                onMarkMissed = { missedTargetTask = task },
                onMarkExempt = { onMarkExempt(task) },
                onDelete = { onDeleteTask(task) },
                onStartFocus = if (task.subjectTag == "FOCUS" && task.targetMinutes > 0) {
                    { onStartStudyFocus(task.title.take(24), task.targetMinutes) }
                } else null
            )
        }

        // 6. المستوى 3: الإضافي
        item {
            TierHeaderRow(
                tier = TaskTier.OPTIONAL,
                badgeText = "${state.optionalTasks.count { it.effectiveState == TaskCompletionState.COMPLETED }}/${state.optionalTasks.size}",
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                canAdd = true,
                onAddClick = { addTaskTier = TaskTier.OPTIONAL }
            )
        }
        items(state.optionalTasks, key = { it.id }) { task ->
            TaskItemCardV6(
                task = task,
                isTier1Binary = false,
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onToggleComplete = { onToggleTask(task) },
                onMarkMissed = { missedTargetTask = task },
                onMarkExempt = { onMarkExempt(task) },
                onDelete = { onDeleteTask(task) },
                onStartFocus = null
            )
        }

        // 7. المستوى 4: المكافأة
        item {
            RewardTierCardV6(
                unlocked = state.isRewardUnlocked,
                hasCriticalTasks = state.criticalTotal > 0,
                remainingBlockers = state.remainingCriticalBlockers,
                rewardOptions = rewardOptions.toList(),
                onEditRewards = { showRewardEditor = true }
            )
        }
    }

    addTaskTier?.let { tier ->
        AddTaskDialogV6(tier, onDismiss = { addTaskTier = null }) { title, sub ->
            onAddTask(title, sub, tier)
            addTaskTier = null
        }
    }

    missedTargetTask?.let { task ->
        MissedReasonDialog(
            taskTitle = task.title,
            onDismiss = { missedTargetTask = null },
            onConfirm = { reason, note ->
                onMarkMissed(task, reason, note)
                missedTargetTask = null
            }
        )
    }

    if (showSleepDialog) {
        SleepRoutineDialogV6(state, onDismiss = { showSleepDialog = false }) { bed, wake, ret, med, prep ->
            onSaveSleepRoutine(bed, wake, ret, med, prep)
            showSleepDialog = false
        }
    }

    if (showWrapUpDialog) {
        EveningWrapUpDialogV6(state, onDismiss = { showWrapUpDialog = false }) { comp, miss, reason, adj ->
            onSaveReflection(comp, miss, reason, adj)
            showWrapUpDialog = false
        }
    }

    if (showRewardEditor) {
        RewardEditorDialog(
            rewards = rewardOptions.toList(),
            onAdd = onAddRewardOption,
            onRemove = onRemoveRewardOption,
            onDismiss = { showRewardEditor = false }
        )
    }
}

@Composable
private fun TodayRevisionPlansCard(
    items: List<TodayPlanItemUi>,
    onToggleItem: (StudyPlanItemEntity) -> Unit,
    onOpenPlans: () -> Unit
) {
    val completedCount = items.count { it.item.isCompleted }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SayEmerald.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().testTag("today_revision_plans_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(SayEmerald))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مهام خطط المراجعة اليوم ($completedCount/${items.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = SayEmerald
                    )
                }
                TextButton(
                    onClick = onOpenPlans,
                    modifier = Modifier.testTag("open_all_plans_button")
                ) {
                    Text("عرض الخطط", fontSize = 12.sp)
                }
            }
            items.forEach { ui ->
                val item = ui.item
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (item.isCompleted) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    border = BorderStroke(
                        1.dp,
                        if (item.isCompleted) SayEmerald.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleItem(item) }
                        .testTag("today_plan_item_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (item.isCompleted) "مكتمل" else "غير مكتمل",
                            tint = if (item.isCompleted) SayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${ui.planTitle} • اليوم ${item.dayNumber} من ${ui.totalDays}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SayAmberGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (item.details.isNotBlank()) {
                                Text(
                                    text = item.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierHeaderRow(
    tier: TaskTier,
    badgeText: String,
    accentColor: Color,
    canAdd: Boolean,
    onAddClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accentColor))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "المستوى ${tier.order} • ${tier.arabicTitle}",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(10.dp), color = accentColor.copy(alpha = 0.15f)) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (canAdd) {
                IconButton(onClick = onAddClick, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة مهمة", tint = accentColor)
                }
            }
        }
    }
}

@Composable
private fun TaskItemCardV6(
    task: DailyTaskEntity,
    isTier1Binary: Boolean,
    accentColor: Color,
    onToggleComplete: () -> Unit,
    onMarkMissed: () -> Unit,
    onMarkExempt: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onStartFocus: (() -> Unit)?
) {
    val state = task.effectiveState
    var menuExpanded by remember { mutableStateOf(false) }

    val stateIcon = when (state) {
        TaskCompletionState.COMPLETED -> Icons.Default.CheckCircle
        TaskCompletionState.MISSED -> Icons.Default.Cancel
        TaskCompletionState.EXEMPT -> Icons.Default.RemoveCircleOutline
        TaskCompletionState.PENDING -> Icons.Default.RadioButtonUnchecked
    }
    val stateTint = when (state) {
        TaskCompletionState.COMPLETED -> accentColor
        TaskCompletionState.MISSED -> SayCrimson
        TaskCompletionState.EXEMPT -> SayAmberGold
        TaskCompletionState.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (state == TaskCompletionState.COMPLETED || state == TaskCompletionState.EXEMPT) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            when (state) {
                TaskCompletionState.MISSED -> SayCrimson.copy(alpha = 0.5f)
                TaskCompletionState.COMPLETED -> accentColor.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleComplete)
            .testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(stateIcon, contentDescription = state.arabicLabel, tint = stateTint, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (state == TaskCompletionState.COMPLETED) TextDecoration.LineThrough else TextDecoration.None
                )
                val meta = when (state) {
                    TaskCompletionState.MISSED -> {
                        val r = FailureReason.entries.firstOrNull { it.name == task.reasonCode }?.arabicLabel ?: "غير مكتمل"
                        "فائت • $r" + if (task.reasonNote.isNotBlank()) " (${task.reasonNote})" else ""
                    }
                    TaskCompletionState.EXEMPT -> "معفى / إرهاق (مستبعد من نسبة الفشل)"
                    else -> task.subtitle
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state == TaskCompletionState.MISSED) SayCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onStartFocus != null && state == TaskCompletionState.PENDING) {
                AssistChip(
                    onClick = onStartFocus,
                    label = { Text("${task.targetMinutes} د") },
                    leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = "بدء التركيز", modifier = Modifier.size(16.dp)) }
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.MoreHoriz, contentDescription = "خيارات المهمة")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("تحديد كمكتمل") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                        onClick = { menuExpanded = false; onToggleComplete() }
                    )
                    DropdownMenuItem(
                        text = { Text("تحديد كفائت (مع السبب)") },
                        leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = SayCrimson) },
                        onClick = { menuExpanded = false; onMarkMissed() }
                    )
                    if (!isTier1Binary && onMarkExempt != null) {
                        DropdownMenuItem(
                            text = { Text("إعفاء / إرهاق") },
                            leadingIcon = { Icon(Icons.Default.RemoveCircleOutline, contentDescription = null, tint = SayAmberGold) },
                            onClick = { menuExpanded = false; onMarkExempt() }
                        )
                    }
                    if (onDelete != null) {
                        DropdownMenuItem(
                            text = { Text("حذف المهمة") },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardTierCardV6(
    unlocked: Boolean,
    hasCriticalTasks: Boolean,
    remainingBlockers: List<String>,
    rewardOptions: List<String>,
    onEditRewards: () -> Unit
) {
    var selected by remember(rewardOptions) { mutableStateOf(rewardOptions.firstOrNull().orEmpty()) }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked && hasCriticalTasks) SayAmberGold.copy(alpha = 0.16f) else SayDeepNavy.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.5.dp, if (unlocked && hasCriticalTasks) SayAmberGold else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).testTag("reward_tier_card")
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (unlocked && hasCriticalTasks) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (unlocked && hasCriticalTasks) SayAmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("المستوى 4 • المكافأة", style = MaterialTheme.typography.titleMedium, color = if (unlocked && hasCriticalTasks) SayAmberGold else MaterialTheme.colorScheme.onSurface)
                }
                TextButton(onClick = onEditRewards) { Text("تعديل المكافآت") }
            }

            if (!hasCriticalTasks) {
                Text(
                    text = "أضف مهامك الضرورية في المستوى 1 عشان المكافأة تتفتح بعد ما تكملها 100%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!unlocked) {
                Text(
                    text = "مقفولة لحد ما تخلص كل مهام المستوى الأول (الضروري). المتبقي:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                remainingBlockers.forEach { blocker ->
                    Text(
                        text = "• $blocker",
                        style = MaterialTheme.typography.bodySmall,
                        color = SayAmberGold
                    )
                }
            } else {
                Text("عاش! خلصت 100% من الضروري. اختار مكافأتك النهارده:", style = MaterialTheme.typography.bodyMedium)
                AnimatedVisibility(visible = unlocked, enter = androidx.compose.animation.fadeIn(spring())) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rewardOptions) { option ->
                            FilterChip(
                                selected = selected == option,
                                onClick = { selected = option },
                                label = { Text(option) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissedReasonDialog(
    taskTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (FailureReason, String) -> Unit
) {
    var reason by remember { mutableStateOf(FailureReason.TIME_PRESSURE) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ليه المهمة دي فاتتك؟") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(taskTitle, style = MaterialTheme.typography.titleSmall, color = SayAmberGold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FailureReason.entries.filter { it != FailureReason.NONE }) { item ->
                        FilterChip(
                            selected = reason == item,
                            onClick = { reason = item },
                            label = { Text(item.arabicLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة قصيرة (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(reason, note) }) { Text("حفظ السبب") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun RewardEditorDialog(
    rewards: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل قائمة المكافآت") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("مكافأة جديدة") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (input.isNotBlank()) { onAdd(input); input = "" } }) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة مكافأة")
                    }
                }
                rewards.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(r, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onRemove(r) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف المكافأة")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } }
    )
}

@Composable
private fun AddTaskDialogV6(tier: TaskTier, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مهمة (${tier.arabicTitle})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم المهمة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("تفاصيل إضافية (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onConfirm(title, subtitle) }, enabled = title.isNotBlank()) { Text("إضافة") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun SleepRoutineDialogV6(
    state: DashboardUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, Boolean, Boolean) -> Unit
) {
    val existing = state.sleepLog
    var bed by remember { mutableStateOf(existing?.bedTime24 ?: "23:30") }
    var wake by remember { mutableStateOf(existing?.wakeTime24 ?: "07:00") }
    var retainer by remember { mutableStateOf(existing?.retainerCleaned ?: false) }
    var med by remember { mutableStateOf(existing?.medicationTaken ?: false) }
    var prep by remember { mutableStateOf(existing?.prepChecklistDone ?: false) }
    val duration = DateUtils.computeSleepDurationMinutes(bed, wake)
    val target = existing?.targetDurationMinutes ?: 480
    val variance = duration - target

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("النوم والروتين الليلي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bed, onValueChange = { bed = it }, label = { Text("النوم (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wake, onValueChange = { wake = it }, label = { Text("الاستيقاظ (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(
                    text = "المدة: ${DateUtils.formatDurationHoursMins(duration)} (الفرق عن الهدف: ${if (variance >= 0) "+" else ""}${variance} د)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (variance >= -30) SayOlivePrimary else SayAmberGold
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { retainer = !retainer }) {
                    Checkbox(checked = retainer, onCheckedChange = { retainer = it }); Text("تمت العناية الشخصية")
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { med = !med }) {
                    Checkbox(checked = med, onCheckedChange = { med = it }); Text("تم أخذ الأدوية / الفيتامينات")
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { prep = !prep }) {
                    Checkbox(checked = prep, onCheckedChange = { prep = it }); Text("تجهيز أغراض اليوم التالي")
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(bed, wake, retainer, med, prep) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun EveningWrapUpDialogV6(
    state: DashboardUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, FailureReason, String) -> Unit
) {
    val existing = state.reflection
    val autoComp = state.criticalTasks.filter { it.effectiveState == TaskCompletionState.COMPLETED }.joinToString("، ") { it.title }
    val autoMiss = state.criticalTasks.filter { it.effectiveState != TaskCompletionState.COMPLETED }.joinToString("، ") { it.title }
    var completed by remember { mutableStateOf(existing?.completedSummary ?: autoComp) }
    var missed by remember { mutableStateOf(existing?.missedSummary ?: autoMiss) }
    var reason by remember { mutableStateOf(FailureReason.entries.firstOrNull { it.name == existing?.failureReason } ?: FailureReason.TIME_PRESSURE) }
    var adjustment by remember { mutableStateOf(existing?.singleAdjustment ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مراجعة المساء (4 نقاط)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = completed, onValueChange = { completed = it }, label = { Text("1. اللي أنجزته النهارده") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = missed, onValueChange = { missed = it }, label = { Text("2. اللي فاتني") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Text("3. السبب الرئيسي:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FailureReason.entries) { item ->
                        FilterChip(selected = reason == item, onClick = { reason = item }, label = { Text(item.arabicLabel) })
                    }
                }
                OutlinedTextField(value = adjustment, onValueChange = { adjustment = it }, label = { Text("4. تعديل واحد لبكرة") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(completed, missed, reason, adjustment) }, enabled = adjustment.isNotBlank() || completed.isNotBlank()) {
                Text("حفظ في دليل التعديلات")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
