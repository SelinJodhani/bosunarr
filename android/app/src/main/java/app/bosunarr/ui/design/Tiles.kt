package app.bosunarr.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.data.ServiceCategory
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.ui.common.ServiceStatus
import app.bosunarr.ui.settings.ServiceBadge
import app.bosunarr.ui.settings.serviceLogo
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.StatusRole
import app.bosunarr.ui.theme.emphasized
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

/** Small rounded status label ("All 11 online", "2 offline", "Seeding") on the role's container colour. */
@Composable
fun StatusPill(text: String, kind: StatusKind, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val role = statusRole(kind)
    Surface(
        color = role?.container ?: MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = role?.onContainer ?: MaterialTheme.colorScheme.onSurfaceVariant,
        shape = AppShapes.pill,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(start = if (icon != null) Spacing.s else Spacing.m, end = Spacing.m, top = Spacing.xs + 1.dp, bottom = Spacing.xs + 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(Spacing.xs + 2.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge.emphasized(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * A service's logo inside an expressive shape, one shape per kind of service (media managers a 9-sided cookie,
 * download clients a clover, media servers a sun…), like the device icons in Google Home.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServiceGlyph(type: ServiceType?, modifier: Modifier = Modifier, size: Dp = 44.dp, container: Color = MaterialTheme.colorScheme.surfaceContainerLowest) {
    val shape = when (type?.category) {
        ServiceCategory.Media -> MaterialShapes.Cookie9Sided.toShape()
        ServiceCategory.Downloads -> MaterialShapes.Clover4Leaf.toShape()
        ServiceCategory.Server -> MaterialShapes.Sunny.toShape()
        ServiceCategory.Requests -> MaterialShapes.Cookie6Sided.toShape()
        ServiceCategory.Indexers, ServiceCategory.Subtitles -> MaterialShapes.Cookie4Sided.toShape()
        else -> CircleShape
    }
    val logo = serviceLogo(type)
    Box(modifier.size(size).clip(shape).background(container), contentAlignment = Alignment.Center) {
        if (logo != null) Image(painterResource(logo), contentDescription = null, modifier = Modifier.size(size * 0.54f))
        else ServiceBadge(type, size = size * 0.66f)
    }
}

/** Something wrong with a service that its Home tile should say (healthy services show no status at all). */
data class TileNote(val text: String, val kind: StatusKind)

/**
 * Google-Home-style device tile for a service: the service's own (brand-coloured) logo in its shape and the name.
 * Healthy is calm: a quiet surfaceContainerHigh tile with the name only. Only when something is wrong does the
 * tile get a status line and tint with that status role: unreachable (error), or [note] (a warning, an update
 * in progress…). TalkBack reads "Sonarr, can't reach" / "Sonarr, online".
 */
@Composable
fun ServiceTile(service: ServiceConfig, status: ServiceStatus?, onClick: () -> Unit, modifier: Modifier = Modifier, note: TileNote? = null) {
    val cs = MaterialTheme.colorScheme
    val problem: TileNote? = when {
        status?.ok == false -> TileNote("Can't reach", StatusKind.Error)
        else -> note
    }
    val role = problem?.let { statusRole(it.kind) }
    val container by animateColorAsState(role?.container ?: cs.surfaceContainerHigh, label = "serviceTile")
    val content = role?.onContainer ?: cs.onSurface
    val spoken = when {
        problem != null -> "${service.name}, ${problem.text.lowercase()}"
        status?.ok == true -> "${service.name}, online"
        else -> service.name
    }
    Surface(
        onClick = onClick,
        shape = AppShapes.card,
        color = container,
        contentColor = content,
        modifier = modifier.heightIn(min = 72.dp),
    ) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = spoken }.padding(start = Spacing.m, end = Spacing.l, top = Spacing.m, bottom = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The logo keeps its brand colours on a neutral shape that lifts off the tile (tinted or not).
            ServiceGlyph(service.serviceType, size = 44.dp, container = cs.surfaceContainerLowest)
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text(service.name, style = MaterialTheme.typography.titleSmall.emphasized(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (problem != null && role != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(role.color))
                        Spacer(Modifier.width(6.dp))
                        Text(problem.text, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
