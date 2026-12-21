package app.bosunarr.feature.services

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.nav.ServiceEditRoute
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.theme.statusColors
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.caption
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import app.bosunarr.ui.theme.serviceTitle
import app.bosunarr.ui.theme.statValue
import app.bosunarr.ui.common.ServiceStatuses
import app.bosunarr.ui.design.GroupCard
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.ServiceIcon
import app.bosunarr.ui.design.ThinProgress
import app.bosunarr.ui.design.segmentShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import app.bosunarr.ui.theme.emphasized
import app.bosunarr.ui.theme.tabular
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/* ================================================================ refresh hub */

/**
 * Several independent loaders on one screen (dashboard cards, service sections) refreshed together by one
 * pull-to-refresh. Each loader registers its loading state; the indicator spins until all are done.
 */
class RefreshHub {
    var tick by mutableIntStateOf(0)
        private set
    var pulling by mutableStateOf(false)
        internal set
    internal val loading = mutableStateMapOf<String, Boolean>()
    /** Last tick each loader has acted on (plain map: not read by composition). */
    internal val handled = HashMap<String, Int>()

    fun refreshAll() {
        pulling = true
        tick++
    }
}

@Composable
fun rememberRefreshHub(): RefreshHub = remember { RefreshHub() }

/** When each loader key last started a fetch: lets a screen we come back to refresh data that went stale meanwhile. */
private val lastFetch = ConcurrentHashMap<String, Long>()

/**
 * [rememberLoader] tied to a [RefreshHub]: refreshes on pull, polls every [refreshMs] while visible, and refreshes
 * on return when the data is older than [staleMs].
 */
@Composable
fun <T> rememberHubLoader(hub: RefreshHub, key: String, refreshMs: Long? = 30_000, staleMs: Long = 20_000, fetch: suspend () -> T): Loader<T> {
    val loader = rememberLoader(key, refreshMs) {
        lastFetch[key] = System.currentTimeMillis()
        fetch()
    }
    val loading = loader.state.loading
    LaunchedEffect(key, loading) { hub.loading[key] = loading }
    DisposableEffect(key) { onDispose { hub.loading.remove(key) } }
    LaunchedEffect(key, hub.tick) {
        val last = hub.handled.put(key, hub.tick)
        if (last != null && last != hub.tick) loader.refresh()
    }
    LaunchedEffect(key) {
        val t = lastFetch[key]
        if (t != null && System.currentTimeMillis() - t > staleMs) loader.refresh()
    }
    return loader
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubRefreshBox(hub: RefreshHub, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    LaunchedEffect(hub.tick) {
        if (!hub.pulling) return@LaunchedEffect
        delay(350) // let every loader see the tick and start
        withTimeoutOrNull(60_000) { snapshotFlow { hub.loading.values.any { it } }.first { !it } }
        hub.pulling = false
    }
    PullToRefreshBox(isRefreshing = hub.pulling, onRefresh = { hub.refreshAll() }, modifier = modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().expandTopBarFirst()) { content() }
    }
}

/* ================================================================ actions */

/**
 * Runs service actions (commands, grabs, deletes) on an app-wide scope so they finish even if the screen closes,
 * reports the outcome in the app snackbar, and tracks which actions are in flight to disable their buttons.
 */
class ActionRunner(private val snackbar: SnackbarHostState) {
    private val scope = CoroutineScope(app.scope.coroutineContext + Dispatchers.Main.immediate)
    private val busy = mutableStateMapOf<String, Boolean>()

    fun isBusy(key: String) = busy[key] == true

    /** [block] returns the success message (or null for [success]); [after] runs on success and failure (refresh). */
    fun run(key: String, success: String? = null, after: (() -> Unit)? = null, block: suspend () -> String?) {
        if (busy[key] == true) return
        busy[key] = true
        scope.launch {
            val msg = try {
                block() ?: success
            } catch (e: CancellationException) {
                busy.remove(key); throw e
            } catch (e: Exception) {
                e.friendlyMessage()
            }
            busy.remove(key)
            after?.invoke()
            if (msg != null) launch { snackbar.showSnackbar(msg) }
        }
    }

    fun toast(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }
}

@Composable
fun rememberActionRunner(): ActionRunner {
    val snackbar = LocalSnackbar.current
    return remember(snackbar) { ActionRunner(snackbar) }
}

/* ================================================================ frame + navigation */

/** What the enclosing [ServiceFrame] is showing, for its [ServiceHeader]. */
data class ServiceFrameInfo(val service: ServiceConfig, val subtitle: String?)

