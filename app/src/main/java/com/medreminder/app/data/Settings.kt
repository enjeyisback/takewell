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
    }

    val flow: Flow<AppSettings> = context.store.data.map { p ->
        AppSettings(p[K.profile], p[K.ringtone], p[K.vibrate] ?: true, p[K.ring] ?: 2, p[K.hide] ?: false, p[K.onboarded] ?: false)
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
    suspend fun clear() = context.store.edit { it.clear() }
}
