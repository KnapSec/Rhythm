package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceKey
import com.knapsec.rhythm.core.model.Schedule
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Expands [Activity]s into concrete [Occurrence]s over a window.
 *
 * ### Time discipline
 * Every moment this class produces is derived from the injected [Clock] — its zone, and
 * (for the convenience overloads) its instant. There is no `Instant.now()`,
 * `System.currentTimeMillis()` or `ZoneId.systemDefault()` anywhere in this module, which
 * is what lets a whole year of DST behaviour be tested in milliseconds on the JVM.
 *
 * ### Window semantics
 * The window is **half-open**: `from` inclusive, `to` exclusive. Consecutive calls over
 * adjoining windows therefore neither duplicate nor drop an occurrence.
 *
 * ### DST
 * Local times are always resolved through [ZonedDateTime.of], which is the whole point:
 *  - a local time inside a spring-forward gap (02:30 on the skip day) is pushed forward by
 *    the gap length, yielding exactly **one** occurrence at 03:30 rather than zero;
 *  - an ambiguous local time on a fall-back day (01:30, which happens twice) resolves to
 *    the **earlier** offset, yielding exactly one occurrence rather than two.
 *
 * All schedule arithmetic is done on wall-clock local time and only then resolved to an
 * instant. That is deliberate: "every 90 minutes from 09:00" means 09:00, 10:30, 12:00 on
 * the clock on the wall, even on a day that is 23 or 25 hours long.
 */
class OccurrenceGenerator(private val clock: Clock) {

    private val zone: ZoneId get() = clock.zone

    /**
     * Expands [routines] across `[from, to)`, sorted ascending by [Occurrence.dueAt].
     *
     * Disabled routines, and dates whose weekday is not in [Activity.repeatDays], produce
     * nothing. The result is a pure function of the arguments and [clock]'s zone.
     */
    fun generate(
        routines: List<Activity>,
        settings: AppSettings,
        from: Instant,
        to: Instant,
    ): List<Occurrence> {
        if (routines.isEmpty() || !from.isBefore(to)) return emptyList()
        val out = ArrayList<Occurrence>(routines.size * ESTIMATED_PER_ROUTINE)
        for (routine in routines) {
            collectInto(out, routine, settings, from, to)
        }
        return out.sortedWith(OCCURRENCE_ORDER)
    }

    /** Single-routine convenience. Same window and ordering rules as [generate]. */
    fun generate(
        routine: Activity,
        settings: AppSettings,
        from: Instant,
        to: Instant,
    ): List<Occurrence> = generate(listOf(routine), settings, from, to)

    /**
     * Expands [routines] from the clock's current instant forward by [horizon].
     *
     * The only place the clock's *instant* is read. Callers that want an explicit window
     * should use [generate] directly.
     */
    fun generateAhead(
        routines: List<Activity>,
        settings: AppSettings,
        horizon: Duration,
    ): List<Occurrence> {
        val now = clock.instant()
        return generate(routines, settings, now, now.plus(horizon))
    }

    // ---------------------------------------------------------------- expansion

    private fun collectInto(
        out: MutableList<Occurrence>,
        routine: Activity,
        settings: AppSettings,
        from: Instant,
        to: Instant,
    ) {
        if (!routine.enabled) return

        // One day of padding either side. An ANCHOR offset is capped at ±12h by the model
        // and a midnight-crossing RANGE ends at most a day later, so a single day covers
        // every way an occurrence can land outside its owning date.
        var date = from.atZone(zone).toLocalDate().minusDays(1)
        val lastDate = to.atZone(zone).toLocalDate().plusDays(1)

        while (!date.isAfter(lastDate)) {
            // The weekday test always uses the *owning* date — for ANCHOR that is the
            // anchor's date, not the date the offset happens to land on. "Meditate 8h
            // before Monday's wake-up" is a Monday routine even though it fires on Sunday.
            if (routine.runsOn(date.dayOfWeek)) {
                expandDate(out, routine, settings, date, from, to)
            }
            date = date.plusDays(1)
        }
    }

