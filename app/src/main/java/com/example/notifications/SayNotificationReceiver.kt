package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SayApplication
import com.example.focus.FocusBlockerService
import com.example.focus.LockMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SayNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, 100)
        val channel = intent.getStringExtra(EXTRA_CHANNEL) ?: SayNotificationScheduler.CHANNEL_ROUTINE
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "سَعْي | Sa'y"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        val triggersDhuhrLock = intent.getBooleanExtra(EXTRA_DHUHR_LOCK, false)

        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                putExtra("trigger_dhuhr_lock", triggersDhuhrLock)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            val notif = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
            NotificationManagerCompat.from(context).notify(id, notif)
        }

        val app = context.applicationContext as? SayApplication
        if (triggersDhuhrLock && app != null) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = app.preferences.settingsFlow.first()
                    app.adhanPlayer.playAdhan(settings.adhanAudioUri)
                    FocusBlockerService.start(
                        context = context,
                        mode = LockMode.DHUHR_PRAYER,
                        subject = "Dhuhr Prayer",
                        minutes = settings.prayerLockMinutes
                    )
                } finally {
                    val cfg = app.preferences.settingsFlow.first()
                    SayNotificationScheduler.scheduleAll(context, cfg.notificationsEnabled, cfg.selectedCityId)
                    pendingResult.finish()
                }
            }
        } else {
            SayNotificationScheduler.scheduleAll(context, true)
        }
    }

    companion object {
        const val EXTRA_ID = "notif_id"
        const val EXTRA_CHANNEL = "notif_channel"
        const val EXTRA_TITLE = "notif_title"
        const val EXTRA_BODY = "notif_body"
        const val EXTRA_DHUHR_LOCK = "notif_dhuhr_lock"
    }
}
