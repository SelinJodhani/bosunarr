package app.bosunarr.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.library.seasonpass.SeasonPassChange
import app.bosunarr.feature.library.seasonpass.SeasonPassSheet
import app.bosunarr.nav.ReleaseSearchRoute
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.date
import app.bosunarr.ui.common.dateTime
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.runtime
import app.bosunarr.ui.design.CenteredContent
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.HeroHeader
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.Locale

/** Pop [entry] only if it's still on top (an async action may finish after the user left). */
fun NavController.backFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) back()
}

private fun pad(n: Int) = n.toString().padStart(2, '0')

/** Corners of an episode row: small on all sides, so open episodes read as part of their season's group. */
private val EpisodeShape = RoundedCornerShape(AppShapes.segmentInner)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SeriesScreen(nav: NavController, entry: NavBackStackEntry, service: ServiceConfig, id: Int) {
    val key = libKey(service.id, LibKind.Series, id)
    val loader = rememberLoader("series:${service.id}:$id") { LibraryApi.series(service, id) }
    val state = loader.state
    val d = state.value
    val cached = remember(key) { LibraryStore.items[key] }
    val snackbar = LocalSnackbar.current
    val list = rememberLazyListState()
    val busy = remember { mutableStateMapOf<String, Boolean>() }
    var expanded by rememberSaveable { mutableStateOf(setOf<Int>()) }
    var openEpisodes by rememberSaveable { mutableStateOf(setOf<Int>()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var seasonPass by rememberSaveable { mutableStateOf(false) }

    val x = d?.series
    val title = x?.title ?: cached?.title ?: ""

    fun busyAction(tag: String, success: String?, block: suspend () -> Unit) {
        if (busy[tag] == true) return
        busy[tag] = true
        runAction(snackbar, success, onDone = { busy.remove(tag) }, block = block)
    }

    fun toggleSeries() {
        val s = x ?: return
        val to = !s.monitored
        loader.mutate { it.copy(series = it.series.copy(monitored = to)) }
        LibraryStore.setMonitored(key, to)
        runAction(snackbar, null, onError = {
            loader.mutate { it.copy(series = it.series.copy(monitored = !to)) }
            LibraryStore.setMonitored(key, !to)
        }) { LibraryApi.setSeriesMonitored(service, id, to) }
    }

    fun toggleSeason(n: Int, to: Boolean) {
        val before = loader.value ?: return
        val oldEpisodes = before.episodes.filter { it.seasonNumber == n }.associate { it.id to it.monitored }
        loader.mutate { v ->
            v.copy(
                series = v.series.copy(seasons = v.series.seasons.map { if (it.seasonNumber == n) it.copy(monitored = to) else it }),
                episodes = v.episodes.map { if (it.seasonNumber == n) it.copy(monitored = to) else it },
            )
        }
        runAction(snackbar, null, onError = {
            loader.mutate { v ->
                v.copy(
                    series = v.series.copy(seasons = v.series.seasons.map { if (it.seasonNumber == n) it.copy(monitored = !to) else it }),
                    episodes = v.episodes.map { e -> oldEpisodes[e.id]?.let { e.copy(monitored = it) } ?: e },
                )
            }
        }) {
            LibraryApi.setSeasonMonitored(service, id, n, to)
            loader.refresh() // statistics change with monitoring
        }
    }

    fun toggleEpisode(e: ArrEpisode) {
        val to = !e.monitored
        loader.mutate { v -> v.copy(episodes = v.episodes.map { if (it.id == e.id) it.copy(monitored = to) else it }) }
        runAction(snackbar, null, onError = {
            loader.mutate { v -> v.copy(episodes = v.episodes.map { if (it.id == e.id) it.copy(monitored = !to) else it }) }
        }) { LibraryApi.setEpisodesMonitored(service, listOf(e.id), to) }
    }

    fun saveSeasonPass(c: SeasonPassChange) {
        val before = loader.value ?: return
        loader.mutate { v ->
            v.copy(
                series = v.series.copy(monitored = c.monitored, seasons = v.series.seasons.map { s -> c.seasons[s.seasonNumber]?.let { s.copy(monitored = it) } ?: s }),
                episodes = v.episodes.map { e -> c.seasons[e.seasonNumber]?.let { e.copy(monitored = it) } ?: e },
            )
        }
        LibraryStore.setMonitored(key, c.monitored)
        runAction(snackbar, "Season pass saved", onError = {
            loader.mutate { before }
            LibraryStore.setMonitored(key, before.series.monitored)
        }) {
            LibraryApi.setSeasonPass(service, id, c.monitored, c.seasons, c.monitorNewItems)
            loader.refresh() // statistics change with monitoring
        }
    }

    fun interactive(subtitle: String, seasonNumber: Int = -1, episodeId: Int = 0) =
        nav.navigate(ReleaseSearchRoute(service.id, title, subtitle, seriesId = id, episodeId = episodeId, seasonNumber = seasonNumber))

    val uri = LocalUriHandler.current
    DetailScaffold(
        title, list, onBack = { nav.back() },
        menu = if (x == null) null else { close ->
            DropdownMenuItem(
                text = { Text("Season pass") },
                leadingIcon = { Icon(Icons.Rounded.Checklist, null) },
                onClick = { close(); seasonPass = true },
            )
            x.titleSlug?.takeIf { it.isNotBlank() }?.let { slug ->
                DropdownMenuItem(
                    text = { Text("Open in ${service.name}") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    onClick = { close(); runCatching { uri.openUri("${app.client.baseUrl(service).trimEnd('/')}/series/$slug") } },
                )
            }
            DropdownMenuItem(
                text = { Text("Delete series…", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                enabled = busy["delete"] != true,
                onClick = { close(); confirmDelete = true },
            )
        },
    ) { p ->
        val pull = rememberPullToRefreshState()
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // The spinner is for the user's pull only; refetches after an action happen quietly.
        val refreshing = state.userRefreshing && d != null
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { loader.pullRefresh() },
            state = pull,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.Indicator(state = pull, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter).padding(top = top + 64.dp))
            },
        ) {
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = p.calculateBottomPadding() + Spacing.xxl), modifier = Modifier.fillMaxSize()) {
                item("header") {
                    val seasonCount = x?.seasons?.count { it.seasonNumber > 0 } ?: 0
                    val hero = x?.let { s ->
                        val st = s.statistics
                        val status = seriesStatus(s)
                        val episodes = if (st != null && st.episodeCount > 0) "${st.episodeFileCount} of ${st.episodeCount} episodes" else null
                        when (status) {
                            LibStatus.Downloaded -> heroStatus(status, st?.episodeFileCount?.takeIf { it > 0 }?.let { plural(it, "episode") })
                            LibStatus.Partial -> (episodes ?: status.label) to StatusKind.Warning
                            else -> heroStatus(status)
                        }
                    }
                    HeroHeader(
                        service,
                        backdropPath = x?.let { arrImage(service, it.images, "fanart", ownerId = it.id) },
                        posterPath = x?.let { arrImage(service, it.images, "poster", 500, it.id) } ?: cached?.poster,
                        title = title,
                        kind = MediaKind.Series,
                        backdropHeight = HeaderHeight,
                        metadata = listOfNotNull(
                            (x?.year ?: cached?.year)?.takeIf { it > 0 }?.toString(),
                            if (seasonCount > 0) plural(seasonCount, "season") else null,
                            x?.genres?.take(2)?.joinToString(", ")?.takeIf { it.isNotBlank() } ?: (x?.network ?: cached?.network),
                        ).joinToString(" · ").ifEmpty { null },
                        status = hero?.first,
                        statusKind = hero?.second ?: StatusKind.Neutral,
                        actions = {
                            if (x != null) {
                                HeroPrimaryAction(
                                    Icons.Rounded.Search, "Search missing",
                                    { busyAction("search", "Searching for monitored episodes") { LibraryApi.searchSeries(service, id) } },
                                    modifier = Modifier.weight(1f),
                                    busy = busy["search"] == true,
                                )
                                HeroToggleAction(
                                    if (x.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    if (x.monitored) "Monitored" else "Not monitored",
                                    checked = x.monitored, onToggle = ::toggleSeries,
                                )
                                HeroIconAction(Icons.Rounded.Refresh, "Refresh and rescan", {
                                    busyAction("refresh", "Refreshing and rescanning") {
                                        LibraryApi.refreshSeries(service, id)
                                        app.scope.launch(Dispatchers.Main) { delay(5000); loader.refresh() }
                                    }
                                }, busy = busy["refresh"] == true)
                                HeroIconAction(Icons.Rounded.Checklist, "Season pass", { seasonPass = true })
                            }
                        },
                    )
                }
                when {
                    d == null && state.error != null -> item("error") { ErrorState(state.error, Modifier.fillParentMaxSize(), onRetry = { loader.refresh() }) }
                    d == null || x == null -> item("loading") { LoadingState() }
                    else -> {
                        if (!x.overview.isNullOrBlank()) readableItem("overview") {
                            ExpandableText(x.overview, Modifier.padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.l).fillMaxWidth())
                        }
                        // Mockup-style icon rows for the show's files, then the plain facts.
                        readableItem("files-title") { SectionHeader("Files") }
                        readableItem("files") {
                            val st = x.statistics
                            DetailGroup(
                                listOfNotNull(
                                    d.profile?.let { DetailRow("Quality profile", it, Icons.Rounded.Tune) },
                                    x.path?.takeIf { it.isNotBlank() }?.let { DetailRow("Path", it, Icons.Rounded.Folder) },
                                    st?.takeIf { it.sizeOnDisk > 0 }?.let { stats ->
                                        DetailRow(
                                            "Size on disk",
                                            listOfNotNull(bytes(stats.sizeOnDisk), stats.episodeCount.takeIf { it > 0 }?.let { "${stats.episodeFileCount} of $it episodes" }).joinToString(" · "),
                                            Icons.Rounded.Storage,
                                        )
                                    },
                                    x.ratings?.best?.let { r -> DetailRow("Rating", String.format(Locale.getDefault(), "%.1f", r), Icons.Rounded.Star) },
                                ),
                            )
                        }
                        val seasons = x.seasons.sortedWith(compareBy<ArrSeason> { it.seasonNumber == 0 }.thenByDescending { it.seasonNumber })
                        val bySeason = d.episodes.groupBy { it.seasonNumber }
                        if (seasons.isNotEmpty()) readableItem("seasons-title") { SectionHeader("Seasons", Modifier.padding(top = Spacing.s)) }
                        seasons.forEachIndexed { index, season ->
                            val n = season.seasonNumber
                            val eps = bySeason[n].orEmpty().sortedBy { it.episodeNumber }
                            val open = n in expanded
                            item("s$n", contentType = "season") {
                                CenteredContent(Modifier.animateItem()) {
                                    SeasonRow(
                                        season, eps, open,
                                        shape = segmentShape(index, seasons.size),
                                        modifier = Modifier.padding(horizontal = Spacing.l).padding(top = if (index == 0) 0.dp else Spacing.segmentGap),
                                        onToggleOpen = { expanded = if (open) expanded - n else expanded + n },
                                        onToggleMonitored = { toggleSeason(n, !season.monitored) },
                                        searching = busy["season-$n"] == true,
                                        onSearch = { busyAction("season-$n", "Searching ${seasonName(n).lowercase()}") { LibraryApi.searchSeason(service, id, n) } },
                                        onInteractive = { interactive(seasonName(n), seasonNumber = n) },
                                    )
                                }
                            }
                            if (open) {
                                if (eps.isEmpty()) item("s$n-empty") {
                                    CenteredContent(Modifier.animateItem()) {
                                        Text(
                                            "No episodes yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = Spacing.xxl, vertical = Spacing.m),
                                        )
                                    }
                                }
                                items(eps, key = { "e${it.id}" }, contentType = { "episode" }) { e ->
                                    CenteredContent(Modifier.animateItem()) {
                                        EpisodeRow(
                                            e, d.files[e.episodeFileId],
                                            modifier = Modifier.padding(horizontal = Spacing.l).padding(top = Spacing.segmentGap),
                                            seasonMonitored = season.monitored,
                                            showOverview = e.id in openEpisodes,
                                            onClick = { openEpisodes = if (e.id in openEpisodes) openEpisodes - e.id else openEpisodes + e.id },
                                            onToggleMonitored = { toggleEpisode(e) },
                                            searching = busy["ep-${e.id}"] == true,
                                            onSearch = { busyAction("ep-${e.id}", "Searching S${pad(e.seasonNumber)}E${pad(e.episodeNumber)}") { LibraryApi.searchEpisodes(service, listOf(e.id)) } },
                                            onInteractive = { interactive("S${pad(e.seasonNumber)}E${pad(e.episodeNumber)}", episodeId = e.id) },
                                        )
                                    }
                                }
                                item("s$n-end") { Spacer(Modifier.animateItem().height(Spacing.s)) }
                            }
                        }
                        readableItem("info-title") { SectionHeader("Details", Modifier.padding(top = Spacing.s)) }
                        readableItem("info") {
                            InfoCard(
                                listOf(
                                    "Status" to seriesStatusLabel(x.status),
                                    "Network" to x.network,
                                    "Type" to x.seriesType?.takeIf { it != "standard" && it.isNotBlank() }?.replaceFirstChar { c -> c.titlecase() },
                                    "Certification" to x.certification,
                                    "Next episode" to x.nextAiring?.let { "${dateTime(it)} (${relative(it)})" },
                                    "Previous episode" to x.previousAiring?.let { dateTime(it) },
                                    "First aired" to x.firstAired?.let { date(it) },
                                    "Added" to x.added?.let { date(it) },
                                    "Server" to service.name,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (seasonPass && x != null && d != null) {
        SeasonPassSheet(service, x, d.episodes, onDismiss = { seasonPass = false }, onSave = ::saveSeasonPass)
    }

    if (confirmDelete) {
        DeleteDialog(title, "series", onConfirm = { files ->
            busyAction("delete", "Deleted $title") {
                LibraryApi.deleteSeries(service, id, files)
                LibraryStore.removed(key)
                nav.backFrom(entry)
            }
        }, onDismiss = { confirmDelete = false })
    }
}

private fun seriesStatusLabel(s: String?): String? = when (s?.lowercase()) {
    "continuing" -> "Continuing"
    "ended" -> "Ended"
    "upcoming" -> "Upcoming"
    "deleted" -> "Removed from TVDB"
    null, "" -> null
    else -> s.replaceFirstChar { it.titlecase() }
}

private fun seasonName(n: Int) = if (n == 0) "Specials" else "Season $n"

@Composable
private fun SeasonRow(
    season: ArrSeason,
    episodes: List<ArrEpisode>,
    open: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    onToggleOpen: () -> Unit,
    onToggleMonitored: () -> Unit,
    searching: Boolean,
    onSearch: () -> Unit,
    onInteractive: () -> Unit,
) {
    val st = season.statistics
    val now = Instant.now()
    val have = st?.episodeFileCount ?: episodes.count { it.hasFile }
    val total = st?.episodeCount ?: episodes.count { it.hasFile || (parseInstant(it.airDateUtc)?.isBefore(now) == true && it.monitored) }
    val all = st?.totalEpisodeCount?.takeIf { it > 0 } ?: episodes.size
    val size = st?.sizeOnDisk ?: 0
    val rotation by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    val cs = MaterialTheme.colorScheme
    // Segmented row (mockup groups): number in a 40 dp circle, "Season 2", "8 of 10 episodes · 12 GB", a thin
    // completion bar; actions on the end.
    Surface(shape = shape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggleOpen).padding(start = Spacing.l, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val complete = total > 0 && have >= total
            Box(
                Modifier.size(AppSizes.rowLeading).clip(CircleShape).background(cs.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (complete) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                else Text(if (season.seasonNumber == 0) "SP" else "${season.seasonNumber}", style = MaterialTheme.typography.rowTitle, color = cs.onSurfaceVariant)
            }
            Column(Modifier.weight(1f).padding(start = Spacing.rowIconGap)) {
                Text(seasonName(season.seasonNumber), style = MaterialTheme.typography.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        if (all == 0) "No episodes yet" else if (total > 0) "$have of $total episodes" else plural(all, "episode"),
                        if (size > 0) bytes(size) else null,
                        if (!season.monitored) "Not monitored" else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (total > 0 && !complete) {
                    Spacer(Modifier.height(Spacing.s))
                    TransferProgress(have.toFloat() / total, active = false, color = if (season.monitored) cs.primary else cs.outline)
                }
            }
            IconButton(onClick = onToggleMonitored) {
                Icon(if (season.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (season.monitored) "Stop monitoring season" else "Monitor season", tint = if (season.monitored) cs.primary else cs.onSurfaceVariant)
            }
            IconButton(onClick = onSearch, enabled = !searching) {
                if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Search, "Search season")
            }
            RowMenu("More for ${seasonName(season.seasonNumber).lowercase()}", onInteractive)
            Icon(Icons.Rounded.ExpandMore, if (open) "Collapse" else "Expand", Modifier.padding(end = Spacing.s).rotate(rotation), tint = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun EpisodeRow(
    e: ArrEpisode,
    file: ArrEpisodeFile?,
    modifier: Modifier = Modifier,
    seasonMonitored: Boolean,
    showOverview: Boolean,
    onClick: () -> Unit,
    onToggleMonitored: () -> Unit,
    searching: Boolean,
    onSearch: () -> Unit,
    onInteractive: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val air = parseInstant(e.airDateUtc)
    val aired = air != null && air.isBefore(Instant.now())
    val (stateText, stateColor) = when {
        // Calm when it's fine; colour only for problems.
        e.hasFile -> (listOfNotNull(file?.quality?.quality?.name, file?.size?.takeIf { it > 0 }?.let { bytes(it) }).joinToString(" · ").ifEmpty { "Downloaded" }) to cs.onSurfaceVariant
        !aired -> "Not aired" to cs.onSurfaceVariant
        e.monitored && seasonMonitored -> "Missing" to cs.error
        else -> "Not downloaded" to cs.onSurfaceVariant
    }
    val airText = when {
        air == null -> "TBA"
        aired -> date(e.airDateUtc)
        else -> "${date(e.airDateUtc)} (${relative(air)})"
    }
    Surface(shape = EpisodeShape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = Spacing.l, end = Spacing.xs, top = Spacing.s, bottom = Spacing.s),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = AppShapes.pill,
                color = if (e.hasFile) cs.primaryContainer else cs.surfaceContainerHigh,
                contentColor = if (e.hasFile) cs.onPrimaryContainer else cs.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.xs).widthIn(min = 40.dp),
            ) {
                Text("${e.episodeNumber}", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.s))
            }
            Column(Modifier.weight(1f).padding(start = Spacing.rowIconGap, top = Spacing.xxs)) {
                Text(e.title?.takeIf { it.isNotBlank() } ?: "Episode ${e.episodeNumber}", style = MaterialTheme.typography.rowTitle, maxLines = if (showOverview) 4 else 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(airText, style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, maxLines = 1)
                    Text(" · ", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant)
                    Text(stateText, style = MaterialTheme.typography.rowMeta, color = stateColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                if (showOverview) {
                    Spacer(Modifier.height(Spacing.xs))
                    Text(e.overview?.takeIf { it.isNotBlank() } ?: "No description.", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant)
                }
            }
            IconButton(onClick = onToggleMonitored) {
                Icon(if (e.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (e.monitored) "Stop monitoring episode" else "Monitor episode", tint = if (e.monitored) cs.primary else cs.onSurfaceVariant)
            }
            IconButton(onClick = onSearch, enabled = !searching) {
                if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Search, "Search episode")
            }
            RowMenu("More for episode ${e.episodeNumber}", onInteractive)
        }
    }
}

/** ⋮ on a season / episode row: "Interactive search" (pick a release by hand). */
@Composable
private fun RowMenu(description: String, onInteractive: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, description, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Interactive search") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ManageSearch, null) },
                onClick = { open = false; onInteractive() },
            )
        }
    }
}
