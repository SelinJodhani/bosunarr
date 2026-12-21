package app.bosunarr.feature.cleanuparr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Shape
import app.bosunarr.feature.services.ActionGroup
import app.bosunarr.feature.services.HealthGroup
import app.bosunarr.feature.services.SegmentedColumn
import app.bosunarr.feature.services.ServiceAction
import app.bosunarr.feature.services.ServiceListRow
import app.bosunarr.feature.services.ServiceStatsSkeleton
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.statusColors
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.services.CardEmpty
import app.bosunarr.feature.services.CardList
import app.bosunarr.feature.services.CardLoad
import app.bosunarr.feature.services.HubRefreshBox
import app.bosunarr.feature.services.RefreshHub
import app.bosunarr.feature.services.SectionCard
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
import app.bosunarr.ui.common.Tag
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing

private val PERIODS = listOf(24 to "24 hours", 168 to "7 days", 720 to "30 days")

@Composable
fun CleanuparrServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            TabbedBody(listOf("Overview", "Activity", "Strikes")) { tab ->
                when (tab) {
                    0 -> OverviewTab(s, hub)
                    1 -> ActivityTab(s, hub)
                    else -> StrikesTab(s, hub)
                }
            }
        }
    }
}

private fun jobTimes(j: ClJob): String = listOfNotNull(
    parseInstant(j.previousRunTime)?.let { "Ran ${relative(it)}" },
    parseInstant(j.nextRunTime)?.let { "next ${relative(it)}" },
).joinToString(" · ").ifEmpty { j.status }

private fun ClJob.isOn(): Boolean = status.equals("Scheduled", ignoreCase = true) || status.equals("Running", ignoreCase = true)

/* ================================================================ overview */

