# Audit: media servers & stats (Jellyfin, Emby, Plex, Jellystat, Tautulli, Tdarr, Maintainerr, Server/SSH)

Branch `plan/quality-and-parity`. Read-only audit. Paths are relative to `android/app/src/main/java/app/bosunarr/`.
Checked against: the Jellyfin OpenAPI (api.jellyfin.org, stable spec v12.4.0), Plex's developer docs (developer.plex.tv/pms),
the Tautulli API v2 command list, Jellystat's `/swagger` and `_autodocs/endpoints.md`, and the Tdarr and Maintainerr API
comments already in the code. Endpoints marked *verify* come from those web UIs' own network calls or from third-party clients. Check them against a live server before building.

Value assumes the user's main server is **Jellyfin**, so Jellyfin/Emby gaps rank above Plex/Tautulli ones.
"Leave to web UI" means admin or setup work that a phone does badly or that is rarely needed.

---

## Today

**Jellyfin / Emby**: `feature/services/JellyfinScreen.kt` (one screen for both; Emby path differences live in `net/MediaBrowser.kt`).
- Server card: name, OS, "Restart pending" and "Update available" tags, and Movies/Series/Episodes counts (`:330-349`).
- Now playing: polled every 5 s. Shows poster, progress, Direct play/stream/Transcode, video/audio codec changes, bitrate,
  humanised **transcode reasons** and HW accel (`nowPlaying` `:251-285`, `SessionRow` `:481-522`). **Read-only, with no actions.**
- Latest media: a carousel of the first enabled admin's `/Items/Latest` (`:298-309`).
- Libraries: item counts per library plus a live refresh-progress bar. The only action is **Scan all** (`POST /Library/Refresh`, `:445-457`).
- Users: name, last active, Admin/Disabled tags. Read-only (`:418-440`).

**Jellystat**: `feature/services/JellystatScreen.kt`.
- 7/30/90-day chips. Shows plays, watch time and active users, plus a bar chart of plays per day (`:106-138`, `:286-332`).
- Top 5 movies, shows and users (`:149-154`). Now playing via `/proxy/getSessions` every 10 s (`:180-200`).
- Recently watched: **page 1 of 25 only** (`:162-176`).

**Plex**: `feature/plex/PlexApi.kt` and `PlexScreen.kt`.
- Server: name, platform, owner, Plex Pass, and Movies/Shows/Episodes/Artists tiles.
- Now playing: decision, HW, LAN/WAN, bandwidth and codec details. **Stop stream** with a fixed reason, Plex Pass only (`PlexApi.kt:288`, `PlexScreen.kt:227-239`).
- Recently added carousel. Libraries: counts, a refreshing bar, **per-library scan** (tap a row) and Scan all.

**Tautulli**: `feature/tautulli/TautulliApi.kt` and `TautulliScreen.kt`.
- Same layout as Jellystat: period chips, a plays/watch-time/active-users overview with a chart, top 5 lists,
  now playing (stream count, transcodes, total/WAN bandwidth, quality, HW), 25 history rows, and PMS info.
- Has an "Ask Arnold" easter-egg button. **No stream actions.**

**Tdarr**: `feature/tdarr/TdarrApi.kt` and `TdarrScreen.kt`. Four tabs:
- Overview: files, transcodes, health checks, queue, errors, space saved, live workers, and server version/uptime.
- Nodes: CPU/RAM, worker limits, live workers, **pause/resume per node and globally**.
- Libraries: per-library pie stats (queued, transcoded, not required, errors, codecs).
- Queue: transcode/health queues and error tables, paged with "Show more".

**Maintainerr**: `feature/maintainerr/MaintainerrApi.kt` and `MaintainerrScreen.kt`. The most complete of the set.
- Leaving soon: per-collection list with days left and size. **Keep** (exclude from one rule or all) and **Postpone** 7/14/30/90 days.
- Rules: rows with execution status, **Run all** and **Run one**.
- Kept: list of exclusions with **Undo**.

**Server (SSH)**: `feature/server/*`. Three tabs over one reused JSch connection with a pinned host key:
- Overview (`ServerOps.kt:61-209`, `ServerScreen.kt:177-277`): host, OS, kernel, uptime, CPU %, load, RAM/swap, disks (`df`),
  network rates and temperatures, polled every 5 s.
- Containers (`ContainersTab.kt`): grouped by compose project, with CPU/mem from `docker stats`. A sheet offers start/stop/restart,
  inspect (mounts, networks, restart policy, health) and logs (last 200 lines, or live follow).
- Commands (`CommandsTab.kt`): saved shell commands that run after you confirm. Output appears in a dialog; 120 s timeout, 1 MB cap.

