package com.knapsec.rhythm.data.repository

import com.knapsec.rhythm.core.model.BadgeId
import com.knapsec.rhythm.core.model.DayTally
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.data.db.BadgeDao
import com.knapsec.rhythm.data.db.BadgeUnlockEntity
import com.knapsec.rhythm.data.db.OccurrenceDao
import com.knapsec.rhythm.data.db.toDomain
import com.knapsec.rhythm.data.db.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

class OccurrenceRepository(private val dao: OccurrenceDao) {

    /**
     * Writes the generated occurrences.
     *
     * Upsert rather than replace: an occurrence already marked DONE must keep its
     * completion. Regenerating the schedule must never quietly un-complete something the
     * user already ticked off.
     */
    suspend fun upsertAll(occurrences: List<Occurrence>, now: Instant) {
        if (occurrences.isEmpty()) return
        val existing = occurrences.mapNotNull { dao.byKey(it.key) }.associateBy { it.occurrenceKey }
        val rows = occurrences.map { generated ->
            val prior = existing[generated.key]
            val row = generated.toEntity()
            if (prior == null) {
                // Stamped once, on creation, and never touched again — it is the record
                // of when we first knew, which is what separates a genuine miss from
                // backfilled history.
                row.copy(firstSeenEpochMillis = now.toEpochMilli())
            } else {
                // Keep everything the user did; refresh only what the schedule owns.
                prior.copy(
                    title = row.title,
                    description = row.description,
                    category = row.category,
                    priority = row.priority,
                    dueAtEpochMillis = row.dueAtEpochMillis,
                    localDateTime = row.localDateTime,
                    localDate = row.localDate,
                    endsAtEpochMillis = row.endsAtEpochMillis,
                    intervalIndex = row.intervalIndex,
                    intervalTotal = row.intervalTotal,
                    quietPolicyApplied = row.quietPolicyApplied,
                )
            }
        }
        dao.upsertAll(rows)
    }

    fun observeDay(date: LocalDate): Flow<List<Occurrence>> =
        dao.observeDay(date.toString()).map { rows -> rows.map { it.toDomain() } }

    suspend fun byKey(key: String): Occurrence? = dao.byKey(key)?.toDomain()

    suspend fun pendingBefore(now: Instant): List<Occurrence> =
        dao.pendingBefore(now.toEpochMilli()).map { it.toDomain() }

    suspend fun pendingAfter(now: Instant): List<Occurrence> =
        dao.pendingAfter(now.toEpochMilli()).map { it.toDomain() }

    suspend fun pendingDeferredOn(date: LocalDate): List<Occurrence> =
        dao.pendingDeferredOnDate(date.toString()).map { it.toDomain() }

    suspend fun markDone(key: String, at: Instant) = dao.markDone(key, at.toEpochMilli())

    suspend fun markNotDone(key: String) = dao.markNotDone(key)

    suspend fun markSnoozed(key: String, until: Instant) =
        dao.markSnoozed(key, until.toEpochMilli())

    suspend fun setStatus(key: String, status: OccurrenceStatus) =
        dao.setStatus(key, status.name)

    suspend fun markDeliveredLate(key: String) = dao.markDeliveredLate(key)

    /**
     * Drops future PENDING occurrences that the current rules no longer produce.
     *
     * Past and completed rows are never touched: they are a record of what happened, and
     * editing a routine must not rewrite history or break an earned streak.
     */
    suspend fun pruneFutureOrphans(now: Instant, keepKeys: List<String>) =
        dao.deleteFutureOrphans(now.toEpochMilli(), keepKeys)

    suspend fun dropFutureForActivity(activityId: Long, now: Instant) =
        dao.deleteFutureForActivity(activityId, now.toEpochMilli())

    suspend fun dayTallies(): List<DayTally> = dao.dayTallies().map {
        DayTally(
            date = LocalDate.parse(it.localDate),
            scheduled = it.scheduled,
            completed = it.completed,
        )
    }

    suspend fun completed(): List<Occurrence> = dao.completed().map { it.toDomain() }
}

class GamificationRepository(private val dao: BadgeDao) {

    suspend fun unlocks(): Map<BadgeId, LocalDate> =
        dao.all().mapNotNull { row ->
            BadgeId.fromKey(row.badgeId)?.let { it to LocalDate.parse(row.unlockedOn) }
        }.toMap()

    fun observeUnlocks(): Flow<Map<BadgeId, LocalDate>> =
        dao.observeAll().map { rows ->
            rows.mapNotNull { row ->
                BadgeId.fromKey(row.badgeId)?.let { it to LocalDate.parse(row.unlockedOn) }
            }.toMap()
        }

    /** Insert-if-absent, so an unlock date is written once and never moves. */
    suspend fun recordUnlocks(unlocks: Map<BadgeId, LocalDate>) {
        if (unlocks.isEmpty()) return
        dao.recordUnlocks(
            unlocks.map { (id, date) -> BadgeUnlockEntity(id.key, date.toString()) },
        )
    }
}
