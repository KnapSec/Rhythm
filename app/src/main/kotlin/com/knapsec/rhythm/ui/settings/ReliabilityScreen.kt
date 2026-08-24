package com.knapsec.rhythm.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.R
import com.knapsec.rhythm.RhythmApp
import com.knapsec.rhythm.core.model.ActivityKind
import com.knapsec.rhythm.core.model.Occurrence
import com.knapsec.rhythm.core.model.Priority
import com.knapsec.rhythm.core.model.ActivityCategory
import com.knapsec.rhythm.core.model.ScheduleType
import com.knapsec.rhythm.reliability.CheckStatus
import com.knapsec.rhythm.reliability.DeviceGuidance
import com.knapsec.rhythm.reliability.GuidanceStep
import com.knapsec.rhythm.reliability.ReliabilityCheck
import com.knapsec.rhythm.reliability.ReliabilityChecker
import com.knapsec.rhythm.reliability.buildReliabilityReport
import com.knapsec.rhythm.ui.components.SectionHeader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Long enough to lock the phone and put it down, short enough that nobody wanders off. */
private const val TEST_DELAY_SECONDS = 60

/** Tint strength for a status disc — matches the category-mark discs used elsewhere. */
private const val STATUS_DISC_ALPHA = 0.14f

/**
 * The screen that answers "why didn't my reminder arrive?".
 *
 * Two halves, and the split is the point. The top half only ever states things Android
 * actually lets us verify — permission granted or not, exact alarms allowed or not — and
 * every problem it names comes with a button to the exact settings page that fixes it.
 * The bottom half is manufacturer guidance, which cannot be detected through any public
 * API and is therefore presented as instructions rather than as findings.
 */
@Composable
fun ReliabilityScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val checker = container.reliabilityChecker
    val guidance = remember { DeviceGuidance.forThisDevice() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var checks by remember { mutableStateOf(emptyList<ReliabilityCheck>()) }

    // Re-run on every resume, not just on first composition. The whole flow here is
    // "read a problem, leave for a settings screen, come back" — and a result that still
    // says "Problem" after the user has just fixed it is worse than showing nothing,
    // because it teaches them the screen is lying.
    LifecycleResumeEffect(Unit) {
        checks = checker.runAll()
        onPauseOrDispose { }
    }

    val exportReport = rememberReportExporter(container, scope, snackbarHostState) { checks }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            ReliabilityHeader()

            ChecksSection(
                checks = checks,
                onFix = { intent -> launchFix(context, checker, intent) },
                onRecheck = { checks = checker.runAll() },
            )

            GuidanceSection(guidance = guidance, onOpenReference = { openUrl(context, it) })

            TestReminderSection(container = container)

            ExportReportSection(onExport = exportReport)

            Spacer(Modifier.height(32.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

@Composable
private fun ReliabilityHeader() {
    Text(
        text = "Reliability",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 16.dp),
    )
    Text(
        text = "Android is allowed to stop waking apps it thinks you have forgotten about. " +
            "This is everything on this phone that decides whether a reminder reaches you.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun ChecksSection(checks: List<ReliabilityCheck>, onFix: (Intent) -> Unit, onRecheck: () -> Unit) {
    SectionHeader("Checks on this phone")
    for (check in checks) {
        CheckCard(check = check, onFix = onFix)
    }

    TextButton(
        onClick = onRecheck,
        modifier = Modifier
            .padding(bottom = 12.dp)
            .semantics { contentDescription = "Run the checks again" },
    ) {
        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text("Check again")
    }
}

/**
 * Opens the SAF picker and writes the report once a destination is chosen.
 *
 * The stream must close inside the same coroutine that writes to it — closing it at the
 * launcher callback site would race the write, exactly the "Stream Closed" bug backup
 * export hit first (see `BackupSection`'s own note in `SettingsScreen.kt`). `checks` is
 * read via a lambda rather than captured by value, so the export always uses whatever the
 * checks list is at the moment the user actually taps the button, not whatever it was
 * when this composable last ran.
 */
@Composable
private fun rememberReportExporter(
    container: AppContainer,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    checks: () -> List<ReliabilityCheck>,
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val destination = uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = runCatching {
                context.contentResolver.openOutputStream(destination)?.use { stream ->
                    val report = buildReliabilityReport(context, container, checks())
                    stream.write(report.toByteArray())
                } ?: error("Could not open the chosen file")
            }
            snackbarHostState.showSnackbar(
                outcome.fold(
                    onSuccess = { "Saved reliability report" },
                    onFailure = { "Export failed: ${it.message}" },
                ),
            )
        }
    }
    return { launcher.launch(reliabilityReportFileName(container.clock)) }
}

/**
 * "It didn't fire" is unfalsifiable without something to attach to a bug report — Rhythm
 * has no crash reporting or analytics by design, so this delivery log is the only record
 * of what actually happened. Exported by hand, never transmitted by the app itself.
 */
@Composable
private fun ExportReportSection(onExport: () -> Unit) {
    SectionHeader("Diagnostics")
    ReliabilityCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Export a reliability report",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "The checks above, plus the recent history of what actually fired, " +
                    "was late, or was missed. Useful to attach when reporting a reminder " +
                    "that didn't arrive. Saved to a file you choose — Rhythm never sends " +
                    "this anywhere itself.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Export reliability report" },
            ) {
                Text("Export report")
            }
        }
    }
}

