package app.bosunarr.feature.activity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.bosunarr.feature.activity.qbit.Torrent
import app.bosunarr.feature.activity.qbit.TorrentGroup
import app.bosunarr.feature.activity.queue.QueueHealth
import app.bosunarr.feature.services.StatRow
import app.bosunarr.feature.services.StatTile
import app.bosunarr.ui.common.speed
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.statusRole
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.statusColors

/** Same style with tabular figures, so changing numbers don't shift the layout. */
fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Text that reserves the width of [template] (measured in the current font and scale) and aligns its value to the
 * end, so "0 B/s" → "12.4 MB/s" never moves its neighbours.
 */
@Composable
fun FixedWidthText(
    text: String,
    template: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    align: Alignment = Alignment.CenterEnd,
) {
    Box(modifier, contentAlignment = align) {
        Text(template, style = style, maxLines = 1, modifier = Modifier.alpha(0f).clearAndSetSemantics {})
        Text(text, style = style, maxLines = 1, color = color)
    }
}

/** Widest string [speed] produces ("99.9 MB/s"; 100+ drops the decimal), in tabular figures. */
private const val SPEED_TEMPLATE = "88.8 MB/s"

/**
 * "↓ 12.4 MB/s": the arrow stays next to its number, and the pair sits in a box as wide as the widest speed so a
 * changing value never moves its neighbours. [align] places the pair in that box (end for list columns, start for
 * a header readout).
 */
@Composable
fun SpeedLabel(
    down: Boolean,
    bps: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
    color: Color = LocalContentColor.current,
    dim: Boolean = bps <= 0,
    iconTint: Color? = null,
    align: Alignment = Alignment.CenterEnd,
) {
    val c = if (dim) color.copy(alpha = 0.55f) else color
    val icon = if (down) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward
    val iconSize = 14.dp
    Box(modifier, contentAlignment = align) {
        // Invisible template reserves the width.
        Row(Modifier.alpha(0f).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(iconSize))
            Text(SPEED_TEMPLATE, style = style.tnum(), maxLines = 1, modifier = Modifier.padding(start = Spacing.xxs))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = if (down) "Download speed" else "Upload speed", tint = if (dim) c else (iconTint ?: c), modifier = Modifier.size(iconSize))
            Text(speed(bps), style = style.tnum(), maxLines = 1, color = c, modifier = Modifier.padding(start = Spacing.xxs))
        }
    }
}

/** "7.6 MB/s" → ("7.6", "MB/s"), for a stat tile's number and label. */
internal fun splitSpeed(bps: Long): Pair<String, String> {
    val s = speed(bps)
    val i = s.lastIndexOf(' ')
    return if (i > 0) s.substring(0, i) to s.substring(i + 1) else s to ""
}

/**
 * The Activity mockup's three stat tiles: total download speed ("↓ 7.6" / "MB/s down"), upload speed and how many
 * transfers are active. Speeds come from the torrent clients ([down]/[up]); null hides that pair.
 */
@Composable
fun ActivityStats(down: Long?, up: Long?, active: Int, modifier: Modifier = Modifier) {
    StatRow(modifier) {
        if (down != null && up != null) {
            val (dv, du) = splitSpeed(down)
            val (uv, uu) = splitSpeed(up)
            // Arrows as icons, not "↓"/"↑" text: the arrow glyphs come from a fallback font with taller metrics, which
            // pushed these numbers lower than the plain "active" count beside them.
            StatTile("$du down", dv, Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Downloading at ${speed(down)}" }, icon = Icons.Rounded.ArrowDownward)
            StatTile("$uu up", uv, Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Uploading at ${speed(up)}" }, icon = Icons.Rounded.ArrowUpward)
        }
        StatTile("active", active.toString(), Modifier.weight(1f))
    }
}

/** Progress colour of a torrent group: primary while moving, calm otherwise; warning / error only for problems. */
@Composable
fun groupColor(g: TorrentGroup): Color {
    val cs = MaterialTheme.colorScheme
    val st = MaterialTheme.statusColors
    return when (g) {
        TorrentGroup.Downloading -> cs.primary
        TorrentGroup.Stalled -> st.warning.color
        TorrentGroup.Seeding -> cs.secondary
        TorrentGroup.Queued, TorrentGroup.Checking, TorrentGroup.Starting -> cs.secondary
        TorrentGroup.Paused, TorrentGroup.Completed -> cs.outline
        TorrentGroup.Errored -> cs.error
    }
}

/** Colour of a torrent's status line: only problems get a status colour, the rest stays quiet. */
@Composable
fun groupStatusColor(g: TorrentGroup): Color {
    val st = MaterialTheme.statusColors
    return when (g) {
        TorrentGroup.Stalled -> st.warning.color
        TorrentGroup.Errored -> st.error.color
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** [app.bosunarr.ui.design.StatusPill] kind for a torrent group. */
fun groupKind(g: TorrentGroup): StatusKind = when (g) {
    TorrentGroup.Seeding -> StatusKind.Seeding
    TorrentGroup.Stalled -> StatusKind.Warning
    TorrentGroup.Errored -> StatusKind.Error
    TorrentGroup.Downloading -> StatusKind.Info
    else -> StatusKind.Neutral
}

/** Actively transferring data towards completion. */
fun isDownloadingNow(t: Torrent): Boolean = !t.isDone && !t.isStopped && t.group == TorrentGroup.Downloading

/**
 * Leading icon of a transfer row with no artwork: [icon] in the neutral 40 dp circle; only problems ([kind]
 * warning / error) tint it with their status container.
 */
@Composable
fun TransferIcon(icon: ImageVector, kind: StatusKind, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val role = if (kind == StatusKind.Warning || kind == StatusKind.Error) statusRole(kind) else null
    val cs = MaterialTheme.colorScheme
    RowIcon(
        icon,
        modifier.then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
        container = role?.container ?: cs.surfaceContainerHigh,
        tint = role?.color ?: cs.onSurfaceVariant,
    )
}

@Composable
fun healthColor(h: QueueHealth, fallback: Color = MaterialTheme.colorScheme.primary): Color = when (h) {
    QueueHealth.Error -> MaterialTheme.colorScheme.error
    QueueHealth.Warning -> MaterialTheme.statusColors.warning.color
    QueueHealth.Ok -> fallback
}

/** Dot-separated metadata line. */
fun meta(vararg parts: String?): String = parts.filterNot { it.isNullOrBlank() }.joinToString(" · ")
