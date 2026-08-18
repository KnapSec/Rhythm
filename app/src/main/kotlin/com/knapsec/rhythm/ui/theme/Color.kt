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

/**
 * The reward amber, and the one rule that governs it.
 *
 * > **Amber is a FILL and a SURFACE. It is never ink on the canvas.**
 *
 * Measured, not guessed: `#F59E0B` on the `#FAF9F7` canvas is **2.04:1**, which fails
 * WCAG's 4.5:1 for text *and* its 3:1 floor for graphical objects. A gold streak flame
 * drawn straight onto the canvas is an accessibility defect, not a style choice — and it
 * is the exact bug this comment exists to stop recurring.
 *
 * Used correctly it is excellent: as a fill with [AmberOnStreak] on top it measures
 * 6.57:1. When amber genuinely must be the foreground, use [AmberInk].
 */
val AmberStreak = Color(0xFFF59E0B)
val AmberOnStreak = Color(0xFF2E2B25)
val AmberContainer = Color(0xFFFFEDD9)
val AmberOnContainer = Color(0xFF2E2B25)

/**
 * Amber as a foreground on the canvas — a darkened tone, because the fill amber cannot
 * legally be ink. 4.52:1 on canvas, and 4.76:1 with white on it.
 *
 * ⚠️ Do not pair this with [AmberContainer]: that combination measures 4.16:1 and misses
 * AA. Amber ink belongs on the plain canvas.
 */
val AmberInk = Color(0xFFA16600)

/** Dark-mode amber. The light-mode fill is over-saturated against a dark ground. */
val AmberStreakDarkTone = Color(0xFFF3AE58)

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

/**
 * Muted category accents, at the iso-chroma `L=0.500 C=0.085` DESIGN.md §4 computes so no
 * hue whispers next to another. Always paired with an icon + label — colour alone never
 * carries meaning.
 *
 * Two values here used to be wrong in a way that mattered: `Focus` was `#4F46E5` — the
 * exact hex of [IndigoPrimary] — so a Focus routine's category mark was visually
 * indistinguishable from an interactive element, breaking "exactly one confident accent
 * carries interaction" (DESIGN.md §2/§4). `Movement` was `#D97706`, close enough to the
 * reserved streak amber (`#F59E0B`, DESIGN.md §2) that a Movement routine could read as a
 * reward. Both now come from the computed, collision-free set instead.
 */
object CategoryColors {
    val Health = Color(0xFF466F41)
    val Focus = Color(0xFF575E93)
    val Mindfulness = Color(0xFF7A5280)
    val Movement = Color(0xFF895433)
    val Nutrition = Color(0xFF0A736B)
    val Sleep = Color(0xFF256B8B)
    val General = Color(0xFF716323)
}