---

## Gap table

Sorted by value, then by effort. API paths are for Jellyfin; Emby is the same under `/emby` unless noted.

| Feature | Service | Value | Effort | API | Notes |
|---|---|---|---|---|---|
| Stop / pause a session | Jellyfin, Emby | High | S | `POST /Sessions/{id}/Playing/Stop` (`/Pause`, `/Unpause`) | Plex already has Stop, but Jellyfin (the main server) has nothing. Only show it when `SupportsRemoteControl` / `SupportsMediaControl` is true. Fallback that kills a stuck transcode: `DELETE /Videos/ActiveEncodings?deviceId=&playSessionId=`. |
| Send message to a session | Jellyfin, Emby | High | S | `POST /Sessions/{id}/Message` `{Header,Text,TimeoutMs}` | Pair it with Stop ("server restarting in 5 min"). |
| Scan one library | Jellyfin, Emby | High | S | `POST /Items/{libraryItemId}/Refresh?Recursive=true&MetadataRefreshMode=Default` | Plex screen already does this per row. Copy the UX. |
| Restart server (+ act on "Restart pending") | Jellyfin, Emby | High | S | `POST /System/Restart` | The tag is already shown (`JellyfinScreen.kt:337`). Add an action behind a confirm that warns about live sessions. Shutdown: leave to web UI. |
| Scheduled tasks: status, run, stop | Jellyfin, Emby | High | M | `GET /ScheduledTasks?isHidden=false`, `POST/DELETE /ScheduledTasks/Running/{id}` | Shows last result (failed/ok), progress and next run. Useful remotely: "Scan media library", "Refresh guide", "Clean transcode dir". Trigger editing: leave to web UI. |
| Activity log | Jellyfin, Emby | High | M | `GET /System/ActivityLog/Entries?startIndex=&limit=&minDate=` (paged) | Covers logins, failed auths, playback start/stop and plugin updates. Highest-value security signal on a phone. Use filter chips by severity. |
| Stop stream | Tautulli | High | S | `cmd=terminate_session&session_id=&message=` | Plex Pass server. Lets Plex users stop a stream without adding Plex itself. |
| History paging, search, per-user filter | Tautulli | High | S | `get_history&start=&length=&search=&user_id=&section_id=` | Today it is a fixed 25 rows (`TautulliApi.kt:236`). |
| History paging, search, per-user filter | Jellystat | High | S | `GET /api/getHistory?page=&size=&search=`, `POST /api/getUserHistory {userid}` | Today it is a fixed page 1 of 25 rows (`JellystatScreen.kt:163`). |
| Compose stack: pull + up -d, per project | Server | High | M | `docker compose -p P --project-directory <label working_dir> -f <label config_files> pull && … up -d` | Container rows already carry `com.docker.compose.project`. Also read the `.project.working_dir` / `.config_files` labels to get one-tap "Update stack" without saved commands. Stream the output (see bug S5). |
| Image update check | Server | High | M | compare `docker image inspect --format '{{index .RepoDigests 0}}'` with `docker buildx imagetools inspect <ref>` / `docker manifest inspect` | Show an "update available" dot per container. Cache it and run it on demand, not on every poll; registries rate-limit. |
| Logs: search/filter, timestamps, since, more lines | Server | High | S | `docker logs --timestamps --since 1h --tail N`, then filter on the device | Today there is no search, the line count is fixed at 200 and ANSI codes are kept (`ContainersTab.kt:340,374`). Add a find bar with highlight, an error-only toggle (`ERR|WARN|Exception`) and a share button. |
| Pull + recreate a single container | Server | Med | M | compose: `docker compose -p P up -d --pull always <service>` | Only for compose-managed containers. Never recreate standalone containers (leave to web UI or Portainer). |
| Disk usage drill-down | Server | Med | M | `timeout 20 du -xh -d1 <mount> \| sort -h`, `docker system df` | Shows what filled `/`. Prune (`docker image prune -f`) is an S follow-up behind a confirm. |
| OS updates / reboot required | Server | Med | S | `apt list --upgradable 2>/dev/null \| wc -l`; `[ -f /var/run/reboot-required ]`; dnf/pacman equivalents | Read-only badge. Running the upgrade belongs in saved Commands. |
| Top processes | Server | Med | S | `ps -eo pid,comm,%cpu,%mem --sort=-%cpu \| head -15` | Answers "why is CPU at 100%". |
| Requeue errored files, scan library | Tdarr | Med | M | *verify*: `POST /api/v2/bulk-update-files {fileIds, updatedObj:{TranscodeDecisionMaker:"Queued"}}`, `POST /api/v2/scan-files {scanConfig:{dbID,mode:"scanFindNew"}}` | The Queue tab already lists errors. Retry is the next thing a user reaches for. |
| Kill a worker / change worker limits | Tdarr | Med | S | *verify*: `POST /api/v2/kill-worker {nodeID,workerID}`, `POST /api/v2/alter-worker-limit {nodeID,process,workerType}` | Both appear as +/- and X buttons in Tdarr's node panel. |
| "Handle collections now" | Maintainerr | Med | S | *verify*: `POST /api/collections/handle` | Runs the deletion handler for overdue items now instead of waiting for the schedule. Confirm with a list of what goes. |
| Storage / free space per path | Jellyfin | Med | S | `GET /System/Info/Storage` (10.11+/12) | Shows free space for cache, transcode, metadata and library folders without SSH. Hide it on older servers and on Emby. |
| Server update available (real) | Jellyfin | Med | S | GitHub `releases/latest` vs `/System/Info/Public` version | `HasUpdateAvailable` is **deprecated and always false** in Jellyfin (see bug J1). Emby still sets it. |
| Plugins: list, status, updates | Jellyfin, Emby | Med | M | `GET /Plugins` (Status: Active/Restart/Malfunctioned/NotSupported), `GET /Packages` | Read-only list with a "needs restart" or "malfunctioned" flag. Install, update and configure: **leave to web UI**. |
| Devices | Jellyfin, Emby | Med | S | `GET /Devices`, `DELETE /Devices?id=` | Lets the user see and sign out a lost phone or TV. |
| Users: enable/disable | Jellyfin, Emby | Med | M | `GET /Users/{id}` then `POST /Users/{id}/Policy` (full policy, `IsDisabled` toggled) | The whole policy must round-trip unchanged, which is a risk. Password reset (`POST /Users/{id}/Password {ResetPassword:true}`), parental controls and library access: **leave to web UI** (Wizarr handles invites). |
| Refresh item metadata | Jellyfin, Emby, Plex | Med | S | JF `POST /Items/{id}/Refresh?MetadataRefreshMode=FullRefresh&ImageRefreshMode=FullRefresh`; Plex `PUT /library/metadata/{id}/refresh` | Add it to the Latest/Recent carousel long-press, and to the Arr item screen when it can map ids. **Identify** (`/Items/RemoteSearch/*` + `/Apply`): leave to web UI. |
| Butler tasks / activities | Plex | Med | M | `GET /butler`, `POST /butler/{task}`; `GET /activities` (scan progress) | `/activities` would give real scan progress; today it is an indeterminate bar (`PlexScreen.kt:192-195`). |
| Server update status | Plex | Low | S | `GET /updater/status`, `PUT /updater/check` | Apply: leave to web UI. |
| Empty trash / clean bundles / optimize | Plex | Low | S | `PUT /library/sections/{id}/emptyTrash`, `PUT /library/clean/bundles`, `PUT /library/optimize` | Behind a confirm. |
| Graphs: platforms, stream type, per-month, concurrent | Tautulli | Med | M | `get_plays_by_top_10_platforms`, `get_plays_by_stream_type`, `get_plays_per_month`, `get_concurrent_streams_by_stream_type` | Stream type over time answers "why so many transcodes". Keep it to one or two charts. |
| User detail (watch time, players, history) | Tautulli | Med | M | `get_user_watch_time_stats`, `get_user_player_stats`, `get_history&user_id=` | Tap a top-user row to open it. |
| User / library detail | Jellystat | Med | M | `POST /stats/getGlobalUserStats`, `POST /api/getUserHistory`, `GET /stats/getLibraryOverview` | Same pattern as Tautulli user detail. |
| Library stats table | Tautulli | Low | S | `get_libraries_table` | Count, last played and plays per library. |
| Trigger sync | Jellystat | Low | S | `GET /sync/beginSync` (holds the request until done) | Use a long timeout. Backups: leave to web UI. |
| Server status / update check | Tautulli | Low | S | `server_status`, `update_check` | Shows "Tautulli lost PMS" and "update available" in the subtitle. |
| Newsletters | Tautulli | Low | S | `notify_newsletter&newsletter_id=`, `get_newsletter_log` | "Send now" plus last-sent status. Editing: leave to web UI. |
| Toggle a rule on/off, add item manually | Maintainerr | Low | M | *verify* (rule update is a full-group `PUT /api/rules`) | Full-object updates carry the same risk as the JF policy edit. Rule editing: **leave to web UI**. |
| Collections (create/add) | Jellyfin | Low | M | `POST /Collections`, `POST /Collections/{id}/Items` | Leave to web UI unless an Arr→collection flow appears. |
| Staged files approval | Tdarr | Low | M | *verify* (StagedJSONDB) | Only matters with "manual review" on. |
| Playback reporting | Jellyfin | — | — | plugin | Covered by Jellystat. Don't duplicate. |
| Library CRUD, encoding settings, networking, DLNA, branding, API keys | Jellyfin, Emby, Plex | — | — | `/Library/VirtualFolders`, `/System/Configuration` | **Leave to web UI.** |
| SMART, RAID/ZFS pool health | Server | Low | M | `smartctl -H` (needs root), `zpool status -x` | Only when it runs passwordless. Usually leave to the NAS UI. |

