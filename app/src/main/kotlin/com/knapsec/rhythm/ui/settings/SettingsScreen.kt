package com.knapsec.rhythm.ui.settings

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.core.model.AppSettings
import com.knapsec.rhythm.core.model.QuietHours
import com.knapsec.rhythm.core.model.SoundTone
import com.knapsec.rhythm.ui.components.SectionHeader
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Which time picker is currently open, if any. */
private enum class TimeField { WAKE, SLEEP, QUIET_START, QUIET_END }

/** Snooze is stepped in fives — one-minute granularity is precision nobody wants. */
private const val SNOOZE_STEP = 5

/**
 * Settings.
 *
 * Every section is a soft card on the warm canvas, with one accent colour throughout.
 * Nothing here is styled with `colorScheme.secondary`: amber is reserved for streaks and
 * rewards, and an ordinary switch borrowing it would spend the currency that makes a
 * streak feel earned.
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenReliability: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings

    val formatter = rememberTimeFormatter()
    var editing by remember { mutableStateOf<TimeField?>(null) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        // Opening the stream here is a quick OS call; closing it is `exportBackup`'s job,
        // once its own coroutine has actually finished writing to it.
        uri?.let { destination -> context.contentResolver.openOutputStream(destination) }
            ?.let(viewModel::exportBackup)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { source -> context.contentResolver.openInputStream(source) }
            ?.let(viewModel::importBackup)
    }
    val soundPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = IntentCompat.getParcelableExtra(
            result.data ?: return@rememberLauncherForActivityResult,
            RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
            Uri::class.java,
        ) ?: return@rememberLauncherForActivityResult
        // Persisted so the name still resolves next launch — RingtoneManager's own
        // title lookup, not a filename we'd have to parse out of the Uri ourselves.
        val name = RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Custom sound"
        viewModel.setCustomSound(uri.toString(), name)
    }

    LaunchedEffect(state.backupOutcome) {
        val outcome = state.backupOutcome
        if (outcome != null) {
            snackbarHostState.showSnackbar(outcome.toMessage())
            viewModel.clearBackupOutcome()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )

            YourDaySection(settings, formatter) { editing = it }
            QuietHoursSection(settings, formatter, viewModel) { editing = it }
            SoundSection(
                settings = settings,
                viewModel = viewModel,
                onPickCustomSound = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        // TYPE_ALL, not TYPE_NOTIFICATION — Kunal asked for ringtones to be
                        // pickable too, not just the notification-sound category.
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(
                            RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        )
                        val existing = settings.customSoundUri?.let(Uri::parse)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
                    }
                    soundPickerLauncher.launch(intent)
                },
            )
            RemindersSection(settings, viewModel)
            ReliabilitySection(onOpenReliability)
            BackupSection(
                onExport = { exportLauncher.launch(backupFileName(container.clock)) },
                onImport = { importLauncher.launch(arrayOf("application/json")) },
            )
            UpdateSection()
            AboutSection()

            Spacer(Modifier.height(32.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }

    editing?.let { field ->
        val title: String
        val initial: LocalTime
        val onPicked: (LocalTime) -> Unit
        when (field) {
            TimeField.WAKE -> {
                title = "Wake time"
                initial = settings.wakeTime
                onPicked = viewModel::setWakeTime
            }

            TimeField.SLEEP -> {
                title = "Sleep time"
                initial = settings.sleepTime
                onPicked = viewModel::setSleepTime
            }

            TimeField.QUIET_START -> {
                title = "Quiet hours start"
                initial = settings.quietHours.start
                onPicked = viewModel::setQuietStart
            }

            TimeField.QUIET_END -> {
                title = "Quiet hours end"
                initial = settings.quietHours.end
                onPicked = viewModel::setQuietEnd
            }
        }
        RhythmTimePickerDialog(
            title = title,
            initial = initial,
            onDismiss = { editing = null },
            onConfirm = {
                onPicked(it)
                editing = null
            },
        )
    }
}

// ── Sections ────────────────────────────────────────────────────────────────────

@Composable
private fun YourDaySection(
    settings: AppSettings,
    formatter: DateTimeFormatter,
    onEdit: (TimeField) -> Unit,
) {
    SectionHeader("Your day")
    SettingsCard {
        Explainer(
            "Routines you anchor to your day hang off these two times rather than a fixed " +
                "clock time. Move your wake time and every \"after I wake\" reminder moves " +
                "with it — the same for anything set before bed.",
        )
        TimeRow(
            icon = { Icon(Icons.Rounded.WbSunny, contentDescription = null) },
            label = "Wake time",
            value = settings.wakeTime.format(formatter),
            onClick = { onEdit(TimeField.WAKE) },
        )
        RowDivider()
        TimeRow(
            icon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
            label = "Sleep time",
            value = settings.sleepTime.format(formatter),
            onClick = { onEdit(TimeField.SLEEP) },
        )
    }
}

@Composable
private fun QuietHoursSection(
    settings: AppSettings,
    formatter: DateTimeFormatter,
    viewModel: SettingsViewModel,
    onEdit: (TimeField) -> Unit,
) {
    val quiet = settings.quietHours

    SectionHeader("Quiet hours")
    SettingsCard {
        SwitchRow(
            label = "Hold reminders overnight",
            description = "Anything due inside the window waits, instead of lighting up your phone at 3 AM.",
            checked = quiet.enabled,
            onCheckedChange = viewModel::setQuietHoursEnabled,
        )

        AnimatedVisibility(visible = quiet.enabled) {
            Column {
                RowDivider()
                TimeRow(
                    icon = null,
                    label = "Quiet from",
                    value = quiet.start.format(formatter),
                    onClick = { onEdit(TimeField.QUIET_START) },
                )
                RowDivider()
                TimeRow(
                    icon = null,
                    label = "Quiet until",
                    value = quiet.end.format(formatter),
                    onClick = { onEdit(TimeField.QUIET_END) },
                )
            }
        }

        Explainer(quietHoursSummary(quiet, formatter))
        if (quiet.enabled) {
            Explainer(
                "Routines you have set to ignore quiet hours — medication, for example — " +
                    "still come through.",
            )
        }
    }
}

@Composable
private fun SoundSection(settings: AppSettings, viewModel: SettingsViewModel, onPickCustomSound: () -> Unit) {
    SectionHeader("Sound & vibration")
    SettingsCard {
        SwitchRow(
            label = "Sound",
            description = "Gentle routines stay silent either way — that is what makes them gentle.",
            checked = settings.soundEnabled,
            onCheckedChange = viewModel::setSoundEnabled,
        )
        RowDivider()

        Text(
            text = "Tone",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        Column(modifier = Modifier.selectableGroup()) {
            for (tone in SoundTone.entries.filter { it != SoundTone.CUSTOM }) {
                ToneRow(
                    tone = tone,
                    selected = tone == settings.soundTone,
                    onSelect = { viewModel.setSoundTone(tone) },
                )
            }
            CustomSoundRow(
                selected = settings.soundTone == SoundTone.CUSTOM,
                name = settings.customSoundName,
                onClick = onPickCustomSound,
            )
        }

        // The honest version of a well-known Android limitation. See Channels.kt: a
        // channel's sound is frozen at creation, so a new tone means a new channel.
        Explainer(
            "Android fixes a notification's sound when its channel is first created and " +
                "never lets it change afterwards. Rhythm works around that by giving each " +
                "tone its own channel, so a tone you pick here applies to reminders from " +
                "now on. Reminders already sitting in your shade keep the sound they were " +
                "created with, as does any channel you have customised yourself in " +
                "Android's own settings.",
        )

        RowDivider()
        SwitchRow(
            label = "Vibration",
            description = "Three pulses, long enough to feel. Off for gentle routines, and for " +
                "any routine you've turned Vibrate off for individually.",
            checked = settings.vibrationEnabled,
            onCheckedChange = viewModel::setVibrationEnabled,
        )
    }
}

/**
 * Unlike the bundled [ToneRow]s, tapping this always (re)opens the system sound picker —
 * there is nothing to select until the user has chosen a file or ringtone at least once.
 */
