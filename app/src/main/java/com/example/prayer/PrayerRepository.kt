package com.example.prayer

import android.util.Log
import com.example.util.DateUtils
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class PrayerRepository {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val api: AladhanApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.aladhan.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AladhanApiService::class.java)
    }

    suspend fun getTodaySchedule(
        dateIso: String = DateUtils.todayIso(),
        cityId: String = "asyut"
    ): DailyPrayerSchedule = withContext(Dispatchers.IO) {
        val city = SupportedPrayerCities.byId(cityId)
        val offline = AsyutPrayerCalculator.calculate(dateIso, city.id)
        if (dateIso != DateUtils.todayIso()) {
            return@withContext offline
        }
        try {
            val response = api.getTimingsByCity(
                city = city.nameEn,
                country = city.country,
                method = city.aladhanMethod
            )
            val timings = response.data?.timings
            if (response.code == 200 && timings != null) {
                val items = listOf(
                    parseItem("Fajr", "الفجر", timings.Fajr),
                    parseItem("Sunrise", "الشروق", timings.Sunrise),
                    parseItem("Dhuhr", "الظهر", timings.Dhuhr),
                    parseItem("Asr", "العصر", timings.Asr),
                    parseItem("Maghrib", "المغرب", timings.Maghrib),
                    parseItem("Isha", "العشاء", timings.Isha)
                )
                val syncedAt = DateUtils.formatTimestampShort(System.currentTimeMillis())
                offline.copy(
                    sourceLabel = "مزامنة مباشرة تلقائية • ${city.nameAr} ($syncedAt)",
                    prayers = items
                )
            } else {
                offline
            }
        } catch (e: Exception) {
            Log.w("PrayerRepository", "Falling back to offline astronomical engine", e)
            offline
        }
    }

    private fun parseItem(en: String, ar: String, raw: String): PrayerTimeItem {
        val clean = raw.substringBefore(" ").trim()
        val parts = clean.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 12
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return PrayerTimeItem(
            nameEn = en,
            nameAr = ar,
            time24 = "%02d:%02d".format(h, m),
            minutesFromMidnight = h * 60 + m
        )
    }
}
