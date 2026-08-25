package com.knapsec.rhythm.ui.routines

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knapsec.rhythm.core.model.Activity
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.AnchorPoint
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.QuietPolicy
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.ui.components.CategoryDot
import com.knapsec.rhythm.ui.components.labelFor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val EDITOR_TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

private val EDITOR_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())

/** Milliseconds in a day. The date picker speaks UTC-midnight epoch millis. */
private const val MILLIS_PER_DAY: Long = 24L * 60L * 60L * 1_000L

/**
 * Creates and edits a routine, task or reminder.
 *
 * The screen owns no state of its own beyond which dialog is open: every field edit goes
 * back out through [onDraftChange] as a whole new draft, and validation is recomputed from
 * that single source. It means there is exactly one place — [ActivityDraft.validate] — that
 * decides whether what is on screen can legally become an [Activity].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditorScreen(
    state: RoutineEditorUiState,
    onDraftChange: (ActivityDraft) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft
    val errors = state.errors

    // The write has landed and the alarm chain has been re-armed; nothing left to show.
    LaunchedEffect(state.saved) {
        if (state.saved) onClose()
    }

    // An untouched "New routine" screen closes silently — there is nothing to lose. Once
    // the draft actually differs from what the screen opened with, both the system back
    // gesture and the toolbar arrow route through this instead of discarding immediately.
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val requestClose = { if (state.isDirty) showDiscardConfirm = true else onClose() }

    BackHandler(enabled = state.isDirty, onBack = requestClose)

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard changes?") },
            text = { Text("What you've entered here hasn't been saved.") },
            confirmButton = {
                TextButton(onClick = onClose) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep editing") }
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = editorTitle(isNew = state.isNew, kind = draft.kind),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = requestClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back without saving",
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onSave,
                        enabled = state.canSave,
                        modifier = Modifier.semantics {
                            contentDescription = "Save"
                            // Says *why* it is unavailable, which a disabled button
                            // otherwise never explains.
                            if (!state.canSave) {
                                stateDescription = "Unavailable until every field is valid"
                            }
                        },
                    ) {
                        Text("Save")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (state.loading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.semantics { contentDescription = "Loading" },
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            ActiveToggleBar(
                active = draft.enabled,
                onActiveChange = { onDraftChange(draft.copy(enabled = it)) },
            )

            KindSection(
                selected = draft.kind,
                onSelect = { onDraftChange(draft.withKind(it)) },
            )

            WhatSection(draft = draft, titleError = errors.title, onDraftChange = onDraftChange)

            WhenSection(state = state, onDraftChange = onDraftChange)

            // A one-off is pinned to its own date and an undated item never runs, so
            // neither has any use for a weekday set. Showing the chips anyway would invite
            // the user to set something that is quietly ignored.
            if (draft.usesRepeatDays) {
                DaysSection(
                    days = draft.repeatDays,
                    error = errors.repeatDays,
                    onDaysChange = { onDraftChange(draft.copy(repeatDays = it)) },
                )
            }

            CategorySection(
                selected = draft.category,
                onSelect = { onDraftChange(draft.copy(category = it)) },
            )

            PrioritySection(
                selected = draft.priority,
                onSelect = { onDraftChange(draft.copy(priority = it)) },
            )

            AlertSection(draft = draft, onDraftChange = onDraftChange)

            QuietHoursSection(
                selected = draft.quietPolicy,
                onSelect = { onDraftChange(draft.copy(quietPolicy = it)) },
            )

            state.saveError?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun editorTitle(isNew: Boolean, kind: ActivityKind): String {
    val noun = kindLabel(kind).lowercase(Locale.getDefault())
    return if (isNew) "New $noun" else "Edit $noun"
}

// ─────────────────────────────────────────────────────────────────────────────
// Sections
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Routine, task or reminder.
 *
 * A radio list rather than three segments: the difference between the three is genuinely
 * not obvious from a one-word label, and each one needs a sentence to be choosable. It
 * also survives 200% font, which three side-by-side segments do not.
 */
@Composable
private fun KindSection(selected: ActivityKind, onSelect: (ActivityKind) -> Unit) {
    EditorSection(title = "Kind") {
        Column(modifier = Modifier.selectableGroup()) {
            ActivityKind.entries.forEach { kind ->
                ChoiceRow(
                    title = kindLabel(kind),
                    body = kindExplanation(kind),
                    selected = kind == selected,
                    onSelect = { onSelect(kind) },
                )
            }
        }
    }
}

