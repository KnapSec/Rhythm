package com.knapsec.rhythm.widget

import androidx.glance.appwidget.GlanceAppWidget

/**
 * Every widget Rhythm ships, keyed by its own receiver's class name.
 *
 * [WidgetConfigActivity] is shared across all of them — Android's `android:configure`
 * contract is per-provider, not per-activity, so one activity can configure any number
 * of widgets as long as it can work out *which* widget it was launched for. The receiver
 * class name (from `AppWidgetManager.getAppWidgetInfo`) is the one piece of information
 * Android actually gives it, so that is what this maps from.
 */
object WidgetRegistry {
    private val byReceiver: Map<String, GlanceAppWidget> = mapOf(
        NextActivityWidgetReceiver::class.java.name to NextActivityWidget(),
        QuickAddWidgetReceiver::class.java.name to QuickAddWidget(),
        StreakWidgetReceiver::class.java.name to StreakWidget(),
        TodayTasksWidgetReceiver::class.java.name to TodayTasksWidget(),
        TodayTimelineWidgetReceiver::class.java.name to TodayTimelineWidget(),
        MonthCalendarWidgetReceiver::class.java.name to MonthCalendarWidget(),
    )

    /** Every widget that reads occurrence/schedule data — what [WidgetUpdater] refreshes. */
    val all: Collection<GlanceAppWidget> get() = byReceiver.values

    fun forReceiverClassName(className: String): GlanceAppWidget? = byReceiver[className]
}
