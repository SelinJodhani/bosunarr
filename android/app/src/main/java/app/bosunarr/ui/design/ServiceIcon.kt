package app.bosunarr.ui.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.R
import app.bosunarr.data.ServiceType
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Bosunarr's own service icon family (docs/design/icons.html, Option 1 "Tonal", approved): a rounded square
 * (corners ≈ 1/3 of its size) tinted from the service's ServiceType.color, with a filled, rounded Material Symbol
 * saying what the service does. Every screen, picker and onboarding step draws services with [ServiceIcon].
 */

/** The Material Symbols Rounded (FILL 1) glyph for [type]: what the service does, not its brand logo. */
@DrawableRes
fun serviceGlyph(type: ServiceType?): Int = when (type) {
    ServiceType.Sonarr -> R.drawable.ic_svc_live_tv
    ServiceType.Radarr -> R.drawable.ic_svc_movie
    ServiceType.Lidarr -> R.drawable.ic_svc_music_note
    ServiceType.Prowlarr -> R.drawable.ic_svc_travel_explore
    ServiceType.Bazarr -> R.drawable.ic_svc_subtitles
    ServiceType.Jellyseerr, ServiceType.Overseerr -> R.drawable.ic_svc_bookmark_add
    ServiceType.QBittorrent -> R.drawable.ic_svc_swap_vert
    ServiceType.Transmission -> R.drawable.ic_svc_sync_alt
    ServiceType.Deluge -> R.drawable.ic_svc_water_drop
    ServiceType.Sabnzbd -> R.drawable.ic_svc_inventory_2
    ServiceType.Nzbget -> R.drawable.ic_svc_archive
    ServiceType.Jellyfin -> R.drawable.ic_svc_play_circle
    ServiceType.Plex -> R.drawable.ic_svc_play_arrow
    ServiceType.Emby -> R.drawable.ic_svc_smart_display
    ServiceType.Jellystat -> R.drawable.ic_svc_insights
    ServiceType.Tautulli -> R.drawable.ic_svc_bar_chart
    ServiceType.Wizarr -> R.drawable.ic_svc_person_add
    ServiceType.Cleanuparr -> R.drawable.ic_svc_cleaning_services
    ServiceType.Tdarr -> R.drawable.ic_svc_movie_edit
    ServiceType.Autobrr -> R.drawable.ic_svc_bolt
    ServiceType.Maintainerr -> R.drawable.ic_svc_auto_delete
    ServiceType.Whisparr -> R.drawable.ic_svc_explicit
    ServiceType.Server, null -> R.drawable.ic_svc_dns
}

/** Container + glyph colour of a service icon. */
@Immutable
data class ServiceIconColors(val container: Color, val glyph: Color)

/** Neutral brand for unknown services (the Server grey-blue). */
private val UnknownBrand = Color(0xFF7C8DA6)
/** Dark-theme background the dark tint is mixed towards (icons.html: #0E1514). */
private val DarkMix = Color(0xFF0E1514)

/** 0–255 channels of [c]. */
private fun channels(c: Color): IntArray = intArrayOf((c.red * 255f).roundToInt(), (c.green * 255f).roundToInt(), (c.blue * 255f).roundToInt())

/** Linear mix of [a] towards [b] by [t] per 0–255 channel, in doubles and rounded exactly like icons.html's `mix()`. */
private fun mix(a: Color, b: Color, t: Double): Color {
    val x = channels(a)
    val y = channels(b)
    // JS Math.round rounds .5 up; floor(v + 0.5) does the same for these non-negative values.
    fun ch(i: Int) = floor(x[i] * (1 - t) + y[i] * t + 0.5).toInt().coerceIn(0, 255)
    return Color(ch(0), ch(1), ch(2))
}

/**
 * The tonal colours for a brand colour, exactly as docs/design/icons.html computes them:
 * light container = mix(brand, white, 0.80), glyph = mix(brand, black, 0.45 if the brand's average RGB > 150
 * else 0.15); dark container = mix(brand, #0E1514, 0.72), glyph = mix(brand, white, 0.35).
 */
fun serviceIconColors(brand: Color, dark: Boolean): ServiceIconColors =
    if (dark) {
        ServiceIconColors(container = mix(brand, DarkMix, 0.72), glyph = mix(brand, Color.White, 0.35))
    } else {
        val avg = channels(brand).sum() / 3.0
        ServiceIconColors(container = mix(brand, Color.White, 0.80), glyph = mix(brand, Color.Black, if (avg > 150) 0.45 else 0.15))
    }

/** Tonal colours of [type]'s icon in the current theme (light or dark by the surface's luminance). */
@Composable
fun serviceIconColors(type: ServiceType?): ServiceIconColors {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val brand = type?.color ?: UnknownBrand
    return remember(brand, dark) { serviceIconColors(brand, dark) }
}

/**
 * A service's icon: [size] rounded square (corners size / 3) in its tonal container, with its glyph at ~53 % of
 * the size (icons.html: 32 on 60). Decorative: the service name is always shown or spoken next to it.
 */
@Composable
fun ServiceIcon(type: ServiceType?, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val colors = serviceIconColors(type)
    Box(
        modifier.size(size).clip(RoundedCornerShape(size / 3)).background(colors.container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(serviceGlyph(type)), contentDescription = null, tint = colors.glyph, modifier = Modifier.size(size * 0.54f))
    }
}
