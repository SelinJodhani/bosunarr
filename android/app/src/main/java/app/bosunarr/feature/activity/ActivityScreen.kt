package app.bosunarr.feature.activity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import app.bosunarr.feature.torrent.TorrentClients
import app.bosunarr.feature.torrent.isTorrentClient
import app.bosunarr.feature.usenet.isUsenet
import app.bosunarr.feature.usenet.rememberUsenetController
import app.bosunarr.nav.ServiceRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.OnTabReselected
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.design.CollapsingFab
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.FabListFrame
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.isExpandedWindow
import app.bosunarr.ui.design.rememberFabExpanded
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val ARR_TYPES = setOf(ServiceType.Sonarr, ServiceType.Radarr, ServiceType.Whisparr, ServiceType.Lidarr)

/**
 * Activity tab: one list of everything downloading — the Sonarr/Radarr/Lidarr/Whisparr queues merged with every
 * torrent client (qBittorrent, Transmission, Deluge) and Usenet client (SABnzbd, NZBGet), one row per download
 * ([mergeDownloads]), live while the screen is visible.
 */
@Composable
fun ActivityScreen(nav: NavController) {
    val appState by app.state.collectAsState()
    val services by app.services.collectAsState()
    val arrs = remember(services) { services.filter { it.serviceType in ARR_TYPES } }
    val qbits = remember(services) { services.filter { isTorrentClient(it.serviceType) } }
    val usenet = remember(services) { services.filter { isUsenet(it.serviceType) } }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    val feed = rememberActivityFeed(arrs, qbits, usenet)
    val torrents = rememberTorrentController { feed.torrents.refresh() }
    val queue = rememberQueueController { feed.queue.refresh() }
    val jobs = rememberUsenetController { feed.usenet.refresh() }
    val selection = rememberDownloadSelection()
    val listState = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf(DownloadFilter.All) }

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var addInitial by rememberSaveable { mutableStateOf<String?>(null) }

    // A magnet shared into the app opens the Add sheet, pre-filled.
    val pending by app.pendingTorrent.collectAsState()
    LaunchedEffect(pending, appState != null, qbits.isEmpty()) {
        val link = pending ?: return@LaunchedEffect
        if (appState == null) return@LaunchedEffect
        app.pendingTorrent.value = null
        if (qbits.isEmpty()) {
            snackbar.showSnackbar("Add a torrent client (qBittorrent, Transmission or Deluge) in Settings to add torrents")
            return@LaunchedEffect
        }
        addInitial = link
        showAdd = true
    }

    val torrentData = feed.torrents.value
    val noServices = appState != null && arrs.isEmpty() && qbits.isEmpty() && usenet.isEmpty()
    // Expanded windows with a torrent client: list + torrent detail across the window.
    val twoPane = isExpandedWindow() && qbits.isNotEmpty()

    AppScaffold(
        title = "Activity",
        large = true,
        contentMaxWidth = if (twoPane) Dp.Unspecified else Spacing.maxContentWidth,
        actions = {
            // Speed limits (alternative speeds on every client that has them) and pause-all, as in the mockup.
            val altClients = torrentData?.clients.orEmpty().filter { c -> TorrentClients.supportsAltSpeed(qbits.firstOrNull { it.id == c.serviceId }?.serviceType) }
            if (altClients.isNotEmpty()) {
                val altOn = altClients.any { it.server.altSpeed }
                IconButton(onClick = {
                    val enable = !altOn
                    scope.launch {
                        val failures = altClients.mapNotNull { c ->
                            val s = qbits.firstOrNull { it.id == c.serviceId } ?: return@mapNotNull null
                            try {
                                TorrentClients.setAltSpeed(s, enable); null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                e.friendlyMessage()
                            }
                        }
                        torrents.show(
                            if (failures.isEmpty()) (if (enable) "Alternative speed limits on" else "Alternative speed limits off")
                            else "Couldn't switch speed limits — ${failures.first()}",
                        )
                        feed.torrents.refresh()
                    }
                }) {
                    Icon(
                        Icons.Rounded.Speed,
                        if (altOn) "Turn off alternative speed limits" else "Turn on alternative speed limits",
                        tint = if (altOn) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
            }
            if (qbits.isNotEmpty() && !torrentData?.torrents.isNullOrEmpty()) {
                IconButton(onClick = { torrentData?.let { torrents.stopAll(it.torrents) } }) { Icon(Icons.Rounded.Pause, "Pause all torrents") }
            }
            if (!noServices) OverflowMenu(
                qbits = qbits,
                usenet = usenet,
                hasTorrents = !torrentData?.torrents.isNullOrEmpty(),
                onPauseAll = { torrentData?.let { torrents.stopAll(it.torrents) } },
                onResumeAll = { torrentData?.let { torrents.startAll(it.torrents) } },
                onOpenService = { nav.navigate(ServiceRoute(it.id)) },
                onSettings = { nav.navigate(SettingsRoute) },
            )
        },
        floatingActionButton = {
            if (qbits.isNotEmpty() && !selection.selecting) {
                // Shrinks to its icon while scrolling down, grows back on the way up.
                val expanded = rememberFabExpanded(listState)
                CollapsingFab("Add", Icons.Rounded.AddLink, expanded, onClick = { addInitial = null; showAdd = true })
            }
        },
    ) { scaffoldPadding -> FabListFrame(scaffoldPadding) { p ->
        Box(Modifier.padding(p).fillMaxSize()) {
            when {
                appState == null -> LoadingState()
                noServices -> EmptyState(
                    Icons.Rounded.Download,
                    "Nothing to show yet",
                    hint = "Add Sonarr, Radarr or a download client in Settings to see downloads here.",
                    action = "Open Settings",
                    onAction = { nav.navigate(SettingsRoute) },
                    scene = SeaScene.Harbor,
                )
                else -> {
                    DownloadsBody(
                        feed = feed,
                        torrents = torrents,
                        queue = queue,
                        jobs = jobs,
                        selection = selection,
                        listState = listState,
                        filter = filter,
                        onFilter = { filter = it },
                        nav = nav,
                        twoPane = twoPane,
                        // The client's name on a row only when there's more than one of its kind.
                        showClient = { d -> if (d.torrent != null) qbits.size > 1 else if (d.nzb != null) usenet.size > 1 else false },
                    )
                    // Re-tapping the Activity tab scrolls back to the top.
                    OnTabReselected {
                        if (listState.firstVisibleItemIndex > 30) listState.scrollToItem(0) else listState.animateScrollToItem(0)
                    }
                }
            }
        }
    } }

    if (showAdd && qbits.isNotEmpty()) {
        AddTorrentSheet(
            clients = qbits,
            initial = addInitial,
            onDismiss = { showAdd = false; addInitial = null },
            onAdded = { msg -> torrents.show(msg); feed.torrents.refresh() },
        )
    }
}

@Composable
private fun OverflowMenu(
    qbits: List<ServiceConfig>,
    usenet: List<ServiceConfig>,
    hasTorrents: Boolean,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onOpenService: (ServiceConfig) -> Unit,
    onSettings: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            if (qbits.isNotEmpty()) {
                DropdownMenuItem(text = { Text("Resume all torrents") }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) }, enabled = hasTorrents, onClick = { open = false; onResumeAll() })
                DropdownMenuItem(text = { Text("Pause all torrents") }, leadingIcon = { Icon(Icons.Rounded.Pause, null) }, enabled = hasTorrents, onClick = { open = false; onPauseAll() })
                HorizontalDivider()
            }
            // Each download client's own screen (Usenet clients: history, speed limit, adding NZBs).
            val clients = qbits + usenet
            if (clients.isNotEmpty()) {
                clients.forEach { s ->
                    DropdownMenuItem(
                        text = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Rounded.Dns, null) },
                        onClick = { open = false; onOpenService(s) },
                    )
                }
                HorizontalDivider()
            }
            DropdownMenuItem(text = { Text("Settings") }, leadingIcon = { Icon(Icons.Rounded.Settings, null) }, onClick = { open = false; onSettings() })
        }
    }
}
