package com.knapsec.rhythm

import android.app.Application
import com.knapsec.rhythm.alarm.SyncReason
import com.knapsec.rhythm.data.seed.ActivityTemplates
import com.knapsec.rhythm.reliability.CrashLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RhythmApp : Application() {

    /**
     * Application-scoped coroutine scope.
     *
     * Broadcast receivers (alarm fired, "Done", "Snooze") must finish their database work
     * after `onReceive` returns. A receiver-local scope would be cancelled when the
     * receiver instance is collected — frequently before the write completes — and
     * `GlobalScope` has no supervisor, so one failure would take unrelated work with it.
     */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)

        appScope.launch {
            seedOnFirstRun()

            // Re-enqueued on every launch as well as on boot, so the safety net survives
            // WorkManager's own database being cleared. KEEP means this is a no-op when
            // the work is already scheduled.
            container.watchdog.ensureScheduled()

            // The app being opened is itself a repair trigger: it costs nothing, and it
            // covers the one case no broadcast can — the user launching Rhythm after a
            // force-stop, which is the only way back from that state.
            container.syncer.sync(SyncReason.APP_FOREGROUND)
        }
    }

    /**
     * A brand-new install gets three routines, not twelve.
     *
     * A first day filled with reminders teaches the user to swipe notifications away
     * without reading them, which is the one habit this app must not build.
     */
    private suspend fun seedOnFirstRun() {
        if (!container.activities.isEmpty()) return
        val now = container.clock.millis()
        ActivityTemplates.STARTER.forEachIndexed { index, template ->
            container.activities.create(template.toActivity(now + index))
        }
    }
}
