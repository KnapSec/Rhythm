package com.knapsec.rhythm.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceKey
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.reliability.ReliabilityCheck
import com.knapsec.rhythm.ui.components.DayProgressRing
import com.knapsec.rhythm.ui.components.EmptyState
import com.knapsec.rhythm.ui.components.IntervalGroupCard
import com.knapsec.rhythm.ui.components.OccurrenceCard
import com.knapsec.rhythm.ui.components.TimelineItem
import com.knapsec.rhythm.ui.components.toTimelineItems
import com.knapsec.rhythm.ui.theme.TabularLabelLarge
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEKDAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())
private val MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM", Locale.getDefault())
private val MONTH_YEAR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
private val DAY_LABEL_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val DAY_A11Y_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())

/**
 * How the day is broken up.
 *
 * Nine cards in one undifferentiated list read as nine copies of the same thing. People
 * do not think of their day as a flat list either — they think in parts of the day, so
 * the timeline is grouped the way it is actually experienced.
 */
internal enum class DayPart(val label: String, val start: LocalTime) {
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

internal val TimelineItem.sortTime: LocalTime
    get() = when (this) {
        is TimelineItem.Single -> occurrence.localDateTime.toLocalTime()
        is TimelineItem.Group -> occurrences.first().localDateTime.toLocalTime()
    }

/** The two callbacks [TodayScreen] fires — grouped so the composable stays under the parameter-count limit. */
data class TodayActions(
    val onToggle: (Occurrence) -> Unit,
    val onDateSelected: (LocalDate) -> Unit,
    val onAddRoutine: () -> Unit,
    val onBrowseTemplates: () -> Unit,
    val onOpenReliability: () -> Unit,
)

@Composable
fun TodayScreen(
    state: TodayUiState,
    clock: Clock,
    actions: TodayActions,
    modifier: Modifier = Modifier,
    highlight: HighlightRequest? = null,
    /** Live PROBLEM-level checks (plus a recent force-stop) — see [TodayRoute][com.knapsec.rhythm.ui.RhythmNavHost]. */
    reliabilityWarnings: List<ReliabilityCheck> = emptyList(),
) {
    val (onToggle, onDateSelected, onAddRoutine, onBrowseTemplates, onOpenReliability) = actions
    // Dismissing hides today's specific set of warnings, not warnings forever — a
    // *different* problem showing up later (or the same one surviving a fresh app
    // launch) should still interrupt. Keyed by the check ids, not just "any dismissed".
    var dismissedWarningIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val currentWarningIds = reliabilityWarnings.map { it.id }.toSet()
    val showWarningBanner = reliabilityWarnings.isNotEmpty() && currentWarningIds != dismissedWarningIds
    val now = LocalDateTime.now(clock)
    // The next thing due is the single most useful piece of information on this screen,
    // so it is the only card that gets emphasis.
    val nextKey = state.occurrences
        .firstOrNull { it.localDateTime.isAfter(now) && it.status == OccurrenceStatus.PENDING }
        ?.key

    val items = state.occurrences.toTimelineItems()
    val showEmptyState = state.occurrences.isEmpty() && !state.loading
    val listState = rememberLazyListState()
    val highlightKey = highlight?.occurrenceKey

    // A tapped notification/widget row lands here already scrolled to and briefly lit up
    // — otherwise "jump to this occurrence" would just be "switch to Today and go find
    // it yourself" again. Consumed after a beat rather than left highlighted forever, the
    // same "you tapped this, here it is" flash pattern as a mail client's opened message.
    LaunchedEffect(highlight, items, state.date) {
        if (highlight != null) {
            // The occurrence's own day may not be on screen yet — `vm.show(date)` and this
            // day's data arriving are two separate async hops, and this effect's `items`
            // key sees every intermediate frame, including ones still showing the day the
            // screen was on *before* the jump. Acting on that stale list would look up the
            // key, find nothing, and consume the highlight before the real data ever
            // arrives. Only look once the day actually on screen is the occurrence's own.
            val targetDate = OccurrenceKey.localDateTimeOf(highlight.occurrenceKey)?.toLocalDate()
            if (targetDate == null || targetDate == state.date) {
                val leadingCount =
                    LEADING_ITEM_COUNT + (if (showWarningBanner) 1 else 0) +
                        (if (showEmptyState) 1 else 0) + (if (state.allDone) 1 else 0)
                val index = highlightRowIndex(items, highlight.occurrenceKey, leadingCount)
                if (index != null) {
                    listState.animateScrollToItem(index)
                    delay(HIGHLIGHT_DURATION_MS)
                }
                highlight.onConsumed()
            }
        }
    }

    // An interval group's stepper always advances to the next pending instance while any
    // remain — a mis-tap has no way back until every instance is marked done, at which
    // point the control finally starts reversing. That gap ("I tapped '+' on water by
    // accident and can't undo it") is what this offers a way out of immediately, rather
    // than making the user finish the whole day's count just to back one tap out.
    val snackbarHostState = remember { SnackbarHostState() }
    var stepperUndo by remember { mutableStateOf<StepperUndo?>(null) }
    var stepperUndoToken by remember { mutableStateOf(0L) }

    LaunchedEffect(stepperUndo?.token) {
        val pending = stepperUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "${pending.activityTitle}: ${pending.done} of ${pending.total}",
            actionLabel = "Undo",
            withDismissAction = true,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) onToggle(pending.occurrence)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showWarningBanner) {
                item {
                    ReliabilityWarningBanner(
                        checks = reliabilityWarnings,
                        onOpen = onOpenReliability,
                        onDismiss = { dismissedWarningIds = currentWarningIds },
                    )
                }
            }

