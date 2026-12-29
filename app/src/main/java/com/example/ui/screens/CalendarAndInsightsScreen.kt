package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CalendarEventEntity
import com.example.data.local.DailyReflectionEntity
import com.example.data.local.FailureReason
import com.example.data.local.SleepLogEntity
import com.example.data.local.StudyPlanEntity
import com.example.data.local.StudyPlanItemEntity
import com.example.data.repository.DailyOverviewStats
import com.example.data.repository.DayStatusColor
import com.example.domain.StudyPlanParser
import com.example.ui.components.ChartPoint
import com.example.ui.components.SayLineChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayCrimson
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayOlivePrimary
import com.example.ui.theme.SayYellowModerate
import com.example.util.DateUtils

private fun categoryArabicLabel(code: String): String = when (code.uppercase()) {
    "EXAM" -> "امتحان"
    "MEDICAL" -> "طبي"
    "DEADLINE" -> "موعد تسليم"
    else -> code
}

@Composable
fun CalendarAndInsightsScreen(
    selectedDateIso: String,
    calendarYear: Int,
    calendarMonthZeroBased: Int,
    monthStats: Map<String, DailyOverviewStats>,
    last14DaysStats: List<DailyOverviewStats>,
    allEvents: List<CalendarEventEntity>,
    recentSleepLogs: List<SleepLogEntity>,
    allReflections: List<DailyReflectionEntity>,
    onSelectDate: (String) -> Unit,
    onChangeMonth: (Int) -> Unit,
    onAddEvent: (dateIso: String, title: String, timeLabel: String, category: String, notes: String) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onTogglePinPlaybook: (dateIso: String, pinned: Boolean) -> Unit,
    studyPlans: List<StudyPlanEntity> = emptyList(),
    studyPlanItems: List<StudyPlanItemEntity> = emptyList(),
    initialTab: Int = 0,
    onConsumeInitialTab: () -> Unit = {},
    onCreateStudyPlan: (title: String, startDateIso: String, rawDaysText: String, notes: String) -> Unit = { _, _, _, _ -> },
    onAddStudyPlanDay: (StudyPlanEntity, Int, String, String) -> Unit = { _, _, _, _ -> },
    onToggleStudyPlanItem: (StudyPlanItemEntity) -> Unit = {},
    onDeleteStudyPlanItem: (Long) -> Unit = {},
    onDeleteStudyPlan: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 3)) } // 0=التقويم, 1=الخطط, 2=التحليلات, 3=الدليل
    var calendarMode by remember { mutableIntStateOf(0) } // 0=شهري, 1=أسبوعي, 2=الأجندة
    var playbookSearch by remember { mutableStateOf("") }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var showCreatePlanDialog by remember { mutableStateOf(false) }
    var addDayTargetPlan by remember { mutableStateOf<StudyPlanEntity?>(null) }
    var deleteConfirmPlan by remember { mutableStateOf<StudyPlanEntity?>(null) }
    val expandedPlanIds = remember { mutableStateMapOf<Long, Boolean>() }

    LaunchedEffect(initialTab) {
        if (initialTab != 0) {
            activeTab = initialTab.coerceIn(0, 3)
            onConsumeInitialTab()
        }
    }

    val monthDates = remember(calendarYear, calendarMonthZeroBased) { DateUtils.monthDates(calendarYear, calendarMonthZeroBased) }
    val startOffset = remember(calendarYear, calendarMonthZeroBased) { DateUtils.firstWeekdayOffsetSaturdayStart(calendarYear, calendarMonthZeroBased) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf("التقويم", "الخطط", "التحليلات", "الدليل")
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("calendar_tab_$idx")
                    ) { Text(label, maxLines = 1, fontSize = 11.sp) }
                }
            }
        }

        when (activeTab) {
            0 -> {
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onChangeMonth(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "الشهر السابق") }
                                    Text(DateUtils.monthYearTitle(calendarYear, calendarMonthZeroBased), style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { onChangeMonth(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "الشهر التالي") }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("شهري", "أسبوعي", "الأجندة").forEachIndexed { i, label ->
                                    FilterChip(selected = calendarMode == i, onClick = { calendarMode = i }, label = { Text(label) })
                                }
                            }

                            when (calendarMode) {
                                1 -> {
                                    val weekDates = DateUtils.lastNDates(7, selectedDateIso)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(weekDates) { d ->
                                            val stat = monthStats[d]
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = statusBgColor(stat?.statusColor ?: DayStatusColor.EMPTY),
                                                border = if (d == selectedDateIso) BorderStroke(2.dp, SayAmberGold) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                modifier = Modifier.width(64.dp).clickable { onSelectDate(d) }
                                            ) {
                                                Column(modifier = Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(DateUtils.shortDayLabel(d), style = MaterialTheme.typography.labelSmall)
                                                    Text("${stat?.productivityPercent ?: 0}%", style = MaterialTheme.typography.labelSmall, color = SayOlivePrimary)
                                                }
                                            }
                                        }
                                    }
                                }
                                2 -> {
                                    val agendaEvents = allEvents.sortedBy { it.dateIso }
                                    if (agendaEvents.isEmpty()) {
                                        Text("مفيش مواعيد مسجلة حالياً.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        agendaEvents.forEach { ev ->
                                            Text("• ${ev.dateIso} (${ev.timeLabel}): ${ev.title} [${categoryArabicLabel(ev.category)}]", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                else -> {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        listOf("سبت", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة").forEach { wd ->
                                            Text(wd, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                        }
                                    }
                                    val cells: List<String?> = List(startOffset) { null } + monthDates
                                    cells.chunked(7).forEach { row ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            for (i in 0 until 7) {
                                                val dateIso = row.getOrNull(i)
                                                if (dateIso == null) {
                                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                                } else {
                                                    val stat = monthStats[dateIso]
                                                    val isSel = dateIso == selectedDateIso
                                                    val hasEvent = allEvents.any { it.dateIso == dateIso }
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f).aspectRatio(1f)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(statusBgColor(stat?.statusColor ?: DayStatusColor.EMPTY))
                                                            .border(if (isSel) 2.dp else 1.dp, if (isSel) SayAmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                                            .clickable { onSelectDate(dateIso) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text(DateUtils.dayOfMonthNumber(dateIso).toString(), fontFamily = JetBrainsMonoFontFamily, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp)
                                                            if (hasEvent) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(SayAmberGold))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                LegendDot(SayEmerald, "مكتمل")
                                LegendDot(SayYellowModerate, "متوسط")
                                LegendDot(SayCrimson, "فائت")
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("المواعيد الفردية (تُضاف للمستوى 2)", style = MaterialTheme.typography.titleMedium)
                            Text("اليوم المختار: $selectedDateIso", style = MaterialTheme.typography.bodySmall, color = SayAmberGold)
                        }
                        Button(onClick = { showAddEventDialog = true }, modifier = Modifier.testTag("add_calendar_event_button")) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إضافة")
                        }
                    }
                }
                if (allEvents.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("أضف امتحانات، مشاوير، أو مواعيد تسليم هنا وهتظهر لك تلقائياً في المستوى الثاني لهذا اليوم فقط.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(allEvents, key = { it.id }) { ev ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${ev.dateIso} • ${ev.timeLabel} • ${categoryArabicLabel(ev.category)}", style = MaterialTheme.typography.bodySmall, color = SayAmberGold)
                                }
                                IconButton(onClick = { onDeleteEvent(ev.id) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الموعد") }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SayEmerald.copy(alpha = 0.1f)),
                        border = BorderStroke(1.dp, SayEmerald.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.PlaylistAddCheck, contentDescription = null, tint = SayEmerald)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("خطط المراجعة متعددة الأيام", style = MaterialTheme.typography.titleMedium, color = SayEmerald)
                                }
                                Button(
                                    onClick = { showCreatePlanDialog = true },
                                    modifier = Modifier.height(48.dp).testTag("create_study_plan_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("خطة جديدة", maxLines = 1, fontSize = 12.sp)
                                }
                            }
                            Text(
                                text = "دي منفصلة عن المهام اليومية المتكررة. كل يوم في الخطة ليه مهمة محددة لوحده وبتظهرلك في صفحة اليوم في تاريخها بس.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (studyPlans.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth().testTag("empty_study_plans_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.PlaylistAddCheck,
                                    contentDescription = null,
                                    tint = SayAmberGold,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text("مفيش خطط مراجعة حالياً", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "تقدر تعمل خطة يدوي وتلصق جدول الأيام سطر بسطر، أو تبعت الجدول للمساعد الذكي وهو يضيفهولك هنا تلقائي.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = { showCreatePlanDialog = true },
                                    modifier = Modifier.height(48.dp).testTag("create_first_plan_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إنشاء خطة جديدة")
                                }
                            }
                        }
                    }
                } else {
                    items(studyPlans, key = { it.id }) { plan ->
                        val itemsForPlan = studyPlanItems
                            .filter { it.planId == plan.id }
                            .sortedBy { it.dayNumber }
                        val doneCount = itemsForPlan.count { it.isCompleted }
                        val totalCount = itemsForPlan.size
                        val isExpanded = expandedPlanIds[plan.id] ?: true
                        val progress = if (totalCount > 0) doneCount.toFloat() / totalCount else 0f

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().testTag("study_plan_card_${plan.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedPlanIds[plan.id] = !isExpanded },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(plan.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "تبدأ: ${plan.startDateIso} • $doneCount من $totalCount يوم مكتمل",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SayAmberGold
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { deleteConfirmPlan = plan },
                                            modifier = Modifier.size(48.dp).testTag("delete_plan_${plan.id}")
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الخطة", tint = SayCrimson)
                                        }
                                        IconButton(
                                            onClick = { expandedPlanIds[plan.id] = !isExpanded },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = if (isExpanded) "إخفاء الأيام" else "عرض الأيام"
                                            )
                                        }
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = SayEmerald
                                )

                                if (plan.notes.isNotBlank()) {
                                    Text(
                                        text = plan.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (isExpanded) {
                                    if (itemsForPlan.isEmpty()) {
                                        Text(
                                            "مفيش أيام في الخطة دي لسه. اضغط \"إضافة يوم\" تحت.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        itemsForPlan.forEach { dayItem ->
                                            val isToday = dayItem.dateIso == DateUtils.todayIso()
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isToday) SayAmberGold.copy(alpha = 0.1f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        dayItem.isCompleted -> SayEmerald.copy(alpha = 0.35f)
                                                        isToday -> SayAmberGold.copy(alpha = 0.55f)
                                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onToggleStudyPlanItem(dayItem) }
                                                    .testTag("plan_day_item_${dayItem.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (dayItem.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                        contentDescription = if (dayItem.isCompleted) "مكتمل" else "غير مكتمل",
                                                        tint = if (dayItem.isCompleted) SayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "اليوم ${dayItem.dayNumber} • ${dayItem.dateIso}" + if (isToday) " (النهارده)" else "",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isToday) SayAmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = dayItem.title,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            textDecoration = if (dayItem.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                        )
                                                        if (dayItem.details.isNotBlank()) {
                                                            Text(
                                                                text = dayItem.details,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = { onDeleteStudyPlanItem(dayItem.id) },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف اليوم", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { addDayTargetPlan = plan },
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_day_to_plan_${plan.id}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إضافة يوم جديد للخطة")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Insights, contentDescription = null, tint = SayOlivePrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("الإنتاجية الموزونة (آخر 14 يوم)", style = MaterialTheme.typography.titleMedium)
                            }
                            Text("المعادلة: الضروري (×3)، المهم (×2)، الإضافي (×1). المهام المعفاة مستبعدة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val pts = last14DaysStats.filter { it.totalTasks > 0 }.map { ChartPoint(DateUtils.shortDayLabel(it.dateIso), it.productivityPercent.toFloat()) }
                            SayLineChart(pts, SayOlivePrimary, "%", "أنجز مهامك عشان يظهر لك منحنى الإنتاجية.")
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("سجل الصحة (النوم • المياه • الخطوات)", style = MaterialTheme.typography.titleMedium)
                            if (recentSleepLogs.isEmpty()) {
                                Text("سجّل نومك والمياه والخطوات من صفحة اليوم عشان تبدأ المتابعة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                recentSleepLogs.forEach { log ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${log.dateIso} • ${log.hydrationMl} مل • ${log.steps} خطوة", style = MaterialTheme.typography.bodySmall)
                                        Text(DateUtils.formatDurationHoursMins(log.durationMinutes), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SayAmberGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = SayAmberGold.copy(alpha = 0.12f)), border = BorderStroke(1.dp, SayAmberGold.copy(alpha = 0.45f)), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("دليل التعديلات والمراجعات", style = MaterialTheme.typography.titleMedium, color = SayAmberGold)
                            Text("أرشيف تقدر تبحث فيه عن الأسباب والتعديلات اليومية اللي كتبتها في المراجعة المسائية.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = playbookSearch,
                        onValueChange = { playbookSearch = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("ابحث في التعديلات أو الأسباب") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val filtered = allReflections.filter {
                    it.singleAdjustment.isNotBlank() &&
                        (playbookSearch.isBlank() ||
                            it.singleAdjustment.contains(playbookSearch, ignoreCase = true) ||
                            it.failureReason.contains(playbookSearch, ignoreCase = true) ||
                            it.missedSummary.contains(playbookSearch, ignoreCase = true))
                }
                if (filtered.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Text("مفيش تعديلات مسجلة لسه.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                        }
                    }
                } else {
                    items(filtered, key = { it.dateIso }) { ref ->
                        val reason = FailureReason.entries.firstOrNull { it.name == ref.failureReason } ?: FailureReason.NONE
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, if (ref.pinnedToPlaybook) SayAmberGold.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${ref.dateIso} • ${reason.arabicLabel}", style = MaterialTheme.typography.labelSmall, color = SayAmberGold)
                                    IconButton(onClick = { onTogglePinPlaybook(ref.dateIso, !ref.pinnedToPlaybook) }) {
                                        Icon(if (ref.pinnedToPlaybook) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = "تثبيت التعديل", tint = if (ref.pinnedToPlaybook) SayAmberGold else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(ref.singleAdjustment, style = MaterialTheme.typography.titleSmall)
                                if (ref.missedSummary.isNotBlank()) {
                                    Text("الفائت: ${ref.missedSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEventDialog) {
        AddCalendarEventDialogV6(selectedDateIso, onDismiss = { showAddEventDialog = false }) { date, title, time, cat, notes ->
            onAddEvent(date, title, time, cat, notes)
            showAddEventDialog = false
        }
    }

    if (showCreatePlanDialog) {
        CreateStudyPlanDialog(
            defaultStartDateIso = selectedDateIso,
            onDismiss = { showCreatePlanDialog = false },
            onCreate = { title, startDate, rawDays, notes ->
                onCreateStudyPlan(title, startDate, rawDays, notes)
                showCreatePlanDialog = false
            }
        )
    }

    addDayTargetPlan?.let { targetPlan ->
        val nextDayNum = (studyPlanItems.filter { it.planId == targetPlan.id }.maxOfOrNull { it.dayNumber } ?: 0) + 1
        AddStudyPlanDayDialog(
            planTitle = targetPlan.title,
            defaultDayNumber = nextDayNum,
            onDismiss = { addDayTargetPlan = null },
            onAdd = { dayNumber, title, details ->
                onAddStudyPlanDay(targetPlan, dayNumber, title, details)
                addDayTargetPlan = null
            }
        )
    }

    deleteConfirmPlan?.let { planToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPlan = null },
            title = { Text("حذف خطة المراجعة؟") },
            text = { Text("هتتمسح خطة \"${planToDelete.title}\" بكل الأيام بتاعتها.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteStudyPlan(planToDelete.id)
                    deleteConfirmPlan = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPlan = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun statusBgColor(status: DayStatusColor): Color = when (status) {
    DayStatusColor.COMPLETE -> SayEmerald.copy(alpha = 0.25f)
    DayStatusColor.MODERATE -> SayYellowModerate.copy(alpha = 0.24f)
    DayStatusColor.MISSED -> SayCrimson.copy(alpha = 0.24f)
    DayStatusColor.EMPTY -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AddCalendarEventDialogV6(defaultDateIso: String, onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var dateIso by remember { mutableStateOf(defaultDateIso) }
    var title by remember { mutableStateOf("") }
    var timeLabel by remember { mutableStateOf("20:00") }
    var category by remember { mutableStateOf("DEADLINE") }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة موعد جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("التاريخ (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الموعد (مثال: امتحان / مشوار)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timeLabel, onValueChange = { timeLabel = it }, label = { Text("الوقت") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DEADLINE" to "موعد", "EXAM" to "امتحان", "MEDICAL" to "طبي").forEach { (code, label) ->
                        FilterChip(selected = category == code, onClick = { category = code }, label = { Text(label) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onSave(dateIso, title, timeLabel, category, notes) }, enabled = title.isNotBlank() && dateIso.length == 10) { Text("حفظ في المستوى 2") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CreateStudyPlanDialog(
    defaultStartDateIso: String,
    onDismiss: () -> Unit,
    onCreate: (title: String, startDateIso: String, rawDaysText: String, notes: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var startDateIso by remember { mutableStateOf(defaultStartDateIso) }
    var notes by remember { mutableStateOf("") }
    var rawDaysText by remember { mutableStateOf("") }
    val parsedPreview = remember(rawDaysText) { StudyPlanParser.parseLinesToDays(rawDaysText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء خطة مراجعة جديدة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم الخطة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("plan_title_input")
                )
                OutlinedTextField(
                    value = startDateIso,
                    onValueChange = { startDateIso = it },
                    label = { Text("تاريخ البداية (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظة قصيرة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rawDaysText,
                    onValueChange = { rawDaysText = it },
                    label = { Text("جدول الأيام (كل يوم في سطر)") },
                    placeholder = { Text("اليوم 1: المهمة الأولى\nاليوم 2: المهمة الثانية | تفاصيل") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth().testTag("plan_days_input")
                )
                Text(
                    text = if (parsedPreview.isEmpty()) {
                        "اكتب كل يوم في سطر جديد (ممكن تستخدم \"اليوم 1:\" أو رقم أو بدون)."
                    } else {
                        "تم التعرف على ${parsedPreview.size} يوم جاهزين للحفظ."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (parsedPreview.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else SayEmerald
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, startDateIso, rawDaysText, notes) },
                enabled = title.isNotBlank() && startDateIso.length == 10 && parsedPreview.isNotEmpty(),
                modifier = Modifier.testTag("confirm_create_plan_button")
            ) {
                Text("حفظ الخطة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun AddStudyPlanDayDialog(
    planTitle: String,
    defaultDayNumber: Int,
    onDismiss: () -> Unit,
    onAdd: (dayNumber: Int, title: String, details: String) -> Unit
) {
    var dayText by remember { mutableStateOf(defaultDayNumber.toString()) }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة يوم — $planTitle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { dayText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("رقم اليوم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("مهمة اليوم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("تفاصيل إضافية (اختياري)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd((dayText.toIntOrNull() ?: defaultDayNumber).coerceAtLeast(1), title, details) },
                enabled = title.isNotBlank()
            ) {
                Text("إضافة اليوم")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