@Composable
private fun OverviewTab(s: ServiceConfig, hub: RefreshHub) {
    var hours by rememberSaveable { mutableIntStateOf(168) }
    val stats = rememberHubLoader(hub, "svc:cl:${s.id}:stats:$hours", refreshMs = 60_000) { clStats(s, hours) }
    val attention = rememberHubLoader(hub, "svc:cl:${s.id}:attention", refreshMs = 60_000) { clAttention(s) }
    val jobs = rememberHubLoader(hub, "svc:cl:${s.id}:jobs", refreshMs = 30_000) { clJobs(s) }
    val runner = rememberActionRunner()
    CardList {
        item("periods") {
            FilterChipRow {
                PERIODS.forEach { (h, label) -> AppFilterChip(selected = hours == h, onClick = { hours = h }, label = label) }
            }
        }
        item("stats") {
            CardLoad(stats, placeholder = { ServiceStatsSkeleton(3) }) { st ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    ServiceStats {
                        StatTile("Strikes", st.strikes.total.toString(), Modifier.weight(1f), tint = if (st.strikes.total > 0) warnColor() else MaterialTheme.colorScheme.onSurface)
                        StatTile("Removed", st.removals.total.toString(), Modifier.weight(1f), tint = if (st.removals.total > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        StatTile("Replacements", st.searches.total.toString(), Modifier.weight(1f))
                    }
                    val why = (st.removals.byReason + st.strikes.byType).entries.sortedByDescending { it.value }
                    if (why.isNotEmpty() || st.cleaned.total > 0) {
                        Text(
                            buildList {
                                st.removals.byReason.forEach { (r, n) -> add("$n removed: ${strikeLabel(r).lowercase()}") }
                                st.strikes.byType.forEach { (t, n) -> add("${plural(n, "strike")}: ${strikeLabel(t).lowercase()}") }
                                if (st.cleaned.total > 0) add(plural(st.cleaned.total, "finished download") + " cleaned up")
                                if (st.searches.grabbed > 0) add(plural(st.searches.grabbed, "replacement") + " grabbed")
                            }.joinToString(" · "),
                            style = MaterialTheme.typography.rowMeta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.titleInset),
                        )
                    }
                }
            }
        }
        item("jobs") {
            // Scheduled jobs are the quick actions (run now); jobs that are off can't be run and are listed below.
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Quick actions")
                CardLoad(jobs, placeholder = { SkeletonRows(3) }) { list ->
                    if (list.isEmpty()) CardEmpty("No jobs")
                    ActionGroup(
                        list.filter { it.isOn() }.map { j ->
                            val type = j.jobType.ifBlank { j.name }
                            ServiceAction(
                                "Run ${jobLabel(type).replaceFirstChar { it.lowercase() }}",
                                Icons.Rounded.PlayArrow,
                                busy = runner.isBusy("cl:${s.id}:job:${j.jobType}"),
                                supporting = jobTimes(j),
                            ) {
                                runner.run("cl:${s.id}:job:${j.jobType}", after = { jobs.refresh(); stats.refresh() }) {
                                    clTriggerJob(s, type)
                                    "${jobLabel(type)} started"
                                }
                            }
                        },
                        title = null,
                    )
                }
            }
        }
        if (attention.value != null) item("attention") {
            val open = attention.value.orEmpty()
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Health", trailing = if (open.isEmpty()) null else ({
                    TextButton(
                        onClick = {
                            runner.run("cl:${s.id}:resolveall", after = { attention.refresh() }) {
                                open.forEach { clResolve(s, it.id) }
                                "Marked ${plural(open.size, "item")} as resolved"
                            }
                        },
                        enabled = !runner.isBusy("cl:${s.id}:resolveall"),
                    ) { Text("Resolve all") }
                }))
                if (open.isEmpty()) HealthGroup(emptyList(), title = null)
                else SegmentedColumn {
                    open.forEachIndexed { i, e ->
                        val title = e.itemTitle?.takeIf { it.isNotBlank() }
                        ServiceListRow(
                            title ?: e.message,
                            supporting = listOfNotNull(if (title != null) e.message else null, listOfNotNull(relative(e.timestamp).ifBlank { null }, e.downloadClientName).joinToString(" · ").ifBlank { null }).joinToString("\n").ifBlank { null },
                            shape = segmentShape(i, open.size),
                            leading = { RowIcon(Icons.Rounded.NotificationImportant, container = MaterialTheme.statusColors.warning.container, tint = MaterialTheme.statusColors.warning.color) },
                            trailing = {
                                IconButton(
                                    onClick = { runner.run("cl:${s.id}:resolve:${e.id}", after = { attention.refresh() }) { clResolve(s, e.id); "Resolved" } },
                                    enabled = !runner.isBusy("cl:${s.id}:resolve:${e.id}"),
                                ) { Icon(Icons.Rounded.DoneAll, "Mark resolved") }
                            },
                        )
                    }
                }
            }
        }
        val off = jobs.value.orEmpty().filterNot { it.isOn() }
        if (off.isNotEmpty()) item("jobs-off") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Jobs turned off")
                SegmentedColumn {
                    off.forEachIndexed { i, j ->
                        ServiceListRow(
                            jobLabel(j.jobType.ifBlank { j.name }),
                            supporting = "Off",
                            muted = true,
                            shape = segmentShape(i, off.size),
                            leading = { RowIcon(Icons.Rounded.Schedule) },
                        )
                    }
                }
            }
        }
    }
}

/* ================================================================ activity */

