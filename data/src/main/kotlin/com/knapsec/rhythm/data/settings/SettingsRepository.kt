package com.knapsec.rhythm.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.QuietHours
import com.knapsec.rhythm.core.model.SoundTone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rhythm_settings")

/**
 * App-wide settings, in DataStore rather than Room.
 *
 * These are a handful of scalars read on nearly every scheduling pass; a single-row
 * table would be more ceremony for less. DataStore also gives a Flow for free, so the
 * UI and the scheduler both observe the same source.
 *
 * Note this is deliberately NOT multi-process. Rhythm runs its receivers in the main
 * process for exactly this reason — see the note in the alarm layer.
 */
class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toAppSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val updated = transform(prefs.toAppSettings())
            prefs[Keys.WAKE] = updated.wakeTime.toSecondOfDay()
            prefs[Keys.SLEEP] = updated.sleepTime.toSecondOfDay()
            prefs[Keys.QUIET_ENABLED] = updated.quietHours.enabled
            prefs[Keys.QUIET_START] = updated.quietHours.start.toSecondOfDay()
            prefs[Keys.QUIET_END] = updated.quietHours.end.toSecondOfDay()
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.SOUND_TONE] = updated.soundTone.name
            val customSoundUri = updated.customSoundUri
            if (customSoundUri != null) {
                prefs[Keys.CUSTOM_SOUND_URI] = customSoundUri
            } else {
                prefs.remove(Keys.CUSTOM_SOUND_URI)
            }
            val customSoundName = updated.customSoundName
            if (customSoundName != null) {
                prefs[Keys.CUSTOM_SOUND_NAME] = customSoundName
            } else {
                prefs.remove(Keys.CUSTOM_SOUND_NAME)
            }
            prefs[Keys.VIBRATION] = updated.vibrationEnabled
            prefs[Keys.SNOOZE_MINUTES] = updated.autoSnoozeMinutes
            prefs[Keys.MAX_RELIABILITY] = updated.maxReliabilityMode
        }
    }

    /**
     * Falls back to the domain defaults for any key not yet written, so a fresh install
     * and a partially-migrated install both produce a valid AppSettings.
     */
    private fun Preferences.toAppSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            wakeTime = this[Keys.WAKE]?.asLocalTime() ?: defaults.wakeTime,
            sleepTime = this[Keys.SLEEP]?.asLocalTime() ?: defaults.sleepTime,
            quietHours = QuietHours(
                enabled = this[Keys.QUIET_ENABLED] ?: defaults.quietHours.enabled,
                start = this[Keys.QUIET_START]?.asLocalTime() ?: defaults.quietHours.start,
                end = this[Keys.QUIET_END]?.asLocalTime() ?: defaults.quietHours.end,
            ),
            soundEnabled = this[Keys.SOUND_ENABLED] ?: defaults.soundEnabled,
            soundTone = this[Keys.SOUND_TONE]?.let { runCatching { enumValueOf<SoundTone>(it) }.getOrNull() }
                ?: defaults.soundTone,
            customSoundUri = this[Keys.CUSTOM_SOUND_URI] ?: defaults.customSoundUri,
            customSoundName = this[Keys.CUSTOM_SOUND_NAME] ?: defaults.customSoundName,
            vibrationEnabled = this[Keys.VIBRATION] ?: defaults.vibrationEnabled,
            autoSnoozeMinutes = this[Keys.SNOOZE_MINUTES] ?: defaults.autoSnoozeMinutes,
            maxReliabilityMode = this[Keys.MAX_RELIABILITY] ?: defaults.maxReliabilityMode,
        )
    }

    /** Preferences store seconds-of-day as Int; LocalTime wants a Long. */
    private fun Int.asLocalTime(): LocalTime =
        LocalTime.ofSecondOfDay(coerceIn(0, 86_399).toLong())

    private object Keys {
        val WAKE = intPreferencesKey("wake_time_sec")
        val SLEEP = intPreferencesKey("sleep_time_sec")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_enabled")
        val QUIET_START = intPreferencesKey("quiet_start_sec")
        val QUIET_END = intPreferencesKey("quiet_end_sec")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_TONE = stringPreferencesKey("sound_tone")
        val CUSTOM_SOUND_URI = stringPreferencesKey("custom_sound_uri")
        val CUSTOM_SOUND_NAME = stringPreferencesKey("custom_sound_name")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val MAX_RELIABILITY = booleanPreferencesKey("max_reliability_mode")
    }
}
