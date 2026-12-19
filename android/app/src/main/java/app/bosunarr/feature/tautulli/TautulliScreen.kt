package app.bosunarr.feature.tautulli

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import app.bosunarr.feature.services.SegmentedColumn
import app.bosunarr.feature.services.ServiceHeader
import app.bosunarr.feature.services.ServiceListRow
import app.bosunarr.feature.services.ServiceStatsSkeleton
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppSizes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import app.bosunarr.feature.services.SectionCard
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.feature.services.ServiceFrame
import app.bosunarr.feature.services.ServiceStats
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.feature.services.SkeletonRows
import app.bosunarr.feature.services.StatTile
import app.bosunarr.feature.services.rememberActionRunner
import app.bosunarr.feature.services.rememberHubLoader
import app.bosunarr.feature.services.rememberRefreshHub
import app.bosunarr.feature.services.warnColor
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.ProgressRow
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import java.time.format.DateTimeFormatter

/** "3d 4h", "5h 12m", "42m" from seconds. */
internal fun watchTime(seconds: Double): String {
    val m = (seconds / 60).toLong()
    return when {
        m >= 60 * 24 -> "${m / (60 * 24)}d ${m % (60 * 24) / 60}h"
        m >= 60 -> "${m / 60}h ${m % 60}m"
        else -> "${m}m"
    }
}

private fun mbps(kbps: Int) = "%.1f Mbps".format(kbps / 1000.0)

