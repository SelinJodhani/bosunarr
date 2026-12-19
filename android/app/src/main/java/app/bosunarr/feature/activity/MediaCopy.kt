package app.bosunarr.feature.activity

import app.bosunarr.data.ServiceType

/*
 * Wording for Activity's "Media" tab: the *arr apps' download queue (what Sonarr, Radarr, Lidarr… grabbed and are
 * waiting on or importing, across every download client), as opposed to the raw Torrents / Usenet client lists.
 * Pure: unit-tested.
 */

const val MEDIA_TAB = "Media"
const val MEDIA_EMPTY_TITLE = "Nothing in the queue"
const val MEDIA_EXPLAINER_GENERIC = "Shows, movies and music your *arr apps are fetching and importing"

/** What each arr fetches, in the order the explainer lists them. */
private val NOUNS = listOf(
    ServiceType.Sonarr to "shows",
    ServiceType.Radarr to "movies",
    ServiceType.Lidarr to "music",
    ServiceType.Whisparr to "videos",
)

/** "a", "a and b", "a, b and c". */
internal fun joinAnd(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

/**
 * One plain line under the tab: "Shows, movies and music Sonarr, Radarr and Lidarr are fetching and importing",
 * naming only the arrs that are configured; the generic line when none of them is known.
 */
fun mediaExplainer(types: Collection<ServiceType?>): String {
    val present = NOUNS.filter { (t, _) -> t in types }
    if (present.isEmpty()) return MEDIA_EXPLAINER_GENERIC
    val nouns = joinAnd(present.map { it.second }).replaceFirstChar { it.uppercase() }
    val names = joinAnd(present.map { it.first.label })
    val verb = if (present.size == 1) "is" else "are"
    return "$nouns $names $verb fetching and importing"
}

/** The three stat tiles over the pager mean nothing on an empty Media tab: hide them there. */
fun showActivityStats(page: Int, mediaEmpty: Boolean): Boolean = !(page == 0 && mediaEmpty)
