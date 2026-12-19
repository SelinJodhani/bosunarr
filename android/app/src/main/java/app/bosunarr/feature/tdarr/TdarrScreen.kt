package app.bosunarr.feature.tdarr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import app.bosunarr.feature.services.HealthCheck
import app.bosunarr.feature.services.HealthGroup
import app.bosunarr.feature.services.SegmentedColumn
import app.bosunarr.feature.services.ServiceListRow
import app.bosunarr.feature.services.ServiceStatsSkeleton
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.rowMeta
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.CardEmpty
import app.bosunarr.feature.services.CardList
import app.bosunarr.feature.services.CardLoad
import app.bosunarr.feature.services.HubRefreshBox
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.RefreshHub
import app.bosunarr.feature.services.SectionCard
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.feature.services.ServiceFrame
import app.bosunarr.feature.services.ServiceStats
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.feature.services.SkeletonRows
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.services.TabbedBody
import app.bosunarr.feature.services.rememberActionRunner
import app.bosunarr.feature.services.rememberHubLoader
import app.bosunarr.feature.services.rememberRefreshHub
import app.bosunarr.feature.services.warnColor
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.Tag
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import java.util.Locale
import kotlin.math.abs

/** Live worker progress refreshes this often while the screen is open. */
private const val LIVE_MS = 5_000L

/** "45% · 125 fps · 1m 30s left": the parts Tdarr knows. */
internal fun workerProgressLine(w: TdWorker): String = listOfNotNull(
    w.percent?.let { "${it.toInt().coerceIn(0, 100)}%" },
    w.fps?.takeIf { it > 0 }?.let { "${it.toInt()} fps" },
    w.etaSeconds?.takeIf { it > 0 }?.let { "${eta(it)} left" },
).joinToString(" · ")

/** "4.5 GB → about 4.2 GB": the source file and what it is becoming (the output so far, or Tdarr's estimate). */
internal fun workerSizeLine(w: TdWorker): String? {
    val from = w.originalBytes ?: return null
    return when {
        w.estimatedBytes != null -> "${bytes(from)} → about ${bytes(w.estimatedBytes)}"
        w.outputBytes != null -> "${bytes(from)} → ${bytes(w.outputBytes)} so far"
        else -> bytes(from)
    }
}

/** "Transcode CPU 2 · GPU 1 · Health check CPU 1": the node's non-zero worker limits. */
internal fun limitsLine(limits: Map<String, Int>): String? {
    fun part(job: String, prefix: String): String? {
        val hw = listOf("cpu" to "CPU", "gpu" to "GPU").mapNotNull { (k, label) -> limits["$prefix$k"]?.takeIf { it > 0 }?.let { "$label $it" } }
        return if (hw.isEmpty()) null else "$job ${hw.joinToString(" · ")}"
    }
    return listOfNotNull(part("Transcode", "transcode"), part("Health check", "healthcheck")).joinToString(" · ").ifEmpty { null }
}

private fun gb(v: Double) = String.format(Locale.getDefault(), "%.1f", v)

private fun num(n: Int) = String.format(Locale.getDefault(), "%,d", n)

@Composable
fun TdarrServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val status = rememberHubLoader(hub, "svc:td:${s.id}:status", refreshMs = 10 * 60_000) { tdStatus(s) }
    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            TabbedBody(listOf("Overview", "Nodes", "Libraries", "Queue")) { tab ->
                when (tab) {
                    0 -> OverviewTab(s, hub, status)
                    1 -> NodesTab(s, hub)
                    2 -> LibrariesTab(s, hub)
                    else -> QueueTab(s, hub)
                }
            }
        }
    }
}

/* ================================================================ overview */

