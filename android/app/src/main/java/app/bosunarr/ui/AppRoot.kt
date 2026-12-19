package app.bosunarr.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.common.AppMark
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.AppSizes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.bosunarr.app
import app.bosunarr.feature.activity.ActivityScreen
import app.bosunarr.feature.calendar.CalendarScreen
import app.bosunarr.feature.dashboard.DashboardScreen
import app.bosunarr.feature.discover.discoverGraph
import app.bosunarr.feature.library.libraryGraph
import app.bosunarr.feature.services.ServiceScreen
import app.bosunarr.nav.ActivityRoute
import app.bosunarr.nav.CalendarRoute
import app.bosunarr.nav.DashboardRoute
import app.bosunarr.nav.DiscoverRoute
import app.bosunarr.nav.LibraryRoute
import app.bosunarr.nav.OnboardingRoute
import app.bosunarr.nav.ServiceRoute
import app.bosunarr.notify.NotificationLinkEffect
import app.bosunarr.notify.notificationsGraph
import app.bosunarr.ui.common.CrashReportPrompt
import app.bosunarr.ui.common.LicencesRoute
import app.bosunarr.ui.common.LicencesScreen
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.StorageResetPrompt
import app.bosunarr.ui.common.TabReselect
import app.bosunarr.ui.common.screen
import app.bosunarr.ui.onboarding.OnboardingScreen
import app.bosunarr.ui.settings.settingsGraph
import app.bosunarr.ui.theme.isWideWindow
import app.bosunarr.update.UpdatePrompt
import app.bosunarr.update.Updater
import kotlin.reflect.KClass

private data class Tab(val route: Any, val cls: KClass<*>, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val TABS = listOf(
    Tab(DashboardRoute, DashboardRoute::class, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
    Tab(LibraryRoute, LibraryRoute::class, "Library", Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary),
    Tab(DiscoverRoute, DiscoverRoute::class, "Discover", Icons.Outlined.Explore, Icons.Rounded.Explore),
    Tab(CalendarRoute, CalendarRoute::class, "Calendar", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    Tab(ActivityRoute, ActivityRoute::class, "Activity", Icons.Outlined.Download, Icons.Rounded.Download),
)

private fun NavDestination.isTabRoot() = TABS.any { hasRoute(it.cls) }

/*
 * Motion.
 * - Into a detail screen: Pixel-Settings-style horizontal motion. The new page slides in from the right while the
 *   old one drifts a quarter to the left.
 * - Back: the reverse. The page slides off to the right and the one underneath slides back in. Predictive back
 *   is on (manifest), so during the gesture the NavHost *seeks* these transitions with the finger: the user sees
 *   the previous screen before letting go, and can cancel.
 * - Between tabs: a short cross-fade in which one of the two screens always stays opaque, so the navigation bar
 *   (which belongs to each tab screen) never blinks. Switching tabs: the new one fades in over the old. Backing
 *   out of a tab to Home: the tab fades out over Home.
 */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val ForwardEnter = slideInHorizontally(tween(380, easing = Emphasized)) { it }
private val ForwardExit = slideOutHorizontally(tween(380, easing = Emphasized)) { -it / 4 }
private val BackExit = slideOutHorizontally(tween(300, easing = Emphasized)) { it }
private val BackEnter = slideInHorizontally(tween(300, easing = Emphasized)) { -it / 4 }

private const val TAB_FADE_MS = 200
private val TabEnter: EnterTransition = fadeIn(tween(TAB_FADE_MS))
// targetAlpha = 1: stay fully visible (underneath) until the incoming tab has faded in, then go.
private val TabExit: ExitTransition = fadeOut(tween(TAB_FADE_MS), targetAlpha = 1f)
private val TabPopExit: ExitTransition = fadeOut(tween(TAB_FADE_MS))

/** Height of the bottom navigation bar, for things that float above it (the snackbar). */
private val BottomBarHeight = 64.dp

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val onTab = dest?.isTabRoot() == true
    val wide = isWideWindow()

    // A magnet link shared into the app → go to Activity, which opens the Add torrent sheet.
    val pending by app.pendingTorrent.collectAsState()
    LaunchedEffect(pending) {
        if (pending != null && dest?.hasRoute(ActivityRoute::class) != true) {
            nav.navigate(ActivityRoute) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            // The Add torrent sheet lives on the Activity tab's root, not on whatever was restored above it.
            nav.popBackStack(ActivityRoute, inclusive = false)
        }
    }

    // First run: open the setup flow once the store has loaded and there's nothing configured yet.
    val appState by app.state.collectAsState()
    var autoOnboarded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(appState) {
        val st = appState ?: return@LaunchedEffect
        if (!autoOnboarded && !st.onboarded && st.services.isEmpty()) {
            autoOnboarded = true
            nav.navigate(OnboardingRoute) { launchSingleTop = true }
        }
    }

    NotificationLinkEffect(nav)

    // Quiet update check once the store is loaded (at most every 12 h; release builds only).
    LaunchedEffect(appState != null) { if (appState != null) Updater.autoCheck() }

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        UpdatePrompt()
        CrashReportPrompt()
        StorageResetPrompt()
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            snackbarHost = {
                // Clear the system bar, and the bottom navigation bar on tab screens (it lives inside each tab screen).
                SnackbarHost(snackbar, Modifier.navigationBarsPadding().padding(bottom = if (onTab && !wide) BottomBarHeight else 0.dp))
            },
        ) { inner ->
            NavHost(
                navController = nav,
                startDestination = DashboardRoute,
                modifier = Modifier.padding(inner).consumeWindowInsets(inner),
                enterTransition = {
                    if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) TabEnter else ForwardEnter
                },
                exitTransition = {
                    if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) TabExit else ForwardExit
                },
                // On a pop the NavHost draws the leaving screen on top, so between tabs that one fades out over the
                // (already opaque) tab underneath.
                popEnterTransition = {
                    if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) EnterTransition.None else BackEnter
                },
                popExitTransition = {
                    if (initialState.destination.isTabRoot() && targetState.destination.isTabRoot()) TabPopExit else BackExit
                },
            ) {
                tab<DashboardRoute>(nav) { DashboardScreen(nav) }
                composable<OnboardingRoute>(
                    enterTransition = { fadeIn(tween(300)) },
                    exitTransition = { fadeOut(tween(250)) },
                ) {
                    OnboardingScreen(onFinish = { if (!nav.popBackStack(DashboardRoute, inclusive = false)) nav.navigate(DashboardRoute) })
                }
                libraryGraph(nav) { content -> TabFrame(nav, LibraryRoute::class) { content() } }
                discoverGraph(nav) { content -> TabFrame(nav, DiscoverRoute::class) { content() } }
                tab<CalendarRoute>(nav) { CalendarScreen(nav) }
                tab<ActivityRoute>(nav) { ActivityScreen(nav) }
                settingsGraph(nav)
                notificationsGraph(nav)
                screen<ServiceRoute> { ServiceScreen(it.toRoute<ServiceRoute>().id, nav) }
                screen<LicencesRoute> { LicencesScreen(nav) }
            }
        }
    }
}

