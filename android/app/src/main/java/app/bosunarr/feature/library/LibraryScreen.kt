package app.bosunarr.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.nav.ArtistRoute
import app.bosunarr.nav.LibraryAddRoute
import app.bosunarr.nav.MovieRoute
import app.bosunarr.nav.SeriesRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.FullScreenScroll
import app.bosunarr.ui.common.ScrollToTopOnReselect
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.design.CollapsingFab
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.design.rememberFabExpanded
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.screenMargin
import java.util.Locale

/** Adult (Whisparr) titles never mix into All/Movies; they only show under their own chip. */
private enum class KindFilter(val label: String) { All("All"), Series("Series"), Movies("Movies"), Music("Music"), Adult("Adult") }
private enum class StatusFilter(val label: String) { Any("Any"), Monitored("Monitored"), Missing("Missing"), Downloaded("Downloaded"), Unmonitored("Unmonitored") }
private enum class SortKey(val label: String) { Title("Title"), Added("Recently added"), Year("Year"), Size("Size on disk") }

private fun count(n: Int) = String.format(Locale.getDefault(), "%,d", n)

/** Minimum poster width in the grid: 3 columns on phones, 5–8 on tablets. */
private val PosterMinWidth = 112.dp

@Composable
fun LibraryScreen(nav: NavController) {
    val loaded by app.state.collectAsState()
    val all by app.services.collectAsState()
    val arrs = remember(all) { all.filter { it.serviceType == ServiceType.Sonarr || it.serviceType == ServiceType.Radarr || it.serviceType == ServiceType.Whisparr || it.serviceType == ServiceType.Lidarr } }
    when {
        loaded == null -> AppScaffold("Library", large = true) { p -> LoadingState(Modifier.padding(p)) }
        arrs.isEmpty() -> AppScaffold("Library", large = true) { p ->
            FullScreenScroll(Modifier.padding(p)) { m ->
                EmptyState(
                    Icons.Rounded.Dns, "No Sonarr, Radarr or Lidarr yet", m,
                    hint = "Add a Sonarr, Radarr or Lidarr service to browse your series, movies and music here.",
                    action = "Open Settings", onAction = { nav.navigate(SettingsRoute) },
                    scene = SeaScene.Harbor,
                )
            }
        }
        else -> LibraryContent(nav, arrs)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryContent(nav: NavController, arrs: List<ServiceConfig>) {
    val key = remember(arrs) { arrs.joinToString("|") { "${it.id}@${it.url}#${it.apiKey.hashCode()}" }.hashCode() }
    val loader = rememberLoader("library:$key") { LibraryApi.library(arrs) }
    val state = loader.state

    // Something was added elsewhere: refetch (old data stays on screen meanwhile).
    val version by LibraryStore.version.collectAsState()
    var seenVersion by rememberSaveable { mutableIntStateOf(version) }
    LaunchedEffect(version) {
        if (version != seenVersion) {
            seenVersion = version
            loader.refresh()
        }
    }
    val overrides by LibraryStore.overrides.collectAsState()

    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(KindFilter.All) }
    var status by rememberSaveable { mutableStateOf(StatusFilter.Any) }
    var sort by rememberSaveable { mutableStateOf(SortKey.Title) }
    var sortOpen by remember { mutableStateOf(false) }

    val hasSonarr = arrs.any { it.serviceType == ServiceType.Sonarr }
    val hasRadarr = arrs.any { it.serviceType == ServiceType.Radarr }
    val hasWhisparr = arrs.any { it.serviceType == ServiceType.Whisparr }
    val hasLidarr = arrs.any { it.serviceType == ServiceType.Lidarr }
    val adultIds = remember(arrs) { arrs.filter { it.serviceType == ServiceType.Whisparr }.map { it.id }.toSet() }
    // With only Whisparr configured there's nothing else to show, so "All" includes it.
    val allIncludesAdult = !hasSonarr && !hasRadarr && !hasLidarr
    val byId = remember(arrs) { arrs.associateBy { it.id } }

    val data = state.value
    val loadedItems = remember(data, overrides) { data?.let { LibraryStore.apply(it.items, it.fetchedAt, overrides) } ?: emptyList() }
    // The pool the current kind draws from: adult titles only under the Adult chip.
    val everything = remember(loadedItems, kind, adultIds) {
        when {
            kind == KindFilter.Adult -> loadedItems.filter { it.serviceId in adultIds }
            allIncludesAdult -> loadedItems
            else -> loadedItems.filter { it.serviceId !in adultIds }
        }
    }
    val shown = remember(everything, query, kind, status, sort) {
        val needle = query.trim().lowercase()
        val list = everything.filter { i ->
            when (kind) {
                KindFilter.All, KindFilter.Adult -> true
                KindFilter.Series -> i.kind == LibKind.Series
                KindFilter.Movies -> i.kind == LibKind.Movie
                KindFilter.Music -> i.kind == LibKind.Music
            } &&
                when (status) {
                    StatusFilter.Any -> true
                    StatusFilter.Monitored -> i.monitored
                    StatusFilter.Unmonitored -> !i.monitored
                    StatusFilter.Missing -> i.status == LibStatus.Missing || i.status == LibStatus.Partial
                    StatusFilter.Downloaded -> i.status == LibStatus.Downloaded
                } &&
                (needle.isEmpty() || i.title.lowercase().contains(needle) || i.year?.toString() == needle)
        }
        when (sort) {
            SortKey.Title -> list
            SortKey.Added -> list.sortedByDescending { it.added.orEmpty() }
            SortKey.Year -> list.sortedByDescending { it.year ?: 0 }
            SortKey.Size -> list.sortedByDescending { it.sizeOnDisk }
        }
    }
    val narrowed = query.isNotBlank() || kind != KindFilter.All || status != StatusFilter.Any
    val subtitle = when {
        data == null -> null
        narrowed -> "${count(shown.size)} of ${count(everything.size)}"
        else -> listOfNotNull(
            if (hasSonarr) "${count(everything.count { it.kind == LibKind.Series })} series" else null,
            if (hasRadarr) everything.count { it.kind == LibKind.Movie }.let { "${count(it)} ${if (it == 1) "movie" else "movies"}" } else null,
            if (hasLidarr) everything.count { it.kind == LibKind.Music }.let { "${count(it)} ${if (it == 1) "artist" else "artists"}" } else null,
        ).joinToString(" · ")
    }

    val grid = rememberLazyGridState()
    // Back to the top when the filters change (but not when returning from a detail screen).
    val signature = "$query|$kind|$status|$sort"
    var lastSignature by rememberSaveable { mutableStateOf(signature) }
    LaunchedEffect(signature) {
        if (signature != lastSignature) {
            lastSignature = signature
            grid.scrollToItem(0)
        }
    }

    val addKind = when {
        kind == KindFilter.Adult -> "adult"
        kind == KindFilter.Movies -> "movie"
        kind == KindFilter.Series -> "series"
        kind == KindFilter.Music -> "music"
        hasSonarr -> "series"
        hasRadarr || !hasLidarr -> "movie"
        else -> "music"
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val margin = screenMargin()
    // Labelled at the top, a compact icon FAB while scrolling down through the posters (so it covers less artwork).
    val fabExpanded = rememberFabExpanded(grid)

    AppScaffold(
        "Library",
        subtitle = subtitle,
        large = true,
        // The poster grid uses the whole window (more columns on tablets).
        contentMaxWidth = Dp.Unspecified,
        actions = {
            Box {
                IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                    SortKey.entries.forEach { k ->
                        DropdownMenuItem(
                            text = { Text(k.label) },
                            onClick = { sort = k; sortOpen = false },
                            trailingIcon = { if (k == sort) Icon(Icons.Rounded.Check, "Selected") },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            CollapsingFab("Add", Icons.Rounded.Add, expanded = fabExpanded, onClick = { nav.navigate(LibraryAddRoute(addKind)) })
        },
    ) { p ->
        ScrollToTopOnReselect(grid)
        Column(Modifier.padding(p).fillMaxSize()) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search library") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
                },
                singleLine = true,
                shape = AppShapes.pill,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = margin, vertical = Spacing.xs),
            )
            FilterChipRow(contentPadding = PaddingValues(horizontal = margin)) {
                val kinds = KindFilter.entries.filter {
                    when (it) {
                        KindFilter.All -> true
                        KindFilter.Series -> hasSonarr
                        KindFilter.Movies -> hasRadarr
                        KindFilter.Music -> hasLidarr
                        KindFilter.Adult -> hasWhisparr
                    }
                }
                if (kinds.size > 2) {
                    kinds.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label) },
                            leadingIcon = if (kind == k) ({ Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                        )
                    }
                    VerticalDivider(Modifier.height(24.dp).padding(horizontal = Spacing.xxs))
                }
                StatusFilter.entries.filter { it != StatusFilter.Any }.forEach { f ->
                    FilterChip(
                        selected = status == f,
                        onClick = { status = if (status == f) StatusFilter.Any else f },
                        label = { Text(f.label) },
                        leadingIcon = if (status == f) ({ Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                    )
                }
            }
            val partial = data?.errors.orEmpty()
            if (partial.isNotEmpty()) ErrorBanner(partial.joinToString("\n") { it.message }, Modifier.padding(top = Spacing.xs))
            if (data != null && state.error != null) ErrorBanner(state.error, Modifier.padding(top = Spacing.xs))

            val gridPadding = fabContentPadding(horizontal = margin, top = Spacing.s)
            PullToRefreshBox(
                // Only for the user's pull: refetches after an add elsewhere happen quietly.
                isRefreshing = state.userRefreshing && data != null,
                onRefresh = { loader.pullRefresh() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    data == null && state.error != null -> FullScreenScroll { m ->
                        ErrorState(state.error, m, onRetry = { loader.refresh() })
                    }
                    // Skeleton posters while the first load runs (same grid, so nothing jumps).
                    data == null -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(PosterMinWidth),
                        contentPadding = gridPadding,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                        verticalArrangement = Arrangement.spacedBy(Spacing.l),
                        userScrollEnabled = false,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(18, key = { "sk$it" }, contentType = { "skeleton" }) {
                            SkeletonCard(kind = if (kind == KindFilter.Music) MediaKind.Music else MediaKind.Movie)
                        }
                    }
                    shown.isEmpty() && everything.isEmpty() -> FullScreenScroll(Modifier.expandTopBarFirst()) { m ->
                        EmptyState(
                            Icons.Rounded.VideoLibrary, "Your library is empty", m,
                            hint = if (kind == KindFilter.Music) "Add an artist to start building it." else "Add a series or movie to start building it.",
                            action = "Add", onAction = { nav.navigate(LibraryAddRoute(addKind)) },
                            scene = SeaScene.Harbor,
                        )
                    }
                    shown.isEmpty() -> Column(
                        Modifier.fillMaxSize().expandTopBarFirst().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            Icons.Rounded.SearchOff, "Nothing matches",
                            hint = if (query.isNotBlank()) "No ${kind.takeIf { it != KindFilter.All }?.label?.lowercase() ?: "titles"} match “${query.trim()}” with these filters." else "No titles match these filters.",
                            action = "Clear filters", onAction = { query = ""; kind = KindFilter.All; status = StatusFilter.Any },
                            scene = SeaScene.Spyglass,
                            fullBleed = false,
                        )
                        if (query.isNotBlank()) {
                            TextButton(onClick = { nav.navigate(LibraryAddRoute(addKind, query.trim())) }) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(ButtonDefaults.IconSize))
                                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                                Text("Search to add “${query.trim()}”")
                            }
                        }
                        Spacer(Modifier.height(Spacing.fabClearance))
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(PosterMinWidth),
                        state = grid,
                        contentPadding = gridPadding,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                        verticalArrangement = Arrangement.spacedBy(Spacing.l),
                        modifier = Modifier.fillMaxSize().expandTopBarFirst(),
                    ) {
                        items(shown, key = { it.key }, contentType = { it.kind }) { item ->
                            LibraryPoster(
                                item, byId[item.serviceId],
                                onClick = {
                                    keyboard?.hide()
                                    when (item.kind) {
                                        LibKind.Series -> nav.navigate(SeriesRoute(item.serviceId, item.id))
                                        LibKind.Movie -> nav.navigate(MovieRoute(item.serviceId, item.id))
                                        LibKind.Music -> nav.navigate(ArtistRoute(item.serviceId, item.id))
                                    }
                                },
                                modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                            )
                        }
                    }
                }
            }
        }
    }
}
