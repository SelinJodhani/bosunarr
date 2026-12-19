package app.bosunarr.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized

/**
 * Section title above a group of content ("Services", "Downloads"): emphasized title, optional one-line
 * [supporting] text and a [trailing] slot (a pill or a "See all" button). Marked as a heading for TalkBack.
 * Default padding lines it up with 16 dp screen margins; pass [horizontalPadding] = 0 inside padded containers.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    horizontalPadding: Dp = Spacing.l,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = horizontalPadding, end = horizontalPadding / 2, top = Spacing.s, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics { heading() }) {
            Text(text, style = MaterialTheme.typography.titleMedium.emphasized(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

/* ================================================================ segmented groups (Pixel Settings style) */

/** Builder for [SegmentedGroup]: each [item] is drawn with the right corners for its place in the group. */
class SegmentedGroupScope internal constructor() {
    internal val items = mutableListOf<@Composable (Shape) -> Unit>()

    /** A custom segment: [content] gets the shape to draw itself with (see [SegmentedItem]). */
    fun item(content: @Composable (shape: Shape) -> Unit) {
        items += content
    }

    /** A standard row: leading icon in a tinted circle, title, optional supporting text and trailing content. */
    fun row(
        title: String,
        supporting: String? = null,
        icon: ImageVector? = null,
        onClick: (() -> Unit)? = null,
        trailing: (@Composable () -> Unit)? = null,
    ) = item { shape -> SegmentedItem(title, shape, supporting = supporting, icon = icon, onClick = onClick, trailing = trailing) }
}

/** Shape of segment [index] of [count]: big outer corners on the group's ends, small corners between items. */
fun segmentShape(index: Int, count: Int): Shape {
    val outer = AppShapes.segmentOuter
    val inner = AppShapes.segmentInner
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == count - 1) outer else inner,
        bottomEnd = if (index == count - 1) outer else inner,
    )
}

/**
 * Pixel-Settings-style group: items on their own rounded containers, 2 dp apart, with large corners only at the
 * top and bottom of the group. Build it with [SegmentedGroupScope.row] / [SegmentedGroupScope.item].
 */
@Composable
fun SegmentedGroup(modifier: Modifier = Modifier, build: SegmentedGroupScope.() -> Unit) {
    val scope = SegmentedGroupScope().apply(build)
    val count = scope.items.size
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.segmentGap)) {
        scope.items.forEachIndexed { i, item -> item(segmentShape(i, count)) }
    }
}

/** One segment of a [SegmentedGroup] (also usable alone with any [shape]). Tappable rows get a chevron by default. */
@Composable
fun SegmentedItem(
    title: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    iconContainer: Color = MaterialTheme.colorScheme.secondaryContainer,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(iconContainer), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(Spacing.l))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (supporting != null) {
                    Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(Spacing.s))
                trailing()
            } else if (onClick != null) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val color = MaterialTheme.colorScheme.surfaceContainer
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = color, modifier = modifier.fillMaxWidth(), content = body)
    else Surface(shape = shape, color = color, modifier = modifier.fillMaxWidth(), content = body)
}
