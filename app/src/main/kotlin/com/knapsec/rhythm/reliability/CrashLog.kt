package com.knapsec.rhythm.reliability

import android.content.Context
import android.os.Process
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A bounded, on-disk record of uncaught exceptions — the other half of W10's diagnosability
 * gap the reliability log alone didn't close. Rhythm has no crash reporting by design (no
 * `INTERNET` permission, ever), so without this, "the app crashed" was exactly as
 * unfalsifiable as "the reminder didn't fire" used to be: nothing recorded that it happened
 * at all. Read by [buildReliabilityReport] so it can be attached to a bug report; never
 * transmitted by the app itself.
 *
 * Written synchronously, from inside the uncaught-exception handler, in the last moments
 * before the process dies — so this deliberately uses plain [java.io] rather than Room or
 * DataStore (both need a coroutine and a running dispatcher, neither of which is a safe bet
 * this late) and wraps every step in its own `runCatching`, because a failure while trying
 * to *record* a crash must never be what prevents the real crash handler from running.
 */
object CrashLog {

    private const val FILE_NAME = "crash_log.txt"
    const val MAX_ENTRIES = 10
    private const val ENTRY_SEPARATOR = "\n----\n"
    private val TIMESTAMP_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { record(appContext, thread, throwable) }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    /** The recorded crashes, most recent first, or a plain statement that there are none. */
    fun recentEntries(context: Context): String {
        val file = logFile(context)
        if (!file.exists()) return "(no crashes recorded)"
        val content = runCatching { file.readText() }.getOrNull()
        return content?.takeIf { it.isNotBlank() } ?: "(no crashes recorded)"
    }

    private fun record(context: Context, thread: Thread, throwable: Throwable) {
        val file = logFile(context)
        val existing = if (file.exists()) file.readText() else ""
        // Instant.now(), not an injected Clock: whatever crashed may have been AppContainer
        // itself, or happened before it finished constructing, so this deliberately has no
        // dependency on it — the whole point of a crash handler is to still work when
        // everything else in the app is in an unknown state.
        val entry = "${TIMESTAMP_FORMAT.format(Instant.now())} on thread '${thread.name}'\n" +
            throwable.stackTraceToString()
        val entries = (listOf(entry) + existing.split(ENTRY_SEPARATOR).filter { it.isNotBlank() })
            .take(MAX_ENTRIES)
        file.writeText(entries.joinToString(ENTRY_SEPARATOR))
    }

    private fun logFile(context: Context): File = File(context.filesDir, FILE_NAME)
}
