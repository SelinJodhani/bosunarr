package app.bosunarr.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.data.ServiceConfig
import app.bosunarr.ui.common.ServiceStatus
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.StatusRole
import app.bosunarr.ui.theme.caption
import app.bosunarr.ui.theme.chipLabel
import app.bosunarr.ui.theme.statusColors

/** Which status colour role a [StatusPill] (or anything else showing a state) uses. */
enum class StatusKind { Online, Warning, Error, Info, Seeding, Neutral }

/** The theme role for [kind], or null for [StatusKind.Neutral]. */
@Composable
fun statusRole(kind: StatusKind): StatusRole? {
    val s = MaterialTheme.statusColors
    return when (kind) {
        StatusKind.Online -> s.online
        StatusKind.Warning -> s.warning
        StatusKind.Error -> s.error
        StatusKind.Info -> s.info
        StatusKind.Seeding -> s.seeding
        StatusKind.Neutral -> null
    }
}

/**
 * Status chip ("Everything's running", "3 downloading", "Seeding"): 32 dp tall, fully rounded, 13 sp SemiBold.
 * A status [kind] draws on that role's container (only for problems, or the one "all good" chip on Home);
 * [StatusKind.Neutral] is a quiet surfaceContainer chip in onSurfaceVariant.
 */
@Composable
fun StatusPill(text: String, kind: StatusKind, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    val role = statusRole(kind)
    val cs = MaterialTheme.colorScheme
    val container = role?.container ?: cs.surfaceContainer
    // Mockup: text in the role colour on its container (ok/warn), onSurfaceVariant on neutral.
    val content = role?.color ?: cs.onSurfaceVariant
    val body: @Composable () -> Unit = {
        Row(
            Modifier.heightIn(min = 32.dp).padding(start = if (icon != null) Spacing.tileGap else Spacing.m, end = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.tight))
            }
            Text(text, style = MaterialTheme.typography.chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (onClick != null) {
        // A tappable pill takes the same 32 dp in the layout as a plain one. Material would otherwise reserve a 48 dp
        // box around it, which pushes it 8 dp off the line of the pills beside it and triples the gap between
        // wrapped lines (Home's status row). The touch target is still at least 48 dp: Compose extends the hit area
        // of small clickables on its own.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Surface(onClick = onClick, color = container, contentColor = content, shape = AppShapes.pill, modifier = modifier, content = body)
        }
    } else Surface(color = container, contentColor = content, shape = AppShapes.pill, modifier = modifier, content = body)
}

/** Something wrong with a service that its Home tile should flag (healthy services show no badge at all). */
data class TileNote(val text: String, val kind: StatusKind)

/**
 * Home's app-icon tile for a service (docs/design/home-directions.html, phone A `.sv`): the service's 56 dp
 * [ServiceIcon] with its name below in 12 sp. Healthy is silent. Only when something is wrong does a small
 * 18 dp badge appear on the icon's top-end corner, in the warning (or error, when unreachable) role, cut out of
 * the background with a 2 dp ring. TalkBack reads "Sonarr, can't reach" / "Sonarr, online".
 */
@Composable
fun ServiceTile(service: ServiceConfig, status: ServiceStatus?, onClick: () -> Unit, modifier: Modifier = Modifier, note: TileNote? = null) {
    val problem: TileNote? = when {
        status?.ok == false -> TileNote("Can't reach", StatusKind.Error)
        else -> note
    }
    val badgeRole = problem?.let { statusRole(it.kind) }
    val spoken = when {
        problem != null -> "${service.name}, ${problem.text.lowercase()}"
        status?.ok == true -> "${service.name}, online"
        else -> service.name
    }
    Column(
        modifier
            .widthIn(min = 64.dp)
            .clip(AppShapes.inner)
            .clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button }
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.tight),
    ) {
        Box {
            ServiceIcon(service.serviceType, size = AppSizes.appTile)
            if (badgeRole != null) {
                val bg = MaterialTheme.colorScheme.background
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(22.dp)
                        .clip(AppShapes.pill).background(bg).padding(2.dp)
                        .clip(AppShapes.pill).background(badgeRole.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PriorityHigh, null, tint = badgeRole.color, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(
            service.name,
            style = MaterialTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 72.dp),
        )
    }
}
