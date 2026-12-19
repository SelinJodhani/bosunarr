package app.bosunarr.feature.services

import app.bosunarr.ui.art.SeaScene
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.dashboard.DiskSpace
import app.bosunarr.feature.dashboard.databaseLabel
import app.bosunarr.feature.dashboard.dedupeDisks
import app.bosunarr.feature.dashboard.healthTitle
import app.bosunarr.nav.ActivityRoute
import app.bosunarr.nav.AlbumRoute
import app.bosunarr.nav.ArtistRoute
import app.bosunarr.nav.LibraryRoute
import app.bosunarr.nav.MovieRoute
import app.bosunarr.nav.SeriesRoute
import app.bosunarr.net.ServiceException
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterCard
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.rowMeta
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.Color
import app.bosunarr.ui.theme.Spacing
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Shape
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/* ================================================================ API shapes */

@Serializable
private data class ArrStatus(
    val appName: String? = null,
    val version: String = "",
    val branch: String? = null,
    val startTime: String? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val isDocker: Boolean = false,
    val databaseType: String? = null,
)

@Serializable
private data class ArrHealth(val source: String? = null, val type: String? = null, val message: String? = null)

@Serializable
private data class RootFolder(val id: Int = 0, val path: String = "", val accessible: Boolean = true, val freeSpace: Long? = null)

@Serializable
private data class ArrQueueStatus(val totalCount: Int? = null, val count: Int? = null, val errors: Boolean = false, val warnings: Boolean = false)

@Serializable
private data class ArrCommand(
    val id: Int = 0,
    val name: String? = null,
    val commandName: String? = null,
    val status: String? = null,
    val queued: String? = null,
    val started: String? = null,
    val ended: String? = null,
    val trigger: String? = null,
)

@Serializable
private data class TotalOnly(val totalRecords: Int = 0)

@Serializable
private data class ArrHistoryPage(val totalRecords: Int = 0, val records: List<ArrHistory> = emptyList())

@Serializable
private data class ArrHistory(
    val id: Int = 0,
    val eventType: String = "",
    val date: String? = null,
    val sourceTitle: String? = null,
    val quality: QualityWrap? = null,
    val data: Map<String, String?> = emptyMap(),
    val seriesId: Int? = null,
    val movieId: Int? = null,
    val series: HSeries? = null,
    val episode: HEpisode? = null,
    val movie: HMovie? = null,
    // Lidarr
    val artistId: Int? = null,
    val albumId: Int? = null,
    val artist: HArtist? = null,
    val album: HAlbum? = null,
)

@Serializable
private data class QualityWrap(val quality: QualityName? = null)

@Serializable
private data class QualityName(val name: String? = null)

@Serializable
private data class HSeries(val id: Int = 0, val title: String = "", val images: List<ArrImage> = emptyList())

@Serializable
private data class HEpisode(val seasonNumber: Int = 0, val episodeNumber: Int = 0, val title: String? = null)

@Serializable
private data class HArtist(val id: Int = 0, val artistName: String = "", val images: List<ArrImage> = emptyList())

@Serializable
private data class HAlbum(val id: Int = 0, val title: String = "", val releaseDate: String? = null)

@Serializable
private data class HMovie(val id: Int = 0, val title: String = "", val year: Int = 0, val images: List<ArrImage> = emptyList())

/* ================================================================ models */

private data class ArrDisk(val path: String, val free: Long, val total: Long?, val rootFolder: Boolean, val accessible: Boolean)

private data class ArrTask(val id: Int, val name: String, val command: String?, val status: String, val at: String?)

private data class ArrOverview(
    val status: ArrStatus,
    val health: List<ArrHealth>,
    val disks: List<ArrDisk>,
    val queue: ArrQueueStatus?,
    val missing: Int?,
    val cutoff: Int?,
    val tasks: List<ArrTask>,
    val partial: List<String>,
)

/** Actions offered as buttons, with each arr's command name. */
private enum class ArrAction(val label: String, val sonarr: String, val radarr: String, val lidarr: String, val done: String, val confirm: String?) {
    Rss("RSS sync", "RssSync", "RssSync", "RssSync", "RSS sync started", null),
    Refresh("Refresh all", "RefreshSeries", "RefreshMovie", "RefreshArtist", "Refresh & scan started", null),
    Missing("Search missing", "MissingEpisodeSearch", "MissingMoviesSearch", "MissingAlbumSearch", "Searching for everything missing", "Search indexers for every monitored item that's missing? This can send a lot of queries to your indexers."),
    Backup("Back up", "Backup", "Backup", "Backup", "Backup started", null);

