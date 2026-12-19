package app.bosunarr.feature.server

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import app.bosunarr.feature.services.DiskItem
import app.bosunarr.feature.services.HealthCheck
import app.bosunarr.feature.services.HealthGroup
import app.bosunarr.feature.services.SegmentedColumn
import app.bosunarr.feature.services.ServiceListRow
import app.bosunarr.feature.services.ServiceStatsSkeleton
import app.bosunarr.feature.services.StorageGroup
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.rowTitle
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.services.CardEmpty
import app.bosunarr.feature.services.CardList
import app.bosunarr.feature.services.CardLoad
import app.bosunarr.feature.services.DiskRow
import app.bosunarr.feature.services.HubRefreshBox
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.RefreshHub
import app.bosunarr.feature.services.SectionCard
import app.bosunarr.feature.services.ServiceFrame
import app.bosunarr.feature.services.ServiceStats
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.feature.services.SkeletonRows
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.services.TabbedBody
import app.bosunarr.feature.services.rememberHubLoader
import app.bosunarr.feature.services.rememberRefreshHub
import app.bosunarr.feature.services.warnColor
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.util.Locale

/** Holds the screen's SSH session across recompositions and rotation; closes it when the screen goes away. */
class ServerViewModel : ViewModel() {
    val session = ServerSession()
    override fun onCleared() = session.close()
}

/** A Server (SSH) service: host health, Docker containers, saved commands. */
@Composable
fun ServerServiceScreen(s: ServiceConfig, nav: NavController) {
    val vm: ServerViewModel = viewModel(key = "server:${s.id}")
    val session = vm.session
    // Don't hold the connection open while the app is in the background; the next poll reconnects.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, session) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) session.close() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val hub = rememberRefreshHub()
    val target = SshTarget.parse(s.url)
    ServiceFrame(s, nav, subtitle = listOfNotNull(s.username?.let { "$it@" + (target?.display ?: "") } ?: target?.display, "SSH").joinToString(" · ")) { p ->
        TabbedBody(listOf("Overview", "Containers", "Commands"), Modifier.padding(p)) { tab ->
            when (tab) {
                0 -> OverviewTab(s, session, hub)
                1 -> ContainersTab(s, session)
                else -> CommandsTab(s, session)
            }
        }
    }
    HostKeyPrompt(s, session, onTrusted = { hub.refreshAll() })
}

/** When a poll is refused over the host key, ask once (per problem) and pin the key on "trust". */
@Composable
private fun HostKeyPrompt(s: ServiceConfig, session: ServerSession, onTrusted: () -> Unit) {
    val problem by session.hostKeyProblem
    var dismissed by remember { mutableStateOf<HostKeyPin?>(null) }
    val p = problem ?: return
    val presented = (p as? HostKeyUnknown)?.presented ?: (p as? HostKeyMismatch)?.presented ?: return
    if (dismissed == presented) return
    HostKeyDialog(
        p,
        onTrust = { pin ->
            dismissed = pin
            session.hostKeyProblem.value = null
            app.scope.launch {
                val current = app.service(s.id) ?: s
                app.saveService(current.copy(sshHostKey = pin.encode()))
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onTrusted() }
            }
        },
        onDismiss = { dismissed = presented },
    )
}

/** Inline explanation + action for a refused host key, inside a card. */
@Composable
internal fun HostKeyBanner(session: ServerSession) {
    val p = session.hostKeyProblem.value ?: return
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.GppMaybe, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.s))
        Text(p.message.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
    }
}

/* ================================================================ overview */

internal fun uptimeText(sec: Long): String {
    val d = sec / 86_400
    val h = (sec % 86_400) / 3600
    val m = (sec % 3600) / 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

private fun pctText(f: Double?) = if (f == null) "—" else String.format(Locale.US, if (f < 0.1) "%.1f%%" else "%.0f%%", f * 100)

@Composable
private fun levelColor(f: Double?): Color = when {
    f == null -> MaterialTheme.colorScheme.primary
    f >= 0.9 -> MaterialTheme.colorScheme.error
    f >= 0.75 -> warnColor()
    else -> MaterialTheme.colorScheme.primary
}

/** Label, value on the right, and a usage bar. */
@Composable
internal fun MeterRow(label: String, value: String, fraction: Double?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (fraction != null) {
            Spacer(Modifier.height(Spacing.s))
            TransferProgress(fraction.toFloat(), active = false, color = levelColor(fraction))
        }
    }
}

private fun rate(bps: Double): String = if (bps < 1) "0 B/s" else bytes(bps.toLong()) + "/s"