    private fun expandDate(
        out: MutableList<Occurrence>,
        routine: Activity,
        settings: AppSettings,
        date: LocalDate,
        from: Instant,
        to: Instant,
    ) {
        when (val schedule = routine.schedule) {
            // Undated: a task in the backlog with no time yet. It exists, but it has
            // nothing to fire and belongs on no day.
            null -> return

            is Schedule.Fixed -> {
                val zdt = resolve(date, schedule.time)
                addIfInWindow(out, routine, zdt, from, to)
            }

            // Pinned to its own date, so it is emitted once — on that date only — rather
            // than on every day the outer loop walks.
            is Schedule.Once -> {
                if (date == schedule.at.toLocalDate()) {
                    addIfInWindow(out, routine, resolve(schedule.at), from, to)
                }
            }

            is Schedule.Anchor -> {
                val anchorTime = when (schedule.anchor) {
                    AnchorPoint.WAKE -> settings.wakeTime
                    AnchorPoint.SLEEP -> settings.sleepTime
                }
                // Wall-clock arithmetic, so the offset may legitimately spill onto the
                // previous or the following calendar day. LocalDateTime handles the roll.
                val shifted = LocalDateTime.of(date, anchorTime).plus(schedule.offset)
                addIfInWindow(out, routine, resolve(shifted), from, to)
            }

            is Schedule.Interval -> {
                // Resolve every step first, then drop any that collapsed onto an instant
                // an earlier step already claimed. On a spring-forward day both 02:00 and
                // 03:00 resolve to 03:00, so a 30-minute interval spanning the gap would
                // otherwise fire the same nudge twice at the very same moment, from two
                // alarms with different keys. Losing the duplicate step is the lesser evil.
                //
                // De-duplication happens before numbering so that "3 of 5" describes the
                // occurrences the user will actually receive.
                val resolved = intervalSteps(schedule)
                    .map { resolve(date, it) }
                    .distinctBy { it.toInstant() }
                val total = resolved.size
                resolved.forEachIndexed { i, zdt ->
                    addIfInWindow(
                        out = out,
                        routine = routine,
                        zdt = zdt,
                        from = from,
                        to = to,
                        intervalIndex = i + 1,
                        intervalTotal = total,
                    )
                }
            }

            is Schedule.Range -> {
                val startZdt = resolve(date, schedule.start)
                // A block that crosses midnight ends on the FOLLOWING day.
                val endDate = if (schedule.crossesMidnight) date.plusDays(1) else date
                val endsAt = resolve(endDate, schedule.end).toInstant()
                addIfInWindow(out, routine, startZdt, from, to, endsAt = endsAt)
            }
        }
    }

    /**
     * The wall-clock times an [Schedule.Interval] fires at on any given day.
     *
     * Note there is no `while` loop here and no accumulation: the step count is computed
     * arithmetically and the loop is a bounded `for`. The model already rejects
     * zero/negative intervals and midnight-crossing windows, but a non-terminating
     * generator is such an unpleasant failure mode that the structure rules it out too.
     */
    private fun intervalSteps(schedule: Schedule.Interval): List<LocalTime> {
        val stepSeconds = schedule.every.seconds
        if (stepSeconds <= 0L) return listOf(schedule.start) // unreachable; model-guarded
        val startSecond = schedule.start.toSecondOfDay().toLong()
        val endSecond = schedule.end.toSecondOfDay().toLong()
        val count = (((endSecond - startSecond) / stepSeconds) + 1)
            .coerceIn(1L, MAX_INTERVAL_STEPS.toLong())
            .toInt()
        return List(count) { i -> LocalTime.ofSecondOfDay(startSecond + i * stepSeconds) }
    }

    // ------------------------------------------------------------------ helpers

    private fun resolve(date: LocalDate, time: LocalTime): ZonedDateTime =
        ZonedDateTime.of(date, time, zone)

    private fun resolve(local: LocalDateTime): ZonedDateTime = ZonedDateTime.of(local, zone)