    fun command(type: ServiceType?) = when (type) {
        ServiceType.Sonarr -> sonarr
        ServiceType.Lidarr -> lidarr
        else -> radarr
    }
}

/** API root: Lidarr is on v1, Sonarr/Radarr/Whisparr on v3. */
private fun apiOf(s: ServiceConfig) = if (s.serviceType == ServiceType.Lidarr) "/api/v1" else "/api/v3"

private val COMMAND_LABELS = mapOf(
    "RssSync" to "RSS sync",
    "MissingEpisodeSearch" to "Search missing episodes",
    "MissingMoviesSearch" to "Search missing movies",
    "CutoffUnmetEpisodeSearch" to "Search cutoff unmet",
    "CutoffUnmetMoviesSearch" to "Search cutoff unmet",
    "RefreshSeries" to "Refresh & scan series",
    "RefreshMovie" to "Refresh & scan movies",
    "Backup" to "Backup",
    "DownloadedEpisodesScan" to "Scan downloaded episodes",
    "DownloadedMoviesScan" to "Scan downloaded movies",
    "EpisodeSearch" to "Episode search",
    "SeasonSearch" to "Season search",
    "SeriesSearch" to "Series search",
    "MoviesSearch" to "Movie search",
    "RenameFiles" to "Rename files",
    "RenameMovie" to "Rename movies",
    "RenameSeries" to "Rename series",
    "MissingAlbumSearch" to "Search missing albums",
    "CutoffUnmetAlbumSearch" to "Search cutoff unmet",
    "RefreshArtist" to "Refresh & scan artists",
    "RefreshAlbum" to "Refresh album",
    "ArtistSearch" to "Artist search",
    "AlbumSearch" to "Album search",
    "DownloadedAlbumsScan" to "Scan downloaded albums",
    "RenameArtist" to "Rename artists",
    "RetagArtist" to "Retag artists",
)

/**
 * Housekeeping the arr runs by itself every few minutes. Always hidden: some versions (Radarr 6.4) report them
 * as "manual" because reading the queue over the API triggers them.
 */
private val SCHEDULED = setOf(
    "RefreshMonitoredDownloads", "ProcessMonitoredDownloads", "MessagingCleanup", "Housekeeping", "CheckHealth",
    "ApplicationUpdateCheck", "ImportListSync", "CleanUpRecycleBin",
)

private fun commandLabel(c: ArrCommand) =
    COMMAND_LABELS[c.name] ?: c.commandName ?: (c.name ?: "Task").replace(Regex("([a-z])([A-Z])"), "$1 $2")

private fun instant(s: String?): Instant? = parseInstant(s)

/** Root folders first (with the total of the drive they live on), then drives that hold no root folder. */
private fun arrDisks(space: List<DiskSpace>, roots: List<RootFolder>): List<ArrDisk> {
    fun norm(p: String) = p.replace('\\', '/').trimEnd('/').lowercase()
    val used = mutableSetOf<String>()
    val out = roots.map { r ->
        val np = norm(r.path)
        val d = space.filter { val nd = norm(it.path); np == nd || np.startsWith("$nd/") || nd.isEmpty() }.maxByOrNull { norm(it.path).length }
        if (d != null) used += d.path
        ArrDisk(r.path, if (r.accessible) (r.freeSpace ?: d?.freeSpace ?: 0) else 0, if (r.accessible) d?.totalSpace else null, true, r.accessible)
    }
    val rest = dedupeDisks(space.filter { it.path !in used }).map { ArrDisk(it.path, it.free, it.total, false, true) }
    return out + rest
}

