package com.knapsec.rhythm.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.alarm.SyncReason
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.SoundTone
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val loading: Boolean = true,
)

/**
 * Settings, and the scheduling side effects each one has.
 *
 * Every write goes through [AppContainer.settings] rather than being held in UI state, so
 * the scheduler and the screen observe the same source and can never disagree about what
 * the user chose.
 *
 * The interesting part of this class is not the writes — it is knowing which ones change
 * *when reminders fire* and therefore need the schedule regenerated. Wake, sleep and
 * quiet hours all move existing occurrences, so they resync. Sound, tone and vibration
 * only change how a reminder presents itself when it arrives, so they do not.
 */
class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val state = container.settings.settings
        .map { SettingsUiState(settings = it, loading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(),
        )

    // ── Your day ─────────────────────────────────────────────────────────────────
    // ANCHOR routines are stored as an offset from these, never as a clock time, so
    // moving one of these moves every reminder hung off it. Hence the resync.

    fun setWakeTime(time: LocalTime) {
        editAndResync { it.copy(wakeTime = time) }
    }

    fun setSleepTime(time: LocalTime) {
        editAndResync { it.copy(sleepTime = time) }
    }

    // ── Quiet hours ──────────────────────────────────────────────────────────────

    fun setQuietHoursEnabled(enabled: Boolean) {
        editAndResync { it.copy(quietHours = it.quietHours.copy(enabled = enabled)) }
    }

    fun setQuietStart(time: LocalTime) {
        editAndResync { it.copy(quietHours = it.quietHours.copy(start = time)) }
    }

    fun setQuietEnd(time: LocalTime) {
        editAndResync { it.copy(quietHours = it.quietHours.copy(end = time)) }
    }

    // ── Sound and vibration ──────────────────────────────────────────────────────
    // No resync: these are read at delivery time, not at scheduling time.

    fun setSoundEnabled(enabled: Boolean) {
        edit { it.copy(soundEnabled = enabled) }
    }

    fun setSoundTone(tone: SoundTone) {
        edit { it.copy(soundTone = tone) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        edit { it.copy(vibrationEnabled = enabled) }
    }

    // ── Reminders ────────────────────────────────────────────────────────────────

    /**
     * Clamped here as well as in the UI.
     *
     * `AppSettings` throws outside 1..120, and it is constructed inside
     * `SettingsRepository.update` — so an out-of-range value would not be a rejected
     * edit, it would be an exception thrown while writing to DataStore. Clamping is the
     * cheap way to make that unreachable no matter which caller gets it wrong.
     */
    fun setAutoSnoozeMinutes(minutes: Int) {
        edit { it.copy(autoSnoozeMinutes = minutes.coerceIn(SNOOZE_MIN, SNOOZE_MAX)) }
    }

    /**
     * Switching the delivery mechanism has to re-arm what is already armed.
     *
     * The syncer's reconcile only arms occurrences that have no alarm yet, so on its own
     * it would leave every currently-armed reminder on the old mechanism until it fired.
     * Cancelling them first — the same thing the boot receiver does — makes the switch
     * mean something today rather than tomorrow.
     */
    fun setMaxReliabilityMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settings.update { it.copy(maxReliabilityMode = enabled) }
            for (alarm in container.alarms.armed()) {
                container.alarmScheduler.cancel(alarm.slot, alarm.occurrenceKey)
                container.alarms.release(alarm.slot)
            }
            container.syncer.sync(SyncReason.DATA_EDIT)
        }
    }

    private fun edit(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { container.settings.update(transform) }
    }

    private fun editAndResync(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            container.settings.update(transform)
            container.syncer.sync(SyncReason.DATA_EDIT)
        }
    }

    companion object {
        /** Mirrors the `require` in `AppSettings`. Kept public so the UI clamps identically. */
        const val SNOOZE_MIN = 1
        const val SNOOZE_MAX = 120

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container) }
        }
    }
}
