package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.prayer.AsyutPrayerCalculator
import com.example.util.DateUtils
import java.util.Calendar

data class AlertSpec(
    val id: Int,
    val channelId: String,
    val title: String,
    val body: String,
    val hour: Int,
    val minute: Int,
    val activeDaysIso: Set<Int>, // 1=Mon .. 7=Sun
    val triggersDhuhrLock: Boolean = false
)

object SayNotificationScheduler {
    const val CHANNEL_PRAYERS = "say_prayers_channel"
    const val CHANNEL_STUDY = "say_study_channel"
    const val CHANNEL_HEALTH = "say_health_channel"
    const val CHANNEL_ROUTINE = "say_routine_channel"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_PRAYERS, "Prayers & Timed Locks", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "City-synced prayer reminders and optional timed DND lock windows"
            },
            NotificationChannel(CHANNEL_STUDY, "Focus Timer & Shield", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Active focus countdown and distraction blocker alerts"
            },
            NotificationChannel(CHANNEL_HEALTH, "Health, Hydration & Wake", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Hydration, medication, steps, and wake window reminders"
            },
            NotificationChannel(CHANNEL_ROUTINE, "Prep & Evening Review", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Prep checklist, workout reminder, and 4-point reflection prompts"
            }
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun buildAlertCatalog(
        dateIso: String = DateUtils.todayIso(),
        cityId: String = "cairo"
    ): List<AlertSpec> {
        val prayer = AsyutPrayerCalculator.calculate(dateIso, cityId)
        val fajrH = prayer.fajr.minutesFromMidnight / 60
        val fajrM = prayer.fajr.minutesFromMidnight % 60
        val dhuhrH = prayer.dhuhr.minutesFromMidnight / 60
        val dhuhrM = prayer.dhuhr.minutesFromMidnight % 60

        return listOf(
            AlertSpec(
                id = 101,
                channelId = CHANNEL_PRAYERS,
                title = "Dawn / Fajr Window • الفجر",
                body = "Fajr at ${prayer.fajr.time24} (${prayer.cityLabel}). Begin your day with focus.",
                hour = fajrH,
                minute = fajrM,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 102,
                channelId = CHANNEL_HEALTH,
                title = "Morning Wake Target • وقت الاستيقاظ",
                body = "Start your daily routine and review today's Tier 1 Critical checklist.",
                hour = 7,
                minute = 0,
                activeDaysIso = setOf(1, 2, 3, 4, 7)
            ),
            AlertSpec(
                id = 103,
                channelId = CHANNEL_PRAYERS,
                title = "Dhuhr Prayer & Timed Lock • صلاة الظهر",
                body = "Dhuhr at ${prayer.dhuhr.time24}. Optional call-safe DND lock window.",
                hour = dhuhrH,
                minute = dhuhrM,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7),
                triggersDhuhrLock = true
            ),
            AlertSpec(
                id = 104,
                channelId = CHANNEL_HEALTH,
                title = "Hydration & Medication Check • الترطيب",
                body = "Log +250 ml water and confirm your scheduled daily health routine.",
                hour = 14,
                minute = 0,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 105,
                channelId = CHANNEL_STUDY,
                title = "Deep Focus Block • جلسة التركيز",
                body = "Start your scheduled focus timer with distraction shielding active.",
                hour = 16,
                minute = 30,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 106,
                channelId = CHANNEL_ROUTINE,
                title = "Workout & Symptom Check • التمرين",
                body = "Log today's training sets, weights, and physical readiness check.",
                hour = 18,
                minute = 30,
                activeDaysIso = setOf(6, 1, 3)
            ),
            AlertSpec(
                id = 107,
                channelId = CHANNEL_ROUTINE,
                title = "Next-Day Prep Checklist • التجهيز",
                body = "Prepare tomorrow's essentials and review calendar events in Tier 2.",
                hour = 21,
                minute = 15,
                activeDaysIso = setOf(1, 2, 3, 4, 6, 7)
            ),
            AlertSpec(
                id = 108,
                channelId = CHANNEL_ROUTINE,
                title = "Evening 4-Point Reflection • المراجعة اليومية",
                body = "Record root cause and next-day adjustment in your Playbook Archive.",
                hour = 22,
                minute = 30,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            )
        )
    }

    fun scheduleAll(context: Context, enabled: Boolean, cityId: String = "cairo") {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val alerts = buildAlertCatalog(cityId = cityId)
        val now = Calendar.getInstance(DateUtils.cairoTimeZone)

        for (alert in alerts) {
            val intent = Intent(context, SayNotificationReceiver::class.java).apply {
                putExtra(SayNotificationReceiver.EXTRA_ID, alert.id)
                putExtra(SayNotificationReceiver.EXTRA_CHANNEL, alert.channelId)
                putExtra(SayNotificationReceiver.EXTRA_TITLE, alert.title)
                putExtra(SayNotificationReceiver.EXTRA_BODY, alert.body)
                putExtra(SayNotificationReceiver.EXTRA_DHUHR_LOCK, alert.triggersDhuhrLock)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                alert.id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (!enabled) {
                alarmManager.cancel(pi)
                continue
            }

            val nextTrigger = nextOccurrenceMillis(now, alert.hour, alert.minute, alert.activeDaysIso)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger, pi)
        }
    }

    private fun nextOccurrenceMillis(
        now: Calendar,
        hour: Int,
        minute: Int,
        activeDaysIso: Set<Int>
    ): Long {
        for (offsetDays in 0..7) {
            val candidate = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, offsetDays)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val isoDow = when (candidate.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                Calendar.SUNDAY -> 7
                else -> 6
            }
            if (isoDow in activeDaysIso && candidate.timeInMillis > now.timeInMillis + 5_000L) {
                return candidate.timeInMillis
            }
        }
        return now.timeInMillis + 24 * 60 * 60 * 1000L
    }
}
