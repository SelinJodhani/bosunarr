package app.bosunarr.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.bosunarr.app
import app.bosunarr.data.Credentials
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.data.normalizeUrl
import app.bosunarr.demo.TryDemoButton
import app.bosunarr.net.userMessage
import androidx.compose.foundation.layout.BoxWithConstraints
import app.bosunarr.ui.art.DEFAULT_CALM
import app.bosunarr.ui.art.SeaBackdrop
import app.bosunarr.ui.art.rememberSeaTextColors
import app.bosunarr.ui.art.seaCalmTop
import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.AppMark
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.ServiceGlyph
import app.bosunarr.ui.settings.ServiceBadge
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface Step {
    data object Welcome : Step
    data object Pick : Step
    data class Setup(val index: Int) : Step
    data object Done : Step
}

/**
 * First-run setup. Full screen (no bottom bar): a short welcome, pick the services you run, connect each one in
 * turn (connection is tested before saving), then a summary. Can be left at any point; Back steps back.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    var step by remember { mutableStateOf<Step>(Step.Welcome) }
    var forward by remember { mutableStateOf(true) }
    val picked = rememberSaveable(saver = listSaver(), init = { mutableStateListOf<String>() })
    val connected = remember { mutableStateListOf<Connected>() }

    fun go(to: Step, fwd: Boolean = true) { forward = fwd; step = to }
    fun finish() { app.updateState { it.copy(onboarded = true) }; onFinish() }
    val types = picked.mapNotNull { ServiceType.of(it) }

    BackHandler(enabled = step != Step.Welcome) {
        when (val s = step) {
            Step.Pick -> go(Step.Welcome, false)
            is Step.Setup -> go(if (s.index == 0) Step.Pick else Step.Setup(s.index - 1), false)
            Step.Done -> go(Step.Setup((types.size - 1).coerceAtLeast(0)), false)
            Step.Welcome -> Unit
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (forward) 1 else -1
                (slideInHorizontally(tween(300)) { dir * it / 5 } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(250)) { -dir * it / 5 } + fadeOut(tween(200)))
            },
            label = "onboarding",
        ) { s ->
            when (s) {
                Step.Welcome -> WelcomeStep(onStart = { go(Step.Pick) }, onSkip = { finish() }, onDemo = onFinish)
                Step.Pick -> PickStep(
                    picked = picked,
                    onBack = { go(Step.Welcome, false) },
                    onNext = { if (types.isEmpty()) finish() else go(Step.Setup(0)) },
                )
                is Step.Setup -> {
                    val type = types.getOrNull(s.index)
                    if (type == null) go(Step.Done) else SetupStep(
                        type = type,
                        title = "Connect ${type.label}",
                        subtitle = if (types.size > 1) "Service ${s.index + 1} of ${types.size} · ${type.role}" else type.role,
                        progress = 0.15f + 0.75f * (s.index + 0.5f) / types.size,
                        onBack = { go(if (s.index == 0) Step.Pick else Step.Setup(s.index - 1), false) },
                        onDone = { c ->
                            if (c != null) { connected.removeAll { it.type == c.type }; connected += c }
                            go(if (s.index + 1 < types.size) Step.Setup(s.index + 1) else Step.Done)
                        },
                    )
                }
                Step.Done -> DoneStep(connected, onFinish = { finish() })
            }
        }
    }
}

private fun listSaver() = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
)

/* ------------------------------------------------------------------ welcome */

@Composable
private fun WelcomeStep(onStart: () -> Unit, onSkip: () -> Unit, onDemo: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(Spacing.xxl))
        WelcomeHero(
            title = "Welcome to Bosunarr",
            text = "Your whole media stack, in one calm app. Add a service to begin, or look around first.",
        ) {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Add your first service", style = MaterialTheme.typography.titleMedium)
            }
            // No server yet? Look around a sample stack first (see app.bosunarr.demo).
            TryDemoButton(onEntered = onDemo)
            TextButton(onClick = onSkip) { Text("I'll set it up later") }
        }
        Spacer(Modifier.height(Spacing.xl))
        SegmentedGroup(Modifier.widthIn(max = 480.dp)) {
            row("Everything in one place", "Sonarr, Radarr, requests, downloads, indexers, subtitles and your media server.", Icons.Rounded.Widgets)
            row("Talks to your services directly", "No account and no cloud. Works on your home network or over a VPN like Tailscale.", Icons.Rounded.PhoneAndroid)
            row("Your keys stay on this phone", "Addresses and API keys are encrypted with a key that never leaves the device.", Icons.Rounded.Lock)
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

/**
 * First-run hero (welcome step and the empty Home): expressive art, a big emphasized title, one friendly line and
 * the [actions] (primary first), centred at a readable width.
 */
@Composable
internal fun WelcomeHero(title: String, text: String, modifier: Modifier = Modifier, actions: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        WelcomeArt()
        Spacer(Modifier.height(Spacing.xl))
        Text(
            title,
            style = MaterialTheme.typography.displaySmall.emphasized(),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 560.dp).semantics { heading() },
        )
        Spacer(Modifier.height(Spacing.m))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp),
        )
        Spacer(Modifier.height(Spacing.xl))
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = actions,
        )
    }
}

