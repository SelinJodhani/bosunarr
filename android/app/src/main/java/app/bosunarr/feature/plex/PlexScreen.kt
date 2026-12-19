package app.bosunarr.feature.plex

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.CardEmpty
import app.bosunarr.feature.services.CardList
import app.bosunarr.feature.services.CardLoad
import app.bosunarr.feature.services.HubRefreshBox
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.SectionCard
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.feature.services.ServiceFrame
import app.bosunarr.feature.services.ServiceStats
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.feature.services.SkeletonRows
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.services.rememberActionRunner
import app.bosunarr.feature.services.rememberHubLoader
import app.bosunarr.feature.services.rememberRefreshHub
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.ServiceImage
import app.bosunarr.ui.common.Tag
import app.bosunarr.ui.design.PosterCard
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import java.util.Locale

/** A pending confirmation: scan one library (or all, [key] null) or stop a stream. */
private sealed interface PlexConfirm {
    data class Scan(val key: String?, val name: String?) : PlexConfirm
    data class Stop(val sessionId: String, val title: String, val user: String) : PlexConfirm
}

private fun count(n: Int) = String.format(Locale.getDefault(), "%,d", n)

@Composable
fun PlexServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val overview = rememberHubLoader(hub, "svc:plex:${s.id}", refreshMs = 30_000) { loadPlexOverview(s) }
    val sessions = rememberHubLoader(hub, "svc:plex:${s.id}:sessions", refreshMs = 5_000, staleMs = 5_000) { loadPlexSessions(s) }
    val recent = rememberHubLoader(hub, "svc:plex:${s.id}:recent", refreshMs = 5 * 60_000) { loadPlexRecent(s) }
    val runner = rememberActionRunner()
    // Not saveable (holds a data class); a rotation just dismisses the dialog.
    var confirm by remember { mutableStateOf<PlexConfirm?>(null) }
    // The session whose technical details are open (one at a time).
    var openSession by remember { mutableStateOf<String?>(null) }
    val info = overview.value?.info
    // Stopping streams is a Plex Pass feature: hide the button only when the server says it has no Plex Pass.
    val canStop = info?.plexPass != false

    ServiceFrame(s, nav, subtitle = listOfNotNull(s.serviceType?.label, shortPlexVersion(info?.version)?.let { "v$it" }).joinToString(" · ")) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            CardList {
                item("stats") {
                    val o = overview.value
                    if (o == null) {
                        if (overview.state.error == null) ServiceStats { repeat(3) { SkeletonBox(Modifier.weight(1f).height(64.dp), AppShapes.inner) } }
                    } else {
                        val shows = o.libraries.filter { it.section.type == "show" }
                        val tiles = buildList {
                            if (o.libraries.any { it.section.type == "movie" }) add("Movies" to o.libraries.filter { it.section.type == "movie" }.sumOf { it.count ?: 0 })
                            if (shows.isNotEmpty()) {
                                add("Shows" to shows.sumOf { it.count ?: 0 })
                                add("Episodes" to shows.sumOf { it.episodes ?: 0 })
                            }
                            if (o.libraries.any { it.section.type == "artist" }) add("Artists" to o.libraries.filter { it.section.type == "artist" }.sumOf { it.count ?: 0 })
                        }.take(3)
                        if (tiles.isNotEmpty()) ServiceStats {
                            tiles.forEach { (label, n) -> StatTile(label, count(n), Modifier.weight(1f)) }
                        }
                    }
                }
                item("sessions") {
                    val n = sessions.value?.size
                    SectionCard("Now playing", icon = Icons.Rounded.Tv, trailing = {
                        if (n != null && n > 0) StatusPill(n.toString(), StatusKind.Info, Modifier.padding(end = Spacing.s))
                    }) {
                        CardLoad(sessions, placeholder = { SkeletonRows(1, rowHeight = 72.dp) }) { list ->
                            if (list.isEmpty()) CardEmpty("Nobody is watching right now")
                            else SegmentedGroup(Modifier.padding(horizontal = Spacing.s)) {
                                list.forEach { np ->
                                    item { shape ->
                                        val id = np.sessionId
                                        PlexSessionRow(
                                            s, np, shape,
                                            open = openSession == np.key,
                                            onToggle = { openSession = if (openSession == np.key) null else np.key },
                                            onStop = if (canStop && id != null) ({ confirm = PlexConfirm.Stop(id, np.title, np.user) }) else null,
                                            stopping = id != null && runner.isBusy("plex:${s.id}:stop:$id"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item("actions") {
                    ActionGroup(
                        listOf(
                            ServiceAction("Scan all libraries", Icons.Rounded.Refresh, busy = runner.isBusy("plex:${s.id}:scan:all")) {
                                confirm = PlexConfirm.Scan(null, null)
                            },
                        ),
                    )
                }
                item("recent") {
                    SectionCard("Recently added", icon = Icons.Rounded.NewReleases) {
                        CardLoad(recent, placeholder = {
                            Row(Modifier.padding(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                repeat(4) { SkeletonBox(Modifier.width(96.dp).height(144.dp), AppShapes.poster) }
                            }
                        }) { list ->
                            if (list.isEmpty()) CardEmpty("Nothing added recently")
                            else LazyRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                items(list, key = { it.key }) { r ->
                                    PosterCard(s, r.poster, r.title, Modifier.width(96.dp), subtitle = r.subtitle)
                                }
                            }
                        }
                    }
                }
                item("libraries") {
                    SectionCard("Libraries", icon = Icons.Rounded.VideoLibrary) {
                        CardLoad(overview, placeholder = { SkeletonRows(3, rowHeight = 28.dp) }) { o ->
                            if (o.libraries.isEmpty()) CardEmpty("No libraries yet")
                            val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                            o.libraries.forEach { l ->
                                val sec = l.section
                                val busy = sec.refreshing || runner.isBusy("plex:${s.id}:scan:${sec.key}")
                                ListItem(
                                    headlineContent = { Text(sec.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = {
                                        Text(
                                            listOfNotNull(
                                                l.count?.let { "${count(it)} ${libraryNoun(sec.type, it)}" },
                                                l.episodes?.let { "${count(it)} episodes" },
                                            ).joinToString(" · ").ifBlank { libraryNoun(sec.type, null) },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    trailingContent = {
                                        if (sec.refreshing) StatusPill("Scanning", StatusKind.Info)
                                        else Icon(Icons.Rounded.Refresh, "Scan ${sec.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    },
                                    colors = colors,
                                    modifier = Modifier.clickable(enabled = !busy) { confirm = PlexConfirm.Scan(sec.key, sec.title) },
                                )
                            }
                            if (o.libraries.isNotEmpty()) {
                                Text(
                                    "Tap a library to scan just that one.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
                                )
                            }
                        }
                    }
                }
                item("server") {
                    val o = overview.value
                    if (o != null) {
                        Column {
                            SectionHeader("Server")
                            InfoGroup(
                                listOfNotNull(
                                    InfoItem("Name", o.info.name ?: s.name, icon = Icons.Rounded.Dns),
                                    o.info.platform?.let { InfoItem("System", it) },
                                    o.info.owner?.let { InfoItem("Owner", it) },
                                    if (o.info.plexPass == true) InfoItem("Plex Pass", "Active") else null,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    when (val c = confirm) {
        is PlexConfirm.Scan -> ConfirmDialog(
            title = if (c.key == null) "Scan all libraries?" else "Scan ${c.name}?",
            text = if (c.key == null) "Plex will look for new, changed and removed files in every library."
            else "Plex will look for new, changed and removed files in this library.",
            confirm = "Scan",
            onConfirm = {
                runner.run("plex:${s.id}:scan:${c.key ?: "all"}", success = "Library scan started", after = { overview.refresh() }) {
                    plexScan(s, c.key)
                    null
                }
            },
            onDismiss = { confirm = null },
        )
        is PlexConfirm.Stop -> ConfirmDialog(
            title = "Stop this stream?",
            text = "${c.user}'s playback of ${c.title} ends now, with the message \"$STOP_REASON\".",
            confirm = "Stop",
            destructive = true,
            onConfirm = {
                runner.run("plex:${s.id}:stop:${c.sessionId}", success = "Stream stopped", after = { sessions.refresh() }) {
                    plexTerminate(s, c.sessionId, STOP_REASON)
                    null
                }
            },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

private const val STOP_REASON = "The server admin stopped this stream."

private fun clock(sec: Double): String {
    val t = sec.toLong()
    val h = t / 3600; val m = t % 3600 / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * One stream: poster, title on one line, "Paused · user · Direct play · 12:01 / 45:00" and the playback position
 * (wavy while playing). Tap shows the technical details (transcode reason, hardware, location, bandwidth).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlexSessionRow(
    s: ServiceConfig,
    np: PlexSession,
    shape: Shape,
    open: Boolean,
    onToggle: () -> Unit,
    onStop: (() -> Unit)?,
    stopping: Boolean,
) {
    val transcode = np.decision == PlexDecision.Transcode
    val stopButton: (@Composable () -> Unit)? = if (onStop != null) {
        {
            IconButton(onClick = onStop, enabled = !stopping) {
                Icon(Icons.Rounded.StopCircle, "Stop stream", tint = if (stopping) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
            }
        }
    } else null
    Column {
        ProgressRow(
            title = listOfNotNull(np.title, np.subtitle).joinToString(" · "),
            status = listOfNotNull(
                if (np.paused) "Paused" else null,
                np.user.takeIf { it.isNotBlank() },
                np.decision.label,
                if (np.durationSec > 0) "${clock(np.positionSec)} / ${clock(np.durationSec)}" else null,
            ).joinToString(" · "),
            shape = shape,
            progress = if (np.durationSec > 0) (np.positionSec / np.durationSec).toFloat() else null,
            active = !np.paused,
            onClick = onToggle,
            leading = {
                ServiceImage(s, np.poster, Modifier.size(40.dp).clip(MaterialTheme.shapes.small), contentDescription = null, placeholderIcon = Icons.Rounded.Tv)
            },
            trailing = stopButton,
        )
        if (open) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (np.device.isNotBlank()) {
                    Text(np.device, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Tag(
                        np.decision.label,
                        container = if (transcode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        content = if (transcode) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    np.hw?.let { Tag("Hardware ($it)") }
                    np.location?.let { Tag(it) }
                    np.bandwidthKbps?.takeIf { it > 0 }?.let { Tag("%.1f Mbps".format(it / 1000.0)) }
                }
                np.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
