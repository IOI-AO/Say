package com.example.domain

import com.example.data.local.WalkMode
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object WalkMetricsCalculator {

    const val DEFAULT_WEIGHT_KG = 70f
    const val STANDARD_TRACK_LAP_METERS = 400

    fun distanceFromStepsKm(steps: Int, mode: WalkMode): Float {
        if (steps <= 0) return 0f
        return (steps * mode.strideMeters) / 1000f
    }

    fun distanceFromLapsKm(laps: Int, lapLengthMeters: Int): Float {
        if (laps <= 0 || lapLengthMeters <= 0) return 0f
        return (laps * lapLengthMeters) / 1000f
    }

    /**
     * Picks the most authoritative distance: track laps if logged, otherwise step stride estimate.
     * When both exist, uses the larger value so neither tracked distance is lost.
     */
    fun computeDistanceKm(
        steps: Int,
        laps: Int,
        lapLengthMeters: Int,
        mode: WalkMode
    ): Float {
        val fromSteps = distanceFromStepsKm(steps, mode)
        val fromLaps = distanceFromLapsKm(laps, lapLengthMeters)
        return max(fromSteps, fromLaps)
    }

    fun computePaceSecPerKm(durationSeconds: Int, distanceKm: Float): Int {
        if (durationSeconds <= 0 || distanceKm < 0.05f) return 0
        return (durationSeconds / distanceKm).roundToInt()
    }

    fun computeCaloriesKcal(
        distanceKm: Float,
        durationSeconds: Int,
        mode: WalkMode,
        weightKg: Float = DEFAULT_WEIGHT_KG
    ): Int {
        if (distanceKm <= 0f && durationSeconds <= 0) return 0
        val factor = when (mode) {
            WalkMode.WALK -> 0.72f
            WalkMode.RUN -> 1.036f
        }
        val fromDistance = distanceKm * weightKg * factor
        val minPerSec = if (mode == WalkMode.RUN) 0.13f else 0.065f
        val fromDuration = durationSeconds * minPerSec
        return max(fromDistance, fromDuration).roundToInt()
    }

    fun estimateStepsFromLap(lapLengthMeters: Int, mode: WalkMode): Int {
        if (lapLengthMeters <= 0) return 0
        return (lapLengthMeters / mode.strideMeters).roundToInt()
    }

    fun formatElapsed(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatPace(paceSecPerKm: Int): String {
        if (paceSecPerKm <= 0 || paceSecPerKm > 3599) return "--:--"
        val mins = paceSecPerKm / 60
        val secs = paceSecPerKm % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatDistanceKm(distanceKm: Float): String {
        return String.format(Locale.US, "%.2f", distanceKm.coerceAtLeast(0f))
    }
}
