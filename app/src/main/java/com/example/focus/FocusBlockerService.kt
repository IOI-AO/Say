package com.example.focus

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.SayApplication
import com.example.data.local.FocusSessionEntity
import com.example.notifications.SayNotificationScheduler
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FocusBlockerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finishAndStop(wasCompleted = false)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val modeName = intent.getStringExtra(EXTRA_MODE) ?: LockMode.STUDY_FOCUS.name
                val mode = LockMode.entries.firstOrNull { it.name == modeName } ?: LockMode.STUDY_FOCUS
                val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Math"
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 90)
                val dndActive = FocusStateHolder.activateCallSafeDnd(this)
                FocusStateHolder.startSession(mode, subject, minutes, dndActive)
                startForeground(NOTIF_ID, buildNotification(subject, minutes * 60, mode))
                startLoops()
            }
        }
        return START_STICKY
    }

    private fun startLoops() {
        timerJob?.cancel()
        monitorJob?.cancel()

        timerJob = serviceScope.launch {
            while (FocusStateHolder.state.value.isActive) {
                delay(1000L)
                val finished = FocusStateHolder.tickSecond()
                val current = FocusStateHolder.state.value
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID, buildNotification(current.subject, current.remainingSeconds, current.mode))
                if (finished) {
                    finishAndStop(wasCompleted = true)
                    break
                }
            }
        }

        monitorJob = serviceScope.launch {
            val app = application as SayApplication
            while (FocusStateHolder.state.value.isActive) {
                delay(1500L)
                val current = FocusStateHolder.state.value
                if (current.mode == LockMode.STUDY_FOCUS) {
                    val fgPkg = FocusStateHolder.queryForegroundPackage(this@FocusBlockerService)
                    if (!fgPkg.isNullOrBlank() &&
                        fgPkg != packageName &&
                        !FocusStateHolder.isPhoneCallAllowedPackage(fgPkg)
                    ) {
                        val blocked = app.preferences.settingsFlow.first().blockedPackages
                        if (fgPkg in blocked) {
                            val friendly = friendlyAppLabel(fgPkg)
                            FocusStateHolder.recordBlockedAttempt(friendly)
                            bringShieldToFront()
                        }
                    }
                }
            }
        }
    }

    private fun bringShieldToFront() {
        val shieldIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        startActivity(shieldIntent)
    }

    private fun finishAndStop(wasCompleted: Boolean) {
        val snapshot = FocusStateHolder.state.value
        val resumedFocus = FocusStateHolder.stopOrResumeAfterPrayer()
        if (resumedFocus) {
            val current = FocusStateHolder.state.value
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, buildNotification(current.subject, current.remainingSeconds, current.mode))
            return
        }
        timerJob?.cancel()
        monitorJob?.cancel()
        FocusStateHolder.restoreDnd(this)

        if (snapshot.isActive && snapshot.mode == LockMode.STUDY_FOCUS) {
            val app = application as SayApplication
            val elapsedMinutes = ((snapshot.totalSeconds - snapshot.remainingSeconds) / 60).coerceAtLeast(
                if (wasCompleted) snapshot.totalSeconds / 60 else 0
            )
            serviceScope.launch(Dispatchers.IO) {
                app.repository.saveFocusSession(
                    FocusSessionEntity(
                        dateIso = DateUtils.todayIso(),
                        subject = snapshot.subject,
                        plannedMinutes = snapshot.totalSeconds / 60,
                        completedMinutes = elapsedMinutes,
                        blockedAttempts = snapshot.blockedAttempts,
                        startedAtMs = snapshot.startedAtMs,
                        endedAtMs = System.currentTimeMillis(),
                        wasCompleted = wasCompleted
                    )
                )
            }
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(subject: String, remainingSeconds: Int, mode: LockMode): Notification {
        val mm = remainingSeconds / 60
        val ss = remainingSeconds % 60
        val timeText = "%02d:%02d".format(mm, ss)
        val title = if (mode == LockMode.DHUHR_PRAYER) {
            "Dhuhr Prayer Lockdown • صلاة الظهر ($timeText)"
        } else {
            "Sa'y Focus Shield: $subject ($timeText)"
        }
        val body = if (mode == LockMode.DHUHR_PRAYER) {
            "Device in worship focus. Phone calls remain active."
        } else {
            "Distracting apps blocked • Phone calls remain allowed"
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SayNotificationScheduler.CHANNEL_STUDY)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun friendlyAppLabel(pkg: String): String = when {
        "youtube" in pkg -> "Video App"
        "instagram" in pkg -> "Social Media"
        "musically" in pkg || "trill" in pkg -> "Short Video"
        "game" in pkg || "shooter" in pkg -> "Game"
        "facebook" in pkg -> "Social Feed"
        "twitter" in pkg -> "X / Twitter"
        "snapchat" in pkg -> "Snapchat"
        else -> pkg.substringAfterLast('.')
    }

    override fun onDestroy() {
        timerJob?.cancel()
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.focus.ACTION_START"
        const val ACTION_STOP = "com.example.focus.ACTION_STOP"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_MINUTES = "extra_minutes"
        private const val NOTIF_ID = 4101

        fun start(context: Context, mode: LockMode, subject: String, minutes: Int) {
            val intent = Intent(context, FocusBlockerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
                putExtra(EXTRA_SUBJECT, subject)
                putExtra(EXTRA_MINUTES, minutes)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusBlockerService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
