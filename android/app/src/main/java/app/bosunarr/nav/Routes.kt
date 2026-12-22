package app.bosunarr.nav

import kotlinx.serialization.Serializable

// Top-level tabs (bottom bar).
@Serializable object DashboardRoute
@Serializable object LibraryRoute
@Serializable object DiscoverRoute
@Serializable object CalendarRoute
@Serializable object ActivityRoute

// Library (Sonarr/Radarr). serviceId = ServiceConfig.id, id = the arr's own series/movie id.
@Serializable data class SeriesRoute(val serviceId: String, val id: Int)
@Serializable data class MovieRoute(val serviceId: String, val id: Int)
/** Add a new series/movie found by search ("movie" or "series"); term pre-fills the search. */
@Serializable data class LibraryAddRoute(val kind: String, val term: String = "")
/**
 * Interactive (manual) release search on an arr. Radarr/Whisparr: [movieId]. Sonarr: [episodeId], or [seriesId] +
 * [seasonNumber] for a season (packs). [title]/[subtitle] label the screen ("Show" / "S01E05").
 */
@Serializable data class ReleaseSearchRoute(
    val serviceId: String,
    val title: String,
    val subtitle: String? = null,
    val movieId: Int = 0,
    val seriesId: Int = 0,
    val episodeId: Int = 0,
    val seasonNumber: Int = -1,
)

// Discover (Seerr). mediaType = "movie" | "tv".
@Serializable data class MediaRoute(val mediaType: String, val tmdbId: Int)
@Serializable object RequestsRoute
/** One Discover rail as a full, endless poster grid ("See all"). [id] = Seerr.Section.id. */
@Serializable data class DiscoverSectionRoute(val id: String)

// Settings
@Serializable object SettingsRoute
/** Edit a service (id) or add a new one of `type`. */
@Serializable data class ServiceEditRoute(val id: String? = null, val type: String? = null)

/** A service's own screen (dispatches by type: arr, prowlarr, bazarr, qbittorrent, jellyfin, jellystat, wizarr). */
@Serializable data class ServiceRoute(val id: String)

/** First-run setup: welcome → pick services → connect each → done. */
@Serializable object OnboardingRoute

// Music (Lidarr). serviceId = ServiceConfig.id, id = Lidarr's own artist/album id. Adding uses LibraryAddRoute("music").
@Serializable data class ArtistRoute(val serviceId: String, val id: Int)
@Serializable data class AlbumRoute(val serviceId: String, val id: Int)
