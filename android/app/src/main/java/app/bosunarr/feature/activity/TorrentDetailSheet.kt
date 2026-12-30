package app.bosunarr.feature.activity

import android.content.ClipData
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.bosunarr.app
import app.bosunarr.feature.activity.qbit.FILE_PRIORITIES
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.qbit.TorrentDetails
import app.bosunarr.feature.activity.qbit.TorrentFile
import app.bosunarr.feature.activity.qbit.TorrentGroup
import app.bosunarr.feature.activity.qbit.TorrentTracker
import app.bosunarr.feature.activity.qbit.categoryLabel
import app.bosunarr.feature.activity.qbit.filePriorityLabel
import app.bosunarr.feature.services.InlineError
import app.bosunarr.feature.torrent.TorrentClients
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.dateTime
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.design.belowStatusBar
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import app.bosunarr.ui.theme.statusColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

private enum class DetailTab(val label: String) { Info("Info"), Trackers("Trackers"), Files("Files") }

/**
 * Details of one torrent in a bottom sheet (phones). [torrent] comes from the live list, so its numbers keep moving
 * while the sheet is open. The body is [TorrentDetailContent], which the two-pane layout shows in its detail pane.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentDetailSheet(
    torrent: Torrent,
    categories: List<String>,
    controller: TorrentController,
    onDismiss: () -> Unit,
    /** Items under the actions (Activity: what the arr knows about this download). */
    extra: LazyListScope.() -> Unit = {},
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = onDismiss,
        sheetState = sheet,
        // The page colour, so the segmented rows (surfaceContainerLow, as in the list) stand out like everywhere else.
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        val nav = WindowInsets.navigationBars.asPaddingValues()
        TorrentDetailContent(
            torrent = torrent,
            categories = categories,
            controller = controller,
            contentPadding = PaddingValues(bottom = nav.calculateBottomPadding() + Spacing.l),
            // Slide the sheet away first, then let the row disappear from the list.
            closeThen = { after -> scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss(); after() } },
            extra = extra,
        )
    }
}

/**
 * The torrent detail body: the full (selectable) name, state, progress and speeds, the actions, and Info / Trackers /
 * Files tabs. Properties, trackers and files are polled here while it's shown. [closeThen] closes the container
 * (sheet or pane) and then runs the given action (used by Delete). [onClose] adds a close button (detail pane).
 */
