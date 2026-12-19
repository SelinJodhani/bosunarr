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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.bosunarr.app
import app.bosunarr.feature.activity.queue.ArrQueue
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.design.ConfirmSheet
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta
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

/** The Activity mockup's queue groups; problems float to the top. */
enum class QueueSection(val label: String) {
    Attention("Needs attention"),
    Downloading("Downloading"),
    Queued("Queued"),
}

private val ACTIVE_STATES = setOf("downloading", "importing", "importPending")

fun queueSection(e: QueueEntry): QueueSection = when {
    e.health != QueueHealth.Ok -> QueueSection.Attention
    e.state in ACTIVE_STATES -> QueueSection.Downloading
    else -> QueueSection.Queued
}

/**
 * Queue rows for a LazyColumn in the mockup's groups ("Needs attention" in the warning colour on top, then
 * "Downloading" and "Queued"), each a segmented group (rows on their own rounded segment, 2 dp apart).
 */
fun LazyListScope.queueRows(
    list: List<QueueEntry>,
    expanded: Map<String, Boolean>,
    onToggleExpanded: (QueueEntry) -> Unit,
    onOpen: (QueueEntry) -> Unit,
    onRemove: (QueueEntry) -> Unit,
) {
    QueueSection.entries.forEach { section ->
        val rows = list.filter { queueSection(it) == section }
        if (rows.isEmpty()) return@forEach
        item("qh:${section.name}", contentType = "header") {
            SectionHeader(
                section.label,
                Modifier.animateItem(),
                color = if (section == QueueSection.Attention) MaterialTheme.statusColors.warning.color else Color.Unspecified,
            )
        }
        val n = rows.size
        itemsIndexed(rows, key = { _, e -> e.key }, contentType = { _, _ -> "queue" }) { i, e ->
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
}

/** "Sherlock Holmes · S01E21" for episodes; the plain title otherwise. */
private fun queueTitle(e: QueueEntry): String {
    val ep = e.subtitle?.substringBefore(" · ")?.takeIf { e.isEpisode && it.isNotBlank() }
    return if (ep != null) "${e.title} · $ep" else e.title
}

/** One status line: "1.4 of 2.1 GB · 2m left" while downloading, the problem for warnings, the state otherwise. */
private fun queueStatus(e: QueueEntry): String {
    val downloading = e.state == "downloading"
    return when {
        e.health != QueueHealth.Ok -> meta(e.stateLabel.takeIf { e.messages.isEmpty() }, e.messages.firstOrNull())
        downloading && e.size > 0 -> meta(
            "${bytes(e.size - e.sizeLeft)} of ${bytes(e.size)}",
            e.timeLeft?.takeIf { e.sizeLeft > 0 }?.let { "$it left" },
        )
        else -> meta(e.stateLabel, bytes(e.size).takeIf { e.size > 0 })
    }
}

/**
 * One Sonarr/Radarr/Lidarr download, as in the Activity mockup: poster thumbnail (40 × 56), the title on one line,
 * one status line and a thin progress bar. Problem rows sit on the warning container with a chevron; tapping
 * them shows the arr's messages. Tap opens the series/movie/album; long-press (or the TalkBack actions) shows the
 * actions.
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
    val problem = e.health != QueueHealth.Ok
    val progressColor = when {
        problem -> healthColor(e.health)
        e.state in setOf("importing", "importPending") -> cs.secondary
        e.state in setOf("paused", "queued", "delay") -> cs.outline
        else -> cs.primary
    }
    val statusColor = when (e.health) {
        QueueHealth.Error -> st.error.color
        QueueHealth.Warning -> st.warning.color
        QueueHealth.Ok -> cs.onSurfaceVariant
    }
    val container = if (problem) st.warning.container else cs.surfaceContainerLow
    val kind = when {
        e.music -> MediaKind.Music
        e.isEpisode -> MediaKind.Series
        else -> MediaKind.Movie
    }
    val actions = buildList {
        if (e.libraryId != null) add(CustomAccessibilityAction(e.openLabel) { onOpen(); true })
        if (e.messages.isNotEmpty()) add(CustomAccessibilityAction(if (expanded) "Hide messages" else "Show messages") { onToggleExpanded(); true })
        add(CustomAccessibilityAction("Remove from queue") { onRemove(); true })
    }
    Box(modifier.fillMaxWidth().semantics { customActions = actions }) {
        Column(Modifier.fillMaxWidth().clip(shape).background(container).animateContentSize()) {
            ProgressRow(
                title = queueTitle(e),
                status = queueStatus(e),
                shape = RectangleShape,
                progress = e.progress,
                active = e.state == "downloading" && !problem,
                progressColor = progressColor,
                statusColor = statusColor,
                containerColor = container,
                onClick = { if (problem && e.messages.isNotEmpty()) onToggleExpanded() else if (e.libraryId != null) onOpen() else if (e.messages.isNotEmpty()) onToggleExpanded() },
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
                leading = { PosterThumb(service, e.poster, kind = kind) },
                trailing = if (problem) {
                    { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = statusColor) }
                } else null,
            )
            if (expanded && e.messages.isNotEmpty()) Messages(e, statusColor, onToggleExpanded)
        }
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
}

/** The arr's messages under an expanded row, lined up with the title (after the 40 dp thumbnail). */
@Composable
private fun Messages(e: QueueEntry, color: Color, onToggle: () -> Unit) {
    val icon = when (e.health) {
        QueueHealth.Error -> Icons.Rounded.Error
        QueueHealth.Warning -> Icons.Rounded.Warning
        QueueHealth.Ok -> Icons.Rounded.Info
    }
    Column(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = "Hide messages", onClick = onToggle)
            .padding(start = Spacing.l + AppSizes.thumbWidth + Spacing.rowIconGap, end = Spacing.l, bottom = Spacing.rowVertical),
    ) {
        e.messages.forEach { m ->
            Row(Modifier.padding(top = Spacing.xs), verticalAlignment = Alignment.Top) {
                Icon(icon, null, tint = color, modifier = Modifier.padding(top = Spacing.xxs, end = Spacing.xs).size(16.dp))
                Text(m, style = MaterialTheme.typography.rowMeta, color = color, modifier = Modifier.weight(1f))
            }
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
