package com.knapsec.rhythm.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.knapsec.rhythm.MainActivity
import com.knapsec.rhythm.RhythmApp
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/**
 * Today's one-off to-dos, not the whole day's routines — the "goals" half of the planned
 * widget set, distinct from the routine-driven [TodayTimelineWidget]. `ActivityKind.TASK`
 * has no dedicated DAO query (only the streak-facing `dayTallies()`/`completed()` filter
 * by kind), so this reads the same day query the app's own Today screen uses and filters
 * in memory — a handful of rows, not worth a new SQL query for.
 */
class TodayTasksWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as RhythmApp).container
        val today = LocalDate.now(container.clock)
        val tasks = container.occurrences.observeDay(today).first()
            .filter { it.kind == ActivityKind.TASK && it.status == OccurrenceStatus.PENDING }
        val locked = isDeviceLocked(context)

        provideContent {
            val theme = WidgetTheme.fromName(currentState<Preferences>()[WIDGET_THEME_KEY])
            TodayTasksContent(tasks, theme, locked)
        }
    }
}

@Composable
private fun TodayTasksContent(tasks: List<Occurrence>, theme: WidgetTheme, locked: Boolean) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(theme.backgroundProvider)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = "Today's tasks",
            style = TextStyle(
                color = theme.onBackgroundProvider,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            ),
            modifier = GlanceModifier.padding(horizontal = 14.dp),
        )
        if (tasks.isEmpty()) {
            Text(
                text = "Nothing to do today",
                style = TextStyle(color = theme.onBackgroundProvider, fontSize = 13.sp),
                modifier = GlanceModifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
            return@Column
        }
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(tasks, itemId = { it.key.hashCode().toLong() }) { task ->
                TaskRow(task, theme, locked)
            }
        }
    }
}

@Composable
private fun TaskRow(task: Occurrence, theme: WidgetTheme, locked: Boolean) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clickable(actionStartActivity(MainActivity::class.java)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (locked) REDACTED_TITLE else task.title,
            maxLines = 1,
            style = TextStyle(color = theme.onBackgroundProvider, fontSize = 14.sp),
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(24.dp)
                .clickable(
                    actionRunCallback<MarkDoneAction>(
                        actionParametersOf(MarkDoneAction.occurrenceKey to task.key),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✓",
                style = TextStyle(color = theme.onBackgroundProvider, fontSize = 16.sp),
            )
        }
    }
}

class TodayTasksWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayTasksWidget()
}
