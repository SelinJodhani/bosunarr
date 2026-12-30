package app.bosunarr.feature.usenet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.LowPriority
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.activity.TransferIcon
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.InlineError
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.net.ServiceException
import app.bosunarr.net.userMessage
import app.bosunarr.ui.common.FullScreenScroll
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.expandTopBarFirst
import app.bosunarr.ui.common.rememberLoader
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ErrorState
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SelectionToolbar
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.design.belowStatusBar
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import app.bosunarr.ui.theme.statusColors
import java.util.Locale

/** Queues of one or more Usenet clients, plus per-client errors (one client failing doesn't hide the others). */
@Immutable
data class UsenetQueueData(val clients: List<UsenetSnapshot>, val errors: List<String>) {
    val items: List<NzbItem> = clients.flatMap { it.items }
}

/** Load every Usenet client in [services] at once. Throws only when all of them failed. */
suspend fun loadUsenetQueue(services: List<ServiceConfig>): UsenetQueueData {
    val r = UsenetApi.queues(services)
    val ok = r.mapNotNull { it.second.getOrNull() }
    if (r.isNotEmpty() && ok.isEmpty()) throw r.first().second.exceptionOrNull() ?: ServiceException("Usenet clients are unreachable")
    val errors = r.mapNotNull { (s, x) -> x.exceptionOrNull()?.let { "${s.name}: ${it.userMessage()}" } } +
        ok.mapNotNull { snap -> snap.error?.let { "${snap.serviceName}: $it" } }
    return UsenetQueueData(ok, errors)
}

/** Polling loader for the queues of [services] (every 2.5 s while visible). */
@Composable
fun rememberUsenetQueue(services: List<ServiceConfig>, refreshMs: Long = 2_500): Loader<UsenetQueueData> {
    val ids = services.filter { isUsenet(it.serviceType) }.joinToString(",") { it.id }
    return rememberLoader("usenet:queue:$ids", refreshMs) { loadUsenetQueue(services) }
}

/**
 * Self-contained Usenet queue for every client in [services]: polling, pull to refresh, optimistic actions, item
 * sheet, multi-select with the floating selection toolbar. Drop it into a tab as is (the Activity "Usenet" tab).
 */
@Composable
fun UsenetQueueList(
    services: List<ServiceConfig>,
    modifier: Modifier = Modifier,
    showClient: Boolean = services.count { isUsenet(it.serviceType) } > 1,
    contentPadding: PaddingValues = fabContentPadding(top = Spacing.s),
) {
    val loader = rememberUsenetQueue(services)
    val controller = rememberUsenetController { loader.refresh() }
    UsenetQueueContent(loader, controller, modifier, showClient = showClient, contentPadding = contentPadding)
}

