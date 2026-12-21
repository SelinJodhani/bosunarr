package app.bosunarr.feature.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.demo.DemoChip
import app.bosunarr.feature.activity.loadQueue
import app.bosunarr.feature.activity.loadTorrents
import app.bosunarr.feature.activity.meta
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.feature.cleanuparr.loadCleanupSummary
import app.bosunarr.feature.services.CardEmpty
import app.bosunarr.feature.services.CardLoad
import app.bosunarr.feature.services.DiskItem
import app.bosunarr.feature.services.HubRefreshBox
import app.bosunarr.feature.services.InlineError
import app.bosunarr.feature.services.RefreshHub
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.feature.services.StorageGroup
import app.bosunarr.feature.services.navigateTab
import app.bosunarr.feature.services.rememberHubLoader
import app.bosunarr.feature.services.rememberRefreshHub
import app.bosunarr.feature.torrent.isTorrentClient
import app.bosunarr.feature.usenet.isUsenet
import app.bosunarr.nav.ActivityRoute
import app.bosunarr.nav.AlbumRoute
import app.bosunarr.nav.CalendarRoute
import app.bosunarr.nav.LibraryRoute
import app.bosunarr.nav.OnboardingRoute
import app.bosunarr.nav.RequestsRoute
import app.bosunarr.nav.ServiceRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.ScrollToTopOnReselect
import app.bosunarr.ui.common.ServiceStatus
import app.bosunarr.ui.common.ServiceStatuses
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.HeaderStyle
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterCard
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SectionLink
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.ServiceTile
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.ThinProgress
import app.bosunarr.ui.design.TileNote
import app.bosunarr.ui.design.isExpandedWindow
import app.bosunarr.ui.onboarding.WelcomeHero
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.greeting
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import app.bosunarr.ui.theme.sectionTitle
import app.bosunarr.ui.theme.statusColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** "Good evening": the app stores no user name, so the greeting has none (docs/design phone A uses one when known). */
private fun greetingText(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** Gap between the app-icon tiles (mockup `.svcs{gap:10px}`). */
private val TileGap = Spacing.tileGap

/** Narrowest grid cell for a service tile (icon plus label room). */
private val ServiceCellMin = 84.dp

/**
 * Home, "Calm control centre" (docs/design/home-directions.html, phone A): app mark + name with search and
 * settings, a big greeting, a row of status chips, who is streaming and what is downloading (each card only while it
 * is happening), services as app-icon tiles that
 * only get a badge when something is wrong, and an "Up next" poster row. Anything else (health problems, cleanup
 * strikes, pending requests, disks filling up, recently added) only shows when it has something to say.
 */
@Composable
fun DashboardScreen(nav: NavController) {
    val state by app.state.collectAsState()
    Scaffold { p ->
        Box(Modifier.padding(p).fillMaxSize()) {
            val st = state ?: return@Box // still reading the encrypted store: show nothing rather than flash "welcome"
            // Adult services (Whisparr) never appear on the shared home screen.
            val services = remember(st.services) {
                st.services.filter { it.serviceType != ServiceType.Whisparr }.sortedWith(compareBy({ it.serviceType?.ordinal ?: 99 }, { it.sort }, { it.name.lowercase() }))
            }
            if (st.services.isEmpty()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    HomeTopRow(nav)
                    Welcome(nav)
                }
            } else {
                Dashboard(services, nav)
            }
        }
    }
}

/* ================================================================ top row + greeting */

