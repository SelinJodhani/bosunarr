package app.bosunarr.feature.activity

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.bosunarr.app
import app.bosunarr.feature.activity.queue.ArrQueue
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.design.ConfirmSheet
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

    /**
     * Remove every record of one download (a season pack has one per episode; two arrs may share it). The arr drops
     * all records of a download when one is removed, so only one call per arr and downloadId is made.
     */
    fun removeAll(entries: List<QueueEntry>, removeFromClient: Boolean, blocklist: Boolean, what: String = entries.firstOrNull()?.title.orEmpty()) {
        if (entries.isEmpty()) return
        if (entries.size == 1) {
            remove(entries[0], removeFromClient, blocklist)
            return
        }
        val now = System.currentTimeMillis()
        entries.forEach { hidden[it.key] = now }
        val calls = entries.distinctBy { e -> e.serviceId + "|" + (e.downloadId ?: e.key) }
        app.scope.launch(Dispatchers.Main) {
            val failures = calls.mapNotNull { e ->
                val s = app.service(e.serviceId) ?: return@mapNotNull "${e.serviceName} was removed"
                try {
                    ArrQueue.remove(s, e.queueId, removeFromClient, blocklist)
                    null
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    entries.filter { it.serviceId == e.serviceId && (it.downloadId ?: it.key) == (e.downloadId ?: e.key) }.forEach { hidden.remove(it.key) }
                    ex.friendlyMessage()
                }
            }
            onChanged()
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(
                if (failures.isEmpty()) "Removed $what" + (if (blocklist) " and blocklisted the release" else "")
                else "Couldn't remove everything — ${failures.first()}",
            )
        }
    }
}

@Composable
fun rememberQueueController(onChanged: () -> Unit): QueueController {
    val snackbar = LocalSnackbar.current
    val latest = rememberUpdatedState(onChanged)
    return remember(snackbar) { QueueController(snackbar) { latest.value() } }
}

/** Confirm removing a queue item ([ConfirmSheet]), with "Remove from download client" and "Blocklist release". */
@Composable
fun RemoveQueueDialog(e: QueueEntry, onConfirm: (removeFromClient: Boolean, blocklist: Boolean) -> Unit, onDismiss: () -> Unit) {
    RemoveQueueDialog(listOf(e), meta(e.title, e.subtitle.takeIf { e.isEpisode }), onConfirm, onDismiss)
}

/** [RemoveQueueDialog] for every record of one download (a season pack, or two arrs sharing it). */
@Composable
fun RemoveQueueDialog(entries: List<QueueEntry>, text: String, onConfirm: (removeFromClient: Boolean, blocklist: Boolean) -> Unit, onDismiss: () -> Unit) {
    val e = entries.first()
    val key = entries.joinToString(",") { it.key }
    var fromClient by rememberSaveable(key) { mutableStateOf(true) }
    var blocklist by rememberSaveable(key) { mutableStateOf(entries.any { it.health == QueueHealth.Error }) }
    val arrs = entries.map { it.serviceName }.distinct()
    ConfirmSheet(
        title = "Remove from queue?",
        text = text,
        confirm = "Remove",
        icon = Icons.Rounded.Delete,
        destructive = true,
        onConfirm = { onConfirm(fromClient, blocklist) },
        onDismiss = onDismiss,
        extra = {
            CheckRow(fromClient, { fromClient = it }, "Remove from download client", if (fromClient) "Deletes the download and its files" else "Leaves the download in ${e.client ?: "the client"}")
            CheckRow(blocklist, { blocklist = it }, "Blocklist release", "${joinAnd(arrs)} won't grab this release again")
        },
    )
}
