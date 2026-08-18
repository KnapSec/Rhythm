package com.knapsec.rhythm.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.knapsec.rhythm.R

/**
 * Inter (SIL OFL 1.1, see THIRD_PARTY_NOTICES.md) — not the platform default.
 *
 * The system sans is one of the fastest tells that a screen was assembled rather than
 * designed; it costs nothing to avoid and changes how every piece of text in the app
 * reads.
 */
val InterFontFamily = FontFamily(Font(R.font.inter))

/**
 * Type scale for Rhythm.
 *
 * Sizes are in sp throughout so the whole app scales with the user's font-size
 * setting — Rhythm targets legibility at 200% without clipping, so nothing here
 * may be pinned in dp.
 */
val RhythmTypography = Typography(
    // The hero numeral role — the giant date on Today, the level number on Stats.
    // Weight 800 (ExtraBold) and tight negative tracking are what make 72sp read as
    // confident rather than just large; tabular figures keep it from reflowing as the
    // date changes day to day.
    displayLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 72.sp,
        lineHeight = 72.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum",
    ),
    displaySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
)

/** Tabular-figure variant of [labelLarge], for counts and pips that change ("4/7"). */
val TabularLabelLarge = RhythmTypography.labelLarge.copy(fontFeatureSettings = "tnum")