private suspend fun loadArrOverview(s: ServiceConfig): ArrOverview = coroutineScope {
    val c = app.client
    val api = apiOf(s)
    val status = async { c.get<ArrStatus>(s, "$api/system/status") }
    val health = async { runCatching { c.get<List<ArrHealth>>(s, "$api/health") } }
    val space = async { runCatching { c.get<List<DiskSpace>>(s, "$api/diskspace") } }
    val roots = async { runCatching { c.get<List<RootFolder>>(s, "$api/rootfolder") } }
    val queue = async { runCatching { c.get<ArrQueueStatus>(s, "$api/queue/status") } }
    val cmds = async { runCatching { c.get<List<ArrCommand>>(s, "$api/command") } }
    val missing = async { runCatching { c.get<TotalOnly>(s, "$api/wanted/missing?page=1&pageSize=1&monitored=true").totalRecords } }
    val cutoff = async { runCatching { c.get<TotalOnly>(s, "$api/wanted/cutoff?page=1&pageSize=1&monitored=true").totalRecords } }
    val st = status.await() // the screen is useless without it: let its error (bad key, unreachable) surface
    if (st.version.isBlank()) throw ServiceException("${s.name} gave an unexpected answer — is this really ${s.serviceType?.label}?")
    val partial = mutableListOf<String>()
    fun <T> Result<T>.or(name: String, fallback: T): T = getOrElse { partial += name; fallback }
    val now = System.currentTimeMillis()
    val tasks = cmds.await().or("tasks", emptyList())
        .filter { it.name !in SCHEDULED && (it.trigger == null || it.trigger == "manual") }
        .filter { it.status == "started" || it.status == "queued" || (instant(it.ended)?.let { e -> now - e.toEpochMilli() < 10 * 60_000 } == true) }
        .sortedByDescending { (instant(it.queued) ?: instant(it.started))?.toEpochMilli() ?: 0 }
        .distinctBy { it.name }
        .take(8)
        .map { ArrTask(it.id, commandLabel(it), it.name, it.status ?: "unknown", it.ended ?: it.started ?: it.queued) }
    ArrOverview(
        status = st,
        health = health.await().or("health", emptyList()).filter { !it.message.isNullOrBlank() }
            .sortedBy { when (it.type?.lowercase()) { "error" -> 0; "warning" -> 1; else -> 2 } },
        disks = arrDisks(space.await().or("disks", emptyList()), roots.await().or("root folders", emptyList())),
        queue = queue.await().or("queue", null),
        missing = missing.await().getOrNull(),
        cutoff = cutoff.await().getOrNull(),
        tasks = tasks,
        partial = partial,
    )
}

/* ================================================================ screen */

@Composable
fun ArrServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val overview = rememberHubLoader(hub, "svc:arr:${s.id}", refreshMs = 15_000) { loadArrOverview(s) }
    val version = overview.value?.status?.version
    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            TabbedBody(listOf("Overview", "History")) { tab ->
                when (tab) {
                    0 -> ArrOverviewTab(s, overview, nav)
                    else -> ArrHistoryTab(s, hub, nav)
                }
            }
        }
    }
}