@Composable
fun TautulliServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    var days by rememberSaveable { mutableIntStateOf(30) }
    val info = rememberHubLoader(hub, "svc:tt:${s.id}:info", refreshMs = 10 * 60_000) { loadTtInfo(s) }
    val overview = rememberHubLoader(hub, "svc:tt:${s.id}", refreshMs = 5 * 60_000) { loadTtOverview(s) }
    val top = rememberHubLoader(hub, "svc:tt:${s.id}:top:$days", refreshMs = 5 * 60_000) { loadTtTop(s, days) }
    val now = rememberHubLoader(hub, "svc:tt:${s.id}:now", refreshMs = 10_000, staleMs = 10_000) { loadTtActivity(s) }
    val recent = rememberHubLoader(hub, "svc:tt:${s.id}:recent", refreshMs = 60_000) { loadTtHistory(s) }
    val runner = rememberActionRunner()

    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            CardList {
                item("header") { ServiceHeader() }
                item("periods") {
                    FilterChipRow {
                        TT_PERIODS.forEach { d -> AppFilterChip(selected = days == d, onClick = { days = d }, label = "$d days") }
                    }
                }
                item("stats") { OverviewStats(overview, days) }
                item("actions") {
                    ActionGroup(
                        listOf(
                            ServiceAction("Ask Arnold", Icons.Rounded.RecordVoiceOver, busy = runner.isBusy("tt:${s.id}:arnold"), supporting = "A quote from Tautulli") {
                                runner.run("tt:${s.id}:arnold") { arnold(s) }
                            },
                        ),
                    )
                }
                item("chart") { PlaysCard(overview, days) }
                item("now") {
                    val a = now.value
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader(
                            "Now playing",
                            supporting = a?.takeIf { it.sessions.isNotEmpty() }?.let { act ->
                                listOfNotNull(
                                    plural(act.streams, "stream"),
                                    act.transcodes.takeIf { it > 0 }?.let { plural(it, "transcode") },
                                    act.bandwidthKbps.takeIf { it > 0 }?.let { mbps(it) + if (act.wanKbps > 0) " (${mbps(act.wanKbps)} remote)" else "" },
                                ).joinToString(" · ")
                            },
                        )
                        CardLoad(now, placeholder = { SkeletonRows(1) }) { act ->
                            if (act.sessions.isEmpty()) CardEmpty("Nobody is watching right now")
                            else {
                                SegmentedGroup(Modifier.padding(horizontal = Spacing.l)) {
                                    act.sessions.forEach { x ->
                                        item { shape ->
                                            val paused = x.state == "paused"
                                            ProgressRow(
                                                title = listOfNotNull(x.title, x.subtitle).joinToString(" · "),
                                                status = listOfNotNull(
                                                    if (paused) "Paused" else null,
                                                    x.user.takeIf { it.isNotBlank() },
                                                    x.device.takeIf { it.isNotBlank() },
                                                    x.decision + if (x.hw) " (hardware)" else "",
                                                    x.quality,
                                                ).joinToString(" · "),
                                                shape = shape,
                                                progress = x.progress,
                                                active = !paused,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item("movies") { TopCard("Most watched movies", Icons.Rounded.Movie, top) { it.movies } }
                item("shows") { TopCard("Most watched shows", Icons.Rounded.Tv, top) { it.shows } }
                item("users") { TopCard("Most active users", Icons.Rounded.Person, top) { it.users } }
                item("recent") {
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("Recently watched")
                        CardLoad(recent, placeholder = { SkeletonRows(4) }) { list ->
                            if (list.isEmpty()) CardEmpty("No plays recorded yet")
                            SegmentedColumn {
                                list.forEachIndexed { i, w ->
                                    ServiceListRow(
                                        w.title,
                                        supporting = listOf(
                                            w.subtitle.orEmpty(), w.user, w.device,
                                            if (w.seconds > 0) watchTime(w.seconds) else "",
                                            w.percent?.let { "$it%" }.orEmpty(),
                                            w.at?.let { relative(it) }.orEmpty(),
                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                        shape = segmentShape(i, list.size),
                                        leading = { RowIcon(Icons.Rounded.History) },
                                    )
                                }
                            }
                        }
                    }
                }
                item("server") {
                    Column {
                        SectionHeader("Plex server")
                        CardLoad(info, placeholder = { SkeletonRows(2) }) { i ->
                            if (i.pmsName == null && i.pmsVersion == null) CardEmpty("Server details unavailable")
                            InfoGroup(
                                listOfNotNull(
                                    i.pmsName?.let { InfoItem("Name", it, icon = Icons.Rounded.Dns) },
                                    i.pmsVersion?.let { InfoItem("Version", it) },
                                    i.pmsPlatform?.let { InfoItem("System", it) },
                                    if (i.plexPass == true) InfoItem("Plex Pass", "Active") else null,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Plays, watch time and active users for the chosen period. */
@Composable
private fun OverviewStats(loader: Loader<TtOverview>, days: Int) {
    val o = loader.value
    if (o == null) {
        if (loader.state.error == null) ServiceStatsSkeleton(3)
        return
    }
    val p = o.periods[days]
    ServiceStats {
        StatTile("Plays", (p?.plays ?: 0).toString(), Modifier.weight(1f))
        StatTile("Watch time", watchTime(p?.seconds ?: 0.0), Modifier.weight(1f))
        StatTile("Active users", (p?.activeUsers ?: 0).toString(), Modifier.weight(1f))
    }
}

@Composable
private fun PlaysCard(loader: Loader<TtOverview>, days: Int) {
    SectionCard("Plays per day", icon = Icons.Rounded.BarChart) {
        CardLoad(loader, placeholder = { SkeletonBox(Modifier.fillMaxWidth().padding(horizontal = Spacing.l).height(72.dp)) }) { o ->
            val list = o.daily.takeLast(days)
            if (list.isEmpty()) CardEmpty("No plays in this period")
            else PlaysChart(list)
        }
    }
}

/** Plays per day: plain bars, today on the right. */
@Composable
private fun PlaysChart(days: List<TtDay>) {
    if (days.isEmpty()) return
    val max = (days.maxOfOrNull { it.plays } ?: 0).coerceAtLeast(1)
    val bar = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s)) {
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            val n = days.size
            val gap = if (n > 40) 1.dp.toPx() else 3.dp.toPx()
            val w = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            days.forEachIndexed { i, d ->
                val h = if (d.plays == 0) 2.dp.toPx() else (size.height * d.plays / max).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = if (d.plays == 0) empty else bar,
                    topLeft = Offset(i * (w + gap), size.height - h),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(minOf(w / 2, 3.dp.toPx())),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
            val f = DateTimeFormatter.ofPattern("d MMM")
            Text(days.first().date.format(f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(days.last().date.format(f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TopCard(title: String, icon: ImageVector, loader: Loader<TtTop>, pick: (TtTop) -> List<TtTopItem>) {
    Column(Modifier.fillMaxWidth()) {
        SectionHeader(title)
        CardLoad(loader, placeholder = { SkeletonRows(3) }) { t ->
            val list = pick(t)
            if (list.isEmpty()) CardEmpty("No plays in this period")
            SegmentedColumn {
                list.forEachIndexed { i, item ->
                    ServiceListRow(
                        item.name,
                        supporting = listOfNotNull(plural(item.plays, "play"), item.seconds?.takeIf { sec -> sec > 0 }?.let(::watchTime)).joinToString(" · "),
                        shape = segmentShape(i, list.size),
                        leading = {
                            Box(
                                Modifier.size(AppSizes.rowLeading).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (i == 0) Icon(Icons.Rounded.EmojiEvents, "Top", tint = warnColor())
                                else Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                }
            }
        }
    }
}
