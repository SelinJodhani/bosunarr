package app.bosunarr.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The 8 dp spacing scale (docs/DESIGN.md "Spacing"). Screens use these, not ad-hoc numbers. */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Horizontal screen margin on phones; [screenMargin] picks the right one for the window. */
    val screen = 16.dp
    /** Horizontal screen margin on medium and wider windows. */
    val screenWide = 24.dp
    /** Gap between sections. */
    val section = 24.dp
    /** Gap between cards in a column or grid. */
    val cardGap = 12.dp
    /** Gap between the items of a segmented group (Pixel Settings style). */
    val segmentGap = 2.dp

    /** Bottom content padding that keeps the last row clear of an extended FAB (56 dp + 16 dp margins). */
    val fabClearance = 88.dp

    /** Content never gets wider than this on tablets / landscape (cards keep a readable line length). */
    val maxContentWidth = 840.dp
    /** Max width of two-column layouts (Home's cards on expanded windows). */
    val maxContentWidthWide = 1200.dp
}

/** Named shapes (docs/DESIGN.md "Shape"). */
object AppShapes {
    /** Cards and section containers. */
    val card = RoundedCornerShape(24.dp)
    /** Tiles inside a card (16 dp inside a 24 dp card with 8–16 dp gutters, so the curves nest). */
    val inner = RoundedCornerShape(16.dp)
    /** Posters and artwork. */
    val poster = RoundedCornerShape(16.dp)
    /** Chips, pills, status labels. */
    val pill = CircleShape
    /** Outer corners of a segmented group. */
    val segmentOuter = 24.dp
    /** Inner corners between segmented items. */
    val segmentInner = 4.dp
}

/** M3 shape scale, a little rounder than the baseline (Expressive). */
val AppShapeScheme = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Width of the app window in dp (follows resizing, split screen and folding). */
@Composable
fun windowWidth(): Dp {
    val px = LocalWindowInfo.current.containerSize.width
    return with(LocalDensity.current) { px.toDp() }
}

/** Medium or wider window (≥ 600 dp): tablets, unfolded foldables, most landscape phones. */
@Composable
fun isWideWindow(): Boolean = windowWidth() >= 600.dp

/** Horizontal screen margin for the current window: 16 dp on phones, 24 dp on medium and wider. */
@Composable
fun screenMargin(): Dp = if (isWideWindow()) Spacing.screenWide else Spacing.screen
