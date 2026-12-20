package app.bosunarr.feature.dashboard

/*
 * Home's live cards ("Streaming now", "Downloading"): pure wording and visibility rules, unit-tested.
 * Loaders live in DashboardData.kt; the cards in DashboardScreen.kt.
 */

/** How a stream reaches its player, worded for the meta line. */
enum class StreamMethod(val label: String) { DirectPlay("Direct play"), DirectStream("Direct stream"), Transcode("Transcoding") }

/** One row of the "Streaming now" card, already worded. */
data class StreamItem(
    val key: String,
    /** The service whose screen a tap opens (the media server, or Tautulli/Jellystat as a fallback). */
    val serviceId: String,
    val title: String,
    val meta: String,
    /** 0..1 playback position; null when the runtime is unknown. */
    val progress: Float?,
    val paused: Boolean,
    /** Poster path on [serviceId]'s server, or null. */
    val poster: String?,
    val music: Boolean = false,
)

private val EPISODE_CODE = Regex("^S\\d{1,3}E\\d{1,4}")

/**
 * "Show · S01E02" for an episode (the code taken from a "S01E02 · Episode title" subtitle), the plain title
 * otherwise (a movie's year or a track's album line is not part of the title).
 */
fun streamTitle(title: String, subtitle: String?): String {
    val code = subtitle?.trim()?.let { EPISODE_CODE.find(it)?.value }
    return if (code != null) "$title · $code" else title
}

/**
 * The device part of a "Client · Device" (Jellyfin) or "Product · Player" (Plex, Tautulli) label: the device name
 * when there is one, else the client. Blank parts are skipped.
 */
fun streamDevice(label: String?): String? =
    label?.split(" · ")?.map { it.trim() }?.lastOrNull { it.isNotEmpty() }

/** "Maya · Living Room TV · Direct play"; "Paused" leads when the stream is paused. */
fun streamMeta(user: String?, device: String?, method: StreamMethod?, paused: Boolean = false): String =
    listOfNotNull(
        if (paused) "Paused" else null,
        user?.trim()?.takeIf { it.isNotEmpty() },
        device?.trim()?.takeIf { it.isNotEmpty() },
        method?.label,
    ).joinToString(" · ")

/** Playback position as 0..1, or null when the runtime is unknown. */
fun streamProgress(positionSec: Double, runtimeSec: Double): Float? =
    if (runtimeSec <= 0) null else (positionSec / runtimeSec).toFloat().coerceIn(0f, 1f)

/**
 * "Transcode", "Direct stream", "Direct play" as the session screens label them (also Jellyfin's "DirectPlay"
 * spelling); null for anything unknown, so the meta line never claims a method it wasn't told.
 */
fun streamMethodOf(label: String?): StreamMethod? = when (label?.lowercase()?.replace(" ", "")) {
    "transcode", "transcoding" -> StreamMethod.Transcode
    "directstream", "copy" -> StreamMethod.DirectStream
    "directplay" -> StreamMethod.DirectPlay
    else -> null
}

/** Playing streams first, then paused ones; each group by title. */
fun sortStreams(list: List<StreamItem>): List<StreamItem> =
    list.distinctBy { it.key }.sortedWith(compareBy({ it.paused }, { it.title.lowercase() }))

/* ---------------------------------------------------------------- downloading */

/**
 * qBittorrent state names (Transmission and Deluge are mapped onto them) that mean "fetching data or waiting its turn
 * to". Stalled, checking, stopped and seeding torrents don't count: Home only shows downloads that are moving or
 * about to.
 */
private val WANTS_DATA = setOf("downloading", "forcedDL", "metaDL", "forcedMetaDL", "queuedDL", "allocating")

/** A torrent that is downloading right now or queued to download. Seeding-only never counts. */
fun torrentDownloading(state: String, progress: Double, dlspeed: Long): Boolean =
    state in WANTS_DATA || (progress < 1.0 && dlspeed > 0)

/**
 * Whether Home shows the "Downloading" card: when download clients are configured, only if one of them is
 * downloading or has something queued to download; with only arrs (no client Bosunarr can see), when an arr queue
 * entry is downloading. Unknown (still loading) → hidden.
 */
fun showDownloadingCard(hasClients: Boolean, clientDownloading: Int?, arrDownloading: Int?): Boolean =
    if (hasClients) (clientDownloading ?: 0) > 0 else (arrDownloading ?: 0) > 0
