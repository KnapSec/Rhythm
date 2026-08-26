package com.knapsec.rhythm.ui.routines

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.ui.components.EmptyState
import com.knapsec.rhythm.ui.components.SectionHeader
import com.knapsec.rhythm.ui.components.activeSwitchColors
import com.knapsec.rhythm.ui.components.colorFor
import com.knapsec.rhythm.ui.components.iconFor
import com.knapsec.rhythm.ui.components.labelFor
import com.knapsec.rhythm.ui.theme.LocalReduceMotion
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/** "21 Aug" — used for one-off dates far enough away that a weekday name is ambiguous. */
private val DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

/** "21 Aug 2027" — only when the year differs from the reference date's. */
private val DATE_WITH_YEAR_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

private val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

/** An en dash with spaces reads as a range; a hyphen reads as a typo. */
private const val RANGE_DASH = " – "

/** What an item with no schedule at all is called, everywhere it is shown. */
const val UNDATED_SUMMARY: String = "No date yet"

// ─────────────────────────────────────────────────────────────────────────────
// Human-readable schedules
//
// Shared with the editor, which shows the very same sentence live as the form is
// filled in — so what the user is told they are building is literally the string the
// list will show them afterwards.
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Reads a set of weekdays out loud.
 *
 * "Every day" and "Weekdays" are how people actually describe these patterns; spelling
 * out seven abbreviations instead would be accurate and unreadable.
 */
fun describeDays(days: Set<DayOfWeek>): String = when {
    days.isEmpty() -> "No days"
    days.size == DayOfWeek.entries.size -> "Every day"
    days == Activity.WEEKDAYS -> "Weekdays"
    days == WEEKEND -> "Weekends"
    // DayOfWeek.entries is Monday-first, so the abbreviations come out in week order
    // regardless of what order the set was built in.
    else -> DayOfWeek.entries
        .filter { it in days }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
}

/**
 * A one-line description of when an item happens.
 *
 *  * `Fixed`    → "Every day at 8:00 AM" · "Weekdays at 8:00 AM" · "Mon, Wed, Fri at 8:00 AM"
 *  * `Anchor`   → "10 min after you wake (7:10 AM)" · "1 hr before bed (10:00 PM)"
 *  * `Interval` → "Every 90 min, 9:00 AM – 6:00 PM"
 *  * `Range`    → "9:30 AM – 12:00 PM"
 *  * `Once`     → "Thursday at 10:00 AM" · "Tomorrow at 10:00 AM" · "Thu 4 Sep at 10:00 AM"
 *
 * [settings] is what makes an anchor describable at all: "10 min after you wake" is only
 * half an answer, and the resolved clock time in brackets is the half a user scanning the
 * list actually wants. It is shown for anchors alone, because every other type already
 * states its own time.
 *
 * [days] defaults to every day so the function can be called with a bare schedule — the
 * editor's live preview does exactly that while a draft is still being assembled. It is
 * ignored for `Once`, which is pinned to a date rather than to weekdays.
 *
 * [today] turns a one-off date into "Today" or "Thursday" instead of a bare calendar date.
 * Passing null is allowed and simply produces the unambiguous long form.
 */
fun Schedule.describe(
    settings: AppSettings,
    days: Set<DayOfWeek> = Activity.ALL_DAYS,
    today: LocalDate? = null,
): String {
    val core = describeTiming(settings, today)

    return when (this) {
        // Pinned to its own date. Weekdays mean nothing to it, so they are not mentioned.
        is Schedule.Once -> core

        // Fixed times read best with the days in front: "Weekdays at 8:00 AM".
        is Schedule.Fixed ->
            if (days.isEmpty()) "$core · no days selected" else "${describeDays(days)} at ${time.format(TIME_FORMAT)}"

        // The rest carry their own clause already, so days go on the end and are dropped
        // entirely in the common every-day case.
        is Schedule.Anchor, is Schedule.Interval, is Schedule.Range -> when {
            days.isEmpty() -> "$core · no days selected"
            days.size == DayOfWeek.entries.size -> core
            else -> "$core · ${describeDays(days)}"
        }
    }
}

