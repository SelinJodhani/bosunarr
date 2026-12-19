package app.bosunarr.feature.services

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.dashboard.healthTitle
import app.bosunarr.net.AppJson
import app.bosunarr.net.ServiceException
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.design.segmentShape
import androidx.compose.ui.graphics.Shape
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/* ================================================================ API shapes */

@Serializable
private data class PStatus(val version: String? = null)

@Serializable
private data class PIndexer(
    val id: Int = 0,
    val name: String = "",
    val enable: Boolean = false,
    val protocol: String? = null,
    val privacy: String? = null,
    val priority: Int = 25,
    val implementationName: String? = null,
)

@Serializable
private data class PIndexerStatus(val indexerId: Int = 0, val initialFailure: String? = null, val mostRecentFailure: String? = null, val disabledTill: String? = null)

@Serializable
private data class PHealth(val source: String? = null, val type: String? = null, val message: String? = null)

@Serializable
private data class PCategory(val id: Int = 0, val name: String? = null)

@Serializable
private data class PRelease(
    val guid: String = "",
    val indexerId: Int = 0,
    val indexer: String? = null,
    val title: String? = null,
    val size: Long = 0,
    val publishDate: String? = null,
    val ageHours: Double? = null,
    val seeders: Int? = null,
    val leechers: Int? = null,
    val grabs: Int? = null,
    val protocol: String? = null,
    val categories: List<PCategory> = emptyList(),
)

@Serializable
private data class PStat(
    val indexerId: Int = 0,
    val indexerName: String? = null,
    val averageResponseTime: Double = 0.0,
    val numberOfQueries: Int = 0,
    val numberOfGrabs: Int = 0,
    val numberOfRssQueries: Int = 0,
    val numberOfFailedQueries: Int = 0,
    val numberOfFailedGrabs: Int = 0,
)

@Serializable
private data class PStats(val indexers: List<PStat> = emptyList())

@Serializable
private data class PFailure(val propertyName: String? = null, val errorMessage: String? = null)

@Serializable
private data class PTestResult(val id: Int = 0, val isValid: Boolean = true, val validationFailures: List<PFailure> = emptyList())

/* ================================================================ overview */

private data class IndexerRow(val i: PIndexer, val failingSince: Instant?, val disabledTill: Instant?)

/** [healthKnown] / [statusKnown] are false when Prowlarr's `/health` or `/indexerstatus` call failed: say "unknown", not "all good". */
private data class ProwlarrOverview(
    val version: String?,
    val health: List<PHealth>,
    val indexers: List<IndexerRow>,
    val healthKnown: Boolean = true,
    val statusKnown: Boolean = true,
)

private suspend fun loadProwlarr(s: ServiceConfig): ProwlarrOverview = coroutineScope {
    val c = app.client
    val status = async { runCatching { c.get<PStatus>(s, "/api/v1/system/status") }.getOrNull() }
    val health = async { runCatching { c.get<List<PHealth>>(s, "/api/v1/health") } }
    val statuses = async { runCatching { c.get<List<PIndexerStatus>>(s, "/api/v1/indexerstatus") } }
    val list = c.get<List<PIndexer>>(s, "/api/v1/indexer")
    val now = Instant.now()
    val healthResult = health.await()
    val statusResult = statuses.await()
    val byId = statusResult.getOrDefault(emptyList()).associateBy { it.indexerId }
    ProwlarrOverview(
        version = status.await()?.version,
        healthKnown = healthResult.isSuccess,
        statusKnown = statusResult.isSuccess,
        health = healthResult.getOrDefault(emptyList()).filter { !it.message.isNullOrBlank() && it.type?.lowercase() in setOf("notice", "warning", "error") },
        indexers = list.map { i ->
            val st = byId[i.id]
            val till = parseInstant(st?.disabledTill)?.takeIf { it.isAfter(now) }
            val failing = st != null && (st.mostRecentFailure != null || till != null)
            IndexerRow(i, if (failing) parseInstant(st.initialFailure ?: st.mostRecentFailure) ?: now else null, till)
        }.sortedWith(compareBy({ !it.i.enable }, { it.i.name.lowercase() })),
    )
}

