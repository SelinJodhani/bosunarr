package app.bosunarr.feature.services

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.rowMeta
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import app.bosunarr.net.isMediaBrowserId
import app.bosunarr.net.mediaBrowserLatestPath
import app.bosunarr.net.mediaBrowserLibrariesPath
import app.bosunarr.net.mediaBrowserList
import app.bosunarr.net.mediaBrowserPath
import app.bosunarr.net.mediaBrowserSessionsPath
import app.bosunarr.net.mediaBrowserUsersPath
import app.bosunarr.net.mediaBrowserUserImagePath
import app.bosunarr.ui.design.PersonAvatar
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.PosterCard
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/* ================================================================ API shapes */

/*
 * Jellyfin and Emby answer with the same shapes (Jellyfin forked Emby 3.5); the paths that differ come from
 * net/MediaBrowser.kt. Internal so the parsing is unit-tested against both servers' JSON.
 */

private const val TICKS = 10_000_000.0

@Serializable
internal data class JfInfo(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Version") val version: String? = null,
    @SerialName("OperatingSystemDisplayName") val os: String? = null,
    /** Newer servers leave the display name blank (it is deprecated); this one is always there. */
    @SerialName("OperatingSystem") val osName: String? = null,
    @SerialName("HasPendingRestart") val restartPending: Boolean = false,
    /** Emby only: Jellyfin deprecated this flag and never sets it, so it must not be read as "up to date". */
    @SerialName("HasUpdateAvailable") val updateAvailable: Boolean = false,
) {
    val osLabel: String? get() = os?.takeIf { it.isNotBlank() } ?: osName?.takeIf { it.isNotBlank() }
}

@Serializable
internal data class JfCounts(
    @SerialName("MovieCount") val movies: Int = 0,
    @SerialName("SeriesCount") val series: Int = 0,
    @SerialName("EpisodeCount") val episodes: Int = 0,
    @SerialName("AlbumCount") val albums: Int = 0,
    @SerialName("SongCount") val songs: Int = 0,
    @SerialName("BookCount") val books: Int = 0,
)

@Serializable
internal data class JfFolder(
    @SerialName("Name") val name: String? = null,
    @SerialName("ItemId") val itemId: String? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("RefreshStatus") val refreshStatus: String? = null,
    @SerialName("RefreshProgress") val refreshProgress: Double? = null,
)

@Serializable
private data class JfTotal(@SerialName("TotalRecordCount") val total: Int? = null)

@Serializable
internal data class JfPolicy(@SerialName("IsAdministrator") val admin: Boolean = false, @SerialName("IsDisabled") val disabled: Boolean = false)

@Serializable
internal data class JfUser(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String? = null,
    @SerialName("LastActivityDate") val lastActivity: String? = null,
    @SerialName("Policy") val policy: JfPolicy = JfPolicy(),
    /** Set only when the user has a profile picture. */
    @SerialName("PrimaryImageTag") val imageTag: String? = null,
)

/** [u]'s profile picture on [s], or null for none (see [mediaBrowserUserImagePath]). */
internal fun userImage(s: ServiceConfig, u: JfUser): String? = mediaBrowserUserImagePath(s, u.id, u.imageTag)

@Serializable
internal data class JfItem(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("ParentIndexNumber") val season: Int? = null,
    @SerialName("IndexNumber") val episode: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("ProductionYear") val year: Int? = null,
    @SerialName("DateCreated") val created: String? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("SeriesPrimaryImageTag") val seriesImageTag: String? = null,
    @SerialName("AlbumId") val albumId: String? = null,
    @SerialName("AlbumPrimaryImageTag") val albumImageTag: String? = null,
)

@Serializable
internal data class JfPlayState(
    @SerialName("PositionTicks") val position: Long? = null,
    @SerialName("IsPaused") val paused: Boolean = false,
    @SerialName("PlayMethod") val method: String? = null,
)

