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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.demo.DemoChip
import app.bosunarr.feature.cleanuparr.loadCleanupSummary
import app.bosunarr.feature.services.CardEmpty
import app.bosunarr.feature.services.CardLoad
import app.bosunarr.feature.services.DiskRow
import app.bosunarr.feature.services.HubRefreshBox
import app.bosunarr.feature.services.ImageRef
import app.bosunarr.feature.services.InlineError
import app.bosunarr.feature.services.RefreshHub
import app.bosunarr.feature.services.SectionCard
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.feature.services.SkeletonRows
import app.bosunarr.feature.services.StatRow
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.services.navigateTab
import app.bosunarr.feature.services.rememberHubLoader
import app.bosunarr.feature.services.rememberRefreshHub
import app.bosunarr.feature.torrent.isTorrentClient
import app.bosunarr.nav.ActivityRoute
import app.bosunarr.nav.CalendarRoute
import app.bosunarr.nav.LibraryRoute
import app.bosunarr.nav.OnboardingRoute
import app.bosunarr.nav.RequestsRoute
import app.bosunarr.nav.ServiceRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.common.AppMark
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.Poster
import app.bosunarr.ui.common.ScrollToTopOnReselect
import app.bosunarr.ui.common.ServiceStatus
import app.bosunarr.ui.common.ServiceStatuses
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.ServiceTile
import app.bosunarr.ui.design.TileNote
import androidx.compose.ui.unit.Dp
import app.bosunarr.ui.theme.windowWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.settings.ServiceBadge
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import app.bosunarr.ui.theme.statusColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/**
 * Home, after Google Home: a big greeting with a one-line live summary under it ("All 11 services running ·
 * 4 downloading"), the services as device-style tiles, health notices in plain words, then the activity cards.
 */
@Composable
fun DashboardScreen(nav: NavController) {
    val state by app.state.collectAsState()
    val title = remember { greeting() }
    // Filled in by the dashboard's loaders; a placeholder from the start so the top bar never changes height.
    var summary by remember { mutableStateOf("Checking your services…") }
    val hasServices = state?.services?.isNotEmpty() == true
    AppScaffold(
        title,
        large = true,
        subtitle = if (hasServices) summary else null,
        // Home sizes itself: readable width, or two columns of cards on expanded windows.
        contentMaxWidth = Dp.Unspecified,
        actions = {
            DemoChip(nav)
            IconButton(onClick = { nav.navigate(SettingsRoute) }) { Icon(Icons.Rounded.Settings, "Settings") }
        },
    ) { p ->
        Box(Modifier.padding(p).fillMaxSize()) {
            val st = state ?: return@Box // still reading the encrypted store: show nothing rather than flash "welcome"
            // Adult services (Whisparr) never appear on the shared home screen.
            val services = remember(st.services) {
                st.services.filter { it.serviceType != ServiceType.Whisparr }.sortedWith(compareBy({ it.serviceType?.ordinal ?: 99 }, { it.sort }, { it.name.lowercase() }))
            }
            if (st.services.isEmpty()) Welcome(nav) else Dashboard(services, nav, onSummary = { summary = it })
        }
    }
}

/* ================================================================ first run */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Welcome(nav: NavController) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(Spacing.l))
        AppMark(size = 88.dp)
        Spacer(Modifier.height(Spacing.xl))
        Text("Connect your stack", style = MaterialTheme.typography.headlineSmall.emphasized(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(Spacing.s))
        Text(
            "Add the services you run and this page fills in: downloads, what's coming up, recent imports, requests, health and disk space.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp),
        )
        Spacer(Modifier.height(Spacing.xl))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            ServiceType.offered.forEach { t -> ServiceBadge(t, size = 36.dp) }
        }
        Spacer(Modifier.height(Spacing.xxl))
        Button(onClick = { nav.navigate(OnboardingRoute) }, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().height(56.dp)) { Text("Connect services") }
        TextButton(onClick = { nav.navigate(SettingsRoute) }, modifier = Modifier.padding(top = Spacing.xs)) { Text("Open Settings") }
    }
}

