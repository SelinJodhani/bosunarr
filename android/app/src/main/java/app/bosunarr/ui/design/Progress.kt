package app.bosunarr.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle

/**
 * The calm progress bar of the approved mockups (`.bar`): 4 dp, fully rounded, [color] on a surfaceContainerHigh
 * track. [active] is kept for callers (what's moving vs. paused/queued) but both draw the same flat bar: the
 * "Calm control centre" direction has no wavy bars. [progress] is 0..1. Reads as a progress bar to TalkBack.
 */
@Composable
fun TransferProgress(progress: Float, active: Boolean, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(AppSizes.progressThin)
            .progressSemantics(p)
            .clip(AppShapes.pill)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (p > 0f) Box(Modifier.fillMaxWidth(p.coerceAtLeast(0.02f)).fillMaxHeight().clip(AppShapes.pill).background(color))
    }
}

/**
 * One transfer in a list (queue item, torrent, NZB), as in the Activity mockup: a [leading] poster thumbnail
 * (40 × 56, see [PosterThumb]) or icon, the name on **one** line in 15 sp (the full release name lives in the
 * detail), one 13 sp status line ("1.4 of 2.1 GB · 2 min left"), a thin progress bar when [progress] is set, and a
 * [trailing] slot. Tap opens it; long-press starts selection; while [selectionMode] is on, a tap toggles
 * [selected]. Draw it on its own segment [shape] (see [segmentShape]) so lists look like Pixel Settings groups;
 * problem rows pass the warning container as [containerColor].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProgressRow(
    title: String,
    status: String,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.inner,
    progress: Float? = null,
    active: Boolean = false,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    statusColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) cs.secondaryContainer else containerColor, label = "progressRow")
    val clickable = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick, role = if (selectionMode) Role.Checkbox else Role.Button)
    } else Modifier
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .semantics { if (selectionMode) this.selected = selected }
            .then(clickable)
            .heightIn(min = 72.dp)
            .padding(horizontal = Spacing.l, vertical = Spacing.rowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode || leading != null) {
            Box(contentAlignment = Alignment.Center) {
                if (selectionMode && selected) {
                    Box(Modifier.size(AppSizes.rowLeading).clip(AppShapes.pill).background(cs.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, null, tint = cs.onPrimary, modifier = Modifier.size(22.dp))
                    }
                } else if (leading != null) {
                    leading()
                } else {
                    Box(Modifier.size(AppSizes.rowLeading).clip(AppShapes.pill).background(cs.surfaceContainerHigh))
                }
            }
            Spacer(Modifier.width(Spacing.rowIconGap))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(Spacing.xxs))
            Text(status, style = MaterialTheme.typography.rowMeta, color = statusColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (progress != null) {
                Spacer(Modifier.height(Spacing.s))
                TransferProgress(progress, active, color = progressColor)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(Spacing.s))
            trailing()
        }
    }
}
