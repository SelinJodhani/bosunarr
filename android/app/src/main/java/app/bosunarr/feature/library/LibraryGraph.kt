package app.bosunarr.feature.library

import app.bosunarr.ui.common.screen
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.music.AlbumScreen
import app.bosunarr.feature.music.ArtistScreen
import app.bosunarr.feature.music.MusicAddScreen
import app.bosunarr.nav.AlbumRoute
import app.bosunarr.nav.ArtistRoute
import app.bosunarr.nav.LibraryAddRoute
import app.bosunarr.nav.LibraryRoute
import app.bosunarr.nav.MovieRoute
import app.bosunarr.nav.ReleaseSearchRoute
import app.bosunarr.feature.library.release.ReleaseSearchScreen
import app.bosunarr.nav.SeriesRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.FullScreenScroll
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.back
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.LoadingState

/** Registers Library, SeriesRoute, MovieRoute, ArtistRoute, AlbumRoute and LibraryAddRoute ("music" → Lidarr). [tabFrame] wraps the tab root (adds the nav bar). */
fun NavGraphBuilder.libraryGraph(nav: NavController, tabFrame: @Composable (@Composable () -> Unit) -> Unit) {
    screen<LibraryRoute> { tabFrame { LibraryScreen(nav) } }
    screen<SeriesRoute> { entry ->
        val r = entry.toRoute<SeriesRoute>()
        WithArrService(nav, r.serviceId, setOf(ServiceType.Sonarr), "Series") { s -> SeriesScreen(nav, entry, s, r.id) }
    }
    screen<MovieRoute> { entry ->
        val r = entry.toRoute<MovieRoute>()
        WithArrService(nav, r.serviceId, setOf(ServiceType.Radarr, ServiceType.Whisparr), "Movie") { s -> MovieScreen(nav, entry, s, r.id) }
    }
    screen<ArtistRoute> { entry ->
        val r = entry.toRoute<ArtistRoute>()
        WithArrService(nav, r.serviceId, setOf(ServiceType.Lidarr), "Artist") { s -> ArtistScreen(nav, entry, s, r.id) }
    }
    screen<AlbumRoute> { entry ->
        val r = entry.toRoute<AlbumRoute>()
        WithArrService(nav, r.serviceId, setOf(ServiceType.Lidarr), "Album") { s -> AlbumScreen(nav, s, r.id) }
    }
    screen<LibraryAddRoute> { entry ->
        val r = entry.toRoute<LibraryAddRoute>()
        if (r.kind == "music") MusicAddScreen(nav, r.term) else LibraryAddScreen(nav, r)
    }
    screen<ReleaseSearchRoute> { entry ->
        val r = entry.toRoute<ReleaseSearchRoute>()
        val types = if (r.movieId > 0) setOf(ServiceType.Radarr, ServiceType.Whisparr) else setOf(ServiceType.Sonarr)
        WithArrService(nav, r.serviceId, types, "Interactive search") { s -> ReleaseSearchScreen(nav, s, r) }
    }
}

/** Resolve the route's service (waiting for the encrypted store on a cold start), or explain why it's gone. */
@Composable
private fun WithArrService(nav: NavController, id: String, types: Set<ServiceType>, title: String, content: @Composable (ServiceConfig) -> Unit) {
    val type = types.first()
    val loaded by app.state.collectAsState()
    val services by app.services.collectAsState()
    val s = services.firstOrNull { it.id == id && it.serviceType in types }
    when {
        s != null -> content(s)
        loaded == null -> AppScaffold(title, onBack = { nav.back() }) { p -> LoadingState(Modifier.padding(p)) }
        else -> AppScaffold(title, onBack = { nav.back() }) { p ->
            FullScreenScroll(Modifier.padding(p)) { m ->
                EmptyState(Icons.Rounded.Dns, "${type.label} not found", m, hint = "This ${type.label} service was removed from Bosunarr.", action = "Go back", onAction = { nav.back() }, scene = SeaScene.Compass)
            }
        }
    }
}