/* ================================================================ dashboard */

private fun signature(list: List<ServiceConfig>): String =
    list.joinToString("|") { "${it.id}@${it.url}@${it.altUrl}" }.hashCode().toString(16)

@Composable
private fun Dashboard(services: List<ServiceConfig>, nav: NavController, onSummary: (String) -> Unit) {
    val hub = rememberRefreshHub()
    val arrs = services.filter { it.serviceType == ServiceType.Sonarr || it.serviceType == ServiceType.Radarr }
    val qbits = services.filter { isTorrentClient(it.serviceType) }
    // Lidarr (music) counts everywhere Sonarr and Radarr do: queue, up next, recently added and disks.
    val media = arrs + services.filter { it.serviceType == ServiceType.Lidarr }
    val seerrs = services.filter { it.serviceType == ServiceType.Jellyseerr || it.serviceType == ServiceType.Overseerr }
    // Emby shares Jellyfin's "latest media" API, so both feed Recently added when there's no arr.
    val jellyfins = services.filter { it.serviceType == ServiceType.Jellyfin || it.serviceType == ServiceType.Emby }
    val cleaners = services.filter { it.serviceType == ServiceType.Cleanuparr }
    val healthServices = services.filter { it.serviceType in setOf(ServiceType.Sonarr, ServiceType.Radarr, ServiceType.Lidarr, ServiceType.Prowlarr) }

    // The two loaders the greeting's summary line needs live here; their sections get them passed down.
    val statusLoader = rememberHubLoader(hub, "dash:status:${signature(services)}") { loadStatuses(services) }
    // Last known statuses (this or an earlier visit, or Settings) until the first check of this screen answers.
    val statuses: Map<String, ServiceStatus> = statusLoader.value ?: services.mapNotNull { s -> ServiceStatuses.get(s)?.let { s.id to it } }.toMap()
    val downloadsLoader = if (qbits.isNotEmpty() || media.isNotEmpty()) {
        rememberHubLoader(hub, "dash:downloads:${signature(qbits + media)}", refreshMs = 10_000) { loadDownloads(qbits, media) }
    } else null

    val offline = services.count { statuses[it.id]?.ok == false }
    val checked = services.count { it.id in statuses }
    val dl = downloadsLoader?.value
    val summary = homeSummary(services.size, checked, offline, dl?.takeIf { it.hasQbit }?.downloading, dl?.takeIf { it.hasArr }?.queue)
    LaunchedEffect(summary) { onSummary(summary) }

    // Health is read here (not only in its section) so a service with errors or warnings can say so on its tile.
    val showHealth = healthServices.isNotEmpty() && offline < services.size
    val healthLoader = if (showHealth) rememberHubLoader(hub, "dash:health:${signature(healthServices)}", refreshMs = 60_000) { loadHealth(healthServices) } else null
    val notes: Map<String, TileNote> = remember(healthLoader?.value) { tileNotes(healthLoader?.value) }

    // Expanded windows (big tablets, desktop): the cards sit in two columns under the services.
    val twoColumns = windowWidth() >= 840.dp
    val cards = buildList<@Composable () -> Unit> {
        if (downloadsLoader != null) add { DownloadsCard(downloadsLoader, media, nav) }
        if (cleaners.isNotEmpty()) add { CleanupCard(hub, cleaners, nav) }
        if (media.isNotEmpty()) add { UpNextCard(hub, media, nav) }
        if (media.isNotEmpty() || jellyfins.isNotEmpty()) add { RecentCard(hub, media, jellyfins, nav) }
        if (seerrs.isNotEmpty()) add { RequestsCard(hub, seerrs, nav) }
        if (media.isNotEmpty()) add { DiskCard(hub, media) }
    }

    val scroll = rememberScrollState()
    ScrollToTopOnReselect(scroll)
    HubRefreshBox(hub) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = Spacing.xs, bottom = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // On tablets and in landscape the content keeps a readable width instead of stretching edge to edge
            // (a wider one with two columns of cards on expanded windows).
            Column(Modifier.widthIn(max = if (twoColumns) Spacing.maxContentWidthWide else Spacing.maxContentWidth).fillMaxWidth()) {
                ServicesSection(services, statuses, offline, checkError = statusLoader.state.error.takeIf { statusLoader.value == null }, nav, notes)
                if (healthLoader != null) HealthSection(healthLoader, nav)
                Spacer(Modifier.height(Spacing.s))
                if (twoColumns) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        cards.chunked(2).let { rows ->
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.cardGap)) { rows.forEach { it[0]() } }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.cardGap)) { rows.forEach { r -> r.getOrNull(1)?.invoke() } }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.cardGap)) { cards.forEach { it() } }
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

