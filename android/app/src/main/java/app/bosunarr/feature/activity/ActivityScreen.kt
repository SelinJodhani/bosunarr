package app.bosunarr.feature.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Speed
import app.bosunarr.feature.torrent.TorrentClients
import app.bosunarr.ui.common.friendlyMessage
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.Loader
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListScope
import app.bosunarr.nav.ServiceRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.ListPadding
import app.bosunarr.ui.design.CollapsingFab
import app.bosunarr.ui.design.rememberFabExpanded
import app.bosunarr.ui.common.LoadingBox
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.MessageBox
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.common.OnTabReselected
import app.bosunarr.feature.usenet.UsenetQueueList
import app.bosunarr.feature.usenet.isUsenet
import app.bosunarr.feature.torrent.isTorrentClient
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.design.CenteredContent
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.ListDetailLayout
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.FabListFrame
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.design.isExpandedWindow
import app.bosunarr.ui.theme.Spacing
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import app.bosunarr.feature.cleanuparr.StrikeBadgesEffect

/** Activity tab: Sonarr/Radarr queues and every torrent client's torrents (qBittorrent, Transmission, Deluge), live. */
@Composable
fun ActivityScreen(nav: NavController) {
    val appState by app.state.collectAsState()
    val services by app.services.collectAsState()
    val arrs = remember(services) { services.filter { it.serviceType == ServiceType.Sonarr || it.serviceType == ServiceType.Radarr || it.serviceType == ServiceType.Whisparr || it.serviceType == ServiceType.Lidarr } }
    val qbits = remember(services) { services.filter { isTorrentClient(it.serviceType) } }
    val usenet = remember(services) { services.filter { isUsenet(it.serviceType) } }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    val queueLoader = rememberLoader("activity:queue:" + arrs.joinToString(",") { it.id }, refreshMs = 5_000) { loadQueue(arrs) }
    val torrentLoader = rememberLoader("activity:torrents:" + qbits.joinToString(",") { it.id }, refreshMs = 2_500) { loadTorrents(qbits) }
    val torrents = rememberTorrentController { torrentLoader.refresh() }
    val queue = rememberQueueController { queueLoader.refresh() }

    // Queue and Torrents always; Usenet only when SABnzbd/NZBGet is configured.
    val pageCount = if (usenet.isNotEmpty()) 3 else 2
    val pager = rememberPagerState { pageCount }
    val usenetList = rememberLazyListState()
    val queueList = rememberLazyListState()
    val torrentList = rememberLazyListState()
    val listState = rememberTorrentListState("activity")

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
        pager.animateScrollToPage(1)
    }

    LaunchedEffect(pager.currentPage) { if (pager.currentPage != 1) listState.clearSelection() }

    val torrentData = torrentLoader.value
    val queueData = queueLoader.value
    val noServices = appState != null && arrs.isEmpty() && qbits.isEmpty() && usenet.isEmpty()
    // Expanded windows: the Torrents page lays itself out as list + detail across the window.
    val expandedWindow = isExpandedWindow()

    AppScaffold(
        title = "Activity",
        large = true,
        contentMaxWidth = if (expandedWindow) Dp.Unspecified else Spacing.maxContentWidth,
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
                        torrentLoader.refresh()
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
                hasTorrents = !torrentData?.torrents.isNullOrEmpty(),
                onPauseAll = { torrentData?.let { torrents.stopAll(it.torrents) } },
                onResumeAll = { torrentData?.let { torrents.startAll(it.torrents) } },
                onOpenService = { nav.navigate(ServiceRoute(it.id)) },
                onSettings = { nav.navigate(SettingsRoute) },
            )
        },
        floatingActionButton = {
            // Page 2 is Usenet: "Add torrent" makes no sense there (NZBs are added from the Usenet service screen).
            if (qbits.isNotEmpty() && !listState.selecting && pager.currentPage != 2) {
                // Shrinks to its icon while scrolling down the visible page, grows back on the way up.
                val expanded = rememberFabExpanded(if (pager.currentPage == 0) queueList else torrentList)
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
                else -> Column(Modifier.fillMaxSize()) {
                    // "Media | Torrents | Usenet" as an M3 segmented button (selected: secondaryContainer + check).
                    // "Media" is the arrs' download queue; the others are the raw client lists. The labels stay
                    // plain ("Media" is what scripts/ui-tour.sh looks for).
                    val pages = listOf(MEDIA_TAB, "Torrents") + (if (usenet.isNotEmpty()) listOf("Usenet") else emptyList())
                    SingleChoiceSegmentedButtonRow(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xs),
                    ) {
                        pages.forEachIndexed { i, label ->
                            SegmentedButton(
                                selected = pager.currentPage == i,
                                onClick = { scope.launch { pager.animateScrollToPage(i) } },
                                shape = SegmentedButtonDefaults.itemShape(i, pages.size),
                            ) { Text(label, maxLines = 1) }
                        }
                    }
                    // Totals across every client: down, up and how many downloads are moving.
                    val activeCount = when {
                        torrentData != null && qbits.isNotEmpty() -> torrents.apply(torrentData.torrents).count { isDownloadingNow(it) }
                        else -> queueData?.let { d -> queue.apply(d.entries).count { it.state == "downloading" } } ?: 0
                    }
                    val mediaEmpty = arrs.isEmpty() || (queueData != null && queue.apply(queueData.entries).isEmpty())
                    if ((torrentData != null || queueData != null) && showActivityStats(pager.currentPage, mediaEmpty)) ActivityStats(
                        down = torrentData?.down?.takeIf { torrentData.clients.isNotEmpty() },
                        up = torrentData?.up?.takeIf { torrentData.clients.isNotEmpty() },
                        active = activeCount,
                        modifier = Modifier.padding(top = Spacing.s, bottom = Spacing.xs),
                    )
                    HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, key = { it }) { page ->
                        // Queue and Usenet keep a readable width on wide windows; Torrents spans it (list + detail).
                        if (page == 0) CenteredContent(Modifier.fillMaxSize()) { QueuePage(arrs, queueLoader, queue, queueList, nav) }
                        else if (page == 2) CenteredContent(Modifier.fillMaxSize()) { UsenetQueueList(usenet, Modifier.fillMaxSize()) }
                        else TorrentsPage(qbits, torrentLoader, torrents, listState, torrentList, nav, onAdd = { addInitial = null; showAdd = true })
                    }
                    // Re-tapping the Activity tab scrolls the visible page back to the top.
                    OnTabReselected {
                        val l = if (pager.currentPage == 0) queueList else torrentList
                        if (l.firstVisibleItemIndex > 30) l.scrollToItem(0) else l.animateScrollToItem(0)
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
            onAdded = { msg -> torrents.show(msg); torrentLoader.refresh() },
        )
    }
}

