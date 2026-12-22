package app.bosunarr.feature.discover

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import app.bosunarr.data.ServiceConfig
import app.bosunarr.nav.DiscoverSectionRoute
import app.bosunarr.nav.MediaRoute
import app.bosunarr.nav.RequestsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.ListPadding
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.ScrollToTopOnReselect
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.SearchField
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.screenMargin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.rememberLazyListState
import app.bosunarr.ui.common.rememberLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(nav: NavController) {
    val list = rememberSeerrServices()
    val service = list?.let { currentSeerr(it) }
    if (list == null || service == null) {
        AppScaffold("Discover", large = true) { p -> if (list != null) NoSeerr(nav, Modifier.padding(p)) }
        return
    }
    key(service.id) { DiscoverContent(nav, list, service) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverContent(nav: NavController, list: List<ServiceConfig>, s: ServiceConfig) {
    val home = rememberLoader("seerr-home:${s.id}") { Seerr.home(s) }
    val pending = rememberLoader("seerr-count:${s.id}", refreshMs = 60_000) { Seerr.count(s).pending }
    // Writes elsewhere (a request, an approval) change statuses and the pending count.
    OnSeerrWrite { pending.refresh(); home.refresh() }
    // Counts pulls to refresh, so the rails that load on their own reload too.
    var pulls by rememberSaveable { mutableIntStateOf(0) }
    val vm: SearchVm = viewModel(key = "seerr-search:${s.id}")
    OnSeerrWrite { vm.refreshOpened(s) }
    val keyboard = LocalSoftwareKeyboardController.current

    // Debounced search: 350 ms after typing stops; clearing applies at once.
    LaunchedEffect(vm.text) {
        val q = vm.text.trim().take(100)
        if (q == vm.state.query) return@LaunchedEffect
        if (q.isNotEmpty()) delay(350)
        vm.search(s, q)
    }
    BackHandler(enabled = vm.text.isNotEmpty()) { vm.text = "" }

    val margin = screenMargin()
    AppScaffold(
        "Discover",
        subtitle = if (list.size > 1) s.name else null,
        large = true,
        // Rails and the search grid use the whole window.
        contentMaxWidth = Dp.Unspecified,
        actions = {
            SeerrPicker(list, s)
            // A labelled tonal button (not a bare inbox icon), with the pending count as a badge.
            val n = pending.value ?: 0
            BadgedBox(
                badge = { if (n > 0) Badge { Text(if (n > 99) "99+" else "$n") } },
                modifier = Modifier.padding(end = Spacing.s),
            ) {
                FilledTonalButton(
                    onClick = { nav.navigate(RequestsRoute) },
                    contentPadding = PaddingValues(start = Spacing.m, end = Spacing.l),
                    modifier = Modifier.height(36.dp).semantics { contentDescription = if (n > 0) "Requests, $n pending" else "Requests" },
                ) {
                    Icon(Icons.Rounded.Inbox, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Requests", maxLines = 1)
                }
            }
        },
    ) { p ->
        Column(Modifier.fillMaxSize().padding(top = p.calculateTopPadding())) {
            // The design-system search pill (52 dp, surfaceContainer), as on Library.
            SearchField(
                value = vm.text,
                onValueChange = { vm.text = it.take(100) },
                placeholder = "Search movies and series",
                // 4 dp under the top bar, as on Library: the pill sits at the same height on both tabs.
                modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.s),
                horizontalMargin = margin,
                onSearch = {
                    val q = vm.text.trim()
                    if (q != vm.state.query) vm.search(s, q)
                    keyboard?.hide()
                },
            )
            Box(Modifier.weight(1f)) {
                if (vm.text.isNotBlank() || vm.state.query.isNotEmpty()) SearchResults(nav, s, vm)
                else Home(nav, s, home, pulls, onRefresh = { home.pullRefresh(); pending.refresh(); pulls++ })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Home(nav: NavController, s: ServiceConfig, home: Loader<List<Seerr.HomeRow>>, pulls: Int, onRefresh: () -> Unit) {
    val st = home.state
    // The spinner is for the user's pull only (not for the quiet reload after a request elsewhere).
    val list = rememberLazyListState()
    ScrollToTopOnReselect(list)
    val margin = screenMargin()
    val sections = remember { Seerr.sections() }
    PullToRefreshBox(isRefreshing = st.userRefreshing && st.value != null, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().expandTopBarFirst(), state = list, contentPadding = ListPadding) {
            val rows = st.value
            when {
                rows != null -> {
                    if (st.error != null) item(key = "error") { ErrorBanner(st.error, horizontalMargin = margin) }
                    if (rows.isEmpty()) item(key = "empty") { EmptyState(Icons.Rounded.SearchOff, "Nothing in sight", Modifier.fillParentMaxSize(), hint = "${s.name} didn't return any titles.", scene = SeaScene.Spyglass) }
                    else {
                        val loaded = rows.associateBy { it.id }
                        items(sections.filter { !it.core || it.id in loaded }, key = { it.id }, contentType = { "rail" }) { section ->
                            val row = loaded[section.id]
                            if (row != null) MediaCarousel(row.title, s, row.items, nav, Modifier.animateItem(), seeAll(nav, row))
                            else LazyRail(section, s, nav, pulls, Modifier.animateItem())
                        }
                    }
                }
                st.error != null -> item(key = "error") { ErrorState(st.error, Modifier.fillParentMaxSize(), onRetry = { home.refresh() }) }
                else -> items(5, key = { "sk$it" }, contentType = { "skeleton" }) { CarouselSkeleton() }
            }
        }
    }
}

private fun seeAll(nav: NavController, row: Seerr.HomeRow): (() -> Unit)? =
    if (row.more) ({ nav.navigate(DiscoverSectionRoute(row.id)) }) else null

/** A rail that loads when it first comes into reach. Takes no space when it has nothing to show (empty, or an older server). */
@Composable
private fun LazyRail(section: Seerr.Section, s: ServiceConfig, nav: NavController, pulls: Int, modifier: Modifier = Modifier) {
    val rail = rememberLoader("seerr-rail:${s.id}:${section.id}") { Seerr.rail(s, section) }
    OnSeerrWrite { rail.refresh() }
    var seenPulls by rememberSaveable { mutableIntStateOf(pulls) }
    LaunchedEffect(pulls) {
        if (pulls != seenPulls) {
            seenPulls = pulls
            rail.refresh()
        }
    }
    val st = rail.state
    val row = st.value
    when {
        row != null -> if (row.items.isNotEmpty()) MediaCarousel(row.title, s, row.items, nav, modifier, seeAll(nav, row))
        st.error == null -> CarouselSkeleton(modifier)
    }
}

@Composable
private fun SearchResults(nav: NavController, s: ServiceConfig, vm: SearchVm) {
    val st = vm.state
    val waiting = st.query != vm.text.trim().take(100) && st.items.isEmpty()
    if (!st.loading && !waiting && st.error == null && st.page >= 1 && st.items.isEmpty()) {
        EmptyState(Icons.Rounded.SearchOff, "Nothing in sight", hint = "No results for “${st.query}”.", scene = SeaScene.Spyglass, fullBleed = false)
        return
    }
    PosterGrid(nav, s, vm, waiting)
}

/** "See all" of one Discover rail: the same endless poster grid as search. */
@Composable
fun SectionScreen(nav: NavController, id: String) {
    val list = rememberSeerrServices()
    val service = list?.let { currentSeerr(it) }
    val section = remember(id) { Seerr.sections().firstOrNull { it.id == id } }
    // "Best of <year>" ids change with the year: a list restored after that has nothing to show.
    if (section == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    AppScaffold(section.title, onBack = { nav.back() }, contentMaxWidth = Dp.Unspecified) { p ->
        if (service == null) {
            if (list != null) NoSeerr(nav, Modifier.padding(p))
            return@AppScaffold
        }
        val vm: SearchVm = viewModel(key = "seerr-section:${service.id}:$id")
        LaunchedEffect(vm) { vm.open(service, section) }
        OnSeerrWrite { vm.refreshOpened(service) }
        val st = vm.state
        Box(Modifier.fillMaxSize().padding(top = p.calculateTopPadding())) {
            if (!st.loading && st.error == null && st.page >= 1 && st.items.isEmpty()) {
                EmptyState(Icons.Rounded.SearchOff, "Nothing in sight", hint = "${service.name} didn't return any titles.", scene = SeaScene.Spyglass)
            } else PosterGrid(nav, service, vm, waiting = st.page == 0)
        }
    }
}

/** The titles loaded so far in [vm]; loads the next page near the end. */
@Composable
private fun PosterGrid(nav: NavController, s: ServiceConfig, vm: SearchVm, waiting: Boolean) {
    val st = vm.state
    // A fresh grid per query (saved per query too, so coming back from a detail keeps the position).
    val grid = key(st.query) { rememberLazyGridState() }
    ScrollToTopOnReselect(grid)
    val nearEnd by remember(grid) {
        derivedStateOf {
            val info = grid.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(nearEnd, st.page, st.loading, st.error) {
        if (nearEnd && !st.loading && st.error == null && st.page in 1 until st.totalPages) vm.more(s)
    }
    val margin = screenMargin()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        state = grid,
        modifier = Modifier.fillMaxSize().expandTopBarFirst(),
        contentPadding = PaddingValues(start = margin, end = margin, top = Spacing.s, bottom = Spacing.fabClearance),
        // The same poster grid as Library (mockup `.grid{gap:12px 10px}`).
        horizontalArrangement = Arrangement.spacedBy(Spacing.tileGap),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        items(st.items, key = { it.key }, contentType = { "poster" }) { item ->
            MediaCard(s, item, onClick = { vm.opened = item; nav.navigate(MediaRoute(item.mediaType, item.tmdbId)) }, Modifier.animateItem(), width = null)
        }
        if (st.loading || (waiting && st.error == null)) item(key = "loading", span = { GridItemSpan(maxLineSpan) }, contentType = "loading") {
            LoadingState(Modifier.padding(vertical = 0.dp))
        }
        if (st.error != null) item(key = "error", span = { GridItemSpan(maxLineSpan) }, contentType = "error") {
            Column(Modifier.fillMaxWidth().padding(Spacing.l), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(friendlyMessage(st.error), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { vm.retry(s) }) { Text("Try again") }
            }
        }
    }
}

data class SearchState(
    val serviceId: String? = null,
    val query: String = "",
    val items: List<MediaItem> = emptyList(),
    /** Last page loaded (0 = none yet). */
    val page: Int = 0,
    val totalPages: Int = 1,
    val loading: Boolean = false,
    val error: String? = null,
)

class SearchVm : ViewModel() {
    var text by mutableStateOf("")
    var state by mutableStateOf(SearchState())
        private set
    private var job: Job? = null
    /** Set when this lists a Discover rail instead of search results. */
    private var section: Seerr.Section? = null
    /** The title whose detail was opened last: a request made there changes its badge here. */
    var opened: MediaItem? = null

    fun search(s: ServiceConfig, q: String) {
        job?.cancel()
        state = SearchState(serviceId = s.id, query = q)
        if (q.isNotEmpty()) load(s, 1)
    }

    fun open(s: ServiceConfig, section: Seerr.Section) {
        if (this.section == section) return
        this.section = section
        state = SearchState(serviceId = s.id, query = section.id)
        load(s, 1)
    }

    /** Re-reads the availability of the last opened title only; reloading an endless list would lose its place. */
    fun refreshOpened(s: ServiceConfig) {
        val item = opened ?: return
        viewModelScope.launch {
            val media = runCatchingCancellable { Seerr.detail(s, item.mediaType, item.tmdbId) }.getOrNull()?.mediaInfo ?: return@launch
            state = state.copy(items = state.items.map {
                if (it.key == item.key) it.copy(status = avail(media.status), status4k = avail(media.status4k)) else it
            })
        }
    }

    fun more(s: ServiceConfig) {
        val st = state
        if (st.loading || st.error != null || st.page >= st.totalPages || st.page >= 500) return
        load(s, st.page + 1)
    }

    fun retry(s: ServiceConfig) {
        state = state.copy(error = null)
        load(s, state.page + 1)
    }

    private fun load(s: ServiceConfig, page: Int) {
        val q = state.query
        state = state.copy(loading = true, error = null)
        job = viewModelScope.launch {
            state = try {
                val rail = section
                val r = if (rail != null) Seerr.page(s, rail, page) else Seerr.search(s, q, page)
                val seen = state.items.mapTo(HashSet()) { it.key }
                val fresh = r.results.toItems(rail?.type, seen)
                Peek.remember(fresh)
                state.copy(items = state.items + fresh, page = page, totalPages = r.totalPages.coerceAtLeast(page), loading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.copy(loading = false, error = e.friendlyMessage())
            }
        }
    }
}
