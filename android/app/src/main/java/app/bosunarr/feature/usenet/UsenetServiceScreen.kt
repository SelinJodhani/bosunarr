package app.bosunarr.feature.usenet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.feature.services.ServiceFrame
import app.bosunarr.feature.services.ServiceStats
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.services.TabbedBody
import app.bosunarr.feature.services.warnColor
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.CollapsingFab
import app.bosunarr.ui.design.FabListFrame
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.rememberFabExpanded
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.delay

/** SABnzbd's own screen (opened from ServiceScreen dispatch). */
@Composable
fun SabnzbdServiceScreen(service: ServiceConfig, nav: NavController) = UsenetServiceScreen(service, nav)

/** NZBGet's own screen (opened from ServiceScreen dispatch). */
@Composable
fun NzbgetServiceScreen(service: ServiceConfig, nav: NavController) = UsenetServiceScreen(service, nav)

private val PAUSE_FOR = listOf(15 to "For 15 minutes", 60 to "For 1 hour", 180 to "For 3 hours", 720 to "For 12 hours")

/**
 * The shared service template: headline numbers ([ServiceStats]: speed, time left, left), facts ([InfoGroup]: limit,
 * disk free, today), actions ([ActionGroup]: pause/resume, speed limit); Queue and History tabs.
 */
@Composable
private fun UsenetServiceScreen(service: ServiceConfig, nav: NavController) {
    val services by app.services.collectAsState()
    // The latest saved config (it may have been edited since the route was opened).
    val s = services.firstOrNull { it.id == service.id } ?: service
    val loader = rememberUsenetQueue(listOf(s))
    val controller = rememberUsenetController { loader.refresh() }
    val listState = rememberLazyListState()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showLimit by rememberSaveable { mutableStateOf(false) }
    // Paused/resumed position shown while the change is in flight, until a poll confirms it.
    var pausedOverride by remember { mutableStateOf<Boolean?>(null) }

    val snap = loader.value?.clients?.firstOrNull()
    LaunchedEffect(snap?.server?.paused, pausedOverride) {
        val want = pausedOverride ?: return@LaunchedEffect
        if (snap?.server?.paused == want) pausedOverride = null
        else { delay(10_000); pausedOverride = null }
    }

    fun setPaused(paused: Boolean, minutes: Int? = null) {
        pausedOverride = paused
        val label = when {
            !paused -> "Downloads resumed"
            minutes != null -> "Paused — resumes in ${eta(minutes * 60L)}"
            else -> "Downloads paused"
        }
        controller.run("pause-all:${s.id}", label) {
            try {
                when {
                    !paused -> UsenetApi.resumeAll(s)
                    minutes != null -> UsenetApi.pauseFor(s, minutes)
                    else -> UsenetApi.pauseAll(s)
                }
            } catch (e: Exception) {
                pausedOverride = null
                throw e
            }
        }
    }

    ServiceFrame(
        s, nav,
        // TabbedBody draws ServiceHeader ("● Running · vX") above the Queue / History tabs.
        floatingActionButton = {
            val expanded = rememberFabExpanded(listState)
            if (!controller.selecting) CollapsingFab("Add NZB", Icons.Rounded.Add, expanded, onClick = { showAdd = true })
        },
    ) { scaffoldPadding -> FabListFrame(scaffoldPadding) { p ->
        TabbedBody(listOf("Queue", "History"), Modifier.padding(p)) { tab ->
            when (tab) {
                0 -> UsenetQueueContent(loader, controller, listState = listState) { data ->
                    val c = data.clients.firstOrNull()
                    if (c != null) {
                        val paused = pausedOverride ?: c.server.paused
                        item("stats") { ServerStats(c.server, paused, Modifier.padding(bottom = Spacing.s)) }
                        item("info") { InfoGroup(serverInfo(c.server)) }
                        item("actions") {
                            ServerActions(
                                paused = paused,
                                onPause = { min -> setPaused(true, min) },
                                onResume = { setPaused(false) },
                                onLimit = { showLimit = true },
                                modifier = Modifier.padding(top = Spacing.m),
                            )
                        }
                        item("queue-title") { SectionHeader(if (c.items.isEmpty()) "Queue" else "Queue · ${c.items.size}", Modifier.padding(top = Spacing.s)) }
                    }
                }
                else -> UsenetHistoryList(listOf(s), showClient = false)
            }
        }
    } }

    if (showAdd) {
        AddNzbSheet(
            clients = listOf(s),
            onDismiss = { showAdd = false },
            onAdded = { msg -> controller.toast(msg); loader.refresh() },
            preferredClient = s.id,
        )
    }
    if (showLimit) {
        SpeedLimitDialog(
            current = snap?.server?.limit ?: 0,
            onSet = { bps ->
                controller.run("limit:${s.id}", if (bps > 0) "Speed limited to ${speed(bps)}" else "Speed limit removed") { UsenetApi.setSpeedLimit(s, bps) }
            },
            onDismiss = { showLimit = false },
        )
    }
}

/** Headline numbers: download speed, time left (or "Paused"), size left. */
@Composable
private fun ServerStats(server: NzbServer, paused: Boolean, modifier: Modifier = Modifier) {
    ServiceStats(modifier) {
        StatTile("Download", speed(server.down), Modifier.weight(1f), icon = Icons.Rounded.ArrowDownward)
        StatTile(
            "Time left",
            when {
                paused -> "Paused"
                server.left <= 0 -> "—"
                else -> server.timeLeft?.let { eta(it) } ?: "∞"
            },
            Modifier.weight(1f),
            tint = if (paused) warnColor() else MaterialTheme.colorScheme.onSurface,
            icon = Icons.Rounded.Schedule,
        )
        StatTile("Left", bytes(server.left), Modifier.weight(1f), icon = Icons.Rounded.Storage)
    }
}

private fun serverInfo(server: NzbServer): List<InfoItem> = listOfNotNull(
    InfoItem("Speed limit", if (server.limit > 0) speed(server.limit) else "No limit"),
    InfoItem("Disk free", server.freeDisk?.let { bytes(it) } ?: "—"),
    server.today?.let { InfoItem("Downloaded today", bytes(it)) },
)

/** Pause (with "for 15 minutes…" options) or resume, and the speed limit. */
@Composable
private fun ServerActions(
    paused: Boolean,
    onPause: (minutes: Int?) -> Unit,
    onResume: () -> Unit,
    onLimit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        ActionGroup(
            listOf(
                if (paused) ServiceAction("Resume", Icons.Rounded.PlayArrow) { onResume() }
                else ServiceAction("Pause…", Icons.Rounded.Pause) { menu = true },
                ServiceAction("Speed limit", Icons.Rounded.Speed) { onLimit() },
            ),
            title = null,
        )
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Pause") }, onClick = { menu = false; onPause(null) })
            PAUSE_FOR.forEach { (min, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; onPause(min) })
            }
        }
    }
}