/**
 * The queue body with a caller-owned [loader] and [controller], so a screen can put its own [header] items (stats,
 * actions) above the jobs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsenetQueueContent(
    loader: Loader<UsenetQueueData>,
    controller: UsenetController,
    modifier: Modifier = Modifier,
    showClient: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = fabContentPadding(top = Spacing.s),
    emptyHint: String = "Nothing is downloading. Grabs from Sonarr and Radarr, and NZBs you add, show up here.",
    header: LazyListScope.(UsenetQueueData) -> Unit = {},
) {
    val st = loader.state
    var open by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(st.value) { st.value?.let { controller.prune(it.items) } }
    Box(modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = st.userRefreshing && st.value != null, onRefresh = { loader.pullRefresh() }, modifier = Modifier.fillMaxSize()) {
            val data = st.value
            when {
                data != null -> {
                    val items = controller.apply(data.items)
                    LazyColumn(Modifier.fillMaxSize().expandTopBarFirst(), state = listState, contentPadding = contentPadding) {
                        header(data)
                        (listOfNotNull(st.error) + data.errors).distinct().forEach { e -> item("err:$e") { InlineError(e, compact = true) } }
                        if (items.isEmpty()) item("empty") { EmptyState(Icons.Rounded.Inbox, "Queue is empty", hint = emptyHint) }
                        usenetQueueRows(items, controller, showClient) { open = it.key }
                    }
                }
                st.error != null -> Box(Modifier.fillMaxSize().expandTopBarFirst()) {
                    FullScreenScroll { m -> ErrorState(st.error, m, onRetry = { loader.refresh() }) }
                }
                else -> LoadingState()
            }
        }
        val all = st.value?.items?.let { controller.apply(it) }.orEmpty()
        UsenetSelectionBar(controller, all, Modifier.align(Alignment.BottomCenter))
    }
    val item = open?.let { k -> st.value?.items?.firstOrNull { it.key == k } }
    if (item != null) NzbItemSheet(item, controller, onDismiss = { open = null })
}

/** Job rows for a LazyColumn, as one segmented group. Keys are `serviceId:id`, so polling never resets scroll. */
fun LazyListScope.usenetQueueRows(
    list: List<NzbItem>,
    controller: UsenetController,
    showClient: Boolean,
    onOpen: (NzbItem) -> Unit,
) {
    val n = list.size
    itemsIndexed(list, key = { _, t -> t.key }, contentType = { _, _ -> "nzb" }) { i, t ->
        UsenetQueueRow(
            item = t,
            selected = t.key in controller.selection,
            selecting = controller.selecting,
            showClient = showClient,
            onClick = { if (controller.selecting) controller.toggle(t) else onOpen(t) },
            onLongClick = { controller.toggle(t) },
            shape = segmentShape(i, n),
            modifier = Modifier
                .animateItem()
                .padding(horizontal = Spacing.l)
                .padding(top = if (i == 0) 0.dp else Spacing.segmentGap),
        )
    }
}

internal fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

private fun pct(p: Float): String = String.format(Locale.US, "%.1f%%", kotlin.math.floor(p * 1000.0) / 10)

/** Progress colour of a job: primary while it moves, quiet when waiting or paused. */
@Composable
internal fun stateColor(s: NzbState): Color = when (s) {
    NzbState.Downloading -> MaterialTheme.colorScheme.primary
    NzbState.Queued -> MaterialTheme.colorScheme.outline
    NzbState.Paused -> MaterialTheme.colorScheme.outline
    NzbState.Fetching -> MaterialTheme.colorScheme.tertiary
    NzbState.Processing -> MaterialTheme.colorScheme.secondary
}

private fun stateIcon(s: NzbState) = when (s) {
    NzbState.Downloading -> Icons.Rounded.Download
    NzbState.Queued -> Icons.Rounded.HourglassEmpty
    NzbState.Paused -> Icons.Rounded.Pause
    NzbState.Fetching -> Icons.Rounded.Download
    NzbState.Processing -> Icons.Rounded.Sync
}

/** "1.2 GB of 4 GB" while downloading, the size otherwise. */
private fun sizeText(item: NzbItem): String =
    if (item.left <= 0 || item.state == NzbState.Processing) bytes(item.size) else "${bytes((item.size - item.left).coerceAtLeast(0))} of ${bytes(item.size)}"

/**
 * One queued job, Files-by-Google style ([ProgressRow]): the name on one line (full name in the sheet), "Downloading ·
 * 1.2 of 4 GB · 5m left" and the progress bar (wavy while downloading). A non-normal priority shows as a pill;
 * client labels ("Duplicate", "Encrypted") turn the status line into a warning.
 */
