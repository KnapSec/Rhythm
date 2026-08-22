package com.knapsec.rhythm.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.LocalContext
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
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
import com.knapsec.rhythm.core.model.Occurrence
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The one preference this widget's per-instance state actually holds. */
val WIDGET_THEME_KEY: Preferences.Key<String> = stringPreferencesKey("widget_theme")

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

/**
 * The simplest widget Rhythm ships, and deliberately built first: one line, "what's next",
 * tap to open the app, a tick to complete it without opening anything. Everything the
 * bigger widgets (today's timeline, the monthly calendar) will also need — reading the
 * same Room data the app and notifications read, rolling over at midnight, per-widget
 * colour theming — has to be solved here first, in its smallest form.
 *
 * Same-data guarantee: this reads [com.knapsec.rhythm.data.repository.OccurrenceRepository]
 * directly, the identical source the Today screen and the notifier read, so "done" ticked
 * in the widget, the app or a notification can never disagree (`approved-plan_v1` §11's
 * "widgets agree" acceptance test).
 */
class NextActivityWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as RhythmApp
        val container = app.container
        val next = container.occurrences.pendingAfter(container.clock.instant()).firstOrNull()
        val locked = isDeviceLocked(context)

        provideContent {
            val theme = WidgetTheme.fromName(currentState<Preferences>()[WIDGET_THEME_KEY])
            WidgetContent(next, theme, locked)
        }
    }
}

@Composable
private fun WidgetContent(next: Occurrence?, theme: WidgetTheme, locked: Boolean) {
    val context = LocalContext.current
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(theme.backgroundProvider)
            .padding(14.dp)
            .clickable(openApp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (next == null) {
            Text(
                text = "Nothing scheduled",
                style = TextStyle(color = theme.onBackgroundProvider, fontSize = 14.sp),
            )
            return@Column
        }

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = titleFor(next, locked),
                    maxLines = 1,
                    style = TextStyle(
                        color = theme.onBackgroundProvider,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Text(
                    text = next.localDateTime.format(TIME_FORMAT),
                    style = TextStyle(color = theme.onBackgroundProvider, fontSize = 12.sp),
                )
            }

            if (next.isCompletable) {
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = "✓",
                    modifier = GlanceModifier
                        .size(32.dp)
                        .clickable(
                            // The key is baked into the tap target at render time, not
                            // re-derived from "whatever is next" when tapped — a tap
                            // always resolves to exactly what the user saw, even if the
                            // list has since changed underneath it.
                            actionRunCallback<MarkDoneAction>(
                                actionParametersOf(MarkDoneAction.occurrenceKey to next.key),
                            ),
                        ),
                    style = TextStyle(
                        color = theme.onBackgroundProvider,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}

private fun titleFor(next: Occurrence, locked: Boolean): String {
    if (locked) return REDACTED_TITLE
    return next.emoji?.takeIf { it.isNotBlank() }?.let { "$it " }.orEmpty() + next.title
}