@Composable
private fun OverviewTab(s: ServiceConfig, hub: RefreshHub, status: Loader<TdStatus>) {
    val stats = rememberHubLoader(hub, "svc:td:${s.id}:stats", refreshMs = 30_000) { tdStats(s) }
    val nodes = rememberHubLoader(hub, "svc:td:${s.id}:nodes", refreshMs = LIVE_MS, staleMs = LIVE_MS) { tdNodes(s) }
    CardList {
        item("stats") {
            CardLoad(stats, placeholder = { ServiceStatsSkeleton(3) }) { st ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    ServiceStats {
                        StatTile("In queue", num(st.queue), Modifier.weight(1f))
                        StatTile("Errors", num(st.errors), Modifier.weight(1f), tint = if (st.errors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        StatTile(if (st.savedGb < 0) "Size grew" else "Space saved", bytes(gbToBytes(abs(st.savedGb))), Modifier.weight(1f))
                    }
                    Text(
                        listOfNotNull(
                            plural(st.files, "file"),
                            plural(st.transcodes, "transcode"),
                            plural(st.healthChecks, "health check"),
                            "${plural(st.transcodeQueue, "file")} to transcode",
                            "${plural(st.healthQueue, "file")} to health-check",
                            st.hold.takeIf { it > 0 }?.let { "$it on hold" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.rowMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.titleInset),
                    )
                }
            }
        }
        val st = stats.value
        val info = status.value
        if (st != null || info != null) item("health") {
            HealthGroup(
                listOfNotNull(
                    if (info != null && !info.healthy) HealthCheck("error", "Tdarr reports its status as " + (info.status ?: "unknown")) else null,
                    st?.transcodeErrors?.takeIf { it > 0 }?.let { HealthCheck("warning", plural(it, "transcode error")) },
                    st?.healthErrors?.takeIf { it > 0 }?.let { HealthCheck("warning", plural(it, "failed health check")) },
                ),
            )
        }
        item("working") {
            val busy = nodes.value.orEmpty().flatMap { n -> n.busy.map { n to it } }
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Working now", supporting = busy.size.takeIf { it > 0 }?.let { plural(it, "worker") })
                CardLoad(nodes, placeholder = { SkeletonRows(2) }) { list ->
                    when {
                        list.isEmpty() -> CardEmpty("No nodes are connected")
                        busy.isEmpty() -> CardEmpty(if (list.all { it.paused }) "Every node is paused" else "All workers are idle")
                        else -> SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
                            busy.forEach { (node, w) ->
                                item { shape -> WorkerRow(w, shape, node = node.name.takeIf { list.size > 1 }) }
                            }
                        }
                    }
                }
            }
        }
        if (info != null) item("server") {
            Column {
                SectionHeader("About")
                InfoGroup(
                    listOfNotNull(
                        info.version?.let { InfoItem("Version", it, icon = Icons.Rounded.Dns) },
                        info.os?.let { InfoItem("System", it.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) }) },
                        info.uptimeSeconds?.let { InfoItem("Running for", eta(it)) },
                    ),
                )
            }
        }
    }
}

/**
 * One busy worker: the file on one line, "Node · Transcode (GPU) · 45% · 125 fps · 1m left · 4.5 GB → about 4.2 GB",
 * and its progress (wavy while it runs).
 */
@Composable
private fun WorkerRow(w: TdWorker, shape: Shape, node: String? = null) {
    val file = w.file?.substringAfterLast('/')?.substringAfterLast('\\')
    ProgressRow(
        title = file ?: "Waiting for a file",
        status = listOfNotNull(
            node,
            workerTypeLabel(w.type),
            workerProgressLine(w).ifEmpty { null } ?: listOfNotNull(w.status, w.step?.let { "step $it" }).joinToString(" · ").ifEmpty { null },
            workerSizeLine(w),
        ).joinToString(" · "),
        shape = shape,
        progress = w.percent?.let { (it / 100).toFloat() },
        active = true,
    )
}

/* ================================================================ nodes */

/** A pause/resume the user is confirming: one node, or all of them (null). */
private data class PauseAsk(val node: TdNode?, val pause: Boolean)

