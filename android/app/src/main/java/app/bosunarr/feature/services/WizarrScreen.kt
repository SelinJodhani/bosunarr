package app.bosunarr.feature.services

import app.bosunarr.ui.art.SeaScene
import app.bosunarr.ui.common.toggleRow
import androidx.compose.material.icons.rounded.Group
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.bosunarr.app
import app.bosunarr.data.ServiceConfig
import app.bosunarr.net.ServiceException
import app.bosunarr.net.fanOut
import app.bosunarr.data.ServiceType
import app.bosunarr.ui.design.PersonAvatar
import app.bosunarr.ui.design.belowStatusBar
import app.bosunarr.ui.design.matchByName
import app.bosunarr.ui.design.mediaServerLabel
import androidx.compose.runtime.collectAsState
import app.bosunarr.ui.common.ConfirmDialog
import app.bosunarr.ui.common.Loader
import app.bosunarr.ui.common.date
import app.bosunarr.ui.common.parseInstant
import app.bosunarr.ui.common.plural
import app.bosunarr.ui.common.relative
import app.bosunarr.ui.design.CollapsingFab
import app.bosunarr.ui.design.ConfirmSheet
import app.bosunarr.ui.design.EmptyState
import app.bosunarr.ui.design.SectionHeader
import app.bosunarr.ui.design.segmentShape
import app.bosunarr.ui.theme.rowMeta
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import app.bosunarr.ui.design.StatusKind
import app.bosunarr.ui.design.StatusPill
import app.bosunarr.ui.design.FabListFrame
import app.bosunarr.ui.design.fabContentPadding
import app.bosunarr.ui.design.rememberFabExpanded
import app.bosunarr.ui.theme.AppShapes
import app.bosunarr.ui.theme.Spacing
import app.bosunarr.ui.theme.emphasized
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant

/*
 * Wizarr REST API (`/api`, header X-API-Key):
 *   GET    /api/status            {users, invites, pending, expired}
 *   GET    /api/users             {users: [...]}
 *   GET    /api/invitations       {invitations: [...]}
 *   POST   /api/invitations       {server_ids, expires_in_days (1|7|30|omitted = never), duration ("unlimited"|days), unlimited, library_ids}
 *   DELETE /api/invitations/:id
 *   GET    /api/libraries, /api/servers
 */

@Serializable
private data class WzStatus(val users: Int? = null, val invites: Int? = null, val pending: Int? = null, val expired: Int? = null)

