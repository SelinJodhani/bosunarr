package app.bosunarr.ui.design

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.font.FontWeight
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowTitle

/**
 * Whether an extended FAB over [state] should show its label: yes at the top and while scrolling back up, no
 * while scrolling down through content (it shrinks to its icon, like Gmail / Files).
 */
@Composable
fun rememberFabExpanded(state: ScrollableState): Boolean {
    val expanded by remember(state) { derivedStateOf { !state.canScrollBackward || !state.lastScrolledForward } }
    return expanded
}

/**
 * Extended FAB that shrinks to its icon when [expanded] is false (see [rememberFabExpanded]). TalkBack still reads
 * [text] when only the icon shows. Mockup `.fab`: 56 dp, 18 dp corners, primaryContainer, 15 sp SemiBold label.
 */
@Composable
fun CollapsingFab(text: String, icon: ImageVector, expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        text = { Text(text, style = MaterialTheme.typography.rowTitle.copy(fontWeight = FontWeight.SemiBold)) },
        icon = { Icon(icon, null) },
        onClick = onClick,
        expanded = expanded,
        shape = AppShapes.appTile,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.semantics { contentDescription = text },
    )
}

/**
 * Content padding for a scrolling list under a FAB: the given padding plus enough at the bottom that the last row
 * scrolls clear of the button ([Spacing.fabClearance]).
 */
fun fabContentPadding(horizontal: Dp = 0.dp, top: Dp = 0.dp, bottom: Dp = 0.dp): PaddingValues =
    PaddingValues(start = horizontal, end = horizontal, top = top, bottom = bottom + Spacing.fabClearance)
