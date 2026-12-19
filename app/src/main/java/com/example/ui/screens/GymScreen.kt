package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiInsightResponse
import com.example.data.local.GymLogEntity
import com.example.data.local.SymptomFlag
import com.example.domain.ExerciseNormalizer
import com.example.ui.components.ChartPoint
import com.example.ui.components.FirebasePlaceholderBanner
import com.example.ui.components.SayLineChart
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayCrimson
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayOlivePrimary
import com.example.util.DateUtils

private val DEFAULT_EXERCISES = listOf(
    "Dumbbell Bench Press" to "Chest",
    "Incline Dumbbell Press" to "Chest",
    "Lat Pulldown" to "Back",
    "Seated Cable Row" to "Back",
    "Dumbbell Shoulder Press" to "Shoulders",
    "Goblet / Barbell Squat" to "Legs",
    "Dumbbell Bicep Curl" to "Arms"
)

@Composable
fun GymScreen(
    isWorkoutDay: Boolean,
    allLogs: List<GymLogEntity>,
    selectedExercise: String?,
    aiInsight: AiInsightResponse?,
    aiLoading: Boolean,
    onSelectExercise: (String) -> Unit,
    onLogSet: (name: String, group: String, weight: Float, sets: Int, reps: Int, symptom: SymptomFlag, notes: String) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onAnalyzeAi: () -> Unit,
    onOpenWalkRun: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var symptomFlag by remember { mutableStateOf(SymptomFlag.NONE) }
    var exerciseName by remember { mutableStateOf(selectedExercise ?: "Dumbbell Bench Press") }
    var muscleGroup by remember { mutableStateOf("Chest") }
    var weightText by remember { mutableStateOf("20") }
    var setsText by remember { mutableStateOf("3") }
    var repsText by remember { mutableStateOf("10") }
    var notesText by remember { mutableStateOf("") }

    val previewMatch = remember(exerciseName, muscleGroup) {
        ExerciseNormalizer.normalize(exerciseName, muscleGroup)
    }

    val distinctCanonicalGroups = remember(allLogs) {
        val fromLogs = allLogs.map {
            val m = ExerciseNormalizer.normalize(it.exerciseName, it.muscleGroup)
            m.canonicalName
        }
        (fromLogs + DEFAULT_EXERCISES.map { it.first }).distinct()
    }
    val activeExercise = selectedExercise?.let { ExerciseNormalizer.normalize(it).canonicalName }
        ?: distinctCanonicalGroups.firstOrNull() ?: "Dumbbell Bench Press"
    val activeCanonicalId = ExerciseNormalizer.normalize(activeExercise).canonicalId

    val chartLogs = remember(allLogs, activeCanonicalId) {
        allLogs.filter {
            val cid = it.exerciseCanonicalId.ifBlank { ExerciseNormalizer.normalize(it.exerciseName).canonicalId }
            cid == activeCanonicalId
        }.sortedBy { it.timestampMs }
    }
    val chartPoints = remember(chartLogs) {
        chartLogs.map { ChartPoint(DateUtils.shortDayLabel(it.dateIso), it.weightKg) }
    }
    val deltaKg = remember(chartLogs) {
        if (chartLogs.size >= 2) chartLogs.last().weightKg - chartLogs.first().weightKg else 0f
    }
    val shouldBlockLifting = symptomFlag == SymptomFlag.DIZZINESS

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(painter = painterResource(id = R.drawable.img_gym_header), contentDescription = "Workout header", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    Box(modifier = Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xEB0B1117), Color(0x99121212)))))
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isWorkoutDay) SayOlivePrimary.copy(alpha = 0.25f) else SayAmberGold.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (isWorkoutDay) "DESIGNATED WORKOUT DAY" else "RECOVERY DAY • ANALYTICS READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWorkoutDay) SayOlivePrimary else SayAmberGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text("Workouts & Canonical Progression", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(
                            "Aliases (e.g., \"DB Bench\" or \"بنش دمبل\") normalize automatically into unified strength curves.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                        OutlinedButton(
                            onClick = onOpenWalkRun,
                            modifier = Modifier.testTag("open_walk_run_from_gym")
                        ) {
                            Icon(Icons.Default.DirectionsWalk, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("صفحة المشي والجري (التراك)", color = Color.White)
                        }
                    }
                }
            }
        }

        // Symptom Flag Check-In (FR-5.4)
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (shouldBlockLifting) SayCrimson.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, if (shouldBlockLifting) SayCrimson else MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (shouldBlockLifting) Icons.Default.Warning else Icons.Default.HealthAndSafety,
                            contentDescription = null,
                            tint = if (shouldBlockLifting) SayCrimson else SayEmerald
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Health & Symptom Check-In", style = MaterialTheme.typography.titleSmall)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SymptomFlag.entries) { flag ->
                            FilterChip(
                                selected = symptomFlag == flag,
                                onClick = { symptomFlag = flag },
                                label = { Text(flag.labelEn) }
                            )
                        }
                    }
                    if (shouldBlockLifting) {
                        Text(
                            "Safety Stop: Dizziness flagged — pause heavy lifting, hydrate, and recover.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SayCrimson
                        )
                    }
                }
            }
        }

        // Workout Logger with Canonical Alias Preview (FR-5.5)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Log Exercise Set", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DEFAULT_EXERCISES) { (name, group) ->
                            FilterChip(
                                selected = exerciseName.equals(name, ignoreCase = true),
                                onClick = {
                                    exerciseName = name
                                    muscleGroup = group
                                    onSelectExercise(name)
                                },
                                label = { Text(name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = exerciseName,
                        onValueChange = { exerciseName = it },
                        label = { Text("Exercise name or alias (e.g., DB Bench)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exerciseName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (previewMatch.confidence >= 0.7f) SayOlivePrimary.copy(alpha = 0.14f) else SayAmberGold.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Maps to: ${previewMatch.canonicalName} (${previewMatch.muscleGroup}) • ${(previewMatch.confidence * 100).toInt()}% confidence" +
                                    if (previewMatch.confidence < 0.7f) " — confirm custom name" else "",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = weightText, onValueChange = { weightText = it }, label = { Text("Weight (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = setsText, onValueChange = { setsText = it }, label = { Text("Sets") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = repsText, onValueChange = { repsText = it }, label = { Text("Reps") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = notesText, onValueChange = { notesText = it }, label = { Text("Notes / RPE (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onLogSet(
                                exerciseName,
                                muscleGroup,
                                weightText.toFloatOrNull() ?: 0f,
                                setsText.toIntOrNull() ?: 3,
                                repsText.toIntOrNull() ?: 10,
                                symptomFlag,
                                notesText
                            )
                            notesText = ""
                        },
                        enabled = !shouldBlockLifting && exerciseName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("log_gym_set_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (shouldBlockLifting) "Paused (Dizziness Safety Stop)" else "Log Set")
                    }
                }
            }
        }

        // Canonical Strength Chart & AI Insights
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Progression: $activeExercise", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = if (deltaKg >= 0f) SayOlivePrimary else SayAmberGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (deltaKg > 0f) "↑ +$deltaKg kg" else if (deltaKg < 0f) "↓ $deltaKg kg" else "Steady / 1 session",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (deltaKg >= 0f) SayOlivePrimary else SayAmberGold
                                )
                            }
                        }
                        OutlinedButton(onClick = onAnalyzeAi) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("AI Analyze")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(distinctCanonicalGroups) { ex ->
                            FilterChip(selected = activeExercise == ex, onClick = { onSelectExercise(ex) }, label = { Text(ex) })
                        }
                    }

                    SayLineChart(
                        points = chartPoints,
                        lineColor = SayOlivePrimary,
                        valueSuffix = " kg",
                        emptyText = "Log sets for $activeExercise (or an alias like 'DB Bench') to track progression."
                    )

                    if (aiLoading) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    else if (aiInsight != null) {
                        FirebasePlaceholderBanner(notice = aiInsight.notice)
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                            Text(aiInsight.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }

        item { Text("Recent Training Sets", style = MaterialTheme.typography.titleMedium) }
        if (allLogs.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("No workout logs yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(allLogs.take(15), key = { it.id }) { log ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.exerciseName} • ${log.weightKg} kg (${log.sets}×${log.reps})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${log.dateIso} • ${log.muscleGroup} • [${log.exerciseCanonicalId.ifBlank { "custom" }}]", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteLog(log.id) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete log") }
                    }
                }
            }
        }
    }
}
