package com.knapsec.rhythm.ui.templates

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.alarm.SyncReason
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.data.seed.ActivityTemplate
import com.knapsec.rhythm.data.seed.ActivityTemplates
import com.knapsec.rhythm.ui.components.CategoryDot
import com.knapsec.rhythm.ui.components.SectionHeader
import com.knapsec.rhythm.ui.components.colorFor
import com.knapsec.rhythm.ui.components.iconFor
import com.knapsec.rhythm.ui.components.labelFor
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.absoluteValue

/**
 * The template library.
 *
 * Templates carry no identity of their own — adding one copies it into a real routine —
 * so the same template can be added as many times as you like. The screen says so out
 * loud and keeps a running count next to each one, because otherwise the second tap
 * looks like the first one silently failed.
 */
@Composable
fun TemplatesScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val formatter = rememberTimeFormatter()

    // Session-local, deliberately. It is a nudge that the tap worked, not a fact about
    // the library — the real count lives in the routines list.
    val addedThisVisit = remember { mutableStateMapOf<String, Int>() }

    val grouped = remember {
        ActivityCategory.entries.mapNotNull { category ->
            ActivityTemplates.ALL.filter { it.category == category }
                .takeIf { it.isNotEmpty() }
                ?.let { category to it }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // A staggered two-column grid, not a flat column of full-width rows: this is the
        // one screen meant to feel like browsing a shelf rather than operating a list
        // (DESIGN.md §8) — the reference apps' own template pickers use exactly this
        // shape, and a poster card's natural height (a two-line description staggers
        // against a one-line one) is what makes a grid read as curated instead of gridded.
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            fullLine {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = "Templates",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Ready-made routines. Adding one makes your own copy, which " +
                            "you can then edit or delete — so add the same template as many " +
                            "times as you want two of it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            for ((category, templates) in grouped) {
                fullLine(key = "header-${category.name}") {
                    CategoryHeader(category)
                }
                items(templates, key = { it.title }) { template ->
                    TemplateCard(
                        template = template,
                        formatter = formatter,
                        addedCount = addedThisVisit[template.title] ?: 0,
                        onAdd = {
                            val count = (addedThisVisit[template.title] ?: 0) + 1
                            addedThisVisit[template.title] = count
                            scope.launch {
                                container.activities.create(
                                    template.toActivity(container.clock.millis()),
                                )
                                // A new routine has no occurrences until the schedule is
                                // regenerated, so without this it would not appear on Today
                                // and no alarm would ever be armed for it.
                                container.syncer.sync(SyncReason.DATA_EDIT)
                                snackbarHostState.showSnackbar(
                                    message = addedMessage(template.title, count),
                                )
                            }
                        },
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

/** A grid item spanning both columns — for the page header and each category's heading. */
private fun LazyStaggeredGridScope.fullLine(
    key: Any? = null,
    content: @Composable () -> Unit,
) {
    item(key = key, span = StaggeredGridItemSpan.FullLine) { content() }
}

@Composable
private fun CategoryHeader(category: ActivityCategory) {
    Row(
        modifier = Modifier.padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The dot is already marked decorative by CategoryDot; the label beside it is
        // what actually carries the category, here as everywhere else in the app.
        CategoryDot(category)
        SectionHeader(labelFor(category))
    }
}

/**
 * A poster card, not a list row: bare emoji large and top-left (DESIGN.md §3's answer to
 * "emoji shrunk inside a tinted circle"), on a soft category wash rather than a plain
 * white card — the one screen where that reads as inviting rather than noisy, because it
 * is meant to feel like browsing a shelf. Height is whatever its own content needs, which
 * is what actually staggers the grid: a two-line description sits taller than a one-line
 * one, so the column heights never mechanically line up.
 */
@Composable
private fun TemplateCard(
    template: ActivityTemplate,
    formatter: DateTimeFormatter,
    addedCount: Int,
    onAdd: () -> Unit,
) {
    val accent = colorFor(template.category)
    val emoji = remember(template) { template.toActivity(0L).emoji }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = accent.copy(alpha = CARD_WASH_ALPHA),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!emoji.isNullOrBlank()) {
                Text(text = emoji, fontSize = POSTER_EMOJI_SIZE)
            } else {
                Icon(
                    imageVector = iconFor(template.category),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            Text(
                text = template.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                text = template.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = scheduleSummary(template, formatter, DATE_FORMAT),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                modifier = Modifier.padding(top = 10.dp),
            )

            // One Text rather than a Row sharing space with the button: at 200% font a
            // long category label wraps onto its own line instead of squeezing "Add"
            // into an ellipsis.
            if (addedCount > 0) {
                Text(
                    text = "Added $addedCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            FilledTonalButton(
                onClick = onAdd,
                // FilledTonalButton's Material default reads secondaryContainer, which
                // this theme maps to the streak amber (see RhythmNavHost's own override
                // of the same default) — an "Add" action is not a reward, so it must not
                // borrow that colour.
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 10.dp)
                    .semantics {
                        contentDescription = if (addedCount > 0) {
                            "Add ${template.title} again. Added $addedCount so far."
                        } else {
                            "Add ${template.title} to your routines"
                        }
                    },
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(if (addedCount > 0) "Add again" else "Add")
            }
        }
    }
}

/** Large enough that the emoji, not a container around it, is the card's visual anchor. */
private val POSTER_EMOJI_SIZE = 34.sp

/**
 * Card-background wash alpha for the poster grid — bolder than the `0.16f` icon-disc
 * tint used elsewhere, because here the colour covers the whole card rather than a 44dp
 * disc, and this is the one screen (DESIGN.md §8) meant to read as browsing rather than
 * the restrained per-item wash Today and Routines use.
 */
private const val CARD_WASH_ALPHA = 0.10f

// ── Copy and formatting ─────────────────────────────────────────────────────────

private fun addedMessage(title: String, count: Int): String = if (count == 1) {
    "Added \"$title\". You can add it again if you want a second one."
} else {
    "Added \"$title\" again — that is $count from this template."
}

/** Matches the phone's 12/24-hour setting, so times read the same as in the status bar. */
@Composable
private fun rememberTimeFormatter(): DateTimeFormatter {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    }
}

/** Only one-off items carry a date, so this is built lazily alongside the time format. */
private val DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

/**
 * One line describing when a template would fire.
 *
 * Anchored templates are described in the words the user set them in — "10 minutes after
 * waking" — rather than resolved against the current wake time, because the whole point
 * of an anchor is that the clock time is not the fact being stated.
 *
 * The `when` is exhaustive with no `else` on purpose: a schedule type added later should
 * break this build rather than silently print the wrong thing on a card.
 *
 * There is no undated branch because `ActivityTemplate.schedule` is not nullable — a
 * template with no time would be a template for nothing. If that ever changes, this
 * `when` stops compiling, which is the intended way to find out.
 */
private fun scheduleSummary(
    template: ActivityTemplate,
    timeFormatter: DateTimeFormatter,
    dateFormatter: DateTimeFormatter,
): String {
    val timing = when (val schedule = template.schedule) {
        // Pinned to a date rather than to a clock time that recurs, so the repeat days
        // are meaningless here and are deliberately not appended.
        is Schedule.Once -> return "Once, ${schedule.at.format(dateFormatter)} " +
            "at ${schedule.at.format(timeFormatter)}"

        is Schedule.Fixed -> "At ${schedule.time.format(timeFormatter)}"

        is Schedule.Anchor -> {
            val anchor = when (schedule.anchor) {
                AnchorPoint.WAKE -> "waking"
                AnchorPoint.SLEEP -> "bedtime"
            }
            val minutes = schedule.offset.toMinutes()
            when {
                minutes == 0L -> "At $anchor"
                minutes > 0L -> "${humanDuration(schedule.offset)} after $anchor"
                else -> "${humanDuration(schedule.offset)} before $anchor"
            }
        }

        is Schedule.Interval ->
            "Every ${humanDuration(schedule.every)}, " +
                "${schedule.start.format(timeFormatter)} to ${schedule.end.format(timeFormatter)}"

        is Schedule.Range ->
            "${schedule.start.format(timeFormatter)} to ${schedule.end.format(timeFormatter)}"
    }

    val days = when (template.repeatDays) {
        Activity.ALL_DAYS -> "every day"
        Activity.WEEKDAYS -> "weekdays"
        else -> template.repeatDays
            .sortedBy { it.value }
            .joinToString(", ") {
                it.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
            }
    }

    return "$timing · $days"
}

private fun humanDuration(duration: Duration): String {
    val minutes = duration.toMinutes().absoluteValue
    return when {
        minutes < 60L -> "$minutes minutes"
        minutes % 60L == 0L -> {
            val hours = minutes / 60L
            if (hours == 1L) "1 hour" else "$hours hours"
        }

        else -> "${minutes / 60L}h ${minutes % 60L}m"
    }
}
