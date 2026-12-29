package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {
    val cairoTimeZone: TimeZone
        get() = TimeZone.getTimeZone("Africa/Cairo")

    fun activeTimezoneId(): String = cairoTimeZone.id

    fun utcNowIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    fun todayIso(): String = formatIso(cairoCalendar())

    fun formatIso(cal: Calendar): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = cairoTimeZone
        return sdf.format(cal.time)
    }

    fun cairoCalendar(dateIso: String? = null): Calendar {
        val cal = Calendar.getInstance(cairoTimeZone, Locale.US)
        if (!dateIso.isNullOrBlank()) {
            val parts = dateIso.split("-")
            if (parts.size == 3) {
                cal.set(Calendar.YEAR, parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR))
                cal.set(Calendar.MONTH, (parts[1].toIntOrNull() ?: 1) - 1)
                cal.set(Calendar.DAY_OF_MONTH, parts[2].toIntOrNull() ?: 1)
                cal.set(Calendar.HOUR_OF_DAY, 12)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
        }
        return cal
    }

    /**
     * Returns ISO day-of-week: 1 = Monday .. 7 = Sunday.
     * Matches Calendar.SATURDAY = 7 -> 6, Calendar.SUNDAY = 1 -> 7, etc.
     */
    fun isoDayOfWeek(dateIso: String = todayIso()): Int {
        val cal = cairoCalendar(dateIso)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 6
        }
    }

    fun isGymDay(dateIso: String = todayIso()): Boolean {
        val dow = isoDayOfWeek(dateIso)
        // Saturday (6), Monday (1), Wednesday (3)
        return dow == 6 || dow == 1 || dow == 3
    }

    fun isSchoolDay(dateIso: String = todayIso()): Boolean {
        val dow = isoDayOfWeek(dateIso)
        // Wednesday (3), Thursday (4)
        return dow == 3 || dow == 4
    }

    fun isSchoolPrepNight(dateIso: String = todayIso()): Boolean {
        val dow = isoDayOfWeek(dateIso)
        // Tuesday night (2) -> Wed school; Wednesday night (3) -> Thu school
        return dow == 2 || dow == 3
    }

    fun isMathClassDay(dateIso: String = todayIso()): Boolean {
        val dow = isoDayOfWeek(dateIso)
        // Sat (6), Mon (1), Thu (4) at 4:00 PM
        return dow == 6 || dow == 1 || dow == 4
    }

    fun isCairoDstActive(dateIso: String = todayIso()): Boolean {
        val cal = cairoCalendar(dateIso)
        return cairoTimeZone.inDaylightTime(cal.time)
    }

    fun monthDates(year: Int, monthZeroBased: Int): List<String> {
        val cal = Calendar.getInstance(cairoTimeZone, Locale.US)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthZeroBased)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..daysInMonth).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            formatIso(cal)
        }
    }

    fun firstWeekdayOffsetSaturdayStart(year: Int, monthZeroBased: Int): Int {
        val cal = Calendar.getInstance(cairoTimeZone, Locale.US)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthZeroBased)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        // Saturday = 0, Sunday = 1, Monday = 2, Tuesday = 3, Wednesday = 4, Thursday = 5, Friday = 6
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    fun lastNDates(days: Int, endDateIso: String = todayIso()): List<String> {
        val cal = cairoCalendar(endDateIso)
        cal.add(Calendar.DAY_OF_MONTH, -(days - 1))
        return (0 until days).map { offset ->
            val copy = cal.clone() as Calendar
            copy.add(Calendar.DAY_OF_MONTH, offset)
            formatIso(copy)
        }
    }

    fun shiftDate(dateIso: String, deltaDays: Int): String {
        val cal = cairoCalendar(dateIso)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatIso(cal)
    }

    fun displayDateHeader(dateIso: String): String {
        val cal = cairoCalendar(dateIso)
        val weekday = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> "السبت"
            Calendar.SUNDAY -> "الأحد"
            Calendar.MONDAY -> "الإثنين"
            Calendar.TUESDAY -> "الثلاثاء"
            Calendar.WEDNESDAY -> "الأربعاء"
            Calendar.THURSDAY -> "الخميس"
            Calendar.FRIDAY -> "الجمعة"
            else -> ""
        }
        val month = arabicMonthName(cal.get(Calendar.MONTH))
        return "$weekday، ${cal.get(Calendar.DAY_OF_MONTH)} $month ${cal.get(Calendar.YEAR)}"
    }

    fun arabicDayName(isoDow: Int): String = when (isoDow) {
        6 -> "السبت"
        7 -> "الأحد"
        1 -> "الإثنين"
        2 -> "الثلاثاء"
        3 -> "الأربعاء"
        4 -> "الخميس"
        5 -> "الجمعة"
        else -> "اليوم"
    }

    private fun arabicMonthName(monthZeroBased: Int): String = when (monthZeroBased) {
        Calendar.JANUARY -> "يناير"
        Calendar.FEBRUARY -> "فبراير"
        Calendar.MARCH -> "مارس"
        Calendar.APRIL -> "أبريل"
        Calendar.MAY -> "مايو"
        Calendar.JUNE -> "يونيو"
        Calendar.JULY -> "يوليو"
        Calendar.AUGUST -> "أغسطس"
        Calendar.SEPTEMBER -> "سبتمبر"
        Calendar.OCTOBER -> "أكتوبر"
        Calendar.NOVEMBER -> "نوفمبر"
        Calendar.DECEMBER -> "ديسمبر"
        else -> ""
    }

    fun shortDayLabel(dateIso: String): String {
        val cal = cairoCalendar(dateIso)
        val sdf = SimpleDateFormat("d/M", Locale.US)
        sdf.timeZone = cairoTimeZone
        return sdf.format(cal.time)
    }

    fun monthYearTitle(year: Int, monthZeroBased: Int): String {
        return "${arabicMonthName(monthZeroBased)} $year"
    }

    fun dayOfMonthNumber(dateIso: String): Int {
        return dateIso.split("-").getOrNull(2)?.toIntOrNull() ?: 1
    }

    fun dayIndexInYear(dateIso: String = todayIso()): Int {
        return cairoCalendar(dateIso).get(Calendar.DAY_OF_YEAR)
    }

    fun formatTimestampShort(ms: Long): String {
        val cal = Calendar.getInstance(cairoTimeZone, Locale.US).apply { timeInMillis = ms }
        return formatTime12h(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    fun formatTime12h(hour24: Int, minute: Int): String {
        val normalizedH = ((hour24 % 24) + 24) % 24
        val normalizedM = minute.coerceIn(0, 59)
        val suffix = if (normalizedH < 12) "ص" else "م"
        val hour12 = when {
            normalizedH == 0 -> 12
            normalizedH > 12 -> normalizedH - 12
            else -> normalizedH
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, normalizedM, suffix)
    }

    fun formatTime12h(time24: String): String {
        val parts = time24.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return time24
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return formatTime12h(h, m)
    }

    fun computeSleepDurationMinutes(bedTime24: String, wakeTime24: String): Int {
        val bedParts = bedTime24.split(":")
        val wakeParts = wakeTime24.split(":")
        val bedMin = (bedParts.getOrNull(0)?.toIntOrNull() ?: 2) * 60 + (bedParts.getOrNull(1)?.toIntOrNull() ?: 0)
        val wakeMin = (wakeParts.getOrNull(0)?.toIntOrNull() ?: 10) * 60 + (wakeParts.getOrNull(1)?.toIntOrNull() ?: 0)
        return if (wakeMin >= bedMin) {
            wakeMin - bedMin
        } else {
            (24 * 60 - bedMin) + wakeMin
        }
    }

    fun formatDurationHoursMins(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return "${h}س ${m}د"
    }
}