/** App mark + "Bosunarr", then search and settings (mockup `.top`). */
@Composable
private fun HomeTopRow(nav: NavController) {
    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.titleInset, end = Spacing.s, top = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(AppShapes.inner).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Sailing, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Spacing.tileGap))
        Text(
            "Bosunarr",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        DemoChip(nav)
        IconButton(onClick = { nav.navigateTab(LibraryRoute) }) {
            Icon(Icons.Rounded.Search, "Search your library", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { nav.navigate(SettingsRoute) }) {
            Icon(Icons.Rounded.Settings, "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/* ================================================================ first run */

@Composable
private fun Welcome(nav: NavController) {
    // Same expressive hero as the first-run welcome (ui/onboarding WelcomeHero).
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WelcomeHero(
            title = "Let's connect your stack",
            text = "Add the services you run and Home fills in: downloads, what's coming up, recent imports, requests, health and disk space.",
        ) {
            Button(onClick = { nav.navigate(OnboardingRoute) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Add your first service", style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = { nav.navigate(SettingsRoute) }) { Text("Open Settings") }
        }
    }
}

/* ================================================================ dashboard */

private fun signature(list: List<ServiceConfig>): String =
    list.joinToString("|") { "${it.id}@${it.url}@${it.altUrl}" }.hashCode().toString(16)

@Composable
private fun Dashboard(services: List<ServiceConfig>, nav: NavController) {
    val hub = rememberRefreshHub()
    val arrs = services.filter { it.serviceType == ServiceType.Sonarr || it.serviceType == ServiceType.Radarr }
    val qbits = services.filter { isTorrentClient(it.serviceType) }
    // Every download client Home can see: torrents and Usenet.
    val clients = qbits + services.filter { isUsenet(it.serviceType) }
    val streamSources = streamSources(services)
    // Lidarr (music) counts everywhere Sonarr and Radarr do: queue, up next, recently added and disks.
    val media = arrs + services.filter { it.serviceType == ServiceType.Lidarr }
    val seerrs = services.filter { it.serviceType == ServiceType.Jellyseerr || it.serviceType == ServiceType.Overseerr }
    // Emby shares Jellyfin's "latest media" API, so both feed Recently added when there's no arr.
    val jellyfins = services.filter { it.serviceType == ServiceType.Jellyfin || it.serviceType == ServiceType.Emby }
    val cleaners = services.filter { it.serviceType == ServiceType.Cleanuparr }
    val healthServices = services.filter { it.serviceType in setOf(ServiceType.Sonarr, ServiceType.Radarr, ServiceType.Lidarr, ServiceType.Prowlarr) }

    val statusLoader = rememberHubLoader(hub, "dash:status:${signature(services)}") { loadStatuses(services) }
    // Last known statuses (this or an earlier visit, or Settings) until the first check of this screen answers.
    val statuses: Map<String, ServiceStatus> = statusLoader.value ?: services.mapNotNull { s -> ServiceStatuses.get(s)?.let { s.id to it } }.toMap()
    val downloadsLoader = if (clients.isNotEmpty() || media.isNotEmpty()) {
        rememberHubLoader(hub, "dash:downloads:${signature(clients + media)}", refreshMs = 10_000) { loadDownloads(clients, media) }
    } else null
    // Same cadence as the downloads: Home's live cards refresh together.
    val streamsLoader = if (streamSources.isNotEmpty()) {
        rememberHubLoader(hub, "dash:streams:${signature(streamSources)}", refreshMs = 10_000) { loadStreams(streamSources) }
    } else null
    // The rows of the Downloading card: the arr queue (with posters), or the torrents when there's no arr.
    val itemsLoader: Loader<List<DownloadItem>>? = when {
        media.isNotEmpty() -> rememberHubLoader(hub, "dash:queue:${signature(media)}", refreshMs = 10_000) { queueItems(media) }
        qbits.isNotEmpty() -> rememberHubLoader(hub, "dash:torrents:${signature(qbits)}", refreshMs = 10_000) { torrentItems(qbits) }
        else -> null
    }

    val offline = services.count { statuses[it.id]?.ok == false }
    val checked = services.count { it.id in statuses }

    // Health is read here (not only in its section) so a service with errors or warnings can say so on its tile.
    val showHealth = healthServices.isNotEmpty() && offline < services.size
    val healthLoader = if (showHealth) rememberHubLoader(hub, "dash:health:${signature(healthServices)}", refreshMs = 60_000) { loadHealth(healthServices) } else null
    val notes: Map<String, TileNote> = remember(healthLoader?.value) { tileNotes(healthLoader?.value) }

    val dl = downloadsLoader?.value
    val items = itemsLoader?.value
    val arrDownloading = items?.count { it.active }
    // With a client configured its own count decides (seeding never counts); arrs alone fall back to their queue.
    val downloading = (if (clients.isNotEmpty()) dl?.downloading else arrDownloading) ?: 0
    val showDownloading = showDownloadingCard(clients.isNotEmpty(), dl?.downloading, arrDownloading)
    val streams = streamsLoader?.value?.items.orEmpty()

    val scroll = rememberScrollState()
    ScrollToTopOnReselect(scroll)
    // Expanded windows (big tablets, desktop): two columns of cards, what's moving on the left and the state of
    // the stack on the right, up to maxContentWidthWide. Otherwise one column at a readable width.
    val twoColumns = isExpandedWindow()
    // Live cards only exist while something is happening: no empty "nothing downloading" card.
    val streamingCard = @Composable { if (streams.isNotEmpty()) StreamingCard(streams, nav) }
    val downloadingCard = @Composable {
        if (showDownloading && downloadsLoader != null && itemsLoader != null) DownloadingCard(downloadsLoader, itemsLoader, downloading, nav)
    }
    val serviceTiles = @Composable { ServicesSection(services, statuses, nav, notes) }
    val upNext = @Composable { if (media.isNotEmpty()) UpNextSection(hub, media, nav) }
    val health = @Composable { if (healthLoader != null) HealthSection(healthLoader, nav) }
    val cleanup = @Composable { if (cleaners.isNotEmpty()) CleanupSection(hub, cleaners, nav) }
    val requests = @Composable { if (seerrs.isNotEmpty()) RequestsSection(hub, seerrs, nav) }
    val disks = @Composable { if (media.isNotEmpty()) DiskSection(hub, media) }
    val recent = @Composable { if (media.isNotEmpty() || jellyfins.isNotEmpty()) RecentSection(hub, media, jellyfins, nav) }
    HubRefreshBox(hub) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = Spacing.xl + Spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // On tablets and in landscape the content keeps a readable width instead of stretching edge to edge.
            Column(Modifier.widthIn(max = if (twoColumns) Spacing.maxContentWidthWide else Spacing.maxContentWidth).fillMaxWidth()) {
                HomeTopRow(nav)
                Greeting(
                    problems = offline + notes.keys.count { statuses[it]?.ok != false },
                    allChecked = checked == services.size,
                    downloading = downloading,
                    streaming = streams.size,
                    onStreaming = { streams.firstOrNull()?.let { nav.navigate(ServiceRoute(it.serviceId)) } },
                    nav = nav,
                )
                NetworkHint(offline, services.size)
                statusLoader.state.error?.takeIf { statusLoader.value == null }?.let { InlineError(it, compact = true, modifier = Modifier.padding(top = Spacing.xs)) }
                if (twoColumns) {
                    // Each card keeps its own 16 dp side margins, so the columns sit 32 dp apart.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            streamingCard()
                            downloadingCard()
                            upNext()
                            requests()
                            recent()
                        }
                        Column(Modifier.weight(1f)) {
                            serviceTiles()
                            health()
                            cleanup()
                            disks()
                        }
                    }
                } else {
                    streamingCard()
                    downloadingCard()
                    serviceTiles()
                    upNext()
                    health()
                    cleanup()
                    requests()
                    disks()
                    recent()
                }
            }
        }
    }
}

/** Per-service tile notes from the health checks: errors first, then warnings (notices stay off the tiles). */
private fun tileNotes(health: Health?): Map<String, TileNote> {
    if (health == null) return emptyMap()
    return health.issues.groupBy { it.service.id }.mapNotNull { (id, issues) ->
        val errors = issues.count { it.type == "error" }
        val warnings = issues.count { it.type == "warning" }
        when {
            errors > 0 -> id to TileNote(if (errors == 1) "1 problem" else "$errors problems", StatusKind.Error)
            warnings > 0 -> id to TileNote(if (warnings == 1) "Needs attention" else "$warnings warnings", StatusKind.Warning)
            else -> null
        }
    }.toMap()
}

/** Partial failures (some instances answered): one quiet line under the section's data. */
@Composable
private fun PartialErrors(errors: List<String>) {
    if (errors.isNotEmpty()) InlineError(errors.distinct().joinToString(" · "), compact = true)
}

/** "Good evening" and the status chips under it (mockup `.hello` + `.status-line`). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Greeting(problems: Int, allChecked: Boolean, downloading: Int, streaming: Int, onStreaming: () -> Unit, nav: NavController) {
    val title = remember { greetingText() }
    Column(Modifier.fillMaxWidth().padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.xl)) {
        Text(title, style = MaterialTheme.typography.greeting, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(Spacing.m))
        // Every pill is 32 dp in the layout (tappable ones too, see StatusPill), so the gap is 8 dp between pills and
        // 8 dp between lines when they wrap, and the pills of a line sit level.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            when {
                problems > 0 -> StatusPill(plural(problems, "problem"), StatusKind.Warning, icon = Icons.Rounded.Error)
                allChecked -> StatusPill("Everything's running", StatusKind.Online, icon = Icons.Rounded.CheckCircle)
                else -> StatusPill("Checking…", StatusKind.Neutral)
            }
            if (streaming > 0) StatusPill("$streaming streaming", StatusKind.Neutral, onClick = onStreaming)
            if (downloading > 0) StatusPill("$downloading downloading", StatusKind.Neutral, onClick = { nav.navigateTab(ActivityRoute) })
        }
    }
}

/**
 * Most or all unreachable at once is almost always the phone's network (VPN not up yet, mobile data), not the
 * services: say so once instead of leaving the user with a wall of badges.
 */
@Composable
private fun NetworkHint(offline: Int, total: Int) {
    if (offline < 2 || offline * 2 < total) return
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.titleInset, vertical = Spacing.m), verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.WifiOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.m))
        Text(
            if (offline == total) "Can't reach any of your services. Check that you're on your home network, or that your VPN (like Tailscale) is connected."
            else "Can't reach $offline of your services. If you're away from home, check that your VPN is connected.",
            style = MaterialTheme.typography.rowMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/* ---------------------------------------------------------------- downloading */

/** One row of the Downloading card: arr queue entry or torrent, already worded. */
private data class DownloadItem(
    val key: String,
    val title: String,
    val meta: String,
    val progress: Float,
    val active: Boolean,
    val problem: Boolean,
    val serviceId: String,
    val poster: String?,
    val kind: MediaKind,
    val route: Any?,
)

private fun QueueEntry.toItem(): DownloadItem {
    val active = state == "downloading"
    val done = size - sizeLeft
    val line = if (active && size > 0) {
        meta("${bytes(done)} of ${bytes(size)}", timeLeft?.let { "$it left" })
    } else {
        meta(stateLabel, messages.firstOrNull().takeIf { health != QueueHealth.Ok })
    }
    return DownloadItem(
        key = key, title = title, meta = line, progress = progress, active = active, problem = health != QueueHealth.Ok,
        serviceId = serviceId, poster = poster,
        kind = when { music -> MediaKind.Music; isEpisode -> MediaKind.Series; else -> MediaKind.Movie },
        route = route,
    )
}

/** Downloading first, then the rest (problems before quiet ones), at most three. */
private suspend fun queueItems(media: List<ServiceConfig>): List<DownloadItem> =
    loadQueue(media).entries.map { it.toItem() }.sortedWith(compareBy({ !it.active }, { !it.problem })).take(3)

private suspend fun torrentItems(qbits: List<ServiceConfig>): List<DownloadItem> =
    loadTorrents(qbits).torrents.filter { it.progress < 1.0 }.sortedByDescending { it.dlspeed }.take(3).map { t ->
        val active = t.dlspeed > 0
        DownloadItem(
            key = t.key, title = t.name,
            meta = meta("${bytes(t.downloaded.coerceAtMost(t.size))} of ${bytes(t.size)}", if (active) "${eta(t.eta)} left" else "Waiting"),
            progress = t.progress.toFloat(), active = active, problem = false, serviceId = t.serviceId, poster = null,
            kind = MediaKind.Movie, route = null,
        )
    }

/** Home's live-card container (mockup `.dl`): surfaceContainerLow, 28 dp corners, a tappable header row. */
@Composable
private fun LiveCard(title: String, onHeader: () -> Unit, trailing: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = AppShapes.featureCard,
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, top = Spacing.l),
    ) {
        Column(Modifier.padding(Spacing.l).animateContentSize()) {
            Row(
                Modifier.fillMaxWidth().clip(AppShapes.inner).clickable(onClick = onHeader).padding(bottom = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.sectionTitle, modifier = Modifier.weight(1f).semantics { heading() })
                trailing?.invoke()
            }
            content()
        }
    }
}

