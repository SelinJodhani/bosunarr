package app.bosunarr.feature.services

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.activity.QbittorrentServiceScreen
import app.bosunarr.feature.plex.PlexServiceScreen
import app.bosunarr.feature.server.ServerServiceScreen
import app.bosunarr.feature.tautulli.TautulliServiceScreen
import app.bosunarr.feature.usenet.NzbgetServiceScreen
import app.bosunarr.feature.usenet.SabnzbdServiceScreen
import app.bosunarr.nav.DiscoverRoute
import app.bosunarr.nav.RequestsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.LocalTopBarState
import app.bosunarr.ui.common.back
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedGroupScope
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import kotlinx.serialization.Serializable
import app.bosunarr.feature.cleanuparr.CleanuparrServiceScreen
import app.bosunarr.feature.tdarr.TdarrServiceScreen
import app.bosunarr.feature.autobrr.AutobrrServiceScreen
import app.bosunarr.feature.maintainerr.MaintainerrServiceScreen

/** A service's own screen; dispatches on its type. */
@Composable
fun ServiceScreen(id: String, nav: NavController) {
    val services by app.services.collectAsState()
    val state by app.state.collectAsState()
    val s = services.firstOrNull { it.id == id } ?: app.service(id)
    if (s == null) {
        AppScaffold("Service", onBack = { nav.back() }) { p ->
            // Still reading the store: blank rather than a false "not found".
            if (state != null) EmptyState(Icons.Rounded.Dns, "Service not found", Modifier.padding(p), hint = "It may have been removed in Settings.", scene = SeaScene.Compass)
        }
        return
    }
    when (s.serviceType) {
        ServiceType.Sonarr, ServiceType.Radarr, ServiceType.Whisparr, ServiceType.Lidarr -> ArrServiceScreen(s, nav)
        ServiceType.Prowlarr -> ProwlarrServiceScreen(s, nav)
        ServiceType.Bazarr -> BazarrServiceScreen(s, nav)
        // Emby shares Jellyfin's API and screen; the differences live in net/MediaBrowser.kt.
        ServiceType.Jellyfin, ServiceType.Emby -> JellyfinServiceScreen(s, nav)
        ServiceType.Jellystat -> JellystatServiceScreen(s, nav)
        ServiceType.Plex -> PlexServiceScreen(s, nav)
        ServiceType.Tautulli -> TautulliServiceScreen(s, nav)
        ServiceType.Wizarr -> WizarrServiceScreen(s, nav)
        ServiceType.Jellyseerr, ServiceType.Overseerr -> SeerrServiceScreen(s, nav)
        ServiceType.QBittorrent -> QbittorrentServiceScreen(s, nav)
        // Transmission and Deluge are mapped onto the qBittorrent model and share its screen.
        ServiceType.Transmission, ServiceType.Deluge -> QbittorrentServiceScreen(s, nav)
        ServiceType.Server -> ServerServiceScreen(s, nav)
        ServiceType.Sabnzbd -> SabnzbdServiceScreen(s, nav)
        ServiceType.Nzbget -> NzbgetServiceScreen(s, nav)
        ServiceType.Cleanuparr -> CleanuparrServiceScreen(s, nav)
        ServiceType.Tdarr -> TdarrServiceScreen(s, nav)
        ServiceType.Autobrr -> AutobrrServiceScreen(s, nav)
        ServiceType.Maintainerr -> MaintainerrServiceScreen(s, nav)
        null -> AppScaffold(s.name, onBack = { nav.back() }) { p ->
            EmptyState(Icons.Rounded.Dns, "Unsupported service", Modifier.padding(p), hint = "Bosunarr doesn't know this kind of service. Check its type in Settings.")
        }
    }
}

/* ================================================================ shared screen bodies */

/**
 * Tabs under the app bar + the selected tab's body ("ServiceTabs"). Tab choice survives rotation and navigation.
 * Inside a [ServiceFrame] the service's big [ServiceHeader] sits above the tabs ([header]), so tabbed service
 * screens open with the same icon + name + status as the others; tab bodies then start with their stats.
 */
@Composable
fun TabbedBody(tabs: List<String>, modifier: Modifier = Modifier, header: Boolean = true, content: @Composable (Int) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Tint with the top bar when content scrolls under them, so bar + tabs read as one header.
    val scrolled = (LocalTopBarState.current?.overlappedFraction ?: 0f) > 0.01f
    val container by animateColorAsState(
        if (scrolled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background,
        tween(300),
        label = "tabs",
    )
    Column(modifier.fillMaxSize()) {
        if (header) ServiceHeader(Modifier.padding(bottom = Spacing.s))
        PrimaryTabRow(selectedTabIndex = tab, containerColor = container) {
            tabs.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1, overflow = TextOverflow.Ellipsis) })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content(tab) }
    }
}

/**
 * The scrolling column of a service screen with the standard gutters and bottom clearance. Sections bring their own
 * spacing (group labels, stat row), so items sit close together like the mockup's grouped lists.
 */
@Composable
fun CardList(modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier.fillMaxSize(),
        // Bottom: clear of an extended FAB (service screens with one) and the gesture bar.
        contentPadding = fabContentPadding(top = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        content = content,
    )
}

/**
 * A titled list of rows on a service screen: the primary group label ([title], optional [trailing]) above a
 * segmented group with the standard 16 dp margins. Build rows with `item { shape -> ServiceListRow(…, shape = shape) }`
 * or SegmentedGroupScope.row / switchRow.
 */