@Composable
fun ProwlarrServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val overview = rememberHubLoader(hub, "svc:prowlarr:${s.id}") { loadProwlarr(s) }
    val clients = rememberHubLoader(hub, "svc:prowlarr:clients:${s.id}") { prowlarrClients(s) }
    var addingClient by rememberSaveable { mutableStateOf(false) }
    val snackbarRunner = rememberActionRunner()
    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            TabbedBody(listOf("Indexers", "Search", "Stats")) { tab ->
                when (tab) {
                    0 -> IndexersTab(s, overview, clients) { addingClient = true }
                    1 -> SearchTab(s, hub, clients) { addingClient = true }
                    else -> StatsTab(s, hub)
                }
            }
        }
    }
    if (addingClient) {
        AddDownloadClientSheet(
            s,
            onDismiss = { addingClient = false },
            onSaved = { msg -> clients.refresh(); snackbarRunner.run("prowlarr:${s.id}:dc:added") { msg } },
        )
    }
}

/* ================================================================ indexers */

@Composable
private fun IndexersTab(s: ServiceConfig, loader: Loader<ProwlarrOverview>, clients: Loader<List<PDownloadClient>>, onAddClient: () -> Unit) {
    val runner = rememberActionRunner()
    val o = loader.value
    CardList {
        item("summary") {
            // A load error shows once, in the Indexers card below.
            if (o == null) { if (loader.state.error == null) ServiceStatsSkeleton(3) }
            else ServiceStats {
                StatTile("Indexers", o.indexers.size.toString(), Modifier.weight(1f))
                StatTile("Enabled", o.indexers.count { it.i.enable }.toString(), Modifier.weight(1f))
                val failing = o.indexers.count { it.failingSince != null }
                if (o.statusKnown) StatTile("Failing", failing.toString(), Modifier.weight(1f), tint = if (failing > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                else StatTile("Failing", "Unknown", Modifier.weight(1f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item("test") {
            val busy = runner.isBusy("prowlarr:${s.id}:testall")
            val enabled = o?.indexers?.count { it.i.enable } ?: 0
            ActionGroup(
                listOf(
                    ServiceAction(
                        if (busy) "Testing indexers…" else "Test all indexers",
                        Icons.AutoMirrored.Rounded.FactCheck,
                        busy = busy || o == null || enabled == 0,
                        supporting = if (o == null) null else if (enabled == 0) "No enabled indexers" else "${plural(enabled, "enabled indexer")}",
                    ) {
                        runner.run("prowlarr:${s.id}:testall", after = { loader.refresh() }) { testAll(s) }
                    },
                ),
            )
        }
        if (o != null) item("health") {
            val checks = buildList {
                if (!o.healthKnown) add(HealthCheck("warning", "Couldn't read Prowlarr's health checks, so its status is unknown. Pull to refresh."))
                if (!o.statusKnown) add(HealthCheck("warning", "Couldn't read which indexers are failing, so they're shown without a status. Pull to refresh."))
                o.health.forEach { h -> add(HealthCheck(h.type, h.message.orEmpty(), source = healthTitle(h.source))) }
            }
            HealthGroup(checks)
        }
        item("indexers") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Indexers")
                CardLoad(loader, placeholder = { SkeletonRows(4) }) { ov ->
                    if (ov.indexers.isEmpty()) CardEmpty("No indexers yet. Add them in Prowlarr.")
                    SegmentedColumn {
                        ov.indexers.forEachIndexed { i, r -> IndexerItem(r, ov.statusKnown, segmentShape(i, ov.indexers.size)) }
                    }
                }
            }
        }
        item("clients") { DownloadClientsCard(s, clients, onAddClient) }
    }
}

@Composable
private fun IndexerItem(r: IndexerRow, statusKnown: Boolean = true, shape: Shape? = null) {
    val i = r.i
    val meta = listOfNotNull(
        i.implementationName?.takeIf { it.isNotBlank() && it != i.name },
        i.protocol?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() },
        i.privacy?.takeIf { it.isNotBlank() }?.let(::privacyLabel),
        "Priority ${i.priority}",
        if (!i.enable) "Disabled" else null,
    ).joinToString(" · ")
    val failingSince = r.failingSince
    ServiceListRow(
        i.name,
        supporting = meta,
        muted = !i.enable,
        shape = shape,
        leading = {
            StatusDot(
                when {
                    !i.enable -> MaterialTheme.colorScheme.outline
                    !statusKnown -> MaterialTheme.colorScheme.outline
                    failingSince != null -> MaterialTheme.colorScheme.error
                    else -> okColor()
                },
                size = 10.dp,
            )
        },
        below = if (failingSince != null) ({
            Text(
                "Failing since ${relative(failingSince)}" + (r.disabledTill?.let { " · retrying ${relative(it)}" } ?: ""),
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }) else null,
    )
}

/** Prowlarr's privacy ids ("semiPrivate") as words. */
private fun privacyLabel(p: String): String = when (p) {
    "public" -> "Public"
    "private" -> "Private"
    "semiPrivate" -> "Semi-private"
    else -> p.replace(Regex("([a-z])([A-Z])"), "$1 $2").lowercase().replaceFirstChar { it.uppercase() }
}

/** Prowlarr answers 200 when every indexer passes and 400 (with the same list) when any fails. */
private suspend fun testAll(s: ServiceConfig): String {
    val (code, text) = rawCall(s, "/api/v1/indexer/testall", "POST", "{}", timeoutSec = 180)
    if (code == 401 || code == 403) throw ServiceException("${s.name} rejected the credentials", 401)
    val results = runCatching { AppJson.decodeFromString(ListSerializer(PTestResult.serializer()), text) }.getOrNull()
        ?: if (code in 200..299) return "All indexers passed" else throw ServiceException(errorDetail(text) ?: "${s.name} returned HTTP $code", code)
    val failed = results.count { !it.isValid }
    return if (failed == 0) "All ${plural(results.size, "indexer")} passed" else "$failed of ${results.size} indexers failed the test"
}

/* ================================================================ search */

private enum class Cat(val label: String, val ids: List<Int>) { All("All", emptyList()), Movies("Movies", listOf(2000)), Tv("TV", listOf(5000)), Other("Other", listOf(3000, 4000, 6000, 7000, 8000)) }

private enum class Sort(val label: String) { Relevance("Best match"), Seeders("Seeders"), Size("Size"), Newest("Newest") }

private data class ReleaseRow(val r: PRelease, val at: Instant?)

private suspend fun search(s: ServiceConfig, query: String, cat: Cat): List<ReleaseRow> {
    val cats = cat.ids.joinToString("") { "&categories=$it" }
    val text = longCall(s, "/api/v1/search?query=${enc(query)}&type=search&limit=100&offset=0$cats", timeoutSec = 90)
    val list = runCatching { AppJson.decodeFromString(ListSerializer(PRelease.serializer()), text) }.getOrElse { throw ServiceException("${s.name} sent an unexpected search response") }
    return list.filter { it.guid.isNotBlank() && it.indexerId > 0 }
        .distinctBy { it.indexerId to it.guid } // list keys must be unique
        .map { ReleaseRow(it, parseInstant(it.publishDate)) }
}

@Composable
private fun SearchTab(s: ServiceConfig, hub: RefreshHub, clients: Loader<List<PDownloadClient>>, onAddClient: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf(Cat.All) }
    var sort by rememberSaveable { mutableStateOf(Sort.Relevance) }
    var grab by remember { mutableStateOf<PRelease?>(null) }
    val focus = LocalFocusManager.current
    val runner = rememberActionRunner()

    fun submit() {
        val q = input.trim()
        if (q.isNotEmpty()) {
            submitted = q
            focus.clearFocus()
        }
    }

    // One loader per (query, category): results survive tab switches and navigation; pull-to-refresh re-runs it.
    val loader = if (submitted.isNotBlank()) {
        rememberHubLoader(hub, "svc:prowlarr:${s.id}:search:${cat.name}:$submitted", refreshMs = null, staleMs = Long.MAX_VALUE) { search(s, submitted, cat) }
    } else null
    val st = loader?.state
    val rows = st?.value
    val sorted = remember(rows, sort) {
        when (sort) {
            Sort.Relevance -> rows
            Sort.Seeders -> rows?.sortedByDescending { it.r.seeders ?: -1 }
            Sort.Size -> rows?.sortedByDescending { it.r.size }
            Sort.Newest -> rows?.sortedByDescending { it.at ?: Instant.EPOCH }
        }
    }

    ServiceRowList {
        item("box") {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 200) input = it },
                modifier = Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, top = Spacing.s),
                placeholder = { Text("Search all indexers") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (input.isNotEmpty()) IconButton(onClick = { input = "" }) { Icon(Icons.Rounded.Clear, "Clear search") } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                shape = AppShapes.pill,
            )
        }
        item("cats") {
            FilterChipRow(contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs)) {
                Cat.entries.forEach { c -> AppFilterChip(selected = cat == c, onClick = { cat = c }, label = c.label) }
            }
        }
        when {
            loader == null || st == null -> item("hint") {
                EmptyState(Icons.Rounded.TravelExplore, "Search your indexers", hint = "Results come straight from Prowlarr. Grabbing sends the release to Prowlarr's download client.", scene = SeaScene.Spyglass)
            }
            sorted != null -> {
                item("head") {
                    Column {
                        if (st.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = Spacing.l))
                        if (st.error != null) InlineError(st.error, compact = true)
                        FilterChipRow(contentPadding = PaddingValues(horizontal = Spacing.l)) {
                            Sort.entries.forEach { o -> AppFilterChip(selected = sort == o, onClick = { sort = o }, label = o.label) }
                        }
                        Text(
                            plural(sorted.size, "result"),
                            style = MaterialTheme.typography.rowMeta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Spacing.titleInset, vertical = Spacing.xs),
                        )
                        if (sorted.isEmpty()) CardEmpty("Nothing found. Try fewer words or another category.")
                    }
                }
                items(sorted, key = { "${it.r.indexerId}:${it.r.guid}" }) { r -> ReleaseItem(r) { grab = r.r } }
            }
            st.error != null -> item("error") { InlineError(st.error, onRetry = { loader.refresh() }) }
            else -> item("loading") { LoadingState(label = "Searching indexers…") }
        }
    }

    val known = clients.value
    if (grab != null && known != null && known.none { it.enable }) {
        // Prowlarr would only answer "download client is not configured": offer to set one up instead.
        ConfirmDialog(
            title = "No download client in ${s.name}",
            text = "${s.name} has nowhere to send this release yet. Add a download client: Bosunarr can set one up from the clients you've added here, pointed at the categories Radarr and Sonarr import from.",
            confirm = "Add download client",
            onConfirm = onAddClient,
            onDismiss = { grab = null },
        )
    } else grab?.let { r ->
        val movieOrTv = r.categories.any { it.id / 1000 == 2 || it.id / 1000 == 5 }
        val note = when {
            !movieOrTv -> "${s.name} will send it to its download client."
            known != null && !mapsMoviesOrTv(known) -> "${s.name}'s download client has no Radarr or Sonarr category set, so this won't be imported into your library. Map the categories under Indexers → Download clients."
            else -> "It goes to the Radarr or Sonarr category and is imported when it finishes, if the movie or show is already in Radarr or Sonarr."
        }
        ConfirmDialog(
            title = "Grab this release?",
            text = "${r.title ?: "Untitled"}\n\n${listOfNotNull(r.indexer, bytes(r.size).takeIf { r.size > 0 }).joinToString(" · ")}\n\n$note",
            confirm = "Grab",
            onConfirm = {
                runner.run("prowlarr:${s.id}:grab:${r.guid}") {
                    try {
                        longCall(s, "/api/v1/search", "POST", buildJsonObject { put("guid", r.guid); put("indexerId", r.indexerId) }.toString(), timeoutSec = 60)
                    } catch (e: ServiceException) {
                        throw when (e.status) {
                            404 -> ServiceException("${s.name} no longer has this release cached — search again", 410)
                            409 -> ServiceException("The indexer refused the download", 409)
                            else -> e
                        }
                    }
                    "Sent to the download client"
                }
            },
            onDismiss = { grab = null },
        )
    }
}