private val REPORT_FILE_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

private fun reliabilityReportFileName(clock: Clock): String =
    "rhythm-reliability-${REPORT_FILE_DATE_FORMAT.format(LocalDate.now(clock))}.txt"

// ── Checks ──────────────────────────────────────────────────────────────────────

@Composable
private fun CheckCard(check: ReliabilityCheck, onFix: (Intent) -> Unit) {
    val visual = statusVisual(check.status)

    ReliabilityCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusDisc(visual)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = check.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(label = visual.label, color = visual.color)
                }
                Text(
                    text = check.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                check.fixIntent?.let { intent ->
                    val label = check.fixLabel ?: "Open settings"
                    FilledTonalButton(
                        onClick = { onFix(intent) },
                        // Same amber-default fix as elsewhere: FilledTonalButton's
                        // Material default reads secondaryContainer, which this theme
                        // reserves for streaks.
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "$label, for ${check.title}" },
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }
}

/**
 * A tinted disc, not a bare icon — the same mark every category icon in the app sits in,
 * so "system health" reads in the same visual language as "habit health" (DESIGN.md §8)
 * rather than as a different, plainer screen. The icon is still the redundant, non-colour
 * carrier of status; the text label beside it is the third. Someone in greyscale, or
 * colour blind, or reading this in bright sun, still gets the answer.
 */