@Serializable
private data class WzUser(
    val id: Int = 0,
    val username: String? = null,
    val email: String? = null,
    val server: String? = null,
    @SerialName("server_type") val serverType: String? = null,
    val expires: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
private data class WzInvite(
    val id: Int = 0,
    val code: String = "",
    val url: String? = null,
    val status: String? = null,
    val created: String? = null,
    val expires: String? = null,
    @SerialName("used_at") val usedAt: String? = null,
    @SerialName("used_by") val usedBy: String? = null,
    val duration: JsonElement? = null,
    val unlimited: Boolean? = null,
    @SerialName("specific_libraries") val libraries: List<Int> = emptyList(),
    @SerialName("server_names") val serverNames: List<String> = emptyList(),
    @SerialName("display_name") val displayName: String? = null,
)

@Serializable
private data class WzLibrary(val id: Int = 0, val name: String? = null, @SerialName("server_id") val serverId: Int? = null, val enabled: Boolean = true)

@Serializable
private data class WzServer(val id: Int = 0, val name: String? = null, @SerialName("server_type") val type: String? = null, val verified: Boolean = true)

@Serializable private data class WzUsers(val users: List<WzUser> = emptyList())
@Serializable private data class WzInvites(val invitations: List<WzInvite> = emptyList())
@Serializable private data class WzLibraries(val libraries: List<WzLibrary> = emptyList())
@Serializable private data class WzServers(val servers: List<WzServer> = emptyList())
@Serializable private data class WzCreated(val invitation: WzInvite? = null)

/** Wizarr returns naive UTC timestamps ("2026-11-10T12:00:00"): make them unambiguous. */
private fun wzInstant(v: String?): Instant? {
    if (v.isNullOrBlank()) return null
    val zoned = if (Regex("[zZ]$|[+-]\\d\\d:?\\d\\d$").containsMatchIn(v)) v else "${v}Z"
    return parseInstant(zoned.replace(' ', 'T'))
}

private data class Invite(
    val id: Int,
    val code: String,
    val path: String,
    val status: String,
    val active: Boolean,
    val unlimited: Boolean,
    val created: Instant?,
    val expires: Instant?,
    val usedAt: Instant?,
    val usedBy: String?,
    val durationDays: Int?,
    val libraries: List<String>,
    val servers: List<String>,
)

private data class WizarrOverview(
    val users: Int,
    val invites: Int,
    val pending: Int,
    val expired: Int,
    val userList: List<WzUser>,
    val invitations: List<Invite>,
    val servers: List<WzServer>,
    val libraries: List<WzLibrary>,
    val warnings: List<String>,
)

/** Join-page path: only a plain relative path from Wizarr, else the default `/j/<code>`. */
private fun joinPath(code: String, url: String?): String =
    url?.takeIf { Regex("^/[A-Za-z0-9/_-]+$").matches(it) } ?: "/j/${enc(code)}"

private fun mapInvite(r: WzInvite, libNames: Map<Int, String>): Invite {
    val status = if (r.status == "used" || r.status == "expired") r.status else "pending"
    val expires = wzInstant(r.expires)
    val unlimited = r.unlimited == true
    val notExpired = expires == null || expires.isAfter(Instant.now())
    val dur = (r.duration as? JsonPrimitive)?.content?.takeIf { Regex("^\\d+$").matches(it) }?.toIntOrNull()
    return Invite(
        id = r.id,
        code = r.code,
        path = joinPath(r.code, r.url),
        status = status,
        active = status == "pending" || (unlimited && status == "used" && notExpired),
        unlimited = unlimited,
        created = wzInstant(r.created),
        expires = expires,
        usedAt = wzInstant(r.usedAt),
        usedBy = r.usedBy?.takeIf { it.isNotBlank() },
        durationDays = dur,
        libraries = r.libraries.map { libNames[it] ?: "Library $it" },
        servers = r.serverNames.ifEmpty { listOfNotNull(r.displayName?.takeIf { it.isNotBlank() }) },
    )
}

private suspend fun loadWizarr(s: ServiceConfig): WizarrOverview = coroutineScope {
    val c = app.client
    val status = async { runCatching { c.get<WzStatus>(s, "/api/status") }.getOrNull() }
    val users = async { c.get<WzUsers>(s, "/api/users").users }
    val invites = async { c.get<WzInvites>(s, "/api/invitations").invitations }
    val libraries = async { runCatching { c.get<WzLibraries>(s, "/api/libraries").libraries } }
    val servers = async { runCatching { c.get<WzServers>(s, "/api/servers").servers } }
    val warnings = mutableListOf<String>()
    val libs = libraries.await().getOrElse { warnings += "libraries"; emptyList() }
    val srvs = servers.await().getOrElse { warnings += "servers"; emptyList() }
    val names = libs.associate { it.id to (it.name ?: "Library ${it.id}") }
    val inv = invites.await().filter { it.code.isNotBlank() }.map { mapInvite(it, names) }.sortedByDescending { it.created ?: Instant.EPOCH }
    val ul = users.await()
    val st = status.await()
    val total = st?.invites ?: inv.size
    WizarrOverview(
        users = st?.users ?: ul.size,
        invites = total,
        pending = st?.pending ?: inv.count { it.status == "pending" },
        expired = st?.expired ?: inv.count { it.status == "expired" },
        userList = ul.sortedBy { it.username?.lowercase() },
        invitations = inv,
        servers = srvs,
        libraries = libs,
        warnings = warnings,
    )
}

/**
 * Public base for invite links: the service's invite address if set, else an https address (more likely the one
 * invitees can reach), else the main URL.
 */
internal fun inviteBase(s: ServiceConfig): String =
    s.inviteUrl?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(s.url, s.altUrl).firstOrNull { it.startsWith("https://") }
        ?: s.url

private fun copy(ctx: Context, label: String, text: String): Boolean = runCatching {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    true
}.getOrDefault(false)

private fun share(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    runCatching { ctx.startActivity(Intent.createChooser(send, "Share invite").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/* ================================================================ screen */

private data class CreatedInvite(val code: String, val link: String)

@Composable
fun WizarrServiceScreen(s: ServiceConfig, nav: NavController) {
    val hub = rememberRefreshHub()
    val loader = rememberHubLoader(hub, "svc:wizarr:${s.id}") { loadWizarr(s) }
    // Jellyfin/Emby accounts, to show each Wizarr user's real profile picture (and whether the server disabled them).
    val all by app.services.collectAsState()
    val mediaServers = remember(all) { all.filter { it.serviceType == ServiceType.Jellyfin || it.serviceType == ServiceType.Emby } }
    val peopleLoader = if (mediaServers.isNotEmpty()) {
        rememberHubLoader(hub, "svc:wizarr:${s.id}:people:${mediaServers.joinToString(",") { it.id }}", refreshMs = 5 * 60_000) { loadMediaPeople(mediaServers) }
    } else null
    val people = peopleLoader?.value.orEmpty()
    var creating by rememberSaveable { mutableStateOf(false) }
    var created by remember { mutableStateOf<CreatedInvite?>(null) }
    val o = loader.value
    val invitesList = rememberLazyListState()
    val usersList = rememberLazyListState()
    val invitesExpanded = rememberFabExpanded(invitesList)
    val usersExpanded = rememberFabExpanded(usersList)
    val fabExpanded = invitesExpanded && usersExpanded

    ServiceFrame(
        s, nav,
        floatingActionButton = {
            if (o != null) CollapsingFab("New invite", Icons.Rounded.Add, expanded = fabExpanded, onClick = { creating = true })
        },
    ) { scaffoldPadding ->
        FabListFrame(scaffoldPadding) { p ->
            HubRefreshBox(hub, Modifier.padding(p)) {
                TabbedBody(listOf("Invitations", "Users")) { tab ->
                    when (tab) {
                        0 -> InvitesTab(s, loader, invitesList)
                        else -> UsersTab(loader, usersList, people)
                    }
                }
            }
        }
    }

    if (creating && o != null) {
        CreateInviteSheet(s, o, onDismiss = { creating = false }, onCreated = {
            creating = false
            created = it
            loader.refresh()
        })
    }
    created?.let { c ->
        val ctx = LocalContext.current
        val runner = rememberActionRunner()
        ConfirmSheet(
            title = "Invite created",
            text = "Send this link to the person you're inviting.",
            icon = Icons.Rounded.Share,
            confirm = "Copy link",
            dismiss = "Done",
            onConfirm = {
                if (copy(ctx, "Invite link", c.link) && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runner.toast("Link copied")
            },
            onDismiss = { created = null },
            extra = {
                Text(c.link, style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Code ${c.code}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs))
                TextButton(onClick = { share(ctx, c.link); created = null }, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.s)) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text("Share link")
                }
            },
        )
    }
}

@Composable
private fun InvitesTab(s: ServiceConfig, loader: Loader<WizarrOverview>, listState: LazyListState) {
    val runner = rememberActionRunner()
    val ctx = LocalContext.current
    var deleting by remember { mutableStateOf<Invite?>(null) }
    val st = loader.state
    val o = st.value
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = fabContentPadding(top = Spacing.xs)) {
        item("stats") {
            if (o == null) { if (st.error == null) ServiceStatsSkeleton(3) }
            else ServiceStats {
                StatTile("Users", o.users.toString(), Modifier.weight(1f))
                StatTile("Invites", o.invites.toString(), Modifier.weight(1f))
                StatTile("Pending", o.pending.toString(), Modifier.weight(1f), tint = if (o.pending > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
        when {
            o != null -> {
                if (st.error != null) item("err") { InlineError(st.error, compact = true) }
                if (o.warnings.isNotEmpty()) item("warn") { InlineError("Couldn't load ${o.warnings.joinToString(", ")}", compact = true) }
                if (o.invitations.isEmpty()) item("empty") { EmptyState(Icons.Rounded.Share, "No invitations yet", hint = "Create one to let someone join your server.", scene = SeaScene.Crew) }
                // Top: the 4 dp a CardList puts between the stats and the first group label on the other screens.
                else item("head") { SectionHeader("Invitations", Modifier.padding(top = Spacing.xs)) }
                itemsIndexed(o.invitations, key = { _, it -> it.id }) { i, inv ->
                    InviteRow(
                        inv,
                        shape = segmentShape(i, o.invitations.size),
                        modifier = Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.segmentGap),
                        busy = runner.isBusy("wizarr:${s.id}:del:${inv.id}"),
                        onCopy = {
                            val link = inviteBase(s).trimEnd('/') + inv.path
                            if (copy(ctx, "Invite link", link) && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runner.toast("Link copied")
                        },
                        onShare = { share(ctx, inviteBase(s).trimEnd('/') + inv.path) },
                        onDelete = { deleting = inv },
                    )
                }
            }
            st.error != null -> item("err") { InlineError(st.error, onRetry = { loader.refresh() }) }
            else -> item("skeleton") { SkeletonRows(3, rowHeight = 72.dp, modifier = Modifier.padding(top = Spacing.s)) }
        }
    }
    deleting?.let { inv ->
        ConfirmDialog(
            title = "Delete invite ${inv.code}?",
            text = if (inv.active) "The link stops working immediately. People who already joined keep their accounts." else "This removes it from Wizarr's list.",
            confirm = "Delete",
            destructive = true,
            onConfirm = {
                runner.run("wizarr:${s.id}:del:${inv.id}", success = "Invite deleted", after = { loader.refresh() }) {
                    app.client.send(s, "/api/invitations/${inv.id}", "DELETE")
                    null
                }
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun InviteRow(inv: Invite, busy: Boolean, onCopy: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier, shape: Shape? = null) {
    val (label, kind) = when {
        inv.status == "expired" -> "Expired" to StatusKind.Neutral
        inv.status == "used" && inv.active -> "Active" to StatusKind.Online
        inv.status == "used" -> "Used" to StatusKind.Neutral
        else -> "Pending" to StatusKind.Info
    }
    val expires = inv.expires
    val terms = listOfNotNull(
        when {
            expires == null -> "Never expires"
            expires.isAfter(Instant.now()) -> "Expires ${relative(expires)}"
            else -> "Expired ${relative(expires)}"
        },
        if (inv.unlimited) "Multi-use" else "Single use",
        inv.durationDays?.let { "Access for ${plural(it, "day")}" } ?: "Permanent access",
    )
    WizarrRow(
        title = inv.code,
        modifier = modifier,
        shape = shape ?: AppShapes.card,
        pill = { StatusPill(label, kind) },
        meta = listOfNotNull(
            terms.joinToString(" · "),
            inv.usedBy?.let { by -> "Used by $by" + (inv.usedAt?.let { " · ${relative(it)}" } ?: "") },
            (inv.servers + inv.libraries).takeIf { it.isNotEmpty() }?.joinToString(" · "),
            inv.created?.let { "Created ${date(it.toString())}" },
        ),
        actions = {
            if (inv.active) {
                RowAction(Icons.Rounded.ContentCopy, "Copy link for ${inv.code}", onCopy)
                RowAction(Icons.Rounded.Share, "Share link for ${inv.code}", onShare)
            }
            RowAction(Icons.Rounded.Delete, "Delete invite ${inv.code}", onDelete, enabled = !busy)
        },
    )
}

/**
 * A Wizarr invite / user row in the mockup's segmented style, without a leading icon so the text gets the full
 * width: the title and its [pill] on the first line, each [meta] line full width below, and [actions] (compact icon
 * buttons) on their own line at the bottom-right.
 */
@Composable
private fun WizarrRow(
    title: String,
    meta: List<String>,
    modifier: Modifier = Modifier,
    shape: Shape = AppShapes.card,
    metaColor: Color = Color.Unspecified,
    pill: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = shape, color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(
                start = Spacing.l,
                end = Spacing.l,
                top = Spacing.rowVertical,
                // The action line's 40 dp buttons bring their own breathing room.
                bottom = if (actions != null) Spacing.xs else Spacing.rowVertical,
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.25.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (pill != null) {
                    Spacer(Modifier.width(Spacing.s))
                    pill()
                }
            }
            meta.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.rowMeta,
                    color = if (metaColor != Color.Unspecified) metaColor else cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Spacing.xxs),
                )
            }
            if (actions != null) {
                // Pulled to the end so the last glyph lines up with the text edge (its button overhangs the glyph).
                Row(Modifier.align(Alignment.End).offset(x = Spacing.s), verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
    }
}

/** A compact icon button (40 dp, 20 dp glyph) for a [WizarrRow]'s action line. */
@Composable
private fun RowAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(40.dp)) {
        Icon(icon, label, Modifier.size(20.dp))
    }
}

/** A media-server account Wizarr users are matched against (by name). */
private data class MediaPerson(val service: ServiceConfig, val user: JfUser)

/** Every account on the configured Jellyfin/Emby servers; servers that don't answer are just skipped. */
private suspend fun loadMediaPeople(servers: List<ServiceConfig>): List<MediaPerson> =
    fanOut(servers) { loadUsers(it) }.flatMap { (srv, r) -> r.getOrDefault(emptyList()).map { MediaPerson(srv, it) } }

/** [u]'s account on the media server Wizarr says they joined (matched by name, any case), else on any of them. */
private fun personFor(u: WzUser, people: List<MediaPerson>): MediaPerson? {
    val type = u.serverType?.let { ServiceType.of(it.trim().lowercase()) }
    return matchByName(u.username, people.filter { it.service.serviceType == type }) { it.user.name }
        ?: matchByName(u.username, people) { it.user.name }
}

@Composable
private fun UsersTab(loader: Loader<WizarrOverview>, listState: LazyListState, people: List<MediaPerson>) {
    val st = loader.state
    val o = st.value
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = fabContentPadding(top = Spacing.xs)) {
        when {
            o != null -> {
                if (st.error != null) item("err") { InlineError(st.error, compact = true) }
                if (o.userList.isEmpty()) item("empty") { EmptyState(Icons.Rounded.Group, "No crew yet", Modifier.fillParentMaxSize(), hint = "No users so far. People who join through a Wizarr invitation show up here.", scene = SeaScene.Crew) }
                itemsIndexed(o.userList, key = { _, it -> it.id }) { i, u ->
                    val person = remember(u, people) { personFor(u, people) }
                    val exp = wzInstant(u.expires)
                    val pill = when {
                        person?.user?.policy?.disabled == true -> "Disabled"
                        exp != null && !exp.isAfter(Instant.now()) -> "Expired"
                        else -> null
                    }
                    WizarrUserRow(
                        name = u.username ?: "User ${u.id}",
                        // One line: where they joined and when.
                        meta = listOfNotNull(
                            mediaServerLabel(u.serverType, u.server),
                            wzInstant(u.createdAt)?.let { "Joined ${date(it.toString())}" },
                        ).joinToString(" · ").ifEmpty { null },
                        avatarService = person?.service,
                        avatarPath = person?.let { userImage(it.service, it.user) },
                        pill = pill,
                        shape = segmentShape(i, o.userList.size),
                        modifier = Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.segmentGap),
                    )
                }
            }
            st.error != null -> item("err") { InlineError(st.error, onRetry = { loader.refresh() }) }
            else -> item("skeleton") { SkeletonRows(6, rowHeight = 48.dp) }
        }
    }
}

/**
 * A Wizarr user as a person, compact like a Settings row: 40 dp avatar (their Jellyfin/Emby picture, else a
 * monogram), the name, one meta line, and a status pill only when something is wrong (disabled, expired).
 */
@Composable
private fun WizarrUserRow(
    name: String,
    meta: String?,
    avatarService: ServiceConfig?,
    avatarPath: String?,
    pill: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = shape,
        color = cs.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.l, vertical = Spacing.rowVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PersonAvatar(name, service = avatarService, imagePath = avatarPath)
            Spacer(Modifier.width(Spacing.rowIconGap))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (meta != null) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.rowMeta,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = Spacing.xxs),
                    )
                }
            }
            if (pill != null) {
                Spacer(Modifier.width(Spacing.s))
                StatusPill(pill, if (pill == "Disabled") StatusKind.Error else StatusKind.Neutral)
            }
        }
    }
}

