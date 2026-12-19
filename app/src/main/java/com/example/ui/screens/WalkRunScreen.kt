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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.SymptomFlag
import com.example.data.local.WalkGoalType
import com.example.data.local.WalkMode
import com.example.data.local.WalkSessionEntity
import com.example.domain.WalkMetricsCalculator
import com.example.ui.components.ChartPoint
import com.example.ui.components.SayLineChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayCrimson
import com.example.ui.theme.SayDeepNavy
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayOlivePrimary
import com.example.ui.viewmodel.WalkSessionRuntimeState
import com.example.util.DateUtils

private val TRACK_LAP_OPTIONS = listOf(200, 400, 1000)

private data class GoalPreset(val label: String, val type: WalkGoalType, val value: Float)

private val GOAL_PRESETS = listOf(
    GoalPreset("مفتوح", WalkGoalType.NONE, 0f),
    GoalPreset("1 كم", WalkGoalType.DISTANCE_KM, 1f),
    GoalPreset("3 كم", WalkGoalType.DISTANCE_KM, 3f),
    GoalPreset("5 كم", WalkGoalType.DISTANCE_KM, 5f),
    GoalPreset("20 د", WalkGoalType.DURATION_MIN, 20f),
    GoalPreset("30 د", WalkGoalType.DURATION_MIN, 30f),
    GoalPreset("45 د", WalkGoalType.DURATION_MIN, 45f)
)

