package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.TaskTier
import com.example.domain.CompiledScheduleBlueprint
import com.example.domain.StarterProfile
import com.example.ui.theme.SayAmberGold
import com.example.ui.theme.SayEmerald
import com.example.ui.theme.SayOlivePrimary

@Composable
fun OnboardingCompilerDialog(
    preview: CompiledScheduleBlueprint?,
    onSelectStarter: (StarterProfile) -> Unit,
    onCompileRawText: (rawText: String, sleepHours: Float) -> Unit,
    onPublishBlueprint: () -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = اكتب جدولي بنفسي, 1 = قوالب جاهزة اختيارية
    var rawText by remember { mutableStateOf("") }
    var sleepHours by remember { mutableFloatStateOf(7.5f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SayAmberGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ابني جدولك من الصفر", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "اكتب مهامك أو الصقها، وهنصنفها ونفحص التعارضات قبل اعتمادها.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("إغلاق") }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("اكتب جدولي", "قوالب اختيارية").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = mode == idx,
                            onClick = { mode = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (mode == 0) {
                        item {
                            OutlinedTextField(
                                value = rawText,
                                onValueChange = { rawText = it },
                                label = { Text("اكتب كل مهمة في سطر") },
                                placeholder = {
                                    Text("مثال:\nالصلاة في وقتها (ضروري)\nمذاكرة 90 دقيقة (ضروري)\nتمرين جيم أو مشي على التراك\nقراءة 20 دقيقة (اختياري)")
                                },
                                minLines = 5,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ساعات النوم المستهدفة", style = MaterialTheme.typography.bodySmall)
                                Text("${"%.1f".format(sleepHours)} ساعة", style = MaterialTheme.typography.labelSmall, color = SayAmberGold)
                            }
                            Slider(
                                value = sleepHours,
                                onValueChange = { sleepHours = it },
                                valueRange = 4.5f..10.0f
                            )
                            OutlinedButton(
                                onClick = { onCompileRawText(rawText, sleepHours) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("تحليل ومعاينة الجدول")
                            }
                        }
                    } else {
                        items(StarterProfile.entries) { profile ->
                            val selected = preview?.profileType == profile.id
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) SayOlivePrimary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SayOlivePrimary else MaterialTheme.colorScheme.outline
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectStarter(profile) }
                                    .testTag("starter_profile_${profile.id}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(profile.titleAr, style = MaterialTheme.typography.titleSmall)
                                        if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SayOlivePrimary, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(profile.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    if (preview != null) {
                        item {
                            Text("معاينة: ${preview.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        items(preview.warnings) { w ->
                            val isWarn = w.severity == "WARNING"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isWarn) SayAmberGold.copy(alpha = 0.14f) else SayEmerald.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isWarn) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isWarn) SayAmberGold else SayEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(w.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        val sampleDay = preview.templateTasks.filter { it.dayOfWeek == 1 }
                        items(sampleDay.take(10)) { t ->
                            val tier = TaskTier.entries.firstOrNull { it.name == t.tier } ?: TaskTier.IMPORTANT
                            Text(
                                text = "• [${tier.arabicTitle}] ${t.title}" + if (t.targetMinutes > 0) " (${t.targetMinutes} د)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Button(
                    onClick = onPublishBlueprint,
                    enabled = preview != null && preview.templateTasks.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("publish_blueprint_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اعتماد الجدول والبدء")
                }
            }
        }
    }
}
