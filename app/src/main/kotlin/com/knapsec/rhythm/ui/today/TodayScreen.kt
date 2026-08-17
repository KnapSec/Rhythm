package com.knapsec.rhythm.ui.today

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.ui.components.EmptyState
import com.knapsec.rhythm.ui.components.NowMarker
import com.knapsec.rhythm.ui.components.TimelineRow
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())

@Composable
fun TodayScreen(
    state: TodayUiState,
    clock: Clock,
    onToggle: (Occurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = LocalDateTime.now(clock)

    Column(modifier = modifier.fillMaxSize()) {
        TodayHeader(state = state)

        if (state.occurrences.isEmpty() && !state.loading) {
            EmptyState(
                title = "Nothing scheduled today",
                body = "Add a routine, or pick one from the templates to get started.",
            )
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.occurrences, now, onToggle)
            }
        }
    }
}

/**
 * Inserts the "now" marker in the gap where the current time actually falls, rather
 * than pinning it to the top or bottom. On a day that is half done, that line is the
 * single most useful thing on the screen.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexed(
    occurrences: List<Occurrence>,
    now: LocalDateTime,
    onToggle: (Occurrence) -> Unit,
) {
    val firstUpcoming = occurrences.indexOfFirst { it.localDateTime.isAfter(now) }

    items(occurrences.size) { index ->
        if (index == firstUpcoming && index > 0) NowMarker()
        val occurrence = occurrences[index]
        TimelineRow(
            occurrence = occurrence,
            isNow = index == firstUpcoming,
            onToggle = { onToggle(occurrence) },
        )
    }
}

@Composable
private fun TodayHeader(state: TodayUiState, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(
        targetValue = if (state.scheduled == 0) 0f else state.completed.toFloat() / state.scheduled,
        animationSpec = spring(stiffness = 200f),
        label = "dayProgress",
    )

    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = state.date.format(DAY_FORMAT),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.streak > 0) {
                // Amber is reserved for reward, so the streak is the only warm thing on
                // an otherwise cool screen — which is what makes it read as a prize.
                Text(
                    text = "🔥 ${state.streak}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.semantics {
                        contentDescription = "${state.streak} day streak"
                    },
                )
            }
        }

        if (state.scheduled > 0) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .semantics {
                        contentDescription =
                            "${state.completed} of ${state.scheduled} done today"
                    },
                color = if (state.allDone) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.allDone) {
                    "Every routine done today."
                } else {
                    "${state.completed} of ${state.scheduled} done"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