@Composable
fun WalkRunScreen(
    walkState: WalkSessionRuntimeState,
    sessions: List<WalkSessionEntity>,
    onSelectMode: (WalkMode) -> Unit,
    onSelectLapLength: (Int) -> Unit,
    onSelectGoal: (WalkGoalType, Float) -> Unit,
    onStart: () -> Unit,
    onPauseOrResume: () -> Unit,
    onIncrementLap: () -> Unit,
    onAddSteps: (Int) -> Unit,
    onUpdateSymptom: (SymptomFlag) -> Unit,
    onFinishAndSave: (String) -> Unit,
    onDiscard: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDismissSavedBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var sessionNotes by remember { mutableStateOf("") }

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

    // Hardware step counter active only during a live running (non-paused) walk/run session
    DisposableEffect(walkState.isActive, walkState.isPaused, activityGranted) {
        if (!walkState.isActive || walkState.isPaused || !activityGranted) {
            return@DisposableEffect onDispose {}
        }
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
                    onAddSteps(delta)
                    baseline = raw
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val accentColor = if (walkState.mode == WalkMode.RUN) SayAmberGold else SayOlivePrimary
    val totalDistanceKm = remember(sessions) { sessions.sumOf { it.distanceKm.toDouble() }.toFloat() }
    val totalMinutes = remember(sessions) { sessions.sumOf { it.durationSeconds } / 60 }
    val totalSteps = remember(sessions) { sessions.sumOf { it.steps } }
    val chartPoints = remember(sessions) {
        sessions.take(10).reversed().map {
            ChartPoint(DateUtils.shortDayLabel(it.dateIso), it.distanceKm)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Saved confirmation banner
        item {
            AnimatedVisibility(visible = walkState.savedBannerMessage != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SayEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, SayEmerald.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SayEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = walkState.savedBannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SayEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissSavedBanner, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = SayEmerald)
                        }
                    }
                }
            }
        }

        // Hero Live Workout Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(
                    width = if (walkState.isActive) 1.5.dp else 1.dp,
                    color = if (walkState.isActive) accentColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(SayDeepNavy, Color(0xFF141B15), MaterialTheme.colorScheme.surface)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Mode Selector Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WalkMode.entries.forEach { mode ->
                                    val selected = walkState.mode == mode
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectMode(mode)
                                        },
                                        label = {
                                            Text("${mode.labelAr} • ${mode.labelEn}", maxLines = 1)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (mode == WalkMode.RUN) {
                                                    Icons.AutoMirrored.Filled.DirectionsRun
                                                } else {
                                                    Icons.AutoMirrored.Filled.DirectionsWalk
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("walk_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                            if (walkState.isActive) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = (if (walkState.isPaused) SayAmberGold else SayEmerald).copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = if (walkState.isPaused) "متوقف" else "جاري",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (walkState.isPaused) SayAmberGold else SayEmerald,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Big Stopwatch
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = WalkMetricsCalculator.formatElapsed(walkState.elapsedSeconds),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("walk_timer_display")
                            )
                            Text(
                                text = when {
                                    walkState.isGoalReached -> "🎉 وصلت للهدف! كمّل أو احفظ التمرين"
                                    walkState.isActive && !walkState.isPaused -> "التمرين شغال — تقدر تتنقل في التطبيق والعداد مكمل"
                                    walkState.isPaused -> "التمرين متوقف مؤقتاً"
                                    else -> "جاهز للتراك؟ اختار مشي أو جري واضغط ابدأ"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (walkState.isGoalReached) SayEmerald else Color(0xFFCBD5E1)
                            )
                        }

                        // Optional Goal Progress Bar
                        if (walkState.goalType != WalkGoalType.NONE) {
                            val goalLabel = when (walkState.goalType) {
                                WalkGoalType.DISTANCE_KM -> "${WalkMetricsCalculator.formatDistanceKm(walkState.distanceKm)} / ${walkState.goalValue.toInt()} كم"
                                WalkGoalType.DURATION_MIN -> "${walkState.elapsedSeconds / 60} / ${walkState.goalValue.toInt()} د"
                                WalkGoalType.NONE -> ""
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("تقدم الهدف", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                    Text(goalLabel, style = MaterialTheme.typography.labelSmall, color = accentColor, fontFamily = JetBrainsMonoFontFamily)
                                }
                                LinearProgressIndicator(
                                    progress = { walkState.goalProgress },
                                    color = if (walkState.isGoalReached) SayEmerald else accentColor,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }

                        // 4 Live Metric Tiles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalkMetricTile(
                                label = "المسافة",
                                value = WalkMetricsCalculator.formatDistanceKm(walkState.distanceKm),
                                unit = "كم",
                                accent = accentColor,
                                modifier = Modifier.weight(1f)
                            )
                            WalkMetricTile(
                                label = "السرعة (Pace)",
                                value = WalkMetricsCalculator.formatPace(walkState.paceSecPerKm),
                                unit = "د/كم",
                                accent = SayAmberGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalkMetricTile(
                                label = "الخطوات",
                                value = walkState.steps.toString(),
                                unit = "خطوة",
                                accent = SayEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            WalkMetricTile(
                                label = "السعرات",
                                value = walkState.caloriesKcal.toString(),
                                unit = "kcal",
                                accent = Color(0xFF38BDF8),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Track Lap & Manual Step Controls
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Flag, contentDescription = null, tint = SayAmberGold, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "لفات التراك: ${walkState.laps} لفة (${walkState.trackLapLengthMeters}م)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                    if (!activityGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        AssistChip(
                                            onClick = { stepPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                                            leadingIcon = { Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text("تفعيل الحساس") }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TRACK_LAP_OPTIONS.forEach { len ->
                                        FilterChip(
                                            selected = walkState.trackLapLengthMeters == len,
                                            onClick = { onSelectLapLength(len) },
                                            label = { Text("${len}م") }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (!walkState.isActive) onStart()
                                            onIncrementLap()
                                        },
                                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("walk_add_lap_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("+1 لفة (${walkState.trackLapLengthMeters}م)", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (!walkState.isActive) onStart()
                                            onAddSteps(100)
                                        },
                                        modifier = Modifier.height(48.dp).testTag("walk_add_100_steps")
                                    ) {
                                        Text("+100")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (!walkState.isActive) onStart()
                                            onAddSteps(500)
                                        },
                                        modifier = Modifier.height(48.dp).testTag("walk_add_500_steps")
                                    ) {
                                        Text("+500")
                                    }
                                }
                            }
                        }

                        // Primary Action Controls
                        if (!walkState.isActive) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStart()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0B1117)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("walk_start_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ابدأ تمرين الـ${walkState.mode.labelAr}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onPauseOrResume()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (walkState.isPaused) accentColor else SayAmberGold,
                                        contentColor = Color(0xFF0B1117)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("walk_pause_resume_button")
                                ) {
                                    Icon(
                                        if (walkState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (walkState.isPaused) "استكمال" else "إيقاف مؤقت", fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showFinishDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SayEmerald, contentColor = Color(0xFF062016)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f).height(52.dp).testTag("walk_finish_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إنهاء وحفظ", fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(
                                onClick = { showDiscardDialog = true },
                                modifier = Modifier.align(Alignment.CenterHorizontally).height(48.dp)
                            ) {
                                Text("إلغاء التمرين بدون حفظ", color = SayCrimson)
                            }
                        }
                    }
                }
            }
        }

        // Goal Presets
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("هدف التمرين (اختياري)", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GOAL_PRESETS) { preset ->
                            val selected = walkState.goalType == preset.type &&
                                (preset.type == WalkGoalType.NONE || walkState.goalValue == preset.value)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectGoal(preset.type, preset.value) },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }
            }
        }

        // Symptom Safety Check
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (walkState.symptomFlag == SymptomFlag.DIZZINESS) SayCrimson else MaterialTheme.colorScheme.outline
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("حالة الجسم والسلامة", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SymptomFlag.entries) { flag ->
                            FilterChip(
                                selected = walkState.symptomFlag == flag,
                                onClick = { onUpdateSymptom(flag) },
                                label = { Text(flag.labelAr) }
                            )
                        }
                    }
                    if (walkState.symptomFlag == SymptomFlag.DIZZINESS) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = SayCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "لو حاسس بدوخة وقف التمرين فوراً، اقعد، واشرب مية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SayCrimson
                            )
                        }
                    }
                }
            }
        }

        // Summary Stats & Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ملخص المشي والجري", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryStatBox("التمارين", "${sessions.size}", Modifier.weight(1f))
                        SummaryStatBox("إجمالي المسافة", "${WalkMetricsCalculator.formatDistanceKm(totalDistanceKm)} كم", Modifier.weight(1f))
                        SummaryStatBox("إجمالي الوقت", "$totalMinutes د", Modifier.weight(1f))
                        SummaryStatBox("الخطوات", "$totalSteps", Modifier.weight(1f))
                    }
                    if (chartPoints.size >= 2) {
                        SayLineChart(
                            points = chartPoints,
                            lineColor = SayOlivePrimary,
                            valueSuffix = " km",
                            emptyText = "سجّل تمرينين أو أكتر علشان يظهر منحنى المسافة",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // History Section Header
        item {
            Text(
                text = "سجل التمارين السابقة (${sessions.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (sessions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            tint = SayOlivePrimary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text("لسه مفيش تمارين مشي أو جري مسجلة", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "أول ما تبدأ تمرين وتحفظه، هتلاقي تفاصيله والخطوات مضافة تلقائياً هنا وفي صفحة اليوم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                WalkSessionHistoryCard(
                    session = session,
                    onDelete = { onDeleteSession(session.id) }
                )
            }
        }
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("حفظ تمرين الـ${walkState.mode.labelAr}؟") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "الوقت: ${WalkMetricsCalculator.formatElapsed(walkState.elapsedSeconds)} • " +
                            "المسافة: ${WalkMetricsCalculator.formatDistanceKm(walkState.distanceKm)} كم • " +
                            "الخطوات: ${walkState.steps}" +
                            if (walkState.laps > 0) " • ${walkState.laps} لفة" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "هيتم إضافة الخطوات تلقائياً لعداد اليوم في الصفحة الرئيسية.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SayEmerald
                    )
                    OutlinedTextField(
                        value = sessionNotes,
                        onValueChange = { sessionNotes = it },
                        label = { Text("ملاحظات عن التمرين (اختياري)") },
                        placeholder = { Text("مثلاً: تراك الصباح، إحساس ممتاز") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFinishAndSave(sessionNotes)
                        sessionNotes = ""
                        showFinishDialog = false
                    },
                    modifier = Modifier.testTag("walk_confirm_save_button")
                ) { Text("حفظ التمرين") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("كمّل تمرين") }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("إلغاء التمرين الحالي؟") },
            text = { Text("هيتم مسح بيانات التمرين الحالي ومش هيتحفظ في السجل.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = SayCrimson),
                    onClick = {
                        onDiscard()
                        showDiscardDialog = false
                    }
                ) { Text("إلغاء التمرين") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("رجوع") }
            }
        )
    }
}