/** The app mark on a soft expressive shape, with a few service logos (each in its own shape) around it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomeArt() {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(width = 248.dp, height = 200.dp).clearAndSetSemantics { }) {
        Box(Modifier.align(Alignment.Center).size(176.dp).clip(MaterialShapes.Sunny.toShape()).background(cs.primaryContainer))
        AppMark(Modifier.align(Alignment.Center), size = 96.dp)
        ServiceGlyph(ServiceType.Sonarr, Modifier.align(Alignment.TopStart).padding(start = Spacing.s, top = Spacing.xs), size = 56.dp, container = cs.surfaceContainerHigh)
        ServiceGlyph(ServiceType.Radarr, Modifier.align(Alignment.TopEnd).padding(top = Spacing.l), size = 48.dp, container = cs.surfaceContainerHigh)
        ServiceGlyph(ServiceType.QBittorrent, Modifier.align(Alignment.BottomStart).padding(bottom = Spacing.l), size = 48.dp, container = cs.surfaceContainerHigh)
        ServiceGlyph(ServiceType.Jellyfin, Modifier.align(Alignment.BottomEnd).padding(end = Spacing.s, bottom = Spacing.xs), size = 56.dp, container = cs.surfaceContainerHigh)
    }
}

/* ------------------------------------------------------------------ pick */

/** Back arrow, optional progress bar ([progress] null: none, e.g. adding one service from Settings), title. */
@Composable
internal fun StepHeader(title: String, subtitle: String, progress: Float?, onBack: () -> Unit) {
    val p by animateFloatAsState(progress ?: 0f, tween(400), label = "progress")
    Column(Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.l, top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Spacer(Modifier.width(Spacing.s))
            if (progress != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.weight(1f).height(6.dp).clip(AppShapes.pill))
        }
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.l)) {
            Text(title, style = MaterialTheme.typography.headlineMedium.emphasized(), modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(Spacing.xs))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PickStep(picked: MutableList<String>, onBack: () -> Unit, onNext: () -> Unit) {
    val existing = remember { app.services.value.mapNotNull { it.serviceType }.toSet() }
    Column(Modifier.fillMaxSize()) {
        StepHeader("What do you run?", "Pick the services you want in Bosunarr. You can add more later in Settings.", 0.15f, onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.cardGap),
            verticalArrangement = Arrangement.spacedBy(Spacing.cardGap),
        ) {
            items(ServiceType.offered, key = { it.id }) { t ->
                val on = t.id in picked
                val added = t in existing
                Surface(
                    onClick = { if (on) picked.remove(t.id) else picked.add(t.id) },
                    shape = AppShapes.card,
                    color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(Spacing.l).fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ServiceGlyph(t, size = 44.dp)
                            Spacer(Modifier.weight(1f))
                            if (on) Icon(Icons.Rounded.CheckCircle, "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(Spacing.m))
                        Text(t.label, style = MaterialTheme.typography.titleSmall.emphasized())
                        Text(if (added) "Already added" else t.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(Spacing.s)) }
        }
        Surface(tonalElevation = 2.dp) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.l, vertical = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (picked.isEmpty()) "Nothing selected" else "${picked.size} selected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = onNext, enabled = picked.isNotEmpty(), modifier = Modifier.height(48.dp)) { Text("Continue") }
            }
        }
    }
}

/* ------------------------------------------------------------------ done */

@Composable
private fun DoneStep(connected: List<Connected>, onFinish: () -> Unit) {
    // The whole screen is a ship heading out to sea (following the wallpaper colours); the text, the connected
    // services and the button sit on the calm water. More room for the water when there's a list to show.
    val calm = if (connected.isEmpty()) DEFAULT_CALM else 0.5f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val top = seaCalmTop(maxWidth, maxHeight, calm)
        val text = rememberSeaTextColors()
        SeaBackdrop(SeaScene.SetSail, Modifier.matchParentSize(), calmFraction = calm)
        Column(
            Modifier.fillMaxSize().padding(top = top + Spacing.m).navigationBarsPadding().padding(horizontal = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (connected.isEmpty()) "You're ready to set sail" else "You're all set",
                style = MaterialTheme.typography.headlineLarge.emphasized(), color = text.title, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(Spacing.s))
            Text(
                if (connected.isEmpty()) "Add services any time from Settings." else "Connected ${connected.size} ${if (connected.size == 1) "service" else "services"}. You can add or change them in Settings.",
                style = MaterialTheme.typography.bodyLarge,
                color = text.hint,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.l))
            Column(Modifier.weight(1f).widthIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                SegmentedGroup {
                    connected.forEach { c ->
                        item { shape ->
                            Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                                    ServiceGlyph(c.type, size = 40.dp)
                                    Spacer(Modifier.width(Spacing.l))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.bodyLarge)
                                        Text(c.version?.let { "Connected · ${if (it.startsWith("v")) it else "v$it"}" } ?: "Saved", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            Button(onClick = onFinish, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(vertical = Spacing.l).heightIn(min = 56.dp)) { Text("Open Bosunarr", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
