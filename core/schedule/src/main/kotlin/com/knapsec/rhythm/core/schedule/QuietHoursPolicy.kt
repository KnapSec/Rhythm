package com.knapsec.rhythm.core.schedule

import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.QuietHours
import com.knapsec.rhythm.core.model.QuietPolicy
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Applies each routine's [QuietPolicy] to the occurrences that land inside the user's
 * quiet hours.
 *
 * The window test itself is [QuietHours.contains], which already handles the
 * midnight-crossing case and is half-open (start inclusive, end exclusive) — so a reminder
 * at exactly quiet-hours-end fires normally instead of being pushed a whole cycle. This
 * class does not reimplement any of that.
 *
 * As with [OccurrenceGenerator], time only ever enters through the injected [Clock]'s zone.
 *
 * [apply] is an element-wise map: input order is preserved, and every occurrence comes back
 * exactly once regardless of policy. Nothing is dropped — a suppressed reminder still
 * appears in history as [OccurrenceStatus.SKIPPED_QUIET], because silence the user cannot
 * explain reads as a bug.
 */
class QuietHoursPolicy(private val clock: Clock) {

    private val zone: ZoneId get() = clock.zone

    /** Applies the quiet-hours rules, taking each occurrence's policy from its [Activity]. */
    fun apply(
        occurrences: List<Occurrence>,
        routines: List<Activity>,
        settings: AppSettings,
    ): List<Occurrence> {
        val policies = routines.associate { it.id to it.quietPolicy }
        return apply(occurrences, settings) { id -> policies[id] ?: QuietPolicy.DEFER }
    }

    /**
     * Policy-lookup overload, for callers that hold something other than a routine list.
     *
     * @param policyOf resolves an activity id to the policy that governs it.
     */
    fun apply(
        occurrences: List<Occurrence>,
        settings: AppSettings,
        policyOf: (Long) -> QuietPolicy,
    ): List<Occurrence> {
        val quiet = settings.quietHours
        if (!quiet.enabled) return occurrences
        return occurrences.map { occurrence ->
            if (!quiet.contains(occurrence.localDateTime.toLocalTime())) {
                occurrence
            } else {
                when (policyOf(occurrence.activityId)) {
                    QuietPolicy.IGNORE_QUIET_HOURS -> occurrence
                    QuietPolicy.SILENCE -> occurrence.copy(
                        quietPolicyApplied = QuietPolicy.SILENCE,
                    )
                    QuietPolicy.SUPPRESS -> occurrence.copy(
                        status = OccurrenceStatus.SKIPPED_QUIET,
                        quietPolicyApplied = QuietPolicy.SUPPRESS,
                    )
                    QuietPolicy.DEFER -> defer(occurrence, quiet)
                }
            }
        }
    }

    /**
     * The deferred occurrences, grouped by the local date they were moved to.
     *
     * This exists so the notification layer can post **one** catch-up notification per
     * morning — "7 reminders while you slept" — instead of eight separate pings at 07:00,
     * which is the exact failure mode quiet hours are meant to prevent. Every occurrence in
     * a group shares the same deferred moment, so the group is directly renderable.
     *
     * Keys come back in ascending date order, and each list in ascending [Occurrence.dueAt].
     */
    fun deferredGroups(occurrences: List<Occurrence>): Map<LocalDate, List<Occurrence>> {
        val deferred = occurrences.filter { it.quietPolicyApplied == QuietPolicy.DEFER }
        if (deferred.isEmpty()) return emptyMap()
        val grouped = LinkedHashMap<LocalDate, List<Occurrence>>()
        deferred
            .groupBy { it.localDateTime.toLocalDate() }
            .toSortedMap()
            .forEach { (date, group) ->
                grouped[date] = group.sortedWith(
                    compareBy({ it.dueAt }, { it.activityId }, { it.key }),
                )
            }
        return grouped
    }

    // ------------------------------------------------------------------ internals

    private fun defer(occurrence: Occurrence, quiet: QuietHours): Occurrence {
        val target = deferTarget(occurrence.localDateTime, quiet)
        // Resolved through the zone so a deferral that lands in a DST gap still produces a
        // real instant rather than an impossible local time.
        val zdt = ZonedDateTime.of(target, zone)
        val shift = java.time.Duration.between(occurrence.dueAt, zdt.toInstant())
        return occurrence.copy(
            // key is left alone on purpose: it is the alarm's identity, and moving a
            // reminder out of quiet hours must not orphan its PendingIntent.
            dueAt = zdt.toInstant(),
            localDateTime = zdt.toLocalDateTime(),
            endsAt = occurrence.endsAt?.plus(shift),
            quietPolicyApplied = QuietPolicy.DEFER,
        )
    }

    /** The local date-time an occurrence at [local] should be pushed to. */
    private fun deferTarget(local: LocalDateTime, quiet: QuietHours): LocalDateTime {
        val resumeAt = firstMinuteAtOrAfterEnd(quiet)
        // For a window that wraps midnight, everything from `start` onward belongs to the
        // *previous* evening and therefore resumes on the following morning; everything
        // before `end` is already in the small hours of the resume day.
        val date = if (quiet.crossesMidnight && local.toLocalTime() >= quiet.start) {
            local.toLocalDate().plusDays(1)
        } else {
            local.toLocalDate()
        }
        return LocalDateTime.of(date, resumeAt)
    }

    /**
     * The first whole minute at or after quiet-hours end.
     *
     * Ends are whole minutes in every real configuration, in which case this is simply
     * [QuietHours.end]. A sub-minute end rounds forward so the result is genuinely outside
     * the (end-exclusive) window rather than one nanosecond inside it.
     */
    private fun firstMinuteAtOrAfterEnd(quiet: QuietHours): LocalTime {
        val end = quiet.end
        return if (end.second == 0 && end.nano == 0) {
            end
        } else {
            end.plusMinutes(1).truncatedTo(ChronoUnit.MINUTES)
        }
    }
}
