package com.knapsec.rhythm.ui.today

import com.knapsec.rhythm.ui.components.TimelineItem

/** A one-shot request to scroll to and briefly light up one row, then report itself handled. */
data class HighlightRequest(val occurrenceKey: String, val onConsumed: () -> Unit)

/** [TodayHero] and [WeekStrip] — the two items that always precede the day-part rows. */
internal const val LEADING_ITEM_COUNT = 2

/** How long a jumped-to row stays lit before [TodayScreen] clears the highlight. */
internal const val HIGHLIGHT_DURATION_MS = 2_000L

/**
 * Where [highlightKey]'s row sits in the LazyColumn, or null if it isn't part of this
 * day's timeline (a rename/delete race, or a key for a different date). Mirrors
 * `dayPartItems`'s own grouping/ordering exactly — the two must agree, or this would
 * scroll to the wrong row.
 */
internal fun highlightRowIndex(items: List<TimelineItem>, highlightKey: String, leadingCount: Int): Int? {
    val grouped = items.groupBy { DayPart.of(it.sortTime) }
    var index = leadingCount
    for (part in DayPart.entries) {
        val partItems = grouped[part].orEmpty().sortedBy { it.sortTime }
        if (partItems.isEmpty()) continue
        index++ // the part's header row
        for (timelineItem in partItems) {
            if (timelineItem.matches(highlightKey)) return index
            index++
        }
    }
    return null
}

internal fun TimelineItem.matches(key: String): Boolean = when (this) {
    is TimelineItem.Single -> occurrence.key == key
    is TimelineItem.Group -> occurrences.any { it.key == key }
}
