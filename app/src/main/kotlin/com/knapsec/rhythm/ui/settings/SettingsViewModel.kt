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
import com.knapsec.rhythm.data.backup.BackupFormatException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalTime

/** A one-line result the screen shows once, in a snackbar, then clears — never persisted. */
sealed interface BackupOutcome {
    data class ExportSucceeded(val activityCount: Int) : BackupOutcome
    data class ImportSucceeded(val activityCount: Int, val historyCount: Int) : BackupOutcome
    data class Failed(val message: String) : BackupOutcome
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val loading: Boolean = true,
    val backupOutcome: BackupOutcome? = null,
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

    private val backupOutcome = MutableStateFlow<BackupOutcome?>(null)

    val state = combine(container.settings.settings, backupOutcome) { settings, outcome ->
        SettingsUiState(settings = settings, loading = false, backupOutcome = outcome)
    }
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

    /** Result of the system sound picker. Switches to CUSTOM immediately — picking one implies choosing it. */
    fun setCustomSound(uri: String, name: String) {
        edit { it.copy(soundTone = SoundTone.CUSTOM, customSoundUri = uri, customSoundName = name) }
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

    // ── Backup / restore ─────────────────────────────────────────────────────────
    // The screen owns the SAF picker (a `Uri` is a UI-layer concept); this only ever
    // sees the stream it opens from that Uri.
    //
    // The stream is closed *inside* the launched coroutine (`use { }` wraps the actual
    // read/write), not by the caller before handing it over: `export`/`import` are
    // suspend calls running on a coroutine that has not necessarily completed by the
    // time this function returns, so closing the stream at the call site would race the
    // write and close it out from under `BackupManager` — exactly the "Stream Closed"
    // failure this comment exists to stop someone reintroducing.

    fun exportBackup(out: OutputStream) {
        viewModelScope.launch {
            val outcome = runCatching {
                out.use {
                    val count = container.activities.all().size
                    container.backupManager.export(it)
                    BackupOutcome.ExportSucceeded(count)
                }
            }.getOrElse { BackupOutcome.Failed(it.message ?: "Export failed") }
            backupOutcome.value = outcome
        }
    }

    /**
     * A restored routine can change what should fire and when, so this ends the same
     * way every other data edit does: a resync, not just a database write.
     */
    fun importBackup(input: InputStream) {
        viewModelScope.launch {
            val outcome = runCatching {
                val summary = input.use { container.backupManager.import(it) }
                container.syncer.sync(SyncReason.DATA_EDIT)
                BackupOutcome.ImportSucceeded(summary.activities, summary.completedOccurrences)
            }.getOrElse {
                val message = if (it is BackupFormatException) {
                    it.message ?: "That file isn't a Rhythm backup."
                } else {
                    "Import failed: ${it.message ?: it.javaClass.simpleName}"
                }
                BackupOutcome.Failed(message)
            }
            backupOutcome.value = outcome
        }
    }

    fun clearBackupOutcome() {
        backupOutcome.value = null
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
