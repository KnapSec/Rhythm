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
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.knapsec.rhythm.MainActivity
import com.knapsec.rhythm.RhythmApp
import java.time.LocalDate

/**
 * The streak, and today's shape, at a glance. No custom ring art: Glance's own
 * `LinearProgressIndicator` is a real determinate bar (unlike its `CircularProgressIndicator`,
 * which 1.1.1 only offers as an indeterminate spinner) — an honest bar beats a fake ring
 * faked out of nested boxes.
 */
class StreakWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as RhythmApp).container
        val tallies = container.occurrences.dayTallies()
        val streak = container.streaks.summarise(tallies)
        val today = tallies.find { it.date == LocalDate.now(container.clock) }

        provideContent {
            val theme = WidgetTheme.fromName(currentState<Preferences>()[WIDGET_THEME_KEY])
            StreakContent(
                currentStreak = streak.current,
                completed = today?.completed ?: 0,
                scheduled = today?.scheduled ?: 0,
                theme = theme,
            )
        }
    }
}

@Composable
private fun StreakContent(currentStreak: Int, completed: Int, scheduled: Int, theme: WidgetTheme) {
    val fraction = if (scheduled == 0) 0f else completed.toFloat() / scheduled

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(theme.backgroundProvider)
            .padding(14.dp)
            .clickable(actionStartActivity(MainActivity::class.java)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "🔥", style = TextStyle(fontSize = 22.sp))
            Spacer(GlanceModifier.width(8.dp))
            Text(
                text = "$currentStreak",
                style = TextStyle(
                    color = theme.onBackgroundProvider,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = if (currentStreak == 1) "day streak" else "day streak",
                style = TextStyle(color = theme.onBackgroundProvider, fontSize = 13.sp),
            )
        }
        Spacer(GlanceModifier.height(10.dp))
        LinearProgressIndicator(
            progress = fraction,
            modifier = GlanceModifier.fillMaxWidth(),
            color = theme.onBackgroundProvider,
            backgroundColor = theme.trackProvider,
        )
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = "$completed of $scheduled today",
            style = TextStyle(color = theme.onBackgroundProvider, fontSize = 12.sp),
        )
    }
}

class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakWidget()
}
