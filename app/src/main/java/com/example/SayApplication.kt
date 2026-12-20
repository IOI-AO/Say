package com.example

import android.app.Application
import com.example.ai.AiRepository
import com.example.ai.PlaceholderAiRepository
import com.example.data.local.SayDatabase
import com.example.data.local.SayPreferences
import com.example.data.repository.SayRepository
import com.example.notifications.SayNotificationScheduler
import com.example.prayer.AdhanAudioPlayer
import com.example.prayer.PrayerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SayApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { SayDatabase.getInstance(this) }
    val repository by lazy { SayRepository(database.sayDao()) }
    val preferences by lazy { SayPreferences(this) }
    val prayerRepository by lazy { PrayerRepository() }
    val aiRepository: AiRepository by lazy { PlaceholderAiRepository() }
    val adhanPlayer by lazy { AdhanAudioPlayer(this) }

    override fun onCreate() {
        super.onCreate()
        SayNotificationScheduler.createChannels(this)
        appScope.launch {
            val cfg = preferences.settingsFlow.first()
            prayerRepository.getTodaySchedule(cityId = cfg.selectedCityId)
            SayNotificationScheduler.scheduleAll(this@SayApplication, cfg.notificationsEnabled, cfg.selectedCityId)
        }
    }
}
