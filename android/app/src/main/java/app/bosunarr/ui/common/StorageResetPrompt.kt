package app.bosunarr.ui.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.bosunarr.app

/** Shown once when the saved services had to be reset because Android lost the key that protects them. */
@Composable
fun StorageResetPrompt() {
    val reset by app.storeResetNotice.collectAsState()
    if (!reset) return
    AlertDialog(
        onDismissRequest = { app.dismissStoreResetNotice() },
        title = { Text("Saved services were reset") },
        text = {
            Text(
                "Android lost the key that protects Bosunarr's saved services (this can happen after a screen-lock " +
                    "change or a system restore), so they couldn't be read. Please add your services again. " +
                    "If you made a Bosunarr backup, you can restore it from Settings.",
            )
        },
        confirmButton = { TextButton(onClick = { app.dismissStoreResetNotice() }) { Text("OK") } },
    )
}
