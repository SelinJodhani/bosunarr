package app.bosunarr.feature.activity

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.activity.qbit.TorrentGroup
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.feature.cleanuparr.StrikeBadge
import app.bosunarr.feature.cleanuparr.StrikeBadges
import app.bosunarr.feature.cleanuparr.StrikeBadgesEffect
import app.bosunarr.feature.usenet.DeleteJobsDialog
import app.bosunarr.feature.usenet.NzbItemSheet
import app.bosunarr.feature.usenet.PriorityDialog
import app.bosunarr.feature.usenet.UsenetCategoryDialog
import app.bosunarr.feature.usenet.UsenetController
import app.bosunarr.feature.usenet.UsenetQueueData
import app.bosunarr.feature.usenet.loadUsenetQueue
import app.bosunarr.feature.usenet.stateColor
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.MessageBox
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.ListDetailLayout
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SelectionToolbar
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.design.statusRole
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.statusColors

/* ================================================================ data */

/**
 * The sources behind Activity: the arr queues (every 5 s), the torrent clients and the Usenet clients (every 2.5 s),
 * each through its existing loader, polled only while the screen is visible. Sources with nothing configured don't
 * poll. Recreated each composition (the loaders are), so don't remember it.
 */
class ActivityFeed internal constructor(
    val queue: Loader<QueueData>,
    val torrents: Loader<TorrentData>,
    val usenet: Loader<UsenetQueueData>,
    private val hasArrs: Boolean,
    private val hasTorrents: Boolean,
    private val hasUsenet: Boolean,
) {
    private fun each(f: (Loader<*>) -> Unit) {
        if (hasArrs) f(queue)
        if (hasTorrents) f(torrents)
        if (hasUsenet) f(usenet)
    }

    fun refresh() = each { it.refresh() }
    fun pullRefresh() = each { it.pullRefresh() }

    private fun answered(l: Loader<*>) = l.state.value != null || l.state.error != null

    /** Every configured source has answered once (data or error): rows don't pop in one source at a time and re-merge. */
    val ready: Boolean get() = (!hasArrs || answered(queue)) && (!hasTorrents || answered(torrents)) && (!hasUsenet || answered(usenet))

    val userRefreshing: Boolean get() {
        var any = false
        each { if (it.state.userRefreshing) any = true }
        return any
    }

    /** One line per source that couldn't be reached ("Couldn't reach Sonarr: …"). */
    val errors: List<String> get() = buildList {
        if (hasArrs) (queue.value?.let { errorText(it.errors) } ?: queue.state.error)?.let { add(it) }
        if (hasTorrents) (torrents.value?.let { errorText(it.errors) } ?: torrents.state.error)?.let { add(it) }
        if (hasUsenet) {
            usenet.value?.errors?.let { addAll(it) }
            usenet.state.error?.let { add(it) }
        }
    }.distinct()
}

@Composable
fun rememberActivityFeed(arrs: List<ServiceConfig>, torrentClients: List<ServiceConfig>, usenetClients: List<ServiceConfig>): ActivityFeed {
    val queue = rememberLoader("activity:queue:" + arrs.joinToString(",") { it.id }, refreshMs = if (arrs.isEmpty()) null else 5_000L) { loadQueue(arrs) }
    val torrents = rememberLoader("activity:torrents:" + torrentClients.joinToString(",") { it.id }, refreshMs = if (torrentClients.isEmpty()) null else 2_500L) {
        loadTorrents(torrentClients)
    }
    val usenet = rememberLoader("usenet:queue:" + usenetClients.joinToString(",") { it.id }, refreshMs = if (usenetClients.isEmpty()) null else 2_500L) {
        loadUsenetQueue(usenetClients)
    }
    return ActivityFeed(queue, torrents, usenet, arrs.isNotEmpty(), torrentClients.isNotEmpty(), usenetClients.isNotEmpty())
}

/** Keys ([DownloadItem.key]) of the selected rows; non-empty = selection mode. */
@Stable
class DownloadSelection {
    var keys by mutableStateOf<Set<String>>(emptySet())
    val selecting: Boolean get() = keys.isNotEmpty()

    fun toggle(d: DownloadItem) {
        keys = if (d.key in keys) keys - d.key else keys + d.key
    }

    fun clear() { keys = emptySet() }

    /** Only ever what is on screen, so a bulk action can't reach hidden rows. */
    fun selectAll(visible: List<DownloadItem>) { keys = visible.mapTo(HashSet()) { it.key } }
}

