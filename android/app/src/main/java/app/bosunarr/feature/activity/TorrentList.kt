package app.bosunarr.feature.activity

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.qbit.TorrentGroup
import app.bosunarr.feature.activity.qbit.categoryLabel
import app.bosunarr.feature.cleanuparr.StrikeBadge
import app.bosunarr.feature.cleanuparr.StrikeBadges
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SearchField
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SelectionToolbar
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.statusColors
import java.util.Locale

enum class TorrentFilter(val label: String, val test: (Torrent) -> Boolean) {
    All("All", { true }),
    Downloading("Downloading", { !it.isDone && !it.isStopped && it.group != TorrentGroup.Errored }),
    Seeding("Seeding", { it.group == TorrentGroup.Seeding }),
    Completed("Completed", { it.isDone }),
    Paused("Paused", { it.isStopped || it.group == TorrentGroup.Paused || it.group == TorrentGroup.Completed }),
    Active("Active", { it.isActive }),
    Errored("Errored", { it.group == TorrentGroup.Errored }),
}

private fun etaKey(t: Torrent) = if (t.isDone || t.eta <= 0 || t.eta >= 8_640_000) Long.MAX_VALUE else t.eta

enum class TorrentSort(val label: String, val cmp: Comparator<Torrent>) {
    Added("Recently added", compareByDescending { it.addedOn }),
    Name("Name", compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
    Progress("Progress", compareBy { it.progress }),
    DownSpeed("Download speed", compareByDescending { it.dlspeed }),
    UpSpeed("Upload speed", compareByDescending { it.upspeed }),
    Size("Size", compareByDescending { it.size }),
    Eta("Time left", compareBy { etaKey(it) }),
    Ratio("Ratio", compareByDescending { it.ratio }),
}

/** The part of [selection] that is still among the [visible] rows (hidden or vanished torrents drop out). */
fun prunedSelection(selection: Set<String>, visible: List<Torrent>): Set<String> {
    if (selection.isEmpty()) return selection
    val keys = visible.mapTo(HashSet()) { it.key }
    return selection.filterTo(HashSet()) { it in keys }
}

/** Search, filter, sort and multi-selection of a torrent list. Search/filter/sort survive rotation and navigation. */
@Stable
class TorrentListState internal constructor(
    queryState: MutableState<String>,
    filterState: MutableState<TorrentFilter>,
    sortState: MutableState<TorrentSort>,
) {
    var query by queryState
    var filter by filterState
    var sort by sortState
    var selection by mutableStateOf<Set<String>>(emptySet())
    val selecting: Boolean get() = selection.isNotEmpty()

    fun toggle(t: Torrent) {
        selection = if (t.key in selection) selection - t.key else selection + t.key
    }

    fun clearSelection() { selection = emptySet() }

    /** "Select all" only ever covers what is on screen, so a bulk action can't touch hidden rows. */
    fun selectAll(visible: List<Torrent>) { selection = visible.mapTo(HashSet()) { it.key } }

    /** Search applies first; chip counts are taken after it so they match what tapping a chip shows. */
    fun searched(list: List<Torrent>): List<Torrent> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return list
        return list.filter { it.name.lowercase(Locale.ROOT).contains(needle) || it.category.lowercase(Locale.ROOT) == needle }
    }

    fun visible(searched: List<Torrent>): List<Torrent> =
        // Ties fall back to the key so equal values (0 B/s, same size…) never swap places between polls.
        searched.filter(filter.test).sortedWith(sort.cmp.thenBy { it.key })
}

@Composable
fun rememberTorrentListState(key: String): TorrentListState {
    val q = rememberSaveable { mutableStateOf("") }
    val f = rememberSaveable { mutableStateOf(TorrentFilter.All) }
    val s = rememberSaveable { mutableStateOf(TorrentSort.Added) }
    return remember(key) { TorrentListState(q, f, s) }
}

/** Search + sort row and the status chips. [leadingChips] go before the status chips. */
@Composable
fun TorrentToolbar(
    state: TorrentListState,
    searched: List<Torrent>,
    modifier: Modifier = Modifier,
    leadingChips: @Composable RowScope.() -> Unit = {},
) {
    val counts = remember(searched) { TorrentFilter.entries.associateWith { f -> searched.count(f.test) } }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField(state.query, { state.query = it }, "Search torrents", Modifier.weight(1f), horizontalMargin = 0.dp)
            SortButton(state)
        }
        FilterChipRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs)) {
            leadingChips()
            TorrentFilter.entries.forEach { f ->
                val n = counts[f] ?: 0
                // Empty filters stay out of the way unless selected ("All" always shows).
                if (n > 0 || f == TorrentFilter.All || state.filter == f) {
                    AppFilterChip(selected = state.filter == f, onClick = { state.filter = f }, label = "${f.label} $n")
                }
            }
        }
    }
}

/**
 * Selection mode for torrents: the M3 Expressive floating toolbar ([SelectionToolbar]) with the batch actions,
 * shown while torrents are selected (Back clears the selection). Place it over the list, aligned BottomCenter.
 * [all] must be the rows currently visible (after search and filters): selected torrents that disappear or get
 * filtered out drop out of the selection, so a bulk action can never reach something the user can't see.
 */