val LocalServiceFrame = compositionLocalOf<ServiceFrameInfo?> { null }

/**
 * The one service-screen template (every service: arrs, download clients, media servers, tools, Server), as in the
 * Sonarr mockup: a plain top bar with back, the screen's [actions], open-in-browser and Edit; the service's name
 * only fades into the bar once content scrolls. The first item of every service screen is the [ServiceHeader]
 * (56 dp icon, 28 sp name, "● Running · vX" or the screen's own [subtitle]), then [ServiceStats] (three
 * [StatTile]s), then segmented groups: [ActionGroup] ("Quick actions"), [HealthGroup], [StorageGroup], and the
 * service-specific sections (a [SectionCard] / [InfoGroup] / SegmentedGroup each). [CardList] is the scrolling
 * column (FAB padding included). The body is centred at a readable width on tablets.
 */
@Composable
fun ServiceFrame(
    service: ServiceConfig,
    nav: NavController,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    contentMaxWidth: Dp = Spacing.maxContentWidth,
    content: @Composable (PaddingValues) -> Unit,
) {
    val uri = LocalUriHandler.current
    val web = service.serviceType != ServiceType.Server && service.url.startsWith("http")
    AppScaffold(
        service.name,
        onBack = { nav.back() },
        actions = {
            actions()
            if (web) {
                IconButton(onClick = { runCatching { uri.openUri(app.client.baseUrl(service)) } }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open ${service.name} in the browser")
                }
            }
            IconButton(onClick = { nav.navigate(ServiceEditRoute(id = service.id)) }) { Icon(Icons.Rounded.Edit, "Edit service") }
        },
        floatingActionButton = floatingActionButton,
        titleOnScroll = true,
        contentMaxWidth = contentMaxWidth,
    ) { padding ->
        CompositionLocalProvider(LocalServiceFrame provides ServiceFrameInfo(service, subtitle)) { content(padding) }
    }
}

/**
 * The big header of a service screen (mockup `.svh`): the service's 56 dp [ServiceIcon], its name in 28 sp and a
 * status line: "● Running · v4.0.15" (green dot), "● Can't reach" (error) or "Checking…", unless the screen gave
 * [ServiceFrame] its own subtitle (or passes [subtitle] here). Put it first in the screen's scrolling column.
 */
@Composable
fun ServiceHeader(modifier: Modifier = Modifier, service: ServiceConfig? = null, subtitle: String? = null) {
    val frame = LocalServiceFrame.current
    val s = service ?: frame?.service ?: return
    val custom = subtitle ?: frame?.subtitle
    val status = ServiceStatuses.get(s)
    val version = status?.version?.let { "v" + it.removePrefix("v") }
    val (dot, line) = when {
        custom != null -> null to custom
        status == null -> MaterialTheme.colorScheme.outline to "Checking…"
        status.ok -> okColor() to listOfNotNull("Running", version).joinToString(" · ")
        else -> MaterialTheme.colorScheme.error to "Can't reach"
    }
    Row(
        modifier.fillMaxWidth().padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.xs, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServiceIcon(s.serviceType, size = AppSizes.appTile)
        Spacer(Modifier.width(Spacing.rowIconGap))
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.serviceTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dot != null) {
                    StatusDot(dot, size = Spacing.s)
                    Spacer(Modifier.width(Spacing.tight))
                }
                Text(line, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Switch bottom-bar tab (keeps each tab's back stack). */
fun NavController.navigateTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/* ================================================================ colours */

@Composable
fun isDarkScheme(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** "Online / OK" colour: the theme's online status role (harmonised with the wallpaper colours). */
@Composable
fun okColor(): Color = MaterialTheme.statusColors.online.color

/** "Warning" colour: the theme's warning status role. */
@Composable
fun warnColor(): Color = MaterialTheme.statusColors.warning.color

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/* ================================================================ cards */

/** Corner radius of every section card (inner tiles use 16dp with 16dp gutters, so the curves nest). */
val CardShape = AppShapes.card

/**
 * A titled section of a service screen in the Pixel-Settings style: the [title] as a primary-coloured group label
 * (with optional [trailing] content, e.g. a pill or a "See all" link) above a single-segment group
 * (surfaceContainerLow, 22 dp corners) holding [content]. Tappable (chevron in the label row) when [onClick] is set.
 * [icon] is accepted for older call sites but not drawn: group labels have no icons in the approved design.
 * Content rows inside use 16 dp horizontal padding. When the content is a list of rows, prefer
 * SectionHeader + SegmentedGroup so each row gets its own segment.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(
            title,
            trailing = if (trailing != null || onClick != null) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        trailing?.invoke()
                        if (onClick != null) {
                            IconButton(onClick = onClick) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Open $title", tint = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            } else null,
        )
        GroupCard(onClick = onClick, content = content)
    }
}

/** Body of a card driven by a [Loader]: skeleton first, inline error with retry, stale-refresh note above data. */
@Composable
fun <T> CardLoad(loader: Loader<T>, placeholder: @Composable () -> Unit, content: @Composable (T) -> Unit) {
    val s = loader.state
    val v = s.value
    when {
        v != null -> {
            if (s.error != null) InlineError(s.error, compact = true)
            content(v)
        }
        s.error != null -> InlineError(s.error, onRetry = { loader.refresh() })
        else -> placeholder()
    }
}

@Composable
fun InlineError(message: String, modifier: Modifier = Modifier, compact: Boolean = false, onRetry: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = if (compact) Spacing.xxs else Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(if (compact) 16.dp else 20.dp))
        Spacer(Modifier.width(Spacing.s))
        Text(
            friendlyMessage(message),
            style = if (compact) MaterialTheme.typography.caption else MaterialTheme.typography.rowMeta,
            color = MaterialTheme.colorScheme.error,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onRetry != null) TextButton(onClick = onRetry) { Text("Retry") }
    }
}

/** Muted one-liner for empty states inside a card. */
@Composable
fun CardEmpty(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.rowMeta,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.m),
    )
}