@Composable
private fun OverviewTab(s: ServiceConfig, session: ServerSession, hub: RefreshHub) {
    // Polls every 5 s while visible over the one connection; CPU/network rates come from consecutive polls.
    val loader = rememberHubLoader(hub, "svc:server:${s.id}:overview", refreshMs = 5_000, staleMs = 5_000) { session.overview(s) }
    HubRefreshBox(hub) {
        CardList {
            item("stats") {
                val o = loader.value
                if (o == null) {
                    if (loader.state.error == null) ServiceStatsSkeleton(3)
                } else {
                    val ram = if (o.memTotal > 0) o.memUsed.toDouble() / o.memTotal else null
                    ServiceStats {
                        StatTile("CPU", pctText(o.cpu), Modifier.weight(1f), tint = levelColor(o.cpu))
                        StatTile(
                            "Load (1 min)", o.load.getOrNull(0)?.let { String.format(Locale.US, "%.2f", it) } ?: "—", Modifier.weight(1f),
                            tint = if (o.cores != null && (o.load.getOrNull(0) ?: 0.0) > o.cores) warnColor() else MaterialTheme.colorScheme.onSurface,
                        )
                        StatTile("Memory", pctText(ram), Modifier.weight(1f), tint = levelColor(ram))
                    }
                }
            }
            val hostKey = session.hostKeyProblem.value
            if (loader.value != null || hostKey != null) item("health") {
                HealthGroup(listOfNotNull(hostKey?.let { HealthCheck("error", it.message.orEmpty().ifBlank { "The server's host key isn't trusted" }) }))
            }
            item("resources") {
                Column(Modifier.fillMaxWidth()) {
                    SectionHeader("Resources")
                    CardLoad(loader, placeholder = { SkeletonRows(2) }) { o ->
                        val ram = if (o.memTotal > 0) o.memUsed.toDouble() / o.memTotal else null
                        val loads = o.load.joinToString(" · ") { String.format(Locale.US, "%.2f", it) }
                        SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
                            item { shape ->
                                SegmentedItem(
                                    "CPU", shape,
                                    supporting = listOfNotNull(pctText(o.cpu), "load $loads", o.cores?.let { "$it cores" }).joinToString(" · "),
                                    icon = Icons.Rounded.Speed,
                                    progress = o.cpu?.toFloat(),
                                    progressColor = levelColor(o.cpu),
                                )
                            }
                            item { shape ->
                                SegmentedItem(
                                    "Memory", shape,
                                    supporting = "${bytes(o.memUsed)} of ${bytes(o.memTotal)}",
                                    icon = Icons.Rounded.Memory,
                                    progress = ram?.toFloat(),
                                    progressColor = levelColor(ram),
                                )
                            }
                            item { shape ->
                                val swap = if (o.swapTotal > 0) o.swapUsed.toDouble() / o.swapTotal else null
                                SegmentedItem(
                                    "Swap", shape,
                                    supporting = if (o.swapTotal > 0) "${bytes(o.swapUsed)} of ${bytes(o.swapTotal)}" else "No swap",
                                    icon = Icons.Rounded.Memory,
                                    progress = swap?.toFloat(),
                                    progressColor = levelColor(swap),
                                )
                            }
                        }
                    }
                }
            }
            item("disks") {
                val o = loader.value
                if (o == null) {
                    if (loader.state.error == null) Column {
                        SectionHeader("Storage")
                        SkeletonRows(2)
                    }
                } else if (o.disks.isEmpty()) Column {
                    SectionHeader("Storage")
                    CardEmpty("No disks reported")
                } else StorageGroup(o.disks.map { d -> DiskItem(d.mount, d.available, d.total, note = d.filesystem) })
            }
            item("net") {
                Column(Modifier.fillMaxWidth()) {
                    SectionHeader("Network")
                    CardLoad(loader, placeholder = { SkeletonRows(2) }) { o ->
                        if (o.net.isEmpty()) CardEmpty("No interfaces reported")
                        else Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            ServiceStats {
                                StatTile("Download", rate(o.net.sumOf { it.rxPerSec }), Modifier.weight(1f))
                                StatTile("Upload", rate(o.net.sumOf { it.txPerSec }), Modifier.weight(1f))
                            }
                            val ifaces = o.net.take(6)
                            SegmentedColumn {
                                ifaces.forEachIndexed { i, n ->
                                    ServiceListRow(
                                        n.iface,
                                        supporting = "↓ ${rate(n.rxPerSec)} · ↑ ${rate(n.txPerSec)}",
                                        shape = segmentShape(i, ifaces.size),
                                        leading = { RowIcon(Icons.Rounded.NetworkCheck) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val temps = loader.value?.temps.orEmpty()
            if (temps.isNotEmpty()) item("temps") {
                Column(Modifier.fillMaxWidth()) {
                    SectionHeader("Temperatures")
                    SegmentedColumn {
                        temps.forEachIndexed { i, t ->
                            ServiceListRow(
                                t.label,
                                shape = segmentShape(i, temps.size),
                                leading = { RowIcon(Icons.Rounded.Thermostat) },
                                trailing = {
                                    Text(
                                        String.format(Locale.US, "%.0f °C", t.celsius),
                                        style = MaterialTheme.typography.rowTitle,
                                        color = when {
                                            t.celsius >= 85 -> MaterialTheme.colorScheme.error
                                            t.celsius >= 70 -> warnColor()
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
            item("system") {
                val o = loader.value
                if (o != null) Column {
                    SectionHeader("About")
                    InfoGroup(
                        listOfNotNull(
                            InfoItem("Host name", o.hostname, icon = Icons.Rounded.Dns),
                            o.os?.let { InfoItem("Operating system", it) },
                            o.kernel?.let { InfoItem("Kernel", it) },
                            InfoItem("Uptime", uptimeText(o.uptimeSec)),
                        ),
                    )
                }
            }
        }
    }
}