            item { TodayHero(state = state, clock = clock) }

            item {
                WeekStrip(
                    selectedDate = state.date,
                    today = LocalDate.now(clock),
                    onDateSelected = onDateSelected,
                )
            }

            if (showEmptyState) {
                item {
                    EmptyState(
                        title = "A clear day",
                        body = "Nothing is scheduled yet. Add a routine, or start from a template.",
                        // The body text told the user to do one of two things; it needs a
                        // way to actually do either, same as Routines' own empty state.
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onAddRoutine) { Text("Add routine") }
                                TextButton(onClick = onBrowseTemplates) { Text("Browse templates") }
                            }
                        },
                    )
                }
            }

            if (state.allDone) {
                item { DayCompleteCard() }
            }

            dayPartItems(
                items = items,
                nextKey = nextKey,
                highlightKey = highlightKey,
                onToggle = onToggle,
                onStepperIncrement = { group, occurrence ->
                    stepperUndo = StepperUndo(
                        occurrence = occurrence,
                        // group.done reflects state before this tap's async write lands.
                        activityTitle = group.title,
                        done = group.done + 1,
                        total = group.total,
                        token = stepperUndoToken++,
                    )
                },
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

/** An interval group's stepper tap that just marked an instance done, offered for undo. */
private data class StepperUndo(
    val occurrence: Occurrence,
    val activityTitle: String,
    val done: Int,
    val total: Int,
    val token: Long,
)

/**
 * "Reminders that actually fire" is the whole point of the app, so a check that says they
 * might not is shown here, above everything else, not only on the Reliability screen a
 * worried user has to already know exists. Scoped to PROBLEM-severity checks plus a
 * recent force-stop specifically — WARNING-level ones like Do Not Disturb or battery
 * optimisation are already ambient/frequent enough that a permanent Today banner for them
 * would just become wallpaper (see [com.knapsec.rhythm.ui.RhythmNavHost.TodayRoute]).
 */
@Composable
private fun ReliabilityWarningBanner(
    checks: List<ReliabilityCheck>,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (checks.size == 1) checks.first().title else "${checks.size} reliability issues",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = "Reminders may not reach you. Tap to see what's wrong.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

/** The Morning/Afternoon/Evening groups: a header pill, then each row in time order. */
private fun LazyListScope.dayPartItems(
    items: List<TimelineItem>,
    nextKey: String?,
    highlightKey: String?,
    onToggle: (Occurrence) -> Unit,
    onStepperIncrement: (TimelineItem.Group, Occurrence) -> Unit,
) {
    val grouped = items.groupBy { DayPart.of(it.sortTime) }
    DayPart.entries.forEach { part ->
        val partItems = grouped[part].orEmpty().sortedBy { it.sortTime }
        if (partItems.isEmpty()) return@forEach

        item(key = "header-${part.name}") {
            DayPartHeader(
                label = part.label,
                done = partItems.sumOf { it.doneCount() },
                total = partItems.sumOf { it.totalCount() },
            )
        }
        partItems.forEach { timelineItem ->
            item(key = timelineItem.key) {
                when (timelineItem) {
                    is TimelineItem.Single -> OccurrenceCard(
                        occurrence = timelineItem.occurrence,
                        isNext = timelineItem.occurrence.key == nextKey,
                        highlighted = highlightKey != null && timelineItem.matches(highlightKey),
                        onToggle = { onToggle(timelineItem.occurrence) },
                    )

                    is TimelineItem.Group -> IntervalGroupCard(
                        group = timelineItem,
                        isNext = timelineItem.occurrences.any { it.key == nextKey },
                        highlighted = highlightKey != null && timelineItem.matches(highlightKey),
                        onToggle = { occurrence ->
                            // group.nextPending is computed from status BEFORE this tap —
                            // if that's what's being targeted, the tap just incremented
                            // the count and should be offered an undo. Once the group is
                            // already full, nextPending is null and the tap is itself
                            // decrementing lastDone — that IS the undo, so it gets none.
                            val wasIncrement = timelineItem.nextPending?.key == occurrence.key
                            onToggle(occurrence)
                            if (wasIncrement) onStepperIncrement(timelineItem, occurrence)
                        },
                    )
                }
            }
        }
    }
}

private fun TimelineItem.doneCount(): Int = when (this) {
    is TimelineItem.Single -> if (occurrence.status == OccurrenceStatus.DONE) 1 else 0
    is TimelineItem.Group -> occurrences.count { it.status == OccurrenceStatus.DONE }
}

private fun TimelineItem.totalCount(): Int = when (this) {
    is TimelineItem.Single -> if (occurrence.status == OccurrenceStatus.SKIPPED_QUIET) 0 else 1
    is TimelineItem.Group -> occurrences.count { it.status != OccurrenceStatus.SKIPPED_QUIET }
}

/**
 * The hero: a giant tabular-figure date numeral, the way DearMe's home screen anchors
 * itself (validated at 25M installs) — but original composition, weekday and month spelt
 * out beside it rather than copied verbatim, and paired with the streak/progress ring
 * this app already earned rather than a bare number.
 */
@Composable
private fun TodayHero(state: TodayUiState, clock: Clock, modifier: Modifier = Modifier) {
    val hour = LocalDateTime.now(clock).hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }

    Column(modifier = modifier.padding(top = 12.dp, bottom = 6.dp)) {
        Text(
            text = greeting,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "%02d".format(state.date.dayOfMonth),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Column(
                    modifier = Modifier.padding(start = 10.dp, bottom = 10.dp),
                ) {
                    Text(
                        text = state.date.format(WEEKDAY_FORMAT),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = state.date.format(MONTH_FORMAT),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.scheduled > 0) {
                DayProgressRing(completed = state.completed, scheduled = state.scheduled)
            }
        }
        if (state.streak > 0) {
            Spacer(Modifier.height(12.dp))
            StreakChip(days = state.streak)
        }
        Spacer(Modifier.height(6.dp))
    }
}

/**
 * The date navigator: a Monday-first week strip with a month/year label and week-paging
 * arrows, in the shape MyRoutine's own home screen validates (a week strip above a
 * time-ordered agenda, not a hidden calendar behind a menu). Selecting a day re-queries
 * that day's occurrences through [TodayViewModel.show] — this is the only UI in the app
 * that reaches the date-scoping the view model already supported.
 */
@Composable
private fun WeekStrip(
    selectedDate: LocalDate,
    today: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monday = selectedDate.with(DayOfWeek.MONDAY)
    val week = (0 until DayOfWeek.entries.size).map { monday.plusDays(it.toLong()) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selectedDate.format(MONTH_YEAR_FORMAT),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onDateSelected(selectedDate.minusWeeks(1)) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous week",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onDateSelected(selectedDate.plusWeeks(1)) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next week",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEach { date ->
                DayCell(
                    date = date,
                    selected = date == selectedDate,
                    isToday = date == today,
                    onClick = { onDateSelected(date) },
                )
            }
        }
    }
}

/**
 * One day in the [WeekStrip]. Selected uses `primaryContainer` rather than the Material
 * default `secondaryContainer` — this app's amber is reserved for streaks alone (see
 * [RhythmNavHost]'s own nav-bar override of the same default), so a second thing turning
 * amber on selection would quietly break that rule.
 */
@Composable
private fun DayCell(
    date: LocalDate,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 6.dp)
            .semantics {
                contentDescription = date.format(DAY_A11Y_FORMAT)
                stateDescription = when {
                    selected -> "Selected"
                    isToday -> "Today"
                    else -> ""
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = date.format(DAY_LABEL_FORMAT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val ringModifier = if (isToday && !selected) {
            Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    shape = CircleShape,
                )
                .then(ringModifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${date.dayOfMonth}",
                style = TabularLabelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

/**
 * The streak.
 *
 * Amber appears nowhere else in the app. Reserving one colour exclusively for reward is
 * what lets a small chip carry real weight on an otherwise cool screen — if buttons and
 * links used it too, this would just be another orange thing. Tabular figures keep the
 * chip's width from jittering as the streak count changes.
 */
@Composable
private fun StreakChip(days: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = "🔥", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "$days",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = if (days == 1) "day streak" else "day streak",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun DayPartHeader(label: String, done: Int, total: Int, modifier: Modifier = Modifier) {
    val complete = total > 0 && done == total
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
        Surface(
            shape = RoundedCornerShape(50),
            color = if (complete) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
            Text(
                text = "$done/$total",
                style = MaterialTheme.typography.labelMedium,
                color = if (complete) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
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
        shape = MaterialTheme.shapes.large,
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
