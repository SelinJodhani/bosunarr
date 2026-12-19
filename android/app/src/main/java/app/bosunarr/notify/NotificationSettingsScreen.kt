package app.bosunarr.notify

import app.bosunarr.ui.common.screen
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import app.bosunarr.app
import app.bosunarr.data.ServiceType
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.toggleRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.SegmentedSwitchItem
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object NotificationSettingsRoute

fun NavGraphBuilder.notificationsGraph(nav: NavController) {
    screen<NotificationSettingsRoute> { NotificationSettingsScreen(nav) }
}

/** Icon for the Settings row. */
val NotificationsIcon: ImageVector get() = Icons.Rounded.Notifications

/** The "Notifications" segment on the main Settings list ([shape] from its segmented group); opens this screen. */
@Composable
fun NotificationsSettingsItem(
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // Tertiary circle, as in the approved Settings mockup ("Your server" → Notifications).
    iconContainer: Color = MaterialTheme.colorScheme.tertiaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onTertiaryContainer,
) {
    val ctx = LocalContext.current
    val s by remember { NotifyPrefs.get(ctx) }.settings.collectAsState()
    SegmentedItem(
        "Notifications", shape,
        modifier = modifier,
        supporting = if (s.enabled) "Downloads, failures, requests · every ${s.intervalMin} min" else "Off",
        icon = NotificationsIcon,
        iconContainer = iconContainer,
        iconTint = iconTint,
        onClick = onClick,
    )
}

/* ------------------------------------------------------------------ rows */

/** A switch row as one segment: the whole row is the toggle target (one TalkBack item, `Modifier.toggleable`). */
@Composable
private fun ToggleItem(shape: Shape, icon: ImageVector, title: String, text: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    SegmentedSwitchItem(title, checked, onChange, shape, supporting = text, icon = icon, enabled = enabled)
}

