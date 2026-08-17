package com.knapsec.rhythm.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/**
 * One activity on the Today timeline.
 *
 * The whole row is the tap target rather than just the tick circle — at 72dp tall it is
 * comfortably past the 48dp minimum, and a reminder you are trying to dismiss one-handed
 * on the way out of the door should not require precision.
 */
@Composable
fun TimelineRow(
    occurrence: Occurrence,
    isNow: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val done = occurrence.status == OccurrenceStatus.DONE
    val skipped = occurrence.status == OccurrenceStatus.SKIPPED_QUIET

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            // Wide enough for "12:00 PM" on one line at the default font size. Narrower
            // and only the two-digit-hour times wrap, which looks like a rendering fault
            // rather than a deliberate layout.
            modifier = Modifier.width(88.dp).padding(end = 12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = occurrence.localDateTime.format(TIME_FORMAT),
                style = MaterialTheme.typography.labelLarge,
                color = if (isNow) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            occurrence.endsAt?.let {
                Text(
                    text = "to " + occurrence.localDateTime
                        .plusMinutes(
                            java.time.Duration.between(occurrence.dueAt, it).toMinutes(),
                        )
                        .format(TIME_FORMAT),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isNow) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
            ),
            // Elevation stays low — the warm canvas does the separating, not drop shadows.
            elevation = CardDefaults.cardElevation(defaultElevation = if (isNow) 2.dp else 0.dp),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = occurrence.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        CategoryDot(occurrence.category)
                        Text(
                            text = buildString {
                                append(labelFor(occurrence.category))
                                occurrence.intervalIndex?.let { i ->
                                    occurrence.intervalTotal?.let { t -> append(" · $i of $t") }
                                }
                                if (skipped) append(" · quiet hours")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                TickCircle(
                    checked = done,
                    contentDescription = occurrence.title,
                )
            }
        }
    }
}

/**
 * The tick-off control.
 *
 * The satisfying part of a routine app is the moment something gets ticked, so the
 * animation is a spring rather than a linear fade — it overshoots very slightly, which
 * is what makes it feel like a physical press rather than a state change.
 */
@Composable
private fun TickCircle(
    checked: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "tick",
    )
    val ring = MaterialTheme.colorScheme.outline
    val fill = MaterialTheme.colorScheme.primary
    val mark = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier
            .size(28.dp)
            .semantics {
                this.contentDescription = contentDescription
                stateDescription = if (checked) "Done" else "Not done"
                role = Role.Checkbox
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val r = size.minDimension / 2f
            drawCircle(color = ring, radius = r - 1.5f, style = Stroke(width = 2f))
            if (progress > 0f) {
                drawCircle(color = fill, radius = (r - 1.5f) * progress)
                // Checkmark drawn proportionally so it grows with the fill.
                val p = progress
                val c = size.minDimension
                drawLine(
                    color = mark,
                    start = Offset(c * 0.30f, c * 0.52f),
                    end = Offset(c * (0.30f + 0.14f * p), c * (0.52f + 0.14f * p)),
                    strokeWidth = 2.5f * p,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = mark,
                    start = Offset(c * 0.44f, c * 0.66f),
                    end = Offset(c * (0.44f + 0.26f * p), c * (0.66f - 0.30f * p)),
                    strokeWidth = 2.5f * p,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** A subtle "you are here" marker between rows. */
@Composable
fun NowMarker(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            // One announcement instead of two anonymous shapes.
            .semantics { contentDescription = "Current time" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 66.dp, end = 6.dp)
                .size(8.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        )
    }
}