@Composable
internal fun RowGroup(
    title: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    build: SegmentedGroupScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionHeader(title, trailing = trailing)
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l), build)
    }
}

/**
 * Column of hand-built segmented rows (pass `segmentShape(i, count)` to each [ServiceListRow]), for groups whose
 * rows come out of a loader and so can't use [RowGroup]'s builder.
 */
@Composable
internal fun SegmentedColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.segmentGap),
        content = content,
    )
}

/** Scrolling list of plain rows (history, search results): no gaps between rows, bottom clearance for a FAB. */
@Composable
internal fun ServiceRowList(modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = fabContentPadding(top = Spacing.xs), content = content)
}

/** A titled group without a card around it (for an [InfoGroup]): section header + content. */
@Composable
internal fun ServiceSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(title)
        content()
    }
}

/** Placeholder for a [ServiceStats] row while its numbers load: the height of a real tile (12 + 30 + 16 + 12 dp). */
@Composable
internal fun ServiceStatsSkeleton(count: Int) {
    ServiceStats { repeat(count) { SkeletonBox(Modifier.weight(1f).height(70.dp), AppShapes.tile) } }
}

/**
 * One row of a list on a service screen (indexer, user, invite, library, session…) in the mockup's row style:
 * [leading] (a 40 dp RowIcon, ServiceIcon or poster thumb), a 15 sp title on one line, a 13 sp [supporting] line
 * in onSurfaceVariant, optional [below] content (tags, a progress bar) and a [trailing] slot; tappable rows get a
 * chevron unless they have their own trailing content. With a [shape] it draws as one segment of a SegmentedGroup
 * (surfaceContainerLow); without, it's transparent (inside a [SectionCard]). [muted] dims the title.
 */
@Composable
internal fun ServiceListRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingColor: Color = Color.Unspecified,
    muted: Boolean = false,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    shape: Shape? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Spacing.l, vertical = if (shape != null) Spacing.rowVertical else Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(Spacing.rowIconGap))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.rowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (muted) cs.onSurfaceVariant else Color.Unspecified,
                )
                if (supporting != null) {
                    Spacer(Modifier.height(Spacing.xxs))
                    Text(
                        supporting,
                        style = MaterialTheme.typography.rowMeta,
                        color = if (supportingColor != Color.Unspecified) supportingColor else cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (below != null) below()
            }
            if (trailing != null) {
                Spacer(Modifier.width(Spacing.s))
                trailing()
            } else if (onClick != null) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.outline)
            }
        }
    }
    when {
        shape != null && onClick != null -> Surface(onClick = onClick, shape = shape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth(), content = body)
        shape != null -> Surface(shape = shape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth(), content = body)
        onClick != null -> Box(modifier.fillMaxWidth().clickable(onClick = onClick)) { body() }
        else -> Box(modifier.fillMaxWidth()) { body() }
    }
}

/* ================================================================ Seerr (Jellyseerr / Overseerr ids) */

@Serializable
private data class SeerrAbout(val version: String? = null, val totalRequests: Int? = null, val totalMediaItems: Int? = null)

@Serializable
private data class SeerrCountResponse(
    val total: Int = 0,
    val pending: Int = 0,
    val approved: Int = 0,
    val processing: Int = 0,
    val available: Int = 0,
    val declined: Int = 0,
)

private data class SeerrOverview(val about: SeerrAbout, val counts: SeerrCountResponse?)

/** Requests live in Discover; this screen gives the version, request counts and the ways in. */
@Composable
private fun SeerrServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val loader = rememberHubLoader(hub, "svc:seerr:${s.id}") {
        val about = app.client.get<SeerrAbout>(s, "/api/v1/settings/about")
        val counts = runCatching { app.client.get<SeerrCountResponse>(s, "/api/v1/request/count") }.getOrNull()
        SeerrOverview(about, counts)
    }
    val about = loader.value?.about
    val version = about?.version
    val facts = listOfNotNull(
        about?.totalRequests?.let { InfoItem("Requests made", it.toString()) },
        about?.totalMediaItems?.let { InfoItem("Media items", it.toString()) },
    )
    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            CardList {
                item("header") { ServiceHeader() }
                item("counts") {
                    Column {
                        CardLoad(loader, placeholder = { ServiceStatsSkeleton(3) }) { o ->
                            val c = o.counts
                            if (c == null) CardEmpty("Request counts aren't available right now")
                            else {
                                ServiceStats {
                                    StatTile("Pending", c.pending.toString(), Modifier.weight(1f), onClick = { nav.navigate(RequestsRoute) })
                                    StatTile("Processing", c.processing.toString(), Modifier.weight(1f))
                                    StatTile("Available", c.available.toString(), Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                item("actions") {
                    val pending = loader.value?.counts?.pending
                    ActionGroup(
                        listOf(
                            ServiceAction(
                                "Requests", Icons.Rounded.Inbox,
                                supporting = pending?.let { if (it == 0) "Nothing waiting" else if (it == 1) "1 waiting for approval" else "$it waiting for approval" },
                            ) { nav.navigate(RequestsRoute) },
                            ServiceAction("Discover", Icons.Rounded.Explore, supporting = "Find something to request") { nav.navigateTab(DiscoverRoute) },
                        ),
                    )
                }
                if (facts.isNotEmpty()) item("about") {
                    ServiceSection("About") { InfoGroup(facts) }
                }
            }
        }
    }
}