/** Small "opens elsewhere" mark for rows that leave the app. */
@Composable
private fun ExternalMark() {
    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/* ------------------------------------------------------------------ screen */

private fun openSystemNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun ago(ms: Long): String {
    val d = (System.currentTimeMillis() - ms).coerceAtLeast(0) / 60_000
    return when {
        d < 1 -> "just now"
        d < 60 -> "$d min ago"
        d < 48 * 60 -> "${d / 60} h ago"
        else -> "${d / (24 * 60)} days ago"
    }
}

@Composable
fun NotificationSettingsScreen(nav: NavController) {
    val ctx = LocalContext.current
    val prefs = remember { NotifyPrefs.get(ctx) }
    val s by prefs.settings.collectAsState()
    val status by prefs.status.collectAsState()
    val services by app.services.collectAsState()
    val hasWhisparr = services.any { it.serviceType == ServiceType.Whisparr }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    var canPost by remember { mutableStateOf(Notifier.canPost(ctx)) }
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        canPost = Notifier.canPost(ctx)
        if (canPost) blocked = false
        onPauseOrDispose { }
    }

    fun enable() {
        // Forget any baseline from an earlier time notifications were on: everything since then isn't news.
        NotifyStateStore(ctx).clear()
        prefs.update { it.copy(enabled = true) }
        NotifyScheduler.sync(ctx)
        // First check right away: it records what's there now, so only later changes notify.
        NotifyScheduler.runNow(ctx)
        canPost = Notifier.canPost(ctx)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enable() else blocked = true
    }

    fun setMaster(on: Boolean) {
        if (!on) {
            prefs.update { it.copy(enabled = false) }
            NotifyScheduler.sync(ctx)
            return
        }
        val needsAsk = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsk) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else enable()
    }

    fun toggle(transform: (NotifySettings) -> NotifySettings) { prefs.update(transform) }

    val group = Modifier.padding(horizontal = Spacing.l)

    AppScaffold("Notifications", onBack = { nav.back() }, large = true) { p ->
        LazyColumn(Modifier.padding(p).fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.xxl)) {
            item("master") {
                // Pixel-style master switch: a big tonal row that is one toggle target.
                Surface(
                    shape = AppShapes.card,
                    color = if (s.enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (s.enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.l, vertical = Spacing.s)
                        .clip(AppShapes.card)
                        .toggleRow(s.enabled) { setMaster(it) },
                ) {
                    Row(Modifier.heightIn(min = 72.dp).padding(horizontal = Spacing.xl, vertical = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                        Text("Use notifications", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(Spacing.m))
                        Switch(checked = s.enabled, onCheckedChange = null)
                    }
                }
            }

            if ((s.enabled && !canPost) || blocked) item("blocked") {
                Surface(
                    shape = AppShapes.card,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xs),
                ) {
                    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsOff, null)
                            Spacer(Modifier.width(Spacing.m))
                            Text("Android is blocking Bosunarr's notifications", style = MaterialTheme.typography.rowTitle)
                        }
                        Text("Allow them in system settings, then come back.", style = MaterialTheme.typography.rowMeta)
                        FilledTonalButton(onClick = { openSystemNotificationSettings(ctx) }) { Text("Open settings") }
                    }
                }
            }

            item("h:interval") { SectionHeader("Check every") }
            item("interval") {
                SegmentedGroup(group) {
                    item { shape ->
                        Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.rowVertical)) {
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    NotifyPrefs.INTERVALS.forEachIndexed { i, m ->
                                        SegmentedButton(
                                            selected = s.intervalMin == m,
                                            onClick = {
                                                prefs.update { it.copy(intervalMin = m) }
                                                NotifyScheduler.sync(ctx)
                                            },
                                            enabled = s.enabled,
                                            shape = SegmentedButtonDefaults.itemShape(i, NotifyPrefs.INTERVALS.size),
                                        ) { Text(if (m == 60) "1 hour" else "$m min", maxLines = 1) }
                                    }
                                }
                                Spacer(Modifier.height(Spacing.m))
                                Text(
                                    if (status.lastRun > 0) "Last check ${ago(status.lastRun)}" + (status.summary?.let { " · $it" } ?: "") else "Not checked yet",
                                    style = MaterialTheme.typography.rowMeta,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item("h:events") { SectionHeader("Tell me when") }
            item("events") {
                val on = s.enabled
                SegmentedGroup(group) {
                    item { sh -> ToggleItem(sh, Icons.Rounded.Download, "Downloaded", "Sonarr, Radarr or Lidarr imported a movie, episode or album", s.downloaded, on) { v -> toggle { it.copy(downloaded = v) } } }
                    item { sh -> ToggleItem(sh, Icons.Rounded.ErrorOutline, "Download problems", "A download failed, or an import is blocked", s.failed, on) { v -> toggle { it.copy(failed = v) } } }
                    item { sh -> ToggleItem(sh, Icons.Rounded.PersonAdd, "New requests", "Someone asked for something in Seerr (admins)", s.requests, on) { v -> toggle { it.copy(requests = v) } } }
                    item { sh -> ToggleItem(sh, Icons.Rounded.TaskAlt, "Request available", "Something requested from this Seerr account is ready", s.available, on) { v -> toggle { it.copy(available = v) } } }
                    item { sh -> ToggleItem(sh, Icons.Rounded.MonitorHeart, "Service health", "Health errors, and a service going offline (2 failed checks) or coming back", s.health, on) { v -> toggle { it.copy(health = v) } } }
                    item { sh -> ToggleItem(sh, Icons.Rounded.CloudDownload, "Torrent completed", "qBittorrent, Transmission or Deluge finished a download", s.torrents, on) { v -> toggle { it.copy(torrents = v) } } }
                    if (hasWhisparr || s.whisparr) item { sh ->
                        ToggleItem(sh, Icons.Rounded.VisibilityOff, "Include Whisparr", "Off by default. When on, these never show on the lock screen", s.whisparr, on) { v -> toggle { it.copy(whisparr = v) } }
                    }
                }
            }

            item("h:test") { SectionHeader("Try it") }
            item("actions") {
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    OutlinedButton(
                        onClick = {
                            val sent = Notifier.sendTest(ctx)
                            if (!sent) {
                                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else blocked = true
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Send test", maxLines = 1) }
                    Button(
                        enabled = s.enabled,
                        onClick = {
                            NotifyScheduler.runNow(ctx)
                            scope.launch { snackbar.showSnackbar("Checking your services…") }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.s))
                        Text("Check now", maxLines = 1)
                    }
                }
            }
            item("system") {
                SegmentedGroup(group.padding(top = Spacing.l)) {
                    row(
                        "Sounds and importance",
                        supporting = "Each kind of notification has its own Android channel",
                        icon = Icons.Rounded.Notifications,
                        onClick = { openSystemNotificationSettings(ctx) },
                        trailing = { ExternalMark() },
                    )
                }
            }

            item("note") {
                Row(Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.xl)) {
                    Icon(Icons.Rounded.Info, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Spacing.m))
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Text(
                            "There's no Bosunarr server: your phone checks your services in the background, every " +
                                "${s.intervalMin} minutes at best. Android can delay checks further when the battery is low or " +
                                "the phone is idle, and nothing arrives while the phone can't reach your services.",
                            style = MaterialTheme.typography.rowMeta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "The first check only notes what's already there; you're told about what changes after that.",
                            style = MaterialTheme.typography.rowMeta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Coming next: instant push through ntfy, set up in your *arrs and Seerr with one tap. Still no server of ours.",
                            style = MaterialTheme.typography.rowMeta,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
