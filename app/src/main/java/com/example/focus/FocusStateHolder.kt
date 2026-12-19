package com.example.focus

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.data.local.FocusPrayerPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LockMode {
    NONE,
    STUDY_FOCUS,
    DHUHR_PRAYER
}

data class FocusRuntimeState(
    val mode: LockMode = LockMode.NONE,
    val subject: String = "Focus Block",
    val totalSeconds: Int = 90 * 60,
    val remainingSeconds: Int = 90 * 60,
    val blockedAttempts: Int = 0,
    val lastBlockedApp: String? = null,
    val dndActivated: Boolean = false,
    val startedAtMs: Long = 0L,
    // Appendix B: Focus vs Prayer Lock conflict preservation
    val pausedFocusSubject: String? = null,
    val pausedFocusRemainingSeconds: Int = 0,
    val pausedFocusTotalSeconds: Int = 0,
    val backgroundFocusRunning: Boolean = false
) {
    val isActive: Boolean get() = mode != LockMode.NONE
    val progressFraction: Float
        get() = if (totalSeconds > 0) 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat()) else 0f
}

object FocusStateHolder {
    private val _state = MutableStateFlow(FocusRuntimeState())
    val state: StateFlow<FocusRuntimeState> = _state.asStateFlow()

    private var previousInterruptionFilter: Int? = null

    fun startSession(
        mode: LockMode,
        subject: String,
        durationMinutes: Int,
        dndActivated: Boolean,
        conflictPolicy: FocusPrayerPolicy = FocusPrayerPolicy.PAUSE_FOCUS
    ) {
        val total = (durationMinutes * 60).coerceAtLeast(60)
        val current = _state.value

        // Conflict resolution: Prayer Lock always takes precedence on audio/DND
        if (mode == LockMode.DHUHR_PRAYER && current.mode == LockMode.STUDY_FOCUS) {
            val bgContinue = conflictPolicy == FocusPrayerPolicy.CONTINUE_BACKGROUND
            _state.value = FocusRuntimeState(
                mode = LockMode.DHUHR_PRAYER,
                subject = subject,
                totalSeconds = total,
                remainingSeconds = total,
                dndActivated = dndActivated,
                startedAtMs = System.currentTimeMillis(),
                pausedFocusSubject = current.subject,
                pausedFocusRemainingSeconds = current.remainingSeconds,
                pausedFocusTotalSeconds = current.totalSeconds,
                backgroundFocusRunning = bgContinue
            )
            return
        }

        _state.value = FocusRuntimeState(
            mode = mode,
            subject = subject,
            totalSeconds = total,
            remainingSeconds = total,
            blockedAttempts = 0,
            lastBlockedApp = null,
            dndActivated = dndActivated,
            startedAtMs = System.currentTimeMillis()
        )
    }

    fun tickSecond(): Boolean {
        var finished = false
        _state.update { current ->
            if (!current.isActive) return@update current
            val next = (current.remainingSeconds - 1).coerceAtLeast(0)
            val nextPausedBg = if (current.mode == LockMode.DHUHR_PRAYER && current.backgroundFocusRunning) {
                (current.pausedFocusRemainingSeconds - 1).coerceAtLeast(0)
            } else {
                current.pausedFocusRemainingSeconds
            }
            if (next == 0) finished = true
            current.copy(
                remainingSeconds = next,
                pausedFocusRemainingSeconds = nextPausedBg
            )
        }
        return finished
    }

    fun recordBlockedAttempt(packageLabel: String) {
        _state.update {
            it.copy(
                blockedAttempts = it.blockedAttempts + 1,
                lastBlockedApp = packageLabel
            )
        }
    }

    fun stopOrResumeAfterPrayer(): Boolean {
        val current = _state.value
        if (current.mode == LockMode.DHUHR_PRAYER &&
            current.pausedFocusSubject != null &&
            current.pausedFocusRemainingSeconds > 0
        ) {
            _state.value = FocusRuntimeState(
                mode = LockMode.STUDY_FOCUS,
                subject = current.pausedFocusSubject,
                totalSeconds = current.pausedFocusTotalSeconds.coerceAtLeast(current.pausedFocusRemainingSeconds),
                remainingSeconds = current.pausedFocusRemainingSeconds,
                dndActivated = current.dndActivated,
                startedAtMs = System.currentTimeMillis()
            )
            return true // Resumed interrupted focus timer
        }
        _state.value = FocusRuntimeState()
        return false
    }

    fun stopSession() {
        _state.value = FocusRuntimeState()
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasDndPermission(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun openUsageAccessSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openDndAccessSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun activateCallSafeDnd(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        return try {
            previousInterruptionFilter = nm.currentInterruptionFilter
            val policy = NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY
            )
            nm.notificationPolicy = policy
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun restoreDnd(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            val prev = previousInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            nm.setInterruptionFilter(prev)
            previousInterruptionFilter = null
        } catch (_: Exception) {
        }
    }

    fun queryForegroundPackage(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(end - 10_000L, end)
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    fun isPhoneCallAllowedPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower.contains("dialer") ||
            lower.contains("telecom") ||
            lower.contains("phone") ||
            lower.contains("incallui") ||
            lower.contains("contacts")
    }
}