@Composable
private fun CustomSoundRow(selected: Boolean, name: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = "Custom sound. ${name ?: "Pick a ringtone or audio file from your phone."}"
                stateDescription = if (selected) "Selected" else "Not selected"
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (selected && name != null) name else "Custom sound",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (selected) "Tap to change" else "Pick any ringtone, notification sound, or upload your own",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RemindersSection(settings: AppSettings, viewModel: SettingsViewModel) {
    SectionHeader("Reminders")
    SettingsCard {
        StepperRow(
            label = "Snooze for",
            value = settings.autoSnoozeMinutes,
            unit = "minutes",
            onChange = viewModel::setAutoSnoozeMinutes,
        )
        Explainer(
            "How long the Snooze button pushes a reminder back. Anywhere from " +
                "${SettingsViewModel.SNOOZE_MIN} to ${SettingsViewModel.SNOOZE_MAX} minutes.",
        )
        RowDivider()
        SwitchRow(
            label = "Maximum reliability",
            description = if (settings.maxReliabilityMode) {
                "On — reminders use Android's alarm-clock mechanism, the one thing battery " +
                    "saving and Doze are never allowed to delay. The cost is a small alarm " +
                    "icon in your status bar while a reminder is scheduled."
            } else {
                "Off — no alarm icon in your status bar, but Android is free to hold " +
                    "reminders back while your phone is idle, sometimes by several minutes. " +
                    "Turn this on if a reminder has ever arrived late."
            },
            checked = settings.maxReliabilityMode,
            onCheckedChange = viewModel::setMaxReliabilityMode,
            icon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
        )
    }
}

@Composable
private fun ReliabilitySection(onOpenReliability: () -> Unit) {
    SectionHeader("If reminders are not arriving")
    SettingsCard {
        TimeRow(
            icon = null,
            label = "Reliability check",
            value = "Open",
            onClick = onOpenReliability,
        )
        Explainer(
            "Checks the settings on this phone that decide whether a reminder can reach " +
                "you at all, and shows the steps that apply to your make of phone.",
        )
    }
}

/**
 * The other half of the local-only promise: everything stays on the phone by design, so
 * losing the phone loses everything unless the user has their own cloud backup enabled
 * (Android Auto Backup already covers that quietly — this is the manual, explicit half).
 */
@Composable
private fun BackupSection(onExport: () -> Unit, onImport: () -> Unit) {
    SectionHeader("Backup")
    SettingsCard {
        TimeRow(icon = null, label = "Export data", value = "Save", onClick = onExport)
        RowDivider()
        TimeRow(icon = null, label = "Import data", value = "Choose file", onClick = onImport)
        Explainer(
            "Saves your routines, tasks, reminders, settings and completion history to a " +
                "file you choose. Importing merges it back in — it will not erase anything " +
                "already on this phone.",
        )
    }
}

/** "rhythm-backup-2026-08-22.json" — sortable, and unambiguous about what it is. */
private fun backupFileName(clock: java.time.Clock): String {
    val date = java.time.LocalDate.now(clock)
    return "rhythm-backup-$date.json"
}

private fun BackupOutcome.toMessage(): String = when (this) {
    is BackupOutcome.ExportSucceeded -> "Saved $activityCount routines, tasks and reminders."
    is BackupOutcome.ImportSucceeded ->
        "Restored $activityCount routines/tasks/reminders and $historyCount completed occurrences."
    is BackupOutcome.Failed -> message
}

/**
 * Deliberately does not check anything itself — that would need the network access
 * Rhythm refuses to have. It just hands off to the browser, which has its own, so the
 * manifest stays honest. See [AboutSection]'s privacy line just below this on screen.
 */
@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val version = remember(context) { appVersion(context) }

    SectionHeader("Updates")
    SettingsCard {
        InfoRow(label = "Installed version", value = version)
        RowDivider()
        TimeRow(
            icon = null,
            label = "Check for updates",
            value = "Open on GitHub",
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL))
                context.startActivity(intent)
            },
        )
        Explainer(
            "Rhythm never checks for updates on its own — that would need network access " +
                "it doesn't have. This opens the releases page in your browser instead; " +
                "compare the version shown there with the one above, and download it if " +
                "it's newer.",
        )
        Explainer(
            "Every release is signed with the same key, so installing the download over " +
                "Rhythm works exactly like updating any app — you never need to uninstall " +
                "first, and nothing you've tracked is lost.",
        )
        Explainer(
            "Android blocks installs from outside the Play Store by default, since Rhythm " +
                "isn't listed there. The first time, after tapping the downloaded file, " +
                "Android will ask to allow your browser (or Files app) to install unknown " +
                "apps — tap Settings, allow it, then go back and tap Install. That's a " +
                "one-time step per app you sideload, not specific to Rhythm.",
        )
    }
}

