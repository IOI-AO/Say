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
            NotificationChannel(CHANNEL_PRAYERS, "مواقيت الصلاة وقفل الظهر", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "تنبيهات الأذان المحدّثة تلقائياً لمدينتك مع نافذة قفل اختيارية"
            },
            NotificationChannel(CHANNEL_STUDY, "مؤقت التركيز ودرع التشتت", NotificationManager.IMPORTANCE_LOW).apply {
                description = "تنبيهات جلسات التركيز النشطة وحجب التطبيقات المشتتة"
            },
            NotificationChannel(CHANNEL_HEALTH, "الصحة والمياه والخطوات", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "تذكير شرب المياه والخطوات والموعد الصباحي"
            },
            NotificationChannel(CHANNEL_ROUTINE, "التجهيز والمراجعة اليومية", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "تذكير التجهيز والمراجعة المسائية في دليل التعديلات"
            }
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun buildAlertCatalog(
        dateIso: String = DateUtils.todayIso(),
        cityId: String = "asyut"
    ): List<AlertSpec> {
        val prayer = AsyutPrayerCalculator.calculate(dateIso, cityId)
        val fajrH = prayer.fajr.minutesFromMidnight / 60
        val fajrM = prayer.fajr.minutesFromMidnight % 60
        val dhuhrH = prayer.dhuhr.minutesFromMidnight / 60
        val dhuhrM = prayer.dhuhr.minutesFromMidnight % 60
        val asr = prayer.prayers[3]
        val maghrib = prayer.prayers[4]
        val isha = prayer.prayers[5]

        return listOf(
            AlertSpec(
                id = 101,
                channelId = CHANNEL_PRAYERS,
                title = "صلاة الفجر — ${prayer.cityLabel}",
                body = "أذان الفجر الساعة ${prayer.fajr.time24}. ابدأ يومك بطاقة وبركة.",
                hour = fajrH,
                minute = fajrM,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 103,
                channelId = CHANNEL_PRAYERS,
                title = "صلاة الظهر وقفل التركيز — ${prayer.cityLabel}",
                body = "أذان الظهر الساعة ${prayer.dhuhr.time24}. تم تفعيل التذكير بوقت الصلاة.",
                hour = dhuhrH,
                minute = dhuhrM,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7),
                triggersDhuhrLock = true
            ),
            AlertSpec(
                id = 109,
                channelId = CHANNEL_PRAYERS,
                title = "صلاة العصر — ${prayer.cityLabel}",
                body = "أذان العصر الساعة ${asr.time24}.",
                hour = asr.minutesFromMidnight / 60,
                minute = asr.minutesFromMidnight % 60,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 110,
                channelId = CHANNEL_PRAYERS,
                title = "صلاة المغرب — ${prayer.cityLabel}",
                body = "أذان المغرب الساعة ${maghrib.time24}.",
                hour = maghrib.minutesFromMidnight / 60,
                minute = maghrib.minutesFromMidnight % 60,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 111,
                channelId = CHANNEL_PRAYERS,
                title = "صلاة العشاء — ${prayer.cityLabel}",
                body = "أذان العشاء الساعة ${isha.time24}.",
                hour = isha.minutesFromMidnight / 60,
                minute = isha.minutesFromMidnight % 60,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 104,
                channelId = CHANNEL_HEALTH,
                title = "تذكير شرب المياه",
                body = "سجّل كوب مياه (+250 مل) وراجع تقدمك في الخطوات.",
                hour = 14,
                minute = 0,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            AlertSpec(
                id = 108,
                channelId = CHANNEL_ROUTINE,
                title = "المراجعة المسائية اليومية",
                body = "راجع مهامك وسجّل السبب وتعديل الغد في دليل التعديلات.",
                hour = 22,
                minute = 30,
                activeDaysIso = setOf(1, 2, 3, 4, 5, 6, 7)
            )
        )
    }

    fun scheduleAll(context: Context, enabled: Boolean, cityId: String = "asyut") {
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
