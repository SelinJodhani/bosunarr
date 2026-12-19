package app.bosunarr.feature.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import app.bosunarr.feature.library.DetailGroup
import app.bosunarr.feature.library.DetailRow
import app.bosunarr.feature.library.heroStatus
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.library.DeleteDialog
import app.bosunarr.feature.library.DetailScaffold
import app.bosunarr.feature.library.ExpandableText
import app.bosunarr.feature.library.HeaderHeight
import app.bosunarr.feature.library.HeroIconAction
import app.bosunarr.feature.library.HeroPrimaryAction
import app.bosunarr.feature.library.HeroToggleAction
import app.bosunarr.feature.library.InfoCard
import app.bosunarr.feature.library.LibKind
import app.bosunarr.feature.library.LibStatus
import app.bosunarr.feature.library.LibraryStore
import app.bosunarr.feature.library.backFrom
import app.bosunarr.feature.library.libKey
import app.bosunarr.feature.library.readableItem
import app.bosunarr.feature.library.releaseDate
import app.bosunarr.feature.library.runAction
import app.bosunarr.nav.AlbumRoute
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.back
import app.bosunarr.ui.design.CenteredContent
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.HeroHeader
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.date
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.rememberLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Album-type filter on the artist screen ("Album", "EP", "Single"…); null = all. */
private fun albumTypes(albums: List<LidarrAlbum>): List<String> {
    val order = listOf("Album", "EP", "Single", "Broadcast", "Other")
    return albums.mapNotNull { it.albumType?.takeIf { t -> t.isNotBlank() } }.distinct().sortedBy { order.indexOf(it).let { i -> if (i < 0) 99 else i } }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArtistScreen(nav: NavController, entry: NavBackStackEntry, service: ServiceConfig, id: Int) {
    val key = libKey(service.id, LibKind.Music, id)
    val loader = rememberLoader("artist:${service.id}:$id") { MusicApi.artist(service, id) }
    val state = loader.state
    val d = state.value
    val cached = remember(key) { LibraryStore.items[key] }
    val snackbar = LocalSnackbar.current
    val list = rememberLazyListState()
    val busy = remember { mutableStateMapOf<String, Boolean>() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var typeFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val a = d?.artist
    val title = a?.artistName ?: cached?.title ?: ""
    val hero = a?.let { ar ->
        val st = ar.statistics
        when (val status = artistStatus(ar)) {
            LibStatus.Partial -> if (st != null && st.trackCount > 0) "${st.trackFileCount} of ${st.trackCount} tracks" to StatusKind.Warning else heroStatus(status)
            LibStatus.Downloaded -> heroStatus(status, st?.trackFileCount?.takeIf { it > 0 }?.let { plural(it, "track") })
            else -> heroStatus(status)
        }
    }

    fun busyAction(tag: String, success: String?, block: suspend () -> Unit) {
        if (busy[tag] == true) return
        busy[tag] = true
        runAction(snackbar, success, onDone = { busy.remove(tag) }, block = block)
    }

    fun toggleArtist() {
        val cur = a ?: return
        val to = !cur.monitored
        loader.mutate { it.copy(artist = it.artist.copy(monitored = to)) }
        LibraryStore.setMonitored(key, to)
        runAction(snackbar, null, onError = {
            loader.mutate { it.copy(artist = it.artist.copy(monitored = !to)) }
            LibraryStore.setMonitored(key, !to)
        }) { MusicApi.setArtistMonitored(service, id, to) }
    }

    fun toggleAlbum(al: LidarrAlbum) {
        val to = !al.monitored
        loader.mutate { v -> v.copy(albums = v.albums.map { if (it.id == al.id) it.copy(monitored = to) else it }) }
        runAction(snackbar, null, onError = {
            loader.mutate { v -> v.copy(albums = v.albums.map { if (it.id == al.id) it.copy(monitored = !to) else it }) }
        }) {
            MusicApi.setAlbumsMonitored(service, listOf(al.id), to)
            loader.refresh() // the artist's statistics follow album monitoring
        }
    }

    val uri = LocalUriHandler.current
    DetailScaffold(
        title, list, onBack = { nav.back() },
        menu = if (a == null) null else { close ->
            a.foreignArtistId?.takeIf { it.isNotBlank() }?.let { mbid ->
                DropdownMenuItem(
                    text = { Text("Open in ${service.name}") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    onClick = { close(); runCatching { uri.openUri("${app.client.baseUrl(service).trimEnd('/')}/artist/$mbid") } },
                )
            }
            DropdownMenuItem(
                text = { Text("Delete artist…", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                enabled = busy["delete"] != true,
                onClick = { close(); confirmDelete = true },
            )
        },
    ) { p ->
        val pull = rememberPullToRefreshState()
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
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
                    val albumCount = a?.statistics?.albumCount?.takeIf { it > 0 } ?: cached?.albums?.takeIf { it > 0 }
                    HeroHeader(
                        service,
                        backdropPath = a?.let { artistFanart(service, it) },
                        posterPath = a?.let { artistPoster(service, it) } ?: cached?.poster,
                        title = title,
                        kind = MediaKind.Music,
                        backdropHeight = HeaderHeight,
                        metadata = listOfNotNull(
                            a?.artistType?.takeIf { it.isNotBlank() },
                            albumCount?.let { plural(it, "album") },
                            if (a?.ended == true || a?.status == "ended") "Ended" else null,
                            a?.disambiguation?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifEmpty { null },
                        status = hero?.first,
                        statusKind = hero?.second ?: StatusKind.Neutral,
                        actions = {
                            if (a != null) {
                                HeroPrimaryAction(
                                    Icons.Rounded.Search, "Search",
                                    { busyAction("search", "Searching for monitored albums") { MusicApi.searchArtist(service, id) } },
                                    busy = busy["search"] == true,
                                    modifier = Modifier.weight(1f),
                                )
                                HeroToggleAction(
                                    if (a.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    if (a.monitored) "Monitored" else "Not monitored",
                                    checked = a.monitored, onToggle = ::toggleArtist,
                                )
                                HeroIconAction(Icons.Rounded.Refresh, "Refresh and rescan", {
                                    busyAction("refresh", "Refreshing and rescanning") {
                                        MusicApi.refreshArtist(service, id)
                                        app.scope.launch(Dispatchers.Main) { delay(5000); loader.refresh() }
                                    }
                                }, busy = busy["refresh"] == true)
                            }
                        },
                    )
                }
                when {
                    d == null && state.error != null -> item("error") { ErrorState(state.error, Modifier.fillParentMaxSize(), onRetry = { loader.refresh() }) }
                    d == null || a == null -> item("loading") { LoadingState() }
                    else -> {
                        if (!a.overview.isNullOrBlank()) readableItem("overview") {
                            ExpandableText(a.overview, Modifier.padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.l).fillMaxWidth())
                        }
                        val st = a.statistics
                        val size = st?.sizeOnDisk ?: 0L
                        val fileRows = listOfNotNull(
                            d.profile?.let { DetailRow("Quality profile", it, Icons.Rounded.Tune) },
                            d.metadataProfile?.let { DetailRow("Metadata profile", it, Icons.Rounded.Tune) },
                            a.path?.takeIf { it.isNotBlank() }?.let { DetailRow("Path", it, Icons.Rounded.Folder) },
                            if (size > 0 || (st?.trackCount ?: 0) > 0) DetailRow(
                                "Size on disk",
                                listOfNotNull(
                                    size.takeIf { it > 0 }?.let { bytes(it) },
                                    st?.trackCount?.takeIf { it > 0 }?.let { "${st?.trackFileCount ?: 0} of $it tracks" },
                                ).joinToString(" · "),
                                Icons.Rounded.Storage,
                            ) else null,
                            a.ratings?.value?.takeIf { it > 0 }?.let { DetailRow("Rating", String.format(Locale.getDefault(), "%.1f", it), Icons.Rounded.Star) },
                        )
                        if (fileRows.isNotEmpty()) {
                            readableItem("files-title") { SectionHeader("Files", Modifier.padding(top = Spacing.s)) }
                            readableItem("files") { DetailGroup(fileRows) }
                        }
                        val types = albumTypes(d.albums)
                        val shown = d.albums.filter { typeFilter == null || it.albumType == typeFilter }
                        readableItem("albums-title") {
                            SectionHeader(
                                "Albums", Modifier.padding(top = Spacing.s),
                                supporting = if (d.albums.isEmpty()) null else plural(d.albums.size, "release"),
                            )
                        }
                        if (types.size > 1) readableItem("album-types") {
                            FilterChipRow(Modifier.padding(bottom = Spacing.xs)) {
                                types.forEach { t ->
                                    AppFilterChip(
                                        selected = typeFilter == t,
                                        onClick = { typeFilter = if (typeFilter == t) null else t },
                                        label = t,
                                    )
                                }
                            }
                        }
                        if (d.albums.isEmpty()) readableItem("albums-empty") {
                            Text(
                                "No albums yet. Lidarr's metadata profile decides which releases are listed.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                            )
                        }
                        itemsIndexed(shown, key = { _, al -> "al${al.id}" }, contentType = { _, _ -> "album" }) { index, al ->
                            CenteredContent(Modifier.animateItem()) {
                                AlbumRow(
                                    service, al,
                                    shape = segmentShape(index, shown.size),
                                    modifier = Modifier.padding(horizontal = Spacing.l).padding(top = if (index == 0) 0.dp else Spacing.segmentGap),
                                    artistMonitored = a.monitored,
                                    onClick = { nav.navigate(AlbumRoute(service.id, al.id)) },
                                    onToggleMonitored = { toggleAlbum(al) },
                                    searching = busy["al-${al.id}"] == true,
                                    onSearch = { busyAction("al-${al.id}", "Searching for ${al.title}") { MusicApi.searchAlbums(service, listOf(al.id)) } },
                                )
                            }
                        }
                        readableItem("info-title") { SectionHeader("Details", Modifier.padding(top = Spacing.l)) }
                        readableItem("info") {
                            InfoCard(
                                listOf(
                                    "Genres" to a.genres.take(6).joinToString(", ").ifEmpty { null },
                                    "New albums" to a.monitorNewItems?.let { MONITOR_NEW_LABELS[it] ?: it },
                                    "Added" to a.added?.let { date(it) },
                                    "Server" to service.name,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        DeleteDialog(title, "artist", onConfirm = { files ->
            busyAction("delete", "Deleted $title") {
                MusicApi.deleteArtist(service, id, files)
                LibraryStore.removed(key)
                nav.backFrom(entry)
            }
        }, onDismiss = { confirmDelete = false })
    }
}

@Composable
private fun AlbumRow(
    service: ServiceConfig,
    al: LidarrAlbum,
    shape: Shape,
    modifier: Modifier = Modifier,
    artistMonitored: Boolean,
    onClick: () -> Unit,
    onToggleMonitored: () -> Unit,
    searching: Boolean,
    onSearch: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val status = albumStatus(al)
    val percent = albumPercent(al)
    val effective = al.monitored && artistMonitored
    Surface(shape = shape, color = cs.surfaceContainer, modifier = modifier.fillMaxWidth()) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = Spacing.m, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SquareCover(service, albumCover(service, al.images, al.id), 56.dp, al.title, Modifier.alpha(if (effective) 1f else 0.55f))
        Column(Modifier.weight(1f).padding(horizontal = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(al.title, style = MaterialTheme.typography.rowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(
                al.releaseDate?.let { releaseDate(it) }?.takeIf { it.isNotBlank() },
                al.albumType?.takeIf { it.isNotBlank() && it != "Album" },
                al.statistics?.totalTrackCount?.takeIf { it > 0 }?.let { plural(it, "track") },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when {
                status == LibStatus.Upcoming -> Text("Not released yet", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant)
                percent != null && percent in 1..99 -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    TransferProgress(percent / 100f, active = false, modifier = Modifier.weight(1f), color = if (effective) cs.primary else cs.outline)
                    Text("$percent%", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant)
                }
                percent == 100 -> Text("Downloaded", style = MaterialTheme.typography.rowMeta, color = cs.primary)
                effective && status == LibStatus.Missing -> Text("Missing", style = MaterialTheme.typography.rowMeta, color = cs.error)
                !al.monitored -> Text("Not monitored", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant)
            }
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else IconButton(onClick = onSearch, enabled = al.monitored) { Icon(Icons.Rounded.Search, "Search for ${al.title}") }
        }
        IconButton(onClick = onToggleMonitored) {
            Icon(
                if (al.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                if (al.monitored) "Monitored, tap to stop monitoring" else "Not monitored, tap to monitor",
                tint = if (al.monitored) cs.primary else cs.onSurfaceVariant,
            )
        }
    }
    }
}
