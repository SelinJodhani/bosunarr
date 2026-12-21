package app.bosunarr.feature.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.navigation.NavController
import app.bosunarr.data.ServiceConfig
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.Poster
import app.bosunarr.ui.common.ServiceImage
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.date
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.runtime
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.ui.design.CenteredContent
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.feature.library.ExpandableText
import app.bosunarr.feature.library.HeroIconAction
import app.bosunarr.feature.library.HeroPrimaryAction
import app.bosunarr.ui.design.HeaderStyle
import app.bosunarr.ui.design.HeroHeader
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.caption
import app.bosunarr.ui.theme.chipLabel
import app.bosunarr.ui.theme.posterTitle
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PersonAvatar
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.screenMargin
import app.bosunarr.ui.theme.statusColors
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

/* ------------------------------------------------------------------ Detail model */

data class SeasonRow(val number: Int, val name: String, val episodes: Int, val airDate: String?, val status: Avail, val status4k: Avail)

data class MediaDetail(
    val type: String,
    val d: SeerrDetail,
    val item: MediaItem,
    val seasons: List<SeasonRow>,
    /** Seerr has a 4K Radarr (movie) / Sonarr (tv) configured. */
    val can4k: Boolean,
    val canManage: Boolean,
    val servers: List<ArrServer>,
    /** The Seerr user may request (REQUEST permission, not just Manage requests). */
    val canRequest: Boolean = true,
) {
    val isMovie get() = type == "movie"
    val regularOpen get() = if (isMovie) item.status == Avail.None else seasons.any { it.status == Avail.None }
    val uhdOpen get() = can4k && (if (isMovie) item.status4k == Avail.None else seasons.any { it.status4k == Avail.None })
    val requests: List<SeerrRequest> get() = d.mediaInfo?.requests.orEmpty().sortedByDescending { it.createdAt.orEmpty() }
}

suspend fun loadDetail(s: ServiceConfig, type: String, id: Int): MediaDetail = coroutineScope {
    val servers = async { Seerr.servers(s, type) }
    val manage = async { Seerr.canManage(s) }
    val request = async { Seerr.canRequest(s) }
    val d =Seerr.detail(s, type, id)
    val item = SeerrResult(
        id = id, mediaType = type, title = d.title, name = d.name, posterPath = d.posterPath, backdropPath = d.backdropPath,
        releaseDate = d.releaseDate, firstAirDate = d.firstAirDate, voteAverage = d.voteAverage, mediaInfo = d.mediaInfo,
    ).toItem() ?: throw IllegalStateException("Not found")
    Peek.remember(listOf(item))
    MediaDetail(type, d, item, seasonsOf(type, d), servers.await().any { it.is4k }, manage.await(), servers.await(), request.await())
}

/** Per-season status per copy; a pending/approved request counts even before Seerr updates the season rows. */
private fun seasonsOf(type: String, d: SeerrDetail): List<SeasonRow> {
    if (type != "tv") return emptyList()
    val mi = d.mediaInfo
    val rows = mi?.seasons.orEmpty().associateBy { it.seasonNumber }
    val requested = HashMap<String, Avail>()
    for (r in mi?.requests.orEmpty()) {
        val a = when (r.reqStatus) { ReqStatus.Pending -> Avail.Pending; ReqStatus.Approved -> Avail.Processing; else -> continue }
        for (se in r.seasons) requested["${if (r.is4k) 1 else 0}:${se.seasonNumber}"] = a
    }
    fun merge(a: Avail, req: Avail?) = if (a == Avail.None && req != null) req else a
    return d.seasons.filter { it.seasonNumber > 0 }.sortedBy { it.seasonNumber }.distinctBy { it.seasonNumber }.map { x ->
        val st = rows[x.seasonNumber]
        SeasonRow(
            x.seasonNumber, x.name?.takeIf { it.isNotBlank() } ?: "Season ${x.seasonNumber}", x.episodeCount, x.airDate,
            merge(avail(st?.status), requested["0:${x.seasonNumber}"]), merge(avail(st?.status4k), requested["1:${x.seasonNumber}"]),
        )
    }
}

/** The request buttons: explicit about which copy each asks for. `uhd` null = let the sheet decide. */
private data class RequestButton(val label: String, val uhd: Boolean?)

