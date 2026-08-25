package com.knapsec.rhythm.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.knapsec.rhythm.AppContainer
import com.knapsec.rhythm.core.model.OccurrenceKey
import com.knapsec.rhythm.reliability.CheckStatus
import com.knapsec.rhythm.reliability.ReliabilityCheck
import com.knapsec.rhythm.ui.routines.RoutineEditorScreen
import com.knapsec.rhythm.ui.routines.RoutineEditorViewModel
import com.knapsec.rhythm.ui.routines.RoutinesScreen
import com.knapsec.rhythm.ui.routines.RoutinesViewModel
import com.knapsec.rhythm.ui.settings.ReliabilityScreen
import com.knapsec.rhythm.ui.settings.SettingsScreen
import com.knapsec.rhythm.ui.stats.StatsScreen
import com.knapsec.rhythm.ui.stats.StatsViewModel
import com.knapsec.rhythm.ui.templates.TemplatesScreen
import com.knapsec.rhythm.ui.today.HighlightRequest
import com.knapsec.rhythm.ui.today.TodayActions
import com.knapsec.rhythm.ui.today.TodayScreen
import com.knapsec.rhythm.ui.today.TodayViewModel

private const val ARG_ACTIVITY_ID = "activityId"

private sealed class Dest(val route: String) {
    data object Today : Dest("today")
    data object Routines : Dest("routines")
    data object Templates : Dest("templates")
    data object Stats : Dest("stats")
    data object Settings : Dest("settings")
    data object Reliability : Dest("reliability")

    /** id 0 means "create a new one", matching RoutineEditorViewModel's own convention. */
    data object Editor : Dest("editor/{$ARG_ACTIVITY_ID}") {
        fun of(activityId: Long) = "editor/$activityId"
    }
}

private data class Tab(val dest: Dest, val label: String, val icon: ImageVector)

// Five destinations is Material's maximum, and Templates only just earns its place —
// it is a discovery surface used a handful of times, unlike the other four. If a sixth
// is ever needed, Templates is the one that should move inside Routines.
private val TABS = listOf(
    Tab(Dest.Today, "Today", Icons.Rounded.Today),
    Tab(Dest.Routines, "Routines", Icons.AutoMirrored.Rounded.ListAlt),
    Tab(Dest.Stats, "Stats", Icons.Rounded.EmojiEvents),
    Tab(Dest.Templates, "Browse", Icons.Rounded.WbSunny),
    Tab(Dest.Settings, "Settings", Icons.Rounded.Settings),
)

@Composable
fun RhythmNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    startAtNewRoutine: Boolean = false,
    pendingOccurrenceKey: String? = null,
    onPendingOccurrenceHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    // The Quick-add widget's whole reason to exist is skipping the tab you'd otherwise
    // land on and go find "New routine" yourself. Unit as the key: this should fire once
    // per activity launch, not on every recomposition or configuration change.
    LaunchedEffect(Unit) {
        if (startAtNewRoutine) navController.navigate(Dest.Editor.of(0L))
    }

    // A notification/alarm-clock "show" tap always means Today, regardless of which tab
    // was open when it arrived — re-keyed on the value itself so a second tap (a new key
    // arriving while the first is still being shown) re-navigates too.
    LaunchedEffect(pendingOccurrenceKey) {
        if (pendingOccurrenceKey != null) {
            navController.navigate(Dest.Today.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // The bar belongs to the four top-level places. The editor and the reliability check
    // are things you go *into* and come back from, so showing tabs there would offer an
    // escape hatch that silently discards what the user was doing.
    val showBar = TABS.any { it.dest.route == currentRoute }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            if (showBar) {
                RhythmBottomBar(currentRoute = currentRoute, navController = navController)
            }
        },
    ) { padding ->
        RhythmNavGraph(
            container = container,
            navController = navController,
            modifier = Modifier.padding(padding),
            highlightOccurrenceKey = pendingOccurrenceKey,
            onHighlightHandled = onPendingOccurrenceHandled,
        )
    }
}

/** The route table itself — split out of [RhythmNavHost] only to keep it under the LongMethod limit. */
@Composable
private fun RhythmNavGraph(
    container: AppContainer,
    navController: NavHostController,
    modifier: Modifier,
    highlightOccurrenceKey: String?,
    onHighlightHandled: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = Dest.Today.route,
        modifier = modifier,
    ) {
        composable(Dest.Today.route) {
            TodayRoute(container, navController, highlightOccurrenceKey, onHighlightHandled)
        }
        composable(Dest.Routines.route) { RoutinesRoute(container, navController) }
        composable(Dest.Templates.route) { TemplatesScreen(container) }
        composable(Dest.Stats.route) { StatsRoute(container) }
        composable(Dest.Settings.route) {
            SettingsScreen(
                container = container,
                onOpenReliability = { navController.navigate(Dest.Reliability.route) },
            )
        }
        composable(Dest.Reliability.route) { ReliabilityScreen(container) }
        composable(
            route = Dest.Editor.route,
            arguments = listOf(navArgument(ARG_ACTIVITY_ID) { type = NavType.LongType }),
        ) { entry ->
            val activityId = entry.arguments?.getLong(ARG_ACTIVITY_ID) ?: 0L
            EditorRoute(container, activityId, onClose = { navController.popBackStack() })
        }
    }
}