/** One live row: 44 × 64 thumb, title, one meta line, thin bar. */
@Composable
private fun LiveRow(
    service: ServiceConfig?,
    poster: String?,
    kind: MediaKind,
    title: String,
    meta: String,
    progress: Float?,
    barColor: Color,
    metaColor: Color,
    onClick: () -> Unit,
    fallbackIcon: ImageVector? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(AppShapes.inner).clickable(onClick = onClick).padding(vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = fallbackIcon
        if (poster == null && icon != null) {
            Box(Modifier.size(AppSizes.thumbLargeWidth, AppSizes.thumbLargeHeight), contentAlignment = Alignment.Center) { RowIcon(icon) }
        } else {
            PosterThumb(service, poster, kind = kind, large = true)
        }
        Spacer(Modifier.width(Spacing.m))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                meta, style = MaterialTheme.typography.rowMeta, color = metaColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Spacing.xxs, bottom = Spacing.tight),
            )
            if (progress != null) ThinProgress(progress, color = barColor)
        }
    }
}

/* ---------------------------------------------------------------- streaming now */

/** "Streaming now · 2": who is watching what on the media servers. Only composed while something plays. */
@Composable
private fun StreamingCard(streams: List<StreamItem>, nav: NavController) {
    val cs = MaterialTheme.colorScheme
    LiveCard("Streaming now · ${streams.size}", onHeader = { nav.navigate(ServiceRoute(streams.first().serviceId)) }) {
        streams.take(4).forEach { s ->
            val service = remember(s.serviceId) { app.service(s.serviceId) }
            LiveRow(
                service = service,
                poster = s.poster,
                kind = if (s.music) MediaKind.Music else MediaKind.Movie,
                title = s.title,
                meta = s.meta,
                progress = s.progress,
                barColor = if (s.paused) cs.outline else cs.primary,
                metaColor = cs.onSurfaceVariant,
                onClick = { nav.navigate(ServiceRoute(s.serviceId)) },
            )
        }
        // On the card's own 16 dp padding, the same edge as the rows above (as the Downloading card's count line).
        if (streams.size > 4) {
            Text(
                "${plural(streams.size - 4, "more stream")} on the server screens",
                style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = Spacing.s),
            )
        }
    }
}