/** A navigation destination (tab): its screen with the navigation bar or rail. */
private inline fun <reified T : Any> NavGraphBuilder.tab(nav: NavController, crossinline content: @Composable () -> Unit) {
    composable<T> { TabFrame(nav, T::class) { content() } }
}

/**
 * Tab screen + navigation. The bar belongs to each tab screen (not to the app frame), so it arrives and leaves
 * with the screen: a detail screen covers it, and backing out (predictive back included) reveals the tab screen
 * with its bar already in place, so the bar never grows in afterwards and content never jumps.
 *
 * Compact windows (phones): a labelled short navigation bar at the bottom. Medium and wider (tablets, unfolded
 * foldables, landscape): a navigation rail at the start edge, and the content keeps its own bottom insets.
 */
@Composable
private fun TabFrame(nav: NavController, tab: KClass<*>, content: @Composable () -> Unit) {
    if (isWideWindow()) {
        Row(Modifier.fillMaxSize()) {
            AppNavigationRail(nav, tab)
            // The rail pads itself for the start-side system bars, so the screen beside it must not.
            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Start))) { content() }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            // The bar pads itself for the gesture/navigation area, so the screen above must not.
            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) { content() }
            AppNavigationBar(nav, tab)
        }
    }
}

/** Switch to tab [t], or scroll the current tab back to the top when it's re-tapped. */
private fun NavController.selectTab(t: Tab, selected: Boolean) {
    if (selected) TabReselect.emit()
    else navigate(t.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** [current] is the tab of the screen this bar sits under (not the back stack top, which differs mid-gesture). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppNavigationBar(nav: NavController, current: KClass<*>) {
    ShortNavigationBar {
        TABS.forEach { t ->
            val selected = t.cls == current
            ShortNavigationBarItem(
                selected = selected,
                onClick = { nav.selectTab(t, selected) },
                // The label names the tab for TalkBack, so the icon stays silent.
                icon = { Icon(if (selected) t.selectedIcon else t.icon, contentDescription = null) },
                // Mockup `.nav .on`: the selected tab's label is bold (the bar's default colours already match:
                // surfaceContainer bar, secondaryContainer pill).
                label = { Text(t.label, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else null) },
            )
        }
    }
}

/**
 * Rail for medium and wider windows, top-aligned like Gmail / Files on tablets: a header with the app mark and
 * Settings (always one tap away on big screens), then the destinations with room between them.
 */
@Composable
private fun AppNavigationRail(nav: NavController, current: KClass<*>) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        header = {
            Spacer(Modifier.height(Spacing.m))
            AppMark(size = AppSizes.rowLeading)
            Spacer(Modifier.height(Spacing.m))
            FilledTonalIconButton(onClick = { nav.navigate(SettingsRoute) { launchSingleTop = true } }, modifier = Modifier.size(AppSizes.appTile)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
            }
            Spacer(Modifier.height(Spacing.l))
        },
    ) {
        TABS.forEach { t ->
            val selected = t.cls == current
            NavigationRailItem(
                selected = selected,
                onClick = { nav.selectTab(t, selected) },
                icon = { Icon(if (selected) t.selectedIcon else t.icon, contentDescription = null, modifier = Modifier.size(26.dp)) },
                label = { Text(t.label, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else null) },
                modifier = Modifier.padding(vertical = Spacing.xs),
            )
        }
    }
}
