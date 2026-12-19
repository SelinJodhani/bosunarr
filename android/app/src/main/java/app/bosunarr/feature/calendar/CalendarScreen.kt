package app.bosunarr.feature.calendar

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.FullScreenScroll
import app.bosunarr.ui.common.OnTabReselected
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.runtime
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private const val DEFAULT_PAST = 1L
private const val WEEK_PAST = 7L

@Composable
fun CalendarScreen(nav: NavController) {
    val loaded by app.state.collectAsState()
    val all by app.services.collectAsState()
    val arrs = remember(all) { all.filter { it.serviceType == ServiceType.Sonarr || it.serviceType == ServiceType.Radarr || it.serviceType == ServiceType.Lidarr } }
    when {
        loaded == null -> AppScaffold("Calendar", large = true) { p -> LoadingState(Modifier.padding(p)) }
        arrs.isEmpty() -> AppScaffold("Calendar", large = true) { p ->
            FullScreenScroll(Modifier.padding(p)) { m ->
                EmptyState(
                    Icons.Rounded.Dns, "No Sonarr, Radarr or Lidarr yet", m,
                    hint = "Add a Sonarr, Radarr or Lidarr service to see upcoming episodes, movies and albums.",
                    action = "Open Settings", onAction = { nav.navigate(SettingsRoute) },
                    scene = SeaScene.Harbor,
                )
            }
        }
        else -> CalendarContent(nav, arrs)
    }
}

/** Flattened rows of the agenda. Items carry their place in the day so they draw as one segmented group. */
private sealed interface Agenda {
    data class Header(val day: LocalDate, val count: String?) : Agenda
    data class Item(val entry: CalEntry, val index: Int, val count: Int) : Agenda
    data class Nothing(val day: LocalDate) : Agenda
}