---

## Bugs & rough edges

**Jellyfin / Emby** (`feature/services/JellyfinScreen.kt`)
- **J1** `:83`, `:335-338`: `HasUpdateAvailable` is deprecated in the Jellyfin OpenAPI and Jellyfin never sets it, so the "Update available"
  tag never shows on Jellyfin and implies the server is current. It is still valid on Emby. Hide it on Jellyfin, or use GitHub releases (see the gap table).
- **J2** `:81`: `OperatingSystemDisplayName` is also deprecated in the spec. On 10.11+/12 the "System" line may be blank or missing. Fall back to `OperatingSystem`.
- **J3** `:185-206`, `:199`, `:317`: the overview fires one `/Items?ParentId=…&Recursive=true&EnableTotalRecordCount=true` **per library every 30 s**,
  in parallel with `/Items/Counts`. Recursive total counts are expensive on large libraries (SQLite) and on low-power NAS hosts. Fix: refresh counts every 5–10 min
  in their own loader, and poll `/Library/VirtualFolders` alone every 30 s to get scan progress.
- **J4** `:299` and `:321`: `/Users` is fetched twice (by the Latest loader and the Users loader) on separate timers. Share one loader.
- **J5** `:341-347`: the Server tiles always show Movies/Series/Episodes. A music-only or books-only server shows `0 0 0`, while `albums/songs/books`
  are parsed (`:91-93`) and never shown. Choose the tiles from non-zero counts, as Plex does (`PlexScreen.kt:104-113`).
