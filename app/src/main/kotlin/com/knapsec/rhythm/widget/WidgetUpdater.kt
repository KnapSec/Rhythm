package com.knapsec.rhythm.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

/**
 * The one place [com.knapsec.rhythm.alarm.ScheduleSyncer] reaches to keep widgets honest.
 *
 * `sync()` already runs after every alarm fire, every edit, boot, and the watchdog — the
 * same "one function that makes reminders reliable" funnel now also keeps a home-screen
 * widget from showing yesterday's next-up item, without teaching the syncer anything
 * about Glance.
 */
class WidgetUpdater(private val context: Context) {
    suspend fun refreshAll() {
        for (widget in WidgetRegistry.all) widget.updateAll(context)
    }
}
