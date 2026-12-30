package app.bosunarr.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.AppSizes
import kotlinx.coroutines.launch

/**
 * The one confirmation style (docs/DESIGN.md "Dialogs/sheets"): a bottom sheet with an optional icon in a tinted
 * shape, a title, plain-language [text], optional [extra] content (a "also delete files" switch), and two full-width
 * buttons. [destructive] confirms use the error colour and a confirm haptic. The sheet closes itself after either
 * button; [onConfirm] runs once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmSheet(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    dismiss: String = "Cancel",
    confirmEnabled: Boolean = true,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    fun close(after: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { after() }
    }
    ModalBottomSheet(modifier = Modifier.belowStatusBar(), onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.xl).padding(bottom = Spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                Box(
                    Modifier.size(AppSizes.appTile).clip(AppShapes.pill).background(if (destructive) cs.errorContainer else cs.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = if (destructive) cs.onErrorContainer else cs.onSecondaryContainer) }
                Spacer(Modifier.height(Spacing.l))
            }
            Text(
                title,
                // Calm: the M3 dialog headline at its regular weight (no emphasized type in direction A).
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            if (text != null) {
                Spacer(Modifier.height(Spacing.s))
                Text(text, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            if (extra != null) {
                Spacer(Modifier.height(Spacing.l))
                Column(Modifier.fillMaxWidth(), content = extra)
            }
            Spacer(Modifier.height(Spacing.xl))
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Button(
                    onClick = {
                        if (destructive) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        close { onConfirm(); onDismiss() }
                    },
                    enabled = confirmEnabled,
                    colors = if (destructive) ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError) else ButtonDefaults.buttonColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(confirm) }
                OutlinedButton(onClick = { close(onDismiss) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(dismiss) }
            }
        }
    }
}

/**
 * Snackbar for an action that can be taken back ("Torrent removed · Undo"). Returns true when the user tapped
 * [actionLabel]; call [onUndo] yourself or pass it here. Use only where a real undo exists.
 */
suspend fun SnackbarHostState.showActionSnackbar(
    message: String,
    actionLabel: String = "Undo",
    onUndo: (() -> Unit)? = null,
): Boolean {
    val result = showSnackbar(message, actionLabel = actionLabel, withDismissAction = false, duration = SnackbarDuration.Long)
    val acted = result == SnackbarResult.ActionPerformed
    if (acted) onUndo?.invoke()
    return acted
}

/** Row of a sheet's [ConfirmSheet.extra] content: a label with a trailing control, full width, 56 dp tall. */
@Composable
fun SheetOptionRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}