private fun requestButtons(m: MediaDetail): List<RequestButton> {
    if (m.isMovie) {
        if (m.item.status == Avail.None) return listOf(RequestButton(if (m.item.status4k != Avail.None) "Request HD" else "Request", false))
        if (m.can4k && m.item.status4k == Avail.None) return listOf(RequestButton("Request 4K", true))
        return emptyList()
    }
    val open = m.seasons.count { it.status == Avail.None }
    if (open > 0) return listOf(RequestButton(if (open < m.seasons.size) "Request more seasons" else "Request", null))
    if (m.can4k && m.seasons.any { it.status4k == Avail.None }) return listOf(RequestButton("Request 4K", true))
    return emptyList()
}

/* ------------------------------------------------------------------ Screen */

@Composable
fun MediaScreen(nav: NavController, type: String, tmdbId: Int) {
    val list = rememberSeerrServices()
    val service = list?.let { currentSeerr(it) }
    if (list == null || service == null || (type != "movie" && type != "tv")) {
        AppScaffold(if (list != null) "Discover" else "", onBack = { nav.back() }) { p -> if (list != null) NoSeerr(nav, Modifier.padding(p)) }
        return
    }
    key(service.id) { MediaContent(nav, service, type, tmdbId) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MediaContent(nav: NavController, s: ServiceConfig, type: String, id: Int) {
    val loader = rememberLoader("seerr-detail:${s.id}:$type:$id") { loadDetail(s, type, id) }
    val related = rememberLoader("seerr-related:${s.id}:$type:$id") {
        coroutineScope {
            val recs = async { runCatchingCancellable { Seerr.related(s, type, id, "recommendations") }.getOrElse { emptyList() } }
            val similar = async { runCatchingCancellable { Seerr.related(s, type, id, "similar") }.getOrElse { emptyList() } }
            recs.await() to similar.await()
        }
    }
    val ratings = rememberLoader("seerr-ratings:${s.id}:$type:$id") { Seerr.ratings(s, type, id) }
    OnSeerrWrite { loader.refresh() }

    val peek = remember(type, id) { Peek.get(type, id) }
    val m = loader.value
    val item = m?.item ?: peek
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current

    var sheetFor by remember { mutableStateOf<Boolean?>(null) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var confirmDecline by remember { mutableStateOf<SeerrRequest?>(null) }
    var busyRequest by remember { mutableStateOf<Int?>(null) }

    fun act(r: SeerrRequest, action: Seerr.Action) {
        busyRequest = r.id
        scope.launch {
            try {
                Seerr.act(s, r.id, action)
                snackbar.showSnackbar(if (action == Seerr.Action.Approve) "Request approved" else "Request declined")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                snackbar.showSnackbar(e.friendlyMessage())
            } finally {
                busyRequest = null
            }
        }
    }

    val list = rememberLazyListState()
    val density = LocalDensity.current
    val solid by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > with(density) { (HeroBackdrop - 96.dp).toPx() } } }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Light status-bar icons while the backdrop is behind them; the theme's own once the bar turns solid.
    LightStatusBarIcons(!solid)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = navBottom + Spacing.xxl)) {
                item(key = "hero") {
                    HeroHeader(
                        s,
                        backdropPath = tmdbImage(item?.backdropPath, "w1280"),
                        posterPath = tmdbImage(item?.posterPath, "w342"),
                        title = item?.title.orEmpty(),
                        kind = if (type == "tv") MediaKind.Series else MediaKind.Movie,
                        metadata = item?.let { metaLine(it, m) },
                        status = item?.let { heroStatus(it) }?.first,
                        statusKind = item?.let { heroStatus(it) }?.second ?: StatusKind.Neutral,
                        backdropHeight = HeroBackdrop,
                        actions = {
                            HeroActions(
                                m,
                                onRequest = { uhd -> sheetFor = uhd; sheetOpen = true },
                                serviceName = s.name,
                                onOpen = { runCatching { uri.openUri("${s.url.trimEnd('/')}/$type/$id") } },
                            )
                        },
                    )
                }
                item(key = "status") { CenteredContent { StatusRow(item, ratings.value.orEmpty()) } }
                when {
                    m != null -> {
                        overviewSection(m)
                        if (m.seasons.isNotEmpty()) item(key = "seasons") { CenteredContent { SeasonsSection(m) } }
                        if (m.requests.isNotEmpty()) item(key = "requests") {
                            CenteredContent { RequestsSection(s, m, busyRequest, onApprove = { act(it, Seerr.Action.Approve) }, onDecline = { confirmDecline = it }) }
                        }
                        val cast = m.d.credits.cast.sortedBy { it.order }.distinctBy { it.id }.take(20)
                        if (cast.isNotEmpty()) item(key = "cast") { CastRow(s, cast) }
                        item(key = "details") { CenteredContent { DetailsSection(m, onOpen = { url -> runCatching { uri.openUri(url) } }) } }
                    }
                    loader.state.error != null -> item(key = "error") { ErrorState(loader.state.error!!, Modifier.fillParentMaxSize(), onRetry = { loader.refresh() }) }
                    else -> item(key = "skeleton") { CenteredContent { DetailSkeleton() } }
                }
                related.value?.let { (recs, similar) ->
                    if (recs.isNotEmpty()) item(key = "recs") { MediaCarousel("Recommendations", s, recs, nav) }
                    if (similar.isNotEmpty()) item(key = "similar") { MediaCarousel(if (type == "movie") "Similar movies" else "Similar series", s, similar, nav) }
                }
            }

            val bar by animateColorAsState(if (solid) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent, label = "bar")
            val icon by animateColorAsState(if (solid) MaterialTheme.colorScheme.onSurface else Color.White, label = "icon")
            val scrim by animateColorAsState(if (solid) Color.Transparent else Color.Black.copy(alpha = 0.35f), label = "scrim")
            TopAppBar(
                title = {
                    AnimatedVisibility(solid && item != null, enter = fadeIn(), exit = fadeOut()) {
                        Text(item?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.back() }, colors = IconButtonDefaults.iconButtonColors(containerColor = scrim, contentColor = icon)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
                // "Open in Seerr" moved to the hero's tonal icon buttons (detail mockup).
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bar, scrolledContainerColor = bar, titleContentColor = MaterialTheme.colorScheme.onSurface),
            )
        }
    }

    if (sheetOpen && m != null) {
        RequestSheet(
            s, m, preset4k = sheetFor,
            onDismiss = { sheetOpen = false },
            onDone = { msg -> sheetOpen = false; loader.refresh(); scope.launch { snackbar.showSnackbar(msg) } },
        )
    }
    confirmDecline?.let { r ->
        ConfirmDialog(
            title = "Decline this request?",
            text = "${item?.title.orEmpty()}${if (r.is4k) " (4K)" else ""} — requested by ${r.requestedBy?.label ?: "Unknown"}. The requester will see it as declined.",
            confirm = "Decline", destructive = true,
            onConfirm = { act(r, Seerr.Action.Decline) },
            onDismiss = { confirmDecline = null },
        )
    }
}