@Composable
private fun WhatSection(
    draft: ActivityDraft,
    titleError: String?,
    onDraftChange: (ActivityDraft) -> Unit,
) {
    EditorSection(title = "What") {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EmojiField(
                emoji = draft.emoji,
                onEmojiChange = { onDraftChange(draft.copy(emoji = it)) },
            )

            OutlinedTextField(
                value = draft.title,
                onValueChange = { onDraftChange(draft.copy(title = it)) },
                label = { Text("Name") },
                placeholder = { Text("Drink a glass of water") },
                isError = titleError != null,
                supportingText = titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Name, required" },
            )
        }

        OutlinedTextField(
            value = draft.description,
            onValueChange = { onDraftChange(draft.copy(description = it)) },
            label = { Text("Note (optional)") },
            placeholder = { Text("A few sips is enough") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Optional note shown in the reminder" },
        )
    }
}

/**
 * The heart of the screen.
 *
 * Switching type must not require the user to understand five schemas, so only the inputs
 * belonging to the selected type are ever on screen, and a plain-English preview of the
 * resulting schedule sits underneath — the same sentence the list will show afterwards.
 */
@Composable
private fun WhenSection(
    state: RoutineEditorUiState,
    onDraftChange: (ActivityDraft) -> Unit,
) {
    val draft = state.draft
    val errors = state.errors

    EditorSection(title = "When") {
        ScheduleTypeSelector(
            kind = draft.kind,
            selected = draft.scheduleType,
            onSelect = { onDraftChange(draft.copy(scheduleType = it)) },
        )

        Text(
            text = scheduleTypeExplanation(draft.scheduleType),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // The block resizes as types swap. Animating that is the difference between the
        // form feeling like it is responding and feeling like it is being redrawn.
        Column(
            modifier = Modifier.animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (draft.scheduleType) {
                // Undated. There is deliberately nothing to fill in.
                null -> Unit

                ScheduleType.FIXED -> TimeField(
                    label = "Time",
                    value = draft.fixedTime,
                    onValueChange = { onDraftChange(draft.copy(fixedTime = it)) },
                )

                ScheduleType.ONCE -> OnceFields(
                    draft = draft,
                    today = state.today,
                    onDraftChange = onDraftChange,
                )

                ScheduleType.ANCHOR -> AnchorFields(
                    draft = draft,
                    error = errors.anchorOffset,
                    onDraftChange = onDraftChange,
                )

                ScheduleType.INTERVAL -> IntervalFields(
                    draft = draft,
                    everyError = errors.intervalEvery,
                    windowError = errors.intervalWindow,
                    onDraftChange = onDraftChange,
                )

                ScheduleType.RANGE -> RangeFields(
                    draft = draft,
                    error = errors.range,
                    onDraftChange = onDraftChange,
                )
            }
        }

        SchedulePreview(state = state)
    }
}

/**
 * A tab strip rather than a segmented row.
 *
 * Segments cannot hold four or five legible words on a phone at 200% font — they clip, and
 * the readability bar is not negotiable. A scrollable tab row keeps every option reachable
 * at any text size, and `Tab` already carries the selected-state semantics a screen reader
 * needs.
 *
 * The options on offer depend on the kind: a habit that happens once is not a habit, and
 * an errand that repeats every Tuesday is a routine wearing the wrong label.
 */
@Composable
private fun ScheduleTypeSelector(
    kind: ActivityKind,
    selected: ScheduleType?,
    onSelect: (ScheduleType?) -> Unit,
) {
    val options = remember(kind) { scheduleOptionsFor(kind) }
    // Defensive: `withKind` keeps these in step, but a selected index of -1 would crash
    // the tab row's indicator rather than merely look wrong.
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)

    PrimaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        modifier = Modifier.fillMaxWidth(),
        containerColor = Color.Transparent,
        edgePadding = 0.dp,
    ) {
        options.forEach { type ->
            Tab(
                selected = type == selected,
                onClick = { onSelect(type) },
                modifier = Modifier.heightIn(min = 48.dp),
                text = {
                    Text(
                        text = scheduleTypeLabel(type),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
        }
    }
}

@Composable
private fun OnceFields(
    draft: ActivityDraft,
    today: LocalDate,
    onDraftChange: (ActivityDraft) -> Unit,
) {
    DateField(
        label = "Date",
        value = draft.onceDate,
        onValueChange = { onDraftChange(draft.copy(onceDate = it)) },
    )

    TimeField(
        label = "Time",
        value = draft.onceTime,
        onValueChange = { onDraftChange(draft.copy(onceTime = it)) },
    )

    // Not an error — the model accepts it, and a past date is a legitimate thing to have
    // while you are still picking. But it will never fire, and that must not be a surprise.
    if (draft.onceDate.isBefore(today)) {
        Text(
            text = "That date has already passed, so this won't fire. " +
                "Pick a future date to be reminded.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AnchorFields(
    draft: ActivityDraft,
    error: String?,
    onDraftChange: (ActivityDraft) -> Unit,
) {
    TwoWayChoice(
        label = "Hangs off",
        firstLabel = "Waking",
        secondLabel = "Bedtime",
        firstSelected = draft.anchorPoint == AnchorPoint.WAKE,
        onSelectFirst = { onDraftChange(draft.copy(anchorPoint = AnchorPoint.WAKE)) },
        onSelectSecond = { onDraftChange(draft.copy(anchorPoint = AnchorPoint.SLEEP)) },
    )

    TwoWayChoice(
        label = "Direction",
        firstLabel = "Before",
        secondLabel = "After",
        firstSelected = draft.anchorBefore,
        onSelectFirst = { onDraftChange(draft.copy(anchorBefore = true)) },
        onSelectSecond = { onDraftChange(draft.copy(anchorBefore = false)) },
    )

    MinutesField(
        label = "Minutes",
        value = draft.anchorOffsetMinutes,
        errorText = error,
        // The sign is carried by the Before/After choice above, so this box only ever
        // holds a magnitude — which is also why the model's ±12h rule reads as a plain
        // "at most 720" here rather than as two bounds.
        helper = "Up to 720 (12 hours) either side.",
        onValueChange = { onDraftChange(draft.copy(anchorOffsetMinutes = it)) },
    )
}

@Composable
private fun IntervalFields(
    draft: ActivityDraft,
    everyError: String?,
    windowError: String?,
    onDraftChange: (ActivityDraft) -> Unit,
) {
    MinutesField(
        label = "Repeat every",
        value = draft.intervalEveryMinutes,
        errorText = everyError,
        helper = "In minutes. At least 1.",
        onValueChange = { onDraftChange(draft.copy(intervalEveryMinutes = it)) },
    )

    TimeField(
        label = "Window starts",
        value = draft.intervalStart,
        onValueChange = { onDraftChange(draft.copy(intervalStart = it)) },
        isError = windowError != null,
    )

    TimeField(
        label = "Window ends",
        value = draft.intervalEnd,
        onValueChange = { onDraftChange(draft.copy(intervalEnd = it)) },
        isError = windowError != null,
    )

    FieldError(windowError)
}

@Composable
private fun RangeFields(
    draft: ActivityDraft,
    error: String?,
    onDraftChange: (ActivityDraft) -> Unit,
) {
    TimeField(
        label = "Starts",
        value = draft.rangeStart,
        onValueChange = { onDraftChange(draft.copy(rangeStart = it)) },
        isError = error != null,
    )

    TimeField(
        label = "Ends",
        value = draft.rangeEnd,
        onValueChange = { onDraftChange(draft.copy(rangeEnd = it)) },
        isError = error != null,
    )

    FieldError(error)

    Text(
        text = "You're reminded when the block starts. An end time before the start " +
            "means it runs overnight.",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The sentence this form currently adds up to.
 *
 * It is produced by exactly the same function the list uses, so what the user is promised
 * here is literally what they will read afterwards.
 */
@Composable
private fun SchedulePreview(state: RoutineEditorUiState) {
    val draft = state.draft
    val schedule = remember(draft) { runCatching { draft.toSchedule() }.getOrNull() }
    val undated = draft.scheduleType == null
    val valid = state.errors.isClean && (undated || schedule != null)

    val summary = when {
        undated -> "$UNDATED_SUMMARY — it'll wait in your list until you give it one."
        schedule != null -> schedule.describe(state.settings, draft.repeatDays, state.today)
        else -> "— once the details above are filled in."
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (valid) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (undated) "No reminder" else "This will run",
                style = MaterialTheme.typography.labelMedium,
                color = if (valid) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.titleMedium,
                color = if (valid) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaysSection(
    days: Set<DayOfWeek>,
    error: String?,
    onDaysChange: (Set<DayOfWeek>) -> Unit,
) {
    EditorSection(title = "Days") {
        // LocalLocale, not Locale.getDefault() — the latter reads unobserved state, so a
        // locale change while this screen is open would leave the day names stale until
        // some unrelated recomposition happened to refresh them.
        val locale = LocalLocale.current.platformLocale
        // Wrapping, not scrolling: at 200% font seven chips need three rows, and a row
        // that scrolls sideways hides options a user has no reason to suspect exist.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DayOfWeek.entries.forEach { day ->
                val selected = day in days
                val fullName = day.getDisplayName(TextStyle.FULL, locale)
                FilterChip(
                    selected = selected,
                    onClick = { onDaysChange(if (selected) days - day else days + day) },
                    label = {
                        Text(day.getDisplayName(TextStyle.SHORT, locale))
                    },
                    // FilterChip's Material default selected state reads secondaryContainer,
                    // which this theme maps to the streak amber — see RhythmNavHost's own
                    // override of the same default. A selected day is an ordinary choice,
                    // not a reward.
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = fullName
                            stateDescription = if (selected) "Selected" else "Not selected"
                        },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onDaysChange(Activity.ALL_DAYS) }) { Text("Every day") }
            TextButton(onClick = { onDaysChange(Activity.WEEKDAYS) }) { Text("Weekdays") }
            TextButton(
                onClick = { onDaysChange(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) },
            ) {
                Text("Weekends")
            }
        }

        FieldError(error)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySection(
    selected: ActivityCategory,
    onSelect: (ActivityCategory) -> Unit,
) {
    EditorSection(title = "Category") {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActivityCategory.entries.forEach { category ->
                val isSelected = category == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(category) },
                    // The dot is decorative; the chip's own text is the category name, so
                    // colour is never doing the work on its own.
                    leadingIcon = { CategoryDot(category) },
                    label = { Text(labelFor(category)) },
                    // Same amber-default fix as DaysSection's chips above.
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            stateDescription = if (isSelected) "Selected" else "Not selected"
                        },
                )
            }
        }
    }
}

@Composable
private fun PrioritySection(selected: Priority, onSelect: (Priority) -> Unit) {
    EditorSection(title = "How it announces itself") {
        Column(modifier = Modifier.selectableGroup()) {
            Priority.entries.forEach { priority ->
                ChoiceRow(
                    title = priorityLabel(priority),
                    body = priorityExplanation(priority),
                    selected = priority == selected,
                    onSelect = { onSelect(priority) },
                )
            }
        }
    }
}

/**
 * The master on/off switch, deliberately outside every [EditorSection] card and above all
 * of them — it decides whether this item does anything at all, which is a different kind
 * of setting than how it looks or how it alerts, so it gets its own place, not a slot
 * inside "Sound and feel" where it used to be easy to miss.
 */
@Composable
private fun ActiveToggleBar(active: Boolean, onActiveChange: (Boolean) -> Unit) {
    val activeColor = Color(0xFF2E7D32)
    val pausedColor = Color(0xFFC62828)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (active) "Active" else "Paused",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (active) activeColor else pausedColor,
                )
                Text(
                    text = "Paused items keep their settings but stop reminding you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = active,
                onCheckedChange = onActiveChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = activeColor,
                    checkedThumbColor = Color.White,
                    checkedBorderColor = activeColor,
                    uncheckedTrackColor = pausedColor,
                    uncheckedThumbColor = Color.White,
                    uncheckedBorderColor = pausedColor,
                ),
                modifier = Modifier.semantics {
                    contentDescription = "Active"
                    stateDescription = if (active) "Active" else "Paused"
                },
            )
        }
    }
}

