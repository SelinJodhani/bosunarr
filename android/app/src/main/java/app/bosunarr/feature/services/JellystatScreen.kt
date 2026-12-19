package app.bosunarr.feature.services

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import app.bosunarr.ui.design.AppFilterChip
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.rowMeta
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.ui.common.plural
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.net.AppJson
import app.bosunarr.net.ServiceException
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.FilterChipRow
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.TransferProgress
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Jellystat backend (auth header x-api-token, added by the client). Postgres bigint/numeric columns arrive as
 * strings, so every number goes through [n].
 *   GET  /stats/getViewsOverTime?days=  {stats: [{Key: "Nov 07, 2026", <library>: {count, duration (min)}}]}
 *   GET  /api/getLibraries               [{Name, CollectionType}]
 *   GET  /stats/getAllUserActivity       [{UserName, LastActivityDate}]
 *   POST /stats/getMostViewedByType      {days, type: Movie|Series} → [{Name, Plays, total_playback_duration (s)}]
 *   POST /stats/getMostActiveUsers       {days} → [{Name, Plays, total_playback_duration}]
 *   GET  /api/getHistory?page=&size=     {results: [...], pages}
 *   GET  /proxy/getSessions              Jellyfin sessions (served without auth upstream: checked via getLibraries)
 */

private fun JsonElement?.n(): Double = (this as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
private fun JsonElement?.s(): String = (this as? JsonPrimitive)?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.content.orEmpty()
private fun JsonObject.sOrNull(k: String): String? = this[k].s().ifBlank { null }

private fun rows(s: ServiceConfig, v: JsonElement?): List<JsonObject> =
    (v as? JsonArray)?.mapNotNull { it as? JsonObject } ?: throw ServiceException("${s.name} sent an unexpected response")

private suspend fun getJson(s: ServiceConfig, path: String): JsonElement = app.client.json(s, path)

private suspend fun postJson(s: ServiceConfig, path: String, body: JsonObject): JsonElement {
    val text = app.client.send(s, path, "POST", body)
    if (text.trimStart().startsWith("<")) throw ServiceException("${s.name} answered with a web page instead of its API — check the address")
    return runCatching { AppJson.parseToJsonElement(text) }.getOrElse { throw ServiceException("${s.name} gave an unexpected answer") }
}

/* ================================================================ overview */

private data class Period(val days: Int, val plays: Int, val minutes: Double, val activeUsers: Int)

private data class Day(val date: LocalDate, val plays: Int)

private data class JsOverview(val periods: Map<Int, Period>, val daily: List<Day>)

private val PERIODS = listOf(7, 30, 90)
private val KEY_FORMAT = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)

/** Jellystat keys days as en-US "Nov 07, 2026"; accept ISO dates too. */
private fun keyToDate(key: String): LocalDate? =
    runCatching { LocalDate.parse(key.trim(), KEY_FORMAT) }.getOrNull()
        ?: runCatching { LocalDate.parse(key.trim().take(10)) }.getOrNull()

private suspend fun loadJsOverview(s: ServiceConfig): JsOverview = coroutineScope {
    val views = async { getJson(s, "/stats/getViewsOverTime?days=90") }
    val users = async { rows(s, getJson(s, "/stats/getAllUserActivity")) }
    val stats = rows(s, (views.await() as? JsonObject)?.get("stats") ?: throw ServiceException("${s.name} sent an unexpected response"))
    val byDate = sortedMapOf<LocalDate, Pair<Int, Double>>()
    for (r in stats) {
        val date = keyToDate(r["Key"].s()) ?: continue
        var plays = 0
        var minutes = 0.0
        for ((lib, v) in r) {
            if (lib == "Key" || v !is JsonObject) continue
            plays += v["count"].n().toInt()
            minutes += v["duration"].n()
        }
        val prev = byDate[date] ?: (0 to 0.0)
        byDate[date] = (prev.first + plays) to (prev.second + minutes)
    }
    val all = byDate.entries.toList()
    val activity = users.await()
    val zone = ZoneId.systemDefault()
    val periods = PERIODS.associateWith { days ->
        // Both numbers cover the same span: the last `days` calendar days, today included.
        val slice = all.takeLast(days)
        val since = (slice.firstOrNull()?.key ?: LocalDate.now(zone)).atStartOfDay(zone).toInstant()
        Period(
            days = days,
            plays = slice.sumOf { it.value.first },
            minutes = slice.sumOf { it.value.second },
            activeUsers = activity.count { u -> parseInstant(u["LastActivityDate"].s())?.let { it >= since } == true },
        )
    }
    JsOverview(periods, all.map { Day(it.key, it.value.first) })
}

