package app.bosunarr.demo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import app.bosunarr.app
import app.bosunarr.nav.DashboardRoute
import app.bosunarr.nav.OnboardingRoute
import app.bosunarr.ui.design.ConfirmSheet
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.chipLabel
import app.bosunarr.ui.theme.emphasized
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch

private const val CREDITS_URL = "https://github.com/SelinJodhani/bosunarr/blob/main/android/app/src/main/assets/demo/CREDITS.md"

/** Leave the demo: back to the user's own services, or to the welcome screen when they have none. */
private suspend fun exitDemo(nav: NavController) {
    val hadReal = Demo.exit()
    if (hadReal) {
        if (!nav.popBackStack(DashboardRoute, inclusive = false)) nav.navigate(DashboardRoute)
    } else {
        nav.navigate(OnboardingRoute) {
            popUpTo(DashboardRoute) { inclusive = false }
            launchSingleTop = true
        }
    }
}

/** "Try the demo" on the welcome screen; [onEntered] runs once the demo services are in place. */
@Composable
fun TryDemoButton(onEntered: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    // Outlined, not tonal: under the filled "Add your first service" a grey tonal button read as disabled.
    OutlinedButton(
        onClick = {
            busy = true
            scope.launch {
                Demo.enter()
                onEntered()
            }
        },
        enabled = !busy,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Icon(Icons.Rounded.PlayCircle, null, Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.s))
        Text("Try the demo", style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * The "Demo mode · Exit" pill, floating above the bottom bar on the dashboard while the demo is on.
 * Draw it over the NavHost (it fills the area but only the pill takes touches).
 */
@Composable
fun DemoBanner(nav: NavController, modifier: Modifier = Modifier) {
    val demo = app.state.collectAsState().value?.demo == true
    val entry by nav.currentBackStackEntryAsState()
    val onDashboard = entry?.destination?.hasRoute(DashboardRoute::class) == true
    val scope = rememberCoroutineScope()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = demo && onDashboard,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp,
                // Above the tab bar (drawn by each tab screen) and the gesture bar: 80 dp bar + 12 dp gap. Not called
                // anywhere at the moment; the bar is now 64 dp (AppRoot's BottomBarHeight), so re-derive this
                // (BottomBarHeight + Spacing.m) before using the banner again.
                modifier = Modifier.navigationBarsPadding().padding(bottom = 92.dp),
            ) {
                Row(Modifier.padding(start = Spacing.l, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Science, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text("Demo mode", style = MaterialTheme.typography.labelLarge)
                    Text(" · ", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { scope.launch { exitDemo(nav) } }) {
                        Text("Exit", color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * Small "Demo" chip for the dashboard's top bar while the demo is on. Tapping asks before leaving, so a stray tap
 * doesn't throw the user out of the tour.
 */
@Composable
fun DemoChip(nav: NavController) {
    val demo = app.state.collectAsState().value?.demo == true
    if (!demo) return
    val scope = rememberCoroutineScope()
    var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Surface(
        onClick = { confirm = true },
        shape = AppShapes.pill,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.padding(end = Spacing.xs),
    ) {
        Row(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.tight), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Science, null, Modifier.size(16.dp))
            Spacer(Modifier.width(Spacing.tight))
            Text("Demo", style = MaterialTheme.typography.chipLabel)
        }
    }
    if (confirm) {
        ConfirmSheet(
            title = "Leave the demo?",
            text = "The sample stack goes away and you can connect your own services.",
            icon = Icons.Rounded.Science,
            confirm = "Exit demo",
            dismiss = "Keep exploring",
            onConfirm = { scope.launch { exitDemo(nav) } },
            onDismiss = { confirm = false },
        )
    }
}

/** Settings card shown while the demo is on, with the way out. */
@Composable
fun DemoSettingsCard(nav: NavController, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = AppShapes.card,
        color = cs.tertiaryContainer,
        contentColor = cs.onTertiaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(AppShapes.pill).background(cs.tertiary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Science, null, tint = cs.onTertiary, modifier = Modifier.size(22.dp))
                }
                // Same icon-to-text gap as the segmented rows under this card, so the two text edges line up.
                Spacer(Modifier.width(Spacing.rowIconGap))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    Text("You're exploring the demo", style = MaterialTheme.typography.titleMedium.emphasized())
                    Text(
                        "Everything here is sample data. Your own services come back when you exit.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Button(
                onClick = { scope.launch { exitDemo(nav) } },
                colors = ButtonDefaults.buttonColors(containerColor = cs.tertiary, contentColor = cs.onTertiary),
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
            ) { Text("Exit demo") }
        }
    }
}

/** One line for Settings → About: where the demo's films and images come from (opens CREDITS.md). */
@Composable
fun DemoCreditsLine() {
    val uri = LocalUriHandler.current
    val link = MaterialTheme.colorScheme.primary
    Text(
        buildAnnotatedString {
            append("Demo mode shows Blender open movies (CC BY, CC BY-SA) and public-domain films and cartoons. ")
            withStyle(SpanStyle(color = link, textDecoration = TextDecoration.Underline)) { append("Demo content credits") }
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clickable { runCatching { uri.openUri(CREDITS_URL) } },
    )
}
