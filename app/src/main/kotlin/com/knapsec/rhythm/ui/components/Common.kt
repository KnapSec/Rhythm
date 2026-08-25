package com.knapsec.rhythm.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.ui.theme.CategoryColors

/**
 * The colour used for a category.
 *
 * Colour is never the only carrier of meaning in Rhythm — every category dot is paired
 * with a text label, so the distinction survives colour blindness and greyscale.
 */
fun colorFor(category: ActivityCategory): Color = when (category) {
    ActivityCategory.HEALTH -> CategoryColors.Health
    ActivityCategory.FOCUS -> CategoryColors.Focus
    ActivityCategory.MINDFULNESS -> CategoryColors.Mindfulness
    ActivityCategory.MOVEMENT -> CategoryColors.Movement
    ActivityCategory.NUTRITION -> CategoryColors.Nutrition
    ActivityCategory.SLEEP -> CategoryColors.Sleep
    ActivityCategory.GENERAL -> CategoryColors.General
}

/**
 * An icon for each category.
 *
 * A coloured dot alone is weak: it carries no meaning until you learn the key, it is
 * invisible to anyone with a colour vision deficiency, and nine identical rows
 * distinguished only by hue read as a list of nothing. An icon is recognisable at a
 * glance and survives greyscale, so every routine gets one.
 */
fun iconFor(category: ActivityCategory): ImageVector = when (category) {
    ActivityCategory.HEALTH -> Icons.Rounded.FavoriteBorder
    ActivityCategory.FOCUS -> Icons.Rounded.Bolt
    ActivityCategory.MINDFULNESS -> Icons.Rounded.SelfImprovement
    ActivityCategory.MOVEMENT -> Icons.AutoMirrored.Rounded.DirectionsRun
    ActivityCategory.NUTRITION -> Icons.Rounded.LocalDrink
    ActivityCategory.SLEEP -> Icons.Rounded.Bedtime
    ActivityCategory.GENERAL -> Icons.Rounded.Schedule
}

fun labelFor(category: ActivityCategory): String = when (category) {
    ActivityCategory.HEALTH -> "Health"
    ActivityCategory.FOCUS -> "Focus"
    ActivityCategory.MINDFULNESS -> "Mindfulness"
    ActivityCategory.MOVEMENT -> "Movement"
    ActivityCategory.NUTRITION -> "Nutrition"
    ActivityCategory.SLEEP -> "Sleep"
    ActivityCategory.GENERAL -> "General"
}

/**
 * A small category swatch.
 *
 * Marked as decorative for accessibility: the adjacent label already conveys the
 * category, so announcing the dot too would make TalkBack read everything twice.
 */
@Composable
fun CategoryDot(category: ActivityCategory, modifier: Modifier = Modifier) {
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

/**
 * Red when paused, green when active — the one place in Rhythm a switch departs from
 * Material's default colors, because whether an item does anything at all is a different
 * kind of setting than any other toggle in the app. Shared so the editor's toggle and the
 * list row's toggle, which control the exact same [com.knapsec.rhythm.core.model.Activity.enabled]
 * field, never drift into looking like two different controls.
 */
@Composable
fun activeSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedTrackColor = ActiveSwitchGreen,
    checkedThumbColor = Color.White,
    checkedBorderColor = ActiveSwitchGreen,
    uncheckedTrackColor = ActiveSwitchRed,
    uncheckedThumbColor = Color.White,
    uncheckedBorderColor = ActiveSwitchRed,
)

val ActiveSwitchGreen = Color(0xFF2E7D32)
val ActiveSwitchRed = Color(0xFFC62828)

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp),
    )
}