/** Agenda rows stay at a readable width on tablets / landscape, centred. */
private val Readable = Modifier.widthIn(max = Spacing.maxContentWidth).fillMaxWidth()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun CalendarContent(nav: NavController, arrs: List<ServiceConfig>) {
    var showPast by rememberSaveable { mutableStateOf(false) }
    val key = remember(arrs) { arrs.joinToString("|") { "${it.id}@${it.url}#${it.apiKey.hashCode()}" }.hashCode() }
    val loader = rememberLoader("calendar:$key", refreshMs = 10 * 60_000L) { CalendarApi.load(arrs, if (showPast) WEEK_PAST else DEFAULT_PAST) }
    val state = loader.state
    val data = state.value

    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Toggling the past week refetches in place (the current list stays until the new one arrives, with a thin
    // progress bar meanwhile); once it lands, showing the past scrolls up so the new days are actually seen.
    var fetchedPast by rememberSaveable { mutableStateOf(showPast) }
    var pendingFrom by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(showPast) {
        if (showPast != fetchedPast) {
            fetchedPast = showPast
            pendingFrom = data ?: Unit
            loader.refresh()
        }
    }
    LaunchedEffect(data, state.error) {
        val from = pendingFrom ?: return@LaunchedEffect
        val arrived = data != null && data !== from
        if (arrived || (state.error != null && !state.loading)) {
            pendingFrom = null
            if (arrived && showPast) list.animateScrollToItem(0)
        }
    }

    val today = LocalDate.now()
    val rows = remember(data, today) {
        val out = mutableListOf<Agenda>()
        if (data != null) {
            val byDay = data.entries.groupBy { it.day }
            val days = (byDay.keys + today).filter { !it.isBefore(data.start) || it == today }.toSortedSet()
            for (day in days) {
                val list = byDay[day].orEmpty()
                out += Agenda.Header(day, countLabel(list))
                if (list.isEmpty()) out += Agenda.Nothing(day) else list.forEachIndexed { i, e -> out += Agenda.Item(e, i, list.size) }
            }
        }
        out
    }
    val todayIndex = rows.indexOfFirst { it is Agenda.Header && it.day == today }.coerceAtLeast(0)

    var scrolledToToday by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(data != null) {
        if (data != null && !scrolledToToday) {
            scrolledToToday = true
            list.scrollToItem(todayIndex)
        }
    }

    AppScaffold(
        "Calendar",
        large = true,
        subtitle = data?.let { d ->
            val n = d.entries.count { !it.day.isBefore(today) }
            if (n == 0) "Nothing in the next 4 weeks" else "$n coming up in the next 4 weeks"
        },
        actions = {
            // "Today" only appears once today's section has scrolled out of view.
            val todayKey = "d$today"
            val todayVisible by remember(todayKey) { derivedStateOf { list.layoutInfo.visibleItemsInfo.any { it.key == todayKey } } }
            AnimatedVisibility(
                visible = data != null && data.entries.isNotEmpty() && !todayVisible,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
            ) {
                FilledTonalButton(
                    onClick = { scope.launch { list.animateScrollToItem(todayIndex) } },
                    contentPadding = PaddingValues(start = Spacing.m, end = Spacing.l),
                    modifier = Modifier.height(36.dp),
                ) {
                    Icon(Icons.Rounded.Today, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text("Today", maxLines = 1)
                }
            }
            CalendarMenu(showPast, onShowPast = { showPast = it })
        },
    ) { p ->
        // Re-tapping the Calendar tab jumps back to today.
        OnTabReselected { if (data != null && data.entries.isNotEmpty()) list.animateScrollToItem(todayIndex) }
        Column(Modifier.padding(p).fillMaxSize()) {
            data?.errors?.takeIf { it.isNotEmpty() }?.let { errs -> ErrorBanner(errs.joinToString("\n") { it.message }) }
            if (data != null && state.error != null) ErrorBanner(state.error)
            PullToRefreshBox(
                // Only for the user's pull: background polls and the past-week toggle stay quiet.
                isRefreshing = state.userRefreshing && data != null,
                onRefresh = { loader.pullRefresh() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                // A downward drag re-expands the large top bar before it pulls the refresh indicator.
                Box(Modifier.fillMaxSize().expandTopBarFirst()) {
                    when {
                        data == null && state.error != null -> FullScreenScroll { m ->
                            ErrorState(state.error, m, onRetry = { loader.refresh() })
                        }
                        data == null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                            DayHeader(today, null, Readable)
                            Column(Readable, verticalArrangement = Arrangement.spacedBy(Spacing.segmentGap)) {
                                repeat(6) { SkeletonRow(segmentShape(it, 6)) }
                            }
                        }
                        data.entries.isEmpty() -> FullScreenScroll { m ->
                            EmptyState(
                                Icons.Rounded.CalendarMonth, "Nothing on the horizon", m,
                                hint = "No monitored episodes, movies or albums in the next 4 weeks.",
                                action = if (showPast) null else "Show past week",
                                onAction = if (showPast) null else ({ showPast = true }),
                                scene = SeaScene.Horizon,
                            )
                        }
                        else -> LazyColumn(
                            state = list,
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
                        ) {
                            rows.forEach { r ->
                                when (r) {
                                    is Agenda.Header -> stickyHeader(key = "d${r.day}", contentType = "header") { DayHeader(r.day, r.count) }
                                    is Agenda.Nothing -> item(key = "n${r.day}", contentType = "nothing") { EmptyDay(Readable.animateItem()) }
                                    is Agenda.Item -> item(key = r.entry.id, contentType = "entry") {
                                        // Segments of one day sit 2 dp apart, like a SegmentedGroup.
                                        val gap = if (r.index > 0) Modifier.padding(top = Spacing.segmentGap) else Modifier
                                        EntryRow(r.entry, segmentShape(r.index, r.count), Readable.animateItem().then(gap)) {
                                            nav.navigate(r.entry.primary.route)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (pendingFrom != null && data != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter))
                }
            }
        }
    }
}

/** "3 episodes", "1 movie", "4 releases" (a mix) for a day's header. */
private fun countLabel(list: List<CalEntry>): String? = when {
    list.isEmpty() -> null
    list.all { it.episodeLabel != null } -> plural(list.size, "episode")
    list.all { it.music } -> plural(list.size, "album")
    list.none { it.episodeLabel != null || it.music } -> plural(list.size, "movie")
    else -> plural(list.size, "release")
}

/** Overflow menu: the past-week switch, labelled. */
@Composable
private fun CalendarMenu(showPast: Boolean, onShowPast: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Show past week") },
                leadingIcon = { Icon(Icons.Rounded.History, null) },
                trailingIcon = { Checkbox(checked = showPast, onCheckedChange = null) },
                onClick = { open = false; onShowPast(!showPast) },
            )
        }
    }
}

/** A quiet "nothing today" segment under today's header, so the day still reads as part of the agenda. */
@Composable
private fun EmptyDay(modifier: Modifier = Modifier) {
    SegmentedItem(
        "Nothing scheduled today",
        AppShapes.card,
        modifier.padding(horizontal = Spacing.l),
        icon = Icons.Rounded.EventAvailable,
    )
}

private fun dayLabel(day: LocalDate, today: LocalDate): String {
    val full = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), Locale.getDefault())
    val short = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM"), Locale.getDefault())
    return when (day) {
        today.plusDays(1) -> "Tomorrow · ${day.format(short)}"
        today.minusDays(1) -> "Yesterday · ${day.format(short)}"
        else -> day.format(full)
    }
}

/**
 * Sticky day header: a group label ([SectionHeader]) on an opaque surface so rows never show through while it's
 * pinned. Today carries a "Today" [StatusPill]; past days are quieter than upcoming ones; the day's count sits on
 * the end.
 */
@Composable
private fun DayHeader(day: LocalDate, count: String?, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val cs = MaterialTheme.colorScheme
    val isToday = day == today
    Surface(color = cs.surface, modifier = Modifier.fillMaxWidth()) {
        Box(contentAlignment = Alignment.TopCenter) {
            SectionHeader(
                dayLabel(day, today),
                modifier = modifier.widthIn(max = Spacing.maxContentWidth),
                color = if (day.isBefore(today)) cs.onSurfaceVariant else Color.Unspecified,
                trailing = if (isToday || count != null) {
                    {
                        Row(
                            Modifier.padding(start = Spacing.s, end = Spacing.s, top = Spacing.s),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                        ) {
                            if (count != null) Text(count, style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant, maxLines = 1)
                            if (isToday) StatusPill("Today", StatusKind.Info, icon = Icons.Rounded.Today)
                        }
                    }
                } else null,
            )
        }
    }
}

@Composable
private fun EntryRow(e: CalEntry, shape: Shape, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val timeFormat = remember(ctx) { DateFormat.getTimeFormat(ctx) }
    val status = e.status
    // Albums: the artist (the album is the title); episodes: "S01E03 · Title"; movies: the release type.
    val what = if (e.music) e.network ?: e.releaseLabel else e.episodeLabel ?: e.releaseLabel
    val meta = listOfNotNull(
        e.time?.let { timeFormat.format(Date.from(it)) },
        e.network.takeIf { !e.music },
        e.runtime?.let { runtime(it) }?.takeIf { it.isNotEmpty() },
        if (e.is4k) "4K" else null,
        if (!e.monitored) "Unmonitored" else null,
    ).joinToString(" · ")
    val kind = when {
        e.music -> MediaKind.Music
        e.episodeLabel != null -> MediaKind.Series
        else -> MediaKind.Movie
    }
    SegmentedItem(
        e.title,
        shape,
        modifier.padding(horizontal = Spacing.l).alpha(if (e.monitored) 1f else 0.6f),
        supporting = if (meta.isEmpty()) what else "$what\n$meta",
        supportingLines = 2,
        leading = { PosterThumb(e.posterService, e.poster, kind = kind) },
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (e.marker != null) StatusPill(e.marker, StatusKind.Info)
                val (icon, tint) = when (status) {
                    CalStatus.Downloaded -> Icons.Rounded.CheckCircle to cs.primary
                    CalStatus.Missing -> Icons.Rounded.ErrorOutline to cs.error
                    CalStatus.Upcoming -> Icons.Rounded.Schedule to cs.outline
                }
                Icon(icon, status.label, tint = tint)
            }
        },
    )
}

/** Loading placeholder with the same geometry as [EntryRow]. */
@Composable
private fun SkeletonRow(shape: Shape) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.rowVertical),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.rowIconGap),
        ) {
            SkeletonBox(Modifier.width(AppSizes.thumbWidth).height(AppSizes.thumbHeight))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                SkeletonBox(Modifier.fillMaxWidth(0.6f).height(14.dp), AppShapes.pill)
                SkeletonBox(Modifier.fillMaxWidth(0.8f).height(12.dp), AppShapes.pill)
            }
        }
    }
}