/* ================================================================ top lists */

private data class TopItem(val name: String, val plays: Int, val seconds: Double?)

private data class JsTop(val movies: List<TopItem>, val shows: List<TopItem>, val users: List<TopItem>)

private fun top(list: List<JsonObject>): List<TopItem> =
    list.map { TopItem(it["Name"].s().ifBlank { "Unknown" }, it["Plays"].n().toInt(), it["total_playback_duration"]?.n()) }.take(5)

private suspend fun loadTop(s: ServiceConfig, days: Int): JsTop = coroutineScope {
    val movies = async { rows(s, postJson(s, "/stats/getMostViewedByType", buildJsonObject { put("days", days); put("type", "Movie") })) }
    val shows = async { rows(s, postJson(s, "/stats/getMostViewedByType", buildJsonObject { put("days", days); put("type", "Series") })) }
    val users = async { rows(s, postJson(s, "/stats/getMostActiveUsers", buildJsonObject { put("days", days) })) }
    JsTop(top(movies.await()), top(shows.await()), top(users.await()))
}

/* ================================================================ history + now playing */

private data class Watched(val key: String, val user: String, val title: String, val subtitle: String?, val device: String, val seconds: Double, val at: Instant?)

private fun pad2(v: JsonElement?) = "%02d".format(v.n().toInt())

private suspend fun loadRecent(s: ServiceConfig): List<Watched> {
    val res = getJson(s, "/api/getHistory?page=1&size=25") as? JsonObject ?: throw ServiceException("${s.name} sent an unexpected response")
    return rows(s, res["results"] ?: JsonArray(emptyList())).mapIndexed { i, r ->
        val ep = r.sOrNull("SeriesName") != null
        Watched(
            key = "${r["Id"].s()}:${r["NowPlayingItemId"].s()}:${r["EpisodeId"].s()}:${r["UserId"].s()}:$i",
            user = r.sOrNull("UserName") ?: "Unknown",
            title = (if (ep) r.sOrNull("SeriesName") else r.sOrNull("NowPlayingItemName")) ?: "Unknown",
            subtitle = if (ep) "S${pad2(r["SeasonNumber"])}E${pad2(r["EpisodeNumber"])} · ${r["NowPlayingItemName"].s()}" else null,
            device = listOfNotNull(r.sOrNull("Client"), r.sOrNull("DeviceName")).joinToString(" · "),
            seconds = r["PlaybackDuration"].n(),
            at = parseInstant(r.sOrNull("ActivityDateInserted")),
        )
    }
}

internal data class JsSession(
    val key: String,
    val user: String,
    val title: String,
    val subtitle: String?,
    val device: String,
    val progress: Float,
    val paused: Boolean,
    /** Jellyfin's PlayState.PlayMethod ("DirectPlay", "DirectStream", "Transcode"), when sent. */
    val method: String? = null,
)

/** Jellyfin's playing sessions through Jellystat (also Home's fallback when no Jellyfin/Emby is configured). */
internal suspend fun loadJsSessions(s: ServiceConfig): List<JsSession> = coroutineScope {
    // /proxy/getSessions works without auth upstream: prove the key first so a wrong key doesn't look fine.
    val check = async { getJson(s, "/api/getLibraries") }
    val raw = async { getJson(s, "/proxy/getSessions") }
    check.await()
    rows(s, raw.await()).mapNotNull { x ->
        val item = x["NowPlayingItem"] as? JsonObject ?: return@mapNotNull null
        val ps = x["PlayState"] as? JsonObject ?: JsonObject(emptyMap())
        val ep = item["Type"].s() == "Episode"
        val runtime = item["RunTimeTicks"].n()
        JsSession(
            key = x["Id"].s().ifBlank { "${x["UserName"].s()}:${item["Id"].s()}" },
            user = x.sOrNull("UserName") ?: "Someone",
            title = (if (ep) item.sOrNull("SeriesName") else item.sOrNull("Name")) ?: "Unknown",
            subtitle = if (ep) "S${pad2(item["ParentIndexNumber"])}E${pad2(item["IndexNumber"])} · ${item["Name"].s()}" else item.sOrNull("ProductionYear"),
            device = listOfNotNull(x.sOrNull("Client"), x.sOrNull("DeviceName")).joinToString(" · "),
            progress = if (runtime > 0) (ps["PositionTicks"].n() / runtime).toFloat().coerceIn(0f, 1f) else 0f,
            paused = ps["IsPaused"].s() == "true",
            method = ps.sOrNull("PlayMethod"),
        )
    }.distinctBy { it.key }
}

