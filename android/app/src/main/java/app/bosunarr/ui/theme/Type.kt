package app.bosunarr.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import app.bosunarr.R

/*
 * Google Sans Flex, downloaded through Google Play services' font provider (cached system-wide, nothing bundled).
 * Roboto Flex is the second choice; without Play services, or offline on first run, text simply stays in the
 * system font. Text first renders in the fallback and switches when the download lands (async loading).
 */
private val FontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

private val GoogleSansFlex = GoogleFont("Google Sans Flex")
private val RobotoFlex = GoogleFont("Roboto Flex")

private val Weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

val AppFontFamily: FontFamily = FontFamily(
    Weights.map { w -> Font(googleFont = GoogleSansFlex, fontProvider = FontProvider, weight = w) } +
        Weights.map { w -> Font(googleFont = RobotoFlex, fontProvider = FontProvider, weight = w) },
)

private val Base = Typography()

private fun TextStyle.inApp() = copy(fontFamily = AppFontFamily)

/** The M3 type scale in the app font. Emphasized variants: [emphasized]. Numbers: [tabular]. */
val AppTypography: Typography = Base.copy(
    displayLarge = Base.displayLarge.inApp(),
    displayMedium = Base.displayMedium.inApp(),
    displaySmall = Base.displaySmall.inApp(),
    headlineLarge = Base.headlineLarge.inApp(),
    headlineMedium = Base.headlineMedium.inApp(),
    headlineSmall = Base.headlineSmall.inApp(),
    titleLarge = Base.titleLarge.inApp(),
    titleMedium = Base.titleMedium.inApp(),
    titleSmall = Base.titleSmall.inApp(),
    bodyLarge = Base.bodyLarge.inApp(),
    bodyMedium = Base.bodyMedium.inApp(),
    bodySmall = Base.bodySmall.inApp(),
    labelLarge = Base.labelLarge.inApp(),
    labelMedium = Base.labelMedium.inApp(),
    labelSmall = Base.labelSmall.inApp(),
)

/**
 * The M3 Expressive *emphasized* version of a style: same size, one step heavier (Regular → Medium,
 * Medium → Bold). Use for headlines, key numbers and selected states, e.g.
 * `MaterialTheme.typography.headlineMedium.emphasized()`.
 */
fun TextStyle.emphasized(): TextStyle {
    val w = fontWeight?.weight ?: FontWeight.Normal.weight
    return copy(fontWeight = if (w >= FontWeight.Medium.weight) FontWeight.Bold else FontWeight.Medium)
}

/** Tabular (fixed-width) figures, so changing numbers (speeds, counts) don't jiggle. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/*
 * Named roles of the approved "Calm control centre" mockups (docs/design/a-style.css; CSS px = sp). Screens use
 * these instead of picking sizes: `MaterialTheme.typography.screenTitle`.
 */

/** Big screen titles ("Library", "Settings"): 32 sp Regular, slightly tight. */
val Typography.screenTitle: TextStyle
    get() = headlineLarge.copy(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.5).sp)

/** Home greeting ("Good evening, Selin"): 34 sp Regular. */
val Typography.greeting: TextStyle
    get() = headlineLarge.copy(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.6).sp)

/** Service screen name next to its icon: 28 sp Regular. */
val Typography.serviceTitle: TextStyle
    get() = headlineMedium.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.4).sp)

/** Detail screen title (movie, show, album): 26 sp Medium. */
val Typography.detailTitle: TextStyle
    get() = headlineSmall.copy(fontSize = 26.sp, lineHeight = 29.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.4).sp)

/** Pixel-Settings section label above a group ("Your server"): 14 sp SemiBold, drawn in primary. */
val Typography.groupLabel: TextStyle
    get() = titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)

/** Content section title with a link ("Services · All 11", "Up next"), and card headers: 16 sp SemiBold. */
val Typography.sectionTitle: TextStyle
    get() = titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)

/** Row title in groups and lists: 15 sp Medium. */
val Typography.rowTitle: TextStyle
    get() = titleMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)

/** Row meta / status line: 13 sp Regular with tabular figures (draw in onSurfaceVariant). */
val Typography.rowMeta: TextStyle
    get() = bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp, fontFeatureSettings = "tnum")

/** Poster caption title: 13 sp Medium. */
val Typography.posterTitle: TextStyle
    get() = labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)

/** Poster caption meta, stat labels, app-tile names: 12 sp. */
val Typography.caption: TextStyle
    get() = labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp, fontFeatureSettings = "tnum")

/** Big numbers in stat tiles: 24 sp Medium, tabular. */
val Typography.statValue: TextStyle
    get() = headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp, fontFeatureSettings = "tnum")

/** Chip and button labels: 13–14 sp SemiBold. */
val Typography.chipLabel: TextStyle
    get() = labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
