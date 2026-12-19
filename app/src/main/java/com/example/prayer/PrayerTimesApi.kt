package com.example.prayer

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class AladhanResponse(
    val code: Int,
    val data: AladhanData?
)

@JsonClass(generateAdapter = true)
data class AladhanData(
    val timings: AladhanTimings?
)

@JsonClass(generateAdapter = true)
data class AladhanTimings(
    val Fajr: String,
    val Sunrise: String,
    val Dhuhr: String,
    val Asr: String,
    val Maghrib: String,
    val Isha: String
)

interface AladhanApiService {
    @GET("v1/timingsByCity")
    suspend fun getTimingsByCity(
        @Query("city") city: String = "Asyut",
        @Query("country") country: String = "Egypt",
        @Query("method") method: Int = 5 // Egyptian General Authority of Survey
    ): AladhanResponse
}
