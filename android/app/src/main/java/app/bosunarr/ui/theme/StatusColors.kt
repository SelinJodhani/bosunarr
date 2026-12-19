package app.bosunarr.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** One status colour role, shaped like the scheme's own roles: a colour for icons/text, plus a container pair. */
@Immutable
data class StatusRole(val color: Color, val onColor: Color, val container: Color, val onContainer: Color)

/**
 * Status colours (service online, warnings, errors, info, seeding torrents), defined once for the whole app.
 * Online / warning / seeding are fixed hues nudged towards the current primary colour (like Material's
 * "harmonize"), so they sit well with any wallpaper; error and info are the scheme's own roles.
 * Read with `MaterialTheme.statusColors`; never hard-code a status hex in a screen.
 */
@Immutable
data class StatusColors(
    val online: StatusRole,
    val warning: StatusRole,
    val error: StatusRole,
    val info: StatusRole,
    val seeding: StatusRole,
)

private val OnlineLight = StatusRole(Color(0xFF1E7B34), Color(0xFFFFFFFF), Color(0xFFB7F1BF), Color(0xFF00210A))
private val OnlineDark = StatusRole(Color(0xFF7BD88F), Color(0xFF00391A), Color(0xFF005226), Color(0xFF96F7A9))
private val WarningLight = StatusRole(Color(0xFF8A5A00), Color(0xFFFFFFFF), Color(0xFFFFDDB0), Color(0xFF2B1700))
private val WarningDark = StatusRole(Color(0xFFFFC56B), Color(0xFF462A00), Color(0xFF643F00), Color(0xFFFFDDB0))
private val SeedingLight = StatusRole(Color(0xFF006A60), Color(0xFFFFFFFF), Color(0xFF9EF2E3), Color(0xFF00201C))
private val SeedingDark = StatusRole(Color(0xFF82D5C8), Color(0xFF003731), Color(0xFF005048), Color(0xFF9EF2E3))

/** Status colours for [scheme]: fixed roles harmonised to its primary, error/info taken from the scheme. */
fun statusColorsFor(scheme: ColorScheme, dark: Boolean): StatusColors {
    val source = scheme.primary
    fun StatusRole.harmonized() = StatusRole(color.harmonizeWith(source), onColor, container.harmonizeWith(source), onContainer.harmonizeWith(source))
    return StatusColors(
        online = (if (dark) OnlineDark else OnlineLight).harmonized(),
        warning = (if (dark) WarningDark else WarningLight).harmonized(),
        error = StatusRole(scheme.error, scheme.onError, scheme.errorContainer, scheme.onErrorContainer),
        info = StatusRole(scheme.primary, scheme.onPrimary, scheme.primaryContainer, scheme.onPrimaryContainer),
        seeding = (if (dark) SeedingDark else SeedingLight).harmonized(),
    )
}

/**
 * Rotates this colour's hue towards [source] by half the difference, at most 15° (Material's harmonize rule),
 * keeping its saturation and lightness, so a green stays a recognisable green.
 */
internal fun Color.harmonizeWith(source: Color): Color {
    val c = FloatArray(3)
    val s = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), c)
    ColorUtils.colorToHSL(source.toArgb(), s)
    // Signed shortest hue distance, in -180..180.
    val diff = ((s[0] - c[0] + 540f) % 360f) - 180f
    val rotation = sign(diff) * min(abs(diff) * 0.5f, 15f)
    c[0] = (c[0] + rotation + 360f) % 360f
    return Color(ColorUtils.HSLToColor(c)).copy(alpha = alpha)
}

val LocalStatusColors = staticCompositionLocalOf { statusColorsFor(BrandLight, dark = false) }

/** The app's status colour roles (see [StatusColors]). */
val MaterialTheme.statusColors: StatusColors
    @Composable @ReadOnlyComposable get() = LocalStatusColors.current
