package com.knapsec.rhythm

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.knapsec.rhythm.alarm.AlarmScheduler
import com.knapsec.rhythm.ui.RhythmNavHost
import com.knapsec.rhythm.ui.theme.RhythmTheme

class MainActivity : ComponentActivity() {

    /**
     * Which occurrence a "show" tap (a notification, or an alarm-clock indicator tap)
     * asked to jump to. A [androidx.compose.runtime.MutableState] rather than a plain
     * field because [onNewIntent] fires after `setContent` has already composed once —
     * the running UI needs to observe this changing, not just read it at start-up.
     */
    private val pendingOccurrenceKey = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as RhythmApp).container
        val startAtNewRoutine = intent?.getBooleanExtra(EXTRA_OPEN_NEW_ROUTINE, false) ?: false
        pendingOccurrenceKey.value = intent?.occurrenceKeyOrNull()

        setContent {
            RhythmTheme {
                NotificationPermissionGate()
                RhythmNavHost(
                    container = container,
                    startAtNewRoutine = startAtNewRoutine,
                    pendingOccurrenceKey = pendingOccurrenceKey.value,
                    onPendingOccurrenceHandled = { pendingOccurrenceKey.value = null },
                )
            }
        }
    }

    /**
     * Tapping a "show" intent while Rhythm is already running delivers here, not to a
     * fresh [onCreate] — `FLAG_ACTIVITY_CLEAR_TOP` resumes the existing instance instead
     * of recreating it.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.occurrenceKeyOrNull()?.let { pendingOccurrenceKey.value = it }
    }

    companion object {
        private const val EXTRA_OPEN_NEW_ROUTINE = "open_new_routine"

        /** Launched by the Quick-add widget — skips straight past the tab it would land on. */
        fun newRoutineIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_OPEN_NEW_ROUTINE, true)

        /** The occurrence key from a "show" deep link (see `AlarmScheduler.occurrenceUri`), or null. */
        private fun Intent.occurrenceKeyOrNull(): String? {
            if (action != AlarmScheduler.ACTION_SHOW_OCCURRENCE) return null
            return data?.lastPathSegment
        }
    }
}

/**
 * Asks for POST_NOTIFICATIONS on Android 13+.
 *
 * Without this permission the entire app is decorative: alarms still fire, the database
 * still updates, and the user sees nothing. It is requested on first launch rather than
 * buried behind an onboarding step, because there is no version of Rhythm that works
 * without it — and the Reliability screen reports it as a problem if it is ever denied.
 */
@Composable
private fun NotificationPermissionGate() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Denial is handled by the Reliability screen, not by nagging here. */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
