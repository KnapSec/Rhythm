package com.knapsec.rhythm.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import com.knapsec.rhythm.ui.theme.RhythmTheme
import kotlinx.coroutines.launch

/**
 * Runs once, when any Rhythm widget is first dropped on the home screen — Android's own
 * `android:configure` contract. Shared across every widget rather than one activity per
 * widget: `android:configure` is a per-provider setting, not a per-activity one, so the
 * only thing this needs to work out is *which* widget it was launched for, via
 * [WidgetRegistry]. Three theme presets rather than a colour wheel: cheap to build and
 * to use, per [WidgetTheme]'s own doc comment.
 */
class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var widget: GlanceAppWidget? = null

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Android's contract for a widget configuration activity: if this is missing,
        // there is no widget to configure, and finishing without a result means the
        // system removes the just-placed widget rather than leaving it half-set-up.
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED)

        // The provider's receiver class name is the only thing Android tells this
        // activity about which widget launched it — see WidgetRegistry's own doc comment.
        val receiverClassName = AppWidgetManager.getInstance(this)
            .getAppWidgetInfo(appWidgetId)
            ?.provider
            ?.className
        widget = receiverClassName?.let(WidgetRegistry::forReceiverClassName)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || widget == null) {
            finish()
            return
        }

        setContent {
            RhythmTheme {
                Scaffold(
                    topBar = { TopAppBar(title = { Text("Widget colour") }) },
                ) { padding ->
                    ThemePicker(
                        modifier = Modifier.padding(padding),
                        onPick = ::applyTheme,
                    )
                }
            }
        }
    }

    private fun applyTheme(theme: WidgetTheme) {
        val target = widget ?: return
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity)
                .getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@WidgetConfigActivity, glanceId) { prefs ->
                prefs[WIDGET_THEME_KEY] = theme.name
            }
            target.update(this@WidgetConfigActivity, glanceId)

            val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, result)
            finish()
        }
    }
}

@Composable
private fun ThemePicker(onPick: (WidgetTheme) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Pick a background for this widget. You can change it later by " +
                "removing and re-adding it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WidgetTheme.entries.forEach { theme ->
            ThemeRow(theme = theme, onClick = { onPick(theme) })
        }
    }
}

@Composable
private fun ThemeRow(theme: WidgetTheme, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = theme.background,
                modifier = Modifier.size(32.dp),
            ) {}
            Text(text = theme.label, style = MaterialTheme.typography.titleMedium)
        }
    }
}
