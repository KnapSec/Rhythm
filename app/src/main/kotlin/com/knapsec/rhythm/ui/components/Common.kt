package com.knapsec.rhythm.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.RoutineCategory
import com.knapsec.rhythm.ui.theme.CategoryColors

/**
 * The colour used for a category.
 *
 * Colour is never the only carrier of meaning in Rhythm — every category dot is paired
 * with a text label, so the distinction survives colour blindness and greyscale.
 */
fun colorFor(category: RoutineCategory): Color = when (category) {
    RoutineCategory.HEALTH -> CategoryColors.Health
    RoutineCategory.FOCUS -> CategoryColors.Focus
    RoutineCategory.MINDFULNESS -> CategoryColors.Mindfulness
    RoutineCategory.MOVEMENT -> CategoryColors.Movement
    RoutineCategory.NUTRITION -> CategoryColors.Nutrition
    RoutineCategory.SLEEP -> CategoryColors.Sleep
    RoutineCategory.GENERAL -> CategoryColors.General
}

/**
 * An icon for each category.
 *
 * A coloured dot alone is weak: it carries no meaning until you learn the key, it is
 * invisible to anyone with a colour vision deficiency, and nine identical rows
 * distinguished only by hue read as a list of nothing. An icon is recognisable at a
 * glance and survives greyscale, so every routine gets one.
 */
fun iconFor(category: RoutineCategory): ImageVector = when (category) {
    RoutineCategory.HEALTH -> Icons.Rounded.FavoriteBorder
    RoutineCategory.FOCUS -> Icons.Rounded.Bolt
    RoutineCategory.MINDFULNESS -> Icons.Rounded.SelfImprovement
    RoutineCategory.MOVEMENT -> Icons.AutoMirrored.Rounded.DirectionsRun
    RoutineCategory.NUTRITION -> Icons.Rounded.LocalDrink
    RoutineCategory.SLEEP -> Icons.Rounded.Bedtime
    RoutineCategory.GENERAL -> Icons.Rounded.Schedule
}

fun labelFor(category: RoutineCategory): String = when (category) {
    RoutineCategory.HEALTH -> "Health"
    RoutineCategory.FOCUS -> "Focus"
    RoutineCategory.MINDFULNESS -> "Mindfulness"
    RoutineCategory.MOVEMENT -> "Movement"
    RoutineCategory.NUTRITION -> "Nutrition"
    RoutineCategory.SLEEP -> "Sleep"
    RoutineCategory.GENERAL -> "General"
}

/**
 * A small category swatch.
 *
 * Marked as decorative for accessibility: the adjacent label already conveys the
 * category, so announcing the dot too would make TalkBack read everything twice.
 */
@Composable
fun CategoryDot(category: RoutineCategory, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = colorFor(category),
        modifier = modifier
            .size(8.dp)
            .clearAndSetSemantics { },
        content = {},
    )
}

/**
 * What a screen shows when it has nothing to show.
 *
 * Empty states get real design attention here rather than a bare "No items": the first
 * run of a routine app is mostly empty, and that is exactly the moment a user decides
 * whether the app is worth their time.
 */
@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action?.invoke()
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp),
    )
}
