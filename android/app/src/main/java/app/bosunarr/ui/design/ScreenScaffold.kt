package app.bosunarr.ui.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.Dp
import app.bosunarr.ui.theme.Spacing
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.common.LocalCollapsingTopBar
import app.bosunarr.ui.common.LocalTopBarState
import app.bosunarr.ui.theme.screenTitle

/**
 * The one screen frame every screen uses (docs/DESIGN.md "App shell"):
 * - [large] (tab roots): a large flexible top bar with an optional [subtitle] line that collapses into the small
 *   bar as content scrolls.
 * - otherwise (details): a small bar with title + [subtitle], an optional [titleIcon] (e.g. a service logo) and a
 *   back arrow when [onBack] is set.
 * Back sits at the start, [actions] (most important first, overflow last) at the end, in the same place everywhere.
 * The bar tints when content scrolls under it. Window insets are handled by the app frame + this scaffold;
 * [content] gets the padding to apply.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    large: Boolean = false,
    titleIcon: (@Composable () -> Unit)? = null,
    /** Small bar only: hide the title until content scrolls under the bar (the screen draws its own big header). */
    titleOnScroll: Boolean = false,
    /**
     * Single-pane screens keep a readable width on tablets and landscape: the content is centred and at most this
     * wide. Pass [Dp.Unspecified] for screens that lay themselves out across the window (two panes, poster grids).
     */
    contentMaxWidth: Dp = Spacing.maxContentWidth,
    content: @Composable (PaddingValues) -> Unit,
) {
    val barState = rememberTopAppBarState()
    val scroll = if (large) TopAppBarDefaults.exitUntilCollapsedScrollBehavior(barState) else TopAppBarDefaults.pinnedScrollBehavior(barState)
    val navIcon = @Composable {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
    }
    val titleText = @Composable {
        // The bar provides a large style when expanded and a small one when collapsed. The expanded title becomes the
        // mockups' calm 32 sp Regular screen title ("Library", "Settings"); the collapsed one keeps the bar's style.
        val provided = LocalTextStyle.current
        val expanded = provided.fontSize.isSp && provided.fontSize.value >= 24f
        Text(
            title,
            style = if (expanded) MaterialTheme.typography.screenTitle else provided,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            if (large) {
                if (subtitle != null) {
                    LargeFlexibleTopAppBar(
                        title = titleText,
                        subtitle = {
                            Text(subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        navigationIcon = navIcon,
                        actions = actions,
                        scrollBehavior = scroll,
                    )
                } else {
                    LargeFlexibleTopAppBar(
                        title = titleText,
                        navigationIcon = navIcon,
                        actions = actions,
                        scrollBehavior = scroll,
                    )
                }
            } else {
                TopAppBar(
                    title = {
                        // titleOnScroll: the screen shows its own big header (service screens), so the bar's title only
                        // fades in once content has scrolled under the bar.
                        val shown = !titleOnScroll || barState.overlappedFraction > 0.01f
                        val alpha by animateFloatAsState(if (shown) 1f else 0f, label = "barTitle")
                        Row(Modifier.alpha(alpha), verticalAlignment = Alignment.CenterVertically) {
                            if (titleIcon != null) {
                                titleIcon()
                                Spacer(Modifier.width(Spacing.m))
                            }
                            Column {
                                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    },
                    navigationIcon = navIcon,
                    actions = actions,
                    scrollBehavior = scroll,
                )
            }
        },
        floatingActionButton = floatingActionButton,
    ) { padding ->
        CompositionLocalProvider(LocalCollapsingTopBar provides if (large) barState else null, LocalTopBarState provides barState) {
            if (contentMaxWidth == Dp.Unspecified) content(padding)
            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = contentMaxWidth).fillMaxWidth().fillMaxHeight()) { content(padding) }
            }
        }
    }
}
