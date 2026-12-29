package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.AiMessageEntity
import com.example.data.local.DayConfigEntity
import com.example.data.local.SaySettingsState
import com.example.data.local.ScheduleTemplateEntity
import com.example.data.local.TaskTier
import com.example.data.local.WeeklyTemplateTaskEntity
import com.example.notifications.SayNotificationScheduler
import com.example.ui.components.FirebasePlaceholderBanner
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayCrimson
import com.example.ui.theme.SayOlivePrimary
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateUiState
import com.example.util.DateUtils

@Composable
fun CoachAndScheduleScreen(
    chatMessages: List<AiMessageEntity>,
    chatLoading: Boolean,
    settings: SaySettingsState,
    activeTemplate: ScheduleTemplateEntity?,
    dayConfigs: List<DayConfigEntity>,
    templateTasks: List<WeeklyTemplateTaskEntity>,
    onAskCompanion: (String) -> Unit,
    onClearAiHistory: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onUpdateDayConfig: (DayConfigEntity) -> Unit,
    onAddTemplateTask: (dayOfWeek: Int, tier: TaskTier, title: String, subtitle: String, applyEveryDay: Boolean, targetMinutes: Int) -> Unit,
    onSyncTemplateToToday: () -> Unit = {},
    onDeleteTemplateTask: (Long) -> Unit,
    onResetWeeklyTemplate: () -> Unit,
    onExportData: () -> Unit,
    onWipeAllData: () -> Unit,
    updateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckForUpdates: () -> Unit = {},
    onStartUpdate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=المساعد الذكي, 1=جدولي الأسبوعي, 2=التنبيهات والبيانات
    var chatInput by remember { mutableStateOf("") }
    var selectedDow by remember { mutableIntStateOf(6) }
    var showAddTemplateDialog by remember { mutableStateOf(false) }
    var showClearScheduleConfirm by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    var hasNotifPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) onToggleNotifications(true)
    }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf("المساعد الذكي", "جدولي الأسبوعي", "التنبيهات والبيانات").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                ) { Text(label, maxLines = 1, fontSize = 11.sp) }
            }
        }

        when (activeTab) {
            0 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item { FirebasePlaceholderBanner() }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    items(
                                        listOf(
                                            "أبدأ بإيه دلوقتي؟",
                                            "إمتى الأذان الجاي؟",
                                            "حلّل المشي والجري",
                                            "تحليل النوم والمياه والخطوات",
                                            "تقرير الإنتاجية والأسبوع",
                                            "ليه بفوّت مهام؟"
                                        )
                                    ) { quick ->
                                        AssistChip(
                                            onClick = { onAskCompanion(quick) },
                                            label = { Text(quick) },
                                            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        )
                                    }
                                }
                                IconButton(onClick = onClearAiHistory) { Icon(Icons.Default.DeleteOutline, contentDescription = "مسح المحادثة") }
                            }
                        }
                        items(chatMessages, key = { it.id }) { msg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (msg.isUser) SayOlivePrimary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth(0.90f)
                                ) {
                                    Text(msg.content, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                                }
                            }
                        }
                        if (chatLoading) item { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text("اسأل المساعد أو ابعت مهمة / خطة متعددة الأيام...") },
                            singleLine = false,
                            maxLines = 5,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { onAskCompanion(chatInput); chatInput = "" },
                            enabled = chatInput.isNotBlank() && !chatLoading,
                            modifier = Modifier.size(48.dp).testTag("send_ai_chat_button")
                        ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = SayAmberGold) }
                    }
                }
            }

            1 -> {
                val orderedDays = listOf(6 to "سبت", 7 to "أحد", 1 to "إثنين", 2 to "ثلاثاء", 3 to "أربعاء", 4 to "خميس", 5 to "جمعة")
                val selectedConfig = dayConfigs.firstOrNull { it.dayOfWeek == selectedDow }
                val dayTasks = templateTasks.filter { it.dayOfWeek == selectedDow }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = SayOlivePrimary.copy(alpha = 0.12f)), border = BorderStroke(1.dp, SayOlivePrimary.copy(alpha = 0.4f)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = activeTemplate?.let { "جدولك الحالي (نسخة ${it.version}): ${it.title}" } ?: "ابني جدولك الأسبوعي من الصفر",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "تقدر تكتب جدولك كامل نصياً في المنشئ الذكي، أو تضيف مهامك يوم بيوم من تحت وتطبقها على اليوم.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onOpenOnboarding, modifier = Modifier.weight(1f)) {
                                        Text("كتابة / بناء الجدول", maxLines = 1, fontSize = 12.sp)
                                    }
                                    OutlinedButton(onClick = { showClearScheduleConfirm = true }) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = "مسح الجدول والبدء من الصفر")
                                    }
                                }
                                if (templateTasks.isNotEmpty()) {
                                    OutlinedButton(onClick = onSyncTemplateToToday, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("تطبيق مهام الجدول على اليوم")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(orderedDays) { (dow, short) ->
                                FilterChip(selected = selectedDow == dow, onClick = { selectedDow = dow }, label = { Text(short) })
                            }
                        }
                    }
                    if (selectedConfig != null) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(selectedConfig.labelAr.ifBlank { selectedConfig.labelEn }, style = MaterialTheme.typography.titleSmall)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("يوم تمرين / رياضة", style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = selectedConfig.isWorkoutDay, onCheckedChange = { onUpdateDayConfig(selectedConfig.copy(isWorkoutDay = it)) })
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("يوم التزام أساسي (دراسة / عمل)", style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = selectedConfig.isCommitmentDay, onCheckedChange = { onUpdateDayConfig(selectedConfig.copy(isCommitmentDay = it)) })
                                    }
                                    OutlinedButton(onClick = { showAddTemplateDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إضافة مهمة للجدول")
                                    }
                                }
                            }
                        }
                    }
                    if (dayTasks.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "اليوم ده فاضي — اضغط «إضافة مهمة للجدول» أو «كتابة / بناء الجدول» عشان ترتب يومك على مزاجك.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(dayTasks, key = { it.id }) { tpl ->
                            val tier = TaskTier.entries.firstOrNull { it.name == tpl.tier } ?: TaskTier.IMPORTANT
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${tier.arabicTitle} • ${tpl.title}", style = MaterialTheme.typography.titleSmall)
                                        val meta = buildString {
                                            if (tpl.subtitle.isNotBlank()) append(tpl.subtitle)
                                            if (tpl.targetMinutes > 0) {
                                                if (isNotEmpty()) append(" • ")
                                                append("${tpl.targetMinutes} دقيقة")
                                            }
                                        }
                                        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteTemplateTask(tpl.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف المهمة من الجدول")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val alertCatalog = remember(settings.selectedCityId) { SayNotificationScheduler.buildAlertCatalog(cityId = settings.selectedCityId) }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.DarkMode, contentDescription = null, tint = SayAmberGold); Spacer(modifier = Modifier.width(8.dp)); Text("الوضع الداكن") }
                                    Switch(checked = settings.darkMode, onCheckedChange = onToggleDarkMode)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = SayOlivePrimary); Spacer(modifier = Modifier.width(8.dp)); Text("التنبيهات التلقائية (الأذان والروتين)") }
                                    Switch(checked = settings.notificationsEnabled, onCheckedChange = onToggleNotifications)
                                }
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("السماح بالإشعارات")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إعدادات البطارية (لضمان دقة الأذان)")
                                }
                            }
                        }
                    }

                    // تحديثات التطبيق التلقائية من GitHub
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (updateState.availableUpdate != null) SayAmberGold else MaterialTheme.colorScheme.outline
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().testTag("app_updates_card")
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = SayAmberGold)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("تحديثات التطبيق المباشرة", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    text = "الإصدار الحالي: ${updateState.currentVersionName} (بناء ${updateState.currentVersionCode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                updateState.statusMessage?.let { msg ->
                                    Text(msg, style = MaterialTheme.typography.bodySmall, color = SayOlivePrimary)
                                }
                                updateState.errorMessage?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = SayCrimson)
                                }
                                if (updateState.isDownloading) {
                                    LinearProgressIndicator(
                                        progress = { updateState.downloadProgress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onCheckForUpdates,
                                        enabled = !updateState.isChecking && !updateState.isDownloading,
                                        modifier = Modifier.weight(1f).testTag("check_updates_button")
                                    ) {
                                        if (updateState.isChecking) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("فحص التحديثات", maxLines = 1, fontSize = 12.sp)
                                    }
                                    if (updateState.availableUpdate != null) {
                                        Button(
                                            onClick = {
                                                if (updateState.needsInstallPermission) {
                                                    AppUpdateManager.openInstallPermissionSettings(context)
                                                } else {
                                                    onStartUpdate()
                                                }
                                            },
                                            enabled = !updateState.isDownloading,
                                            modifier = Modifier.weight(1f).testTag("install_update_button")
                                        ) {
                                            Text(
                                                if (updateState.needsInstallPermission) "السماح بالتثبيت" else "تحديث الآن",
                                                maxLines = 1,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("الخصوصية وإدارة البيانات", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onExportData, modifier = Modifier.weight(1f).testTag("export_data_button")) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("تصدير نسخة")
                                    }
                                    Button(
                                        onClick = { showWipeConfirm = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = SayCrimson.copy(alpha = 0.2f), contentColor = SayCrimson),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("مسح الكل")
                                    }
                                }
                            }
                        }
                    }

                    item { Text("جدول التنبيهات المفعّل (تحديث تلقائي)", style = MaterialTheme.typography.titleMedium) }
                    items(alertCatalog, key = { it.id }) { alert ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alert.title, style = MaterialTheme.typography.titleSmall)
                                    Text(alert.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    DateUtils.formatTime12h(alert.hour, alert.minute),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SayAmberGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTemplateDialog) {
        AddTemplateSlotDialogV6(onDismiss = { showAddTemplateDialog = false }) { tier, title, sub, everyDay, mins ->
            onAddTemplateTask(selectedDow, tier, title, sub, everyDay, mins)
            showAddTemplateDialog = false
        }
    }

    if (showClearScheduleConfirm) {
        AlertDialog(
            onDismissRequest = { showClearScheduleConfirm = false },
            title = { Text("مسح الجدول والبدء من الصفر؟") },
            text = { Text("سيتم مسح كل مهام الجدول الأسبوعي الحالي عشان تبني جدولك الجديد بحرية.") },
            confirmButton = {
                Button(
                    onClick = { showClearScheduleConfirm = false; onResetWeeklyTemplate() },
                    colors = ButtonDefaults.buttonColors(containerColor = SayCrimson)
                ) { Text("مسح الجدول") }
            },
            dismissButton = { TextButton(onClick = { showClearScheduleConfirm = false }) { Text("إلغاء") } }
        )
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("مسح جميع البيانات المحلية؟") },
            text = { Text("سيتم حذف جميع المهام وسجلات التمرين والمشي والمراجعات والإعدادات من هذا الجهاز.") },
            confirmButton = {
                Button(
                    onClick = { showWipeConfirm = false; onWipeAllData() },
                    colors = ButtonDefaults.buttonColors(containerColor = SayCrimson)
                ) { Text("مسح الكل") }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun AddTemplateSlotDialogV6(
    onDismiss: () -> Unit,
    onSave: (TaskTier, String, String, Boolean, Int) -> Unit
) {
    var tier by remember { mutableStateOf(TaskTier.CRITICAL) }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var minutesText by remember { mutableStateOf("") }
    var applyEveryDay by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مهمة للجدول الأسبوعي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TaskTier.entries) { t ->
                        FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.arabicTitle) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم المهمة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("تفاصيل (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit) },
                    label = { Text("مدة التركيز بالدقائق (اختياري)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { applyEveryDay = !applyEveryDay }
                ) {
                    Checkbox(checked = applyEveryDay, onCheckedChange = { applyEveryDay = it })
                    Text("تكرار يومياً (كل أيام الأسبوع)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(tier, title, subtitle, applyEveryDay, minutesText.toIntOrNull() ?: 0) },
                enabled = title.isNotBlank()
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