@Composable
private fun NodesTab(s: ServiceConfig, hub: RefreshHub) {
    val nodes = rememberHubLoader(hub, "svc:td:${s.id}:nodes", refreshMs = LIVE_MS, staleMs = LIVE_MS) { tdNodes(s) }
    val pausedAll = rememberHubLoader(hub, "svc:td:${s.id}:pausedall", refreshMs = 30_000) { tdPausedAll(s) }
    val runner = rememberActionRunner()
    var ask by remember { mutableStateOf<PauseAsk?>(null) }
    CardList {
        item("all") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Quick actions")
                CardLoad(pausedAll, placeholder = { SkeletonRows(1) }) { paused ->
                    ActionGroup(
                        listOf(
                            ServiceAction(
                                if (paused) "Resume all nodes" else "Pause all nodes",
                                if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                busy = runner.isBusy("td:${s.id}:pauseall"),
                                supporting = if (paused) "Paused in Tdarr: no node starts new work until you resume"
                                else "Files already in progress finish",
                            ) { ask = PauseAsk(null, !paused) },
                        ),
                        title = null,
                    )
                }
            }
        }
        val list = nodes.value
        if (list == null) item("load") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Nodes")
                CardLoad(nodes, placeholder = { SkeletonRows(3) }) {}
            }
        } else if (list.isEmpty()) item("none") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Nodes")
                CardEmpty("No nodes are connected to this server")
            }
        } else list.forEach { node ->
            item("node:${node.id}") { NodeCard(node, busy = runner.isBusy("td:${s.id}:pause:${node.id}"), onToggle = { ask = PauseAsk(node, !node.paused) }) }
        }
    }
    ask?.let { a ->
        val node = a.node
        ConfirmDialog(
            title = when {
                node == null && a.pause -> "Pause all nodes?"
                node == null -> "Resume all nodes?"
                a.pause -> "Pause ${node.name}?"
                else -> "Resume ${node.name}?"
            },
            text = if (a.pause) "Workers finish the files they're on, then stop taking new ones until you resume." else "Workers start taking files from the queue again.",
            confirm = if (a.pause) "Pause" else "Resume",
            onConfirm = {
                if (node == null) runner.run("td:${s.id}:pauseall", after = { pausedAll.refresh(); nodes.refresh() }) {
                    tdSetPausedAll(s, a.pause)
                    if (a.pause) "All nodes paused" else "All nodes resumed"
                } else runner.run("td:${s.id}:pause:${node.id}", after = { nodes.refresh() }) {
                    tdSetNodePaused(s, node.id, a.pause)
                    if (a.pause) "${node.name} paused" else "${node.name} resumed"
                }
            },
            onDismiss = { ask = null },
        )
    }
}

@Composable
private fun NodeCard(node: TdNode, busy: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SectionHeader(node.name, trailing = {
            if (busy) CircularProgressIndicator(Modifier.padding(Spacing.m).size(20.dp), strokeWidth = 2.dp)
            else TextButton(onClick = onToggle) { Text(if (node.paused) "Resume" else "Pause") }
        })
        val load = listOfNotNull(
            node.cpuPercent?.let { "CPU ${it.toInt()}%" },
            if (node.memUsedGb != null && node.memTotalGb != null) "RAM ${gb(node.memUsedGb)} of ${gb(node.memTotalGb)} GB" else null,
        ).joinToString(" · ")
        val details = listOfNotNull(limitsLine(node.limits), node.address).joinToString(" · ")
        val busyWorkers = node.busy
        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
            item { shape ->
                SegmentedItem(
                    load.ifEmpty { if (busyWorkers.isEmpty()) "Idle" else plural(busyWorkers.size, "worker") + " busy" },
                    shape,
                    supporting = listOfNotNull(
                        if (busyWorkers.isEmpty()) (if (node.paused) "Paused, nothing in progress" else "Idle") else null,
                        details.ifEmpty { null },
                    ).joinToString(" · ").ifEmpty { null },
                    icon = Icons.Rounded.Memory,
                    trailing = if (node.paused) ({ StatusPill("Paused", StatusKind.Warning) }) else null,
                    supportingLines = 2,
                )
            }
            busyWorkers.forEach { w -> item { shape -> WorkerRow(w, shape) } }
        }
    }
}