@Serializable
internal data class JfTranscode(
    @SerialName("IsVideoDirect") val videoDirect: Boolean? = null,
    @SerialName("IsAudioDirect") val audioDirect: Boolean? = null,
    @SerialName("VideoCodec") val videoCodec: String? = null,
    @SerialName("AudioCodec") val audioCodec: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("Bitrate") val bitrate: Long? = null,
    /** Array in 10.9+ (and Emby), comma-separated string before. */
    @SerialName("TranscodeReasons") val reasons: JsonElement? = null,
    /** Jellyfin only. */
    @SerialName("HardwareAccelerationType") val hwAccel: String? = null,
    /** Emby only: whether its video encoder/decoder runs on hardware, and which acceleration it uses. */
    @SerialName("VideoEncoderIsHardware") val encoderIsHardware: Boolean? = null,
    @SerialName("VideoEncoderHwAccel") val encoderHwAccel: String? = null,
    @SerialName("VideoDecoderIsHardware") val decoderIsHardware: Boolean? = null,
    @SerialName("VideoDecoderHwAccel") val decoderHwAccel: String? = null,
)

@Serializable
internal data class JfSession(
    @SerialName("Id") val id: String = "",
    @SerialName("UserName") val user: String? = null,
    @SerialName("Client") val client: String? = null,
    @SerialName("DeviceName") val device: String? = null,
    @SerialName("NowPlayingItem") val item: JfItem? = null,
    @SerialName("PlayState") val playState: JfPlayState = JfPlayState(),
    @SerialName("TranscodingInfo") val transcoding: JfTranscode? = null,
)

/* ================================================================ loaders */

private data class JfLibrary(val id: String, val name: String, val kind: String, val count: Int?, val scanning: Boolean, val progress: Double?)

private data class JfOverview(val info: JfInfo, val counts: JfCounts?, val libraries: List<JfLibrary>)

private val LIB_TYPES = mapOf(
    "movies" to "Movie", "tvshows" to "Series", "music" to "MusicAlbum", "musicvideos" to "MusicVideo",
    "books" to "Book", "boxsets" to "BoxSet", "playlists" to "Playlist",
)

private suspend fun loadJfOverview(s: ServiceConfig): JfOverview = coroutineScope {
    val c = app.client
    val info = async { c.get<JfInfo>(s, mediaBrowserPath(s, "/System/Info")) }
    val counts = async { runCatching { c.get<JfCounts>(s, mediaBrowserPath(s, "/Items/Counts")) }.getOrNull() }
    val folders = async { runCatching { c.get(s, mediaBrowserLibrariesPath(s), mediaBrowserList(JfFolder.serializer())) }.getOrDefault(emptyList()) }
    val libs = folders.await().filter { isMediaBrowserId(it.itemId) }.map { f ->
        async {
            val type = LIB_TYPES[f.collectionType]
            val q = "ParentId=${f.itemId}&Recursive=true&Limit=0&EnableTotalRecordCount=true" + if (type != null) "&IncludeItemTypes=$type" else "&IsFolder=false"
            JfLibrary(
                id = f.itemId!!,
                name = f.name ?: "Library",
                kind = f.collectionType ?: "mixed",
                // A count is nice-to-have; don't fail the screen for it.
                count = runCatching { c.get<JfTotal>(s, mediaBrowserPath(s, "/Items?$q")).total }.getOrNull(),
                scanning = f.refreshStatus == "Active",
                progress = f.refreshProgress,
            )
        }
    }.awaitAll()
    JfOverview(info.await(), counts.await(), libs)
}

internal enum class PlayMethod(val label: String) { DirectPlay("Direct play"), DirectStream("Direct stream"), Transcode("Transcode") }

internal data class NowPlaying(
    val id: String,
    val user: String,
    val device: String,
    val title: String,
    val subtitle: String?,
    val poster: String?,
    val position: Double,
    val runtime: Double,
    val paused: Boolean,
    val method: PlayMethod,
    val detail: String?,
    val reasons: List<String>,
    val hwAccel: String?,
)

/** Which item carries the poster: the item itself, else its series/album. */
internal fun posterOf(s: ServiceConfig, it: JfItem): String? {
    val id = when {
        it.type == "Episode" || it.type == "Season" -> if (it.seriesImageTag != null) it.seriesId else if (it.imageTags["Primary"] != null) it.id else it.seriesId
        it.imageTags["Primary"] != null -> it.id
        it.albumImageTag != null -> it.albumId
        else -> null
    } ?: return null
    return mediaBrowserPath(s, "/Items/$id/Images/Primary?maxHeight=300")
}

/** "VideoCodecNotSupported" → "Video codec not supported". */
private fun humanize(reason: String): String {
    val words = reason.trim().replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1 $2").lowercase()
    return words.replaceFirstChar { it.uppercase() }
}