@Composable
private fun StatusDisc(visual: StatusVisual) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(visual.color.copy(alpha = STATUS_DISC_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = visual.color,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * The status word, in a soft outline rather than a solid block of colour.
 *
 * It carries a `contentDescription` of its own so TalkBack says "Status: Problem" rather
 * than reading a bare adjective that could belong to anything on the card.
 */
@Composable
private fun StatusPill(label: String, color: Color) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = color.copy(alpha = 0.10f),
        modifier = Modifier.semantics { contentDescription = "Status: $label" },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private data class StatusVisual(val icon: ImageVector, val label: String, val color: Color)

/**
 * Status never travels on colour alone — each one pairs a distinctly-shaped icon with a
 * word. The colours are also not a traffic light: amber belongs to streaks and rewards
 * in this app, so a warning is deliberately neutral rather than yellow.
 */
@Composable
private fun statusVisual(status: CheckStatus): StatusVisual = when (status) {
    CheckStatus.OK -> StatusVisual(
        icon = Icons.Rounded.CheckCircle,
        label = "OK",
        color = MaterialTheme.colorScheme.primary,
    )

    CheckStatus.WARNING -> StatusVisual(
        icon = Icons.Rounded.Warning,
        label = "Check this",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    CheckStatus.PROBLEM -> StatusVisual(
        icon = Icons.Rounded.Error,
        label = "Problem",
        color = MaterialTheme.colorScheme.error,
    )

    CheckStatus.UNKNOWN -> StatusVisual(
        icon = Icons.Rounded.Info,
        label = "Unknown",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ── Manufacturer guidance ───────────────────────────────────────────────────────

@Composable
private fun GuidanceSection(guidance: DeviceGuidance, onOpenReference: (String) -> Unit) {
    SectionHeader("On your ${guidance.vendorName}")
    ReliabilityCard {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Text(
                text = guidance.vendorName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
            Text(
                text = "None of these can be detected from inside an app, so they are " +
                    "instructions rather than checks. Only the ones for your make of phone " +
                    "are shown.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            )

            for (step in guidance.steps) {
                GuidanceRow(step)
            }

            OutlinedButton(
                onClick = { onOpenReference(guidance.referenceUrl) },
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription =
                            "Open the dontkillmyapp guide for ${guidance.vendorName} in your browser"
                    },
            ) {
                Text("Open dontkillmyapp.com")
            }
            Text(
                text = "Opens in your browser. Rhythm holds no internet permission of its " +
                    "own — handing a link to another app does not need one.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            )
        }
    }
}

/**
 * One manufacturer instruction.
 *
 * A critical step is marked with an icon and the word "Important" as well as the accent
 * colour, for the same reason the checks are: a user who cannot see the colour still has
 * to be able to tell which two steps actually matter.
 */
@Composable
private fun GuidanceRow(step: GuidanceStep) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .clearAndSetSemantics { },
        ) {
            if (step.critical) {
                Icon(
                    imageVector = Icons.Rounded.PriorityHigh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (step.critical) {
                    StatusPill(
                        label = "Important",
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = step.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

// ── Test reminder ───────────────────────────────────────────────────────────────

/**
 * Proves the delivery half of the pipeline, and says so.
 *
 * This posts a real notification through the real channel — same tone, same importance,
 * same Do Not Disturb rules — from the application scope after a minute, so it survives
 * leaving this screen and locking the phone.
 *
 * It deliberately does NOT arm an alarm. An alarm would need an Occurrence row to exist
 * for the receiver to find, and occurrence rows are the same rows the Today timeline and
 * the streak tallies read — a fake one would put a phantom entry on today's list and
 * count against a perfect day. Corrupting the user's history to test a notification is a
 * bad trade. The checks above are what cover the wake-from-idle half.
 */
@Composable
private fun TestReminderSection(container: AppContainer) {
    val context = LocalContext.current
    val fireAt by container.pendingTestReminderAt.collectAsStateWithLifecycle()

    // Re-derives the countdown from the fire time itself (via a clock tick), rather than
    // owning it as an isolated local counter — see `AppContainer.pendingTestReminderAt`'s
    // doc for why that used to allow a duplicate send.
    var secondsLeft by remember { mutableIntStateOf(0) }
    LaunchedEffect(fireAt) {
        val at = fireAt
        while (at != null) {
            val remaining = Duration.between(container.clock.instant(), at).seconds
            if (remaining <= 0) break
            secondsLeft = remaining.toInt()
            delay(1_000)
        }
        secondsLeft = 0
    }

    val running = fireAt != null

    SectionHeader("Try it")
    ReliabilityCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Send a test reminder",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "One real reminder, in $TEST_DELAY_SECONDS seconds, through exactly " +
                    "the same channel and tone your routines use. Lock your screen and put " +
                    "the phone down — a notification you are already staring at proves " +
                    "almost nothing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Button(
                onClick = { sendTestReminder(context, container) },
                enabled = !running,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = if (running) {
                            "Test reminder on its way, $secondsLeft seconds left"
                        } else {
                            "Send a test reminder in $TEST_DELAY_SECONDS seconds"
                        }
                    },
            ) {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    if (running) {
                        "On its way — $secondsLeft s"
                    } else {
                        "Send one in $TEST_DELAY_SECONDS seconds"
                    },
                )
            }
            Text(
                text = "This tests delivery: the channel, the sound, Do Not Disturb, your " +
                    "volume. It does not test whether Android will still wake Rhythm a week " +
                    "from now — that is what the checks above are for.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/**
 * The occurrence here is built in memory and never written to the database, on purpose —
 * see the note on [TestReminderSection]. Its key is prefixed so that the Done and Snooze
 * buttons, which look it up by key, simply find nothing and do nothing.
 */
private fun sendTestReminder(context: Context, container: AppContainer) {
    val app = context.applicationContext as? RhythmApp ?: return
    container.pendingTestReminderAt.value = container.clock.instant().plusSeconds(TEST_DELAY_SECONDS.toLong())
    app.appScope.launch {
        delay(TEST_DELAY_SECONDS * 1_000L)
        val now = container.clock.instant()
        container.notifier.notify(
            occurrence = Occurrence(
                key = "test|${now.toEpochMilli()}",
                activityId = -1L,
                title = context.getString(R.string.test_reminder_title),
                description = context.getString(R.string.test_reminder_body),
                type = ScheduleType.FIXED,
                // A test is a nudge, not an achievement. Tagging it REMINDER keeps it out
                // of anything that counts, and means it will lose its "Done" button for
                // free the day the notifier starts honouring `isCompletable` — a button
                // that would mark nothing, since this occurrence is never persisted.
                kind = ActivityKind.REMINDER,
                category = ActivityCategory.GENERAL,
                // NORMAL rather than URGENT: URGENT would also vibrate regardless of the
                // user's choice, which would make the test lie about their settings.
                priority = Priority.NORMAL,
                dueAt = now,
                localDateTime = LocalDateTime.now(container.clock),
            ),
            settings = container.settings.current(),
        )
        container.pendingTestReminderAt.value = null
    }
}

// ── Shared bits ─────────────────────────────────────────────────────────────────

@Composable
private fun ReliabilityCard(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        content()
    }
}

/**
 * Every fix button goes through `resolvable` first.
 *
 * Do Not Disturb's settings screen is not public SDK, and the exact-alarm one is
 * version-gated, so a fix button that is pressed on the wrong device must land somewhere
 * useful rather than throw ActivityNotFoundException at a user who is already trying to
 * repair something. `runCatching` is the second net, for the case where the resolved
 * intent still fails.
 */
private fun launchFix(context: Context, checker: ReliabilityChecker, intent: Intent) {
    runCatching { context.startActivity(checker.resolvable(intent)) }
        .onFailure { runCatching { context.startActivity(checker.appDetailsIntent()) } }
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
}
