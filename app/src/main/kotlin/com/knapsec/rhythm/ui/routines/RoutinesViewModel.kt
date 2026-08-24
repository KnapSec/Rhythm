package com.knapsec.rhythm.ui.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.alarm.SyncReason
import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.Schedule
import com.knapsec.rhythm.core.model.ScheduleType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

// ─────────────────────────────────────────────────────────────────────────────
// Routines list
// ─────────────────────────────────────────────────────────────────────────────

/** One category's worth of routines, already ordered for display. */
data class RoutineSection(
    val category: ActivityCategory,
    val routines: List<Activity>,
)

data class RoutinesUiState(
    val routines: List<Activity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    /** Reference date for phrasing one-off dates as "Today" / "Tomorrow" / "Thursday". */
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
) {
    val showEmptyState: Boolean get() = routines.isEmpty() && !loading

    /**
     * Grouped by category, categories in their declared order, routines inside a category
     * ordered by the time of day they actually land.
     *
     * The ordering needs [settings] because an anchored routine has no clock time of its
     * own — "10 min after you wake" sits at 07:10 only once wake time is known. Undated
     * items have no time at all, so they sort to the bottom of their category rather than
     * to an arbitrary midnight.
     */
    val sections: List<RoutineSection> by lazy {
        routines
            .groupBy { it.category }
            .entries
            .sortedBy { it.key.ordinal }
            .map { (category, list) ->
                RoutineSection(
                    category = category,
                    routines = list.sortedWith(
                        compareBy(
                            { it.schedule?.sortKeyMinutes(settings) ?: Int.MAX_VALUE },
                            { it.title },
                        ),
                    ),
                )
            }
    }
}

/**
 * A routine that has just been removed, held only for as long as the undo snackbar lives.
 *
 * [token] exists so that deleting two routines in a row — or the same one twice after an
 * undo — reliably re-triggers the snackbar rather than being swallowed as "no change".
 */
data class DeletedRoutine(val routine: Activity, val token: Long)

class RoutinesViewModel(private val container: AppContainer) : ViewModel() {

    private val _recentlyDeleted = MutableStateFlow<DeletedRoutine?>(null)
    val recentlyDeleted: StateFlow<DeletedRoutine?> = _recentlyDeleted.asStateFlow()

    private var deleteCount = 0L
    private var undoWindow: Job? = null

