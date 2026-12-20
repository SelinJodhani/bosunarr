package app.bosunarr.feature.activity

import androidx.compose.runtime.Immutable
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.qbit.TorrentGroup
import app.bosunarr.feature.activity.queue.QueueEntry
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.feature.activity.queue.queueStateLabel
import app.bosunarr.feature.usenet.NzbItem
import app.bosunarr.feature.usenet.NzbState
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.eta
import app.bosunarr.ui.common.speed

/*
 * Activity's one merged list: every arr queue record and every download-client item, deduplicated (an arr record
 * whose downloadId is a client's torrent hash or Usenet job id becomes one row), sorted into sections.
 * Pure: unit-tested (DownloadsTest).
 */

const val ACTIVITY_EMPTY_TITLE = "Nothing downloading"
const val ACTIVITY_EMPTY_HINT = "New downloads from Sonarr, Radarr and your download apps show up here."

/** Which client (if any) backs a row: what its detail sheet and batch actions talk to. */
enum class DownloadKind { Torrent, Usenet, Arr }

/**
 * One row of the merged list: a torrent or a Usenet job with the arr records that point at it, or (when the arr's
 * client isn't configured here) arr records alone. [arr] has several entries when a season pack covers many
 * episodes or more than one arr grabbed the same release.
 */
@Immutable
data class DownloadItem(
    val torrent: Torrent? = null,
    val nzb: NzbItem? = null,
    val arr: List<QueueEntry> = emptyList(),
) {
    val kind: DownloadKind get() = when {
        torrent != null -> DownloadKind.Torrent
        nzb != null -> DownloadKind.Usenet
        else -> DownloadKind.Arr
    }

    /** Unique across the list and stable across polls. */
    val key: String = when {
        torrent != null -> "t:${torrent.key}"
        nzb != null -> "n:${nzb.key}"
        else -> arr.first().let { e -> e.downloadId?.takeIf { it.isNotBlank() }?.let { "a:dl:$it" } ?: "a:${e.key}" }
    }

    /** The arr record that needs attention, if any. */
    val arrProblem: QueueEntry? get() = arr.firstOrNull { it.health != QueueHealth.Ok || it.state in ARR_FAILED }
}

private val ARR_FAILED = setOf("failed", "failedPending", "downloadClientUnavailable")
private val ARR_IMPORTING = setOf("importPending", "importing")

private fun norm(id: String?): String? = id?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

/** Of several clients holding the same id, the one the arr names ([QueueEntry.client]), else the first. */
private fun <T> pick(candidates: List<T>?, client: String?, name: (T) -> String): T? {
    if (candidates.isNullOrEmpty()) return null
    if (candidates.size == 1 || client == null) return candidates.first()
    return candidates.firstOrNull { name(it).equals(client, ignoreCase = true) } ?: candidates.first()
}

/**
 * Merge the arr queues with the client lists. An arr record matches a torrent when its downloadId is the torrent's
 * hash (any case) and a Usenet job when it is the job's id (SABnzbd nzo_id, NZBGet NZBID or the arr's "drone"
 * parameter); the record's protocol, when known, restricts which kind it can match. Unmatched arr records sharing a
 * downloadId (one season pack, two arrs) fold into one arr-only row. Client items keep their input order, then the
 * arr-only rows follow.
 */
