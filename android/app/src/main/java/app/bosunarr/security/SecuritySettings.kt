package app.bosunarr.security

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.bosunarr.app
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.toggleRow
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Settings → Security as one segmented group: "Require unlock", "Lock after" and "Hide in recent apps". Turning the
 * lock on or off asks for the biometric/screen lock first, so it's known to work (and can't be switched off by
 * someone else). Each switch row is a single toggle target.
 */
@Composable
fun SecuritySettingsGroup(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val snackbar = LocalSnackbar.current
    val s by AppLock.settings.collectAsState()
    var choosingTimeout by rememberSaveable { mutableStateOf(false) }
    fun say(msg: String) { app.scope.launch(Dispatchers.Main) { snackbar.showSnackbar(msg) } }

    fun toggle() {
        val activity = ctx.findFragmentActivity() ?: return
        if (!s.enabled && !AppLock.deviceSecure(ctx)) {
            say("Set a screen lock (PIN, pattern or password) in Android settings first")
            return
        }
        val on = !s.enabled
        authenticate(activity, if (on) "Turn on app lock" else "Turn off app lock", "Confirm it's you") { e ->
            when {
                e == null -> AppLock.update(ctx) { it.copy(enabled = on) }
                e.isNotEmpty() -> say(e)
            }
        }
    }

    SegmentedGroup(modifier) {
        item { shape ->
            SegmentedItem(
                "Require unlock", shape,
                modifier = Modifier.clip(shape).toggleRow(s.enabled) { toggle() },
                supporting = "Fingerprint, face or screen lock to open Bosunarr",
                icon = Icons.Rounded.Fingerprint,
                trailing = { Switch(checked = s.enabled, onCheckedChange = null) },
            )
        }
        if (s.enabled) {
            row(
                "Lock",
                supporting = if (s.timeoutMs == 0L) "As soon as you leave the app" else "${AppLock.timeoutLabel(s.timeoutMs)} in the background",
                icon = Icons.Rounded.Timer,
                onClick = { choosingTimeout = true },
            )
            item { shape ->
                SegmentedItem(
                    "Hide in recent apps", shape,
                    modifier = Modifier.clip(shape).toggleRow(s.hideInRecents) { on -> AppLock.update(ctx) { it.copy(hideInRecents = on) } },
                    supporting = if (android.os.Build.VERSION.SDK_INT >= 33) "Blank preview in the app switcher"
                    else "Blank preview in the app switcher; also blocks screenshots",
                    icon = Icons.Rounded.VisibilityOff,
                    trailing = { Switch(checked = s.hideInRecents, onCheckedChange = null) },
                )
            }
        }
    }

    if (choosingTimeout) {
        AlertDialog(
            onDismissRequest = { choosingTimeout = false },
            title = { Text("Lock") },
            text = {
                Column {
                    AppLock.TIMEOUTS.forEach { t ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(AppShapes.inner)
                                .selectable(s.timeoutMs == t, role = Role.RadioButton) {
                                    AppLock.update(ctx) { it.copy(timeoutMs = t) }
                                    choosingTimeout = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = s.timeoutMs == t, onClick = null, modifier = Modifier.padding(Spacing.m))
                            Text(if (t == 0L) "Immediately" else "After ${t / 60_000} min in the background", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosingTimeout = false }) { Text("Close") } },
        )
    }
}