/* ---------------------------------------------------------------- downloading card */

/**
 * The "Downloading" card (mockup `.dl`): speeds in the header, up to three rows with poster, size, time left, bar.
 * Only composed while something is downloading or queued to download ([showDownloadingCard]).
 */
@Composable
private fun DownloadingCard(totals: Loader<Downloads>, loader: Loader<List<DownloadItem>>, count: Int, nav: NavController) {
    val cs = MaterialTheme.colorScheme
    val d = totals.value
    LiveCard(
        "Downloading",
        onHeader = { nav.navigateTab(ActivityRoute) },
        trailing = if (d != null && d.hasClients) ({
            Text("↓ ${speed(d.down)} · ↑ ${speed(d.up)}", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, maxLines = 1)
        }) else null,
    ) {
        CardLoad(loader, placeholder = {
            repeat(2) {
                Row(Modifier.padding(vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBox(Modifier.size(AppSizes.thumbLargeWidth, AppSizes.thumbLargeHeight), AppShapes.thumbLarge)
                    Spacer(Modifier.width(Spacing.m))
                    SkeletonBox(Modifier.weight(1f).height(Spacing.l))
                }
            }
        }) { rows ->
            // Downloads the arrs didn't grab (or a Usenet-only setup) have no rows here: say how many instead.
            if (rows.none { it.active } && count > 0) {
                Text(
                    "${plural(count, "download")} in progress",
                    style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = Spacing.s),
                )
            }
            rows.forEach { r -> DownloadRow(r, nav) }
        }
        d?.errors?.let { PartialErrors(it) }
    }
}

