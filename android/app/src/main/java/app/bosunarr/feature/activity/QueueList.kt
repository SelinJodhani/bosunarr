package app.bosunarr.feature.activity

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bosunarr.app
import app.bosunarr.feature.activity.queue.ArrQueue
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.ServiceImage
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.design.ConfirmSheet
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.mediaPlaceholderIcon
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.statusColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Removes queue items optimistically (hidden at once, back with a snackbar if the arr refuses). */
@Stable
class QueueController internal constructor(private val snackbar: SnackbarHostState, private val onChanged: () -> Unit) {
    private val hidden = mutableStateMapOf<String, Long>()

    fun apply(list: List<QueueEntry>): List<QueueEntry> {
        if (hidden.isEmpty()) return list
        val now = System.currentTimeMillis()
        return list.filter { e -> hidden[e.key]?.let { now - it > 20_000 } ?: true }
    }

    fun prune(list: List<QueueEntry>) {
        if (hidden.isEmpty()) return
        val now = System.currentTimeMillis()
        val keys = list.mapTo(HashSet()) { it.key }
        hidden.entries.filter { (k, at) -> k !in keys || now - at > 20_000 }.map { it.key }.forEach { hidden.remove(it) }
    }

    fun remove(e: QueueEntry, removeFromClient: Boolean, blocklist: Boolean) {
        val s = app.service(e.serviceId) ?: return
        hidden[e.key] = System.currentTimeMillis()
        app.scope.launch(Dispatchers.Main) {
            val msg = try {
                ArrQueue.remove(s, e.queueId, removeFromClient, blocklist)
                "Removed ${e.title}" + if (blocklist) " and blocklisted the release" else ""
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                hidden.remove(e.key)
                "Couldn't remove ${e.title} — ${ex.friendlyMessage()}"
            }
            onChanged()
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }
}

@Composable
fun rememberQueueController(onChanged: () -> Unit): QueueController {
    val snackbar = LocalSnackbar.current
    val latest = rememberUpdatedState(onChanged)
    return remember(snackbar) { QueueController(snackbar) { latest.value() } }
}

/** Queue rows for a LazyColumn, as one segmented group (each row on its own rounded segment, 2 dp apart). */
fun LazyListScope.queueRows(
    list: List<QueueEntry>,
    expanded: Map<String, Boolean>,
    onToggleExpanded: (QueueEntry) -> Unit,
    onOpen: (QueueEntry) -> Unit,
    onRemove: (QueueEntry) -> Unit,
) {
    val n = list.size
    itemsIndexed(list, key = { _, e -> e.key }, contentType = { _, _ -> "queue" }) { i, e ->
        QueueRow(
            e = e,
            expanded = expanded[e.key] == true,
            onToggleExpanded = { onToggleExpanded(e) },
            onOpen = { onOpen(e) },
            onRemove = { onRemove(e) },
            shape = segmentShape(i, n),
            modifier = Modifier
                .animateItem()
                .padding(horizontal = Spacing.l)
                .padding(top = if (i == 0) 0.dp else Spacing.segmentGap),
        )
    }
}

/**
 * One Sonarr/Radarr/Lidarr download, Files-by-Google style: artwork, the title on one line, "Downloading · 1.2 GB
 * left · 5m" and the progress bar (wavy while downloading). Quality, client and the arr's messages sit quietly
 * underneath on the same segment. Tap opens the series/movie/album; long-press or ⋮ shows the actions.
 */
@Composable
fun QueueRow(
    e: QueueEntry,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.inner,
) {
    val cs = MaterialTheme.colorScheme
    val st = MaterialTheme.statusColors
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    val service = remember(e.serviceId) { app.service(e.serviceId) }
    val downloading = e.state == "downloading"
    val progressColor = when {
        e.health != QueueHealth.Ok -> healthColor(e.health)
        e.state in setOf("importing", "importPending") -> cs.secondary
        e.state in setOf("paused", "queued", "delay") -> cs.outline
        else -> cs.primary
    }
    val statusColor = when (e.health) {
        QueueHealth.Error -> st.error.color
        QueueHealth.Warning -> st.warning.color
        QueueHealth.Ok -> cs.onSurfaceVariant
    }
    val kind = when {
        e.music -> MediaKind.Music
        e.isEpisode -> MediaKind.Series
        else -> MediaKind.Movie
    }
    val details = meta(
        e.subtitle,
        e.quality,
        e.client ?: e.protocol?.replaceFirstChar { it.uppercase() },
        e.serviceName,
    )
    Column(modifier.fillMaxWidth().clip(shape).background(cs.surfaceContainer).animateContentSize()) {
        ProgressRow(
            title = e.title,
            status = meta(
                e.stateLabel,
                if (downloading && e.sizeLeft > 0) "${bytes(e.sizeLeft)} left" else bytes(e.size).takeIf { e.size > 0 },
                e.timeLeft.takeIf { downloading && e.sizeLeft > 0 },
            ),
            shape = RectangleShape,
            progress = e.progress,
            active = downloading && e.health == QueueHealth.Ok,
            progressColor = progressColor,
            statusColor = statusColor,
            onClick = { if (e.libraryId != null) onOpen() else if (e.messages.isNotEmpty()) onToggleExpanded() },
            onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
            leading = {
                ServiceImage(
                    service, e.poster,
                    Modifier.size(width = if (kind == MediaKind.Music) 40.dp else 28.dp, height = 40.dp).clip(MaterialTheme.shapes.small),
                    contentDescription = null,
                    placeholderIcon = mediaPlaceholderIcon(kind),
                )
            },
            trailing = {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Actions for ${e.title}") }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        if (e.libraryId != null) DropdownMenuItem(
                            text = { Text(e.openLabel) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                            onClick = { menu = false; onOpen() },
                        )
                        if (e.messages.isNotEmpty()) DropdownMenuItem(
                            text = { Text(if (expanded) "Hide messages" else "Show messages") },
                            leadingIcon = { Icon(Icons.Rounded.Info, null) },
                            onClick = { menu = false; onToggleExpanded() },
                        )
                        DropdownMenuItem(
                            text = { Text("Remove from queue…") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                            onClick = { menu = false; onRemove() },
                        )
                    }
                }
            },
        )
        if (details.isNotEmpty() || e.messages.isNotEmpty()) {
            // Lines up with the title (after the 40 dp artwork slot).
            Column(Modifier.fillMaxWidth().padding(start = Spacing.l + 40.dp + Spacing.l, end = Spacing.l, bottom = Spacing.m)) {
                if (details.isNotEmpty()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (e.messages.isNotEmpty()) Messages(e, expanded, onToggleExpanded)
            }
        }
    }
}

@Composable
private fun Messages(e: QueueEntry, expanded: Boolean, onToggle: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val color = if (e.health == QueueHealth.Ok) cs.onSurfaceVariant else healthColor(e.health)
    val icon = when (e.health) {
        QueueHealth.Error -> Icons.Rounded.Error
        QueueHealth.Warning -> Icons.Rounded.Warning
        QueueHealth.Ok -> Icons.Rounded.Info
    }
    Column(
        Modifier.padding(top = Spacing.xs).fillMaxWidth().clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = if (expanded) "Hide messages" else "Show messages", onClick = onToggle)
            .padding(vertical = Spacing.xs),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = color, modifier = Modifier.padding(top = 1.dp, end = Spacing.xs).size(16.dp))
            Text(
                e.messages.first(),
                style = MaterialTheme.typography.bodySmall,
                color = color,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (e.messages.size > 1 || !expanded) Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        if (expanded) e.messages.drop(1).forEach { m ->
            Text(m, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(start = 20.dp, top = Spacing.xs))
        }
    }
}

