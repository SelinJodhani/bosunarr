package app.bosunarr.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.ErrorBox
import app.bosunarr.ui.common.MessageBox
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.rowMeta

/**
 * First-load state: the M3 Expressive morphing [LoadingIndicator] (Google Clock / Recorder style), with an
 * optional quiet [label]. Prefer skeletons where the layout is known (cards); this is for whole screens.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingState(modifier: Modifier = Modifier, label: String? = null) {
    Box(
        modifier.fillMaxWidth().padding(vertical = Spacing.xxl * 2).semantics { contentDescription = label ?: "Loading" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            LoadingIndicator()
            if (label != null) {
                Text(label, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * Nothing to show yet: icon tile (or a sea [scene] illustration), a headline, a plain-language [hint] and one clear
 * [action]. One implementation with [MessageBox] (which handles full-bleed scenes and the entrance animation).
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    scene: SeaScene? = null,
    fullBleed: Boolean = false,
) = MessageBox(icon, title, modifier, hint = hint, action = action, onAction = onAction, scene = scene, fullBleed = fullBleed)

/**
 * Load failure: friendly title and explanation, "Try again", technical text behind "Details" (never a raw stack
 * trace in the main UI). Same as [ErrorBox].
 */
@Composable
fun ErrorState(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    fullBleed: Boolean = false,
) = ErrorBox(message, modifier, onRetry = onRetry, fullBleed = fullBleed)
