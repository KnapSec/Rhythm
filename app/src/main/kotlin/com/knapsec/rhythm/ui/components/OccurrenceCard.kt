package com.knapsec.rhythm.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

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
) {
    val haptics = LocalHapticFeedback.current
    val done = occurrence.status == OccurrenceStatus.DONE
    val skipped = occurrence.status == OccurrenceStatus.SKIPPED_QUIET
    val missed = occurrence.status == OccurrenceStatus.MISSED
    val accent = colorFor(occurrence.category)

    // A completed card recedes rather than disappearing — the day's history stays
    // visible, but the eye is drawn to what is still outstanding.
    val containerColor by animateColorAsState(
        targetValue = when {
            done -> MaterialTheme.colorScheme.surfaceVariant
            isNext -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = spring(stiffness = 200f),
        label = "cardColor",
    )

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onToggle()
        },
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = if (isNext && !done) 3.dp else 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconDisc(
                occurrence = occurrence,
                accent = accent,
                dimmed = done || skipped,
            )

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
                Text(
                    text = buildString {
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
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // A reminder is a nudge, not an achievement. Offering a checkbox for
            // "leave in ten minutes" invites guilt for not pressing it, so there
            // simply isn't one.
            if (occurrence.isCompletable) {
                TickCircle(checked = done, label = occurrence.title, accent = accent)
            }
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
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .background(accent.copy(alpha = if (dimmed) 0.08f else 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val emoji = occurrence.emoji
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
                imageVector = iconFor(occurrence.category),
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
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 550f),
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