/** The schedule's own clause, with no weekday context. */
private fun Schedule.describeTiming(settings: AppSettings, today: LocalDate?): String =
    when (this) {
        is Schedule.Fixed -> "At ${time.format(TIME_FORMAT)}"

        is Schedule.Once ->
            "${describeDate(at.toLocalDate(), today)} at ${at.toLocalTime().format(TIME_FORMAT)}"

        is Schedule.Anchor ->
            "${describeAnchorOffset(anchor, offset)} " +
                "(${anchorClockTime(settings).format(TIME_FORMAT)})"

        is Schedule.Interval ->
            "Every ${describeInterval(every)}, " +
                "${start.format(TIME_FORMAT)}$RANGE_DASH${end.format(TIME_FORMAT)}"

        is Schedule.Range -> {
            val window = "${start.format(TIME_FORMAT)}$RANGE_DASH${end.format(TIME_FORMAT)}"
            // A block that wraps midnight is legitimate — a wind-down or a sleep window —
            // but "10:00 PM – 6:00 AM" is ambiguous without saying so.
            if (crossesMidnight) "$window (overnight)" else window
        }
    }

/**
 * How a one-off's date is named.
 *
 * "Thursday" is the friendliest form and the most dangerous one: it is only unambiguous
 * inside the coming week. Past that it falls back to a calendar date, and past this year
 * it adds the year — a task called "Thursday" that is actually fourteen months away is a
 * missed deadline waiting to happen.
 */
private fun describeDate(date: LocalDate, today: LocalDate?): String = when {
    today == null -> longDate(date, today)
    date == today -> "Today"
    date == today.plusDays(1) -> "Tomorrow"
    date == today.minusDays(1) -> "Yesterday"
    date.isAfter(today) && date.isBefore(today.plusDays(7)) ->
        date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    else -> longDate(date, today)
}

private fun longDate(date: LocalDate, today: LocalDate?): String {
    val short = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    val sameYear = today != null && date.year == today.year
    val formatter = if (sameYear) DATE_FORMAT else DATE_WITH_YEAR_FORMAT
    return "$short ${date.format(formatter)}"
}

/** "10 min after you wake", "1 hr before bed", "When you wake". */
private fun describeAnchorOffset(anchor: AnchorPoint, offset: Duration): String {
    val minutes = offset.toMinutes()
    val anchorName = when (anchor) {
        AnchorPoint.WAKE -> "you wake"
        AnchorPoint.SLEEP -> "bed"
    }
    return when {
        minutes == 0L -> when (anchor) {
            AnchorPoint.WAKE -> "When you wake"
            AnchorPoint.SLEEP -> "At bedtime"
        }
        minutes > 0L -> "${describeMinutes(minutes)} after $anchorName"
        else -> "${describeMinutes(-minutes)} before $anchorName"
    }
}

/**
 * "45 min", "1 hr", "2 hrs", "1 hr 30 min".
 *
 * Only the hour word takes a plural. "min" is an invariant abbreviation, and "10 mins"
 * reads like a typo where "2 hr" reads like a bug.
 */
private fun describeMinutes(totalMinutes: Long): String {
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0L && minutes > 0L -> "${describeHours(hours)} $minutes min"
        hours > 0L -> describeHours(hours)
        else -> "$totalMinutes min"
    }
}

private fun describeHours(hours: Long): String = if (hours == 1L) "1 hr" else "$hours hrs"

/**
 * How often an interval repeats.
 *
 * Whole hours get the word — "Every hour" — because that is how anyone would say it.
 * Everything else stays in the minutes the user typed: "Every 90 min", never
 * "Every 1 hr 30 min", which is the same fact made harder to read.
 */
private fun describeInterval(every: Duration): String {
    val minutes = every.toMinutes()
    return when {
        minutes == 60L -> "hour"
        minutes > 60L && minutes % 60L == 0L -> describeHours(minutes / 60)
        else -> "$minutes min"
    }
}

