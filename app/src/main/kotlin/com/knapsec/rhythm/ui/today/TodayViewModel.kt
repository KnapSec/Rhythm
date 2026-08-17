package com.knapsec.rhythm.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.alarm.SyncReason
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayUiState(
    val date: LocalDate,
    private val allOccurrences: List<Occurrence> = emptyList(),
    val streak: Int = 0,
    val loading: Boolean = true,
) {
    /**
     * What the timeline actually shows.
     *
     * A completed one-off task drops off: it is done, and leaving it ticked is clutter.
     * A completed routine stays, because seeing the shape of the day you had is the
     * whole point of a habit tracker.
     */
    val occurrences: List<Occurrence> get() = allOccurrences.filterNot {
        it.hiddenWhenDone && it.status == OccurrenceStatus.DONE
    }

    /** Reminders have nothing to complete, so they are not part of the day's score. */
    private val scorable: List<Occurrence> get() = allOccurrences.filter {
        it.isCompletable && it.status != OccurrenceStatus.SKIPPED_QUIET
    }

    val completed: Int get() = scorable.count { it.status == OccurrenceStatus.DONE }
    val scheduled: Int get() = scorable.size
    val allDone: Boolean get() = scheduled > 0 && completed == scheduled
}

class TodayViewModel(private val container: AppContainer) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now(container.clock))

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = combine(
        selectedDate,
        selectedDate.flatMapLatest { container.occurrences.observeDay(it) },
        streakFlow(),
    ) { date, occurrences, streak ->
        TodayUiState(date = date, allOccurrences = occurrences, streak = streak, loading = false)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(date = LocalDate.now(container.clock)),
    )

    /**
     * Streaks are recomputed from history rather than cached.
     *
     * It costs a query, and it means the number on screen can never drift from what the
     * data actually says — which matters, because a streak the user believes is wrong is
     * worse than no streak at all.
     */
    private fun streakFlow() = container.gamification.observeUnlocks().let { unlocks ->
        combine(unlocks, selectedDate) { _, _ ->
            container.streaks.summarise(container.occurrences.dayTallies()).current
        }
    }

    fun show(date: LocalDate) {
        selectedDate.value = date
    }

    fun toggle(occurrence: Occurrence) {
        viewModelScope.launch {
            if (occurrence.status == OccurrenceStatus.DONE) {
                container.occurrences.markNotDone(occurrence.key)
            } else {
                container.occurrences.markDone(occurrence.key, container.clock.instant())
            }
            // Completing something can change what should be armed next, and the app
            // being open is itself one of the five repair triggers.
            container.syncer.sync(SyncReason.DATA_EDIT)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { TodayViewModel(container) }
        }
    }
}
