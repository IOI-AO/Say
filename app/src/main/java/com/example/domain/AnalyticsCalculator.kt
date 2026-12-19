package com.example.domain

import com.example.data.local.DailyTaskEntity
import com.example.data.local.TaskCompletionState
import com.example.data.local.TaskTier

data class DayAnalyticsResult(
    val criticalCompleted: Int,
    val criticalTotal: Int,
    val criticalCompletionRate: Float, // 0f..1f
    val totalCompleted: Int,
    val totalMissed: Int,
    val totalExempt: Int,
    val totalTasks: Int,
    val weightedProductivityPercent: Int, // Appendix B: Tier1=3x, Tier2=2x, Tier3=1x; EXEMPT excluded
    val rewardUnlocked: Boolean
)

object AnalyticsCalculator {

    /**
     * Appendix B Formulas:
     * - Tier1_Completion_Rate = completed_tier1 / total_tier1 (reward unlocks iff == 1.0 unless overridden)
     * - Weighted_Productivity_Score: Tier 1 highest (3.0), Tier 2 medium (2.0), Tier 3 low (1.0);
     *   exclude EXEMPT/Fatigued items from both numerator and denominator.
     */
    fun computeDayMetrics(
        tasks: List<DailyTaskEntity>,
        allowRewardOverride: Boolean = false
    ): DayAnalyticsResult {
        val critical = tasks.filter { it.tier == TaskTier.CRITICAL.name }
        val critDone = critical.count { it.effectiveState == TaskCompletionState.COMPLETED }
        val critTotal = critical.size
        val critRate = if (critTotal > 0) critDone.toFloat() / critTotal.toFloat() else 0f

        var weightedDone = 0f
        var weightedPossible = 0f
        var totalDone = 0
        var totalMissed = 0
        var totalExempt = 0

        for (task in tasks) {
            val tier = TaskTier.entries.firstOrNull { it.name == task.tier } ?: TaskTier.IMPORTANT
            val state = task.effectiveState
            when (state) {
                TaskCompletionState.COMPLETED -> {
                    totalDone++
                    weightedDone += tier.weight
                    weightedPossible += tier.weight
                }
                TaskCompletionState.MISSED -> {
                    totalMissed++
                    weightedPossible += tier.weight
                }
                TaskCompletionState.PENDING -> {
                    weightedPossible += tier.weight
                }
                TaskCompletionState.EXEMPT -> {
                    // Only allowed on Tier 2 / Tier 3; excluded from failure metrics and denominator
                    if (tier == TaskTier.CRITICAL) {
                        weightedPossible += tier.weight
                        totalMissed++
                    } else {
                        totalExempt++
                    }
                }
            }
        }

        val weightedPct = if (weightedPossible > 0f) {
            ((weightedDone / weightedPossible) * 100f).toInt().coerceIn(0, 100)
        } else 0

        val unlocked = (critTotal > 0 && critDone == critTotal) || allowRewardOverride

        return DayAnalyticsResult(
            criticalCompleted = critDone,
            criticalTotal = critTotal,
            criticalCompletionRate = critRate,
            totalCompleted = totalDone,
            totalMissed = totalMissed,
            totalExempt = totalExempt,
            totalTasks = tasks.size,
            weightedProductivityPercent = weightedPct,
            rewardUnlocked = unlocked
        )
    }
}
