# Download-side audit: qBittorrent, Transmission, Deluge, SABnzbd, NZBGet, Cleanuparr, Autobrr

Branch `plan/quality-and-parity`, read-only review of `android/app/src/main/java/app/bosunarr/` (paths below are
relative to it). I compared the code to the official APIs: qBittorrent WebUI API v2 wiki, Transmission RPC spec, Deluge
JSON-RPC (`core.*`/`web.*`/`label.*`), SABnzbd API, NZBGet JSON-RPC, Cleanuparr controllers/docs, and Autobrr
`internal/http`. Nothing was run against a live server. The user mostly uses qBittorrent, so it gets the most detail.

## Today

**Shared torrent UI (qBittorrent, Transmission, Deluge).** All three clients use one model, `TorrentClients`
(`feature/torrent/TorrentClients.kt`), so they share the same screens and actions.
- **List** (`feature/activity/TorrentList.kt`): name search, 7 status chips with counts (`:78`), 8 sort keys (`:90`),
  long-press multi-select. The batch bar offers pause, resume, delete (with an optional "delete files" checkbox),
  select all, force recheck, reannounce and set category (`:240-258`). Actions update the screen straight away and are
  rolled back on failure (`TorrentController.kt`).
- **Detail sheet** (`TorrentDetailSheet.kt`): pause/resume, recheck, reannounce, category, delete (`:260-286`).
  - Info tab: about 20 fields, with copy for hash, magnet, path and comment.
  - Trackers tab: read-only. Tapping a row copies the URL.
  - Files tab: a flat list with a priority picker per file (`:195-212`).
- **Service screen** (`QbittorrentServiceScreen.kt`): transfer card (speeds, limits shown read-only, session and
  all-time totals, ratio, free space, DHT, peers, connection status), an alt-speed switch (qBittorrent and Transmission
  only), resume all / pause all, category chips with counts, and the "Add torrent" FAB.
- **Add** (`AddTorrentSheet.kt`): magnet links, http URLs, bare hashes or `.torrent` files. Options: category, save
  path, start paused. Links shared into the app open this sheet pre-filled (`ActivityScreen.kt:104`).
- **Activity tab** (`ActivityScreen.kt`): Queue / Torrents / Usenet pager; the Torrents page merges every client.
  Overflow menu has pause all / resume all.
- **Quick Settings tiles** (`tile/`): a Pause tile that pauses everything that's running and later resumes only what it
  paused (`PauseTileService.kt:70`), and an Alt-speed tile.
- **Widget** (`widget/DownloadsWidget.kt`, `WidgetData.kt:130`): read-only total ↓/↑, active count and the top 6
  downloads.
- **Cleanuparr link**: strike badges appear on torrent rows.

**qBittorrent** (`feature/activity/qbit/QbitApi.kt`)
- Incremental `/sync/maindata?rid=` polling every 2.5 s, shared across screens. If a sync fails, the last good data is
  kept for 30 s.
- Supports v4 and v5 (stop/start vs pause/resume fallback, `setSpeedLimitsMode`).
- Tags are synced and shown in Info, but nothing can be done with them. `force_start`, `seq_dl` and per-torrent
  `dl_limit`/`up_limit` are decoded but never shown or settable (`QbitModels.kt:39-42`).

**Transmission** (`feature/torrent/TransmissionApi.kt`)
- `torrent-get` asks only for `recently-active` torrents, with a full sync every 30 s; `session-get` every 15 s.
- Labels stand in for categories. Supports alt speed, `free-space`, and per-file `files-wanted`/priority.

**Deluge** (`feature/torrent/DelugeApi.kt`)
- Uses the `web.update_ui` full list on every poll. Connects to a daemon automatically if needed (`:99`).
- Labels require the Label plugin. No alt speed.

**SABnzbd / NZBGet** (`feature/usenet/`)
- Queue (polled every 2.5 s) with a status card: speed, time left, size left, free disk, pause/resume, pause for N
  minutes, and a speed-limit dialog.
- Per-job actions: pause/resume, delete (purge or keep history), move to top, priority, category. Multi-select batch
  bar.
- History (every 15 s, newest 60): All/Failed filter, retry or "download again", delete. Add NZB by URL or file with
  category, priority and paused.

**Cleanuparr** (`feature/cleanuparr/`)
- Overview: stats over a chosen number of hours, "needs attention" manual events with resolve / resolve all, jobs list
  with "run now".