@Composable
fun UsenetQueueRow(
    item: NzbItem,
    selected: Boolean,
    selecting: Boolean,
    showClient: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.inner,
) {
    val haptics = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val progress by animateFloatAsState(item.progress.coerceIn(0f, 1f), tween(600), label = "nzbProgress")
    val warn = item.labels.isNotEmpty()
    ProgressRow(
        title = item.name,
        status = listOfNotNull(
            item.stateLabel,
            item.labels.takeIf { it.isNotEmpty() }?.take(3)?.joinToString(", ") { l -> l.lowercase().replaceFirstChar { it.uppercase() } },
            sizeText(item),
            item.eta?.takeIf { item.state == NzbState.Downloading || item.state == NzbState.Queued }?.let { "${eta(it)} left" },
            item.category.takeIf { it.isNotEmpty() },
            if (showClient) item.serviceName else null,
        ).joinToString(" · "),
        modifier = modifier,
        shape = shape,
        progress = progress,
        active = item.state == NzbState.Downloading,
        progressColor = stateColor(item.state),
        statusColor = if (warn) MaterialTheme.statusColors.warning.color else cs.onSurfaceVariant,
        // Problem jobs sit on the warning container, as in the Activity mockup's "Needs attention" rows.
        containerColor = if (warn) MaterialTheme.statusColors.warning.container else cs.surfaceContainerLow,
        selected = selected,
        selectionMode = selecting,
        onClick = onClick,
        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
        leading = { NzbIcon(item.state) },
        trailing = if (item.priority != NzbPriority.Normal) {
            { PriorityPill(item.priority) }
        } else null,
    )
}

@Composable
private fun NzbIcon(s: NzbState) {
    TransferIcon(stateIcon(s), if (s == NzbState.Downloading || s == NzbState.Fetching) StatusKind.Info else StatusKind.Neutral)
}

@Composable
private fun PriorityPill(p: NzbPriority) {
    val high = p == NzbPriority.Force || p == NzbPriority.VeryHigh || p == NzbPriority.High
    StatusPill(p.label, if (high) StatusKind.Info else StatusKind.Neutral)
}

/**
 * Selection mode for queue jobs: the floating [SelectionToolbar] with the batch actions (Back clears the selection).
 * Place it over the list, aligned BottomCenter.
 */
@Composable
fun UsenetSelectionBar(controller: UsenetController, all: List<NzbItem>, modifier: Modifier = Modifier) {
    BackHandler(enabled = controller.selecting) { controller.clearSelection() }
    val selected = remember(all, controller.selection) { all.filter { it.key in controller.selection } }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickPriority by remember { mutableStateOf(false) }
    var pickCategory by remember { mutableStateOf(false) }
    val pausable = selected.filter { it.state != NzbState.Paused && it.state != NzbState.Processing }
    val resumable = selected.filter { it.state == NzbState.Paused }
    SelectionToolbar(
        visible = controller.selecting,
        count = selected.size,
        onClose = { controller.clearSelection() },
        modifier = modifier,
    ) {
        IconButton(onClick = { controller.pause(pausable); controller.clearSelection() }, enabled = pausable.isNotEmpty()) { Icon(Icons.Rounded.Pause, "Pause selected") }
        IconButton(onClick = { controller.resume(resumable); controller.clearSelection() }, enabled = resumable.isNotEmpty()) { Icon(Icons.Rounded.PlayArrow, "Resume selected") }
        IconButton(onClick = { confirmDelete = true }, enabled = selected.isNotEmpty()) { Icon(Icons.Rounded.Delete, "Delete selected") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More actions") }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Select all") }, onClick = { controller.selection = all.map { it.key }.toSet(); menu = false })
                HorizontalDivider()
                DropdownMenuItem(text = { Text("Move to top") }, onClick = { controller.moveTop(selected); controller.clearSelection(); menu = false })
                // Priorities and categories belong to one client, so only offer these when the selection is on one.
                if (selected.map { it.serviceId }.distinct().size == 1) {
                    DropdownMenuItem(text = { Text("Set priority…") }, onClick = { pickPriority = true; menu = false })
                    DropdownMenuItem(text = { Text("Set category…") }, onClick = { pickCategory = true; menu = false })
                }
            }
        }
    }
    if (confirmDelete && selected.isNotEmpty()) {
        DeleteJobsDialog(selected, onConfirm = { purge -> controller.delete(selected, purge); controller.clearSelection() }, onDismiss = { confirmDelete = false })
    }
    if (pickPriority && selected.isNotEmpty()) {
        PriorityDialog(
            selected.first().type, selected.map { it.priority }.distinct().singleOrNull(),
            onPick = { p -> controller.setPriority(selected, p); controller.clearSelection() },
            onDismiss = { pickPriority = false },
        )
    }
    val svc = selected.firstOrNull()?.let { app.service(it.serviceId) }
    if (pickCategory && svc != null) {
        UsenetCategoryDialog(
            svc, selected.map { it.category }.distinct().singleOrNull(),
            onPick = { c -> controller.setCategory(selected, c); controller.clearSelection() },
            onDismiss = { pickCategory = false },
        )
    }
}

