package app.bosunarr.update

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import app.bosunarr.ui.common.bytes
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import kotlinx.coroutines.launch

/** App-wide "Update available" dialog, shown when [Updater.prompt] holds an update. */
@Composable
fun UpdatePrompt() {
    val update by Updater.prompt.collectAsState()
    val state by Updater.state.collectAsState()
    val u = update ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val busy = state is Updater.State.Downloading

    Dialog(
        onDismissRequest = { if (!busy) Updater.prompt.value = null },
        properties = DialogProperties(dismissOnClickOutside = !busy, usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.padding(horizontal = Spacing.xl).widthIn(max = 560.dp).fillMaxWidth()) {
            Column(Modifier.padding(Spacing.xl).animateContentSize()) {
                Box(
                    Modifier.size(56.dp).clip(AppShapes.pill).background(MaterialTheme.colorScheme.secondaryContainer).align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.SystemUpdate, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                Spacer(Modifier.height(Spacing.l))
                Text("Update available", style = MaterialTheme.typography.headlineSmall.emphasized(), modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    listOfNotNull("Version ${u.version}", u.apkSize.takeIf { it > 0 }?.let { bytes(it) }, u.published?.let { relative(it) }.takeIf { !it.isNullOrBlank() })
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    "You have ${Updater.currentVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                if (u.notes.isNotBlank()) {
                    Spacer(Modifier.height(Spacing.l))
                    Text("What's new", style = MaterialTheme.typography.titleSmall.emphasized())
                    Spacer(Modifier.height(Spacing.s))
                    Text(
                        u.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    )
                }
                Spacer(Modifier.height(Spacing.l))
                when (val s = state) {
                    is Updater.State.Downloading -> {
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(AppShapes.pill))
                        Spacer(Modifier.height(Spacing.s))
                        Text("Downloading… ${(s.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    is Updater.State.Failed -> {
                        Text(s.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(Spacing.m))
                    }
                    else -> Unit
                }
                if (!busy) {
                    val ready = (state as? Updater.State.Ready)?.takeIf { it.update.version == u.version }
                    Button(
                        onClick = {
                            if (ready != null) Updater.install(ctx, ready.file)
                            else scope.launch { Updater.downloadAndInstall(ctx, u) }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(if (ready != null) "Install" else "Update now") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { Updater.skip(u) }) { Text("Skip this version") }
                        TextButton(onClick = { Updater.prompt.value = null }) { Text("Later") }
                    }
                }
            }
        }
    }
}

/** Settings → About segment ([shape] from its segmented group): current version, check now, and any update's state. */
@Composable
fun UpdateSettingsItem(shape: Shape, modifier: Modifier = Modifier) {
    val state by Updater.state.collectAsState()
    val (line, action) = when (val s = state) {
        Updater.State.Idle -> "Version ${Updater.currentVersion}" to "Check for updates"
        Updater.State.Checking -> "Checking GitHub for a newer version…" to null
        Updater.State.UpToDate -> "Version ${Updater.currentVersion} · you're up to date" to "Check again"
        is Updater.State.Available -> "Version ${s.update.version} is available" to "View update"
        is Updater.State.Downloading -> "Downloading ${s.update.version}… ${(s.progress * 100).toInt()}%" to null
        is Updater.State.Ready -> "Version ${s.update.version} downloaded" to "Install"
        is Updater.State.Failed -> s.message to "Try again"
    }
    val failed = state is Updater.State.Failed
    SegmentedItem(
        "Updates", shape,
        modifier = modifier,
        supporting = line,
        icon = if (failed) Icons.Rounded.ErrorOutline else Icons.Rounded.SystemUpdate,
        iconTint = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        iconContainer = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        trailing = { UpdateAction(state, action) },
    )
}

@Composable
private fun UpdateAction(state: Updater.State, action: String?) {
    val scope = rememberCoroutineScope()
    run {
        if (state is Updater.State.Checking || state is Updater.State.Downloading) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
        } else if (action != null) {
            TextButton(onClick = {
                when (val s = state) {
                    is Updater.State.Available -> Updater.prompt.value = s.update
                    is Updater.State.Ready -> Updater.prompt.value = s.update
                    is Updater.State.Failed -> if (s.update != null) Updater.prompt.value = s.update else scope.launch { Updater.manualCheck() }
                    else -> scope.launch { Updater.manualCheck() }
                }
            }) { Text(action) }
        }
    }
}
