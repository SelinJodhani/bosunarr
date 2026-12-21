package app.bosunarr.feature.activity

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.activity.qbit.QbitServer
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.qbit.categoryLabel
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.feature.services.ServiceFrame
import app.bosunarr.feature.services.ServiceStats
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.torrent.TorrentClients
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.CollapsingFab
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.feature.services.ServiceHeader
import androidx.compose.material.icons.rounded.AddLink
import app.bosunarr.ui.design.FabListFrame
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.isExpandedWindow
import app.bosunarr.ui.design.rememberFabExpanded
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Marks "no category" in the category filter. */
private const val UNCATEGORIZED = "\u0000none"

/**
 * A torrent client's own screen (opened from ServiceScreen dispatch): qBittorrent, and Transmission and Deluge, whose
 * data is mapped onto the same model by [TorrentClients]. The shared service template: headline numbers
 * ([ServiceStats]), facts ([InfoGroup]), the alt-speed switch, actions ([ActionGroup]), then the torrents (list +
 * detail pane on expanded windows).
 */
@Composable
fun QbittorrentServiceScreen(service: ServiceConfig, nav: NavController) {
    val services by app.services.collectAsState()
    // The latest saved config (it may have been edited since the route was opened).
    val s = services.firstOrNull { it.id == service.id } ?: service
    val loader = rememberLoader("qbit:${service.id}", refreshMs = 2_500) {
        val snap = TorrentClients.snapshot(s)
        TorrentData(listOf(snap), listOfNotNull(snap.error?.let { ServiceError(snap.serviceName, it) }))
    }
    val controller = rememberTorrentController { loader.refresh() }
    val listState = rememberLazyListState()
    val torrentState = rememberTorrentListState("qbit:${service.id}")
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Alt-speed switch position while the change is in flight.
    var altPending by remember { mutableStateOf<Boolean?>(null) }

    val data = loader.value
    val snap = data?.clients?.firstOrNull()

    var altToken by remember { mutableStateOf(0) }
    fun setAlt(enabled: Boolean) {
        if (altPending != null) return
        altPending = enabled
        val token = ++altToken
        scope.launch {
            try {
                TorrentClients.setAltSpeed(s, enabled)
                controller.show(if (enabled) "Alternative speed limits on" else "Alternative speed limits off")
                loader.refresh()
                delay(8_000) // give up waiting for the poll to confirm
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controller.show("Couldn't switch speed limits — ${e.friendlyMessage()}")
            } finally {
                if (altToken == token) altPending = null
            }
        }
    }
    // Keep the switch where the user put it until a poll reports the new mode.
    LaunchedEffect(snap?.server?.altSpeed) {
        if (altPending != null && snap?.server?.altSpeed == altPending) altPending = null
    }

    // Same frame as every other service screen: logo, name, type · status, and the edit action.
    ServiceFrame(
        s,
        nav,
        // No custom subtitle: the header shows "● Running · vX" like every other service; the connection state is
        // in the Transfers group.
        floatingActionButton = {
            val expanded = rememberFabExpanded(listState)
            if (!torrentState.selecting) CollapsingFab("Add", Icons.Rounded.AddLink, expanded, onClick = { showAdd = true })
        },
        // Expanded windows: the torrent list and its detail pane use the whole width.
        contentMaxWidth = if (isExpandedWindow()) Dp.Unspecified else Spacing.maxContentWidth,
    ) { scaffoldPadding -> FabListFrame(scaffoldPadding) { p ->
        PolledContent(loader, Modifier.padding(p)) { d ->
            val c = d.clients.firstOrNull()
            val torrents = d.torrents
            val counts = remember(torrents) { torrents.groupingBy { it.category.ifEmpty { UNCATEGORIZED } }.eachCount() }
            val cats = remember(c?.categories, counts, category) {
                (c?.categories.orEmpty() + counts.keys.filter { it != UNCATEGORIZED } + listOfNotNull(category?.takeIf { it != UNCATEGORIZED }))
                    .distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
            }
            val catFilter: ((Torrent) -> Boolean)? = category?.let { cat -> { t -> if (cat == UNCATEGORIZED) t.category.isEmpty() else t.category == cat } }
            TorrentListBody(
                data = d,
                controller = controller,
                state = torrentState,
                listState = listState,
                showClient = false,
                error = errorText(d.errors) ?: loader.state.error,
                onAdd = { showAdd = true },
                onRetry = { loader.refresh() },
                filter = catFilter,
                onResetFilter = { category = null },
                header = {
                    // Bottom xs on both: the 4 dp CardList puts between items on the other service screens, so the
                    // header → tiles (20 dp) and tiles → group label (24 dp) gaps match them.
                    item("header") { ServiceHeader(Modifier.padding(bottom = Spacing.xs)) }
                    if (c != null) {
                        item("stats") { TransferStats(c.server, Modifier.padding(bottom = Spacing.xs)) }
                        item("info-title") { SectionHeader("Transfers") }
                        item("info") { InfoGroup(transferInfo(c.server, s.serviceType)) }
                        if (TorrentClients.supportsAltSpeed(s.serviceType)) item("alt") {
                            AltSpeedSwitch(
                                on = altPending ?: c.server.altSpeed,
                                busy = altPending != null,
                                server = c.server,
                                onChange = ::setAlt,
                                modifier = Modifier.padding(top = Spacing.m),
                            )
                        }
                        item("bulk") {
                            ActionGroup(
                                listOf(
                                    ServiceAction("Resume all", Icons.Rounded.PlayArrow) { controller.startAll(torrents) },
                                    ServiceAction("Pause all", Icons.Rounded.Pause) { controller.stopAll(torrents) },
                                ),
                                Modifier.padding(top = Spacing.s),
                            )
                        }
                        val showCats = cats.isNotEmpty() || counts.containsKey(UNCATEGORIZED)
                        if (showCats) {
                            item("cats-title") { SectionHeader("Categories", Modifier.padding(top = Spacing.s)) }
                            item("cats") {
                                // On the 16 dp margin, like the groups above and the search field and rows below.
                                FilterChipRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs)) {
                                    CountChip("All", torrents.size, category == null) { category = null }
                                    cats.forEach { cat -> CountChip(categoryLabel(cat), counts[cat] ?: 0, category == cat) { category = if (category == cat) null else cat } }
                                    if (counts.containsKey(UNCATEGORIZED) || category == UNCATEGORIZED) {
                                        CountChip("Uncategorized", counts[UNCATEGORIZED] ?: 0, category == UNCATEGORIZED) { category = if (category == UNCATEGORIZED) null else UNCATEGORIZED }
                                    }
                                }
                            }
                        }
                        // The chip row already leaves 7 dp under its chips: with the label's own 16 dp that is the
                        // section gap, so the extra 8 dp is only for when the label follows a group.
                        item("torrents-title") { SectionHeader("Torrents", if (showCats) Modifier else Modifier.padding(top = Spacing.s)) }
                    }
                },
            )
        }
    } }

    if (showAdd) {
        AddTorrentSheet(
            clients = listOf(s),
            initial = null,
            onDismiss = { showAdd = false },
            onAdded = { msg -> controller.show(msg); loader.refresh() },
            preferredClient = s.id,
        )
    }
}

