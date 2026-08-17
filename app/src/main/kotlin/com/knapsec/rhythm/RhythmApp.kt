package com.knapsec.rhythm

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class RhythmApp : Application() {

    /**
     * Application-scoped coroutine scope.
     *
     * Broadcast receivers (alarm fired, "Done", "Snooze") must finish their database
     * work after `onReceive` returns. A receiver-local scope would be cancelled when
     * the receiver instance is collected, and `GlobalScope` has no supervisor, so one
     * failure would take down unrelated work. This is the correct home for that work.
     */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Dependency container, notification channels and the watchdog re-enqueue are
        // wired here in later steps.
    }
}
