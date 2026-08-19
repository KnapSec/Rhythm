package com.knapsec.rhythm.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.knapsec.rhythm.RhythmApp
import com.knapsec.rhythm.alarm.SyncReason

/**
 * "Done", tapped from the widget.
 *
 * Goes through the exact same repository call and the exact same [SyncReason.DATA_EDIT]
 * sync as [com.knapsec.rhythm.ui.today.TodayViewModel.toggle] — a routine ticked off from
 * the widget re-arms the alarm chain and updates the app and every other widget instance
 * the same way ticking it off in the app itself would, rather than a parallel path that
 * could quietly drift from it.
 */
class MarkDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val key = parameters[occurrenceKey] ?: return
        val app = context.applicationContext as RhythmApp
        val container = app.container

        container.occurrences.markDone(key, container.clock.instant())
        container.syncer.sync(SyncReason.DATA_EDIT)
        NextActivityWidget().updateAll(context)
    }

    companion object {
        val occurrenceKey = ActionParameters.Key<String>("occurrence_key")
    }
}