private fun JfSession.method(): PlayMethod = when (playState.method) {
    "Transcode" -> PlayMethod.Transcode
    "DirectStream" -> PlayMethod.DirectStream
    "DirectPlay" -> PlayMethod.DirectPlay
    else -> transcoding?.let { if (it.videoDirect == false || it.audioDirect == false) PlayMethod.Transcode else PlayMethod.DirectStream } ?: PlayMethod.DirectPlay
}

/** A playing session as a row, or null for an idle client (no NowPlayingItem). */
internal fun nowPlaying(s: ServiceConfig, x: JfSession): NowPlaying? {
    val it = x.item ?: return null
    val method = x.method()
    val t = x.transcoding
    val isEp = it.type == "Episode"
    val reasons = when (val r = t?.reasons) {
        is kotlinx.serialization.json.JsonArray -> r.mapNotNull { e -> (e as? JsonPrimitive)?.content }
        is JsonPrimitive -> r.content.split(',').filter { s2 -> s2.isNotBlank() }
        else -> emptyList()
    }
    return NowPlaying(
        id = x.id.ifBlank { "${x.user}:${it.id}" },
        user = x.user ?: "Someone",
        device = listOfNotNull(x.client, x.device).filter { d -> d.isNotBlank() }.joinToString(" · "),
        title = (if (isEp) it.seriesName else null) ?: it.name ?: "Unknown",
        subtitle = if (isEp) episodeLabel(it.season, it.episode, it.name) else it.year?.toString(),
        poster = posterOf(s, it),
        position = ((x.playState.position ?: 0) / TICKS).coerceAtLeast(0.0),
        runtime = ((it.runTimeTicks ?: 0) / TICKS).coerceAtLeast(0.0),
        paused = x.playState.paused,
        method = method,
        detail = if (t == null || method == PlayMethod.DirectPlay) null else listOfNotNull(
            if (t.videoDirect == true) "Video direct" else t.videoCodec?.let { c -> "Video → ${c.uppercase()}" } ?: "Video converted",
            if (t.audioDirect == true) "Audio direct" else t.audioCodec?.let { c -> "Audio → ${c.uppercase()}" } ?: "Audio converted",
            t.container?.uppercase(),
            t.bitrate?.takeIf { b -> b > 0 }?.let { b -> "%.1f Mbps".format(b / 1e6) },
        ).joinToString(" · "),
        reasons = if (method == PlayMethod.DirectPlay) emptyList() else reasons.map(::humanize),
        hwAccel = listOfNotNull(
            t?.hwAccel,
            t?.encoderHwAccel?.takeIf { t.encoderIsHardware != false },
            t?.decoderHwAccel?.takeIf { t.decoderIsHardware != false },
        ).firstOrNull { h -> h.isNotBlank() && !h.equals("none", true) },
    )
}

private suspend fun loadSessions(s: ServiceConfig): List<NowPlaying> =
    app.client.get<List<JfSession>>(s, mediaBrowserSessionsPath(s)).mapNotNull { nowPlaying(s, it) }

private data class LatestItem(val id: String, val title: String, val subtitle: String?, val poster: String?)

internal suspend fun loadUsers(s: ServiceConfig): List<JfUser> = app.client.get(s, mediaBrowserUsersPath(s), mediaBrowserList(JfUser.serializer()))

/** Whose view "latest media" comes from: the first enabled administrator, else any enabled user. */
internal fun pickAdmin(users: List<JfUser>): JfUser? =
    users.firstOrNull { it.policy.admin && !it.policy.disabled } ?: users.firstOrNull { !it.policy.disabled }

private suspend fun loadLatest(s: ServiceConfig): List<LatestItem> {
    val u = pickAdmin(loadUsers(s))?.takeIf { isMediaBrowserId(it.id) } ?: return emptyList()
    val items = app.client.get<List<JfItem>>(s, mediaBrowserLatestPath(s, u.id, "Limit=24&Fields=DateCreated&EnableImageTypes=Primary&GroupItems=true"))
    return items.filter { it.id.isNotBlank() }.distinctBy { it.id }.map {
        LatestItem(
            it.id,
            (if (it.type == "Episode") it.seriesName else null) ?: it.name ?: "Untitled",
            if (it.type == "Episode") it.name else it.year?.toString(),
            posterOf(s, it) ?: mediaBrowserPath(s, "/Items/${it.id}/Images/Primary?maxHeight=300"),
        )
    }
}

