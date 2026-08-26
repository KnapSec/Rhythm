package com.knapsec.rhythm.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.ui.theme.LocalReduceMotion
import com.knapsec.rhythm.ui.theme.TabularLabelLarge
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/**
 * DESIGN.md §8: "Rhythm uses three row heights (56/72/96) in deliberate variation —
 * never a uniform column of identical cards." A floor, not a cap — richer content is
 * free to grow past it; this is what stops every row rendering at the same height by
 * coincidence rather than by design.
 */
private enum class RowDensity(val minHeight: Dp) {
    /** A reminder: no tick target, nothing to show beyond time and category. */
    COMPACT(56.dp),

    /** The common case: title, tick target, one line of metadata. */
    STANDARD(72.dp),

    /** Has its own note, or is an interval group carrying a count and a pip row. */
    RICH(96.dp),
}

private fun Occurrence.rowDensity(): RowDensity = when {
    !description.isNullOrBlank() -> RowDensity.RICH
    !isCompletable -> RowDensity.COMPACT
    else -> RowDensity.STANDARD
}

/**
 * One row on the Today timeline: either a single occurrence, or every instance of one
 * repeating-interval activity collapsed into one row.
 *
 * See [toTimelineItems] for why the collapse exists — it is not cosmetic grouping, it is
 * the fix for a real density problem (a 7-times-daily nudge otherwise costing 7 rows).
 */
sealed interface TimelineItem {
    val key: String

    data class Single(val occurrence: Occurrence) : TimelineItem {
        override val key: String get() = occurrence.key
    }

    data class Group(
        val activityId: Long,
        val title: String,
        val emoji: String?,
        val category: ActivityCategory,
        /** Sorted by due time, ascending. */
        val occurrences: List<Occurrence>,
    ) : TimelineItem {
        override val key: String get() = "group|$activityId|${occurrences.first().localDateTime.toLocalDate()}"
        val total: Int get() = occurrences.size
        val done: Int get() = occurrences.count { it.status == OccurrenceStatus.DONE }
        val nextPending: Occurrence? get() = occurrences.firstOrNull { it.status == OccurrenceStatus.PENDING }
        val lastDone: Occurrence? get() = occurrences.lastOrNull { it.status == OccurrenceStatus.DONE }
    }
}

/**
 * One row per activity, never per instance.
 *
 * A hydration nudge firing 7 times a day used to cost 7 identical rows — 504dp of a
 * ~72dp-row screen for one activity. This collapses every occurrence of the same
 * interval activity, on the same day, into a single row with a "4 of 7" count and a pip
 * stepper — a 7x density win on exactly this case, and the reason the Today screen no
 * longer reads as a wall of duplicate cards. Non-interval occurrences (a fixed time, an
 * anchor, a range, a one-off) are never collapsed — each is already a single event.
 */
fun List<Occurrence>.toTimelineItems(): List<TimelineItem> {
    val (repeating, single) = partition { (it.intervalTotal ?: 1) > 1 }
    val groups = repeating
        .groupBy { it.activityId }
        .map { (activityId, occurrences) ->
            val sorted = occurrences.sortedBy { it.dueAt }
            TimelineItem.Group(
                activityId = activityId,
                title = sorted.first().title,
                emoji = sorted.first().emoji,
                category = sorted.first().category,
                occurrences = sorted,
            )
        }
    return single.map { TimelineItem.Single(it) } + groups
}

/**
 * One routine on the Today timeline.
 *
 * This replaced an earlier version with the time in a separate left-hand rail. That
 * layout ate a third of the screen width, forced two-line wraps on times like
 * "12:00 PM", and — more importantly — made every row look identical, so a list of nine
 * routines read as nine copies of the same thing.
 *
 * The information hierarchy here is deliberate: a tinted icon disc carries the category
 * (recognisable at a glance and legible in greyscale, which a coloured dot is not), the
 * title is the loudest element, and time and metadata sit quietly beneath it.
 */
@Composable
fun OccurrenceCard(
    occurrence: Occurrence,
    isNext: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val done = occurrence.status == OccurrenceStatus.DONE
    val skipped = occurrence.status == OccurrenceStatus.SKIPPED_QUIET
    val missed = occurrence.status == OccurrenceStatus.MISSED
    val accent = colorFor(occurrence.category)
    val emphasised = isNext || highlighted
    val reduceMotion = LocalReduceMotion.current

    // A completed card recedes rather than disappearing — the day's history stays
    // visible, but the eye is drawn to what is still outstanding.
    val containerColor by animateColorAsState(
        targetValue = when {
            done -> MaterialTheme.colorScheme.surfaceVariant
            emphasised -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = if (reduceMotion) snap() else spring(stiffness = 200f),
        label = "cardColor",
    )

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onToggle()
        },
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = if (emphasised && !done) 3.dp else 0.dp,
        modifier = modifier.fillMaxWidth().heightIn(min = occurrence.rowDensity().minHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconDisc(
                occurrence = occurrence,
                accent = accent,
                dimmed = done || skipped,
            )

            OccurrenceTitleColumn(occurrence, done, skipped, missed)

            // A reminder is a nudge, not an achievement. Offering a checkbox for
            // "leave in ten minutes" invites guilt for not pressing it, so there
            // simply isn't one.
            if (occurrence.isCompletable) {
                TickCircle(checked = done, label = occurrence.title, accent = accent)
            }
        }
    }
}

