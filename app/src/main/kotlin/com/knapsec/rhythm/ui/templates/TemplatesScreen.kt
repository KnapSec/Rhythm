package com.knapsec.rhythm.ui.templates

import android.text.format.DateFormat
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.ui.unit.dp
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
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        ) {
            item {
                Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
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
                item(key = "header-${category.name}") {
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

@Composable
private fun TemplateCard(
    template: ActivityTemplate,
    formatter: DateTimeFormatter,
    addedCount: Int,
    onAdd: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TemplateIcon(template)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = template.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Text(
                text = scheduleSummary(template, formatter, DATE_FORMAT),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 10.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The disc above already carries the category visually; this is the text
                // half of the same fact, so the category never rides on colour alone.
                //
                // One Text rather than two in a row, taking the remaining width: at 200%
                // font it wraps to a second line instead of squeezing the Add button into
                // an ellipsis.
                Text(
                    text = buildString {
                        append(labelFor(template.category))
                        if (addedCount > 0) append(" · added $addedCount")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = onAdd,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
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
}

/**
 * The category icon in a soft tinted disc — the same treatment `OccurrenceCard` gives a real
 * routine, so a template looks like the thing it is about to become.
 *
 * A user-chosen emoji wins over the category icon when there is one. Templates read it
 * from the routine they would produce rather than holding their own copy, so the day a
 * template ships with an emoji this picks it up with no change here.
 */
@Composable
private fun TemplateIcon(template: ActivityTemplate) {
    val accent = colorFor(template.category)
    val emoji = remember(template) { template.toActivity(0L).emoji }

    Box(
        modifier = Modifier
            .size(44.dp)
            .background(accent.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!emoji.isNullOrBlank()) {
            Text(text = emoji, style = MaterialTheme.typography.titleLarge)
        } else {
            Icon(
                imageVector = iconFor(template.category),
                // The category label further down the card already names it; announcing
                // the icon as well would make TalkBack say it twice.
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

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