private const val RELEASES_URL = "https://github.com/KnapSec/Rhythm/releases/latest"

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    val version = remember(context) { appVersion(context) }

    SectionHeader("About")
    SettingsCard {
        Explainer(
            "Rhythm keeps three kinds of thing: routines you repeat, one-off tasks you " +
                "tick off once, and simple reminders that just nudge you at a time. They " +
                "share the same schedule and the same alarms — only streaks, ticking off " +
                "and what happens afterwards differ.",
        )
        RowDivider()
        InfoRow(label = "Version", value = version)
        RowDivider()
        InfoRow(label = "Licence", value = "GNU GPL v3")
        Explainer(
            "Rhythm has no internet permission at all, so no data ever leaves this phone: " +
                "no analytics, no crash reporting, no sync. That is enforced by Android " +
                "itself, not promised in a policy.",
        )
    }
}

// ── Building blocks ─────────────────────────────────────────────────────────────

/**
 * A soft, low-elevation card.
 *
 * Separation comes from the warm canvas behind it rather than a drop shadow — elevation
 * stays at zero everywhere on this screen.
 */
@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) { content() }
    }
}

/** Explanatory copy. Never a control, so it is deliberately quieter than the rows. */
@Composable
private fun Explainer(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
    )
}

/**
 * A row that opens a time picker.
 *
 * `heightIn` rather than `height`: the row must be at least a comfortable 56dp tap
 * target, and must still grow rather than clip when the user runs at 200% font size.
 */
