package com.knapsec.rhythm

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.knapsec.rhythm.ui.theme.RhythmTheme
import com.knapsec.rhythm.ui.today.TodayScreen
import com.knapsec.rhythm.ui.today.TodayViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as RhythmApp).container

        setContent {
            RhythmTheme {
                NotificationPermissionGate()

                val viewModel: TodayViewModel = viewModel(factory = TodayViewModel.factory(container))
                val state by viewModel.state.collectAsStateWithLifecycle()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    TodayScreen(
                        state = state,
                        clock = container.clock,
                        onToggle = viewModel::toggle,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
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