@Composable
fun rememberDownloadSelection(): DownloadSelection = remember { DownloadSelection() }

/* ================================================================ list */

/**
 * The one Activity list: stat tiles, optional chips, then "Needs attention", "Downloading", "Seeding" and "Done"
 * as segmented groups (Seeding and Done show their first [COLLAPSED_ROWS] until "Show all"). Tapping a row opens its
 * client's detail (torrent sheet / pane, Usenet sheet) with the arr's part under it, or the arr's own sheet;
 * long-press starts a selection across everything. [twoPane]: torrents open in a pane beside the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsBody(
    feed: ActivityFeed,
    torrents: TorrentController,
    queue: QueueController,
    jobs: UsenetController,
    selection: DownloadSelection,
    listState: LazyListState,
    filter: DownloadFilter,
    onFilter: (DownloadFilter) -> Unit,
    nav: NavController,
    twoPane: Boolean,
    showClient: (DownloadItem) -> Boolean,
) {
    StrikeBadgesEffect()
    val strikes by StrikeBadges.badges.collectAsState()
    val q = feed.queue.value
    val td = feed.torrents.value
    val ud = feed.usenet.value
    LaunchedEffect(q) { q?.let { queue.prune(it.entries) } }
    LaunchedEffect(td) { td?.let { torrents.prune(it.torrents) } }
    LaunchedEffect(ud) { ud?.let { jobs.prune(it.items) } }
    val entries = q?.entries?.let { queue.apply(it) }.orEmpty()
    val ts = td?.torrents?.let { torrents.apply(it) }.orEmpty()
    val ns = ud?.items?.let { jobs.apply(it) }.orEmpty()
    val items = remember(ts, ns, entries) { mergeDownloads(ts, ns, entries) }
    val struck = strikes.keys
    val sections = remember(items, struck) { downloadSections(items, struck) }
    val visibleSections = sections.filter { it.first in filter.sections }
    var showAll by remember { mutableStateOf<Set<DownloadSection>>(emptySet()) }
    val shownRows = visibleSections.flatMap { (s, rows) -> collapsedRows(s, rows, s in showAll) }

    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val open = openKey?.let { k -> items.firstOrNull { it.key == k } }
    // The row went away (deleted, imported, or became a different row): close its detail.
    LaunchedEffect(openKey, open == null, feed.ready) { if (openKey != null && open == null && feed.ready) openKey = null }
    var removing by remember { mutableStateOf<DownloadItem?>(null) }

    val hasClients = td?.clients?.isNotEmpty() == true || ud?.clients?.isNotEmpty() == true
    val down = (td?.down ?: 0L) + (ud?.clients?.sumOf { it.server.down } ?: 0L)
    val up = td?.up ?: 0L
    val active = items.count { isTransferring(it) }
    val errors = feed.errors
    val openRoute: (Any) -> Unit = { r -> openKey = null; nav.navigate(r) }
    val remove: (DownloadItem) -> Unit = { d -> openKey = null; removing = d }
    fun arrPart(d: DownloadItem): LazyListScope.() -> Unit = {
        if (d.arr.isNotEmpty()) item("arr") { ArrQueueInfo(d.arr, onOpen = openRoute, onRemove = { remove(d) }, modifier = Modifier.padding(bottom = Spacing.s)) }
    }

    val list: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            PullToRefreshBox(isRefreshing = feed.userRefreshing, onRefresh = { feed.pullRefresh() }, modifier = Modifier.fillMaxSize()) {
                if (!feed.ready) {
                    Box(Modifier.fillMaxSize().expandTopBarFirst()) { LoadingState() }
                } else LazyColumn(Modifier.fillMaxSize().expandTopBarFirst(), state = listState, contentPadding = fabContentPadding(top = Spacing.xs)) {
                    if (showActivityStats(active, down, up)) item("stats") {
                        ActivityStats(
                            down = down.takeIf { hasClients },
                            up = up.takeIf { hasClients },
                            active = active,
                            modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.xs).animateItem(),
                        )
                    }
                    errors.forEach { e -> item("err:$e") { ErrorBanner(e, Modifier.padding(bottom = Spacing.s).animateItem()) } }
                    // The chips only earn their place once there's something to narrow down.
                    if (sections.size > 1 && items.size > COLLAPSED_ROWS) item("filters") {
                        FilterChipRow(Modifier.animateItem(), contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xxs)) {
                            DownloadFilter.entries.forEach { f ->
                                val n = sections.filter { it.first in f.sections }.sumOf { it.second.size }
                                if (f == DownloadFilter.All || n > 0 || filter == f) {
                                    AppFilterChip(selected = filter == f, onClick = { onFilter(f) }, label = if (f == DownloadFilter.All) f.label else "${f.label} $n")
                                }
                            }
                        }
                    }
                    when {
                        items.isEmpty() && errors.isNotEmpty() -> item("unreachable") {
                            ErrorState(errors.first(), Modifier.fillParentMaxSize(), onRetry = { feed.refresh() })
                        }
                        // Compact (illustration capped at 160 dp) so the text is on screen without scrolling.
                        items.isEmpty() -> item("empty") {
                            MessageBox(
                                Icons.Rounded.DownloadDone,
                                ACTIVITY_EMPTY_TITLE,
                                hint = ACTIVITY_EMPTY_HINT,
                                modifier = Modifier.fillMaxWidth().padding(top = Spacing.l).animateItem(),
                                scene = SeaScene.CalmSeas,
                                artSize = 160.dp,
                            )
                        }
                        visibleSections.isEmpty() -> item("nomatch") {
                            MessageBox(
                                Icons.Rounded.SearchOff,
                                "Nothing ${filter.label.lowercase()} right now",
                                action = "Show all",
                                onAction = { onFilter(DownloadFilter.All) },
                                scene = SeaScene.Spyglass,
                                artSize = 120.dp,
                            )
                        }
                    }
                    visibleSections.forEach { (section, rows) ->
                        val all = section in showAll
                        val shown = collapsedRows(section, rows, all)
                        item("h:${section.name}", contentType = "header") {
                            SectionHeader(
                                section.label,
                                Modifier.animateItem(),
                                color = if (section == DownloadSection.Attention) MaterialTheme.statusColors.warning.color else Color.Unspecified,
                                trailing = if (section.collapsible && rows.size > COLLAPSED_ROWS) {
                                    {
                                        TextButton(onClick = { showAll = if (all) showAll - section else showAll + section }) {
                                            Text(if (all) "Show less" else "Show all ${rows.size}")
                                        }
                                    }
                                } else null,
                            )
                        }
                        val n = shown.size
                        itemsIndexed(shown, key = { _, d -> d.key }, contentType = { _, _ -> "download" }) { i, d ->
                            DownloadRow(
                                d = d,
                                attention = section == DownloadSection.Attention,
                                strike = strikeFor(d, strikes),
                                selected = d.key in selection.keys || (!selection.selecting && twoPane && d.key == openKey),
                                selecting = selection.selecting,
                                showClient = showClient(d),
                                onClick = { if (selection.selecting) selection.toggle(d) else openKey = d.key },
                                onLongClick = { selection.toggle(d) },
                                shape = segmentShape(i, n),
                                modifier = Modifier
                                    .animateItem()
                                    .padding(horizontal = Spacing.l)
                                    .padding(top = if (i == 0) 0.dp else Spacing.segmentGap),
                            )
                        }
                    }
                }
            }
            // Selection mode: the floating toolbar over the list (the screen hides its FAB meanwhile).
            DownloadSelectionBar(
                selection, shownRows, torrents, jobs, queue,
                categories = { serviceId -> td?.categoriesOf(serviceId).orEmpty() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    val openTorrent = open?.torrent
    if (twoPane) {
        // Expanded windows: torrents open in a pane beside the list; Usenet and arr-only rows still use sheets.
        val detail: (@Composable () -> Unit)? = if (open != null && openTorrent != null) {
            {
                TorrentDetailContent(
                    torrent = openTorrent,
                    categories = td?.categoriesOf(openTorrent.serviceId).orEmpty(),
                    controller = torrents,
                    closeThen = { after -> openKey = null; after() },
                    contentPadding = fabContentPadding(top = Spacing.l),
                    onClose = { openKey = null },
                    extra = arrPart(open),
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
    } else list()

    if (open != null && !(twoPane && openTorrent != null)) {
        val job = open.nzb
        when {
            openTorrent != null -> TorrentDetailSheet(
                openTorrent, td?.categoriesOf(openTorrent.serviceId).orEmpty(), torrents,
                onDismiss = { openKey = null },
                extra = arrPart(open),
            )
            job != null -> NzbItemSheet(job, jobs, onDismiss = { openKey = null }) {
                if (open.arr.isNotEmpty()) ArrQueueInfo(open.arr, onOpen = openRoute, onRemove = { remove(open) }, modifier = Modifier.padding(top = Spacing.s))
            }
            else -> ArrDownloadSheet(open, onOpen = openRoute, onRemove = { remove(open) }, onDismiss = { openKey = null })
        }
    }
    removing?.let { d ->
        val title = downloadTitle(d)
        RemoveQueueDialog(d.arr, title, onConfirm = { fromClient, blocklist -> queue.removeAll(d.arr, fromClient, blocklist, title) }, onDismiss = { removing = null })
    }
}

/** Cleanuparr's strikes on a row's torrent (or the download the arr points at). */
private fun strikeFor(d: DownloadItem, strikes: Map<String, StrikeBadge>): StrikeBadge? {
    if (strikes.isEmpty()) return null
    d.torrent?.let { t -> strikes[t.hash.lowercase()]?.let { return it } }
    return d.arr.firstNotNullOfOrNull { e -> e.downloadId?.let { strikes[it.lowercase()] } }
}