/** Which detail screen last set the status-bar icon style (detail → detail navigation overlaps two of them). */
private var statusBarOwner: Any? = null

@Composable
internal fun LightStatusBarIcons(enabled: Boolean) {
    val view = LocalView.current
    val lightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val token = remember { Any() }
    DisposableEffect(view, enabled, lightTheme) {
        var ctx = view.context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        val controller = (ctx as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        statusBarOwner = token
        controller?.isAppearanceLightStatusBars = !enabled && lightTheme
        onDispose {
            // Only the screen that set it puts the theme default back (dark icons on a light theme).
            if (statusBarOwner === token) {
                statusBarOwner = null
                controller?.isAppearanceLightStatusBars = lightTheme
            }
        }
    }
}

/* ------------------------------------------------------------------ Sections */

/** Backdrop height of the hero; the top bar turns solid once it has scrolled away. */
private val HeroBackdrop = 280.dp

private fun metaLine(item: MediaItem, m: MediaDetail?): String {
    val parts = mutableListOf(if (item.mediaType == "movie") "Movie" else "Series")
    item.year?.let { parts += it.toString() }
    if (m != null) {
        val rt = if (m.isMovie) m.d.runtime else m.d.episodeRunTime.firstOrNull()
        runtime(rt).takeIf { it.isNotEmpty() }?.let { parts += it }
        if (!m.isMovie && m.seasons.isNotEmpty()) parts += plural(m.seasons.size, "season")
    }
    return parts.joinToString(" · ")
}

/**
 * The hero's actions (detail mockup): the request as a filled primary button taking the free width (explicit about
 * which copy), a tonal "4K" action when both copies of a movie are still open, then the tonal "Open in Seerr" icon
 * button. A quiet placeholder while the detail loads.
 */
@Composable
private fun RowScope.HeroActions(m: MediaDetail?, onRequest: (Boolean?) -> Unit, serviceName: String, onOpen: () -> Unit) {
    when {
        m == null -> SkeletonBox(Modifier.weight(1f).height(AppSizes.iconButton), shape = RoundedCornerShape(percent = 50))
        !m.canRequest -> Spacer(Modifier.weight(1f))
        else -> {
            val buttons = requestButtons(m)
            buttons.forEach { b -> HeroPrimaryAction(Icons.Rounded.Add, b.label, onClick = { onRequest(b.uhd) }, modifier = Modifier.weight(1f)) }
            if (buttons.isEmpty()) Spacer(Modifier.weight(1f))
            // A second, explicit 4K action when both copies are still open (movie: HD + 4K).
            if (m.isMovie && buttons.firstOrNull()?.uhd == false && m.uhdOpen) {
                FilledTonalButton(onClick = { onRequest(true) }, modifier = Modifier.heightIn(min = AppSizes.iconButton).semantics { contentDescription = "Request 4K" }) { Text("4K") }
            }
        }
    }
    HeroIconAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open in $serviceName", onClick = onOpen)
}

/** The hero's status line: every copy that's been asked for (further-along first), in the headline copy's colour. */
private fun heroStatus(item: MediaItem): Pair<String, StatusKind>? {
    val both = item.status != Avail.None && item.status4k != Avail.None
    val copies = listOf(false to item.status, true to item.status4k).filter { it.second != Avail.None }
    if (copies.isEmpty()) return null
    val (lead, uhd) = headline(item.status, item.status4k)
    val ordered = if (uhd) copies.reversed() else copies
    val kind = when (lead.tone) {
        Tone.Ok -> StatusKind.Online
        Tone.Partial, Tone.Progress -> StatusKind.Info
        Tone.Bad -> StatusKind.Error
        Tone.Wait -> StatusKind.Neutral
    }
    return ordered.joinToString(" · ") { (u, a) -> copyLabel(a, u, both) } to kind
}

/** Ratings under the hero (availability is the hero's status line). From the list item too, so it's there on the first frame. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusRow(item: MediaItem?, ratings: List<Seerr.Rating>) {
    val tmdb = item?.rating
    if (tmdb == null && ratings.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.titleInset).padding(top = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (tmdb != null) RatingChip("TMDb", String.format(Locale.US, "%.1f", tmdb), star = true)
        ratings.forEach { RatingChip(it.label, it.value, it.star) }
    }
}

/** Mockup `.chip`: 32 dp, fully rounded, surfaceContainerHigh, 13 sp SemiBold; the star in the warning role. */
@Composable
private fun RatingChip(label: String, value: String, star: Boolean) {
    Surface(shape = AppShapes.pill, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.heightIn(min = 32.dp).padding(horizontal = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            if (star) {
                Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = MaterialTheme.statusColors.warning.color)
                Spacer(Modifier.width(Spacing.xs))
            }
            Text("$label $value", style = MaterialTheme.typography.chipLabel, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.overviewSection(m: MediaDetail) {
    val d = m.d
    if (d.overview.isNullOrBlank() && d.tagline.isNullOrBlank() && d.genres.isEmpty()) return
    item(key = "overview") {
        CenteredContent {
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.titleInset).padding(top = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (!d.tagline.isNullOrBlank()) Text(d.tagline, style = MaterialTheme.typography.rowTitle, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Mockup `.ov`: 14 sp onSurfaceVariant, expands on tap (shared with the Library detail).
                if (!d.overview.isNullOrBlank()) ExpandableText(d.overview, collapsedLines = 5)
                if (d.genres.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    d.genres.distinctBy { it.id }.forEach { StatusPill(it.name, StatusKind.Neutral) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeasonsSection(m: MediaDetail) {
    Column {
        SectionHeader("Seasons", Modifier.padding(top = Spacing.s))
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
            m.seasons.forEach { se ->
                row(
                    se.name,
                    supporting = listOfNotNull(plural(se.episodes, "episode"), yearOf(se.airDate)?.toString()).joinToString(" · "),
                    trailing = {
                        if (se.status != Avail.None || se.status4k != Avail.None) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.End), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                if (se.status != Avail.None) StatusBadge(se.status.label, se.status.tone)
                                if (se.status4k != Avail.None) StatusBadge(copyLabel(se.status4k, true), se.status4k.tone)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RequestsSection(s: ServiceConfig, m: MediaDetail, busy: Int?, onApprove: (SeerrRequest) -> Unit, onDecline: (SeerrRequest) -> Unit) {
    Column {
        SectionHeader("Requests", Modifier.padding(top = Spacing.s))
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
            m.requests.forEach { r ->
                item { shape -> RequestItem(s, r, shape, canManage = m.canManage, busy = busy == r.id, onApprove = { onApprove(r) }, onDecline = { onDecline(r) }) }
            }
        }
    }
}

@Composable
private fun RequestItem(s: ServiceConfig, r: SeerrRequest, shape: Shape, canManage: Boolean, busy: Boolean, onApprove: () -> Unit, onDecline: () -> Unit) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.rowVertical), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(r.reqStatus.label, r.reqStatus.tone)
                if (r.is4k) StatusPill("4K", StatusKind.Neutral)
                seasonsLabel(r.seasons.map { it.seasonNumber })?.let { Text(it, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            RequesterLine(s, r)
            if (canManage && r.reqStatus == ReqStatus.Pending) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.End)) {
                OutlinedButton(onClick = onDecline, enabled = !busy) {
                    Icon(Icons.Rounded.Close, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing)); Text("Decline")
                }
                FilledTonalButton(onClick = onApprove, enabled = !busy) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing)); Text("Approve")
                }
            }
        }
    }
}

/** Avatar + "Name · 3 days ago". */
@Composable
fun RequesterLine(s: ServiceConfig, r: SeerrRequest, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val avatar = r.requestedBy?.avatar?.let { a ->
            when {
                a.startsWith("//") -> "https:$a"
                a.startsWith("/") || a.startsWith("https://") || a.startsWith("http://") -> a
                else -> null
            }
        }
        PersonAvatar(r.requestedBy?.label, service = s, imagePath = avatar, size = 20.dp)
        Spacer(Modifier.width(Spacing.tight))
        Text(
            listOf(r.requestedBy?.label ?: "Unknown", relative(r.createdAt)).filter { it.isNotEmpty() }.joinToString(" · "),
            style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

fun seasonsLabel(s: List<Int>): String? {
    val list = s.distinct().sorted()
    return when {
        list.isEmpty() -> null
        list.size > 4 -> "${list.size} seasons"
        else -> list.joinToString(", ") { "S$it" }
    }
}

@Composable
private fun CastRow(s: ServiceConfig, cast: List<SeerrCast>) {
    val margin = screenMargin()
    Column {
        SectionHeader("Cast", Modifier.padding(top = Spacing.s), horizontalPadding = margin, style = HeaderStyle.Content)
        LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            items(cast, key = { it.id }, contentType = { "person" }) { c ->
                Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ServiceImage(s, tmdbImage(c.profilePath, "w185"), Modifier.size(76.dp).clip(CircleShape), contentDescription = c.name, placeholderIcon = Icons.Rounded.Person)
                    Text(c.name, style = MaterialTheme.typography.posterTitle, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Spacing.s))
                    Text(c.character.orEmpty(), style = MaterialTheme.typography.caption, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsSection(m: MediaDetail, onOpen: (String) -> Unit) {
    val d = m.d
    val rows = buildList {
        d.status?.takeIf { it.isNotBlank() }?.let { add(InfoItem("Status", it)) }
        date(if (m.isMovie) d.releaseDate else d.firstAirDate).takeIf { it.isNotEmpty() }?.let { add(InfoItem(if (m.isMovie) "Release" else "First aired", it)) }
        (if (m.isMovie) d.productionCompanies.firstOrNull()?.name else d.networks.firstOrNull()?.name)?.takeIf { it.isNotBlank() }?.let { add(InfoItem(if (m.isMovie) "Studio" else "Network", it)) }
        d.credits.crew.firstOrNull { it.job == "Director" }?.name?.let { add(InfoItem("Director", it)) }
    }
    Column {
        SectionHeader("Details", Modifier.padding(top = Spacing.s))
        InfoGroup(rows)
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.l).padding(top = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            d.externalIds.imdbId?.takeIf { it.isNotBlank() }?.let { imdb -> LinkButton("IMDb") { onOpen("https://www.imdb.com/title/$imdb/") } }
            LinkButton("TMDb") { onOpen("https://www.themoviedb.org/${m.type}/${m.item.tmdbId}") }
            d.externalIds.tvdbId?.let { tvdb -> LinkButton("TVDB") { onOpen("https://thetvdb.com/?tab=series&id=$tvdb") } }
        }
    }
}

@Composable
private fun LinkButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing)); Text(label)
    }
}

@Composable
private fun DetailSkeleton() {
    Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SkeletonBox(Modifier.fillMaxWidth().height(14.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(14.dp))
        SkeletonBox(Modifier.fillMaxWidth().height(14.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.6f).height(14.dp))
        Spacer(Modifier.height(Spacing.m))
        SkeletonBox(Modifier.fillMaxWidth().height(120.dp), shape = AppShapes.card)
    }
}
