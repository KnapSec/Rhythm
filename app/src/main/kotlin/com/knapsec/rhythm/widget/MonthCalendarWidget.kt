package com.knapsec.rhythm.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.knapsec.rhythm.MainActivity
import com.knapsec.rhythm.RhythmApp
import com.knapsec.rhythm.core.model.DayTally
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

/**
 * MyRoutine's own paywalled monthly calendar (confirmed in the deep teardown), built free
 * and account-free — the differentiator FEATURES.md calls out explicitly. "Traffic-light"
 * is MyRoutine's own name for it, but the cells reuse the Stats screen's own accent-alpha
 * ramp ([com.knapsec.rhythm.ui.stats.StatsScreen]'s `DaySquare`) rather than literal
 * red/yellow/green — the same reasoning already applied on the Reliability screen: colour
 * is never the only signal in this app, and a true traffic light is colour alone. Routines
 * only, same as the Stats grid and the streak — `dayTallies()` itself is routine-scoped.
 */
class MonthCalendarWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as RhythmApp).container
        val today = LocalDate.now(container.clock)
        val tallies = container.occurrences.dayTallies()
            .filter { it.date.month == today.month && it.date.year == today.year }
            .associateBy { it.date }

        // Locale-dependent formatting happens here, not inside the @Composable content
        // below — reading `Locale.getDefault()` directly inside composition is flagged
        // (rightly) as non-observable: a locale change wouldn't recompose it.
        val monthLabel = today.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
        val weekdayLabels = DayOfWeek.entries.map { it.getDisplayName(JavaTextStyle.NARROW, Locale.getDefault()) }

        provideContent {
            val theme = WidgetTheme.fromName(currentState<Preferences>()[WIDGET_THEME_KEY])
            MonthCalendarContent(today, tallies, monthLabel, weekdayLabels, theme)
        }
    }
}

@Composable
private fun MonthCalendarContent(
    today: LocalDate,
    tallies: Map<LocalDate, DayTally>,
    monthLabel: String,
    weekdayLabels: List<String>,
    theme: WidgetTheme,
) {
    val firstOfMonth = today.withDayOfMonth(1)
    val leadingBlanks = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value
    val daysInMonth = today.lengthOfMonth()
    val totalCells = leadingBlanks + daysInMonth
    val weeks = (totalCells + WEEK_LENGTH - 1) / WEEK_LENGTH

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(theme.backgroundProvider)
            .padding(10.dp)
            .clickable(actionStartActivity(MainActivity::class.java)),
    ) {
        Text(
            text = monthLabel,
            style = TextStyle(
                color = theme.onBackgroundProvider,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        WeekdayHeaderRow(weekdayLabels, theme)
        for (week in 0 until weeks) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                for (column in 0 until WEEK_LENGTH) {
                    val cellIndex = week * WEEK_LENGTH + column
                    val dayOfMonth = cellIndex - leadingBlanks + 1
                    if (dayOfMonth in 1..daysInMonth) {
                        val date = firstOfMonth.withDayOfMonth(dayOfMonth)
                        DayCell(tallies[date], isToday = date == today, theme = theme)
                    } else {
                        Box(modifier = GlanceModifier.defaultWeight().size(CELL_SIZE)) {}
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeaderRow(weekdayLabels: List<String>, theme: WidgetTheme) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        for (label in weekdayLabels) {
            Text(
                text = label,
                style = TextStyle(
                    color = theme.trackProvider,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
        }
    }
}

@Composable
private fun RowScope.DayCell(tally: DayTally?, isToday: Boolean, theme: WidgetTheme) {
    val alpha = when {
        tally == null || !tally.hasAnyActivity -> 0f
        tally.isPerfect -> 1f
        tally.fraction >= HALF_FRACTION -> HIGH_ALPHA
        else -> LOW_ALPHA
    }
    val fill = if (alpha == 0f) theme.trackProvider else ColorProvider(theme.onBackground.copy(alpha = alpha))

    Box(
        modifier = GlanceModifier.defaultWeight().padding(1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = GlanceModifier
                .size(CELL_SIZE)
                .background(fill),
            contentAlignment = Alignment.Center,
        ) {
            // Today still reads by its number even at 0 %, the same reason the Stats
            // grid's own DaySquare never lets a cell disappear entirely (its comment:
            // an element that vanishes exactly when it has nothing to show is the bug).
            if (isToday) {
                Text(
                    text = "•",
                    style = TextStyle(color = theme.backgroundProvider, fontSize = 10.sp),
                )
            }
        }
    }
}

private val CELL_SIZE = 16.dp
private const val WEEK_LENGTH = 7
private const val HALF_FRACTION = 0.5f
private const val HIGH_ALPHA = 0.66f
private const val LOW_ALPHA = 0.33f

class MonthCalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthCalendarWidget()
}