@Composable
private fun ArrOverviewTab(s: ServiceConfig, loader: Loader<ArrOverview>, nav: NavController) {
    val sonarr = s.serviceType == ServiceType.Sonarr
    val lidarr = s.serviceType == ServiceType.Lidarr
    val runner = rememberActionRunner()
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val o = loader.value

    fun run(a: ArrAction) = runner.run("arr:${s.id}:${a.name}", success = a.done, after = {
        loader.refresh()
    }) {
        app.client.send(s, "${apiOf(s)}/command", "POST", buildJsonObject { put("name", a.command(s.serviceType)) })
        delay(600) // give the arr a moment so the refresh shows the task as queued
        null
    }

    val running = o?.tasks?.filter { it.status == "started" || it.status == "queued" }?.mapNotNull { it.command }?.toSet().orEmpty()
    // "Last run 2 h ago" from the recent tasks already loaded; "12 missing" from the overview counts.
    fun lastRun(command: String): String? =
        o?.tasks?.filter { it.command == command }?.mapNotNull { instant(it.at) }?.maxOrNull()?.let { "Last run ${relative(it)}" }
    val actions = ArrAction.entries.map { a ->
        val cmd = a.command(s.serviceType)
        ServiceAction(
            a.label,
            icon = when (a) {
                ArrAction.Rss -> Icons.Rounded.RssFeed
                ArrAction.Refresh -> Icons.Rounded.Refresh
                ArrAction.Missing -> Icons.Rounded.Search
                ArrAction.Backup -> Icons.Rounded.Backup
            },
            busy = runner.isBusy("arr:${s.id}:${a.name}") || cmd in running,
            supporting = when {
                cmd in running -> "Running now"
                a == ArrAction.Missing -> o?.missing?.let { if (it == 0) "Nothing missing" else "$it missing" } ?: lastRun(cmd)
                else -> lastRun(cmd)
            },
        ) { if (a.confirm != null) confirm = a.name else run(a) }
    } + listOfNotNull(
        if (s.serviceType != ServiceType.Whisparr) {
            ServiceAction(if (sonarr) "Series in Library" else if (lidarr) "Music in Library" else "Movies in Library", Icons.Rounded.VideoLibrary) {
                nav.navigateTab(LibraryRoute)
            }
        } else null,
    )

    CardList {
        item("stats") {
            // A load error shows once, in the System section below.
            if (o == null) { if (loader.state.error == null) ServiceStatsSkeleton(3) }
            else ServiceStats {
                val q = o.queue
                StatTile(
                    "In queue", q?.let { (it.totalCount ?: it.count ?: 0).toString() } ?: "—",
                    Modifier.weight(1f),
                    onClick = { nav.navigateTab(ActivityRoute) },
                    tint = when { q?.errors == true -> MaterialTheme.colorScheme.error; q?.warnings == true -> warnColor(); else -> MaterialTheme.colorScheme.onSurface },
                )
                StatTile("Missing", o.missing?.toString() ?: "—", Modifier.weight(1f))
                StatTile("Cutoff unmet", o.cutoff?.toString() ?: "—", Modifier.weight(1f))
            }
        }
        item("actions") { ActionGroup(actions) }
        item("health") {
            if (o == null) {
                Column {
                    SectionHeader("Health")
                    CardLoad(loader, placeholder = { SkeletonRows(1) }) {}
                }
            } else {
                HealthGroup(o.health.map { h -> HealthCheck(h.type, h.message.orEmpty(), source = healthTitle(h.source)) })
            }
        }
        if (o != null && o.disks.isNotEmpty()) item("disks") {
            StorageGroup(
                o.disks.map { d ->
                    DiskItem(d.path, d.free, d.total, note = when {
                        !d.accessible -> "Root folder not accessible"
                        else -> null
                    })
                },
            )
        }
        if (o != null && o.tasks.isNotEmpty()) item("tasks") {
            RowGroup("Recent tasks") {
                o.tasks.forEach { t -> item { shape -> TaskRow(t, shape) } }
            }
        }
        item("system") {
            ServiceSection("System") {
                CardLoad(loader, placeholder = { SkeletonRows(3) }) { ov ->
                    val st = ov.status
                    val os = listOfNotNull(st.osName?.replaceFirstChar { it.uppercase() }, st.osVersion).joinToString(" ")
                    InfoGroup(
                        listOfNotNull(
                            InfoItem("Version", listOfNotNull(st.version, st.branch?.takeIf { it.isNotBlank() }?.let { "($it branch)" }).joinToString(" ")),
                            instant(st.startTime)?.let { InfoItem("Running for", relative(it).removeSuffix(" ago")) },
                            if (os.isNotBlank()) InfoItem("Operating system", os + if (st.isDocker) " · Docker" else "") else null,
                            databaseLabel(st.databaseType)?.let { InfoItem("Database", it) },
                        ),
                    )
                    if (ov.partial.isNotEmpty()) InlineError("Couldn't load ${ov.partial.joinToString(", ")}", compact = true)
                }
            }
        }
    }

    val pending = confirm?.let { n -> ArrAction.entries.firstOrNull { it.name == n } }
    if (pending != null) {
        ConfirmDialog(
            title = "${pending.label}?",
            text = pending.confirm,
            confirm = pending.label,
            onConfirm = { run(pending) },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
private fun TaskRow(t: ArrTask, shape: Shape) {
    val (label, problem) = when (t.status) {
        "started" -> "Running" to false
        "queued" -> "Queued" to false
        "completed" -> "Done" to false
        "failed" -> "Failed" to true
        "aborted" -> "Stopped" to true
        "orphaned" -> "Interrupted" to true
        else -> t.status.replaceFirstChar { it.uppercase() } to false
    }
    // Calm by default: the status is part of the meta line; only problems get a pill.
    ServiceListRow(
        t.name,
        supporting = listOfNotNull(label.takeUnless { problem }, instant(t.at)?.let { relative(it) }).joinToString(" · ").ifBlank { null },
        leading = { RowIcon(Icons.Rounded.History) },
        trailing = if (problem) {
            { StatusPill(label, StatusKind.Error) }
        } else null,
        shape = shape,
    )
}

/* ================================================================ history */

private enum class HistoryFilter(val label: String) { All("All"), Grabbed("Grabbed"), Imported("Imported"), Failed("Failed") }

private data class HistoryRow(
    val key: String,
    val title: String,
    val subtitle: String?,
    val event: String,
    val tone: String,
    val source: String?,
    val quality: String?,
    val detail: String?,
    val at: Instant?,
    val poster: ImageRef?,
    val route: Any?,
)

private val EVENTS = mapOf(
    "grabbed" to ("Grabbed" to "grab"),
    "downloadFolderImported" to ("Imported" to "ok"),
    "seriesFolderImported" to ("Imported from folder" to "ok"),
    "movieFolderImported" to ("Imported from folder" to "ok"),
    "downloadFailed" to ("Download failed" to "error"),
    "episodeFileDeleted" to ("File deleted" to "other"),
    "movieFileDeleted" to ("File deleted" to "other"),
    "episodeFileRenamed" to ("File renamed" to "other"),
    "movieFileRenamed" to ("File renamed" to "other"),
    "downloadIgnored" to ("Ignored" to "other"),
    // Lidarr
    "trackFileImported" to ("Imported" to "ok"),
    "downloadImported" to ("Imported" to "ok"),
    "artistFolderImported" to ("Imported from folder" to "ok"),
    "albumImportIncomplete" to ("Import incomplete" to "error"),
    "trackFileDeleted" to ("File deleted" to "other"),
    "trackFileRenamed" to ("File renamed" to "other"),
    "trackFileRetagged" to ("File retagged" to "other"),
)

private val DELETE_REASONS = mapOf("Manual" to "Deleted manually", "MissingFromDisk" to "Missing from disk", "Upgrade" to "Replaced by an upgrade")

private fun historyDetail(h: ArrHistory): String? {
    val d = h.data
    val client = d["downloadClientName"]?.takeIf { it.isNotBlank() } ?: d["downloadClient"]?.takeIf { it.isNotBlank() }
    return when {
        h.eventType == "downloadFailed" || h.eventType == "downloadIgnored" ->
            d["message"]?.replace(Regex("^\\s*download (failed|ignored)\\s*[:.-]\\s*", RegexOption.IGNORE_CASE), "")?.trim()?.takeIf { it.isNotEmpty() }?.replaceFirstChar { it.uppercase() }
        h.eventType.endsWith("FileDeleted") -> d["reason"]?.let { DELETE_REASONS[it] ?: it }
        h.eventType == "grabbed" -> listOfNotNull(d["indexer"]?.takeIf { it.isNotBlank() }, client).joinToString(" → ").ifBlank { null }
        h.eventType.endsWith("Imported") -> client?.let { "From $it" }
        else -> null
    }
}

private suspend fun loadHistory(s: ServiceConfig, filter: HistoryFilter): List<HistoryRow> {
    if (s.serviceType == ServiceType.Lidarr) return loadLidarrHistory(s, filter)
    val sonarr = s.serviceType == ServiceType.Sonarr
    val include = if (sonarr) "includeSeries=true&includeEpisode=true" else "includeMovie=true"
    val ev = when (filter) {
        HistoryFilter.All -> ""
        HistoryFilter.Grabbed -> "&eventType=1"
        HistoryFilter.Failed -> "&eventType=4"
        HistoryFilter.Imported -> "&eventType=3&eventType=${if (sonarr) 2 else 7}"
    }
    val page = app.client.get<ArrHistoryPage>(s, "/api/v3/history?page=1&pageSize=30&sortKey=date&sortDirection=descending&$include$ev")
    return page.records.map { h ->
        val (label, tone) = EVENTS[h.eventType] ?: (h.eventType.replace(Regex("([a-z])([A-Z])"), "$1 $2").replaceFirstChar { it.uppercase() } to "other")
        val seriesId = h.seriesId ?: h.series?.id
        val movieId = h.movieId ?: h.movie?.id
        HistoryRow(
            key = "h:${h.id}",
            title = if (sonarr) h.series?.title ?: "Unknown series" else h.movie?.let { m -> m.title + if (m.year > 0) " (${m.year})" else "" } ?: "Unknown movie",
            subtitle = h.episode?.let { e -> episodeLabel(e.seasonNumber, e.episodeNumber, e.title) },
            event = label,
            tone = tone,
            source = h.sourceTitle,
            quality = h.quality?.quality?.name,
            detail = historyDetail(h),
            at = instant(h.date),
            poster = arrPoster(s, if (sonarr) h.series?.images else h.movie?.images, 250, ownerId = (if (sonarr) seriesId else movieId) ?: 0),
            route = if (sonarr) seriesId?.takeIf { it > 0 }?.let { SeriesRoute(s.id, it) } else movieId?.takeIf { it > 0 }?.let { MovieRoute(s.id, it) },
        )
    }
}

/** Lidarr v1 history: artist + album instead of series/movie; imports are trackFileImported (3) and downloadImported (8). */
private suspend fun loadLidarrHistory(s: ServiceConfig, filter: HistoryFilter): List<HistoryRow> {
    val ev = when (filter) {
        HistoryFilter.All -> ""
        HistoryFilter.Grabbed -> "&eventType=1"
        HistoryFilter.Failed -> "&eventType=4"
        HistoryFilter.Imported -> "&eventType=8&eventType=3"
    }
    val page = app.client.get<ArrHistoryPage>(s, "/api/v1/history?page=1&pageSize=30&sortKey=date&sortDirection=descending&includeArtist=true&includeAlbum=true$ev")
    return page.records.map { h ->
        val (label, tone) = EVENTS[h.eventType] ?: (h.eventType.replace(Regex("([a-z])([A-Z])"), "$1 $2").replaceFirstChar { it.uppercase() } to "other")
        val artistId = h.artistId ?: h.artist?.id
        val albumId = h.albumId ?: h.album?.id
        HistoryRow(
            key = "h:${h.id}",
            title = h.artist?.artistName?.takeIf { it.isNotBlank() } ?: "Unknown artist",
            subtitle = h.album?.title?.takeIf { it.isNotBlank() },
            event = label,
            tone = tone,
            source = h.sourceTitle,
            quality = h.quality?.quality?.name,
            detail = historyDetail(h),
            at = instant(h.date),
            poster = arrPoster(s, h.artist?.images, 250, ownerId = artistId ?: 0),
            route = albumId?.takeIf { it > 0 }?.let { AlbumRoute(s.id, it) } ?: artistId?.takeIf { it > 0 }?.let { ArtistRoute(s.id, it) },
        )
    }
}

@Composable
private fun ArrHistoryTab(s: ServiceConfig, hub: RefreshHub, nav: NavController) {
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.All) }
    val loader = rememberHubLoader(hub, "svc:arr:${s.id}:history:${filter.name}") { loadHistory(s, filter) }
    ServiceRowList {
        item("filters") {
            FilterChipRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs)) {
                HistoryFilter.entries.forEach { f ->
                    AppFilterChip(selected = filter == f, onClick = { filter = f }, label = f.label)
                }
            }
        }
        val st = loader.state
        val rows = st.value
        when {
            rows != null -> {
                if (st.error != null) item("err") { InlineError(st.error, compact = true) }
                if (rows.isEmpty()) item("empty") { EmptyState(Icons.Rounded.History, "Nothing logged yet", Modifier.fillParentMaxSize(), hint = if (filter == HistoryFilter.All) "Grabs, imports and failures show up here." else "No ${filter.label.lowercase()} events recently.", scene = SeaScene.Logbook) }
                itemsIndexed(rows, key = { _, it -> it.key }) { i, r ->
                    HistoryItemRow(s, r, nav, segmentShape(i, rows.size), Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.segmentGap))
                }
            }
            st.error != null -> item("err") { InlineError(st.error, onRetry = { loader.refresh() }) }
            else -> item("skeleton") { SkeletonRows(6) }
        }
    }
}