@Composable
private fun TimeRow(
    icon: (@Composable () -> Unit)?,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Change $label", onClick = onClick)
            .semantics { contentDescription = "$label, $value" }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            // The label next to it already says which time this is; announcing the
            // pictogram as well would make TalkBack read the row twice.
            Box(modifier = Modifier.clearAndSetSemantics { }) { icon() }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** A read-only fact. Not clickable, so it carries no click semantics. */
@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A labelled switch.
 *
 * The whole row is the target, not just the switch, and `stateDescription` gives TalkBack
 * a spoken On/Off rather than leaving state to be inferred from the thumb's position.
 */
@Composable
private fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics {
                contentDescription = "$label. $description"
                stateDescription = if (checked) "On" else "Off"
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Box(modifier = Modifier.clearAndSetSemantics { }) { icon() }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        // null: the row owns the toggle, so the switch must not be a second target.
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * Minus / value / plus.
 *
 * Both buttons clamp to the range `AppSettings` enforces, so the value can never leave
 * 1..120 no matter how enthusiastically they are tapped — and the button that would take
 * it out of range simply disables instead of failing silently.
 */
@Composable
private fun StepperRow(
    label: String,
    value: Int,
    unit: String,
    onChange: (Int) -> Unit,
) {
    val min = SettingsViewModel.SNOOZE_MIN
    val max = SettingsViewModel.SNOOZE_MAX

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onChange((value - SNOOZE_STEP).coerceIn(min, max)) },
            enabled = value > min,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                Icons.Rounded.Remove,
                contentDescription = "Decrease $label",
            )
        }
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .sizeIn(minWidth = 44.dp)
                .semantics { contentDescription = "$label $value $unit" },
        )
        IconButton(
            onClick = { onChange((value + SNOOZE_STEP).coerceIn(min, max)) },
            enabled = value < max,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = "Increase $label",
            )
        }
    }
}