@Composable
private fun ReleaseItem(row: ReleaseRow, onClick: () -> Unit) {
    val r = row.r
    val torrent = r.protocol == "torrent"
    val protocol = if (torrent) "Torrent" else if (r.protocol == "usenet") "Usenet" else null
    val age = row.at?.let { relative(it).removeSuffix(" ago") } ?: r.ageHours?.let { h -> if (h < 48) "${h.toInt()} h" else "${(h / 24).toInt()} days" }
    ServiceListRow(
        r.title ?: "Untitled release",
        supporting = listOfNotNull(protocol, r.indexer, bytes(r.size).takeIf { r.size > 0 }, age).joinToString(" · "),
        onClick = onClick,
        trailing = {
            if (torrent) {
                val seeders = r.seeders ?: 0
                Text(
                    plural(seeders, "seed"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (seeders > 0) okColor() else MaterialTheme.colorScheme.error,
                    maxLines = 1,
                )
            } else r.grabs?.let { Text(plural(it, "grab"), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        },
    )
}

/* ================================================================ stats */

private val PERIODS = listOf(7, 30, 90)

private suspend fun loadStats(s: ServiceConfig, days: Int): List<PStat> {
    val end = Instant.now()
    val start = end.minusSeconds(days * 86_400L)
    val r = app.client.get<PStats>(s, "/api/v1/indexerstats?startDate=${enc(start.toString())}&endDate=${enc(end.toString())}")
    return r.indexers.sortedByDescending { it.numberOfQueries + it.numberOfGrabs }
}

@Composable
private fun StatsTab(s: ServiceConfig, hub: RefreshHub) {
    var days by rememberSaveable { mutableIntStateOf(30) }
    val loader = rememberHubLoader(hub, "svc:prowlarr:${s.id}:stats:$days", refreshMs = 60_000) { loadStats(s, days) }
    val list = loader.value
    CardList {
        item("periods") {
            FilterChipRow {
                PERIODS.forEach { d -> AppFilterChip(selected = days == d, onClick = { days = d }, label = "$d days") }
            }
        }
        item("totals") {
            // A load error shows once, in the card below.
            if (list == null) { if (loader.state.error == null) ServiceStatsSkeleton(3) }
            else ServiceStats {
                StatTile("Queries", list.sumOf { it.numberOfQueries }.toString(), Modifier.weight(1f))
                StatTile("Grabs", list.sumOf { it.numberOfGrabs }.toString(), Modifier.weight(1f))
                val failed = list.sumOf { it.numberOfFailedQueries + it.numberOfFailedGrabs }
                StatTile("Failures", failed.toString(), Modifier.weight(1f), tint = if (failed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        }
        item("per") {
            Column(Modifier.fillMaxWidth()) {
                SectionHeader("Per indexer")
                CardLoad(loader, placeholder = { SkeletonRows(4) }) { rows ->
                    if (rows.isEmpty()) CardEmpty("No activity in this period")
                    val max = (rows.maxOfOrNull { it.numberOfQueries } ?: 0).coerceAtLeast(1)
                    SegmentedColumn {
                        rows.forEachIndexed { i, st ->
                            val fails = st.numberOfFailedQueries + st.numberOfFailedGrabs
                            ServiceListRow(
                                st.indexerName ?: "Indexer ${st.indexerId}",
                                supporting = "${plural(st.numberOfQueries, "query", "queries")} · ${plural(st.numberOfGrabs, "grab")} · ${st.numberOfRssQueries} RSS" + if (fails > 0) " · $fails failed" else "",
                                supportingColor = if (fails > 0) MaterialTheme.colorScheme.error else Color.Unspecified,
                                shape = segmentShape(i, rows.size),
                                trailing = { Text("${st.averageResponseTime.toInt()} ms", style = MaterialTheme.typography.rowMeta, maxLines = 1) },
                                below = { TransferProgress(st.numberOfQueries.toFloat() / max, active = false, modifier = Modifier.padding(top = Spacing.s)) },
                            )
                        }
                    }
                }
            }
        }
    }
}