/** Confirm removing a queue item ([ConfirmSheet]), with "Remove from download client" and "Blocklist release". */
@Composable
fun RemoveQueueDialog(e: QueueEntry, onConfirm: (removeFromClient: Boolean, blocklist: Boolean) -> Unit, onDismiss: () -> Unit) {
    var fromClient by rememberSaveable(e.key) { mutableStateOf(true) }
    var blocklist by rememberSaveable(e.key) { mutableStateOf(e.health == QueueHealth.Error) }
    ConfirmSheet(
        title = "Remove from queue?",
        text = meta(e.title, e.subtitle.takeIf { e.isEpisode }),
        confirm = "Remove",
        icon = Icons.Rounded.Delete,
        destructive = true,
        onConfirm = { onConfirm(fromClient, blocklist) },
        onDismiss = onDismiss,
        extra = {
            CheckRow(fromClient, { fromClient = it }, "Remove from download client", if (fromClient) "Deletes the download and its files" else "Leaves the download in ${e.client ?: "the client"}")
            CheckRow(blocklist, { blocklist = it }, "Blocklist release", "${e.serviceName} won't grab this release again")
        },
    )
}

/** Expanded-message state for queue rows, kept across polls. */
@Composable
fun rememberExpandedState() = remember { mutableStateMapOf<String, Boolean>() }