@Composable
private fun ToneRow(tone: SoundTone, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .semantics {
                contentDescription = "${toneLabel(tone)} tone. ${toneDescription(tone)}"
                stateDescription = if (selected) "Selected" else "Not selected"
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = toneLabel(tone),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = toneDescription(tone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The time picker, in a plain dialog rather than an `AlertDialog`.
 *
 * `AlertDialog` reserves 24dp of padding on each side of a container whose minimum width
 * is 280dp, which leaves less than the clock dial needs and clips it on small screens.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RhythmTimePickerDialog(
    title: String,
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = is24Hour,
    )

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                )
                TimePicker(state = state)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.semantics { contentDescription = "Cancel, keep $title unchanged" },
                    ) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.size(8.dp))
                    TextButton(
                        onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) },
                        modifier = Modifier.semantics { contentDescription = "Save $title" },
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

// ── Copy and formatting ─────────────────────────────────────────────────────────

/**
 * Follows the phone's 12/24-hour setting rather than guessing from the locale, because a
 * time that reads differently here than in the status bar is quietly disorienting.
 */
@Composable
private fun rememberTimeFormatter(): DateTimeFormatter {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    }
}

/**
 * Plain English for the quiet-hours window.
 *
 * The midnight-crossing case is handled first and explicitly, because it is not the edge
 * case — 22:30 to 06:30 is the default and very nearly the only configuration anyone
 * actually wants. Saying "10:30 PM to 6:30 AM" without a word about which night is meant
 * is exactly where users decide the setting is broken.
 */
private fun quietHoursSummary(quiet: QuietHours, formatter: DateTimeFormatter): String {
    if (!quiet.enabled) {
        return "Quiet hours are off, so a reminder can arrive at any hour — including the " +
            "middle of the night."
    }
    val start = quiet.start.format(formatter)
    val end = quiet.end.format(formatter)
    return when {
        quiet.start == quiet.end ->
            "Start and end are the same time, so nothing is actually held back. Move one " +
                "of them to set a window."

        quiet.crossesMidnight ->
            "$start tonight through to $end tomorrow morning. This window crosses midnight, " +
                "which is the normal way to set it up. Anything due while you are asleep is " +
                "held and arrives together at $end."

        else ->
            "$start to $end, inside the same day. Anything due in that window is held and " +
                "arrives at $end."
    }
}

// CUSTOM is never routed through ToneRow (see CustomSoundRow) — its branch here only
// exists to keep this `when` exhaustive as an expression.
private fun toneLabel(tone: SoundTone): String = when (tone) {
    SoundTone.CRYSTAL -> "Crystal"
    SoundTone.ZEN -> "Zen"
    SoundTone.ENERGETIC -> "Energetic"
    SoundTone.CLASSIC -> "Classic"
    SoundTone.CUSTOM -> "Custom sound"
}

private fun toneDescription(tone: SoundTone): String = when (tone) {
    SoundTone.CRYSTAL -> "Bright and short. The default."
    SoundTone.ZEN -> "Soft, low, easy to live with all day."
    SoundTone.ENERGETIC -> "Two quick notes, hard to ignore."
    SoundTone.CLASSIC -> "A plain notification chime."
    SoundTone.CUSTOM -> "Picked from your device."
}

/**
 * The `PackageInfoFlags` overload arrived in API 33 and Rhythm supports 26, so the older
 * call is the only one available across the whole range. Suppressed rather than
 * version-branched for a single string on an About screen.
 */
@Suppress("DEPRECATION")
private fun appVersion(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull() ?: "unknown"