/* ================================================================ screen */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JellyfinServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val overview = rememberHubLoader(hub, "svc:jf:${s.id}", refreshMs = 30_000) { loadJfOverview(s) }
    val sessions = rememberHubLoader(hub, "svc:jf:${s.id}:sessions", refreshMs = 5_000, staleMs = 5_000) { loadSessions(s) }
    val latest = rememberHubLoader(hub, "svc:jf:${s.id}:latest", refreshMs = 5 * 60_000) { loadLatest(s) }
    val users = rememberHubLoader(hub, "svc:jf:${s.id}:users", refreshMs = 60_000) {
        loadUsers(s).sortedByDescending { it.lastActivity.orEmpty() }
    }
    val runner = rememberActionRunner()
    var confirmScan by rememberSaveable { mutableStateOf(false) }
    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            CardList {
                item("header") { ServiceHeader() }
                item("stats") {
                    // Errors show once, in the Libraries section below.
                    val c = overview.value?.counts
                    if (overview.value == null && overview.state.error == null) ServiceStatsSkeleton(3)
                    else if (c != null) ServiceStats {
                        StatTile("Movies", c.movies.toString(), Modifier.weight(1f))
                        StatTile("Series", c.series.toString(), Modifier.weight(1f))
                        StatTile("Episodes", c.episodes.toString(), Modifier.weight(1f))
                    }
                }
                item("actions") {
                    val libs = overview.value?.libraries
                    val scanning = libs?.count { it.scanning } ?: 0
                    ActionGroup(
                        listOf(
                            ServiceAction(
                                "Scan all libraries",
                                Icons.Rounded.Refresh,
                                busy = runner.isBusy("jf:${s.id}:scan"),
                                supporting = when {
                                    libs == null -> null
                                    scanning > 0 -> "${plural(scanning, "library", "libraries")} scanning"
                                    else -> plural(libs.size, "library", "libraries")
                                },
                            ) { confirmScan = true },
                        ),
                    )
                }
                overview.value?.let { o ->
                    item("health") {
                        val updateAvailable = o.info.updateAvailable && s.serviceType == ServiceType.Emby
                        HealthGroup(
                            listOfNotNull(
                                if (o.info.restartPending) HealthCheck("warning", "A restart is pending to finish applying changes") else null,
                                if (updateAvailable) HealthCheck("notice", "An update is available") else null,
                            ),
                        )
                    }
                }
                item("sessions") {
                    val count = sessions.value?.size
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("Now playing", supporting = count?.takeIf { it > 0 }?.let { plural(it, "stream") })
                        CardLoad(sessions, placeholder = { SkeletonRows(1, rowHeight = 72.dp) }) { list ->
                            if (list.isEmpty()) CardEmpty("Nobody is watching right now")
                            SegmentedColumn {
                                list.forEachIndexed { i, np -> key(np.id) { SessionRow(s, np, segmentShape(i, list.size)) } }
                            }
                        }
                    }
                }
                item("latest") {
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("Latest media")
                        CardLoad(latest, placeholder = {
                            Row(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                repeat(4) { SkeletonBox(Modifier.width(96.dp).height(144.dp), AppShapes.poster) }
                            }
                        }) { list ->
                            if (list.isEmpty()) CardEmpty("Nothing added recently")
                            else LazyRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                items(list, key = { it.id }) { li ->
                                    PosterCard(s, li.poster, li.title, Modifier.width(96.dp), subtitle = li.subtitle)
                                }
                            }
                        }
                    }
                }
                item("libraries") {
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("Libraries")
                        CardLoad(overview, placeholder = { SkeletonRows(3) }) { o ->
                            if (o.libraries.isEmpty()) CardEmpty("No libraries")
                            SegmentedColumn {
                                o.libraries.forEachIndexed { i, l ->
                                    val pr = l.progress
                                    ServiceListRow(
                                        l.name,
                                        supporting = listOfNotNull(l.count?.toString(), libKind(l.kind)).joinToString(" ") + if (l.scanning) " · Scanning" else "",
                                        shape = segmentShape(i, o.libraries.size),
                                        leading = { RowIcon(libIcon(l.kind)) },
                                        below = if (l.scanning) ({
                                            if (pr != null) TransferProgress((pr / 100).toFloat(), active = true, modifier = Modifier.padding(top = Spacing.xs))
                                            else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = Spacing.xs))
                                        }) else null,
                                    )
                                }
                            }
                        }
                    }
                }
                item("users") {
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("Users")
                        CardLoad(users, placeholder = { SkeletonRows(3) }) { list ->
                            if (list.isEmpty()) CardEmpty("No users")
                            SegmentedColumn {
                                list.forEachIndexed { i, u ->
                                    ServiceListRow(
                                        u.name ?: "User",
                                        supporting = listOfNotNull(
                                            if (u.policy.admin) "Admin" else null,
                                            parseInstant(u.lastActivity)?.let { "Active ${relative(it)}" } ?: "Never active",
                                        ).joinToString(" · "),
                                        muted = u.policy.disabled,
                                        shape = segmentShape(i, list.size),
                                        leading = { PersonAvatar(u.name, service = s, imagePath = userImage(s, u)) },
                                        trailing = if (u.policy.disabled) ({ StatusPill("Disabled", StatusKind.Error) }) else null,
                                    )
                                }
                            }
                        }
                    }
                }
                overview.value?.let { o ->
                    item("server") {
                        ServiceSection("About") {
                            InfoGroup(
                                listOfNotNull(
                                    InfoItem("Name", o.info.serverName ?: s.name),
                                    o.info.version?.let { InfoItem("Version", it) },
                                    o.info.osLabel?.let { InfoItem("Operating system", it) },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmScan) {
        ConfirmDialog(
            title = "Scan all libraries?",
            text = "${s.serviceType?.label ?: "The server"} will look for new, changed and removed files in every library.",
            confirm = "Scan",
            onConfirm = {
                runner.run("jf:${s.id}:scan", success = "Library scan started", after = { overview.refresh() }) {
                    app.client.send(s, mediaBrowserPath(s, "/Library/Refresh"), "POST")
                    null
                }
            },
            onDismiss = { confirmScan = false },
        )
    }
}

private fun libIcon(k: String): ImageVector = when (k) {
    "movies" -> Icons.Rounded.Movie
    "tvshows" -> Icons.Rounded.Tv
    "music" -> Icons.Rounded.MusicNote
    else -> Icons.Rounded.VideoLibrary
}

private fun libKind(k: String) = when (k) {
    "movies" -> "movies"
    "tvshows" -> "shows"
    "music" -> "albums"
    "musicvideos" -> "videos"
    "books" -> "books"
    "boxsets" -> "collections"
    "playlists" -> "playlists"
    "homevideos" -> "items"
    else -> "items"
}

/** "vaapi" → "Hardware · VAAPI"; longer names ("VideoToolbox") stay as they are. */
private fun hwLabel(h: String): String = "Hardware · " + if (h.length <= 6) h.uppercase() else h

private fun clock(sec: Double): String {
    val t = sec.toLong()
    val h = t / 3600; val m = t % 3600 / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionRow(s: ServiceConfig, np: NowPlaying, shape: Shape? = null) {
    val transcoding = np.method == PlayMethod.Transcode
    ServiceListRow(
        np.title,
        supporting = listOfNotNull(np.subtitle, listOf(np.user, np.device).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }).joinToString("\n").ifBlank { null },
        shape = shape,
        leading = { PosterThumb(s, np.poster) },
        trailing = if (transcoding) ({ StatusPill(np.method.label, StatusKind.Warning) }) else null,
        below = {
            if (np.runtime > 0) {
                TransferProgress((np.position / np.runtime).toFloat(), active = !np.paused, modifier = Modifier.padding(top = Spacing.s))
            }
            Text(
                listOfNotNull(
                    if (np.paused) "Paused" else "Playing",
                    if (np.runtime > 0) "${clock(np.position)} / ${clock(np.runtime)}" else null,
                    if (transcoding) null else np.method.label,
                    np.hwAccel?.let(::hwLabel),
                ).joinToString(" · "),
                style = MaterialTheme.typography.rowMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            np.detail?.let { Text(it, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Spacing.xxs)) }
            if (np.reasons.isNotEmpty()) Text(np.reasons.joinToString(", "), style = MaterialTheme.typography.rowMeta, color = warnColor(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
    )
}
