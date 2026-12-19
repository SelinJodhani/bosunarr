package app.bosunarr.feature.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.feature.discover.LightStatusBarIcons
import app.bosunarr.feature.services.InfoGroup
import app.bosunarr.feature.services.InfoItem
import app.bosunarr.feature.services.SkeletonBox
import app.bosunarr.ui.common.friendlyMessage
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.rememberToggleHaptic
import app.bosunarr.ui.common.toggleRow
import app.bosunarr.ui.design.CenteredContent
import app.bosunarr.ui.design.ConfirmSheet
import app.bosunarr.ui.design.MediaKind
import app.bosunarr.ui.design.PosterBadge
import app.bosunarr.ui.design.PosterCard
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/* ---------------------------------------------------------------- actions */

/**
 * Run a service call outside the screen's lifetime (so leaving the screen doesn't cancel a half-sent change),
 * reporting the outcome in the app snackbar. [onError] rolls back optimistic UI.
 */
fun runAction(
    snackbar: SnackbarHostState,
    success: String?,
    onError: () -> Unit = {},
    onDone: () -> Unit = {},
    block: suspend () -> Unit,
) {
    app.scope.launch(Dispatchers.Main.immediate) {
        try {
            block()
            if (success != null) launch { snackbar.showSnackbar(success) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError()
            launch { snackbar.showSnackbar(e.friendlyMessage()) }
        } finally {
            onDone()
        }
    }
}

/* ---------------------------------------------------------------- grid card */

/** The design-system artwork kind for a library item (music gets square art and a note placeholder). */
fun LibKind.mediaKind(): MediaKind = when (this) {
    LibKind.Series -> MediaKind.Series
    LibKind.Movie -> MediaKind.Movie
    LibKind.Music -> MediaKind.Music
}

/**
 * Small round status marker on a poster's corner (the poster card draws a soft scrim behind it). Good news
 * (downloaded) and bad news (missing) get the theme's colours; neutral states (upcoming, unmonitored) stay quiet.
 */
@Composable
fun StatusBadge(item: LibItem, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val progress = item.progress
    if (item.status == LibStatus.Partial && progress != null) {
        Surface(modifier = modifier.heightIn(min = 24.dp), shape = AppShapes.pill, color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer) {
            Box(Modifier.padding(horizontal = Spacing.s), contentAlignment = Alignment.Center) {
                Text("${(progress * 100).toInt().coerceIn(1, 99)}%", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
        return
    }
    when (item.status) {
        LibStatus.Downloaded -> PosterBadge(Icons.Rounded.Check, item.status.label, modifier)
        LibStatus.Missing, LibStatus.Partial -> PosterBadge(Icons.Rounded.PriorityHigh, item.status.label, modifier, container = cs.error, content = cs.onError)
        LibStatus.Upcoming -> PosterBadge(Icons.Rounded.Schedule, item.status.label, modifier, container = cs.surfaceContainerHighest, content = cs.onSurfaceVariant)
        LibStatus.Unmonitored -> PosterBadge(Icons.Rounded.BookmarkBorder, item.status.label, modifier, container = cs.surfaceContainerHighest, content = cs.onSurfaceVariant)
    }
}

/** Second line under a library poster: "2019 · 4K", "2019 · 12/24", "5 albums". */
private fun posterSubtitle(item: LibItem): String? = when (item.kind) {
    LibKind.Music -> if (item.albums > 0) plural(item.albums, "album") else null
    else -> listOfNotNull(
        item.year?.takeIf { it > 0 }?.toString(),
        if (item.kind == LibKind.Series && item.total > 0) "${item.have}/${item.total}" else null,
        if (item.is4k) "4K" else null,
    ).joinToString(" · ").ifEmpty { null }
}

/** A library title as a Google-TV poster (design-system [PosterCard]): status badge, progress bar, dimmed when unmonitored. */
@Composable
fun LibraryPoster(item: LibItem, service: ServiceConfig?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = item.progress
    PosterCard(
        service = service,
        imagePath = item.poster,
        title = item.title,
        modifier = modifier,
        kind = item.kind.mediaKind(),
        // Keep two lines for every card so grid rows line up.
        subtitle = posterSubtitle(item) ?: " ",
        onClick = onClick,
        badge = { StatusBadge(item) },
        progress = if (p != null && p < 1f) p else null,
        dimmed = !item.monitored,
    )
}

/** Poster-shaped skeleton shown while the library loads (same size as a real card, so nothing jumps). */
@Composable
fun SkeletonCard(modifier: Modifier = Modifier, kind: MediaKind = MediaKind.Movie) {
    Column(modifier) {
        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(if (kind == MediaKind.Music) 1f else 2f / 3f), shape = AppShapes.poster)
        Spacer(Modifier.height(Spacing.s))
        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(12.dp))
        Spacer(Modifier.height(Spacing.xs))
        SkeletonBox(Modifier.fillMaxWidth(0.4f).height(10.dp))
    }
}

/* ---------------------------------------------------------------- detail screen frame */

/** Backdrop height of the detail hero ([app.bosunarr.ui.design.HeroHeader]); the bar turns solid once it's scrolled away. */
val HeaderHeight = 280.dp

/**
 * Detail frame: the top bar floats transparent over the hero backdrop and turns solid (showing the title) once the
 * header scrolls away. Over the backdrop the bar buttons sit on small dark discs and the status-bar icons are
 * forced light, so both stay readable on bright fanart. [menu] fills the ⋮ overflow menu (secondary and
 * destructive actions); it gets a `close` callback. Content draws edge to edge; [content] gets the bottom
 * padding to apply.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScaffold(
    title: String,
    listState: LazyListState,
    onBack: () -> Unit,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val density = LocalDensity.current
    val threshold = with(density) { (HeaderHeight - 96.dp).toPx() }
    val solid by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > threshold } }
    val container by animateColorAsState(if (solid) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent, label = "bar")
    val tint by animateColorAsState(if (solid) MaterialTheme.colorScheme.onSurface else Color.White, label = "tint")
    val disc by animateColorAsState(if (solid) Color.Transparent else Color.Black.copy(alpha = 0.35f), label = "disc")
    val titleAlpha by animateFloatAsState(if (solid) 1f else 0f, label = "title")
    LightStatusBarIcons(!solid)
    val buttonColors = IconButtonDefaults.iconButtonColors(containerColor = disc, contentColor = tint)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(titleAlpha)) },
                navigationIcon = { IconButton(onClick = onBack, colors = buttonColors) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    if (menu != null) {
                        var open by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { open = true }, colors = buttonColors) { Icon(Icons.Rounded.MoreVert, "More options") }
                            DropdownMenu(open, onDismissRequest = { open = false }) { menu { open = false } }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = container, scrolledContainerColor = container, titleContentColor = MaterialTheme.colorScheme.onSurface),
            )
        },
    ) { p ->
        // Ignore the top padding: the hero sits under the transparent bar.
        val bottom = p.calculateBottomPadding()
        content(PaddingValues(bottom = bottom))
    }
}

/**
 * A detail-screen body item: centred at a readable width on tablets, while the hero above stays edge to edge.
 */
fun LazyListScope.readableItem(key: Any, contentType: Any? = null, content: @Composable () -> Unit) {
    item(key = key, contentType = contentType) { CenteredContent { content() } }
}

/** Primary hero action ("Search", "Request"): a filled button with icon and label; a spinner while [busy]. */
@Composable
fun HeroPrimaryAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    enabled: Boolean = true,
) {
    Button(onClick = onClick, enabled = enabled && !busy, modifier = modifier.heightIn(min = 48.dp)) {
        if (busy) CircularProgressIndicator(Modifier.size(ButtonDefaults.IconSize), strokeWidth = 2.dp, color = LocalContentColor.current)
        else Icon(icon, null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Secondary hero action: a tonal icon button named [label] for TalkBack; a spinner while [busy]. [destructive]
 * uses the error container.
 */
@Composable
fun HeroIconAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    busy: Boolean = false,
    destructive: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        enabled = !busy,
        colors = if (destructive) IconButtonDefaults.filledTonalIconButtonColors(containerColor = cs.errorContainer, contentColor = cs.onErrorContainer)
        else IconButtonDefaults.filledTonalIconButtonColors(),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = label }, strokeWidth = 2.dp) else Icon(icon, label)
    }
}