    val state: StateFlow<RoutinesUiState> = combine(
        container.activities.observeAll(),
        container.settings.settings,
    ) { routines, settings ->
        RoutinesUiState(
            routines = routines,
            settings = settings,
            today = LocalDate.now(container.clock),
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RoutinesUiState(),
    )

    /**
     * Pausing a routine is an edit like any other, so the alarm chain is re-armed
     * immediately rather than waiting for the watchdog. Toggling something off and seeing
     * it fire anyway ten minutes later is exactly the kind of thing that destroys trust in
     * a reminder app.
     */
    fun setEnabled(routine: Activity, enabled: Boolean) {
        viewModelScope.launch {
            container.activities.update(routine.copy(enabled = enabled))
            container.syncer.sync(SyncReason.DATA_EDIT)
        }
    }

    /**
     * Deletes a routine and everything it had queued up ahead of it.
     *
     * Past occurrences are deliberately left alone — they are the completion history that
     * streaks are computed from, and deleting a routine today must not rewrite what the
     * user actually did last week.
     */
    fun delete(routine: Activity) {
        viewModelScope.launch {
            container.activities.delete(routine.id)
            container.occurrences.dropFutureForActivity(routine.id, container.clock.instant())

            // Offered before the sync rather than after it: re-arming the alarm chain
            // takes a moment, and an undo that appears late is an undo the user has
            // already stopped looking for.
            deleteCount += 1
            _recentlyDeleted.value = DeletedRoutine(routine, deleteCount)
            startUndoWindow()

            container.syncer.sync(SyncReason.DATA_EDIT)
        }
    }

    /**
     * Expires the undo on a timer rather than only when the snackbar reports back.
     *
     * The snackbar's own callbacks are tied to the screen being composed, so leaving for
     * the editor while it is up would strand the pending deletion — and coming back an
     * hour later would cheerfully offer to resurrect it. The timer means the offer dies
     * with the moment that created it, whatever the UI happens to be doing.
     */
    private fun startUndoWindow() {
        undoWindow?.cancel()
        undoWindow = viewModelScope.launch {
            delay(UNDO_WINDOW_MILLIS)
            _recentlyDeleted.value = null
        }
    }

    /**
     * Puts a deleted routine back, id and all.
     *
     * `update` is an upsert, so the original id is restored rather than a new one being
     * minted — which matters, because the occurrence history still refers to it.
     */
    fun undoDelete() {
        val pending = _recentlyDeleted.value ?: return
        undoWindow?.cancel()
        _recentlyDeleted.value = null
        viewModelScope.launch {
            container.activities.update(pending.routine)
            container.syncer.sync(SyncReason.DATA_EDIT)
        }
    }

    /** The snackbar has gone; the deletion is now permanent. */
    fun clearUndo() {
        undoWindow?.cancel()
        _recentlyDeleted.value = null
    }

    companion object {
        /** Matches `SnackbarDuration.Long`, with a little slack for the exit animation. */
        private const val UNDO_WINDOW_MILLIS: Long = 12_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { RoutinesViewModel(container) }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Routine editor
// ─────────────────────────────────────────────────────────────────────────────

/** Longest offset [Schedule.Anchor] will accept, in minutes. Mirrors its `require`. */
const val MAX_ANCHOR_OFFSET_MINUTES: Long = 12 * 60

/** A whole day. Beyond this an "interval" is really a fixed time, and the box gets silly. */
private const val MAX_INTERVAL_MINUTES: Long = 24 * 60

/**
 * The editor's working copy of a routine.
 *
 * Deliberately NOT an [Activity]. Half-finished input — a cleared minutes box, an end time
 * that is currently before its start because the user has only changed one of them so far
 * — is a normal state for a form and an *illegal* state for the model, whose constructors
 * throw. Keeping the numeric fields as raw strings, and holding every schedule type's
 * values at once, means the form can always render, the type selector can be flipped back
 * and forth without losing anything, and a [Schedule] is only ever built once it is known
 * to be valid.
 *
 * [emoji] and [kind] are carried but not edited here. They belong to other screens; the
 * point of holding them is that saving from this one must not quietly erase them.
 */
data class ActivityDraft(
    val id: Long = 0L,
    val createdAtEpochMillis: Long = 0L,

    val title: String = "",
    val description: String = "",
    val emoji: String? = null,
    val kind: ActivityKind = ActivityKind.ROUTINE,

    /** Null means undated: a thing to do with no time attached to it yet. */
    val scheduleType: ScheduleType? = ScheduleType.FIXED,

    val fixedTime: LocalTime = LocalTime.of(8, 0),

    val anchorPoint: AnchorPoint = AnchorPoint.WAKE,
    /** Direction is a toggle, so the text field never has to parse a minus sign. */
    val anchorBefore: Boolean = false,
    val anchorOffsetMinutes: String = "10",

    val intervalEveryMinutes: String = "90",
    val intervalStart: LocalTime = LocalTime.of(9, 0),
    val intervalEnd: LocalTime = LocalTime.of(18, 0),

    val rangeStart: LocalTime = LocalTime.of(9, 30),
    val rangeEnd: LocalTime = LocalTime.of(12, 0),

    val onceDate: LocalDate = LocalDate.now(),
    val onceTime: LocalTime = LocalTime.of(9, 0),

    val category: ActivityCategory = ActivityCategory.GENERAL,
    val priority: Priority = Priority.NORMAL,
    val repeatDays: Set<DayOfWeek> = Activity.ALL_DAYS,
    val enabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val quietPolicy: QuietPolicy = QuietPolicy.DEFER,
) {
    /** True for the schedule types that actually consult the weekday set. */
    val usesRepeatDays: Boolean
        get() = scheduleType != null && scheduleType != ScheduleType.ONCE

    companion object {
        /**
         * Seeds a draft from an existing routine.
         *
         * Only the fields belonging to that routine's own schedule type are taken from it;
         * the others keep their defaults, so switching type in the editor lands on
         * something sensible instead of on midnight.
         */
        fun from(routine: Activity, today: LocalDate): ActivityDraft {
            val base = ActivityDraft(
                id = routine.id,
                createdAtEpochMillis = routine.createdAtEpochMillis,
                title = routine.title,
                description = routine.description.orEmpty(),
                emoji = routine.emoji,
                kind = routine.kind,
                scheduleType = routine.schedule?.type,
                onceDate = today,
                category = routine.category,
                priority = routine.priority,
                repeatDays = routine.repeatDays,
                enabled = routine.enabled,
                soundEnabled = routine.soundEnabled,
                vibrateEnabled = routine.vibrateEnabled,
                quietPolicy = routine.quietPolicy,
            )
            return when (val schedule = routine.schedule) {
                null -> base

                is Schedule.Fixed -> base.copy(fixedTime = schedule.time)

                is Schedule.Once -> base.copy(
                    onceDate = schedule.at.toLocalDate(),
                    onceTime = schedule.at.toLocalTime(),
                )

                is Schedule.Anchor -> base.copy(
                    anchorPoint = schedule.anchor,
                    anchorBefore = schedule.offset.isNegative,
                    anchorOffsetMinutes = schedule.offset.abs().toMinutes().toString(),
                )

                is Schedule.Interval -> base.copy(
                    intervalEveryMinutes = schedule.every.toMinutes().toString(),
                    intervalStart = schedule.start,
                    intervalEnd = schedule.end,
                )

                is Schedule.Range -> base.copy(
                    rangeStart = schedule.start,
                    rangeEnd = schedule.end,
                )
            }
        }
    }
}

/**
 * One message per field, or null when the field is fine.
 *
 * Every entry corresponds to a `require` in [Schedule] or [Activity]. They are checked
 * here, in front of the user, so the model's exceptions stay what they should be — a
 * last-resort assertion that never actually fires in a shipped build.
 */
data class DraftErrors(
    val title: String? = null,
    val repeatDays: String? = null,
    val anchorOffset: String? = null,
    val intervalEvery: String? = null,
    val intervalWindow: String? = null,
    val range: String? = null,
    /** Anything the model rejected that the checks above did not anticipate. */
    val schedule: String? = null,
) {
    val isClean: Boolean
        get() = title == null &&
            repeatDays == null &&
            anchorOffset == null &&
            intervalEvery == null &&
            intervalWindow == null &&
            range == null &&
            schedule == null
}

/**
 * Builds the schedule this draft describes, or null when the draft is deliberately undated.
 *
 * Throws exactly as the model does. Never call it without [ActivityDraft.validate] passing
 * first, or wrap it in `runCatching` — every caller in this codebase does the latter as
 * well, because a crash while saving a reminder is the worst outcome this app has.
 */
fun ActivityDraft.toSchedule(): Schedule? = when (scheduleType) {
    null -> null

    ScheduleType.FIXED -> Schedule.Fixed(fixedTime)

    ScheduleType.ONCE -> Schedule.Once(LocalDateTime.of(onceDate, onceTime))

    ScheduleType.ANCHOR -> {
        val magnitude = anchorOffsetMinutes.trim().toLong()
        Schedule.Anchor(
            anchor = anchorPoint,
            offset = Duration.ofMinutes(if (anchorBefore) -magnitude else magnitude),
        )
    }

    ScheduleType.INTERVAL -> Schedule.Interval(
        every = Duration.ofMinutes(intervalEveryMinutes.trim().toLong()),
        start = intervalStart,
        end = intervalEnd,
    )

    ScheduleType.RANGE -> Schedule.Range(rangeStart, rangeEnd)
}

/**
 * Which schedule types make sense for a kind of item.
 *
 * The kinds are not cosmetic — they change what a schedule can even mean. A routine that
 * happens once is not a routine, and a task pinned to "every Tuesday at 9" is a routine
 * wearing the wrong label. Offering only the sensible options is cheaper than explaining
 * afterwards why a combination behaves oddly. `null` in this list is the undated option.
 */
fun scheduleOptionsFor(kind: ActivityKind): List<ScheduleType?> = when (kind) {
    // A habit recurs. All four recurring shapes, and nothing one-off.
    ActivityKind.ROUTINE -> listOf(
        ScheduleType.FIXED,
        ScheduleType.ANCHOR,
        ScheduleType.INTERVAL,
        ScheduleType.RANGE,
    )

    // An errand happens once, or has no time yet and waits in the backlog.
    ActivityKind.TASK -> listOf(ScheduleType.ONCE, null)

    // A nudge fires at a moment — either a specific one, or the same time each chosen day.
    ActivityKind.REMINDER -> listOf(ScheduleType.ONCE, ScheduleType.FIXED)
}

/**
 * Changes the kind, keeping the schedule if it still makes sense and snapping to the
 * kind's first sensible option if it does not.
 *
 * Doing this in one place means the form can never end up showing a schedule type its
 * own kind does not offer — a state that would have no tab to highlight.
 */
fun ActivityDraft.withKind(newKind: ActivityKind): ActivityDraft {
    val options = scheduleOptionsFor(newKind)
    return copy(
        kind = newKind,
        scheduleType = if (scheduleType in options) scheduleType else options.first(),
    )
}

/** Builds the routine this draft describes. Same contract as [toSchedule] — it can throw. */
fun ActivityDraft.toActivity(): Activity = Activity(
    id = id,
    title = title.trim(),
    description = description.trim().ifBlank { null },
    emoji = emoji,
    kind = kind,
    schedule = toSchedule(),
    category = category,
    priority = priority,
    repeatDays = repeatDays,
    enabled = enabled,
    soundEnabled = soundEnabled,
    vibrateEnabled = vibrateEnabled,
    quietPolicy = quietPolicy,
    createdAtEpochMillis = createdAtEpochMillis,
)

/**
 * Every rule the model enforces, checked in the language the user typed it in.
 *
 * The order matters: the per-field checks run first so the message points at the field
 * that is actually wrong, and only if they all pass is the model itself asked — that last
 * step is the safety net for any rule added to [Schedule] later that this form has not yet
 * learned about.
 */
fun ActivityDraft.validate(): DraftErrors {
    val titleError = if (title.isBlank()) {
        "Give it a name — you'll want to recognise it in the list."
    } else {
        null
    }

    // A one-off is pinned to its own date and an undated item never runs at all, so
    // neither consults the weekday set. Demanding a day from them would be a rule the
    // model does not have.
    val daysError = if (usesRepeatDays && repeatDays.isEmpty()) {
        "Pick at least one day, or this will never run."
    } else {
        null
    }

    var anchorOffsetError: String? = null
    var intervalEveryError: String? = null
    var intervalWindowError: String? = null
    var rangeError: String? = null

    when (scheduleType) {
        null, ScheduleType.FIXED, ScheduleType.ONCE -> Unit

        ScheduleType.ANCHOR -> {
            val typed = anchorOffsetMinutes.trim()
            val minutes = typed.toLongOrNull()
            anchorOffsetError = when {
                typed.isEmpty() -> "Enter how many minutes."
                minutes == null -> "Whole minutes only."
                minutes < 0L -> "Use the before / after buttons instead of a minus sign."
                minutes > MAX_ANCHOR_OFFSET_MINUTES ->
                    "Keep it within 12 hours (720 min) of the anchor."
                else -> null
            }
        }

        ScheduleType.INTERVAL -> {
            val typed = intervalEveryMinutes.trim()
            val every = typed.toLongOrNull()
            intervalEveryError = when {
                typed.isEmpty() -> "Enter how often to repeat."
                every == null -> "Whole minutes only."
                every < 1L -> "Repeat at least once a minute."
                every > MAX_INTERVAL_MINUTES -> "That's longer than a day. Try a smaller number."
                else -> null
            }
            intervalWindowError = when {
                intervalStart == intervalEnd -> "Start and end can't be the same time."
                intervalStart > intervalEnd ->
                    "A repeating window can't run past midnight — end it before 11:59 PM."
                else -> null
            }
        }

        ScheduleType.RANGE -> {
            rangeError = if (rangeStart == rangeEnd) {
                "Start and end can't be the same time."
            } else {
                null
            }
        }
    }

    val fieldsClean = anchorOffsetError == null &&
        intervalEveryError == null &&
        intervalWindowError == null &&
        rangeError == null

    // The model is the authority on what a valid schedule is. Asking it directly means a
    // rule this form has not caught up with shows as a message rather than a crash.
    val scheduleError = if (fieldsClean) {
        runCatching { toSchedule() }
            .exceptionOrNull()
            ?.let { "That combination isn't a valid schedule. Adjust the times and try again." }
    } else {
        null
    }

    return DraftErrors(
        title = titleError,
        repeatDays = daysError,
        anchorOffset = anchorOffsetError,
        intervalEvery = intervalEveryError,
        intervalWindow = intervalWindowError,
        range = rangeError,
        schedule = scheduleError,
    )
}

data class RoutineEditorUiState(
    val draft: ActivityDraft = ActivityDraft(),
    /** What [draft] looked like when the screen opened — the baseline [isDirty] compares against. */
    val initialDraft: ActivityDraft = ActivityDraft(),
    val settings: AppSettings = AppSettings(),
    val today: LocalDate = LocalDate.now(),
    val isNew: Boolean = true,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    /** Set only if the model rejected a draft the form believed was valid. */
    val saveError: String? = null,
) {
    val errors: DraftErrors get() = draft.validate()

    /** Whether leaving now would lose something — an untouched "New routine" closes silently. */
    val isDirty: Boolean get() = !loading && draft != initialDraft

    /**
     * Save is disabled — not merely warned about — until every rule passes.
     *
     * `!saved` matters as much as the validation does: the screen closes in response to
     * [saved], and for the frame or two before it goes, a second tap on a still-enabled
     * button would call `create` again and insert a duplicate.
     */
    val canSave: Boolean get() = !loading && !saving && !saved && errors.isClean
}

class RoutineEditorViewModel(
    private val container: AppContainer,
    private val activityId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(RoutineEditorUiState())
    val state: StateFlow<RoutineEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = container.settings.current()
            val today = LocalDate.now(container.clock)
            // A routine deleted from another screen while this one was opening leaves us
            // with an id that resolves to nothing. Falling back to "new" is better than
            // editing a ghost and silently writing nothing.
            val existing = if (activityId == 0L) null else container.activities.byId(activityId)
            val startingDraft = existing
                ?.let { routine -> ActivityDraft.from(routine, today) }
                ?: ActivityDraft(
                    createdAtEpochMillis = container.clock.millis(),
                    onceDate = today,
                )
            _state.update {
                it.copy(
                    draft = startingDraft,
                    initialDraft = startingDraft,
                    settings = settings,
                    today = today,
                    isNew = existing == null,
                    loading = false,
                )
            }
        }
    }

    fun updateDraft(draft: ActivityDraft) {
        _state.update { it.copy(draft = draft, saveError = null) }
    }

    /**
     * Writes the routine, then re-arms the alarm chain.
     *
     * The sync is what makes an edit feel immediate: without it a changed time would not
     * take effect until the next watchdog pass, which is up to fifteen minutes of the app
     * quietly disagreeing with what the screen says.
     */
    fun save() {
        val snapshot = _state.value
        if (!snapshot.canSave) return
        _state.update { it.copy(saving = true, saveError = null) }

        viewModelScope.launch {
            val routine = runCatching { snapshot.draft.toActivity() }.getOrNull()
            if (routine == null) {
                _state.update {
                    it.copy(
                        saving = false,
                        saveError = "Something in this routine isn't valid. " +
                            "Check the times and try again.",
                    )
                }
                return@launch
            }

            if (snapshot.isNew) {
                container.activities.create(routine)
            } else {
                container.activities.update(routine)
            }
            container.syncer.sync(SyncReason.DATA_EDIT)
            _state.update { it.copy(saving = false, saved = true) }
        }
    }

    companion object {
        fun factory(container: AppContainer, activityId: Long): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { RoutineEditorViewModel(container, activityId) }
            }
    }
}
