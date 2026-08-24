package com.knapsec.rhythm

import android.content.Context
import com.knapsec.rhythm.alarm.AlarmScheduler
import com.knapsec.rhythm.alarm.ScheduleSyncer
import com.knapsec.rhythm.alarm.SnoozeScheduler
import com.knapsec.rhythm.alarm.Watchdog
import com.knapsec.rhythm.core.schedule.GamificationEngine
import com.knapsec.rhythm.core.schedule.OccurrenceGenerator
import com.knapsec.rhythm.core.schedule.QuietHoursPolicy
import com.knapsec.rhythm.core.schedule.StreakCalculator
import com.knapsec.rhythm.data.RhythmData
import com.knapsec.rhythm.data.backup.BackupManager
import com.knapsec.rhythm.notification.Notifier
import com.knapsec.rhythm.reliability.ReliabilityChecker
import com.knapsec.rhythm.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Clock
import java.time.Instant

/**
 * Dependency wiring, by hand.
 *
 * Hilt would be the conventional choice, but Room already brings the KSP annotation
 * processor and stacking a second processor whose version must track Kotlin exactly is a
 * well-known way to lose an afternoon to a build error that says nothing useful. This
 * file does the same job in a form anyone can read, and swapping to Hilt later is
 * mechanical if the graph ever outgrows it.
 *
 * Everything is lazy, because broadcast receivers construct this on a cold start while
 * the device is waking from Doze — building a Room database and a notification stack
 * that a given receiver will not touch is wasted time in a budget measured in seconds.
 *
 * The [Clock] is injected rather than read from the system, so the whole graph can be
 * driven from a fixed clock in tests. Nothing below this class calls `Instant.now()`.
 */
class AppContainer(
    private val context: Context,
    val clock: Clock = Clock.systemDefaultZone(),
) {

    // Room is an `implementation` dependency of :data, so RoomDatabase is not on this
    // module's compile classpath at all. Persistence is reachable only through these
    // repositories — the boundary is enforced by the compiler, not by convention.
    private val data by lazy { RhythmData(context) }

    val activities get() = data.activities
    val occurrences get() = data.occurrences
    val gamification get() = data.gamification
    val alarms get() = data.alarms
    val reliability get() = data.reliability
    val settings get() = data.settings

    val generator by lazy { OccurrenceGenerator(clock) }
    val quietHours by lazy { QuietHoursPolicy(clock) }
    val streaks by lazy { StreakCalculator(clock) }
    val gamificationEngine by lazy { GamificationEngine(clock) }

    val notifier by lazy { Notifier(context) }
    val alarmScheduler by lazy { AlarmScheduler(context) }
    val watchdog by lazy { Watchdog(context) }
    val reliabilityChecker by lazy { ReliabilityChecker(context) }
    val widgetUpdater by lazy { WidgetUpdater(context) }

    val snoozes by lazy {
        SnoozeScheduler(clock, alarms, occurrences, settings, alarmScheduler, notifier)
    }

    val syncer by lazy {
        ScheduleSyncer(
            clock = clock,
            activities = activities,
            occurrences = occurrences,
            settingsRepo = settings,
            alarms = alarms,
            reliability = reliability,
            scheduler = alarmScheduler,
            notifier = notifier,
            generator = generator,
            quietHours = quietHours,
            forceStopChecker = reliabilityChecker,
            widgetUpdater = widgetUpdater,
        )
    }

    /**
     * When the Reliability screen's "send a test reminder" is due to fire, or null when
     * none is pending.
     *
     * Held here rather than as `remember` state in the composable: the scheduled send
     * itself already runs on [RhythmApp]'s application-wide scope so it survives leaving
     * the screen, but a `remember`-scoped countdown does not — navigating away and back,
     * or a plain rotation, used to reset the button to "enabled" while the first test was
     * still in flight, letting a second tap schedule a duplicate. Reading this instead of
     * owning a local countdown means the button's state always reflects whether a send is
     * actually pending, not just whether this particular composition has seen one.
     */
    val pendingTestReminderAt = MutableStateFlow<Instant?>(null)

    val backupManager by lazy {
        BackupManager(
            activities = activities,
            occurrences = occurrences,
            gamification = gamification,
            settings = settings,
            clock = clock,
        )
    }
}