/**
 * One row of the merged list, as in the Activity mockup: the arr's poster (or a thumbnail by kind when no arr knows
 * the download), the title on one line, one status line and the progress bar (wavy while data moves). Rows in
 * "Needs attention" sit on the warning container with a chevron.
 */
@Composable
fun DownloadRow(
    d: DownloadItem,
    attention: Boolean,
    strike: StrikeBadge?,
    selected: Boolean,
    selecting: Boolean,
    showClient: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.inner,
) {
    val haptics = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val st = MaterialTheme.statusColors
    val progress by animateFloatAsState(downloadProgress(d), tween(600), label = "downloadProgress")
    val t = d.torrent
    val job = d.nzb
    val e = d.arr.firstOrNull()
    val severe = d.arrProblem?.health == QueueHealth.Error || t?.group == TorrentGroup.Errored || strike?.critical == true
    val statusColor = when {
        attention && severe -> st.error.color
        attention -> st.warning.color
        else -> cs.onSurfaceVariant
    }
    val progressColor = when {
        attention -> if (severe) cs.error else st.warning.color
        t != null -> groupColor(t.group)
        job != null -> stateColor(job.state)
        e != null && e.state in setOf("paused", "queued", "delay") -> cs.outline
        e != null && e.state in setOf("importing", "importPending") -> cs.secondary
        else -> cs.primary
    }
    val service = remember(e?.serviceId) { e?.let { app.service(it.serviceId) } }
    ProgressRow(
        title = downloadTitle(d),
        status = meta(strike?.let { "Cleanuparr: " + it.text + if (it.marked) " · being removed" else "" }, downloadStatus(d, showClient)),
        modifier = modifier,
        shape = shape,
        progress = progress,
        active = isTransferring(d) && !attention,
        progressColor = progressColor,
        statusColor = statusColor,
        containerColor = if (attention) st.warning.container else cs.surfaceContainerLow,
        selected = selected,
        selectionMode = selecting,
        onClick = onClick,
        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
        leading = {
            if (e != null) {
                PosterThumb(service, e.poster, kind = mediaKind(e))
            } else {
                val kind = when {
                    !attention -> StatusKind.Neutral
                    severe -> StatusKind.Error
                    else -> StatusKind.Warning
                }
                when {
                    strike != null -> KindThumb(Icons.Rounded.Gavel, kind, "Cleanuparr strikes")
                    job != null -> KindThumb(Icons.Rounded.Newspaper, kind, "Usenet download")
                    else -> KindThumb(Icons.Rounded.Hub, kind, "Torrent")
                }
            }
        },
        trailing = if (attention && !selecting) {
            { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = statusColor) }
        } else null,
    )
}

