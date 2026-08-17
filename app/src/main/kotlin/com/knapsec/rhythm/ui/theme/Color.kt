package com.knapsec.rhythm.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Rhythm's palette: warm minimal with playful accents.
 *
 * The rules this encodes:
 *  - The canvas is a warm off-white, never clinical pure white.
 *  - Exactly one confident accent (deep indigo) carries interaction.
 *  - Warm amber is reserved for streaks and rewards, so celebration reads as
 *    distinct from ordinary interaction rather than competing with it.
 *  - Category colours are muted and desaturated — dots and accents, never blocks.
 *  - No pure red anywhere; errors use a warmer, softer tone.
 */

// ── Brand ────────────────────────────────────────────────────────────────────
val IndigoPrimary = Color(0xFF4F46E5)
val IndigoOnPrimary = Color(0xFFFFFFFF)
val IndigoContainer = Color(0xFFE4E1FB)
val IndigoOnContainer = Color(0xFF1B1560)

val AmberStreak = Color(0xFFF59E0B)
val AmberOnStreak = Color(0xFF3A2400)
val AmberContainer = Color(0xFFFDECC8)
val AmberOnContainer = Color(0xFF432D00)

// ── Light surfaces (warm, not clinical) ──────────────────────────────────────
val LightBackground = Color(0xFFFAF9F7)
val LightOnBackground = Color(0xFF22201D)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF22201D)
val LightSurfaceVariant = Color(0xFFF2F0E9)
val LightOnSurfaceVariant = Color(0xFF544F48)
val LightOutline = Color(0xFFD8D4CE)

// ── Dark surfaces ────────────────────────────────────────────────────────────
val DarkBackground = Color(0xFF121116)
val DarkOnBackground = Color(0xFFE7E3DD)
val DarkSurface = Color(0xFF1C1B21)
val DarkOnSurface = Color(0xFFE7E3DD)
val DarkSurfaceVariant = Color(0xFF2A2830)
val DarkOnSurfaceVariant = Color(0xFFC9C4BC)
val DarkOutline = Color(0xFF4A4750)

val IndigoPrimaryDark = Color(0xFFA5B4FC)
val IndigoOnPrimaryDark = Color(0xFF23197A)
val AmberStreakDark = Color(0xFFFBBF24)

// ── Errors: warm, never pure red ─────────────────────────────────────────────
val ErrorLight = Color(0xFFB3261E)
val ErrorDark = Color(0xFFF2B8B5)

/** Muted category accents. Always paired with an icon + label — colour alone never carries meaning. */
object CategoryColors {
    val Health = Color(0xFF2F9E6E)
    val Focus = Color(0xFF4F46E5)
    val Mindfulness = Color(0xFF7C6BB5)
    val Movement = Color(0xFFD97706)
    val Nutrition = Color(0xFF0E9AA7)
    val Sleep = Color(0xFF5B6B9E)
    val General = Color(0xFF7A736B)
}