/** Where an anchored routine actually lands today, given the user's wake and sleep times. */
fun Schedule.Anchor.anchorClockTime(settings: AppSettings): LocalTime {
    val base = when (anchor) {
        AnchorPoint.WAKE -> settings.wakeTime
        AnchorPoint.SLEEP -> settings.sleepTime
    }
    // LocalTime.plus wraps at midnight, which is exactly right: "1 hr after bed" at 23:30
    // is 00:30, not an error.
    return base.plus(offset)
}

/**
 * Minutes past midnight, used only to order the list.
 *
 * Anchored routines have no clock time of their own, so they are placed where they will
 * actually land — otherwise "10 min after you wake" would sort to the top of the day
 * regardless of when the user gets up.
 */
fun Schedule.sortKeyMinutes(settings: AppSettings): Int = when (this) {
    is Schedule.Fixed -> time.toSecondOfDay() / 60
    is Schedule.Once -> at.toLocalTime().toSecondOfDay() / 60
    is Schedule.Anchor -> anchorClockTime(settings).toSecondOfDay() / 60
    is Schedule.Interval -> start.toSecondOfDay() / 60
    is Schedule.Range -> start.toSecondOfDay() / 60
}

/**
 * The line under an item's title.
 *
 * Undated items say so plainly rather than being left blank — a row with nothing where the
 * time should be reads as a rendering fault, not as a deliberate state.
 */
fun Activity.scheduleSummary(settings: AppSettings, today: LocalDate? = null): String =
    schedule?.describe(settings, repeatDays, today) ?: UNDATED_SUMMARY

/**
 * Named separately from `labelFor(ActivityCategory)` rather than overloaded, so a reader
 * never has to work out which of two same-named functions a call resolves to.
 */
fun kindLabel(kind: ActivityKind): String = when (kind) {
    ActivityKind.ROUTINE -> "Routine"
    ActivityKind.TASK -> "Task"
    ActivityKind.REMINDER -> "Reminder"
}

// ─────────────────────────────────────────────────────────────────────────────
// Screen
// ─────────────────────────────────────────────────────────────────────────────

/**
 * The routine library.
 *
 * Grouped by category rather than shown flat. Today is already the chronological view;
 * this screen is where an item is *found* in order to be changed, and category is the
 * only grouping a user thinks in ("where are my sleep ones"). A flat list ordered by
 * creation date would put something added last week in the middle of nowhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(
    state: RoutinesUiState,
    recentlyDeleted: DeletedRoutine?,
    onAdd: () -> Unit,
    onEdit: (Activity) -> Unit,
    onSetEnabled: (Activity, Boolean) -> Unit,
    onDelete: (Activity) -> Unit,
    onUndoDelete: () -> Unit,
    onUndoExpired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // Deleting an item also drops everything it had queued ahead of it, so the undo has to
    // be offered rather than merely allowed. Keyed on the token so a second delete
    // re-shows the snackbar instead of being treated as no change.
    LaunchedEffect(recentlyDeleted?.token) {
        val deleted = recentlyDeleted ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Deleted “${deleted.routine.title}”",
            actionLabel = "Undo",
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) onUndoDelete() else onUndoExpired()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Routines",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                // Material's default top bar is `surface` — pure white here — which cut a
                // hard band across the warm canvas and made the screen look like two
                // pages stitched together. Matching the background lets the content float
                // on one continuous surface, as it does on Today.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        // The button's own label already says "New routine"; repeating it
                        // on the icon makes TalkBack announce it twice.
                        contentDescription = null,
                    )
                },
                text = { Text("New routine") },
                modifier = Modifier.semantics { contentDescription = "Add a new routine" },
            )
        },
    ) { innerPadding ->
        if (state.showEmptyState) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
            ) {
                EmptyState(
                    title = "Nothing here yet",
                    body = "Add the first thing you'd like a nudge about — a glass of " +
                        "water, a walk, lights out. You can change it whenever you like.",
                    action = {
                        TextButton(onClick = onAdd) { Text("Add your first routine") }
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    // Room for the FAB to float over the last card rather than on it.
                    bottom = innerPadding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.sections.forEach { section ->
                    item(key = "header-${section.category.name}") {
                        SectionHeader(
                            text = "${labelFor(section.category)} · ${section.routines.size}",
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .semantics { heading() },
                        )
                    }
                    items(
                        items = section.routines,
                        key = { routine -> routine.id },
                    ) { routine ->
                        RoutineRow(
                            routine = routine,
                            settings = state.settings,
                            today = state.today,
                            onEdit = { onEdit(routine) },
                            onDelete = { onDelete(routine) },
                            onSetEnabled = { enabled -> onSetEnabled(routine, enabled) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * One item in the library.
 *
 * The whole card edits; long-press deletes. Long-press is not a hidden gesture for screen
 * reader users — `onLongClickLabel` publishes it as a named accessibility action, so
 * TalkBack offers "Delete routine" in its actions menu without anyone having to guess.
 */
