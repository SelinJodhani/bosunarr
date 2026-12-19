package app.bosunarr.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.navigation.NavController
import androidx.compose.ui.unit.Dp
import app.bosunarr.ui.design.ScreenScaffold
import app.bosunarr.ui.theme.Spacing

/**
 * State of the collapsing (large) top app bar of the enclosing [ScreenScaffold], or null when it uses the small bar.
 * Pull-to-refresh containers read it (see [expandTopBarFirst]) so a downward drag re-expands the bar before it
 * starts pulling the refresh indicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
val LocalCollapsingTopBar = compositionLocalOf<TopAppBarState?> { null }

/** State of the enclosing [ScreenScaffold]'s top bar (small or large), e.g. to tint tabs with it on scroll. */
@OptIn(ExperimentalMaterial3Api::class)
val LocalTopBarState = compositionLocalOf<TopAppBarState?> { null }

/**
 * The standard screen frame. Same as [ScreenScaffold] (the design-system name); kept so existing screens don't
 * change. [large] for tab roots, small bar with [subtitle] / [titleIcon] for details.
 */
@Composable
fun AppScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    large: Boolean = false,
    /** Optional icon before the title of the small bar (e.g. a service logo). */
    titleIcon: (@Composable () -> Unit)? = null,
    /** See [ScreenScaffold]: the bar title only appears once content scrolls under it. */
    titleOnScroll: Boolean = false,
    /** See [ScreenScaffold]: centred readable width by default, [Dp.Unspecified] for full-width layouts. */
    contentMaxWidth: Dp = Spacing.maxContentWidth,
    content: @Composable (PaddingValues) -> Unit,
) = ScreenScaffold(
    titleOnScroll = titleOnScroll,
    contentMaxWidth = contentMaxWidth,
    title = title,
    modifier = modifier,
    subtitle = subtitle,
    onBack = onBack,
    actions = actions,
    floatingActionButton = floatingActionButton,
    large = large,
    titleIcon = titleIcon,
    content = content,
)

/**
 * For content inside a pull-to-refresh container under a large top bar: a downward drag that reaches the top
 * of the list first re-expands the bar, and only then pulls the refresh indicator. Apply it *inside* the
 * pull-to-refresh box (between it and the scrolling content). No-op under a small bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.expandTopBarFirst(): Modifier {
    val state = LocalCollapsingTopBar.current ?: return this
    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || state.heightOffset >= 0f) return Offset.Zero
                val old = state.heightOffset
                state.heightOffset = (old + available.y).coerceAtMost(0f)
                return Offset(0f, state.heightOffset - old)
            }
        }
    }
    return this.nestedScroll(connection)
}

/** Back that never pops the last screen (avoids a blank NavHost on double taps). */
fun NavController.back() {
    if (previousBackStackEntry != null) popBackStack()
}