@Composable
private fun ActivityTab(s: ServiceConfig, hub: RefreshHub) {
    var filter by rememberSaveable { mutableStateOf(ClFilter.All) }
    var limit by rememberSaveable { mutableIntStateOf(30) }
    val events = rememberHubLoader(hub, "svc:cl:${s.id}:events:${filter.name}:$limit", refreshMs = 60_000) { clEvents(s, filter, 1, limit) }
    CardList {
        item("filters") {
            FilterChipRow {
                ClFilter.entries.forEach { f -> AppFilterChip(selected = filter == f, onClick = { filter = f; limit = 30 }, label = f.label) }
            }
        }
        item("events") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("What Cleanuparr did")
                CardLoad(events, placeholder = { SkeletonRows(6) }) { page ->
                    if (page.items.isEmpty()) CardEmpty("Nothing yet")
                    SegmentedColumn {
                        page.items.forEachIndexed { i, e -> EventRow(e, segmentShape(i, page.items.size)) }
                    }
                    if (page.items.size < page.totalCount) {
                        OutlinedButton(onClick = { limit += 30 }, modifier = Modifier.fillMaxWidth().padding(Spacing.l)) {
                            Text("Show more (${page.totalCount - page.items.size} older)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun severityColor(severity: String): Color = when (severity) {
    "Error" -> MaterialTheme.colorScheme.error
    "Important", "Warning" -> warnColor()
    else -> MaterialTheme.colorScheme.onSurface
}

@Composable
private fun EventRow(e: ClEvent, shape: Shape) {
    val title = e.itemTitle?.takeIf { it.isNotBlank() }
    val detail: String? = when {
        e.grabbedItems.isNotEmpty() -> "Grabbed: " + e.grabbedItems.joinToString(", ")
        title != null && e.message.isNotBlank() -> e.message
        else -> null
    }
    val kind = eventLabel(e.eventType) + (e.strikeCount?.takeIf { e.eventType.endsWith("Strike") }?.let { " ($it)" } ?: "") +
        (if (e.isDryRun) " · Dry run" else "")
    val tone = severityColor(e.severity)
    ServiceListRow(
        title ?: e.message,
        supporting = listOfNotNull(kind, relative(e.timestamp).ifBlank { null }).joinToString(" · "),
        supportingColor = if (tone == MaterialTheme.colorScheme.onSurface) Color.Unspecified else tone,
        shape = shape,
        leading = { RowIcon(Icons.Rounded.Gavel) },
        below = if (detail != null) ({
            Text(detail, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }) else null,
    )
}

/* ================================================================ strikes */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrikesTab(s: ServiceConfig, hub: RefreshHub) {
    val strikes = rememberHubLoader(hub, "svc:cl:${s.id}:strikes", refreshMs = 60_000) { clStrikes(s) }
    val limits = rememberHubLoader(hub, "svc:cl:${s.id}:limits", refreshMs = 10 * 60_000) { clLimits(s) }
    val runner = rememberActionRunner()
    var forgiving by remember { mutableStateOf<ClStrikeItem?>(null) }
    CardList {
        item("help") {
            Text(
                "Cleanuparr strikes a download each time it finds it stuck or failing, and removes it at the limit. Forgive one you know is fine to start it from zero.",
                style = MaterialTheme.typography.rowMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.s),
            )
        }
        item("list") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Struck downloads")
                CardLoad(strikes, placeholder = { SkeletonRows(4) }) { list ->
                    val sorted = list.sortedWith(compareBy<ClStrikeItem>({ it.isRemoved }, { -(parseInstant(it.latestStrikeAt)?.epochSecond ?: 0) }))
                    if (sorted.isEmpty()) CardEmpty("No strikes: every download is healthy")
                    SegmentedColumn {
                        sorted.forEachIndexed { i, item ->
                            val badge = badgeFor(item, limits.value.orEmpty())
                            ServiceListRow(
                                item.title.ifBlank { item.downloadId },
                                supporting = badge?.text ?: item.strikesByType.entries.joinToString(" · ") { (t, n) -> "${plural(n, "strike")} · ${strikeLabel(t)}" },
                                supportingColor = if (badge?.critical == true) MaterialTheme.colorScheme.error else Color.Unspecified,
                                muted = item.isRemoved,
                                shape = segmentShape(i, sorted.size),
                                leading = { RowIcon(Icons.Rounded.Gavel) },
                                trailing = {
                                    when {
                                        item.isRemoved -> StatusPill("Removed", StatusKind.Error)
                                        runner.isBusy("cl:${s.id}:forgive:${item.downloadItemId}") -> CircularProgressIndicator(Modifier.padding(Spacing.m).size(20.dp), strokeWidth = 2.dp)
                                        else -> TextButton(onClick = { forgiving = item }) { Text("Forgive") }
                                    }
                                },
                                below = {
                                    val notes = listOfNotNull(
                                        if (item.isMarkedForRemoval && !item.isRemoved) "Being removed" else null,
                                        if (item.isReturning) "Came back" else null,
                                        if (item.hasDryRunStrikes) "Dry run" else null,
                                        parseInstant(item.latestStrikeAt)?.let { "Last ${relative(it)}" },
                                    )
                                    if (notes.isNotEmpty()) Text(
                                        notes.joinToString(" · "),
                                        style = MaterialTheme.typography.rowMeta,
                                        color = if (item.isMarkedForRemoval && !item.isRemoved) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = Spacing.xxs),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    forgiving?.let { item ->
        ConfirmDialog(
            title = "Forgive this download?",
            text = "${item.title}\n\nIts ${plural(item.totalStrikes, "strike")} are cleared. If it's still stuck, Cleanuparr starts striking it again.",
            confirm = "Forgive",
            onConfirm = {
                runner.run("cl:${s.id}:forgive:${item.downloadItemId}", after = { strikes.refresh(); StrikeBadges.invalidate() }) {
                    clForgive(s, item.downloadItemId)
                    "Strikes cleared"
                }
            },
            onDismiss = { forgiving = null },
        )
    }
}