@Composable
private fun OverflowMenu(
    qbits: List<ServiceConfig>,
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
                qbits.forEach { s ->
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

@Composable
private fun QueuePage(
    arrs: List<ServiceConfig>,
    loader: Loader<QueueData>,
    controller: QueueController,
    listState: LazyListState,
    nav: NavController,
) {
    if (arrs.isEmpty()) {
        EmptyState(
            Icons.Rounded.DownloadDone,
            "No Sonarr or Radarr",
            hint = "Add Sonarr or Radarr in Settings to see their download queues here.",
            action = "Open Settings",
            onAction = { nav.navigate(SettingsRoute) },
            scene = SeaScene.Harbor,
        )
        return
    }
    val expanded = rememberExpandedState()
    var removing by remember { mutableStateOf<QueueEntry?>(null) }
    PolledContent(loader) { data ->
        LaunchedEffect(data) { controller.prune(data.entries) }
        val list = controller.apply(data.entries)
        val unreachable = list.isEmpty() && data.errors.size >= arrs.size
        val error = (errorText(data.errors) ?: loader.state.error).takeIf { !unreachable }
        val explainer = remember(arrs) { mediaExplainer(arrs.map { it.serviceType }) }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = fabContentPadding(top = Spacing.s)) {
            // What this tab is, in one line (the empty state says it itself).
            if (list.isNotEmpty()) item("explainer") {
                Text(
                    explainer,
                    style = MaterialTheme.typography.rowMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.titleInset).padding(bottom = Spacing.xs),
                )
            }
            if (error != null) item("error") { ErrorBanner(error, Modifier.padding(bottom = Spacing.s)) }
            if (unreachable) item("unreachable") {
                ErrorState(
                    errorText(data.errors) ?: "Couldn't reach ${arrNames(arrs)}",
                    Modifier.fillParentMaxSize(),
                    onRetry = { loader.refresh() },
                )
            } else if (list.isEmpty()) item("empty") {
                // Compact (illustration capped at 160 dp) so the text is on screen without scrolling.
                MessageBox(
                    Icons.Rounded.DownloadDone,
                    MEDIA_EMPTY_TITLE,
                    hint = explainer,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.l).animateItem(),
                    scene = SeaScene.CalmSeas,
                    artSize = 160.dp,
                )
            }
            queueRows(
                list = list,
                expanded = expanded,
                onToggleExpanded = { e -> expanded[e.key] = expanded[e.key] != true },
                onOpen = { e ->
                    nav.navigate(e.route ?: return@queueRows)
                },
                onRemove = { removing = it },
            )
        }
    }
    removing?.let { e ->
        RemoveQueueDialog(e, onConfirm = { fromClient, blocklist -> controller.remove(e, fromClient, blocklist) }, onDismiss = { removing = null })
    }
}

