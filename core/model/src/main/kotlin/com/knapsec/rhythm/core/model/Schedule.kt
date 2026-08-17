package com.knapsec.rhythm.core.model

import java.time.Duration
import java.time.LocalTime

/**
 * The four ways a routine can be scheduled.
 *
 * Invalid configurations are rejected at construction rather than producing surprising
 * output later — an interval of zero would otherwise loop forever during generation.
 */
sealed interface Schedule {

    val type: ScheduleType

    /** A specific clock time, repeating on the item's chosen days. "Supplements at 08:00." */
    data class Fixed(val time: LocalTime) : Schedule {
        override val type get() = ScheduleType.FIXED
    }

    /**
     * A single moment, once. "Call the dentist, Thursday at 10:00."
     *
     * Unlike every other schedule this is tied to a specific date rather than a clock
     * time that recurs, so an item's repeat-days are irrelevant to it and are ignored.
     * Undated items carry no schedule at all — see `Activity.schedule` being nullable.
     */
    data class Once(val at: java.time.LocalDateTime) : Schedule {
        override val type get() = ScheduleType.ONCE
    }

    /**
     * An offset from the user's wake or sleep time. "Hydrate, wake + 10 min."
     * A negative offset means before the anchor.
     */
    data class Anchor(
        val anchor: AnchorPoint,
        val offset: Duration,
    ) : Schedule {
        override val type get() = ScheduleType.ANCHOR

        init {
            require(offset.abs() <= MAX_OFFSET) {
                "Anchor offset must be within ±12h, was $offset"
            }
        }

        private companion object {
            val MAX_OFFSET: Duration = Duration.ofHours(12)
        }
    }

    /**
     * Repeating nudges inside a window. "Water every 90 min, 09:00–18:00."
     *
     * The window may not cross midnight: a nudge window is a within-the-day concept,
     * and allowing it to wrap makes both generation and the UI ambiguous.
     */
    data class Interval(
        val every: Duration,
        val start: LocalTime,
        val end: LocalTime,
    ) : Schedule {
        override val type get() = ScheduleType.INTERVAL

        init {
            require(!every.isZero && !every.isNegative) {
                "Interval must be positive, was $every"
            }
            require(every >= MIN_INTERVAL) {
                "Interval must be at least 1 minute, was $every"
            }
            require(start < end) {
                "Interval window must not cross midnight or be empty: $start..$end"
            }
        }

        private companion object {
            val MIN_INTERVAL: Duration = Duration.ofMinutes(1)
        }
    }

    /**
     * A block of time, notified at its start. "Deep work 09:30–12:00."
     *
     * Unlike [Interval] this may cross midnight, because a sleep or wind-down block
     * legitimately does.
     */
    data class Range(
        val start: LocalTime,
        val end: LocalTime,
    ) : Schedule {
        override val type get() = ScheduleType.RANGE

        init {
            require(start != end) { "Range must have a non-zero duration" }
        }

        /** True when this block runs past midnight into the following day. */
        val crossesMidnight: Boolean get() = end < start
    }
}