- Activity: event log with a type filter and "load more". Strikes: list with "forgive". Dashboard summary card.
- Strike badges on torrent rows (`StrikeBadges.kt`).

**Autobrr** (`feature/autobrr/`)
- Overview: totals, daily activity, top indexers, IRC health.
- Releases: filter by push status, "load more". Filters: enable/disable toggle with 7-day match counts.
- IRC: networks and channels with restart network; feeds listed read-only.

## Gap table

Value = how much a phone user would want it. Effort: S ≈ under a day, M ≈ 1–3 days, L = more than that. Rows marked
**leave to web UI** are admin work that isn't worth building on a phone.

| Feature | Service | Value | Effort | API | Notes |
|---|---|---|---|---|---|
| Force start (bypass queue) | qBit | High | S | `torrents/setForceStart` | `force_start` is already decoded. Add to the detail sheet and batch bar; show "(forced)" (labels already exist) |
| Set global ↓/↑ limits (not just the alt toggle) | qBit, Tr, Deluge | High | S | qBit `transfer/setDownloadLimit`,`setUploadLimit`; Tr `session-set speed-limit-down(-enabled)`; Deluge `core.set_config max_download_speed` | The transfer card already shows the limits (`QbittorrentServiceScreen.kt:293`). Reuse Usenet's `SpeedLimitDialog` |
| Tags: filter, add/remove on torrents, create | qBit | High | S | `torrents/addTags`,`removeTags`,`createTags`,`deleteTags` | Tags are already in the sync (`QbitApi.kt:108`). Add a tag chip row next to the categories and "Tags…" to the batch bar |
| Files tab: folder tree, select all/none, priority for a whole folder | qBit, Tr, Deluge | High | M | qBit `torrents/filePrio` (takes an `id` list), Tr `files-wanted/-unwanted`, Deluge `file_priorities` | Season packs are unusable on a phone today: one dropdown per file (`TorrentDetailSheet.kt:195`) |
| Finished / errored notifications | all clients | High | M | qBit `sync/maindata` (`completion_on`, state `error`), SAB `history`, NZBGet `history` | Phone-only feature, not in the web UIs. A WorkManager check on the widget refresh schedule, plus "torrent errored" |
| "Select all **visible**" and acting only on visible rows | all torrents | High | S | – | See bug B1: today "Select all" can include hidden torrents |
| Per-torrent ↓/↑ limits | qBit, Tr, Deluge | Med | S | qBit `torrents/setDownloadLimit`,`setUploadLimit`; Tr `torrent-set downloadLimit/uploadLimit(+Limited)`; Deluge `core.set_torrent_options max_download_speed` | Values are already decoded (`QbitModels.kt:41`, Tr `DETAIL_FIELDS`). Show them in Info and make them editable |
| Share ratio / seeding-time limits | qBit, Tr, Deluge | Med | S | qBit `torrents/setShareLimits`; Tr `seedRatioLimit/Mode`, `seedIdleLimit`; Deluge `stop_ratio`,`stop_at_ratio` | Common reason to open the app: "stop seeding this at 2.0" |
| Sequential download / first-last piece | qBit (Deluge 2, Tr 4.1+) | Med | S | `torrents/toggleSequentialDownload`,`toggleFirstLastPiecePrio`; Deluge `sequential_download`; Tr `sequential_download` | Also offer both on the Add sheet (`sequentialDownload`, `firstLastPiecePrio`) |
| Queue position: top/up/down/bottom | qBit, Tr, Deluge | Med | S | qBit `topPrio`/`increasePrio`/`decreasePrio`/`bottomPrio`; Tr `queue-move-*`; Deluge `core.queue_*` | Only matters when queueing is on. Hide when the qBit `priority` field is 0 for every torrent |
| Create/edit category (name + save path) | qBit (Deluge `label.add`) | Med | S | `torrents/createCategory`,`editCategory`,`removeCategories` | `CategoryDialog` tells the user to "create them in the client first" (`Dialogs.kt:86`) |
| Move data (set location) | qBit, Tr, Deluge | Med | M | qBit `torrents/setLocation`; Tr `torrent-set-location {move:true}`; Deluge `core.move_storage` | Suggest category save paths and the existing `save_path` values. qBit 5 has `app/getDirectoryContent` for browsing |
| More status filters (Stalled, Checking, Moving, Tracker error) and a tracker-host filter | qBit, Tr, Deluge | Med | S | Data is already in the list (`state`, `tracker`) | The web UI has filters by status, category, tag and tracker. The app has status and category only |
| Search also matching tags, tracker, save path | all torrents | Med | S | – | `TorrentList.kt:124` matches the name, or the category only on an exact match |
| More Add options: tags, rename, auto-TMM, content layout, skip hash check, limits | qBit | Med | S | `torrents/add` params `tags`,`rename`,`autoTMM`,`contentLayout`,`skip_checking`,`dlLimit`,`upLimit`,`ratioLimit` | Tags matter most (arr-style workflows). Save path should offer suggestions |
| RSS: browse feed items, one-tap download, mark read | qBit | Med | M | `rss/items?withData=true`,`rss/markAsRead`,`rss/refreshItem` | Item `torrentURL` → `torrents/add`. **Rule editing (`rss/setRule`): leave to web UI** (only offer an enable/disable toggle) |
| Torrent search (search plugins) | qBit | Med | M | `search/start`,`status`,`results`,`stop`,`delete`,`plugins` | Search, then add. Polls `results?offset=`. **Plugin install/update: leave to web UI** |
| Alt-speed schedule on/off, max active downloads/uploads | qBit | Med | S | `app/preferences`,`app/setPreferences` (`scheduler_enabled`, `max_active_*`, `alt_dl_limit`) | A small "Speed & queue" sheet. **Everything else in preferences: leave to web UI** |
| Rename torrent / file / folder | qBit (Tr, Deluge) | Low | S | `torrents/rename`,`renameFile`,`renameFolder`; Tr `torrent-rename-path`; Deluge `core.rename_files/folder` | |
| Trackers: add / edit / remove | qBit, Tr | Low | S | `torrents/addTrackers`,`editTracker`,`removeTrackers`; Tr `trackerAdd/Remove/Replace` (or `trackerList` in 4.x) | Mainly for fixing a private-tracker passkey. Today it's read-only with copy (`TorrentDetailSheet.kt:191`) |
| Peers list (+ ban) | qBit, Tr | Low | M | `sync/torrentPeers?rid=`, `transfer/banPeers`; Tr field `peers` | Diagnosing slow torrents. Show read-only, poll only while the tab is visible |
| Main log viewer | qBit | Low | S | `log/main?last_known_id=` | Useful when a torrent errors (show it with the error state) |
| Export .torrent / share magnet | qBit | Low | S | `torrents/export` | Magnet copy already exists. Add the Android share sheet |
| Auto-TMM toggle, super seeding | qBit | Low | S | `setAutoManagement`,`setSuperSeeding` | **Super seeding: leave to web UI** |
| Torrent creation | qBit 5 | Low | L | `torrentcreator/addTask`,`status`,`torrentFile` | **Leave to web UI** |
| Connection, BitTorrent, proxy, IP filter, WebUI settings; plugin management | qBit, Tr, Deluge | Low | L | `app/setPreferences`, Tr `session-set`, Deluge `core.set_config`/plugins | **Leave to web UI** (port test and blocklist update too) |
| Pause tile also pauses Usenet | SAB, NZBGet | Med | S | SAB `mode=pause`; NZBGet `pausedownload` | "Pause downloads" currently leaves Usenet downloading |
| Widget includes SAB/NZBGet speed and jobs | SAB, NZBGet | Med | S | existing `UsenetApi.queues` | With only SAB set up, the widget says "No download services" (`WidgetData.kt:135`) |
| Reorder jobs (up/down/bottom, drag) | SAB, NZBGet | Med | S | SAB `mode=switch&value2=<pos>`; NZBGet `GroupMoveOffset`,`GroupMoveBottom` | Only "Move to top" exists (`UsenetQueueList.kt:414`) |
| Retry with password / set job password, rename job | SAB, NZBGet | Med | S | SAB `mode=retry&password=`, `mode=queue&name=rename&value3=<pw>`; NZBGet `GroupSetName`, `GroupSetParameter *Unpack:Password` | Encrypted RARs are a common reason for a failed job |
| Retry all failed | SAB | Med | S | `mode=retry_all` | One button on the Failed filter |
| Mark good / bad (fixes arr duplicate handling) | NZBGet | Med | S | `editqueue HistoryMarkGood/HistoryMarkBad` | |
| Warnings / server status | SAB, NZBGet | Med | S | SAB `mode=warnings`, `mode=server_stats`; NZBGet `log`, `servervolumes` | Shows problems like "server auth failed" or a full disk. Server config: **leave to web UI** |
| History search + real paging | SAB, NZBGet | Med | S | SAB `history&search=&start=`; NZBGet `history` (client-side) | Today it's a fixed newest 60 (`UsenetHistoryList.kt:105`) |
| Job file list / remove file, post-processing options, pause post-processing | SAB, NZBGet | Low | M | SAB `get_files`,`change_opts`,`pause_pp`; NZBGet `listfiles`,`pausepost` | |
| Usenet RSS, scheduler, servers, categories config | SAB, NZBGet | Low | L | – | **Leave to web UI** |
| Release search + indexer filter | Autobrr | Med | S | `GET /api/release?q=&indexer=` | Only push-status filtering exists (`AutobrrApi.kt:328`) |
| Retry a failed / rejected action | Autobrr | Med | S | `POST /api/release/{id}/actions/{actionStatusId}/retry` | `action_status` is already modelled (`AutobrrApi.kt:92`), but rows aren't tappable |
| Feed enable/disable, force run | Autobrr | Med | S | `PATCH /api/feeds/{id}/enabled`, `POST /api/feeds/{id}/forcerun` | Feeds are read-only today |
| Filter detail (read-only), duplicate profiles, cleanup jobs, IRC commands, logs | Autobrr | Low | M–L | `GET /api/filters/{id}`, `/api/release/cleanup-jobs`, … | **Editing: leave to web UI** |
| Ignore this download (add hash to Ignored Downloads) | Cleanuparr | Med | M | queue-cleaner config `ignoredDownloads` (read-modify-write) | Natural next step after "forgive". Rewriting the whole config object is risky; needs care |
| Dry-run mode banner | Cleanuparr | Med | S | config `dryRun` (general) | Today it's only shown per event/strike tag. A banner should explain why nothing gets removed |
| Strike search / paging past 100 | Cleanuparr | Low | S | `GET /api/strikes?search=&page=` | See bug B13 |
| Queue/malware/download cleaner rules, schedules, notifications config | Cleanuparr | Low | L | `/api/configuration/*` | **Leave to web UI** |