fun mergeDownloads(torrents: List<Torrent>, nzbs: List<NzbItem>, arr: List<QueueEntry>): List<DownloadItem> {
    val byHash = torrents.groupBy { it.hash.lowercase() }
    val byNzb = HashMap<String, MutableList<NzbItem>>()
    nzbs.forEach { n -> (listOf(n.id) + n.altIds).mapNotNull(::norm).distinct().forEach { byNzb.getOrPut(it) { mutableListOf() } += n } }

    val matched = HashMap<String, MutableList<QueueEntry>>()
    val orphans = mutableListOf<QueueEntry>()
    for (e in arr) {
        val id = norm(e.downloadId)
        if (id == null) { orphans += e; continue }
        val protocol = e.protocol?.lowercase()
        val t = if (protocol != "usenet") pick(byHash[id], e.client) { it.serviceName } else null
        val n = if (t == null && protocol != "torrent") pick(byNzb[id], e.client) { it.serviceName } else null
        val key = t?.key?.let { "t:$it" } ?: n?.key?.let { "n:$it" }
        if (key == null) orphans += e else matched.getOrPut(key) { mutableListOf() } += e
    }

    fun sorted(l: List<QueueEntry>?) = l.orEmpty().sortedWith(compareBy({ it.serviceId }, { it.queueId }))
    val out = ArrayList<DownloadItem>(torrents.size + nzbs.size + orphans.size)
    torrents.forEach { t -> out += DownloadItem(torrent = t, arr = sorted(matched["t:${t.key}"])) }
    nzbs.forEach { n -> out += DownloadItem(nzb = n, arr = sorted(matched["n:${n.key}"])) }
    // Arr-only: one row per downloadId (several records can share it), one per record without one.
    val groups = LinkedHashMap<String, MutableList<QueueEntry>>()
    orphans.forEach { e -> groups.getOrPut(norm(e.downloadId)?.let { "dl:$it" } ?: "q:${e.key}") { mutableListOf() } += e }
    groups.values.forEach { out += DownloadItem(arr = sorted(it)) }
    return out
}

/** The mockup's groups, top to bottom. Seeding and Done are collapsed to their first few rows. */
enum class DownloadSection(val label: String, val collapsible: Boolean) {
    Attention("Needs attention", false),
    Downloading("Downloading", false),
    Seeding("Seeding", true),
    Done("Done", true),
}

/**
 * Where a row goes. Problems first (arr import errors and warnings, errored / stalled / missing-files torrents, Usenet
 * jobs the client flags, anything Cleanuparr has struck — [struck] holds lowercase hashes/ids). A finished torrent
 * the arr is still importing stays in Downloading; otherwise finished torrents seed or are done.
 */
fun downloadSection(d: DownloadItem, struck: Set<String> = emptySet()): DownloadSection {
    if (d.arrProblem != null) return DownloadSection.Attention
    if (struck.isNotEmpty()) {
        val ids = listOfNotNull(d.torrent?.hash?.lowercase()) + d.arr.mapNotNull { norm(it.downloadId) }
        if (ids.any { it in struck }) return DownloadSection.Attention
    }
    d.torrent?.let { t ->
        if (t.group == TorrentGroup.Errored || t.group == TorrentGroup.Stalled) return DownloadSection.Attention
        if (!t.isDone || d.arr.any { it.state in ARR_IMPORTING }) return DownloadSection.Downloading
        return if (t.group == TorrentGroup.Completed || t.group == TorrentGroup.Paused) DownloadSection.Done else DownloadSection.Seeding
    }
    d.nzb?.let { n -> return if (n.labels.isNotEmpty()) DownloadSection.Attention else DownloadSection.Downloading }
    return DownloadSection.Downloading
}

/** Moving now, then waiting, then paused; within each, by title. Keeps rows from jumping between polls. */
private fun rank(d: DownloadItem): Int {
    val t = d.torrent
    val n = d.nzb
    return when {
        t != null -> when {
            isDownloadingNow(t) -> 0
            t.isStopped -> 2
            else -> 1
        }
        n != null -> when (n.state) {
            NzbState.Downloading, NzbState.Processing -> 0
            NzbState.Paused -> 2
            else -> 1
        }
        else -> when (d.arr.first().state) {
            "downloading", "importing", "importPending" -> 0
            "paused" -> 2
            else -> 1
        }
    }
}

private val TITLE_ORDER = compareBy<DownloadItem, String>(String.CASE_INSENSITIVE_ORDER) { downloadTitle(it) }.thenBy { it.key }

/** Rows by section (empty sections left out), each in a stable order. */
fun downloadSections(items: List<DownloadItem>, struck: Set<String> = emptySet()): List<Pair<DownloadSection, List<DownloadItem>>> {
    val by = items.groupBy { downloadSection(it, struck) }
    return DownloadSection.entries.mapNotNull { s ->
        val rows = by[s].orEmpty()
        if (rows.isEmpty()) return@mapNotNull null
        val order: Comparator<DownloadItem> = when (s) {
            // Most recently finished first.
            DownloadSection.Seeding, DownloadSection.Done -> compareByDescending<DownloadItem> { it.torrent?.completedOn ?: 0L }.then(TITLE_ORDER)
            else -> compareBy<DownloadItem> { rank(it) }.then(TITLE_ORDER)
        }
        s to rows.sortedWith(order)
    }
}

