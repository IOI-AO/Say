package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sayDataStore by preferencesDataStore(name = "say_preferences")

data class SaySettingsState(
    val darkMode: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val selectedCityId: String = "asyut",
    val prayerLockMinutes: Int = 18,
    val focusPrayerPolicy: FocusPrayerPolicy = FocusPrayerPolicy.PAUSE_FOCUS,
    val adhanAudioUri: String? = null,
    val adhanDisplayName: String = "نغمة التنبيه الهادئة الافتراضية",
    val notificationsEnabled: Boolean = true,
    val focusPresetMinutes: Int = 90,
    val rewardOptions: Set<String> = DEFAULT_REWARDS,
    val blockedPackages: Set<String> = DEFAULT_BLOCKED_PACKAGES,
    val hydrationTargetMl: Int = 2500,
    val stepsTarget: Int = 8000,
    val allowTier4Override: Boolean = false
) {
    companion object {
        val DEFAULT_REWARDS = setOf(
            "ألعاب / ترفيه",
            "فيديو / بودكاست",
            "راحة وجلسة عائلية"
        )
        val DEFAULT_BLOCKED_PACKAGES = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.instagram.android",
            "com.google.android.youtube",
            "com.facebook.katana",
            "com.twitter.android",
            "com.snapchat.android"
        )
    }
}

class SayPreferences(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SELECTED_CITY_ID = stringPreferencesKey("selected_city_id")
        val PRAYER_LOCK_MINUTES = intPreferencesKey("dhuhr_lock_minutes")
        val FOCUS_PRAYER_POLICY = stringPreferencesKey("focus_prayer_policy")
        val ADHAN_URI = stringPreferencesKey("adhan_uri")
        val ADHAN_NAME = stringPreferencesKey("adhan_name")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val FOCUS_PRESET_MINUTES = intPreferencesKey("focus_preset_minutes")
        val REWARD_OPTIONS = stringSetPreferencesKey("reward_options")
        val BLOCKED_PACKAGES = stringSetPreferencesKey("blocked_packages")
        val HYDRATION_TARGET = intPreferencesKey("hydration_target_ml")
        val STEPS_TARGET = intPreferencesKey("steps_target")
        val ALLOW_TIER4_OVERRIDE = booleanPreferencesKey("allow_tier4_override")
    }

    val settingsFlow: Flow<SaySettingsState> = context.sayDataStore.data.map { prefs ->
        val policyRaw = prefs[Keys.FOCUS_PRAYER_POLICY]
        SaySettingsState(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            selectedCityId = prefs[Keys.SELECTED_CITY_ID] ?: "asyut",
            prayerLockMinutes = (prefs[Keys.PRAYER_LOCK_MINUTES] ?: 18).coerceIn(10, 30),
            focusPrayerPolicy = FocusPrayerPolicy.entries.firstOrNull { it.name == policyRaw }
                ?: FocusPrayerPolicy.PAUSE_FOCUS,
            adhanAudioUri = prefs[Keys.ADHAN_URI],
            adhanDisplayName = prefs[Keys.ADHAN_NAME] ?: "نغمة التنبيه الهادئة الافتراضية",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            focusPresetMinutes = prefs[Keys.FOCUS_PRESET_MINUTES] ?: 90,
            rewardOptions = prefs[Keys.REWARD_OPTIONS]?.takeIf { it.isNotEmpty() } ?: SaySettingsState.DEFAULT_REWARDS,
            blockedPackages = prefs[Keys.BLOCKED_PACKAGES] ?: SaySettingsState.DEFAULT_BLOCKED_PACKAGES,
            hydrationTargetMl = prefs[Keys.HYDRATION_TARGET] ?: 2500,
            stepsTarget = prefs[Keys.STEPS_TARGET] ?: 8000,
            allowTier4Override = prefs[Keys.ALLOW_TIER4_OVERRIDE] ?: false
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.sayDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sayDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setSelectedCityId(cityId: String) {
        context.sayDataStore.edit { it[Keys.SELECTED_CITY_ID] = cityId }
    }

    suspend fun setPrayerLockMinutes(minutes: Int) {
        context.sayDataStore.edit { it[Keys.PRAYER_LOCK_MINUTES] = minutes.coerceIn(10, 30) }
    }

    suspend fun setFocusPrayerPolicy(policy: FocusPrayerPolicy) {
        context.sayDataStore.edit { it[Keys.FOCUS_PRAYER_POLICY] = policy.name }
    }

    suspend fun setAdhanAudio(uri: String?, displayName: String) {
        context.sayDataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.ADHAN_URI) else prefs[Keys.ADHAN_URI] = uri
            prefs[Keys.ADHAN_NAME] = displayName
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.sayDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setFocusPresetMinutes(minutes: Int) {
        context.sayDataStore.edit { it[Keys.FOCUS_PRESET_MINUTES] = minutes.coerceIn(15, 180) }
    }

    suspend fun addRewardOption(reward: String) {
        val clean = reward.trim()
        if (clean.isEmpty()) return
        context.sayDataStore.edit { prefs ->
            val current = prefs[Keys.REWARD_OPTIONS] ?: SaySettingsState.DEFAULT_REWARDS
            prefs[Keys.REWARD_OPTIONS] = current + clean
        }
    }

    suspend fun removeRewardOption(reward: String) {
        context.sayDataStore.edit { prefs ->
            val current = prefs[Keys.REWARD_OPTIONS] ?: SaySettingsState.DEFAULT_REWARDS
            val next = current - reward
            prefs[Keys.REWARD_OPTIONS] = if (next.isEmpty()) SaySettingsState.DEFAULT_REWARDS else next
        }
    }

    suspend fun toggleBlockedPackage(pkg: String) {
        context.sayDataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_PACKAGES] ?: SaySettingsState.DEFAULT_BLOCKED_PACKAGES
            prefs[Keys.BLOCKED_PACKAGES] = if (pkg in current) current - pkg else current + pkg
        }
    }

    suspend fun setHydrationTargetMl(ml: Int) {
        context.sayDataStore.edit { it[Keys.HYDRATION_TARGET] = ml.coerceIn(500, 6000) }
    }

    suspend fun setStepsTarget(steps: Int) {
        context.sayDataStore.edit { it[Keys.STEPS_TARGET] = steps.coerceIn(1000, 30000) }
    }

    suspend fun resetAllPreferences() {
        context.sayDataStore.edit { it.clear() }
    }
}