/** Partial failures (some instances answered): one quiet line under the card's data. */
@Composable
private fun PartialErrors(errors: List<String>) {
    if (errors.isNotEmpty()) InlineError(errors.distinct().joinToString(" · "), compact = true)
}

/* ---------------------------------------------------------------- services (Google Home device tiles) */

/** Tiles shown before "Show all": the first six (problems first, then the saved order). */
private const val FAVOURITE_TILES = 6

@Composable
private fun ServicesSection(
    services: List<ServiceConfig>,
    statuses: Map<String, ServiceStatus>,
    offline: Int,
    checkError: String?,
    nav: NavController,
    notes: Map<String, TileNote>,
) {
    val known = services.count { it.id in statuses }
    // Services with a problem first (offline, then health errors/warnings), so they're never folded away;
    // otherwise the saved order, whose first six are the favourites (no jumps).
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
        trailing = {
            when {
                offline > 0 -> StatusPill("$offline offline", StatusKind.Error, icon = Icons.Rounded.ErrorOutline)
                known == services.size -> StatusPill("All online", StatusKind.Online, icon = Icons.Rounded.Check)
                checkError != null -> Unit
                else -> StatusPill("Checking…", StatusKind.Neutral)
            }
        },
    )
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Spacing.l).animateContentSize()) {
        // Two tiles across on phones, three on medium and wider windows (six favourites = two or three tidy rows).
        val columns = if (maxWidth >= 560.dp) 3 else 2
        val folded = FAVOURITE_TILES
        val visible = if (showAll || ordered.size <= folded) ordered else ordered.take(folded)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            visible.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    row.forEach { s ->
                        ServiceTile(s, statuses[s.id], onClick = { nav.navigate(ServiceRoute(s.id)) }, modifier = Modifier.weight(1f).fillMaxHeight(), note = notes[s.id])
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (ordered.size > folded) {
                TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(if (showAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text(if (showAll) "Show fewer" else "Show all ${ordered.size}")
                }
            }
        }
    }
    if (checkError != null) InlineError(checkError, compact = true, modifier = Modifier.padding(top = Spacing.xs))
    // Most or all unreachable at once is almost always the phone's network (VPN not up yet, mobile data), not
    // the services: say so once instead of leaving the user with a wall of red.
    if (offline >= 2 && offline * 2 >= services.size) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l + Spacing.xs, vertical = Spacing.m), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.WifiOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp).padding(top = 1.dp))
            Spacer(Modifier.width(Spacing.m))
            Text(
                if (offline == services.size) "Can't reach any of your services. Check that you're on your home network, or that your VPN (like Tailscale) is connected."
                else "Can't reach $offline of your services. If you're away from home, check that your VPN is connected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/* ---------------------------------------------------------------- health notices */

@Composable
private fun HealthSection(loader: Loader<Health>, nav: NavController) {
    val h = loader.value
    val errors = h?.issues?.count { it.type == "error" } ?: 0
    val warnings = h?.issues?.count { it.type == "warning" } ?: 0
    val notices = (h?.issues?.size ?: 0) - errors - warnings
    Spacer(Modifier.height(Spacing.s))
    SectionHeader(
        "Health",
        trailing = {
            when {
                h == null -> Unit
                h.issues.isEmpty() -> StatusPill("All clear", StatusKind.Online, icon = Icons.Rounded.CheckCircle)
                else -> StatusPill(
                    listOfNotNull(
                        errors.takeIf { it > 0 }?.let { plural(it, "error") },
                        warnings.takeIf { it > 0 }?.let { plural(it, "warning") },
                        notices.takeIf { it > 0 }?.let { plural(it, "notice") },
                    ).joinToString(" · "),
                    if (errors > 0) StatusKind.Error else if (warnings > 0) StatusKind.Warning else StatusKind.Info,
                )
            }
        },
    )
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        CardLoad(loader, placeholder = { SkeletonBox(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs).fillMaxWidth().height(64.dp), AppShapes.inner) }) { data ->
            if (data.issues.isNotEmpty()) {
                val shown = data.issues.take(3)
                SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
                    shown.forEach { i -> item { shape -> HealthItem(i, shape) { nav.navigate(ServiceRoute(i.service.id)) } } }
                }
                if (data.issues.size > shown.size) CardEmpty("${plural(data.issues.size - shown.size, "more notice", "more notices")} on the service screens", Modifier.padding(horizontal = Spacing.xs))
            }
            PartialErrors(data.errors)
        }
    }
}