const val COLLAPSED_ROWS = 5

/** The rows a collapsible section shows: the first [COLLAPSED_ROWS] unless the user asked for all. */
fun <T> collapsedRows(section: DownloadSection, rows: List<T>, showAll: Boolean): List<T> =
    if (!section.collapsible || showAll || rows.size <= COLLAPSED_ROWS) rows else rows.take(COLLAPSED_ROWS)

/** The optional chip filter over the list. */
enum class DownloadFilter(val label: String, val sections: Set<DownloadSection>) {
    All("All", DownloadSection.entries.toSet()),
    Downloading("Downloading", setOf(DownloadSection.Downloading)),
    Seeding("Seeding", setOf(DownloadSection.Seeding)),
    Problems("Problems", setOf(DownloadSection.Attention)),
}

/* ------------------------------------------------------------------ text */

/** "Sherlock Holmes · S01E21" for an episode; the plain title otherwise. */
fun arrRowTitle(e: QueueEntry): String {
    val ep = e.subtitle?.substringBefore(" · ")?.takeIf { e.isEpisode && it.isNotBlank() }
    return if (ep != null) "${e.title} · $ep" else e.title
}

private val SEASON = Regex("^S(\\d+)E\\d+")

/**
 * The row title: the arr's ("Show · S01E02", the movie, "Artist – Album") when an arr knows the download, else the
 * client's name for it. A season pack (several episodes of one show) reads "Show · S01 · 8 episodes".
 */
fun downloadTitle(d: DownloadItem): String {
    val e = d.arr.firstOrNull() ?: return d.torrent?.name ?: d.nzb?.name ?: ""
    if (e.isEpisode) {
        val eps = d.arr.filter { it.isEpisode && it.serviceId == e.serviceId && it.title == e.title }
        if (eps.size > 1) {
            val seasons = eps.mapNotNull { x -> x.subtitle?.let { SEASON.find(it)?.groupValues?.get(1) } }.distinct()
            val season = seasons.singleOrNull()?.takeIf { seasons.size == 1 && eps.size == eps.count { it.subtitle != null } }
            return listOfNotNull(e.title, season?.let { "S$it" }, "${eps.size} episodes").joinToString(" · ")
        }
    }
    return arrRowTitle(e)
}

/** "1.2 of 4 GB" while downloading, the size once done. */
private fun nzbSizeText(n: NzbItem): String =
    if (n.left <= 0 || n.state == NzbState.Processing) bytes(n.size) else "${bytes((n.size - n.left).coerceAtLeast(0))} of ${bytes(n.size)}"

/** One status line for an arr record on its own ("1.4 of 2.1 GB · 2m left", the problem, or the state). */
fun arrStatus(e: QueueEntry): String = when {
    e.health != QueueHealth.Ok || e.state in ARR_FAILED -> meta(e.stateLabel.takeIf { e.messages.isEmpty() }, e.messages.firstOrNull())
    e.state == "downloading" && e.size > 0 -> meta(
        "${bytes(e.size - e.sizeLeft)} of ${bytes(e.size)}",
        e.timeLeft?.takeIf { e.sizeLeft > 0 }?.let { "$it left" },
    )
    else -> meta(e.stateLabel, bytes(e.size).takeIf { e.size > 0 })
}

/**
 * The row's one status line. The arr's problem wins; then the client's live numbers ("Paused · 1.2 of 4 GB",
 * "1.2 of 4 GB · 5m left · ↓ 3.1 MB/s", "Seeding · 4 GB · Ratio 1.20 · ↑ 1 MB/s"); "Importing" while the arr
 * imports a finished download. [showClient] appends the client's name (several clients configured).
 */
