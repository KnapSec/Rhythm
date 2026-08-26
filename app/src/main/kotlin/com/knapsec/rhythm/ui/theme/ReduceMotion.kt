package com.knapsec.rhythm.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.awaitCancellation

/**
 * DESIGN.md §7: "Honor the system 'Remove animations' setting with an instant cut or
 * crossfade — never skip this to preserve the effect." Defaults to `false` rather than
 * failing loud, since a stale composition local is a much smaller problem than every
 * animation site crashing without one.
 *
 * Provided once, in [RhythmTheme], from [rememberReduceMotion] — read from anywhere below
 * it with `LocalReduceMotion.current`.
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Android's actual reduced-motion signal: the "Remove animations" toggle (Settings ->
 * Accessibility, and the developer option of the same name) both write
 * [Settings.Global.ANIMATOR_DURATION_SCALE] to `0`. There is no Compose-level
 * `prefers-reduced-motion` — this is the real, OS-level equivalent.
 *
 * Kept live with a [ContentObserver] rather than read once, so toggling it while Rhythm is
 * already open takes effect immediately rather than needing a restart.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    val state = produceState(initialValue = animatorDurationScale(context) == 0f) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                value = animatorDurationScale(context) == 0f
            }
        }
        resolver.registerContentObserver(uri, false, observer)
        try {
            awaitCancellation()
        } finally {
            resolver.unregisterContentObserver(observer)
        }
    }
    return state.value
}

private fun animatorDurationScale(context: Context): Float =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
