package app.bosunarr.feature.activity

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.bosunarr.app
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterThumb
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.design.belowStatusBar
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized

/** How many arr records the detail lists one by one; a bigger season pack sums up the rest. */
private const val ARR_ROWS = 6

/** Poster shape for an arr record. */
internal fun mediaKind(e: QueueEntry): MediaKind = when {
    e.music -> MediaKind.Music
    e.isEpisode -> MediaKind.Series
    else -> MediaKind.Movie
}

/**
 * What the arrs know about a download, for its detail sheet: a header ("In Sonarr"), one fact per record (what it
 * is, its state and the arr's messages), then "Open series/movie/album" and "Remove from queue…".
 */
@Composable
fun ArrQueueInfo(entries: List<QueueEntry>, onOpen: (Any) -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    if (entries.isEmpty()) return
    val shown = if (entries.size <= ARR_ROWS) entries else entries.take(ARR_ROWS - 1)
    val rest = entries.size - shown.size
    val facts = shown.map { e ->
        InfoItem(
            label = if (e.isEpisode) e.subtitle ?: e.title else e.title,
            value = meta(e.stateLabel, e.messages.joinToString(" · ").takeIf { it.isNotEmpty() }, e.quality),
            icon = when {
                e.health == QueueHealth.Error -> Icons.Rounded.Error
                e.health == QueueHealth.Warning -> Icons.Rounded.Warning
                else -> null
            },
        )
    } + listOfNotNull(if (rest > 0) InfoItem("$rest more", entries.drop(shown.size).joinToString(", ") { it.subtitle?.substringBefore(" · ") ?: it.title }) else null)
    val routes = entries.mapNotNull { e -> e.route?.let { e to it } }.distinctBy { it.second }
    Column(modifier.fillMaxWidth()) {
        SectionHeader("In " + joinAnd(entries.map { it.serviceName }.distinct()))
        InfoGroup(facts)
        Spacer(Modifier.height(Spacing.m))
        ActionGroup(
            buildList {
                routes.forEach { (e, r) ->
                    add(ServiceAction(e.openLabel + if (routes.size > 1) " in ${e.serviceName}" else "", Icons.AutoMirrored.Rounded.OpenInNew) { onOpen(r) })
                }
                add(ServiceAction("Remove from queue…", Icons.Rounded.Delete, destructive = true, supporting = "Asks ${joinAnd(entries.map { it.serviceName }.distinct())} to drop it") { onRemove() })
            },
            title = null,
        )
    }
}

/**
 * Detail of a download only the arrs know about (its client isn't set up in Bosunarr): poster and title, the arr's
 * progress and facts, then [ArrQueueInfo].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArrDownloadSheet(item: DownloadItem, onOpen: (Any) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val e = item.arr.first()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val service = remember(e.serviceId) { app.service(e.serviceId) }
    ModalBottomSheet(modifier = Modifier.belowStatusBar(), onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Spacing.l)) {
            Row(Modifier.padding(horizontal = Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
                PosterThumb(service, e.poster, kind = mediaKind(e))
                Spacer(Modifier.width(Spacing.m))
                SelectionContainer(Modifier.weight(1f)) {
                    Text(downloadTitle(item), style = MaterialTheme.typography.titleLarge.emphasized(), modifier = Modifier.semantics { heading() })
                }
            }
            Spacer(Modifier.height(Spacing.l))
            TransferProgress(downloadProgress(item), active = isTransferring(item), modifier = Modifier.padding(horizontal = Spacing.xl))
            Spacer(Modifier.height(Spacing.l))
            InfoGroup(
                listOfNotNull(
                    InfoItem("Status", arrStatus(e)),
                    if (e.size > 0) InfoItem("Size", if (e.sizeLeft > 0) "${bytes(e.sizeLeft)} left of ${bytes(e.size)}" else bytes(e.size)) else null,
                    e.timeLeft?.let { InfoItem("Time left", it) },
                    e.quality?.let { InfoItem("Quality", it) },
                    InfoItem("Download client", meta(e.client ?: "Unknown", e.protocol?.replaceFirstChar { it.uppercase() })),
                ),
            )
            Spacer(Modifier.height(Spacing.s))
            ArrQueueInfo(item.arr, onOpen = onOpen, onRemove = onRemove)
        }
    }
}
