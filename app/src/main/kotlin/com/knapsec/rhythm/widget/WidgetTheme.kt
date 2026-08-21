package com.knapsec.rhythm.widget

import androidx.compose.ui.graphics.Color
import androidx.glance.unit.ColorProvider
import com.knapsec.rhythm.ui.theme.DarkBackground
import com.knapsec.rhythm.ui.theme.DarkOnBackground
import com.knapsec.rhythm.ui.theme.IndigoOnPrimary
import com.knapsec.rhythm.ui.theme.IndigoPrimary
import com.knapsec.rhythm.ui.theme.LightBackground
import com.knapsec.rhythm.ui.theme.LightOnBackground

/**
 * Per-widget colour theming — a real personalization lever, not skin-deep (DESIGN.md §6).
 *
 * A preset set rather than a full colour wheel: MyRoutine's own per-widget customisation
 * (confirmed in the deep teardown) is background/text colour, and a handful of considered
 * combinations is cheap to build and ship in v1, where a full picker is not. Rhythm's own
 * "exactly one confident accent" and "amber is reserved for streaks" rules (DESIGN.md §2,
 * §4) apply here too — [INDIGO] is the one bold option, and amber is deliberately absent.
 *
 * Each preset reuses the app's own theme colours rather than inventing new ones, so a
 * widget always looks like it belongs to Rhythm rather than to a colour picker.
 */
enum class WidgetTheme(val label: String, val background: Color, val onBackground: Color) {
    CANVAS(label = "Canvas", background = LightBackground, onBackground = LightOnBackground),
    MIDNIGHT(label = "Midnight", background = DarkBackground, onBackground = DarkOnBackground),
    INDIGO(label = "Indigo", background = IndigoPrimary, onBackground = IndigoOnPrimary),
    ;

    val backgroundProvider: ColorProvider get() = ColorProvider(background)
    val onBackgroundProvider: ColorProvider get() = ColorProvider(onBackground)

    /** A dimmed version of the text colour, for a progress track sitting behind it. */
    val trackProvider: ColorProvider get() = ColorProvider(onBackground.copy(alpha = TRACK_ALPHA))

    companion object {
        val DEFAULT = CANVAS
        private const val TRACK_ALPHA = 0.24f

        fun fromName(name: String?): WidgetTheme = entries.find { it.name == name } ?: DEFAULT
    }
}
