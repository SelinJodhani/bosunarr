package app.bosunarr.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import app.bosunarr.data.ServiceConfig
import app.bosunarr.ui.common.rememberServiceImageRequest
import app.bosunarr.ui.theme.AppSizes
import coil3.compose.AsyncImage

/**
 * A person: circular, [size] (40 dp in rows), showing their profile picture from [service] ([imagePath], loaded
 * with that service's auth) over a monogram. The monogram (first letter on a container colour picked from the
 * name, see [avatarSlot]) shows while the picture loads, when it fails, and when there is none. Decorative: the
 * row around it carries the name.
 */
@Composable
fun PersonAvatar(
    name: String?,
    modifier: Modifier = Modifier,
    service: ServiceConfig? = null,
    imagePath: String? = null,
    size: Dp = AppSizes.rowLeading,
) {
    val cs = MaterialTheme.colorScheme
    val (container, content) = when (avatarSlot(name)) {
        0 -> cs.primaryContainer to cs.onPrimaryContainer
        1 -> cs.secondaryContainer to cs.onSecondaryContainer
        else -> cs.tertiaryContainer to cs.onTertiaryContainer
    }
    // About 45 % of the circle, fixed to the circle (not the font scale) so the letter never overflows it.
    val letterSize = with(LocalDensity.current) { (size * 0.45f).toSp() }
    val request = rememberServiceImageRequest(service, imagePath)
    Box(modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Text(monogram(name), color = content, fontSize = letterSize, fontWeight = FontWeight.Medium, maxLines = 1)
        if (request != null) {
            // Transparent until loaded and on error, so the monogram stays visible underneath.
            AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}
