package com.example.ai

import com.example.data.local.DailyReflectionEntity
import com.example.data.local.GymLogEntity
import com.example.domain.ExerciseNormalizer
import java.util.Locale

data class AiInsightResponse(
    val text: String,
    val isPlaceholder: Boolean = true,
    val notice: String = "Offline Placeholder AI — Enable Firebase in AI Studio to connect live Gemini analytics."
)

data class UserAnalyticsSnapshot(
    val todayWeightedPercent: Int,
    val criticalCompleted: Int,
    val criticalTotal: Int,
    val exemptCountToday: Int,
    val weeklyProductivityPercent: Int,
    val previousWeekProductivityPercent: Int,
    val totalFocusMinutesThisWeek: Int,
    val gymLogs: List<GymLogEntity>,
    val recentReflections: List<DailyReflectionEntity>,
    val sleepDurationLabel: String,
    val hydrationLabel: String,
    val stepsLabel: String
)

interface AiRepository {
    suspend fun analyzeGymProgress(
        selectedCanonicalIdOrName: String?,
        logs: List<GymLogEntity>
    ): Result<AiInsightResponse>

    suspend fun askCompanion(
        userPrompt: String,
        snapshot: UserAnalyticsSnapshot
    ): Result<AiInsightResponse>
}

class PlaceholderAiRepository : AiRepository {

    override suspend fun analyzeGymProgress(
        selectedCanonicalIdOrName: String?,
        logs: List<GymLogEntity>
    ): Result<AiInsightResponse> {
        if (logs.isEmpty()) {
            return Result.success(
                AiInsightResponse(
                    text = "Sample Workout AI Analysis:\nLog your first training set to unlock canonical alias grouping, progressive overload deltas, and symptom safety alerts."
                )
            )
        }

        val targetMatch = ExerciseNormalizer.normalize(selectedCanonicalIdOrName ?: logs.first().exerciseName)
        val series = logs.filter {
            it.exerciseCanonicalId == targetMatch.canonicalId ||
                it.exerciseName.equals(targetMatch.canonicalName, ignoreCase = true) ||
                it.exerciseName.equals(selectedCanonicalIdOrName, ignoreCase = true)
        }.sortedBy { it.timestampMs }

        val firstW = series.firstOrNull()?.weightKg ?: 0f
        val latestW = series.lastOrNull()?.weightKg ?: 0f
        val delta = latestW - firstW
        val pct = if (firstW > 0f) (delta / firstW) * 100f else 0f

        val relatedGroup = series.lastOrNull()?.muscleGroup ?: targetMatch.muscleGroup
        val partner = logs.firstOrNull {
            it.muscleGroup.equals(relatedGroup, ignoreCase = true) &&
                it.exerciseCanonicalId != targetMatch.canonicalId
        }
        val relatedHint = if (partner != null) {
            "Cross-exercise carry-over detected with ${partner.exerciseName} ($relatedGroup)."
        } else {
            "Log a complementary $relatedGroup movement to analyze volume synergy."
        }

        val symptomWarning = if (logs.any { it.feltDizzy || it.symptomFlag != "NONE" }) {
            "\nSafety Alert: A symptom flag was logged recently — prioritize sleep, hydration, and medical recovery before pushing load increases."
        } else ""

        val arrow = when {
            delta > 0f -> "↑ +${formatKg(delta)} kg (+${"%.1f".format(Locale.US, pct)}%)"
            delta < 0f -> "↓ ${formatKg(delta)} kg"
            else -> "→ Steady at ${formatKg(latestW)} kg"
        }

        return Result.success(
            AiInsightResponse(
                text = "Sample Workout AI Analysis (${targetMatch.canonicalName}):\n" +
                    "• Canonical Group: ${targetMatch.canonicalId} (match confidence ${(targetMatch.confidence * 100).toInt()}%)\n" +
                    "• Trend: $arrow across ${series.size} logged session(s).\n" +
                    "• Insight: $relatedHint$symptomWarning"
            )
        )
    }

    override suspend fun askCompanion(
        userPrompt: String,
        snapshot: UserAnalyticsSnapshot
    ): Result<AiInsightResponse> {
        val prodDelta = snapshot.weeklyProductivityPercent - snapshot.previousWeekProductivityPercent
        val prodTrend = if (prodDelta >= 0) "rose +$prodDelta%" else "shifted $prodDelta%"

        val latestLift = snapshot.gymLogs.firstOrNull()
        val gymSummary = if (latestLift != null) {
            "${latestLift.exerciseName}: ${formatKg(latestLift.weightKg)} kg (${latestLift.sets}×${latestLift.reps})"
        } else "No training sets logged yet"

        val latestAdjustment = snapshot.recentReflections.firstOrNull()?.singleAdjustment
            ?.takeIf { it.isNotBlank() } ?: "No adjustments recorded yet"

        val lower = userPrompt.lowercase(Locale.US)
        val body = when {
            "health" in lower || "sleep" in lower || "water" in lower || "step" in lower || "نوم" in lower || "ماء" in lower ->
                "Sample Health & Recovery Diagnostic:\n" +
                    "• Sleep: ${snapshot.sleepDurationLabel}\n" +
                    "• Hydration: ${snapshot.hydrationLabel}\n" +
                    "• Steps: ${snapshot.stepsLabel}\n" +
                    "• Training: $gymSummary"

            "playbook" in lower || "trick" in lower || "تعديل" in lower || "دليل" in lower || "miss" in lower ->
                "Sample Playbook & Bottleneck Review:\n" +
                    "• Most recent adjustment: \"$latestAdjustment\"\n" +
                    "• Exempt/Fatigued items excluded today: ${snapshot.exemptCountToday}\n" +
                    "• Recommendation: Keep Tier 1 baseline lean during next Rebuild Cycle."

            "rebuild" in lower || "schedule" in lower || "cycle" in lower || "جدول" in lower ->
                "Sample Next-Cycle Proposal:\n" +
                    "• Current weighted productivity: ${snapshot.weeklyProductivityPercent}% ($prodTrend vs prior week).\n" +
                    "• Open Weekly Engine → Rebuild Cycle to import or switch starter blueprints safely without losing historical logs."

            else ->
                "Sample Analytics Summary (Local Telemetry):\n" +
                    "• Weighted Productivity Today: ${snapshot.todayWeightedPercent}% (Exempt excluded: ${snapshot.exemptCountToday})\n" +
                    "• Tier 1 Critical: ${snapshot.criticalCompleted}/${snapshot.criticalTotal}\n" +
                    "• Weekly trend: ${snapshot.weeklyProductivityPercent}% ($prodTrend) • Focus: ${snapshot.totalFocusMinutesThisWeek}m\n" +
                    "• Hydration: ${snapshot.hydrationLabel} • Steps: ${snapshot.stepsLabel}\n" +
                    "• Latest Playbook rule: \"$latestAdjustment\""
        }

        return Result.success(AiInsightResponse(text = body))
    }

    private fun formatKg(v: Float): String =
        if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
}