@Composable
private fun TorrentsPage(
    qbits: List<ServiceConfig>,
    loader: Loader<TorrentData>,
    controller: TorrentController,
    state: TorrentListState,
    listState: LazyListState,
    nav: NavController,
    onAdd: () -> Unit,
) {
    if (qbits.isEmpty()) {
        EmptyState(
            Icons.Rounded.Dns,
            "No download client",
            hint = "Add qBittorrent, Transmission or Deluge in Settings to manage torrents here.",
            action = "Open Settings",
            onAction = { nav.navigate(SettingsRoute) },
            scene = SeaScene.Harbor,
        )
        return
    }
    PolledContent(loader) { data ->
        TorrentListBody(
            data = data,
            controller = controller,
            state = state,
            listState = listState,
            showClient = qbits.size > 1,
            error = errorText(data.errors).takeIf { data.clients.isNotEmpty() } ?: loader.state.error,
            onAdd = onAdd,
            onRetry = { loader.refresh() },
        )
    }
}

/**
 * Toolbar + rows + detail sheet for a set of torrents (Activity: all clients; service screen: one).
 * [header] goes above the toolbar; [filter] narrows the list before search and chips.
 */
@Composable
fun TorrentListBody(
    data: TorrentData,
    controller: TorrentController,
    state: TorrentListState,
    listState: LazyListState,
    showClient: Boolean,
    error: String?,
    onAdd: (() -> Unit)?,
    onRetry: () -> Unit,
    filter: ((Torrent) -> Boolean)? = null,
    onResetFilter: (() -> Unit)? = null,
    leadingChips: @Composable RowScope.() -> Unit = {},
    header: LazyListScope.() -> Unit = {},
) {
    LaunchedEffect(data) { controller.prune(data.torrents) }
    StrikeBadgesEffect()
    val all = controller.apply(data.torrents)
    val base = remember(all, filter) { if (filter != null) all.filter(filter) else all }
    val searched = remember(base, state.query) { state.searched(base) }
    val visible = remember(searched, state.filter, state.sort) { state.visible(searched) }
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val open = openKey?.let { k -> all.firstOrNull { it.key == k } }
    LaunchedEffect(openKey, open == null) { if (openKey != null && open == null) openKey = null }
    // Expanded windows: list on the left, the torrent's details in a pane on the right (no sheet).
    val twoPane = isExpandedWindow()

    val list: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = fabContentPadding(top = Spacing.xs)) {
                if (error != null) item("error") { ErrorBanner(error, Modifier.padding(bottom = Spacing.s)) }
                header()
                val unreachable = all.isEmpty() && data.clients.isEmpty() && data.errors.isNotEmpty()
                // Search and status chips only mean something once there are torrents to narrow down.
                if (!unreachable && all.isNotEmpty()) item("toolbar") {
                    TorrentToolbar(state, searched, Modifier.padding(top = Spacing.xs, bottom = Spacing.s).animateItem(), leadingChips)
                }
                when {
                    unreachable -> item("unreachable") {
                        ErrorState(
                            errorText(data.errors) ?: "Couldn't reach the download client",
                            Modifier.fillParentMaxSize(),
                            onRetry = onRetry,
                        )
                    }
                    all.isEmpty() -> item("empty") {
                        EmptyState(
                            Icons.Rounded.Download,
                            "Empty dock",
                            hint = if (onAdd != null) "No torrents yet. Add a magnet link or a .torrent file." else "This client has no torrents.",
                            action = if (onAdd != null) "Add torrent" else null,
                            onAction = onAdd,
                            modifier = Modifier.fillParentMaxSize().animateItem(),
                            scene = SeaScene.EmptyDock,
                        )
                    }
                    visible.isEmpty() -> item("nomatch") {
                        MessageBox(
                            Icons.Rounded.SearchOff,
                            when {
                                state.query.isNotBlank() -> "No torrents match “${state.query.trim()}”"
                                state.filter != TorrentFilter.All -> "No ${state.filter.label.lowercase()} torrents"
                                else -> "No torrents here"
                            },
                            action = "Show all",
                            onAction = { state.query = ""; state.filter = TorrentFilter.All; onResetFilter?.invoke() },
                            scene = SeaScene.Spyglass,
                            artSize = 120.dp,
                        )
                    }
                }
                torrentRows(visible, state, showClient, onOpen = { openKey = it.key }, openKey = if (twoPane) openKey else null)
            }
            // Selection mode: the floating toolbar over the list (the screen hides its FAB meanwhile).
            SelectionBar(
                state, visible, controller,
                categories = { t -> data.categoriesOf(t.serviceId) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (twoPane) {
        val detail: (@Composable () -> Unit)? = if (open != null) {
            {
                TorrentDetailContent(
                    torrent = open,
                    categories = data.categoriesOf(open.serviceId),
                    controller = controller,
                    closeThen = { after -> openKey = null; after() },
                    // The screen's FAB sits over the pane's bottom corner.
                    contentPadding = fabContentPadding(top = Spacing.l),
                    onClose = { openKey = null },
                )
            }
        } else null
        ListDetailLayout(
            list = list,
            detail = detail,
            emptyDetail = {
                EmptyState(
                    Icons.Rounded.Download,
                    "Select a download",
                    hint = "Its progress, trackers and files show up here.",
                    modifier = Modifier.align(Alignment.Center),
                )
            },
        )
    } else {
        list()
        if (open != null) {
            TorrentDetailSheet(open, data.categoriesOf(open.serviceId), controller, onDismiss = { openKey = null })
        }
    }
}

/** "Sonarr and Radarr", "Sonarr", or the configured names when there are several of a kind. */
private fun arrNames(arrs: List<ServiceConfig>): String {
    val kinds = arrs.mapNotNull { it.serviceType }.distinct()
    val names = if (kinds.size == arrs.size) kinds.map { it.label } else arrs.map { it.name }
    return when (names.size) {
        0 -> "Sonarr and Radarr"
        1 -> names[0]
        else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
}