@Composable
private fun RoutineRow(
    routine: Activity,
    settings: AppSettings,
    today: LocalDate,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current

    // A paused item recedes rather than disappearing. The colour shift is the polite half
    // of that signal; the word "Paused" below is the half that survives greyscale.
    val titleColor by animateColorAsState(
        targetValue = if (routine.enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = if (reduceMotion) snap() else spring(),
        label = "routineTitleColor",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Edit routine",
                onLongClickLabel = "Delete routine",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                },
                onClick = onEdit,
            ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        // The warm canvas separates the cards. Shadows would only add noise.
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CategoryMark(
                category = routine.category,
                emoji = routine.emoji,
                dimmed = !routine.enabled,
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routine.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )

                Spacer(Modifier.height(4.dp))
                Text(
                    text = routine.scheduleSummary(settings, today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // The category is deliberately NOT repeated here: every row on this screen
                // already sits under a category heading, so printing it again was pure
                // visual noise. It has not simply been dropped, though — colour must never
                // be the only carrier of meaning, so the mark to the left now announces
                // the category to a screen reader instead of being decorative.
                val meta = buildString {
                    if (routine.kind != ActivityKind.ROUTINE) append(kindLabel(routine.kind))
                    if (!routine.enabled) {
                        if (isNotEmpty()) append(" · ")
                        append("Paused")
                    }
                }
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Switch(
                checked = routine.enabled,
                onCheckedChange = onSetEnabled,
                colors = activeSwitchColors(),
                modifier = Modifier.semantics {
                    contentDescription = "${routine.title} reminders"
                    stateDescription = if (routine.enabled) "On" else "Paused"
                },
            )
        }
    }
}

/**
 * The item's mark: its own emoji if it has one, otherwise the category icon.
 *
 * A user-chosen emoji is shown bare and large — DESIGN.md §3 names "emoji shrunk inside
 * a pale tinted circle" as the single most recognisable generic-Compose-app tell, and
 * both DearMe's and MyRoutine's own seed data (`☕ 커피 내리기`, `🧘 스트레칭`) confirm bare
 * emoji as the real convention this category of app uses. The category-icon fallback
 * keeps its tinted disc: an icon with no colour behind it reads as unstyled, and the
 * anti-slop rule is specifically about emoji, which already carries its own colour.
 */
@Composable
private fun CategoryMark(
    category: ActivityCategory,
    emoji: String?,
    dimmed: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = colorFor(category)

    if (emoji != null) {
        Box(
            modifier = modifier
                .size(44.dp)
                // Same category label a screen reader would get from the tinted-disc
                // fallback below — colour/shape is never the only carrier of meaning,
                // and here there is no colour at all to carry it.
                .semantics { contentDescription = labelFor(category) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = emoji,
                fontSize = BARE_EMOJI_SIZE,
                modifier = Modifier.alpha(if (dimmed) DIMMED_ALPHA else 1f),
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(44.dp)
                .background(accent.copy(alpha = if (dimmed) 0.08f else 0.16f), CircleShape)
                .semantics { contentDescription = labelFor(category) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconFor(category),
                contentDescription = null,
                tint = accent.copy(alpha = if (dimmed) DIMMED_ALPHA else 1f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Large enough to read as a deliberate bare-emoji mark, not a shrunken glyph. */
private val BARE_EMOJI_SIZE = 30.sp

/** How much a paused routine's mark fades — matches the tinted-disc fallback's own dimming. */
private const val DIMMED_ALPHA = 0.5f
