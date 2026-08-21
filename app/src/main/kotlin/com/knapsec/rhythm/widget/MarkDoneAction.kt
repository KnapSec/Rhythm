package com.knapsec.rhythm.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.knapsec.rhythm.RhythmApp
import com.knapsec.rhythm.alarm.SyncReason

/**
 * "Done", tapped from any widget.
 *
 * Goes through the exact same repository call and the exact same [SyncReason.DATA_EDIT]
 * sync as [com.knapsec.rhythm.ui.today.TodayViewModel.toggle] — a routine ticked off from
 * a widget re-arms the alarm chain and updates the app the same way ticking it off in the
 * app itself would, rather than a parallel path that could quietly drift from it. `sync()`
 * itself refreshes every widget afterward (see [WidgetUpdater]), so a task ticked off in
 * one widget is reflected in all the others too, not just the one it was tapped in.
 */
class MarkDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val key = parameters[occurrenceKey] ?: return
        val container = (context.applicationContext as RhythmApp).container

        container.occurrences.markDone(key, container.clock.instant())
        container.syncer.sync(SyncReason.DATA_EDIT)
    }

    companion object {
        val occurrenceKey = ActionParameters.Key<String>("occurrence_key")
    }
}