## Bugs & rough edges

**Correctness and data-loss risks**
- **B1 — "Select all" selects hidden torrents.** `TorrentList.kt:250` selects every torrent in `all`, and the caller
  passes `base` (`ActivityScreen.kt:426`): everything before search and status chips are applied.
  - Example: with "Errored" or a search active, Select all → Delete removes torrents the user can't see.
  - Selection also survives filter/search changes, so earlier picks stay selected while hidden (`TorrentList.kt:189`).
  - Fix: select only `visible`, and clear or trim the selection when the filter changes.
- **B2 — Transmission "set category" wipes every other label.** `TransmissionApi.kt:293-294` sends `labels:[category]`.
  - Every label then shows up as a "category" in the chips (`:147`), so torrents with two labels are counted twice.
  - Fix: keep the other labels (read-modify-write) or treat labels as tags.
- **B3 — Deluge bulk delete and label run one call per torrent.** `DelugeApi.kt:250`, `:255`.
  - Slow for big selections, and a failure halfway leaves some torrents done and some not. The snackbar only says
    "Couldn't do that".
  - Fix: use `core.remove_torrents` (Deluge 2.x) and report how many succeeded.
- **B4 — `TorrentController` only reports the first failure.** `TorrentController.kt:139-144`.
  - When several clients are involved, the ones that succeeded aren't mentioned, and the optimistic state is dropped
    only for the failed group.
  - Fine for one client, misleading for several.

