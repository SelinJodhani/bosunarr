package app.bosunarr.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.groupLabel
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import app.bosunarr.ui.theme.sectionTitle

/** How a [SectionHeader] looks. */
enum class HeaderStyle {
    /** Pixel-Settings label above a segmented group: 14 sp SemiBold in primary, indented to the rows' text. */
    Group,
    /** Content section with an optional link on the end ("Services · All 11", "Up next · Calendar"): 16 sp SemiBold. */
    Content,
}

/**
 * Section title above a group of content. [HeaderStyle.Group] (default) is the Pixel-Settings label in the primary
 * colour ("Your server", "Quick actions"), indented by 16 dp past [horizontalPadding] so it lines up with the rows'
 * text; [HeaderStyle.Content] is a 16 sp title for carousels and Home sections, with [trailing] (a [SectionLink]) on
 * the end. Optional [supporting] line under it. Marked as a heading for TalkBack.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    horizontalPadding: Dp = Spacing.l,
    style: HeaderStyle = HeaderStyle.Group,
    color: Color = Color.Unspecified,
    trailing: @Composable (() -> Unit)? = null,
) {
    val group = style == HeaderStyle.Group
    Row(
        modifier
            .fillMaxWidth()
            .then(if (group) Modifier else Modifier.heightIn(min = 48.dp))
            .padding(
                start = if (group) horizontalPadding + Spacing.l else horizontalPadding + Spacing.xs,
                end = if (trailing != null) horizontalPadding / 2 else horizontalPadding,
                top = if (group) Spacing.l else Spacing.s,
                bottom = if (group) Spacing.s else Spacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics { heading() }) {
            Text(
                text,
                style = if (group) MaterialTheme.typography.groupLabel else MaterialTheme.typography.sectionTitle,
                color = when {
                    color != Color.Unspecified -> color
                    group -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

/** The primary-coloured text link on the end of a content [SectionHeader] ("All 11", "Calendar"). */
@Composable
fun SectionLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text, style = MaterialTheme.typography.groupLabel)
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

    /** A standard row: leading icon in a circle, title, optional supporting text and trailing content. */
    fun row(
        title: String,
        supporting: String? = null,
        icon: ImageVector? = null,
        onClick: (() -> Unit)? = null,
        trailing: (@Composable () -> Unit)? = null,
    ) = item { shape -> SegmentedItem(title, shape, supporting = supporting, icon = icon, onClick = onClick, trailing = trailing) }

    /** A row with a switch: the whole row toggles (one TalkBack target, `Modifier.toggleable`). */
    fun switchRow(
        title: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        supporting: String? = null,
        icon: ImageVector? = null,
        enabled: Boolean = true,
    ) = item { shape -> SegmentedSwitchItem(title, checked, onCheckedChange, shape, supporting = supporting, icon = icon, enabled = enabled) }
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
 * Pixel-Settings-style group: rows on surfaceContainerLow, 2 dp apart, 22 dp outer and 6 dp inner corners.
 * Build it with [SegmentedGroupScope.row] / [SegmentedGroupScope.switchRow] / [SegmentedGroupScope.item].
 */
@Composable
fun SegmentedGroup(modifier: Modifier = Modifier, build: SegmentedGroupScope.() -> Unit) {
    val scope = SegmentedGroupScope().apply(build)
    val count = scope.items.size
    if (count == 0) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.segmentGap)) {
        scope.items.forEachIndexed { i, item -> item(segmentShape(i, count)) }
    }
}

/**
 * A single-segment group holding arbitrary [content] (a chart, a form, chips): surfaceContainerLow, 22 dp corners,
 * 16 dp margins. Use when the content isn't rows; rows belong in a [SegmentedGroup].
 */
@Composable
fun GroupCard(
    modifier: Modifier = Modifier,
    horizontalMargin: Dp = Spacing.l,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape = AppShapes.card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val body: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(vertical = Spacing.m), content = content) }
    val m = modifier.fillMaxWidth().padding(horizontal = horizontalMargin)
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = color, modifier = m, content = body)
    else Surface(shape = shape, color = color, modifier = m, content = body)
}

/** The 40 dp leading circle of a row, with [icon] in it ([container]/[tint] default to the calm neutral). */
@Composable
fun RowIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(modifier.size(AppSizes.rowLeading).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** A thin flat progress bar for rows (4 dp, rounded, primary on surfaceContainerHigh). [progress] is 0..1. */
@Composable
fun ThinProgress(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    TransferProgress(progress, active = false, modifier = modifier, color = color)
}

/**
 * One segment of a [SegmentedGroup] (also usable alone with any [shape]): 14 × 16 dp padding, a 40 dp leading
 * [icon] circle (or any [leading], e.g. a [PosterThumb]), 15 sp title, 13 sp [supporting] line in
 * onSurfaceVariant, optional thin [progress] bar under the text, and [trailing] content. Tappable rows get a chevron
 * by default. The whole row is one click target.
 */
@Composable
fun SegmentedItem(
    title: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    leading: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    titleColor: Color = Color.Unspecified,
    supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    progress: Float? = null,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    supportingLines: Int = 3,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val chevron: @Composable () -> Unit = {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = if (titleColor != Color.Unspecified) titleColor else MaterialTheme.colorScheme.outline)
    }
    val end: (@Composable () -> Unit)? = trailing ?: (if (onClick != null) chevron else null)
    val body: @Composable () -> Unit = {
        SegmentedRowContent(
            title, supporting, icon, iconTint, iconContainer, leading, titleColor, supportingColor, progress, progressColor, supportingLines,
            trailing = end,
        )
    }
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = containerColor, modifier = modifier.fillMaxWidth(), content = body)
    else Surface(shape = shape, color = containerColor, modifier = modifier.fillMaxWidth(), content = body)
}

/** A [SegmentedItem] with a trailing switch where the whole row toggles (`Modifier.toggleable`, Role.Switch). */
@Composable
fun SegmentedSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    enabled: Boolean = true,
) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Box(Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)) {
            SegmentedRowContent(
                title, supporting, icon, iconTint, iconContainer, null, Color.Unspecified, MaterialTheme.colorScheme.onSurfaceVariant, null,
                MaterialTheme.colorScheme.primary, 3,
                trailing = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
            )
        }
    }
}

@Composable
private fun SegmentedRowContent(
    title: String,
    supporting: String?,
    icon: ImageVector?,
    iconTint: Color,
    iconContainer: Color,
    leading: (@Composable () -> Unit)?,
    titleColor: Color,
    supportingColor: Color,
    progress: Float?,
    progressColor: Color,
    supportingLines: Int,
    trailing: (@Composable () -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Spacing.l, vertical = Spacing.rowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Spacing.rowIconGap))
        } else if (icon != null) {
            RowIcon(icon, container = iconContainer, tint = iconTint)
            Spacer(Modifier.width(Spacing.rowIconGap))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.rowTitle, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (supporting != null) {
                Spacer(Modifier.height(Spacing.xxs))
                Text(supporting, style = MaterialTheme.typography.rowMeta, color = supportingColor, maxLines = supportingLines, overflow = TextOverflow.Ellipsis)
            }
            if (progress != null) {
                Spacer(Modifier.height(Spacing.s))
                ThinProgress(progress, color = progressColor)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(Spacing.s))
            trailing()
        }
    }
}