fun downloadStatus(d: DownloadItem, showClient: Boolean = false): String {
    d.arrProblem?.let { return arrStatus(it) }
    val importing = d.arr.firstOrNull { it.state in ARR_IMPORTING }
    val t = d.torrent
    val n = d.nzb
    return when {
        t != null -> {
            val down = !t.isDone || t.dlspeed > 0
            meta(
                if (importing != null && t.isDone) queueStateLabel(importing.state) else t.stateLabel.takeIf { t.group != TorrentGroup.Downloading },
                torrentSizeText(t),
                torrentEtaText(t) ?: if (t.isDone || t.uploaded > 0) "Ratio ${ratio(t.ratio)}" else null,
                if (t.isActive) (if (down) "↓ " else "↑ ") + speed(if (down) t.dlspeed else t.upspeed) else null,
                t.serviceName.takeIf { showClient },
            )
        }
        n != null -> meta(
            n.stateLabel.takeIf { n.state != NzbState.Downloading },
            n.labels.take(3).joinToString(", ") { l -> l.lowercase().replaceFirstChar { it.uppercase() } }.takeIf { it.isNotEmpty() },
            nzbSizeText(n),
            n.eta?.takeIf { n.state == NzbState.Downloading || n.state == NzbState.Queued }?.let { "${eta(it)} left" },
            n.serviceName.takeIf { showClient },
        )
        // Not in a client configured here: the arr's numbers, and which client it's in.
        else -> d.arr.first().let { e -> meta(arrStatus(e), e.client) }
    }
}

/** 0..1, from the client when there is one. */
fun downloadProgress(d: DownloadItem): Float {
    val t = d.torrent
    val n = d.nzb
    val p = when {
        t != null -> t.progress.toFloat()
        n != null -> n.progress
        else -> d.arr.first().progress
    }
    return p.coerceIn(0f, 1f)
}

/** Data is moving towards completion right now. */
fun isTransferring(d: DownloadItem): Boolean {
    val t = d.torrent
    val n = d.nzb
    return when {
        t != null -> isDownloadingNow(t)
        n != null -> n.state == NzbState.Downloading
        else -> d.arr.first().state == "downloading" && d.arrProblem == null
    }
}

/* ------------------------------------------------------------------ multi-select */

/** What the floating toolbar can do with a (possibly mixed) selection. Actions go to each row's own client. */
@Immutable
data class SelectionActions(
    val pauseTorrents: List<Torrent>,
    val resumeTorrents: List<Torrent>,
    val pauseNzbs: List<NzbItem>,
    val resumeNzbs: List<NzbItem>,
    /** Delete needs one confirmation per kind, so it's only offered when every row is of one kind (null: mixed). */
    val deleteKind: DownloadKind?,
    /** Recheck / reannounce: every row is a torrent. */
    val torrentsOnly: Boolean,
    /** Set category: every row is on the same client. */
    val oneClient: Boolean,
) {
    val canPause: Boolean get() = pauseTorrents.isNotEmpty() || pauseNzbs.isNotEmpty()
    val canResume: Boolean get() = resumeTorrents.isNotEmpty() || resumeNzbs.isNotEmpty()
}

fun selectionActions(selected: List<DownloadItem>): SelectionActions {
    val torrents = selected.mapNotNull { it.torrent }
    val nzbs = selected.mapNotNull { it.nzb }
    val kinds = selected.map { it.kind }.distinct()
    val clients = selected.map { it.torrent?.serviceId ?: it.nzb?.serviceId }.distinct()
    return SelectionActions(
        pauseTorrents = torrents.filter { !it.isStopped },
        resumeTorrents = torrents.filter { it.isStopped || it.group == TorrentGroup.Errored },
        pauseNzbs = nzbs.filter { it.state != NzbState.Paused && it.state != NzbState.Processing },
        resumeNzbs = nzbs.filter { it.state == NzbState.Paused },
        deleteKind = kinds.singleOrNull(),
        torrentsOnly = selected.isNotEmpty() && kinds == listOf(DownloadKind.Torrent),
        oneClient = selected.isNotEmpty() && clients.size == 1 && clients[0] != null,
    )
}

/** "a", "a and b", "a, b and c". */
internal fun joinAnd(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

/** The speed / active tiles mean nothing when no data is moving and nothing is active. */
fun showActivityStats(active: Int, down: Long, up: Long): Boolean = active > 0 || down > 0 || up > 0