@Composable
private fun DownloadRow(r: DownloadItem, nav: NavController) {
    val cs = MaterialTheme.colorScheme
    val warn = MaterialTheme.statusColors.warning.color
    val service = remember(r.serviceId) { app.service(r.serviceId) }
    LiveRow(
        service = service,
        poster = r.poster,
        kind = r.kind,
        title = r.title,
        meta = r.meta,
        progress = r.progress,
        barColor = if (r.problem) warn else cs.primary,
        metaColor = if (r.problem) warn else cs.outline,
        onClick = { val route = r.route; if (route != null) nav.navigate(route) else nav.navigateTab(ActivityRoute) },
        fallbackIcon = Icons.Rounded.Inbox,
    )
}

/* ---------------------------------------------------------------- services (app-icon tiles) */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServicesSection(services: List<ServiceConfig>, statuses: Map<String, ServiceStatus>, nav: NavController, notes: Map<String, TileNote>) {
    // Services with a problem first (offline, then health errors/warnings), otherwise the saved order (no jumps).
    val ordered = remember(services, statuses, notes) {
        fun rank(s: ServiceConfig) = when {
            statuses[s.id]?.ok == false -> 0
            notes[s.id] != null -> 1
            else -> 2
        }
        services.withIndex().sortedWith(compareBy({ rank(it.value) }, { it.index })).map { it.value }
    }
    var showAll by rememberSaveable { mutableStateOf(false) }
    SectionHeader(
        "Services",
        modifier = Modifier.padding(top = Spacing.s),
        style = HeaderStyle.Content,
        horizontalPadding = Spacing.l,
        trailing = { SectionLink(if (showAll) "Fewer" else "All ${ordered.size}", onClick = { showAll = !showAll }) },
    )
    if (showAll) {
        // An even grid: the columns share the full width (no ragged gap on the right), the last row stays left-aligned.
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Spacing.titleInset).animateContentSize()) {
            val columns = (maxWidth / ServiceCellMin).toInt().coerceIn(4, 8)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                ordered.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { s ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                ServiceTile(s, statuses[s.id], onClick = { nav.navigate(ServiceRoute(s.id)) }, note = notes[s.id])
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    } else {
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.titleInset), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
            items(ordered, key = { it.id }) { s ->
                ServiceTile(s, statuses[s.id], onClick = { nav.navigate(ServiceRoute(s.id)) }, note = notes[s.id])
            }
        }
    }
}