@Composable
fun TorrentDetailContent(
    torrent: Torrent,
    categories: List<String>,
    controller: TorrentController,
    closeThen: (after: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(bottom = Spacing.l),
    onClose: (() -> Unit)? = null,
    /** Items under the actions (Activity: what the arr knows about this download). */
    extra: LazyListScope.() -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var tab by rememberSaveable { mutableStateOf(DetailTab.Info) }
    var details by remember(torrent.key) { mutableStateOf<TorrentDetails?>(null) }
    var detailError by remember(torrent.key) { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickCategory by remember { mutableStateOf(false) }
    // File priorities set here but not yet confirmed by a refresh.
    val prioOverrides = remember(torrent.key) { mutableStateMapOf<Int, Int>() }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(torrent.key, refreshTick) {
        val s = app.service(torrent.serviceId) ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                try {
                    val d = TorrentClients.details(s, torrent.hash)
                    details = d
                    detailError = null
                    d.files.forEach { f -> if (prioOverrides[f.index] == f.priority) prioOverrides.remove(f.index) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    detailError = e.friendlyMessage()
                }
                delay(3_000)
            }
        }
    }

    fun copy(label: String, text: String) {
        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) }
        // Android 13+ shows its own clipboard confirmation.
        if (android.os.Build.VERSION.SDK_INT < 33) controller.show("$label copied")
    }

    LazyColumn(modifier.fillMaxSize(), contentPadding = contentPadding) {
        item("header") { Header(torrent, onClose) }
        item("actions") {
            Actions(
                torrent,
                busy = controller.isBusy(torrent),
                onToggle = { if (torrent.isStopped || torrent.group == TorrentGroup.Errored) controller.start(listOf(torrent)) else controller.stop(listOf(torrent)) },
                onRecheck = { controller.recheck(listOf(torrent)) },
                onReannounce = { controller.reannounce(listOf(torrent)) },
                onCategory = { pickCategory = true },
                onDelete = { confirmDelete = true },
            )
        }
        extra()
        item("tabs") {
            SecondaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
                DetailTab.entries.forEach { t ->
                    val n = when (t) {
                        DetailTab.Info -> null
                        DetailTab.Trackers -> details?.trackers?.count { !it.isPseudo }
                        DetailTab.Files -> details?.files?.size
                    }
                    Tab(selected = tab == t, onClick = { tab = t }, text = { Text(if (n != null) "${t.label} ($n)" else t.label, maxLines = 1) })
                }
            }
        }
        item("tabs-gap") { Spacer(Modifier.height(Spacing.m)) }
        val d = details
        if (d == null) {
            item("loading") {
                val err = detailError
                if (err != null) InlineError(err, Modifier.padding(vertical = Spacing.s))
                else LoadingState()
            }
        } else when (tab) {
            DetailTab.Info -> {
                detailError?.let { err -> item("err") { InlineError(err, Modifier.padding(bottom = Spacing.s), compact = true) } }
                infoItems(torrent, d, ::copy)
            }
            DetailTab.Trackers -> {
                if (d.trackers.isEmpty()) item("none") { EmptyNote("No trackers") }
                val n = d.trackers.size
                itemsIndexed(d.trackers, key = { i, tr -> "tr:$i:${tr.url}" }) { i, tr ->
                    TrackerRow(tr, segmentShape(i, n), Modifier.segmentPadding(i), onCopy = { copy("Tracker URL", tr.url) })
                }
            }
            DetailTab.Files -> {
                if (d.files.isEmpty()) item("none") { EmptyNote(if (torrent.state.contains("meta", true)) "Waiting for metadata" else "No files") }
                val n = d.files.size
                itemsIndexed(d.files, key = { _, f -> "f:" + f.index }) { i, f ->
                    val prio = prioOverrides[f.index] ?: f.priority
                    FileRow(f, prio, segmentShape(i, n), Modifier.segmentPadding(i)) { p ->
                        val s = app.service(torrent.serviceId) ?: return@FileRow
                        prioOverrides[f.index] = p
                        scope.launch {
                            try {
                                TorrentClients.setFilePriority(s, torrent.hash, listOf(f.index), p)
                                refreshTick++
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                prioOverrides.remove(f.index)
                                controller.show("Couldn't change priority — ${e.friendlyMessage()}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        DeleteTorrentsDialog(
            listOf(torrent),
            onConfirm = { files -> val t = torrent; closeThen { controller.delete(listOf(t), files) } },
            onDismiss = { confirmDelete = false },
        )
    }
    if (pickCategory) {
        CategoryDialog(categories, torrent.category, onPick = { controller.setCategory(listOf(torrent), it) }, onDismiss = { pickCategory = false })
    }
}

/** Screen margin plus the 2 dp gap above every segment but the first. */
private fun Modifier.segmentPadding(index: Int): Modifier =
    padding(horizontal = Spacing.l).padding(top = if (index == 0) 0.dp else Spacing.segmentGap)

@Composable
private fun Header(t: Torrent, onClose: (() -> Unit)?) {
    val color = groupColor(t.group)
    val progress by animateFloatAsState(t.progress.toFloat().coerceIn(0f, 1f), tween(600), label = "detailProgress")
    Column(Modifier.fillMaxWidth().padding(start = Spacing.xl, end = if (onClose != null) Spacing.s else Spacing.xl).padding(bottom = Spacing.s)) {
        Row(verticalAlignment = Alignment.Top) {
            // The full release name (the list shows one line), selectable so it can be copied.
            SelectionContainer(Modifier.weight(1f).padding(top = if (onClose != null) Spacing.m else 0.dp)) {
                Text(t.name, style = MaterialTheme.typography.titleLarge.emphasized(), modifier = Modifier.semantics { heading() })
            }
            if (onClose != null) IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close details") }
        }
        Spacer(Modifier.height(Spacing.s))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.tight), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(t.stateLabel, groupKind(t.group))
            if (t.category.isNotEmpty()) StatusPill(categoryLabel(t.category), StatusKind.Neutral)
            Text(t.serviceName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(Spacing.l))
        TransferProgress(progress, active = isDownloadingNow(t), color = color)
        Spacer(Modifier.height(Spacing.s))
        // Two lines: progress, size, time left and both speeds don't fit on one phone-width line.
        Text(
            meta(pct(t.progress), torrentSizeText(t), torrentEtaText(t)),
            style = MaterialTheme.typography.bodyMedium.tnum(),
        )
        Row(Modifier.padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            SpeedLabel(true, t.dlspeed, style = MaterialTheme.typography.labelLarge, align = Alignment.CenterStart)
            SpeedLabel(false, t.upspeed, Modifier.padding(start = Spacing.s), style = MaterialTheme.typography.labelLarge, align = Alignment.CenterStart)
        }
    }
}

@Composable
private fun Actions(
    t: Torrent,
    busy: Boolean,
    onToggle: () -> Unit,
    onRecheck: () -> Unit,
    onReannounce: () -> Unit,
    onCategory: () -> Unit,
    onDelete: () -> Unit,
) {
    val resume = t.isStopped || t.group == TorrentGroup.Errored
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.s), horizontalArrangement = Arrangement.SpaceEvenly) {
        ActionButton(
            if (resume) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            when {
                resume && t.isDone -> "Seed"
                resume -> "Resume"
                t.isDone -> "Stop"
                else -> "Pause"
            },
            enabled = !busy,
            onClick = onToggle,
        )
        ActionButton(Icons.Rounded.Refresh, "Recheck", onClick = onRecheck)
        ActionButton(Icons.Rounded.Campaign, "Reannounce", onClick = onReannounce, enabled = !t.isStopped)
        ActionButton(Icons.AutoMirrored.Rounded.Label, "Category", onClick = onCategory)
        ActionButton(Icons.Rounded.Delete, "Delete", onClick = onDelete, destructive = true)
    }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true, destructive: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 64.dp)) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled,
            shape = AppShapes.pill,
            modifier = Modifier.size(52.dp),
            colors = if (destructive) IconButtonDefaults.filledTonalIconButtonColors(containerColor = cs.errorContainer, contentColor = cs.onErrorContainer)
            else IconButtonDefaults.filledTonalIconButtonColors(),
        ) { Icon(icon, contentDescription = null) }
        Spacer(Modifier.height(Spacing.xs))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun EmptyNote(text: String) {
    Box(Modifier.fillMaxWidth().padding(Spacing.xxl), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun epoch(s: Long?): String? = if (s == null || s <= 0 || s == 4294967295L) null else dateTime(Instant.ofEpochSecond(s).toString())

/** Key–value facts as one segmented group; copyable values (path, hash, magnet…) get a copy button. */
private fun LazyListScope.infoItems(t: Torrent, d: TorrentDetails, copy: (String, String) -> Unit) {
    val p = d.properties
    val rows = buildList<Triple<String, String, Boolean>> {
        fun row(label: String, value: String?, copyable: Boolean = false) { if (!value.isNullOrBlank()) add(Triple(label, value, copyable)) }
        row("Size", if (t.size > 0) bytes(t.size) else "Not known yet")
        row("Downloaded", bytes(p?.totalDownloaded ?: t.downloaded) + (p?.totalWasted?.takeIf { it > 0 }?.let { " (${bytes(it)} wasted)" } ?: ""))
        row("Uploaded", bytes(p?.totalUploaded ?: t.uploaded))
        row("Ratio", ratio(p?.shareRatio ?: t.ratio))
        // Transmission doesn't report swarm sizes in its list (-1).
        row("Seeds", "${t.seeds} connected" + if (t.seedsTotal >= 0) " (${t.seedsTotal} in swarm)" else "")
        row("Peers", "${t.peers} connected" + if (t.peersTotal >= 0) " (${t.peersTotal} in swarm)" else "")
        if (t.availability >= 0 && !t.isDone) row("Availability", String.format(java.util.Locale.US, "%.2f", t.availability))
        p?.let { row("Average speed", "↓ ${speed(it.dlSpeedAvg)}  ↑ ${speed(it.upSpeedAvg)}") }
        p?.connections?.takeIf { it > 0 }?.let { row("Connections", if (p.connectionsLimit > 0) "$it of ${p.connectionsLimit}" else "$it") }
        row("Added", epoch(p?.additionDate ?: t.addedOn))
        row("Completed", epoch(p?.completionDate ?: t.completedOn))
        row("Time active", if ((p?.timeElapsed ?: t.timeActive) > 0) eta(p?.timeElapsed ?: t.timeActive) else null)
        row("Seeding time", if ((p?.seedingTime ?: t.seedingTime) > 0) eta(p?.seedingTime ?: t.seedingTime) else null)
        row("Last seen complete", epoch(p?.lastSeen))
        if (p != null && p.piecesNum > 0) row("Pieces", "${p.piecesHave} of ${p.piecesNum} × ${bytes(p.pieceSize)}")
        if (p != null && p.reannounce > 0 && !t.isStopped) row("Next announce", eta(p.reannounce))
        row("Save path", p?.savePath?.takeIf { it.isNotBlank() } ?: t.savePath, true)
        row("Tags", t.tags.joinToString(", "))
        row("Created", epoch(p?.creationDate))
        row("Created by", p?.createdBy)
        row("Comment", p?.comment, true)
        row("Info hash", t.hash, true)
        row("Magnet link", t.magnetUri.takeIf { it.isNotBlank() }?.let { "Tap to copy" }, true)
    }
    val n = rows.size
    itemsIndexed(rows, key = { _, r -> "info:" + r.first }) { i, (label, value, copyable) ->
        val copyValue = if (label == "Magnet link") t.magnetUri else value
        SegmentedItem(
            title = label,
            shape = segmentShape(i, n),
            modifier = Modifier.segmentPadding(i),
            supporting = value,
            onClick = if (copyable) ({ copy(label, copyValue) }) else null,
            trailing = if (copyable) {
                { Icon(Icons.Rounded.ContentCopy, "Copy $label", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            } else null,
        )
    }
}

@Composable
private fun TrackerRow(tr: TorrentTracker, shape: Shape, modifier: Modifier, onCopy: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val statusColor = when (tr.status) {
        2 -> MaterialTheme.statusColors.online.color
        4 -> cs.error
        3 -> cs.primary
        else -> cs.onSurfaceVariant
    }
    Surface(shape = shape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Copy URL", onClick = onCopy).padding(horizontal = Spacing.l, vertical = Spacing.m)) {
            Text(
                if (tr.isPseudo) tr.url.removePrefix("** [").removeSuffix("] **") else tr.url,
                style = MaterialTheme.typography.bodyMedium,
                color = if (tr.isPseudo) cs.onSurfaceVariant else cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Spacing.xxs))
            Text(
                meta(
                    if (tr.isPseudo && tr.status == 0) null else tr.statusLabel,
                    tr.seeds.takeIf { it >= 0 }?.let { plural(it, "seed") },
                    tr.leeches.takeIf { it >= 0 }?.let { plural(it, "leecher") },
                    tr.peers.takeIf { it >= 0 }?.let { plural(it, "peer") },
                    tr.downloaded.takeIf { it >= 0 }?.let { plural(it, "download") },
                ),
                style = MaterialTheme.typography.labelMedium.tnum(),
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tr.msg.isNotBlank()) Text(tr.msg, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FileRow(f: TorrentFile, priority: Int, shape: Shape, modifier: Modifier, onPriority: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val skipped = priority == 0
    val slash = f.name.lastIndexOf('/')
    val file = if (slash >= 0) f.name.substring(slash + 1) else f.name
    val dir = if (slash >= 0) f.name.substring(0, slash) else null
    Surface(shape = shape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = Spacing.l, end = Spacing.s, top = Spacing.s, bottom = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(file, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = if (skipped) cs.onSurfaceVariant else cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (dir != null) Text(dir, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(Spacing.xs))
                TransferProgress(
                    f.progress.toFloat(),
                    active = false,
                    color = when {
                        skipped -> cs.outline
                        f.progress >= 1 -> MaterialTheme.statusColors.online.color
                        else -> cs.primary
                    },
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(meta(pct(f.progress), bytes(f.size)), style = MaterialTheme.typography.labelSmall.tnum(), color = cs.onSurfaceVariant)
            }
            Box {
                TextButton(onClick = { menu = true }) { Text(filePriorityLabel(priority), color = if (skipped) cs.onSurfaceVariant else cs.primary) }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    FILE_PRIORITIES.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(if (value == 0) "Don't download" else label) },
                            onClick = { menu = false; if (value != priority) onPriority(value) },
                            trailingIcon = { if (value == priority) Icon(Icons.Rounded.Check, null, tint = cs.primary) },
                        )
                    }
                }
            }
        }
    }
}