@Composable
fun SelectionBar(
    state: TorrentListState,
    all: List<Torrent>,
    controller: TorrentController,
    categories: (Torrent) -> List<String>,
    modifier: Modifier = Modifier,
) {
    val selected = remember(all, state.selection) { all.filter { it.key in state.selection } }
    LaunchedEffect(selected.size, state.selection.size) {
        if (state.selection.isNotEmpty() && selected.size != state.selection.size) state.selection = prunedSelection(state.selection, all)
    }
    BackHandler(enabled = state.selecting) { state.clearSelection() }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickCategory by remember { mutableStateOf(false) }
    SelectionToolbar(
        visible = state.selecting,
        count = selected.size,
        onClose = { state.clearSelection() },
        modifier = modifier,
    ) {
        val canStart = selected.any { it.isStopped || it.group == TorrentGroup.Errored }
        val canStop = selected.any { !it.isStopped }
        IconButton(onClick = { controller.stop(selected.filter { !it.isStopped }); state.clearSelection() }, enabled = canStop) {
            Icon(Icons.Rounded.Pause, "Pause selected")
        }
        IconButton(onClick = { controller.start(selected.filter { it.isStopped || it.group == TorrentGroup.Errored }); state.clearSelection() }, enabled = canStart) {
            Icon(Icons.Rounded.PlayArrow, "Resume selected")
        }
        IconButton(onClick = { confirmDelete = true }, enabled = selected.isNotEmpty()) { Icon(Icons.Rounded.Delete, "Delete selected") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More actions") }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Select all") }, onClick = { state.selectAll(all); menu = false })
                HorizontalDivider()
                DropdownMenuItem(text = { Text("Force recheck") }, onClick = { controller.recheck(selected); state.clearSelection(); menu = false })
                DropdownMenuItem(text = { Text("Reannounce") }, onClick = { controller.reannounce(selected); state.clearSelection(); menu = false })
                // Categories belong to one client, so only offer this when the selection is on one.
                if (selected.map { it.serviceId }.distinct().size == 1) {
                    DropdownMenuItem(text = { Text("Set category…") }, onClick = { pickCategory = true; menu = false })
                }
            }
        }
    }
    if (confirmDelete && selected.isNotEmpty()) {
        DeleteTorrentsDialog(selected, onConfirm = { files -> controller.delete(selected, files); state.clearSelection() }, onDismiss = { confirmDelete = false })
    }
    if (pickCategory && selected.isNotEmpty()) {
        val common = selected.map { it.category }.distinct().singleOrNull()
        CategoryDialog(categories(selected.first()), common, onPick = { c -> controller.setCategory(selected, c); state.clearSelection() }, onDismiss = { pickCategory = false })
    }
}

@Composable
private fun SortButton(state: TorrentListState) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            Text(
                "Sort by",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
            TorrentSort.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.label) },
                    onClick = { state.sort = s; open = false },
                    trailingIcon = { if (state.sort == s) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) },
                )
            }
        }
    }
}

/**
 * Torrent rows for a LazyColumn, as one segmented group (Pixel Settings / Files by Google): each row on its own
 * rounded segment, 2 dp apart. Keys are `serviceId:hash`, so polling never resets scroll or animations.
 */
fun LazyListScope.torrentRows(
    list: List<Torrent>,
    state: TorrentListState,
    showClient: Boolean,
    onOpen: (Torrent) -> Unit,
    /** Key of the torrent shown in the detail pane (two-pane layout), drawn as selected. */
    openKey: String? = null,
    /** Split into "Needs attention" / "Downloading" / "Seeding" / "Queued" / "Paused" groups (the unfiltered list). */
    grouped: Boolean = state.filter == TorrentFilter.All,
) {
    val sections: List<Pair<TorrentSection?, List<Torrent>>> =
        if (grouped) TorrentSection.entries.map { s -> s to list.filter { torrentSection(it) == s } }.filter { it.second.isNotEmpty() }
        else listOf(null to list)
    sections.forEach { (section, rows) ->
        if (section != null) item("h:${section.name}", contentType = "header") {
            val warn = MaterialTheme.statusColors.warning.color
            SectionHeader(
                section.label,
                Modifier.animateItem(),
                color = if (section == TorrentSection.Attention) warn else Color.Unspecified,
            )
        }
        val n = rows.size
        itemsIndexed(rows, key = { _, t -> t.key }, contentType = { _, _ -> "torrent" }) { i, t ->
            val strikes by StrikeBadges.badges.collectAsState()
            TorrentRow(
                t = t,
                strike = strikes[t.hash.lowercase()],
                selected = t.key in state.selection || (!state.selecting && t.key == openKey),
                selecting = state.selecting,
                showClient = showClient,
                attention = section == TorrentSection.Attention,
                onClick = { if (state.selecting) state.toggle(t) else onOpen(t) },
                onLongClick = { state.toggle(t) },
                shape = segmentShape(i, n),
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = Spacing.l)
                    .padding(top = if (i == 0) 0.dp else Spacing.segmentGap),
            )
        }
    }
}