**Polling and battery**
- **B5 — All three Activity pages poll at the same time.** `ActivityScreen.kt:87-88` polls the queue (5 s) and torrents
  (2.5 s) whatever page is showing. `beyondViewportPageCount = 1` (`:184`) also keeps the Usenet page composed, so
  `UsenetQueueList` polls every 2.5 s (`UsenetQueueList.kt:113`). That's three pollers while looking at one tab. Pause
  the loaders that aren't on the current page.
- **B6 — The detail sheet fetches every tab every 3 s.** `TorrentDetailSheet.kt:118-134` requests properties, trackers
  and files every 3 s whichever tab is open. On a 2,000-file pack that's a large JSON download every 3 s. Fetch only the
  open tab, and slow down for Trackers.
- **B7 — Deluge downloads the full list on every poll.** `DelugeApi.kt:125` plus `core.get_session_status` at `:132`:
  two RPCs every 2.5 s, no deltas.
- **B8 — Same pattern in SABnzbd and NZBGet.**
  - SAB fetches up to 500 slots every 2.5 s (`SabApi.kt:35`). Bigger queues are silently cut off (no "500+" hint).
  - NZBGet `history` returns the entire history and the app slices it locally (`NzbgetApi.kt:152`), every 15 s
    (`UsenetHistoryList.kt:105`). That's megabytes on long-lived installs.