/* ---------------------------------------------------------------- poster rows */

/**
 * Placeholder for a poster rail. The caption takes the same 40 dp as a [PosterCard]'s (6 dp gap, an 18 sp title
 * line, a 16 sp meta line), so the sections below don't move when the posters land.
 */
@Composable
private fun RailSkeleton() {
    Row(Modifier.padding(horizontal = Spacing.titleInset), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        repeat(3) {
            Column(Modifier.width(AppSizes.upNextWidth)) {
                SkeletonBox(Modifier.fillMaxWidth().height(AppSizes.upNextHeight), AppShapes.poster)
                SkeletonBox(Modifier.padding(top = Spacing.tight + Spacing.xxs).fillMaxWidth(0.8f).height(14.dp))
                SkeletonBox(Modifier.padding(top = Spacing.xs, bottom = Spacing.xxs).fillMaxWidth(0.5f).height(12.dp))
            }
        }
    }
}

private val TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val SHORT_DATE = DateTimeFormatter.ofPattern("d MMM")

private fun whenLabel(item: UpNextItem): String {
    val zone = ZoneId.systemDefault()
    val at = item.at.atZone(zone)
    val days = ChronoUnit.DAYS.between(LocalDate.now(zone), at.toLocalDate())
    val day = when {
        days == 0L -> if (!item.allDay && at.hour >= 18) "Tonight" else "Today"
        days == 1L -> "Tomorrow"
        days in 2..6 -> at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        else -> at.format(SHORT_DATE)
    }
    return if (item.allDay) day else "$day · ${at.format(TIME)}"
}

