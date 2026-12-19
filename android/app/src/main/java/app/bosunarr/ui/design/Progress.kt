package app.bosunarr.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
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
import app.bosunarr.ui.theme.Spacing

/**
 * Files-by-Google-style progress bar: the M3 Expressive wavy bar while something is actively moving ([active]),
 * a calm flat bar otherwise (paused, queued, done). [progress] is 0..1.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TransferProgress(progress: Float, active: Boolean, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val p = progress.coerceIn(0f, 1f)
    if (active) {
        LinearWavyProgressIndicator(progress = { p }, modifier = modifier.fillMaxWidth(), color = color)
    } else {
        LinearProgressIndicator(
            progress = { p },
            modifier = modifier.fillMaxWidth().height(4.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
    }
}

/**
 * One transfer in a list (queue item, torrent, NZB), after Files by Google: a [leading] thumbnail or icon, the
 * name on **one** line (the full release name lives in the detail), a status line ("Downloading · 1.2 of 4 GB ·
 * 5 min left"), a progress bar when [progress] is set (wavy when [active]), and a [trailing] slot (pause button,
 * status pill). Tap opens it; long-press starts selection; while [selectionMode] is on, a tap toggles [selected].
 * Draw it on its own segment [shape] (see [segmentShape]) so lists look like Pixel Settings groups.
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
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) cs.secondaryContainer else cs.surfaceContainer, label = "progressRow")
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
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode || leading != null) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                if (selectionMode && selected) {
                    Box(Modifier.size(40.dp).clip(AppShapes.pill).background(cs.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, null, tint = cs.onPrimary, modifier = Modifier.size(22.dp))
                    }
                } else if (leading != null) {
                    leading()
                } else {
                    Box(Modifier.size(40.dp).clip(AppShapes.pill).background(cs.surfaceContainerHighest))
                }
            }
            Spacer(Modifier.width(Spacing.l))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, style = MaterialTheme.typography.bodyMedium, color = statusColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (progress != null) {
                Spacer(Modifier.height(Spacing.xs))
                TransferProgress(progress, active, color = progressColor)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(Spacing.s))
            trailing()
        }
    }
}
