package com.knapsec.rhythm.ui.theme

import android.app.Activity
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = IndigoOnPrimary,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = IndigoOnContainer,
    secondary = AmberStreak,
    onSecondary = AmberOnStreak,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ErrorLight,
)

private val DarkColors = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = IndigoOnPrimaryDark,
    primaryContainer = IndigoOnContainer,
    onPrimaryContainer = IndigoContainer,
    secondary = AmberStreakDark,
    onSecondary = AmberOnStreak,
    secondaryContainer = AmberOnContainer,
    onSecondaryContainer = AmberContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = ErrorDark,
)

/** Generous radii — the "soft, friendly, uncramped" half of the design direction. */
private val RhythmShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

/**
 * Note: Rhythm deliberately does NOT use Material You dynamic colour. The palette is
 * part of the product's identity, and amber must stay reserved for streaks and rewards
 * — dynamic colour would let the wallpaper reassign that meaning.
 */
@Composable
fun RhythmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            // The activity calls enableEdgeToEdge(), so the system bars are already
            // transparent and drawn over by our content. Only the icon tint still needs
            // to follow the theme — setting statusBarColor/navigationBarColor here would
            // be both deprecated and redundant.
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RhythmTypography,
        shapes = RhythmShapes,
    ) {
        // Replaces Material's stock ripple everywhere in the app with the press-origin
        // scale in RhythmIndication.kt — one change, applied globally, rather than a
        // per-component override that would need repeating on every new screen.
        CompositionLocalProvider(
            LocalIndication provides ScaleIndication,
            LocalReduceMotion provides rememberReduceMotion(),
            content = content,
        )
    }
}