/* ================================================================ skeletons */

@Composable
fun Modifier.shimmer(): Modifier {
    val t = rememberInfiniteTransition(label = "shimmer")
    val a by t.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "alpha")
    return this.alpha(a)
}

@Composable
fun SkeletonBox(modifier: Modifier = Modifier, shape: RoundedCornerShape = AppShapes.thumb) {
    Box(modifier.shimmer().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
}

/** [lines] placeholder rows shaped like a segmented group, while a list loads. */
@Composable
fun SkeletonRows(lines: Int = 3, modifier: Modifier = Modifier, rowHeight: Dp = 64.dp) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.segmentGap)) {
        repeat(lines) { i ->
            val shape = segmentShape(i, lines) as? RoundedCornerShape ?: AppShapes.inner
            SkeletonBox(Modifier.fillMaxWidth().height(rowHeight), shape = shape)
        }
    }
}

/* ================================================================ shared rows */

/**
 * Big number + label (design system "StatTile", mockup `.stat`): surfaceContainerLow, 20 dp corners, 12 × 14 dp
 * padding, a 24 sp Medium number in tabular figures that shrinks rather than clipping ("12.4 MB/s" in a narrow
 * tile at 130 % font) and a 12 sp label that wraps to two lines instead of truncating ("Cutoff unmet"). [tint]
 * colours the number only for problems (e.g. "12 Missing" stays calm; "3 failed" may use the error colour).
 * Tiles go in a [StatRow] with `Modifier.weight(1f)`: there they share the width equally, take the height of the
 * tallest, and draw their numbers at one size (when one value has to shrink to fit, the whole row shrinks with it).
 */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = Spacing.tileHorizontal, vertical = Spacing.tileVertical)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(Spacing.xs))
                }
                val style = MaterialTheme.typography.statValue.copy(color = tint)
                val measurer = rememberTextMeasurer()
                // Width left for the number beside the icon, in px (0 until the tile has been measured once).
                var room by remember { mutableIntStateOf(0) }
                // The largest step at which this tile's value fits on one line.
                val fit = remember(value, room, style, measurer) {
                    if (room <= 0) StatSizes.first()
                    else StatSizes.firstOrNull { sp -> measurer.measure(value, style.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width <= room } ?: StatSizes.last()
                }
                // In a StatRow every tile reports what it needs and all of them draw at the smallest.
                val scale = LocalStatRowScale.current
                val key = remember { Any() }
                if (scale != null) {
                    SideEffect { if (scale.needed[key] != fit) scale.needed[key] = fit }
                    DisposableEffect(scale, key) { onDispose { scale.needed.remove(key) } }
                }
                val shown = minOf(fit, scale?.size ?: fit)
                // The line height stays the style's 30 sp at every step, so shrinking never changes a tile's height.
                Text(
                    value,
                    style = style.copy(fontSize = shown.sp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).onSizeChanged { room = it.width },
                )
            }
            Text(label, style = MaterialTheme.typography.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    val shape = AppShapes.tile
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    // fillMaxHeight: equal heights inside a StatRow (which measures at its tallest tile's intrinsic height).
    if (onClick != null) Surface(onClick = onClick, color = color, shape = shape, modifier = modifier.fillMaxHeight(), content = body)
    else Surface(color = color, shape = shape, modifier = modifier.fillMaxHeight(), content = body)
}

