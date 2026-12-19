package app.bosunarr.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.data.ServiceConfig
import app.bosunarr.ui.common.ServiceImage
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized

/** What a piece of artwork is of, so placeholders match (a note for music, never a film clapper). */
enum class MediaKind { Movie, Series, Music }

/** Placeholder icon for [kind] while artwork loads or when there is none. */
fun mediaPlaceholderIcon(kind: MediaKind): ImageVector = when (kind) {
    MediaKind.Movie -> Icons.Rounded.Movie
    MediaKind.Series -> Icons.Rounded.Tv
    MediaKind.Music -> Icons.Rounded.MusicNote
}

/* ================================================================ posters (Google TV) */

/**
 * Google-TV-style poster: 2:3 artwork (1:1 for music) with 16 dp corners, an optional [badge] in the top-end
 * corner over a subtle scrim (so it reads on any artwork), an optional [progress] bar along the bottom, and up to
 * two quiet lines under it. The whole card is one TalkBack target named [title].
 */
@Composable
fun PosterCard(
    service: ServiceConfig?,
    imagePath: String?,
    title: String,
    modifier: Modifier = Modifier,
    kind: MediaKind = MediaKind.Movie,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    showText: Boolean = true,
    badge: (@Composable BoxScope.() -> Unit)? = null,
    /** 0..1, e.g. episodes on disk; drawn as a thin bar over the bottom of the artwork. */
    progress: Float? = null,
    dimmed: Boolean = false,
) {
    val body: @Composable () -> Unit = {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(if (kind == MediaKind.Music) 1f else 2f / 3f).clip(AppShapes.poster)) {
                ServiceImage(
                    service, imagePath, Modifier.fillMaxSize().graphicsLayer { alpha = if (dimmed) 0.55f else 1f },
                    contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind),
                )
                if (badge != null) {
                    // A soft corner scrim keeps white/tinted badges legible on bright posters.
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.32f), 0.3f to Color.Transparent)))
                    Box(Modifier.align(Alignment.TopEnd).padding(Spacing.s), content = badge)
                }
                if (progress != null) {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.35f)))
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
            if (showText) {
                Spacer(Modifier.height(Spacing.s))
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Spacing.xxs))
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Spacing.xxs))
                }
            }
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = Color.Transparent, shape = AppShapes.poster, modifier = modifier) { body() }
    } else {
        Box(modifier) { body() }
    }
}

/** Small round badge for a [PosterCard] corner ("downloaded" tick, "monitored" bookmark). */
@Composable
fun PosterBadge(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.primary, content: Color = MaterialTheme.colorScheme.onPrimary) {
    Box(Modifier.size(24.dp).clip(AppShapes.pill).background(container).then(modifier), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = content, modifier = Modifier.size(16.dp))
    }
}

/** Number of poster columns that fit [width] at about [minPoster] each (3 on phones, 5–8 on tablets). */
fun posterColumns(width: Dp, minPoster: Dp = 112.dp, gap: Dp = Spacing.m): Int =
    ((width + gap) / (minPoster + gap)).toInt().coerceIn(2, 10)

/* ================================================================ hero header (detail screens) */

/**
 * Google-TV-style detail header: the backdrop edge to edge (under the status bar), a gradient scrim that melts into
 * the surface, the poster, a big title, one metadata line ("2019 · 3 seasons · Ended"), then [actions] (a filled
 * primary action followed by tonal icon buttons, see [HeroActions]).
 */
@Composable
fun HeroHeader(
    service: ServiceConfig?,
    backdropPath: String?,
    posterPath: String?,
    title: String,
    modifier: Modifier = Modifier,
    kind: MediaKind = MediaKind.Movie,
    metadata: String? = null,
    supporting: String? = null,
    backdropHeight: Dp = 280.dp,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val surface = MaterialTheme.colorScheme.surface
    Column(modifier.fillMaxWidth()) {
        // Backdrop with the poster and title over its lower half, which melts into the page.
        Box(Modifier.fillMaxWidth().heightIn(min = backdropHeight)) {
            ServiceImage(service, backdropPath ?: posterPath, Modifier.matchParentSize(), contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind))
            // Top scrim for the status bar / back button, bottom scrim into the page.
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.3f to Color.Transparent)))
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 0.8f to surface.copy(alpha = 0.92f), 1f to surface)))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, top = backdropHeight * 0.4f),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (posterPath != null) {
                Box(Modifier.width(if (kind == MediaKind.Music) 120.dp else 104.dp).padding(end = Spacing.l)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(if (kind == MediaKind.Music) 1f else 2f / 3f).clip(AppShapes.poster)) {
                        ServiceImage(service, posterPath, Modifier.fillMaxSize(), contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind))
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium.emphasized(),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (metadata != null) {
                    Spacer(Modifier.height(Spacing.xs))
                    Text(metadata, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        }
        if (supporting != null) {
            Text(
                supporting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
        }
        if (actions != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.m),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

/* ================================================================ chips */

/**
 * A horizontally scrolling row of filter chips whose ends fade into the background (Google TV / Play), so it's
 * clear there's more to scroll. Put FilterChip / InputChip in [content].
 */
@Composable
fun FilterChipRow(modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(horizontal = Spacing.l), content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .fadingEdges()
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Fades the start and end [width] of the content to transparent (for horizontally scrolling rows). */
fun Modifier.fadingEdges(width: Dp = 16.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (size.width > w * 2) {
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, (w / size.width) to Color.Black, (1f - w / size.width) to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn,
            )
        }
    }