/** The Activity mockup's groups; problems float to the top. */
enum class TorrentSection(val label: String) {
    Attention("Needs attention"),
    Downloading("Downloading"),
    Seeding("Seeding"),
    Queued("Queued"),
    Paused("Paused"),
}

fun torrentSection(t: Torrent): TorrentSection = when (t.group) {
    TorrentGroup.Errored, TorrentGroup.Stalled -> TorrentSection.Attention
    TorrentGroup.Downloading, TorrentGroup.Checking, TorrentGroup.Starting -> TorrentSection.Downloading
    TorrentGroup.Seeding -> TorrentSection.Seeding
    TorrentGroup.Queued -> TorrentSection.Queued
    TorrentGroup.Paused, TorrentGroup.Completed -> TorrentSection.Paused
}

fun pct(p: Double): String = String.format(Locale.US, "%.1f%%", kotlin.math.floor(p * 1000) / 10)

fun ratio(r: Double): String = if (r >= 100) String.format(Locale.US, "%.0f", r) else String.format(Locale.US, "%.2f", r)

/** "1.2 of 4 GB" while downloading, the size once done; empty until the size is known (metadata still coming). */
internal fun torrentSizeText(t: Torrent): String =
    if (t.size <= 0) "" else if (t.isDone) bytes(t.size) else "${bytes((t.size * t.progress).toLong())} of ${bytes(t.size)}"

/** "5m left" while downloading with a known ETA. */
internal fun torrentEtaText(t: Torrent): String? =
    if (!t.isDone && !t.isStopped && t.eta in 1 until 8_640_000) "${eta(t.eta)} left" else null

/**
 * One torrent, Files-by-Google style ([ProgressRow]): a status icon, the name on one line (the full name is in the
 * detail), "Downloading · 1.2 of 4 GB · 5m left" and the progress bar (wavy while downloading). The live speed sits
 * at the end while data moves; Cleanuparr strikes replace the icon and lead the status line.
 */
@Composable
fun TorrentRow(
    t: Torrent,
    selected: Boolean,
    selecting: Boolean,
    showClient: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Cleanuparr's strikes on this download, when it's being watched. */
    strike: StrikeBadge? = null,
    shape: Shape = AppShapes.inner,
    /** Drawn on the warning container with a chevron (the "Needs attention" group). */
    attention: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val st = MaterialTheme.statusColors
    val progress by animateFloatAsState(t.progress.toFloat().coerceIn(0f, 1f), tween(600), label = "torrentProgress")
    val down = !t.isDone || t.dlspeed > 0
    // One status line, like the mockup: "1.4 of 2.1 GB · 2 min left" (state only when it isn't plain downloading).
    val status = meta(
        strike?.let { "Cleanuparr: " + it.text + if (it.marked) " · being removed" else "" },
        t.stateLabel.takeIf { t.group != TorrentGroup.Downloading },
        torrentSizeText(t),
        torrentEtaText(t) ?: if (t.isDone || t.uploaded > 0) "Ratio ${ratio(t.ratio)}" else null,
        if (t.isActive) (if (down) "↓ " else "↑ ") + speed(if (down) t.dlspeed else t.upspeed) else null,
        if (showClient) t.serviceName else null,
    )
    val statusColor = when {
        strike != null -> if (strike.critical) st.error.color else st.warning.color
        attention -> st.warning.color
        else -> groupStatusColor(t.group)
    }
    ProgressRow(
        title = t.name,
        status = status,
        modifier = modifier,
        shape = shape,
        progress = progress,
        active = isDownloadingNow(t),
        progressColor = groupColor(t.group),
        statusColor = statusColor,
        containerColor = if (attention) st.warning.container else MaterialTheme.colorScheme.surfaceContainerLow,
        selected = selected,
        selectionMode = selecting,
        onClick = onClick,
        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
        leading = {
            if (strike != null) {
                TransferIcon(Icons.Rounded.Gavel, if (strike.critical) StatusKind.Error else StatusKind.Warning, contentDescription = "Cleanuparr strikes")
            } else {
                TransferIcon(torrentIcon(t), groupKind(t.group))
            }
        },
        trailing = if (attention && !selecting) {
            { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = st.warning.color) }
        } else null,
    )
}

private fun torrentIcon(t: Torrent) = when (t.group) {
    TorrentGroup.Downloading -> Icons.Rounded.Download
    TorrentGroup.Seeding -> Icons.Rounded.Upload
    TorrentGroup.Paused -> Icons.Rounded.Pause
    TorrentGroup.Completed -> Icons.Rounded.CheckCircle
    TorrentGroup.Queued, TorrentGroup.Starting -> Icons.Rounded.HourglassEmpty
    TorrentGroup.Checking -> Icons.Rounded.Refresh
    TorrentGroup.Stalled -> Icons.Rounded.WarningAmber
    TorrentGroup.Errored -> Icons.Rounded.ErrorOutline
}
