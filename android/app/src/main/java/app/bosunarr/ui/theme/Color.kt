package app.bosunarr.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Branded fallback for Android 10–11 (no wallpaper colours): the deep-teal tonal scheme of the approved mockups
 * (docs/design/a-style.css). On Android 12+ the wallpaper's dynamic scheme is used instead.
 * Surface roles map to the mockups' calm layers: background (--bg), surfaceContainerLow (--s1, groups),
 * surfaceContainer (--s2, chips/fields/nav), surfaceContainerHigh (--s3, row icon circles, tracks).
 */

/** The launcher icon's violet background, for the in-app mark (ui/common/AppMark.kt). */
val BrandMarkGradient: List<Color> = listOf(Color(0xFF5B45A8), Color(0xFF3B2A7A), Color(0xFF22184D))

/** Brand colour for unknown service types in the tonal icon family (the Server grey-blue). */
val ServiceIconUnknownBrand = Color(0xFF7C8DA6)

/** Dark background the dark-theme service icon tint mixes towards (docs/design/icons.html: #0E1514). */
val ServiceIconDarkMix = Color(0xFF0E1514)

internal val BrandLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF00696B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF9CF1F0),
    onPrimaryContainer = Color(0xFF002020),
    inversePrimary = Color(0xFF80D5D4),
    secondary = Color(0xFF4A6363),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E7),
    onSecondaryContainer = Color(0xFF051F1F),
    tertiary = Color(0xFF4B607C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD3E4FF),
    onTertiaryContainer = Color(0xFF041C35),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6FAF9),
    onBackground = Color(0xFF161D1C),
    surface = Color(0xFFF6FAF9),
    onSurface = Color(0xFF161D1C),
    surfaceVariant = Color(0xFFDAE5E3),
    onSurfaceVariant = Color(0xFF3F4947),
    surfaceTint = Color(0xFF00696B),
    inverseSurface = Color(0xFF2B3231),
    inverseOnSurface = Color(0xFFECF2F0),
    outline = Color(0xFF6F7977),
    outlineVariant = Color(0xFFBEC9C7),
    surfaceBright = Color(0xFFF6FAF9),
    surfaceDim = Color(0xFFD5DBDA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF5F3),
    surfaceContainer = Color(0xFFE8EFED),
    surfaceContainerHigh = Color(0xFFE2E9E7),
    surfaceContainerHighest = Color(0xFFDCE3E2),
)

internal val BrandDark: ColorScheme = darkColorScheme(
    primary = Color(0xFF80D5D4),
    onPrimary = Color(0xFF003738),
    primaryContainer = Color(0xFF004F51),
    onPrimaryContainer = Color(0xFF9CF1F0),
    inversePrimary = Color(0xFF00696B),
    secondary = Color(0xFFB0CCCB),
    onSecondary = Color(0xFF1B3534),
    secondaryContainer = Color(0xFF324B4B),
    onSecondaryContainer = Color(0xFFCCE8E7),
    tertiary = Color(0xFFB3C8E8),
    onTertiary = Color(0xFF1C314B),
    tertiaryContainer = Color(0xFF334863),
    onTertiaryContainer = Color(0xFFD3E4FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1514),
    onBackground = Color(0xFFDDE4E2),
    surface = Color(0xFF0E1514),
    onSurface = Color(0xFFDDE4E2),
    surfaceVariant = Color(0xFF3F4947),
    onSurfaceVariant = Color(0xFFBEC9C7),
    surfaceTint = Color(0xFF80D5D4),
    inverseSurface = Color(0xFFDDE4E2),
    inverseOnSurface = Color(0xFF2B3231),
    outline = Color(0xFF889391),
    outlineVariant = Color(0xFF3F4947),
    surfaceBright = Color(0xFF343B3A),
    surfaceDim = Color(0xFF0E1514),
    surfaceContainerLowest = Color(0xFF090F0F),
    surfaceContainerLow = Color(0xFF161D1C),
    surfaceContainer = Color(0xFF1A2120),
    surfaceContainerHigh = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF2F3635),
)