@Composable
private fun RowScope.OccurrenceTitleColumn(occurrence: Occurrence, done: Boolean, skipped: Boolean, missed: Boolean) {
    Column(
        modifier = Modifier
            .weight(1f)
            .alpha(if (done || skipped) 0.55f else 1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = occurrence.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = occurrenceSubtitle(occurrence, skipped, missed),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            // DESIGN.md §6: INTERVAL and RANGE both mean "this recurs through the day,"
            // unlike FIXED/ANCHOR/ONCE's single moment — the tick names that directly
            // instead of using one generic repeat icon for every schedule type.
            if (occurrence.type == ScheduleType.INTERVAL || occurrence.type == ScheduleType.RANGE) {
                MetronomeTick(color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // The extra line that earns this row its RICH density tier — see rowDensity().
        val description = occurrence.description
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Time, category, interval progress and status — the small print under an occurrence's title. */
private fun occurrenceSubtitle(occurrence: Occurrence, skipped: Boolean, missed: Boolean): String = buildString {
    append(occurrence.localDateTime.format(TIME_FORMAT))
    append(" · ")
    append(labelFor(occurrence.category))
    occurrence.intervalIndex?.let { i ->
        occurrence.intervalTotal?.let { t -> append(" · $i/$t") }
    }
    when {
        skipped -> append(" · quiet hours")
        missed -> append(" · missed")
    }
}

/**
 * One row for every instance of a repeating-interval activity on the same day. See
 * [TimelineItem.Group] and [toTimelineItems] for why this exists.
 *
 * Tapping advances the stepper: marks the next pending instance done, or — once every
 * instance is done — un-marks the most recently completed one, so the row stays a single
 * reversible control rather than a dead end once it fills up.
 */
@Composable
fun IntervalGroupCard(
    group: TimelineItem.Group,
    isNext: Boolean,
    onToggle: (Occurrence) -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val accent = colorFor(group.category)
    val complete = group.done == group.total
    val reduceMotion = LocalReduceMotion.current

    val containerColor by animateColorAsState(
        targetValue = when {
            complete -> MaterialTheme.colorScheme.surfaceVariant
            isNext || highlighted -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = if (reduceMotion) snap() else spring(stiffness = 200f),
        label = "groupCardColor",
    )

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val target = group.nextPending ?: group.lastDone
            target?.let(onToggle)
        },
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            // Always the RICH tier: title, count and a pip row is already the densest
            // content of any row type on Today — see RowDensity's doc.
            .heightIn(min = RowDensity.RICH.minHeight)
            .semantics {
                contentDescription = "${group.title}, ${group.done} of ${group.total} done today"
            },
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconDiscFor(emoji = group.emoji, category = group.category, accent = accent, dimmed = complete)

            Column(
                modifier = Modifier.weight(1f).alpha(if (complete) COMPLETE_DIM_ALPHA else 1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "${group.done} of ${group.total}",
                        style = TabularLabelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IntervalPips(total = group.total, done = group.done, accent = accent)
            }

            IntervalStepper(complete = complete, accent = accent)
        }
    }
}

/**
 * Small dots, one per instance — filled up to how many are done. Capped visually at 8
 * (the density rule): an interval activity firing more than 8 times a day is rare enough
 * that a ring would be the better call, but nothing in Rhythm's schedule types currently
 * produces one, so pips cover every real case today.
 *
 * This row is a grouped INTERVAL's own version of [MetronomeTick]'s motif — a repeating
 * mark for a schedule type that itself repeats — so it doesn't also get the separate tick
 * glyph OccurrenceCard shows for ungrouped INTERVAL/RANGE occurrences; that would be the
 * same idea drawn twice on one row.
 */
@Composable
private fun IntervalPips(total: Int, done: Int, accent: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(total.coerceAtMost(MAX_VISIBLE_PIPS)) { index ->
            val filled = index < done
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(
                        color = if (filled) accent else accent.copy(alpha = UNFILLED_PIP_ALPHA),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

/** Density rule: 8 pips before a ring would read better — see [IntervalPips]'s doc. */
private const val MAX_VISIBLE_PIPS = 8
private const val UNFILLED_PIP_ALPHA = 0.2f

/** How much an [IntervalGroupCard] dims once every instance is done. */
private const val COMPLETE_DIM_ALPHA = 0.7f

/**
 * The 48dp tap target for an interval group — a plus, since "the next one" is implicit.
 *
 * Hand-tuned glyph geometry, same category as [TickCircle]'s existing checkmark strokes
 * (already the accepted pattern in this file) — the fractions are the drawing, not
 * configuration, so naming each one would not make the code more readable.
 */
@Suppress("MagicNumber")
@Composable
private fun IntervalStepper(complete: Boolean, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .background(
                color = if (complete) accent.copy(alpha = 0.16f) else accent.copy(alpha = 0.12f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
            val c = size.minDimension
            val stroke = 3f
            if (complete) {
                // The same checkmark stroke TickCircle draws — one completion mark, used
                // everywhere something finishes, not a different glyph per component.
                drawLine(
                    color = accent,
                    start = Offset(c * 0.20f, c * 0.52f),
                    end = Offset(c * 0.42f, c * 0.74f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent,
                    start = Offset(c * 0.42f, c * 0.74f),
                    end = Offset(c * 0.82f, c * 0.26f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            } else {
                val mid = c / 2f
                drawLine(
                    color = accent,
                    start = Offset(mid, c * 0.1f),
                    end = Offset(mid, c * 0.9f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent,
                    start = Offset(c * 0.1f, mid),
                    end = Offset(c * 0.9f, mid),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * Three short evenly-spaced ticks, the size of a word — a literal metronome beat for
 * schedule types that recur through the day. Deliberately tiny and muted: a signature
 * detail, not a badge competing with the subtitle text it sits beside.
 */
@Composable
private fun MetronomeTick(color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(width = 14.dp, height = 8.dp)) {
        val strokeWidth = 1.6.dp.toPx()
        val gap = (size.width - strokeWidth * 3) / 2f
        val tickColor = color.copy(alpha = 0.55f)
        repeat(3) { index ->
            val x = index * (strokeWidth + gap) + strokeWidth / 2f
            drawLine(
                color = tickColor,
                start = Offset(x, size.height * 0.15f),
                end = Offset(x, size.height * 0.85f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * The category icon in a soft tinted disc.
 *
 * The tint is the category colour at low alpha rather than at full saturation: a row of
 * fully-saturated blocks turns the screen into a paint chart and makes the actual accent
 * colour meaningless.
 */
@Composable
private fun IconDisc(
    occurrence: Occurrence,
    accent: Color,
    dimmed: Boolean,
    modifier: Modifier = Modifier,
) = IconDiscFor(occurrence.emoji, occurrence.category, accent, dimmed, modifier)

/**
 * The emoji/category-icon disc, independent of a single [Occurrence] — [IntervalGroupCard]
 * needs it for a group, not one instance.
 */
@Composable
fun IconDiscFor(
    emoji: String?,
    category: ActivityCategory,
    accent: Color,
    dimmed: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .background(accent.copy(alpha = if (dimmed) 0.08f else 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!emoji.isNullOrBlank()) {
            // A user-chosen emoji always wins over the category icon. It is the one place
            // in the app where someone can make an entry unmistakably theirs, and a list
            // of personal marks is far easier to scan than a list of generic ones.
            Text(
                text = emoji,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.alpha(if (dimmed) 0.5f else 1f),
            )
        } else {
            Icon(
                imageVector = iconFor(category),
                // The label beside it already names the category, so announcing the icon
                // too would make a screen reader say everything twice.
                contentDescription = null,
                tint = accent.copy(alpha = if (dimmed) 0.5f else 1f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * The tick control.
 *
 * Ticking something off is the moment the app exists for, so it gets a spring that
 * overshoots very slightly — which is what makes it read as a physical press rather than
 * a state change.
 */
@Composable
private fun TickCircle(
    checked: Boolean,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.5f, stiffness = 550f),
        label = "tick",
    )
    val ring = MaterialTheme.colorScheme.outline
    val mark = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier
            // 48dp keeps the control itself at the minimum touch size even though the
            // whole card is tappable.
            .size(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = if (checked) "Done" else "Not done"
                role = Role.Checkbox
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .size(28.dp)
                .scale(1f + 0.08f * progress),
        ) {
            val r = size.minDimension / 2f
            drawCircle(color = ring, radius = r - 1.5f, style = Stroke(width = 2.5f))
            if (progress > 0f) {
                drawCircle(color = accent, radius = (r - 1.5f) * progress)
                val c = size.minDimension
                drawLine(
                    color = mark,
                    start = Offset(c * 0.29f, c * 0.51f),
                    end = Offset(c * (0.29f + 0.15f * progress), c * (0.51f + 0.15f * progress)),
                    strokeWidth = 3f * progress,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = mark,
                    start = Offset(c * 0.44f, c * 0.66f),
                    end = Offset(c * (0.44f + 0.27f * progress), c * (0.66f - 0.31f * progress)),
                    strokeWidth = 3f * progress,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