/* ================================================================ create */

private val EXPIRY = listOf(1 to "1 day", 7 to "7 days", 30 to "30 days", 0 to "Never")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateInviteSheet(s: ServiceConfig, o: WizarrOverview, onDismiss: () -> Unit, onCreated: (CreatedInvite) -> Unit) {
    val usable = o.servers.filter { it.verified }
    val serverIds = remember { mutableStateListOf<Int>().apply { if (usable.size == 1) add(usable[0].id) } }
    val libraryIds = remember { mutableStateListOf<Int>() }
    var expiry by rememberSaveable { mutableStateOf(7) }
    var duration by rememberSaveable { mutableStateOf("") }
    var unlimited by rememberSaveable { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden || !busy })
    val runner = rememberActionRunner()

    val libs = o.libraries.filter { it.enabled && (it.serverId == null || it.serverId in serverIds) }
    val durationError = duration.isNotBlank() && (duration.toIntOrNull()?.let { it !in 1..3650 } ?: true)
    val canCreate = serverIds.isNotEmpty() && !durationError && !busy

    ModalBottomSheet(modifier = Modifier.belowStatusBar(), onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl).navigationBarsPadding().padding(bottom = Spacing.l)) {
            Text("New invite", style = MaterialTheme.typography.headlineSmall.emphasized(), modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(Spacing.l))

            Text("Servers", style = MaterialTheme.typography.titleSmall)
            if (usable.isEmpty()) Text("Wizarr has no verified media server. Add one in Wizarr first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                usable.forEach { sv ->
                    FilterChip(
                        selected = sv.id in serverIds,
                        onClick = {
                            if (sv.id in serverIds) serverIds.remove(sv.id) else serverIds.add(sv.id)
                            // Drop libraries that no longer belong to a chosen server.
                            val allowed = o.libraries.filter { it.serverId == null || it.serverId in serverIds }.map { it.id }.toSet()
                            libraryIds.retainAll { it in allowed }
                        },
                        label = { Text(listOfNotNull(sv.name ?: "Server ${sv.id}", sv.type?.replaceFirstChar { it.uppercase() }).joinToString(" · ")) },
                    )
                }
            }

            if (libs.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.m))
                Text("Libraries", style = MaterialTheme.typography.titleSmall)
                Text("None selected gives access to all libraries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    libs.forEach { l ->
                        FilterChip(
                            selected = l.id in libraryIds,
                            onClick = { if (l.id in libraryIds) libraryIds.remove(l.id) else libraryIds.add(l.id) },
                            label = { Text(l.name ?: "Library ${l.id}") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.m))
            Text("Invite expires", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(Spacing.s))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                EXPIRY.forEachIndexed { i, (d, label) ->
                    SegmentedButton(
                        selected = expiry == d,
                        onClick = { expiry = d },
                        shape = SegmentedButtonDefaults.itemShape(i, EXPIRY.size),
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.m))
            OutlinedTextField(
                value = duration,
                onValueChange = { v -> if (v.length <= 4 && v.all { it.isDigit() }) duration = v },
                label = { Text("Access (days)") },
                supportingText = { Text(if (durationError) "Enter a number from 1 to 3650." else "How long new users keep access. Leave blank for forever.") },
                isError = durationError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(Modifier.fillMaxWidth().clip(AppShapes.inner).toggleRow(unlimited) { unlimited = it }.padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Unlimited uses", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (unlimited) "Anyone with the link can join until it expires." else "The first person to join uses it up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = unlimited, onCheckedChange = null)
            }

            error?.let { InlineError(it, Modifier.padding(top = Spacing.xs)) }
            Spacer(Modifier.height(Spacing.m))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
                Spacer(Modifier.width(Spacing.s))
                Button(onClick = { confirming = true }, enabled = canCreate) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text("Create invite")
                }
            }
        }
    }

    if (confirming) {
        val summary = listOf(
            EXPIRY.first { it.first == expiry }.second.let { if (expiry == 0) "Never expires" else "Expires in $it" },
            if (unlimited) "multi-use" else "single use",
            duration.toIntOrNull()?.let { "access for ${plural(it, "day")}" } ?: "permanent access",
            if (libraryIds.isEmpty()) "all libraries" else plural(libraryIds.size, "library", "libraries"),
        ).joinToString(" · ")
        ConfirmDialog(
            title = "Create this invite?",
            text = summary,
            confirm = "Create",
            onConfirm = {
                busy = true
                error = null
                val days = duration.toIntOrNull()
                val servers = serverIds.toList()
                val libraries = libraryIds.toList()
                val exp = expiry
                val multi = unlimited
                runner.run("wizarr:${s.id}:create", after = { busy = false }) {
                    try {
                        val body = buildJsonObject {
                            putJsonArray("server_ids") { servers.forEach { add(it) } }
                            put("duration", days?.toString() ?: "unlimited")
                            put("unlimited", multi)
                            putJsonArray("library_ids") { libraries.forEach { add(it) } }
                            if (exp != 0) put("expires_in_days", exp)
                        }
                        val text = app.client.send(s, "/api/invitations", "POST", body)
                        val inv = runCatching { app.client.decode(s, text, WzCreated.serializer()).invitation }.getOrNull()
                            ?: throw ServiceException("Wizarr did not return the new invite")
                        onCreated(CreatedInvite(inv.code, inviteBase(s).trimEnd('/') + joinPath(inv.code, inv.url)))
                        null
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        error = (e as? ServiceException)?.message ?: "Couldn't create the invite"
                        throw e
                    }
                }
            },
            onDismiss = { confirming = false },
        )
    }
}