- **B9 — Strike badges keep polling in the background.** `StrikeBadges.kt:28-40` loops while composed, with no
  lifecycle check (`LaunchedEffect` at `:49`). It keeps polling once a minute while the app is in the background and
  Activity is the current screen. Each round refetches the 3 config endpoints behind `clLimits` (`CleanuparrApi.kt:236`)
  even though the limits rarely change.
- **B10 — The Pause tile downloads the whole torrent list.** `TileQbit.kt` `torrents()` calls `/torrents/info` with no
  filter just to find running hashes. `filter=running` (v5) or `resumed` (v4) plus `fields` would cut it down.

**UI state**
- **B11 — Activity tab bar and FAB ignore the Usenet page.**
  - On the Usenet page the FAB still says "Add torrent" (`ActivityScreen.kt:137`), and its expanded state reads
    `torrentList` (`:140`).
  - Re-tapping the tab scrolls the torrent list instead of the Usenet list (`:191`).
  - The Usenet tab never shows a count badge (`:167`).
- **B12 — Composition does extra work on every frame.** `controller.apply(...)` maps the whole torrent list on every
  recomposition: `ActivityScreen.kt:166` (just to get a badge count) and `:370` (not wrapped in `remember`). Each row
  also collects the strike `StateFlow` separately (`TorrentList.kt:279`). Fine for 200 torrents, noticeable at 3,000+.
- **B13 — Lists that stop short with no hint.**
  - Cleanuparr strikes are capped at `pageSize=100` (`CleanuparrApi.kt:217`).
  - Autobrr releases and Cleanuparr events reload pages 1..N on every "load more" (`limit += 30`,
    `CleanuparrScreen.kt:217`, `AutobrrScreen.kt:203`), so the list gets slower the further you go.
  - Multi-type Cleanuparr filters merge one page per type (`CleanuparrApi.kt:207-214`). Totals add up, but the order
    across pages isn't stable.
- **B14 — "Resolve all" stops at the first failure.** `CleanuparrScreen.kt:133` resolves one at a time and gives no
  count of what was done.
- **B15 — Category loading fails silently.** The Add sheet swallows a category-load failure (`AddTorrentSheet.kt:117`)
  and shows "None" only. It also makes an extra request even though qBittorrent's categories are already in the synced
  snapshot.
- **B16 — Overlapping status chips.** "Paused" also counts completed/stopped torrents, and "Completed" also counts
  seeding ones (`TorrentList.kt:82-83`). A torrent appears under several chips, so the numbers don't add up to "All".
  Reasonable, but different from qBittorrent's own sidebar.
- **B17 — Widget doesn't know about Usenet clients.** It ignores SAB/NZBGet directly (`WidgetData.kt:133-135`), so
  Usenet speed isn't in ↓. NZBs added by hand (not via an arr) never show up.
- **Done well, keep:** rid-diff sync and the 30 s stale-data window (`QbitApi.kt:60-85`); pending actions that survive
  a poll already in flight (`TorrentController.kt:22`); the detail sheet closing itself when its torrent disappears
  (`ActivityScreen.kt:376`); the qBit v4/v5 endpoint fallbacks; the 403 re-login and the "banned" message
  (`net/ServiceClient.kt:252`, `:329`).

## Suggested order (phone value ÷ effort)
1. Fix B1 (Select all / hidden selection) and B2 (Transmission labels): data-loss risks.
2. qBit force start, global ↓/↑ limits, tags (filter + batch add/remove): all S, already half-wired.
3. Files tab folder tree with bulk priority (M): the biggest everyday pain on a phone.
4. Polling: pause off-page loaders (B5), poll only the open detail tab (B6), NZBGet history size (B8).
5. Notifications for finished/errored downloads; Pause tile and widget covering Usenet.
6. Per-torrent limits and ratio limits, sequential download, queue moves, category create, set location.
7. Usenet reorder, password/retry-all, warnings. Autobrr retry, search and feed toggles. Cleanuparr dry-run banner.
8. Later: qBit RSS browse + search plugins (M each). Everything marked "leave to web UI" stays out.
