package app.bosunarr.ui.settings

import app.bosunarr.ui.common.screen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import app.bosunarr.BuildConfig
import app.bosunarr.app
import app.bosunarr.backup.BackupSettingsGroup
import app.bosunarr.data.AppState
import app.bosunarr.data.ServiceConfig
import app.bosunarr.data.ServiceType
import app.bosunarr.demo.Demo
import app.bosunarr.demo.DemoCreditsLine
import app.bosunarr.demo.DemoSettingsCard
import app.bosunarr.feature.server.HostKeyDialog
import app.bosunarr.feature.server.HostKeyMismatch
import app.bosunarr.feature.server.HostKeyUnknown
import app.bosunarr.feature.server.SshException
import app.bosunarr.feature.services.okColor
import app.bosunarr.nav.ServiceEditRoute
import app.bosunarr.nav.ServiceRoute
import app.bosunarr.nav.SettingsRoute
import app.bosunarr.net.userMessage
import app.bosunarr.notify.NotificationSettingsRoute
import app.bosunarr.notify.NotificationsIcon
import app.bosunarr.notify.NotificationsSettingsItem
import app.bosunarr.security.SecuritySettingsGroup
import app.bosunarr.ui.common.AppMark
import app.bosunarr.ui.common.AppScaffold
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.LicencesRoute
import app.bosunarr.ui.common.LocalSnackbar
import app.bosunarr.ui.common.PRIVACY_URL
import app.bosunarr.ui.common.ServiceStatuses
import app.bosunarr.ui.common.back
import app.bosunarr.ui.common.feedbackUrl
import app.bosunarr.ui.common.safeOpen
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.ListDetailLayout
import app.bosunarr.ui.design.LoadingState
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.RowIcon
import app.bosunarr.ui.design.SegmentedGroup
import app.bosunarr.ui.design.SegmentedGroupScope
import app.bosunarr.ui.design.SegmentedItem
import app.bosunarr.ui.design.ServiceIcon
import app.bosunarr.ui.design.belowStatusBar
import app.bosunarr.ui.design.isExpandedWindow
import app.bosunarr.ui.onboarding.Probe
import app.bosunarr.ui.onboarding.ProbeResult
import app.bosunarr.ui.onboarding.ServiceFormFields
import app.bosunarr.ui.onboarding.SetupStep
import app.bosunarr.ui.onboarding.probeService
import app.bosunarr.ui.onboarding.rememberServiceForm
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.AppSizes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import app.bosunarr.ui.theme.rowMeta
import app.bosunarr.ui.theme.rowTitle
import app.bosunarr.ui.theme.serviceTitle
import app.bosunarr.update.UpdateSettingsItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val GITHUB_URL = "https://github.com/SelinJodhani/bosunarr"
private const val WEBSITE_URL = "https://selinjodhani.github.io/bosunarr/"

fun NavGraphBuilder.settingsGraph(nav: NavController) {
    screen<SettingsRoute> { SettingsScreen(nav) }
    screen<ServiceEditRoute> {
        val r = it.toRoute<ServiceEditRoute>()
        ServiceEditScreen(nav, r.id, r.type)
    }
}

/* ================================================================ pages */

/** Which tonal circle a category's icon sits on (approved Settings mockup: server = primary/tertiary, app = secondary). */
private enum class Tint { Primary, Tertiary, Secondary, Neutral }

/** The Settings categories: groups of one list on phones, list + page on expanded windows. */
private enum class SettingsPage(val title: String, val summary: String, val icon: ImageVector, val tint: Tint) {
    Services("Services", "Add, edit and remove your services", Icons.Rounded.Dns, Tint.Primary),
    Notifications("Notifications", "Downloads, failures, requests", NotificationsIcon, Tint.Tertiary),
    Appearance("Appearance", "Theme · Wallpaper colours", Icons.Rounded.Palette, Tint.Secondary),
    Security("App lock", "Unlock with fingerprint, privacy", Icons.Rounded.Fingerprint, Tint.Secondary),
    Backup("Backup & restore", "Encrypted file", Icons.Rounded.Backup, Tint.Secondary),
    About("About", "Version, updates, feedback and licences", Icons.Rounded.Info, Tint.Neutral),
}

/** Container and content colours of a [Tint] circle. */
@Composable
private fun tintColors(tint: Tint): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    return when (tint) {
        Tint.Primary -> cs.primaryContainer to cs.onPrimaryContainer
        Tint.Tertiary -> cs.tertiaryContainer to cs.onTertiaryContainer
        Tint.Secondary -> cs.secondaryContainer to cs.onSecondaryContainer
        Tint.Neutral -> cs.surfaceContainerHigh to cs.onSurfaceVariant
    }
}

