package com.medreminder.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

data class AppSettings(
    val activeProfileId: String? = null,
    val ringtoneUri: String? = null,      // null = phone's alarm tone
    val vibrate: Boolean = true,
    val ringMinutes: Int = 2,             // how long one round rings before re-ringing later
    val hideNames: Boolean = false,       // medicine names off the lock screen / notification
    val onboarded: Boolean = false,       // S01 shown once
    val soundOn: Boolean = true,          // Today header toggle: off = vibrate only
    val reminderStyle: String = "full",   // full = full-screen alarm; small = notification only, one chime
    val maxRounds: Int = 3,               // unanswered rounds before a dose is recorded as missed
    val meals: List<String> = listOf("08:00", "13:00", "20:00"), // breakfast, lunch, dinner (for "after a meal")
    val autoUpdate: Boolean = true,       // daily check of the GitHub releases for a newer version
    val notifiedVersion: String? = null,  // last version we posted an update notification for
    val waterOn: Boolean = false,         // water reminders
    val waterEveryHours: Int = 2,
    val waterFrom: String = "08:00",
    val waterTo: String = "21:00",
    val themeMode: String = "system",     // system | light | dark
)

/** Small key-value settings (S19) and the active profile. Not worth a table. */
class SettingsStore(private val context: Context) {
    private object K {
        val profile = stringPreferencesKey("active_profile")
        val ringtone = stringPreferencesKey("ringtone")
        val vibrate = booleanPreferencesKey("vibrate")
        val ring = intPreferencesKey("ring_minutes")
        val hide = booleanPreferencesKey("hide_names")
        val onboarded = booleanPreferencesKey("onboarded")
        val sound = booleanPreferencesKey("sound_on")
        val style = stringPreferencesKey("reminder_style")
        val rounds = intPreferencesKey("max_rounds")
        val meals = stringPreferencesKey("meal_times")
        val autoUpdate = booleanPreferencesKey("auto_update")
        val notified = stringPreferencesKey("notified_version")
        val waterOn = booleanPreferencesKey("water_on")
        val waterEvery = intPreferencesKey("water_every_h")
        val waterFrom = stringPreferencesKey("water_from")
        val waterTo = stringPreferencesKey("water_to")
        val theme = stringPreferencesKey("theme_mode")
    }

    val flow: Flow<AppSettings> = context.store.data.map { p ->
        AppSettings(p[K.profile], p[K.ringtone], p[K.vibrate] ?: true, p[K.ring] ?: 2, p[K.hide] ?: false, p[K.onboarded] ?: false,
            p[K.sound] ?: true, p[K.style] ?: "full", p[K.rounds] ?: 3, p[K.meals]?.split(",") ?: AppSettings().meals,
            p[K.autoUpdate] ?: true, p[K.notified],
            p[K.waterOn] ?: false, p[K.waterEvery] ?: 2, p[K.waterFrom] ?: "08:00", p[K.waterTo] ?: "21:00",
            p[K.theme] ?: "system")
    }

    suspend fun current(): AppSettings = flow.first()

    private suspend fun <T> set(key: Preferences.Key<T>, value: T?) {
        context.store.edit { if (value == null) it.remove(key) else it[key] = value }
    }

    suspend fun setActiveProfile(id: String) = set(K.profile, id)
    suspend fun setRingtone(uri: String?) = set(K.ringtone, uri)
    suspend fun setVibrate(on: Boolean) = set(K.vibrate, on)
    suspend fun setRingMinutes(m: Int) = set(K.ring, m)
    suspend fun setHideNames(on: Boolean) = set(K.hide, on)
    suspend fun setOnboarded() = set(K.onboarded, true)
    suspend fun setSoundOn(on: Boolean) = set(K.sound, on)
    suspend fun setReminderStyle(v: String) = set(K.style, v)
    suspend fun setMaxRounds(n: Int) = set(K.rounds, n)
    suspend fun setMeals(m: List<String>) = set(K.meals, m.joinToString(","))
    suspend fun setAutoUpdate(on: Boolean) = set(K.autoUpdate, on)
    suspend fun setNotifiedVersion(v: String) = set(K.notified, v)
    suspend fun setWater(on: Boolean? = null, everyHours: Int? = null, from: String? = null, to: String? = null) = context.store.edit { p ->
        on?.let { p[K.waterOn] = it }; everyHours?.let { p[K.waterEvery] = it }; from?.let { p[K.waterFrom] = it }; to?.let { p[K.waterTo] = it }
    }
    suspend fun setThemeMode(v: String) = set(K.theme, v)
    suspend fun clear() = context.store.edit { it.clear() }
}
