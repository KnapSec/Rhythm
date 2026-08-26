package com.knapsec.rhythm.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Badge
import com.knapsec.rhythm.core.model.DayTally
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.ui.components.EmptyState
import com.knapsec.rhythm.ui.components.SectionHeader
import com.knapsec.rhythm.ui.components.colorFor
import com.knapsec.rhythm.ui.components.labelFor
import com.knapsec.rhythm.ui.theme.LocalReduceMotion

@Composable
fun StatsScreen(state: StatsUiState, modifier: Modifier = Modifier) {
    if (!state.loading && state.totalCompleted == 0 && state.streaks.best == 0) {
        EmptyState(
            modifier = modifier,
            title = "Nothing to show yet",
            body = "Tick off your first routine and your streak starts today. Badges and levels follow from there.",
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { LevelCard(state) }
        item { StreakRow(state) }

        item { SectionHeader("Last 12 weeks") }
        item { ActivityGrid(state.recentDays) }

        item { SectionHeader("Badges · ${state.unlockedCount} of ${state.badges.size}") }
        items(state.badges.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { badge ->
                    BadgeCard(badge = badge, modifier = Modifier.weight(1f))
                }
                // Keeps the final odd badge at half width instead of letting it stretch
                // across the row and look like a different kind of thing.
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (state.categoryTotals.any { it.value > 0 }) {
            item { SectionHeader("Where your effort goes") }
            item { CategoryBreakdown(state.categoryTotals) }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.items(
    rows: List<List<Badge>>,
    content: @Composable (List<Badge>) -> Unit,
) = items(rows.size) { content(rows[it]) }

/**
 * Level, title and progress to the next one.
 *
 * This is the one screen where amber is the dominant colour rather than a small accent.
 * Reserving it everywhere else is exactly what makes arriving here feel like arriving
 * somewhere.
 */
@Composable
private fun LevelCard(state: StatsUiState, modifier: Modifier = Modifier) {
    val level = state.level ?: return
    val reduceMotion = LocalReduceMotion.current
    val progress by animateFloatAsState(
        targetValue = level.progressFraction,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.8f, stiffness = 160f),
        label = "levelProgress",
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Level ${level.level}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = level.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .semantics {
                        contentDescription =
                            "${level.xpIntoLevel} of ${level.xpForLevel} XP toward level ${level.level + 1}"
                    },
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${level.xpIntoLevel} / ${level.xpForLevel} XP to level ${level.level + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun StreakRow(state: StatsUiState, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Only the current streak gets the reveal — it's the number that carries the
        // emotional weight (DESIGN.md §8); best streak and lifetime count are references,
        // not the thing the screen opened to show off.
        StatTile("🔥", state.streaks.current.toString(), "Current streak", Modifier.weight(1f), snapReveal = true)
        StatTile("🏆", state.streaks.best.toString(), "Best streak", Modifier.weight(1f))
        StatTile("✓", state.totalCompleted.toString(), "Completed", Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(
    icon: String,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    snapReveal: Boolean = false,
) {
    // DESIGN.md §7's "Snap" motion — HighBouncy 0.2 damping / 10000 stiffness — is named
    // for exactly this: "Streak/level-up reward reveal", the one place an overshoot is
    // earned rather than distracting. Keyed on `value` so a streak that ticks up while
    // the screen stays open plays the reveal again, not just on first open.
    val reduceMotion = LocalReduceMotion.current
    val scale = remember { Animatable(if (snapReveal) 0.6f else 1f) }
    LaunchedEffect(snapReveal, value, reduceMotion) {
        if (snapReveal) {
            if (reduceMotion) {
                scale.snapTo(1f)
            } else {
                scale.snapTo(0.6f)
                scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.2f, stiffness = 10_000f))
            }
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "$label: $value"
        },
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(icon, style = MaterialTheme.typography.titleMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.scale(scale.value),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Twelve weeks of activity, one square per day.
 *
 * Days with nothing scheduled are drawn as faint outlines rather than omitted. Hiding
 * the gaps would flatter the user and make a streak meaningless — the point of the grid
 * is that the unbroken run is visibly unbroken.
 */
@Composable
private fun ActivityGrid(days: List<DayTally>, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val active = days.count { it.hasAnyActivity }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                // One announcement for the whole grid. Eighty-four individually described
                // squares would be unusable with a screen reader.
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription =
                        "$active active ${if (active == 1) "day" else "days"} in the last 12 weeks"
                },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                days.chunked(7).forEach { week ->
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        week.forEach { day -> DaySquare(day, accent, empty) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "$active active ${if (active == 1) "day" else "days"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DaySquare(day: DayTally, accent: Color, empty: Color) {
    // Four steps rather than a continuous ramp: a smooth gradient is impossible to read
    // at this size, whereas distinct steps show at a glance whether a day was a token
    // effort or a full one.
    val alpha = when {
        !day.hasAnyActivity -> 0f
        day.isPerfect -> 1f
        day.fraction >= 0.5f -> 0.66f
        else -> 0.33f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 10.dp)
            .height(10.dp)
            .background(
                color = if (alpha == 0f) empty else accent.copy(alpha = alpha),
                shape = RoundedCornerShape(3.dp),
            )
            .clearAndSetSemantics { },
    )
}

@Composable
private fun BadgeCard(badge: Badge, modifier: Modifier = Modifier) {
    val unlocked = badge.unlocked
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (unlocked) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = if (unlocked) {
                "${badge.name}, earned. ${badge.description}"
            } else {
                "${badge.name}, locked, ${badge.progress} of ${badge.target}. ${badge.description}"
            }
        },
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = if (unlocked) {
                            Color.Transparent
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badge.icon,
                    style = MaterialTheme.typography.headlineSmall,
                    // A locked badge is dimmed rather than hidden: seeing what is coming
                    // is most of the reason a badge wall works at all.
                    modifier = Modifier.alpha(if (unlocked) 1f else 0.35f),
                )
            }
            Text(
                text = badge.name,
                style = MaterialTheme.typography.titleMedium,
                color = if (unlocked) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (unlocked) {
                Text(
                    text = "Earned",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            } else {
                Text(
                    text = "${badge.progress} / ${badge.target}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                LinearProgressIndicator(
                    progress = { badge.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdown(totals: Map<ActivityCategory, Int>, modifier: Modifier = Modifier) {
    val ranked = totals.entries.filter { it.value > 0 }.sortedByDescending { it.value }
    val max = ranked.firstOrNull()?.value ?: return

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ranked.forEach { (category, count) ->
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "${labelFor(category)}: $count completed"
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = labelFor(category),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { count.toFloat() / max },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = colorFor(category),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}
