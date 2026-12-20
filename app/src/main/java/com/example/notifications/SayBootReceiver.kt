package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.SayApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SayBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val allowedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED
        )
        if (intent.action !in allowedActions) return
        val app = context.applicationContext as? SayApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.preferences.settingsFlow.first()
                // Refresh prayer times automatically on boot, date rollover, or timezone/DST shift
                app.prayerRepository.getTodaySchedule(cityId = settings.selectedCityId)
                SayNotificationScheduler.scheduleAll(context, settings.notificationsEnabled, settings.selectedCityId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
