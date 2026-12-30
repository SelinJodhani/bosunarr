package app.bosunarr.ui.design

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * For every ModalBottomSheet: a fully expanded sheet stops below the status bar and camera cutout instead of sliding
 * under them. Goes on the sheet itself, so its rounded top and drag handle stay visible too.
 */
@Composable
fun Modifier.belowStatusBar(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