- **J6** `:266`: an episode with no `ParentIndexNumber`/`IndexNumber` (specials, live TV, recordings) renders as `S00E00 · name`. Drop the code when either is null.
- **J7** `:287`: on Emby, `/Sessions` returns every connected client every 5 s, a large payload on busy servers. Emby supports `?ActiveWithinSeconds=` on newer
  versions (*verify*). At least drop `NowPlayingQueue`, which is heavy. Jellyfin already filters to 960 s.
- **J8** `:388`, `:452`: only "Scan all" exists, and its button stays enabled while a scan runs. Disable it while any library is `RefreshStatus == "Active"`.

**Jellystat** (`feature/services/JellystatScreen.kt`)
- **JS1** `:128`: periods use `takeLast(days)` over the rows Jellystat returns, not calendar days. If the server omits zero-play days (or the 90-day query
  returns sparse rows), "7 days" can span weeks. Slice by `date >= today - days + 1`. Tautulli has the same pattern at `TautulliApi.kt:116`, but Tautulli's categories are dense.
- **JS2** `:182-184`: every 10 s poll makes two requests (`/api/getLibraries` to prove the key, then `/proxy/getSessions`). Validate the key once per screen open, not on every poll.
- **JS3** `:163`: history is fixed at page 1, size 25. There is no "load more" and no empty-vs-error distinction for `pages: 0`.
- **JS4** `:180-200`: sessions have no play-method, transcode or device info, although `/proxy/getSessions` returns the full Jellyfin
  `SessionInfo`. Reuse `nowPlaying()` from JellyfinScreen to get parity for free.

**Plex** (`feature/plex/*`)
- **P1** `PlexApi.kt:289`: terminate is sent as **GET** (`rawCall` defaults to GET). Plex's current docs list `POST /status/sessions/terminate`. GET still
  works today, but switch to POST with a GET fallback on 404/405.
- **P2** `PlexApi.kt:258-273`, `PlexScreen.kt:80`: each refresh makes 1–2 count requests per section (2 for TV) every 30 s. Same fix as J3.
- **P3** `PlexScreen.kt:229`, `:244`: the stop reason is hard-coded ("The server admin stopped this stream."). Offer an editable message; Tautulli and the Plex web UI both allow one.
- **P4** `PlexScreen.kt:88`: `canStop` is true when `plexPass == null`, which is right, but a 401 on a shared or managed token shows the "needs Plex Pass" message. Check the
  token is the owner's (`myPlexUsername` vs the account) and say so.

