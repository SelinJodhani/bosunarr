package app.bosunarr.ui.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import app.bosunarr.ui.theme.windowWidth

/* ================================================================ widths */

/** Expanded window (≥ 840 dp): big tablets, desktop windows. Two panes side by side. */
@Composable
fun isExpandedWindow(): Boolean = windowWidth() >= 840.dp

/** Centres [content] at a readable [maxWidth] (840 dp) on wide windows; full width on phones. */
@Composable
fun CenteredContent(modifier: Modifier = Modifier, maxWidth: Dp = Spacing.maxContentWidth, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth(), content = content)
    }
}

/* ================================================================ list-detail */

/**
 * Two-pane list-detail for expanded windows (Activity: list + torrent; Settings: categories + page), as a simple
 * Row: the [list] pane at a fixed comfortable width and the [detail] pane filling the rest on its own rounded
 * surface. When nothing is selected the detail pane shows [emptyDetail]. On narrower windows only [list] is shown
 * and the caller opens details the usual way (screen or sheet); check [isExpandedWindow] to decide.
 */
@Composable
fun ListDetailLayout(
    list: @Composable () -> Unit,
    detail: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    listWidth: Dp = 400.dp,
    emptyDetail: @Composable BoxScope.() -> Unit = {},
) {
    Row(modifier.fillMaxSize()) {
        Box(Modifier.width(listWidth).fillMaxHeight()) { list() }
        Spacer(Modifier.width(Spacing.s))
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = AppShapes.card,
            modifier = Modifier.weight(1f).fillMaxHeight().padding(end = Spacing.l, bottom = Spacing.l).navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (detail != null) detail() else emptyDetail()
            }
        }
    }
}

/* ================================================================ selection (M3 Expressive floating toolbar) */

/**
 * Selection mode toolbar (docs/DESIGN.md "Selection mode: floating toolbar instead of a top-bar swap"): floats
 * above the content at the bottom centre while [visible], with a close button, "[count] selected" and the
 * [actions] (icon buttons with content descriptions). Place it in a Box over the list, aligned BottomCenter.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SelectionToolbar(
    visible: Boolean,
    count: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut() + scaleOut(targetScale = 0.8f),
        modifier = modifier.navigationBarsPadding().padding(bottom = Spacing.l),
    ) {
        HorizontalFloatingToolbar(expanded = true) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Cancel selection") }
            Text(
                "$count selected",
                style = MaterialTheme.typography.titleSmall.emphasized(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Spacing.s).align(Alignment.CenterVertically),
            )
            actions()
        }
    }
}
