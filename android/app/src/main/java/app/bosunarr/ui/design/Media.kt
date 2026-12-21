package app.bosunarr.ui.design

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bosunarr.data.ServiceConfig
import app.bosunarr.ui.common.ServiceImage
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.caption
import app.bosunarr.ui.theme.detailTitle
import app.bosunarr.ui.theme.posterTitle
import app.bosunarr.ui.theme.rowMeta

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
 * Poster as in the Library mockup (`.pc`): 2:3 artwork (1:1 for music) with 14 dp corners, an optional small
 * [label] on the top-start corner ("4K", on a dark translucent chip), an optional round [badge] on the top-end
 * corner (see [PosterBadge]: only for things that matter, e.g. a red "missing" dot), an optional [progress] bar
 * inset along the bottom (white on white, while downloading), then a 13 sp title and a 12 sp quiet subtitle.
 * The whole card is one TalkBack target named [title].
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
    label: String? = null,
    badge: (@Composable BoxScope.() -> Unit)? = null,
    /** 0..1 while downloading; drawn as a thin inset bar over the bottom of the artwork. */
    progress: Float? = null,
    dimmed: Boolean = false,
    /**
     * Shape of the artwork frame: square (music on its own) or the 2:3 poster. Rows and grids that mix music with
     * movies and shows pass `false`, so every card has the same frame and the captions line up; square art is then
     * cropped into the poster frame from the top (faces stay in).
     */
    square: Boolean = kind == MediaKind.Music,
) {
    val body: @Composable () -> Unit = {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(if (square) 1f else 2f / 3f).clip(AppShapes.poster)) {
                ServiceImage(
                    service, imagePath, Modifier.fillMaxSize().graphicsLayer { alpha = if (dimmed) 0.55f else 1f },
                    contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind),
                    alignment = if (kind == MediaKind.Music && !square) Alignment.TopCenter else Alignment.Center,
                )
                if (label != null) PosterLabel(label, Modifier.align(Alignment.TopStart).padding(Spacing.tight))
                if (badge != null) Box(Modifier.align(Alignment.TopEnd).padding(Spacing.tight), content = badge)
                if (progress != null) {
                    PosterProgress(progress, Modifier.align(Alignment.BottomStart).padding(Spacing.s))
                }
            }
            if (showText) {
                // Always a one-line title and a one-line meta (blank when there is none): every caption is the same
                // height, so the cards of a grid row or a rail line up.
                Spacer(Modifier.height(Spacing.tight))
                Text(title, style = MaterialTheme.typography.posterTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle.orEmpty(), style = MaterialTheme.typography.caption, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = Color.Transparent, shape = AppShapes.poster, modifier = modifier) { body() }
    } else {
        Box(modifier) { body() }
    }
}

/** The thin white download bar inset over the bottom of a poster (mockup `.pbar`). */
@Composable
fun PosterProgress(progress: Float, modifier: Modifier = Modifier) {
    val p = progress.coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(AppSizes.progressThin).clip(AppShapes.pill).background(Color.White.copy(alpha = 0.4f))) {
        if (p > 0f) Box(Modifier.fillMaxWidth(p.coerceAtLeast(0.02f)).fillMaxHeight().clip(AppShapes.pill).background(Color.White))
    }
}

/** Small text label on a poster's top-start corner ("4K"): 11 sp bold white on a dark translucent chip. */
@Composable
fun PosterLabel(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.height(20.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = Spacing.tight),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1)
    }
}

/**
 * Small round badge for a [PosterCard]'s top-end corner: 20 dp. Use it only when it means something: the error
 * container for "missing" (red dot with "!"), primary for "on disk" when a filter asks for it.
 */
@Composable
fun PosterBadge(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.primary, content: Color = MaterialTheme.colorScheme.onPrimary) {
    Box(Modifier.size(20.dp).clip(AppShapes.pill).background(container).then(modifier), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = content, modifier = Modifier.size(14.dp))
    }
}

/**
 * Poster thumbnail for rows (40 × 56, 8 dp corners; 44 × 64, 10 dp on Home's Downloading card with [large]).
 * Music is square. Decorative: the row's title names it.
 */