/** One health issue: a friendly title for its check ("Update available", not "UpdateCheck"), the service, the message. */
@Composable
private fun HealthItem(issue: HealthIssue, shape: androidx.compose.ui.graphics.Shape, onClick: () -> Unit) {
    val roles = MaterialTheme.statusColors
    val role = when (issue.type) {
        "error" -> roles.error
        "warning" -> roles.warning
        else -> roles.info
    }
    val icon = when (issue.type) {
        "error" -> Icons.Rounded.ErrorOutline
        "warning" -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Info
    }
    SegmentedItem(
        title = healthTitle(issue.source),
        shape = shape,
        supporting = "${issue.service.name} · ${issue.message}",
        icon = icon,
        iconTint = role.onContainer,
        iconContainer = role.container,
        onClick = onClick,
    )
}

/* ---------------------------------------------------------------- downloads */

@Composable
private fun DownloadsCard(loader: Loader<Downloads>, arrs: List<ServiceConfig>, nav: NavController) {
    val arrNames = arrs.mapNotNull { it.serviceType?.label }.distinct().let { n -> if (n.size <= 2) n.joinToString(" & ") else n.dropLast(1).joinToString(", ") + " & " + n.last() }
    val roles = MaterialTheme.statusColors
    SectionCard("Downloads", icon = Icons.Rounded.Download, onClick = { nav.navigateTab(ActivityRoute) }) {
        CardLoad(loader, placeholder = {
            StatRow {
                SkeletonBox(Modifier.weight(1f).height(72.dp), AppShapes.inner)
                SkeletonBox(Modifier.weight(1f).height(72.dp), AppShapes.inner)
            }
        }) { d ->
            StatRow {
                if (d.hasQbit) {
                    StatTile(
                        if (d.downloading > 0) plural(d.downloading, "downloading", "downloading") else "Download",
                        speed(d.down), Modifier.weight(1f), icon = Icons.Rounded.ArrowDownward,
                        tint = if (d.down > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    StatTile(
                        if (d.seeding > 0) plural(d.seeding, "seeding", "seeding") else "Upload",
                        speed(d.up), Modifier.weight(1f), icon = Icons.Rounded.ArrowUpward,
                        tint = if (d.up > 0) roles.seeding.color else MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    StatTile("In queue", d.queue.toString(), Modifier.weight(1f))
                    StatTile("Status", if (d.queueErrors) "Errors" else if (d.queueWarnings) "Warnings" else "OK", Modifier.weight(1f), tint = queueTint(d))
                }
            }
            if (d.hasArr && d.hasQbit) {
                Row(Modifier.padding(horizontal = Spacing.l + Spacing.xs, vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (d.queue == 0) "$arrNames queue is empty" else "${plural(d.queue, "item")} in the $arrNames queue",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (d.queueErrors || d.queueWarnings) {
                        Spacer(Modifier.width(Spacing.s))
                        StatusPill(if (d.queueErrors) "Errors" else "Warnings", if (d.queueErrors) StatusKind.Error else StatusKind.Warning)
                    }
                }
            }
            PartialErrors(d.errors)
        }
    }
}

@Composable
private fun queueTint(d: Downloads): Color = when {
    d.queueErrors -> MaterialTheme.statusColors.error.color
    d.queueWarnings -> MaterialTheme.statusColors.warning.color
    else -> MaterialTheme.colorScheme.onSurface
}

/* ---------------------------------------------------------------- requests */

@Composable
private fun RequestsCard(hub: RefreshHub, seerrs: List<ServiceConfig>, nav: NavController) {
    val loader = rememberHubLoader(hub, "dash:requests:${signature(seerrs)}") { loadRequests(seerrs) }
    SectionCard("Requests", icon = Icons.Rounded.Inbox, onClick = { nav.navigate(RequestsRoute) }) {
        CardLoad(loader, placeholder = {
            StatRow { repeat(3) { SkeletonBox(Modifier.weight(1f).height(72.dp), AppShapes.inner) } }
        }) { r ->
            StatRow {
                StatTile("Pending", r.counts.pending.toString(), Modifier.weight(1f), tint = if (r.counts.pending > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                StatTile("Processing", r.counts.processing.toString(), Modifier.weight(1f))
                StatTile("Available", r.counts.available.toString(), Modifier.weight(1f))
            }
            PartialErrors(r.errors)
        }
    }
}

/* ---------------------------------------------------------------- poster rails */

private val RAIL_WIDTH = 108.dp

@Composable
private fun RailSkeleton() {
    Row(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        repeat(4) {
            Column(Modifier.width(RAIL_WIDTH)) {
                SkeletonBox(Modifier.fillMaxWidth().height(RAIL_WIDTH * 1.5f), AppShapes.poster)
                Spacer(Modifier.height(Spacing.s))
                SkeletonBox(Modifier.fillMaxWidth(0.9f).height(14.dp))
                Spacer(Modifier.height(6.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.6f).height(12.dp))
                Spacer(Modifier.height(6.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.5f).height(12.dp))
            }
        }
    }
}

@Composable
private fun RailItem(service: ServiceConfig, poster: ImageRef?, title: String, line2: String?, line3: String?, done: Boolean, onClick: (() -> Unit)?) {
    Column(
        Modifier.width(RAIL_WIDTH).clip(AppShapes.poster).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box {
            Poster(poster?.service ?: service, poster?.path, Modifier.fillMaxWidth(), title = title)
            if (done) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, "Downloaded", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp)) }
            }
        }
        Spacer(Modifier.height(Spacing.s))
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line2.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line3.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val SHORT_DATE = DateTimeFormatter.ofPattern("d MMM")

private fun whenLabel(item: UpNextItem): String {
    val zone = ZoneId.systemDefault()
    val at = item.at.atZone(zone)
    val days = ChronoUnit.DAYS.between(LocalDate.now(zone), at.toLocalDate())
    val day = when {
        days == 0L -> "Today"
        days == 1L -> "Tomorrow"
        days in 2..6 -> at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        else -> at.format(SHORT_DATE)
    }
    return if (item.allDay) day else "$day · ${at.format(TIME)}"
}

@Composable
private fun UpNextCard(hub: RefreshHub, arrs: List<ServiceConfig>, nav: NavController) {
    val loader = rememberHubLoader(hub, "dash:upnext:${signature(arrs)}", refreshMs = 5 * 60_000) { loadUpNext(arrs) }
    SectionCard("Up next", icon = Icons.Rounded.Event, onClick = { nav.navigateTab(CalendarRoute) }) {
        CardLoad(loader, placeholder = { RailSkeleton() }) { u ->
            if (u.items.isEmpty()) CardEmpty("Nothing airing or releasing in the next two weeks")
            else LazyRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                items(u.items, key = { it.key }) { i ->
                    RailItem(i.service, i.poster, i.title, i.subtitle, whenLabel(i), i.hasFile) { nav.navigate(i.route) }
                }
            }
            PartialErrors(u.errors)
        }
    }
}

@Composable
private fun RecentCard(hub: RefreshHub, arrs: List<ServiceConfig>, jellyfins: List<ServiceConfig>, nav: NavController) {
    val fromArrs = arrs.isNotEmpty()
    val sources = if (fromArrs) arrs else jellyfins
    val loader = rememberHubLoader(hub, "dash:recent:${if (fromArrs) "arr" else "jf"}:${signature(sources)}", refreshMs = 2 * 60_000) {
        if (fromArrs) loadRecentFromArrs(sources) else loadRecentFromJellyfin(sources)
    }
    SectionCard(
        "Recently added",
        icon = Icons.Rounded.NewReleases,
        onClick = { if (fromArrs) nav.navigateTab(LibraryRoute) else nav.navigate(ServiceRoute(sources.first().id)) },
    ) {
        CardLoad(loader, placeholder = { RailSkeleton() }) { r ->
            if (r.items.isEmpty()) CardEmpty("Nothing imported recently")
            else LazyRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                items(r.items, key = { it.key }) { i ->
                    val route = i.route
                    RailItem(i.service, i.poster, i.title, i.subtitle, i.at?.let { relative(it) }, false, if (route != null) ({ nav.navigate(route) }) else null)
                }
            }
            PartialErrors(r.errors)
        }
    }
}

/* ---------------------------------------------------------------- cleanup (Cleanuparr) */

@Composable
private fun CleanupCard(hub: RefreshHub, cleaners: List<ServiceConfig>, nav: NavController) {
    val loader = rememberHubLoader(hub, "dash:cleanup:${signature(cleaners)}", refreshMs = 2 * 60_000) { loadCleanupSummary(cleaners) }
    val roles = MaterialTheme.statusColors
    SectionCard("Cleanup · last 7 days", icon = Icons.Rounded.Gavel, onClick = { nav.navigate(ServiceRoute(cleaners.first().id)) }) {
        CardLoad(loader, placeholder = {
            StatRow { repeat(3) { SkeletonBox(Modifier.weight(1f).height(72.dp), AppShapes.inner) } }
        }) { c ->
            StatRow {
                StatTile("Strikes", c.strikes.toString(), Modifier.weight(1f), tint = if (c.strikes > 0) roles.warning.color else MaterialTheme.colorScheme.onSurface)
                StatTile("Removed", c.removed.toString(), Modifier.weight(1f), tint = if (c.removed > 0) roles.error.color else MaterialTheme.colorScheme.onSurface)
                StatTile("Replaced", c.replacements.toString(), Modifier.weight(1f))
            }
            if (c.atRisk > 0) {
                StatusPill(
                    "${plural(c.atRisk, "download")} one strike from removal",
                    StatusKind.Warning,
                    icon = Icons.Rounded.WarningAmber,
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                )
            }
            PartialErrors(c.errors)
        }
    }
}

/* ---------------------------------------------------------------- disk */

@Composable
private fun DiskCard(hub: RefreshHub, arrs: List<ServiceConfig>) {
    val loader = rememberHubLoader(hub, "dash:disk:${signature(arrs)}", refreshMs = 5 * 60_000) { loadDisks(arrs) }
    SectionCard("Disk space", icon = Icons.Rounded.Storage) {
        CardLoad(loader, placeholder = { SkeletonRows(2, rowHeight = 32.dp) }) { d ->
            if (d.disks.isEmpty()) CardEmpty("No disks reported")
            d.disks.forEach { DiskRow(it.path, it.free, it.total) }
            PartialErrors(d.errors)
        }
    }
}