/** Details and actions for one queued job: the full (selectable) name, progress, facts and actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NzbItemSheet(
    item: NzbItem,
    controller: UsenetController,
    onDismiss: () -> Unit,
    /** Under the facts (Activity: what the arr knows about this download). */
    extra: @Composable () -> Unit = {},
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var pickPriority by rememberSaveable { mutableStateOf(false) }
    var pickCategory by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(modifier = Modifier.belowStatusBar(), onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Spacing.l)) {
            SelectionContainer(Modifier.padding(horizontal = Spacing.xl)) {
                Text(item.name, style = MaterialTheme.typography.titleLarge.emphasized(), modifier = Modifier.semantics { heading() })
            }
            Spacer(Modifier.height(Spacing.l))
            TransferProgress(item.progress, active = item.state == NzbState.Downloading, modifier = Modifier.padding(horizontal = Spacing.xl), color = stateColor(item.state))
            Spacer(Modifier.height(Spacing.l))
            InfoGroup(
                listOfNotNull(
                    InfoItem("Status", listOfNotNull(item.stateLabel, if (item.state == NzbState.Processing) null else pct(item.progress)).joinToString(" · ")),
                    InfoItem("Size", if (item.left > 0) "${bytes(item.left)} left of ${bytes(item.size)}" else bytes(item.size)),
                    item.eta?.takeIf { item.state != NzbState.Paused }?.let { InfoItem("Time left", eta(it)) },
                    InfoItem("Category", item.category.ifEmpty { "None" }),
                    InfoItem("Priority", item.priority.label),
                    InfoItem("Position", "#${item.index + 1} in queue"),
                    InfoItem("Client", item.serviceName),
                    item.labels.takeIf { it.isNotEmpty() }?.let { InfoItem("Labels", it.joinToString(", ")) },
                ),
            )
            extra()
            Spacer(Modifier.height(Spacing.m))
            ActionGroup(
                buildList {
                    when (item.state) {
                        NzbState.Paused -> add(ServiceAction("Resume", Icons.Rounded.PlayArrow) { controller.resume(listOf(item)); onDismiss() })
                        NzbState.Processing -> {}
                        else -> add(ServiceAction("Pause", Icons.Rounded.Pause) { controller.pause(listOf(item)); onDismiss() })
                    }
                    if (item.state != NzbState.Processing) {
                        if (item.index > 0) add(ServiceAction("Move to top", Icons.Rounded.VerticalAlignTop) { controller.moveTop(listOf(item)); onDismiss() })
                        add(ServiceAction("Priority — ${item.priority.label}", Icons.Rounded.LowPriority) { pickPriority = true })
                        add(ServiceAction("Category — ${item.category.ifEmpty { "None" }}", Icons.AutoMirrored.Rounded.Label) { pickCategory = true })
                    }
                    add(ServiceAction("Delete", Icons.Rounded.Delete, destructive = true) { confirmDelete = true })
                },
                title = null,
            )
        }
    }
    if (confirmDelete) DeleteJobsDialog(listOf(item), onConfirm = { purge -> controller.delete(listOf(item), purge); onDismiss() }, onDismiss = { confirmDelete = false })
    if (pickPriority) PriorityDialog(item.type, item.priority, onPick = { p -> controller.setPriority(listOf(item), p); onDismiss() }, onDismiss = { pickPriority = false })
    val svc = app.service(item.serviceId)
    if (pickCategory && svc != null) {
        UsenetCategoryDialog(svc, item.category, onPick = { c -> controller.setCategory(listOf(item), c); onDismiss() }, onDismiss = { pickCategory = false })
    }
}