/* ================================================================ libraries */

@Composable
private fun LibrariesTab(s: ServiceConfig, hub: RefreshHub) {
    val libs = rememberHubLoader(hub, "svc:td:${s.id}:libraries", refreshMs = 60_000) { tdLibraries(s) }
    CardList {
        item("libs") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Libraries")
                CardLoad(libs, placeholder = { SkeletonRows(3) }) { list ->
                    if (list.isEmpty()) CardEmpty("No libraries set up in Tdarr")
                    SegmentedColumn {
                        list.forEachIndexed { i, lib ->
                            ServiceListRow(
                                lib.name,
                                supporting = if (!lib.loaded) "Counts unavailable" else listOfNotNull(
                                    plural(lib.files ?: 0, "file"),
                                    lib.savedGb?.takeIf { it != 0.0 }?.let(::savedLabel),
                                    lib.queued.takeIf { it > 0 }?.let { "$it queued" },
                                    lib.transcoded.takeIf { it > 0 }?.let { "$it transcoded" },
                                    lib.notRequired.takeIf { it > 0 }?.let { "$it not required" },
                                ).joinToString(" · "),
                                shape = segmentShape(i, list.size),
                                leading = { RowIcon(Icons.Rounded.VideoLibrary) },
                                trailing = if (lib.loaded && lib.errors > 0) ({ StatusPill(plural(lib.errors, "error"), StatusKind.Error) }) else null,
                                below = if (lib.loaded && lib.codecs.isNotEmpty()) ({
                                    Text(
                                        lib.codecs.take(4).joinToString(" · ") { (c, n) -> "${c.uppercase(Locale.ROOT)} $n" },
                                        style = MaterialTheme.typography.rowMeta,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = Spacing.xxs),
                                    )
                                }) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ================================================================ queue + errors */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QueueTab(s: ServiceConfig, hub: RefreshHub) {
    var table by rememberSaveable { mutableStateOf(TdTable.TranscodeQueue) }
    var limit by rememberSaveable { mutableIntStateOf(30) }
    val files = rememberHubLoader(hub, "svc:td:${s.id}:files:${table.name}:$limit", refreshMs = 30_000) { tdFiles(s, table, limit) }
    CardList {
        item("tables") {
            FilterChipRow {
                TdTable.entries.forEach { t -> AppFilterChip(selected = table == t, onClick = { table = t; limit = 30 }, label = t.label) }
            }
        }
        item("files") {
            val errors = table == TdTable.TranscodeErrors || table == TdTable.HealthErrors
            Column(Modifier.fillMaxWidth()) {
                SectionHeader(table.label, supporting = files.value?.total?.takeIf { it > 0 }?.let { plural(it, "file") })
                CardLoad(files, placeholder = { SkeletonRows(6) }) { page ->
                    if (page.items.isEmpty()) CardEmpty(table.empty)
                    SegmentedColumn {
                        page.items.forEachIndexed { i, f ->
                            val what = if (!errors) null else if (table == TdTable.TranscodeErrors) f.transcode else f.health
                            val folder = f.folder
                            ServiceListRow(
                                f.name,
                                supporting = listOfNotNull(
                                    f.codec?.uppercase(Locale.ROOT),
                                    f.resolution,
                                    f.container,
                                    f.sizeBytes?.let { bytes(it) },
                                ).joinToString(" · ").ifEmpty { null },
                                shape = segmentShape(i, page.items.size),
                                leading = { RowIcon(Icons.Rounded.Movie) },
                                trailing = if (what != null) ({ StatusPill(what, StatusKind.Error) }) else null,
                                below = if (folder != null) ({
                                    Text(folder, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }) else null,
                            )
                        }
                    }
                    if (page.items.size < page.total) {
                        OutlinedButton(onClick = { limit += 30 }, modifier = Modifier.fillMaxWidth().padding(Spacing.l)) {
                            Text("Show more (${num(page.total - page.items.size)} left)")
                        }
                    }
                }
            }
        }
    }
}
