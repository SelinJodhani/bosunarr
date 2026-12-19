package app.bosunarr.feature.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.ui.draw.clip
import app.bosunarr.feature.library.DetailGroup
import app.bosunarr.feature.library.DetailRow
import app.bosunarr.feature.library.heroStatus
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.library.DetailScaffold
import app.bosunarr.feature.library.ExpandableText
import app.bosunarr.feature.library.HeaderHeight
import app.bosunarr.feature.library.HeroIconAction
import app.bosunarr.feature.library.HeroPrimaryAction
import app.bosunarr.feature.library.HeroToggleAction
import app.bosunarr.feature.library.InfoCard
import app.bosunarr.feature.library.LibStatus
import app.bosunarr.feature.library.readableItem
import app.bosunarr.feature.library.releaseDate
import app.bosunarr.feature.library.runAction
import app.bosunarr.nav.ArtistRoute
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.back
import app.bosunarr.ui.design.CenteredContent
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.HeroHeader
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.date
import app.bosunarr.ui.common.rememberLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlbumScreen(nav: NavController, service: ServiceConfig, id: Int) {
    val loader = rememberLoader("album:${service.id}:$id") { MusicApi.album(service, id) }
    val state = loader.state
    val d = state.value
    val snackbar = LocalSnackbar.current
    val list = rememberLazyListState()
    val busy = remember { mutableStateMapOf<String, Boolean>() }

    val al = d?.album
    val artist = d?.artist
    val title = al?.title.orEmpty()
    val hero = al?.let { a ->
        val st = a.statistics
        val want = st?.trackCount?.takeIf { it > 0 } ?: st?.totalTrackCount ?: 0
        when (val status = albumStatus(a)) {
            LibStatus.Downloaded -> heroStatus(status, d?.files?.values?.firstNotNullOfOrNull { it.quality?.quality?.name })
            LibStatus.Partial -> if (want > 0) "${st?.trackFileCount ?: 0} of $want tracks" to StatusKind.Warning else heroStatus(status)
            else -> heroStatus(status)
        }
    }

    fun busyAction(tag: String, success: String?, block: suspend () -> Unit) {
        if (busy[tag] == true) return
        busy[tag] = true
        runAction(snackbar, success, onDone = { busy.remove(tag) }, block = block)
    }

    fun toggleMonitored() {
        val cur = al ?: return
        val to = !cur.monitored
        loader.mutate { it.copy(album = it.album.copy(monitored = to)) }
        runAction(snackbar, null, onError = { loader.mutate { it.copy(album = it.album.copy(monitored = !to)) } }) {
            MusicApi.setAlbumsMonitored(service, listOf(id), to)
        }
    }

    fun openArtist() {
        val aid = artist?.id ?: al?.artistId ?: return
        if (aid <= 0) return
        // Came from the artist: go back to it instead of stacking another copy.
        val prev = nav.previousBackStackEntry
        if (prev != null && prev.destination.hasRoute<ArtistRoute>() && runCatching { prev.toRoute<ArtistRoute>() }.getOrNull()?.let { it.id == aid && it.serviceId == service.id } == true) nav.back()
        else nav.navigate(ArtistRoute(service.id, aid))
    }

    val uri = LocalUriHandler.current
    DetailScaffold(
        title, list, onBack = { nav.back() },
        menu = if (al == null) null else { close ->
            al.foreignAlbumId?.takeIf { it.isNotBlank() }?.let { mbid ->
                DropdownMenuItem(
                    text = { Text("Open in ${service.name}") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    onClick = { close(); runCatching { uri.openUri("${app.client.baseUrl(service).trimEnd('/')}/album/$mbid") } },
                )
            }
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
                    HeroHeader(
                        service,
                        backdropPath = artist?.let { artistFanart(service, it) },
                        posterPath = al?.let { albumCover(service, it.images, it.id) },
                        title = title,
                        kind = MediaKind.Music,
                        backdropHeight = HeaderHeight,
                        metadata = listOfNotNull(
                            artist?.artistName?.takeIf { it.isNotBlank() },
                            al?.releaseDate?.take(4)?.takeIf { it.length == 4 && it != "0001" },
                            al?.albumType?.takeIf { it.isNotBlank() },
                            al?.let { albumLength(it.duration) }?.takeIf { it.isNotEmpty() },
                        ).joinToString(" · ").ifEmpty { null },
                        status = hero?.first,
                        statusKind = hero?.second ?: StatusKind.Neutral,
                        actions = {
                            if (al != null) {
                                HeroPrimaryAction(
                                    Icons.Rounded.Search, "Search",
                                    { busyAction("search", "Searching for ${al.title}") { MusicApi.searchAlbums(service, listOf(id)) } },
                                    busy = busy["search"] == true,
                                    modifier = Modifier.weight(1f),
                                )
                                HeroToggleAction(
                                    if (al.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    if (al.monitored) "Monitored" else "Not monitored",
                                    checked = al.monitored, onToggle = ::toggleMonitored,
                                )
                                HeroIconAction(Icons.Rounded.Refresh, "Refresh album", {
                                    busyAction("refresh", "Refreshing album") {
                                        MusicApi.refreshAlbum(service, id)
                                        app.scope.launch(Dispatchers.Main) { delay(5000); loader.refresh() }
                                    }
                                }, busy = busy["refresh"] == true)
                                if ((artist?.id ?: al.artistId) > 0) HeroIconAction(Icons.Rounded.Person, "Open artist", ::openArtist)
                            }
                        },
                    )
                }
                when {
                    d == null && state.error != null -> item("error") { ErrorState(state.error, Modifier.fillParentMaxSize(), onRetry = { loader.refresh() }) }
                    d == null || al == null -> item("loading") { LoadingState() }
                    else -> {
                        val st = al.statistics
                        val want = st?.trackCount?.takeIf { it > 0 } ?: st?.totalTrackCount ?: d.tracks.size
                        val have = st?.trackFileCount ?: d.tracks.count { it.hasFile }
                        if (!al.overview.isNullOrBlank()) readableItem("overview") {
                            ExpandableText(al.overview, Modifier.padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.l).fillMaxWidth())
                        }
                        val size = st?.sizeOnDisk ?: 0L
                        val fileRows = listOfNotNull(
                            if (want > 0 || size > 0) DetailRow(
                                "Size on disk",
                                listOfNotNull(
                                    size.takeIf { it > 0 }?.let { bytes(it) },
                                    want.takeIf { it > 0 }?.let { "$have of $it tracks" },
                                ).joinToString(" · "),
                                Icons.Rounded.Storage,
                            ) else null,
                            al.ratings?.value?.takeIf { it > 0 }?.let { DetailRow("Rating", String.format(Locale.getDefault(), "%.1f", it), Icons.Rounded.Star) },
                        )
                        if (fileRows.isNotEmpty()) {
                            readableItem("files-title") { SectionHeader("Files", Modifier.padding(top = Spacing.s)) }
                            readableItem("files") { DetailGroup(fileRows) }
                        }
                        val discs = d.tracks.groupBy { it.mediumNumber }
                        readableItem("tracks-title") { SectionHeader("Tracks", Modifier.padding(top = Spacing.s)) }
                        if (d.tracks.isEmpty()) readableItem("tracks-empty") {
                            Text("No tracks listed yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
                        }
                        discs.forEach { (disc, tracks) ->
                            if (discs.size > 1) readableItem("disc$disc") {
                                Text("Disc $disc", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Spacing.xl, top = Spacing.m, bottom = Spacing.xs))
                            }
                            itemsIndexed(tracks, key = { _, t -> "t${t.id}" }, contentType = { _, _ -> "track" }) { index, t ->
                                CenteredContent {
                                    TrackRow(
                                        t, d.files[t.trackFileId],
                                        shape = segmentShape(index, tracks.size),
                                        modifier = Modifier.padding(horizontal = Spacing.l).padding(top = if (index == 0) 0.dp else Spacing.segmentGap),
                                    )
                                }
                            }
                        }
                        readableItem("info-title") { SectionHeader("Details", Modifier.padding(top = Spacing.l)) }
                        readableItem("info") {
                            InfoCard(
                                listOf(
                                    "Released" to al.releaseDate?.let { releaseDate(it) },
                                    "Genres" to al.genres.take(4).joinToString(", "),
                                    "Discs" to al.mediumCount.takeIf { it > 1 }?.toString(),
                                    "Server" to service.name,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRow(t: LidarrTrack, file: LidarrTrackFile?, shape: Shape, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = shape, color = cs.surfaceContainer, modifier = modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.rowIconGap)) {
        Box(Modifier.size(AppSizes.rowLeading).clip(CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Text(
                t.trackNumber?.takeIf { it.isNotBlank() } ?: t.absoluteTrackNumber.takeIf { it > 0 }?.toString().orEmpty(),
                style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(t.title?.takeIf { it.isNotBlank() } ?: "Track ${t.absoluteTrackNumber}", style = MaterialTheme.typography.rowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(
                trackLength(t.duration).takeIf { it.isNotEmpty() },
                file?.quality?.quality?.name,
                file?.size?.takeIf { it > 0 }?.let { bytes(it) },
                file?.dateAdded?.let { "imported ${date(it)}" },
                if (t.explicit) "Explicit" else null,
            ).joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (t.hasFile) Icon(Icons.Rounded.CheckCircle, "Downloaded", tint = cs.primary, modifier = Modifier.size(20.dp))
    }
    }
}
