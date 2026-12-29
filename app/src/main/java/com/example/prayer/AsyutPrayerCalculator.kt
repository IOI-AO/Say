package com.example.prayer

import com.example.util.DateUtils
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class CityPrayerConfig(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val country: String,
    val countryAr: String,
    val lat: Double,
    val lng: Double,
    val timezoneId: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val aladhanMethod: Int
)

object SupportedPrayerCities {
    val all = listOf(
        CityPrayerConfig("asyut", "Asyut", "أسيوط", "Egypt", "مصر", 27.1809, 31.1837, "Africa/Cairo", 19.5, 17.5, 5),
        CityPrayerConfig("cairo", "Cairo", "القاهرة", "Egypt", "مصر", 30.0444, 31.2357, "Africa/Cairo", 19.5, 17.5, 5),
        CityPrayerConfig("alexandria", "Alexandria", "الإسكندرية", "Egypt", "مصر", 31.2001, 29.9187, "Africa/Cairo", 19.5, 17.5, 5),
        CityPrayerConfig("riyadh", "Riyadh", "الرياض", "Saudi Arabia", "السعودية", 24.7136, 46.6753, "Asia/Riyadh", 18.5, 18.5, 4),
        CityPrayerConfig("dubai", "Dubai", "دبي", "UAE", "الإمارات", 25.2048, 55.2708, "Asia/Dubai", 19.5, 19.5, 16),
        CityPrayerConfig("london", "London", "لندن", "UK", "بريطانيا", 51.5072, -0.1276, "Europe/London", 15.0, 15.0, 3)
    )

    fun byId(id: String): CityPrayerConfig = all.firstOrNull { it.id == id } ?: all.first()
}

data class PrayerTimeItem(
    val nameEn: String,
    val nameAr: String,
    val time24: String,
    val minutesFromMidnight: Int
) {
    val time12: String
        get() = DateUtils.formatTime12h(time24)
}

data class DailyPrayerSchedule(
    val dateIso: String,
    val cityLabel: String,
    val isDstActive: Boolean,
    val sourceLabel: String,
    val prayers: List<PrayerTimeItem>
) {
    val fajr: PrayerTimeItem get() = prayers[0]
    val dhuhr: PrayerTimeItem get() = prayers[2]
}

/**
 * Pure-Kotlin astronomical prayer time calculator supporting selectable cities
 * and automatic DST transitions via IANA timezone IDs.
 */
object AsyutPrayerCalculator {
    fun calculate(
        dateIso: String = DateUtils.todayIso(),
        cityId: String = "asyut"
    ): DailyPrayerSchedule {
        val city = SupportedPrayerCities.byId(cityId)
        val tz = TimeZone.getTimeZone(city.timezoneId)
        val cal = Calendar.getInstance(tz, Locale.US)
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

        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val offsetHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0
        val dstActive = tz.inDaylightTime(cal.time)

        val jd = julianDate(year, month, day) - city.lng / (15.0 * 24.0)
        val (declination, eqTime) = sunPosition(jd)

        val dhuhrHours = fixHour(12.0 + offsetHours - city.lng / 15.0 - eqTime)
        val sunriseHours = dhuhrHours - sunAngleTime(0.833, declination, city.lat)
        val sunsetHours = dhuhrHours + sunAngleTime(0.833, declination, city.lat)
        val fajrHours = dhuhrHours - sunAngleTime(city.fajrAngle, declination, city.lat)
        val ishaHours = dhuhrHours + sunAngleTime(city.ishaAngle, declination, city.lat)
        val asrHours = dhuhrHours + asrTime(1.0, declination, city.lat)
        val maghribHours = sunsetHours + (2.0 / 60.0)

        val items = listOf(
            toItem("Fajr", "الفجر", fajrHours),
            toItem("Sunrise", "الشروق", sunriseHours),
            toItem("Dhuhr", "الظهر", dhuhrHours),
            toItem("Asr", "العصر", asrHours),
            toItem("Maghrib", "المغرب", maghribHours),
            toItem("Isha", "العشاء", ishaHours)
        )

        return DailyPrayerSchedule(
            dateIso = dateIso,
            cityLabel = "${city.nameAr}، ${city.countryAr}",
            isDstActive = dstActive,
            sourceLabel = "تحديث فلكي تلقائي • ${city.nameAr}",
            prayers = items
        )
    }

    private fun toItem(en: String, ar: String, decimalHours: Double): PrayerTimeItem {
        val normalized = fixHour(decimalHours)
        val totalMinutes = ((normalized * 60.0) + 0.5).toInt().coerceIn(0, 23 * 60 + 59)
        val hh = totalMinutes / 60
        val mm = totalMinutes % 60
        return PrayerTimeItem(
            nameEn = en,
            nameAr = ar,
            time24 = String.format(Locale.US, "%02d:%02d", hh, mm),
            minutesFromMidnight = totalMinutes
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = datan2(dcos(e) * dsin(l), dcos(l)) / 15.0
        val eqTime = q / 15.0 - fixHour(ra)
        val decl = dasin(dsin(e) * dsin(l))
        return decl to eqTime
    }

    private fun sunAngleTime(angle: Double, decl: Double, lat: Double): Double {
        val cosVal = (-dsin(angle) - dsin(lat) * dsin(decl)) /
            (dcos(lat) * dcos(decl))
        return darccos(cosVal.coerceIn(-1.0, 1.0)) / 15.0
    }

    private fun asrTime(factor: Double, decl: Double, lat: Double): Double {
        val angle = -darccot(factor + dtan(kotlin.math.abs(lat - decl)))
        return sunAngleTime(angle, decl, lat)
    }

    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
    private fun dtan(d: Double) = tan(Math.toRadians(d))
    private fun dasin(x: Double) = Math.toDegrees(asin(x.coerceIn(-1.0, 1.0)))
    private fun darccos(x: Double) = Math.toDegrees(acos(x.coerceIn(-1.0, 1.0)))
    private fun darccot(x: Double) = Math.toDegrees(atan2(1.0, x))
    private fun datan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))

    private fun fixAngle(a: Double): Double {
        val res = a % 360.0
        return if (res < 0) res + 360.0 else res
    }

    private fun fixHour(h: Double): Double {
        val res = h % 24.0
        return if (res < 0) res + 24.0 else res
    }
}