/** "Up next" (mockup `.up`): 112 × 168 posters with the title and when it airs. Hidden when nothing is coming. */
@Composable
private fun UpNextSection(hub: RefreshHub, arrs: List<ServiceConfig>, nav: NavController) {
    val loader = rememberHubLoader(hub, "dash:upnext:${signature(arrs)}", refreshMs = 5 * 60_000) { loadUpNext(arrs) }
    val u = loader.value
    if (u != null && u.items.isEmpty() && u.errors.isEmpty()) return
    SectionHeader(
        "Up next",
        style = HeaderStyle.Content,
        modifier = Modifier.padding(top = Spacing.s),
        trailing = { SectionLink("Calendar", onClick = { nav.navigateTab(CalendarRoute) }) },
    )
    CardLoad(loader, placeholder = { RailSkeleton() }) { data ->
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.titleInset), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            items(data.items, key = { it.key }) { i ->
                PosterCard(
                    i.poster?.service ?: i.service, i.poster?.path, i.title,
                    modifier = Modifier.width(AppSizes.upNextWidth),
                    kind = if (i.route is AlbumRoute) MediaKind.Music else MediaKind.Movie,
                    subtitle = whenLabel(i),
                    onClick = { nav.navigate(i.route) },
                    // Albums sit in the same 2:3 frame as the posters beside them, so the rail is one even row.
                    square = false,
                )
            }
        }
        PartialErrors(data.errors)
    }
}

/** "Recently added" poster row; only when something was imported. */
@Composable
private fun RecentSection(hub: RefreshHub, arrs: List<ServiceConfig>, jellyfins: List<ServiceConfig>, nav: NavController) {
    val fromArrs = arrs.isNotEmpty()
    val sources = if (fromArrs) arrs else jellyfins
    val loader = rememberHubLoader(hub, "dash:recent:${if (fromArrs) "arr" else "jf"}:${signature(sources)}", refreshMs = 2 * 60_000) {
        if (fromArrs) loadRecentFromArrs(sources) else loadRecentFromJellyfin(sources)
    }
    val r = loader.value ?: return
    if (r.items.isEmpty()) return
    SectionHeader(
        "Recently added",
        style = HeaderStyle.Content,
        modifier = Modifier.padding(top = Spacing.s),
        trailing = {
            SectionLink(if (fromArrs) "Library" else sources.first().name, onClick = {
                if (fromArrs) nav.navigateTab(LibraryRoute) else nav.navigate(ServiceRoute(sources.first().id))
            })
        },
    )
    LazyRow(contentPadding = PaddingValues(horizontal = Spacing.titleInset), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        items(r.items, key = { it.key }) { i ->
            val route = i.route
            PosterCard(
                i.poster?.service ?: i.service, i.poster?.path, i.title,
                modifier = Modifier.width(AppSizes.upNextWidth),
                kind = if (route is AlbumRoute) MediaKind.Music else MediaKind.Movie,
                subtitle = i.at?.let { relative(it) } ?: i.subtitle,
                onClick = if (route != null) ({ nav.navigate(route) }) else null,
                square = false,
            )
        }
    }
}

/* ---------------------------------------------------------------- only when there's something to say */

/** Health problems from the arrs and Prowlarr, as a segmented group; nothing when all is clear. */
@Composable
private fun HealthSection(loader: Loader<Health>, nav: NavController) {
    val h = loader.value ?: return
    if (h.issues.isEmpty()) return
    val shown = h.issues.take(3)
    SectionHeader("Needs attention", color = MaterialTheme.statusColors.warning.color, modifier = Modifier.padding(top = Spacing.s))
    SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
        shown.forEach { i -> item { shape -> HealthItem(i, shape) { nav.navigate(ServiceRoute(i.service.id)) } } }
    }
    if (h.issues.size > shown.size) CardEmpty("${plural(h.issues.size - shown.size, "more notice", "more notices")} on the service screens")
    PartialErrors(h.errors)
}

