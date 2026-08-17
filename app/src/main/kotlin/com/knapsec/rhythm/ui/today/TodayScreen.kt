package com.knapsec.rhythm.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.ui.components.DayProgressRing
import com.knapsec.rhythm.ui.components.EmptyState
import com.knapsec.rhythm.ui.components.OccurrenceCard
import java.time.Clock
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())

/**
 * How the day is broken up.
 *
 * Nine cards in one undifferentiated list read as nine copies of the same thing. People
 * do not think of their day as a flat list either — they think in parts of the day, so
 * the timeline is grouped the way it is actually experienced.
 */
private enum class DayPart(val label: String, val start: LocalTime) {
    MORNING("Morning", LocalTime.MIN),
    AFTERNOON("Afternoon", LocalTime.NOON),
    EVENING("Evening", LocalTime.of(17, 0)),
    ;

    companion object {
        fun of(time: LocalTime): DayPart = when {
            time < AFTERNOON.start -> MORNING
            time < EVENING.start -> AFTERNOON
            else -> EVENING
        }
    }
}

@Composable
fun TodayScreen(
    state: TodayUiState,
    clock: Clock,
    onToggle: (Occurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = LocalDateTime.now(clock)
    // The next thing due is the single most useful piece of information on this screen,
    // so it is the only card that gets emphasis.
    val nextKey = state.occurrences
        .firstOrNull { it.localDateTime.isAfter(now) && it.status == OccurrenceStatus.PENDING }
        ?.key

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { TodayHeader(state = state, clock = clock) }

        if (state.occurrences.isEmpty() && !state.loading) {
            item {
                EmptyState(
                    title = "A clear day",
                    body = "Nothing is scheduled yet. Add a routine, or start from a template.",
                )
            }
        }

        if (state.allDone) {
            item { DayCompleteCard() }
        }

        val grouped = state.occurrences.groupBy { DayPart.of(it.localDateTime.toLocalTime()) }
        DayPart.entries.forEach { part ->
            val items = grouped[part].orEmpty()
            if (items.isEmpty()) return@forEach

            item(key = "header-${part.name}") {
                DayPartHeader(
                    label = part.label,
                    done = items.count { it.status == OccurrenceStatus.DONE },
                    total = items.count { it.status != OccurrenceStatus.SKIPPED_QUIET },
                )
            }
            items.forEach { occurrence ->
                item(key = occurrence.key) {
                    OccurrenceCard(
                        occurrence = occurrence,
                        isNext = occurrence.key == nextKey,
                        onToggle = { onToggle(occurrence) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(state: TodayUiState, clock: Clock, modifier: Modifier = Modifier) {
    val hour = LocalDateTime.now(clock).hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }

    Column(modifier = modifier.padding(top = 20.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = state.date.format(DAY_FORMAT),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.streak > 0) {
                    Spacer(Modifier.height(10.dp))
                    StreakChip(days = state.streak)
                }
            }
            if (state.scheduled > 0) {
                DayProgressRing(completed = state.completed, scheduled = state.scheduled)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/**
 * The streak.
 *
 * Amber appears nowhere else in the app. Reserving one colour exclusively for reward is
 * what lets a small chip carry real weight on an otherwise cool screen — if buttons and
 * links used it too, this would just be another orange thing.
 */
@Composable
private fun StreakChip(days: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier,
    ) {
        Text(
            text = "🔥  $days day${if (days == 1) "" else "s"} in a row",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DayPartHeader(label: String, done: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "$done/$total",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Finishing the day should feel like something happened.
 *
 * The reference apps mark completion with a full-bleed illustrated celebration. Rhythm's
 * direction is quieter than that, so it earns the moment with the reward colour and a
 * sentence rather than confetti — but it does not let the day end with no acknowledgement.
 */
@Composable
private fun DayCompleteCard(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = "🎉", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "That's the whole day",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "Every routine ticked off. See you tomorrow.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                textAlign = TextAlign.Center,
            )
        }
    }
}
