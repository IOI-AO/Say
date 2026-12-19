package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
    onAddTemplateTask: (dayOfWeek: Int, tier: TaskTier, title: String, subtitle: String) -> Unit,
    onDeleteTemplateTask: (Long) -> Unit,
    onResetWeeklyTemplate: () -> Unit,
    onExportData: () -> Unit,
    onWipeAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=AI Coach, 1=Weekly Engine, 2=Alerts & Data
    var chatInput by remember { mutableStateOf("") }
    var selectedDow by remember { mutableIntStateOf(6) }
    var showAddTemplateDialog by remember { mutableStateOf(false) }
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
            listOf("AI Coach", "Cycle & Engine", "Alerts & Data").forEachIndexed { idx, label ->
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
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    items(
                                        listOf(
                                            "Weighted productivity summary",
                                            "Sleep, hydration & steps check",
                                            "Review Playbook adjustments",
                                            "Next-cycle rebuild proposal"
                                        )
                                    ) { quick ->
                                        AssistChip(
                                            onClick = { onAskCompanion(quick) },
                                            label = { Text(quick) },
                                            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        )
                                    }
                                }
                                IconButton(onClick = onClearAiHistory) { Icon(Icons.Default.DeleteOutline, contentDescription = "Clear thread") }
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
                                    modifier = Modifier.fillMaxWidth(0.88f)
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
                            placeholder = { Text("Ask Sa'y Analytics Companion...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { onAskCompanion(chatInput); chatInput = "" },
                            enabled = chatInput.isNotBlank() && !chatLoading,
                            modifier = Modifier.size(48.dp).testTag("send_ai_chat_button")
                        ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt", tint = SayAmberGold) }
                    }
                }
            }

            1 -> {
                val orderedDays = listOf(6 to "Sat", 7 to "Sun", 1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri")
                val selectedConfig = dayConfigs.firstOrNull { it.dayOfWeek == selectedDow }
                val dayTasks = templateTasks.filter { it.dayOfWeek == selectedDow }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = SayOlivePrimary.copy(alpha = 0.12f)), border = BorderStroke(1.dp, SayOlivePrimary.copy(alpha = 0.4f)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = activeTemplate?.let { "Active Cycle v${it.version}: ${it.title} (Locked until ${it.lockedUntilIso})" } ?: "Active Weekly Template",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text("Structural edits apply cleanly via the Controlled Rebuild / Next-Cycle Compiler.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onOpenOnboarding, modifier = Modifier.weight(1f)) { Text("Rebuild Cycle / Import") }
                                    OutlinedButton(onClick = onResetWeeklyTemplate) { Icon(Icons.Default.RestartAlt, contentDescription = "Reset") }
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
                                    Text(selectedConfig.labelEn, style = MaterialTheme.typography.titleSmall)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Designated Workout Day", style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = selectedConfig.isWorkoutDay, onCheckedChange = { onUpdateDayConfig(selectedConfig.copy(isWorkoutDay = it)) })
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Core Commitment Day (Work/School/Shift)", style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = selectedConfig.isCommitmentDay, onCheckedChange = { onUpdateDayConfig(selectedConfig.copy(isCommitmentDay = it)) })
                                    }
                                    OutlinedButton(onClick = { showAddTemplateDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Default.Add, contentDescription = null); Spacer(modifier = Modifier.width(6.dp)); Text("Add Template Slot")
                                    }
                                }
                            }
                        }
                    }
                    items(dayTasks, key = { it.id }) { tpl ->
                        val tier = TaskTier.entries.firstOrNull { it.name == tpl.tier } ?: TaskTier.IMPORTANT
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${tier.englishTitle} • ${tpl.title}", style = MaterialTheme.typography.titleSmall)
                                    if (tpl.subtitle.isNotBlank()) Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (tier != TaskTier.CRITICAL) {
                                    IconButton(onClick = { onDeleteTemplateTask(tpl.id) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete slot") }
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
                                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.DarkMode, contentDescription = null, tint = SayAmberGold); Spacer(modifier = Modifier.width(8.dp)); Text("Dark-First UI") }
                                    Switch(checked = settings.darkMode, onCheckedChange = onToggleDarkMode)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = SayOlivePrimary); Spacer(modifier = Modifier.width(8.dp)); Text("Scheduled Local Alerts") }
                                    Switch(checked = settings.notificationsEnabled, onCheckedChange = onToggleNotifications)
                                }
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Allow Notifications")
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
                                    Text("Battery Exemption Guide (Reliable Alarms)")
                                }
                            }
                        }
                    }

                    // Privacy & Data Export / Wipe (NFR Security & Privacy)
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Privacy & Data Portability", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onExportData, modifier = Modifier.weight(1f).testTag("export_data_button")) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export JSON")
                                    }
                                    Button(
                                        onClick = { showWipeConfirm = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = SayCrimson.copy(alpha = 0.2f), contentColor = SayCrimson),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Delete All")
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Notification Engine Schedule", style = MaterialTheme.typography.titleMedium) }
                    items(alertCatalog, key = { it.id }) { alert ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alert.title, style = MaterialTheme.typography.titleSmall)
                                    Text(alert.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("%02d:%02d".format(alert.hour, alert.minute), style = MaterialTheme.typography.labelSmall, color = SayAmberGold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTemplateDialog) {
        AddTemplateSlotDialogV6(onDismiss = { showAddTemplateDialog = false }) { tier, title, sub ->
            onAddTemplateTask(selectedDow, tier, title, sub)
            showAddTemplateDialog = false
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Delete All Local Data?") },
            text = { Text("This clears all tasks, workout logs, reflections, and preferences on this device.") },
            confirmButton = {
                Button(
                    onClick = { showWipeConfirm = false; onWipeAllData() },
                    colors = ButtonDefaults.buttonColors(containerColor = SayCrimson)
                ) { Text("Delete Everything") }
            },
            dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AddTemplateSlotDialogV6(onDismiss: () -> Unit, onSave: (TaskTier, String, String) -> Unit) {
    var tier by remember { mutableStateOf(TaskTier.IMPORTANT) }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Weekly Template Slot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskTier.entries.forEach { t -> FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.englishTitle) }) }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Details") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onSave(tier, title, subtitle) }, enabled = title.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
