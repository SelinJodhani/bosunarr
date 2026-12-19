package app.bosunarr.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.nav.ReleaseSearchRoute
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.date
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.runtime
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.HeroHeader
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MovieScreen(nav: NavController, entry: NavBackStackEntry, service: ServiceConfig, id: Int) {
    val key = libKey(service.id, LibKind.Movie, id)
    val loader = rememberLoader("movie:${service.id}:$id") { LibraryApi.movie(service, id) }
    val state = loader.state
    val d = state.value
    val cached = remember(key) { LibraryStore.items[key] }
    val snackbar = LocalSnackbar.current
    val list = rememberLazyListState()
    val busy = remember { mutableStateMapOf<String, Boolean>() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val m = d?.movie
    val title = m?.title ?: cached?.title ?: ""

    fun busyAction(tag: String, success: String?, block: suspend () -> Unit) {
        if (busy[tag] == true) return
        busy[tag] = true
        runAction(snackbar, success, onDone = { busy.remove(tag) }, block = block)
    }

    fun toggleMonitored() {
        val cur = m ?: return
        val to = !cur.monitored
        loader.mutate { it.copy(movie = it.movie.copy(monitored = to)) }
        LibraryStore.setMonitored(key, to)
        runAction(snackbar, null, onError = {
            loader.mutate { it.copy(movie = it.movie.copy(monitored = !to)) }
            LibraryStore.setMonitored(key, !to)
        }) { LibraryApi.setMovieMonitored(service, id, to) }
    }

    fun pickRelease() {
        val year = (m?.year ?: cached?.year)?.takeIf { it > 0 }?.toString()
        nav.navigate(ReleaseSearchRoute(service.id, title, year, movieId = id))
    }

    val uri = LocalUriHandler.current
    DetailScaffold(
        title, list, onBack = { nav.back() },
        menu = if (m == null) null else { close ->
            DropdownMenuItem(
                text = { Text("Interactive search") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ManageSearch, null) },
                onClick = { close(); pickRelease() },
            )
            m.titleSlug?.takeIf { it.isNotBlank() }?.let { slug ->
                DropdownMenuItem(
                    text = { Text("Open in ${service.name}") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                    onClick = { close(); runCatching { uri.openUri("${app.client.baseUrl(service).trimEnd('/')}/movie/$slug") } },
                )
            }
            DropdownMenuItem(
                text = { Text("Delete movie…", color = MaterialTheme.colorScheme.error) },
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
                    val hero = m?.let { heroStatus(movieStatus(it), it.movieFile?.quality?.quality?.name) }
                    HeroHeader(
                        service,
                        backdropPath = m?.let { arrImage(service, it.images, "fanart", ownerId = it.id) },
                        posterPath = m?.let { arrImage(service, it.images, "poster", 500, it.id) } ?: cached?.poster,
                        title = title,
                        kind = MediaKind.Movie,
                        backdropHeight = HeaderHeight,
                        // Mockup: "1963 · 1 h 53 min · Comedy, Mystery".
                        metadata = listOfNotNull(
                            (m?.year ?: cached?.year)?.takeIf { it > 0 }?.toString(),
                            m?.let { runtime(it.runtime) }?.takeIf { it.isNotEmpty() },
                            m?.genres?.take(2)?.joinToString(", ")?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifEmpty { null },
                        status = hero?.first,
                        statusKind = hero?.second ?: StatusKind.Neutral,
                        actions = {
                            if (m != null) {
                                // On disk: look for a better copy; otherwise search for one.
                                HeroPrimaryAction(
                                    if (m.hasFile) Icons.AutoMirrored.Rounded.ManageSearch else Icons.Rounded.Search,
                                    if (m.hasFile) "Find a better copy" else "Search",
                                    { busyAction("search", "Searching for ${m.title}") { LibraryApi.searchMovie(service, id) } },
                                    modifier = Modifier.weight(1f),
                                    busy = busy["search"] == true,
                                )
                                HeroToggleAction(
                                    if (m.monitored) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    if (m.monitored) "Monitored" else "Not monitored",
                                    checked = m.monitored, onToggle = ::toggleMonitored,
                                )
                                HeroIconAction(Icons.Rounded.Refresh, "Refresh and rescan", {
                                    busyAction("refresh", "Refreshing and rescanning") {
                                        LibraryApi.refreshMovie(service, id)
                                        app.scope.launch(Dispatchers.Main) { delay(5000); loader.refresh() }
                                    }
                                }, busy = busy["refresh"] == true)
                                HeroIconAction(Icons.AutoMirrored.Rounded.ManageSearch, "Pick a release", ::pickRelease)
                            }
                        },
                    )
                }
                when {
                    d == null && state.error != null -> item("error") { ErrorState(state.error, Modifier.fillParentMaxSize(), onRetry = { loader.refresh() }) }
                    d == null || m == null -> item("loading") { LoadingState() }
                    else -> {
                        if (!m.overview.isNullOrBlank()) readableItem("overview") {
                            ExpandableText(m.overview, Modifier.padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.l).fillMaxWidth())
                        }
                        // Mockup "File": the copy on disk, its quality profile and where it lives, as icon rows.
                        readableItem("file-title") { SectionHeader("File") }
                        readableItem("file") {
                            val f = m.movieFile
                            val mi = f?.mediaInfo
                            val channels = mi?.audioChannels?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f", it) }
                            val audio = listOfNotNull(mi?.audioCodec, channels).filter { it.isNotBlank() }.joinToString(" ")
                            DetailGroup(
                                listOfNotNull(
                                    f?.let {
                                        DetailRow(
                                            it.quality?.quality?.name ?: "On disk",
                                            supporting = listOfNotNull(
                                                mi?.videoCodec?.takeIf { c -> c.isNotBlank() },
                                                audio.takeIf { a -> a.isNotBlank() },
                                                it.size.takeIf { s -> s > 0 }?.let { s -> bytes(s) },
                                            ).joinToString(" · ").ifEmpty { null },
                                            icon = Icons.Rounded.Hd,
                                        )
                                    },
                                    d.profile?.let { DetailRow("Quality profile", it, Icons.Rounded.Tune) },
                                    m.path?.takeIf { it.isNotBlank() }?.let { DetailRow("Path", it, Icons.Rounded.Folder) },
                                    m.ratings?.best?.let { r ->
                                        DetailRow(
                                            "Rating",
                                            "${String.format(Locale.getDefault(), "%.1f", r)}${m.ratings.source?.let { " · $it" } ?: ""}",
                                            Icons.Rounded.Star,
                                        )
                                    },
                                ),
                            )
                        }
                        readableItem("info-title") { SectionHeader("Details", Modifier.padding(top = Spacing.s)) }
                        readableItem("info") {
                            val f = m.movieFile
                            val mi = f?.mediaInfo
                            InfoCard(
                                listOf(
                                    "Status" to releaseStatusLabel(m.status),
                                    "In cinemas" to m.inCinemas?.let { releaseDate(it) },
                                    "Digital" to m.digitalRelease?.let { releaseDate(it) },
                                    "Physical" to m.physicalRelease?.let { releaseDate(it) },
                                    "Available from" to releaseStatusLabel(m.minimumAvailability),
                                    "Certification" to m.certification,
                                    "Studio" to m.studio,
                                    "Added" to m.added?.let { date(it) },
                                    "Video" to listOfNotNull(mi?.resolution, mi?.videoDynamicRangeType?.takeIf { it.isNotBlank() }).filter { it.isNotBlank() }.joinToString(" · "),
                                    "Languages" to f?.languages?.mapNotNull { it.name }?.joinToString(", ")?.ifBlank { mi?.audioLanguages },
                                    "Subtitles" to mi?.subtitles,
                                    "Release group" to f?.releaseGroup,
                                    "Imported" to f?.dateAdded?.let { date(it) },
                                    "File" to f?.let { it.relativePath ?: it.path },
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
        DeleteDialog(title, "movie", onConfirm = { files ->
            busyAction("delete", "Deleted $title") {
                LibraryApi.deleteMovie(service, id, files)
                LibraryStore.removed(key)
                nav.backFrom(entry)
            }
        }, onDismiss = { confirmDelete = false })
    }
}

/** Release dates are calendar dates stored as UTC midnight: show the date part as-is, with "(in 3 days)" when ahead. */
fun releaseDate(iso: String): String {
    val day = runCatching { java.time.LocalDate.parse(iso.take(10)) }.getOrNull() ?: return date(iso)
    val text = day.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))
    val ahead = parseInstant(iso)?.isAfter(Instant.now()) == true
    return if (ahead) {
        val days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), day)
        "$text (${when { days <= 0L -> "today"; days == 1L -> "tomorrow"; else -> "in $days days" }})"
    } else text
}

private fun releaseStatusLabel(s: String?): String? = when (s) {
    null, "" -> null
    "tba" -> "TBA"
    "announced" -> "Announced"
    "inCinemas" -> "In cinemas"
    "released" -> "Released"
    "deleted" -> "Removed from TMDb"
    else -> s.replaceFirstChar { it.titlecase() }
}
