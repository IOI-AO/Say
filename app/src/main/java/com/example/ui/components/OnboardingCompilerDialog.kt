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
    var mode by remember { mutableIntStateOf(0) } // 0 = Starter Blueprint, 1 = Paste Schedule Text
    var rawText by remember { mutableStateOf("Prayer on time (critical)\nDeep work session 90m\nHydration & vitamins\nWorkout 60m\nOptional reading 20m") }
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
                        Text("Schedule Compiler • بناء الجدول", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Preview & validate conflicts before locking the active cycle.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                FirebasePlaceholderBanner(
                    notice = "Local Compiler Mode — Deterministic conflict validator active (connect Firebase for LLM parsing)."
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Starter Templates", "Paste Schedule").forEachIndexed { idx, label ->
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
                                        Text("${profile.titleEn} • ${profile.titleAr}", style = MaterialTheme.typography.titleSmall)
                                        if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SayOlivePrimary, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(profile.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        item {
                            OutlinedTextField(
                                value = rawText,
                                onValueChange = { rawText = it },
                                label = { Text("Paste commitments (one per line)") },
                                minLines = 4,
                                maxLines = 7,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Target sleep window", style = MaterialTheme.typography.bodySmall)
                                Text("${"%.1f".format(sleepHours)} hrs", style = MaterialTheme.typography.labelSmall, color = SayAmberGold)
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
                                Text("Validate & Preview Blueprint")
                            }
                        }
                    }

                    if (preview != null) {
                        item {
                            Text("Validation Preview • ${preview.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                        items(sampleDay.take(8)) { t ->
                            val tier = TaskTier.entries.firstOrNull { it.name == t.tier } ?: TaskTier.IMPORTANT
                            Text(
                                text = "• [${tier.englishTitle}] ${t.title}" + if (t.targetMinutes > 0) " (${t.targetMinutes}m)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Button(
                    onClick = onPublishBlueprint,
                    enabled = preview != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("publish_blueprint_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Publish & Lock Active Cycle")
                }
            }
        }
    }
}
