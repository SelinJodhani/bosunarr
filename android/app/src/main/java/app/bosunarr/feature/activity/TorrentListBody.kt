package app.bosunarr.feature.activity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.cleanuparr.StrikeBadgesEffect
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.ErrorBanner
import app.bosunarr.ui.common.MessageBox
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.ListDetailLayout
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.design.isExpandedWindow
import app.bosunarr.ui.theme.Spacing

/**
 * Toolbar + rows + detail sheet for a set of torrents (a torrent client's own service screen).
 * [header] goes above the toolbar; [filter] narrows the list before search and chips.
 */
@Composable
fun TorrentListBody(
    data: TorrentData,
    controller: TorrentController,
    state: TorrentListState,
    listState: LazyListState,
    showClient: Boolean,
    error: String?,
    onAdd: (() -> Unit)?,
    onRetry: () -> Unit,
    filter: ((Torrent) -> Boolean)? = null,
    onResetFilter: (() -> Unit)? = null,
    leadingChips: @Composable RowScope.() -> Unit = {},
    header: LazyListScope.() -> Unit = {},
) {
    LaunchedEffect(data) { controller.prune(data.torrents) }
    StrikeBadgesEffect()
    val all = controller.apply(data.torrents)
    val base = remember(all, filter) { if (filter != null) all.filter(filter) else all }
    val searched = remember(base, state.query) { state.searched(base) }
    val visible = remember(searched, state.filter, state.sort) { state.visible(searched) }
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val open = openKey?.let { k -> all.firstOrNull { it.key == k } }
    LaunchedEffect(openKey, open == null) { if (openKey != null && open == null) openKey = null }
    // Expanded windows: list on the left, the torrent's details in a pane on the right (no sheet).
    val twoPane = isExpandedWindow()

    val list: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = fabContentPadding(top = Spacing.xs)) {
                if (error != null) item("error") { ErrorBanner(error, Modifier.padding(bottom = Spacing.s)) }
                header()
                val unreachable = all.isEmpty() && data.clients.isEmpty() && data.errors.isNotEmpty()
                // Search and status chips only mean something once there are torrents to narrow down.
                if (!unreachable && all.isNotEmpty()) item("toolbar") {
                    // The chip row is 48 dp tall around 34 dp chips (7 dp of air below them), so 4 dp more puts the
                    // first row 11 dp under the chips.
                    TorrentToolbar(state, searched, Modifier.padding(top = Spacing.xs, bottom = Spacing.xs).animateItem(), leadingChips)
                }
                when {
                    unreachable -> item("unreachable") {
                        ErrorState(
                            errorText(data.errors) ?: "Couldn't reach the download client",
                            Modifier.fillParentMaxSize(),
                            onRetry = onRetry,
                        )
                    }
                    all.isEmpty() -> item("empty") {
                        EmptyState(
                            Icons.Rounded.Download,
                            "Empty dock",
                            hint = if (onAdd != null) "No torrents yet. Add a magnet link or a .torrent file." else "This client has no torrents.",
                            action = if (onAdd != null) "Add torrent" else null,
                            onAction = onAdd,
                            modifier = Modifier.fillParentMaxSize().animateItem(),
                            scene = SeaScene.EmptyDock,
                        )
                    }
                    visible.isEmpty() -> item("nomatch") {
                        MessageBox(
                            Icons.Rounded.SearchOff,
                            when {
                                state.query.isNotBlank() -> "No torrents match “${state.query.trim()}”"
                                state.filter != TorrentFilter.All -> "No ${state.filter.label.lowercase()} torrents"
                                else -> "No torrents here"
                            },
                            action = "Show all",
                            onAction = { state.query = ""; state.filter = TorrentFilter.All; onResetFilter?.invoke() },
                            scene = SeaScene.Spyglass,
                            artSize = 120.dp,
                        )
                    }
                }
                torrentRows(visible, state, showClient, onOpen = { openKey = it.key }, openKey = if (twoPane) openKey else null)
            }
            // Selection mode: the floating toolbar over the list (the screen hides its FAB meanwhile).
            SelectionBar(
                state, visible, controller,
                categories = { t -> data.categoriesOf(t.serviceId) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (twoPane) {
        val detail: (@Composable () -> Unit)? = if (open != null) {
            {
                TorrentDetailContent(
                    torrent = open,
                    categories = data.categoriesOf(open.serviceId),
                    controller = controller,
                    closeThen = { after -> openKey = null; after() },
                    // The screen's FAB sits over the pane's bottom corner.
                    contentPadding = fabContentPadding(top = Spacing.l),
                    onClose = { openKey = null },
                )
            }
        } else null
        ListDetailLayout(
            list = list,
            detail = detail,
            emptyDetail = {
                EmptyState(
                    Icons.Rounded.Download,
                    "Select a download",
                    hint = "Its progress, trackers and files show up here.",
                    modifier = Modifier.align(Alignment.Center),
                )
            },
        )
    } else {
        list()
        if (open != null) {
            TorrentDetailSheet(open, data.categoriesOf(open.serviceId), controller, onDismiss = { openKey = null })
        }
    }
}