    private fun addIfInWindow(
        out: MutableList<Occurrence>,
        routine: Activity,
        zdt: ZonedDateTime,
        from: Instant,
        to: Instant,
        intervalIndex: Int? = null,
        intervalTotal: Int? = null,
        endsAt: Instant? = null,
    ) {
        val dueAt = zdt.toInstant()
        if (dueAt < from || dueAt >= to) return
        // The local date-time recorded is the one the zone actually resolved to, so on a
        // spring-forward day a 02:30 routine honestly reports itself as 03:30.
        val local = zdt.toLocalDateTime()
        val schedule = routine.schedule ?: return
        out += Occurrence(
            key = OccurrenceKey.of(routine.id, local),
            activityId = routine.id,
            title = routine.title,
            description = routine.description,
            emoji = routine.emoji,
            kind = routine.kind,
            type = schedule.type,
            category = routine.category,
            priority = routine.priority,
            soundEnabled = routine.soundEnabled,
            vibrateEnabled = routine.vibrateEnabled,
            dueAt = dueAt,
            localDateTime = local,
            endsAt = endsAt,
            intervalIndex = intervalIndex,
            intervalTotal = intervalTotal,
        )
    }

    private companion object {
        /** Purely an ArrayList sizing hint. */
        const val ESTIMATED_PER_ROUTINE = 8

        /**
         * Hard ceiling on interval steps per day. At the model's 1-minute minimum a full
         * day is 1440 steps; the cap is a structural backstop, not a business rule.
         */
        const val MAX_INTERVAL_STEPS = 1500

        /**
         * dueAt, then activityId, then key. The tiebreakers matter: two routines due in the
         * same second must come back in the same order on every run, or the UI reshuffles
         * itself between syncs.
         */
        val OCCURRENCE_ORDER: Comparator<Occurrence> =
            compareBy({ it.dueAt }, { it.activityId }, { it.key })
    }
}

/** Slot width used when spreading a burst of simultaneous reminders. */
private const val JITTER_STEP_SECONDS = 15L

/** Number of distinct jitter slots. Four × 15s keeps the whole burst inside one minute. */
private const val JITTER_SLOTS = 4L

/**
 * Spreads occurrences that share a clock minute across deterministic sub-minute slots.
 *
 * Android's notification manager quietly dampens rapid bursts — post eight notifications
 * in the same second and some of them simply do not alert. The behaviour is undocumented
 * and version-dependent, so rather than fight it we stagger colliding reminders by a few
 * seconds each.
 *
 * This is deliberately **not** part of `generate`: generation answers "when is this due",
 * jitter is a delivery-layer workaround, and the caller decides whether it wants it. Keep
 * them separate and the DST tests stay readable.
 *
 * Properties this function guarantees:
 *  - **Pure** — no clock read, no randomness. Same input, same output, forever.
 *  - **Idempotent** — the slot is computed from the start of the minute rather than added
 *    to the current value, so applying it twice changes nothing.
 *  - **Stable per routine** — a routine's slot depends only on its id, so adding a ninth
 *    reminder to a burst does not reshuffle the other eight.
 *
 * A minute containing a single occurrence is left completely untouched. Activity ids that
 * are congruent modulo [JITTER_SLOTS] still share a slot; that is accepted, because the
 * goal is breaking up a burst rather than guaranteeing uniqueness.
 *
 * [Occurrence.key] is intentionally **not** rewritten — it is the alarm's identity, and a
 * delivery-layer nudge of a few seconds must not invalidate a PendingIntent.
 */
fun List<Occurrence>.jitterCollisions(): List<Occurrence> {
    if (size < 2) return this
    val byMinute = groupBy { it.dueAt.truncatedTo(ChronoUnit.MINUTES) }
    val out = ArrayList<Occurrence>(size)
    for ((_, group) in byMinute) {
        if (group.size < 2) {
            out += group
            continue
        }
        for (occurrence in group) {
            val slot = Math.floorMod(occurrence.activityId, JITTER_SLOTS)
            val shift = slot * JITTER_STEP_SECONDS
            out += occurrence.copy(
                dueAt = occurrence.dueAt.truncatedTo(ChronoUnit.MINUTES).plusSeconds(shift),
                // Occurrences always land on whole minutes and the shift is under a
                // minute, so this can never step across a DST transition.
                localDateTime = occurrence.localDateTime
                    .truncatedTo(ChronoUnit.MINUTES)
                    .plusSeconds(shift),
            )
        }
    }
    return out.sortedWith(compareBy({ it.dueAt }, { it.activityId }, { it.key }))
}