@Composable
fun PosterThumb(service: ServiceConfig?, imagePath: String?, modifier: Modifier = Modifier, kind: MediaKind = MediaKind.Movie, large: Boolean = false) {
    val w = if (large) AppSizes.thumbLargeWidth else AppSizes.thumbWidth
    val h = when {
        kind == MediaKind.Music -> w
        large -> AppSizes.thumbLargeHeight
        else -> AppSizes.thumbHeight
    }
    Box(modifier.size(w, h).clip(if (large) AppShapes.thumbLarge else AppShapes.thumb).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        ServiceImage(service, imagePath, Modifier.fillMaxSize(), contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind))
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
    /** Overview text, drawn under the actions in 14 sp onSurfaceVariant (mockup `.ov`). */
    supporting: String? = null,
    /** One status line under the metadata ("On disk · 1080p"), in [statusKind]'s colour with a matching icon. */
    status: String? = null,
    statusKind: StatusKind = StatusKind.Online,
    backdropHeight: Dp = AppSizes.detailBackdrop,
    /** A filled primary action (pass `Modifier.weight(1f)`) followed by tonal icon buttons. */
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val background = MaterialTheme.colorScheme.background
    val music = kind == MediaKind.Music
    val posterW = if (music) 120.dp else AppSizes.detailPosterWidth
    // The poster overlaps the backdrop's last 90 dp (mockup `.dhead{margin-top:-90px}`).
    val overlap = 90.dp
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(backdropHeight)) {
                ServiceImage(service, backdropPath ?: posterPath, Modifier.matchParentSize(), contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind))
                // Dark at the top for the status bar and the buttons, melting into the page at the bottom.
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.4f), 0.35f to Color.Transparent, 1f to background),
                    ),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(start = Spacing.titleInset, end = Spacing.titleInset, top = backdropHeight - overlap),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (posterPath != null) {
                    Surface(shape = AppShapes.poster, shadowElevation = 8.dp, modifier = Modifier.width(posterW)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(if (music) 1f else 2f / 3f)) {
                            ServiceImage(service, posterPath, Modifier.fillMaxSize(), contentDescription = null, placeholderIcon = mediaPlaceholderIcon(kind))
                        }
                    }
                    Spacer(Modifier.width(Spacing.l))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.detailTitle,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (metadata != null) {
                        Spacer(Modifier.height(Spacing.tight))
                        Text(metadata, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (status != null) {
                        Spacer(Modifier.height(Spacing.tight))
                        HeroStatusLine(status, statusKind)
                    }
                }
            }
        }
        if (actions != null) {
            Row(
                Modifier.fillMaxWidth().padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.fieldInset),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        if (supporting != null) {
            Text(
                supporting,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.titleInset, end = Spacing.titleInset, top = Spacing.l),
            )
        }
    }
}

/** "✓ On disk · 1080p": the detail hero's status line, 13 sp SemiBold in the status role's colour. */
@Composable
fun HeroStatusLine(text: String, kind: StatusKind, modifier: Modifier = Modifier) {
    val color = statusRole(kind)?.color ?: MaterialTheme.colorScheme.onSurfaceVariant
    val icon = when (kind) {
        StatusKind.Online, StatusKind.Seeding -> Icons.Rounded.CheckCircle
        StatusKind.Error, StatusKind.Warning -> Icons.Rounded.Error
        StatusKind.Info -> Icons.Rounded.Download
        StatusKind.Neutral -> null
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(text, style = MaterialTheme.typography.rowMeta.copy(fontWeight = FontWeight.SemiBold), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/* ================================================================ chips */

/**
 * A horizontally scrolling row of filter chips: 48 dp tall, chips 8 dp apart. The first chip starts on the screen
 * margin ([contentPadding], 16 dp by default, the same edge as cards and the search field) and the last one can
 * scroll clear of the end by the same amount. An end fades into the background (Google TV / Play) only while chips
 * are hidden past it, so it's clear there's more to scroll. Put FilterChip / InputChip in [content].
 */
@Composable
fun FilterChipRow(modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(horizontal = Spacing.screen), content: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .fadingEdges(scroll)
            .horizontalScroll(scroll)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Fades the start and end [width] of a horizontally scrolling row to transparent, each side only while content is
 * hidden past it (nothing fades at rest, so the first chip sits crisp on the margin). Put it before
 * `horizontalScroll(scroll)`.
 */
fun Modifier.fadingEdges(scroll: ScrollState, width: Dp = 16.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (w > 0f && size.width > w * 2) {
            // Ease in over the first few pixels of scroll so the fade never pops.
            val start = (scroll.value / w).coerceIn(0f, 1f)
            val end = ((scroll.maxValue - scroll.value) / w).coerceIn(0f, 1f)
            val edge = w / size.width
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = 1f - start),
                    edge to Color.Black,
                    (1f - edge) to Color.Black,
                    1f to Color.Black.copy(alpha = 1f - end),
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }
