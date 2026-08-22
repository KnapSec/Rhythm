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
import com.knapsec.rhythm.ui.components.TimelineItem
import com.knapsec.rhythm.ui.components.toTimelineItems
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/**
 * The flagship widget: the whole day, not just what's next. Deliberately built last of
 * the six, after [NextActivityWidget] and [TodayTasksWidget] had already worked out the
 * shared plumbing — this is the same "one row per Activity, never per instance" rule as
 * the Today screen ([toTimelineItems]), reused rather than re-invented for the widget.
 *
 * A [TimelineItem.Group] shows its tally rather than a full pip stepper — a home-screen
 * widget's tap target budget doesn't stretch to the app's stepper control, so tapping a
 * group's row advances its next-pending instance directly instead.
 */
class TodayTimelineWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as RhythmApp).container
        val today = LocalDate.now(container.clock)
        val items = container.occurrences.observeDay(today).first().toTimelineItems()
        val locked = isDeviceLocked(context)

        provideContent {
            val theme = WidgetTheme.fromName(currentState<Preferences>()[WIDGET_THEME_KEY])
            TodayTimelineContent(items, theme, locked)
        }
    }
}

@Composable
private fun TodayTimelineContent(items: List<TimelineItem>, theme: WidgetTheme, locked: Boolean) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(theme.backgroundProvider)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = "Today",
            style = TextStyle(
                color = theme.onBackgroundProvider,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            ),
            modifier = GlanceModifier.padding(horizontal = 14.dp),
        )
        if (items.isEmpty()) {
            Text(
                text = "A clear day",
                style = TextStyle(color = theme.onBackgroundProvider, fontSize = 13.sp),
                modifier = GlanceModifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
            return@Column
        }
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(items, itemId = { it.key.hashCode().toLong() }) { item ->
                TimelineRow(item, theme, locked)
            }
        }
    }
}

@Composable
private fun TimelineRow(item: TimelineItem, theme: WidgetTheme, locked: Boolean) {
    val info = when (item) {
        is TimelineItem.Single -> RowInfo(
            title = if (locked) REDACTED_TITLE else item.occurrence.title,
            time = item.occurrence.localDateTime.format(TIME_FORMAT),
            tapKey = item.occurrence.key,
            isCompletable = item.occurrence.isCompletable,
        )

        is TimelineItem.Group -> RowInfo(
            title = "${if (locked) REDACTED_TITLE else item.title} (${item.done}/${item.total})",
            time = item.occurrences.first().localDateTime.format(TIME_FORMAT),
            tapKey = item.nextPending?.key ?: item.lastDone?.key,
            isCompletable = item.nextPending != null || item.lastDone != null,
        )
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clickable(actionStartActivity(MainActivity::class.java)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = info.title,
                maxLines = 1,
                style = TextStyle(color = theme.onBackgroundProvider, fontSize = 14.sp),
            )
            Text(
                text = info.time,
                style = TextStyle(color = theme.trackProvider, fontSize = 11.sp),
            )
        }
        val tapKey = info.tapKey
        if (info.isCompletable && tapKey != null) {
            Spacer(GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .size(24.dp)
                    .clickable(
                        actionRunCallback<MarkDoneAction>(
                            actionParametersOf(MarkDoneAction.occurrenceKey to tapKey),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "✓", style = TextStyle(color = theme.onBackgroundProvider, fontSize = 16.sp))
            }
        }
    }
}

private data class RowInfo(val title: String, val time: String, val tapKey: String?, val isCompletable: Boolean)

class TodayTimelineWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayTimelineWidget()
}
