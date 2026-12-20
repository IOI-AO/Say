package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FocusPrayerPolicy
import com.example.data.local.FocusSessionEntity
import com.example.data.local.SaySettingsState
import com.example.focus.FocusStateHolder
import com.example.prayer.DailyPrayerSchedule
import com.example.prayer.SupportedPrayerCities
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayDeepNavy
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayOlivePrimary
import com.example.util.DateUtils
import kotlin.math.roundToInt

private data class DistractionCategoryApp(val pkg: String, val label: String)

private val DISTRACTION_APPS = listOf(
    DistractionCategoryApp("com.google.android.youtube", "تطبيقات الفيديو (يوتيوب)"),
    DistractionCategoryApp("com.instagram.android", "انستجرام"),
    DistractionCategoryApp("com.zhiliaoapp.musically", "الفيديوهات القصيرة (تيك توك)"),
    DistractionCategoryApp("com.facebook.katana", "فيسبوك"),
    DistractionCategoryApp("com.twitter.android", "إكس / الأخبار"),
    DistractionCategoryApp("com.snapchat.android", "سناب شات")
)

@Composable
fun FocusAndPrayerScreen(
    settings: SaySettingsState,
    prayerSchedule: DailyPrayerSchedule,
    recentSessions: List<FocusSessionEntity>,
    onStartStudyFocus: (subject: String, minutes: Int) -> Unit,
    onStartDhuhrLock: () -> Unit,
    onToggleBlockedPkg: (String) -> Unit,
    onSyncPrayers: () -> Unit,
    onSelectCity: (String) -> Unit,
    onUpdateLockMinutes: (Int) -> Unit,
    onUpdateConflictPolicy: (FocusPrayerPolicy) -> Unit,
    onPickAdhanUri: (uri: String?, name: String) -> Unit,
    onPreviewAdhan: () -> Unit,
    onStopAdhan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSubject by remember { mutableStateOf("تركيز عميق") }
    var durationMinutes by remember { mutableIntStateOf(settings.focusPresetMinutes) }
    val hasUsageAccess = FocusStateHolder.hasUsageStatsPermission(context)
    val hasDndAccess = FocusStateHolder.hasDndPermission(context)

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "نغمة أذان مخصصة"
            onPickAdhanUri(uri.toString(), name)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. مؤقت التركيز وحجب المشتتات
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = SayOlivePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("مؤقت التركيز وحجب المشتتات", style = MaterialTheme.typography.titleLarge)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("تركيز عميق", "مذاكرة", "بومودورو").forEach { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = {
                                    selectedSubject = subj
                                    if (subj == "بومودورو") durationMinutes = 25
                                },
                                label = { Text(subj) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("مدة الجلسة", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "$durationMinutes دقيقة",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = SayOlivePrimary
                        )
                    }

                    Slider(
                        value = durationMinutes.toFloat(),
                        onValueChange = { durationMinutes = (it / 5f).roundToInt() * 5 },
                        valueRange = 25f..150f
                    )

                    Text("سياسة التعارض بين التركيز ووقت الصلاة:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FocusPrayerPolicy.entries) { policy ->
                            FilterChip(
                                selected = settings.focusPrayerPolicy == policy,
                                onClick = { onUpdateConflictPolicy(policy) },
                                label = { Text(policy.label) }
                            )
                        }
                    }

                    Surface(shape = RoundedCornerShape(12.dp), color = SayEmerald.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = SayEmerald, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "استثناء المكالمات: المكالمات الهاتفية والطوارئ تفضل شغالة دايماً أثناء القفل.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Button(
                        onClick = { onStartStudyFocus(selectedSubject, durationMinutes) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_focus_timer_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ابدأ $selectedSubject ($durationMinutes دقيقة)")
                    }
                }
            }
        }

        // 2. الصلاحيات والتطبيقات المحجوبة
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("صلاحيات الحجب والهدوء", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "يستخدم التطبيق صلاحية معرفة الاستخدام ووضع عدم الإزعاج فقط وقت جلسة التركيز أو الصلاة لحمايتك من المشتتات، بدون جمع أي بيانات شخصية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionActionRow("صلاحية استخدام التطبيقات (درع الحجب)", hasUsageAccess) { FocusStateHolder.openUsageAccessSettings(context) }
                    PermissionActionRow("وضع عدم الإزعاج (مع استثناء المكالمات)", hasDndAccess) { FocusStateHolder.openDndAccessSettings(context) }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("التطبيقات المحجوبة أثناء التركيز:", style = MaterialTheme.typography.labelLarge)
                    DISTRACTION_APPS.forEach { app ->
                        val checked = app.pkg in settings.blockedPackages
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onToggleBlockedPkg(app.pkg) }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggleBlockedPkg(app.pkg) })
                            Text(app.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // 3. مواقيت الصلاة التلقائية (أسيوط افتراضياً)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SayDeepNavy),
                border = BorderStroke(1.dp, SayAmberGold.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Mosque, contentDescription = null, tint = SayAmberGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(prayerSchedule.cityLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    text = "${prayerSchedule.sourceLabel} • التوقيت: ${if (prayerSchedule.isDstActive) "صيفي (+1 ساعة)" else "شتوي قياسي"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                        OutlinedButton(onClick = onSyncPrayers) {
                            Icon(Icons.Default.Sync, contentDescription = "تحديث الآن", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تحديث")
                        }
                    }

                    Text(
                        text = "المواقيت بتتحدث لوحدها تلقائياً مع فتح التطبيق، وتغيير اليوم، وكل 30 دقيقة، وتحديث المنبهات تلقائياً.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SayEmerald
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SupportedPrayerCities.all) { city ->
                            FilterChip(
                                selected = settings.selectedCityId == city.id,
                                onClick = { onSelectCity(city.id) },
                                label = { Text(city.nameAr) }
                            )
                        }
                    }

                    prayerSchedule.prayers.forEach { p ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = p.nameAr,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (p.nameEn == "Dhuhr") SayAmberGold else Color.White
                            )
                            Text(
                                text = p.time24,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (p.nameEn == "Dhuhr") SayAmberGold else Color(0xFFE2E8F0)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("مدة قفل وقت الصلاة", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Text("${settings.prayerLockMinutes} دقيقة", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = SayAmberGold)
                    }
                    Slider(
                        value = settings.prayerLockMinutes.toFloat(),
                        onValueChange = { onUpdateLockMinutes(it.roundToInt()) },
                        valueRange = 10f..30f
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اختيار صوت الأذان", maxLines = 1)
                        }
                        OutlinedButton(onClick = onPreviewAdhan) { Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل تجربة الصوت") }
                        OutlinedButton(onClick = onStopAdhan) { Icon(Icons.Default.Stop, contentDescription = "إيقاف الصوت") }
                    }
                    Text("صوت التنبيه: ${settings.adhanDisplayName}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))

                    Button(
                        onClick = onStartDhuhrLock,
                        colors = ButtonDefaults.buttonColors(containerColor = SayAmberGold, contentColor = SayDeepNavy),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("activate_dhuhr_lock_button")
                    ) {
                        Icon(Icons.Default.LockClock, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تفعيل قفل الصلاة (${settings.prayerLockMinutes} د)")
                    }
                }
            }
        }

        if (recentSessions.isNotEmpty()) {
            item { Text("أحدث جلسات التركيز", style = MaterialTheme.typography.titleMedium) }
            items(recentSessions.take(5), key = { it.id }) { session ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${session.subject} • ${session.completedMinutes}/${session.plannedMinutes} دقيقة", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${session.dateIso} • ${DateUtils.formatTimestampShort(session.startedAtMs)} • تم صد ${session.blockedAttempts} محاولة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            if (session.wasCompleted) Icons.Default.CheckCircle else Icons.Default.DoNotDisturbOn,
                            contentDescription = null,
                            tint = if (session.wasCompleted) SayOlivePrimary else SayAmberGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(title: String, granted: Boolean, onOpenSettings: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    if (granted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = if (granted) SayEmerald else SayAmberGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.bodySmall)
            }
            if (!granted) OutlinedButton(onClick = onOpenSettings) { Text("تفعيل") }
            else Text("مفعّلة", style = MaterialTheme.typography.labelSmall, color = SayEmerald)
        }
    }
}