/** Trailing "opens outside the app" mark for link rows. */
@Composable
private fun ExternalMark() {
    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/* ================================================================ settings */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavController) {
    val services by app.services.collectAsState()
    val state by app.state.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    val expanded = isExpandedWindow()

    // Lightweight reachability check, shared with the dashboard and cached for a minute.
    LaunchedEffect(services) { ServiceStatuses.refreshStale(services, maxAgeMs = 60_000) }

    AppScaffold(
        "Settings",
        onBack = { nav.back() },
        large = true,
        // Expanded windows lay out two panes themselves; phones and medium windows get the centred column.
        contentMaxWidth = if (expanded) Dp.Unspecified else Spacing.maxContentWidth,
    ) { p ->
        if (expanded) {
            var page by rememberSaveable { mutableStateOf(SettingsPage.Services) }
            ListDetailLayout(
                // The scaffold padding already holds the navigation bar inset; consume it so the detail pane's own
                // navigationBarsPadding (see ListDetailLayout) doesn't add it a second time.
                modifier = Modifier.padding(p).consumeWindowInsets(p),
                list = {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Spacing.l, bottom = Spacing.l),
                        verticalArrangement = Arrangement.spacedBy(Spacing.l),
                    ) {
                        if (state?.demo == true) DemoSettingsCard(nav)
                        SegmentedGroup {
                            SettingsPage.entries.forEach { pg ->
                                item { shape -> CategoryItem(pg, shape, selected = pg == page) {
                                    // Notifications has its own screen, as on phones.
                                    if (pg == SettingsPage.Notifications) nav.navigate(NotificationSettingsRoute) else page = pg
                                } }
                            }
                        }
                    }
                },
                detail = {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.l)) {
                        SectionHeader(page.title, horizontalPadding = 0.dp)
                        SettingsPageContent(page, services, state, nav, onAdd = { picking = true }, groupModifier = Modifier)
                    }
                },
            )
        } else {
            // Phones: the approved mockup's three groups ("Your server", "App", "About"); every setting of the
            // expanded window's pages is here too.
            val group = Modifier.padding(horizontal = Spacing.l)
            LazyColumn(Modifier.padding(p).fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.xxl)) {
                if (state?.demo == true) item("demo") { DemoSettingsCard(nav, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) }
                item("h:server") { SectionHeader("Your server") }
                item("server") {
                    YourServerGroup(services, nav, onAdd = { picking = true }, modifier = group)
                }
                item("h:app") { SectionHeader("App") }
                item("app") {
                    Column(group, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        AppearanceGroup(state)
                        SecuritySettingsGroup()
                        BackupSettingsGroup()
                    }
                }
                item("h:about") { SectionHeader("About") }
                item("about") { AboutGroup(nav, group) }
            }
        }
    }

    if (picking) {
        val existing = services.mapNotNull { it.serviceType }.toSet()
        ModalBottomSheet(modifier = Modifier.belowStatusBar(), onDismissRequest = { picking = false }) {
            Text(
                "Add a service",
                style = MaterialTheme.typography.serviceTitle,
                modifier = Modifier.padding(horizontal = Spacing.xl).padding(bottom = Spacing.m).semantics { heading() },
            )
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Spacing.l).padding(bottom = Spacing.l)) {
                SegmentedGroup {
                    ServiceType.offered.forEach { t ->
                        item { shape ->
                            ServiceRow(
                                t, t.label, shape,
                                supporting = if (t in existing) "${t.role} · already added" else t.role,
                                onClick = { picking = false; nav.navigate(ServiceEditRoute(type = t.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A category in the expanded list pane, with its tinted circle; the open one sits on secondaryContainer with a
 * primary circle and is marked selected.
 */
@Composable
private fun CategoryItem(page: SettingsPage, shape: Shape, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val (container, content) = tintColors(page.tint)
    SegmentedItem(
        page.title, shape,
        modifier = Modifier.semantics { this.selected = selected },
        supporting = page.summary,
        icon = page.icon,
        iconTint = if (selected) cs.onPrimary else content,
        iconContainer = if (selected) cs.primary else container,
        containerColor = if (selected) cs.secondaryContainer else cs.surfaceContainerLow,
        onClick = onClick,
    )
}

/** One category's groups (the same composables on phones and in the expanded detail pane). */
@Composable
private fun SettingsPageContent(
    page: SettingsPage,
    services: List<ServiceConfig>,
    state: AppState?,
    nav: NavController,
    onAdd: () -> Unit,
    groupModifier: Modifier,
) {
    when (page) {
        SettingsPage.Services -> SegmentedGroup(groupModifier) { serviceRows(services, nav, onAdd) }
        SettingsPage.Notifications -> SegmentedGroup(groupModifier) {
            item { shape -> NotificationsSettingsItem(shape, onClick = { nav.navigate(NotificationSettingsRoute) }) }
        }
        SettingsPage.Appearance -> AppearanceGroup(state, groupModifier)
        SettingsPage.Security -> SecuritySettingsGroup(groupModifier)
        SettingsPage.Backup -> BackupSettingsGroup(groupModifier)
        SettingsPage.About -> AboutGroup(nav, groupModifier)
    }
}

/* ================================================================ your server */

/** "3 connected", or the problem when some can't be reached. */
private fun servicesSummary(services: List<ServiceConfig>): String {
    if (services.isEmpty()) return "None yet · add your first one"
    val offline = services.count { ServiceStatuses.get(it)?.ok == false }
    return if (offline > 0) "${services.size} added · $offline can't be reached" else "${services.size} connected"
}

/**
 * The phone's "Your server" group (approved Settings mockup): a "Services · N connected" row on a primaryContainer
 * circle that unfolds the services (each with its [ServiceIcon]) and "Add service" in place, then Notifications on a
 * tertiaryContainer circle.
 */
@Composable
private fun YourServerGroup(services: List<ServiceConfig>, nav: NavController, onAdd: () -> Unit, modifier: Modifier) {
    // Open from the start while there's nothing configured, so "Add service" is one tap away.
    var open by rememberSaveable { mutableStateOf(services.isEmpty()) }
    val (sc, sct) = tintColors(Tint.Primary)
    val (nc, nct) = tintColors(Tint.Tertiary)
    SegmentedGroup(modifier) {
        item { shape ->
            SegmentedItem(
                "Services", shape,
                modifier = Modifier.semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
                supporting = servicesSummary(services),
                icon = Icons.Rounded.Dns,
                iconContainer = sc,
                iconTint = sct,
                onClick = { open = !open },
                trailing = { Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.outline) },
            )
        }
        if (open) serviceRows(services, nav, onAdd)
        item { shape ->
            NotificationsSettingsItem(shape, onClick = { nav.navigate(NotificationSettingsRoute) }, iconContainer = nc, iconTint = nct)
        }
    }
}

/** One row per configured service, then "Add service". */
private fun SegmentedGroupScope.serviceRows(services: List<ServiceConfig>, nav: NavController, onAdd: () -> Unit) {
    services.forEach { s ->
        item { shape -> ServiceItem(s, shape) { nav.navigate(ServiceEditRoute(id = s.id)) } }
    }
    item { shape ->
        val cs = MaterialTheme.colorScheme
        SegmentedItem(
            "Add service", shape,
            supporting = if (services.isEmpty()) "Sonarr, Radarr, qBittorrent, Seerr and more. Everything stays on this phone, encrypted." else null,
            icon = Icons.Rounded.Add,
            iconTint = cs.onPrimaryContainer,
            iconContainer = cs.primaryContainer,
            onClick = onAdd,
            trailing = {},
        )
    }
}

/** A segment led by the service's tonal [ServiceIcon]. */
@Composable
private fun ServiceRow(
    type: ServiceType?,
    title: String,
    shape: Shape,
    supporting: String?,
    onClick: () -> Unit,
    supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    SegmentedItem(
        title, shape,
        supporting = supporting,
        supportingColor = supportingColor,
        supportingLines = 2,
        leading = { ServiceIcon(type, size = AppSizes.rowLeading) },
        onClick = onClick,
    )
}

/** A configured service: icon, name, where it lives ("Sample data" for the demo) and its reachability. */
@Composable
private fun ServiceItem(s: ServiceConfig, shape: Shape, onClick: () -> Unit) {
    val status = ServiceStatuses.get(s)
    val cs = MaterialTheme.colorScheme
    val where = if (Demo.isDemo(s)) "Sample data" else s.url.substringAfter("://")
    val (text, color) = when {
        status == null -> "$where · Checking…" to cs.onSurfaceVariant
        status.ok -> (listOfNotNull(where, status.version?.let { "v" + it.removePrefix("v") }).joinToString(" · ")) to cs.onSurfaceVariant
        // Status colours only on problems.
        else -> "$where · ${status.error ?: "Offline"}" to cs.error
    }
    ServiceRow(s.serviceType, s.name, shape, supporting = text, onClick = onClick, supportingColor = color)
}

/* ================================================================ appearance */

/** "Appearance" as a one-segment group (theme row with the Auto / Light / Dark switch under it). */
@Composable
private fun AppearanceGroup(state: AppState?, modifier: Modifier = Modifier) {
    SegmentedGroup(modifier) { item { shape -> ThemeItem(state, shape) } }
}

@Composable
private fun ThemeItem(state: AppState?, shape: Shape) {
    val cs = MaterialTheme.colorScheme
    val current = state?.themeMode ?: "system"
    val modeLabel = when (current) { "light" -> "Light"; "dark" -> "Dark"; else -> "System" }
    val (container, content) = tintColors(Tint.Secondary)
    Surface(shape = shape, color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.rowVertical)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(Icons.Rounded.Palette, container = container, tint = content)
                Spacer(Modifier.width(Spacing.rowIconGap))
                Column(Modifier.weight(1f)) {
                    Text("Appearance", style = MaterialTheme.typography.rowTitle)
                    Text("$modeLabel · Wallpaper colours", style = MaterialTheme.typography.rowMeta, color = cs.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(Spacing.m))
            val modes = listOf(Triple("system", "Auto", Icons.Rounded.BrightnessAuto), Triple("light", "Light", Icons.Rounded.LightMode), Triple("dark", "Dark", Icons.Rounded.DarkMode))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { i, (v, label, icon) ->
                    SegmentedButton(
                        selected = current == v,
                        onClick = { app.updateState { it.copy(themeMode = v) } },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        icon = { SegmentedButtonDefaults.Icon(active = current == v) { Icon(icon, null, Modifier.size(SegmentedButtonDefaults.IconSize)) } },
                    ) { Text(label, maxLines = 1) }
                }
            }
        }
    }
}

/* ================================================================ about */

@Composable
private fun AboutGroup(nav: NavController, modifier: Modifier) {
    val uri = LocalUriHandler.current
    Column(modifier) {
        SegmentedGroup {
            item { shape ->
                SegmentedItem(
                    "Bosunarr", shape,
                    supporting = "Version ${BuildConfig.VERSION_NAME}",
                    leading = { AppMark(size = AppSizes.rowLeading) },
                )
            }
            item { shape -> UpdateSettingsItem(shape) }
            row("Send feedback or report a bug", "Opens a GitHub issue with your app and Android version", Icons.Rounded.BugReport, onClick = { uri.safeOpen(feedbackUrl()) }, trailing = { ExternalMark() })
            row("Privacy policy", "No accounts, no analytics, no tracking", Icons.Rounded.PrivacyTip, onClick = { uri.safeOpen(PRIVACY_URL) }, trailing = { ExternalMark() })
            row("Open-source licences", icon = Icons.Rounded.Gavel, onClick = { nav.navigate(LicencesRoute) })
            row("Source code", "github.com/SelinJodhani/bosunarr", Icons.Rounded.Code, onClick = { uri.safeOpen(GITHUB_URL) }, trailing = { ExternalMark() })
            row("Website", "selinjodhani.github.io/bosunarr", Icons.Rounded.Public, onClick = { uri.safeOpen(WEBSITE_URL) }, trailing = { ExternalMark() })
        }
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                "Talks to your services directly. Your addresses and credentials stay on this phone, encrypted.",
                style = MaterialTheme.typography.rowMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DemoCreditsLine()
        }
    }
}

/* ================================================================ add / edit a service */

@Composable
fun ServiceEditScreen(nav: NavController, id: String?, typeId: String?) {
    val loaded by app.state.collectAsState()
    if (id != null && loaded == null) {
        // Still reading the encrypted store (e.g. restored after process death): don't claim "not found".
        AppScaffold("Service", onBack = { nav.back() }) { p -> LoadingState(Modifier.padding(p)) }
        return
    }
    val existing = remember(id, loaded) { id?.let { app.service(it) } }
    val type = existing?.serviceType ?: ServiceType.of(typeId.orEmpty())
    if (type == null || (id != null && existing == null)) {
        AppScaffold("Service", onBack = { nav.back() }) { p ->
            EmptyState(
                Icons.Rounded.Error, "Service not found", Modifier.padding(p),
                hint = "It may have been removed.",
                action = "Back to Settings", onAction = { nav.back() },
            )
        }
        return
    }
    if (existing == null) AddServiceScreen(nav, type) else EditServiceScreen(nav, existing, type)
}

/** Adding one service from Settings: the same guided, tested setup as onboarding, without the progress bar. */
@Composable
private fun AddServiceScreen(nav: NavController, type: ServiceType) {
    val snackbar = LocalSnackbar.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        SetupStep(
            type = type,
            title = "Add ${type.label}",
            subtitle = type.role,
            progress = null,
            onBack = { nav.back() },
            skipLabel = "Cancel",
            onDone = { c ->
                nav.back()
                if (c != null) app.scope.launch(Dispatchers.Main) {
                    snackbar.showSnackbar(if (c.version != null) "${c.name} connected" else "${c.name} saved")
                }
            },
        )
    }
}

@Composable
private fun EditServiceScreen(nav: NavController, existing: ServiceConfig, type: ServiceType) {
    val scope = rememberCoroutineScope()
    val autofill = LocalAutofillManager.current
    val form = rememberServiceForm(type, existing)
    var probe by remember { mutableStateOf<Probe>(Probe.Idle) }
    var hostKeyQuestion by remember { mutableStateOf<SshException?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun test() {
        if (!form.ready || probe == Probe.Running) return
        probe = Probe.Running
        scope.launch {
            val cfg = form.config(id = "test-${existing.id}")
            app.client.reset(cfg.id)
            probe = try {
                Probe.Ok(probeService(cfg).text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HostKeyUnknown) {
                hostKeyQuestion = e; Probe.Idle
            } catch (e: HostKeyMismatch) {
                hostKeyQuestion = e; Probe.Idle
            } catch (e: Exception) {
                Probe.Failed(e.userMessage())
            }
        }
    }

    AppScaffold(
        existing.name,
        subtitle = type.label,
        onBack = { nav.back() },
        actions = {
            IconButton(onClick = { nav.navigate(ServiceRoute(existing.id)) }) { Icon(Icons.AutoMirrored.Rounded.Launch, "Open ${existing.name}") }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Remove service") }
        },
    ) { p ->
        // Consume the scaffold padding: otherwise the keyboard inset and the button bar's navigationBarsPadding
        // would add the navigation bar height on top of the bottom padding that already includes it.
        Column(Modifier.padding(p).consumeWindowInsets(p).fillMaxSize().imePadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                // Which service this is, as a one-item group (same style as the Settings list).
                SegmentedGroup(Modifier.padding(top = Spacing.s)) {
                    item { shape ->
                        Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                                ServiceIcon(type, size = AppSizes.appTile)
                                Spacer(Modifier.width(Spacing.rowIconGap))
                                Column {
                                    Text(type.label, style = MaterialTheme.typography.serviceTitle)
                                    Text(type.category.label, style = MaterialTheme.typography.rowMeta, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                SectionHeader("Connection", horizontalPadding = 0.dp)
                ServiceFormFields(form, onEdited = { if (probe != Probe.Running) probe = Probe.Idle }, onSubmit = { test() })
                ProbeResult(probe, type)
                Spacer(Modifier.height(Spacing.l))
            }
            Surface(tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.l, vertical = Spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { test() }, enabled = form.ready && probe != Probe.Running, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        if (probe == Probe.Running) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                            Spacer(Modifier.width(Spacing.s))
                            Text("Testing…", maxLines = 1)
                        } else {
                            if (probe is Probe.Ok) {
                                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp), tint = okColor())
                                Spacer(Modifier.width(Spacing.s))
                            }
                            Text("Test", maxLines = 1)
                        }
                    }
                    Button(
                        enabled = form.ready && !saving,
                        onClick = {
                            if (saving) return@Button
                            saving = true
                            autofill?.commit()
                            scope.launch {
                                // Saved commands (Server) aren't part of the form: keep the current ones.
                                val commands = app.service(existing.id)?.sshCommands ?: existing.sshCommands
                                app.saveService(form.config(id = existing.id, sort = existing.sort).copy(sshCommands = commands))
                                nav.back()
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Save", maxLines = 1) }
                }
            }
        }
    }

    hostKeyQuestion?.let { q ->
        HostKeyDialog(
            q,
            onTrust = { pin -> form.sshHostKey = pin.encode(); hostKeyQuestion = null; test() },
            onDismiss = { hostKeyQuestion = null; probe = Probe.Failed(q.message ?: "Host key not trusted") },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Remove ${existing.name}?",
            text = "Its address and credentials are deleted from this phone. Nothing changes on the service itself.",
            confirm = "Remove",
            destructive = true,
            onConfirm = {
                // Leave first: the screen would otherwise flash "not found" once the service is gone.
                nav.back()
                app.scope.launch { app.deleteService(existing.id) }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