@Composable
private fun WalkMetricTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8), modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
private fun SummaryStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun WalkSessionHistoryCard(
    session: WalkSessionEntity,
    onDelete: () -> Unit
) {
    val mode = session.walkMode
    val accent = if (mode == WalkMode.RUN) SayAmberGold else SayOlivePrimary
    val symptom = SymptomFlag.entries.firstOrNull { it.name == session.symptomFlag } ?: SymptomFlag.NONE

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.16f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (mode == WalkMode.RUN) {
                                    Icons.AutoMirrored.Filled.DirectionsRun
                                } else {
                                    Icons.AutoMirrored.Filled.DirectionsWalk
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(mode.labelAr, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        DateUtils.displayDateHeader(session.dateIso),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete walk session", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${WalkMetricsCalculator.formatDistanceKm(session.distanceKm)} كم", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent)
                Text(WalkMetricsCalculator.formatElapsed(session.durationSeconds), fontFamily = JetBrainsMonoFontFamily)
                Text("${session.steps} خطوة", fontFamily = JetBrainsMonoFontFamily, color = SayEmerald)
                Text("${WalkMetricsCalculator.formatPace(session.avgPaceSecPerKm)} /كم", fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (session.laps > 0) {
                    Text("${session.laps} لفة (${session.trackLapLengthMeters}م)", style = MaterialTheme.typography.labelSmall, color = SayAmberGold)
                }
                Text("${session.caloriesKcal} kcal", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
                if (symptom != SymptomFlag.NONE) {
                    Text("• ${symptom.labelAr}", style = MaterialTheme.typography.labelSmall, color = if (symptom == SymptomFlag.DIZZINESS) SayCrimson else SayAmberGold)
                }
            }
            if (session.notes.isNotBlank()) {
                Text(session.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