@Composable
private fun CountChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    AppFilterChip(selected = selected, onClick = onClick, label = "$label $count")
}

/** Headline numbers: live speeds (with their limits) and free space. */
@Composable
private fun TransferStats(sv: QbitServer, modifier: Modifier = Modifier) {
    ServiceStats(modifier) {
        StatTile(
            if (sv.downLimit > 0) "Download · limit ${speed(sv.downLimit)}" else "Download",
            speed(sv.down),
            Modifier.weight(1f),
            icon = Icons.Rounded.ArrowDownward,
        )
        StatTile(
            if (sv.upLimit > 0) "Upload · limit ${speed(sv.upLimit)}" else "Upload",
            speed(sv.up),
            Modifier.weight(1f),
            icon = Icons.Rounded.ArrowUpward,
        )
        StatTile("Free space", sv.freeSpace?.let { bytes(it) } ?: "—", Modifier.weight(1f), icon = Icons.Rounded.Storage)
    }
}

/** Session / all-time totals and connection health. Deluge has no all-time totals or global ratio; Transmission no DHT count. */
private fun transferInfo(sv: QbitServer, type: ServiceType?): List<InfoItem> = listOfNotNull(
    InfoItem("This session", "↓ ${bytes(sv.sessionDown)}  ↑ ${bytes(sv.sessionUp)}"),
    InfoItem(
        "All time",
        "↓ ${bytes(sv.allTimeDown)}  ↑ ${bytes(sv.allTimeUp)}" + (sv.ratio?.let { " · ratio ${ratio(it)}" } ?: ""),
    ).takeIf { type != ServiceType.Deluge },
    InfoItem(
        "Connection",
        listOfNotNull(
            // Transmission's RPC has no connection status: say nothing rather than "unknown" forever.
            when (sv.connection) {
                "connected" -> "Connected"
                "firewalled" -> "Firewalled — incoming connections are blocked"
                "disconnected" -> "Disconnected"
                else -> if (type == ServiceType.QBittorrent) "Connection status unknown" else null
            },
            if (type != ServiceType.Transmission) "${sv.dhtNodes} DHT nodes" else null,
            "${sv.peers} peers",
        ).joinToString(" · "),
    ),
)

/** The alternative speed limits switch as a one-item segmented group (the whole row toggles). */
@Composable
private fun AltSpeedSwitch(on: Boolean, busy: Boolean, server: QbitServer, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SegmentedGroup(modifier.padding(horizontal = Spacing.l)) {
        item { shape ->
            SegmentedItem(
                title = "Alternative speed limits",
                shape = shape,
                supporting = if (on) "On — ↓ ${if (server.downLimit > 0) speed(server.downLimit) else "∞"}  ↑ ${if (server.upLimit > 0) speed(server.upLimit) else "∞"}" else "Off",
                icon = Icons.Rounded.Speed,
                onClick = { if (!busy) onChange(!on) },
                trailing = { Switch(checked = on, onCheckedChange = null, enabled = !busy) },
            )
        }
    }
}
