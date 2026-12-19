package app.bosunarr.feature.server

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import app.bosunarr.ui.design.ConfirmSheet
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing

/** The `ssh-keygen` line that prints the server's own fingerprint for [type], to compare against. */
internal fun fingerprintCommand(type: String): String {
    val file = when {
        type == "ssh-ed25519" -> "ed25519"
        type.startsWith("ecdsa") -> "ecdsa"
        type.contains("rsa") -> "rsa"
        else -> "ed25519"
    }
    return "ssh-keygen -lf /etc/ssh/ssh_host_${file}_key.pub"
}

@Composable
private fun Fingerprint(label: String?, pin: HostKeyPin) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = AppShapes.inner, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.m)) {
            if (label != null) Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(pin.type, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer {
                Text(pin.fingerprint, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

/**
 * Asks the user about a host key: trust on first use ([HostKeyUnknown]), or a loud warning when it changed
 * ([HostKeyMismatch]) with an explicit "Trust new key". [onTrust] gets the key to pin; [onDismiss] runs only when
 * the user doesn't trust it (the sheet's own close after "Trust" is not reported as a dismissal).
 */
@Composable
fun HostKeyDialog(problem: SshException, onTrust: (HostKeyPin) -> Unit, onDismiss: () -> Unit) {
    // ConfirmSheet calls onDismiss after onConfirm too; callers treat onDismiss as "not trusted", so filter that out.
    val trusted = remember(problem) { mutableStateOf(false) }
    val dismiss = { if (!trusted.value) onDismiss() }
    when (problem) {
        is HostKeyUnknown -> ConfirmSheet(
            title = "Trust this server?",
            text = "First connection to ${problem.host}. Make sure this is your server: its fingerprint should match what this prints on it:",
            icon = Icons.Rounded.VerifiedUser,
            confirm = "Trust",
            onConfirm = { trusted.value = true; onTrust(problem.presented) },
            onDismiss = dismiss,
            extra = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    CodeBox(fingerprintCommand(problem.presented.type))
                    Fingerprint(null, problem.presented)
                    Text(
                        "Bosunarr remembers this key and refuses to connect if it ever changes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
        is HostKeyMismatch -> ConfirmSheet(
            title = "Host key changed",
            text = "${problem.host} identified itself with a different key than the one you trusted. Someone may be " +
                "intercepting the connection (a man-in-the-middle attack), or the server was reinstalled or its SSH keys regenerated.",
            icon = Icons.Rounded.GppMaybe,
            confirm = "Trust new key",
            dismiss = "Don't connect",
            destructive = true,
            onConfirm = { trusted.value = true; onTrust(problem.presented) },
            onDismiss = dismiss,
            extra = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Fingerprint("Trusted", problem.pinned)
                    Fingerprint("Presented now", problem.presented)
                    Text("Only trust the new key if you know why it changed. Check it on the server with:", style = MaterialTheme.typography.bodyMedium)
                    CodeBox(fingerprintCommand(problem.presented.type))
                }
            },
        )
        else -> LaunchedEffect(problem) { onDismiss() }
    }
}