/** "3d 4h", "5h 12m", "42m" from seconds. */
private fun watchTime(seconds: Double): String {
    val m = (seconds / 60).toLong()
    return when {
        m >= 60 * 24 -> "${m / (60 * 24)}d ${m % (60 * 24) / 60}h"
        m >= 60 -> "${m / 60}h ${m % 60}m"
        else -> "${m}m"
    }
}

/* ================================================================ screen */

@Composable
fun JellystatServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    var days by rememberSaveable { mutableIntStateOf(30) }
    val overview = rememberHubLoader(hub, "svc:js:${s.id}", refreshMs = 5 * 60_000) { loadJsOverview(s) }
    val top = rememberHubLoader(hub, "svc:js:${s.id}:top:$days", refreshMs = 5 * 60_000) { loadTop(s, days) }
    val now = rememberHubLoader(hub, "svc:js:${s.id}:now", refreshMs = 10_000, staleMs = 10_000) { loadJsSessions(s) }
    val recent = rememberHubLoader(hub, "svc:js:${s.id}:recent", refreshMs = 60_000) { loadRecent(s) }

    ServiceFrame(s, nav) { p ->
        HubRefreshBox(hub, Modifier.padding(p)) {
            CardList {
                item("header") { ServiceHeader() }
                item("periods") {
                    FilterChipRow {
                        PERIODS.forEach { d -> AppFilterChip(selected = days == d, onClick = { days = d }, label = "$d days") }
                    }
                }
                item("stats") {
                    // A load error shows once, in the chart card below.
                    val o = overview.value
                    if (o == null) { if (overview.state.error == null) ServiceStatsSkeleton(3) }
                    else {
                        val period = o.periods[days]
                        ServiceStats {
                            StatTile("Plays", (period?.plays ?: 0).toString(), Modifier.weight(1f))
                            StatTile("Watch time", watchTime((period?.minutes ?: 0.0) * 60), Modifier.weight(1f))
                            StatTile("Active users", (period?.activeUsers ?: 0).toString(), Modifier.weight(1f))
                        }
                    }
                }
                item("chart") {
                    SectionCard("Plays per day", icon = Icons.Rounded.BarChart) {
                        CardLoad(overview, placeholder = { SkeletonBox(Modifier.fillMaxWidth().padding(horizontal = Spacing.l).height(72.dp)) }) { o ->
                            if (o.daily.isEmpty()) CardEmpty("No plays recorded yet")
                            else PlaysChart(o.daily.takeLast(days))
                        }
                    }
                }
                item("now") {
                    Column(Modifier.fillMaxWidth()) {
                        SectionHeader("Now playing")
                        CardLoad(now, placeholder = { SkeletonRows(1) }) { list ->
                            if (list.isEmpty()) CardEmpty("Nobody is watching right now")
                            SegmentedColumn {
                                list.forEachIndexed { i, x ->
                                    ServiceListRow(
                                        x.title,
                                        supporting = listOfNotNull(x.subtitle, listOf(x.user, x.device).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }).joinToString("\n").ifBlank { null },
                                        shape = segmentShape(i, list.size),
                                        leading = { RowIcon(Icons.Rounded.Tv) },
                                        trailing = if (x.paused) ({ StatusPill("Paused", StatusKind.Neutral) }) else null,
                                        below = { TransferProgress(x.progress, active = !x.paused, modifier = Modifier.padding(top = Spacing.s)) },
                                    )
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
                                        supporting = listOfNotNull(
                                            w.subtitle,
                                            listOf(w.user, w.device, if (w.seconds > 0) watchTime(w.seconds) else "").filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null },
                                        ).joinToString("\n").ifBlank { null },
                                        shape = segmentShape(i, list.size),
                                        leading = { RowIcon(Icons.Rounded.History) },
                                        trailing = if (w.at != null) ({ Text(relative(w.at), style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }) else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Plays per day: plain bars, today on the right. */
@Composable
private fun PlaysChart(days: List<Day>) {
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
private fun TopCard(title: String, icon: ImageVector, loader: Loader<JsTop>, pick: (JsTop) -> List<TopItem>) {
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
                                if (i == 0) Icon(Icons.Rounded.EmojiEvents, "Number 1", tint = warnColor())
                                else Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                    )
                }
            }
        }
    }
}
