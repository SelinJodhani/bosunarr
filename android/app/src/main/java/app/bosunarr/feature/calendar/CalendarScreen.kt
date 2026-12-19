package app.bosunarr.feature.calendar

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.FullScreenScroll
import app.bosunarr.ui.common.OnTabReselected
import app.bosunarr.ui.common.ServiceImage
import app.bosunarr.ui.common.Tag
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.common.runtime
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.mediaPlaceholderIcon
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private const val DEFAULT_PAST = 1L
private const val WEEK_PAST = 7L

/** One thumbnail size for every agenda row (posters 2:3, album covers square and centred in the same slot). */
private val ThumbWidth = 52.dp
private val ThumbHeight = 78.dp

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

/** Flattened rows of the agenda. */
private sealed interface Agenda {
    data class Header(val day: LocalDate, val count: String?) : Agenda
    data class Item(val entry: CalEntry) : Agenda
    data class Nothing(val day: LocalDate) : Agenda
}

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
                if (list.isEmpty()) out += Agenda.Nothing(day) else list.forEach { out += Agenda.Item(it) }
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
                        data == null -> Column(Modifier.fillMaxSize()) {
                            DayHeader(today, null)
                            repeat(6) { SkeletonRow() }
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
                        else -> LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.fabClearance)) {
                            rows.forEach { r ->
                                when (r) {
                                    is Agenda.Header -> stickyHeader(key = "d${r.day}", contentType = "header") { DayHeader(r.day, r.count) }
                                    is Agenda.Nothing -> item(key = "n${r.day}", contentType = "nothing") { EmptyDay(Modifier.animateItem()) }
                                    is Agenda.Item -> item(key = r.entry.id, contentType = "entry") {
                                        EntryRow(r.entry, Modifier.animateItem()) { nav.navigate(r.entry.primary.route) }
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

/** A quiet "nothing today" line under today's header, so the day still reads as part of the agenda. */
@Composable
private fun EmptyDay(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = Spacing.l, end = Spacing.l, top = Spacing.xs, bottom = Spacing.s)
            .clip(AppShapes.inner)
            .background(cs.surfaceContainerLow)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.EventAvailable, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.m))
        Text("Nothing scheduled today", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    }
}

private fun dayLabel(day: LocalDate, today: LocalDate): Pair<String, String?> {
    val full = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), Locale.getDefault())
    val short = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM"), Locale.getDefault())
    return when (day) {
        today -> "Today" to day.format(short)
        today.plusDays(1) -> "Tomorrow" to day.format(short)
        today.minusDays(1) -> "Yesterday" to day.format(short)
        else -> day.format(full) to null
    }
}

/**
 * Sticky day header: on an opaque surface so rows never show through while it's pinned. Today is a primary
 * container pill; past days are quieter than upcoming ones.
 */
@Composable
private fun DayHeader(day: LocalDate, count: String?, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val (label, secondary) = dayLabel(day, today)
    val cs = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleMedium.emphasized()
    Surface(color = cs.surface, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
                if (day == today) {
                    Surface(color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = AppShapes.pill) {
                        Text(label, style = style, maxLines = 1, modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs))
                    }
                } else {
                    Text(
                        label, style = style, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        color = if (day.isBefore(today)) cs.onSurfaceVariant else cs.onSurface,
                    )
                }
                if (secondary != null) {
                    Spacer(Modifier.width(Spacing.s))
                    Text(secondary, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (count != null) {
                Spacer(Modifier.width(Spacing.m))
                Text(count, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** The row's artwork: the same slot and corners for every kind; albums are square with the music placeholder. */
@Composable
private fun EntryThumb(e: CalEntry) {
    Box(Modifier.width(ThumbWidth).height(ThumbHeight), contentAlignment = Alignment.Center) {
        if (e.music) {
            ServiceImage(
                e.posterService, e.poster, Modifier.size(ThumbWidth).clip(AppShapes.inner),
                contentDescription = e.title, placeholderIcon = mediaPlaceholderIcon(MediaKind.Music),
            )
        } else {
            ServiceImage(
                e.posterService, e.poster, Modifier.fillMaxSize().clip(AppShapes.inner),
                contentDescription = e.title,
                placeholderIcon = mediaPlaceholderIcon(if (e.episodeLabel != null) MediaKind.Series else MediaKind.Movie),
            )
        }
    }
}

@Composable
private fun EntryRow(e: CalEntry, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val timeFormat = remember(ctx) { DateFormat.getTimeFormat(ctx) }
    val status = e.status
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.l, vertical = Spacing.s).alpha(if (e.monitored) 1f else 0.6f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        EntryThumb(e)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(e.title, style = MaterialTheme.typography.titleSmall.emphasized(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                // Albums: a note and the artist (the album is the title).
                if (e.music) Icon(Icons.Rounded.MusicNote, "Album", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(
                    if (e.music) e.network ?: e.releaseLabel else e.episodeLabel ?: e.releaseLabel,
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            val meta = listOfNotNull(
                e.time?.let { timeFormat.format(Date.from(it)) },
                e.network.takeIf { !e.music },
                e.runtime?.let { runtime(it) }?.takeIf { it.isNotEmpty() },
                if (!e.monitored) "Unmonitored" else null,
            ).joinToString(" · ")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                if (e.marker != null) Tag(e.marker, container = cs.tertiaryContainer, content = cs.onTertiaryContainer)
                if (e.is4k) Tag("4K")
                if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val (icon, tint) = when (status) {
            CalStatus.Downloaded -> Icons.Rounded.CheckCircle to cs.primary
            CalStatus.Missing -> Icons.Rounded.ErrorOutline to cs.error
            CalStatus.Upcoming -> Icons.Rounded.Schedule to cs.onSurfaceVariant
        }
        Icon(icon, status.label, tint = tint)
    }
}

/** Loading placeholder with the same geometry as [EntryRow]. */
@Composable
private fun SkeletonRow() {
    val c = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Box(Modifier.width(ThumbWidth).height(ThumbHeight).clip(AppShapes.inner).background(c))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Box(Modifier.fillMaxWidth(0.6f).height(14.dp).clip(AppShapes.pill).background(c))
            Box(Modifier.fillMaxWidth(0.8f).height(12.dp).clip(AppShapes.pill).background(c))
            Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(AppShapes.pill).background(c))
        }
        Box(Modifier.size(24.dp).clip(AppShapes.pill).background(c))
    }
}