/** The sizes (sp) a [StatTile]'s number steps down through until it fits on one line: 24 sp, the style's, first. */
private val StatSizes = listOf(24, 22, 20, 18, 16, 14, 12)

/**
 * Shared by the tiles of one [StatRow]: the number size each tile needs for its value to fit, so the row can draw
 * every number at the smallest of them.
 */
private class StatRowScale {
    val needed = mutableStateMapOf<Any, Int>()
    val size: Int? get() = needed.values.minOrNull()
}

private val LocalStatRowScale = compositionLocalOf<StatRowScale?> { null }

/**
 * A row of [StatTile]s (give each `Modifier.weight(1f)`): equal widths, the height of the tallest, 8 dp apart, one
 * number size across the row, on the screen margin like the cards below it.
 */
@Composable
fun StatRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val scale = remember { StatRowScale() }
    CompositionLocalProvider(LocalStatRowScale provides scale) {
        Row(
            modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.m, bottom = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            content = content,
        )
    }
}

/** Icon and colours for a health check type ("error" / "warning" / anything else = notice). */
@Composable
private fun healthLook(type: String?): Triple<ImageVector, Color, Color> {
    val st = MaterialTheme.statusColors
    return when (type?.lowercase()) {
        "error" -> Triple(Icons.Rounded.ErrorOutline, st.error.container, st.error.color)
        "warning" -> Triple(Icons.Rounded.WarningAmber, st.warning.container, st.warning.color)
        else -> Triple(Icons.Rounded.Info, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * One health check result as a row: a 40 dp circle in the problem's colour (error / warning / notice), the
 * [message] as title and its [source] under it. Use inside a [SectionCard] or, better, [HealthGroup].
 */
@Composable
fun HealthRow(type: String?, message: String, source: String? = null, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val (icon, container, tint) = healthLook(type)
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon, container = container, tint = tint)
        Spacer(Modifier.width(Spacing.rowIconGap))
        Column(Modifier.weight(1f)) {
            Text(message, style = MaterialTheme.typography.rowTitle, maxLines = 4, overflow = TextOverflow.Ellipsis)
            if (!source.isNullOrBlank()) Text(source, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One health check for a [HealthGroup]. */
data class HealthCheck(val type: String?, val message: String, val source: String? = null, val onClick: (() -> Unit)? = null)

/**
 * The template's "Health" group: one segmented row per problem (error / warning / notice colours), or, when
 * there's nothing wrong, a single calm "No problems" row with a green tick ([checkedNote], e.g. "Checked 5 min
 * ago", under it). Draws its own "Health" label unless [title] is null.
 */
@Composable
fun HealthGroup(checks: List<HealthCheck>, modifier: Modifier = Modifier, title: String? = "Health", checkedNote: String? = null) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionHeader(title)
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
            if (checks.isEmpty()) {
                item { shape ->
                    val ok = MaterialTheme.statusColors.online
                    SegmentedItem("No problems", shape, supporting = checkedNote, icon = Icons.Rounded.Check, iconContainer = ok.container, iconTint = ok.color)
                }
            } else {
                checks.forEach { c ->
                    item { shape ->
                        val (icon, container, tint) = healthLook(c.type)
                        SegmentedItem(
                            c.message, shape, supporting = c.source?.takeIf { it.isNotBlank() }, icon = icon,
                            iconContainer = container, iconTint = tint, supportingLines = 1, onClick = c.onClick,
                        )
                    }
                }
            }
        }
    }
}

/** Colour of a disk bar: primary, turning warning at 85 % used and error at 95 %. */
@Composable
private fun diskColor(used: Float?): Color = when {
    used == null -> MaterialTheme.colorScheme.primary
    used >= 0.95f -> MaterialTheme.colorScheme.error
    used >= 0.85f -> warnColor()
    else -> MaterialTheme.colorScheme.primary
}

private fun usedFraction(free: Long, total: Long?): Float? =
    if (total != null && total > 0) ((total - free).toFloat() / total).coerceIn(0f, 1f) else null

private fun freeText(free: Long, total: Long?): String =
    if (total != null && total > 0) "${bytes(free)} free of ${bytes(total)}" else "${bytes(free)} free"

/**
 * Disk usage as a row (mockup "Storage"): drive icon in a circle, the [path] as title, "1.2 TB free of 4 TB" and a
 * thin bar that turns warning / error as it fills up. Use inside a [SectionCard] or, better, [StorageGroup].
 */
@Composable
fun DiskRow(path: String, free: Long, total: Long?, modifier: Modifier = Modifier, note: String? = null) {
    val used = usedFraction(free, total)
    Row(modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        RowIcon(Icons.Rounded.Storage)
        Spacer(Modifier.width(Spacing.rowIconGap))
        Column(Modifier.weight(1f)) {
            Text(path, style = MaterialTheme.typography.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(freeText(free, total), note).joinToString(" · "), style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            if (used != null) {
                Spacer(Modifier.height(Spacing.s))
                ThinProgress(used, color = diskColor(used))
            }
        }
    }
}

/** One disk for a [StorageGroup]. */
data class DiskItem(val path: String, val free: Long, val total: Long?, val note: String? = null)

/** The template's "Storage" group: one segmented row per disk (free space + usage bar). Nothing when empty. */
@Composable
fun StorageGroup(disks: List<DiskItem>, modifier: Modifier = Modifier, title: String? = "Storage") {
    if (disks.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionHeader(title)
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
            disks.forEach { d ->
                item { shape ->
                    val used = usedFraction(d.free, d.total)
                    SegmentedItem(
                        d.path, shape,
                        supporting = listOfNotNull(freeText(d.free, d.total), d.note).joinToString(" · "),
                        icon = Icons.Rounded.Storage,
                        supportingLines = 2,
                        progress = used,
                        progressColor = diskColor(used),
                    )
                }
            }
        }
    }
}

/** Label/value line for detail lists ("Version", "4.0.11"): 13 sp label column, 15 sp value. */
@Composable
fun InfoLine(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xs + 1.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(112.dp).padding(top = 1.dp))
        Text(value, style = MaterialTheme.typography.rowTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/* ================================================================ service template pieces */

/** One key–value fact for an [InfoGroup]: "Version" → "4.0.11". [onClick] makes it tappable (copy, open). */
data class InfoItem(val label: String, val value: String, val icon: ImageVector? = null, val onClick: (() -> Unit)? = null)

/**
 * Key–value facts as a Pixel-Settings segmented group (label as title, value under it), with the standard
 * 16 dp screen margin. Use instead of hand-rolled label/value rows on service screens.
 */
@Composable
fun InfoGroup(items: List<InfoItem>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    SegmentedGroup(modifier.padding(horizontal = Spacing.l)) {
        items.forEach { i -> row(i.label, supporting = i.value, icon = i.icon, onClick = i.onClick) }
    }
}

/** One action of an [ActionGroup] ("Search missing", "Restart"). [busy] disables it while it runs. */
data class ServiceAction(
    val label: String,
    val icon: ImageVector? = null,
    val busy: Boolean = false,
    val destructive: Boolean = false,
    /** Optional second line ("12 episodes", "Last run 2 h ago"). */
    val supporting: String? = null,
    val onClick: () -> Unit,
)

/**
 * A service's actions in one consistent place, as in the mockup's "Quick actions": a primary group label and one
 * segmented row per action (icon in a 40 dp circle, label, optional [ServiceAction.supporting] line); the whole row
 * is the button. While an action runs ([ServiceAction.busy]) its row is disabled and shows a small spinner.
 * Destructive actions use the error colour (and should confirm with a ConfirmSheet). [icon] is accepted for older
 * call sites but not drawn (group labels have no icons).
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun ActionGroup(actions: List<ServiceAction>, modifier: Modifier = Modifier, title: String? = "Quick actions", icon: ImageVector? = null) {
    if (actions.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionHeader(title)
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
            actions.forEach { a ->
                item { shape ->
                    SegmentedItem(
                        a.label, shape,
                        modifier = Modifier.alpha(if (a.busy) 0.6f else 1f),
                        supporting = a.supporting,
                        icon = a.icon,
                        iconContainer = if (a.destructive) cs.errorContainer else cs.surfaceContainerHigh,
                        iconTint = if (a.destructive) cs.onErrorContainer else cs.onSurfaceVariant,
                        titleColor = if (a.destructive) cs.error else Color.Unspecified,
                        onClick = if (a.busy) null else a.onClick,
                        trailing = if (a.busy) {
                            { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }
                        } else null,
                    )
                }
            }
        }
    }
}

/** The service's headline numbers: a [StatRow] of [StatTile]s with the standard margins. */
@Composable
fun ServiceStats(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = StatRow(modifier, content)