**Tautulli** (`feature/tautulli/*`)
- **T1** `TautulliApi.kt:236`: history is fixed at 25 rows with no paging or search (the gap table has the fix).
- **T2** `TautulliApi.kt:126`: active users come from `get_users_table length=500`, so larger installs silently undercount. Low risk.
- **T3** `TautulliScreen.kt:185`: "Ask Arnold" sits in the Plex server card's trailing slot, where a real action (server status/update) belongs. Move it to an overflow menu.

**Tdarr** (`feature/tdarr/*`)
- **TD1** `TdarrScreen.kt:362-363`, `:395`: "Show more" raises `pageSize` and **changes the loader key**. The whole list re-downloads (start=0) and
  flashes skeletons, and scroll position jumps. Page with `start` and append, or keep the key stable and keep the old value while loading.
- **TD2** `TdarrApi.kt:290-301`: one `stats/get-pies` POST per library every 60 s, all in parallel. Fine for 3 libraries; on 20 it is heavy. Stagger the requests or slow the refresh.
- **TD3** `TdarrScreen.kt:383-386`: error rows show the status only (e.g. "Transcode error"). There is no way to see *why* (the worker's last-plugin log) and no retry.

**Maintainerr** (`feature/maintainerr/*`)
- **M1** `MaintainerrApi.kt:388-392`: Kept only queries collections that a rule fills. With no rule groups (manual collections only), global
  exclusions are never listed and the tab says "Nothing kept yet". That is wrong, and the user cannot undo them.
- **M2** `MaintainerrApi.kt:319`: exclusions are capped at `size=100` per collection with no "more" indicator, so the Kept list silently truncates.
- **M3** `MaintainerrApi.kt:350`: a poster lookup per item (up to 50 × collections; semaphore 4) runs inside the loader, so the tab doesn't render
  until every lookup ends. Load posters lazily in the row instead.

**Server / SSH** (`feature/server/*`)
- **S1 (High)** `ServerOps.kt:73`: `df` runs without `timeout`. One stale NFS/CIFS/rclone mount hangs it, the 20 s script timeout
  (`:411`) fires, and the **whole Overview fails**: CPU, RAM, everything. Use `timeout 5 df …` (with a fallback when `timeout` is missing) and keep the other sections.
- **S2** `ServerOps.kt:141`: disks are deduped by the filesystem *source* name. mergerfs pools mounted with `fsname=mergerfs` (the common guide
  setting) or Unraid `shfs` collapse to one row, hiding the other pools. Dedupe by `(source, total, used)` or by device id instead.
- **S3** `ContainersTab.kt:340-342`, `ServerOps.kt:452-467`: logs keep ANSI colour codes (linuxserver images and *arr apps emit them, and follow mode runs
  with a pty), so lines show `\u001b[32m` garbage. Strip `\x1B\[[0-9;?]*[ -/]*[@-~]` on the device.
- **S4** `ContainersTab.kt:374`: the header says "Last 200 lines". There is no way to ask for more, no timestamps and no search (see the gap table).
- **S5** `CommandsTab.kt:61`, `:140-147`, `ServerOps.kt:472`: commands run in `rememberCoroutineScope()` with a 120 s timeout and no streaming.
  `docker compose pull` on a full stack often takes longer than that, so the dialog reports a failure while the remote command may still be running. Leaving the
  tab, rotating or backgrounding (ON_STOP closes the session, `ServerScreen.kt:79`) cancels the client side mid-run. Run long commands with
  `nohup`/`systemd-run`, or stream output in a ViewModel-scoped job with a longer or no timeout, and show "still running on the server".
- **S6** `ServerScreen.kt:244`: the "Down" tile uses the `TrendingUp` icon. Cosmetic.
- **S7** `ContainersTab.kt:111-113`: `docker stats --no-stream` (about 2 s, 45 s timeout) runs every 15 s over the same SSH session as the 10 s `ps`
  poll. On a slow box they queue behind each other. Pause stats polling while the logs dialog is open.

---

## Suggested order
1. Fix S1 and J1, which give wrong or empty data today and are each a few lines.
2. Jellyfin session Stop/Message, per-library scan and Restart (all S, all High). This brings the main server to parity with the Plex screen.
3. Jellyfin scheduled tasks and the activity log (M).
4. Server: logs search/timestamps/ANSI strip, then compose "Update stack" with streamed output (this fixes S5 as well) and the image update check.
5. History paging and terminate for Tautulli and Jellystat, then Tdarr retry/requeue.