/** One health issue: a friendly title for its check ("Update available", not "UpdateCheck"), the service, the message. */
@Composable
private fun HealthItem(issue: HealthIssue, shape: Shape, onClick: () -> Unit) {
    val roles = MaterialTheme.statusColors
    val (icon, container, tint) = when (issue.type) {
        "error" -> Triple(Icons.Rounded.ErrorOutline, roles.error.container, roles.error.color)
        "warning" -> Triple(Icons.Rounded.WarningAmber, roles.warning.container, roles.warning.color)
        else -> Triple(Icons.Rounded.Info, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SegmentedItem(
        title = healthTitle(issue.source),
        shape = shape,
        supporting = "${issue.service.name} · ${issue.message}",
        icon = icon,
        iconTint = tint,
        iconContainer = container,
        onClick = onClick,
    )
}

/** Cleanuparr's last seven days, only when it struck or removed something (or something is about to go). */
@Composable
private fun CleanupSection(hub: RefreshHub, cleaners: List<ServiceConfig>, nav: NavController) {
    val loader = rememberHubLoader(hub, "dash:cleanup:${signature(cleaners)}", refreshMs = 2 * 60_000) { loadCleanupSummary(cleaners) }
    val c = loader.value ?: return
    if (c.strikes == 0 && c.removed == 0 && c.atRisk == 0) return
    val roles = MaterialTheme.statusColors
    val open = { nav.navigate(ServiceRoute(cleaners.first().id)) }
    SectionHeader("Cleanup · last 7 days", modifier = Modifier.padding(top = Spacing.s))
    SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
        if (c.atRisk > 0) item { shape ->
            SegmentedItem(
                "${plural(c.atRisk, "download")} one strike from removal", shape,
                icon = Icons.Rounded.WarningAmber, iconContainer = roles.warning.container, iconTint = roles.warning.color, onClick = open,
            )
        }
        if (c.strikes > 0) item { shape ->
            SegmentedItem(plural(c.strikes, "strike"), shape, supporting = "Stuck, slow or bad downloads flagged", icon = Icons.Rounded.Gavel, onClick = open)
        }
        if (c.removed > 0) item { shape ->
            SegmentedItem(
                "${c.removed} removed", shape,
                supporting = if (c.replacements > 0) "${plural(c.replacements, "replacement")} searched" else null,
                icon = Icons.Rounded.Delete, onClick = open,
            )
        }
    }
    PartialErrors(c.errors)
}

/** Seerr: only when requests are waiting for approval. */
@Composable
private fun RequestsSection(hub: RefreshHub, seerrs: List<ServiceConfig>, nav: NavController) {
    val loader = rememberHubLoader(hub, "dash:requests:${signature(seerrs)}") { loadRequests(seerrs) }
    val r = loader.value ?: return
    if (r.counts.pending == 0) return
    SectionHeader("Requests", modifier = Modifier.padding(top = Spacing.s))
    SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
        row(
            "${plural(r.counts.pending, "request")} waiting",
            supporting = "${r.counts.processing} processing · ${r.counts.available} available",
            icon = Icons.Rounded.Inbox,
            onClick = { nav.navigate(RequestsRoute) },
        )
    }
}

/** Disks only when one is filling up (85 % or more used). */
@Composable
private fun DiskSection(hub: RefreshHub, arrs: List<ServiceConfig>) {
    val loader = rememberHubLoader(hub, "dash:disk:${signature(arrs)}", refreshMs = 5 * 60_000) { loadDisks(arrs) }
    val d = loader.value ?: return
    val full = d.disks.filter { it.total > 0 && (it.total - it.free).toFloat() / it.total >= 0.85f }
    if (full.isEmpty()) return
    StorageGroup(full.map { DiskItem(it.path, it.free, it.total) }, Modifier.padding(top = Spacing.s), title = "Running out of space")
}
