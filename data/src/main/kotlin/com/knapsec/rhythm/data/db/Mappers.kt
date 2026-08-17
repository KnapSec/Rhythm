package com.knapsec.rhythm.data.db

import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.ItemKind
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.OccurrenceStatus
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Routine
import com.knapsec.rhythm.core.model.RoutineCategory
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.core.model.ScheduleType
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime

// ─────────────────────────────────────────────────────────────── primitives

internal fun LocalTime.toMinutes(): Int = hour * 60 + minute

internal fun Int.toLocalTime(): LocalTime = LocalTime.of(this / 60, this % 60)

/** Bit 0 = Monday … bit 6 = Sunday, matching [DayOfWeek.getValue] minus one. */
internal fun Set<DayOfWeek>.toMask(): Int =
    fold(0) { acc, day -> acc or (1 shl (day.value - 1)) }

internal fun Int.toDayOfWeekSet(): Set<DayOfWeek> =
    DayOfWeek.entries.filterTo(LinkedHashSet()) { this and (1 shl (it.value - 1)) != 0 }

// ─────────────────────────────────────────────────────────────── routines

fun RoutineEntity.toDomain(): Routine = Routine(
    id = id,
    title = title,
    description = description,
    emoji = emoji,
    kind = enumValueOf<ItemKind>(kind),
    schedule = toSchedule(),
    category = enumValueOf<RoutineCategory>(category),
    priority = enumValueOf<Priority>(priority),
    repeatDays = repeatDaysMask.toDayOfWeekSet(),
    enabled = enabled,
    soundEnabled = soundEnabled,
    vibrateEnabled = vibrateEnabled,
    quietPolicy = enumValueOf<QuietPolicy>(quietPolicy),
    createdAtEpochMillis = createdAtEpochMillis,
)

/**
 * Rebuilds the sealed [Schedule] from the discriminator plus its type-specific columns.
 *
 * A row whose discriminator and columns disagree is a genuine data-integrity failure,
 * not something to paper over with a default — silently substituting midnight would
 * give the user a reminder at a time they never asked for. So this throws.
 */
private fun RoutineEntity.toSchedule(): Schedule? =
    when (scheduleType?.let { enumValueOf<ScheduleType>(it) }) {
        // Undated — a backlog task with no time yet.
        null -> null

        ScheduleType.FIXED -> Schedule.Fixed(
            time = requireColumn(fixedTimeMinutes, "fixedTimeMinutes").toLocalTime(),
        )

        ScheduleType.ONCE -> Schedule.Once(
            at = LocalDateTime.parse(requireColumn(onceLocalDateTime, "onceLocalDateTime")),
        )

        ScheduleType.ANCHOR -> Schedule.Anchor(
            anchor = enumValueOf<AnchorPoint>(requireColumn(anchorPoint, "anchorPoint")),
            offset = Duration.ofMinutes(
                requireColumn(anchorOffsetMinutes, "anchorOffsetMinutes").toLong(),
            ),
        )

        ScheduleType.INTERVAL -> Schedule.Interval(
            every = Duration.ofMinutes(
                requireColumn(intervalEveryMinutes, "intervalEveryMinutes").toLong(),
            ),
            start = requireColumn(intervalStartMinutes, "intervalStartMinutes").toLocalTime(),
            end = requireColumn(intervalEndMinutes, "intervalEndMinutes").toLocalTime(),
        )

        ScheduleType.RANGE -> Schedule.Range(
            start = requireColumn(rangeStartMinutes, "rangeStartMinutes").toLocalTime(),
            end = requireColumn(rangeEndMinutes, "rangeEndMinutes").toLocalTime(),
        )
    }

private fun <T : Any> RoutineEntity.requireColumn(value: T?, column: String): T =
    requireNotNull(value) {
        "Routine $id declares scheduleType=$scheduleType but $column is null"
    }

fun Routine.toEntity(): RoutineEntity {
    val base = RoutineEntity(
        id = id,
        title = title,
        description = description,
        emoji = emoji,
        kind = kind.name,
        scheduleType = schedule?.type?.name,
        category = category.name,
        priority = priority.name,
        repeatDaysMask = repeatDays.toMask(),
        enabled = enabled,
        soundEnabled = soundEnabled,
        vibrateEnabled = vibrateEnabled,
        quietPolicy = quietPolicy.name,
        createdAtEpochMillis = createdAtEpochMillis,
    )
    return when (val s = schedule) {
        null -> base
        is Schedule.Fixed -> base.copy(fixedTimeMinutes = s.time.toMinutes())
        is Schedule.Once -> base.copy(onceLocalDateTime = s.at.toString())
        is Schedule.Anchor -> base.copy(
            anchorPoint = s.anchor.name,
            anchorOffsetMinutes = s.offset.toMinutes().toInt(),
        )
        is Schedule.Interval -> base.copy(
            intervalEveryMinutes = s.every.toMinutes().toInt(),
            intervalStartMinutes = s.start.toMinutes(),
            intervalEndMinutes = s.end.toMinutes(),
        )
        is Schedule.Range -> base.copy(
            rangeStartMinutes = s.start.toMinutes(),
            rangeEndMinutes = s.end.toMinutes(),
        )
    }
}

// ─────────────────────────────────────────────────────────────── occurrences

fun OccurrenceEntity.toDomain(): Occurrence = Occurrence(
    key = occurrenceKey,
    routineId = routineId,
    title = title,
    description = description,
    emoji = emoji,
    kind = enumValueOf<ItemKind>(kind),
    type = enumValueOf<ScheduleType>(type),
    category = enumValueOf<RoutineCategory>(category),
    priority = enumValueOf<Priority>(priority),
    dueAt = Instant.ofEpochMilli(dueAtEpochMillis),
    localDateTime = LocalDateTime.parse(localDateTime),
    endsAt = endsAtEpochMillis?.let(Instant::ofEpochMilli),
    status = enumValueOf<OccurrenceStatus>(status),
    intervalIndex = intervalIndex,
    intervalTotal = intervalTotal,
    quietPolicyApplied = quietPolicyApplied?.let { enumValueOf<QuietPolicy>(it) },
    deliveredLate = deliveredLate,
)

fun Occurrence.toEntity(): OccurrenceEntity = OccurrenceEntity(
    occurrenceKey = key,
    routineId = routineId,
    title = title,
    description = description,
    emoji = emoji,
    kind = kind.name,
    type = type.name,
    category = category.name,
    priority = priority.name,
    dueAtEpochMillis = dueAt.toEpochMilli(),
    localDateTime = localDateTime.toString(),
    localDate = localDateTime.toLocalDate().toString(),
    endsAtEpochMillis = endsAt?.toEpochMilli(),
    status = status.name,
    intervalIndex = intervalIndex,
    intervalTotal = intervalTotal,
    quietPolicyApplied = quietPolicyApplied?.name,
    deliveredLate = deliveredLate,
)