/** Poster-sized stand-in for a download no arr knows: the kind's icon on the neutral (or problem) container. */
@Composable
private fun KindThumb(icon: ImageVector, kind: StatusKind, contentDescription: String) {
    val role = if (kind == StatusKind.Warning || kind == StatusKind.Error) statusRole(kind) else null
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(AppSizes.thumbWidth, AppSizes.thumbHeight).clip(AppShapes.thumb).background(role?.container ?: cs.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = role?.color ?: cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/* ================================================================ selection */

/**
 * Selection mode across the merged list: the floating toolbar (Back clears the selection). Each action goes to every
 * selected row's own client; what doesn't apply to the selection is disabled or left out ([selectionActions]).
 * [visible] must be the rows on screen: selected rows that disappear or get filtered out drop out of the selection.
 */
@Composable
fun DownloadSelectionBar(
    selection: DownloadSelection,
    visible: List<DownloadItem>,
    torrents: TorrentController,
    jobs: UsenetController,
    queue: QueueController,
    categories: (serviceId: String) -> List<String>,
    modifier: Modifier = Modifier,
) {
    val selected = remember(visible, selection.keys) { visible.filter { it.key in selection.keys } }
    LaunchedEffect(selected.size, selection.keys.size) {
        if (selection.keys.isNotEmpty() && selected.size != selection.keys.size) selection.keys = selected.mapTo(HashSet()) { it.key }
    }
    BackHandler(enabled = selection.selecting) { selection.clear() }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickCategory by remember { mutableStateOf(false) }
    var pickPriority by remember { mutableStateOf(false) }
    val a = selectionActions(selected)
    val ts = selected.mapNotNull { it.torrent }
    val ns = selected.mapNotNull { it.nzb }
    SelectionToolbar(
        visible = selection.selecting,
        count = selected.size,
        onClose = { selection.clear() },
        modifier = modifier,
    ) {
        IconButton(onClick = { torrents.stop(a.pauseTorrents); jobs.pause(a.pauseNzbs); selection.clear() }, enabled = a.canPause) {
            Icon(Icons.Rounded.Pause, "Pause selected")
        }
        IconButton(onClick = { torrents.start(a.resumeTorrents); jobs.resume(a.resumeNzbs); selection.clear() }, enabled = a.canResume) {
            Icon(Icons.Rounded.PlayArrow, "Resume selected")
        }
        IconButton(onClick = { confirmDelete = true }, enabled = a.deleteKind != null) {
            Icon(Icons.Rounded.Delete, if (a.deleteKind == DownloadKind.Arr) "Remove selected from queue" else "Delete selected")
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More actions") }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Select all") }, onClick = { selection.selectAll(visible); menu = false })
                if (a.torrentsOnly) {
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Force recheck") }, onClick = { torrents.recheck(ts); selection.clear(); menu = false })
                    DropdownMenuItem(text = { Text("Reannounce") }, onClick = { torrents.reannounce(ts); selection.clear(); menu = false })
                }
                // Categories and priorities belong to one client, so only offer them when the selection is on one.
                if (a.oneClient) {
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Set category…") }, onClick = { pickCategory = true; menu = false })
                    if (a.deleteKind == DownloadKind.Usenet) {
                        DropdownMenuItem(text = { Text("Move to top") }, onClick = { jobs.moveTop(ns); selection.clear(); menu = false })
                        DropdownMenuItem(text = { Text("Set priority…") }, onClick = { pickPriority = true; menu = false })
                    }
                }
            }
        }
    }
    if (confirmDelete && selected.isNotEmpty()) {
        when (a.deleteKind) {
            DownloadKind.Torrent -> DeleteTorrentsDialog(ts, onConfirm = { files -> torrents.delete(ts, files); selection.clear() }, onDismiss = { confirmDelete = false })
            DownloadKind.Usenet -> DeleteJobsDialog(ns, onConfirm = { purge -> jobs.delete(ns, purge); selection.clear() }, onDismiss = { confirmDelete = false })
            DownloadKind.Arr -> {
                val entries = selected.flatMap { it.arr }
                val what = if (selected.size == 1) downloadTitle(selected[0]) else plural(selected.size, "download")
                RemoveQueueDialog(entries, what, onConfirm = { fromClient, blocklist -> queue.removeAll(entries, fromClient, blocklist, what); selection.clear() }, onDismiss = { confirmDelete = false })
            }
            null -> {}
        }
    }
    if (pickCategory && a.oneClient) {
        val t0 = ts.firstOrNull()
        val n0 = ns.firstOrNull()
        val svc = n0?.let { app.service(it.serviceId) }
        when {
            t0 != null && a.deleteKind == DownloadKind.Torrent -> CategoryDialog(
                categories(t0.serviceId), ts.map { it.category }.distinct().singleOrNull(),
                onPick = { c -> torrents.setCategory(ts, c); selection.clear() },
                onDismiss = { pickCategory = false },
            )
            svc != null && a.deleteKind == DownloadKind.Usenet -> UsenetCategoryDialog(
                svc, ns.map { it.category }.distinct().singleOrNull(),
                onPick = { c -> jobs.setCategory(ns, c); selection.clear() },
                onDismiss = { pickCategory = false },
            )
        }
    }
    val n0 = ns.firstOrNull()
    if (pickPriority && n0 != null) {
        PriorityDialog(
            n0.type, ns.map { it.priority }.distinct().singleOrNull(),
            onPick = { p -> jobs.setPriority(ns, p); selection.clear() },
            onDismiss = { pickPriority = false },
        )
    }
}
