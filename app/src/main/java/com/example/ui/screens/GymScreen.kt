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
    "بنش دمبل" to "صدر",
    "بنش عالي دمبل" to "صدر",
    "سحب عالي للظهر" to "ظهر",
    "سحب أرضي كابل" to "ظهر",
    "كتف دمبل" to "أكتاف",
    "سكوات" to "أرجل",
    "بايسبس دمبل" to "ذراعين"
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
    var exerciseName by remember { mutableStateOf(selectedExercise ?: "بنش دمبل") }
    var muscleGroup by remember { mutableStateOf("صدر") }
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
        ?: distinctCanonicalGroups.firstOrNull() ?: "بنش دمبل"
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
                    Image(painter = painterResource(id = R.drawable.img_gym_header), contentDescription = "خلفية التمرين", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    Box(modifier = Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xEB0B1117), Color(0x99121212)))))
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isWorkoutDay) SayOlivePrimary.copy(alpha = 0.25f) else SayAmberGold.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (isWorkoutDay) "يوم تمرين مسجل" else "يوم استشفاء • التحليلات جاهزة",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWorkoutDay) SayOlivePrimary else SayAmberGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text("التمرين وتتبع التطور", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(
                            "الأسماء المتشابهة (زي \"بنش دمبل\" أو \"DB Bench\") بتتجمع تلقائياً في منحنى قوة واحد.",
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

        // فحص الأعراض والسلامة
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
                        Text("فحص الحالة قبل التمرين", style = MaterialTheme.typography.titleSmall)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SymptomFlag.entries) { flag ->
                            FilterChip(
                                selected = symptomFlag == flag,
                                onClick = { symptomFlag = flag },
                                label = { Text(flag.labelAr) }
                            )
                        }
                    }
                    if (shouldBlockLifting) {
                        Text(
                            "تنبيه سلامة: فيه دوخة مسجلة — وقّف الأوزان الثقيلة، اشرب مية واستريح شوية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SayCrimson
                        )
                    }
                }
            }
        }

        // تسجيل مجموعة تمرين جديدة
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تسجيل مجموعة تمرين", style = MaterialTheme.typography.titleMedium)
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
                        label = { Text("اسم التمرين (عربي أو إنجليزي)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exerciseName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (previewMatch.confidence >= 0.7f) SayOlivePrimary.copy(alpha = 0.14f) else SayAmberGold.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "التصنيف الموحد: ${previewMatch.canonicalName} (${previewMatch.muscleGroup}) • دقة ${(previewMatch.confidence * 100).toInt()}%" +
                                    if (previewMatch.confidence < 0.7f) " — اسم مخصص" else "",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = weightText, onValueChange = { weightText = it }, label = { Text("الوزن (كجم)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = setsText, onValueChange = { setsText = it }, label = { Text("المجموعات") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = repsText, onValueChange = { repsText = it }, label = { Text("التكرارات") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = notesText, onValueChange = { notesText = it }, label = { Text("ملاحظات / شدة التمرين (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                        Text(if (shouldBlockLifting) "متوقف مؤقتاً (سلامتك أولاً)" else "حفظ المجموعة")
                    }
                }
            }
        }

        // منحنى التطور وتحليل الذكاء الاصطناعي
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
                            Text("تطور: $activeExercise", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = if (deltaKg >= 0f) SayOlivePrimary else SayAmberGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (deltaKg > 0f) "↑ +$deltaKg كجم" else if (deltaKg < 0f) "↓ $deltaKg كجم" else "ثابت / جلسة واحدة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (deltaKg >= 0f) SayOlivePrimary else SayAmberGold
                                )
                            }
                        }
                        OutlinedButton(onClick = onAnalyzeAi) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تحليل ذكي")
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
                        valueSuffix = " كجم",
                        emptyText = "سجّل مجموعات لتمرين $activeExercise عشان يظهر لك منحنى التطور."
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

        item { Text("آخر المجموعات المسجلة", style = MaterialTheme.typography.titleMedium) }
        if (allLogs.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("لسه مفيش تمارين مسجلة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(allLogs.take(15), key = { it.id }) { log ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.exerciseName} • ${log.weightKg} كجم (${log.sets}×${log.reps})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${log.dateIso} • ${log.muscleGroup}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteLog(log.id) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "حذف السجل") }
                    }
                }
            }
        }
    }
}
