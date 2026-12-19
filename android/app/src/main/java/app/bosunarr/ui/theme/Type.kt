package app.bosunarr.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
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