@Composable
private fun TodayRoute(
    container: AppContainer,
    navController: NavHostController,
    highlightOccurrenceKey: String?,
    onHighlightHandled: () -> Unit,
) {
    val vm: TodayViewModel = viewModel(factory = TodayViewModel.factory(container))
    val state by vm.state.collectAsStateWithLifecycle()

    // Jump to the day the tapped occurrence actually belongs to — it need not be today's
    // selected date, e.g. a reminder that fired just after midnight while yesterday was
    // still on screen.
    LaunchedEffect(highlightOccurrenceKey) {
        if (highlightOccurrenceKey != null) {
            OccurrenceKey.localDateTimeOf(highlightOccurrenceKey)?.toLocalDate()?.let(vm::show)
        }
    }

    // Re-run on every resume, same reasoning as ReliabilityScreen's own check: a problem
    // that still says "problem" after the user just fixed it in Settings and came back
    // would teach them the banner is lying. PROBLEM severity plus a recent force-stop only
    // — see ReliabilityWarningBanner's own doc for why the rest of the WARNING-level
    // checks (DND, battery, standby, volume) don't belong on a persistent Today banner.
    var reliabilityWarnings by remember { mutableStateOf(emptyList<ReliabilityCheck>()) }
    LifecycleResumeEffect(Unit) {
        reliabilityWarnings = container.reliabilityChecker.runAll()
            .filter { it.status == CheckStatus.PROBLEM || it.id == "force_stop" }
        onPauseOrDispose { }
    }

    TodayScreen(
        state = state,
        clock = container.clock,
        actions = TodayActions(
            onToggle = vm::toggle,
            onDateSelected = vm::show,
            onAddRoutine = { navController.navigate(Dest.Editor.of(0L)) },
            onBrowseTemplates = { navController.navigate(Dest.Templates.route) },
            onOpenReliability = { navController.navigate(Dest.Reliability.route) },
        ),
        highlight = highlightOccurrenceKey?.let { HighlightRequest(it, onHighlightHandled) },
        reliabilityWarnings = reliabilityWarnings,
    )
}

@Composable
private fun RoutinesRoute(container: AppContainer, navController: NavHostController) {
    val vm: RoutinesViewModel = viewModel(factory = RoutinesViewModel.factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    val deleted by vm.recentlyDeleted.collectAsStateWithLifecycle()
    RoutinesScreen(
        state = state,
        recentlyDeleted = deleted,
        onAdd = { navController.navigate(Dest.Editor.of(0L)) },
        onEdit = { navController.navigate(Dest.Editor.of(it.id)) },
        onSetEnabled = vm::setEnabled,
        onDelete = vm::delete,
        onUndoDelete = vm::undoDelete,
        onUndoExpired = vm::clearUndo,
    )
}

@Composable
private fun StatsRoute(container: AppContainer) {
    val vm: StatsViewModel = viewModel(factory = StatsViewModel.factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    // Recomputed whenever the tab is opened, not just on first composition — the user
    // has almost certainly ticked something off since they last looked, and a stale
    // streak is exactly the number they would notice.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    StatsScreen(state = state)
}

@Composable
private fun EditorRoute(container: AppContainer, activityId: Long, onClose: () -> Unit) {
    val vm: RoutineEditorViewModel = viewModel(
        factory = RoutineEditorViewModel.factory(container, activityId),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    RoutineEditorScreen(
        state = state,
        onDraftChange = vm::updateDraft,
        onSave = vm::save,
        onClose = onClose,
    )
}

/** The four top-level tabs. Split out of [RhythmNavHost] itself only to keep it under the LongMethod limit. */
@Composable
private fun RhythmBottomBar(currentRoute: String?, navController: NavHostController) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        TABS.forEach { tab ->
            NavigationBarItem(
                // Material's default indicator is `secondaryContainer`, which in
                // Rhythm's palette is the amber reserved for streaks and rewards.
                // Letting the navigation bar wear it would mean the reward colour is on
                // screen constantly, and a streak chip that shares its colour with a tab
                // is just another orange thing. The indicator uses the indigo accent.
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
                selected = currentRoute == tab.dest.route,
                onClick = {
                    if (currentRoute != tab.dest.route) {
                        navController.navigate(tab.dest.route) {
                            // Without this the back stack grows every time a tab is
                            // tapped, and Back walks the user through their whole
                            // browsing history instead of exiting.
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { androidx.compose.material3.Text(tab.label) },
            )
        }
    }
}
