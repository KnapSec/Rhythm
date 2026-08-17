package com.knapsec.rhythm.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.core.model.Badge
import com.knapsec.rhythm.core.model.DayTally
import com.knapsec.rhythm.core.model.LevelInfo
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.StreakSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class StatsUiState(
    val level: LevelInfo? = null,
    val xp: Int = 0,
    val streaks: StreakSummary = StreakSummary(),
    val totalCompleted: Int = 0,
    val badges: List<Badge> = emptyList(),
    val categoryTotals: Map<ActivityCategory, Int> = emptyMap(),
    /** Last 12 weeks of activity, oldest first — the heat grid on the screen. */
    val recentDays: List<DayTally> = emptyList(),
    val loading: Boolean = true,
) {
    val unlockedCount: Int get() = badges.count { it.unlocked }
}

class StatsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(StatsUiState())
    val state: StateFlow<StatsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    /**
     * Everything here is derived from the completion history on every load, never cached.
     *
     * It costs two queries. In exchange, the badge wall and the streak can never drift
     * from what actually happened — and a number a user believes is wrong does more
     * damage to their trust in the app than no number at all. Only the unlock *date* is
     * stored, because that is the one fact which cannot be recomputed.
     */
    fun refresh() {
        viewModelScope.launch {
            val tallies = container.occurrences.dayTallies()
            val completed = container.occurrences.completed()
            val previous = container.gamification.unlocks()

            val result = container.gamificationEngine.evaluate(tallies, completed, previous)

            // Newly earned badges are written back so their unlock date is fixed forever.
            // A streak broken next week must never revoke a badge already earned.
            result.newlyUnlocked
                .mapNotNull { badge -> badge.unlockedOn?.let { badge.id to it } }
                .toMap()
                .takeIf { it.isNotEmpty() }
                ?.let { container.gamification.recordUnlocks(it) }

            val today = LocalDate.now(container.clock)
            val window = today.minusWeeks(12)
            val byDate = tallies.associateBy { it.date }

            _state.value = StatsUiState(
                level = result.state.level,
                xp = result.state.xp,
                streaks = result.state.streaks,
                totalCompleted = result.state.totalCompleted,
                badges = result.state.badges,
                categoryTotals = result.state.categoryTotals,
                // Days with no activity are materialised as empty tallies rather than
                // omitted, so the grid shows the gaps — which is the honest picture, and
                // the one that makes a streak mean something.
                recentDays = generateSequence(window) { it.plusDays(1) }
                    .takeWhile { !it.isAfter(today) }
                    .map { date -> byDate[date] ?: DayTally(date, scheduled = 0, completed = 0) }
                    .toList(),
                loading = false,
            )
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { StatsViewModel(container) }
        }
    }
}
