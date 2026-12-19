package app.bosunarr.ui.design

import app.bosunarr.data.ServiceType

/*
 * People (Wizarr users, Seerr requesters, media-server users): the pure parts of [PersonAvatar] and of matching
 * a person across services. Unit-tested.
 */

/** How many container colours monogram avatars rotate through (primary, secondary, tertiary). */
const val AVATAR_SLOTS = 3

/** The avatar letter: the name's first letter or digit, upper-cased; "?" when there's none. */
fun monogram(name: String?): String {
    val c = name?.trim()?.firstOrNull { it.isLetterOrDigit() } ?: return "?"
    return c.uppercaseChar().toString()
}

/**
 * Which container colour a name gets: the same name always lands on the same slot (case and surrounding spaces
 * don't matter), on every device and run, so a person keeps their colour everywhere in the app.
 */
fun avatarSlot(name: String?, slots: Int = AVATAR_SLOTS): Int {
    if (slots <= 1) return 0
    var h = 0
    name?.trim()?.lowercase()?.forEach { h = (h * 31 + it.code) and 0x7fffffff }
    return h % slots
}

/** The candidate whose name equals [name], ignoring case and surrounding spaces; null when none or [name] is blank. */
fun <T> matchByName(name: String?, candidates: List<T>, nameOf: (T) -> String?): T? {
    val key = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return candidates.firstOrNull { nameOf(it)?.trim()?.equals(key, ignoreCase = true) == true }
}

/** Wizarr's `server_type` ("jellyfin", "plex", "audiobookshelf") as people write it, else the server's own name. */
fun mediaServerLabel(serverType: String?, serverName: String?): String? {
    val t = serverType?.trim()?.takeIf { it.isNotEmpty() }
    return t?.let { ServiceType.of(it.lowercase())?.label ?: it.replaceFirstChar { c -> c.uppercase() } }
        ?: serverName?.trim()?.takeIf { it.isNotEmpty() }
}
