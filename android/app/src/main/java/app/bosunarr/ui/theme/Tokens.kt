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
    /** Small gap from the mockups (6 dp): icon to label inside a chip, artwork to its caption, status dot to text. */
    val tight = 6.dp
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

    /** Vertical padding inside a segmented row (14 dp × 16 dp, docs/design/a-screens.html `.it`). */
    val rowVertical = 14.dp
    /** Gap between a row's leading icon / thumbnail and its text. */
    val rowIconGap = 14.dp
    /** Inset of screen titles, the greeting and carousels in the mockups (20 dp). */
    val titleInset = 20.dp
    /** Gap between app-icon tiles and between poster columns (mockup `.svcs{gap:10px}`, `.grid{gap:12px 10px}`). */
    val tileGap = 10.dp
    /** Inner side padding of the search pill, and the gap above a detail hero's actions (18 dp in the mockups). */
    val fieldInset = 18.dp
    /** Padding inside stat tiles (12 dp × 14 dp). */
    val tileVertical = 12.dp
    val tileHorizontal = 14.dp

    /** Bottom content padding that keeps the last row clear of an extended FAB (56 dp + 16 dp margins). */
    val fabClearance = 88.dp

    /** Content never gets wider than this on tablets / landscape (cards keep a readable line length). */
    val maxContentWidth = 840.dp
    /** Max width of two-column layouts (Home's cards on expanded windows). */
    val maxContentWidthWide = 1200.dp
}

/** Named shapes (docs/DESIGN.md "Shape"; sizes from docs/design/a-style.css). */
object AppShapes {
    /** Cards and section containers (a single-segment group). */
    val card = RoundedCornerShape(22.dp)
    /** Feature cards on Home ("Downloading"). */
    val featureCard = RoundedCornerShape(28.dp)
    /** Stat tiles. */
    val tile = RoundedCornerShape(20.dp)
    /** Tiles inside a card (16 dp inside a 22–28 dp card, so the curves nest). */
    val inner = RoundedCornerShape(16.dp)
    /** Posters and artwork. */
    val poster = RoundedCornerShape(14.dp)
    /** Poster thumbnails in rows (40 × 56). */
    val thumb = RoundedCornerShape(8.dp)
    /** Poster thumbnails on Home's Downloading card (44 × 64). */
    val thumbLarge = RoundedCornerShape(10.dp)
    /** Square app-icon tiles (56 dp → 18 dp corners). */
    val appTile = RoundedCornerShape(18.dp)
    /** Filter chips. */
    val chip = RoundedCornerShape(10.dp)
    /** Chips, pills, status labels, the search field. */
    val pill = CircleShape
    /** Outer corners of a segmented group. */
    val segmentOuter = 22.dp
    /** Inner corners between segmented items. */
    val segmentInner = 6.dp
}

/** Fixed sizes from the approved mockups (docs/design/a-style.css, a-screens.html). */
object AppSizes {
    /** Leading circle icon in rows. */
    val rowLeading = 40.dp
    /** Poster thumbnail in rows: 40 × 56. */
    val thumbWidth = 40.dp
    val thumbHeight = 56.dp
    /** Poster thumbnail on Home's Downloading card: 44 × 64. */
    val thumbLargeWidth = 44.dp
    val thumbLargeHeight = 64.dp
    /** Home's "Up next" posters: 112 × 168. */
    val upNextWidth = 112.dp
    val upNextHeight = 168.dp
    /** Detail screens: poster 104 × 156 over a 300 dp backdrop. */
    val detailPosterWidth = 104.dp
    val detailPosterHeight = 156.dp
    val detailBackdrop = 300.dp
    /** App-icon tiles (Home, service header). */
    val appTile = 56.dp
    /** Round icon buttons in title rows. */
    val iconButton = 44.dp
    /** Search field height. */
    val searchField = 52.dp
    /** Thin progress bars. */
    val progressThin = 4.dp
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
