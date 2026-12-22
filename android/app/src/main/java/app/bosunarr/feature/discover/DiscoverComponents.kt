package app.bosunarr.feature.discover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.nav.MediaRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.HeaderStyle
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterCard
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.SectionLink
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.screenMargin

/**
 * Runs [onWrite] when a Seerr write happened since this screen last looked — including writes made on another
 * screen while this one was in the back stack (the last seen version is saved with the screen).
 */
@Composable
fun OnSeerrWrite(onWrite: () -> Unit) {
    var seen by rememberSaveable { mutableIntStateOf(seerrWrites.value) }
    val latest by rememberUpdatedState(onWrite)
    LaunchedEffect(Unit) {
        seerrWrites.collect { v ->
            if (v != seen) {
                seen = v
                latest()
            }
        }
    }
}

/** null while the store is still being read; otherwise the configured Seerr instances. */
@Composable
fun rememberSeerrServices(): List<ServiceConfig>? {
    val state by app.state.collectAsState()
    val services by app.services.collectAsState()
    if (state == null) return null
    return services.filter { it.serviceType == ServiceType.Jellyseerr || it.serviceType == ServiceType.Overseerr }
}

/** The Seerr instance in use: the one the user picked, else the first. */
@Composable
fun currentSeerr(list: List<ServiceConfig>): ServiceConfig? {
    val picked by selectedSeerr.collectAsState()
    return list.firstOrNull { it.id == picked } ?: list.firstOrNull()
}

@Composable
fun NoSeerr(nav: NavController, modifier: Modifier = Modifier) {
    EmptyState(
        Icons.Rounded.Explore, "No request service yet", modifier,
        hint = "Add Seerr in Settings to discover and request movies and series.",
        action = "Open Settings", onAction = { nav.navigate(SettingsRoute) },
        scene = SeaScene.Harbor,
    )
}

/** Top-bar picker shown only when several Seerr instances are configured. */
@Composable
fun SeerrPicker(list: List<ServiceConfig>, current: ServiceConfig) {
    if (list.size < 2) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.Storage, "Choose request service") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            list.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { if (s.id == current.id) Icon(Icons.Rounded.Check, null) else Spacer(Modifier.width(24.dp)) },
                    onClick = { selectedSeerr.value = s.id; open = false },
                )
            }
        }
    }
}

@Composable
fun toneColors(tone: Tone): Triple<Color, Color, Color?> {
    val c = MaterialTheme.colorScheme
    return when (tone) {
        Tone.Ok -> Triple(c.primary, c.onPrimary, null)
        Tone.Partial -> Triple(c.secondaryContainer, c.onSecondaryContainer, null)
        Tone.Progress -> Triple(c.tertiaryContainer, c.onTertiaryContainer, null)
        Tone.Wait -> Triple(c.surfaceContainerHighest, c.onSurface, c.outline)
        Tone.Bad -> Triple(c.errorContainer, c.onErrorContainer, null)
    }
}

/** Pill-shaped availability / request status label in the tone's colours. */
@Composable
fun StatusBadge(text: String, tone: Tone, modifier: Modifier = Modifier, large: Boolean = false) {
    val (bg, fg, border) = toneColors(tone)
    Surface(
        color = bg, contentColor = fg, shape = AppShapes.pill, modifier = modifier,
        border = border?.let { BorderStroke(1.dp, it.copy(alpha = 0.6f)) },
    ) {
        Text(
            text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = if (large) Spacing.m else Spacing.s, vertical = if (large) Spacing.xs + 1.dp else Spacing.xxs + 1.dp),
        )
    }
}

/** Poster badge content for [PosterCard] (typed as its badge slot, so it is a composable BoxScope lambda). */
private fun posterBadgeContent(text: String, tone: Tone): @Composable BoxScope.() -> Unit = { StatusBadge(text, tone) }

/** Google-TV poster card (design-system [PosterCard]): availability badge, title and "2019 · Movie". */
@Composable
fun MediaCard(service: ServiceConfig, item: MediaItem, onClick: () -> Unit, modifier: Modifier = Modifier, width: Dp? = 112.dp) {
    val m = if (width != null) modifier.width(width) else modifier.fillMaxWidth()
    val badge = posterBadge(item.status, item.status4k)
    PosterCard(
        service = service,
        imagePath = tmdbImage(item.posterPath, "w342"),
        title = item.title,
        modifier = m,
        kind = if (item.mediaType == "tv") MediaKind.Series else MediaKind.Movie,
        subtitle = listOfNotNull(item.year?.toString(), if (item.mediaType == "tv") "Series" else "Movie").joinToString(" · "),
        onClick = onClick,
        badge = badge?.let { posterBadgeContent(it.first, it.second) },
    )
}

/**
 * Skeleton matching [MediaCard] for loading rows. The caption takes the same 40 dp as a [PosterCard]'s (6 dp gap,
 * an 18 sp title line, a 16 sp meta line), so the rail doesn't change height when the posters land.
 */
@Composable
fun MediaCardSkeleton(width: Dp = 112.dp) {
    Column(Modifier.width(width)) {
        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f), shape = AppShapes.poster)
        SkeletonBox(Modifier.padding(top = Spacing.s).fillMaxWidth(0.85f).height(14.dp))
        SkeletonBox(Modifier.padding(top = Spacing.xs, bottom = Spacing.xxs).fillMaxWidth(0.5f).height(12.dp))
    }
}

/** A titled, horizontally scrolling row of posters (Google TV rail). */
@Composable
fun MediaCarousel(title: String, service: ServiceConfig, items: List<MediaItem>, nav: NavController, modifier: Modifier = Modifier, onSeeAll: (() -> Unit)? = null) {
    val margin = screenMargin()
    Column(modifier) {
        // A content header insets its text 4 dp past its padding: take that off, so the title starts on the screen
        // margin, the same edge as the first poster under it and the search field above.
        SectionHeader(
            title, Modifier.padding(top = Spacing.s), horizontalPadding = margin - Spacing.xs, style = HeaderStyle.Content,
            trailing = if (onSeeAll != null) {
                { SectionLink("See all", onClick = onSeeAll, modifier = Modifier.semantics { contentDescription = "See all: $title" }) }
            } else null,
        )
        LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            items(items, key = { it.key }, contentType = { "poster" }) { item ->
                MediaCard(service, item, onClick = { nav.navigate(MediaRoute(item.mediaType, item.tmdbId)) })
            }
        }
    }
}

@Composable
fun CarouselSkeleton(modifier: Modifier = Modifier) {
    val margin = screenMargin()
    Column(modifier) {
        // Same box as a rail header with "See all" (8 dp above a 48 dp link padded 8 / 4 dp, title on the screen margin).
        Box(
            Modifier.padding(top = Spacing.s).fillMaxWidth().heightIn(min = 60.dp).padding(start = margin, top = Spacing.s, bottom = Spacing.xs),
            contentAlignment = Alignment.CenterStart,
        ) {
            SkeletonBox(Modifier.width(140.dp).height(18.dp))
        }
        LazyRow(contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(Spacing.m), userScrollEnabled = false) {
            items(6) { MediaCardSkeleton() }
        }
    }
}
