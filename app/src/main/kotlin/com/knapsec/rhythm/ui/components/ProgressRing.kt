package com.knapsec.rhythm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.ui.theme.AmberInk
import com.knapsec.rhythm.ui.theme.LocalReduceMotion

/**
 * The day's completion, as a ring with the count inside.
 *
 * This replaced a thin horizontal progress bar, which had the fatal property of being
 * invisible at zero — so on the morning of a fresh day, when encouragement matters most,
 * the screen showed nothing at all. A ring always has presence: the track is visible
 * even when the progress is not.
 *
 * It turns amber on completion because amber is Rhythm's reward colour and nothing else
 * on the screen is allowed to use it. That is what makes finishing a day feel like it
 * registered.
 */
@Composable
fun DayProgressRing(
    completed: Int,
    scheduled: Int,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 64.dp,
) {
    val reduceMotion = LocalReduceMotion.current
    val target = if (scheduled == 0) 0f else completed.toFloat() / scheduled
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.75f, stiffness = 180f),
        label = "dayRing",
    )
    val complete = scheduled > 0 && completed == scheduled
    val track = MaterialTheme.colorScheme.surfaceVariant
    // The completed ring uses AmberInk, not the fill amber. Both the arc and the numeral
    // sit directly on the canvas, where `#F59E0B` measures 2.04:1 — failing WCAG's text
    // minimum *and* its 3:1 floor for graphical objects. AmberInk is 4.52:1 there.
    // See the amber rule on `AmberStreak` in ui/theme/Color.kt.
    val accent = if (complete) AmberInk else MaterialTheme.colorScheme.primary
    val pulse = rememberCompletionPulse(complete)

    Box(
        modifier = modifier
            .size(size)
            .scale(pulse)
            .semantics { contentDescription = "$completed of $scheduled routines done today" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(
                    this.size.width - stroke,
                    this.size.height - stroke,
                ),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
                drawArc(
                    color = accent,
                    // Starts at twelve o'clock, which is where a person expects a dial
                    // to begin.
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        this.size.width - stroke,
                        this.size.height - stroke,
                    ),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = if (complete) "✓" else "$completed",
            style = MaterialTheme.typography.titleLarge,
            color = accent,
        )
    }
}

/**
 * The pulse motif — Rhythm's one signature completion animation, reused everywhere
 * something finishes (this ring, the interval stepper's checkmark) rather than a
 * different flourish per component. A soft double-beat: fast in, slow settle, closer to
 * a heartbeat than a generic bounce. Fires once on the transition into [complete], never
 * while it stays true across recompositions.
 */
@Composable
private fun rememberCompletionPulse(complete: Boolean): Float {
    val reduceMotion = LocalReduceMotion.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(complete, reduceMotion) {
        // The pulse IS the completion signal, with no other resting state to show — under
        // reduced motion there is nothing to cut to, so it simply doesn't fire, per
        // DESIGN.md §7 rather than forcing a bounce the setting exists to prevent.
        if (complete && !reduceMotion) {
            scale.animateTo(PULSE_PEAK, spring(dampingRatio = PULSE_IN_DAMPING, stiffness = PULSE_IN_STIFFNESS))
            scale.animateTo(1f, spring(dampingRatio = PULSE_SETTLE_DAMPING, stiffness = PULSE_SETTLE_STIFFNESS))
        }
    }
    return scale.value
}

private const val PULSE_PEAK = 1.18f
private const val PULSE_IN_DAMPING = 0.35f
private const val PULSE_IN_STIFFNESS = 700f
private const val PULSE_SETTLE_DAMPING = 0.55f
private const val PULSE_SETTLE_STIFFNESS = 180f
