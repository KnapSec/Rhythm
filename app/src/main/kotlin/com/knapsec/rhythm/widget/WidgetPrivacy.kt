package com.knapsec.rhythm.widget

import android.app.KeyguardManager
import android.content.Context

/**
 * Whether widget content should be redacted right now.
 *
 * There is no public system setting a third-party widget can read to mirror the OS's own
 * "hide sensitive notification content on lock screen" preference — that decision is made
 * privately by the system when it renders a `VISIBILITY_PRIVATE` notification, and Glance
 * widgets/`RemoteViews` have no equivalent hook. The honest substitute: redact whenever
 * the device is currently locked. On stock Android this is close to a no-op — the home
 * screen, and everything on it, isn't shown while locked at all — but it is a real
 * protection on the launchers/OEM skins that do expose widgets pre-unlock (always-on
 * display, some lock screens), and it costs nothing on the ones that don't.
 *
 * Widgets only re-render on data-change events (see [WidgetUpdater]), not continuously —
 * `RemoteViews` has no live-recompute hook — so this is evaluated at each such refresh
 * rather than at every screen paint. A widget can therefore show stale (locked-looking or
 * unlocked-looking) content for a while after the actual lock state changes; that is a
 * platform ceiling, not a bug in this check.
 */
fun isDeviceLocked(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

/** What a redacted row shows in place of a title — enough to be useful, nothing identifying. */
const val REDACTED_TITLE = "Reminder"