/** On/off hero action (Monitored): a tonal icon toggle that ticks like a switch; TalkBack reads [label] and the state. */
@Composable
fun HeroToggleAction(icon: ImageVector, label: String, checked: Boolean, onToggle: () -> Unit) {
    val haptic = rememberToggleHaptic()
    FilledTonalIconToggleButton(checked = checked, onCheckedChange = { haptic(it); onToggle() }) {
        Icon(icon, label)
    }
}

/** Overview that expands on tap when it's long. */
@Composable
fun ExpandableText(text: String, modifier: Modifier = Modifier, collapsedLines: Int = 4) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(modifier.clip(AppShapes.inner).clickable(enabled = overflows || expanded) { expanded = !expanded }) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        if (overflows || expanded) Text(if (expanded) "Show less" else "More", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.xs))
    }
}

/** Key–value facts as a segmented group ([InfoGroup]). Rows with a blank value are skipped. */
@Composable
fun InfoCard(rows: List<Pair<String, String?>>, modifier: Modifier = Modifier) {
    val shown = rows.mapNotNull { (k, v) -> v?.takeIf { it.isNotBlank() }?.let { InfoItem(k, it) } }
    InfoGroup(shown, modifier)
}

/** Delete confirmation (design-system [ConfirmSheet]) with an "also delete files" checkbox. */
@Composable
fun DeleteDialog(title: String, what: String, onConfirm: (deleteFiles: Boolean) -> Unit, onDismiss: () -> Unit) {
    var deleteFiles by rememberSaveable { mutableStateOf(false) }
    ConfirmSheet(
        title = "Delete $what?",
        confirm = "Delete",
        onConfirm = { onConfirm(deleteFiles) },
        onDismiss = onDismiss,
        text = "$title will be removed from the library.",
        icon = Icons.Rounded.Delete,
        destructive = true,
        extra = {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(AppShapes.inner)
                    .toggleRow(deleteFiles, role = Role.Checkbox) { deleteFiles = it }
                    .padding(horizontal = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Also delete files", style = MaterialTheme.typography.bodyLarge)
                    Text("Permanently removes the folder from disk", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Checkbox(checked = deleteFiles, onCheckedChange = null)
            }
        },
    )
}

/** Field that opens a menu of [options] (label to value). */
@Composable
fun <T> PickerField(
    label: String,
    value: String,
    options: List<Pair<String, T>>,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
    supporting: (T) -> String? = { null },
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedCard(
            onClick = { open = true },
            enabled = enabled && options.isNotEmpty(),
            shape = AppShapes.inner,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.ArrowDropDown, null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (text, v) ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            supporting(v)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    },
                    onClick = { open = false; onPick(v) },
                )
            }
        }
    }
}

/* ---------------------------------------------------------------- shared bits */

/**
 * Fades the start/end of a horizontally scrolling row (chips) where more content is hidden, so a cut-off chip
 * reads as "scroll for more" instead of a layout bug. Put it before `horizontalScroll(scroll)`.
 * (New screens use the design-system FilterChipRow; this stays for rows that manage their own scroll state.)
 */
fun Modifier.horizontalFadingEdges(scroll: ScrollState, width: Dp = 24.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx().coerceAtMost(size.width / 2)
        if (w <= 0f) return@drawWithContent
        // Ease the fade in over the first few pixels of scroll so it never pops.
        val start = (scroll.value / w).coerceIn(0f, 1f)
        val end = ((scroll.maxValue - scroll.value) / w).coerceIn(0f, 1f)
        if (start > 0f) drawRect(
            Brush.horizontalGradient(0f to Color.Black.copy(alpha = 1f - start), 1f to Color.Black, startX = 0f, endX = w),
            size = Size(w, size.height),
            blendMode = BlendMode.DstIn,
        )
        if (end > 0f) drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Black.copy(alpha = 1f - end), startX = size.width - w, endX = size.width),
            topLeft = Offset(size.width - w, 0f),
            size = Size(w, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