@Composable
private fun AlertSection(draft: ActivityDraft, onDraftChange: (ActivityDraft) -> Unit) {
    EditorSection(title = "Sound and feel") {
        ToggleRow(
            title = "Sound",
            body = "Uses the tone chosen in Settings.",
            checked = draft.soundEnabled,
            onCheckedChange = { onDraftChange(draft.copy(soundEnabled = it)) },
        )
        ToggleRow(
            title = "Vibrate",
            body = "Useful when the phone is face-down or on silent.",
            checked = draft.vibrateEnabled,
            onCheckedChange = { onDraftChange(draft.copy(vibrateEnabled = it)) },
        )
    }
}

@Composable
private fun QuietHoursSection(selected: QuietPolicy, onSelect: (QuietPolicy) -> Unit) {
    EditorSection(title = "During quiet hours") {
        Column(modifier = Modifier.selectableGroup()) {
            QuietPolicy.entries.forEach { policy ->
                ChoiceRow(
                    title = quietPolicyLabel(policy),
                    body = quietPolicyExplanation(policy),
                    selected = policy == selected,
                    onSelect = { onSelect(policy) },
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Building blocks
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EditorSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

/** An inline, field-level error. Nothing is rendered when there is nothing wrong. */
@Composable
private fun FieldError(message: String?) {
    if (message == null) return
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { contentDescription = "Error: $message" },
    )
}

/**
 * A tappable time, backed by the Material time picker.
 *
 * Read-only by design: a free-text time box is a validation problem with no upside, and
 * the dial is both faster and impossible to get wrong.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(
    label: String,
    value: LocalTime,
    onValueChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    // Saveable, not merely remembered: the picker states themselves survive a rotation,
    // so if the flag that shows the dialog did not, rotating with a picker open would
    // throw away a half-made choice.
    var picking by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val shown = value.format(EDITOR_TIME_FORMAT)

    ValueField(
        label = label,
        value = shown,
        isError = isError,
        onClick = { picking = true },
        modifier = modifier,
    )

    if (picking) {
        val pickerState = rememberTimePickerState(
            initialHour = value.hour,
            initialMinute = value.minute,
            is24Hour = is24Hour,
        )
        TimePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onValueChange(LocalTime.of(pickerState.hour, pickerState.minute))
                        picking = false
                    },
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text("Cancel") }
            },
            title = { Text(label) },
        ) {
            TimePicker(state = pickerState)
        }
    }
}

/** A tappable date, backed by the Material date picker. Same reasoning as [TimeField]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    value: LocalDate,
    onValueChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Saveable, not merely remembered: the picker states themselves survive a rotation,
    // so if the flag that shows the dialog did not, rotating with a picker open would
    // throw away a half-made choice.
    var picking by rememberSaveable { mutableStateOf(false) }

    ValueField(
        label = label,
        value = value.format(EDITOR_DATE_FORMAT),
        isError = false,
        onClick = { picking = true },
        modifier = modifier,
    )

    if (picking) {
        // The picker speaks epoch millis at UTC midnight, which is exactly what a
        // LocalDate's epoch-day maps to. Going through the day count rather than a
        // time zone keeps the round trip lossless.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = value.toEpochDay() * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onValueChange(
                                LocalDate.ofEpochDay(Math.floorDiv(millis, MILLIS_PER_DAY)),
                            )
                        }
                        picking = false
                    },
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** The shared shell for the read-only date and time fields. */
@Composable
private fun ValueField(
    label: String,
    value: String,
    isError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics {
                contentDescription = "$label, currently $value. Opens a picker."
                role = Role.Button
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
    }
}

/**
 * A whole-minutes box.
 *
 * The keyboard is numeric and the field is never trusted: [ActivityDraft.validate] parses
 * the string it produces, so pasted text, an empty box, or a number far outside the
 * model's range all become a message rather than an exception.
 */
@Composable
private fun MinutesField(
    label: String,
    value: String,
    errorText: String?,
    helper: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        suffix = { Text("min") },
        isError = errorText != null,
        supportingText = { Text(errorText ?: helper) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "$label in minutes"
                if (errorText != null) stateDescription = "Invalid: $errorText"
            },
    )
}

/** Two mutually exclusive options. Two segments fit at any text size; four do not. */
@Composable
private fun TwoWayChoice(
    label: String,
    firstLabel: String,
    secondLabel: String,
    firstSelected: Boolean,
    onSelectFirst: () -> Unit,
    onSelectSecond: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            // SegmentedButton's Material default active state also reads secondaryContainer
            // — same amber-default fix as the FilterChips above.
            val segmentColors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            SegmentedButton(
                selected = firstSelected,
                onClick = onSelectFirst,
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = segmentColors,
                modifier = Modifier.semantics {
                    stateDescription = if (firstSelected) "Selected" else "Not selected"
                },
            ) {
                Text(firstLabel)
            }
            SegmentedButton(
                selected = !firstSelected,
                onClick = onSelectSecond,
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = segmentColors,
                modifier = Modifier.semantics {
                    stateDescription = if (firstSelected) "Not selected" else "Selected"
                },
            ) {
                Text(secondLabel)
            }
        }
    }
}

/** One option in a radio group, with the explanation that makes it choosable. */
@Composable
private fun ChoiceRow(
    title: String,
    body: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected = selected,
            // The row above owns the click and the semantics; a second focusable node
            // here would make a screen reader announce the option twice.
            onClick = null,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onLabel: String = "On",
    offLabel: String = "Off",
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = if (checked) onLabel else offLabel
            },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Emoji
// ─────────────────────────────────────────────────────────────────────────────

/**
 * One emoji, with the word a screen reader will read for it.
 *
 * The name is not decoration. An emoji glyph announced on its own is either silence or a
 * Unicode name nobody recognises, so every option here carries a plain word — which also
 * makes the grid searchable by eye rather than only by pattern-matching pictures.
 */
private data class EmojiChoice(val glyph: String, val name: String)

/**
 * A small curated set rather than the system emoji keyboard.
 *
 * A full picker means either a dependency or a text field that invites arbitrary input,
 * and both cost more than they are worth here: the mark exists to make a row recognisable
 * at a glance, and forty well-chosen options cover essentially every routine anyone
 * actually writes.
 */
private val EMOJI_CHOICES: List<EmojiChoice> = listOf(
    EmojiChoice("💧", "Water"),
    EmojiChoice("☕", "Coffee"),
    EmojiChoice("🍵", "Tea"),
    EmojiChoice("🍎", "Fruit"),
    EmojiChoice("🥗", "Salad"),
    EmojiChoice("🍳", "Breakfast"),
    EmojiChoice("🍽️", "Meal"),
    EmojiChoice("💊", "Medication"),
    EmojiChoice("🩺", "Health check"),
    EmojiChoice("🧘", "Meditate"),
    EmojiChoice("🌬️", "Breathe"),
    EmojiChoice("😴", "Sleep"),
    EmojiChoice("🛏️", "Bed"),
    EmojiChoice("🌙", "Night"),
    EmojiChoice("☀️", "Morning"),
    EmojiChoice("🌅", "Sunrise"),
    EmojiChoice("🏃", "Run"),
    EmojiChoice("🚶", "Walk"),
    EmojiChoice("🚴", "Cycle"),
    EmojiChoice("🏋️", "Workout"),
    EmojiChoice("🤸", "Stretch"),
    EmojiChoice("🏊", "Swim"),
    EmojiChoice("⚽", "Sport"),
    EmojiChoice("📚", "Read"),
    EmojiChoice("✍️", "Write"),
    EmojiChoice("📝", "Notes"),
    EmojiChoice("💻", "Work"),
    EmojiChoice("📧", "Email"),
    EmojiChoice("📞", "Call"),
    EmojiChoice("📅", "Calendar"),
    EmojiChoice("✅", "Done"),
    EmojiChoice("🎯", "Focus"),
    EmojiChoice("⏰", "Alarm"),
    EmojiChoice("🧹", "Tidy"),
    EmojiChoice("🧺", "Laundry"),
    EmojiChoice("🛒", "Shopping"),
    EmojiChoice("🐕", "Pet"),
    EmojiChoice("🌱", "Plants"),
    EmojiChoice("🎸", "Practice"),
    EmojiChoice("🎨", "Create"),
    EmojiChoice("💰", "Money"),
    EmojiChoice("🧠", "Learn"),
    EmojiChoice("❤️", "Loved ones"),
    EmojiChoice("🎉", "Celebrate"),
)

/**
 * The mark shown beside the name.
 *
 * A button rather than an inline grid: forty options inline would dominate a form whose
 * actual subject is when something happens, and the mark is genuinely optional.
 */
@Composable
private fun EmojiField(
    emoji: String?,
    onEmojiChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Saveable, not merely remembered: the picker states themselves survive a rotation,
    // so if the flag that shows the dialog did not, rotating with a picker open would
    // throw away a half-made choice.
    var picking by rememberSaveable { mutableStateOf(false) }
    val name = remember(emoji) { EMOJI_CHOICES.firstOrNull { it.glyph == emoji }?.name }

    Surface(
        onClick = { picking = true },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .size(56.dp)
            .semantics {
                contentDescription = "Emoji"
                stateDescription = name ?: emoji ?: "None chosen"
                role = Role.Button
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (emoji == null) {
                Text(
                    text = "＋",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(text = emoji, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }

    if (picking) {
        EmojiPickerDialog(
            selected = emoji,
            onPick = {
                onEmojiChange(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmojiPickerDialog(
    selected: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a mark") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Shown instead of the category icon. Optional.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EMOJI_CHOICES.forEach { choice ->
                        val isSelected = choice.glyph == selected
                        Surface(
                            onClick = { onPick(choice.glyph) },
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = choice.name
                                    stateDescription =
                                        if (isSelected) "Selected" else "Not selected"
                                    role = Role.Button
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = choice.glyph,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(null) }) { Text("Use category icon") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Copy
// ─────────────────────────────────────────────────────────────────────────────

private fun kindExplanation(kind: ActivityKind): String = when (kind) {
    ActivityKind.ROUTINE ->
        "A habit that repeats. Builds streaks, and stays on Today once you've done it."
    ActivityKind.TASK ->
        "A one-off thing to do. Drops off the list once it's done, and may have no date yet."
    ActivityKind.REMINDER ->
        "A nudge at a time. Nothing to tick off, and it never affects your streak."
}

private fun scheduleTypeLabel(type: ScheduleType?): String = when (type) {
    null -> "No date"
    ScheduleType.FIXED -> "Set time"
    ScheduleType.ONCE -> "One-off"
    ScheduleType.ANCHOR -> "Anchored"
    ScheduleType.INTERVAL -> "Repeating"
    ScheduleType.RANGE -> "Block"
}

private fun scheduleTypeExplanation(type: ScheduleType?): String = when (type) {
    null -> "No time attached. It waits in your list until you give it one."
    ScheduleType.FIXED -> "The same clock time on every day it runs."
    ScheduleType.ONCE -> "A single moment on a specific date. Days of the week don't apply."
    ScheduleType.ANCHOR ->
        "Moves with your wake or bed time, so a late start moves this with it."
    ScheduleType.INTERVAL -> "A nudge every so often, inside a window you choose."
    ScheduleType.RANGE -> "A block of time. You're reminded when it starts."
}

private fun priorityLabel(priority: Priority): String = when (priority) {
    Priority.URGENT -> "Urgent"
    Priority.NORMAL -> "Normal"
    Priority.GENTLE -> "Gentle"
}

private fun priorityExplanation(priority: Priority): String = when (priority) {
    Priority.URGENT -> "Pops up and may escalate. For things that genuinely can't slide."
    Priority.NORMAL -> "Pops up once, then waits in the notification shade."
    Priority.GENTLE -> "Never pops up. Waits quietly until you look."
}

private fun quietPolicyLabel(policy: QuietPolicy): String = when (policy) {
    QuietPolicy.SUPPRESS -> "Skip it"
    QuietPolicy.DEFER -> "Hold it until quiet hours end"
    QuietPolicy.SILENCE -> "Deliver it silently"
    QuietPolicy.IGNORE_QUIET_HOURS -> "Always let it through"
}

private fun quietPolicyExplanation(policy: QuietPolicy): String = when (policy) {
    QuietPolicy.SUPPRESS -> "Nothing arrives, and your history records why it was silent."
    QuietPolicy.DEFER -> "Arrives just after quiet hours, grouped with anything else waiting."
    QuietPolicy.SILENCE -> "Arrives on time, with no sound and no vibration."
    QuietPolicy.IGNORE_QUIET_HOURS -> "Reminds you as normal. Meant for things like medication."
}