/** One history event as a segmented row: poster thumb, title, "Imported · Bluray-1080p · 2 h ago"; failures in the error colour. */
@Composable
private fun HistoryItemRow(s: ServiceConfig, r: HistoryRow, nav: NavController, shape: Shape, modifier: Modifier = Modifier) {
    val route = r.route
    val kind = when (s.serviceType) {
        ServiceType.Lidarr -> MediaKind.Music
        ServiceType.Sonarr -> MediaKind.Series
        else -> MediaKind.Movie
    }
    val problem = r.tone == "error"
    ServiceListRow(
        listOfNotNull(r.title, r.subtitle).joinToString(" · "),
        modifier = modifier,
        supporting = listOfNotNull(r.event, r.quality, r.at?.let { relative(it) }).joinToString(" · "),
        supportingColor = if (problem) MaterialTheme.colorScheme.error else Color.Unspecified,
        onClick = if (route != null) ({ nav.navigate(route) }) else null,
        leading = { PosterThumb(r.poster?.service ?: s, r.poster?.path, kind = kind) },
        shape = shape,
        below = {
            val extra = listOfNotNull(r.detail, r.source).joinToString(" · ")
            if (extra.isNotBlank()) {
                Text(extra, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

private fun toneKind(tone: String): StatusKind = when (tone) {
    "grab" -> StatusKind.Info
    "ok" -> StatusKind.Online
    "error" -> StatusKind.Error
    else -> StatusKind.Neutral
}
