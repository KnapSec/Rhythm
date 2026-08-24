package com.knapsec.rhythm.reliability

import android.content.Context
import android.os.Build
import com.knapsec.rhythm.AppContainer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A plain-text diagnostic snapshot the user can attach to a bug report.
 *
 * "It didn't fire" — and "it crashed" — are both unfalsifiable without this: Rhythm has
 * no crash reporting or analytics by design (no `INTERNET` permission, ever), so the
 * delivery audit trail and the on-device crash log ([CrashLog]) this reads are the only
 * record of what actually happened on a given phone. Plain text, not JSON — the only
 * consumer is a human pasting it into a GitHub issue, not another program. Exported
 * manually through a Storage Access Framework picker, same as backup; never transmitted
 * by the app itself.
 */
private val TIMESTAMP_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

private const val LOG_ENTRY_LIMIT = 500

suspend fun buildReliabilityReport(
    context: Context,
    container: AppContainer,
    checks: List<ReliabilityCheck>,
): String = buildString {
    appendLine("Rhythm reliability report")
    appendLine("Generated ${TIMESTAMP_FORMAT.format(container.clock.instant())}")
    appendLine()

    appendDeviceSection(context)
    appendSettingsSection(container)
    appendChecksSection(checks)
    appendLogSection(container)
    appendCrashSection(context)
}

private fun StringBuilder.appendDeviceSection(context: Context) {
    val versionName = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "unknown"

    appendLine("== Device ==")
    appendLine("App version: $versionName")
    appendLine("Android version: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
    appendLine()
}

private suspend fun StringBuilder.appendSettingsSection(container: AppContainer) {
    val settings = container.settings.current()
    appendLine("== Settings ==")
    appendLine("Max reliability mode: ${settings.maxReliabilityMode}")
    appendLine("Wake / sleep: ${settings.wakeTime} / ${settings.sleepTime}")
    appendLine("Quiet hours: ${settings.quietHours.enabled} (${settings.quietHours.start}–${settings.quietHours.end})")
    appendLine("Sound / vibration: ${settings.soundEnabled} / ${settings.vibrationEnabled}")
    appendLine()
}

private fun StringBuilder.appendChecksSection(checks: List<ReliabilityCheck>) {
    appendLine("== Checks on this phone ==")
    if (checks.isEmpty()) {
        appendLine("(none run yet)")
    }
    for (check in checks) {
        appendLine("[${check.status}] ${check.title} — ${check.explanation}")
    }
    appendLine()
}

private suspend fun StringBuilder.appendLogSection(container: AppContainer) {
    val entries = container.reliability.recent(LOG_ENTRY_LIMIT)
    appendLine("== Delivery log (most recent $LOG_ENTRY_LIMIT) ==")
    if (entries.isEmpty()) {
        appendLine("(empty)")
        return
    }
    for (entry in entries) {
        appendLine(entry.toReportLine())
    }
}

private fun StringBuilder.appendCrashSection(context: Context) {
    appendLine("== Crashes (most recent ${CrashLog.MAX_ENTRIES}) ==")
    appendLine(CrashLog.recentEntries(context))
}

private fun com.knapsec.rhythm.data.db.ReliabilityLogEntity.toReportLine(): String = buildString {
    append(TIMESTAMP_FORMAT.format(Instant.ofEpochMilli(recordedAtEpochMillis)))
    append(" ")
    append(event)
    occurrenceKey?.let { append(" key=$it") }
    method?.let { append(" method=$it") }
    driftMillis?.let { append(" drift=${it}ms") }
    detail?.let { append(" ($it)") }
}
